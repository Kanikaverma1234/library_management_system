import { useCallback, useEffect, useState } from 'react';
import { AlertMessage, DataTable, Field, PageHeader, Pagination, StatusBadge, useFeedback } from '../components/Feedback.jsx';
import { attendanceApi, candidateApi } from '../services/api.js';
import { useAuth } from '../state/AuthContext.jsx';
import { formatAttendanceDate, formatAttendanceDateTime, formatAttendanceDuration } from '../utils/dateTime.js';

export default function AttendancePage() {
  const { libraryId } = useAuth();
  const [data, setData] = useState({ items: [], page: 0, totalPages: 0 });
  const [candidateId, setCandidateId] = useState('');
  const [candidateQuery, setCandidateQuery] = useState('');
  const [candidates, setCandidates] = useState([]);
  const [selectedCandidateId, setSelectedCandidateId] = useState('');
  const [date, setDate] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(false);
  const { feedback, setFeedback, run } = useFeedback();

  const load = useCallback(async () => {
    if (!libraryId) return;
    setLoading(true);
    const result = await run(() => attendanceApi.list(libraryId, {
      candidateId: candidateId || undefined, date: date || undefined, page, size: 20
    }));
    if (result) setData(result);
    setLoading(false);
  }, [libraryId, candidateId, date, page]);
  useEffect(() => { load(); }, [load]);

  const searchCandidates = async () => {
    if (!candidateQuery.trim()) return;
    const result = await run(() => candidateApi.list(libraryId, {
      q: candidateQuery.trim(), status: 'ACTIVE', page: 0, size: 10
    }));
    if (result) setCandidates(result.items || []);
  };
  const checkIn = async (event) => {
    event.preventDefault();
    if (!selectedCandidateId) return;
    const result = await run(
      () => attendanceApi.checkIn(libraryId, selectedCandidateId),
      'Candidate checked in.'
    );
    if (result) { setSelectedCandidateId(''); await load(); }
  };
  const checkOut = async (row) => {
    const result = await run(() => attendanceApi.checkOut(libraryId, row.candidateId), 'Candidate checked out.');
    if (result) await load();
  };

  return (
    <>
      <PageHeader title="Attendance" description="Record visits and review who is currently checked in." />
      <AlertMessage kind={feedback?.kind} onClose={() => setFeedback(null)}>{feedback?.message}</AlertMessage>
      <div className="panel mb-4">
        <h2>Record check-in</h2>
        <form className="inline-form" onSubmit={checkIn}>
          <Field label="Find candidate"><div className="input-group"><input className="form-control" value={candidateQuery} onChange={(event) => setCandidateQuery(event.target.value)} placeholder="Search by name or candidate ID" /><button type="button" className="btn btn-outline-primary" onClick={searchCandidates}>Search</button></div></Field>
          <Field label="Candidate"><select className="form-select" required value={selectedCandidateId} onChange={(event) => setSelectedCandidateId(event.target.value)}><option value="">Select candidate</option>{candidates.map((candidate) => <option value={candidate.id} key={candidate.id}>{candidate.fullName} · {candidate.candidateId}</option>)}</select></Field>
          <button className="btn btn-primary" disabled={!selectedCandidateId}>Record attendance</button>
        </form>
        <span className="form-text">Search by the candidate-facing ID or name. Eligibility and duplicate check-ins are verified automatically.</span>
      </div>
      <div className="panel">
        <div className="filter-row">
          <Field label="Filter by candidate"><select className="form-select" value={candidateId} onChange={(event) => { setCandidateId(event.target.value); setPage(0); }}><option value="">All candidates</option>{candidates.map((candidate) => <option value={candidate.id} key={candidate.id}>{candidate.fullName} · {candidate.candidateId}</option>)}</select></Field>
          <Field label="Attendance date"><input className="form-control" type="date" value={date} onChange={(event) => { setDate(event.target.value); setPage(0); }} /></Field>
        </div>
        <DataTable loading={loading} rows={data.items || []} columns={[
          { key: 'candidateId', label: 'Candidate ID' },
          { key: 'attendanceDate', label: 'Date', render: (row) => formatAttendanceDate(row.attendanceDate) },
          { key: 'checkedInAt', label: 'Checked in', render: (row) => formatAttendanceDateTime(row.checkedInAt) },
          { key: 'checkedOutAt', label: 'Checked out', render: (row) => formatAttendanceDateTime(row.checkedOutAt) },
          { key: 'timeSpentSeconds', label: 'Time in library', render: (row) => formatAttendanceDuration(row.timeSpentSeconds) },
          { key: 'status', label: 'Status', render: (row) => <StatusBadge value={row.status} /> },
          { key: 'actions', label: 'Actions', render: (row) => row.status === 'CHECKED_IN'
            ? <button className="btn btn-sm btn-outline-primary" onClick={() => checkOut(row)}>Check out</button> : '—' }
        ]} emptyMessage="No attendance records match these filters." />
        <Pagination page={page} totalPages={data.totalPages} onPageChange={setPage} />
      </div>
    </>
  );
}
