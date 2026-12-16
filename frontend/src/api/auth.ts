import { api } from '@/api/axios';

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

export type LoginResponse = {
  token: string;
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

/** ログイン。JWT とユーザーの情報が返る */
export async function login(request: LoginRequest): Promise<LoginResponse> {
  const response = await api.post<LoginResponse>('/auth/login', request);
  return response.data;
}

/** ログイン中の自分の情報。JWT が使えなければ 401 になる */
export async function fetchMe(): Promise<UserResponse> {
  const response = await api.get<UserResponse>('/auth/me');
  return response.data;
}
