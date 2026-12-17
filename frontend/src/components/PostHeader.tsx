import type { ReactNode } from 'react';

import Box from '@mui/material/Box';
import Stack from '@mui/material/Stack';
import Typography from '@mui/material/Typography';

import type { Post } from '@/api/posts';
import UserAvatar from '@/components/UserAvatar';

/** 投稿した人と「編集済み」の表示（投稿カードと投稿詳細画面で共通）。children は右端に出す */
export default function PostHeader({ post, children }: { post: Post; children?: ReactNode }) {
  return (
    <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center' }}>
      <UserAvatar user={post.user} />
      <Box sx={{ flexGrow: 1, minWidth: 0, overflowWrap: 'anywhere' }}>
        <Typography component="span" sx={{ fontWeight: 700 }}>
          {post.user.displayName}
        </Typography>{' '}
        <Typography component="span" color="text.secondary">
          @{post.user.username}
        </Typography>
      </Box>
      {post.edited && (
        <Typography variant="caption" color="text.secondary" noWrap sx={{ flexShrink: 0 }}>
          編集済み
        </Typography>
      )}
      {children}
    </Stack>
  );
}
