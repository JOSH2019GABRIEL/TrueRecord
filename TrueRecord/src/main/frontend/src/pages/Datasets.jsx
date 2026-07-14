import { useEffect, useState } from 'react';
import { useParams, Link } from 'react-router-dom';
import api from '../api/client';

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
                  <td className="mono">{d.recordCount.toLocaleString()}</td>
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

  useEffect(() => {
    api.get(`/datasets/${datasetId}`).then((r) => setDataset(r.data));
  }, [datasetId]);

  useEffect(() => {
    api.get(`/datasets/${datasetId}/records`, { params: { page, size: 25 } }).then((r) => setRecords(r.data));
  }, [datasetId, page]);

  const columns = dataset?.schemaJson ? JSON.parse(dataset.schemaJson).map((c) => c.name) : [];

  return (
    <>
      <div className="page-header">
        <div>
          <h1>{dataset?.name || 'Dataset'}</h1>
          <p>{dataset ? `${dataset.recordCount.toLocaleString()} records landed` : ''}</p>
        </div>
        <Link to="/datasets" className="btn">Back to datasets</Link>
      </div>

      <div className="panel" style={{ overflowX: 'auto' }}>
        {records.length === 0 ? (
          <div className="empty-state"><h3>No records on this page</h3></div>
        ) : (
          <table className="data-table">
            <thead>
              <tr>
                <th>Row</th>
                <th>Valid</th>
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
                      <span className={`badge badge-${rec.valid ? 'success' : 'danger'}`}>
                        {rec.valid ? 'Valid' : 'Invalid'}
                      </span>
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
