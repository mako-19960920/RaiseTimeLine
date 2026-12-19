import { useCallback, useEffect, useRef, useState } from 'react';

import { fetchNewPostCount, fetchTimeline } from '@/api/posts';
import type { TimelineTab } from '@/api/posts';
import { usePostList } from '@/hooks/usePostList';
import type { PostListState } from '@/hooks/usePostList';

/** 新しい投稿があるかを確かめる間隔（タイムライン機能定義書 2.3） */
export const POLL_INTERVAL_MS = 30_000;

export type TimelineState = {
  /** 投稿の一覧。下までスクロールしたときの続きの読み込みは、PostList が行う */
  list: PostListState;
  /** 画面に出ている一番新しい投稿より後に投稿された数 */
  newPostCount: number;
  /** 最新から読み直して、一番上に戻る */
  showLatest: () => void;
};

/**
 * タイムライン画面の状態。投稿の一覧と、新しい投稿のお知らせ（ポーリング）をまとめる。
 *
 * 新しい投稿は、勝手に一覧へ足さない。読んでいる途中で画面が動くと読みにくいので、
 * 30秒ごとに数だけを確かめ、一覧に出すかは、使う人がお知らせを押して決める（X と同じ形）。
 * - 画面が見えていない間（ほかのタブを開いているときなど）は確かめない。見えるようになったら、すぐに確かめる
 * - 確かめるのに失敗しても、何も出さない（次の回にまた確かめる）
 */
export function useTimeline(tab: TimelineTab): TimelineState {
  const list = usePostList(useCallback((beforeId?: number) => fetchTimeline(tab, beforeId), [tab]));
  const [newPostCount, setNewPostCount] = useState(0);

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
      const count = await fetchNewPostCount(asked.tab, asked.since);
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

  const { load } = list;
  const showLatest = useCallback(() => {
    window.scrollTo(0, 0);
    void load();
  }, [load]);

  return { list, newPostCount, showLatest };
}
