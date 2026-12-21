import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import type { Post } from '@/api/posts';
import PostFormModal from '@/components/PostFormModal';
import { fakeApi } from '@/test/fakeApi';
import type { Reply } from '@/test/fakeApi';
import { makePost } from '@/test/samples';

/** 投稿作成/編集モーダルのテスト（投稿機能定義書 2.1〜2.3・4章・5章、画面設計書 4.4） */
const SAVED = makePost(9, { content: '保存した投稿' });
const SAVED_REPLY: Reply = { status: 200, data: SAVED };

beforeEach(() => {
  // 選んだ画像を表示するための一時的な URL は、jsdom では作れないので、決めた文字を返す
  URL.createObjectURL = () => 'blob:preview';
  URL.revokeObjectURL = () => undefined;
});

/** モーダルを開く。post を渡すと編集になる。reply は、保存する API の応答 */
function open(post?: Post, reply: () => Reply | Promise<Reply> = () => SAVED_REPLY) {
  const sent = fakeApi(reply);
  const onSaved = vi.fn();
  render(<PostFormModal post={post} onSaved={onSaved} onClose={vi.fn()} />);
  return { sent, onSaved, input: screen.getByRole('textbox', { name: '投稿テキスト' }) };
}

/** 長い文は、1文字ずつ打つと遅いので、貼り付ける */
async function paste(input: HTMLElement, text: string) {
  await userEvent.click(input);
  await userEvent.paste(text);
}

/** 画像を選ぶ。ファイルを選ぶ欄は隠してあるので、直接さがす */
async function choose(file: File) {
  const fileInput = document.querySelector<HTMLInputElement>('input[type="file"]')!;
  // applyAccept: false は、「すべてのファイル」に切り替えて、画像でないものも選べるようにしたのと同じ
  await userEvent.setup({ applyAccept: false }).upload(fileInput, file);
}

function button(name: string) {
  return screen.getByRole('button', { name });
}

function preview() {
  return screen.queryByRole('img', { name: '添付画像のプレビュー' });
}

/** 送った FormData を、比べやすい形にする */
function formOf(body: unknown) {
  return Object.fromEntries((body as FormData).entries());
}

describe('新しい投稿', () => {
  it('入力して投稿すると、本文を送り、保存した投稿を渡す', async () => {
    const { sent, onSaved, input } = open();

    await userEvent.type(input, 'こんにちは');
    await userEvent.click(button('投稿する'));

    expect(sent.map((request) => request.name)).toEqual(['POST /api/posts']);
    expect(formOf(sent[0].body)).toEqual({ content: 'こんにちは' });
    expect(onSaved).toHaveBeenCalledWith(SAVED);
  });

  it('開いたときはエラーを出さず、未入力のまま投稿すると、エラーを出して送らない', async () => {
    const { sent } = open();
    expect(screen.queryByText('投稿テキストを入力してください')).not.toBeInTheDocument();
    expect(screen.getByText('残り 280文字')).toBeInTheDocument();

    await userEvent.click(button('投稿する'));

    expect(screen.getByText('投稿テキストを入力してください')).toBeInTheDocument();
    expect(sent).toEqual([]);
  });

  it('280文字なら送れる', async () => {
    const { sent, input } = open();

    await paste(input, 'あ'.repeat(280));
    expect(screen.getByText('残り 0文字')).toBeInTheDocument();
    await userEvent.click(button('投稿する'));

    expect(sent).toHaveLength(1);
  });

  it('281文字なら、超えた数とエラーを出し、送らない', async () => {
    const { sent, input } = open();

    await paste(input, 'あ'.repeat(281));
    expect(screen.getByText('残り -1文字')).toBeInTheDocument();
    expect(screen.getByText('投稿テキストは280文字以内で入力してください')).toBeInTheDocument();
    await userEvent.click(button('投稿する'));

    expect(sent).toEqual([]);
  });
});

describe('画像', () => {
  it('選ぶとプレビューが出て、投稿すると一緒に送る', async () => {
    const { sent, input } = open();
    expect(preview()).not.toBeInTheDocument();

    await userEvent.type(input, '画像つき');
    await choose(new File(['png'], 'a.png', { type: 'image/png' }));
    expect(preview()).toHaveAttribute('src', 'blob:preview');
    await userEvent.click(button('投稿する'));

    const form = formOf(sent[0].body);
    expect(form.content).toBe('画像つき');
    expect((form.image as File).name).toBe('a.png');
  });

  it.each<[string, File, string]>([
    ['JPG・PNG でなければ', new File(['gif'], 'a.gif', { type: 'image/gif' }), 'JPG・PNG形式の画像を選択してください'],
    [
      '5MB を超えていれば',
      new File([new Uint8Array(5 * 1024 * 1024 + 1)], 'a.png', { type: 'image/png' }),
      '画像は5MB以下にしてください',
    ],
  ])('%s、エラーを出して添付しない', async (_name, file, message) => {
    open();

    await choose(file);

    expect(screen.getByText(message)).toBeInTheDocument();
    expect(preview()).not.toBeInTheDocument();
  });
});

describe('編集', () => {
  const post = makePost(9, { content: '前の文', imageUrl: '/images/before.png' });

  it('前の文と画像が入っていて、文だけを変えて保存すると、画像は残す', async () => {
    const { sent, onSaved, input } = open(post);
    expect(input).toHaveValue('前の文');
    expect(preview()).toHaveAttribute('src', '/images/before.png');

    await userEvent.type(input, 'を直した');
    await userEvent.click(button('保存する'));

    expect(sent.map((request) => request.name)).toEqual(['PUT /api/posts/9']);
    expect(formOf(sent[0].body)).toEqual({ content: '前の文を直した' });
    expect(onSaved).toHaveBeenCalledWith(SAVED);
  });

  it('「画像を削除」を押して保存すると、画像を外すことを送る', async () => {
    const { sent } = open(post);

    await userEvent.click(button('画像を削除'));
    expect(preview()).not.toBeInTheDocument();
    await userEvent.click(button('保存する'));

    expect(formOf(sent[0].body)).toEqual({ content: '前の文', removeImage: 'true' });
  });
});

describe('送っている間と、失敗したとき', () => {
  it('送っている間は、投稿・画像・閉じるのボタンを押せない', async () => {
    let answer!: (reply: Reply) => void;
    const { onSaved, input } = open(undefined, () => new Promise((resolve) => (answer = resolve)));
    await userEvent.type(input, 'こんにちは');

    await userEvent.click(button('投稿する'));

    expect(button('投稿する')).toBeDisabled();
    expect(button('画像添付')).toBeDisabled();
    expect(button('閉じる')).toBeDisabled();
    await act(async () => answer(SAVED_REPLY));
    expect(onSaved).toHaveBeenCalledTimes(1);
  });

  it.each<[string, Reply, string]>([
    [
      'API がエラーの文を返したら、その文',
      { status: 404, data: { status: 404, message: '投稿が見つかりません' } },
      '投稿が見つかりません',
    ],
    ['サーバーにつながらなければ、投稿に失敗した文', 'つながらない', '投稿に失敗しました。再度お試しください'],
  ])('%sを出し、書いた文を残して、もう一度押せる', async (_name, reply, message) => {
    const { onSaved, input } = open(undefined, () => reply);
    await userEvent.type(input, 'こんにちは');

    await userEvent.click(button('投稿する'));

    expect(screen.getByRole('alert')).toHaveTextContent(message);
    expect(input).toHaveValue('こんにちは');
    expect(button('投稿する')).toBeEnabled();
    expect(onSaved).not.toHaveBeenCalled();
  });
});
