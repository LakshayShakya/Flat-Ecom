import { Link } from 'react-router-dom'

export default function Footer() {
  return (
    <footer style={{ borderTop: '1px solid var(--line)', background: '#fff', marginTop: 40 }}>
      <div className="container" style={{ padding: '40px 22px 28px' }}>
        <div className="footer-grid">
          <div>
            <div className="logo" style={{ marginBottom: 10 }}>
              <span className="logo-mark">FE</span> FlatEcom
            </div>
            <p className="small muted" style={{ maxWidth: 280 }}>
              Verified flats, PGs and rooms near your college — with AI matching, direct broker
              contacts and virtual tours. Built for students in Punjab &amp; Tricity.
            </p>
          </div>
          <div className="stack" style={{ gap: 8 }}>
            <div className="tiny" style={{ fontWeight: 750, letterSpacing: '0.1em', textTransform: 'uppercase', color: 'var(--ink-2)' }}>Students</div>
            <Link className="small muted" to="/flats">Browse flats</Link>
            <Link className="small muted" to="/roommates">Find a roommate</Link>
            <Link className="small muted" to="/flats?ai=1">AI recommendations</Link>
          </div>
          <div className="stack" style={{ gap: 8 }}>
            <div className="tiny" style={{ fontWeight: 750, letterSpacing: '0.1em', textTransform: 'uppercase', color: 'var(--ink-2)' }}>Brokers</div>
            <Link className="small muted" to="/broker">Post a listing</Link>
            <Link className="small muted" to="/broker">Import WhatsApp message</Link>
            <Link className="small muted" to="/leaderboard">Leaderboard</Link>
          </div>
          <div className="stack" style={{ gap: 8 }}>
            <div className="tiny" style={{ fontWeight: 750, letterSpacing: '0.1em', textTransform: 'uppercase', color: 'var(--ink-2)' }}>Pricing</div>
            <span className="small muted">Contact unlock · ₹49</span>
            <span className="small muted">Photo pack · ₹20</span>
            <span className="small muted">AI video tour · ₹40</span>
          </div>
        </div>
        <div className="row-between wrap" style={{ borderTop: '1px solid var(--line)', marginTop: 26, paddingTop: 18 }}>
          <span className="tiny muted">© {new Date().getFullYear()} FlatEcom. Demo build — payments run in sandbox mode.</span>
          <span className="tiny muted">Made for students · Patiala, Punjab</span>
        </div>
      </div>
    </footer>
  )
}
