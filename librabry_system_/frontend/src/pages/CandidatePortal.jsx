import { useEffect, useRef, useState } from 'react';
import { AlertMessage, DataTable, EmptyState, Field, PageHeader, StatusBadge, useFeedback } from '../components/Feedback.jsx';
import { allocationApi, attendanceApi, candidateApi, errorMessage, openPrintReceipt, paymentApi, subscriptionApi } from '../services/api.js';
import { useAuth } from '../state/AuthContext.jsx';
import { formatAttendanceDate, formatAttendanceDateTime, formatAttendanceDuration } from '../utils/dateTime.js';

const profileFields = ['fullName', 'email', 'phoneNumber', 'address', 'dateOfBirth', 'gender', 'emergencyContact'];

export default function CandidatePortal({ view }) {
  const { candidate, setCandidate } = useAuth();
  const [profile, setProfile] = useState(candidate || {});
  const [data, setData] = useState({});
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [attendanceSaving, setAttendanceSaving] = useState(false);
  const [photo, setPhoto] = useState(null);
  const [stream, setStream] = useState(null);
  const videoRef = useRef(null);
  const { feedback, setFeedback, run } = useFeedback();

  useEffect(() => {
    if (candidate) setProfile(candidate);
  }, [candidate]);

  useEffect(() => {
    if (videoRef.current && stream) videoRef.current.srcObject = stream;
    return () => stream?.getTracks().forEach((track) => track.stop());
  }, [stream]);

  useEffect(() => {
    let active = true;
    setFeedback(null);
    setLoading(true);
    const loaders = {
      dashboard: () => Promise.allSettled([
        subscriptionApi.currentCandidate(), subscriptionApi.trialCandidate(), allocationApi.currentCandidate(),
        attendanceApi.currentSummary(), paymentApi.candidateFinancial()
      ]).then((values) => values.map((value) => value.status === 'fulfilled' ? value.value : null)),
      subscription: () => Promise.allSettled([
        subscriptionApi.currentCandidate(), subscriptionApi.historyCandidate(), subscriptionApi.trialCandidate(), paymentApi.candidateFinancial()
      ]).then((values) => values.map((value) => value.status === 'fulfilled' ? value.value : null)),
      seat: () => allocationApi.currentCandidate().then((value) => [value]).catch((error) => {
        if (error.response?.status === 404) return [null];
        throw error;
      }),
      attendance: () => Promise.all([attendanceApi.currentHistory(), attendanceApi.currentSummary()]),
      payments: () => Promise.all([paymentApi.candidateHistory({ page: 0, size: 50 }), paymentApi.candidateFinancial()])
    };
    if (view !== 'profile') {
      loaders[view]?.().then((values) => { if (active) setData({ values }); })
        .catch((error) => { if (active) run(() => Promise.reject(error)); })
        .finally(() => { if (active) setLoading(false); });
    } else setLoading(false);
    return () => { active = false; stopCamera(); };
  }, [view]);

  const saveProfile = async (event) => {
    event.preventDefault(); setSaving(true);
    const payload = Object.fromEntries(profileFields.map((key) => [key, profile[key] || null]));
    const result = await run(() => candidateApi.updateCurrent(payload), 'Profile updated.');
    if (result) { setProfile(result); setCandidate(result); }
    setSaving(false);
  };

  const uploadPhoto = async (file = photo) => {
    if (!file) return;
    const result = await run(() => candidateApi.uploadCurrentPhoto(file), 'Photograph uploaded.');
    if (result) { setCandidate(result); setProfile(result); }
    setPhoto(null);
  };

  const recordAttendance = async (checkIn) => {
    setAttendanceSaving(true);
    const result = await run(
      () => checkIn ? attendanceApi.checkInCurrent() : attendanceApi.checkOutCurrent(),
      checkIn ? 'You are checked in.' : 'You are checked out.'
    );
    if (result) {
      const refreshed = await run(() => Promise.all([
        attendanceApi.currentHistory(),
        attendanceApi.currentSummary()
      ]));
      if (refreshed) setData({ values: refreshed });
    }
    setAttendanceSaving(false);
  };

  const startCamera = async () => {
    try {
      const activeStream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'user' }, audio: false });
      setStream(activeStream);
      if (videoRef.current) videoRef.current.srcObject = activeStream;
    } catch (error) {
      setFeedback({ kind: 'danger', message: `Camera could not be opened: ${error.message}` });
    }
  };
  const capture = () => {
    const video = videoRef.current;
    if (!video?.videoWidth) return;
    const canvas = document.createElement('canvas');
    canvas.width = video.videoWidth;
    canvas.height = video.videoHeight;
    canvas.getContext('2d').drawImage(video, 0, 0);
    canvas.toBlob((blob) => {
      if (blob) uploadPhoto(new File([blob], 'candidate-photo.jpg', { type: 'image/jpeg' }));
    }, 'image/jpeg', 0.9);
    stopCamera();
  };
  const stopCamera = () => {
    stream?.getTracks().forEach((track) => track.stop());
    setStream(null);
    if (videoRef.current) videoRef.current.srcObject = null;
  };

  if (loading) return <div className="panel"><div className="loading-state"><span className="spinner-border" />Loading your account…</div></div>;
  if (view === 'profile') return (
    <>
      <PageHeader title="My profile" description="Update the contact details on your candidate account." />
      <AlertMessage kind={feedback?.kind} onClose={() => setFeedback(null)}>{feedback?.message}</AlertMessage>
      <div className="panel mb-4"><div className="candidate-meta"><span>Candidate ID: <strong>{profile.candidateId || '—'}</strong></span><span>Status: <StatusBadge value={profile.status} /></span></div>
        <form className="form-grid" onSubmit={saveProfile}>
          <Field label="Full name"><input className="form-control" required value={profile.fullName || ''} onChange={setValue('fullName', profile, setProfile)} /></Field>
          <Field label="Email"><input className="form-control" required type="email" value={profile.email || ''} onChange={setValue('email', profile, setProfile)} /></Field>
          <Field label="Phone number"><input className="form-control" required value={profile.phoneNumber || ''} onChange={setValue('phoneNumber', profile, setProfile)} /></Field>
          <Field label="Date of birth"><input className="form-control" type="date" value={profile.dateOfBirth || ''} onChange={setValue('dateOfBirth', profile, setProfile)} /></Field>
          <Field label="Gender"><input className="form-control" value={profile.gender || ''} onChange={setValue('gender', profile, setProfile)} /></Field>
          <Field label="Emergency contact"><input className="form-control" value={profile.emergencyContact || ''} onChange={setValue('emergencyContact', profile, setProfile)} /></Field>
          <Field label="Address"><textarea className="form-control" required rows="3" value={profile.address || ''} onChange={setValue('address', profile, setProfile)} /></Field>
          <div className="form-actions"><button className="btn btn-primary" disabled={saving}>{saving ? 'Saving…' : 'Save profile'}</button></div>
        </form>
      </div>
      <div className="panel">
        <h2>Profile photograph</h2>
        <div className="form-grid">
          <Field label="Choose image"><input className="form-control" type="file" accept="image/jpeg,image/png,image/webp" onChange={(event) => setPhoto(event.target.files?.[0] || null)} /><span className="form-text">The backend accepts secure multipart uploads up to 5 MB.</span></Field>
          <div className="form-actions"><button className="btn btn-outline-primary" disabled={!photo} onClick={() => uploadPhoto()}>Upload photo</button><button className="btn btn-outline-secondary" onClick={startCamera}>Use camera</button></div>
          {stream && <div className="camera-capture"><video ref={videoRef} autoPlay playsInline /><div><button className="btn btn-primary" onClick={capture}>Capture and upload</button><button className="btn btn-outline-secondary" onClick={stopCamera}>Cancel camera</button></div></div>}
        </div>
      </div>
    </>
  );

  const values = data.values || [];
  let content;
  if (view === 'dashboard') content = <CandidateDashboard values={values} candidate={candidate} />;
  else if (view === 'subscription') content = <CandidateSubscription values={values} />;
  else if (view === 'seat') content = <CandidateSeat value={values[0]} />;
  else if (view === 'attendance') content = <CandidateAttendance
    values={values}
    saving={attendanceSaving}
    onCheckIn={() => recordAttendance(true)}
    onCheckOut={() => recordAttendance(false)}
  />;
  else content = <CandidatePayments values={values} onPrint={(row) => {
    openPrintReceipt(`/api/candidates/me/payments/${row.id}/receipt/print`)
      .catch((error) => setFeedback({ kind: 'danger', message: errorMessage(error) }));
  }} />;
  return <>{feedback && <AlertMessage kind={feedback.kind}>{feedback.message}</AlertMessage>}{content}</>;
}

function CandidateDashboard({ values, candidate }) {
  const [subscription, trial, seat, attendance, financial] = values;
  return (
    <>
      <PageHeader title={`Welcome, ${candidate?.fullName || 'candidate'}`} description="Your personal library overview." />
      <div className="stats-grid">
        <Stat label="Membership" value={subscription ? subscription.status : trial ? `Trial ${trial.status}` : 'No active plan'} />
        <Stat label="Assigned seat" value={seat?.seatNumber || 'Not assigned'} />
        <Stat label="Library visits" value={attendance?.visitCount ?? 0} />
        <Stat label="Outstanding balance" value={currency(financial?.remainingBalance)} />
      </div>
      <div className="panel mt-4"><h2>Account details</h2><p><strong>Candidate ID:</strong> {candidate?.candidateId || '—'}</p><p><strong>Contact:</strong> {candidate?.email || '—'} · {candidate?.phoneNumber || '—'}</p><p><strong>Library:</strong> {candidate?.libraryId || '—'}</p></div>
    </>
  );
}

function CandidateSubscription({ values }) {
  const [current, history, trial, financial] = values;
  return (
    <>
      <PageHeader title="My subscription" description="View membership validity, trial details and account balance." />
      <div className="stats-grid">
        <Stat label="Status" value={current?.status || (trial ? `Trial ${trial.status}` : 'No subscription')} />
        <Stat label="Expires" value={current?.expiresAt ? new Date(current.expiresAt).toLocaleDateString() : trial?.expiresAt ? new Date(trial.expiresAt).toLocaleDateString() : '—'} />
        <Stat label="Grace period ends" value={current?.graceEndsAt ? new Date(current.graceEndsAt).toLocaleDateString() : '—'} />
        <Stat label="Balance due" value={currency(financial?.remainingBalance)} />
      </div>
      {trial && <div className="panel mt-4"><h2>Trial history</h2><p>Started {new Date(trial.startedAt).toLocaleString()} · expires {new Date(trial.expiresAt).toLocaleString()} · <StatusBadge value={trial.status} /></p></div>}
      <div className="panel mt-4"><h2>Subscription history</h2><DataTable rows={history || []} columns={[
        { key: 'durationDays', label: 'Duration (days)' }, { key: 'price', label: 'Price' },
        { key: 'startsAt', label: 'Starts' }, { key: 'expiresAt', label: 'Expires' },
        { key: 'status', label: 'Status', render: (row) => <StatusBadge value={row.status} /> }
      ]} emptyMessage="No subscription records are available." /></div>
    </>
  );
}

function CandidateSeat({ value }) {
  return <><PageHeader title="My seat" description="Your current seat assignment." /><div className="panel">{value ? <div className="seat-detail"><span className="eyebrow">ASSIGNED SEAT</span><strong>{value.seatNumber || 'Seat'}</strong><span>Room ID: {value.roomId || '—'}</span><StatusBadge value={value.status} /><small>Assigned {value.allocatedAt ? new Date(value.allocatedAt).toLocaleString() : '—'}</small></div> : <EmptyState title="No active seat allocation" message="Contact the reception desk if you need help with a seat." />}</div></>;
}

function CandidateAttendance({ values, saving, onCheckIn, onCheckOut }) {
  const [history, summary] = values;
  const checkedIn = history?.find((row) => row.status === 'CHECKED_IN');
  return <>
    <PageHeader title="Attendance history" description="Review your recent check-ins and time spent in the library." />
    <div className="stats-grid"><Stat label="Total visits" value={summary?.visitCount ?? 0} /><Stat label="Time in library" value={duration(summary?.totalTimeSpentSeconds || 0)} /></div>
    <div className="panel mt-4">
      <h2>{checkedIn ? 'You are currently checked in' : 'Record your library visit'}</h2>
      <p className="muted-copy">{checkedIn
        ? `Checked in at ${formatAttendanceDateTime(checkedIn.checkedInAt)}. Check out when you leave.`
        : 'Check in when you arrive. Your eligibility and library opening hours are verified automatically.'}</p>
      <button className={`btn ${checkedIn ? 'btn-outline-primary' : 'btn-primary'}`} disabled={saving}
        onClick={checkedIn ? onCheckOut : onCheckIn}>
        {saving ? 'Saving…' : checkedIn ? 'Check out' : 'Check in'}
      </button>
    </div>
    <div className="panel mt-4"><DataTable rows={history || []} columns={[
      { key: 'attendanceDate', label: 'Date', render: (row) => formatAttendanceDate(row.attendanceDate) },
      { key: 'checkedInAt', label: 'Checked in', render: (row) => formatAttendanceDateTime(row.checkedInAt) },
      { key: 'checkedOutAt', label: 'Checked out', render: (row) => formatAttendanceDateTime(row.checkedOutAt) },
      { key: 'timeSpentSeconds', label: 'Time spent', render: (row) => formatAttendanceDuration(row.timeSpentSeconds) },
      { key: 'status', label: 'Status', render: (row) => <StatusBadge value={row.status} /> }
    ]} emptyMessage="No attendance history yet." /></div>
  </>;
}

function CandidatePayments({ values, onPrint }) {
  const [page, financial] = values;
  const rows = page?.content || page?.items || [];
  return <>
    <PageHeader title="Payments and receipts" description="View your payment history and open your printable receipts." />
    <div className="stats-grid"><Stat label="Amount paid" value={currency(financial?.amountPaid)} /><Stat label="Refunded" value={currency(financial?.amountRefunded)} /><Stat label="Balance due" value={currency(financial?.remainingBalance)} /></div>
    <div className="panel mt-4"><DataTable rows={rows} columns={[
      { key: 'receiptNumber', label: 'Receipt number' }, { key: 'amount', label: 'Amount', render: (row) => currency(row.amount) },
      { key: 'refundedAmount', label: 'Refunded', render: (row) => currency(row.refundedAmount) },
      { key: 'paymentMethod', label: 'Method' }, { key: 'status', label: 'Status', render: (row) => <StatusBadge value={row.status} /> },
      { key: 'receivedAt', label: 'Date' },
      { key: 'actions', label: 'Receipt', render: (row) => <button className="btn btn-sm btn-outline-primary" onClick={() => onPrint(row)}>Download / print</button> }
    ]} emptyMessage="No payments have been recorded." /></div>
  </>;
}

function Stat({ label, value }) {
  return <div className="stat-card stat-card-soft"><span className="stat-label">{label}</span><strong>{value}</strong></div>;
}
function setValue(key, form, setForm) {
  return (event) => setForm({ ...form, [key]: event.target.value });
}
function currency(value) {
  return new Intl.NumberFormat(undefined, { style: 'currency', currency: 'INR' }).format(Number(value || 0));
}
function duration(seconds = 0) {
  return `${Math.floor(seconds / 3600)}h ${Math.floor((seconds % 3600) / 60)}m`;
}
