import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../lib/api.js'
import { Trophy } from '../components/Icons.jsx'

export default function Leaderboard() {
  const [rows, setRows] = useState([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    api.leaderboard().then(setRows).catch(() => setRows([])).finally(() => setLoading(false))
  }, [])

  const top3 = rows.slice(0, 3)
  const rest = rows.slice(3)

  return (
    <div className="container section-sm">
      <div className="center" style={{ maxWidth: 620, margin: '0 auto 28px' }}>
        <span className="eyebrow">Season leaderboard</span>
        <h1 className="h2" style={{ margin: '8px 0 10px' }}>Brokers ranked by flats actually sold</h1>
        <p className="small muted">
          Brokers mark a flat as sold once it's gone. Sold counts build their score — so the
          inventory you browse stays current, and good brokers get recognised.
        </p>
      </div>

      {loading ? (
        <div className="skeleton" style={{ height: 240, borderRadius: 18 }} />
      ) : rows.length === 0 ? (
        <div className="card empty">No broker activity yet.</div>
      ) : (
        <>
          <div className="podium" style={{ marginBottom: 26 }}>
            {[top3[1], top3[0], top3[2]].filter(Boolean).map((b) => (
              <div key={b.brokerId} className={'podium-card' + (b.rank === 1 ? ' first' : '')}>
                <div className="medal">{b.rank === 1 ? '🥇' : b.rank === 2 ? '🥈' : '🥉'}</div>
                <div style={{ fontWeight: 700, marginTop: 8, fontSize: 16 }}>{b.brokerName}</div>
                <div className="tiny muted" style={{ marginTop: 2 }}>Rank #{b.rank}</div>
                <div className="row" style={{ justifyContent: 'center', gap: 8, marginTop: 12 }}>
                  <span className="badge">{b.flatsSold} sold</span>
                  <span className="badge badge-neutral">{b.activeListings} active</span>
                </div>
                <div className="tiny muted" style={{ marginTop: 10 }}>Score {b.score}</div>
              </div>
            ))}
          </div>

          <div className="card" style={{ overflow: 'hidden' }}>
            <table className="lb-table">
              <thead>
                <tr>
                  <th style={{ width: 70 }}>Rank</th>
                  <th>Broker / owner</th>
                  <th style={{ textAlign: 'right' }}>Flats sold</th>
                  <th style={{ textAlign: 'right' }}>Active listings</th>
                  <th style={{ textAlign: 'right' }}>Score</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((b) => (
                  <tr key={b.brokerId}>
                    <td><span className="badge badge-neutral">#{b.rank}</span></td>
                    <td style={{ fontWeight: 600 }}>{b.brokerName}</td>
                    <td style={{ textAlign: 'right' }} className="mono">{b.flatsSold}</td>
                    <td style={{ textAlign: 'right' }} className="mono">{b.activeListings}</td>
                    <td style={{ textAlign: 'right' }} className="mono"><b>{b.score}</b></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="card card-pad" style={{ marginTop: 18, background: '#fbf9f5' }}>
            <div className="row" style={{ gap: 9 }}>
              <Trophy width={17} height={17} style={{ color: 'var(--gold)' }} />
              <b style={{ fontSize: 14 }}>How scoring works</b>
            </div>
            <p className="small muted" style={{ marginTop: 8 }}>
              Score = 10 points per flat marked sold + up to 20 points for keeping a healthy set of active
              listings. Mark a flat sold when it's gone, and mark it unsold again if the deal falls through —
              the board recalculates instantly.
            </p>
            <Link to="/broker" className="btn btn-ghost btn-sm" style={{ marginTop: 12 }}>Go to broker dashboard</Link>
          </div>
        </>
      )}
    </div>
  )
}
