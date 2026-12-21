import { useState } from 'react';
import { AlertMessage, DataTable, Field, PageHeader, Pagination, useFeedback } from '../components/Feedback.jsx';
import { auditApi } from '../services/api.js';
import { useAuth } from '../state/AuthContext.jsx';

export default function AuditPage() {
  const { user, libraryId } = useAuth();
  const systemWide = user?.roles?.includes('SUPER_ADMIN');
  const [filters, setFilters] = useState({ action: '', entityType: '', from: '', to: '' });
  const [result, setResult] = useState({ items: [], totalPages: 0 });
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(false);
  const { feedback, setFeedback, run } = useFeedback();

  const load = async (targetPage = 0) => {
    setLoading(true);
    const params = {
      ...filters,
      from: filters.from || undefined,
      to: filters.to || undefined,
      page: targetPage,
      size: 20
    };
    const data = await run(() => systemWide
      ? auditApi.system({ ...params, libraryId: libraryId || undefined })
      : auditApi.library(libraryId, params));
    if (data) { setResult(data); setPage(targetPage); }
    setLoading(false);
  };

  return (
    <>
      <PageHeader title="Audit logs" description="Review recorded administrative and operational changes." />
      <AlertMessage kind={feedback?.kind} onClose={() => setFeedback(null)}>{feedback?.message}</AlertMessage>
      <div className="panel">
        <div className="filter-row">
          <Field label="Entity type"><input className="form-control" value={filters.entityType} onChange={(event) => setFilters({ ...filters, entityType: event.target.value })} /></Field>
          <Field label="Action"><input className="form-control" value={filters.action} onChange={(event) => setFilters({ ...filters, action: event.target.value })} /></Field>
          <Field label="From"><input className="form-control" type="datetime-local" value={filters.from} onChange={(event) => setFilters({ ...filters, from: event.target.value })} /></Field>
          <Field label="To"><input className="form-control" type="datetime-local" value={filters.to} onChange={(event) => setFilters({ ...filters, to: event.target.value })} /></Field>
          <div className="filter-actions"><button className="btn btn-primary" onClick={() => load(0)}>Search logs</button></div>
        </div>
        <DataTable loading={loading} rows={result.items || []} columns={[
          { key: 'createdAt', label: 'Date and time' }, { key: 'entityType', label: 'Entity' },
          { key: 'action', label: 'Action' }, { key: 'entityId', label: 'Record ID' },
          { key: 'actorUserId', label: 'Actor ID' }, { key: 'details', label: 'Details' }, { key: 'ipAddress', label: 'IP address' }
        ]} emptyMessage="Set filters and search to view audit records." />
        <Pagination page={page} totalPages={result.totalPages} onPageChange={load} />
      </div>
    </>
  );
}
