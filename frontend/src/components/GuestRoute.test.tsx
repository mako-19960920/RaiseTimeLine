import { act, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router';
import { beforeEach, describe, expect, it } from 'vitest';

import GuestRoute from '@/components/GuestRoute';
import { AuthProvider, useAuth } from '@/contexts/AuthContext';
import { fakeApi } from '@/test/fakeApi';
import { saveToken, saveUser } from '@/utils/authStorage';

/** ログイン画面とユーザー登録画面を囲む部品のテスト（認証機能定義書 2.2）。画面の中身は、簡単なものにする */
function GuestPage() {
  const { login } = useAuth();
  return <button onClick={() => void login({ email: 'taro@example.com', password: 'password1' })}>ログイン</button>;
}

function openGuestPage() {
  render(
    <MemoryRouter initialEntries={['/login']}>
      <AuthProvider>
        <Routes>
          <Route element={<GuestRoute />}>
            <Route path="/login" element={<GuestPage />} />
          </Route>
          <Route path="/" element={<p>タイムライン画面</p>} />
        </Routes>
      </AuthProvider>
    </MemoryRouter>,
  );
}

beforeEach(() => {
  fakeApi((request) =>
    request.name === 'POST /api/auth/login'
      ? { status: 200, data: { accessToken: 'token', userId: 1, username: 'taro', displayName: '太郎' } }
      : 'つながらない',
  );
});

describe('ログインしていない人だけの画面', () => {
  it('ログインしていなければ、そのまま見られる', () => {
    openGuestPage();

    expect(screen.getByRole('button', { name: 'ログイン' })).toBeInTheDocument();
  });

  it('ログインしていれば、タイムラインへ移る', () => {
    saveToken('token');
    saveUser({ id: 1, username: 'taro', displayName: '太郎' });

    openGuestPage();

    expect(screen.getByText('タイムライン画面')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'ログイン' })).not.toBeInTheDocument();
  });

  it('ログインに成功すると、タイムラインへ移る', async () => {
    openGuestPage();

    act(() => screen.getByRole('button', { name: 'ログイン' }).click());

    expect(await screen.findByText('タイムライン画面')).toBeInTheDocument();
  });
});
