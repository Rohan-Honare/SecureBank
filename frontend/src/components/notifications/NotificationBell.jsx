import { Bell } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { useNotifications } from '../../context/NotificationContext';
import { markAllRead, markRead } from '../../services/notificationService';
import { dateTime } from '../../utils/format';

export default function NotificationBell() {
  const { unread, items, refresh } = useNotifications();
  const [open, setOpen] = useState(false);
  const { pathname } = useLocation();
  useEffect(() => setOpen(false), [pathname]);

  return (
    <div className="relative" onKeyDown={(e) => e.key === 'Escape' && setOpen(false)}>
      <button className="btn btn-secondary relative !px-2" aria-label={`Notifications, ${unread} unread`} aria-expanded={open} onClick={() => setOpen(!open)}>
        <Bell size={18} />
        {unread > 0 && <span className="absolute -right-1 -top-1 rounded-full bg-rose-600 px-1.5 text-[10px] text-white">{unread}</span>}
      </button>
      {open && (
        <div className="card absolute right-0 z-40 mt-2 w-80 max-w-[85vw] !p-3 shadow-xl">
          <div className="mb-2 flex items-center justify-between">
            <strong className="text-sm">Notifications</strong>
            <button className="text-xs text-navy-500 dark:text-sky-300" onClick={() => markAllRead().then(refresh)}>Mark all read</button>
          </div>
          {items.length === 0 && <p className="py-4 text-center text-sm text-slate-500">Nothing yet</p>}
          <ul className="max-h-80 space-y-1 overflow-y-auto">
            {items.map((n) => (
              <li key={n.id}>
                <button className={`w-full rounded-lg p-2 text-left text-sm hover:bg-slate-100 dark:hover:bg-white/10 ${n.read ? 'opacity-60' : ''}`}
                  onClick={() => !n.read && markRead(n.id).then(refresh)}>
                  <span className="block font-semibold">{n.title}</span>
                  <span className="block text-xs">{n.message}</span>
                  <span className="text-[11px] text-slate-500">{dateTime(n.at)}</span>
                </button>
              </li>
            ))}
          </ul>
          <Link to="/notifications" className="mt-2 block text-center text-sm font-semibold text-navy-500 dark:text-sky-300">View history</Link>
        </div>
      )}
    </div>
  );
}
