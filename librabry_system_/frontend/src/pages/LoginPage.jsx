import { useState } from 'react';
import { Link, Navigate, useLocation } from 'react-router-dom';
import { AlertMessage, Field, useFeedback } from '../components/Feedback.jsx';
import { useAuth } from '../state/AuthContext.jsx';

export default function LoginPage({ accountType = 'staff' }) {
  const { user, libraries, login } = useAuth();
  const location = useLocation();
  const { feedback, run } = useFeedback();
  const [identifier, setIdentifier] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const isCandidate = accountType === 'candidate';
  if (user) {
    const defaultRoute = user.roles?.includes('CANDIDATE')
      ? '/candidate'
      : user.roles?.includes('ACCOUNTANT')
        ? '/payments'
        : user.roles?.includes('SUPER_ADMIN') && libraries.length === 0
          ? '/libraries'
          : '/dashboard';
    return <Navigate to={location.state?.from || defaultRoute} replace />;
  }

  const submit = async (event) => {
    event.preventDefault();
    setSubmitting(true);
    await run(() => login(identifier.trim(), password, accountType), null);
    setSubmitting(false);
    setPassword('');
  };

  return (
    <main className="login-page">
      <div className="login-art">
        <div className="login-brand"><span className="brand-mark">SL</span><strong>Supreme Library</strong></div>
        <div className="login-message">
          <span className="eyebrow">SUPREME LIBRARY</span>
          <h1>{isCandidate ? 'Your library, one sign-in away.' : 'A clearer way to run your library.'}</h1>
          <p>{isCandidate ? 'View your membership and library details using the Candidate ID you received at registration.' : 'Manage candidates, seats, memberships and daily operations with confidence.'}</p>
        </div>
        <div className="login-footnote">Secure access for library teams and candidates</div>
      </div>
      <section className="login-panel">
        <div className="login-form-wrap">
          <div className="login-mobile-brand"><span className="brand-mark">SL</span><strong>Supreme Library</strong></div>
          <span className="eyebrow">WELCOME BACK</span>
          <h2>{isCandidate ? 'Candidate sign in' : 'Staff sign in'}</h2>
          <p className="muted-copy">{isCandidate ? 'Enter the Candidate ID and initial password provided when you registered.' : 'Use the email address or username linked to your staff account.'}</p>
          <AlertMessage kind="danger">{feedback?.message}</AlertMessage>
          <form onSubmit={submit}>
            <Field label={isCandidate ? 'Candidate ID' : 'Email or username'}>
              <input className="form-control form-control-lg" autoComplete="username" required value={identifier}
                onChange={(event) => setIdentifier(event.target.value)} />
            </Field>
            <Field label="Password">
              <input className="form-control form-control-lg" type="password" autoComplete="current-password"
                required value={password} onChange={(event) => setPassword(event.target.value)} />
            </Field>
            <button className="btn btn-primary btn-lg w-100 mt-2" disabled={submitting}>
              {submitting ? 'Signing in…' : 'Sign in'}
            </button>
          </form>
          <p className="login-switch">{isCandidate ? 'Are you a staff member?' : 'Are you a candidate?'} <Link to={isCandidate ? '/login' : '/candidate-login'}>{isCandidate ? 'Staff sign in' : 'Candidate sign in'}</Link></p>
          <p className="security-note">Your sign-in details are sent securely and are never saved in browser storage.</p>
        </div>
      </section>
    </main>
  );
}
