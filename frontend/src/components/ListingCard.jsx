import { Link } from 'react-router-dom'
import { Pin, Sparkle, Bed, Bath } from './Icons.jsx'
import { assetUrl } from '../lib/api.js'

export const inr = (n) => (n === null || n === undefined ? '—' : '₹' + Number(n).toLocaleString('en-IN'))

export default function ListingCard({ listing, score, reasons }) {
  const img = assetUrl(listing.images?.[0] || '/images/flat-1.jpg')
  return (
    <Link to={`/flats/${listing.id}`} className="card card-hover listing-card">
      <div className="listing-media">
        <img src={img} alt={listing.title} loading="lazy" />
        <div className="media-top">
          <div className="row" style={{ gap: 6 }}>
            <span className="badge badge-dark">{listing.listingType}</span>
            {listing.bhk && <span className="badge badge-dark">{listing.bhk}</span>}
          </div>
          {listing.hasVideoTour && <span className="badge badge-dark">▶ Tour</span>}
        </div>
        <div className="media-bottom">
          <div className="price-tag">
            {inr(listing.price)}<small>/mo</small>
          </div>
          {score !== undefined && score !== null && (
            <span className="score-pill"><Sparkle width={12} height={12} /> {Math.round(score)}% match</span>
          )}
        </div>
      </div>

      <div className="listing-body">
        <div className="row-between" style={{ alignItems: 'flex-start' }}>
          <h3 className="listing-title">{listing.title}</h3>
          {listing.brokerage === 0 && <span className="badge badge-accent" style={{ flexShrink: 0 }}>No brokerage</span>}
        </div>

        <div className="listing-meta">
          <Pin width={13} height={13} />
          <span>{listing.location}</span>
          {listing.distanceKm !== null && listing.distanceKm !== undefined && (
            <><span className="dot" /><span>{listing.distanceKm} km to campus</span></>
          )}
        </div>

        <div className="listing-meta">
          {listing.rooms ? <><Bed width={13} height={13} /><span>{listing.rooms} room{listing.rooms > 1 ? 's' : ''}</span></> : null}
          {listing.bathrooms ? <><span className="dot" /><Bath width={13} height={13} /><span>{listing.bathrooms} bath</span></> : null}
          {listing.brokerage > 0 && <><span className="dot" /><span>Brokerage {inr(listing.brokerage)}</span></>}
        </div>

        <div className="amenity-row">
          {(listing.amenities || []).slice(0, 4).map((a) => (
            <span className="amenity-pill" key={a}>{a}</span>
          ))}
          {(listing.amenities || []).length > 4 && (
            <span className="amenity-pill">+{listing.amenities.length - 4}</span>
          )}
        </div>

        {reasons && reasons.length > 0 && (
          <div className="small" style={{ color: 'var(--brand-700)', marginTop: 2 }}>
            ✦ {reasons.slice(0, 2).join(' · ')}
          </div>
        )}
      </div>
    </Link>
  )
}
