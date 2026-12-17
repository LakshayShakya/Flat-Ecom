import { useEffect } from 'react'
import { Route, Routes, useLocation } from 'react-router-dom'
import Header from './components/Header.jsx'
import Footer from './components/Footer.jsx'
import Toast from './components/Toast.jsx'
import AuthModal from './components/AuthModal.jsx'
import Home from './pages/Home.jsx'
import Listings from './pages/Listings.jsx'
import ListingDetail from './pages/ListingDetail.jsx'
import Roommates from './pages/Roommates.jsx'
import Leaderboard from './pages/Leaderboard.jsx'
import BrokerDashboard from './pages/BrokerDashboard.jsx'
import Account from './pages/Account.jsx'

function ScrollToTop() {
  const { pathname } = useLocation()
  useEffect(() => { window.scrollTo({ top: 0, behavior: 'instant' }) }, [pathname])
  return null
}

export default function App() {
  return (
    <>
      <ScrollToTop />
      <Header />
      <main style={{ minHeight: '62vh' }}>
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="/flats" element={<Listings />} />
          <Route path="/flats/:id" element={<ListingDetail />} />
          <Route path="/roommates" element={<Roommates />} />
          <Route path="/leaderboard" element={<Leaderboard />} />
          <Route path="/broker" element={<BrokerDashboard />} />
          <Route path="/account" element={<Account />} />
          <Route path="*" element={
            <div className="container section">
              <div className="card empty">
                <h2 className="h3">Page not found</h2>
                <p className="small" style={{ marginTop: 8 }}>The page you're looking for doesn't exist.</p>
                <a className="btn" style={{ marginTop: 16 }} href="/">Go home</a>
              </div>
            </div>
          } />
        </Routes>
      </main>
      <Footer />
      <AuthModal />
      <Toast />
    </>
  )
}
