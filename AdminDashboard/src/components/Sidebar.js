import Brand from './Brand';
import { navItems } from '../routes/navItems';
import './Sidebar.css';

export default function Sidebar({ activePage, onPageChange }) {
  return (
    <aside className="sidebar">
      <Brand />
      <nav className="sidebar-nav">
        {navItems.map((item) => {
          const Icon = item.icon;

          return (
            <button
              className={activePage === item.id ? 'nav-button active' : 'nav-button'}
              key={item.id}
              onClick={() => onPageChange(item.id)}
              title={item.label}
            >
              <Icon size={18} />
              <span>{item.label}</span>
            </button>
          );
        })}
      </nav>
    </aside>
  );
}
