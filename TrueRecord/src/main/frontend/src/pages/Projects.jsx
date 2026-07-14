import { useEffect, useState } from 'react';
import api, { apiErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';

export default function Projects() {
  const { hasAnyRole } = useAuth();
  const [projects, setProjects] = useState([]);
  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState({ name: '', description: '' });
  const [error, setError] = useState(null);
  const canCreate = hasAnyRole(['ADMIN', 'DATA_MANAGER']);

  function refresh() {
    api.get('/projects').then((r) => setProjects(r.data));
  }

  useEffect(refresh, []);

  async function handleCreate(e) {
    e.preventDefault();
    setError(null);
    try {
      await api.post('/projects', form);
      setForm({ name: '', description: '' });
      setShowForm(false);
      refresh();
    } catch (err) {
      setError(apiErrorMessage(err));
    }
  }

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Projects</h1>
          <p>Group related datasets and imports under a project, e.g. an enrollment round or registry.</p>
        </div>
        {canCreate && (
          <button className="btn btn-primary" onClick={() => setShowForm((s) => !s)}>
            {showForm ? 'Cancel' : 'New project'}
          </button>
        )}
      </div>

      {showForm && (
        <div className="panel panel-padded" style={{ marginBottom: 16 }}>
          {error && <div className="banner banner-danger">{error}</div>}
          <form onSubmit={handleCreate}>
            <div className="field">
              <label htmlFor="name">Project name</label>
              <input id="name" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} required />
            </div>
            <div className="field">
              <label htmlFor="description">Description (optional)</label>
              <textarea id="description" rows={2} value={form.description}
                        onChange={(e) => setForm({ ...form, description: e.target.value })} />
            </div>
            <button className="btn btn-primary">Create project</button>
          </form>
        </div>
      )}

      <div className="panel">
        {projects.length === 0 ? (
          <div className="empty-state">
            <h3>No projects yet</h3>
            <p>Create one to start importing data.</p>
          </div>
        ) : (
          <table className="data-table">
            <thead><tr><th>Name</th><th>Description</th><th>Status</th></tr></thead>
            <tbody>
              {projects.map((p) => (
                <tr key={p.id}>
                  <td style={{ fontWeight: 500 }}>{p.name}</td>
                  <td style={{ color: 'var(--color-text-muted)' }}>{p.description || '—'}</td>
                  <td><span className={`badge badge-${p.active ? 'success' : 'neutral'}`}>{p.active ? 'Active' : 'Inactive'}</span></td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </>
  );
}
