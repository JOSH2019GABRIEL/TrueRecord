import { useEffect, useState, useRef } from 'react';
import { Link } from 'react-router-dom';
import api, { apiErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import StatusBadge from '../components/StatusBadge';

// Mirrors com.recordiq.service.connector.rest.RestApiAuthType exactly - the
// "value" is the literal enum constant the backend expects.
const AUTH_TYPES = [
  { value: 'NONE', label: 'No authentication', hint: 'Public or already-open endpoints.' },
  { value: 'BASIC', label: 'Username & password', hint: 'Sent as a Basic auth header.' },
  { value: 'BEARER', label: 'Bearer token', hint: 'Sent as Authorization: Bearer …' },
  { value: 'API_KEY_HEADER', label: 'API key header', hint: 'A custom header carries the key.' },
];

function emptyForm() {
  return {
    name: '',
    baseUrl: '',
    previewPath: '',
    downloadPath: '',
    pushPath: '',
    dataPath: '',
    timeoutSeconds: '',
    headers: [],
    authType: 'NONE',
    username: '',
    password: '',
    bearerToken: '',
    apiKeyHeaderName: '',
    apiKeyValue: '',
  };
}

function buildPayload(form) {
  const config = {
    baseUrl: form.baseUrl,
    previewPath: form.previewPath || null,
    downloadPath: form.downloadPath || null,
    pushPath: form.pushPath || null,
    dataPath: form.dataPath || '',
    staticHeaders: Object.fromEntries(form.headers.filter((h) => h.key).map((h) => [h.key, h.value])),
    timeoutSeconds: form.timeoutSeconds ? Number(form.timeoutSeconds) : null,
  };

  let credentials = { authType: form.authType };
  if (form.authType === 'BASIC') {
    credentials = { ...credentials, username: form.username, password: form.password };
  } else if (form.authType === 'BEARER') {
    credentials = { ...credentials, bearerToken: form.bearerToken };
  } else if (form.authType === 'API_KEY_HEADER') {
    credentials = { ...credentials, apiKeyHeaderName: form.apiKeyHeaderName, apiKeyValue: form.apiKeyValue };
  }

  return { name: form.name, type: 'REST_API', config, credentials };
}

// Common JDBC driver presets - selecting one pre-fills the driver class name
// and a URL template so people aren't hunting for the exact driver string.
const DB_PRESETS = [
  { value: 'postgresql', label: 'PostgreSQL', driverClassName: 'org.postgresql.Driver', urlTemplate: 'jdbc:postgresql://host:5432/database' },
  { value: 'mysql', label: 'MySQL', driverClassName: 'com.mysql.cj.jdbc.Driver', urlTemplate: 'jdbc:mysql://host:3306/database' },
  { value: 'mariadb', label: 'MariaDB', driverClassName: 'org.mariadb.jdbc.Driver', urlTemplate: 'jdbc:mariadb://host:3306/database' },
  { value: 'sqlserver', label: 'SQL Server', driverClassName: 'com.microsoft.sqlserver.jdbc.SQLServerDriver', urlTemplate: 'jdbc:sqlserver://host:1433;databaseName=database' },
];

function emptyDbForm() {
  return {
    name: '',
    preset: 'postgresql',
    jdbcUrl: '',
    driverClassName: DB_PRESETS[0].driverClassName,
    username: '',
    password: '',
    timeoutSeconds: '',
    selectedTable: null, // { schema, name, columns, suggestedQuery }
    previewQuery: '',
    downloadQuery: '',
  };
}

function buildDbPayload(form) {
  return {
    name: form.name,
    type: 'DATABASE',
    config: {
      jdbcUrl: form.jdbcUrl,
      driverClassName: form.driverClassName,
      previewQuery: form.previewQuery,
      downloadQuery: form.downloadQuery,
      queryTimeoutSeconds: form.timeoutSeconds ? Number(form.timeoutSeconds) : null,
    },
    credentials: { username: form.username, password: form.password },
  };
}

function maskedDbPayload(payload) {
  return { ...payload, credentials: { ...payload.credentials, password: payload.credentials.password ? '••••••' : '' } };
}

function maskedPayload(payload) {
  const c = payload.credentials;
  const masked = { ...c };
  if (masked.password) masked.password = '••••••';
  if (masked.bearerToken) masked.bearerToken = '••••••';
  if (masked.apiKeyValue) masked.apiKeyValue = '••••••';
  return { ...payload, credentials: masked };
}

// --- tiny inline icons (no icon library in this project) -----------------
const Icon = {
  refresh: (p) => (
    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" {...p}>
      <path d="M21 12a9 9 0 1 1-2.6-6.4M21 4v5h-5" />
    </svg>
  ),
  eye: (p) => (
    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}>
      <path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7-10-7-10-7Z" /><circle cx="12" cy="12" r="3" />
    </svg>
  ),
  download: (p) => (
    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}>
      <path d="M12 3v12m0 0-4-4m4 4 4-4M4 19h16" />
    </svg>
  ),
  trash: (p) => (
    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}>
      <path d="M4 7h16M9 7V4h6v3m-8 0 1 13h8l1-13" />
    </svg>
  ),
  plus: (p) => (
    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" {...p}>
      <path d="M12 5v14M5 12h14" />
    </svg>
  ),
  x: (p) => (
    <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" {...p}>
      <path d="M6 6l12 12M18 6 6 18" />
    </svg>
  ),
  copy: (p) => (
    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}>
      <rect x="9" y="9" width="12" height="12" rx="2" /><path d="M5 15V5a2 2 0 0 1 2-2h10" />
    </svg>
  ),
  check: (p) => (
    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round" {...p}>
      <path d="M20 6 9 17l-5-5" />
    </svg>
  ),
};

/** Searchable dropdown for picking a table out of a potentially long list. */
function TableCombobox({ tables, selected, onSelect }) {
  const [query, setQuery] = useState('');
  const [open, setOpen] = useState(false);
  const boxRef = useRef(null);

  useEffect(() => {
    function onClickOutside(e) {
      if (boxRef.current && !boxRef.current.contains(e.target)) setOpen(false);
    }
    document.addEventListener('mousedown', onClickOutside);
    return () => document.removeEventListener('mousedown', onClickOutside);
  }, []);

  const filtered = tables.filter((t) => {
    const label = t.schema ? `${t.schema}.${t.name}` : t.name;
    return label.toLowerCase().includes(query.toLowerCase());
  });

  function select(t) {
    onSelect(t);
    setQuery('');
    setOpen(false);
  }

  const selectedLabel = selected ? (selected.schema ? `${selected.schema}.${selected.name}` : selected.name) : '';

  return (
    <div className="combobox" ref={boxRef}>
      <input
        className="mono"
        placeholder={selectedLabel || `Search ${tables.length} table${tables.length === 1 ? '' : 's'}…`}
        value={open ? query : selectedLabel}
        onFocus={() => { setOpen(true); setQuery(''); }}
        onChange={(e) => { setQuery(e.target.value); setOpen(true); }}
      />
      {open && (
        <div className="combobox-panel">
          {filtered.length === 0 ? (
            <div className="combobox-empty">No tables match "{query}"</div>
          ) : (
            filtered.map((t) => (
              <button
                type="button"
                key={`${t.schema}.${t.name}`}
                className={`combobox-option${selected?.name === t.name && selected?.schema === t.schema ? ' active' : ''}`}
                onClick={() => select(t)}
              >
                <span>{t.schema ? `${t.schema}.${t.name}` : t.name}</span>
                <span className="field-hint">{t.columns.length} cols</span>
              </button>
            ))
          )}
        </div>
      )}
    </div>
  );
}

export default function ConnectorManager() {
  const { hasAnyRole } = useAuth();
  const canManage = hasAnyRole(['ADMIN', 'DATA_MANAGER']);

  const [connectors, setConnectors] = useState([]);
  const [projects, setProjects] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [view, setView] = useState('list'); // list | create
  const [connectorKind, setConnectorKind] = useState('REST_API'); // REST_API | DATABASE
  const [form, setForm] = useState(emptyForm());
  const [dbForm, setDbForm] = useState(emptyDbForm());
  const [tables, setTables] = useState(null); // null until "List tables" is run
  const [listingTables, setListingTables] = useState(false);
  const [tablesError, setTablesError] = useState(null);
  const [creating, setCreating] = useState(false);
  const [testingId, setTestingId] = useState(null);
  const [previewModal, setPreviewModal] = useState(null); // { loading, data, error }
  const [importModal, setImportModal] = useState(null); // { connector, projectId, newDatasetName, submitting, result }
  const [copied, setCopied] = useState(false);

  function refresh() {
    return api.get('/connectors').then((r) => setConnectors(r.data));
  }

  useEffect(() => {
    setLoading(true);
    Promise.all([refresh(), api.get('/projects').then((r) => setProjects(r.data))])
      .catch((err) => setError(apiErrorMessage(err)))
      .finally(() => setLoading(false));
  }, []);

  const payload = buildPayload(form);

  function patch(fields) {
    setForm((f) => ({ ...f, ...fields }));
  }
  function addHeader() {
    setForm((f) => ({ ...f, headers: [...f.headers, { key: '', value: '' }] }));
  }
  function updateHeader(idx, field, val) {
    setForm((f) => ({ ...f, headers: f.headers.map((h, i) => (i === idx ? { ...h, [field]: val } : h)) }));
  }
  function removeHeader(idx) {
    setForm((f) => ({ ...f, headers: f.headers.filter((_, i) => i !== idx) }));
  }

  async function handleCreate(e) {
    e.preventDefault();
    setError(null);
    setCreating(true);
    try {
      await api.post('/connectors', payload);
      setForm(emptyForm());
      setView('list');
      await refresh();
    } catch (err) {
      setError(apiErrorMessage(err));
    } finally {
      setCreating(false);
    }
  }

  function patchDb(fields) {
    setDbForm((f) => ({ ...f, ...fields }));
  }

  function applyPreset(presetValue) {
    const preset = DB_PRESETS.find((p) => p.value === presetValue);
    patchDb({ preset: presetValue, driverClassName: preset.driverClassName, jdbcUrl: preset.urlTemplate });
    setTables(null);
  }

  async function handleListTables() {
    setListingTables(true);
    setTablesError(null);
    setTables(null);
    try {
      const { data } = await api.post('/connectors/database/tables', {
        jdbcUrl: dbForm.jdbcUrl,
        driverClassName: dbForm.driverClassName,
        username: dbForm.username,
        password: dbForm.password,
      });
      setTables(data);
    } catch (err) {
      setTablesError(apiErrorMessage(err));
    } finally {
      setListingTables(false);
    }
  }

  function pickTable(table) {
    patchDb({
      selectedTable: table,
      previewQuery: table.suggestedQuery,
      downloadQuery: table.suggestedQuery,
    });
  }

  async function handleCreateDb(e) {
    e.preventDefault();
    setError(null);
    setCreating(true);
    try {
      await api.post('/connectors', buildDbPayload(dbForm));
      setDbForm(emptyDbForm());
      setTables(null);
      setView('list');
      await refresh();
    } catch (err) {
      setError(apiErrorMessage(err));
    } finally {
      setCreating(false);
    }
  }

  async function handleTest(connector) {
    setTestingId(connector.id);
    try {
      const { data } = await api.post(`/connectors/${connector.id}/test`);
      setConnectors((prev) => prev.map((c) => (c.id === connector.id ? data : c)));
    } catch (err) {
      setError(apiErrorMessage(err));
    } finally {
      setTestingId(null);
    }
  }

  async function handlePreview(connector) {
    setPreviewModal({ connector, loading: true, data: null, error: null });
    try {
      const { data } = await api.get(`/connectors/${connector.id}/preview`, { params: { maxRows: 20 } });
      setPreviewModal({ connector, loading: false, data, error: null });
    } catch (err) {
      setPreviewModal({ connector, loading: false, data: null, error: apiErrorMessage(err) });
    }
  }

  async function handleDelete(connector) {
    if (!window.confirm(`Delete connector "${connector.name}"? This can't be undone.`)) return;
    try {
      await api.delete(`/connectors/${connector.id}`);
      setConnectors((prev) => prev.filter((c) => c.id !== connector.id));
    } catch (err) {
      setError(apiErrorMessage(err));
    }
  }

  async function handleImportSubmit() {
    const { connector, projectId, newDatasetName } = importModal;
    setImportModal((m) => ({ ...m, submitting: true }));
    try {
      const { data } = await api.post(`/connectors/${connector.id}/import`, { projectId, newDatasetName });
      setImportModal((m) => ({
        ...m,
        submitting: false,
        jobId: data.id,
        datasetId: data.datasetId,
        jobStatus: data.status,
        result: { ok: true, message: 'Import started - pulling data from the connector now.' },
      }));
    } catch (err) {
      setImportModal((m) => ({ ...m, submitting: false, result: { ok: false, message: apiErrorMessage(err) } }));
    }
  }

  // Once an import job is running, poll it so the modal can offer a direct
  // "go set up matching" link the moment it finishes, instead of making the
  // person hunt down the dataset separately.
  const importPollRef = useRef(null);
  useEffect(() => {
    const inProgress = importModal?.jobId && !['COMPLETED', 'FAILED'].includes(importModal.jobStatus);
    if (inProgress && !importPollRef.current) {
      importPollRef.current = setInterval(async () => {
        try {
          const { data } = await api.get(`/imports/${importModal.jobId}`);
          setImportModal((m) => (m ? { ...m, jobStatus: data.status, jobDetail: data } : m));
        } catch {
          // transient poll failure - try again next tick rather than surfacing an error
        }
      }, 2000);
    }
    if (!inProgress && importPollRef.current) {
      clearInterval(importPollRef.current);
      importPollRef.current = null;
    }
    return () => {
      if (importPollRef.current) { clearInterval(importPollRef.current); importPollRef.current = null; }
    };
  }, [importModal?.jobId, importModal?.jobStatus]);

  function copyJson() {
    navigator.clipboard?.writeText(JSON.stringify(payload, null, 2));
    setCopied(true);
    setTimeout(() => setCopied(false), 1400);
  }

  return (
    <>
      {view === 'list' ? (
        <>
          <div className="page-header">
            <div>
              <h1>Connectors</h1>
              <p>External data sources RecordIQ can pull records from before matching. Test a connector any time to confirm it still works.</p>
            </div>
            {canManage && (
              <button className="btn btn-primary" onClick={() => setView('create')}>
                <Icon.plus /> New connector
              </button>
            )}
          </div>

          {error && <div className="banner banner-danger">{error}</div>}

          <div className="panel">
            {loading ? (
              <div className="empty-state"><h3>Loading…</h3></div>
            ) : connectors.length === 0 ? (
              <div className="empty-state">
                <h3>No connectors yet</h3>
                <p>Add one to start pulling data in automatically instead of uploading files by hand.</p>
              </div>
            ) : (
              connectors.map((c) => (
                <div className="row-card" key={c.id}>
                  <div style={{ minWidth: 0 }}>
                    <div className="row-card-title">
                      <span>{c.name}</span>
                      <StatusBadge status={c.status} />
                    </div>
                    <div className="row-card-sub mono">{c.config?.baseUrl}</div>
                    {c.lastTestMessage && (
                      <div className="row-card-sub" style={{ marginTop: 4 }}>{c.lastTestMessage}</div>
                    )}
                  </div>
                  {canManage && (
                    <div className="row-card-actions">
                      <button
                        className={`icon-btn${testingId === c.id ? ' spinning' : ''}`}
                        onClick={() => handleTest(c)}
                        disabled={testingId === c.id}
                        title="Test connection"
                      >
                        <Icon.refresh />
                      </button>
                      <button className="icon-btn" onClick={() => handlePreview(c)} title="Preview data">
                        <Icon.eye />
                      </button>
                      <button
                        className="icon-btn"
                        onClick={() => setImportModal({ connector: c, projectId: '', newDatasetName: `${c.name} import`, submitting: false, result: null })}
                        disabled={c.status !== 'CONNECTED'}
                        title={c.status === 'CONNECTED' ? 'Import now' : 'Test the connection successfully before importing'}
                      >
                        <Icon.download />
                      </button>
                      <button className="icon-btn danger" onClick={() => handleDelete(c)} title="Delete connector">
                        <Icon.trash />
                      </button>
                    </div>
                  )}
                </div>
              ))
            )}
          </div>
        </>
      ) : (
        <>
          <div className="page-header">
            <div>
              <h1>New connector</h1>
              <p>Points RecordIQ at a JSON API or a database. Other connector types will appear here as they're added.</p>
            </div>
            <button className="btn" onClick={() => setView('list')}>Cancel</button>
          </div>

          {error && <div className="banner banner-danger">{error}</div>}

          <div className="option-grid" style={{ maxWidth: 420, marginBottom: 20 }}>
            <button
              type="button"
              className={`option-card${connectorKind === 'REST_API' ? ' selected' : ''}`}
              onClick={() => setConnectorKind('REST_API')}
            >
              <span className="option-card-label">REST API</span>
              <span className="option-card-hint">Any JSON endpoint</span>
            </button>
            <button
              type="button"
              className={`option-card${connectorKind === 'DATABASE' ? ' selected' : ''}`}
              onClick={() => setConnectorKind('DATABASE')}
            >
              <span className="option-card-label">Database</span>
              <span className="option-card-hint">Postgres, MySQL, SQL Server…</span>
            </button>
          </div>

          {connectorKind === 'DATABASE' ? (
            <form onSubmit={handleCreateDb}>
              <div className="split-layout">
                <div>
                  <div className="panel panel-padded">
                    <div className="field">
                      <label htmlFor="db-name">Connector name</label>
                      <input id="db-name" value={dbForm.name} onChange={(e) => patchDb({ name: e.target.value })}
                             placeholder="e.g. Program Postgres - Beneficiaries" required />
                    </div>
                    <div className="field">
                      <label>Database type</label>
                      <div className="option-grid">
                        {DB_PRESETS.map((p) => (
                          <button
                            type="button"
                            key={p.value}
                            className={`option-card${dbForm.preset === p.value ? ' selected' : ''}`}
                            onClick={() => applyPreset(p.value)}
                          >
                            <span className="option-card-label">{p.label}</span>
                          </button>
                        ))}
                      </div>
                    </div>
                    <div className="field">
                      <label htmlFor="db-url">JDBC URL</label>
                      <input id="db-url" className="mono" value={dbForm.jdbcUrl}
                             onChange={(e) => { patchDb({ jdbcUrl: e.target.value }); setTables(null); }} required />
                    </div>
                    <div className="field-row-2">
                      <div className="field">
                        <label htmlFor="db-user">Username</label>
                        <input id="db-user" value={dbForm.username}
                               onChange={(e) => { patchDb({ username: e.target.value }); setTables(null); }} />
                      </div>
                      <div className="field">
                        <label htmlFor="db-pass">Password</label>
                        <input id="db-pass" type="password" value={dbForm.password}
                               onChange={(e) => { patchDb({ password: e.target.value }); setTables(null); }} />
                      </div>
                    </div>
                    <div className="field" style={{ marginBottom: 0, maxWidth: 200 }}>
                      <label htmlFor="db-timeout">Query timeout (seconds)</label>
                      <input id="db-timeout" type="number" min="1" className="mono" value={dbForm.timeoutSeconds}
                             onChange={(e) => patchDb({ timeoutSeconds: e.target.value })} placeholder="30" />
                    </div>
                  </div>

                  <div className="panel panel-padded">
                    <div className="panel-section-head">
                      <h4>Choose a table</h4>
                      <button type="button" className="btn" onClick={handleListTables}
                              disabled={!dbForm.jdbcUrl || listingTables}>
                        {listingTables ? 'Listing tables…' : 'List tables'}
                      </button>
                    </div>

                    {tablesError && <div className="banner banner-danger" style={{ marginBottom: 12 }}>{tablesError}</div>}

                    {tables === null ? (
                      <p className="field-hint">Enter your connection details above, then list tables to pick one instead of writing SQL.</p>
                    ) : tables.length === 0 ? (
                      <p className="field-hint">No tables found (or none visible to this user).</p>
                    ) : (
                      <TableCombobox tables={tables} selected={dbForm.selectedTable} onSelect={pickTable} />
                    )}

                    {dbForm.selectedTable && (
                      <div style={{ marginTop: 14 }}>
                        <div className="field">
                          <label htmlFor="db-preview-query">Preview / download query</label>
                          <input id="db-preview-query" className="mono" value={dbForm.previewQuery}
                                 onChange={(e) => patchDb({ previewQuery: e.target.value, downloadQuery: e.target.value })} />
                          <span className="field-hint">Auto-filled from the table you picked - edit if you want to narrow columns or add a WHERE clause.</span>
                        </div>
                        <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6 }}>
                          {dbForm.selectedTable.columns.map((c) => (
                            <span key={c.name} className="badge badge-neutral mono" style={{ fontWeight: 400 }}>
                              {c.name} <span style={{ opacity: 0.6 }}>· {c.type}</span>
                            </span>
                          ))}
                        </div>
                      </div>
                    )}
                  </div>
                </div>

                <div className="split-side">
                  <div className="code-panel">
                    <div className="code-panel-head">
                      <span className="code-panel-title">Request payload</span>
                    </div>
                    <pre>{JSON.stringify(maskedDbPayload(buildDbPayload(dbForm)), null, 2)}</pre>
                  </div>
                  <button
                    className="btn btn-primary"
                    disabled={!dbForm.name.trim() || !dbForm.jdbcUrl.trim() || !dbForm.previewQuery.trim() || creating}
                    style={{ width: '100%', justifyContent: 'center' }}
                  >
                    {creating ? 'Creating…' : 'Create connector'}
                  </button>
                </div>
              </div>
            </form>
          ) : (
            <form onSubmit={handleCreate}>
              <div className="split-layout">
                <div>
                <div className="panel panel-padded">
                  <div className="field">
                    <label htmlFor="c-name">Connector name</label>
                    <input id="c-name" value={form.name} onChange={(e) => patch({ name: e.target.value })}
                           placeholder="e.g. Facility Registry API" required />
                  </div>
                  <div className="field">
                    <label htmlFor="c-baseurl">Base URL</label>
                    <input id="c-baseurl" className="mono" value={form.baseUrl} onChange={(e) => patch({ baseUrl: e.target.value })}
                           placeholder="https://api.example.org" required />
                  </div>
                  <div className="field-row-2">
                    <div className="field">
                      <label htmlFor="c-preview">Preview path</label>
                      <input id="c-preview" className="mono" value={form.previewPath} onChange={(e) => patch({ previewPath: e.target.value })}
                             placeholder="/records?limit=20" />
                      <span className="field-hint">Used for a quick sample and the connection test.</span>
                    </div>
                    <div className="field">
                      <label htmlFor="c-download">Download path</label>
                      <input id="c-download" className="mono" value={form.downloadPath} onChange={(e) => patch({ downloadPath: e.target.value })}
                             placeholder="/records" />
                      <span className="field-hint">Used to pull the full dataset on import.</span>
                    </div>
                  </div>
                  <div className="field-row-2">
                    <div className="field">
                      <label htmlFor="c-datapath">Data path</label>
                      <input id="c-datapath" className="mono" value={form.dataPath} onChange={(e) => patch({ dataPath: e.target.value })}
                             placeholder="results" />
                      <span className="field-hint">Dot path to the record array. Leave blank if the response is the array itself.</span>
                    </div>
                    <div className="field">
                      <label htmlFor="c-timeout">Timeout (seconds)</label>
                      <input id="c-timeout" type="number" min="1" className="mono" value={form.timeoutSeconds}
                             onChange={(e) => patch({ timeoutSeconds: e.target.value })} placeholder="30" />
                      <span className="field-hint">Optional - falls back to the server default.</span>
                    </div>
                  </div>
                  <div className="field">
                    <label htmlFor="c-push">Push path (optional)</label>
                    <input id="c-push" className="mono" value={form.pushPath} onChange={(e) => patch({ pushPath: e.target.value })}
                           placeholder="/records/bulk" />
                    <span className="field-hint">Only needed to send cleaned data back to this source.</span>
                  </div>
                </div>

                <div className="panel panel-padded">
                  <div className="panel-section-head">
                    <h4>Static headers</h4>
                    <button type="button" className="link-btn" onClick={addHeader}><Icon.plus /> Add header</button>
                  </div>
                  {form.headers.length === 0 ? (
                    <p className="field-hint">No extra headers sent on every request.</p>
                  ) : (
                    form.headers.map((h, idx) => (
                      <div className="inline-fields" key={idx} style={{ marginBottom: 8 }}>
                        <div className="field" style={{ marginBottom: 0 }}>
                          <input className="mono" placeholder="X-Client-Id" value={h.key}
                                 onChange={(e) => updateHeader(idx, 'key', e.target.value)} />
                        </div>
                        <div className="field" style={{ marginBottom: 0 }}>
                          <input className="mono" placeholder="value" value={h.value}
                                 onChange={(e) => updateHeader(idx, 'value', e.target.value)} />
                        </div>
                        <button type="button" className="icon-btn danger" onClick={() => removeHeader(idx)}><Icon.trash /></button>
                      </div>
                    ))
                  )}
                </div>

                <div className="panel panel-padded">
                  <div className="panel-section-head"><h4>Authentication</h4></div>
                  <div className="option-grid">
                    {AUTH_TYPES.map((a) => (
                      <button
                        type="button"
                        key={a.value}
                        className={`option-card${form.authType === a.value ? ' selected' : ''}`}
                        onClick={() => patch({ authType: a.value })}
                      >
                        <span className="option-card-label">{a.label}</span>
                        <span className="option-card-hint">{a.hint}</span>
                      </button>
                    ))}
                  </div>

                  {form.authType === 'BASIC' && (
                    <div className="field-row-2" style={{ marginTop: 16 }}>
                      <div className="field">
                        <label>Username</label>
                        <input value={form.username} onChange={(e) => patch({ username: e.target.value })} />
                      </div>
                      <div className="field">
                        <label>Password</label>
                        <input type="password" value={form.password} onChange={(e) => patch({ password: e.target.value })} />
                      </div>
                    </div>
                  )}
                  {form.authType === 'BEARER' && (
                    <div className="field" style={{ marginTop: 16 }}>
                      <label>Bearer token</label>
                      <input type="password" className="mono" value={form.bearerToken} onChange={(e) => patch({ bearerToken: e.target.value })} />
                    </div>
                  )}
                  {form.authType === 'API_KEY_HEADER' && (
                    <div className="field-row-2" style={{ marginTop: 16 }}>
                      <div className="field">
                        <label>Header name</label>
                        <input className="mono" placeholder="X-API-Key" value={form.apiKeyHeaderName}
                               onChange={(e) => patch({ apiKeyHeaderName: e.target.value })} />
                      </div>
                      <div className="field">
                        <label>Key value</label>
                        <input type="password" className="mono" value={form.apiKeyValue} onChange={(e) => patch({ apiKeyValue: e.target.value })} />
                      </div>
                    </div>
                  )}
                  {form.authType !== 'NONE' && (
                    <div className="banner banner-accent" style={{ marginTop: 16, marginBottom: 0 }}>
                      Credentials are encrypted at rest and never shown again after saving.
                    </div>
                  )}
                </div>
              </div>

              <div className="split-side">
                <div className="code-panel">
                  <div className="code-panel-head">
                    <span className="code-panel-title">Request payload</span>
                    <button type="button" className="link-btn" onClick={copyJson}>
                      {copied ? <Icon.check /> : <Icon.copy />} {copied ? 'Copied' : 'Copy'}
                    </button>
                  </div>
                  <pre>{JSON.stringify(maskedPayload(payload), null, 2)}</pre>
                </div>
                <button className="btn btn-primary" disabled={!form.name.trim() || !form.baseUrl.trim() || creating} style={{ width: '100%', justifyContent: 'center' }}>
                  {creating ? 'Creating…' : 'Create connector'}
                </button>
              </div>
            </div>
          </form>
          )}
        </>
      )}

      {previewModal && (
        <div className="modal-overlay" onClick={() => setPreviewModal(null)}>
          <div className="modal modal-wide" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <div>
                <h3>Data preview</h3>
                <p>{previewModal.connector.name}{previewModal.data ? ` · showing ${previewModal.data.sampleRows.length} of ${previewModal.data.estimatedTotalRows != null ? previewModal.data.estimatedTotalRows.toLocaleString() : 'an unknown number of'} rows` : ''}</p>
              </div>
              <button className="close-btn" onClick={() => setPreviewModal(null)}><Icon.x /></button>
            </div>
            <div className="modal-body">
              {previewModal.loading ? (
                <p className="field-hint">Fetching sample…</p>
              ) : previewModal.error ? (
                <div className="banner banner-danger" style={{ marginBottom: 0 }}>{previewModal.error}</div>
              ) : previewModal.data.headers.length === 0 ? (
                <div className="empty-state"><h3>No records returned</h3></div>
              ) : (
                <table className="data-table">
                  <thead>
                    <tr>{previewModal.data.headers.map((h) => <th key={h}>{h}</th>)}</tr>
                  </thead>
                  <tbody>
                    {previewModal.data.sampleRows.map((row, i) => (
                      <tr key={i}>
                        {row.map((cell, j) => <td key={j} className="mono">{cell ?? '—'}</td>)}
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </div>
          </div>
        </div>
      )}

      {importModal && (
        <div className="modal-overlay" onClick={() => setImportModal(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <div>
                <h3>Import from {importModal.connector.name}</h3>
                <p>Pulls the full dataset and starts an import job.</p>
              </div>
              <button className="close-btn" onClick={() => setImportModal(null)}><Icon.x /></button>
            </div>
            <div className="modal-body">
              {importModal.result ? (
                <>
                  <div className={`banner ${importModal.result.ok ? 'banner-accent' : 'banner-danger'}`} style={{ marginBottom: importModal.jobId ? 16 : 0 }}>
                    {importModal.result.message}
                  </div>
                  {importModal.jobId && (
                    <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                      <StatusBadge status={importModal.jobStatus} />
                      {importModal.jobStatus === 'COMPLETED' && (
                        <span className="mono field-hint">
                          {importModal.jobDetail?.validRows?.toLocaleString()} valid rows landed
                        </span>
                      )}
                      {importModal.jobStatus === 'FAILED' && (
                        <span className="field-hint">{importModal.jobDetail?.errorMessage}</span>
                      )}
                      {!['COMPLETED', 'FAILED'].includes(importModal.jobStatus) && (
                        <span className="field-hint">Pulling and validating rows…</span>
                      )}
                    </div>
                  )}
                  {importModal.jobStatus === 'COMPLETED' && importModal.datasetId && (
                    <Link
                      to={`/datasets/${importModal.datasetId}/matching`}
                      className="btn btn-primary"
                      style={{ width: '100%', justifyContent: 'center', marginTop: 16 }}
                      onClick={() => setImportModal(null)}
                    >
                      Set up matching for this dataset →
                    </Link>
                  )}
                </>
              ) : (
                <>
                  <div className="field">
                    <label htmlFor="i-project">Project</label>
                    <select id="i-project" value={importModal.projectId}
                            onChange={(e) => setImportModal((m) => ({ ...m, projectId: e.target.value }))} required>
                      <option value="">Select a project…</option>
                      {projects.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
                    </select>
                  </div>
                  <div className="field" style={{ marginBottom: 0 }}>
                    <label htmlFor="i-name">New dataset name</label>
                    <input id="i-name" value={importModal.newDatasetName}
                           onChange={(e) => setImportModal((m) => ({ ...m, newDatasetName: e.target.value }))} />
                  </div>
                </>
              )}
            </div>
            <div className="modal-footer">
              {importModal.result ? (
                <button className="btn btn-primary" style={{ width: '100%', justifyContent: 'center' }} onClick={() => setImportModal(null)}>Done</button>
              ) : (
                <button
                  className="btn btn-primary"
                  style={{ width: '100%', justifyContent: 'center' }}
                  disabled={!importModal.projectId || importModal.submitting}
                  onClick={handleImportSubmit}
                >
                  {importModal.submitting ? 'Starting import…' : 'Start import'}
                </button>
              )}
            </div>
          </div>
        </div>
      )}
    </>
  );
}
