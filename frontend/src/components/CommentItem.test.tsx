import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import type { ComponentProps } from 'react';
import { describe, expect, it, vi } from 'vitest';

import CommentItem from '@/components/CommentItem';
import { fakeApi } from '@/test/fakeApi';
import { renderPage } from '@/test/renderPage';
import { HANAKO, makeComment } from '@/test/samples';

/**
 * コメント・返信の1件のテスト（コメント機能定義書 2.2・2.3・2.5、いいね機能定義書 2.5）。
 * 自分のコメントかどうかを決めるのは CommentSection なので、それは CommentSection.test.tsx で確かめる。
 */
function open(props: Partial<ComponentProps<typeof CommentItem>> = {}) {
  const handlers = { onLikeChange: vi.fn(), onReply: vi.fn(), onDelete: vi.fn() };
  renderPage(<CommentItem comment={makeComment(5)} depth={0} mine={false} {...handlers} {...props} />);
  return handlers;
}

describe('ボタン', () => {
  it('自分のコメントなら「削除」を出し、押すとそのコメントを渡す', async () => {
    const comment = makeComment(5);
    const { onDelete } = open({ comment, mine: true });

    await userEvent.click(screen.getByRole('button', { name: '削除' }));

    expect(onDelete).toHaveBeenCalledWith(comment);
  });

  it('ほかの人のコメントには、「削除」を出さない', () => {
    open({ mine: false });

    expect(screen.queryByRole('button', { name: '削除' })).not.toBeInTheDocument();
  });

  it('コメントは編集できないので、自分のコメントにも「編集」を出さない', () => {
    open({ mine: true });

    expect(screen.queryByRole('button', { name: '編集' })).not.toBeInTheDocument();
  });

  it('「返信」は、ほかの人のコメントにも出し、押すとそのコメントの番号を渡す', async () => {
    const { onReply } = open({ mine: false });

    await userEvent.click(screen.getByRole('button', { name: '返信' }));

    expect(onReply).toHaveBeenCalledWith(5);
  });

  it('いいねを押すと、投稿ではなく、そのコメントにいいねを送る', async () => {
    const sent = fakeApi(() => ({ status: 200, data: { likeCount: 1, liked: true } }));
    const { onLikeChange } = open();

    await userEvent.click(screen.getByRole('button', { name: 'いいね 0' }));

    expect(sent.map((request) => request.name)).toEqual(['POST /api/comments/5/like']);
    expect(onLikeChange).toHaveBeenCalledWith(5, { likeCount: 1, liked: true });
  });
});

describe('返信先のユーザー名', () => {
  const parent = makeComment(4, { user: HANAKO });

  it('字下げが止まる4段目からは、「@返信先のユーザー名」を付ける', () => {
    open({ depth: 4, parent });

    expect(screen.getByText('@hanako')).toBeInTheDocument();
  });

  it('3段目までは、字下げで分かるので付けない', () => {
    open({ depth: 3, parent });

    expect(screen.queryByText('@hanako')).not.toBeInTheDocument();
  });
});
