import type { ReactNode } from 'react';
import { Link as RouterLink } from 'react-router';

import Box from '@mui/material/Box';
import Link from '@mui/material/Link';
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

/** 書いた人のアイコン・表示名・ユーザー名（投稿とコメントで共通）。押すとプロフィール画面へ移る */
export default function AuthorHeader({ user, avatarSize, children }: Props) {
  const profilePath = `/users/${user.username}`;
  return (
    <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center' }}>
      {/* すぐ隣の名前も同じリンクなので、キーボードの操作と読み上げでは、アイコンのほうを飛ばす */}
      <RouterLink to={profilePath} tabIndex={-1} aria-hidden style={{ textDecoration: 'none' }}>
        <UserAvatar user={user} size={avatarSize} />
      </RouterLink>
      <Box sx={{ flexGrow: 1, minWidth: 0, overflowWrap: 'anywhere' }}>
        <Link component={RouterLink} to={profilePath} color="inherit" underline="hover">
          <Typography component="span" sx={{ fontWeight: 700 }}>
            {user.displayName}
          </Typography>{' '}
          <Typography component="span" color="text.secondary">
            @{user.username}
          </Typography>
        </Link>
      </Box>
      {children}
    </Stack>
  );
}
