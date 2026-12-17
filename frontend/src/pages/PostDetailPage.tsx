import { useCallback, useEffect, useRef, useState } from 'react';
import { useLocation, useNavigate, useParams } from 'react-router';

import Box from '@mui/material/Box';
import Button from '@mui/material/Button';
import Card from '@mui/material/Card';
import CircularProgress from '@mui/material/CircularProgress';
import Stack from '@mui/material/Stack';
import Typography from '@mui/material/Typography';

import { getErrorMessage } from '@/api/axios';
import { fetchPost } from '@/api/posts';
import type { Post } from '@/api/posts';
import CommentSection from '@/components/CommentSection';
import PostActions from '@/components/PostActions';
import PostBody from '@/components/PostBody';
import PostHeader from '@/components/PostHeader';
import { formatDate } from '@/utils/format';

/**
 * 投稿詳細画面（画面設計書 2.6）。投稿と、コメント・返信を表示する。
 * 投稿の編集・削除は、この画面ではなくタイムラインから行う（投稿機能定義書 2.5）。
 */
export default function PostDetailPage() {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const location = useLocation();
  const [post, setPost] = useState<Post | null>(null);
  const [error, setError] = useState('');
  const commentInput = useRef<HTMLTextAreaElement>(null);

  useEffect(() => {
    // 画面を離れたあとに届いた結果は、使わない
    let active = true;
    window.scrollTo(0, 0);
    setPost(null);
    setError('');
    fetchPost(id)
      .then((found) => active && setPost(found))
      .catch((e: unknown) => active && setError(getErrorMessage(e, '投稿の読み込みに失敗しました。再度お試しください')));
    return () => {
      active = false;
    };
  }, [id]);

  const handleCommentCountChange = useCallback((commentCount: number) => {
    setPost((before) => before && { ...before, commentCount });
  }, []);

  // URL を直接開いたときは、戻る先が無い（key が default になる）ので、タイムラインへ移る
  const handleBack = () => {
    if (location.key === 'default') navigate('/');
    else navigate(-1);
  };

  return (
    <Stack spacing={2}>
      <Card sx={{ px: 2.5, py: 2 }}>
        <Button size="small" onClick={handleBack} sx={{ ml: -0.5, mb: 1 }}>
          ← 戻る
        </Button>
        {error && (
          <Typography color="text.secondary" align="center" sx={{ py: 4 }}>
            {error}
          </Typography>
        )}
        {!error && !post && (
          <Box sx={{ textAlign: 'center', py: 4 }}>
            <CircularProgress size={32} aria-label="読み込み中" />
          </Box>
        )}
        {post && (
          <article>
            <PostHeader post={post} />
            <PostBody post={post} />
            <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
              {formatDate(post.createdAt)}
            </Typography>
            <PostActions
              post={post}
              onLikeChange={(state) => setPost((before) => before && { ...before, ...state })}
              onComment={() => commentInput.current?.focus()}
            />
          </article>
        )}
      </Card>
      {post && <CommentSection postId={post.id} inputRef={commentInput} onCountChange={handleCommentCountChange} />}
    </Stack>
  );
}
