import { describe, expect, it } from 'vitest';

import type { Comment } from '@/api/comments';
import { arrangeComments, removeWithReplies } from '@/utils/comments';

/** 番号と返信先だけを決めたコメントを作る。返信先が無ければ、投稿へのコメントになる */
function comment(id: number, parentCommentId: number | null = null): Comment {
  return {
    id,
    parentCommentId,
    content: `コメント${id}`,
    createdAt: '2026-12-21T10:00:00',
    likeCount: 0,
    liked: false,
    user: { id: 1, username: 'taro', displayName: '太郎', iconImageUrl: null },
  };
}

/**
 * 書いた順（番号の順）に並んだ、次のコメント。
 * 1
 * ├ 3
 * │ └ 5
 * └ 4
 * 2
 * └ 6
 */
const COMMENTS = [comment(1), comment(2), comment(3, 1), comment(4, 1), comment(5, 3), comment(6, 2)];

describe('arrangeComments（コメントの並べ替え）', () => {
  it('返信を返信先のすぐ下に古い順で並べ、深さと返信先を付ける', () => {
    const arranged = arrangeComments(COMMENTS);

    expect(arranged.map(({ comment, depth, parent }) => [comment.id, depth, parent?.id])).toEqual([
      [1, 0, undefined],
      [3, 1, 1],
      [5, 2, 3],
      [4, 1, 1],
      [2, 0, undefined],
      [6, 1, 2],
    ]);
  });

  it('コメントが無ければ空の一覧を返す', () => {
    expect(arrangeComments([])).toEqual([]);
  });

  it('渡した一覧の並びは変えない', () => {
    const comments = [...COMMENTS];

    arrangeComments(comments);

    expect(comments).toEqual(COMMENTS);
  });
});

describe('removeWithReplies（コメントの削除）', () => {
  const idsAfterRemoving = (id: number) => removeWithReplies(COMMENTS, id).map((comment) => comment.id);

  it('返信への返信も一緒に消し、ほかのコメントは残す', () => {
    expect(idsAfterRemoving(1)).toEqual([2, 6]);
  });

  it('返信を消しても、返信先と、同じ返信先の別の返信は残す', () => {
    expect(idsAfterRemoving(3)).toEqual([1, 2, 4, 6]);
  });

  it('返信の無いコメントは、それだけを消す', () => {
    expect(idsAfterRemoving(6)).toEqual([1, 2, 3, 4, 5]);
  });

  it('一覧に無い番号なら、何も消さない', () => {
    expect(idsAfterRemoving(99)).toEqual([1, 2, 3, 4, 5, 6]);
  });
});
