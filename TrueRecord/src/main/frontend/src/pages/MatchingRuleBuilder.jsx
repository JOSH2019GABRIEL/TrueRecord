import { useEffect, useRef, useState } from 'react';
import { useParams, Link } from 'react-router-dom';
import api, { apiErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import StatusBadge from '../components/StatusBadge';

// Mirrors com.recordiq.domain.entity.MatchAlgorithm exactly - "value" is the
// literal enum constant name the backend expects. Never rename these.
const ALGORITHMS = [
  { value: 'EXACT', label: 'Exact match', hint: 'Case-insensitive exact match. Best for IDs, phone numbers.' },
  { value: 'LEVENSHTEIN', label: 'Levenshtein', hint: 'Edit-distance similarity. Catches typos and small spelling errors.' },
  { value: 'JARO_WINKLER', label: 'Jaro-Winkler', hint: 'Similarity weighted toward matching prefixes. Good for names.' },
  { value: 'SOUNDEX', label: 'Soundex', hint: 'Phonetic match - same code if words sound alike.' },
  { value: 'DOUBLE_METAPHONE', label: 'Double Metaphone', hint: 'Stronger phonetic match, handles transliteration variance.' },
  { value: 'DATE_TOLERANCE', label: 'Date (tolerant)', hint: 'Scores dates within a day window. Needs a window below.' },
  { value: 'GEO_PROXIMITY', label: 'Geographic proximity', hint: "Scores 'lat,lon' pairs within a radius. Needs a radius below." },
];
const ALGO_MAP = Object.fromEntries(ALGORITHMS.map((a) => [a.value, a]));

const JOB_IN_PROGRESS = new Set(['PENDING', 'RUNNING']);

let nextRowId = 1;
function makeFieldRow(sourceField) {
  return { rowId: nextRowId++, sourceField: sourceField || '', algorithm: 'JARO_WINKLER', weight: 1, windowDays: 3, radiusMeters: 500 };
}

function paramsFor(row) {
  if (row.algorithm === 'DATE_TOLERANCE') return { windowDays: Number(row.windowDays) || 0 };
  if (row.algorithm === 'GEO_PROXIMITY') return { radiusMeters: Number(row.radiusMeters) || 0 };
  return {};
}

function scoreTone(score) {
  if (score >= 0.85) return 'success';
  if (score >= 0.7) return 'warning';
  return 'danger';
}

export default function MatchingRuleBuilder() {
  const { datasetId } = useParams();
  const { hasAnyRole } = useAuth();
  const canManage = hasAnyRole(['ADMIN', 'DATA_MANAGER']);

  const [dataset, setDataset] = useState(null);
  const [rules, setRules] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [showForm, setShowForm] = useState(false);
  const [creating, setCreating] = useState(false);

  const [ruleName, setRuleName] = useState('New matching rule');
  const [threshold, setThreshold] = useState(0.8);
  const [fieldRows, setFieldRows] = useState([makeFieldRow()]);

  const [jobsByRule, setJobsByRule] = useState({}); // ruleId -> job response
  const pollRef = useRef(null);

  // Bulk-add: apply one algorithm/weight to several columns at once, instead
  // of adding rows one at a time - e.g. first_name, surname, id_number all
  // via Jaro-Winkler in a single step.
  const [bulkAlgorithm, setBulkAlgorithm] = useState('JARO_WINKLER');
  const [bulkWeight, setBulkWeight] = useState(1);
  const [bulkColumns, setBulkColumns] = useState([]);

  const columns = dataset?.schemaJson ? JSON.parse(dataset.schemaJson).map((c) => c.name) : [];

  useEffect(() => {
    setLoading(true);
    Promise.all([
      api.get(`/datasets/${datasetId}`).then((r) => setDataset(r.data)),
      api.get(`/datasets/${datasetId}/matching-rules`).then((r) => setRules(r.data)),
    ])
      .catch((err) => setError(apiErrorMessage(err)))
      .finally(() => setLoading(false));
  }, [datasetId]);

  // Poll any job still in progress, same pattern as the Imports page.
  useEffect(() => {
    const activeJobs = Object.values(jobsByRule).filter((j) => JOB_IN_PROGRESS.has(j.status));
    if (activeJobs.length > 0 && !pollRef.current) {
      pollRef.current = setInterval(async () => {
        const updates = await Promise.all(
          activeJobs.map((j) => api.get(`/matching-jobs/${j.id}`).then((r) => r.data))
        );
        setJobsByRule((prev) => {
          const next = { ...prev };
          updates.forEach((job) => { next[job.matchingRuleId] = job; });
          return next;
        });
      }, 2500);
    }
    if (activeJobs.length === 0 && pollRef.current) {
      clearInterval(pollRef.current);
      pollRef.current = null;
    }
    return () => {
      if (pollRef.current) { clearInterval(pollRef.current); pollRef.current = null; }
    };
  }, [jobsByRule]);

  function resetForm() {
    setRuleName('New matching rule');
    setThreshold(0.8);
    setFieldRows([makeFieldRow(columns[0])]);
  }

  function updateRow(rowId, patch) {
    setFieldRows((prev) => prev.map((r) => (r.rowId === rowId ? { ...r, ...patch } : r)));
  }
  function addRow() {
    setFieldRows((prev) => [...prev, makeFieldRow(columns[0])]);
  }
  function removeRow(rowId) {
    setFieldRows((prev) => prev.filter((r) => r.rowId !== rowId));
  }

  function toggleBulkColumn(col) {
    setBulkColumns((prev) => (prev.includes(col) ? prev.filter((c) => c !== col) : [...prev, col]));
  }

  function applyBulkAdd() {
    if (bulkColumns.length === 0) return;
    const newRows = bulkColumns.map((col) => ({
      ...makeFieldRow(col),
      algorithm: bulkAlgorithm,
      weight: bulkWeight,
    }));
    setFieldRows((prev) => [...prev, ...newRows]);
    setBulkColumns([]);
  }

  const totalWeight = fieldRows.reduce((s, r) => s + (Number(r.weight) || 0), 0);

  async function handleCreate(e) {
    e.preventDefault();
    setError(null);
    setCreating(true);
    try {
      const body = {
        name: ruleName,
        confidenceThreshold: Number(threshold),
        fieldRules: fieldRows.map((r) => ({
          sourceField: r.sourceField,
          algorithm: r.algorithm,
          weight: Number(r.weight) || 0,
          params: paramsFor(r),
        })),
      };
      const { data } = await api.post(`/datasets/${datasetId}/matching-rules`, body);
      setRules((prev) => [data, ...prev]);
      setShowForm(false);
      resetForm();
    } catch (err) {
      setError(apiErrorMessage(err));
    } finally {
      setCreating(false);
    }
  }

  async function handleRun(rule) {
    setError(null);
    try {
      const { data } = await api.post(`/datasets/${datasetId}/matching-rules/${rule.id}/run`);
      setJobsByRule((prev) => ({ ...prev, [rule.id]: data }));
    } catch (err) {
      setError(apiErrorMessage(err));
    }
  }

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Matching rules {dataset ? `· ${dataset.name}` : ''}</h1>
          <p>Pick which fields decide a duplicate, how to compare them, and how much each one counts.</p>
        </div>
        <div style={{ display: 'flex', gap: 8 }}>
          <Link to={`/datasets/${datasetId}`} className="btn">Back to dataset</Link>
          {canManage && !showForm && (
            <button className="btn btn-primary" onClick={() => { resetForm(); setShowForm(true); }}>New rule</button>
          )}
        </div>
      </div>

      {error && <div className="banner banner-danger">{error}</div>}

      {showForm && (
        <form onSubmit={handleCreate} style={{ marginBottom: 20 }}>
          <div className="split-layout">
            <div>
              <div className="panel panel-padded">
                <div className="field-row-2">
                  <div className="field">
                    <label htmlFor="rule-name">Rule name</label>
                    <input id="rule-name" value={ruleName} onChange={(e) => setRuleName(e.target.value)} required />
                  </div>
                  <div className="field" style={{ marginBottom: 0 }}>
                    <div className="dismiss-row">
                      <label htmlFor="rule-threshold">Confidence threshold</label>
                      <span className="mono" style={{ color: 'var(--color-accent-hover)', fontWeight: 600 }}>
                        {Number(threshold).toFixed(2)}
                      </span>
                    </div>
                    <input id="rule-threshold" type="range" min="0" max="1" step="0.01" value={threshold}
                           onChange={(e) => setThreshold(e.target.value)} style={{ accentColor: 'var(--color-accent)', width: '100%' }} />
                    <span className="field-hint">Pairs scoring at or above this become review candidates.</span>
                  </div>
                </div>
              </div>

              <div className="panel panel-padded">
                <div className="panel-section-head">
                  <h4>Add several fields at once</h4>
                </div>
                <p className="field-hint" style={{ marginTop: -6, marginBottom: 12 }}>
                  Pick one algorithm, tick every column it should apply to (e.g. first_name, surname, id_number), and add them all in one step.
                </p>
                <div className="inline-fields" style={{ marginBottom: 12 }}>
                  <div className="field" style={{ marginBottom: 0 }}>
                    <label>Algorithm</label>
                    <select value={bulkAlgorithm} onChange={(e) => setBulkAlgorithm(e.target.value)}>
                      {ALGORITHMS.map((a) => <option key={a.value} value={a.value}>{a.label}</option>)}
                    </select>
                  </div>
                  <div className="field" style={{ marginBottom: 0, maxWidth: 110 }}>
                    <label>Weight</label>
                    <input className="mono" type="number" min="0" step="0.5" value={bulkWeight}
                           onChange={(e) => setBulkWeight(e.target.value)} />
                  </div>
                </div>
                <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8, marginBottom: 12 }}>
                  {columns.map((col) => (
                    <button
                      type="button"
                      key={col}
                      className={`option-card${bulkColumns.includes(col) ? ' selected' : ''}`}
                      style={{ padding: '6px 12px' }}
                      onClick={() => toggleBulkColumn(col)}
                    >
                      <span className="option-card-label mono" style={{ marginBottom: 0, fontSize: 12.5 }}>{col}</span>
                    </button>
                  ))}
                </div>
                <button type="button" className="btn btn-primary" onClick={applyBulkAdd} disabled={bulkColumns.length === 0}>
                  Add {bulkColumns.length || ''} field{bulkColumns.length === 1 ? '' : 's'}
                </button>
              </div>

              {fieldRows.map((row, idx) => (
                <div className="panel panel-padded" key={row.rowId}>
                  <div className="panel-section-head">
                    <h4>Field {idx + 1}</h4>
                    {fieldRows.length > 1 && (
                      <button type="button" className="link-btn" onClick={() => removeRow(row.rowId)}>Remove</button>
                    )}
                  </div>

                  <div className="inline-fields" style={{ marginBottom: 14 }}>
                    <div className="field" style={{ marginBottom: 0 }}>
                      <label>Column</label>
                      <select className="mono" value={row.sourceField} onChange={(e) => updateRow(row.rowId, { sourceField: e.target.value })}>
                        {columns.length === 0 && <option value="">No columns detected</option>}
                        {columns.map((c) => <option key={c} value={c}>{c}</option>)}
                      </select>
                    </div>
                    <div className="field" style={{ marginBottom: 0, maxWidth: 110 }}>
                      <label>Weight</label>
                      <input className="mono" type="number" min="0" step="0.5" value={row.weight}
                             onChange={(e) => updateRow(row.rowId, { weight: e.target.value })} />
                    </div>
                  </div>

                  <label className="field-hint" style={{ display: 'block', marginBottom: 6 }}>Algorithm</label>
                  <div className="option-grid">
                    {ALGORITHMS.map((a) => (
                      <button
                        type="button"
                        key={a.value}
                        className={`option-card${row.algorithm === a.value ? ' selected' : ''}`}
                        onClick={() => updateRow(row.rowId, { algorithm: a.value })}
                      >
                        <span className="option-card-label">{a.label}</span>
                        <span className="option-card-hint">{a.hint}</span>
                      </button>
                    ))}
                  </div>

                  {row.algorithm === 'DATE_TOLERANCE' && (
                    <div className="field" style={{ marginTop: 14, marginBottom: 0, maxWidth: 200 }}>
                      <label>Window (days)</label>
                      <input className="mono" type="number" min="0" value={row.windowDays}
                             onChange={(e) => updateRow(row.rowId, { windowDays: e.target.value })} />
                    </div>
                  )}
                  {row.algorithm === 'GEO_PROXIMITY' && (
                    <div className="field" style={{ marginTop: 14, marginBottom: 0, maxWidth: 200 }}>
                      <label>Radius (meters)</label>
                      <input className="mono" type="number" min="0" value={row.radiusMeters}
                             onChange={(e) => updateRow(row.rowId, { radiusMeters: e.target.value })} />
                    </div>
                  )}
                </div>
              ))}

              <button type="button" className="btn" onClick={addRow} style={{ width: '100%', justifyContent: 'center' }}>
                + Add field
              </button>
            </div>

            <div className="split-side">
              <div className="panel panel-padded">
                <div className="panel-section-head"><h4>Weight ledger</h4></div>
                {fieldRows.map((row) => {
                  const w = Number(row.weight) || 0;
                  const pct = totalWeight > 0 ? (w / totalWeight) * 100 : 0;
                  return (
                    <div className="ledger-row" key={row.rowId}>
                      <div className="ledger-row-head">
                        <span className="mono" style={{ fontSize: 12 }}>{row.sourceField || '—'}</span>
                        <span className="mono field-hint">{pct.toFixed(0)}%</span>
                      </div>
                      <div className="ledger-bar-track">
                        <div className="ledger-bar-fill" style={{ width: `${pct}%` }} />
                      </div>
                    </div>
                  );
                })}
                <div className="ledger-total">
                  <span>Total weight</span>
                  <span className="mono">{totalWeight.toFixed(1)}</span>
                </div>
              </div>

              <button className="btn" onClick={() => setShowForm(false)} type="button" style={{ width: '100%', justifyContent: 'center' }}>
                Cancel
              </button>
              <button className="btn btn-primary" disabled={creating || columns.length === 0} style={{ width: '100%', justifyContent: 'center' }}>
                {creating ? 'Saving…' : 'Save rule'}
              </button>
            </div>
          </div>
        </form>
      )}

      <div className="panel">
        {loading ? (
          <div className="empty-state"><h3>Loading…</h3></div>
        ) : rules.length === 0 ? (
          <div className="empty-state">
            <h3>No matching rules yet</h3>
            <p>Create one to start finding duplicate candidates in this dataset.</p>
          </div>
        ) : (
          rules.map((rule) => {
            const job = jobsByRule[rule.id];
            const fields = JSON.parse(rule.fieldRulesJson);
            return (
              <div className="row-card" key={rule.id} style={{ alignItems: 'center' }}>
                <div style={{ minWidth: 0 }}>
                  <div className="row-card-title">
                    <span>{rule.name}</span>
                    <span className="badge badge-neutral">threshold {rule.confidenceThreshold.toFixed(2)}</span>
                  </div>
                  <div className="row-card-sub">
                    {fields.map((f) => `${f.sourceField} (${ALGO_MAP[f.algorithm]?.label ?? f.algorithm}, ×${f.weight})`).join(' · ')}
                  </div>
                  {job && (
                    <div className="row-card-sub" style={{ marginTop: 6, display: 'flex', gap: 8, alignItems: 'center' }}>
                      <StatusBadge status={job.status} />
                      {job.status === 'COMPLETED' && (
                        <span className="mono">
                          {job.recordsCompared?.toLocaleString()} pairs compared · {job.candidatesFound?.toLocaleString()} candidates found
                        </span>
                      )}
                      {job.status === 'COMPLETED' && job.candidatesFound > 0 && (
                        <Link to={`/matching-jobs/${job.id}/review`} className="link-btn">Review candidates →</Link>
                      )}
                      {job.status === 'FAILED' && <span className="mono">{job.errorMessage}</span>}
                    </div>
                  )}
                </div>
                {canManage && (
                  <button
                    className="btn btn-primary"
                    onClick={() => handleRun(rule)}
                    disabled={job && JOB_IN_PROGRESS.has(job.status)}
                    style={{ flexShrink: 0 }}
                  >
                    {job && JOB_IN_PROGRESS.has(job.status) ? 'Running…' : 'Run matching'}
                  </button>
                )}
              </div>
            );
          })
        )}
      </div>
    </>
  );
}
