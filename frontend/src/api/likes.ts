import { api } from '@/api/axios';

/** いいね数と、自分がいいね済みか */
export type LikeState = {
  likeCount: number;
  liked: boolean;
};

/** 投稿にいいねする（liked が false なら取り消す）。そのあとの状態が返る */
export function setPostLike(postId: number, liked: boolean): Promise<LikeState> {
  return setLike(`/posts/${postId}/like`, liked);
}

/** コメント（返信を含む）にいいねする（liked が false なら取り消す）。そのあとの状態が返る */
export function setCommentLike(commentId: number, liked: boolean): Promise<LikeState> {
  return setLike(`/comments/${commentId}/like`, liked);
}

async function setLike(path: string, liked: boolean): Promise<LikeState> {
  const response = await (liked ? api.post<LikeState>(path) : api.delete<LikeState>(path));
  return response.data;
}
