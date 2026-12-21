import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { AxiosError } from 'axios';
import { useState } from 'react';
import { describe, expect, it, vi } from 'vitest';

import type { LikeState } from '@/api/likes';
import LikeButton from '@/components/LikeButton';
import { NoticeProvider } from '@/contexts/NoticeContext';

type Toggle = (liked: boolean) => Promise<LikeState>;

/** 親の画面の代わり。受け取った新しい状態を、ボタンに渡し直す */
function Parent({ first, onToggle }: { first: LikeState; onToggle: Toggle }) {
  const [state, setState] = useState(first);
  return <LikeButton {...state} onToggle={onToggle} onChange={setState} />;
}

function open(first: LikeState, onToggle: Toggle) {
  render(
    <NoticeProvider>
      <Parent first={first} onToggle={onToggle} />
    </NoticeProvider>,
  );
  return screen.getByRole('button');
}

/** いいねボタンのテスト（いいね機能定義書 2.1〜2.3）。API を呼ぶ関数（onToggle）を偽物にして渡す */
describe('LikeButton', () => {
  it('押すといいねし、いいね済みの表示と新しい数になる', async () => {
    const onToggle = vi.fn<Toggle>().mockResolvedValue({ likeCount: 4, liked: true });
    const button = open({ likeCount: 3, liked: false }, onToggle);
    expect(button).toHaveTextContent('いいね 3');
    expect(button).toHaveAttribute('aria-pressed', 'false');

    await userEvent.click(button);

    expect(onToggle.mock.calls).toEqual([[true]]);
    expect(button).toHaveTextContent('いいね 4');
    expect(button).toHaveAttribute('aria-pressed', 'true');
  });

  it('いいね済みのときに押すと、取り消す', async () => {
    const onToggle = vi.fn<Toggle>().mockResolvedValue({ likeCount: 3, liked: false });
    const button = open({ likeCount: 4, liked: true }, onToggle);

    await userEvent.click(button);

    expect(onToggle.mock.calls).toEqual([[false]]);
    expect(button).toHaveTextContent('いいね 3');
    expect(button).toHaveAttribute('aria-pressed', 'false');
  });

  it('返事を待つ間に連打しても1回だけ送り、返事が来たらまた押せる', async () => {
    let answer!: (state: LikeState) => void;
    const onToggle = vi.fn<Toggle>(() => new Promise((resolve) => (answer = resolve)));
    const button = open({ likeCount: 0, liked: false }, onToggle);

    await userEvent.tripleClick(button);
    expect(onToggle).toHaveBeenCalledTimes(1);

    await act(async () => answer({ likeCount: 1, liked: true }));
    await userEvent.click(button);
    expect(onToggle.mock.calls).toEqual([[true], [false]]);
  });

  it('失敗したら、数を変えずにエラーを知らせ、もう一度押せる', async () => {
    const onToggle = vi
      .fn<Toggle>()
      .mockRejectedValueOnce(new AxiosError('Network Error'))
      .mockResolvedValueOnce({ likeCount: 1, liked: true });
    const button = open({ likeCount: 0, liked: false }, onToggle);

    await userEvent.click(button);
    expect(screen.getByRole('alert')).toHaveTextContent(
      'サーバーに接続できませんでした。時間をおいてもう一度お試しください',
    );
    expect(button).toHaveTextContent('いいね 0');

    await userEvent.click(button);
    expect(button).toHaveTextContent('いいね 1');
  });
});
