import { useState } from 'react'
import { Link, NavLink, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext.jsx'
import { Menu, Close } from './Icons.jsx'

const links = [
  { to: '/flats', label: 'Find a flat' },
  { to: '/roommates', label: 'Roommates' },
  { to: '/leaderboard', label: 'Broker leaderboard' },
  { to: '/broker', label: 'For brokers' },
]

export default function Header() {
  const { isLoggedIn, user, setAuthOpen, logout } = useAuth()
  const [open, setOpen] = useState(false)
  const [menu, setMenu] = useState(false)
  const navigate = useNavigate()

  return (
    <header className="header">
      <div className="container header-inner">
        <Link to="/" className="logo" onClick={() => setOpen(false)}>
          <span className="logo-mark">FE</span>
          FlatEcom
        </Link>

        <nav className="nav">
          {links.map((l) => (
            <NavLink key={l.to} to={l.to} className={({ isActive }) => (isActive ? 'active' : '')}>
              {l.label}
            </NavLink>
          ))}
        </nav>

        <div className="header-actions">
          {!isLoggedIn ? (
            <>
              <button className="btn btn-ghost btn-sm" onClick={() => setAuthOpen(true)}>Log in</button>
              <button className="btn btn-sm" onClick={() => setAuthOpen(true)}>Get started</button>
            </>
          ) : (
            <div style={{ position: 'relative' }}>
              <button
                className="avatar"
                onClick={() => setMenu((m) => !m)}
                title={user?.name}
                aria-label="Account menu"
              >
                {(user?.name || 'S').slice(0, 1).toUpperCase()}
              </button>
              {menu && (
                <div
                  className="card"
                  style={{ position: 'absolute', right: 0, top: 44, width: 210, padding: 8, zIndex: 60 }}
                  onMouseLeave={() => setMenu(false)}
                >
                  <div style={{ padding: '8px 10px 10px' }}>
                    <div style={{ fontWeight: 650, fontSize: 14 }}>{user?.name}</div>
                    <div className="tiny muted">+91 {user?.phone} · {user?.role}</div>
                  </div>
                  {[
                    { label: 'My account', to: '/account' },
                    { label: 'Broker dashboard', to: '/broker' },
                  ].map((i) => (
                    <button
                      key={i.to}
                      className="btn btn-ghost btn-sm btn-block"
                      style={{ justifyContent: 'flex-start', border: 'none', marginBottom: 2 }}
                      onClick={() => { setMenu(false); navigate(i.to) }}
                    >
                      {i.label}
                    </button>
                  ))}
                  <button
                    className="btn btn-ghost btn-sm btn-block"
                    style={{ justifyContent: 'flex-start', border: 'none', color: 'var(--danger)' }}
                    onClick={() => { setMenu(false); logout(); navigate('/') }}
                  >
                    Log out
                  </button>
                </div>
              )}
            </div>
          )}
          <button className="icon-btn burger" onClick={() => setOpen((o) => !o)} aria-label="Menu">
            {open ? <Close /> : <Menu />}
          </button>
        </div>
      </div>

      {open && (
        <div className="container" style={{ paddingBottom: 16 }}>
          <div className="stack">
            {links.map((l) => (
              <Link key={l.to} to={l.to} onClick={() => setOpen(false)} style={{ padding: '8px 2px', fontWeight: 600 }}>
                {l.label}
              </Link>
            ))}
          </div>
        </div>
      )}
    </header>
  )
}
