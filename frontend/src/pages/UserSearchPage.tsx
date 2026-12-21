import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import CircularProgress from '@mui/material/CircularProgress';
import Stack from '@mui/material/Stack';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';

import { getErrorMessage } from '@/api/axios';
import { fetchRecommendedUsers, searchUsers } from '@/api/users';
import type { UserSearchPage as SearchPage } from '@/api/users';
import BackButton from '@/components/BackButton';
import LoadError from '@/components/LoadError';
import LoadMore from '@/components/LoadMore';
import UserList from '@/components/UserList';
import { useReload } from '@/hooks/useReload';

/** 入力が止まってから検索するまでの時間（ミリ秒）。1文字ごとに API を呼ばないため */
const SEARCH_DELAY = 300;

const SEARCH_FAILED = '検索に失敗しました。再度お試しください';

/** 検索語と、その最初の20人 */
type Result = { query: string; page: SearchPage };

/** ユーザー検索画面（画面設計書 2.9）。検索欄が空のときは、おすすめユーザーを出す */
export default function UserSearchPage() {
  // 検索語は URL に入れる（/search?q=taro）。プロフィール画面から戻ったときも、同じ結果が出る
  const [searchParams, setSearchParams] = useSearchParams();
  const query = searchParams.get('q') ?? '';
  const [input, setInput] = useState(query);
  // 表示している結果と、その検索語。次の結果が届くまでは、前の結果を出したままにする
  const [result, setResult] = useState<Result | null>(null);
  const [error, setError] = useState('');
  const [reloadCount, reload] = useReload();

  useEffect(() => {
    const next = input.trim();
    if (next === query) return;
    const timer = setTimeout(() => setSearchParams(next ? { q: next } : {}, { replace: true }), SEARCH_DELAY);
    return () => clearTimeout(timer);
  }, [input, query, setSearchParams]);

  useEffect(() => {
    // 入力し直したあとに届いた、前の検索の結果は使わない
    let active = true;
    setError('');
    (query ? searchUsers(query) : fetchRecommendedUsers().then((users) => ({ users, hasMore: false })))
      .then((page) => active && setResult({ query, page }))
      .catch((e: unknown) => {
        if (!active) return;
        setResult(null);
        setError(getErrorMessage(e, SEARCH_FAILED));
      });
    return () => {
      active = false;
    };
  }, [query, reloadCount]);

  return (
    <Stack spacing={2}>
      <Card sx={{ px: 2.5, py: 2 }}>
        <Stack direction="row" spacing={2} sx={{ alignItems: 'center', mb: 1.5 }}>
          <BackButton />
          <Typography component="h1" sx={{ fontWeight: 700 }}>
            ユーザー検索
          </Typography>
        </Stack>
        <TextField
          fullWidth
          autoFocus
          type="search"
          size="small"
          placeholder="ユーザー名を入力..."
          value={input}
          onChange={(e) => setInput(e.target.value)}
          slotProps={{ htmlInput: { 'aria-label': '検索語' } }}
        />
      </Card>

      {error && <LoadError message={error} onReload={reload} />}
      {!error && !result && (
        <Box sx={{ textAlign: 'center', py: 4 }}>
          <CircularProgress size={32} aria-label="読み込み中" />
        </Box>
      )}
      {/* 次の結果が届くと、key が変わって作り直される。前の検索の続きが、新しい結果に混ざらない */}
      {result && <SearchResult key={result.query} {...result} />}
    </Stack>
  );
}

/** 検索結果（検索語が空なら、おすすめユーザー）。20人を超える続きは「もっと見る」で読む */
function SearchResult({ query, page }: Result) {
  const [{ users, hasMore }, setLoaded] = useState(page);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const loadMore = async () => {
    setLoading(true);
    setError('');
    try {
      const next = await searchUsers(query, users.at(-1)?.username);
      setLoaded({ users: [...users, ...next.users], hasMore: next.hasMore });
    } catch (e) {
      setError(getErrorMessage(e, SEARCH_FAILED));
    }
    setLoading(false);
  };

  return (
    <>
      <Typography component="h2" sx={{ fontWeight: 700 }}>
        {query ? '検索結果' : 'おすすめユーザー'}
      </Typography>
      {users.length > 0 ? (
        <UserList users={users} showBio />
      ) : (
        <Typography color="text.secondary" align="center" sx={{ py: 4 }}>
          {query ? '該当するユーザーが見つかりません' : 'おすすめユーザーはいません'}
        </Typography>
      )}
      <LoadMore loading={loading} error={error} hasMore={hasMore} onLoad={() => void loadMore()} />
    </>
  );
}
