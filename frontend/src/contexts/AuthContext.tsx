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
    saveToken(response.token);
    saveUser(loggedInUser);
    setUser(loggedInUser);
  }, []);

  // JWT はサーバーに保存していないので、ブラウザから消すだけでログアウトになる。
  // user が null になると、ProtectedRoute がログイン画面へ移す
  const logout = useCallback(() => {
    clearAuth();
    setUser(null);
  }, []);

  // API が 401（JWT の有効期限切れなど）を返したら、ログアウトする
  useEffect(() => {
    setUnauthorizedHandler(logout);
    return () => setUnauthorizedHandler(null);
  }, [logout]);

  // ログインしたまま画面を開いたときに、保存してある JWT がまだ使えるかを確かめる。
  // 使えなければ 401 が返り、上の処理でログアウトになる。API につながらないだけのときは、ログインしたままにする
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
