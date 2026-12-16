import { api } from '@/api/axios';
import { withSessionLock } from '@/utils/sessionLock';

export type RegisterRequest = {
  email: string;
  password: string;
  passwordConfirm: string;
  username: string;
};

export type LoginRequest = {
  email: string;
  password: string;
};

export type AuthResponse = {
  accessToken: string;
  userId: number;
  username: string;
  displayName: string;
};

export type UserResponse = {
  id: number;
  email: string;
  username: string;
  displayName: string;
  bio: string | null;
  iconImageUrl: string | null;
};

/** ユーザー登録 */
export async function register(request: RegisterRequest): Promise<UserResponse> {
  const response = await api.post<UserResponse>('/auth/register', request);
  return response.data;
}

/** ログイン。アクセストークンとユーザーの情報が返る（リフレッシュトークンは Cookie で届き、ブラウザが保存する） */
export function login(request: LoginRequest): Promise<AuthResponse> {
  return withSessionLock(async () => {
    const response = await api.post<AuthResponse>('/auth/login', request);
    return response.data;
  });
}

/** ログアウト。サーバーのリフレッシュトークンを無効にし、Cookie を消す */
export function logout(): Promise<void> {
  return withSessionLock(async () => {
    // API が応答しないときに、次のログインをずっと待たせないよう、10秒であきらめる
    await api.post('/auth/logout', null, { timeout: 10_000 });
  });
}

/** ログイン中の自分の情報。アクセストークンが切れていれば、自動で新しくしてから返る */
export async function fetchMe(): Promise<UserResponse> {
  const response = await api.get<UserResponse>('/auth/me');
  return response.data;
}
