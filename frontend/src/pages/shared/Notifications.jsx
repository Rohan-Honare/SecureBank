import { useState } from 'react';
import { Async, Button, Card, EmptyState, PageHeader } from '../../components/common/ui';
import { useNotifications } from '../../context/NotificationContext';
import useFetch from '../../hooks/useFetch';
import { inbox, markAllRead, markRead } from '../../services/notificationService';
import { dateTime } from '../../utils/format';

export default function Notifications() {
  const [page, setPage] = useState(0);
  const query = useFetch(() => inbox({ page, size: 10 }), [page], 15000);
  const { refresh } = useNotifications();
  const update = () => { query.reload(true); refresh(); };

  return (
    <>
      <PageHeader title="Notifications" subtitle={query.data ? `${query.data.unread} unread` : ''}>
        <Button variant="secondary" onClick={() => markAllRead().then(update)}>Mark all as read</Button>
      </PageHeader>
      <Card>
        <Async query={query}>{(box) => (box.items.length === 0 ? <EmptyState /> : (
          <>
            <ul className="divide-y divide-slate-200 dark:divide-white/10">
              {box.items.map((n) => (
                <li key={n.id} className="flex items-start justify-between gap-3 py-3">
                  <div className={n.read ? 'opacity-60' : ''}><strong>{n.title}</strong><p className="text-sm">{n.message}</p><span className="text-xs text-slate-500">{dateTime(n.at)}</span></div>
                  {!n.read && <Button variant="secondary" onClick={() => markRead(n.id).then(update)}>Mark read</Button>}
                </li>
              ))}
            </ul>
            <div className="mt-3 flex justify-end gap-2">
              <Button variant="secondary" disabled={page === 0} onClick={() => setPage(page - 1)}>Newer</Button>
              <Button variant="secondary" disabled={page + 1 >= box.totalPages} onClick={() => setPage(page + 1)}>Older</Button>
            </div>
          </>
        ))}</Async>
      </Card>
    </>
  );
}
