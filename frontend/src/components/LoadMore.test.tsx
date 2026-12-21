import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';

import LoadMore from '@/components/LoadMore';

/** フォロー/フォロワー一覧とユーザー検索の、一覧の下に出す4つの表示のテスト（要件定義書の「もっと見る」） */
describe('LoadMore', () => {
  it('続きがあれば「もっと見る」を出し、押すと続きを読む', async () => {
    const onLoad = vi.fn();
    render(<LoadMore loading={false} error="" hasMore onLoad={onLoad} />);

    await userEvent.click(screen.getByRole('button', { name: 'もっと見る' }));

    expect(onLoad).toHaveBeenCalledTimes(1);
  });

  it('読み込み中は、読み込み中の印だけを出し、ボタンは出さない', () => {
    render(<LoadMore loading error="" hasMore onLoad={vi.fn()} />);

    expect(screen.getByRole('progressbar', { name: '読み込み中' })).toBeInTheDocument();
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });

  it('失敗したら、エラーの文と「再読み込み」を出し、押すともう一度読む', async () => {
    const onLoad = vi.fn();
    render(<LoadMore loading={false} error="読み込めませんでした" hasMore onLoad={onLoad} />);
    expect(screen.getByRole('alert')).toHaveTextContent('読み込めませんでした');
    expect(screen.queryByRole('button', { name: 'もっと見る' })).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: '再読み込み' }));

    expect(onLoad).toHaveBeenCalledTimes(1);
  });

  it('続きが無ければ、何も出さない', () => {
    const { container } = render(<LoadMore loading={false} error="" hasMore={false} onLoad={vi.fn()} />);

    expect(container).toBeEmptyDOMElement();
  });
});
