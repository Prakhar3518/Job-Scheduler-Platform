import { Navigate, Outlet } from 'react-router-dom';
import { tokenStorage } from '@/api/client';

export function RequireAuth() {
  if (!tokenStorage.getAccess()) {
    return <Navigate to="/login" replace />;
  }
  return <Outlet />;
}
