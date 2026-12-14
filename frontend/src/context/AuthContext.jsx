import { createContext, useContext, useEffect, useState } from 'react';
import * as auth from '../services/authService';

const AuthContext = createContext(null);
export const useAuth = () => useContext(AuthContext);
export const homeFor = (user) => (user?.roles.includes('ADMIN') ? '/admin' : user?.roles.includes('FRAUD_ANALYST') ? '/analyst' : '/customer');

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    // The API client refreshes an expired access cookie by itself before this fails.
    auth.getProfile().then(setUser).catch(() => setUser(null)).finally(() => setReady(true));
    const expired = () => setUser(null);
    window.addEventListener('auth:expired', expired);
    return () => window.removeEventListener('auth:expired', expired);
  }, []);

  const value = {
    user,
    ready,
    setUser,
    login: async (body) => { const u = await auth.login(body); setUser(u); return u; },
    register: async (body) => { const u = await auth.register(body); setUser(u); return u; },
    logout: async () => { await auth.logout().catch(() => {}); setUser(null); },
  };
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
