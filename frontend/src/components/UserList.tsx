import { memo } from 'react';
import { Link as RouterLink } from 'react-router';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import List from '@mui/material/List';
import ListItem from '@mui/material/ListItem';
import ListItemButton from '@mui/material/ListItemButton';
import Typography from '@mui/material/Typography';

import type { UserCard } from '@/api/users';
import UserAvatar from '@/components/UserAvatar';

type Props = {
  users: UserCard[];
  /** 自己紹介文も出すか */
  showBio?: boolean;
};

/** ユーザーの一覧（フォロー/フォロワー一覧と、ユーザー検索で共通）。押すと、その人のプロフィール画面へ移る */
export default function UserList({ users, showBio = false }: Props) {
  return (
    <Card>
      <List disablePadding>
        {users.map((user) => (
          <UserRow key={user.id} user={user} showBio={showBio} />
        ))}
      </List>
    </Card>
  );
}

/**
 * 一覧の1人分。memo を付けると、user が変わらなければ描き直さない。
 * 「もっと見る」で人数が増えたときに、表示済みの全員を描き直して遅くなるのを防ぐ
 */
const UserRow = memo(function UserRow({ user, showBio }: { user: UserCard; showBio: boolean }) {
  return (
    <ListItem disablePadding divider>
      <ListItemButton component={RouterLink} to={`/users/${user.username}`} sx={{ gap: 1.5, px: 2.5 }}>
        <UserAvatar user={user} />
        <Box sx={{ minWidth: 0, overflowWrap: 'anywhere' }}>
          <Typography component="span" sx={{ fontWeight: 700 }}>
            {user.displayName}
          </Typography>{' '}
          <Typography component="span" color="text.secondary">
            @{user.username}
          </Typography>
          {showBio && user.bio && (
            <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap' }}>
              {user.bio}
            </Typography>
          )}
        </Box>
      </ListItemButton>
    </ListItem>
  );
});
