import type { ReactNode } from 'react';

import Stack from '@mui/material/Stack';

import { setPostLike } from '@/api/likes';
import type { LikeState } from '@/api/likes';
import type { Post } from '@/api/posts';
import LikeButton from '@/components/LikeButton';

type Props = {
  post: Post;
  onLikeChange: (state: LikeState) => void;
  /** 右端に出すもの（編集・削除のボタン） */
  children?: ReactNode;
};

/** 投稿の下に並べるボタン（投稿カードと投稿詳細画面で共通）。コメントのボタンは、コメント機能を作るときに足す */
export default function PostActions({ post, onLikeChange, children }: Props) {
  return (
    <Stack direction="row" spacing={1} sx={{ alignItems: 'center', pt: 1, borderTop: 1, borderColor: 'divider' }}>
      <LikeButton
        likeCount={post.likeCount}
        liked={post.liked}
        onToggle={(liked) => setPostLike(post.id, liked)}
        onChange={onLikeChange}
      />
      {children && (
        <Stack direction="row" spacing={1} sx={{ flexGrow: 1, justifyContent: 'flex-end' }}>
          {children}
        </Stack>
      )}
    </Stack>
  );
}
