# FlatEcom

A production-minded flat / PG / room marketplace for students — built with **Spring Boot 3.3 (Java 21) + React 18**, with AI-assisted listing import, AI-ranked recommendations, paid broker contacts, an AI video tour and a broker leaderboard.

Live surfaces:
* **Students** — search near a college, filter by rent/amenities/brokerage, see AI % match, unlock broker contacts for ₹49, chat in-app, watch an AI tour.
* **Brokers / owners** — paste a WhatsApp message and let AI turn it into a structured listing, buy a photo pack (₹20) or an AI video tour (₹40), mark flats sold to climb the leaderboard.
* **Sharing** — students with a spare bed post their requirement; students without a flat find them.

---

## 1. Run it locally (2 terminals, no Docker)

**Prerequisites:** JDK 21, Maven 3.9+, Node 20+.

```bash
# terminal 1 — API (H2 in-memory, demo data auto-seeded)
cd backend
./mvnw spring-boot:run          # or: mvn spring-boot:run
# → http://localhost:8080  (API)  ·  /h2-console (DB browser)

# terminal 2 — web app (Vite dev server, proxies /api → :8080)
cd frontend
npm install
npm run dev
# → http://localhost:5173
```

> In this workspace both servers are already running: the app on **:5173** and the API on **:8080**.

### Log in as a broker (demo)
Any 10-digit mobile number works. In sandbox mode the OTP is returned in the app and in
the server log (`[DEV OTP] phone=… code=…`), so no SMS provider is needed.

Pre-seeded brokers with live listings:

| Phone | Name | Role | Notes |
|---|---|---|---|
| 9876543210 | Rajinder Singh | Broker | 3 active listings |
| 9812345678 | Neha Verma | Broker | 2 active, 1 sold |
| 9501012345 | Harpreet Kaur | Owner | 2 sold (rank #1) |
| 9765432109 | Amit Bansal | Broker | 2 listings |

Payments run in **sandbox mode**: checkout completes instantly, but the same
order → verify → entitlement code path is used as production.

---

## 2. Run the full production stack (Docker)

```bash
cp .env.example .env          # fill in JWT_SECRET, Razorpay keys, DeepSeek key
docker compose up --build     # Postgres 16 + Redis 7 + API + Nginx/React
# → http://localhost:3000     (app)   ·  http://localhost:8080/actuator/health
```

| Service | Port | Notes |
|---|---|---|
| `frontend` | 3000 | Nginx serving the built SPA, proxying `/api` (single origin, no CORS) |
| `backend` | 8080 | Spring Boot, `prod` profile, Postgres + Redis |
| `db` | 5432 | Postgres 16 with a named volume |
| `redis` | 6379 | Shared cache + global rate limiting |

---

## 3. Tests

```bash
cd backend && mvn test        # 20 tests: AI parser, ranking engine, full API contract
cd frontend && npm run build  # production build check
```

What the suite covers:

* `AiParserTest` (5) — rent/brokerage/BHK/amenity/college extraction, no-brokerage phrasing, PG detection, "bathroom" ≠ room, no invented prices.
* `RecommendationTest` (3) — composite scoring, distance decay, max-distance filter.
* `ApiIntegrationTest` (12) — public vs. protected routes, OTP flow (wrong OTP rejected), Aadhaar masking, listing create + search, sold toggle → leaderboard, chat gating → payment → unlock, tour entitlement, roommate posts.

A browser end-to-end script lives in `tests/e2e.cjs` (30 assertions). It drives the real UI
with Playwright: home → filters → AI match → detail → OTP login → ₹49 unlock → chat →
AI tour → roommates → leaderboard → broker import → publish → account → mobile viewport.

```bash
cd tests
npm i playwright && npx playwright install chromium
node e2e.cjs        # both servers must be running
```

Sample screenshots from these runs are in `docs/screenshots/`.

---

## 4. Feature → implementation map

| Requirement | Where it lives |
|---|---|
| Flat/PG/room details: rooms, kitchen, bathrooms, 1/2BHK, sofas, fridge, brokerage | `Listing` entity, `ListingRequest`, detail page “What this place offers” |
| Filter by college | `GET /api/listings?college=…` (Specification + join on `listing_colleges`) |
| Sharing section for roommates | `RoommatePost`, `/api/roommates`, `pages/Roommates.jsx` |
| Paste broker message → structured listing (AI) | `AiService.parseBrokerMessage` → `/api/ai/parse-message` → prefilled broker form |
| Phone + Aadhaar registration with OTP | `AuthService`, `OtpVerification`, `AuthModal.jsx` (Aadhaar stored masked) |
| ₹20–50 to unlock all broker contacts | `PaymentService` `CONTACT_UNLOCK` (₹49), enforced in DTOs |
| Chat/broker contact restricted before payment | `ChatService.send` returns `402` until unlocked |
| AI-ranked recommendations near your college | `RecommendationService` (explainable, tested) + “AI match” toggle |
| Broker leaderboard driven by “mark sold” | `ListingService.markSold` + `leaderboard()` (10 pts/sold + active bonus) |
| ₹20 pictures / ₹40 AI video tour | `LISTING_PICTURES` / `LISTING_VIDEO` entitlements; `TourService` + `TourPlayer.jsx` |

---

## 5. Project structure

```
flat-ecom/
├── backend/                       Spring Boot 3.3 · Java 21
│   ├── src/main/java/com/flatecom/
│   │   ├── config/DataSeeder.java       demo colleges, brokers, listings
│   │   ├── controller/                  Auth · Listing · Ai · Payment · Chat · Misc
│   │   ├── dto/Dtos.java                every request/response contract
│   │   ├── model/                       User, College, Listing, RoommatePost,
│   │   │                                OtpVerification, Payment, ChatMessage
│   │   ├── repository/                  Spring Data JPA (+ Specifications)
│   │   ├── security/                    JwtService, JwtAuthFilter, SecurityConfig
│   │   ├── service/                     Auth, Listing, Recommendation, Payment,
│   │   │                                Chat, Roommate, Tour, Ai
│   │   └── util/                        GlobalExceptionHandler, RateLimiter
│   ├── src/main/resources/
│   │   ├── application.properties       dev: H2, sandbox payments, OTP shown
│   │   ├── application-prod.properties  prod: Postgres, Redis, secrets from env
│   │   └── static/images/               seed listing photos
│   ├── src/test/java/com/flatecom/      20 tests
│   └── Dockerfile
├── frontend/                      React 18 · Vite · React Router · hand-written CSS
│   ├── src/components/            Header, Footer, ListingCard, AuthModal, PayModal,
│   │                              TourPlayer, ChatBox, Modal, Toast, Icons
│   ├── src/pages/                 Home, Listings, ListingDetail, Roommates,
│   │                              Leaderboard, BrokerDashboard, Account
│   ├── src/lib/api.js             typed-ish API client (one place for every call)
│   ├── src/context/AuthContext.jsx
│   ├── nginx.conf · Dockerfile
│   └── vite.config.js             dev proxy /api,/images → :8080
├── docker-compose.yml
├── SYSTEM_DESIGN.md               architecture, scaling, security, capacity maths
└── .env.example
```

---

## 6. Configuration

| Env var | Default (dev) | Meaning |
|---|---|---|
| `DATABASE_URL` / `DATABASE_USER` / `DATABASE_PASSWORD` | H2 in-memory | Postgres connection (prod) |
| `REDIS_HOST` / `REDIS_PORT` | – | Shared cache + global rate limits |
| `JWT_SECRET` | dev key | Must be a strong 64-char random string in prod |
| `DEEPSEEK_API_KEY` | empty | Enables LLM parsing/explanations; empty ⇒ built-in parser |
| `RAZORPAY_KEY_ID` / `RAZORPAY_KEY_SECRET` | mock | Live payment gateway keys |
| `PRICE_CONTACT_UNLOCK` / `PRICE_LISTING_PICTURES` / `PRICE_LISTING_VIDEO` | 49 / 20 / 40 | Prices in ₹ |

---

## 7. Deploy to Vercel (frontend) + Render (API)

Vercel runs static/Node workloads — it cannot host a long-running Spring Boot server.
So the split is:

```
Vercel (React build, CDN, free TLS)   ──HTTPS──►   Render (Spring Boot Docker)
                                                        │
                                          Neon Postgres (free) · Upstash Redis (optional)
```

### Step 1 — database (2 minutes)
1. Create a free project at **neon.tech** → copy the connection string
   (`jdbc:postgresql://…neon.tech/flatecom?sslmode=require`), user and password.
2. Nothing else to do — Hibernate creates the schema on first boot
   (`ddl-auto=validate` in prod; switch to `update` for the very first deploy, then back).

### Step 2 — backend on Render
1. Push this repo to GitHub (see §9).
2. Render → **New → Blueprint** → select the repo → it reads `render.yaml`.
   (Or **New → Web Service** → Docker → root `backend/`, health check `/actuator/health`.)
3. Set the env vars: `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`,
   `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `DEEPSEEK_API_KEY` (optional).
   `JWT_SECRET` is generated automatically.
4. Deploy → wait for `Live` → open `https://<your-service>.onrender.com/actuator/health`
   and confirm `{"status":"UP"}`.
5. Free instances sleep after ~15 min idle; the first request wakes them (~30 s).
   Upgrade to the cheapest paid plan for an always-on API.

### Step 3 — frontend on Vercel
1. Vercel → **Add New → Project** → import the GitHub repo.
2. **Root Directory → `frontend`** (important — this is a monorepo).
3. Framework preset: **Vite** (auto-detected). Build `npm run build`, output `dist`.
4. **Environment Variables →** add
   `VITE_API_BASE = https://<your-service>.onrender.com/api`
5. Deploy. Deep links like `/flats/3` work because `frontend/vercel.json` rewrites
   everything to `index.html` (SPA fallback) and long-caches hashed assets.
6. Add the Vercel domain to Razorpay's allowed origins, and (optionally) put a custom
   domain on both services.

> **Prefer same-origin instead of `VITE_API_BASE`?** Remove the env var and add a rewrite
> to `frontend/vercel.json`:
> ```json
> { "source": "/api/(.*)", "destination": "https://<your-service>.onrender.com/api/$1" }
> ```
> Do the same for `/images/(.*)` so listing photos load. CORS stays out of the picture
> because the browser only talks to your Vercel domain.

### Step 4 — checks after deploy
| Check | Expected |
|---|---|
| `GET /api/stats` | JSON counters |
| Home page | Listings + photos load |
| Login | Sandbox OTP is **not** shown in prod (`app.otp.expose-dev-code=false`) → wire MSG91/Twilio |
| `POST /api/ai/recommend` | Ranked list (heuristic parser works with no API key) |
| Payment | Sandbox until real Razorpay keys are set |

Full Docker alternative (both services on one host): `docker compose up --build` — see §2.

## 8. Deployment notes (self-hosted / VPS)

* **Frontend** — `npm run build` → static `dist/` on Vercel, Netlify, S3+CloudFront or the included Nginx image.
* **Backend** — `java -jar app.jar --spring.profiles.active=prod` on Render/Railway/Fly/EC2, or the included image (non-root user, healthcheck).
* **Database** — Neon / Supabase / RDS with PITR backups; run Flyway/Liquibase migrations before enabling `ddl-auto=validate`.
* **Images** — point `/images` (or `Listing.images` URLs) at Cloudinary/S3 + CDN.

## 9. Push to GitHub

```bash
cd flat-ecom
git init -b main
git add .
git commit -m "FlatEcom: Spring Boot + React student housing marketplace"
git remote add origin https://github.com/LakshayShakya/Flat-Ecom.git
git push -u origin main        # use a PAT as the password, or `gh auth login`
```

See `SYSTEM_DESIGN.md` for the scaling ladder, index strategy, capacity arithmetic and the
security hardening checklist.

---

## 10. Honest gaps (next steps)

1. **SMS gateway** — swap `AuthService.dispatchSms` for MSG91/Twilio; the interface is already isolated.
2. **Razorpay Orders API** — replace the marked TODO in `PaymentService.createOrder`; signature verification and the webhook endpoint are already implemented.
3. **Real photo uploads** — currently bundled sample images / URLs; add signed Cloudinary uploads.
4. **WebSocket chat** — polling every 5 s today; STOMP + Redis pub/sub is the documented upgrade.
5. **Admin moderation** — approve brokers, hide abusive listings, refund payments.
6. **Flyway migrations** — needed before switching `ddl-auto` from `update` to `validate` with a live database.
