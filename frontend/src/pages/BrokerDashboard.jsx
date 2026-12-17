import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, assetUrl } from '../lib/api.js'
import { useAuth } from '../context/AuthContext.jsx'
import PayModal from '../components/PayModal.jsx'
import TourPlayer from '../components/TourPlayer.jsx'
import { inr } from '../components/ListingCard.jsx'
import { Sparkle, Upload, Trophy, Camera, Play, Check, Close, Bolt, Building } from '../components/Icons.jsx'

const SAMPLE_PHOTOS = ['/images/flat-1.jpg', '/images/flat-2.jpg', '/images/flat-3.jpg', '/images/flat-4.jpg', '/images/flat-5.jpg', '/images/flat-6.jpg'].map(assetUrl)
const AMENITIES = ['Sofa', 'Fridge', 'AC', 'WiFi', 'WashingMachine', 'Bed', 'Wardrobe', 'Parking', 'Geyser', 'Kitchen', 'Mess', 'Balcony', 'Lift', 'CCTV', 'StudyTable', 'PowerBackup', 'ROWater']

const emptyForm = {
  title: '', listingType: 'FLAT', bhk: '1BHK', price: '', brokerage: '0', location: '',
  description: '', rooms: '', bathrooms: '', kitchen: true, furnished: true,
  amenities: [], colleges: [], images: [],
}

export default function BrokerDashboard() {
  const { isLoggedIn, setAuthOpen, user, notify } = useAuth()
  const [tab, setTab] = useState('import')
  const [message, setMessage] = useState('')
  const [parsing, setParsing] = useState(false)
  const [parsed, setParsed] = useState(null)
  const [form, setForm] = useState(emptyForm)
  const [colleges, setColleges] = useState([])
  const [mine, setMine] = useState([])
  const [stats, setStats] = useState(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [pay, setPay] = useState(null)
  const [payListing, setPayListing] = useState(null)
  const [tour, setTour] = useState(null)

  const loadMine = () => api.myListings().then(setMine).catch(() => {})
  const loadStats = () => api.brokerStats().then(setStats).catch(() => {})

  useEffect(() => {
    api.colleges().then(setColleges).catch(() => {})
  }, [])

  useEffect(() => {
    if (!isLoggedIn) return
    loadMine(); loadStats()
  }, [isLoggedIn])

  if (!isLoggedIn) {
    return (
      <div className="container section">
        <div className="card card-pad center" style={{ maxWidth: 520, margin: '0 auto' }}>
          <Building width={30} height={30} style={{ margin: '0 auto 12px', color: 'var(--brand)' }} />
          <h2 className="h3">Broker dashboard</h2>
          <p className="small muted" style={{ marginTop: 8 }}>
            Log in to post listings, import WhatsApp messages, add AI video tours and climb the leaderboard.
          </p>
          <button className="btn" style={{ marginTop: 18 }} onClick={() => setAuthOpen(true)}>Log in with OTP</button>
        </div>
      </div>
    )
  }

  async function parse() {
    if (!message.trim()) return
    setParsing(true); setError('')
    try {
      const res = await api.parseMessage(message)
      setParsed(res)
      setForm({
        title: res.title || '',
        listingType: res.listingType || 'FLAT',
        bhk: res.bhk || '',
        price: res.price ? String(res.price) : '',
        brokerage: String(res.brokerage ?? 0),
        location: res.location || '',
        description: res.description || message,
        rooms: res.rooms ?? '',
        bathrooms: res.bathrooms ?? '',
        kitchen: res.kitchen ?? true,
        furnished: res.furnished ?? false,
        amenities: res.amenities || [],
        colleges: res.colleges || [],
        images: [],
      })
      notify('Message parsed — review and publish', 'success')
    } catch (err) { setError(err.message) } finally { setParsing(false) }
  }

  async function publish(e) {
    e.preventDefault()
    setError(''); setBusy(true)
    try {
      await api.createListing({
        ...form,
        price: Number(form.price),
        brokerage: Number(form.brokerage || 0),
        rooms: form.rooms ? Number(form.rooms) : null,
        bathrooms: form.bathrooms ? Number(form.bathrooms) : null,
      })
      notify('Listing published', 'success')
      setForm(emptyForm); setMessage(''); setParsed(null); setTab('listings')
      loadMine(); loadStats()
    } catch (err) {
      setError(err.message)
      if (err.status === 402) notify('Pick up to 2 photos free — or buy the ₹20 photo pack.', 'error')
    } finally { setBusy(false) }
  }

  async function toggleSold(listing) {
    try {
      await api.markSold(listing.id, !listing.sold)
      notify(listing.sold ? 'Marked as available again' : 'Marked as sold — leaderboard updated', 'success')
      loadMine(); loadStats()
    } catch (err) { notify(err.message, 'error') }
  }

  async function remove(listing) {
    if (!confirm('Delete this listing permanently?')) return
    try {
      await api.deleteListing(listing.id)
      notify('Listing deleted', 'success')
      loadMine(); loadStats()
    } catch (err) { notify(err.message, 'error') }
  }

  const toggle = (key, value) => setForm((f) => ({
    ...f, [key]: f[key].includes(value) ? f[key].filter((x) => x !== value) : [...f[key], value],
  }))

  return (
    <div className="container section-sm">
      <div className="row-between wrap" style={{ marginBottom: 18 }}>
        <div>
          <span className="eyebrow">Broker dashboard</span>
          <h1 className="h2" style={{ marginTop: 6 }}>Hi {user?.name?.split(' ')[0]}</h1>
        </div>
        <Link to="/leaderboard" className="btn btn-ghost"><Trophy width={16} height={16} /> Leaderboard</Link>
      </div>

      {/* stats */}
      <div className="stats-strip" style={{ marginTop: 0, marginBottom: 22 }}>
        <div className="stat"><b>{stats?.rank ? '#' + stats.rank : '—'}</b><span>Leaderboard rank</span></div>
        <div className="stat"><b>{stats?.flatsSold ?? 0}</b><span>Flats sold</span></div>
        <div className="stat"><b>{stats?.activeListings ?? 0}</b><span>Active listings</span></div>
        <div className="stat"><b>{stats?.score ?? 0}</b><span>Season score</span></div>
      </div>

      <div className="row" style={{ gap: 8, marginBottom: 16 }}>
        <button className={'chip' + (tab === 'import' ? ' active' : '')} onClick={() => setTab('import')}>
          <Bolt width={14} height={14} /> Import message
        </button>
        <button className={'chip' + (tab === 'new' ? ' active' : '')} onClick={() => setTab('new')}>
          <Upload width={14} height={14} /> New listing
        </button>
        <button className={'chip' + (tab === 'listings' ? ' active' : '')} onClick={() => setTab('listings')}>
          <Building width={14} height={14} /> My listings ({mine.length})
        </button>
      </div>

      {tab === 'import' && (
        <div className="card card-pad stack" style={{ gap: 14 }}>
          <div className="row" style={{ gap: 9 }}>
            <div className="feature-icon" style={{ width: 34, height: 34, borderRadius: 10 }}><Sparkle width={17} height={17} /></div>
            <div>
              <b style={{ fontSize: 15 }}>Paste the message you already send in WhatsApp groups</b>
              <p className="tiny muted">AI extracts rent, BHK, amenities, bathrooms and the college — you just review.</p>
            </div>
          </div>
          <textarea
            className="textarea" rows={6} value={message} onChange={(e) => setMessage(e.target.value)}
            placeholder={`2BHK fully furnished flat near Thapar University, Patiala.\nRent ₹15,000/month, brokerage 8000. AC, fridge, sofa, wifi, washing machine, parking. 2 bathrooms, kitchen. Walking distance from campus gate. Call Raju 9876543210`}
          />
          <div className="row-between wrap">
            <span className="tiny muted">{message.length} characters · works with Hindi-mixed messages too</span>
            <button className="btn" onClick={parse} disabled={parsing || !message.trim()}>
              {parsing ? <><span className="spinner" /> Extracting…</> : <><Sparkle width={15} height={15} /> Extract listing details</>}
            </button>
          </div>
        </div>
      )}

      {(tab === 'import' && parsed) || tab === 'new' ? (
        <form className="card card-pad stack" style={{ gap: 14, marginTop: 16 }} onSubmit={publish}>
          <div className="row-between">
            <b style={{ fontSize: 15.5 }}>{tab === 'new' ? 'New listing' : 'Review extracted details'}</b>
            {parsed && <span className="badge">{Math.round((parsed.confidence || 0) * 100)}% confidence</span>}
          </div>

          <div className="field">
            <label>Title</label>
            <input className="input" required value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
          </div>

          <div className="row" style={{ gap: 10 }}>
            <div className="field grow">
              <label>Type</label>
              <select className="select" value={form.listingType} onChange={(e) => setForm({ ...form, listingType: e.target.value })}>
                <option value="FLAT">Flat</option><option value="PG">PG</option><option value="ROOM">Room</option>
              </select>
            </div>
            <div className="field grow">
              <label>Layout</label>
              <select className="select" value={form.bhk} onChange={(e) => setForm({ ...form, bhk: e.target.value })}>
                {['1BHK', '2BHK', '3BHK', 'Studio', ''].map((b) => <option key={b || 'none'} value={b}>{b || '—'}</option>)}
              </select>
            </div>
            <div className="field grow">
              <label>Rent (₹/month)</label>
              <input className="input" type="number" required value={form.price} onChange={(e) => setForm({ ...form, price: e.target.value })} />
            </div>
            <div className="field grow">
              <label>Brokerage (₹)</label>
              <input className="input" type="number" value={form.brokerage} onChange={(e) => setForm({ ...form, brokerage: e.target.value })} />
            </div>
          </div>

          <div className="row" style={{ gap: 10 }}>
            <div className="field grow">
              <label>Location</label>
              <input className="input" required value={form.location} onChange={(e) => setForm({ ...form, location: e.target.value })} />
            </div>
            <div className="field" style={{ width: 110 }}>
              <label>Rooms</label>
              <input className="input" type="number" value={form.rooms} onChange={(e) => setForm({ ...form, rooms: e.target.value })} />
            </div>
            <div className="field" style={{ width: 110 }}>
              <label>Bathrooms</label>
              <input className="input" type="number" value={form.bathrooms} onChange={(e) => setForm({ ...form, bathrooms: e.target.value })} />
            </div>
          </div>

          <div className="field">
            <label>Description</label>
            <textarea className="textarea" rows={3} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
          </div>

          <div className="filter-group" style={{ borderBottom: 'none', paddingBottom: 0 }}>
            <span className="filter-title">Amenities</span>
            <div className="row wrap" style={{ gap: 6 }}>
              {AMENITIES.map((a) => (
                <button type="button" key={a} className={'chip' + (form.amenities.includes(a) ? ' active' : '')}
                  onClick={() => toggle('amenities', a)}>{a}</button>
              ))}
            </div>
          </div>

          <div className="filter-group" style={{ borderBottom: 'none', paddingBottom: 0 }}>
            <span className="filter-title">Best for colleges</span>
            <div className="row wrap" style={{ gap: 6 }}>
              {colleges.map((c) => (
                <button type="button" key={c.id} className={'chip' + (form.colleges.includes(c.name) ? ' active' : '')}
                  onClick={() => toggle('colleges', c.name)}>{c.shortCode}</button>
              ))}
            </div>
          </div>

          <div className="filter-group" style={{ borderBottom: 'none', paddingBottom: 0 }}>
            <span className="filter-title">Photos {form.images.length > 2 && <span style={{ color: 'var(--accent)' }}>· needs ₹20 photo pack</span>}</span>
            <div className="row wrap" style={{ gap: 8 }}>
              {SAMPLE_PHOTOS.map((p) => (
                <div key={p} onClick={() => toggle('images', p)} style={{
                  position: 'relative', width: 86, height: 64, borderRadius: 10, overflow: 'hidden', cursor: 'pointer',
                  border: form.images.includes(p) ? '2.5px solid var(--brand)' : '1px solid var(--line)',
                }}>
                  <img src={p} alt="" style={{ width: '100%', height: '100%', objectFit: 'cover' }} />
                  {form.images.includes(p) && (
                    <span style={{
                      position: 'absolute', top: 3, right: 3, width: 17, height: 17, borderRadius: '50%',
                      background: 'var(--brand)', color: '#fff', display: 'grid', placeItems: 'center',
                    }}><Check width={11} height={11} /></span>
                  )}
                </div>
              ))}
              <button type="button" className="btn btn-ghost btn-sm" onClick={() => setPay('LISTING_PICTURES')}>
                <Camera width={14} height={14} /> Buy photo pack · ₹20
              </button>
            </div>
            <span className="hint">Demo uses sample photos. In production, uploads go to Cloudinary/S3.</span>
          </div>

          {error && <div className="small" style={{ color: 'var(--danger)' }}>{error}</div>}

          <button className="btn btn-lg" disabled={busy}>
            {busy ? <><span className="spinner" /> Publishing…</> : 'Publish listing'}
          </button>
        </form>
      ) : null}

      {tab === 'listings' && (
        <div className="stack" style={{ gap: 12, marginTop: 16 }}>
          {mine.length === 0 && <div className="card empty">No active listings yet. Use “Import message” to add one in seconds.</div>}
          {mine.map((l) => (
            <div className="card card-pad" key={l.id}>
              <div className="row-between wrap" style={{ gap: 14 }}>
                <div className="row" style={{ gap: 14, minWidth: 260 }}>
                  <img src={l.images?.[0] || SAMPLE_PHOTOS[0]} alt=""
                    style={{ width: 78, height: 62, objectFit: 'cover', borderRadius: 10 }} />
                  <div>
                    <div className="row" style={{ gap: 7, marginBottom: 3 }}>
                      <b style={{ fontSize: 14.5 }}>{l.title}</b>
                      {l.sold ? <span className="badge badge-gold">Sold</span> : <span className="badge">Live</span>}
                    </div>
                    <div className="tiny muted">{l.location} · {inr(l.price)}/mo · {l.views} views</div>
                  </div>
                </div>
                <div className="row wrap" style={{ gap: 6 }}>
                  <button className={'btn btn-sm ' + (l.sold ? 'btn-ghost' : '')} onClick={() => toggleSold(l)}>
                    {l.sold ? <><Close width={13} height={13} /> Mark unsold</> : <><Check width={13} height={13} /> Mark sold</>}
                  </button>
                  {!l.hasVideoTour && (
                    <button className="btn btn-ghost btn-sm"
                      onClick={() => { setPayListing(l.id); setPay('LISTING_VIDEO') }}>
                      <Play width={13} height={13} /> AI tour · ₹40
                    </button>
                  )}
                  {l.hasVideoTour && (
                    <button className="btn btn-ghost btn-sm" onClick={() => setTour(l)}>
                      <Play width={13} height={13} /> View tour
                    </button>
                  )}
                  <Link className="btn btn-ghost btn-sm" to={`/flats/${l.id}`}>Open</Link>
                  <button className="btn btn-danger btn-sm" onClick={() => remove(l)}>Delete</button>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      <PayModal
        open={!!pay} type={pay} listingId={payListing}
        onClose={() => { setPay(null); setPayListing(null) }}
        onSuccess={() => { loadMine(); loadStats() }}
      />
      <TourPlayer open={!!tour} onClose={() => setTour(null)} listingId={tour?.id} title={tour?.title} />
    </div>
  )
}
