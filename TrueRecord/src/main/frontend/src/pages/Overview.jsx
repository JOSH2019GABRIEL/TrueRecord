import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api from '../api/client';
import { useAuth } from '../context/AuthContext';
import StatusBadge from '../components/StatusBadge';

export default function Overview() {
  const { session } = useAuth();
  const [projects, setProjects] = useState([]);
  const [datasets, setDatasets] = useState([]);
  const [imports, setImports] = useState([]);
  const [license, setLicense] = useState(null);

  useEffect(() => {
    api.get('/projects').then((r) => setProjects(r.data)).catch(() => {});
    api.get('/datasets').then((r) => setDatasets(r.data)).catch(() => {});
    api.get('/imports').then((r) => setImports(r.data.slice(0, 5))).catch(() => {});
    api.get('/license').then((r) => setLicense(r.data)).catch(() => setLicense(false));
  }, []);

  const totalRecords = datasets.reduce((sum, d) => sum + (d.recordCount || 0), 0);

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Welcome back, {session?.fullName?.split(' ')[0]}</h1>
          <p>{session?.organizationName} &middot; here's what's happening across your projects.</p>
        </div>
      </div>

      {license === false && (
        <div className="banner banner-accent">
          No active license applied yet. <Link to="/license">Apply a license</Link> to unlock user seats and import limits.
        </div>
      )}

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 16, marginBottom: 8 }}>
        <StatCard label="Projects" value={projects.length} />
        <StatCard label="Datasets" value={datasets.length} />
        <StatCard label="Records landed" value={totalRecords.toLocaleString()} />
      </div>

      <div className="panel panel-padded" style={{ marginTop: 16 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
          <h3 style={{ fontFamily: 'var(--font-display)', fontSize: 15 }}>Recent imports</h3>
          <Link to="/imports" className="btn">View all</Link>
        </div>
        {imports.length === 0 ? (
          <div className="empty-state">
            <h3>No imports yet</h3>
            <p>Upload a CSV or Excel file from the Imports page to get started.</p>
          </div>
        ) : (
          <table className="data-table">
            <thead>
              <tr><th>File</th><th>Status</th><th>Rows</th><th>Uploaded</th></tr>
            </thead>
            <tbody>
              {imports.map((job) => (
                <tr key={job.id}>
                  <td>{job.originalFilename}</td>
                  <td><StatusBadge status={job.status} /></td>
                  <td className="mono">{job.totalRows ?? '—'}</td>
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

function StatCard({ label, value }) {
  return (
    <div className="panel panel-padded">
      <div style={{ fontSize: 12, color: 'var(--color-text-faint)', marginBottom: 6 }}>{label}</div>
      <div style={{ fontFamily: 'var(--font-display)', fontSize: 26, fontWeight: 600 }}>{value}</div>
    </div>
  );
}
