import { useEffect, useRef, useState } from 'react'
import Modal from './Modal.jsx'
import { api, assetUrl } from '../lib/api.js'
import { Play, Close } from './Icons.jsx'

/** Plays the AI tour manifest. Optionally records it to a downloadable .webm. */
export default function TourPlayer({ open, onClose, listingId, title }) {
  const [manifest, setManifest] = useState(null)
  const [error, setError] = useState('')
  const [index, setIndex] = useState(0)
  const [playing, setPlaying] = useState(true)
  const [recording, setRecording] = useState(false)
  const [downloadUrl, setDownloadUrl] = useState(null)
  const imgRef = useRef(null)
  const timer = useRef(null)
  const recorder = useRef(null)
  const canvasRef = useRef(null)

  useEffect(() => {
    if (!open || !listingId) return
    setManifest(null); setError(''); setIndex(0); setPlaying(true); setDownloadUrl(null)
    api.tour(listingId).then(setManifest).catch((e) => setError(e.message))
  }, [open, listingId])

  // advance frames
  useEffect(() => {
    if (!manifest || !playing) return
    const frame = manifest.frames[index]
    timer.current = setTimeout(() => {
      setIndex((i) => (i + 1) % manifest.frames.length)
    }, frame.durationMs)
    return () => clearTimeout(timer.current)
  }, [manifest, index, playing])

  // ken-burns motion per frame
  useEffect(() => {
    if (!manifest || !imgRef.current) return
    const el = imgRef.current
    const frame = manifest.frames[index]
    el.style.transition = 'none'
    el.style.transform = 'scale(1.02) translate3d(0,0,0)'
    const id = requestAnimationFrame(() => {
      el.style.transition = `transform ${frame.durationMs + 400}ms linear`
      el.style.transform =
        frame.motion === 'pan-right' ? 'scale(1.12) translate3d(-2.2%, 0, 0)'
        : frame.motion === 'pan-left' ? 'scale(1.12) translate3d(2.2%, 0, 0)'
        : frame.motion === 'zoom-out' ? 'scale(1.0)'
        : 'scale(1.14)'
    })
    return () => cancelAnimationFrame(id)
  }, [manifest, index])

  const elapsedBefore = manifest
    ? manifest.frames.slice(0, index).reduce((s, f) => s + f.durationMs, 0)
    : 0
  const progress = manifest ? Math.round((elapsedBefore / manifest.totalDurationMs) * 100) : 0

  /** Record the whole tour to a .webm using canvas + MediaRecorder (no server video cost). */
  async function recordTour() {
    if (!manifest || recording) return
    setRecording(true)
    try {
      const W = 1280, H = 720, FPS = 24
      const canvas = canvasRef.current || document.createElement('canvas')
      canvas.width = W; canvas.height = H
      const ctx = canvas.getContext('2d')
      const stream = canvas.captureStream(FPS)
      const chunks = []
      const rec = new MediaRecorder(stream, { mimeType: 'video/webm;codecs=vp9' })
      recorder.current = rec
      rec.ondataavailable = (e) => e.data.size && chunks.push(e.data)
      rec.onstop = () => {
        const blob = new Blob(chunks, { type: 'video/webm' })
        setDownloadUrl(URL.createObjectURL(blob))
        setRecording(false)
      }
      rec.start()

      const images = await Promise.all(manifest.frames.map((f) => loadImage(f.imageUrl)))
      let frameIdx = 0
      const startedAt = performance.now()
      const total = manifest.totalDurationMs

      function draw() {
        const now = performance.now() - startedAt
        if (now >= total) { rec.stop(); return }
        // which frame are we in?
        let acc = 0, i = 0
        for (; i < manifest.frames.length; i++) {
          if (now < acc + manifest.frames[i].durationMs) break
          acc += manifest.frames[i].durationMs
        }
        const frame = manifest.frames[Math.min(i, manifest.frames.length - 1)]
        const local = (now - acc) / frame.durationMs
        const zoom = frame.motion === 'zoom-out' ? 1.16 - local * 0.14 : 1.02 + local * 0.12
        const img = images[Math.min(i, images.length - 1)]
        if (img) {
          const scale = Math.max(W / img.width, H / img.height) * zoom
          const dw = img.width * scale, dh = img.height * scale
          ctx.drawImage(img, (W - dw) / 2, (H - dh) / 2, dw, dh)
        } else {
          ctx.fillStyle = '#111'; ctx.fillRect(0, 0, W, H)
        }
        // caption band
        const grad = ctx.createLinearGradient(0, H - 190, 0, H)
        grad.addColorStop(0, 'rgba(0,0,0,0)')
        grad.addColorStop(1, 'rgba(0,0,0,0.82)')
        ctx.fillStyle = grad
        ctx.fillRect(0, H - 190, W, 190)
        ctx.fillStyle = '#fff'
        ctx.font = '600 30px Inter, system-ui, sans-serif'
        ctx.fillText(frame.caption, 48, H - 60)
        ctx.font = '500 17px Inter, system-ui, sans-serif'
        ctx.fillStyle = 'rgba(255,255,255,0.72)'
        ctx.fillText('FlatEcom · AI tour', 48, H - 30)
        frameIdx++
        requestAnimationFrame(draw)
      }
      requestAnimationFrame(draw)
    } catch (e) {
      setRecording(false)
      setError('Recording is not supported in this browser.')
    }
  }

  return (
    <Modal open={open} onClose={onClose} title={manifest?.title || title || 'AI video tour'}
      subtitle="Auto-generated from the listing photos" wide>
      {error && <div className="small" style={{ color: 'var(--danger)' }}>{error}</div>}
      {!manifest && !error && (
        <div className="stack" style={{ gap: 10 }}>
          <div className="skeleton" style={{ aspectRatio: '16/10' }} />
          <p className="small muted center">Generating your tour…</p>
        </div>
      )}
      {manifest && (
        <div className="stack" style={{ gap: 14 }}>
          <div className="tour-stage" onClick={() => setPlaying((p) => !p)}>
            <img ref={imgRef} src={assetUrl(manifest.frames[index].imageUrl)} alt="" />
            <div className="tour-progress"><i style={{ width: `${progress}%` }} /></div>
            {!playing && (
              <div style={{ position: 'absolute', inset: 0, display: 'grid', placeItems: 'center', background: 'rgba(0,0,0,0.28)' }}>
                <div style={{ width: 64, height: 64, borderRadius: '50%', background: 'rgba(255,255,255,0.94)', display: 'grid', placeItems: 'center', color: 'var(--ink)' }}>
                  <Play width={26} height={26} />
                </div>
              </div>
            )}
            <div className="tour-caption">{manifest.frames[index].caption}</div>
          </div>

          <div className="row-between wrap">
            <div className="row small muted">
              <b>{index + 1}</b> / {manifest.frames.length} frames · {Math.round(manifest.totalDurationMs / 1000)}s
            </div>
            <div className="row">
              <button className="btn btn-ghost btn-sm" onClick={() => setPlaying((p) => !p)}>
                {playing ? 'Pause' : 'Play'}
              </button>
              {downloadUrl ? (
                <a className="btn btn-sm" href={downloadUrl} download={`flatecom-tour-${listingId}.webm`}>Download video</a>
              ) : (
                <button className="btn btn-sm" onClick={recordTour} disabled={recording}>
                  {recording ? <><span className="spinner" /> Recording…</> : 'Export as video'}
                </button>
              )}
            </div>
          </div>
          <canvas ref={canvasRef} style={{ display: 'none' }} />
          <p className="tiny muted">
            The tour is rendered in your browser from the listing photos — no server-side video encoding,
            so it stays fast and cheap at scale.
          </p>
        </div>
      )}
    </Modal>
  )
}

function loadImage(src) {
  return new Promise((resolve) => {
    const img = new Image()
    img.crossOrigin = 'anonymous'
    img.onload = () => resolve(img)
    img.onerror = () => resolve(null)
    img.src = assetUrl(src)
  })
}
