import { api } from '@/api/axios';
import type { PostPage } from '@/api/posts';

/** 投稿やコメントを書いた人の情報 */
export type UserSummary = {
  id: number;
  username: string;
  displayName: string;
  /** アイコン画像の URL。無ければ null */
  iconImageUrl: string | null;
};

/** 一覧に並べるユーザー */
export type UserCard = UserSummary & {
  /** 自己紹介文。無ければ null */
  bio: string | null;
};

export type Profile = UserCard & {
  followingCount: number;
  followerCount: number;
  /** 自分が、この人をフォロー中か */
  following: boolean;
};

/** フォロー・解除のあとの状態 */
export type FollowState = Pick<Profile, 'following' | 'followerCount'>;

export type ProfileInput = {
  displayName: string;
  username: string;
  bio: string;
  /** 新しく選んだアイコン画像。変えないときは null */
  icon: File | null;
};

export async function fetchProfile(username: string): Promise<Profile> {
  const response = await api.get<Profile>(`/users/${username}`);
  return response.data;
}

/** そのユーザーの投稿一覧。beforeId を付けると、その投稿より前の続きを返す */
export async function fetchUserPosts(username: string, beforeId?: number): Promise<PostPage> {
  const response = await api.get<PostPage>(`/users/${username}/posts`, { params: { beforeId } });
  return response.data;
}

/** 自分のプロフィールを編集する。画像も送るので、JSON ではなく multipart/form-data（FormData）にする */
export async function updateProfile({ displayName, username, bio, icon }: ProfileInput): Promise<Profile> {
  const form = new FormData();
  form.append('displayName', displayName);
  form.append('username', username);
  form.append('bio', bio);
  if (icon) form.append('icon', icon);
  const response = await api.put<Profile>('/profile', form);
  return response.data;
}

/** フォローする（following が false なら解除する） */
export async function setFollow(username: string, following: boolean): Promise<FollowState> {
  const path = `/users/${username}/follow`;
  const response = await (following ? api.post<FollowState>(path) : api.delete<FollowState>(path));
  return response.data;
}

export type FollowTab = 'following' | 'followers';

export type FollowPage = {
  users: UserCard[];
  /** 続きを読むときに、beforeId に付ける番号。続きが無ければ null */
  nextBeforeId: number | null;
};

/** フォロー一覧（following）・フォロワー一覧（followers）を20人ずつ読む。beforeId を付けると、続きを返す */
export async function fetchFollowList(username: string, tab: FollowTab, beforeId?: number): Promise<FollowPage> {
  const response = await api.get<FollowPage>(`/users/${username}/${tab}`, { params: { beforeId } });
  return response.data;
}

export type UserSearchPage = {
  users: UserCard[];
  /** 続きがあるか */
  hasMore: boolean;
};

/** ユーザー名か表示名の部分一致で、20人ずつ探す（自分も含む）。afterUsername を付けると、そのユーザー名より後の続きを返す */
export async function searchUsers(query: string, afterUsername?: string): Promise<UserSearchPage> {
  const response = await api.get<UserSearchPage>('/search/users', { params: { q: query, afterUsername } });
  return response.data;
}

/** おすすめユーザー（自分とフォロー済みを除いて、登録が新しい順に10人） */
export async function fetchRecommendedUsers(): Promise<UserCard[]> {
  const response = await api.get<UserCard[]>('/recommended-users');
  return response.data;
}
