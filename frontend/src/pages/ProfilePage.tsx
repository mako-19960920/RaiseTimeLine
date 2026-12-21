import { useCallback, useEffect, useState } from 'react';
import { Link as RouterLink, useNavigate, useParams } from 'react-router';

import Box from '@mui/material/Box';
import Button from '@mui/material/Button';
import Card from '@mui/material/Card';
import CircularProgress from '@mui/material/CircularProgress';
import Link from '@mui/material/Link';
import Stack from '@mui/material/Stack';
import Typography from '@mui/material/Typography';

import { getErrorMessage } from '@/api/axios';
import { fetchProfile, fetchUserPosts, setFollow } from '@/api/users';
import type { Profile } from '@/api/users';
import BackButton from '@/components/BackButton';
import ConfirmDialog from '@/components/ConfirmDialog';
import LoadError from '@/components/LoadError';
import PostList from '@/components/PostList';
import PostModals from '@/components/PostModals';
import type { PostModal } from '@/components/PostModals';
import UserAvatar from '@/components/UserAvatar';
import { useAuth } from '@/contexts/AuthContext';
import { useShowError } from '@/contexts/NoticeContext';
import { usePostList } from '@/hooks/usePostList';
import { useReload } from '@/hooks/useReload';

/** プロフィール画面（画面設計書 2.7）。自分にはプロフィール編集と投稿、ほかの人にはフォローのボタンを出す */
export default function ProfilePage() {
  const { username = '' } = useParams();
  const { user } = useAuth();
  const navigate = useNavigate();
  const showError = useShowError();
  const [profile, setProfile] = useState<Profile | null>(null);
  const [error, setError] = useState('');
  const [reloadCount, reload] = useReload();
  const [submitting, setSubmitting] = useState(false);
  const [confirming, setConfirming] = useState(false);

  useEffect(() => {
    // 画面を離れたあとに届いた結果は、使わない
    let active = true;
    window.scrollTo(0, 0);
    setProfile(null);
    setError('');
    fetchProfile(username)
      .then((found) => active && setProfile(found))
      .catch(
        (e: unknown) =>
          active && setError(getErrorMessage(e, 'プロフィールの読み込みに失敗しました。再度お試しください')),
      );
    return () => {
      active = false;
    };
  }, [username, reloadCount]);

  const changeFollow = async (target: Profile, following: boolean) => {
    const state = await setFollow(target.username, following);
    // 待っている間に別の人のプロフィールへ移っていたら、何もしない
    setProfile((before) => (before?.id === target.id ? { ...before, ...state } : before));
  };

  const handleFollow = async (target: Profile) => {
    setSubmitting(true);
    try {
      await changeFollow(target, true);
    } catch (e) {
      showError(getErrorMessage(e));
    }
    setSubmitting(false);
  };

  // 解除の失敗は、確認のダイアログの中に出る
  const handleUnfollow = async (target: Profile) => {
    await changeFollow(target, false);
    setConfirming(false);
  };

  if (!profile) {
    return (
      <Card sx={{ px: 2.5, py: 2 }}>
        <BackButton />
        {error ? (
          <LoadError message={error} onReload={reload} />
        ) : (
          <Box sx={{ textAlign: 'center', py: 4 }}>
            <CircularProgress size={32} aria-label="読み込み中" />
          </Box>
        )}
      </Card>
    );
  }

  return (
    <Stack spacing={2}>
      <Card sx={{ px: 2.5, py: 2 }}>
        <BackButton />
        <Stack direction="row" sx={{ alignItems: 'flex-start', justifyContent: 'space-between', my: 1 }}>
          <UserAvatar user={profile} size={80} />
          {profile.id === user?.id ? (
            // ユーザー名を変えると、前のユーザー名の画面は無くなる。「戻る」でそこへ戻らないよう、履歴を置き換えて移る
            <Button variant="outlined" onClick={() => navigate('/profile/edit', { replace: true })}>
              プロフィール編集
            </Button>
          ) : profile.following ? (
            <Button variant="outlined" title="フォローを解除する" onClick={() => setConfirming(true)}>
              フォロー中
            </Button>
          ) : (
            <Button variant="contained" disabled={submitting} onClick={() => void handleFollow(profile)}>
              フォローする
            </Button>
          )}
        </Stack>
        <Typography component="h1" variant="h6" sx={{ fontWeight: 700, overflowWrap: 'anywhere' }}>
          {profile.displayName}
        </Typography>
        <Typography color="text.secondary" sx={{ overflowWrap: 'anywhere' }}>
          @{profile.username}
        </Typography>
        {profile.bio && (
          <Typography sx={{ mt: 1, whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>{profile.bio}</Typography>
        )}
        <Stack direction="row" spacing={3} sx={{ mt: 1.5 }}>
          <Link component={RouterLink} to={`/users/${profile.username}/following`} color="inherit" underline="hover">
            <strong>{profile.followingCount}</strong> フォロー
          </Link>
          <Link component={RouterLink} to={`/users/${profile.username}/followers`} color="inherit" underline="hover">
            <strong>{profile.followerCount}</strong> フォロワー
          </Link>
        </Stack>
      </Card>

      <UserPosts username={profile.username} own={profile.id === user?.id} />

      {confirming && (
        <ConfirmDialog
          lines={[`@${profile.username} さんのフォローを解除しますか？`]}
          okLabel="解除する"
          onConfirm={() => handleUnfollow(profile)}
          onClose={() => setConfirming(false)}
        />
      )}
    </Stack>
  );
}

/** そのユーザーの投稿一覧。自分のプロフィール画面（own）でだけ、投稿・編集・削除ができる */
function UserPosts({ username, own }: { username: string; own: boolean }) {
  const list = usePostList(useCallback((beforeId?: number) => fetchUserPosts(username, beforeId), [username]));
  const [modal, setModal] = useState<PostModal>(null);

  return (
    <>
      <Stack direction="row" sx={{ alignItems: 'center', justifyContent: 'space-between' }}>
        <Typography component="h2" sx={{ fontWeight: 700 }}>
          このユーザーの投稿
        </Typography>
        {own && (
          <Button variant="contained" onClick={() => setModal({ type: 'create' })}>
            + 投稿する
          </Button>
        )}
      </Stack>
      <PostList
        list={list}
        emptyMessage="まだ投稿がありません"
        isEditable={() => own}
        onOpenModal={setModal}
      />
      <PostModals modal={modal} list={list} onCreated={() => void list.load()} onClose={() => setModal(null)} />
    </>
  );
}
