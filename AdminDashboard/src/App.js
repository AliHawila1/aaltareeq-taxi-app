import { useEffect, useState } from 'react';
import { LogOut } from 'lucide-react';
import Sidebar from './components/Sidebar';
import Topbar from './components/Topbar';
import LoginPage from './pages/auth/LoginPage';
import DashboardPage from './pages/dashboard/DashboardPage';
import DriversPage from './pages/drivers/DriversPage';
import RidersPage from './pages/riders/RidersPage';
import EarningsPage from './pages/earnings/EarningsPage';
import RidesPage from './pages/rides/RidesPage';
import { navItems } from './routes/navItems';
import { AUTH_EXPIRED_EVENT, AUTH_TOKEN_KEY, setAuthToken } from './services/api';
import './App.css';

export default function App() {
  const [token, setToken] = useState(() => {
    const savedToken = localStorage.getItem(AUTH_TOKEN_KEY);
    setAuthToken(savedToken);
    return savedToken;
  });
  const [page, setPage] = useState('dashboard');

  useEffect(() => {
    setAuthToken(token);
  }, [token]);

  useEffect(() => {
    function handleAuthExpired() {
      setToken(null);
    }

    window.addEventListener(AUTH_EXPIRED_EVENT, handleAuthExpired);
    return () => window.removeEventListener(AUTH_EXPIRED_EVENT, handleAuthExpired);
  }, []);

  if (!token) {
    return <LoginPage onLogin={setToken} />;
  }

  const active = navItems.find((item) => item.id === page) ?? navItems[0];

  function logout() {
    localStorage.removeItem(AUTH_TOKEN_KEY);
    setAuthToken(null);
    setToken(null);
  }

  return (
    <div className="app-shell">
      <Sidebar activePage={page} onPageChange={setPage} />
      <main className="main">
        <Topbar title={active.label}>
          <button className="icon-text" onClick={logout}>
            <LogOut size={18} />
            Logout
          </button>
        </Topbar>
        {page === 'dashboard' && <DashboardPage />}
        {page === 'drivers' && <DriversPage />}
        {page === 'riders' && <RidersPage />}
        {page === 'earnings' && <EarningsPage />}
        {page === 'rides' && <RidesPage />}
      </main>
    </div>
  );
}
