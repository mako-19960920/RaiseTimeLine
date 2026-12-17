import type { Comment } from '@/api/comments';

export type ArrangedComment = {
  comment: Comment;
  /** 返信の深さ。投稿へのコメントが 0、その返信が 1 */
  depth: number;
  /** 返信先のコメント */
  parent?: Comment;
};

/** 古い順に並んだコメントを、返信が返信先のすぐ下に来るように並べ替える（コメント機能定義書 2.2・2.3） */
export function arrangeComments(comments: Comment[]): ArrangedComment[] {
  const children = new Map<number | null, Comment[]>();
  for (const comment of comments) {
    const siblings = children.get(comment.parentCommentId);
    if (siblings) siblings.push(comment);
    else children.set(comment.parentCommentId, [comment]);
  }
  const arranged: ArrangedComment[] = [];
  const add = (parentId: number | null, depth: number, parent?: Comment) => {
    for (const comment of children.get(parentId) ?? []) {
      arranged.push({ comment, depth, parent });
      add(comment.id, depth + 1, comment);
    }
  };
  add(null, 0);
  return arranged;
}

/** コメントと、その返信（返信への返信も）を除いた一覧を返す。サーバーでも、返信は一緒に消える */
export function removeWithReplies(comments: Comment[], id: number): Comment[] {
  const removed = new Set([id]);
  // 返信は必ず返信先より後にあるので、前から1回見るだけで、深い返信まで見つかる
  for (const comment of comments) {
    if (comment.parentCommentId !== null && removed.has(comment.parentCommentId)) removed.add(comment.id);
  }
  return comments.filter((comment) => !removed.has(comment.id));
}
