import { useState } from 'react';
import { AlertMessage, Field, PageHeader, useFeedback } from '../components/Feedback.jsx';
import { userApi } from '../services/api.js';
import { useAuth } from '../state/AuthContext.jsx';

const empty = { username: '', email: '', password: '', fullName: '', phoneNumber: '', roles: ['RECEPTIONIST'] };

export default function StaffPage() {
  const { user, libraryId } = useAuth();
  const isSuperAdmin = user?.roles?.includes('SUPER_ADMIN');
  const [form, setForm] = useState(empty);
  const [roleTarget, setRoleTarget] = useState('');
  const [role, setRole] = useState('RECEPTIONIST');
  const [createdUser, setCreatedUser] = useState(null);
  const [saving, setSaving] = useState(false);
  const { feedback, setFeedback, run } = useFeedback();
  const choices = isSuperAdmin ? ['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT'] : ['RECEPTIONIST', 'ACCOUNTANT'];

  const create = async (event) => {
    event.preventDefault();
    setSaving(true);
    const payload = { ...form, username: form.username || null, libraryId: isSuperAdmin ? (form.libraryId || null) : libraryId };
    const created = await run(() => userApi.create(payload), 'Staff account created. Save the user ID for future role changes.');
    if (created) {
      setCreatedUser(created);
      setForm(empty);
    }
    setSaving(false);
  };

  const changeRole = async (event) => {
    event.preventDefault();
    const result = await run(() => userApi.replaceRoles(roleTarget.trim(), [role]), 'User role updated.');
    if (result) setRoleTarget('');
  };

  return (
    <>
      <PageHeader title="Staff access" description="Create staff accounts or replace roles for a known user ID." />
      <AlertMessage kind={feedback?.kind} onClose={() => setFeedback(null)}>{feedback?.message}</AlertMessage>
      <div className="notice-card mb-4"><strong>Staff directory is not available from the backend yet.</strong><span>The current API supports creating users and replacing roles when you already know the user ID. It does not provide a staff list or staff detail lookup.</span></div>
      <div className="panel mb-4">
        <h2>Create a staff account</h2>
        <form className="form-grid" onSubmit={create}>
          <Field label="Full name"><input className="form-control" required maxLength="255" value={form.fullName} onChange={change('fullName', form, setForm)} /></Field>
          <Field label="Email"><input className="form-control" type="email" required value={form.email} onChange={change('email', form, setForm)} /></Field>
          <Field label="Username (optional)"><input className="form-control" minLength="3" maxLength="100" value={form.username} onChange={change('username', form, setForm)} /></Field>
          <Field label="Phone number"><input className="form-control" value={form.phoneNumber} onChange={change('phoneNumber', form, setForm)} /></Field>
          <Field label="Temporary password"><input className="form-control" type="password" required minLength="12" maxLength="200" value={form.password} onChange={change('password', form, setForm)} /><span className="form-text">At least 12 characters. Share securely outside this page.</span></Field>
          <Field label="Role"><select className="form-select" value={form.roles[0]} onChange={(event) => setForm({ ...form, roles: [event.target.value] })}>{choices.map((item) => <option key={item}>{item}</option>)}</select></Field>
          {isSuperAdmin && <Field label="Library ID (optional for global administrators)"><input className="form-control" value={form.libraryId || ''} onChange={change('libraryId', form, setForm)} placeholder="UUID" /></Field>}
          <div className="form-actions"><button className="btn btn-primary" disabled={saving}>{saving ? 'Creating…' : 'Create account'}</button></div>
        </form>
        {createdUser && <div className="notice-card mt-3"><strong>Account created: {createdUser.fullName}</strong><span>User ID: {createdUser.id}</span><span>Keep this ID if you later need to replace the user’s roles.</span></div>}
      </div>
      <div className="panel">
        <h2>Replace a user's role</h2>
        <form className="form-grid" onSubmit={changeRole}>
          <Field label="User ID"><input className="form-control" required value={roleTarget} onChange={(event) => setRoleTarget(event.target.value)} placeholder="User UUID from the account creation response" /></Field>
          <Field label="New role"><select className="form-select" value={role} onChange={(event) => setRole(event.target.value)}>{choices.map((item) => <option key={item}>{item}</option>)}</select></Field>
          <div className="form-actions"><button className="btn btn-outline-primary">Replace roles</button></div>
        </form>
      </div>
    </>
  );
}

function change(key, form, setForm) {
  return (event) => setForm({ ...form, [key]: event.target.value });
}
