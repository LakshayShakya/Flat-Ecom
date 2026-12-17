# FlatEcom — System Design

How the system is built, how it behaves under load, and how it scales from a single
box to thousands of concurrent students without a rewrite.

---

## 1. Architectural overview

```
                          ┌───────────────────────────────┐
                          │  Browser (React 18 SPA)       │
                          │  Vite build · 250 KB JS (75 KB│
                          │  gzip) · immutable asset cache│
                          └───────────────┬───────────────┘
                                          │ HTTPS
                          ┌───────────────▼───────────────┐
                          │  CDN / Nginx (TLS, gzip,      │
                          │  static cache, SPA fallback)  │
                          │  /api/*  ──► proxy            │
                          └───────────────┬───────────────┘
                                          │
                 ┌────────────────────────▼──────────────────────────┐
                 │        Spring Boot 3.3 API (Java 21)              │
                 │  ┌──────────────────────────────────────────┐     │
                 │  │ JwtAuthFilter → SecurityFilterChain       │     │
                 │  │ RateLimiter (OTP, verify, payments)       │     │
                 │  ├──────────────────────────────────────────┤     │
                 │  │ Controllers (thin, validation only)       │     │
                 │  ├──────────────────────────────────────────┤     │
                 │  │ Services                                  │     │
                 │  │  Auth · Listing · Recommendation · Tour   │     │
                 │  │  Payment · Chat · Roommate · AiService    │     │
                 │  ├──────────────────────────────────────────┤     │
                 │  │ Spring Data JPA (Specifications)          │     │
                 │  └──────────────────────────────────────────┘     │
                 └───┬───────────────┬───────────────────┬───────────┘
                     │               │                   │
        ┌────────────▼────┐  ┌───────▼────────┐  ┌───────▼─────────────┐
        │ PostgreSQL 16   │  │ Redis           │  │ DeepSeek API        │
        │ primary +       │  │ cache: listings,│  │ (optional; heuristic│
        │ read replica    │  │ leaderboard,    │  │  fallback built in) │
        │                 │  │ stats; rate     │  │                     │
        │                 │  │ limit counters  │  │ Object storage      │
        └─────────────────┘  └─────────────────┘  │ (S3/Cloudinary)     │
                                                  └─────────────────────┘
```

**Why this shape**

| Decision | Reason |
|---|---|
| Stateless JWT auth | Any instance can serve any request → horizontal scale without sticky sessions |
| Postgres, not Mongo | Order/entitlement/stock-style writes need transactions; Postgres also gives us `LIKE` + index-backed filters and JSON when needed |
| Deterministic ranking in Java | Recommendations run in <5 ms, cost ₹0 per request, are cacheable and explainable. The LLM is used only for the one-sentence explanation and for parsing free text |
| Tour rendered client-side | No video encoding fleet. Browser canvas + MediaRecorder produces a real `.webm` on demand |
| Contact masking in the DTO layer | The database never leaks a phone number to a client that hasn't paid — enforced server-side, not in the UI |

---

## 2. Request lifecycle (search example)

```
GET /api/listings?college=TIET&maxPrice=10000&page=0
  1. Nginx/CDN          → cache miss, forward to API
  2. JwtAuthFilter      → token optional; resolves viewerId or null
  3. SecurityConfig     → GET /api/listings/** is public
  4. ListingController  → binds query params
  5. ListingService     → @Cacheable(key = request.toString())
       ├ cache hit  → ~1 ms JSON response
       └ cache miss → JPA Specification (indexed predicates) → Page<Listing>
                      → map to DTO (mask phone unless unlocked, compute distance)
                      → store in Redis with 60 s TTL
  6. Response           → gzip → CDN
```

Cache keys include every filter and the page, so a cached page is never incorrect for a
different viewer. Anything that mutates inventory (`create`, `markSold`, `delete`,
payment success) evicts `listings`, `leaderboard` and `stats` — the writes are rare
compared with reads, so the hit rate stays high.

---

## 3. Data model

```
users              (id, name, phone⭑, role, verified, contact_unlocked, aadhaar_masked, created_at)
colleges           (id, name⭑, short_code, location, latitude, longitude)
listings           (id, title, listing_type, bhk, price, brokerage, location, lat/lng,
                    rooms, bathrooms, kitchen, furnished, amenities, video_url,
                    has_video_tour, sold, broker_id→users, views, created_at)
listing_images     (listing_id→listings, image_url)
listing_colleges   (listing_id→listings, college_name)   ← many-to-many for filtering
roommate_posts     (id, user_id→users, title, description, college, location,
                    budget, roommates_needed, contact_phone, created_at)
otp_verifications  (id, phone, otp_hash, expires_at, attempts, verified, created_at)
payments           (id, user_id→users, type, amount, status, razorpay_order_id,
                    razorpay_payment_id, listing_id, created_at)
chat_messages      (id, listing_id→listings, sender_id, receiver_id, message, is_read, created_at)
```

### Indexes (created by the entities)

| Index | Serves |
|---|---|
| `idx_user_phone` (unique) | OTP login lookup |
| `idx_listing_sold`, `idx_listing_price`, `idx_listing_type`, `idx_listing_location`, `idx_listing_broker` | Search filters & dashboard |
| `idx_roommate_college`, `idx_roommate_location` | Roommate feed |
| `idx_payment_user`, `idx_payment_status` | Receipts, entitlement checks |
| `idx_chat_listing`, `idx_chat_sender` | Thread loading, unread counts |

At 100k listings the search path stays index-only; the full-text `location LIKE` can be
upgraded to a `pg_trgm` GIN index without an application change:

```sql
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE INDEX idx_listing_location_trgm ON listings USING gin (location gin_trgm_ops);
```

### Entitlements instead of flags

Payments are the source of truth for what a user bought:

* `CONTACT_UNLOCK` → sets `users.contact_unlocked = true` (once per account, ₹49)
* `LISTING_VIDEO` → recorded per listing; the tour endpoint re-checks
  `payments(user, 'LISTING_VIDEO', 'COMPLETED', listingId)` every call
* `LISTING_PICTURES` → per-user quota for >2 photos

Because entitlement is checked on every request, a client cannot fake an unlock by editing
local storage, and a refund is a single status change.

---

## 4. API surface

| Method | Path | Auth | Purpose |
|---|---|---|---|
| POST | `/api/auth/send-otp` | – | Rate-limited OTP dispatch (5 / 10 min, 20 / hour) |
| POST | `/api/auth/verify-otp` | – | Verify + create user + issue JWT |
| GET | `/api/auth/me` | ✅ | Current profile |
| GET | `/api/colleges` | – | College list for filters |
| GET | `/api/listings` | – | Filter, sort, paginate |
| POST | `/api/listings/search` | – | Same, JSON body (long filter sets) |
| GET | `/api/listings/featured` | – | Home page rail (cached) |
| GET | `/api/listings/{id}` | optional | Detail; masks or reveals phone by entitlement |
| POST | `/api/listings` | ✅ | Create (photo quota enforced) |
| PATCH | `/api/listings/{id}/sold` | ✅ owner | Mark sold / unsold → leaderboard |
| DELETE | `/api/listings/{id}` | ✅ owner | Remove |
| GET | `/api/listings/mine` | ✅ | Broker's active listings |
| POST | `/api/ai/parse-message` | ✅ | Broker message → structured draft |
| POST | `/api/ai/recommend` | – | Ranked + explained matches |
| GET | `/api/ai/tour/{id}` | – | Tour manifest (entitlement-gated) |
| GET/POST/DELETE | `/api/roommates` | mixed | Sharing board |
| GET | `/api/brokers/leaderboard` | – | Sold-based ranking (cached) |
| GET | `/api/brokers/me/stats` | ✅ | Rank, sold, active, score |
| POST | `/api/payments/create-order` | ✅ | Order + amount (server-side pricing) |
| POST | `/api/payments/verify` | ✅ | Signature check → entitlement |
| POST | `/api/payments/webhook` | – | Razorpay server-to-server callback |
| GET | `/api/payments/history` | ✅ | Receipts |
| POST | `/api/chat` | ✅ + unlock | Send (gated before payment) |
| GET | `/api/chat/{listingId}` | ✅ + unlock | Thread |
| GET | `/api/stats` | – | Public counters |

Errors are uniform: `{timestamp, status, error, message}`. `402` explicitly means
"payment required" for contact unlock, photo pack and tour.

---

## 5. Scaling plan

### Stage 0 — 0 to ~5k daily users (single small VM)
Spring Boot on 2 vCPU / 2 GB, Postgres on the same host, Redis optional, Nginx in front.
Cost ≈ ₹800–1,500/month. This build already caches the read-heavy paths, so this stage
handles roughly 300–500 req/s with a 60 s cache TTL.

### Stage 1 — 5k to 50k daily users
* Move Postgres to a managed instance (Neon / Supabase / RDS) with daily PITR backups.
* Put Redis in front of the API (`spring.cache.type=redis`) so all replicas share the cache
  and the rate limiter becomes global instead of per-instance.
* Run **2–4 stateless API containers** behind Nginx/ALB. JWTs mean no sticky sessions.
* Serve listing photos from a CDN (Cloudinary/S3 + CloudFront); only `/api` hits the app.
* Read replica for `/api/listings` and `/api/brokers/leaderboard`.

### Stage 2 — 50k+ daily users
* **Write path:** move leaderboard aggregation and image/AI processing to a queue
  (RabbitMQ/SQS + a worker deployment). A sold-toggle already only writes one row; the
  aggregation becomes async with a 30 s stale window.
* **Search:** if inventory passes ~200k rows, move list search to Postgres trigram indexes
  or OpenSearch. The `ListingSearchRequest` contract stays identical.
* **Chat:** replace 5 s polling with WebSocket/STOMP, Redis pub/sub for fan-out, and store
  message history in Postgres (already modelled).
* **AI:** batch tour generation, cache parse results by message hash, and keep the
  deterministic parser as the fallback (already implemented, so an AI outage is invisible).
* **Payments:** webhook-first with idempotent `verify` — the current `verify` is idempotent
  and returns the existing COMPLETED record, so retries/duplicate webhooks are safe.

### Traffic controls already in the code
| Control | Where |
|---|---|
| OTP: 5 per 10 min, 20 per hour per phone | `RateLimiter` + `AuthService` |
| Verify: 10 attempts per 10 min | `AuthService` |
| OTP attempts capped at 5, 5-minute expiry | `OtpVerification` |
| Page size capped at 50 | `ListingService.search` |
| Read caching for listings/leaderboard/stats | `@Cacheable` + eviction on write |
| gzip + immutable asset caching | `application*.properties`, `nginx.conf` |
| HikariCP pool sized per instance (20) | `application-prod.properties` |

### Capacity arithmetic (single API instance, 2 vCPU)
* Cached listing page: ~1 ms CPU → ~600–800 req/s
* Uncached search (50k listings): ~15–25 ms → ~40–60 req/s
* Recommendation (in-memory scoring of 500 candidates): ~8 ms → ~120 req/s
* Tour manifest: ~2 ms (no encoding)

With a 90% cache hit rate a single instance sustains roughly 300 req/s mixed traffic —
about 25 million requests/day. Beyond that, add replicas: the app holds no session state.

---

## 6. Security & privacy

| Risk | Mitigation |
|---|---|
| OTP brute force | BCrypt-hashed OTPs, 5 attempts, 5-min expiry, per-phone + per-IP-style rate limits |
| Phone scraping | Contacts masked in DTOs server-side; full number only after a verified payment |
| Aadhaar misuse | Only `XXXX-XXXX-1234` is ever persisted; the raw number is discarded after hashing |
| Payment tampering | Amounts computed server-side from config; HMAC-SHA256 signature verification |
| Broken access control | Method-level checks on listing ownership; chat requires entitlement |
| XSS | React escapes by default; no `dangerouslySetInnerHTML` anywhere |
| Token theft | 24 h expiry, stateless; rotate `JWT_SECRET` to invalidate all sessions |
| CORS | Restricted in production through the single-origin Nginx proxy |
| Deps | Spring Boot managed BOM, no unmaintained libs |

Production hardening checklist: set `JWT_SECRET` from a secret manager, disable
`app.otp.expose-dev-code`, enable TLS/HSTS at Nginx, run as a non-root container user
(already in the Dockerfile), and enable Postgres PITR backups.

---

## 7. Observability

* `/actuator/health` — container healthchecks (used by the Docker HEALTHCHECK).
* `/actuator/metrics` + Prometheus registry for p50/p95 latency, Hikari pool saturation,
  cache hit ratio.
* Structured request logging with `X-Forwarded-For` preserved by Nginx.
* Business counters worth alerting on: OTP send spike (abuse), payment success rate,
  tour generation failures, `402` rate (pricing signal).

---

## 8. What is real vs. mocked in this build

| Feature | Status |
|---|---|
| OTP send + verify, JWT, role handling | **Real.** SMS provider is a single method (`AuthService.dispatchSms`) |
| Listings CRUD, filters, pagination, caching | **Real** |
| Contact unlock, photo pack, tour purchase | **Real logic + sandbox gateway.** Razorpay Orders API call is a TODO marker in `PaymentService.createOrder`; verification signature code is real |
| AI message parsing | **Real.** DeepSeek when `DEEPSEEK_API_KEY` is set, deterministic parser otherwise |
| AI recommendations | **Real**, explainable and tested |
| AI video tour | **Real**, client-rendered, exportable `.webm` |
| Leaderboard / sold toggle | **Real** |
| Chat | **Real** with polling; WebSocket upgrade path documented |
| File uploads | Demo uses bundled sample photos; `ListingRequest.images` accepts URLs (wire Cloudinary/S3 signed uploads in production) |
