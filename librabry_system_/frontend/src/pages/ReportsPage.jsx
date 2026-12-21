import { useState } from 'react';
import { AlertMessage, DataTable, Field, PageHeader, Pagination, useFeedback } from '../components/Feedback.jsx';
import { download, reportApi } from '../services/api.js';
import { useAuth } from '../state/AuthContext.jsx';
import { formatAttendanceDate, formatAttendanceDateTime, formatAttendanceDuration } from '../utils/dateTime.js';

const financial = ['DAILY_COLLECTION', 'MONTHLY_COLLECTION', 'PAYMENT_METHOD_BREAKDOWN', 'REFUND', 'OUTSTANDING_BALANCE', 'SUBSCRIPTION_REVENUE'];
const operational = ['CANDIDATE_REGISTRATION', 'SUBSCRIPTION_EXPIRY', 'ATTENDANCE', 'SEAT_OCCUPANCY'];

export default function ReportsPage() {
  const { user, libraryId } = useAuth();
  const roles = user?.roles || [];
  const isSuperAdmin = roles.includes('SUPER_ADMIN');
  const canOperational = roles.some((role) => ['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST'].includes(role));
  const canFinancial = roles.some((role) => ['SUPER_ADMIN', 'LIBRARY_ADMIN', 'ACCOUNTANT'].includes(role));
  const choices = [
    ...(canOperational ? operational : []),
    ...(canOperational && isSuperAdmin || roles.includes('LIBRARY_ADMIN') ? ['LIBRARY_PERFORMANCE'] : []),
    ...(canFinancial ? financial : []),
    ...(canOperational || roles.includes('ACCOUNTANT') ? ['SUBSCRIPTION_EXPIRY'] : [])
  ];
  const [type, setType] = useState(choices[0] || 'ATTENDANCE');
  const [filters, setFilters] = useState({ from: '', to: '' });
  const [data, setData] = useState({ items: [], page: 0, totalPages: 0 });
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(false);
  const { feedback, setFeedback, run } = useFeedback();
  const isFinancialReport = financial.includes(type);

  const load = async (nextPage = page) => {
    setLoading(true);
    const result = await run(() => reportApi.report(type, libraryId, {
      ...filters, from: filters.from || undefined, to: filters.to || undefined, page: nextPage, size: 20
    }));
    if (result) { setData(result); setPage(nextPage); }
    setLoading(false);
  };

  const exportCsv = () => run(() => download(
  reportApi.exportUrl(type, libraryId, {
      ...filters, from: filters.from || undefined, to: filters.to || undefined
    }), `${type.toLowerCase()}.csv`
  ), 'CSV report downloaded.');

  return (
    <>
      <PageHeader title="Reports" description="Review operational and financial activity or export a CSV report." />
      <AlertMessage kind={feedback?.kind} onClose={() => setFeedback(null)}>{feedback?.message}</AlertMessage>
      <div className="panel">
        <div className="filter-row report-filters">
          <Field label="Report type"><select className="form-select" value={type} onChange={(event) => { setType(event.target.value); setData({ items: [] }); setPage(0); }}>{choices.map((item) => <option key={item} value={item}>{label(item)}</option>)}</select></Field>
          <Field label="From date"><input className="form-control" type="date" value={filters.from} onChange={(event) => setFilters({ ...filters, from: event.target.value })} /></Field>
          <Field label="To date"><input className="form-control" type="date" value={filters.to} onChange={(event) => setFilters({ ...filters, to: event.target.value })} /></Field>
          <div className="filter-actions"><button className="btn btn-primary" onClick={() => load(0)}>Run report</button><button className="btn btn-outline-primary" disabled={!data.items?.length} onClick={exportCsv}>Download CSV</button></div>
        </div>
        <div className="report-kind-note">{isFinancialReport ? 'Financial report access is restricted to authorized library administrators and accountants.' : 'Operational report access follows the backend role policy.'}</div>
        <DataTable loading={loading} rows={data.items || []} columns={type === 'ATTENDANCE' ? [
          { key: 'candidate_code', label: 'Candidate ID' },
          { key: 'full_name', label: 'Candidate' },
          { key: 'attendance_date', label: 'Date', render: (row) => formatAttendanceDate(row.attendance_date) },
          { key: 'checked_in_at', label: 'Checked in', render: (row) => formatAttendanceDateTime(row.checked_in_at) },
          { key: 'checked_out_at', label: 'Checked out', render: (row) => formatAttendanceDateTime(row.checked_out_at) },
          { key: 'seconds_spent', label: 'Time in library', render: (row) => formatAttendanceDuration(row.seconds_spent) },
          { key: 'status', label: 'Status' }
        ] : undefined} emptyMessage="Choose a report and run it to view results." />
        <Pagination page={page} totalPages={data.totalPages} onPageChange={load} />
      </div>
    </>
  );
}

function label(value) {
  return value.toLowerCase().replaceAll('_', ' ').replace(/\b\w/g, (letter) => letter.toUpperCase());
}
