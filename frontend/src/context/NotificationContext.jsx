import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import Toaster from '../components/notifications/Toaster';
import { inbox } from '../services/notificationService';
import { useAuth } from './AuthContext';

const NotificationContext = createContext(null);
export const useNotifications = () => useContext(NotificationContext);

export function NotificationProvider({ children }) {
  const { user } = useAuth();
  const [box, setBox] = useState({ unread: 0, items: [] });
  const [toasts, setToasts] = useState([]);

  const toast = useCallback((message, tone = 'success') => {
    const id = Math.random();
    setToasts((list) => [...list, { id, message, tone }]);
    setTimeout(() => setToasts((list) => list.filter((t) => t.id !== id)), 4500);
  }, []);

  const refresh = useCallback(() => {
    if (user) inbox({ size: 6 }).then(setBox).catch(() => {});
  }, [user]);

  useEffect(() => {
    setBox({ unread: 0, items: [] });
    refresh();
    const timer = setInterval(refresh, 15000);
    return () => clearInterval(timer);
  }, [refresh]);

  return (
    <NotificationContext.Provider value={{ ...box, refresh, toast }}>
      {children}
      <Toaster toasts={toasts} />
    </NotificationContext.Provider>
  );
}
