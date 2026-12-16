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

  // アクセストークンもリフレッシュトークンも使えなくなったら、ログイン画面へ移す
  useEffect(() => {
    setUnauthorizedHandler(clearSession);
    return () => setUnauthorizedHandler(null);
  }, [clearSession]);

  // ログインしたまま画面を開いたときに、ログインがまだ有効かを確かめる（アクセストークンが切れていれば、ここで新しくなる）。
  // リフレッシュトークンも使えなければ、上の処理でログイン画面へ移る。API につながらないだけのときは、ログインしたままにする
  const userId = user?.id;
  useEffect(() => {
    if (userId !== undefined) {
      authApi.fetchMe().catch(() => undefined);
    }
  }, [userId]);

  const value = useMemo(() => ({ user, login, logout }), [user, login, logout]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth は AuthProvider の中で使ってください');
  }
  return context;
}
