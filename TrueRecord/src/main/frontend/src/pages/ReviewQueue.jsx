import { useEffect, useState } from 'react';
import { useParams, Link } from 'react-router-dom';
import api, { apiErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';

function scoreTone(score) {
  if (score >= 0.85) return 'success';
  if (score >= 0.7) return 'warning';
  return 'danger';
}

function fieldDiffers(a, b) {
  return (a ?? '').trim().toLowerCase() !== (b ?? '').trim().toLowerCase();
}

export default function ReviewQueue() {
  const { jobId } = useParams();
  const { hasAnyRole } = useAuth();
  const canReview = hasAnyRole(['ADMIN', 'DATA_MANAGER', 'REVIEWER']);

  const [candidates, setCandidates] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [keepChoice, setKeepChoice] = useState({}); // candidateId -> 'A' | 'B'
  const [fieldOverrides, setFieldOverrides] = useState({}); // candidateId -> { field: 'A'|'B' }
  const [busyId, setBusyId] = useState(null);
  const [tab, setTab] = useState('pending'); // pending | saved
  const [viewRecord, setViewRecord] = useState(null); // { label, record }
  const [linkNote, setLinkNote] = useState({}); // candidateId -> note text

  function refresh() {
    return api.get(`/matching-jobs/${jobId}/candidates`).then((r) => setCandidates(r.data));
  }

  useEffect(() => {
    setLoading(true);
    refresh().catch((err) => setError(apiErrorMessage(err))).finally(() => setLoading(false));
  }, [jobId]);

  const pending = candidates.filter((c) => c.status === 'PENDING_REVIEW');
  const savedForLater = candidates.filter((c) => c.status === 'SAVED_FOR_LATER');
  const visible = tab === 'pending' ? pending : savedForLater;

  function pickKeep(candidateId, side) {
    setKeepChoice((prev) => ({ ...prev, [candidateId]: side }));
    setFieldOverrides((prev) => ({ ...prev, [candidateId]: {} })); // reset per-field overrides when the overall pick changes
  }

  function setFieldOverride(candidateId, field, side) {
    setFieldOverrides((prev) => ({ ...prev, [candidateId]: { ...prev[candidateId], [field]: side } }));
  }

  function clearResolutionState(candidateId) {
    setKeepChoice((prev) => { const next = { ...prev }; delete next[candidateId]; return next; });
    setFieldOverrides((prev) => { const next = { ...prev }; delete next[candidateId]; return next; });
  }

  async function handleMerge(candidate) {
    const keep = keepChoice[candidate.id];
    if (!keep) return;
    const survivingRecordId = keep === 'A' ? candidate.recordA.id : candidate.recordB.id;
    // Only send overrides that actually differ from the overall "keep" choice -
    // e.g. keeping Record A overall, but pulling the phone number from B.
    const overridesForThisPair = fieldOverrides[candidate.id] ?? {};
    const overridesToSend = Object.fromEntries(
      Object.entries(overridesForThisPair).filter(([, side]) => side !== keep)
    );
    setBusyId(candidate.id);
    setError(null);
    try {
      await api.post(`/duplicate-candidates/${candidate.id}/merge`, {
        survivingRecordId,
        fieldOverrides: overridesToSend,
      });
      setCandidates((prev) => prev.filter((c) => c.id !== candidate.id));
      clearResolutionState(candidate.id);
    } catch (err) {
      setError(apiErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  }

  async function handleArchive(candidate) {
    const keep = keepChoice[candidate.id];
    if (!keep) return;
    const targetRecordId = keep === 'A' ? candidate.recordB.id : candidate.recordA.id;
    setBusyId(candidate.id);
    setError(null);
    try {
      await api.post(`/duplicate-candidates/${candidate.id}/archive`, null, { params: { recordId: targetRecordId } });
      setCandidates((prev) => prev.filter((c) => c.id !== candidate.id));
      clearResolutionState(candidate.id);
    } catch (err) {
      setError(apiErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  }

  async function handleDelete(candidate) {
    const keep = keepChoice[candidate.id];
    if (!keep) return;
    const targetRecordId = keep === 'A' ? candidate.recordB.id : candidate.recordA.id;
    if (!window.confirm('Permanently delete this record? This cannot be undone.')) return;
    setBusyId(candidate.id);
    setError(null);
    try {
      await api.delete(`/duplicate-candidates/${candidate.id}`, { params: { recordId: targetRecordId } });
      setCandidates((prev) => prev.filter((c) => c.id !== candidate.id));
      clearResolutionState(candidate.id);
    } catch (err) {
      setError(apiErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  }

  async function handleKeepSeparate(candidate) {
    setBusyId(candidate.id);
    setError(null);
    try {
      await api.post(`/duplicate-candidates/${candidate.id}/keep-separate`);
      setCandidates((prev) => prev.filter((c) => c.id !== candidate.id));
      clearResolutionState(candidate.id);
    } catch (err) {
      setError(apiErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  }

  async function handleLink(candidate) {
    setBusyId(candidate.id);
    setError(null);
    try {
      await api.post(`/duplicate-candidates/${candidate.id}/link`, { note: linkNote[candidate.id] || null });
      setCandidates((prev) => prev.filter((c) => c.id !== candidate.id));
      clearResolutionState(candidate.id);
    } catch (err) {
      setError(apiErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  }

  async function handleSaveForLater(candidate) {
    setBusyId(candidate.id);
    setError(null);
    try {
      await api.post(`/duplicate-candidates/${candidate.id}/save-for-later`);
      setCandidates((prev) => prev.map((c) => (c.id === candidate.id ? { ...c, status: 'SAVED_FOR_LATER' } : c)));
    } catch (err) {
      setError(apiErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  }

  async function handleReopen(candidate) {
    setBusyId(candidate.id);
    setError(null);
    try {
      await api.post(`/duplicate-candidates/${candidate.id}/reopen`);
      setCandidates((prev) => prev.map((c) => (c.id === candidate.id ? { ...c, status: 'PENDING_REVIEW' } : c)));
    } catch (err) {
      setError(apiErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  }

  async function handleIgnoreMatch(candidate) {
    setBusyId(candidate.id);
    setError(null);
    try {
      await api.post(`/duplicate-candidates/${candidate.id}/false-positive`, { reason: null });
      setCandidates((prev) => prev.filter((c) => c.id !== candidate.id));
      clearResolutionState(candidate.id);
    } catch (err) {
      setError(apiErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  }

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Review queue</h1>
          <p>View the existing record, then merge, link, archive, or dismiss each pair. Nothing is lost - anything set aside stays in "Saved for later."</p>
        </div>
      </div>

      {error && <div className="banner banner-danger">{error}</div>}

      <div style={{ display: 'flex', gap: 8, marginBottom: 16 }}>
        <button className={`btn${tab === 'pending' ? ' btn-primary' : ''}`} onClick={() => setTab('pending')}>
          Pending review ({pending.length})
        </button>
        <button className={`btn${tab === 'saved' ? ' btn-primary' : ''}`} onClick={() => setTab('saved')}>
          Saved for later ({savedForLater.length})
        </button>
      </div>

      {loading ? (
        <div className="panel"><div className="empty-state"><h3>Loading…</h3></div></div>
      ) : visible.length === 0 ? (
        <div className="panel">
          <div className="empty-state">
            <h3>{tab === 'pending' ? 'Nothing left to review' : 'Nothing saved for later'}</h3>
            <p>{tab === 'pending' ? 'Every candidate from this matching job has been resolved.' : 'Candidates you set aside for later investigation will show up here.'}</p>
          </div>
        </div>
      ) : (
        visible.map((candidate) => {
          const keep = keepChoice[candidate.id];
          const busy = busyId === candidate.id;
          const allFields = Array.from(new Set([
            ...Object.keys(candidate.recordA?.values ?? {}),
            ...Object.keys(candidate.recordB?.values ?? {}),
          ]));

          return (
            <div className="panel panel-padded" key={candidate.id} style={{ marginBottom: 16 }}>
              <div className="dismiss-row" style={{ marginBottom: 14 }}>
                <span className="score-badge"
                      style={{ backgroundColor: `var(--color-${scoreTone(candidate.compositeScore)}-soft)`, color: `var(--color-${scoreTone(candidate.compositeScore)})` }}>
                  {(candidate.compositeScore * 100).toFixed(0)}% match
                </span>
                <span className="field-hint">Row {candidate.recordA?.sourceRowNumber} vs Row {candidate.recordB?.sourceRowNumber}</span>
              </div>

              <table className="data-table" style={{ marginBottom: 16 }}>
                <thead>
                  <tr>
                    <th style={{ width: 140 }}>Field</th>
                    <th>
                      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}>
                        <label style={{ display: 'flex', alignItems: 'center', gap: 6, fontWeight: 600, cursor: 'pointer' }}>
                          <input type="radio" name={`keep-${candidate.id}`} checked={keep === 'A'} onChange={() => pickKeep(candidate.id, 'A')} />
                          Record A · row {candidate.recordA?.sourceRowNumber}
                        </label>
                        <button type="button" className="link-btn" onClick={() => setViewRecord({ label: 'Record A', record: candidate.recordA })}>
                          View
                        </button>
                      </div>
                    </th>
                    <th>
                      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}>
                        <label style={{ display: 'flex', alignItems: 'center', gap: 6, fontWeight: 600, cursor: 'pointer' }}>
                          <input type="radio" name={`keep-${candidate.id}`} checked={keep === 'B'} onChange={() => pickKeep(candidate.id, 'B')} />
                          Record B · row {candidate.recordB?.sourceRowNumber}
                        </label>
                        <button type="button" className="link-btn" onClick={() => setViewRecord({ label: 'Record B', record: candidate.recordB })}>
                          View
                        </button>
                      </div>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {allFields.map((field) => {
                    const a = candidate.recordA?.values?.[field];
                    const b = candidate.recordB?.values?.[field];
                    const differs = fieldDiffers(a, b);
                    const overrideForField = fieldOverrides[candidate.id]?.[field];
                    const effectiveChoice = overrideForField ?? keep; // defaults to the overall pick until overridden

                    return (
                      <tr key={field}>
                        <td className="mono field-hint">{field}</td>
                        <td
                          onClick={() => differs && keep && setFieldOverride(candidate.id, field, 'A')}
                          style={{
                            color: differs ? 'var(--color-warning)' : undefined,
                            cursor: differs && keep ? 'pointer' : undefined,
                            fontWeight: differs && effectiveChoice === 'A' ? 600 : 400,
                            background: differs && effectiveChoice === 'A' ? 'var(--color-accent-soft)' : undefined,
                          }}
                          title={differs && keep ? 'Use this value in the merged record' : undefined}
                        >
                          {a || '—'}
                        </td>
                        <td
                          onClick={() => differs && keep && setFieldOverride(candidate.id, field, 'B')}
                          style={{
                            color: differs ? 'var(--color-warning)' : undefined,
                            cursor: differs && keep ? 'pointer' : undefined,
                            fontWeight: differs && effectiveChoice === 'B' ? 600 : 400,
                            background: differs && effectiveChoice === 'B' ? 'var(--color-accent-soft)' : undefined,
                          }}
                          title={differs && keep ? 'Use this value in the merged record' : undefined}
                        >
                          {b || '—'}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
              {keep && allFields.filter((f) => fieldDiffers(candidate.recordA?.values?.[f], candidate.recordB?.values?.[f])).length > 0 && (
                <p className="field-hint" style={{ marginTop: -10, marginBottom: 16 }}>
                  Highlighted fields differ - click a value to pull it into the merged record instead of the default.
                </p>
              )}

              {canReview && tab === 'pending' && (
                <>
                  <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginBottom: 8 }}>
                    <button className="btn btn-primary" disabled={!keep || busy} onClick={() => handleMerge(candidate)} title="Combine information into a single master record">
                      Merge Records
                    </button>
                    <button className="btn" disabled={busy} onClick={() => handleLink(candidate)} title="Keep separate records but indicate they represent the same entity">
                      Link Records
                    </button>
                    <button className="btn" disabled={!keep || busy} onClick={() => handleArchive(candidate)} title="Remove the duplicate from active use while preserving it">
                      Archive Duplicate
                    </button>
                    <button className="btn btn-danger" disabled={!keep || busy} onClick={() => handleDelete(candidate)}>
                      Delete duplicate
                    </button>
                  </div>
                  <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', alignItems: 'center' }}>
                    <input
                      className="mono"
                      style={{ maxWidth: 220 }}
                      placeholder="Note for linking (optional)"
                      value={linkNote[candidate.id] || ''}
                      onChange={(e) => setLinkNote((prev) => ({ ...prev, [candidate.id]: e.target.value }))}
                    />
                    <button className="btn" disabled={busy} onClick={() => handleKeepSeparate(candidate)} title="Confirm they are different despite similarity">
                      Keep Both
                    </button>
                    <button className="btn" disabled={busy} onClick={() => handleSaveForLater(candidate)} title="Save for later investigation">
                      Mark as Potential Duplicate
                    </button>
                    <button className="btn" disabled={busy} onClick={() => handleIgnoreMatch(candidate)} style={{ marginLeft: 'auto' }} title="Dismiss the suggestion if it's a false positive">
                      Ignore Match
                    </button>
                  </div>
                </>
              )}
              {canReview && tab === 'pending' && !keep && (
                <p className="field-hint" style={{ marginTop: 8, marginBottom: 0 }}>
                  Merge, Archive, and Delete need a record selected above first. Link, Keep Both, Mark as Potential Duplicate, and Ignore Match don't.
                </p>
              )}
              {canReview && tab === 'saved' && (
                <button className="btn btn-primary" disabled={busy} onClick={() => handleReopen(candidate)}>
                  Move back to Pending Review
                </button>
              )}
            </div>
          );
        })
      )}

      {viewRecord && (
        <div className="modal-overlay" onClick={() => setViewRecord(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <div>
                <h3>{viewRecord.label}</h3>
                <p>Row {viewRecord.record?.sourceRowNumber} · status {viewRecord.record?.recordStatus}</p>
              </div>
              <button className="close-btn" onClick={() => setViewRecord(null)}>✕</button>
            </div>
            <div className="modal-body">
              <table className="data-table">
                <tbody>
                  {Object.entries(viewRecord.record?.values ?? {}).map(([field, value]) => (
                    <tr key={field}>
                      <td className="mono field-hint" style={{ width: 160 }}>{field}</td>
                      <td>{value || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}
    </>
  );
}
