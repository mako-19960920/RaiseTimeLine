import { Link as RouterLink } from 'react-router';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import List from '@mui/material/List';
import ListItem from '@mui/material/ListItem';
import ListItemButton from '@mui/material/ListItemButton';
import Typography from '@mui/material/Typography';

import type { UserCard } from '@/api/users';
import UserAvatar from '@/components/UserAvatar';

/** ユーザーの一覧。押すと、その人のプロフィール画面へ移る */
export default function UserList({ users }: { users: UserCard[] }) {
  return (
    <Card>
      <List disablePadding>
        {users.map((user) => (
          <ListItem key={user.id} disablePadding divider>
            <ListItemButton component={RouterLink} to={`/users/${user.username}`} sx={{ gap: 1.5, px: 2.5 }}>
              <UserAvatar user={user} />
              <Box sx={{ minWidth: 0, overflowWrap: 'anywhere' }}>
                <Typography component="span" sx={{ fontWeight: 700 }}>
                  {user.displayName}
                </Typography>{' '}
                <Typography component="span" color="text.secondary">
                  @{user.username}
                </Typography>
              </Box>
            </ListItemButton>
          </ListItem>
        ))}
      </List>
    </Card>
  );
}
