import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api, assetUrl } from '../lib/api.js'
import { useAuth } from '../context/AuthContext.jsx'
import ListingCard, { inr } from '../components/ListingCard.jsx'
import PayModal from '../components/PayModal.jsx'
import TourPlayer from '../components/TourPlayer.jsx'
import ChatBox from '../components/ChatBox.jsx'
import Modal from '../components/Modal.jsx'
import { Pin, Bed, Bath, Shield, Phone, Play, Lock, Sparkle, Check, Arrow, Building } from '../components/Icons.jsx'

export default function ListingDetail() {
  const { id } = useParams()
  const navigate = useNavigate()
  const { isLoggedIn, user, setAuthOpen, notify, refreshUser } = useAuth()
  const [listing, setListing] = useState(null)
  const [similar, setSimilar] = useState([])
  const [loading, setLoading] = useState(true)
  const [lightbox, setLightbox] = useState(null)
  const [pay, setPay] = useState(null) // CONTACT_UNLOCK | LISTING_VIDEO
  const [tour, setTour] = useState(false)

  useEffect(() => {
    setLoading(true)
    api.listing(id)
      .then((l) => {
        setListing(l)
        if (l.colleges?.[0]) {
          api.listings({ college: l.colleges[0], size: 4 })
            .then((res) => setSimilar(res.content.filter((x) => x.id !== l.id).slice(0, 3)))
            .catch(() => {})
        }
      })
      .catch(() => setListing(null))
      .finally(() => setLoading(false))
  }, [id])

  if (loading) {
    return (
      <div className="container section-sm stack" style={{ gap: 16 }}>
        <div className="skeleton" style={{ height: 420, borderRadius: 18 }} />
        <div className="skeleton" style={{ height: 26, width: '50%' }} />
        <div className="skeleton" style={{ height: 16, width: '30%' }} />
      </div>
    )
  }

  if (!listing) {
    return (
      <div className="container section">
        <div className="card empty">
          <h2 className="h3">Listing not found</h2>
          <p className="small" style={{ marginTop: 8 }}>It may have been removed or marked as sold.</p>
          <Link to="/flats" className="btn" style={{ marginTop: 16 }}>Back to listings</Link>
        </div>
      </div>
    )
  }

  const unlocked = !!user?.contactUnlocked
  const isMine = user && listing.brokerId === user.id
  const images = (listing.images?.length ? listing.images : ['/images/flat-1.jpg']).map(assetUrl)

  const unique = [...new Set(images)]
  const mosaic = unique.length >= 5
    ? [{ src: unique[0], cls: 'g-main' }, ...unique.slice(1, 5).map((src) => ({ src, cls: '' }))]
    : null

  return (
    <div className="container section-sm">
      <button className="btn btn-ghost btn-sm" onClick={() => navigate(-1)} style={{ marginBottom: 14 }}>
        ← Back
      </button>

      <div className="row-between wrap" style={{ marginBottom: 14, alignItems: 'flex-start' }}>
        <div>
          <div className="row wrap" style={{ gap: 7, marginBottom: 8 }}>
            <span className="badge">{listing.listingType}</span>
            {listing.bhk && <span className="badge badge-neutral">{listing.bhk}</span>}
            {listing.brokerage === 0 && <span className="badge badge-accent">No brokerage</span>}
            {listing.sold && <span className="badge badge-gold">Marked sold</span>}
            {listing.hasVideoTour && <span className="badge badge-neutral">AI tour</span>}
          </div>
          <h1 className="h2">{listing.title}</h1>
          <div className="row small muted" style={{ marginTop: 8 }}>
            <Pin width={14} height={14} /> {listing.location}
            {listing.distanceKm != null && <><span className="dot" /> {listing.distanceKm} km to campus</>}
            <span className="dot" /> {listing.views} views
          </div>
        </div>
        <div className="row" style={{ gap: 8 }}>
          {listing.hasVideoTour && (
            <button className="btn btn-ghost" onClick={() => setTour(true)}>
              <Play width={15} height={15} /> Watch tour
            </button>
          )}
          <button className="btn" onClick={() => setPay('CONTACT_UNLOCK')} disabled={unlocked && !isMine}>
            {unlocked ? <><Check width={15} height={15} /> Contacts unlocked</> : <><Lock width={15} height={15} /> Unlock contact · ₹49</>}
          </button>
        </div>
      </div>

      {mosaic ? (
        <div className="gallery" style={{ marginBottom: 26 }}>
          {mosaic.map((g, i) => (
            <img key={g.src} src={g.src} className={g.cls} alt={`${listing.title} photo ${i + 1}`}
              onClick={() => setLightbox(g.src)} loading={i > 1 ? 'lazy' : 'eager'} />
          ))}
        </div>
      ) : (
        <div className="gallery-simple" style={{ marginBottom: 26 }}>
          {unique.map((src, i) => (
            <img key={src} src={src} alt={`${listing.title} photo ${i + 1}`}
              style={{ height: unique.length === 1 ? 420 : 300 }}
              onClick={() => setLightbox(src)} />
          ))}
        </div>
      )}

      <div className="detail-grid">
        <div className="stack" style={{ gap: 26 }}>
          <section>
            <h2 className="h3" style={{ marginBottom: 12 }}>What this place offers</h2>
            <div className="fact-grid">
              <div className="fact"><span>Monthly rent</span><b>{inr(listing.price)}</b></div>
              <div className="fact"><span>Brokerage</span><b>{listing.brokerage ? inr(listing.brokerage) : 'None'}</b></div>
              {listing.bhk && <div className="fact"><span>Layout</span><b>{listing.bhk}</b></div>}
              {listing.rooms != null && <div className="fact"><span>Rooms</span><b>{listing.rooms}</b></div>}
              {listing.bathrooms != null && <div className="fact"><span>Bathrooms</span><b>{listing.bathrooms}</b></div>}
              <div className="fact"><span>Kitchen</span><b>{listing.kitchen ? 'Yes' : 'Shared / none'}</b></div>
              <div className="fact"><span>Furnishing</span><b>{listing.furnished ? 'Furnished' : 'Unfurnished'}</b></div>
            </div>
          </section>

          {listing.description && (
            <section>
              <h2 className="h3" style={{ marginBottom: 8 }}>About this home</h2>
              <p className="small" style={{ color: 'var(--ink-2)', lineHeight: 1.7 }}>{listing.description}</p>
            </section>
          )}

          <section>
            <h2 className="h3" style={{ marginBottom: 10 }}>Amenities</h2>
            <div className="row wrap" style={{ gap: 7 }}>
              {(listing.amenities || []).map((a) => (
                <span className="chip chip-static" key={a}><Check width={13} height={13} style={{ color: 'var(--brand)' }} /> {a}</span>
              ))}
              {(listing.amenities || []).length === 0 && <span className="small muted">No amenities listed.</span>}
            </div>
          </section>

          <section>
            <h2 className="h3" style={{ marginBottom: 10 }}>Best for</h2>
            <div className="row wrap" style={{ gap: 7 }}>
              {(listing.colleges || []).map((c) => (
                <Link key={c} to={`/flats?college=${encodeURIComponent(c)}`} className="chip">
                  <Building width={13} height={13} /> {c}
                </Link>
              ))}
              {(listing.colleges || []).length === 0 && <span className="small muted">Not tagged to a college yet.</span>}
            </div>
          </section>

          {listing.hasVideoTour && (
            <section className="card card-pad" style={{ background: 'linear-gradient(135deg,#f4faf6,#fff)' }}>
              <div className="row-between wrap">
                <div>
                  <div className="row" style={{ gap: 8 }}>
                    <Sparkle width={16} height={16} style={{ color: 'var(--brand)' }} />
                    <b style={{ fontSize: 14.5 }}>AI video tour available</b>
                  </div>
                  <p className="small muted" style={{ marginTop: 5 }}>
                    20-second narrated walkthrough generated from this listing's photos.
                  </p>
                </div>
                <button className="btn btn-sm" onClick={() => setTour(true)}><Play width={14} height={14} /> Play tour</button>
              </div>
            </section>
          )}

          <section>
            <h2 className="h3" style={{ marginBottom: 10 }}>Similar homes nearby</h2>
            <div className="listing-grid">
              {similar.map((l) => <ListingCard key={l.id} listing={l} />)}
              {similar.length === 0 && <p className="small muted">No similar listings yet.</p>}
            </div>
          </section>
        </div>

        {/* ---------------- sidebar ---------------- */}
        <aside className="stack" style={{ gap: 14 }}>
          <div className="card card-pad sidebar-card">
            <div className="row-between">
              <div>
                <div style={{ fontSize: 26, fontWeight: 800, letterSpacing: '-0.03em' }}>{inr(listing.price)}</div>
                <div className="tiny muted">per month{listing.brokerage ? ` · ${inr(listing.brokerage)} brokerage` : ' · no brokerage'}</div>
              </div>
              <div className="avatar" style={{ width: 42, height: 42, fontSize: 16 }}>
                {(listing.brokerName || 'B').slice(0, 1)}
              </div>
            </div>

            <div className="divider" />

            <div className="stack" style={{ gap: 4 }}>
              <div className="small" style={{ fontWeight: 650 }}>{listing.brokerName}</div>
              <div className="tiny muted">{isMine ? 'This is your listing' : 'Verified broker on FlatEcom'}</div>
              <div className="row" style={{ gap: 8, marginTop: 8 }}>
                <Phone width={15} height={15} style={{ color: unlocked ? 'var(--brand)' : 'var(--muted)' }} />
                <span className="mono" style={{ fontWeight: 650, letterSpacing: '0.02em' }}>
                  {unlocked || isMine ? `+91 ${listing.brokerPhone}` : '+91 ' + (listing.brokerPhone || '98XX XXXXX')}
                </span>
              </div>
            </div>

            <div className="stack" style={{ gap: 8, marginTop: 16 }}>
              {unlocked || isMine ? (
                <>
                  <a className="btn btn-block" href={`tel:+91${listing.brokerPhone}`}>
                    <Phone width={15} height={15} /> Call broker
                  </a>
                  <a className="btn btn-ghost btn-block"
                    href={`https://wa.me/91${listing.brokerPhone}?text=${encodeURIComponent(`Hi, I saw your listing on FlatEcom: ${listing.title} (${inr(listing.price)}/mo). Is it still available?`)}`}
                    target="_blank" rel="noreferrer">
                    WhatsApp about this flat
                  </a>
                </>
              ) : (
                <>
                  <div className="small muted" style={{ textAlign: 'center' }}>
                    Contact hidden · unlock all contacts for ₹49
                  </div>
                  <button className="btn btn-block btn-lg" onClick={() => setPay('CONTACT_UNLOCK')}>
                    <Lock width={15} height={15} /> Unlock contacts
                  </button>
                </>
              )}
              {!listing.hasVideoTour && isMine && (
                <button className="btn btn-ghost btn-block" onClick={() => setPay('LISTING_VIDEO')}>
                  <Sparkle width={15} height={15} /> Add AI tour · ₹40
                </button>
              )}
            </div>

            <div className="divider" />
            <div className="row small muted" style={{ gap: 7 }}>
              <Shield width={14} height={14} /> Never pay a deposit before visiting the flat.
            </div>
          </div>

          <div className="card card-pad">
            <h3 className="h3" style={{ fontSize: 16, marginBottom: 10 }}>Message the broker</h3>
            <ChatBox listing={listing} onUnlock={() => setPay('CONTACT_UNLOCK')} />
          </div>
        </aside>
      </div>

      <Modal open={!!lightbox} onClose={() => setLightbox(null)} wide title="Photo">
        {lightbox && <img src={lightbox} alt="" style={{ borderRadius: 12 }} />}
      </Modal>

      <PayModal
        open={!!pay} type={pay} listingId={listing.id}
        onClose={() => setPay(null)}
        onSuccess={async () => {
          await refreshUser()
          const fresh = await api.listing(id).catch(() => null)
          if (fresh) setListing(fresh)
          if (pay === 'LISTING_VIDEO') setTour(true)
        }}
      />

      <TourPlayer open={tour} onClose={() => setTour(false)} listingId={listing.id} title={listing.title} />
    </div>
  )
}
