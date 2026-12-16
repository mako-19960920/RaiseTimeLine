import axios from 'axios';

import { getToken } from '@/utils/authStorage';

/** API を呼ぶための axios。パスの先頭の /api は、ここでまとめて付ける */
export const api = axios.create({ baseURL: '/api' });

/** 401（未ログイン・JWT の有効期限切れ）のときに呼ぶ処理。AuthContext が登録する */
let onUnauthorized: (() => void) | null = null;

export function setUnauthorizedHandler(handler: (() => void) | null) {
  onUnauthorized = handler;
}

// 送る前：ログインしていれば、JWT を Authorization ヘッダーに付ける
api.interceptors.request.use((config) => {
  const token = getToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

// 受け取ったあと：JWT を付けて呼んだのに 401 が返ったら、JWT が使えなくなっているのでログアウトする。
// ログインの失敗も 401 だが、そのときは JWT を付けていないので、ここでは何もしない（画面がエラーを表示する）
api.interceptors.response.use(undefined, (error: unknown) => {
  if (axios.isAxiosError(error) && error.response?.status === 401) {
    const token = getToken();
    if (token && error.config?.headers.Authorization === `Bearer ${token}`) {
      onUnauthorized?.();
    }
  }
  return Promise.reject(error);
});

/**
 * 画面に表示するエラーの文を返す。
 * API のエラーは { status, message } の形なので（要件定義書 3.5）、message をそのまま使う。
 * API につながらないときなど、message が無いときは、決まった文にする。
 */
export function getErrorMessage(error: unknown): string {
  if (axios.isAxiosError<{ message?: string }>(error) && error.response?.data?.message) {
    return error.response.data.message;
  }
  return 'サーバーに接続できませんでした。時間をおいてもう一度お試しください';
}
