import { useEffect, useState } from 'react';
import api, { apiErrorMessage } from '../api/client';
import StatusBadge from '../components/StatusBadge';

export default function License() {
  const [license, setLicense] = useState(undefined); // undefined = loading, null = none
  const [form, setForm] = useState({ signedPayloadBase64: '', signatureBase64: '' });
  const [error, setError] = useState(null);
  const [success, setSuccess] = useState(null);

  function refresh() {
    api.get('/license').then((r) => setLicense(r.data)).catch(() => setLicense(null));
  }

  useEffect(refresh, []);

  async function handleApply(e) {
    e.preventDefault();
    setError(null);
    setSuccess(null);
    try {
      await api.post('/license', form);
      setForm({ signedPayloadBase64: '', signatureBase64: '' });
      setSuccess('License applied successfully.');
      refresh();
    } catch (err) {
      setError(apiErrorMessage(err));
    }
  }

  return (
    <>
      <div className="page-header">
        <div>
          <h1>License</h1>
          <p>RecordIQ licenses are signed files issued by your RecordIQ representative and verified offline.</p>
        </div>
      </div>

      {license && (
        <div className="panel panel-padded" style={{ marginBottom: 16 }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
            <div>
              <div className="mono" style={{ marginBottom: 6 }}>{license.licenseKey}</div>
              <div style={{ fontFamily: 'var(--font-display)', fontSize: 18 }}>{license.tier?.replaceAll('_', ' ')}</div>
            </div>
            <StatusBadge status={license.status} />
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 16, marginTop: 20 }}>
            <Field label="Expires" value={new Date(license.expiresAt).toLocaleDateString()} />
            <Field label="Max users" value={license.maxUsers ?? 'Unlimited'} />
            <Field label="Max records" value={license.maxRecords ? license.maxRecords.toLocaleString() : 'Unlimited'} />
          </div>
          {!license.machineFingerprintMatches && (
            <div className="banner banner-danger" style={{ marginTop: 16 }}>
              This license's machine fingerprint does not match this deployment.
            </div>
          )}
        </div>
      )}

      {license === null && (
        <div className="banner banner-accent">No active license applied yet. Apply one below to get started.</div>
      )}

      <div className="panel panel-padded">
        <h3 style={{ fontFamily: 'var(--font-display)', fontSize: 15, marginBottom: 12 }}>Apply a license</h3>
        {error && <div className="banner banner-danger">{error}</div>}
        {success && <div className="banner banner-accent">{success}</div>}
        <form onSubmit={handleApply}>
          <div className="field">
            <label htmlFor="signedPayloadBase64">Signed payload (Base64)</label>
            <textarea id="signedPayloadBase64" rows={3} value={form.signedPayloadBase64}
                      onChange={(e) => setForm({ ...form, signedPayloadBase64: e.target.value })} required />
          </div>
          <div className="field">
            <label htmlFor="signatureBase64">Signature (Base64)</label>
            <textarea id="signatureBase64" rows={3} value={form.signatureBase64}
                      onChange={(e) => setForm({ ...form, signatureBase64: e.target.value })} required />
            <span className="field-hint">Both values come from the license file your RecordIQ representative sent you.</span>
          </div>
          <button className="btn btn-primary">Apply license</button>
        </form>
      </div>
    </>
  );
}

function Field({ label, value }) {
  return (
    <div>
      <div style={{ fontSize: 11.5, color: 'var(--color-text-faint)', marginBottom: 4 }}>{label}</div>
      <div className="mono" style={{ fontSize: 13.5, color: 'var(--color-text)' }}>{value}</div>
    </div>
  );
}
