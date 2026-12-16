import { Navigate, Outlet } from 'react-router';

import { useAuth } from '@/contexts/AuthContext';

/** ログインした人だけが見られる画面を囲む。ログインしていなければ、ログイン画面へ移す */
export default function ProtectedRoute() {
  const { user } = useAuth();
  return user ? <Outlet /> : <Navigate to="/login" replace />;
}
