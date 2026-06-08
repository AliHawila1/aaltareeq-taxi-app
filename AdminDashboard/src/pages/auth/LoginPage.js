import { useState } from 'react';
import Brand from '../../components/Brand';
import { AUTH_TOKEN_KEY, api, setAuthToken } from '../../services/api';
import './LoginPage.css';

export default function LoginPage({ onLogin }) {
  const [identifier, setIdentifier] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  async function submit(event) {
    event.preventDefault();
    setLoading(true);
    setError('');

    try {
      const result = await api('/api/auth/login', {
        method: 'POST',
        body: { identifier, password, role: 'Admin' }
      });

      localStorage.setItem(AUTH_TOKEN_KEY, result.token);
      setAuthToken(result.token);
      onLogin(result.token);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }

  return (
    <main className="login-screen">
      <form className="login-panel" onSubmit={submit}>
        <Brand subtitle="Admin Login" large />
        <label>
          Email
          <input
            type="email"
            value={identifier}
            onChange={(event) => setIdentifier(event.target.value)}
            placeholder="Enter the admin email"
            required
          />
        </label>
        <label>
          Password
          <input type="password" value={password} onChange={(event) => setPassword(event.target.value)} required />
        </label>
        {error && <p className="error">{error}</p>}
        <button className="primary" disabled={loading}>{loading ? 'Signing in...' : 'Login'}</button>
      </form>
    </main>
  );
}
