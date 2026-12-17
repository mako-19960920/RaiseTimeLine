import { useState } from 'react';
import type { FormEvent } from 'react';
import { Link as RouterLink, useLocation } from 'react-router';

import Alert from '@mui/material/Alert';
import Button from '@mui/material/Button';
import Link from '@mui/material/Link';
import Stack from '@mui/material/Stack';
import TextField from '@mui/material/TextField';

import { getErrorMessage } from '@/api/axios';
import AuthCard from '@/components/AuthCard';
import { useAuth } from '@/contexts/AuthContext';

/** ユーザー登録画面から受け取るもの */
export type LoginPageState = {
  notice: string;
  email: string;
};

/** ログイン画面（画面設計書 2.3） */
export default function LoginPage() {
  const { login } = useAuth();
  const state = useLocation().state as LoginPageState | null;

  const [email, setEmail] = useState(state?.email ?? '');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    if (email.trim() === '') {
      setError('メールアドレスを入力してください');
      return;
    }
    if (password.trim() === '') {
      setError('パスワードを入力してください');
      return;
    }

    setError('');
    setSubmitting(true);
    try {
      // 成功すると user が入り、GuestRoute がタイムラインへ移す
      await login({ email: email.trim(), password });
    } catch (e) {
      setError(getErrorMessage(e));
      setSubmitting(false);
    }
  };

  return (
    <AuthCard>
      <Stack component="form" noValidate onSubmit={handleSubmit} spacing={2.5}>
        {error ? (
          <Alert severity="error">{error}</Alert>
        ) : (
          state?.notice && <Alert severity="success">{state.notice}</Alert>
        )}
        <TextField
          label="メールアドレス"
          type="email"
          autoComplete="email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
        />
        <TextField
          label="パスワード"
          type="password"
          autoComplete="current-password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
        />
        <Button type="submit" variant="contained" size="large" disabled={submitting}>
          ログイン
        </Button>
        <Link component={RouterLink} to="/register" align="center">
          新規登録はこちら →
        </Link>
      </Stack>
    </AuthCard>
  );
}
