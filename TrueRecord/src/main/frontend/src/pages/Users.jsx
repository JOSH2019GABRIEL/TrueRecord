import { useEffect, useState } from 'react';
import api, { apiErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';

const ROLES = ['ADMIN', 'DATA_MANAGER', 'REVIEWER', 'VIEWER'];

export default function Users() {
  const { hasRole } = useAuth();
  const isAdmin = hasRole('ADMIN');
  const [users, setUsers] = useState([]);
  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState({ fullName: '', email: '', password: '', roles: ['VIEWER'] });
  const [error, setError] = useState(null);

  function refresh() {
    api.get('/users').then((r) => setUsers(r.data));
  }

  useEffect(refresh, []);

  function toggleRole(role) {
    setForm((f) => ({
      ...f,
      roles: f.roles.includes(role) ? f.roles.filter((r) => r !== role) : [...f.roles, role],
    }));
  }

  async function handleCreate(e) {
    e.preventDefault();
    setError(null);
    try {
      await api.post('/users', form);
      setForm({ fullName: '', email: '', password: '', roles: ['VIEWER'] });
      setShowForm(false);
      refresh();
    } catch (err) {
      setError(apiErrorMessage(err));
    }
  }

  async function toggleActive(user) {
    try {
      await api.post(`/users/${user.id}/${user.active ? 'deactivate' : 'reactivate'}`);
      refresh();
    } catch (err) {
      setError(apiErrorMessage(err));
    }
  }

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Users</h1>
          <p>Manage who has access and what they can do in this workspace.</p>
        </div>
        {isAdmin && (
          <button className="btn btn-primary" onClick={() => setShowForm((s) => !s)}>
            {showForm ? 'Cancel' : 'Add user'}
          </button>
        )}
      </div>

      {showForm && (
        <div className="panel panel-padded" style={{ marginBottom: 16 }}>
          {error && <div className="banner banner-danger">{error}</div>}
          <form onSubmit={handleCreate}>
            <div className="field">
              <label htmlFor="fullName">Full name</label>
              <input id="fullName" value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} required />
            </div>
            <div className="field">
              <label htmlFor="email">Email</label>
              <input id="email" type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} required />
            </div>
            <div className="field">
              <label htmlFor="password">Temporary password</label>
              <input id="password" type="password" minLength={10} value={form.password}
                     onChange={(e) => setForm({ ...form, password: e.target.value })} required />
            </div>
            <div className="field">
              <label>Roles</label>
              <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                {ROLES.map((role) => (
                  <label key={role} className={`badge ${form.roles.includes(role) ? 'badge-accent' : 'badge-neutral'}`}
                         style={{ cursor: 'pointer' }}>
                    <input type="checkbox" checked={form.roles.includes(role)} onChange={() => toggleRole(role)}
                           style={{ marginRight: 4 }} />
                    {role.replaceAll('_', ' ')}
                  </label>
                ))}
              </div>
            </div>
            <button className="btn btn-primary">Create user</button>
          </form>
        </div>
      )}

      <div className="panel">
        <table className="data-table">
          <thead><tr><th>Name</th><th>Email</th><th>Roles</th><th>Status</th>{isAdmin && <th></th>}</tr></thead>
          <tbody>
            {users.map((u) => (
              <tr key={u.id}>
                <td style={{ fontWeight: 500 }}>{u.fullName}</td>
                <td className="mono">{u.email}</td>
                <td>
                  {u.roles.map((r) => <span key={r} className="badge badge-neutral" style={{ marginRight: 4 }}>{r.replaceAll('_', ' ')}</span>)}
                </td>
                <td><span className={`badge badge-${u.active ? 'success' : 'neutral'}`}>{u.active ? 'Active' : 'Deactivated'}</span></td>
                {isAdmin && (
                  <td>
                    <button className="btn" onClick={() => toggleActive(u)}>
                      {u.active ? 'Deactivate' : 'Reactivate'}
                    </button>
                  </td>
                )}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}
