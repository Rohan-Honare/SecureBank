import { Navigate, Outlet } from 'react-router-dom';
import { Skeleton } from '../components/common/ui';
import { homeFor, useAuth } from '../context/AuthContext';

/** UI convenience only; the API enforces every permission itself. */
export default function ProtectedRoute({ role }) {
  const { user, ready } = useAuth();
  if (!ready) return <div className="p-10"><Skeleton rows={4} /></div>;
  if (!user) return <Navigate to="/login" replace />;
  if (role && !user.roles.includes(role)) return <Navigate to={homeFor(user)} replace />;
  return <Outlet />;
}
