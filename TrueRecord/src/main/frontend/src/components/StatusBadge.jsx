const TONE_BY_STATUS = {
  COMPLETED: 'success',
  ACTIVE: 'success',
  VALID: 'success',
  CONNECTED: 'success',
  UPLOADED: 'neutral',
  PENDING_TEST: 'neutral',
  PENDING_REVIEW: 'neutral',
  DISCONNECTED: 'neutral',
  DETECTING_SCHEMA: 'accent',
  VALIDATING: 'accent',
  IMPORTING: 'accent',
  PENDING: 'accent',
  RUNNING: 'accent',
  MERGED: 'success',
  ARCHIVED: 'warning',
  KEPT_SEPARATE: 'neutral',
  LINKED: 'accent',
  SAVED_FOR_LATER: 'warning',
  DELETED: 'danger',
  EXPIRED: 'warning',
  REVOKED: 'danger',
  INVALID_SIGNATURE: 'danger',
  FAILED: 'danger',
  ERROR: 'danger',
};

export default function StatusBadge({ status }) {
  const tone = TONE_BY_STATUS[status] || 'neutral';
  return <span className={`badge badge-${tone}`}>{status?.replaceAll('_', ' ')}</span>;
}
