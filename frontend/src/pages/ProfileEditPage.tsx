import { useEffect, useRef, useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import { useNavigate } from 'react-router';

import Alert from '@mui/material/Alert';
import Box from '@mui/material/Box';
import Button from '@mui/material/Button';
import Card from '@mui/material/Card';
import CircularProgress from '@mui/material/CircularProgress';
import FormHelperText from '@mui/material/FormHelperText';
import Stack from '@mui/material/Stack';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';

import { fetchMe } from '@/api/auth';
import type { UserResponse } from '@/api/auth';
import { getErrorMessage } from '@/api/axios';
import { updateProfile } from '@/api/users';
import LoadError from '@/components/LoadError';
import UserAvatar from '@/components/UserAvatar';
import { useAuth } from '@/contexts/AuthContext';
import { useObjectUrl } from '@/hooks/useObjectUrl';
import { useReload } from '@/hooks/useReload';
import {
  charCount,
  IMAGE_TYPES,
  MAX_BIO,
  validateBio,
  validateDisplayName,
  validateImage,
  validateUsername,
} from '@/utils/validation';

/** プロフィール編集画面（画面設計書 2.8）。自分の今の情報を読み込んでから、入力欄を出す */
export default function ProfileEditPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [me, setMe] = useState<UserResponse | null>(null);
  const [error, setError] = useState('');
  const [reloadCount, reload] = useReload();

  useEffect(() => {
    let active = true;
    setError('');
    fetchMe()
      .then((found) => active && setMe(found))
      .catch(
        (e: unknown) =>
          active && setError(getErrorMessage(e, 'プロフィールの読み込みに失敗しました。再度お試しください')),
      );
    return () => {
      active = false;
    };
  }, [reloadCount]);

  return (
    <Card sx={{ px: 2.5, py: 2 }}>
      <Stack direction="row" spacing={2} sx={{ alignItems: 'center', mb: 2 }}>
        {/* プロフィール画面から履歴を置き換えて来ているので、戻るときも置き換える */}
        <Button
          size="small"
          onClick={() => navigate(`/users/${user?.username}`, { replace: true })}
          sx={{ ml: -0.5 }}
        >
          ← 戻る
        </Button>
        <Typography component="h1" sx={{ fontWeight: 700 }}>
          プロフィール編集
        </Typography>
      </Stack>
      {me && <ProfileForm me={me} />}
      {error && <LoadError message={error} onReload={reload} />}
      {!me && !error && (
        <Box sx={{ textAlign: 'center', py: 4 }}>
          <CircularProgress size={32} aria-label="読み込み中" />
        </Box>
      )}
    </Card>
  );
}

function ProfileForm({ me }: { me: UserResponse }) {
  const { updateUser } = useAuth();
  const navigate = useNavigate();
  const [displayName, setDisplayName] = useState(me.displayName);
  const [username, setUsername] = useState(me.username);
  const [bio, setBio] = useState(me.bio ?? '');
  const [icon, setIcon] = useState<File | null>(null);
  const [iconError, setIconError] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const fileInput = useRef<HTMLInputElement>(null);
  const iconUrl = useObjectUrl(icon);

  const displayNameError = validateDisplayName(displayName.trim());
  const usernameError = validateUsername(username.trim());
  const bioError = validateBio(bio);
  const remaining = MAX_BIO - charCount(bio);

  const handleIconChange = (event: ChangeEvent<HTMLInputElement>) => {
    const selected = event.target.files?.[0];
    // 同じファイルをもう一度選んでも、変更として受け取れるようにする
    event.target.value = '';
    if (!selected) return;
    const message = validateImage(selected);
    setIconError(message);
    if (!message) setIcon(selected);
  };

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setError('');
    if (displayNameError || usernameError || bioError) return;

    setSubmitting(true);
    try {
      const profile = await updateProfile({ displayName: displayName.trim(), username: username.trim(), bio, icon });
      updateUser(profile);
      navigate(`/users/${profile.username}`, { replace: true });
    } catch (e) {
      setError(getErrorMessage(e));
      setSubmitting(false);
    }
  };

  return (
    <Stack component="form" noValidate onSubmit={handleSubmit} spacing={2.5}>
      {error && <Alert severity="error">{error}</Alert>}
      <Box>
        <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
          アイコン画像
        </Typography>
        <Stack direction="row" spacing={2} sx={{ alignItems: 'center' }}>
          <UserAvatar user={{ ...me, iconImageUrl: iconUrl ?? me.iconImageUrl }} size={80} />
          <Button variant="outlined" disabled={submitting} onClick={() => fileInput.current?.click()}>
            変更する
          </Button>
          <input
            ref={fileInput}
            type="file"
            name="icon"
            accept={IMAGE_TYPES.join(',')}
            hidden
            onChange={handleIconChange}
          />
        </Stack>
        {iconError && <FormHelperText error>{iconError}</FormHelperText>}
      </Box>
      <TextField
        label="表示名"
        value={displayName}
        onChange={(e) => setDisplayName(e.target.value)}
        error={displayNameError !== ''}
        helperText={displayNameError}
      />
      <TextField
        label="ユーザー名"
        value={username}
        onChange={(e) => setUsername(e.target.value)}
        error={usernameError !== ''}
        helperText={usernameError}
      />
      <Box>
        <TextField
          fullWidth
          multiline
          minRows={3}
          label="自己紹介"
          value={bio}
          onChange={(e) => setBio(e.target.value)}
          error={bioError !== ''}
        />
        <Stack direction="row" spacing={2} sx={{ justifyContent: 'space-between', mt: 0.5 }}>
          <FormHelperText error>{bioError}</FormHelperText>
          <Typography variant="body2" color={remaining < 0 ? 'error' : 'text.secondary'} sx={{ flexShrink: 0 }}>
            残り {remaining}文字
          </Typography>
        </Stack>
      </Box>
      <Button type="submit" variant="contained" disabled={submitting} sx={{ alignSelf: 'flex-start' }}>
        保存する
      </Button>
    </Stack>
  );
}
