import { AxiosError } from 'axios';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { api, getErrorMessage, setUnauthorizedHandler } from '@/api/axios';
import { fakeApi } from '@/test/fakeApi';
import type { Reply, SentRequest } from '@/test/fakeApi';
import { clearAuth, getToken, saveToken } from '@/utils/authStorage';

/**
 * API の呼び出しで共通の処理のテスト（要件定義書 3.5、認証機能定義書 2.4）。
 * 通信だけを偽物にし、axios.ts は本物を動かす。
 */
const UNAUTHORIZED: Reply = { status: 401, data: { status: 401, message: 'ログインしてください' } };
const REFRESH = 'POST /api/auth/refresh';

/** ログインが切れたときに呼ばれる処理。本物（AuthContext）と同じように、保存した状態を消す */
const onUnauthorized = vi.fn(clearAuth);

beforeEach(() => {
  onUnauthorized.mockClear();
  setUnauthorizedHandler(onUnauthorized);
});

afterEach(() => {
  setUnauthorizedHandler(null);
});

/** 「新しいトークン」なら 200、それ以外は 401 を返す API。更新の応答だけ、テストごとに決める */
function apiWithExpiredToken(refresh: () => Reply | Promise<Reply>) {
  return (request: SentRequest): Reply | Promise<Reply> => {
    if (request.name === REFRESH) return refresh();
    return request.token === 'new' ? { status: 200, data: '成功' } : UNAUTHORIZED;
  };
}

function names(sent: SentRequest[]) {
  return sent.map((request) => request.name);
}

describe('アクセストークンを付ける', () => {
  it('ログインしていれば、Authorization ヘッダーに付けて送る', async () => {
    saveToken('token');
    const sent = fakeApi(() => ({ status: 200 }));

    await api.get('/posts/1');

    expect(sent).toEqual([{ name: 'GET /api/posts/1', token: 'token', body: undefined }]);
  });

  it('ログインしていなければ、付けずに送る', async () => {
    const sent = fakeApi(() => ({ status: 200 }));

    await api.get('/posts/1');

    expect(sent[0].token).toBeNull();
  });
});

describe('アクセストークンの期限が切れたとき（401）', () => {
  it('トークンを更新して保存し、元の API を新しいトークンで呼び直す', async () => {
    saveToken('old');
    const sent = fakeApi(apiWithExpiredToken(() => ({ status: 200, data: { accessToken: 'new' } })));

    const response = await api.get('/auth/me');

    expect(response.data).toBe('成功');
    expect(names(sent)).toEqual(['GET /api/auth/me', REFRESH, 'GET /api/auth/me']);
    expect(sent[2].token).toBe('new');
    expect(getToken()).toBe('new');
    expect(onUnauthorized).not.toHaveBeenCalled();
  });

  it('呼び直すときも、送る中身は同じ', async () => {
    saveToken('old');
    const sent = fakeApi(apiWithExpiredToken(() => ({ status: 200, data: { accessToken: 'new' } })));

    await api.post('/posts/1/comments', { content: 'こんにちは' });

    expect(sent[2]).toEqual({
      name: 'POST /api/posts/1/comments',
      token: 'new',
      body: { content: 'こんにちは' },
    });
  });

  it('同時に呼んだ2つがどちらも 401 でも、更新は1回だけで、両方とも成功する', async () => {
    // リフレッシュトークンは1回使うと無効になるので、2回更新するとログアウトしてしまう
    saveToken('old');
    const sent = fakeApi(apiWithExpiredToken(() => ({ status: 200, data: { accessToken: 'new' } })));

    const responses = await Promise.all([api.get('/posts/1'), api.get('/posts/2')]);

    expect(responses.map((response) => response.data)).toEqual(['成功', '成功']);
    expect(names(sent).filter((name) => name === REFRESH)).toHaveLength(1);
  });

  it('応答を待つ間に別のタブがトークンを更新していたら、更新せずに、新しいトークンで呼び直す', async () => {
    saveToken('old');
    const sent = fakeApi((request) => {
      if (request.token === 'new') return { status: 200, data: '成功' };
      saveToken('new');
      return UNAUTHORIZED;
    });

    const response = await api.get('/posts/1');

    expect(response.data).toBe('成功');
    expect(names(sent)).toEqual(['GET /api/posts/1', 'GET /api/posts/1']);
  });

  it('呼び直しても 401 なら、呼び直しは1回だけでやめて、ログアウトする', async () => {
    saveToken('old');
    const sent = fakeApi((request) =>
      request.name === REFRESH ? { status: 200, data: { accessToken: 'new' } } : UNAUTHORIZED,
    );

    await expect(api.get('/posts/1')).rejects.toMatchObject({ response: { status: 401 } });

    expect(names(sent)).toEqual(['GET /api/posts/1', REFRESH, 'GET /api/posts/1']);
    expect(onUnauthorized).toHaveBeenCalledTimes(1);
  });
});

describe('トークンを更新できなかったとき', () => {
  it('リフレッシュトークンも使えなければ（401）、ログアウトする', async () => {
    saveToken('old');
    const sent = fakeApi(apiWithExpiredToken(() => UNAUTHORIZED));

    await expect(api.get('/posts/1')).rejects.toMatchObject({ response: { status: 401 } });

    expect(names(sent)).toEqual(['GET /api/posts/1', REFRESH]);
    expect(onUnauthorized).toHaveBeenCalledTimes(1);
  });

  it.each<[string, Reply]>([
    ['通信に失敗した', 'つながらない'],
    ['サーバーでエラーが起きた（500）', { status: 500 }],
  ])('%sだけなら、エラーにするが、ログインしたままにする', async (_name, reply) => {
    saveToken('old');
    fakeApi(apiWithExpiredToken(() => reply));

    await expect(api.get('/posts/1')).rejects.toBeInstanceOf(AxiosError);

    expect(onUnauthorized).not.toHaveBeenCalled();
    expect(getToken()).toBe('old');
  });

  it('更新している間にログアウトしたら、新しいトークンを保存せず、呼び直しもしない', async () => {
    saveToken('old');
    const sent = fakeApi(
      apiWithExpiredToken(() => {
        clearAuth();
        return { status: 200, data: { accessToken: 'new' } };
      }),
    );

    await expect(api.get('/posts/1')).rejects.toMatchObject({ response: { status: 401 } });

    expect(getToken()).toBeNull();
    expect(names(sent)).toEqual(['GET /api/posts/1', REFRESH]);
  });
});

describe('トークンを更新しないエラー', () => {
  it('トークンを付けていない 401（ログインの失敗）は、更新せずに、そのままエラーにする', async () => {
    const sent = fakeApi(() => UNAUTHORIZED);

    await expect(api.post('/auth/login', {})).rejects.toMatchObject({ response: { status: 401 } });

    expect(names(sent)).toEqual(['POST /api/auth/login']);
    expect(onUnauthorized).not.toHaveBeenCalled();
  });

  it.each([400, 403, 404, 409, 500])('%i は、更新せずに、そのままエラーにする', async (status) => {
    saveToken('token');
    const sent = fakeApi(() => ({ status }));

    await expect(api.get('/posts/1')).rejects.toMatchObject({ response: { status } });

    expect(sent).toHaveLength(1);
    expect(onUnauthorized).not.toHaveBeenCalled();
    expect(getToken()).toBe('token');
  });
});

describe('getErrorMessage（画面に表示するエラーの文）', () => {
  /** 本物と同じ形のエラーを作るため、偽の API を1回呼ぶ */
  async function errorOf(reply: Reply): Promise<unknown> {
    fakeApi(() => reply);
    return api.get('/posts/1').catch((error: unknown) => error);
  }

  it('API が返した message を、そのまま使う', async () => {
    const error = await errorOf({ status: 404, data: { status: 404, message: '投稿が見つかりません' } });

    expect(getErrorMessage(error, 'ほかの文')).toBe('投稿が見つかりません');
  });

  it('サーバーにつながらないときは、機能定義書の文にする', async () => {
    const error = await errorOf('つながらない');

    expect(getErrorMessage(error)).toBe('サーバーに接続できませんでした。時間をおいてもう一度お試しください');
  });

  it('message が無いときは、画面ごとに決めた文にする', async () => {
    expect(getErrorMessage(await errorOf({ status: 502, data: '<html>' }), '読み込めません')).toBe('読み込めません');
    expect(getErrorMessage(new Error('プログラムの間違い'), '読み込めません')).toBe('読み込めません');
  });
});
