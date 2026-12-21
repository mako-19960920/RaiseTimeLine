import { act, renderHook, waitFor } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { AuthProvider, useAuth } from '@/contexts/AuthContext';
import { fakeApi } from '@/test/fakeApi';
import type { Reply } from '@/test/fakeApi';
import { getToken, loadUser, saveToken, saveUser } from '@/utils/authStorage';

/**
 * ログインの状態のテスト（認証機能定義書 2.2〜2.4）。
 * 通信だけを偽物にし、AuthContext・axios・localStorage への保存は、つないだまま動かす。
 */
const TARO = { id: 1, username: 'taro', displayName: '太郎' };
const ME: Reply = { status: 200, data: { ...TARO, email: 'taro@example.com', bio: null, iconImageUrl: null } };
const LOGIN_OK: Reply = {
  status: 200,
  data: { accessToken: 'token', userId: 1, username: 'taro', displayName: '太郎' },
};
const UNAUTHORIZED: Reply = { status: 401, data: { status: 401, message: 'ログインしてください' } };

/** 画面を開く（再読み込みするのと同じ）。ログインの状態は localStorage から読む */
function openApp() {
  return renderHook(() => useAuth(), { wrapper: AuthProvider });
}

/** 前にログインして、ブラウザに保存してある状態にする */
function saveLogin(token = 'token') {
  saveToken(token);
  saveUser(TARO);
}

describe('ログイン', () => {
  it('成功すると、ログインした状態になり、アクセストークンとユーザーを保存する', async () => {
    const sent = fakeApi((request) => (request.name === 'POST /api/auth/login' ? LOGIN_OK : ME));
    const { result } = openApp();
    expect(result.current.user).toBeNull();

    await act(() => result.current.login({ email: 'taro@example.com', password: 'password1' }));

    expect(sent[0]).toEqual({
      name: 'POST /api/auth/login',
      token: null,
      body: { email: 'taro@example.com', password: 'password1' },
    });
    expect(result.current.user).toEqual(TARO);
    expect(getToken()).toBe('token');
    expect(loadUser()).toEqual(TARO);
  });

  it('失敗すると、エラーになり、ログインしていないまま', async () => {
    fakeApi(() => UNAUTHORIZED);
    const { result } = openApp();

    await act(async () => {
      await expect(result.current.login({ email: 'taro@example.com', password: 'wrong' })).rejects.toMatchObject({
        response: { status: 401 },
      });
    });

    expect(result.current.user).toBeNull();
    expect(getToken()).toBeNull();
  });
});

describe('画面を再読み込みしたとき', () => {
  it('ログインしていなければ、ログインしていないままで、API も呼ばない', () => {
    const sent = fakeApi(() => ME);

    const { result } = openApp();

    expect(result.current.user).toBeNull();
    expect(sent).toEqual([]);
  });

  it('ログインしていれば、すぐにログインした状態になる', async () => {
    saveLogin();
    const sent = fakeApi(() => ME);

    const { result } = openApp();

    expect(result.current.user).toEqual(TARO);
    await waitFor(() => expect(sent).toEqual([{ name: 'GET /api/auth/me', token: 'token', body: undefined }]));
  });

  it('ほかのブラウザで名前を変えていたら、新しい名前になる', async () => {
    saveLogin();
    fakeApi(() => ({ status: 200, data: { ...TARO, displayName: '新しい太郎' } }));

    const { result } = openApp();

    await waitFor(() => expect(result.current.user?.displayName).toBe('新しい太郎'));
    expect(loadUser()?.displayName).toBe('新しい太郎');
  });

  it('アクセストークンの期限が切れていても、自動で更新して、ログインしたままになる', async () => {
    saveLogin('old');
    fakeApi((request) => {
      if (request.name === 'POST /api/auth/refresh') return { status: 200, data: { accessToken: 'new' } };
      return request.token === 'new' ? ME : UNAUTHORIZED;
    });

    const { result } = openApp();

    await waitFor(() => expect(getToken()).toBe('new'));
    expect(result.current.user).toEqual(TARO);
  });

  it('リフレッシュトークンも使えなければ、ログアウトする', async () => {
    saveLogin('old');
    fakeApi(() => UNAUTHORIZED);

    const { result } = openApp();

    await waitFor(() => expect(result.current.user).toBeNull());
    expect(getToken()).toBeNull();
    expect(loadUser()).toBeNull();
  });

  it('サーバーにつながらないだけなら、ログインしたままにする', async () => {
    saveLogin();
    const sent = fakeApi(() => 'つながらない');

    const { result } = openApp();
    await waitFor(() => expect(sent).toHaveLength(1));
    await act(async () => {});

    expect(result.current.user).toEqual(TARO);
    expect(getToken()).toBe('token');
  });
});

describe('ログアウト', () => {
  it.each<[string, Reply]>([
    ['API が成功したとき', { status: 204 }],
    ['API につながらないとき', 'つながらない'],
  ])('%s：保存した状態を消し、サーバーにもログアウトを送る', async (_name, reply) => {
    saveLogin();
    const sent = fakeApi((request) => (request.name === 'POST /api/auth/logout' ? reply : ME));
    const { result } = openApp();

    act(() => result.current.logout());

    expect(result.current.user).toBeNull();
    expect(getToken()).toBeNull();
    expect(loadUser()).toBeNull();
    await waitFor(() => expect(sent.map((request) => request.name)).toContain('POST /api/auth/logout'));
    await act(async () => {});
    expect(result.current.user).toBeNull();
  });
});

describe('プロフィールを変えたあと（updateUser）', () => {
  it('ユーザー名と表示名が新しくなり、再読み込みしても残る', async () => {
    saveLogin();
    fakeApi(() => 'つながらない');
    const { result, unmount } = openApp();

    act(() => result.current.updateUser({ id: 1, username: 'taro2', displayName: '太郎2' }));

    expect(result.current.user).toEqual({ id: 1, username: 'taro2', displayName: '太郎2' });
    unmount();
    expect(openApp().result.current.user).toEqual({ id: 1, username: 'taro2', displayName: '太郎2' });
  });

  it('待っている間に別の人でログインし直していたら、変えない', () => {
    saveLogin();
    fakeApi(() => 'つながらない');
    const { result } = openApp();

    act(() => result.current.updateUser({ id: 2, username: 'hanako', displayName: '花子' }));

    expect(result.current.user).toEqual(TARO);
    expect(loadUser()).toEqual(TARO);
  });
});
