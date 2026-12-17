import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { api } from '../lib/api.js'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => localStorage.getItem('fe_token'))
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  const [authOpen, setAuthOpen] = useState(false)
  const [toast, setToast] = useState(null)

  const notify = useCallback((message, type = 'info') => {
    setToast({ message, type, id: Date.now() })
    setTimeout(() => setToast((t) => (t && Date.now() - t.id > 3200 ? null : t)), 3600)
  }, [])

  useEffect(() => {
    async function boot() {
      if (!token) { setLoading(false); return }
      try {
        const me = await api.me()
        setUser(me)
      } catch {
        localStorage.removeItem('fe_token')
        setToken(null)
      } finally {
        setLoading(false)
      }
    }
    boot()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  const login = useCallback((auth) => {
    localStorage.setItem('fe_token', auth.token)
    setToken(auth.token)
    setUser(auth.user)
    setAuthOpen(false)
  }, [])

  const logout = useCallback(() => {
    localStorage.removeItem('fe_token')
    setToken(null)
    setUser(null)
  }, [])

  const refreshUser = useCallback(async () => {
    try { setUser(await api.me()) } catch { /* ignore */ }
  }, [])

  const value = useMemo(() => ({
    token, user, loading, isLoggedIn: !!token, authOpen, setAuthOpen,
    login, logout, refreshUser, notify, toast, setToast,
  }), [token, user, loading, authOpen, login, logout, refreshUser, notify, toast])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export const useAuth = () => useContext(AuthContext)
