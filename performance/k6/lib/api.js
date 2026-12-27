// API の呼び出し方。どの種類のテストでも、ここの関数を使う
import http from 'k6/http';
import { check } from 'k6';
import { Rate } from 'k6/metrics';

// 送り先は、自分の PC の API だけ。引数や環境変数では変えられないようにする
const BASE_URL = 'http://localhost:8081';

// 測る API の一覧。左は結果を分けるための名前（タグ）、右は結果に出す日本語
export const APIS = {
  login: 'ログイン',
  timeline_all: 'タイムライン（全体）',
  timeline_following: 'タイムライン（フォロー中）',
  new_count: '新着の数',
  post_detail: '投稿詳細',
  comment_list: 'コメント一覧',
  profile: 'プロフィール',
  user_posts: 'プロフィールの投稿一覧',
  follow_list: 'フォロー・フォロワー一覧',
  user_search: 'ユーザー検索',
  recommended: 'おすすめユーザー',
  post_create: '投稿の作成',
  comment_create: 'コメントの作成',
  like: 'いいね・取り消し',
  follow: 'フォロー・解除',
};

// 期待したとおりの応答だった割合（API ごとに、api のタグで分ける）
const apiOk = new Rate('api_ok');

/**
 * API を1回呼び、期待したステータスと中身かを確かめる。応答の JSON を返す（期待と違えば null）。
 * tags.api を付けるので、結果を API ごとに分けて集計できる。tags.name は、URL の数字の違いで結果が分かれないようにするため。
 */
function call(api, method, path, { token, body = null, headers = {}, status = 200, verify = () => true } = {}) {
  const auth = token ? { Authorization: `Bearer ${token}` } : {};
  const res = http.request(method, BASE_URL + path, body, { headers: { ...auth, ...headers }, tags: { api, name: api } });
  let json = null;
  const ok = check(
    res,
    {
      [`${APIS[api]}：${method} が ${status} と正しい中身を返す`]: (r) => {
        if (r.status !== status) return false;
        json = r.json();
        return Boolean(verify(json));
      },
    },
    { api },
  );
  apiOk.add(ok, { api });
  return ok ? json : null;
}

const JSON_HEADERS = { 'Content-Type': 'application/json' };

/** seed.sql が作るユーザーの名前（例：10 → perf_user_0010） */
export const usernameOf = (number) => `perf_user_${String(number).padStart(4, '0')}`;

/** ログインして、アクセストークンを返す */
export function login(number) {
  const username = usernameOf(number);
  const json = call('login', 'POST', '/api/auth/login', {
    body: JSON.stringify({ email: `${username}@example.com`, password: __ENV.PERF_PASSWORD }),
    headers: JSON_HEADERS,
    verify: (r) => r.accessToken && r.username === username,
  });
  return json && json.accessToken;
}

const isPage = (r) => r.posts.length > 0 && r.posts.length <= 20;
const before = (id) => (id ? `?beforeId=${id}` : '');

/** タイムライン。tab は all か following */
export const timeline = (token, tab, beforeId) =>
  call(`timeline_${tab}`, 'GET', `/api/timeline/${tab}${before(beforeId)}`, { token, verify: isPage });

export const newCount = (token, tab, since) =>
  call('new_count', 'GET', `/api/posts/new-count?tab=${tab}&since=${encodeURIComponent(since)}`, {
    token,
    verify: (r) => r.count >= 0,
  });

export const postDetail = (token, id) =>
  call('post_detail', 'GET', `/api/posts/${id}`, { token, verify: (r) => r.id === id });

export const commentList = (token, postId) =>
  call('comment_list', 'GET', `/api/posts/${postId}/comments`, { token, verify: (r) => Array.isArray(r) });

export const profile = (token, username) =>
  call('profile', 'GET', `/api/users/${username}`, { token, verify: (r) => r.username === username });

export const userPosts = (token, username) =>
  call('user_posts', 'GET', `/api/users/${username}/posts`, { token, verify: isPage });

/** フォロー一覧（following）か、フォロワー一覧（followers） */
export const followList = (token, username, kind) =>
  call('follow_list', 'GET', `/api/users/${username}/${kind}`, { token, verify: (r) => r.users.length > 0 });

export const searchUsers = (token, word) =>
  call('user_search', 'GET', `/api/search/users?q=${encodeURIComponent(word)}`, {
    token,
    verify: (r) => r.users.length > 0,
  });

export const recommended = (token) =>
  call('recommended', 'GET', '/api/recommended-users', { token, verify: (r) => r.length > 0 });

/** 投稿する。画像は付けない（S3 を呼ばないため）。画面と同じ multipart/form-data の形を、文字で組み立てる */
export function createPost(token, content) {
  const boundary = '----raisetimeline-perf';
  return call('post_create', 'POST', '/api/posts', {
    token,
    body: `--${boundary}\r\nContent-Disposition: form-data; name="content"\r\n\r\n${content}\r\n--${boundary}--\r\n`,
    headers: { 'Content-Type': `multipart/form-data; boundary=${boundary}` },
    status: 201,
    verify: (r) => r.content === content && r.imageUrl === null,
  });
}

export const createComment = (token, postId, content) =>
  call('comment_create', 'POST', `/api/posts/${postId}/comments`, {
    token,
    body: JSON.stringify({ content, parentCommentId: null }),
    headers: JSON_HEADERS,
    status: 201,
    verify: (r) => r.content === content,
  });

/** いいねする（on = true）・取り消す（on = false） */
export const setLike = (token, postId, on) =>
  call('like', on ? 'POST' : 'DELETE', `/api/posts/${postId}/like`, { token, verify: (r) => r.liked === on });

/** フォローする（on = true）・解除する（on = false） */
export const setFollow = (token, username, on) =>
  call('follow', on ? 'POST' : 'DELETE', `/api/users/${username}/follow`, { token, verify: (r) => r.following === on });
