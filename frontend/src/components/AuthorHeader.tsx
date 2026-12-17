import type { ReactNode } from 'react';

import Box from '@mui/material/Box';
import Stack from '@mui/material/Stack';
import Typography from '@mui/material/Typography';

import type { UserSummary } from '@/api/users';
import UserAvatar from '@/components/UserAvatar';

type Props = {
  user: UserSummary;
  /** アイコンの大きさ（px） */
  avatarSize?: number;
  /** 右端に出すもの（日時など） */
  children?: ReactNode;
};

/** 書いた人のアイコン・表示名・ユーザー名（投稿とコメントで共通） */
export default function AuthorHeader({ user, avatarSize, children }: Props) {
  return (
    <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center' }}>
      <UserAvatar user={user} size={avatarSize} />
      <Box sx={{ flexGrow: 1, minWidth: 0, overflowWrap: 'anywhere' }}>
        <Typography component="span" sx={{ fontWeight: 700 }}>
          {user.displayName}
        </Typography>{' '}
        <Typography component="span" color="text.secondary">
          @{user.username}
        </Typography>
      </Box>
      {children}
    </Stack>
  );
}
