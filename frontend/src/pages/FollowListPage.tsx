import { useCallback, useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router';

import Alert from '@mui/material/Alert';
import Box from '@mui/material/Box';
import Button from '@mui/material/Button';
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

      {/* 人やタブが変わったら、key が変わって一覧が作り直され、最初から読み直す */}
      <FollowList key={`${username}/${tab}`} username={username} tab={tab} />
    </Stack>
  );
}

/** 一覧の本体。20人ずつ読み込み、続きは「もっと見る」で読む */
function FollowList({ username, tab }: { username: string; tab: FollowTab }) {
  const [users, setUsers] = useState<UserCard[]>([]);
  // 続きを読むときに付ける番号。続きが無ければ null
  const [nextBeforeId, setNextBeforeId] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);
  // 読み込みのエラー。beforeId は、「再読み込み」で同じ読み込みをやり直すために持つ
  const [error, setError] = useState<{ message: string; beforeId?: number } | null>(null);

  /** beforeId があれば続きを読んで下に足し、無ければ最初から読む */
  const load = useCallback(
    async (beforeId?: number) => {
      setLoading(true);
      setError(null);
      try {
        const page = await fetchFollowList(username, tab, beforeId);
        setUsers((before) => (beforeId === undefined ? page.users : [...before, ...page.users]));
        setNextBeforeId(page.nextBeforeId);
      } catch (e) {
        setError({ message: getErrorMessage(e, '一覧の読み込みに失敗しました。再度お試しください'), beforeId });
      }
      setLoading(false);
    },
    [username, tab],
  );

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <>
      {users.length > 0 && <UserList users={users} />}
      {error && (
        <Alert
          severity="error"
          action={
            <Button color="inherit" size="small" onClick={() => void load(error.beforeId)}>
              再読み込み
            </Button>
          }
        >
          {error.message}
        </Alert>
      )}
      {loading && (
        <Box sx={{ textAlign: 'center', py: 2 }}>
          <CircularProgress size={32} aria-label="読み込み中" />
        </Box>
      )}
      {!loading && !error && users.length === 0 && (
        <Typography color="text.secondary" align="center" sx={{ py: 4 }}>
          {EMPTY_MESSAGES[tab]}
        </Typography>
      )}
      {!loading && !error && nextBeforeId !== null && (
        <Box sx={{ textAlign: 'center' }}>
          <Button variant="outlined" onClick={() => void load(nextBeforeId)}>
            もっと見る
          </Button>
        </Box>
      )}
    </>
  );
}
