import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { AlertMessage, DataTable, Field, PageHeader, StatusBadge, useFeedback } from '../components/Feedback.jsx';
import { libraryApi } from '../services/api.js';
import { useAuth } from '../state/AuthContext.jsx';

const blankLibrary = {
  libraryCode: '', name: '', address: '', contactNumber: '', email: '',
  openingTime: '', closingTime: '', timezone: 'Asia/Kolkata'
};

export default function LibrariesPage() {
  const { setLibraryId, setLibraries: setLibraryContext, clearSessionMessage } = useAuth();
  const navigate = useNavigate();
  const [libraries, setLibraries] = useState([]);
  const [selected, setSelected] = useState(null);
  const [form, setForm] = useState(blankLibrary);
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const { feedback, setFeedback, run } = useFeedback();

  const load = useCallback(async () => {
    setLoading(true);
    const data = await run(() => libraryApi.list({ q: query || undefined, page: 0, size: 100 }));
    if (data) setLibraries(data.items || []);
    setLoading(false);
  }, [query]);
  useEffect(() => { load(); }, [load]);

  const startEdit = async (library) => {
    if (!library) {
      setSelected(null); setForm(blankLibrary); return;
    }
    const data = await run(() => libraryApi.get(library.id));
    if (data) {
      setSelected(data);
      setForm(Object.fromEntries(Object.keys(blankLibrary).map((key) => [key, data[key] || ''])));
    }
  };

  const save = async (event) => {
    event.preventDefault(); setSaving(true);
    const payload = { ...form, openingTime: form.openingTime || null, closingTime: form.closingTime || null };
    const result = await run(
      () => selected ? libraryApi.update(selected.id, payload) : libraryApi.create(payload),
      selected ? 'Library details updated.' : 'Library created.'
    );
    if (result) {
      setSelected(result);
      if (!selected) {
        setLibraryId(result.id);
        setLibraryContext([result]);
        clearSessionMessage();
        navigate('/dashboard', { replace: true });
      } else {
        await load();
      }
    }
    setSaving(false);
  };

  const deactivate = async (library) => {
    if (!window.confirm(`Deactivate ${library.name}?`)) return;
    const result = await run(() => libraryApi.deactivate(library.id), 'Library deactivated.');
    if (result) await load();
  };

  return (
    <>
      <PageHeader title="Library management" description="Create, update and deactivate library locations."
        actions={<button className="btn btn-primary" onClick={() => startEdit(null)}>Add library</button>} />
      <AlertMessage kind={feedback?.kind} onClose={() => setFeedback(null)}>{feedback?.message}</AlertMessage>
      <div className="panel mb-4">
        <div className="filter-row"><Field label="Search libraries"><input className="form-control" value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Name or library code" /></Field></div>
        <DataTable loading={loading} rows={libraries} columns={[
          { key: 'libraryCode', label: 'Code' }, { key: 'name', label: 'Library' }, { key: 'contactNumber', label: 'Contact' },
          { key: 'status', label: 'Status', render: (row) => <StatusBadge value={row.status} /> },
          { key: 'actions', label: 'Actions', render: (row) => <div className="table-actions"><button className="btn btn-sm btn-outline-primary" onClick={() => startEdit(row)}>View / edit</button><button className="btn btn-sm btn-outline-danger" onClick={() => deactivate(row)}>Deactivate</button></div> }
        ]} emptyMessage="No libraries match this search." />
      </div>
      <div className="panel">
        <h2>{selected ? `Edit ${selected.name}` : 'Create a library'}</h2>
        <form className="form-grid" onSubmit={save}>
          <Field label="Library code"><input className="form-control" required maxLength="50" pattern="[A-Za-z0-9_-]{2,50}" value={form.libraryCode} onChange={field('libraryCode', form, setForm)} /></Field>
          <Field label="Library name"><input className="form-control" required maxLength="255" value={form.name} onChange={field('name', form, setForm)} /></Field>
          <Field label="Contact number"><input className="form-control" value={form.contactNumber} onChange={field('contactNumber', form, setForm)} /></Field>
          <Field label="Email"><input className="form-control" type="email" value={form.email} onChange={field('email', form, setForm)} /></Field>
          <Field label="Opening time"><input className="form-control" type="time" value={form.openingTime} onChange={field('openingTime', form, setForm)} /></Field>
          <Field label="Closing time"><input className="form-control" type="time" value={form.closingTime} onChange={field('closingTime', form, setForm)} /></Field>
          <Field label="Timezone"><input className="form-control" maxLength="64" value={form.timezone} onChange={field('timezone', form, setForm)} /></Field>
          <Field label="Address"><textarea className="form-control" rows="2" value={form.address} onChange={field('address', form, setForm)} /></Field>
          <div className="form-actions"><button className="btn btn-primary" disabled={saving}>{saving ? 'Saving…' : selected ? 'Save changes' : 'Create library'}</button><button type="button" className="btn btn-outline-secondary" onClick={() => startEdit(null)}>Clear form</button></div>
        </form>
      </div>
    </>
  );
}

function field(key, form, setForm) {
  return (event) => setForm({ ...form, [key]: event.target.value });
}
