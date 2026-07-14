import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import LogoMark from '../components/LogoMark';
import { useAuth } from '../context/AuthContext';
import { apiErrorMessage } from '../api/client';

const SEGMENTS = [
  { value: 'GOVERNMENT_MINISTRY', label: 'Government ministry' },
  { value: 'UN_AGENCY', label: 'UN agency' },
  { value: 'IMPLEMENTING_PARTNER', label: 'Implementing partner / NGO' },
  { value: 'HEALTH_SYSTEM', label: 'Health system' },
  { value: 'RESEARCH', label: 'Research institution' },
];

export default function Signup() {
  const { signup, loading } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({
    organizationName: '', organizationSlug: '', segment: SEGMENTS[0].value,
    adminFullName: '', adminEmail: '', adminPassword: '',
  });
  const [error, setError] = useState(null);

  function update(field, value) {
    setForm((f) => {
      const next = { ...f, [field]: value };
      if (field === 'organizationName') {
        next.organizationSlug = slugify(value);
      }
      return next;
    });
  }

  function slugify(value) {
    return value.toLowerCase().trim().replace(/[^a-z0-9]+/g, '-').replace(/(^-|-$)/g, '');
  }

  async function handleSubmit(e) {
    e.preventDefault();
    setError(null);
    try {
      await signup(form);
      navigate('/');
    } catch (err) {
      setError(apiErrorMessage(err));
    }
  }

  return (
    <div className="auth-screen">
      <div className="auth-card" style={{ maxWidth: 420 }}>
        <div className="auth-logo">
          <LogoMark size={30} />
          <span className="sidebar-logo-text" style={{ fontSize: 18 }}>RecordIQ</span>
        </div>
        <h1>Create your workspace</h1>
        <p>This sets up your organization and its first administrator account.</p>

        {error && <div className="banner banner-danger">{error}</div>}

        <form onSubmit={handleSubmit}>
          <div className="field">
            <label htmlFor="organizationName">Organization name</label>
            <input id="organizationName" value={form.organizationName}
                   onChange={(e) => update('organizationName', e.target.value)} required />
          </div>
          <div className="field">
            <label htmlFor="organizationSlug">Workspace URL slug</label>
            <input id="organizationSlug" value={form.organizationSlug}
                   onChange={(e) => update('organizationSlug', slugify(e.target.value))} required />
            <span className="field-hint">Used to sign in — lowercase letters, numbers, hyphens.</span>
          </div>
          <div className="field">
            <label htmlFor="segment">Organization type</label>
            <select id="segment" value={form.segment} onChange={(e) => update('segment', e.target.value)}>
              {SEGMENTS.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}
            </select>
          </div>
          <div className="field">
            <label htmlFor="adminFullName">Your name</label>
            <input id="adminFullName" value={form.adminFullName}
                   onChange={(e) => update('adminFullName', e.target.value)} required />
          </div>
          <div className="field">
            <label htmlFor="adminEmail">Your email</label>
            <input id="adminEmail" type="email" value={form.adminEmail}
                   onChange={(e) => update('adminEmail', e.target.value)} required />
          </div>
          <div className="field">
            <label htmlFor="adminPassword">Password</label>
            <input id="adminPassword" type="password" minLength={10} value={form.adminPassword}
                   onChange={(e) => update('adminPassword', e.target.value)} required />
            <span className="field-hint">At least 10 characters.</span>
          </div>
          <button className="btn btn-primary" style={{ width: '100%', justifyContent: 'center' }} disabled={loading}>
            {loading ? 'Creating workspace…' : 'Create workspace'}
          </button>
        </form>

        <div className="auth-switch">
          Already have a workspace? <Link to="/login">Sign in</Link>
        </div>
      </div>
    </div>
  );
}
