import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';

import * as authApi from '@/api/auth';
import { setUnauthorizedHandler } from '@/api/axios';
import { clearAuth, loadUser, saveToken, saveUser } from '@/utils/authStorage';
import type { AuthUser } from '@/utils/authStorage';

type AuthContextValue = {
  /** ログイン中のユーザー。ログインしていなければ null */
  user: AuthUser | null;
  login: (request: authApi.LoginRequest) => Promise<void>;
  logout: () => void;
  /** プロフィールを変えたあとに、ヘッダーなどで使うユーザー名・表示名を新しくする */
  updateUser: (latest: AuthUser) => void;
};

const AuthContext = createContext<AuthContextValue | null>(null);

/** ログインの状態を持ち、どの画面からも使えるようにする */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(loadUser);

  const login = useCallback(async (request: authApi.LoginRequest) => {
    const response = await authApi.login(request);
    const loggedInUser = {
      id: response.userId,
      username: response.username,
      displayName: response.displayName,
    };
    saveToken(response.accessToken);
    saveUser(loggedInUser);
    setUser(loggedInUser);
  }, []);

  // ブラウザに保存したログインの状態を消す。user が null になると、ProtectedRoute がログイン画面へ移す
  const clearSession = useCallback(() => {
    clearAuth();
    setUser(null);
  }, []);

  // 画面は先にログアウトさせ、サーバーのリフレッシュトークンを無効にする処理は、その裏で行う。
  // API が止まっていて失敗しても、画面はログアウトしたままにする
  const logout = useCallback(() => {
    clearSession();
    authApi.logout().catch(() => undefined);
  }, [clearSession]);

  const updateUser = useCallback(({ id, username, displayName }: AuthUser) => {
    // 待っている間にログアウトしたり、別の人でログインし直したりしていたら、何もしない
    if (loadUser()?.id !== id) return;
    const latest = { id, username, displayName };
    saveUser(latest);
    setUser(latest);
  }, []);

  // アクセストークンもリフレッシュトークンも使えなくなったら、ログイン画面へ移す
  useEffect(() => {
    setUnauthorizedHandler(clearSession);
    return () => setUnauthorizedHandler(null);
  }, [clearSession]);

  // ログインしたまま画面を開いたときに、ログインがまだ有効かを確かめる（アクセストークンが切れていれば、ここで新しくなる）。
  // リフレッシュトークンも使えなければ、上の処理でログイン画面へ移る。API につながらないだけのときは、ログインしたままにする。
  // ほかのブラウザでユーザー名を変えていたときのために、返ってきた情報で新しくする
  const userId = user?.id;
  useEffect(() => {
    if (userId !== undefined) {
      authApi.fetchMe().then(updateUser).catch(() => undefined);
    }
  }, [userId, updateUser]);

  const value = useMemo(() => ({ user, login, logout, updateUser }), [user, login, logout, updateUser]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth は AuthProvider の中で使ってください');
  }
  return context;
}
