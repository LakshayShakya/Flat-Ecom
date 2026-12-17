import { useEffect, useRef, useState } from 'react'
import { api } from '../lib/api.js'
import { useAuth } from '../context/AuthContext.jsx'
import { Lock, Chat } from './Icons.jsx'

export default function ChatBox({ listing, onUnlock }) {
  const { isLoggedIn, setAuthOpen, user } = useAuth()
  const [messages, setMessages] = useState([])
  const [text, setText] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const scrollRef = useRef(null)

  const unlocked = user?.contactUnlocked
  const isOwner = user && listing.brokerId === user.id

  useEffect(() => {
    if (!isLoggedIn || (!unlocked && !isOwner)) return
    let alive = true
    const load = async () => {
      try {
        const msgs = await api.chatThread(listing.id)
        if (alive) setMessages(msgs)
      } catch { /* ignore polling errors */ }
    }
    load()
    const t = setInterval(load, 5000)
    return () => { alive = false; clearInterval(t) }
  }, [listing.id, isLoggedIn, unlocked, isOwner])

  useEffect(() => {
    scrollRef.current?.scrollTo({ top: scrollRef.current.scrollHeight, behavior: 'smooth' })
  }, [messages.length])

  async function send(e) {
    e.preventDefault()
    if (!text.trim()) return
    setBusy(true); setError('')
    try {
      const msg = await api.sendChat(listing.id, text.trim())
      setMessages((m) => [...m, msg])
      setText('')
    } catch (err) {
      setError(err.message)
    } finally { setBusy(false) }
  }

  if (!isLoggedIn) {
    return (
      <div className="stack" style={{ gap: 10 }}>
        <div className="row small muted"><Lock width={15} height={15} /> Log in to message the broker</div>
        <button className="btn btn-block" onClick={() => setAuthOpen(true)}>Log in to chat</button>
      </div>
    )
  }

  if (!unlocked && !isOwner) {
    return (
      <div className="stack" style={{ gap: 10 }}>
        <div className="row small muted">
          <Lock width={15} height={15} /> Chat and phone number unlock together for ₹49
        </div>
        <button className="btn btn-block" onClick={onUnlock}>Unlock contacts to chat</button>
      </div>
    )
  }

  return (
    <div className="chat-box">
      <div className="chat-scroll" ref={scrollRef}>
        {messages.length === 0 && (
          <div className="empty" style={{ padding: '30px 10px' }}>
            <Chat width={22} height={22} style={{ margin: '0 auto 8px', color: 'var(--muted)' }} />
            <div className="small">Start the conversation about “{listing.title}”.</div>
          </div>
        )}
        {messages.map((m) => (
          <div key={m.id} className={'bubble ' + (m.senderId === user.id ? 'me' : 'them')}>
            {m.message}
          </div>
        ))}
      </div>
      {error && <div className="tiny" style={{ color: 'var(--danger)', marginTop: 6 }}>{error}</div>}
      <form className="row" style={{ gap: 8, marginTop: 10 }} onSubmit={send}>
        <input className="input" placeholder="Ask about rent, deposit, visiting hours…"
          value={text} onChange={(e) => setText(e.target.value)} maxLength={1000} />
        <button className="btn" disabled={busy || !text.trim()}>Send</button>
      </form>
    </div>
  )
}
