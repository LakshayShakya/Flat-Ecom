import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../lib/api.js'
import { useAuth } from '../context/AuthContext.jsx'
import PayModal from '../components/PayModal.jsx'
import { inr } from '../components/ListingCard.jsx'
import { Shield, Check, Lock } from '../components/Icons.jsx'

export default function Account() {
  const { user, isLoggedIn, setAuthOpen, logout } = useAuth()
  const [payments, setPayments] = useState([])
  const [open, setOpen] = useState(false)

  useEffect(() => {
    if (!isLoggedIn) return
    api.paymentHistory().then(setPayments).catch(() => {})
  }, [isLoggedIn])

  if (!isLoggedIn) {
    return (
      <div className="container section">
        <div className="card card-pad center" style={{ maxWidth: 460, margin: '0 auto' }}>
          <Lock width={26} height={26} style={{ margin: '0 auto 10px', color: 'var(--brand)' }} />
          <h2 className="h3">Log in to see your account</h2>
          <button className="btn" style={{ marginTop: 16 }} onClick={() => setAuthOpen(true)}>Log in with OTP</button>
        </div>
      </div>
    )
  }

  return (
    <div className="container section-sm">
      <h1 className="h2" style={{ marginBottom: 18 }}>My account</h1>
      <div className="detail-grid">
        <div className="stack" style={{ gap: 16 }}>
          <div className="card card-pad">
            <div className="row" style={{ gap: 14 }}>
              <div className="avatar" style={{ width: 52, height: 52, fontSize: 20 }}>{user?.name?.slice(0, 1).toUpperCase()}</div>
              <div>
                <div style={{ fontWeight: 700, fontSize: 17 }}>{user?.name}</div>
                <div className="small muted">+91 {user?.phone} · {user?.role}</div>
              </div>
              {user?.verified && <span className="badge" style={{ marginLeft: 'auto' }}><Shield width={12} height={12} /> Verified</span>}
            </div>
            <div className="divider" />
            <div className="fact-grid">
              <div className="fact"><span>Aadhaar</span><b>{user?.aadhaarMasked || 'Not added'}</b></div>
              <div className="fact"><span>Contacts</span><b>{user?.contactUnlocked ? 'Unlocked' : 'Locked'}</b></div>
              <div className="fact"><span>Member since</span><b>{new Date(user?.createdAt).toLocaleDateString('en-IN', { month: 'short', year: 'numeric' })}</b></div>
            </div>
            <div className="row" style={{ gap: 8, marginTop: 16 }}>
              <Link to="/broker" className="btn btn-ghost btn-sm">Broker dashboard</Link>
              <button className="btn btn-ghost btn-sm" onClick={logout}>Log out</button>
            </div>
          </div>

          <div className="card card-pad">
            <div className="row-between" style={{ marginBottom: 12 }}>
              <h3 className="h3" style={{ fontSize: 16 }}>Payments</h3>
              {!user?.contactUnlocked && (
                <button className="btn btn-sm" onClick={() => setOpen(true)}>Unlock contacts · ₹49</button>
              )}
            </div>
            {payments.length === 0 ? (
              <p className="small muted">No payments yet.</p>
            ) : (
              <table className="lb-table">
                <thead>
                  <tr><th>Type</th><th>Amount</th><th>Status</th><th style={{ textAlign: 'right' }}>Date</th></tr>
                </thead>
                <tbody>
                  {payments.map((p) => (
                    <tr key={p.id}>
                      <td>{p.type.replaceAll('_', ' ').toLowerCase()}</td>
                      <td className="mono">{inr(p.amount)}</td>
                      <td>
                        <span className={'badge ' + (p.status === 'COMPLETED' ? '' : 'badge-neutral')}>
                          {p.status === 'COMPLETED' && <Check width={11} height={11} />} {p.status}
                        </span>
                      </td>
                      <td style={{ textAlign: 'right' }} className="small muted">
                        {new Date(p.createdAt).toLocaleDateString('en-IN')}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        </div>

        <aside className="card card-pad stack" style={{ gap: 12 }}>
          <h3 className="h3" style={{ fontSize: 16 }}>Good to know</h3>
          <p className="small muted">
            Contact unlock is a one-time ₹49 payment on your account — it covers every listing, current
            and future, and includes in-app chat with brokers.
          </p>
          <div className="divider" />
          <p className="small muted">
            We only store the last 4 digits of your Aadhaar. Full numbers are never written to our database.
          </p>
          <div className="divider" />
          <p className="small muted">
            Never transfer a deposit before visiting a flat. Report suspicious listings and we'll remove them.
          </p>
        </aside>
      </div>

      <PayModal open={open} type="CONTACT_UNLOCK" onClose={() => setOpen(false)} onSuccess={() => api.paymentHistory().then(setPayments)} />
    </div>
  )
}
