import Box from '@mui/material/Box';
import Typography from '@mui/material/Typography';

import type { Post } from '@/api/posts';

/** 投稿の本文と添付画像（投稿カードと投稿詳細画面で共通） */
export default function PostBody({ post }: { post: Post }) {
  return (
    <>
      {/* 改行をそのまま表示し、長い英数字や URL は途中で折り返す */}
      <Typography sx={{ my: 1.25, whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>{post.content}</Typography>
      {post.imageUrl && (
        <Box
          component="img"
          src={post.imageUrl}
          alt="添付画像"
          sx={{
            display: 'block',
            maxWidth: '100%',
            maxHeight: 360,
            mb: 1.25,
            border: 1,
            borderColor: 'divider',
            borderRadius: 1,
          }}
        />
      )}
    </>
  );
}
