import { useState } from 'react';
import { errorMessage } from '../services/api.js';

export function PageHeader({ title, description, actions }) {
  return (
    <div className="page-heading">
      <div>
        <h1>{title}</h1>
        {description && <p>{description}</p>}
      </div>
      {actions && <div className="page-actions">{actions}</div>}
    </div>
  );
}

export function AlertMessage({ kind = 'info', children, onClose }) {
  if (!children) return null;
  return (
    <div className={`alert alert-${kind} alert-dismissible`} role="alert">
      {children}
      {onClose && <button type="button" className="btn-close" aria-label="Close" onClick={onClose} />}
    </div>
  );
}

export function useFeedback() {
  const [feedback, setFeedback] = useState(null);
  const run = async (operation, successMessage) => {
    setFeedback(null);
    try {
      const result = await operation();
      if (successMessage) setFeedback({ kind: 'success', message: successMessage });
      return result;
    } catch (error) {
      setFeedback({ kind: 'danger', message: errorMessage(error) });
      return null;
    }
  };
  return { feedback, setFeedback, run };
}

export function LoadingState({ label = 'Loading data…' }) {
  return <div className="loading-state"><span className="spinner-border" role="status" />{label}</div>;
}

export function EmptyState({ title = 'No records found', message = 'Try changing your search or filters.' }) {
  return <div className="empty-state"><strong>{title}</strong><span>{message}</span></div>;
}

export function StatusBadge({ value }) {
  const status = String(value || 'UNKNOWN').toUpperCase();
  const tone = ['ACTIVE', 'AVAILABLE', 'SUCCESS', 'CHECKED_IN', 'PAID', 'DELIVERED'].includes(status)
    ? 'success'
    : ['INACTIVE', 'EXPIRED', 'REFUNDED', 'CANCELLED', 'FAILED', 'MAINTENANCE'].includes(status)
      ? 'muted'
      : ['OCCUPIED', 'GRACE', 'PARTIALLY_PAID', 'PENDING'].includes(status) ? 'warning' : 'info';
  return <span className={`status-badge status-${tone}`}>{String(value || '—').replaceAll('_', ' ')}</span>;
}

export function DataTable({ rows = [], columns, loading = false, emptyMessage }) {
  if (loading) return <LoadingState />;
  if (!rows.length) return <EmptyState message={emptyMessage} />;
  const visibleColumns = columns || Object.keys(rows[0]).slice(0, 7).map((key) => ({
    key, label: key.replaceAll(/([A-Z])/g, ' $1').replaceAll('_', ' ')
  }));
  return (
    <div className="table-responsive">
      <table className="table data-table align-middle mb-0">
        <thead><tr>{visibleColumns.map((column) => <th key={column.key}>{column.label}</th>)}</tr></thead>
        <tbody>
          {rows.map((row, index) => (
            <tr key={row.id || row.candidateId || row.receiptNumber || `${index}`}>
              {visibleColumns.map((column) => (
                <td key={column.key}>{column.render ? column.render(row) : formatValue(row[column.key])}</td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function Pagination({ page, totalPages, onPageChange }) {
  if (!totalPages || totalPages < 2) return null;
  return (
    <div className="pagination-row">
      <span>Page {page + 1} of {totalPages}</span>
      <div className="btn-group">
        <button className="btn btn-outline-primary" disabled={page <= 0} onClick={() => onPageChange(page - 1)}>Previous</button>
        <button className="btn btn-outline-primary" disabled={page + 1 >= totalPages} onClick={() => onPageChange(page + 1)}>Next</button>
      </div>
    </div>
  );
}

export function Field({ label, children, hint }) {
  return <div className="mb-3"><label className="form-label">{label}</label>{children}{hint && <div className="form-text">{hint}</div>}</div>;
}

export function formatValue(value) {
  if (value == null || value === '') return '—';
  if (typeof value === 'boolean') return value ? 'Yes' : 'No';
  if (typeof value === 'object') return JSON.stringify(value);
  return String(value);
}
