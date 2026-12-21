import { useCallback, useEffect, useState } from 'react';
import { AlertMessage, DataTable, Field, PageHeader, StatusBadge, useFeedback } from '../components/Feedback.jsx';
import { candidateApi, subscriptionApi } from '../services/api.js';
import { useAuth } from '../state/AuthContext.jsx';

const blankPlan = { name: '', durationDays: 30, price: '0.00', description: '', active: true };

export default function SubscriptionsPage() {
  const { user, libraryId } = useAuth();
  const roles = user?.roles || [];
  const isSuperAdmin = roles.includes('SUPER_ADMIN');
  const canManage = roles.some((role) => ['SUPER_ADMIN', 'LIBRARY_ADMIN'].includes(role));
  const canListPlans = roles.some((role) => ['SUPER_ADMIN', 'LIBRARY_ADMIN', 'ACCOUNTANT'].includes(role));
  const canSearchCandidates = roles.some((role) => ['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST'].includes(role));
  const [plans, setPlans] = useState([]);
  const [globalPlans, setGlobalPlans] = useState([]);
  const [planForm, setPlanForm] = useState(blankPlan);
  const [globalForm, setGlobalForm] = useState(blankPlan);
  const [editPlan, setEditPlan] = useState(null);
  const [editGlobalPlan, setEditGlobalPlan] = useState(null);
  const [candidateSearch, setCandidateSearch] = useState('');
  const [candidateResults, setCandidateResults] = useState([]);
  const [candidateId, setCandidateId] = useState('');
  const [selectedPlanId, setSelectedPlanId] = useState('');
  const [current, setCurrent] = useState(null);
  const [history, setHistory] = useState([]);
  const [trial, setTrial] = useState(null);
  const [events, setEvents] = useState([]);
  const [additionalDays, setAdditionalDays] = useState(1);
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const { feedback, setFeedback, run } = useFeedback();

  const loadPlans = useCallback(async () => {
    if (!libraryId || !canListPlans) return;
    setLoading(true);
    const [result, globalResult] = await Promise.all([
      run(() => roles.includes('LIBRARY_ADMIN') ? subscriptionApi.libraryPlans(libraryId) : subscriptionApi.availablePlans(libraryId)),
      isSuperAdmin ? run(() => subscriptionApi.globalPlansManage()) : Promise.resolve(null)
    ]);
    if (result) setPlans(result);
    if (globalResult) setGlobalPlans(globalResult);
    setLoading(false);
  }, [libraryId, isSuperAdmin, canListPlans, roles]);
  useEffect(() => { loadPlans(); }, [loadPlans]);

  const search = async () => {
    if (!canSearchCandidates) return;
    if (!candidateSearch.trim() || !libraryId) return;
    const result = await run(() => candidateApi.list(libraryId, { q: candidateSearch.trim(), status: 'ACTIVE', page: 0, size: 10 }));
    if (result) setCandidateResults(result.items || []);
  };

  const loadCandidate = async () => {
    if (!candidateId || !libraryId) return;
    setLoading(true);
    const [currentData, historyData, trialData, eventData] = await Promise.all([
      run(() => subscriptionApi.current(libraryId, candidateId)),
      run(() => subscriptionApi.history(libraryId, candidateId)),
      run(() => subscriptionApi.trial(libraryId, candidateId)),
      canManage ? run(() => subscriptionApi.events(libraryId, candidateId)) : Promise.resolve([])
    ]);
    setCurrent(currentData);
    setHistory(historyData || []);
    setTrial(trialData);
    if (eventData) setEvents(eventData);
    setLoading(false);
  };

  const savePlan = async (event) => {
    event.preventDefault(); setSaving(true);
    const payload = { ...planForm, durationDays: Number(planForm.durationDays), price: Number(planForm.price) };
    const result = await run(() => isSuperAdmin
      ? (editPlan ? subscriptionApi.updateGlobalPlan(editPlan.id, payload) : subscriptionApi.createGlobalPlan(payload))
      : (editPlan ? subscriptionApi.updateLibraryPlan(libraryId, editPlan.id, payload) : subscriptionApi.createLibraryPlan(libraryId, payload)),
    editPlan ? 'Plan updated.' : 'Plan created.');
    if (result) { setPlanForm(blankPlan); setEditPlan(null); await loadPlans(); }
    setSaving(false);
  };

  const saveGlobalPlan = async (event) => {
    event.preventDefault(); setSaving(true);
    const payload = { ...globalForm, durationDays: Number(globalForm.durationDays), price: Number(globalForm.price) };
    const result = await run(() => editGlobalPlan
      ? subscriptionApi.updateGlobalPlan(editGlobalPlan.id, payload)
      : subscriptionApi.createGlobalPlan(payload), editGlobalPlan ? 'Global plan updated.' : 'Global plan created.');
    if (result) {
      setGlobalForm(blankPlan);
      setEditGlobalPlan(null);
      const updated = await run(() => subscriptionApi.globalPlansManage());
      if (updated) setGlobalPlans(updated);
    }
    setSaving(false);
  };

  const actOnSubscription = async (action, planId) => {
    if (!candidateId) return;
    if (['activate', 'renew'].includes(action) && !planId) {
      setFeedback({ kind: 'warning', message: 'Select a subscription plan first.' });
      return;
    }
    let result;
    if (action === 'activate') result = await run(() => subscriptionApi.activate(libraryId, candidateId, planId), 'Subscription activated.');
    if (action === 'renew') result = await run(() => subscriptionApi.renew(libraryId, candidateId, planId), 'Subscription renewed.');
    if (action === 'extend') result = await run(() => subscriptionApi.extend(libraryId, candidateId, Number(additionalDays)), 'Subscription extended.');
    if (action === 'cancel') {
      if (!window.confirm('Cancel this candidate’s subscription?')) return;
      result = await run(() => subscriptionApi.cancel(libraryId, candidateId), 'Subscription cancelled.');
    }
    if (result) await loadCandidate();
  };

  return (
    <>
      <PageHeader title="Subscriptions and plans" description="Review subscription status, trial history and available plans." />
      <AlertMessage kind={feedback?.kind} onClose={() => setFeedback(null)}>{feedback?.message}</AlertMessage>
      {canListPlans && <section className="panel mb-4">
        <h2>{isSuperAdmin ? 'Library subscription plans' : 'Available plans'}</h2>
        <DataTable loading={loading} rows={plans} columns={[
          { key: 'name', label: 'Plan' }, { key: 'durationDays', label: 'Duration (days)' }, { key: 'price', label: 'Price' },
          { key: 'description', label: 'Description' }, { key: 'active', label: 'Status', render: (row) => <StatusBadge value={row.active ? 'ACTIVE' : 'INACTIVE'} /> },
          ...(canManage ? [{ key: 'actions', label: 'Actions', render: (row) => <button className="btn btn-sm btn-outline-primary" onClick={() => { setEditPlan(row); setPlanForm({ name: row.name, durationDays: row.durationDays, price: row.price, description: row.description || '', active: row.active }); }}>Edit</button> }] : [])
        ]} emptyMessage="No subscription plans are available for this library." />
      </section>}
      {isSuperAdmin && <section className="panel mb-4">
        <h2>Global subscription plans</h2>
        <p className="muted-copy">These plans are shared across libraries. Use the separate library plan section for location-specific plans.</p>
        <DataTable loading={loading} rows={globalPlans} columns={[
          { key: 'name', label: 'Plan' }, { key: 'durationDays', label: 'Duration (days)' },
          { key: 'price', label: 'Price' }, { key: 'description', label: 'Description' },
          { key: 'active', label: 'Status', render: (row) => <StatusBadge value={row.active ? 'ACTIVE' : 'INACTIVE'} /> },
          { key: 'actions', label: 'Actions', render: (row) => <button className="btn btn-sm btn-outline-primary" onClick={() => {
            setEditGlobalPlan(row);
            setGlobalForm({ name: row.name, durationDays: row.durationDays, price: row.price, description: row.description || '', active: row.active });
          }}>Edit</button> }
        ]} emptyMessage="No global plans are configured." />
        <form className="form-grid mt-3" onSubmit={saveGlobalPlan}>
          <Field label="Plan name"><input className="form-control" required maxLength="120" value={globalForm.name} onChange={setValue('name', globalForm, setGlobalForm)} /></Field>
          <Field label="Duration in days"><input className="form-control" type="number" min="1" required value={globalForm.durationDays} onChange={setValue('durationDays', globalForm, setGlobalForm)} /></Field>
          <Field label="Price"><input className="form-control" type="number" min="0" step="0.01" required value={globalForm.price} onChange={setValue('price', globalForm, setGlobalForm)} /></Field>
          <Field label="Description"><input className="form-control" maxLength="2000" value={globalForm.description} onChange={setValue('description', globalForm, setGlobalForm)} /></Field>
          <Field label="Plan status"><select className="form-select" value={String(globalForm.active)} onChange={(event) => setGlobalForm({ ...globalForm, active: event.target.value === 'true' })}><option value="true">Active</option><option value="false">Inactive</option></select></Field>
          <div className="form-actions"><button className="btn btn-primary" disabled={saving}>{editGlobalPlan ? 'Save global plan' : 'Create global plan'}</button><button type="button" className="btn btn-outline-secondary" onClick={() => { setEditGlobalPlan(null); setGlobalForm(blankPlan); }}>Clear</button></div>
        </form>
      </section>}
      {canManage && <section className="panel mb-4">
        <h2>{editPlan ? 'Update subscription plan' : 'Create a library plan'}</h2>
        <form className="form-grid" onSubmit={savePlan}>
          <Field label="Plan name"><input className="form-control" required maxLength="120" value={planForm.name} onChange={setValue('name', planForm, setPlanForm)} /></Field>
          <Field label="Duration in days"><input className="form-control" type="number" min="1" required value={planForm.durationDays} onChange={setValue('durationDays', planForm, setPlanForm)} /></Field>
          <Field label="Price"><input className="form-control" type="number" min="0" step="0.01" required value={planForm.price} onChange={setValue('price', planForm, setPlanForm)} /></Field>
          <Field label="Description"><input className="form-control" maxLength="2000" value={planForm.description} onChange={setValue('description', planForm, setPlanForm)} /></Field>
          <Field label="Plan status"><select className="form-select" value={String(planForm.active)} onChange={(event) => setPlanForm({ ...planForm, active: event.target.value === 'true' })}><option value="true">Active</option><option value="false">Inactive</option></select></Field>
          <div className="form-actions"><button className="btn btn-primary" disabled={saving}>{saving ? 'Saving…' : editPlan ? 'Save plan' : 'Create plan'}</button><button type="button" className="btn btn-outline-secondary" onClick={() => { setEditPlan(null); setPlanForm(blankPlan); }}>Clear</button></div>
        </form>
        {isSuperAdmin && <div className="notice-card mt-3"><strong>Global plan management</strong><span>Global plans are available at the backend API, but the form above creates or edits library-specific plans.</span></div>}
      </section>}
      <section className="panel">
        <h2>Candidate subscription details</h2>
        <div className="form-grid">
          {canSearchCandidates
            ? <><Field label="Search candidate"><div className="input-group"><input className="form-control" value={candidateSearch} onChange={(event) => setCandidateSearch(event.target.value)} /><button className="btn btn-outline-primary" onClick={search}>Search</button></div></Field>
              <Field label="Candidate"><select className="form-select" value={candidateId} onChange={(event) => setCandidateId(event.target.value)}><option value="">Select candidate</option>{candidateResults.map((item) => <option value={item.id} key={item.id}>{item.fullName} · {item.candidateId}</option>)}</select></Field></>
            : <Field label="Candidate UUID"><input className="form-control" value={candidateId} onChange={(event) => setCandidateId(event.target.value)} placeholder="Enter a candidate UUID provided to you" /></Field>}
          <div className="form-actions"><button className="btn btn-primary" disabled={!candidateId} onClick={loadCandidate}>View subscription history</button></div>
        </div>
        {candidateId && <div className="subscription-actions">
          {current && <div className="subscription-current"><div><span className="stat-label">Current subscription</span><strong><StatusBadge value={current.status} /> · {current.durationDays} days</strong><small>Expires {dateTime(current.expiresAt)} · grace ends {dateTime(current.graceEndsAt)}</small></div>
            {canManage && <div className="table-actions"><button className="btn btn-outline-danger" onClick={() => actOnSubscription('cancel')}>Cancel subscription</button></div>}</div>}
          {trial && <p className="candidate-meta">Trial: <StatusBadge value={trial.status} /> · ends {dateTime(trial.expiresAt)}</p>}
          {canManage && <div className="action-strip">
            <Field label="Plan for activate / renew"><select className="form-select" value={selectedPlanId} onChange={(event) => setSelectedPlanId(event.target.value)}><option value="">Select a plan</option>{plans.filter((plan) => plan.active).map((plan) => <option value={plan.id} key={plan.id}>{plan.name} · {plan.durationDays} days</option>)}</select></Field>
            <button className="btn btn-outline-primary" onClick={() => actOnSubscription('activate', selectedPlanId)}>Activate</button>
            <button className="btn btn-outline-primary" onClick={() => actOnSubscription('renew', selectedPlanId)}>Renew</button>
            <Field label="Add days"><input className="form-control" type="number" min="1" value={additionalDays} onChange={(event) => setAdditionalDays(event.target.value)} /></Field>
            <button className="btn btn-outline-primary" onClick={() => actOnSubscription('extend')}>Extend</button>
          </div>}
        </div>}
        <h3 className="subsection-title">Subscription history</h3>
        <DataTable loading={loading && !!candidateId} rows={history} columns={[
          { key: 'planId', label: 'Plan ID' }, { key: 'durationDays', label: 'Duration' }, { key: 'price', label: 'Price' },
          { key: 'startsAt', label: 'Starts' }, { key: 'expiresAt', label: 'Expires' },
          { key: 'status', label: 'Status', render: (row) => <StatusBadge value={row.status} /> }
        ]} emptyMessage={candidateId ? 'No subscription history is available.' : 'Select a candidate to load subscription history.'} />
        {events.length > 0 && <><h3 className="subsection-title">Subscription events</h3><DataTable rows={events} /></>}
      </section>
    </>
  );
}

function setValue(key, form, setForm) {
  return (event) => setForm({ ...form, [key]: event.target.value });
}
function dateTime(value) {
  return value ? new Date(value).toLocaleString() : '—';
}
