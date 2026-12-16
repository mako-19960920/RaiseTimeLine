/**
 * ユーザー登録の入力チェック。
 * 決まりと文言は docs/features/authentication.md の「4. バリデーションルール」「5. エラーケース」のとおり。
 * バックエンドの RegisterRequest.java と同じ決まりにする（重複しているかどうかは、API だけが確かめられる）。
 * どの関数も、問題が無ければ空の文字列を返す。
 */
const MAX_EMAIL = 255;
const MIN_PASSWORD = 8;
/** パスワードの長さの上限（バイト）。半角は1文字1バイト、全角は1文字3バイトと数える */
const MAX_PASSWORD_BYTES = 72;
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const USERNAME_PATTERN = /^[A-Za-z0-9_]{2,30}$/;

export function validateEmail(value: string): string {
  if (value === '') return 'メールアドレスを入力してください';
  if (value.length > MAX_EMAIL) return `メールアドレスは${MAX_EMAIL}文字以内で入力してください`;
  if (!EMAIL_PATTERN.test(value)) return '正しいメールアドレスを入力してください';
  return '';
}

export function validatePassword(value: string): string {
  if (value.trim() === '') return 'パスワードを入力してください';
  if (value.length < MIN_PASSWORD) return `パスワードは${MIN_PASSWORD}文字以上で入力してください`;
  if (new TextEncoder().encode(value).length > MAX_PASSWORD_BYTES) {
    return `パスワードは${MAX_PASSWORD_BYTES}文字以内で入力してください`;
  }
  if (!/[A-Za-z]/.test(value) || !/[0-9]/.test(value)) return 'パスワードは英数字を含めて入力してください';
  return '';
}

export function validatePasswordConfirm(value: string, password: string): string {
  if (value.trim() === '') return 'パスワード確認を入力してください';
  if (value !== password) return 'パスワードが一致しません';
  return '';
}

export function validateUsername(value: string): string {
  if (value === '') return 'ユーザー名を入力してください';
  if (!USERNAME_PATTERN.test(value)) return 'ユーザー名は2〜30文字の英数字・アンダースコアで入力してください';
  return '';
}
