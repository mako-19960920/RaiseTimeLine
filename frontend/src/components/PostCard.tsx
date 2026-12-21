import { memo } from 'react';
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
import type { PostModal } from '@/components/PostModals';
import { formatDate } from '@/utils/format';

type Props = {
  post: Post;
  /** 編集・削除のボタンを出すか */
  editable: boolean;
  onLikeChange: (postId: number, state: LikeState) => void;
  onOpenModal?: (modal: PostModal) => void;
};

/**
 * 投稿カード（画面設計書 2.4・2.7）。押すと投稿詳細画面へ、ユーザー名を押すとプロフィール画面へ移る。
 * memo を付けると、渡されたものが変わらなければ描き直さない。1件にいいねしたときに、一覧の全部を描き直して遅くなるのを防ぐ。
 * そのため、onLikeChange と onOpenModal には、画面を描くたびに作り直さない関数を渡す
 */
export default memo(function PostCard({ post, editable, onLikeChange, onOpenModal }: Props) {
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

      <PostActions
        post={post}
        onLikeChange={(state) => onLikeChange(post.id, state)}
        onComment={() => navigate(detailPath)}
      >
        {editable && (
          <>
            <Button size="small" variant="outlined" onClick={() => onOpenModal?.({ type: 'edit', post })}>
              編集
            </Button>
            <Button size="small" variant="outlined" color="error" onClick={() => onOpenModal?.({ type: 'delete', post })}>
              削除
            </Button>
          </>
        )}
      </PostActions>
    </Card>
  );
});
