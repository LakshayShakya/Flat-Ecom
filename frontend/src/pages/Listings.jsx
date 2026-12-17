import { useCallback, useEffect, useMemo, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { api } from '../lib/api.js'
import ListingCard, { inr } from '../components/ListingCard.jsx'
import { Sparkle, Search } from '../components/Icons.jsx'

const AMENITIES = ['WiFi', 'AC', 'Fridge', 'Sofa', 'WashingMachine', 'Parking', 'Kitchen', 'Geyser', 'Mess', 'PowerBackup', 'CCTV', 'Lift']
const TYPES = [{ v: '', l: 'All' }, { v: 'FLAT', l: 'Flat' }, { v: 'PG', l: 'PG' }, { v: 'ROOM', l: 'Room' }]
const BHKS = ['', '1BHK', '2BHK', '3BHK', 'Studio']

export default function Listings() {
  const [params, setParams] = useSearchParams()
  const [colleges, setColleges] = useState([])
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [aiMode, setAiMode] = useState(params.get('ai') === '1')
  const [aiData, setAiData] = useState(null)
  const [aiLoading, setAiLoading] = useState(false)
  const [amenities, setAmenities] = useState(params.getAll('amenities'))
  const [showFilters, setShowFilters] = useState(false)

  const filters = useMemo(() => ({
    college: params.get('college') || '',
    listingType: params.get('listingType') || '',
    bhk: params.get('bhk') || '',
    maxPrice: params.get('maxPrice') || '',
    minPrice: params.get('minPrice') || '',
    noBrokerage: params.get('noBrokerage') === 'true',
    furnished: params.get('furnished') === 'true',
    sortBy: params.get('sortBy') || 'relevance',
    page: Number(params.get('page') || 0),
  }), [params])

  useEffect(() => { api.colleges().then(setColleges).catch(() => {}) }, [])

  const update = useCallback((patch, resetPage = true) => {
    const next = new URLSearchParams(params)
    Object.entries(patch).forEach(([k, v]) => {
      if (v === '' || v === false || v === null || v === undefined) next.delete(k)
      else next.set(k, String(v))
    })
    if (resetPage) next.delete('page')
    setParams(next, { replace: true })
  }, [params, setParams])

  // standard search
  useEffect(() => {
    if (aiMode) return
    setLoading(true)
    api.listings({ ...filters, amenities, size: 9 })
      .then(setData)
      .catch(() => setData({ content: [], totalElements: 0, totalPages: 0, page: 0 }))
      .finally(() => setLoading(false))
  }, [filters, amenities, aiMode])

  // AI ranking
  const runAi = useCallback(() => {
    if (!filters.college) return
    setAiLoading(true)
    api.recommend({
      college: filters.college,
      budget: filters.maxPrice ? Number(filters.maxPrice) : null,
      listingType: filters.listingType || null,
      mustHaveAmenities: amenities,
      maxDistanceKm: null,
    }).then(setAiData).catch(() => setAiData({ items: [], explanation: 'Could not load recommendations.' }))
      .finally(() => setAiLoading(false))
  }, [filters.college, filters.maxPrice, filters.listingType, amenities])

  useEffect(() => { if (aiMode) runAi() }, [aiMode, runAi])

  const total = aiMode ? aiData?.items?.length ?? 0 : data?.totalElements ?? 0

  return (
    <div className="section-sm">
      <div className="container">
        <div className="row-between wrap" style={{ marginBottom: 18 }}>
          <div>
            <h1 className="h2">{aiMode ? 'AI picks for you' : 'Flats, PGs & rooms'}</h1>
            <p className="small muted" style={{ marginTop: 4 }}>
              {loading || aiLoading ? 'Searching…' : `${total} ${total === 1 ? 'home' : 'homes'} available`}
              {filters.college ? ` near ${filters.college}` : ''}
            </p>
          </div>
          <div className="row">
            <button className="btn btn-ghost btn-sm filters-toggle" onClick={() => setShowFilters((v) => !v)}>
              {showFilters ? 'Hide filters' : 'Filters'}
            </button>
            <button
              className={'chip' + (aiMode ? ' active' : '')}
              onClick={() => {
                const next = !aiMode
                setAiMode(next)
                update({ ai: next ? '1' : '' }, false)
                if (next && !filters.college) document.getElementById('college-select')?.focus()
              }}
            >
              <Sparkle width={14} height={14} /> AI match
            </button>
            <select className="select" style={{ width: 170 }} value={filters.sortBy}
              onChange={(e) => update({ sortBy: e.target.value })} disabled={aiMode}>
              <option value="relevance">Newest first</option>
              <option value="price_asc">Price: low to high</option>
              <option value="price_desc">Price: high to low</option>
            </select>
          </div>
        </div>

        <div className="layout-split">
          {/* ---------------- filters ---------------- */}
          <aside className={'card card-pad filters' + (showFilters ? ' open' : '')}>
            <div className="row-between">
              <h3 className="h3" style={{ fontSize: 16 }}>Filters</h3>
              <button className="btn btn-ghost btn-sm" onClick={() => { setParams(new URLSearchParams()); setAmenities([]) }}>
                Reset
              </button>
            </div>

            <div className="filter-group">
              <span className="filter-title">College</span>
              <select id="college-select" className="select" value={filters.college}
                onChange={(e) => update({ college: e.target.value })}>
                <option value="">Any college</option>
                {colleges.map((c) => <option key={c.id} value={c.name}>{c.shortCode} · {c.name}</option>)}
              </select>
              {aiMode && !filters.college && (
                <span className="tiny" style={{ color: 'var(--accent)' }}>Pick a college to run AI matching</span>
              )}
            </div>

            <div className="filter-group">
              <span className="filter-title">Property type</span>
              <div className="row wrap" style={{ gap: 6 }}>
                {TYPES.map((t) => (
                  <button key={t.v} className={'chip' + (filters.listingType === t.v ? ' active' : '')}
                    onClick={() => update({ listingType: t.v })}>{t.l}</button>
                ))}
              </div>
            </div>

            <div className="filter-group">
              <span className="filter-title">Layout</span>
              <div className="row wrap" style={{ gap: 6 }}>
                {BHKS.map((b) => (
                  <button key={b || 'any'} className={'chip' + (filters.bhk === b ? ' active' : '')}
                    onClick={() => update({ bhk: b })}>{b || 'Any'}</button>
                ))}
              </div>
            </div>

            <div className="filter-group">
              <span className="filter-title">Monthly rent</span>
              <div className="range-row">
                <input className="input" type="number" placeholder="Min" value={filters.minPrice}
                  onChange={(e) => update({ minPrice: e.target.value }, false)} style={{ padding: '8px 10px' }} />
                <span className="muted small">to</span>
                <input className="input" type="number" placeholder="Max" value={filters.maxPrice}
                  onChange={(e) => update({ maxPrice: e.target.value }, false)} style={{ padding: '8px 10px' }} />
              </div>
              <div className="row wrap" style={{ gap: 6 }}>
                {[6000, 10000, 15000, 25000].map((p) => (
                  <button key={p} className={'chip' + (filters.maxPrice === String(p) ? ' active' : '')}
                    onClick={() => update({ maxPrice: p })}>Under {inr(p)}</button>
                ))}
              </div>
            </div>

            <div className="filter-group">
              <span className="filter-title">Amenities</span>
              <div className="row wrap" style={{ gap: 6 }}>
                {AMENITIES.map((a) => (
                  <button key={a}
                    className={'chip' + (amenities.includes(a) ? ' active' : '')}
                    onClick={() => setAmenities((prev) => prev.includes(a) ? prev.filter((x) => x !== a) : [...prev, a])}>
                    {a}
                  </button>
                ))}
              </div>
            </div>

            <div className="filter-group">
              <label className="check">
                <input type="checkbox" checked={filters.noBrokerage}
                  onChange={(e) => update({ noBrokerage: e.target.checked })} />
                No brokerage only
              </label>
              <label className="check">
                <input type="checkbox" checked={filters.furnished}
                  onChange={(e) => update({ furnished: e.target.checked })} />
                Furnished only
              </label>
            </div>
          </aside>

          {/* ---------------- results ---------------- */}
          <main className="stack" style={{ gap: 18 }}>
            {aiMode && (
              <div className="card card-pad" style={{ background: 'linear-gradient(180deg,#f2f9f4,#fff)', borderColor: '#cfe5d8' }}>
                <div className="row" style={{ gap: 9, marginBottom: 6 }}>
                  <Sparkle width={17} height={17} style={{ color: 'var(--brand)' }} />
                  <b style={{ fontSize: 14.5 }}>How we ranked these</b>
                </div>
                <p className="small" style={{ color: 'var(--ink-2)' }}>
                  {aiLoading ? 'Scoring listings on distance, budget fit, amenities and freshness…' : aiData?.explanation}
                </p>
              </div>
            )}

            {(loading || aiLoading) && (
              <div className="listing-grid">
                {Array.from({ length: 6 }).map((_, i) => (
                  <div className="card" key={i} style={{ overflow: 'hidden' }}>
                    <div className="skeleton" style={{ aspectRatio: '4/3' }} />
                    <div style={{ padding: 16 }} className="stack">
                      <div className="skeleton" style={{ height: 15, width: '75%' }} />
                      <div className="skeleton" style={{ height: 12, width: '50%' }} />
                    </div>
                  </div>
                ))}
              </div>
            )}

            {!loading && !aiLoading && (
              aiMode ? (
                aiData?.items?.length ? (
                  <div className="listing-grid">
                    {aiData.items.map((s) => (
                      <ListingCard key={s.listing.id} listing={s.listing} score={s.score} reasons={s.reasons} />
                    ))}
                  </div>
                ) : (
                  <div className="card empty">
                    <Search width={26} height={26} style={{ margin: '0 auto 10px', color: 'var(--muted)' }} />
                    <div style={{ fontWeight: 600 }}>Select a college to see AI matches</div>
                    <p className="small" style={{ marginTop: 6 }}>We rank every listing against your campus, budget and must-have amenities.</p>
                  </div>
                )
              ) : data?.content?.length ? (
                <>
                  <div className="listing-grid">
                    {data.content.map((l) => <ListingCard key={l.id} listing={l} />)}
                  </div>
                  {data.totalPages > 1 && (
                    <div className="row" style={{ justifyContent: 'center', marginTop: 6 }}>
                      <button className="btn btn-ghost btn-sm" disabled={data.page === 0}
                        onClick={() => update({ page: data.page - 1 }, false)}>Previous</button>
                      {Array.from({ length: data.totalPages }).map((_, i) => (
                        <button key={i}
                          className={'chip' + (i === data.page ? ' active' : '')}
                          style={{ minWidth: 38, justifyContent: 'center' }}
                          onClick={() => update({ page: i }, false)}>{i + 1}</button>
                      ))}
                      <button className="btn btn-ghost btn-sm" disabled={data.page >= data.totalPages - 1}
                        onClick={() => update({ page: data.page + 1 }, false)}>Next</button>
                    </div>
                  )}
                </>
              ) : (
                <div className="card empty">
                  <Search width={26} height={26} style={{ margin: '0 auto 10px', color: 'var(--muted)' }} />
                  <div style={{ fontWeight: 600 }}>No homes match those filters</div>
                  <p className="small" style={{ marginTop: 6 }}>Try raising the rent cap, clearing a college filter, or switching to AI match.</p>
                  <button className="btn btn-ghost btn-sm" style={{ marginTop: 14 }}
                    onClick={() => { setParams(new URLSearchParams()); setAmenities([]) }}>Reset filters</button>
                </div>
              )
            )}
          </main>
        </div>
      </div>
    </div>
  )
}
