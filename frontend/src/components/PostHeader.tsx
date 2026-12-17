import type { ReactNode } from 'react';

import Typography from '@mui/material/Typography';

import type { Post } from '@/api/posts';
import AuthorHeader from '@/components/AuthorHeader';

/** 投稿した人と「編集済み」の表示（投稿カードと投稿詳細画面で共通）。children は右端に出す */
export default function PostHeader({ post, children }: { post: Post; children?: ReactNode }) {
  return (
    <AuthorHeader user={post.user}>
      {post.edited && (
        <Typography variant="caption" color="text.secondary" noWrap sx={{ flexShrink: 0 }}>
          編集済み
        </Typography>
      )}
      {children}
    </AuthorHeader>
  );
}
