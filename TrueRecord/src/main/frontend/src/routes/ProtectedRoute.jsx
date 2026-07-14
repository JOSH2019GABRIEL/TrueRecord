import { Navigate, Outlet } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function ProtectedRoute({ requireAnyRole }) {
  const { session, hasAnyRole } = useAuth();

  if (!session) {
    return <Navigate to="/login" replace />;
  }
  if (requireAnyRole && !hasAnyRole(requireAnyRole)) {
    return <Navigate to="/" replace />;
  }
  return <Outlet />;
}
