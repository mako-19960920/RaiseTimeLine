import type { Comment } from '@/api/comments';
import type { Post } from '@/api/posts';
import type { UserSummary } from '@/api/users';

/** テストで使う見本のデータ。確かめたいところだけを、changes で変える */
export const TARO: UserSummary = { id: 1, username: 'taro', displayName: '太郎', iconImageUrl: null };
export const HANAKO: UserSummary = { id: 2, username: 'hanako', displayName: '花子', iconImageUrl: null };

export function makePost(id: number, changes: Partial<Post> = {}): Post {
  return {
    id,
    content: `投稿${id}`,
    imageUrl: null,
    createdAt: '2026-12-21T12:00:00',
    edited: false,
    likeCount: 0,
    liked: false,
    commentCount: 0,
    user: TARO,
    ...changes,
  };
}

/** from から to まで、新しい順（ID の大きい順）の投稿。makePosts(40, 21) なら20件 */
export function makePosts(from: number, to: number): Post[] {
  return Array.from({ length: from - to + 1 }, (_, i) => makePost(from - i));
}

export function makeComment(id: number, changes: Partial<Comment> = {}): Comment {
  return {
    id,
    parentCommentId: null,
    content: `コメント${id}`,
    createdAt: '2026-12-21T12:00:00',
    likeCount: 0,
    liked: false,
    user: TARO,
    ...changes,
  };
}
