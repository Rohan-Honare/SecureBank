import { lazy, Suspense } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import { Skeleton } from '../components/common/ui';
import AppShell from '../components/layout/AppShell';
import { homeFor, useAuth } from '../context/AuthContext';
import ProtectedRoute from './ProtectedRoute';

const page = (loader) => {
  const Component = lazy(loader);
  return <Suspense fallback={<Skeleton rows={5} />}><Component /></Suspense>;
};
// Created once: calling lazy() during render would remount the page each time.
const login = page(() => import('../pages/auth/Login'));
const register = page(() => import('../pages/auth/Register'));
const notifications = page(() => import('../pages/shared/Notifications'));
const profile = page(() => import('../pages/shared/Profile'));

const routes = {
  CUSTOMER: [
    ['/customer', page(() => import('../pages/customer/Dashboard'))],
    ['/customer/accounts', page(() => import('../pages/customer/Accounts'))],
    ['/customer/transfer', page(() => import('../pages/customer/Transfer'))],
    ['/customer/beneficiaries', page(() => import('../pages/customer/Beneficiaries'))],
    ['/customer/transactions', page(() => import('../pages/customer/Transactions'))],
  ],
  ADMIN: [
    ['/admin', page(() => import('../pages/admin/Dashboard'))],
    ['/admin/users', page(() => import('../pages/admin/Users'))],
    ['/admin/accounts', page(() => import('../pages/admin/Accounts'))],
    ['/admin/transactions', page(() => import('../pages/admin/Transactions'))],
    ['/admin/rules', page(() => import('../pages/admin/FraudRules'))],
    ['/admin/reports', page(() => import('../pages/admin/Reports'))],
    ['/admin/audit', page(() => import('../pages/admin/AuditLogs'))],
    ['/admin/announcements', page(() => import('../pages/admin/Announcements'))],
  ],
  FRAUD_ANALYST: [
    ['/analyst', page(() => import('../pages/analyst/Dashboard'))],
    ['/analyst/alerts', page(() => import('../pages/analyst/Alerts'))],
    ['/analyst/alerts/:id', page(() => import('../pages/analyst/Investigation'))],
  ],
};

export default function AppRoutes() {
  const { user } = useAuth();
  return (
    <Routes>
      <Route path="/login" element={user ? <Navigate to={homeFor(user)} replace /> : login} />
      <Route path="/register" element={user ? <Navigate to={homeFor(user)} replace /> : register} />
      {Object.entries(routes).map(([role, list]) => (
        <Route key={role} element={<ProtectedRoute role={role} />}>
          <Route element={<AppShell />}>
            {list.map(([path, element]) => <Route key={path} path={path} element={element} />)}
          </Route>
        </Route>
      ))}
      <Route element={<ProtectedRoute />}>
        <Route element={<AppShell />}>
          <Route path="/notifications" element={notifications} />
          <Route path="/profile" element={profile} />
        </Route>
      </Route>
      <Route path="*" element={<Navigate to={user ? homeFor(user) : '/login'} replace />} />
    </Routes>
  );
}
