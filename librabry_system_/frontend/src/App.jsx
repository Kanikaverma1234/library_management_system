import { HashRouter, Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { useEffect } from 'react';
import AppShell from './components/AppShell.jsx';
import { AlertMessage, LoadingState } from './components/Feedback.jsx';
import { useAuth } from './state/AuthContext.jsx';
import LoginPage from './pages/LoginPage.jsx';
import DashboardPage from './pages/DashboardPage.jsx';
import StaffPage from './pages/StaffPage.jsx';
import CandidatesPage from './pages/CandidatesPage.jsx';
import FacilitiesPage from './pages/FacilitiesPage.jsx';
import SeatsPage from './pages/SeatsPage.jsx';
import AttendancePage from './pages/AttendancePage.jsx';
import SubscriptionsPage from './pages/SubscriptionsPage.jsx';
import PaymentsPage from './pages/PaymentsPage.jsx';
import NotificationsPage from './pages/NotificationsPage.jsx';
import ReportsPage from './pages/ReportsPage.jsx';
import AuditPage from './pages/AuditPage.jsx';
import CandidatePortal from './pages/CandidatePortal.jsx';
import HomePage from './pages/HomePage.jsx';
import LibrariesPage from './pages/LibrariesPage.jsx';

function Guard({ roles, children }) {
  const { user, sessionMessage } = useAuth();
  const location = useLocation();
  if (!user) return <Navigate to={location.pathname.startsWith('/candidate') ? '/candidate-login' : '/login'} state={{ from: location.pathname, message: sessionMessage }} replace />;
  if (roles?.length && !roles.some((role) => user.roles?.includes(role))) return <Navigate to="/" replace />;
  return children;
}

function SessionNotice() {
  const { sessionMessage, clearSessionMessage } = useAuth();
  const location = useLocation();
  useEffect(() => {
    if (['/login', '/candidate-login'].includes(location.pathname) && sessionMessage) clearSessionMessage();
  }, [location.pathname, sessionMessage, clearSessionMessage]);
  return ['/login', '/candidate-login'].includes(location.pathname) ? <AlertMessage kind="warning">{sessionMessage}</AlertMessage> : null;
}

export default function App() {
  const { ready } = useAuth();
  if (!ready) return <LoadingState />;
  return (
    <HashRouter>
      <SessionNotice />
      <Routes>
        <Route path="/" element={<HomePage />} />
        <Route path="/login" element={<LoginPage accountType="staff" />} />
        <Route path="/candidate-login" element={<LoginPage accountType="candidate" />} />
        <Route element={<Guard><AppShell /></Guard>}>
          <Route path="dashboard" element={<Guard roles={['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST']}><DashboardPage /></Guard>} />
          <Route path="libraries" element={<Guard roles={['SUPER_ADMIN']}><LibrariesPage /></Guard>} />
          <Route path="staff" element={<Guard roles={['SUPER_ADMIN', 'LIBRARY_ADMIN']}><StaffPage /></Guard>} />
          <Route path="candidates" element={<Guard roles={['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST']}><CandidatesPage /></Guard>} />
          <Route path="facilities" element={<Guard roles={['SUPER_ADMIN', 'LIBRARY_ADMIN']}><FacilitiesPage /></Guard>} />
          <Route path="seats" element={<Guard roles={['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST']}><SeatsPage /></Guard>} />
          <Route path="attendance" element={<Guard roles={['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST']}><AttendancePage /></Guard>} />
          <Route path="subscriptions" element={<Guard roles={['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT']}><SubscriptionsPage /></Guard>} />
          <Route path="payments" element={<Guard roles={['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT']}><PaymentsPage /></Guard>} />
          <Route path="reports" element={<Guard roles={['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT']}><ReportsPage /></Guard>} />
          <Route path="audit" element={<Guard roles={['SUPER_ADMIN', 'LIBRARY_ADMIN']}><AuditPage /></Guard>} />
          <Route path="notifications" element={<NotificationsPage />} />
          <Route path="candidate" element={<Guard roles={['CANDIDATE']}><CandidatePortal view="dashboard" /></Guard>} />
          <Route path="candidate/profile" element={<Guard roles={['CANDIDATE']}><CandidatePortal view="profile" /></Guard>} />
          <Route path="candidate/subscription" element={<Guard roles={['CANDIDATE']}><CandidatePortal view="subscription" /></Guard>} />
          <Route path="candidate/seat" element={<Guard roles={['CANDIDATE']}><CandidatePortal view="seat" /></Guard>} />
          <Route path="candidate/attendance" element={<Guard roles={['CANDIDATE']}><CandidatePortal view="attendance" /></Guard>} />
          <Route path="candidate/payments" element={<Guard roles={['CANDIDATE']}><CandidatePortal view="payments" /></Guard>} />
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </HashRouter>
  );
}
