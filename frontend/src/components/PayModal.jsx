import { useState } from 'react'
import Modal from './Modal.jsx'
import { api } from '../lib/api.js'
import { useAuth } from '../context/AuthContext.jsx'
import { Shield, Lock } from './Icons.jsx'
import { inr } from './ListingCard.jsx'

const COPY = {
  CONTACT_UNLOCK: {
    title: 'Unlock all broker contacts',
    line: 'One payment unlocks every phone number, WhatsApp link and in-app chat on FlatEcom — forever.',
    bullets: ['All current and future listings', 'Direct call + in-app chat', 'No per-listing charges'],
  },
  LISTING_PICTURES: {
    title: 'Photo pack for this listing',
    line: 'Upload up to 10 photos instead of the free 2. Listings with 6+ photos get ~3x more enquiries.',
    bullets: ['10 photos allowed', 'Better ranking in search', 'Pay once per listing'],
  },
  LISTING_VIDEO: {
    title: 'AI video tour for this listing',
    line: 'We turn your photos into a 20-second narrated walkthrough with motion, captions and a shareable link.',
    bullets: ['Auto-generated from your photos', 'Shareable on WhatsApp status', 'Downloadable as video'],
  },
}

export default function PayModal({ open, onClose, type, listingId, onSuccess }) {
  const { isLoggedIn, setAuthOpen, notify, refreshUser } = useAuth()
  const [stage, setStage] = useState('review') // review | paying | done
  const [order, setOrder] = useState(null)
  const [error, setError] = useState('')
  const copy = COPY[type] || COPY.CONTACT_UNLOCK

  const amount = type === 'CONTACT_UNLOCK' ? 49 : type === 'LISTING_PICTURES' ? 20 : 40

  async function start() {
    setError('')
    if (!isLoggedIn) { onClose(); setAuthOpen(true); return }
    setStage('paying')
    try {
      const o = await api.createOrder(type, listingId)
      setOrder(o)
      // Sandbox: mimic the Razorpay checkout round-trip, then verify server-side.
      setTimeout(async () => {
        try {
          const paymentId = o.mockPaymentId || 'mockpay_demo'
          await api.verifyPayment({ orderId: o.orderId, razorpayPaymentId: paymentId, signature: 'sandbox' })
          setStage('done')
          await refreshUser()
          notify('Payment successful — access unlocked', 'success')
          onSuccess?.()
        } catch (err) {
          setError(err.message)
          setStage('review')
        }
      }, 1400)
    } catch (err) {
      setError(err.message)
      setStage('review')
    }
  }

  return (
    <Modal open={open} onClose={() => { if (stage !== 'paying') { onClose(); setStage('review') } }}
      title={stage === 'done' ? 'Payment successful' : copy.title}
      subtitle={stage === 'done' ? 'Your access is active immediately.' : 'Secure checkout · UPI, cards, netbanking'}>
      {stage === 'done' ? (
        <div className="stack" style={{ gap: 16 }}>
          <div className="center" style={{ padding: '10px 0' }}>
            <div style={{
              width: 62, height: 62, borderRadius: '50%', background: 'var(--brand-soft)',
              display: 'grid', placeItems: 'center', margin: '0 auto 12px', color: 'var(--brand)', fontSize: 26,
            }}>✓</div>
            <p className="small muted">Receipt saved in My account → Payments.</p>
          </div>
          <button className="btn btn-block" onClick={() => { onClose(); setStage('review') }}>Done</button>
        </div>
      ) : (
        <div className="stack" style={{ gap: 16 }}>
          <p className="small muted">{copy.line}</p>
          <div className="card" style={{ padding: 14, background: '#fbf9f5' }}>
            <div className="stack" style={{ gap: 7 }}>
              {copy.bullets.map((b) => (
                <div className="row small" key={b}>
                  <span style={{ color: 'var(--brand)', fontWeight: 700 }}>✓</span> {b}
                </div>
              ))}
            </div>
          </div>

          <div className="row-between" style={{ fontSize: 15 }}>
            <span className="muted">Total payable</span>
            <b style={{ fontSize: 22, letterSpacing: '-0.02em' }}>{inr(amount)}</b>
          </div>

          {error && <div className="small" style={{ color: 'var(--danger)' }}>{error}</div>}

          <button className="btn btn-lg btn-block" onClick={start} disabled={stage === 'paying'}>
            {stage === 'paying' ? <><span className="spinner" /> Contacting payment gateway…</> : <><Lock width={16} height={16} /> Pay {inr(amount)} securely</>}
          </button>
          <div className="row tiny muted" style={{ justifyContent: 'center' }}>
            <Shield width={13} height={13} /> Sandbox mode — Razorpay keys are configured via env vars in production
          </div>
        </div>
      )}
    </Modal>
  )
}
