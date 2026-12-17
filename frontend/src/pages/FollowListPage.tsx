import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import CircularProgress from '@mui/material/CircularProgress';
import Stack from '@mui/material/Stack';
import Tab from '@mui/material/Tab';
import Tabs from '@mui/material/Tabs';
import Typography from '@mui/material/Typography';

import { getErrorMessage } from '@/api/axios';
import { fetchFollowList } from '@/api/users';
import type { FollowTab, UserCard } from '@/api/users';
import BackButton from '@/components/BackButton';
import UserList from '@/components/UserList';

const EMPTY_MESSAGES: Record<FollowTab, string> = {
  following: 'フォロー中のユーザーはいません',
  followers: 'フォロワーはいません',
};

/** フォロー/フォロワー一覧画面（画面設計書 2.10） */
export default function FollowListPage({ tab }: { tab: FollowTab }) {
  const { username = '' } = useParams();
  const navigate = useNavigate();
  // 読み込みが終わるまでは null
  const [users, setUsers] = useState<UserCard[] | null>(null);
  const [error, setError] = useState('');

  useEffect(() => {
    // タブを切り替えたあとに届いた、前のタブの結果は使わない
    let active = true;
    setUsers(null);
    setError('');
    fetchFollowList(username, tab)
      .then((found) => active && setUsers(found))
      .catch(
        (e: unknown) => active && setError(getErrorMessage(e, '一覧の読み込みに失敗しました。再度お試しください')),
      );
    return () => {
      active = false;
    };
  }, [username, tab]);

  return (
    <Stack spacing={2}>
      <Card sx={{ display: 'flex', alignItems: 'center', gap: 1.5, px: 2.5, py: 1 }}>
        <BackButton />
        <Tabs
          value={tab}
          // 履歴を増やさず置き換えて、「戻る」でプロフィール画面へ戻れるようにする
          onChange={(_, next: FollowTab) => navigate(`/users/${username}/${next}`, { replace: true })}
          aria-label="フォロー中とフォロワーの切り替え"
        >
          <Tab value="following" label="フォロー中" />
          <Tab value="followers" label="フォロワー" />
        </Tabs>
        <Typography variant="body2" color="text.secondary" noWrap sx={{ ml: 'auto', minWidth: 0 }}>
          @{username}
        </Typography>
      </Card>

      {users && users.length > 0 ? (
        <UserList users={users} />
      ) : (
        <Box sx={{ textAlign: 'center', py: 4 }}>
          {users || error ? (
            <Typography color="text.secondary">{error || EMPTY_MESSAGES[tab]}</Typography>
          ) : (
            <CircularProgress size={32} aria-label="読み込み中" />
          )}
        </Box>
      )}
    </Stack>
  );
}
