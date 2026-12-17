import { useEffect, useRef, useState } from 'react'
import Modal from './Modal.jsx'
import { api } from '../lib/api.js'
import { useAuth } from '../context/AuthContext.jsx'
import { Phone, Shield } from './Icons.jsx'

export default function AuthModal() {
  const { authOpen, setAuthOpen, login, notify } = useAuth()
  const [step, setStep] = useState('phone')
  const [phone, setPhone] = useState('')
  const [devOtp, setDevOtp] = useState(null)
  const [digits, setDigits] = useState(['', '', '', '', '', ''])
  const [name, setName] = useState('')
  const [role, setRole] = useState('STUDENT')
  const [aadhaar, setAadhaar] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [seconds, setSeconds] = useState(0)
  const inputs = useRef([])

  useEffect(() => {
    if (!authOpen) {
      setStep('phone'); setPhone(''); setDigits(['', '', '', '', '', '']); setError(''); setDevOtp(null); setSeconds(0)
    }
  }, [authOpen])

  useEffect(() => {
    if (seconds <= 0) return
    const t = setTimeout(() => setSeconds((s) => s - 1), 1000)
    return () => clearTimeout(t)
  }, [seconds])

  async function sendOtp(e) {
    e?.preventDefault()
    setError('')
    if (!/^[6-9]\d{9}$/.test(phone)) { setError('Enter a valid 10-digit mobile number'); return }
    setBusy(true)
    try {
      const res = await api.sendOtp(phone)
      setDevOtp(res.devOtp)
      setStep('otp')
      setSeconds(30)
      setTimeout(() => inputs.current[0]?.focus(), 60)
      notify(res.message, 'success')
    } catch (err) {
      setError(err.message)
    } finally { setBusy(false) }
  }

  function setDigit(i, v) {
    const clean = v.replace(/\D/g, '').slice(-1)
    const next = [...digits]
    next[i] = clean
    setDigits(next)
    if (clean && i < 5) inputs.current[i + 1]?.focus()
  }

  function onPaste(e) {
    const text = e.clipboardData.getData('text').replace(/\D/g, '').slice(0, 6)
    if (!text) return
    e.preventDefault()
    const next = text.split('')
    while (next.length < 6) next.push('')
    setDigits(next)
    inputs.current[Math.min(text.length, 5)]?.focus()
  }

  async function verify(e) {
    e?.preventDefault()
    setError('')
    const otp = digits.join('')
    if (otp.length !== 6) { setError('Enter the 6-digit OTP'); return }
    setBusy(true)
    try {
      const auth = await api.verifyOtp({ phone, otp, name: name || undefined, role, aadhaar: aadhaar || undefined })
      login(auth)
      notify(`Welcome${auth.user?.name ? ', ' + auth.user.name.split(' ')[0] : ''}!`, 'success')
    } catch (err) {
      setError(err.message)
      setDigits(['', '', '', '', '', ''])
      inputs.current[0]?.focus()
    } finally { setBusy(false) }
  }

  return (
    <Modal
      open={authOpen}
      onClose={() => setAuthOpen(false)}
      title={step === 'phone' ? 'Log in or sign up' : 'Verify your number'}
      subtitle={step === 'phone'
        ? 'One number, no password. Students, owners and brokers all use the same login.'
        : `We sent a 6-digit code to +91 ${phone}`}
    >
      {step === 'phone' ? (
        <form className="stack" onSubmit={sendOtp} style={{ gap: 14 }}>
          <div className="field">
            <label>Mobile number</label>
            <div className="row" style={{ gap: 8 }}>
              <span className="input" style={{ width: 66, textAlign: 'center', fontWeight: 600, background: '#faf8f3' }}>+91</span>
              <input
                className="input" inputMode="numeric" autoFocus placeholder="98765 43210"
                value={phone}
                onChange={(e) => setPhone(e.target.value.replace(/\D/g, '').slice(0, 10))}
              />
            </div>
            <span className="hint">Used for OTP verification and broker contact sharing.</span>
          </div>
          {error && <div className="small" style={{ color: 'var(--danger)' }}>{error}</div>}
          <button className="btn btn-lg btn-block" disabled={busy}>
            {busy ? <span className="spinner" /> : <Phone width={16} height={16} />} Send OTP
          </button>
          <p className="tiny muted center">
            By continuing you agree that listings and contacts you unlock are for personal use only.
          </p>
        </form>
      ) : (
        <form className="stack" onSubmit={verify} style={{ gap: 14 }}>
          <div className="otp-row">
            {digits.map((d, i) => (
              <input
                key={i} ref={(el) => (inputs.current[i] = el)} value={d} inputMode="numeric"
                onChange={(e) => setDigit(i, e.target.value)}
                onPaste={onPaste}
                onKeyDown={(e) => {
                  if (e.key === 'Backspace' && !digits[i] && i > 0) inputs.current[i - 1]?.focus()
                }}
              />
            ))}
          </div>

          {devOtp && (
            <div className="row" style={{ background: 'var(--brand-soft)', padding: '9px 12px', borderRadius: 10 }}>
              <Shield width={16} height={16} style={{ color: 'var(--brand)' }} />
              <span className="small" style={{ color: 'var(--brand-700)' }}>
                Sandbox mode — your OTP is <b className="mono">{devOtp}</b>
              </span>
            </div>
          )}

          <div className="row" style={{ gap: 10 }}>
            <div className="field grow">
              <label>Your name (optional)</label>
              <input className="input" placeholder="Aditya Sharma" value={name} onChange={(e) => setName(e.target.value)} />
            </div>
            <div className="field" style={{ width: 132 }}>
              <label>I am a</label>
              <select className="select" value={role} onChange={(e) => setRole(e.target.value)}>
                <option value="STUDENT">Student</option>
                <option value="BROKER">Broker</option>
                <option value="OWNER">Owner</option>
              </select>
            </div>
          </div>

          <div className="field">
            <label>Aadhaar (optional)</label>
            <input
              className="input" inputMode="numeric" placeholder="XXXX XXXX 1234"
              value={aadhaar} onChange={(e) => setAadhaar(e.target.value.replace(/\D/g, '').slice(0, 12))}
            />
            <span className="hint">Only the last 4 digits are stored. Full Aadhaar is never saved.</span>
          </div>

          {error && <div className="small" style={{ color: 'var(--danger)' }}>{error}</div>}

          <button className="btn btn-lg btn-block" disabled={busy}>
            {busy ? <span className="spinner" /> : null} Verify &amp; continue
          </button>
          <div className="row-between">
            <button type="button" className="btn btn-ghost btn-sm" onClick={() => setStep('phone')}>Change number</button>
            <button
              type="button" className="btn btn-ghost btn-sm" disabled={seconds > 0 || busy}
              onClick={() => sendOtp()}
            >
              {seconds > 0 ? `Resend in ${seconds}s` : 'Resend OTP'}
            </button>
          </div>
        </form>
      )}
    </Modal>
  )
}
