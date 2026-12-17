import type { MouseEvent } from 'react';
import { Link as RouterLink, useNavigate } from 'react-router';

import Button from '@mui/material/Button';
import Card from '@mui/material/Card';
import Link from '@mui/material/Link';

import type { LikeState } from '@/api/likes';
import type { Post } from '@/api/posts';
import PostActions from '@/components/PostActions';
import PostBody from '@/components/PostBody';
import PostHeader from '@/components/PostHeader';
import { formatDate } from '@/utils/format';

type Props = {
  post: Post;
  /** 自分の投稿か（編集・削除のボタンを出す） */
  mine: boolean;
  onLikeChange: (state: LikeState) => void;
  onEdit: () => void;
  onDelete: () => void;
};

/**
 * タイムラインの投稿カード（画面設計書 2.4）。押すと投稿詳細画面へ移る。
 * プロフィール画面への移動は、プロフィール機能を作るときに足す。
 */
export default function PostCard({ post, mine, onLikeChange, onEdit, onDelete }: Props) {
  const navigate = useNavigate();
  const detailPath = `/posts/${post.id}`;

  const handleClick = (event: MouseEvent) => {
    // 中のボタンやリンクを押したときと、文章をなぞって選んだときは、移動しない
    if ((event.target as HTMLElement).closest('button, a')) return;
    if (window.getSelection()?.toString()) return;
    navigate(detailPath);
  };

  return (
    <Card
      component="article"
      onClick={handleClick}
      sx={{ px: 2.5, py: 2, cursor: 'pointer', '&:hover': { boxShadow: 4 } }}
    >
      <PostHeader post={post}>
        {/* キーボードだけで操作する人も詳細画面へ移れるよう、日時をリンクにする */}
        <Link
          component={RouterLink}
          to={detailPath}
          variant="body2"
          color="text.secondary"
          underline="hover"
          noWrap
          sx={{ flexShrink: 0 }}
        >
          {formatDate(post.createdAt)}
        </Link>
      </PostHeader>

      <PostBody post={post} />

      <PostActions post={post} onLikeChange={onLikeChange} onComment={() => navigate(detailPath)}>
        {mine && (
          <>
            <Button size="small" variant="outlined" onClick={onEdit}>
              編集
            </Button>
            <Button size="small" variant="outlined" color="error" onClick={onDelete}>
              削除
            </Button>
          </>
        )}
      </PostActions>
    </Card>
  );
}
