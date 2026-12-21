import { screen, within } from '@testing-library/react';
import { createRef } from 'react';
import { expect, it, vi } from 'vitest';

import CommentSection from '@/components/CommentSection';
import { fakeApi } from '@/test/fakeApi';
import { loginAs, renderPage } from '@/test/renderPage';
import { HANAKO, makeComment, TARO } from '@/test/samples';

/** 投稿詳細画面の、コメントの一覧のテスト（コメント機能定義書 2.5）。自分のコメントかどうかは、この部品が決める */
it('「削除」は、ログインしている人のコメントだけに出る', async () => {
  loginAs(TARO);
  const comments = [makeComment(1, { user: TARO }), makeComment(2, { user: HANAKO })];
  fakeApi((request) =>
    request.name === 'GET /api/posts/1/comments' ? { status: 200, data: comments } : 'つながらない',
  );

  renderPage(<CommentSection postId={1} inputRef={createRef()} onCountChange={vi.fn()} />);

  const [mine, others] = await screen.findAllByRole('article');
  expect(mine).toHaveTextContent('@taro');
  expect(within(mine).getByRole('button', { name: '削除' })).toBeInTheDocument();
  expect(others).toHaveTextContent('@hanako');
  expect(within(others).queryByRole('button', { name: '削除' })).not.toBeInTheDocument();
});
