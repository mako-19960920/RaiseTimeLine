/**
 * ログイン・トークンの更新・ログアウトを、1つずつ順番に行うための鍵。
 * リフレッシュトークンは使い捨てなので、同時に2回使うと、片方が 401 になってログアウトしてしまう。
 * ブラウザの Web Locks を使うので、同じアプリを開いている別のタブとも順番になる。
 */
export async function withSessionLock<T>(task: () => Promise<T>): Promise<T> {
  return await navigator.locks.request('raisetimeline.session', task);
}
