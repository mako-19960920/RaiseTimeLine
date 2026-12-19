import type { Ref } from 'react';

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
  /**
   * 無限スクロールの目印（センチネル）に付ける ref。目印を見張って続きを読むのは、渡した側（useTimeline）。
   * 渡さなければ（プロフィール画面）、目印の代わりに「もっと見る」ボタンを出す
   */
  sentinelRef?: Ref<HTMLDivElement>;
};

/** 投稿カードの一覧と、読み込み中・エラーの表示（タイムラインとプロフィール画面で共通） */
export default function PostList({ list, emptyMessage, isEditable, onEdit, onDelete, sentinelRef }: Props) {
  const { posts, hasMore, loading, error, load, update } = list;
  // 読み込み中とエラーのときは、続きを読まない（同じ続きを重ねて読まないため。エラーのときは「再読み込み」で読む）
  const canLoadMore = hasMore && !loading && !error;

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
      {canLoadMore && sentinelRef && <Box ref={sentinelRef} aria-hidden sx={{ height: 1 }} />}
      {canLoadMore && !sentinelRef && (
        <Box sx={{ textAlign: 'center' }}>
          <Button variant="outlined" onClick={() => void load(posts.at(-1)?.id)}>
            もっと見る
          </Button>
        </Box>
      )}
    </Stack>
  );
}
