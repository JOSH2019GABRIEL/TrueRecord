import { useEffect, useState } from 'react';
import { useParams, Link } from 'react-router-dom';
import api from '../api/client';

function statusBadgeTone(recordStatus) {
  if (recordStatus === 'ARCHIVED') return 'warning';
  if (recordStatus === 'MERGED') return 'neutral';
  return 'success'; // ACTIVE (valid/invalid handled separately in the label itself)
}

function reviewDecisionLabel(decision) {
  return { KEPT_SEPARATE: 'Kept Both', LINKED: 'Linked to another record', FALSE_POSITIVE: 'Ignored match' }[decision] ?? decision;
}

export function DatasetsList() {
  const [datasets, setDatasets] = useState([]);

  useEffect(() => {
    api.get('/datasets').then((r) => setDatasets(r.data));
  }, []);

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Datasets</h1>
          <p>Every dataset is the landing table for one or more imports.</p>
        </div>
      </div>
      <div className="panel">
        {datasets.length === 0 ? (
          <div className="empty-state">
            <h3>No datasets yet</h3>
            <p>Datasets are created automatically the first time you import a file into a project.</p>
          </div>
        ) : (
          <table className="data-table">
            <thead><tr><th>Name</th><th>Records</th><th></th></tr></thead>
            <tbody>
              {datasets.map((d) => (
                <tr key={d.id}>
                  <td style={{ fontWeight: 500 }}>{d.name}</td>
                  <td className="mono">
                    {d.activeRecordCount.toLocaleString()}
                    {d.activeRecordCount !== d.recordCount && (
                      <span className="field-hint"> / {d.recordCount.toLocaleString()} imported</span>
                    )}
                  </td>
                  <td><Link to={`/datasets/${d.id}`} className="btn">View records</Link></td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </>
  );
}

export function DatasetDetail() {
  const { datasetId } = useParams();
  const [dataset, setDataset] = useState(null);
  const [records, setRecords] = useState([]);
  const [page, setPage] = useState(0);
  const [statusFilter, setStatusFilter] = useState('ACTIVE');

  useEffect(() => {
    api.get(`/datasets/${datasetId}`).then((r) => setDataset(r.data));
  }, [datasetId, records]); // re-fetch dataset (for activeRecordCount) whenever the records view changes

  useEffect(() => {
    api.get(`/datasets/${datasetId}/records`, { params: { page, size: 25, status: statusFilter } }).then((r) => setRecords(r.data));
  }, [datasetId, page, statusFilter]);

  const columns = dataset?.schemaJson ? JSON.parse(dataset.schemaJson).map((c) => c.name) : [];

  return (
    <>
      <div className="page-header">
        <div>
          <h1>{dataset?.name || 'Dataset'}</h1>
          <p>
            {dataset
              ? `${dataset.activeRecordCount.toLocaleString()} active of ${dataset.recordCount.toLocaleString()} imported`
              : ''}
          </p>
        </div>
        <div style={{ display: 'flex', gap: 8 }}>
          <Link to={`/datasets/${datasetId}/matching`} className="btn btn-primary">Matching rules</Link>
          <Link to="/datasets" className="btn">Back to datasets</Link>
        </div>
      </div>

      <div style={{ display: 'flex', gap: 8, marginBottom: 16 }}>
        {['ACTIVE', 'ARCHIVED', 'MERGED', 'ALL'].map((s) => (
          <button
            key={s}
            className={`btn${statusFilter === s ? ' btn-primary' : ''}`}
            onClick={() => { setStatusFilter(s); setPage(0); }}
          >
            {s === 'ALL' ? 'All records' : s.charAt(0) + s.slice(1).toLowerCase()}
          </button>
        ))}
      </div>

      <div className="panel" style={{ overflowX: 'auto' }}>
        {records.length === 0 ? (
          <div className="empty-state"><h3>No records match this filter</h3></div>
        ) : (
          <table className="data-table">
            <thead>
              <tr>
                <th>Row</th>
                <th>Status</th>
                {columns.map((c) => <th key={c}>{c}</th>)}
              </tr>
            </thead>
            <tbody>
              {records.map((rec) => {
                const values = JSON.parse(rec.rawValuesJson);
                return (
                  <tr key={rec.id}>
                    <td className="mono">{rec.sourceRowNumber}</td>
                    <td>
                      <div style={{ display: 'flex', flexDirection: 'column', gap: 3 }}>
                        <span className={`badge badge-${statusBadgeTone(rec.recordStatus)}`}>
                          {rec.recordStatus === 'ACTIVE' ? (rec.valid ? 'Active' : 'Invalid row') : rec.recordStatus}
                        </span>
                        {rec.recordStatus === 'MERGED' && (
                          <span className="field-hint mono" style={{ fontSize: 11 }}>→ {rec.mergedIntoRecordId}</span>
                        )}
                        {rec.reviewDecision && (
                          <span className="field-hint" style={{ fontSize: 11 }}>
                            Reviewed: {reviewDecisionLabel(rec.reviewDecision)}
                          </span>
                        )}
                        {rec.deduplicatedId && (
                          <span className="mono field-hint" style={{ fontSize: 11 }}>ID: {rec.deduplicatedId}</span>
                        )}
                      </div>
                    </td>
                    {columns.map((c) => <td key={c}>{values[c] ?? ''}</td>)}
                  </tr>
                );
              })}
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
