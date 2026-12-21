import { act, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router';
import { beforeEach, describe, expect, it } from 'vitest';

import ProtectedRoute from '@/components/ProtectedRoute';
import { AuthProvider, useAuth } from '@/contexts/AuthContext';
import { fakeApi } from '@/test/fakeApi';
import { saveToken, saveUser } from '@/utils/authStorage';

/** ログインした人だけの画面のテスト（認証機能定義書 2.3・2.4）。画面の中身は、文字だけの簡単なものにする */
function PrivatePage() {
  const { logout } = useAuth();
  return <button onClick={logout}>ログアウト</button>;
}

function openPrivatePage() {
  render(
    <MemoryRouter initialEntries={['/search']}>
      <AuthProvider>
        <Routes>
          <Route element={<ProtectedRoute />}>
            <Route path="/search" element={<PrivatePage />} />
          </Route>
          <Route path="/login" element={<p>ログイン画面</p>} />
        </Routes>
      </AuthProvider>
    </MemoryRouter>,
  );
}

beforeEach(() => {
  fakeApi(() => 'つながらない');
});

describe('ログインした人だけの画面', () => {
  it('ログインしていなければ、ログイン画面へ移る', () => {
    openPrivatePage();

    expect(screen.getByText('ログイン画面')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'ログアウト' })).not.toBeInTheDocument();
  });

  it('ログインしていれば、そのまま見られる', () => {
    saveToken('token');
    saveUser({ id: 1, username: 'taro', displayName: '太郎' });

    openPrivatePage();

    expect(screen.getByRole('button', { name: 'ログアウト' })).toBeInTheDocument();
    expect(screen.queryByText('ログイン画面')).not.toBeInTheDocument();
  });

  it('見ている間にログアウトすると、ログイン画面へ移る', () => {
    saveToken('token');
    saveUser({ id: 1, username: 'taro', displayName: '太郎' });
    openPrivatePage();

    act(() => screen.getByRole('button', { name: 'ログアウト' }).click());

    expect(screen.getByText('ログイン画面')).toBeInTheDocument();
  });
});
