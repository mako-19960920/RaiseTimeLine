import { useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import { Link as RouterLink, useNavigate } from 'react-router';

import Alert from '@mui/material/Alert';
import Button from '@mui/material/Button';
import Link from '@mui/material/Link';
import Stack from '@mui/material/Stack';
import TextField from '@mui/material/TextField';

import { register } from '@/api/auth';
import type { RegisterRequest } from '@/api/auth';
import { getErrorMessage } from '@/api/axios';
import AuthCard from '@/components/AuthCard';
import type { LoginPageState } from '@/pages/LoginPage';
import { validateEmail, validatePassword, validatePasswordConfirm, validateUsername } from '@/utils/validation';

type FieldName = keyof RegisterRequest;

/** 入力欄（上から表示する順） */
const FIELDS: { name: FieldName; label: string; type: string; autoComplete: string }[] = [
  { name: 'email', label: 'メールアドレス', type: 'email', autoComplete: 'email' },
  { name: 'password', label: 'パスワード', type: 'password', autoComplete: 'new-password' },
  { name: 'passwordConfirm', label: 'パスワード確認', type: 'password', autoComplete: 'new-password' },
  { name: 'username', label: 'ユーザー名', type: 'text', autoComplete: 'username' },
];

const EMPTY: RegisterRequest = { email: '', password: '', passwordConfirm: '', username: '' };
const NONE_TOUCHED: Record<FieldName, boolean> = {
  email: false,
  password: false,
  passwordConfirm: false,
  username: false,
};
const ALL_TOUCHED: Record<FieldName, boolean> = {
  email: true,
  password: true,
  passwordConfirm: true,
  username: true,
};

/** ユーザー登録画面（画面設計書 2.2） */
export default function RegisterPage() {
  const navigate = useNavigate();
  const [values, setValues] = useState(EMPTY);
  // 入力を始めた欄。まだ触っていない欄には、エラーを出さない
  const [touched, setTouched] = useState(NONE_TOUCHED);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  // リアルタイムバリデーション：入力が変わるたびに、全部の欄を確かめ直す
  const fieldErrors: Record<FieldName, string> = {
    email: validateEmail(values.email.trim()),
    password: validatePassword(values.password),
    passwordConfirm: validatePasswordConfirm(values.passwordConfirm, values.password),
    username: validateUsername(values.username.trim()),
  };

  const handleChange = (name: FieldName) => (event: ChangeEvent<HTMLInputElement>) => {
    setValues({ ...values, [name]: event.target.value });
    setTouched({ ...touched, [name]: true });
  };

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setTouched(ALL_TOUCHED);
    setError('');
    if (Object.values(fieldErrors).some((message) => message !== '')) return;

    const email = values.email.trim();
    setSubmitting(true);
    try {
      await register({ ...values, email, username: values.username.trim() });
      const state: LoginPageState = { notice: '登録が完了しました。ログインしてください。', email };
      navigate('/login', { state });
    } catch (e) {
      // メールアドレス・ユーザー名の重複（409）なども、API の message をそのまま表示する
      setError(getErrorMessage(e));
      setSubmitting(false);
    }
  };

  return (
    <AuthCard>
      <Stack component="form" noValidate onSubmit={handleSubmit} spacing={2.5}>
        {error && <Alert severity="error">{error}</Alert>}
        {FIELDS.map(({ name, label, type, autoComplete }) => {
          const message = touched[name] ? fieldErrors[name] : '';
          return (
            <TextField
              key={name}
              label={label}
              type={type}
              autoComplete={autoComplete}
              value={values[name]}
              onChange={handleChange(name)}
              error={message !== ''}
              helperText={message}
            />
          );
        })}
        <Button type="submit" variant="contained" size="large" disabled={submitting}>
          登録する
        </Button>
        <Link component={RouterLink} to="/login" align="center">
          ログインはこちら →
        </Link>
      </Stack>
    </AuthCard>
  );
}
