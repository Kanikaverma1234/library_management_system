import { useCallback, useEffect, useState } from 'react';
import { AlertMessage, DataTable, Field, PageHeader, Pagination, StatusBadge, useFeedback } from '../components/Feedback.jsx';
import { candidateApi, download, openPrintReceipt, paymentApi, subscriptionApi } from '../services/api.js';
import { useAuth } from '../state/AuthContext.jsx';

const blankPayment = { amount: '', paymentMethod: 'CASH', reference: '', remarks: '' };
const methods = ['CASH', 'UPI', 'BANK_TRANSFER', 'ONLINE'];

export default function PaymentsPage() {
  const { user, libraryId } = useAuth();
  const canCollect = user?.roles?.some((role) => ['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST'].includes(role));
  const canRefund = canCollect;
  const [rows, setRows] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [filters, setFilters] = useState({ candidateId: '', receiptNumber: '', fromDate: '', toDate: '' });
  const [candidateQuery, setCandidateQuery] = useState('');
  const [candidates, setCandidates] = useState([]);
  const [candidateId, setCandidateId] = useState('');
  const [subscriptions, setSubscriptions] = useState([]);
  const [subscriptionId, setSubscriptionId] = useState('');
  const [financial, setFinancial] = useState(null);
  const [form, setForm] = useState(blankPayment);
  const [selectedPayment, setSelectedPayment] = useState(null);
  const [refundForm, setRefundForm] = useState({ amount: '', reason: '', reference: '' });
  const [loading, setLoading] = useState(false);
  const { feedback, setFeedback, run } = useFeedback();

  const load = useCallback(async () => {
    if (!libraryId) return;
    setLoading(true);
    const result = await run(() => paymentApi.list(libraryId, {
      ...filters, candidateId: filters.candidateId || undefined,
      receiptNumber: filters.receiptNumber || undefined,
      fromDate: filters.fromDate || undefined, toDate: filters.toDate || undefined,
      page, size: 20
    }));
    if (result) {
      setRows(result.content || result.items || []);
      setTotalPages(result.totalPages || 0);
    }
    setLoading(false);
  }, [libraryId, filters, page]);
  useEffect(() => { load(); }, [load]);

  const findCandidates = async () => {
    if (!candidateQuery.trim()) return;
    const result = await run(() => candidateApi.list(libraryId, { q: candidateQuery.trim(), status: 'ACTIVE', page: 0, size: 10 }));
    if (result) setCandidates(result.items || []);
  };

  const chooseCandidate = async (id) => {
    setCandidateId(id);
    setSubscriptionId('');
    setFinancial(null);
    if (!id) { setSubscriptions([]); return; }
    const result = await run(() => subscriptionApi.history(libraryId, id));
    if (result) setSubscriptions(result);
  };

  const chooseSubscription = async (id) => {
    setSubscriptionId(id);
    if (!id) { setFinancial(null); return; }
    const result = await run(() => paymentApi.financial(libraryId, id));
    if (result) setFinancial(result);
  };

  const registerPayment = async (event) => {
    event.preventDefault();
    if (!candidateId || !subscriptionId) return;
    const key = window.crypto?.randomUUID?.() || `${Date.now()}-${Math.random().toString(36).slice(2)}`;
    const result = await run(() => paymentApi.receive(libraryId, candidateId, subscriptionId, key, {
      ...form, amount: Number(form.amount), reference: form.reference || null, remarks: form.remarks || null
    }), 'Payment recorded successfully.');
    if (result) {
      setForm(blankPayment);
      setSelectedPayment(result);
      await chooseSubscription(subscriptionId);
      await load();
    }
  };

  const refund = async (event) => {
    event.preventDefault();
    if (!selectedPayment) return;
    const result = await run(() => paymentApi.refund(libraryId, selectedPayment.id, {
      ...refundForm, amount: Number(refundForm.amount)
    }), 'Refund recorded. Payment and refund history are preserved.');
    if (result) { setRefundForm({ amount: '', reason: '', reference: '' }); await load(); }
  };

  const printReceipt = (row) => run(
    () => openPrintReceipt(paymentApi.printReceiptUrl(row.id)),
    null
  );
  const loadRefunds = async (row) => {
    setSelectedPayment(row);
    const result = await run(() => paymentApi.refunds(libraryId, row.id));
    if (result) {
      const text = result.length ? result.map((item) => `${item.amount} · ${item.reason} · ${new Date(item.processedAt).toLocaleString()}`).join('\n') : 'No refunds recorded.';
      window.alert(`Refund history for ${row.receiptNumber}\n\n${text}`);
    }
  };

  return (
    <>
      <PageHeader title="Payments and refunds" description="Record manual payments, review receipts and manage refunds." />
      <AlertMessage kind={feedback?.kind} onClose={() => setFeedback(null)}>{feedback?.message}</AlertMessage>
      {canCollect && <div className="panel mb-4">
        <h2>Register a payment</h2>
        <div className="form-grid">
          <Field label="Search candidate"><div className="input-group"><input className="form-control" value={candidateQuery} onChange={(event) => setCandidateQuery(event.target.value)} /><button className="btn btn-outline-primary" onClick={findCandidates}>Search</button></div></Field>
          <Field label="Candidate"><select className="form-select" value={candidateId} onChange={(event) => chooseCandidate(event.target.value)}><option value="">Select candidate</option>{candidates.map((candidate) => <option value={candidate.id} key={candidate.id}>{candidate.fullName} · {candidate.candidateId}</option>)}</select></Field>
          <Field label="Subscription"><select className="form-select" value={subscriptionId} onChange={(event) => chooseSubscription(event.target.value)}><option value="">Select subscription</option>{subscriptions.map((subscription) => <option value={subscription.id} key={subscription.id}>{subscription.status} · {subscription.durationDays} days · {subscription.id}</option>)}</select></Field>
          {financial && <div className="balance-banner"><span>Outstanding balance</span><strong>{currency(financial.remainingBalance)}</strong></div>}
        </div>
        <form className="form-grid mt-3" onSubmit={registerPayment}>
          <Field label="Amount"><input className="form-control" type="number" min="0.01" step="0.01" required value={form.amount} onChange={setValue('amount', form, setForm)} /></Field>
          <Field label="Payment method"><select className="form-select" value={form.paymentMethod} onChange={setValue('paymentMethod', form, setForm)}>{methods.map((method) => <option key={method} value={method}>{method.replaceAll('_', ' ')}</option>)}</select></Field>
          <Field label="Reference number (optional)"><input className="form-control" maxLength="255" value={form.reference} onChange={setValue('reference', form, setForm)} /></Field>
          <Field label="Remarks (optional)"><input className="form-control" maxLength="4000" value={form.remarks} onChange={setValue('remarks', form, setForm)} /></Field>
          <div className="form-actions"><button className="btn btn-primary" disabled={!candidateId || !subscriptionId}>Register payment</button></div>
        </form>
        <p className="form-text mt-2">Payments are recorded manually. This does not connect to a payment gateway.</p>
        {selectedPayment && <div className="receipt-result"><strong>Receipt {selectedPayment.receiptNumber}</strong><span>{currency(selectedPayment.amount)} · {selectedPayment.paymentMethod}</span><button className="btn btn-outline-primary" onClick={() => printReceipt(selectedPayment)}>Print receipt</button></div>}
      </div>}
      <div className="panel mb-4">
        <h2>Payment history</h2>
        <div className="filter-row">
          <Field label="Candidate UUID"><input className="form-control" value={filters.candidateId} onChange={setValue('candidateId', filters, setFilters)} /></Field>
          <Field label="Receipt number"><input className="form-control" value={filters.receiptNumber} onChange={setValue('receiptNumber', filters, setFilters)} /></Field>
          <Field label="From"><input className="form-control" type="date" value={filters.fromDate} onChange={setValue('fromDate', filters, setFilters)} /></Field>
          <Field label="To"><input className="form-control" type="date" value={filters.toDate} onChange={setValue('toDate', filters, setFilters)} /></Field>
        </div>
        <DataTable loading={loading} rows={rows} columns={[
          { key: 'receiptNumber', label: 'Receipt' }, { key: 'candidateId', label: 'Candidate ID' },
          { key: 'amount', label: 'Amount', render: (row) => currency(row.amount) },
          { key: 'refundedAmount', label: 'Refunded', render: (row) => currency(row.refundedAmount) },
          { key: 'paymentMethod', label: 'Method' }, { key: 'status', label: 'Status', render: (row) => <StatusBadge value={row.status} /> },
          { key: 'receivedAt', label: 'Received' },
          { key: 'actions', label: 'Actions', render: (row) => <div className="table-actions"><button className="btn btn-sm btn-outline-primary" onClick={() => printReceipt(row)}>Receipt</button><button className="btn btn-sm btn-outline-secondary" onClick={() => loadRefunds(row)}>Refund history</button>{canRefund && <button className="btn btn-sm btn-outline-danger" onClick={() => setSelectedPayment(row)}>Refund</button>}</div> }
        ]} />
        <Pagination page={page} totalPages={totalPages} onPageChange={setPage} />
      </div>
      {canRefund && selectedPayment && <div className="panel">
        <h2>Record refund for {selectedPayment.receiptNumber}</h2>
        <form className="form-grid" onSubmit={refund}>
          <Field label="Refund amount"><input className="form-control" type="number" min="0.01" step="0.01" required value={refundForm.amount} onChange={setValue('amount', refundForm, setRefundForm)} /></Field>
          <Field label="Reason"><input className="form-control" required maxLength="1000" value={refundForm.reason} onChange={setValue('reason', refundForm, setRefundForm)} /></Field>
          <Field label="Reference (optional)"><input className="form-control" maxLength="255" value={refundForm.reference} onChange={setValue('reference', refundForm, setRefundForm)} /></Field>
          <div className="form-actions"><button className="btn btn-danger">Record refund</button><button type="button" className="btn btn-outline-secondary" onClick={() => setSelectedPayment(null)}>Cancel</button></div>
        </form>
      </div>}
    </>
  );
}

function setValue(key, form, setForm) {
  return (event) => setForm({ ...form, [key]: event.target.value });
}
function currency(value) {
  return new Intl.NumberFormat(undefined, { style: 'currency', currency: 'INR' }).format(Number(value || 0));
}
