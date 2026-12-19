import { useCallback, useEffect, useRef, useState } from 'react';
import type { RefObject } from 'react';

import { fetchTimeline, getNewPostCount } from '@/api/posts';
import type { TimelineTab } from '@/api/posts';
import { usePostList } from '@/hooks/usePostList';
import type { PostListState } from '@/hooks/usePostList';

/** 新しい投稿があるかを確かめる間隔（タイムライン機能定義書 2.3） */
export const POLL_INTERVAL_MS = 30_000;

/** 続きを読み始める、一覧の下の端からの距離。下に着く少し前から読み始め、待たずに続きが見られるようにする */
const LOAD_AHEAD = '200px';

export type TimelineState = {
  /** 投稿の一覧 */
  list: PostListState;
  /** 一覧の下に置く、無限スクロールの目印（センチネル）。PostList に渡す */
  sentinelRef: RefObject<HTMLDivElement | null>;
  /** 画面に出ている一番新しい投稿より後に投稿された数 */
  newPostCount: number;
  /** 最新から読み直して、一番上に戻る */
  showLatest: () => void;
};

/**
 * タイムライン画面の状態。投稿の一覧と、無限スクロールと、新しい投稿のお知らせ（ポーリング）をまとめる。
 *
 * 無限スクロール：一覧の下に見えない目印（センチネル）を置き、目印が画面に入ったら（IntersectionObserver）、続きの20件を読む。
 * 読み込み中・全部読み終わったとき・エラーのとき（「再読み込み」で読む）は、見張らない。
 *
 * 新しい投稿は、勝手に一覧へ足さない。読んでいる途中で画面が動くと読みにくいので、
 * 30秒ごとに数だけを確かめ、一覧に出すかは、使う人がお知らせを押して決める（X と同じ形）。
 * - 画面が見えていない間（ほかのタブを開いているときなど）は確かめない。見えるようになったら、すぐに確かめる
 * - 確かめるのに失敗しても、何も出さない（次の回にまた確かめる）
 */
export function useTimeline(tab: TimelineTab): TimelineState {
  const list = usePostList(useCallback((beforeId?: number) => fetchTimeline(tab, beforeId), [tab]));
  const [newPostCount, setNewPostCount] = useState(0);

  // 無限スクロール
  const sentinelRef = useRef<HTMLDivElement>(null);
  const { load } = list;
  const lastId = list.posts.at(-1)?.id;
  const canLoadMore = list.hasMore && !list.loading && !list.error;

  useEffect(() => {
    const target = sentinelRef.current;
    if (!canLoadMore || !target) return;
    const observer = new IntersectionObserver(
      (entries) => {
        if (entries.some((entry) => entry.isIntersecting)) void load(lastId);
      },
      { rootMargin: `0px 0px ${LOAD_AHEAD} 0px` },
    );
    // 読み終えても目印がまだ画面の中にあれば（1ページが短いとき）、すぐにまた続きを読む
    observer.observe(target);
    return () => observer.disconnect();
  }, [canLoadMore, lastId, load]);

  // 新しい投稿のお知らせ
  const since = list.posts[0]?.createdAt;
  // 一覧を読み終わるまでは確かめない（読み込み中は投稿が0件に見えて、すべての投稿を数えてしまうため）
  const ready = list.posts.length > 0 || (!list.loading && !list.error);
  // 確かめている間に一覧やタブが変わったら、その結果は使わない
  const base = useRef({ tab, since });

  useEffect(() => {
    base.current = { tab, since };
    setNewPostCount(0);
  }, [tab, since]);

  const check = useCallback(async () => {
    const asked = base.current;
    try {
      const count = await getNewPostCount(asked.tab, asked.since);
      if (asked === base.current) setNewPostCount(count);
    } catch {
      // 次の回にまた確かめる
    }
  }, []);

  useEffect(() => {
    if (!ready) return;
    let timer: number | undefined;
    const start = () => {
      window.clearInterval(timer);
      timer = window.setInterval(() => void check(), POLL_INTERVAL_MS);
    };
    const handleVisibility = () => {
      if (document.visibilityState === 'visible') {
        void check();
        start();
      } else {
        window.clearInterval(timer);
      }
    };
    if (document.visibilityState === 'visible') start();
    document.addEventListener('visibilitychange', handleVisibility);
    return () => {
      window.clearInterval(timer);
      document.removeEventListener('visibilitychange', handleVisibility);
    };
  }, [ready, check, tab, since]);

  const showLatest = useCallback(() => {
    window.scrollTo(0, 0);
    void load();
  }, [load]);

  return { list, sentinelRef, newPostCount, showLatest };
}
