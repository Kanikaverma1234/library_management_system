import { useCallback, useEffect, useState } from 'react';
import { AlertMessage, DataTable, Field, PageHeader, Pagination, StatusBadge, useFeedback } from '../components/Feedback.jsx';
import { notificationApi } from '../services/api.js';
import { useAuth } from '../state/AuthContext.jsx';

export default function NotificationsPage() {
  const { user, libraryId } = useAuth();
  const canAnnounce = user?.roles?.some((role) => ['SUPER_ADMIN', 'LIBRARY_ADMIN'].includes(role));
  const [page, setPage] = useState(0);
  const [channel, setChannel] = useState('IN_APP');
  const [result, setResult] = useState({ items: [], totalPages: 0 });
  const [unread, setUnread] = useState(0);
  const [preferences, setPreferences] = useState([]);
  const [announcement, setAnnouncement] = useState({ title: '', message: '' });
  const [loading, setLoading] = useState(false);
  const { feedback, setFeedback, run } = useFeedback();

  const load = useCallback(async () => {
    setLoading(true);
    const [list, count, prefs] = await Promise.all([
      run(() => notificationApi.list({ channel, page, size: 20 })),
      run(() => notificationApi.unread()),
      run(() => notificationApi.preferences())
    ]);
    if (list) setResult(list);
    if (count != null) setUnread(count);
    if (prefs) setPreferences(prefs);
    setLoading(false);
  }, [channel, page]);
  useEffect(() => { load(); }, [load]);

  const markRead = async (item) => {
    await run(() => notificationApi.markRead(item.id), 'Notification marked as read.');
    await load();
  };
  const markAll = async () => {
    await run(() => notificationApi.markAllRead(), 'All notifications marked as read.');
    await load();
  };
  const savePreference = async (pref, key, value) => {
    const updated = await run(() => notificationApi.updatePreference(pref.type, {
      inAppEnabled: key === 'inAppEnabled' ? value : pref.inAppEnabled,
      emailEnabled: key === 'emailEnabled' ? value : pref.emailEnabled
    }), 'Notification preference updated.');
    if (updated) setPreferences((current) => current.map((item) => item.type === updated.type ? updated : item));
  };
  const publish = async (event) => {
    event.preventDefault();
    const done = await run(() => notificationApi.announce(libraryId, announcement), 'Announcement sent to library users.');
    if (done != null) setAnnouncement({ title: '', message: '' });
  };

  return (
    <>
      <PageHeader title="Notifications" description={`You have ${unread} unread in-app notification${unread === 1 ? '' : 's'}.`}
        actions={<button className="btn btn-outline-primary" onClick={markAll}>Mark all as read</button>} />
      <AlertMessage kind={feedback?.kind} onClose={() => setFeedback(null)}>{feedback?.message}</AlertMessage>
      <div className="panel mb-4">
        <div className="filter-row"><Field label="Notification channel"><select className="form-select" value={channel} onChange={(event) => { setChannel(event.target.value); setPage(0); }}><option value="IN_APP">In-app</option><option value="EMAIL">Email delivery history</option></select></Field></div>
        <DataTable loading={loading} rows={result.items || []} columns={[
          { key: 'title', label: 'Notification' }, { key: 'message', label: 'Message' }, { key: 'type', label: 'Type' },
          { key: 'deliveryStatus', label: 'Delivery', render: (row) => <StatusBadge value={row.deliveryStatus} /> },
          { key: 'createdAt', label: 'Date' }, { key: 'readAt', label: 'Read' },
          { key: 'actions', label: 'Actions', render: (row) => !row.readAt ? <button className="btn btn-sm btn-outline-primary" onClick={() => markRead(row)}>Mark read</button> : '—' }
        ]} emptyMessage="You have no notifications in this channel." />
        <Pagination page={page} totalPages={result.totalPages} onPageChange={setPage} />
      </div>
      <div className="panel mb-4">
        <h2>Notification preferences</h2>
        <DataTable rows={preferences} columns={[
          { key: 'type', label: 'Notification type', render: (row) => row.type.replaceAll('_', ' ') },
          { key: 'inAppEnabled', label: 'In-app', render: (row) => <input type="checkbox" className="form-check-input" checked={Boolean(row.inAppEnabled)} onChange={(event) => savePreference(row, 'inAppEnabled', event.target.checked)} aria-label={`In-app ${row.type}`} /> },
          { key: 'emailEnabled', label: 'Email', render: (row) => <input type="checkbox" className="form-check-input" checked={Boolean(row.emailEnabled)} onChange={(event) => savePreference(row, 'emailEnabled', event.target.checked)} aria-label={`Email ${row.type}`} /> }
        ]} />
        <p className="form-text mt-3">Email delivery also requires email notifications and SMTP to be configured by the administrator.</p>
      </div>
      {canAnnounce && <div className="panel">
        <h2>Send a library announcement</h2>
        {!libraryId ? <p>The active Supreme Library is unavailable. Ask an administrator to check the library setup.</p> : <form className="form-grid" onSubmit={publish}>
          <Field label="Title"><input className="form-control" required maxLength="200" value={announcement.title} onChange={(event) => setAnnouncement({ ...announcement, title: event.target.value })} /></Field>
          <Field label="Message"><textarea className="form-control" required maxLength="5000" rows="3" value={announcement.message} onChange={(event) => setAnnouncement({ ...announcement, message: event.target.value })} /></Field>
          <div className="form-actions"><button className="btn btn-primary">Publish announcement</button></div>
        </form>}
      </div>}
    </>
  );
}
