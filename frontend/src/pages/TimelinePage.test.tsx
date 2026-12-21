import { act, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import type { Post, PostPage } from '@/api/posts';
import TimelinePage from '@/pages/TimelinePage';
import { fakeApi } from '@/test/fakeApi';
import type { Reply, SentRequest } from '@/test/fakeApi';
import { loginAs, renderPage } from '@/test/renderPage';
import { HANAKO, makePost, makePosts, TARO } from '@/test/samples';

/**
 * タイムライン画面のテスト（タイムライン機能定義書 2.3・5章）。
 * 無限スクロールと、新しい投稿のお知らせ（hooks/useTimeline.ts）も、画面を通して確かめる。
 */
const ALL = 'GET /api/timeline/all';
const FOLLOWING = 'GET /api/timeline/following';
const NEW_COUNT = 'GET /api/posts/new-count';

/** API の応答。テストごとに変える。書いていないものは、つながらない */
let replies: Record<string, Reply | Promise<Reply>>;
let sent: SentRequest[];

/** 見張っている目印に「画面に入った」と知らせる関数。無限スクロールの目印を見張っていなければ、空 */
let watching: Set<() => void>;

/** 目印が画面に入ったかを見張る部品の偽物。jsdom には画面の位置が無いので、入ったことをテストから知らせる */
class FakeIntersectionObserver {
  private readonly enter: () => void;

  constructor(callback: IntersectionObserverCallback) {
    const entries = [{ isIntersecting: true }] as IntersectionObserverEntry[];
    this.enter = () => callback(entries, this as unknown as IntersectionObserver);
  }

  observe() {
    watching.add(this.enter);
  }

  disconnect() {
    watching.delete(this.enter);
  }
}

beforeEach(() => {
  // 30秒を本当に待たずに済むよう、時計を偽物にする
  vi.useFakeTimers();
  vi.stubGlobal('IntersectionObserver', FakeIntersectionObserver);
  vi.spyOn(window, 'scrollTo').mockImplementation(() => undefined);
  watching = new Set();
  replies = {};
  sent = fakeApi((request) => replies[request.name] ?? 'つながらない');
  loginAs(TARO);
});

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

/** 時計を進める。0秒なら、届いた応答が画面に出るまで待つだけ */
async function pass(seconds = 0) {
  await act(() => vi.advanceTimersByTimeAsync(seconds * 1000));
}

async function open() {
  const view = renderPage(<TimelinePage />);
  await pass();
  return view;
}

/** 下までスクロールしたことにする（目印が画面に入る） */
async function scrollToBottom() {
  act(() => [...watching].forEach((enter) => enter()));
  await pass();
}

async function click(name: string, role = 'button') {
  fireEvent.click(screen.getByRole(role, { name }));
  await pass();
}

async function setVisibility(state: DocumentVisibilityState) {
  vi.spyOn(document, 'visibilityState', 'get').mockReturnValue(state);
  fireEvent(document, new Event('visibilitychange'));
  await pass();
}

function page(posts: Post[], hasMore = false): Reply {
  return { status: 200, data: { posts, hasMore } satisfies PostPage };
}

/** この名前で始まる API を呼んだ回数 */
function calls(name: string) {
  return sent.filter((request) => request.name.startsWith(name)).length;
}

function articles() {
  return screen.queryAllByRole('article');
}

describe('一覧の表示', () => {
  it('編集・削除のボタンは、自分の投稿だけに出る', async () => {
    replies[ALL] = page([makePost(2, { user: HANAKO }), makePost(1, { user: TARO })]);

    await open();

    const [others, mine] = articles();
    expect(others).toHaveTextContent('@hanako');
    expect(within(others).queryByRole('button', { name: '編集' })).not.toBeInTheDocument();
    expect(within(others).queryByRole('button', { name: '削除' })).not.toBeInTheDocument();
    expect(mine).toHaveTextContent('@taro');
    expect(within(mine).getByRole('button', { name: '編集' })).toBeInTheDocument();
    expect(within(mine).getByRole('button', { name: '削除' })).toBeInTheDocument();
  });

  it('最初は「全体」で、タブを押すと「フォロー中」に変わる。投稿が無ければ、それぞれの文を出す', async () => {
    replies[ALL] = page([]);
    replies[FOLLOWING] = page([]);
    await open();
    expect(screen.getByText('まだ投稿がありません')).toBeInTheDocument();

    await click('フォロー中', 'tab');

    expect(
      screen.getByText('フォロー中のユーザーの投稿がありません。ユーザーをフォローしてみましょう'),
    ).toBeInTheDocument();
  });
});

describe('無限スクロール', () => {
  const MORE = `${ALL}?beforeId=21`;

  beforeEach(() => {
    replies[ALL] = page(makePosts(40, 21), true);
    replies[MORE] = page(makePosts(20, 1), false);
  });

  it('下までスクロールすると、続きの20件を自動で読んで下に足し、全部読んだら止まる', async () => {
    await open();
    expect(articles()).toHaveLength(20);
    expect(calls(MORE)).toBe(0);

    await scrollToBottom();
    expect(articles()).toHaveLength(40);
    expect(articles()[20]).toHaveTextContent('投稿20');

    await scrollToBottom();
    expect(calls(ALL)).toBe(2);
  });

  it('続きを読んでいる間にもう一度スクロールしても、重ねて読まない', async () => {
    replies[MORE] = new Promise(() => undefined);
    await open();

    await scrollToBottom();
    await scrollToBottom();

    expect(calls(MORE)).toBe(1);
    expect(screen.getByRole('progressbar', { name: '読み込み中' })).toBeInTheDocument();
  });

  it('続きの読み込みに失敗したら、自動ではやり直さず、「再読み込み」で同じ続きを読む', async () => {
    replies[MORE] = 'つながらない';
    await open();
    await scrollToBottom();
    expect(screen.getByRole('alert')).toHaveTextContent('投稿の読み込みに失敗しました。再度お試しください');
    await scrollToBottom();
    expect(calls(MORE)).toBe(1);

    replies[MORE] = page(makePosts(20, 1), false);
    await click('再読み込み');

    expect(articles()).toHaveLength(40);
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });
});

describe('新しい投稿のお知らせ', () => {
  const FIRST = makePost(1, { createdAt: '2026-12-21T12:00:00' });
  const NEWER = makePost(2, { createdAt: '2026-12-21T12:05:00' });
  /** 画面に出ている一番新しい投稿（FIRST）より後の数を聞く API */
  const AFTER_FIRST = `${NEW_COUNT}?since=${FIRST.createdAt}&tab=all`;
  const THREE: Reply = { status: 200, data: { count: 3 } };
  const NOTICE = '3件の新しい投稿があります';

  beforeEach(() => {
    replies[ALL] = page([FIRST]);
    replies[AFTER_FIRST] = THREE;
  });

  it('30秒ごとに、一番新しい投稿より後の数を確かめて知らせる。一覧はまだ変えない', async () => {
    await open();
    await pass(29);
    expect(calls(NEW_COUNT)).toBe(0);

    await pass(1);
    expect(calls(AFTER_FIRST)).toBe(1);
    expect(screen.getByRole('button', { name: NOTICE })).toBeInTheDocument();
    expect(calls(ALL)).toBe(1);

    await pass(30);
    expect(calls(AFTER_FIRST)).toBe(2);
  });

  it('新しい投稿が0件なら、何も出さない', async () => {
    replies[AFTER_FIRST] = { status: 200, data: { count: 0 } };
    await open();

    await pass(30);

    expect(calls(AFTER_FIRST)).toBe(1);
    expect(screen.queryByText(/新しい投稿があります/)).not.toBeInTheDocument();
  });

  it('お知らせを押すと、最新を読み直して一番上に戻り、お知らせは消える', async () => {
    await open();
    await pass(30);

    replies[ALL] = page([NEWER, FIRST]);
    await click(NOTICE);

    expect(articles()).toHaveLength(2);
    expect(articles()[0]).toHaveTextContent('投稿2');
    expect(window.scrollTo).toHaveBeenCalledWith(0, 0);
    expect(screen.queryByText(/新しい投稿があります/)).not.toBeInTheDocument();
  });

  it('「フォロー中」では、フォロー中の新しい投稿だけを数える', async () => {
    replies[FOLLOWING] = page([FIRST]);
    await open();
    await click('フォロー中', 'tab');

    await pass(30);

    expect(calls(NEW_COUNT)).toBe(1);
    expect(calls(`${NEW_COUNT}?since=${FIRST.createdAt}&tab=following`)).toBe(1);
  });

  it('画面が見えていない間は確かめず、見えるようになったら、すぐに確かめる', async () => {
    await open();
    await setVisibility('hidden');
    await pass(120);
    expect(calls(NEW_COUNT)).toBe(0);

    await setVisibility('visible');

    expect(calls(AFTER_FIRST)).toBe(1);
    expect(screen.getByRole('button', { name: NOTICE })).toBeInTheDocument();
  });

  it('確かめるのに失敗しても、エラーを出さず、次の回にまた確かめる', async () => {
    replies[AFTER_FIRST] = 'つながらない';
    await open();
    await pass(30);
    expect(calls(AFTER_FIRST)).toBe(1);
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();

    replies[AFTER_FIRST] = THREE;
    await pass(30);

    expect(screen.getByRole('button', { name: NOTICE })).toBeInTheDocument();
  });

  it('画面を離れたら、もう確かめない', async () => {
    const { unmount } = await open();
    unmount();

    await pass(120);

    expect(calls(NEW_COUNT)).toBe(0);
  });
});
