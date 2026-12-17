import { api } from '@/api/axios';
import type { UserSummary } from '@/api/users';

export type Comment = {
  id: number;
  /** 返信先のコメントの ID。投稿へのコメントなら null */
  parentCommentId: number | null;
  content: string;
  createdAt: string;
  likeCount: number;
  /** 自分がいいね済みか */
  liked: boolean;
  user: UserSummary;
};

/** 投稿のコメントと返信を、すべて古い順に返す */
export async function fetchComments(postId: number): Promise<Comment[]> {
  const response = await api.get<Comment[]>(`/posts/${postId}/comments`);
  return response.data;
}

/** コメントする。返信のときは parentCommentId に返信先のコメントの ID を渡す */
export async function createComment(postId: number, content: string, parentCommentId?: number): Promise<Comment> {
  const response = await api.post<Comment>(`/posts/${postId}/comments`, { content, parentCommentId });
  return response.data;
}

export async function deleteComment(id: number): Promise<void> {
  await api.delete(`/comments/${id}`);
}
