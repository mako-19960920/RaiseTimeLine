import { Navigate, Outlet } from 'react-router';

import { useAuth } from '@/contexts/AuthContext';

/** ログイン画面とユーザー登録画面を囲む。ログインしていれば（ログインに成功したときも）、タイムラインへ移す */
export default function GuestRoute() {
  const { user } = useAuth();
  return user ? <Navigate to="/" replace /> : <Outlet />;
}
