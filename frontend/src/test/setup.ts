/**
 * テストの準備。Vitest が、テストのファイルごとに、最初に読み込む（vite.config.ts の test.setupFiles）。
 */
// toBeInTheDocument など、画面を確かめるための書き方を使えるようにする
import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach } from 'vitest';

/**
 * ログインやトークンの更新を1つずつ順番に行う鍵（Web Locks。utils/sessionLock.ts で使う）は、jsdom に無い。
 * そこで、前の処理が終わってから次を始めるだけの、簡単な代わりを用意する。別のタブとの順番は、ここでは確かめられない。
 */
let lastTask: Promise<unknown> = Promise.resolve();
Object.defineProperty(navigator, 'locks', {
  value: {
    request: (_name: string, task: () => Promise<unknown>) => {
      const result = lastTask.then(task);
      lastTask = result.catch(() => undefined);
      return result;
    },
  },
});

// 前のテストの画面とログインの状態が、次のテストに残らないようにする
afterEach(() => {
  cleanup();
  localStorage.clear();
});
