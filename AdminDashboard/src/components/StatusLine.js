import './StatusLine.css';

export default function StatusLine({ loading, error }) {
  if (loading) return <p className="status">Loading live data...</p>;
  if (error) return <p className="error">{error}</p>;
  return null;
}
