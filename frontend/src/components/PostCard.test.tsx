import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import type { Post } from '@/api/posts';
import PostCard from '@/components/PostCard';
import { fakeApi } from '@/test/fakeApi';
import type { SentRequest } from '@/test/fakeApi';
import { renderPage } from '@/test/renderPage';
import { HANAKO, makePost } from '@/test/samples';

/**
 * 投稿カードのテスト（タイムライン機能定義書 2.3、投稿機能定義書 2.3・2.4）。
 * 自分の投稿かどうかを決めるのは画面なので、それは TimelinePage.test.tsx で確かめる。
 */
let sent: SentRequest[];

beforeEach(() => {
  sent = fakeApi(() => ({ status: 200, data: { likeCount: 6, liked: true } }));
});

function open(post: Post, editable = false) {
  const onLikeChange = vi.fn();
  const onOpenModal = vi.fn();
  renderPage(<PostCard post={post} editable={editable} onLikeChange={onLikeChange} onOpenModal={onOpenModal} />);
  return { onLikeChange, onOpenModal };
}

describe('表示', () => {
  it('書いた人・本文・日時・いいね数・コメント数を出す', () => {
    open(makePost(1, { content: 'こんにちは', user: HANAKO, likeCount: 5, commentCount: 2 }));

    expect(screen.getByRole('link', { name: '花子 @hanako' })).toHaveAttribute('href', '/users/hanako');
    expect(screen.getByText('こんにちは')).toBeInTheDocument();
    expect(screen.getByText('2026/12/21 12:00')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'いいね 5' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'コメント 2' })).toBeInTheDocument();
  });

  it('画像があれば画像を、編集した投稿なら「編集済み」を出す', () => {
    open(makePost(1, { imageUrl: '/images/a.png', edited: true }));

    expect(screen.getByRole('img', { name: '添付画像' })).toHaveAttribute('src', '/images/a.png');
    expect(screen.getByText('編集済み')).toBeInTheDocument();
  });

  it('画像が無く、編集もしていなければ、画像と「編集済み」を出さない', () => {
    open(makePost(1));

    expect(screen.queryByRole('img', { name: '添付画像' })).not.toBeInTheDocument();
    expect(screen.queryByText('編集済み')).not.toBeInTheDocument();
  });
});

describe('編集・削除のボタン', () => {
  it('編集できる投稿なら出し、押すとその投稿のモーダルを開く', async () => {
    const post = makePost(1);
    const { onOpenModal } = open(post, true);

    await userEvent.click(screen.getByRole('button', { name: '編集' }));
    await userEvent.click(screen.getByRole('button', { name: '削除' }));

    expect(onOpenModal.mock.calls).toEqual([[{ type: 'edit', post }], [{ type: 'delete', post }]]);
  });

  it('編集できない投稿なら、出さない', () => {
    open(makePost(1), false);

    expect(screen.queryByRole('button', { name: '編集' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: '削除' })).not.toBeInTheDocument();
  });
});

describe('押したとき', () => {
  it('カードの本文を押すと、投稿詳細画面へ移る', async () => {
    open(makePost(7, { content: 'こんにちは' }));

    await userEvent.click(screen.getByText('こんにちは'));

    expect(screen.getByText('移った先：/posts/7')).toBeInTheDocument();
  });

  it('コメントのボタンを押すと、投稿詳細画面へ移る', async () => {
    open(makePost(7));

    await userEvent.click(screen.getByRole('button', { name: 'コメント 0' }));

    expect(screen.getByText('移った先：/posts/7')).toBeInTheDocument();
  });

  it('ユーザー名を押すと、投稿詳細画面ではなく、プロフィール画面へ移る', async () => {
    open(makePost(7, { user: HANAKO }));

    await userEvent.click(screen.getByText('@hanako'));

    expect(screen.getByText('移った先：/users/hanako')).toBeInTheDocument();
  });

  it('いいねを押すと、その投稿にいいねを送り、画面は移らない', async () => {
    const { onLikeChange } = open(makePost(7, { likeCount: 5 }));

    await userEvent.click(screen.getByRole('button', { name: 'いいね 5' }));

    expect(sent.map((request) => request.name)).toEqual(['POST /api/posts/7/like']);
    expect(onLikeChange).toHaveBeenCalledWith(7, { likeCount: 6, liked: true });
    expect(screen.queryByText(/移った先/)).not.toBeInTheDocument();
  });
});
