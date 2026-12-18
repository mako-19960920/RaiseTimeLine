import { useEffect, useRef } from 'react';

import Alert from '@mui/material/Alert';
import Box from '@mui/material/Box';
import Button from '@mui/material/Button';
import CircularProgress from '@mui/material/CircularProgress';
import Stack from '@mui/material/Stack';
import Typography from '@mui/material/Typography';

import type { Post } from '@/api/posts';
import PostCard from '@/components/PostCard';
import type { PostListState } from '@/hooks/usePostList';

type Props = {
  list: PostListState;
  /** 投稿が1件も無いときの文 */
  emptyMessage: string;
  /** 編集・削除のボタンを出す投稿か。渡さなければ、どの投稿にも出さない */
  isEditable?: (post: Post) => boolean;
  onEdit?: (post: Post) => void;
  onDelete?: (post: Post) => void;
};

/** 続きを読み始める、一覧の下の端からの距離。下に着く少し前から読み始め、待たずに続きが見られるようにする */
const LOAD_AHEAD = '200px';

/**
 * 投稿カードの一覧と、読み込み中・エラーの表示（タイムラインとプロフィール画面で共通）。
 * 無限スクロール：一覧の下に目印を置き、目印が画面に入ったら（IntersectionObserver）、続きを読み込む（タイムライン機能定義書 2.3）
 */
export default function PostList({ list, emptyMessage, isEditable, onEdit, onDelete }: Props) {
  const { posts, hasMore, loading, error, load, update } = list;
  const sentinel = useRef<HTMLDivElement>(null);
  const lastId = posts.at(-1)?.id;
  // 読み込み中とエラーのときは、見張らない（同じ続きを重ねて読まないため。エラーのときは「再読み込み」で読む）
  const canLoadMore = hasMore && !loading && !error;

  useEffect(() => {
    const target = sentinel.current;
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

  return (
    <Stack spacing={2}>
      {posts.map((post) => (
        <PostCard
          key={post.id}
          post={post}
          editable={isEditable?.(post) ?? false}
          onLikeChange={(state) => update(post.id, state)}
          onEdit={() => onEdit?.(post)}
          onDelete={() => onDelete?.(post)}
        />
      ))}

      {error && (
        <Alert
          severity="error"
          action={
            <Button color="inherit" size="small" onClick={() => void load(error.beforeId)}>
              再読み込み
            </Button>
          }
        >
          {error.message}
        </Alert>
      )}
      {loading && (
        <Box sx={{ textAlign: 'center', py: 2 }}>
          <CircularProgress size={32} aria-label="読み込み中" />
        </Box>
      )}
      {!loading && !error && posts.length === 0 && (
        <Typography color="text.secondary" align="center" sx={{ py: 4 }}>
          {emptyMessage}
        </Typography>
      )}
      {canLoadMore && <Box ref={sentinel} aria-hidden sx={{ height: 1 }} />}
    </Stack>
  );
}
