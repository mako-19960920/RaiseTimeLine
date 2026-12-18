import { useEffect, useRef } from 'react';

import { api } from '@/api/axios';
import { getToken } from '@/utils/authStorage';

/** API が、ログインを確かめられなかったときに切るコード（TimelineWebSocketHandler） */
const UNAUTHORIZED = 4001;

/** つなぎ直すまでの待ち時間。失敗が続くたびに倍にし、最大30秒にする（API が止まっているときに、つなぎ続けないため） */
const RETRY_MIN_MS = 3_000;
const RETRY_MAX_MS = 30_000;

type ServerMessage = { type: 'ready' } | { type: 'post_created'; postId: number; userId: number } | { type: 'ping' };

/**
 * タイムラインの WebSocket（/api/ws/timeline）につなぎ、新しい投稿があったら onNewPosts を呼ぶ（タイムライン機能定義書 2.3）。
 * - つないだら、最初にアクセストークンを送ってログインを確かめてもらう（ブラウザの WebSocket はヘッダーを付けられないため）
 * - 切れたら、自動でつなぎ直す。つながるたびに onNewPosts を呼び、つながっていなかった間の投稿を取りこぼさないようにする
 * - アクセストークンが切れていて断られたら、API を1回呼んでトークンを自動で更新させてから（api/axios.ts）、つなぎ直す
 * - 画面を離れたら切る
 */
export function useTimelineSocket(onNewPosts: () => void) {
  // 最新の onNewPosts を使う。つなぎ直さずに済むよう、ref に入れる
  const callback = useRef(onNewPosts);
  useEffect(() => {
    callback.current = onNewPosts;
  }, [onNewPosts]);

  useEffect(() => {
    let socket: WebSocket | null = null;
    let retryTimer: number | undefined;
    let retryDelay = RETRY_MIN_MS;
    let stopped = false;

    const retryLater = () => {
      if (stopped) return;
      retryTimer = window.setTimeout(connect, retryDelay);
      retryDelay = Math.min(retryDelay * 2, RETRY_MAX_MS);
    };

    function connect() {
      const token = getToken();
      if (stopped || !token) return;
      const protocol = window.location.protocol === 'https:' ? 'wss' : 'ws';
      const current = new WebSocket(`${protocol}://${window.location.host}/api/ws/timeline`);
      socket = current;

      current.onopen = () => current.send(JSON.stringify({ type: 'auth', token }));

      current.onmessage = (event: MessageEvent<string>) => {
        if (stopped) return;
        const message = parse(event.data);
        if (message?.type === 'ready') {
          retryDelay = RETRY_MIN_MS;
          // つながるまでの間（つなぎ直しや、トークンの更新を待つ間）の投稿を取りこぼさないよう、つながったら読む
          callback.current();
        } else if (message?.type === 'post_created') {
          callback.current();
        }
      };

      current.onclose = (event) => {
        if (socket === current) socket = null;
        if (stopped) return;
        if (event.code === UNAUTHORIZED) {
          // 401 になれば、axios がトークンを更新する。リフレッシュトークンも使えなければログアウトし、画面ごと閉じる
          api.get('/auth/me').then(retryLater, retryLater);
        } else {
          retryLater();
        }
      };
    }

    connect();

    return () => {
      stopped = true;
      window.clearTimeout(retryTimer);
      if (!socket) return;
      // つなぐ途中で切ると、ブラウザが警告を出すので、つながってから切る
      if (socket.readyState === WebSocket.CONNECTING) {
        const connecting = socket;
        connecting.onopen = () => connecting.close(1000);
      } else {
        socket.close(1000);
      }
    };
  }, []);
}

function parse(data: string): ServerMessage | null {
  try {
    return JSON.parse(data) as ServerMessage;
  } catch {
    return null;
  }
}
