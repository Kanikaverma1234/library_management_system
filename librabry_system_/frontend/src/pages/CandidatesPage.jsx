import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertMessage, DataTable, Field, PageHeader, Pagination, StatusBadge, useFeedback } from '../components/Feedback.jsx';
import { candidateApi } from '../services/api.js';
import { useAuth } from '../state/AuthContext.jsx';

const blank = { fullName: '', email: '', phoneNumber: '', address: '', dateOfBirth: '', gender: '', emergencyContact: '' };

export default function CandidatesPage() {
  const { libraryId } = useAuth();
  const [data, setData] = useState({ items: [], page: 0, totalPages: 0 });
  const [q, setQ] = useState('');
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(false);
  const [form, setForm] = useState(blank);
  const [selected, setSelected] = useState(null);
  const [showRegistration, setShowRegistration] = useState(false);
  const [issuedCredentials, setIssuedCredentials] = useState(null);
  const [photo, setPhoto] = useState(null);
  const [cameraStream, setCameraStream] = useState(null);
  const videoRef = useRef(null);
  const [saving, setSaving] = useState(false);
  const { feedback, setFeedback, run } = useFeedback();

  const load = useCallback(async () => {
    if (!libraryId) return;
    setLoading(true);
    const result = await run(() => candidateApi.list(libraryId, { q: q || undefined, status: status || undefined, page, size: 20 }));
    if (result) setData(result);
    setLoading(false);
  }, [libraryId, q, status, page]);
  useEffect(() => { load(); }, [load]);

  useEffect(() => {
    if (videoRef.current && cameraStream) videoRef.current.srcObject = cameraStream;
    return () => cameraStream?.getTracks().forEach((track) => track.stop());
  }, [cameraStream]);

  const submit = async (event) => {
    event.preventDefault(); setSaving(true);
    if (!libraryId) {
      setFeedback({ kind: 'danger', message: 'The Supreme Library is not available. Please ask an administrator to check the library setup.' });
      setSaving(false);
      return;
    }
    const payload = {
      fullName: form.fullName, email: form.email, phoneNumber: form.phoneNumber, address: form.address,
      dateOfBirth: form.dateOfBirth || null, gender: form.gender && form.gender !== 'Not specified' ? form.gender : null,
      emergencyContact: form.emergencyContact || null
    };
    if (selected) {
      const result = await run(() => candidateApi.update(libraryId, selected.id, payload), 'Candidate profile updated.');
      if (result) { setSelected(result); setForm({ ...blank, ...result }); await load(); }
    } else {
      let initialPassword;
      try {
        initialPassword = crypto.randomUUID();
      } catch {
        setFeedback({ kind: 'danger', message: 'A secure initial password could not be generated. Check that this browser supports secure random generation and try again.' });
        setSaving(false);
        return;
      }
      const result = await run(() => candidateApi.create(libraryId, { ...payload, password: initialPassword }), 'Candidate registered.');
      if (result) {
        setIssuedCredentials({ candidateId: result.candidateId, password: initialPassword, fullName: result.fullName || form.fullName });
        setSelected(null);
        setShowRegistration(false);
        setForm(blank);
        await load();
      }
    }
    setSaving(false);
  };

  const inspect = async (candidate) => {
    const detail = await run(() => candidateApi.get(libraryId, candidate.id));
    if (detail) {
      setSelected(detail);
      setShowRegistration(true);
      setIssuedCredentials(null);
      setForm({
        fullName: detail.fullName || '', email: detail.email || '', phoneNumber: detail.phoneNumber || '',
        address: detail.address || '', dateOfBirth: detail.dateOfBirth || '', gender: detail.gender || '',
        emergencyContact: detail.emergencyContact || ''
      });
    }
  };

  const updateStatus = async (candidate, next) => {
    const result = await run(() => candidateApi.status(libraryId, candidate.id, next), `Candidate marked ${next.toLowerCase()}.`);
    if (result) await load();
  };

  const upload = async () => {
    if (!selected || !photo) return;
    const result = await run(() => candidateApi.uploadPhoto(libraryId, selected.id, photo), 'Candidate photograph uploaded.');
    if (result) setSelected(result);
    setPhoto(null);
  };

  const startCamera = async () => {
    try {
      const activeStream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'user' }, audio: false });
      setCameraStream(activeStream);
    } catch (error) {
      setFeedback({ kind: 'danger', message: `Camera could not be opened: ${error.message}` });
    }
  };
  const capturePhoto = () => {
    const video = videoRef.current;
    if (!video?.videoWidth) return;
    const canvas = document.createElement('canvas');
    canvas.width = video.videoWidth;
    canvas.height = video.videoHeight;
    canvas.getContext('2d').drawImage(video, 0, 0);
    canvas.toBlob((blob) => {
      if (blob) {
        setPhoto(new File([blob], 'candidate-photo.jpg', { type: 'image/jpeg' }));
        setCameraStream(null);
      }
    }, 'image/jpeg', 0.9);
  };

  return (
    <>
      <PageHeader title="Candidates" description="Search members, register candidates and securely provide their sign-in details."
        actions={<button className="btn btn-primary" onClick={() => { setSelected(null); setForm(blank); setShowRegistration(true); setIssuedCredentials(null); }}>Add candidate</button>} />
      <AlertMessage kind={feedback?.kind} onClose={() => setFeedback(null)}>{feedback?.message}</AlertMessage>
      {issuedCredentials && <div className="panel candidate-credentials mb-4" role="status">
        <div>
          <h2>Candidate registered</h2>
          <p>Share these sign-in details with {issuedCredentials.fullName}. This password is shown only once and is not saved by the portal.</p>
          <p><strong>Candidate ID / login:</strong> {issuedCredentials.candidateId || 'Not returned by the server'}</p>
          <p><strong>Initial password:</strong> <code>{issuedCredentials.password}</code></p>
          <p className="form-text">The candidate signs in with this ID on the <Link to="/candidate-login">Candidate sign-in page</Link>. Share the password securely; copied values may remain in the device clipboard until replaced.</p>
        </div>
        <div className="form-actions">
          <button className="btn btn-outline-primary" disabled={!issuedCredentials.candidateId}
            onClick={async () => {
              try {
                await navigator.clipboard.writeText(`Candidate ID: ${issuedCredentials.candidateId}\nInitial password: ${issuedCredentials.password}`);
                setFeedback({ kind: 'success', message: 'Sign-in details copied. Share them securely with the candidate.' });
              } catch {
                setFeedback({ kind: 'danger', message: 'Could not copy sign-in details. Select and copy them manually, then share them securely.' });
              }
            }}>Copy sign-in details</button>
          <button className="btn btn-outline-secondary" onClick={() => setIssuedCredentials(null)}>Clear password</button>
        </div>
      </div>}
      <div className="panel mb-4">
        <div className="filter-row">
          <Field label="Search candidates"><input className="form-control" value={q} onChange={(event) => { setQ(event.target.value); setPage(0); }} placeholder="Name, email or candidate ID" /></Field>
          <Field label="Status"><select className="form-select" value={status} onChange={(event) => { setStatus(event.target.value); setPage(0); }}><option value="">All statuses</option><option>ACTIVE</option><option>INACTIVE</option><option>BLOCKED</option></select></Field>
        </div>
        <DataTable loading={loading} rows={data.items || []} columns={[
          { key: 'candidateId', label: 'Candidate ID' }, { key: 'fullName', label: 'Name' }, { key: 'email', label: 'Email' },
          { key: 'phoneNumber', label: 'Phone' }, { key: 'status', label: 'Status', render: (row) => <StatusBadge value={row.status} /> },
          { key: 'registrationDate', label: 'Registered' },           { key: 'actions', label: 'Actions', render: (row) => <div className="table-actions"><button className="btn btn-sm btn-outline-primary" onClick={() => inspect(row)}>View / edit</button><select className="form-select form-select-sm status-select" value={row.status} aria-label={`Set status for ${row.fullName}`} onChange={(event) => updateStatus(row, event.target.value)}>{['ACTIVE', 'INACTIVE', 'BLOCKED'].map((value) => <option key={value}>{value}</option>)}</select></div> }
        ]} emptyMessage="No candidates found." />
        <Pagination page={page} totalPages={data.totalPages} onPageChange={setPage} />
      </div>
      {!libraryId && <AlertMessage kind="warning">Supreme Library is not configured for this account. Candidate records are unavailable until an administrator checks the library setup.</AlertMessage>}
      {showRegistration && <div className="panel">
        <h2>{selected ? `Candidate details: ${selected.fullName}` : 'Register a candidate'}</h2>
        {selected && <div className="candidate-meta"><span>Candidate ID: <strong>{selected.candidateId}</strong></span><span>Status: <StatusBadge value={selected.status} /></span></div>}
        <form className="form-grid" onSubmit={submit}>
          <Field label="Full name"><input className="form-control" required maxLength="255" value={form.fullName} onChange={change('fullName', form, setForm)} /></Field>
          <Field label="Email"><input className="form-control" type="email" required value={form.email} onChange={change('email', form, setForm)} /></Field>
          <Field label="Phone number"><input className="form-control" required value={form.phoneNumber} onChange={change('phoneNumber', form, setForm)} /></Field>
          <Field label="Date of birth"><input className="form-control" type="date" value={form.dateOfBirth} onChange={change('dateOfBirth', form, setForm)} /></Field>
          <Field label="Gender"><select className="form-select" value={form.gender || ''} onChange={change('gender', form, setForm)}><option value="">Select gender</option><option>Male</option><option>Female</option><option>Other</option><option>Not specified</option></select></Field>
          <Field label="Emergency contact"><input className="form-control" value={form.emergencyContact} onChange={change('emergencyContact', form, setForm)} /></Field>
          <Field label="Address"><textarea className="form-control" required rows="2" value={form.address} onChange={change('address', form, setForm)} /></Field>
          <div className="form-actions"><button className="btn btn-primary" disabled={saving}>{saving ? 'Saving…' : selected ? 'Save changes' : 'Register candidate'}</button><button type="button" className="btn btn-outline-secondary" onClick={() => { setSelected(null); setForm(blank); setShowRegistration(false); }}>Cancel</button></div>
        </form>
        {selected && <div className="photo-upload">
          <Field label="Candidate photograph"><input className="form-control" type="file" accept="image/jpeg,image/png,image/webp" onChange={(event) => setPhoto(event.target.files?.[0] || null)} /><span className="form-text">Image files only; maximum 5 MB.</span></Field>
          <div className="table-actions"><button className="btn btn-outline-secondary" onClick={startCamera}>Capture with webcam</button><button className="btn btn-outline-primary" disabled={!photo} onClick={upload}>Upload photograph</button></div>
          {cameraStream && <div className="camera-capture mt-3"><video ref={videoRef} autoPlay playsInline /><div><button className="btn btn-primary" onClick={capturePhoto}>Capture photograph</button><button className="btn btn-outline-secondary" onClick={() => setCameraStream(null)}>Cancel camera</button></div></div>}
        </div>}
      </div>}
    </>
  );
}

function change(key, form, setForm) {
  return (event) => setForm({ ...form, [key]: event.target.value });
}
