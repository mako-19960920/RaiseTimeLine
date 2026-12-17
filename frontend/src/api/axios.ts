import axios from 'axios';
import type { InternalAxiosRequestConfig } from 'axios';

import { getToken, saveToken } from '@/utils/authStorage';
import { withSessionLock } from '@/utils/sessionLock';

/** API を呼ぶための axios。パスの先頭の /api は、ここでまとめて付ける */
export const api = axios.create({ baseURL: '/api' });

/** ログインが切れた（トークンを更新できなかった）ときに呼ぶ処理。AuthContext が登録する */
let onUnauthorized: (() => void) | null = null;

export function setUnauthorizedHandler(handler: (() => void) | null) {
  onUnauthorized = handler;
}

// 送る前：ログインしていれば、アクセストークンを Authorization ヘッダーに付ける
api.interceptors.request.use((config) => {
  const token = getToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

/**
 * リフレッシュトークン（Cookie）を使って、アクセストークンを新しくする。
 * Cookie はブラウザが自動で付け、新しい Cookie も自動で保存する（画面のプログラムからは見えない）。
 * 下の 401 の処理が重ねて動かないよう、api ではなく axios を直接使う。
 */
function refreshAccessToken(expiredToken: string): Promise<void> {
  return withSessionLock(async () => {
    // 順番を待っている間に、ほかの呼び出しや別のタブが新しくしていれば（またはログアウトしていれば）、何もしない
    if (getToken() !== expiredToken) return;
    const response = await axios.post<{ accessToken: string }>('/api/auth/refresh');
    // 更新している間にログアウトしたときは、保存しない
    if (getToken() === expiredToken) {
      saveToken(response.data.accessToken);
    }
  });
}

type RetryableConfig = InternalAxiosRequestConfig & { retried?: boolean };

// 受け取ったあと：アクセストークンを付けて呼んだのに 401 が返ったら、トークンを新しくして、元の呼び出しを1回だけやり直す。
// ログインの失敗も 401 だが、そのときはトークンを付けていないので、ここでは何もしない（画面がエラーを表示する）
api.interceptors.response.use(undefined, async (error: unknown) => {
  if (!axios.isAxiosError(error) || error.response?.status !== 401 || !error.config) throw error;
  const config: RetryableConfig = error.config;
  const sentToken = String(config.headers.Authorization ?? '').replace('Bearer ', '');
  if (!sentToken) throw error;

  if (config.retried) {
    // 新しくしたばかりのトークンでも 401 なら、もうログインし直すしかない
    if (getToken() === sentToken) onUnauthorized?.();
    throw error;
  }

  try {
    await refreshAccessToken(sentToken);
  } catch (refreshError) {
    // リフレッシュトークンも使えない（401）ときだけログアウトする。通信の失敗なら、ログインしたままにする
    if (axios.isAxiosError(refreshError) && refreshError.response?.status === 401 && getToken() === sentToken) {
      onUnauthorized?.();
    }
    throw refreshError;
  }
  // 待っている間にログアウトしていたら、やり直さない
  if (!getToken()) throw error;
  config.retried = true;
  return api.request(config);
});

/**
 * 画面に表示するエラーの文を返す。
 * API のエラーは { status, message } の形なので（要件定義書 3.5）、message をそのまま使う。
 * API につながらないときなど、message が無いときは、fallback の文にする。
 */
export function getErrorMessage(
  error: unknown,
  fallback = 'サーバーに接続できませんでした。時間をおいてもう一度お試しください',
): string {
  if (axios.isAxiosError<{ message?: string }>(error) && error.response?.data?.message) {
    return error.response.data.message;
  }
  return fallback;
}
