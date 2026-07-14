import { useEffect, useRef, useState } from 'react';
import api, { apiErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import StatusBadge from '../components/StatusBadge';

const IN_PROGRESS = new Set(['UPLOADED', 'DETECTING_SCHEMA', 'VALIDATING', 'IMPORTING']);

export default function Imports() {
  const { hasAnyRole } = useAuth();
  const canUpload = hasAnyRole(['ADMIN', 'DATA_MANAGER']);
  const [imports, setImports] = useState([]);
  const [projects, setProjects] = useState([]);
  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState({ projectId: '', newDatasetName: '' });
  const [file, setFile] = useState(null);
  const [error, setError] = useState(null);
  const [uploading, setUploading] = useState(false);
  const pollRef = useRef(null);

  function refresh() {
    api.get('/imports').then((r) => setImports(r.data));
  }

  useEffect(() => {
    refresh();
    api.get('/projects').then((r) => setProjects(r.data));
  }, []);

  // Poll while anything is still processing - keeps the list live without a websocket for Phase 1.
  useEffect(() => {
    const anyInProgress = imports.some((job) => IN_PROGRESS.has(job.status));
    if (anyInProgress && !pollRef.current) {
      pollRef.current = setInterval(refresh, 2500);
    }
    if (!anyInProgress && pollRef.current) {
      clearInterval(pollRef.current);
      pollRef.current = null;
    }
    return () => {
      if (pollRef.current) clearInterval(pollRef.current);
      pollRef.current = null;
    };
  }, [imports]);

  async function handleUpload(e) {
    e.preventDefault();
    setError(null);
    if (!file || !form.projectId) {
      setError('Choose a project and a file.');
      return;
    }
    setUploading(true);
    try {
      const body = new FormData();
      body.append('file', file);
      body.append('projectId', form.projectId);
      if (form.newDatasetName) body.append('newDatasetName', form.newDatasetName);
      await api.post('/imports', body, { headers: { 'Content-Type': 'multipart/form-data' } });
      setForm({ projectId: '', newDatasetName: '' });
      setFile(null);
      setShowForm(false);
      refresh();
    } catch (err) {
      setError(apiErrorMessage(err));
    } finally {
      setUploading(false);
    }
  }

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Imports</h1>
          <p>Upload CSV or Excel files. Schema detection, validation, and ingestion run in the background.</p>
        </div>
        {canUpload && (
          <button className="btn btn-primary" onClick={() => setShowForm((s) => !s)}>
            {showForm ? 'Cancel' : 'Upload file'}
          </button>
        )}
      </div>

      {showForm && (
        <div className="panel panel-padded" style={{ marginBottom: 16 }}>
          {error && <div className="banner banner-danger">{error}</div>}
          <form onSubmit={handleUpload}>
            <div className="field">
              <label htmlFor="projectId">Project</label>
              <select id="projectId" value={form.projectId}
                      onChange={(e) => setForm({ ...form, projectId: e.target.value })} required>
                <option value="">Select a project…</option>
                {projects.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
              </select>
            </div>
            <div className="field">
              <label htmlFor="newDatasetName">Dataset name (optional)</label>
              <input id="newDatasetName" placeholder="Defaults to the file name" value={form.newDatasetName}
                     onChange={(e) => setForm({ ...form, newDatasetName: e.target.value })} />
            </div>
            <div className="field">
              <label htmlFor="file">File (.csv, .xlsx, .xls)</label>
              <input id="file" type="file" accept=".csv,.xlsx,.xls"
                     onChange={(e) => setFile(e.target.files[0])} required />
            </div>
            <button className="btn btn-primary" disabled={uploading}>
              {uploading ? 'Uploading…' : 'Start import'}
            </button>
          </form>
        </div>
      )}

      <div className="panel">
        {imports.length === 0 ? (
          <div className="empty-state">
            <h3>No imports yet</h3>
            <p>Upload your first file to see it land here.</p>
          </div>
        ) : (
          <table className="data-table">
            <thead>
              <tr><th>File</th><th>Status</th><th>Encoding</th><th>Rows (valid / invalid)</th><th>Uploaded</th></tr>
            </thead>
            <tbody>
              {imports.map((job) => (
                <tr key={job.id}>
                  <td style={{ fontWeight: 500 }}>{job.originalFilename}</td>
                  <td><StatusBadge status={job.status} /></td>
                  <td className="mono">{job.detectedEncoding || '—'}</td>
                  <td className="mono">
                    {job.totalRows != null ? `${job.validRows} / ${job.invalidRows}` : '—'}
                  </td>
                  <td className="mono">{new Date(job.createdAt).toLocaleString()}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </>
  );
}
