// In dev the Vite proxy forwards /api to Spring Boot (same origin).
// In production set VITE_API_BASE=https://your-api.onrender.com/api
export const API_ORIGIN = (import.meta.env.VITE_API_BASE || '/api').replace(/\/api$/, '')
const BASE = import.meta.env.VITE_API_BASE || '/api'

/** Listing photos live on the API host (or a CDN). Prefix backend-relative paths. */
export const assetUrl = (path) =>
  !path ? path : /^https?:|^data:/.test(path) ? path : API_ORIGIN + path

let tokenGetter = () => localStorage.getItem('fe_token')
export const setTokenGetter = (fn) => { tokenGetter = fn }

export class ApiError extends Error {
  constructor(message, status, payload) {
    super(message)
    this.status = status
    this.payload = payload
  }
}

async function request(path, { method = 'GET', body, auth = false, raw = false } = {}) {
  const headers = {}
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  const token = tokenGetter()
  if (auth && token) headers['Authorization'] = `Bearer ${token}`

  const res = await fetch(BASE + path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  })

  if (res.status === 204) return null

  const text = await res.text()
  let data = null
  try { data = text ? JSON.parse(text) : null } catch { data = text }

  if (!res.ok) {
    const msg = (data && data.message) || `Request failed (${res.status})`
    throw new ApiError(msg, res.status, data)
  }
  return raw ? { data, res } : data
}

const qs = (params) => {
  const p = new URLSearchParams()
  Object.entries(params || {}).forEach(([k, v]) => {
    if (v === undefined || v === null || v === '' ) return
    if (Array.isArray(v)) v.forEach((item) => p.append(k, item))
    else p.append(k, v)
  })
  const s = p.toString()
  return s ? `?${s}` : ''
}

export const api = {
  // auth
  sendOtp: (phone) => request('/auth/send-otp', { method: 'POST', body: { phone } }),
  verifyOtp: (payload) => request('/auth/verify-otp', { method: 'POST', body: payload }),
  me: () => request('/auth/me', { auth: true }),

  // catalog
  stats: () => request('/stats'),
  colleges: () => request('/colleges'),
  listings: (params) => request('/listings' + qs(params)),
  featured: () => request('/listings/featured'),
  listing: (id) => request(`/listings/${id}`, { auth: true }),
  myListings: () => request('/listings/mine', { auth: true }),
  createListing: (payload) => request('/listings', { method: 'POST', body: payload, auth: true }),
  markSold: (id, sold) => request(`/listings/${id}/sold`, { method: 'PATCH', body: { sold }, auth: true }),
  deleteListing: (id) => request(`/listings/${id}`, { method: 'DELETE', auth: true }),
  locations: () => request('/listings/locations'),

  // roommates
  roommates: (college) => request('/roommates' + qs({ college })),
  createRoommate: (payload) => request('/roommates', { method: 'POST', body: payload, auth: true }),
  deleteRoommate: (id) => request(`/roommates/${id}`, { method: 'DELETE', auth: true }),

  // brokers
  leaderboard: () => request('/brokers/leaderboard'),
  brokerStats: () => request('/brokers/me/stats', { auth: true }),

  // ai
  parseMessage: (message) => request('/ai/parse-message', { method: 'POST', body: { message }, auth: true }),
  recommend: (payload) => request('/ai/recommend', { method: 'POST', body: payload }),
  tour: (listingId) => request(`/ai/tour/${listingId}`),

  // payments
  createOrder: (type, listingId) =>
    request('/payments/create-order', { method: 'POST', body: { type, listingId }, auth: true }),
  verifyPayment: (payload) => request('/payments/verify', { method: 'POST', body: payload, auth: true }),
  paymentHistory: () => request('/payments/history', { auth: true }),

  // chat
  sendChat: (listingId, message) => request('/chat', { method: 'POST', body: { listingId, message }, auth: true }),
  chatThread: (listingId, withId) => request(`/chat/${listingId}` + qs({ with: withId }), { auth: true }),
  unread: () => request('/chat/unread', { auth: true }),
}
