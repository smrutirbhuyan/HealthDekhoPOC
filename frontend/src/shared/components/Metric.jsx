export default function Metric({ label, value, note, icon: Icon, tone = 'green' }) {
  return (
    <div className="metric">
      <div className={`metric-icon metric-${tone}`}><Icon size={18} /></div>
      <div>
        <p>{label}</p>
        <strong>{value}</strong>
        <span>{note}</span>
      </div>
    </div>
  );
}