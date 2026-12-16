/**
 * ログインの状態（アクセストークンとユーザーの情報）を、ブラウザの localStorage に保存する（要件定義書 3.4）。
 * 画面を再読み込みしても、ログインしたままにするため。
 */
const TOKEN_KEY = 'raisetimeline.token';
const USER_KEY = 'raisetimeline.user';

/** 画面で使う、ログイン中のユーザーの情報 */
export type AuthUser = {
  id: number;
  username: string;
  displayName: string;
};

export function getToken(): string | null {
  return localStorage.getItem(TOKEN_KEY);
}

/** 保存してあるユーザーを返す。アクセストークンが無い、または読めないときは null（ログインしていない） */
export function loadUser(): AuthUser | null {
  const saved = localStorage.getItem(USER_KEY);
  if (!getToken() || !saved) return null;
  try {
    return JSON.parse(saved) as AuthUser;
  } catch {
    return null;
  }
}

export function saveToken(token: string) {
  localStorage.setItem(TOKEN_KEY, token);
}

export function saveUser(user: AuthUser) {
  localStorage.setItem(USER_KEY, JSON.stringify(user));
}

export function clearAuth() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}
