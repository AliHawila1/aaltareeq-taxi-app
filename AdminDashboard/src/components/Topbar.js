import './Topbar.css';

export default function Topbar({ title, children }) {
  return (
    <header className="topbar">
      <div>
        <span className="eyebrow">Operations</span>
        <h1>{title}</h1>
      </div>
      {children}
    </header>
  );
}
