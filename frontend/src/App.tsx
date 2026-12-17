import { Navigate, Route, Routes } from 'react-router';

import Container from '@mui/material/Container';

import GuestRoute from '@/components/GuestRoute';
import Header from '@/components/Header';
import ProtectedRoute from '@/components/ProtectedRoute';
import LoginPage from '@/pages/LoginPage';
import PostDetailPage from '@/pages/PostDetailPage';
import RegisterPage from '@/pages/RegisterPage';
import TimelinePage from '@/pages/TimelinePage';

/** URL と画面の対応 */
export default function App() {
  return (
    <>
      <Header />
      <Container component="main" maxWidth="sm" sx={{ py: 3 }}>
        <Routes>
          {/* ログインしていない人だけの画面 */}
          <Route element={<GuestRoute />}>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
          </Route>

          {/* ログインした人だけの画面 */}
          <Route element={<ProtectedRoute />}>
            <Route path="/" element={<TimelinePage />} />
            <Route path="/posts/:id" element={<PostDetailPage />} />
          </Route>

          {/* 無い URL を開いたときは、タイムラインへ移る（ログインしていなければ、そこからログイン画面へ移る） */}
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </Container>
    </>
  );
}
