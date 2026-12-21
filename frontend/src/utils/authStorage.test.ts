import { describe, expect, it } from 'vitest';

import { clearAuth, getToken, loadUser, saveToken, saveUser } from '@/utils/authStorage';

/**
 * ログインの状態を localStorage に保存する・読む処理のテスト（要件定義書 3.4）。
 * 保存した中身は、テストが終わるたびに src/test/setup.ts が消す。
 */
const TARO = { id: 1, username: 'taro', displayName: '太郎' };

describe('保存と読み込み', () => {
  it('何も保存していなければ、ログインしていない', () => {
    expect(getToken()).toBeNull();
    expect(loadUser()).toBeNull();
  });

  it('アクセストークンとユーザーを保存すると、そのまま読める', () => {
    saveToken('token');
    saveUser(TARO);

    expect(getToken()).toBe('token');
    expect(loadUser()).toEqual(TARO);
  });

  it('もう一度保存すると、新しい値になる', () => {
    saveToken('old');
    saveToken('new');

    expect(getToken()).toBe('new');
  });
});

describe('片方が無い、または壊れているとき', () => {
  it('アクセストークンが無ければ、ログインしていないとみなす', () => {
    saveUser(TARO);

    expect(loadUser()).toBeNull();
  });

  it('ユーザーの情報が無ければ、ログインしていないとみなす', () => {
    saveToken('token');

    expect(loadUser()).toBeNull();
  });

  it('ユーザーの情報が壊れていても、エラーにならず、ログインしていないとみなす', () => {
    saveToken('token');
    localStorage.setItem('raisetimeline.user', '{壊れた');

    expect(loadUser()).toBeNull();
  });
});

describe('ログアウト', () => {
  it('アクセストークンとユーザーだけを消し、ほかの保存した値は残す', () => {
    saveToken('token');
    saveUser(TARO);
    localStorage.setItem('other', 'ほかの値');

    clearAuth();

    expect(getToken()).toBeNull();
    expect(loadUser()).toBeNull();
    expect(localStorage.getItem('raisetimeline.user')).toBeNull();
    expect(localStorage.getItem('other')).toBe('ほかの値');
  });
});
