import { useCallback, useEffect, useRef, useState } from 'react';

import { getErrorMessage } from '@/api/axios';
import type { Post, PostPage } from '@/api/posts';

const LOAD_FAILED = '投稿の読み込みに失敗しました。再度お試しください';

export type PostListState = {
  posts: Post[];
  /** 続きがあるか */
  hasMore: boolean;
  loading: boolean;
  /** 読み込みのエラー。beforeId は、「再読み込み」で同じ読み込みをやり直すために持つ */
  error: { message: string; beforeId?: number } | null;
  /** beforeId があれば続きを読んで下に足し、無ければ最新から読み直す */
  load: (beforeId?: number) => Promise<void>;
  /** 最新の投稿を読み、今の一覧に無い新しい投稿だけを上に足す（新しい投稿の知らせが来たとき） */
  addNewer: () => Promise<void>;
  /** 一覧の中の投稿を1件だけ変える（編集・いいねのあと） */
  update: (id: number, changes: Partial<Post>) => void;
  remove: (id: number) => void;
};

/**
 * 投稿の一覧を、少しずつ読み込む（タイムラインとプロフィール画面で共通）。
 * fetchPage が変わったら、最初から読み直す。画面を描くたびに変わらないよう、useCallback で作って渡す。
 */
export function usePostList(fetchPage: (beforeId?: number) => Promise<PostPage>): PostListState {
  const [posts, setPosts] = useState<Post[]>([]);
  const [hasMore, setHasMore] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<PostListState['error']>(null);
  // 最後に始めた読み込みの番号。前の読み込みの結果が遅れて届いたときに、捨てるために使う
  const lastLoad = useRef(0);
  // 今表示している投稿（addNewer で、一覧が空かを知るため）
  const shown = useRef<Post[]>([]);
  useEffect(() => {
    shown.current = posts;
  }, [posts]);

  const load = useCallback(
    async (beforeId?: number) => {
      const current = ++lastLoad.current;
      setLoading(true);
      setError(null);
      try {
        const page = await fetchPage(beforeId);
        if (current !== lastLoad.current) return;
        setPosts((before) => (beforeId === undefined ? page.posts : [...before, ...page.posts]));
        setHasMore(page.hasMore);
      } catch (e) {
        if (current !== lastLoad.current) return;
        setError({ message: getErrorMessage(e, LOAD_FAILED), beforeId });
      }
      setLoading(false);
    },
    [fetchPage],
  );

  useEffect(() => {
    // タブを切り替えたときなどに、前の一覧を残さない
    setPosts([]);
    setHasMore(false);
    void load();
    // 画面を離れたあとに届いた結果は、使わない
    return () => {
      lastLoad.current++;
    };
  }, [load]);

  const addNewer = useCallback(async () => {
    const current = lastLoad.current;
    let page: PostPage;
    try {
      page = await fetchPage();
    } catch {
      // 読めなくても、今の一覧はそのまま見られるようにする（次の知らせや、つなぎ直したときに、また読む）
      return;
    }
    // 待っている間に読み直し（タブの切り替えなど）が始まっていたら、そちらに任せる
    if (current !== lastLoad.current) return;
    // 一覧が空だったときは、続きがあるかも新しくする
    if (shown.current.length === 0) setHasMore(page.hasMore);
    setPosts((before) => {
      const top = before[0]?.id ?? 0;
      const newer = page.posts.filter((post) => post.id > top);
      return newer.length > 0 ? [...newer, ...before] : before;
    });
  }, [fetchPage]);

  const update = useCallback((id: number, changes: Partial<Post>) => {
    setPosts((before) => before.map((post) => (post.id === id ? { ...post, ...changes } : post)));
  }, []);

  const remove = useCallback((id: number) => {
    setPosts((before) => before.filter((post) => post.id !== id));
  }, []);

  return { posts, hasMore, loading, error, load, addNewer, update, remove };
}
