import axios, { AxiosError } from 'axios';
import type { AxiosResponse, InternalAxiosRequestConfig } from 'axios';

import { api } from '@/api/axios';

/** API に送られた内容 */
export type SentRequest = {
  /** 例：'GET /api/auth/me' */
  name: string;
  /** 付いていたアクセストークン。付いていなければ null */
  token: string | null;
  /** 送った中身（JSON） */
  body: unknown;
};

/** API の応答。'つながらない' は、応答が届かない通信の失敗 */
export type Reply = { status: number; data?: unknown } | 'つながらない';

/**
 * 通信の部分（axios の adapter）だけを偽物にする。本物の API には送らず、reply が返した応答を受け取ったことにする。
 * トークンを付ける、401 のときにやり直す、といった api/axios.ts の処理は、本物がそのまま動く。
 * 返り値の配列に、送られた内容が順番に入る。
 */
export function fakeApi(reply: (request: SentRequest) => Reply | Promise<Reply>): SentRequest[] {
  const sent: SentRequest[] = [];

  const adapter = async (config: InternalAxiosRequestConfig): Promise<AxiosResponse> => {
    const authorization = config.headers.Authorization;
    const request: SentRequest = {
      name: `${config.method?.toUpperCase()} ${axios.getUri(config)}`,
      token: authorization ? String(authorization).replace('Bearer ', '') : null,
      body: typeof config.data === 'string' ? JSON.parse(config.data) : config.data,
    };
    sent.push(request);

    const result = await reply(request);
    if (result === 'つながらない') {
      throw new AxiosError('Network Error', AxiosError.ERR_NETWORK, config);
    }
    const response: AxiosResponse = { data: result.data, status: result.status, statusText: '', headers: {}, config };
    // 本物と同じように、200番台でなければエラーにする
    if (result.status >= 300) {
      throw new AxiosError(`status ${result.status}`, undefined, config, undefined, response);
    }
    return response;
  };

  // トークンの更新だけは、api ではなく axios を直接使うので、両方を取り替える
  api.defaults.adapter = adapter;
  axios.defaults.adapter = adapter;
  return sent;
}
