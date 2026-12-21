import { describe, expect, it } from 'vitest';

import {
  charCount,
  validateBio,
  validateComment,
  validateDisplayName,
  validateEmail,
  validateImage,
  validatePassword,
  validatePasswordConfirm,
  validatePostContent,
  validateUsername,
} from '@/utils/validation';

/**
 * 入力チェックのテスト。正しい値と文言は、機能定義書（docs/features/）の「4. バリデーションルール」「5. エラーケース」のとおり。
 * 問題が無いときは、空の文字列が返る。
 */
const OK = '';
const MB = 1024 * 1024;

describe('メールアドレス', () => {
  // '@example.com' は12文字
  it.each([
    ['ふつうのメールアドレス', 'taro@example.com', OK],
    ['ちょうど255文字', `${'a'.repeat(243)}@example.com`, OK],
    ['256文字', `${'a'.repeat(244)}@example.com`, 'メールアドレスは255文字以内で入力してください'],
    ['未入力', '', 'メールアドレスを入力してください'],
    ['@ が無い', 'taro.example.com', '正しいメールアドレスを入力してください'],
    ['@ の前が無い', '@example.com', '正しいメールアドレスを入力してください'],
    ['ドメインに . が無い', 'taro@example', '正しいメールアドレスを入力してください'],
    ['途中に空白がある', 'ta ro@example.com', '正しいメールアドレスを入力してください'],
  ])('%s', (_, value, expected) => {
    expect(validateEmail(value)).toBe(expected);
  });
});

describe('パスワード', () => {
  it.each([
    ['ちょうど8文字', 'passwor1', OK],
    ['7文字', 'passwo1', 'パスワードは8文字以上で入力してください'],
    ['ちょうど72文字', `${'a'.repeat(71)}1`, OK],
    ['73文字', `${'a'.repeat(72)}1`, 'パスワードは72文字以内で入力してください'],
    // 全角は1文字を3文字分と数える。23文字 × 3 + 半角3文字 = 72、24文字 × 3 + 半角2文字 = 74
    ['全角を含めてちょうど72文字分', `${'あ'.repeat(23)}aa1`, OK],
    ['全角を含めて74文字分', `${'あ'.repeat(24)}a1`, 'パスワードは72文字以内で入力してください'],
    ['未入力', '', 'パスワードを入力してください'],
    ['空白だけ', '        ', 'パスワードを入力してください'],
    ['数字が無い', 'password', 'パスワードは英数字を含めて入力してください'],
    ['英字が無い', '12345678', 'パスワードは英数字を含めて入力してください'],
  ])('%s', (_, value, expected) => {
    expect(validatePassword(value)).toBe(expected);
  });
});

describe('パスワード確認', () => {
  it.each([
    ['パスワードと同じ', 'password1', OK],
    ['パスワードと違う', 'password2', 'パスワードが一致しません'],
    ['大文字と小文字が違う', 'Password1', 'パスワードが一致しません'],
    ['未入力', '', 'パスワード確認を入力してください'],
  ])('%s', (_, value, expected) => {
    expect(validatePasswordConfirm(value, 'password1')).toBe(expected);
  });
});

describe('ユーザー名', () => {
  const FORMAT_ERROR = 'ユーザー名は2〜30文字の英数字・アンダースコアで入力してください';

  it.each([
    ['英数字とアンダースコア', 'Taro_1', OK],
    ['ちょうど2文字', 'ab', OK],
    ['1文字', 'a', FORMAT_ERROR],
    ['ちょうど30文字', 'a'.repeat(30), OK],
    ['31文字', 'a'.repeat(31), FORMAT_ERROR],
    ['ひらがな', 'たろう', FORMAT_ERROR],
    ['使えない記号', 'taro-1', FORMAT_ERROR],
    ['未入力', '', 'ユーザー名を入力してください'],
  ])('%s', (_, value, expected) => {
    expect(validateUsername(value)).toBe(expected);
  });
});

describe('文字数', () => {
  it('絵文字も1文字と数える', () => {
    // JavaScript の length では、この絵文字は2文字になる
    expect('😀'.length).toBe(2);
    expect(charCount('あa😀')).toBe(3);
  });
});

// 投稿とコメントは、決まりが同じで、文言だけが違う
describe.each([
  {
    name: '投稿テキスト',
    validate: validatePostContent,
    empty: '投稿テキストを入力してください',
    tooLong: '投稿テキストは280文字以内で入力してください',
  },
  {
    name: 'コメント',
    validate: validateComment,
    empty: 'コメントを入力してください',
    tooLong: 'コメントは280文字以内で入力してください',
  },
])('$name', ({ validate, empty, tooLong }) => {
  it('1文字から280文字まで入力できる', () => {
    expect(validate('あ')).toBe(OK);
    expect(validate('あ'.repeat(280))).toBe(OK);
    expect(validate('😀'.repeat(280))).toBe(OK);
  });

  it('281文字ならエラーになる', () => {
    expect(validate('あ'.repeat(281))).toBe(tooLong);
    expect(validate('😀'.repeat(281))).toBe(tooLong);
  });

  it.each([
    ['未入力', ''],
    ['空白だけ', ' 　'],
    ['改行だけ', '\n\n'],
  ])('%sならエラーになる', (_, value) => {
    expect(validate(value)).toBe(empty);
  });
});

describe('表示名', () => {
  it.each([
    ['1文字', '太', OK],
    ['ちょうど50文字', 'あ'.repeat(50), OK],
    ['51文字', 'あ'.repeat(51), '表示名は50文字以内で入力してください'],
    ['未入力', '', '表示名を入力してください'],
  ])('%s', (_, value, expected) => {
    expect(validateDisplayName(value)).toBe(expected);
  });
});

describe('自己紹介文', () => {
  it.each([
    ['未入力（書かなくてもよい）', '', OK],
    ['ちょうど160文字', 'あ'.repeat(160), OK],
    ['161文字', 'あ'.repeat(161), '自己紹介文は160文字以内で入力してください'],
  ])('%s', (_, value, expected) => {
    expect(validateBio(value)).toBe(expected);
  });
});

describe('画像', () => {
  const file = (type: string, size: number) => new File([new Uint8Array(size)], 'image', { type });

  it.each([
    ['JPG', 'image/jpeg', 1, OK],
    ['PNG', 'image/png', 1, OK],
    ['GIF', 'image/gif', 1, 'JPG・PNG形式の画像を選択してください'],
    ['画像ではないファイル', 'text/plain', 1, 'JPG・PNG形式の画像を選択してください'],
    ['ちょうど5MB', 'image/png', 5 * MB, OK],
    ['5MBを1バイト超える', 'image/png', 5 * MB + 1, '画像は5MB以下にしてください'],
  ])('%s', (_, type, size, expected) => {
    expect(validateImage(file(type, size))).toBe(expected);
  });
});
