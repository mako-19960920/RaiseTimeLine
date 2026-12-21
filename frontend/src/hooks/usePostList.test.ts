import { act, renderHook, waitFor } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';

import type { Post, PostPage } from '@/api/posts';
import { usePostList } from '@/hooks/usePostList';

/**
 * 投稿の一覧を20件ずつ読み込む処理（ページネーション）のテスト（タイムライン機能定義書 2.3・5章）。
 * 一覧を取ってくる関数（fetchPage）を偽物にして渡す。
 */
const LOAD_FAILED = '投稿の読み込みに失敗しました。再度お試しください';

function post(id: number): Post {
  return {
    id,
    content: `投稿${id}`,
    imageUrl: null,
    createdAt: '2026-12-21T12:00:00',
    edited: false,
    likeCount: 0,
    liked: false,
    commentCount: 0,
    user: { id: 1, username: 'taro', displayName: '太郎', iconImageUrl: null },
  };
}

/** from から to まで、新しい順（ID の大きい順）の投稿。page(40, 21) なら20件 */
function page(from: number, to: number, hasMore: boolean): PostPage {
  return { posts: Array.from({ length: from - to + 1 }, (_, i) => post(from - i)), hasMore };
}

function ids(posts: Post[]) {
  return posts.map(({ id }) => id);
}

/** 好きなときに結果を届けられる、読み込みの偽物 */
function pendingPage() {
  let resolve!: (page: PostPage) => void;
  let reject!: (error: unknown) => void;
  const promise = new Promise<PostPage>((ok, ng) => {
    resolve = ok;
    reject = ng;
  });
  return { promise, resolve, reject };
}

/** 最初の読み込みが終わるまで待ってから返す */
async function openList(fetchPage: (beforeId?: number) => Promise<PostPage>) {
  const view = renderHook(({ fetch }) => usePostList(fetch), { initialProps: { fetch: fetchPage } });
  await waitFor(() => expect(view.result.current.loading).toBe(false));
  return view;
}

describe('最初の読み込み', () => {
  it('読み込み中になり、終わると最新の投稿が並ぶ', async () => {
    const first = pendingPage();
    const fetchPage = vi.fn(() => first.promise);
    const { result } = renderHook(() => usePostList(fetchPage));

    expect(result.current).toMatchObject({ posts: [], hasMore: false, loading: true, error: null });
    await act(async () => first.resolve(page(40, 21, true)));

    expect(fetchPage.mock.calls).toEqual([[undefined]]);
    expect(result.current).toMatchObject({ posts: page(40, 21, true).posts, hasMore: true, loading: false });
  });

  it('投稿が1つも無ければ、空の一覧で、続きも無い', async () => {
    const { result } = await openList(vi.fn().mockResolvedValue({ posts: [], hasMore: false }));

    expect(result.current).toMatchObject({ posts: [], hasMore: false, error: null });
  });
});

describe('続きの読み込み', () => {
  it('一番下の投稿より前の続きを、今の一覧の下に足す', async () => {
    const fetchPage = vi.fn().mockResolvedValueOnce(page(40, 21, true)).mockResolvedValueOnce(page(20, 1, false));
    const { result } = await openList(fetchPage);

    await act(() => result.current.load(21));

    expect(fetchPage).toHaveBeenLastCalledWith(21);
    expect(ids(result.current.posts)).toEqual(ids(page(40, 1, false).posts));
    expect(result.current.hasMore).toBe(false);
  });

  it('最新から読み直すと、足さずに、新しい一覧に入れ替わる', async () => {
    const fetchPage = vi.fn().mockResolvedValueOnce(page(40, 21, true)).mockResolvedValueOnce(page(41, 22, true));
    const { result } = await openList(fetchPage);

    await act(() => result.current.load());

    expect(ids(result.current.posts)).toEqual(ids(page(41, 22, true).posts));
  });
});

describe('読み込みに失敗したとき', () => {
  it('最初の読み込みなら、機能定義書の文を出し、読み直すと一覧が出る', async () => {
    const fetchPage = vi.fn().mockRejectedValueOnce(new Error('失敗')).mockResolvedValueOnce(page(3, 1, false));
    const { result } = await openList(fetchPage);
    expect(result.current.error).toEqual({ message: LOAD_FAILED, beforeId: undefined });

    await act(() => result.current.load(result.current.error?.beforeId));

    expect(result.current.error).toBeNull();
    expect(ids(result.current.posts)).toEqual([3, 2, 1]);
  });

  it('続きの読み込みなら、読めた分は残し、読み直すと同じ続きから足す', async () => {
    const fetchPage = vi
      .fn()
      .mockResolvedValueOnce(page(40, 21, true))
      .mockRejectedValueOnce(new Error('失敗'))
      .mockResolvedValueOnce(page(20, 1, false));
    const { result } = await openList(fetchPage);

    await act(() => result.current.load(21));
    expect(result.current).toMatchObject({ loading: false, error: { message: LOAD_FAILED, beforeId: 21 } });
    expect(result.current.posts).toHaveLength(20);

    await act(() => result.current.load(result.current.error?.beforeId));

    expect(fetchPage).toHaveBeenLastCalledWith(21);
    expect(result.current.error).toBeNull();
    expect(ids(result.current.posts)).toEqual(ids(page(40, 1, false).posts));
  });
});

describe('遅れて届いた古い結果', () => {
  it('タブを切り替えると前の一覧を消し、前のタブの結果が後から届いても使わない', async () => {
    const all = pendingPage();
    const following = pendingPage();
    const { result, rerender } = await openList(vi.fn().mockResolvedValue(page(40, 21, true)));

    rerender({ fetch: () => all.promise });
    expect(result.current).toMatchObject({ posts: [], hasMore: false, loading: true });
    rerender({ fetch: () => following.promise });
    await act(async () => following.resolve(page(3, 1, false)));
    await act(async () => all.resolve(page(40, 21, true)));

    expect(ids(result.current.posts)).toEqual([3, 2, 1]);
    expect(result.current.hasMore).toBe(false);
  });

  it('前のタブの読み込みが後から失敗しても、エラーを出さず、読み込み中のままにする', async () => {
    const all = pendingPage();
    const following = pendingPage();
    const { result, rerender } = renderHook(({ fetch }) => usePostList(fetch), {
      initialProps: { fetch: () => all.promise },
    });

    rerender({ fetch: () => following.promise });
    await act(async () => all.reject(new Error('失敗')));

    expect(result.current).toMatchObject({ loading: true, error: null });
  });

  it('続きを読んでいる間に最新から読み直したら、続きの結果は足さない', async () => {
    const more = pendingPage();
    const fetchPage = vi
      .fn()
      .mockResolvedValueOnce(page(40, 21, true))
      .mockReturnValueOnce(more.promise)
      .mockResolvedValueOnce(page(41, 22, true));
    const { result } = await openList(fetchPage);

    act(() => void result.current.load(21));
    await act(() => result.current.load());
    await act(async () => more.resolve(page(20, 1, false)));

    expect(ids(result.current.posts)).toEqual(ids(page(41, 22, true).posts));
    expect(result.current.hasMore).toBe(true);
  });
});

describe('一覧の中の1件を変える', () => {
  it('編集やいいねのあとは、その投稿だけが変わる', async () => {
    const { result } = await openList(vi.fn().mockResolvedValue(page(3, 1, false)));

    act(() => result.current.update(2, { liked: true, likeCount: 1 }));

    expect(result.current.posts).toEqual([post(3), { ...post(2), liked: true, likeCount: 1 }, post(1)]);
  });

  it('削除すると、その投稿だけが消える', async () => {
    const { result } = await openList(vi.fn().mockResolvedValue(page(3, 1, false)));

    act(() => result.current.remove(2));

    expect(ids(result.current.posts)).toEqual([3, 1]);
  });
});
