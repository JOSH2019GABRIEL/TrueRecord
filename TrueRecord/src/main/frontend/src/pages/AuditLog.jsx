import { useEffect, useState } from 'react';
import api from '../api/client';

export default function AuditLog() {
  const [logs, setLogs] = useState([]);
  const [page, setPage] = useState(0);

  useEffect(() => {
    api.get('/audit-logs', { params: { page, size: 50 } }).then((r) => setLogs(r.data));
  }, [page]);

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Audit log</h1>
          <p>An append-only record of state-changing actions in your organization.</p>
        </div>
      </div>

      <div className="panel">
        {logs.length === 0 ? (
          <div className="empty-state"><h3>Nothing here yet</h3></div>
        ) : (
          <table className="data-table">
            <thead><tr><th>When</th><th>Actor</th><th>Action</th><th>Entity</th><th>IP</th></tr></thead>
            <tbody>
              {logs.map((log) => (
                <tr key={log.id}>
                  <td className="mono">{new Date(log.occurredAt).toLocaleString()}</td>
                  <td>{log.actorEmail || 'system'}</td>
                  <td><span className="badge badge-neutral">{log.action.replaceAll('_', ' ')}</span></td>
                  <td className="mono">{log.entityType ? `${log.entityType} · ${log.entityId?.slice(0, 8)}` : '—'}</td>
                  <td className="mono">{log.ipAddress || '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      <div style={{ display: 'flex', gap: 8, marginTop: 12 }}>
        <button className="btn" disabled={page === 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>Previous</button>
        <button className="btn" onClick={() => setPage((p) => p + 1)}>Next</button>
      </div>
    </>
  );
}
