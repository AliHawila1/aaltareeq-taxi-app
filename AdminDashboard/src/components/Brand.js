import './Brand.css';

export default function Brand({ subtitle = 'Admin', large = false }) {
  return (
    <div className={large ? 'brand large' : 'brand'}>
      <div className="brand-mark">A</div>
      <div>
        <strong>Aaltareeq</strong>
        <span>{subtitle}</span>
      </div>
    </div>
  );
}
