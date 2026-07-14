const TONE_BY_STATUS = {
  COMPLETED: 'success',
  ACTIVE: 'success',
  VALID: 'success',
  UPLOADED: 'neutral',
  DETECTING_SCHEMA: 'accent',
  VALIDATING: 'accent',
  IMPORTING: 'accent',
  EXPIRED: 'warning',
  REVOKED: 'danger',
  INVALID_SIGNATURE: 'danger',
  FAILED: 'danger',
};

export default function StatusBadge({ status }) {
  const tone = TONE_BY_STATUS[status] || 'neutral';
  return <span className={`badge badge-${tone}`}>{status?.replaceAll('_', ' ')}</span>;
}
