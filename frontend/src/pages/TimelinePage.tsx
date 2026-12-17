import { useCallback, useEffect, useRef, useState } from 'react';

import Alert from '@mui/material/Alert';
import Box from '@mui/material/Box';
import Button from '@mui/material/Button';
import Card from '@mui/material/Card';
import CircularProgress from '@mui/material/CircularProgress';
import Stack from '@mui/material/Stack';
import Typography from '@mui/material/Typography';

import { getErrorMessage } from '@/api/axios';
import { deletePost, fetchTimeline } from '@/api/posts';
import type { LikeState } from '@/api/likes';
import type { Post } from '@/api/posts';
import ConfirmDialog from '@/components/ConfirmDialog';
import PostCard from '@/components/PostCard';
import PostFormModal from '@/components/PostFormModal';
import { useAuth } from '@/contexts/AuthContext';

const LOAD_FAILED = '投稿の読み込みに失敗しました。再度お試しください';

/** 今開いているモーダル。1つも開いていなければ null */
type Modal = { type: 'create' } | { type: 'edit' | 'delete'; post: Post };

/**
 * タイムライン画面（画面設計書 2.4）。全員の投稿を新しい順に表示する。
 * 「フォロー中」のタブは、フォロー機能を作るときに足す。
 */
export default function TimelinePage() {
  const { user } = useAuth();
  const [posts, setPosts] = useState<Post[]>([]);
  const [hasMore, setHasMore] = useState(false);
  const [loading, setLoading] = useState(true);
  // 読み込みのエラー。beforeId は、「再読み込み」で同じ読み込みをやり直すために持つ
  const [error, setError] = useState<{ message: string; beforeId?: number } | null>(null);
  const [modal, setModal] = useState<Modal | null>(null);
  // 最後に始めた読み込みの番号。前の読み込みの結果が遅れて届いたときに、捨てるために使う
  const lastLoad = useRef(0);

  /** beforeId があれば続きを読んで下に足し、無ければ最新から読み直す */
  const load = useCallback(async (beforeId?: number) => {
    const current = ++lastLoad.current;
    setLoading(true);
    setError(null);
    try {
      const timeline = await fetchTimeline(beforeId);
      if (current !== lastLoad.current) return;
      setPosts((before) => (beforeId === undefined ? timeline.posts : [...before, ...timeline.posts]));
      setHasMore(timeline.hasMore);
    } catch (e) {
      if (current !== lastLoad.current) return;
      setError({ message: getErrorMessage(e, LOAD_FAILED), beforeId });
    }
    setLoading(false);
  }, []);

  useEffect(() => {
    void load();
    // 画面を離れたあとに届いた結果は、使わない
    return () => {
      lastLoad.current++;
    };
  }, [load]);

  const closeModal = () => setModal(null);

  /** 投稿したあとは、その間に増えたほかの人の投稿も出るよう、最新から読み直す */
  const handleCreated = () => {
    closeModal();
    window.scrollTo(0, 0);
    void load();
  };

  const handleLikeChange = (id: number, state: LikeState) => {
    setPosts((before) => before.map((post) => (post.id === id ? { ...post, ...state } : post)));
  };

  const handleUpdated = (updated: Post) => {
    setPosts((before) => before.map((post) => (post.id === updated.id ? updated : post)));
    closeModal();
  };

  const handleDelete = async (target: Post) => {
    await deletePost(target.id);
    setPosts((before) => before.filter((post) => post.id !== target.id));
    closeModal();
    // 表示していた投稿が全部無くなっても、続きがあれば読み直す
    if (posts.length === 1 && hasMore) void load();
  };

  return (
    <Stack spacing={2}>
      <Card sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', px: 2.5, py: 1.5 }}>
        <Typography component="h1" color="primary" sx={{ fontWeight: 700 }}>
          全体
        </Typography>
        <Button variant="contained" onClick={() => setModal({ type: 'create' })}>
          + 投稿する
        </Button>
      </Card>

      {posts.map((post) => (
        <PostCard
          key={post.id}
          post={post}
          mine={post.user.id === user?.id}
          onLikeChange={(state) => handleLikeChange(post.id, state)}
          onEdit={() => setModal({ type: 'edit', post })}
          onDelete={() => setModal({ type: 'delete', post })}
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
          まだ投稿がありません
        </Typography>
      )}
      {!loading && !error && hasMore && (
        <Box sx={{ textAlign: 'center' }}>
          <Button variant="outlined" onClick={() => void load(posts.at(-1)?.id)}>
            もっと見る
          </Button>
        </Box>
      )}

      {modal?.type === 'create' && <PostFormModal onSaved={handleCreated} onClose={closeModal} />}
      {modal?.type === 'edit' && <PostFormModal post={modal.post} onSaved={handleUpdated} onClose={closeModal} />}
      {modal?.type === 'delete' && (
        <ConfirmDialog
          lines={['この投稿を削除しますか？', '削除した投稿は元に戻せません。']}
          okLabel="削除する"
          onConfirm={() => handleDelete(modal.post)}
          onClose={closeModal}
        />
      )}
    </Stack>
  );
}
