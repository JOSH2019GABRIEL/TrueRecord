import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import LogoMark from '../components/LogoMark';
import { useAuth } from '../context/AuthContext';
import { apiErrorMessage } from '../api/client';

export default function Login() {
  const { login, loading } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({ organizationSlug: '', email: '', password: '' });
  const [error, setError] = useState(null);

  async function handleSubmit(e) {
    e.preventDefault();
    setError(null);
    try {
      await login(form.email, form.password, form.organizationSlug);
      navigate('/');
    } catch (err) {
      setError(apiErrorMessage(err));
    }
  }

  return (
    <div className="auth-screen">
      <div className="auth-card">
        <div className="auth-logo">
          <LogoMark size={30} />
          <span className="sidebar-logo-text" style={{ fontSize: 18 }}>RecordIQ</span>
        </div>
        <h1>Sign in</h1>
        <p>Enter your organization's workspace.</p>

        {error && <div className="banner banner-danger">{error}</div>}

        <form onSubmit={handleSubmit}>
          <div className="field">
            <label htmlFor="organizationSlug">Organization</label>
            <input
              id="organizationSlug"
              placeholder="e.g. unicef-nigeria"
              value={form.organizationSlug}
              onChange={(e) => setForm({ ...form, organizationSlug: e.target.value })}
              required
            />
          </div>
          <div className="field">
            <label htmlFor="email">Email</label>
            <input
              id="email"
              type="email"
              value={form.email}
              onChange={(e) => setForm({ ...form, email: e.target.value })}
              required
            />
          </div>
          <div className="field">
            <label htmlFor="password">Password</label>
            <input
              id="password"
              type="password"
              value={form.password}
              onChange={(e) => setForm({ ...form, password: e.target.value })}
              required
            />
          </div>
          <button className="btn btn-primary" style={{ width: '100%', justifyContent: 'center' }} disabled={loading}>
            {loading ? 'Signing in…' : 'Sign in'}
          </button>
        </form>

        <div className="auth-switch">
          New organization? <Link to="/signup">Create a workspace</Link>
        </div>
      </div>
    </div>
  );
}
