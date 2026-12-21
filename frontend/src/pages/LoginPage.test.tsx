import { act, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import LoginPage from '@/pages/LoginPage';
import { fakeApi } from '@/test/fakeApi';
import type { Reply } from '@/test/fakeApi';
import { renderPage } from '@/test/renderPage';
import { getToken } from '@/utils/authStorage';

/** ログイン画面のテスト（認証機能定義書 2.2・5章）。ログインしたあとの画面の移動は、GuestRoute.test.tsx で確かめる */
const LOGIN = 'POST /api/auth/login';
const LOGIN_OK: Reply = {
  status: 200,
  data: { accessToken: 'token', userId: 1, username: 'taro', displayName: '太郎' },
};
const LOGIN_FAILED = 'メールアドレスまたはパスワードが正しくありません';

function open(reply: () => Reply | Promise<Reply> = () => LOGIN_OK) {
  const sent = fakeApi((request) => (request.name === LOGIN ? reply() : 'つながらない'));
  renderPage(<LoginPage />);
  return sent;
}

async function submit(email: string, password: string) {
  if (email) await userEvent.type(screen.getByLabelText('メールアドレス'), email);
  if (password) await userEvent.type(screen.getByLabelText('パスワード'), password);
  await userEvent.click(screen.getByRole('button', { name: 'ログイン' }));
}

describe('LoginPage', () => {
  it('入力してログインすると、メールアドレスとパスワードを送り、ログインした状態になる', async () => {
    const sent = open();

    await submit('taro@example.com', 'password1');

    expect(sent[0]).toMatchObject({ name: LOGIN, body: { email: 'taro@example.com', password: 'password1' } });
    expect(getToken()).toBe('token');
  });

  it.each([
    ['メールアドレス', '', 'password1', 'メールアドレスを入力してください'],
    ['パスワード', 'taro@example.com', '', 'パスワードを入力してください'],
  ])('%sが未入力なら、エラーを出して送らない', async (_name, email, password, message) => {
    const sent = open();

    await submit(email, password);

    expect(screen.getByRole('alert')).toHaveTextContent(message);
    expect(sent).toEqual([]);
  });

  it.each<[string, Reply, string]>([
    ['メールアドレスかパスワードが違う', { status: 401, data: { status: 401, message: LOGIN_FAILED } }, LOGIN_FAILED],
    ['サーバーにつながらない', 'つながらない', 'サーバーに接続できませんでした。時間をおいてもう一度お試しください'],
  ])('%sときは、エラーを出し、もう一度押せる', async (_name, reply, message) => {
    open(() => reply);

    await submit('taro@example.com', 'wrong');

    expect(screen.getByRole('alert')).toHaveTextContent(message);
    expect(screen.getByRole('button', { name: 'ログイン' })).toBeEnabled();
    expect(getToken()).toBeNull();
  });

  it('送っている間は、ボタンを押せない', async () => {
    let answer!: (reply: Reply) => void;
    open(() => new Promise((resolve) => (answer = resolve)));

    await submit('taro@example.com', 'password1');

    expect(screen.getByRole('button', { name: 'ログイン' })).toBeDisabled();
    await act(async () => answer(LOGIN_OK));
  });

  it('ユーザー登録画面へのリンクを出す', () => {
    open();

    expect(screen.getByRole('link', { name: '新規登録はこちら →' })).toHaveAttribute('href', '/register');
  });
});
