import { useEffect, useState } from 'react'
import { api } from '../lib/api.js'
import { useAuth } from '../context/AuthContext.jsx'
import Modal from '../components/Modal.jsx'
import { inr } from '../components/ListingCard.jsx'
import { Users, Phone, Pin, Plus } from '../components/Icons.jsx'

export default function Roommates() {
  const { isLoggedIn, setAuthOpen, notify, user } = useAuth()
  const [posts, setPosts] = useState([])
  const [colleges, setColleges] = useState([])
  const [college, setCollege] = useState('')
  const [open, setOpen] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [form, setForm] = useState({ title: '', description: '', college: '', location: '', budget: '', roommatesNeeded: 1, contactPhone: '' })

  const load = () => api.roommates(college).then(setPosts).catch(() => {})
  useEffect(() => { load() }, [college])
  useEffect(() => { api.colleges().then(setColleges).catch(() => {}) }, [])

  useEffect(() => {
    if (user?.phone) setForm((f) => ({ ...f, contactPhone: f.contactPhone || user.phone }))
  }, [user])

  async function submit(e) {
    e.preventDefault()
    if (!isLoggedIn) { setAuthOpen(true); return }
    setError(''); setBusy(true)
    try {
      await api.createRoommate({
        ...form,
        budget: form.budget ? Number(form.budget) : null,
        roommatesNeeded: Number(form.roommatesNeeded) || 1,
      })
      setOpen(false)
      setForm({ title: '', description: '', college: '', location: '', budget: '', roommatesNeeded: 1, contactPhone: user?.phone || '' })
      notify('Your roommate post is live', 'success')
      load()
    } catch (err) { setError(err.message) } finally { setBusy(false) }
  }

  return (
    <div className="container section-sm">
      <div className="row-between wrap" style={{ marginBottom: 20 }}>
        <div>
          <span className="eyebrow">Sharing</span>
          <h1 className="h2" style={{ marginTop: 6 }}>Find a flatmate</h1>
          <p className="small muted" style={{ marginTop: 6, maxWidth: 560 }}>
            Already have a flat or room? Post what you have, what you need, and split the rent.
            Posting is free for students.
          </p>
        </div>
        <div className="row">
          <select className="select" style={{ width: 210 }} value={college} onChange={(e) => setCollege(e.target.value)}>
            <option value="">All colleges</option>
            {colleges.map((c) => <option key={c.id} value={c.name}>{c.shortCode} · {c.name}</option>)}
          </select>
          <button className="btn" onClick={() => (isLoggedIn ? setOpen(true) : setAuthOpen(true))}>
            <Plus width={16} height={16} /> Post your need
          </button>
        </div>
      </div>

      <div className="listing-grid">
        {posts.map((p) => (
          <div className="card card-pad card-hover stack" key={p.id} style={{ gap: 10 }}>
            <div className="row-between" style={{ alignItems: 'flex-start' }}>
              <h3 className="listing-title" style={{ maxWidth: '72%' }}>{p.title}</h3>
              <span className="badge">{p.budget ? inr(p.budget) + '/each' : 'Flexible'}</span>
            </div>
            <p className="small" style={{ color: 'var(--ink-2)', lineHeight: 1.6 }}>{p.description}</p>
            <div className="row tiny muted wrap" style={{ gap: 10 }}>
              <span className="row" style={{ gap: 4 }}><Users width={13} height={13} /> {p.roommatesNeeded} needed</span>
              {p.location && <span className="row" style={{ gap: 4 }}><Pin width={13} height={13} /> {p.location}</span>}
            </div>
            {p.college && <span className="badge badge-neutral" style={{ alignSelf: 'flex-start' }}>{p.college}</span>}
            <div className="divider" style={{ margin: '8px 0 4px' }} />
            <div className="row-between">
              <span className="small mono">{isLoggedIn ? `+91 ${p.contactPhone}` : '+91 9X XXX XXXXX'}</span>
              {isLoggedIn ? (
                <a className="btn btn-sm" href={`tel:+91${p.contactPhone}`}><Phone width={14} height={14} /> Call</a>
              ) : (
                <button className="btn btn-sm" onClick={() => setAuthOpen(true)}>Log in to contact</button>
              )}
            </div>
          </div>
        ))}
        {posts.length === 0 && (
          <div className="card empty" style={{ gridColumn: '1 / -1' }}>
            <Users width={26} height={26} style={{ margin: '0 auto 10px', color: 'var(--muted)' }} />
            <div style={{ fontWeight: 600 }}>No roommate posts for this college yet</div>
            <p className="small" style={{ marginTop: 6 }}>Be the first — it takes 30 seconds.</p>
          </div>
        )}
      </div>

      <Modal open={open} onClose={() => setOpen(false)} title="Post a roommate requirement"
        subtitle="Tell students what you have and who you're looking for.">
        <form className="stack" onSubmit={submit} style={{ gap: 12 }}>
          <div className="field">
            <label>Title</label>
            <input className="input" required placeholder="2BHK near Thapar — need 1 more flatmate"
              value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
          </div>
          <div className="field">
            <label>Details</label>
            <textarea className="textarea" required placeholder="What's the flat like, rent split, your year/branch, preferences (veg, smoking, gender)…"
              value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
          </div>
          <div className="row" style={{ gap: 10 }}>
            <div className="field grow">
              <label>College</label>
              <select className="select" value={form.college} onChange={(e) => setForm({ ...form, college: e.target.value })}>
                <option value="">Select college</option>
                {colleges.map((c) => <option key={c.id} value={c.name}>{c.name}</option>)}
              </select>
            </div>
            <div className="field" style={{ width: 130 }}>
              <label>Budget/person</label>
              <input className="input" type="number" placeholder="5000" value={form.budget}
                onChange={(e) => setForm({ ...form, budget: e.target.value })} />
            </div>
          </div>
          <div className="row" style={{ gap: 10 }}>
            <div className="field grow">
              <label>Area / locality</label>
              <input className="input" placeholder="Urban Estate Phase 1" value={form.location}
                onChange={(e) => setForm({ ...form, location: e.target.value })} />
            </div>
            <div className="field" style={{ width: 130 }}>
              <label>Roommates needed</label>
              <input className="input" type="number" min="1" max="4" value={form.roommatesNeeded}
                onChange={(e) => setForm({ ...form, roommatesNeeded: e.target.value })} />
            </div>
          </div>
          <div className="field">
            <label>Contact number</label>
            <input className="input" required pattern="[6-9][0-9]{9}" placeholder="9876543210"
              value={form.contactPhone} onChange={(e) => setForm({ ...form, contactPhone: e.target.value.replace(/\D/g, '').slice(0, 10) })} />
          </div>
          {error && <div className="small" style={{ color: 'var(--danger)' }}>{error}</div>}
          <button className="btn btn-block" disabled={busy}>{busy ? 'Posting…' : 'Publish post'}</button>
        </form>
      </Modal>
    </div>
  )
}
