import { Navigate, Route, Routes } from 'react-router';

import Container from '@mui/material/Container';

import GuestRoute from '@/components/GuestRoute';
import Header from '@/components/Header';
import ProtectedRoute from '@/components/ProtectedRoute';
import FollowListPage from '@/pages/FollowListPage';
import LoginPage from '@/pages/LoginPage';
import PostDetailPage from '@/pages/PostDetailPage';
import ProfileEditPage from '@/pages/ProfileEditPage';
import ProfilePage from '@/pages/ProfilePage';
import RegisterPage from '@/pages/RegisterPage';
import TimelinePage from '@/pages/TimelinePage';
import UserSearchPage from '@/pages/UserSearchPage';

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
            <Route path="/users/:username" element={<ProfilePage />} />
            <Route path="/users/:username/following" element={<FollowListPage tab="following" />} />
            <Route path="/users/:username/followers" element={<FollowListPage tab="followers" />} />
            <Route path="/profile/edit" element={<ProfileEditPage />} />
            <Route path="/search" element={<UserSearchPage />} />
          </Route>

          {/* 無い URL を開いたときは、タイムラインへ移る（ログインしていなければ、そこからログイン画面へ移る） */}
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </Container>
    </>
  );
}
