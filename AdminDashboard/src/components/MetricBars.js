import './MetricBars.css';

export default function MetricBars({ title, values }) {
  const max = Math.max(...values, 1);

  return (
    <article className="chart-panel">
      <h2>{title}</h2>
      <div className="bars">
        {values.map((value, index) => (
          <div className="bar" key={index}>
            <span style={{ height: `${Math.max(8, (Number(value) / max) * 100)}%` }} />
            <small>{Number(value).toFixed(0)}</small>
          </div>
        ))}
      </div>
    </article>
  );
}
