import { api } from '@/api/axios';
import type { UserSummary } from '@/api/users';

export type Post = {
  id: number;
  content: string;
  /** 添付画像の URL。無ければ null */
  imageUrl: string | null;
  createdAt: string;
  /** 編集した投稿か */
  edited: boolean;
  likeCount: number;
  /** 自分がいいね済みか */
  liked: boolean;
  /** コメント数（返信を含む） */
  commentCount: number;
  user: UserSummary;
};

/** 投稿の一覧の1回分（20件まで） */
export type PostPage = {
  posts: Post[];
  /** 続きがあるか */
  hasMore: boolean;
};

/** タイムラインの種類。all は全体、following はフォロー中（自分の投稿も含む） */
export type TimelineTab = 'all' | 'following';

export type PostInput = {
  content: string;
  /** 新しく選んだ画像。選んでいなければ null */
  image: File | null;
  /** 編集のとき、今の画像を外すか */
  removeImage?: boolean;
};

/** 画像も送るので、JSON ではなく multipart/form-data（FormData）にする */
function toFormData({ content, image, removeImage }: PostInput): FormData {
  const form = new FormData();
  form.append('content', content);
  if (image) form.append('image', image);
  if (removeImage) form.append('removeImage', 'true');
  return form;
}

/** タイムライン。beforeId を付けると、その投稿より前の続きを返す */
export async function fetchTimeline(tab: TimelineTab, beforeId?: number): Promise<PostPage> {
  const response = await api.get<PostPage>(`/timeline/${tab}`, { params: { beforeId } });
  return response.data;
}

/**
 * since より後に投稿された数（タイムラインの「N件の新しい投稿があります」）。
 * since は、画面に出ている一番新しい投稿の createdAt。無ければ（投稿が1つも出ていなければ）、すべての投稿を数える
 */
export async function fetchNewPostCount(tab: TimelineTab, since?: string): Promise<number> {
  const response = await api.get<{ count: number }>('/posts/new-count', { params: { since, tab } });
  return response.data.count;
}

export async function fetchPost(id: string): Promise<Post> {
  const response = await api.get<Post>(`/posts/${id}`);
  return response.data;
}

export async function createPost(input: PostInput): Promise<Post> {
  const response = await api.post<Post>('/posts', toFormData(input));
  return response.data;
}

export async function updatePost(id: number, input: PostInput): Promise<Post> {
  const response = await api.put<Post>(`/posts/${id}`, toFormData(input));
  return response.data;
}

export async function deletePost(id: number): Promise<void> {
  await api.delete(`/posts/${id}`);
}
