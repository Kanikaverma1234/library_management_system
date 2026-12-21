import { useState } from 'react';
import { NavLink, Outlet } from 'react-router-dom';
import { useAuth } from '../state/AuthContext.jsx';
import { AlertMessage } from './Feedback.jsx';

const staffLinks = [
  { label: 'Dashboard', to: '/dashboard', roles: ['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST'] },
  { label: 'Staff access', to: '/staff', roles: ['SUPER_ADMIN', 'LIBRARY_ADMIN'] },
  { label: 'Candidates', to: '/candidates', roles: ['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST'] },
  { label: 'Floors & rooms', to: '/facilities', roles: ['SUPER_ADMIN', 'LIBRARY_ADMIN'] },
  { label: 'Visual seat management', to: '/seats', roles: ['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST'] },
  { label: 'Attendance', to: '/attendance', roles: ['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST'] },
  { label: 'Subscriptions & plans', to: '/subscriptions', roles: ['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT'] },
  { label: 'Payments & refunds', to: '/payments', roles: ['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT'] },
  { label: 'Reports', to: '/reports', roles: ['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT'] },
  { label: 'Audit logs', to: '/audit', roles: ['SUPER_ADMIN', 'LIBRARY_ADMIN'] },
  { label: 'Notifications', to: '/notifications', roles: ['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT', 'CANDIDATE'] }
];

const candidateLinks = [
  { label: 'My dashboard', to: '/candidate' },
  { label: 'My profile', to: '/candidate/profile' },
  { label: 'My subscription', to: '/candidate/subscription' },
  { label: 'My seat', to: '/candidate/seat' },
  { label: 'Attendance history', to: '/candidate/attendance' },
  { label: 'Payments & receipts', to: '/candidate/payments' },
  { label: 'Notifications', to: '/notifications' }
];

export default function AppShell() {
  const { user, candidate, libraries, libraryId, logout, sessionMessage, clearSessionMessage } = useAuth();
  const [menuOpen, setMenuOpen] = useState(false);
  const roles = user?.roles || [];
  const isCandidate = roles.includes('CANDIDATE');
  const links = isCandidate ? candidateLinks : staffLinks.filter((item) => item.roles.some((role) => roles.includes(role)));
  if (!isCandidate && roles.includes('SUPER_ADMIN') && !libraryId) {
    links.unshift({ label: 'Library setup', to: '/libraries' });
  }
  const selectedLibrary = libraries.find((library) => library.id === libraryId);
  const userLabel = candidate?.fullName || `User ${user?.userId?.slice(0, 8) || ''}`;

  const closeMenu = () => setMenuOpen(false);
  return (
    <div className="app-shell">
      <button className="mobile-menu-toggle btn btn-primary" onClick={() => setMenuOpen((open) => !open)}>
        {menuOpen ? 'Close menu' : 'Menu'}
      </button>
      {menuOpen && <button className="sidebar-backdrop" aria-label="Close menu" onClick={closeMenu} />}
      <aside className={`sidebar ${menuOpen ? 'sidebar-open' : ''}`}>
        <div className="brand-lockup"><span className="brand-mark">SL</span><div><strong>Supreme Library</strong><small>Library management portal</small></div></div>
        {(selectedLibrary?.name || user?.libraryId) && <div className="library-context">{selectedLibrary?.name || 'Supreme Library'}</div>}
        <nav className="side-nav" aria-label="Main navigation">
          <div className="nav-caption">{isCandidate ? 'MY ACCOUNT' : 'WORKSPACE'}</div>
          {links.map((link) => (
            <NavLink key={link.to} to={link.to} end={link.to === '/candidate'} onClick={closeMenu}
              className={({ isActive }) => `side-link${isActive ? ' active' : ''}`}>
              <span className="nav-dot" />{link.label}
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-bottom">
          <div className="user-summary"><span className="user-avatar">{userLabel.trim().charAt(0).toUpperCase() || 'U'}</span><div><strong>{userLabel}</strong><small>{roles.join(' · ')}</small></div></div>
          <button className="btn btn-outline-light w-100" onClick={logout}>Sign out</button>
        </div>
      </aside>
      <main className="main-area">
        <header className="topbar"><div><span className="eyebrow">SUPREME LIBRARY</span><span className="topbar-title">{isCandidate ? 'Candidate portal' : selectedLibrary?.name || 'Supreme Library'}</span></div><div className="role-pill">{roles[0]?.replaceAll('_', ' ')}</div></header>
        <section className="page-content">
          {sessionMessage && <AlertMessage kind="warning" onClose={clearSessionMessage}>{sessionMessage}</AlertMessage>}
          <Outlet />
        </section>
      </main>
    </div>
  );
}
