import { NavLink } from 'react-router-dom';
import LogoMark from './LogoMark';
import { useAuth } from '../context/AuthContext';

const NAV_ITEMS = [
  { to: '/', label: 'Overview', end: true },
  { to: '/projects', label: 'Projects' },
  { to: '/datasets', label: 'Datasets' },
  { to: '/connectors', label: 'Connectors' },
  { to: '/imports', label: 'Imports' },
  { to: '/users', label: 'Users', roles: ['ADMIN', 'DATA_MANAGER'] },
  { to: '/license', label: 'License', roles: ['ADMIN'] },
  { to: '/audit-log', label: 'Audit log', roles: ['ADMIN'] },
];

export default function Sidebar() {
  const { hasAnyRole } = useAuth();
  return (
    <aside className="sidebar">
      <div className="sidebar-logo">
        <LogoMark />
        <span className="sidebar-logo-text">RecordIQ</span>
      </div>
      <nav className="sidebar-nav">
        {NAV_ITEMS.filter((item) => !item.roles || hasAnyRole(item.roles)).map((item) => (
          <NavLink
            key={item.to}
            to={item.to}
            end={item.end}
            className={({ isActive }) => `sidebar-link${isActive ? ' active' : ''}`}
          >
            <span className="sidebar-link-dot" />
            {item.label}
          </NavLink>
        ))}
      </nav>
      <div className="sidebar-footer">Phase 1 &middot; Foundation</div>
    </aside>
  );
}
