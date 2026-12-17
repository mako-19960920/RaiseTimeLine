/**
 * 入力チェック。どの関数も、問題が無ければ空の文字列を返す。
 * 決まりと文言は、機能定義書（docs/features/）の「4. バリデーションルール」「5. エラーケース」のとおり。
 * - ユーザー登録：authentication.md。バックエンドの RegisterRequest.java と同じ決まり（重複しているかどうかは、API だけが確かめられる）
 * - 投稿：post.md。バックエンドの PostRequest.java と同じ決まり（画像の中身が本当に JPG・PNG かは、API が確かめる）
 * - コメント・返信：comment.md。バックエンドの CommentRequest.java と同じ決まり
 * - プロフィール編集：profile.md。バックエンドの ProfileRequest.java と同じ決まり
 */
const MAX_EMAIL = 255;
const MIN_PASSWORD = 8;
/** パスワードの長さの上限（バイト）。半角は1文字1バイト、全角は1文字3バイトと数える */
const MAX_PASSWORD_BYTES = 72;
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const USERNAME_PATTERN = /^[A-Za-z0-9_]{2,30}$/;
export const MAX_POST_CONTENT = 280;
export const MAX_COMMENT = 280;
const MAX_DISPLAY_NAME = 50;
export const MAX_BIO = 160;
/** 画像の大きさの上限（5MB） */
const MAX_IMAGE_BYTES = 5 * 1024 * 1024;
export const IMAGE_TYPES = ['image/jpeg', 'image/png'];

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

/** 文字数。絵文字も1文字と数える（length だと、絵文字が2文字以上になることがあるため） */
export function charCount(value: string): number {
  return [...value].length;
}

export function validatePostContent(value: string): string {
  if (value.trim() === '') return '投稿テキストを入力してください';
  if (charCount(value) > MAX_POST_CONTENT) return `投稿テキストは${MAX_POST_CONTENT}文字以内で入力してください`;
  return '';
}

export function validateComment(value: string): string {
  if (value.trim() === '') return 'コメントを入力してください';
  if (charCount(value) > MAX_COMMENT) return `コメントは${MAX_COMMENT}文字以内で入力してください`;
  return '';
}

export function validateDisplayName(value: string): string {
  if (value === '') return '表示名を入力してください';
  if (charCount(value) > MAX_DISPLAY_NAME) return `表示名は${MAX_DISPLAY_NAME}文字以内で入力してください`;
  return '';
}

export function validateBio(value: string): string {
  if (charCount(value) > MAX_BIO) return `自己紹介文は${MAX_BIO}文字以内で入力してください`;
  return '';
}

export function validateImage(file: File): string {
  if (!IMAGE_TYPES.includes(file.type)) return 'JPG・PNG形式の画像を選択してください';
  if (file.size > MAX_IMAGE_BYTES) return '画像は5MB以下にしてください';
  return '';
}
