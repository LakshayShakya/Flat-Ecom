import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api, assetUrl } from '../lib/api.js'
import ListingCard, { inr } from '../components/ListingCard.jsx'
import { Search, Sparkle, Upload, Trophy, Shield, Chat, Play, Arrow, Users } from '../components/Icons.jsx'

export default function Home() {
  const [colleges, setColleges] = useState([])
  const [stats, setStats] = useState(null)
  const [featured, setFeatured] = useState([])
  const [leaders, setLeaders] = useState([])
  const [rooms, setRooms] = useState([])
  const [college, setCollege] = useState('')
  const [budget, setBudget] = useState('10000')
  const [type, setType] = useState('')
  const navigate = useNavigate()

  useEffect(() => {
    api.colleges().then(setColleges).catch(() => {})
    api.stats().then(setStats).catch(() => {})
    api.featured().then(setFeatured).catch(() => {})
    api.leaderboard().then((l) => setLeaders(l.slice(0, 3))).catch(() => {})
    api.roommates().then((r) => setRooms(r.slice(0, 2))).catch(() => {})
  }, [])

  function search(e) {
    e?.preventDefault()
    const params = new URLSearchParams()
    if (college) params.set('college', college)
    if (budget) params.set('maxPrice', budget)
    if (type) params.set('listingType', type)
    navigate('/flats?' + params.toString())
  }

  return (
    <>
      <section className="hero">
        <div className="container hero-grid">
          <div className="hero-copy">
            <span className="eyebrow">Verified listings · Punjab &amp; Tricity</span>
            <h1 className="display">Find your flat<br />before the <span style={{ color: 'var(--brand)' }}>semester starts.</span></h1>
            <p className="lead" style={{ marginBottom: 22 }}>
              Every PG, room and flat near your college — filtered by what actually matters:
              distance to campus, rent, amenities and brokerage. AI-ranked, with real photos and tours.
            </p>

            <form className="searchbar" onSubmit={search}>
              <div className="cell">
                <span>College</span>
                <select value={college} onChange={(e) => setCollege(e.target.value)}>
                  <option value="">Any college</option>
                  {colleges.map((c) => <option key={c.id} value={c.name}>{c.shortCode} · {c.name}</option>)}
                </select>
              </div>
              <div className="cell">
                <span>Max rent</span>
                <select value={budget} onChange={(e) => setBudget(e.target.value)}>
                  {[5000, 8000, 10000, 15000, 20000, 30000].map((b) => (
                    <option key={b} value={b}>{inr(b)}/mo</option>
                  ))}
                </select>
              </div>
              <div className="cell">
                <span>Type</span>
                <select value={type} onChange={(e) => setType(e.target.value)}>
                  <option value="">All types</option>
                  <option value="FLAT">Flat</option>
                  <option value="PG">PG</option>
                  <option value="ROOM">Room</option>
                </select>
              </div>
              <button className="btn btn-lg" style={{ paddingInline: 26 }}>
                <Search width={17} height={17} /> Search
              </button>
            </form>

            <div className="stats-strip">
              <div className="stat"><b>{stats?.activeListings ?? '—'}</b><span>Live listings</span></div>
              <div className="stat"><b>{stats?.colleges ?? '—'}</b><span>Colleges covered</span></div>
              <div className="stat"><b>{stats?.brokers ?? '—'}</b><span>Verified brokers</span></div>
              <div className="stat"><b>{stats?.roommatePosts ?? '—'}</b><span>Roommate posts</span></div>
            </div>
          </div>

          <div className="hero-collage">
            <img className="c1" src={assetUrl("/images/flat-1.jpg")} alt="Living room of a student flat" />
            <img className="c2" src={assetUrl("/images/flat-3.jpg")} alt="Student bedroom" />
            <img className="c3" src={assetUrl("/images/flat-2.jpg")} alt="Kitchen" />
            <div className="floating-card hero-float-1">
              <div className="row" style={{ gap: 8 }}>
                <span className="badge badge-accent">No brokerage</span>
                <span className="small" style={{ fontWeight: 650 }}>₹9,500/mo</span>
              </div>
              <div className="tiny muted" style={{ marginTop: 3 }}>1BHK · 0.6 km from TIET</div>
            </div>
            <div className="floating-card hero-float-2">
              <div className="row" style={{ gap: 7 }}>
                <Sparkle width={15} height={15} style={{ color: 'var(--brand)' }} />
                <span className="small" style={{ fontWeight: 650 }}>96% match for you</span>
              </div>
              <div className="tiny muted" style={{ marginTop: 3 }}>AI-matched to budget &amp; campus</div>
            </div>
          </div>
        </div>
      </section>

      <section className="section-sm">
        <div className="container">
          <div className="row-between wrap" style={{ marginBottom: 20 }}>
            <div>
              <span className="eyebrow">Fresh inventory</span>
              <h2 className="h2" style={{ marginTop: 6 }}>New near your campus</h2>
            </div>
            <Link to="/flats" className="btn btn-ghost">View all listings <Arrow width={15} height={15} /></Link>
          </div>
          <div className="listing-grid">
            {featured.length === 0 && Array.from({ length: 3 }).map((_, i) => (
              <div className="card" key={i} style={{ overflow: 'hidden' }}>
                <div className="skeleton" style={{ aspectRatio: '4/3' }} />
                <div style={{ padding: 16 }}><div className="skeleton" style={{ height: 16, width: '70%' }} /></div>
              </div>
            ))}
            {featured.slice(0, 6).map((l) => <ListingCard key={l.id} listing={l} />)}
          </div>
        </div>
      </section>

      <section className="section">
        <div className="container">
          <div className="center" style={{ maxWidth: 640, margin: '0 auto 32px' }}>
            <span className="eyebrow">Why FlatEcom</span>
            <h2 className="h2" style={{ margin: '8px 0 10px' }}>Built for how students actually search</h2>
            <p className="lead">No 40-message WhatsApp groups. No brokers hiding the rent. Everything structured, ranked and ready.</p>
          </div>
          <div className="feature-grid">
            {[
              { icon: <Sparkle />, title: 'AI matches your needs', text: 'Tell us your college and budget — we score every listing on distance, rent fit, amenities and freshness, and explain why.' },
              { icon: <Upload />, title: 'Paste a WhatsApp message', text: 'Brokers paste the same forwarded message they send in groups. Our AI extracts rent, BHK, amenities and college instantly.' },
              { icon: <Play />, title: 'Video tours from photos', text: 'Every listing can get an AI-generated walkthrough with captions — watch it before you visit in person.' },
              { icon: <Shield />, title: 'OTP + Aadhaar verified', text: 'Phone OTP for everyone, Aadhaar for brokers. Contacts are masked until you unlock them, so spam stays out.' },
              { icon: <Chat />, title: 'Chat before you visit', text: 'In-app chat with the broker or owner, gated behind a single ₹49 unlock — no per-listing charges, ever.' },
              { icon: <Trophy />, title: 'Brokers ranked by real sales', text: 'Brokers mark flats as sold. Sold counts build their leaderboard rank — so inventory stays fresh, not stale.' },
            ].map((f) => (
              <div className="card feature" key={f.title}>
                <div className="feature-icon">{f.icon}</div>
                <h3 className="h3">{f.title}</h3>
                <p className="small muted">{f.text}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      <section className="section" style={{ paddingTop: 0 }}>
        <div className="container two-col">
          <div className="card card-pad">
            <div className="row-between" style={{ marginBottom: 16 }}>
              <div>
                <span className="eyebrow">Sharing</span>
                <h2 className="h3" style={{ marginTop: 6 }}>Someone needs a flatmate</h2>
              </div>
              <Link to="/roommates" className="btn btn-ghost btn-sm">See all</Link>
            </div>
            <div className="stack" style={{ gap: 12 }}>
              {rooms.map((r) => (
                <div key={r.id} className="card" style={{ padding: 16 }}>
                  <div className="row-between" style={{ alignItems: 'flex-start' }}>
                    <div style={{ fontWeight: 650, fontSize: 14.5 }}>{r.title}</div>
                    <span className="badge badge-neutral">{inr(r.budget)}/each</span>
                  </div>
                  <p className="small muted" style={{ marginTop: 6, display: '-webkit-box', WebkitLineClamp: 2, WebkitBoxOrient: 'vertical', overflow: 'hidden' }}>
                    {r.description}
                  </p>
                  <div className="row tiny muted" style={{ marginTop: 8 }}>
                    <Users width={13} height={13} /> {r.roommatesNeeded} needed · {r.location}
                  </div>
                </div>
              ))}
              {rooms.length === 0 && <p className="small muted">No roommate posts yet.</p>}
            </div>
          </div>

          <div className="card card-pad">
            <div className="row-between" style={{ marginBottom: 16 }}>
              <div>
                <span className="eyebrow">Broker leaderboard</span>
                <h2 className="h3" style={{ marginTop: 6 }}>Top sellers this season</h2>
              </div>
              <Link to="/leaderboard" className="btn btn-ghost btn-sm">Full board</Link>
            </div>
            <div className="stack" style={{ gap: 10 }}>
              {leaders.map((b) => (
                <div key={b.brokerId} className="row-between" style={{ padding: '10px 0', borderBottom: '1px solid #f1ede5' }}>
                  <div className="row">
                    <span style={{
                      width: 28, height: 28, borderRadius: 9, display: 'grid', placeItems: 'center',
                      background: b.rank === 1 ? '#fdf3e0' : '#f4f1ea', fontSize: 13, fontWeight: 750,
                      color: b.rank === 1 ? '#97671a' : 'var(--ink-2)',
                    }}>#{b.rank}</span>
                    <div>
                      <div style={{ fontWeight: 600, fontSize: 14 }}>{b.brokerName}</div>
                      <div className="tiny muted">{b.activeListings} active listings</div>
                    </div>
                  </div>
                  <span className="badge">{b.flatsSold} sold</span>
                </div>
              ))}
              {leaders.length === 0 && <p className="small muted">No broker data yet.</p>}
            </div>
            <p className="tiny muted" style={{ marginTop: 14 }}>
              Brokers mark flats as sold to climb the board — which also removes them from your search results.
            </p>
          </div>
        </div>
      </section>

      <section className="section-sm" style={{ paddingBottom: 70 }}>
        <div className="container">
          <div className="cta-band">
            <div>
              <span className="eyebrow" style={{ color: 'rgba(255,255,255,0.75)' }}>For brokers &amp; owners</span>
              <h2 className="h2" style={{ margin: '8px 0 10px' }}>Turn one forwarded message into a live listing</h2>
              <p className="small" style={{ maxWidth: 520 }}>
                Paste the message you already send in WhatsApp groups. Our AI pulls out rent, BHK, amenities,
                bathrooms and the college it suits — in one click. Photo packs from ₹20, AI video tours from ₹40.
              </p>
            </div>
            <Link to="/broker" className="btn btn-white btn-lg">Open broker dashboard <Arrow width={16} height={16} /></Link>
          </div>
        </div>
      </section>
    </>
  )
}
