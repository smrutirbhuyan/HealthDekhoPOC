export default function Status({ value }) {
  const normalized = String(value || 'PENDING').toLowerCase().replaceAll('_', '-');
  return <span className={`status status-${normalized}`}>{String(value || 'PENDING').replaceAll('_', ' ')}</span>;
}