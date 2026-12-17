import { api } from '@/api/axios';

/** いいね数と、自分がいいね済みか */
export type LikeState = {
  likeCount: number;
  liked: boolean;
};

/** 投稿にいいねする（liked が false なら取り消す）。そのあとの状態が返る */
export async function setPostLike(postId: number, liked: boolean): Promise<LikeState> {
  const path = `/posts/${postId}/like`;
  const response = await (liked ? api.post<LikeState>(path) : api.delete<LikeState>(path));
  return response.data;
}
