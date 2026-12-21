/**
 * テストの準備。Vitest が、テストのファイルごとに、最初に読み込む（vite.config.ts の test.setupFiles）。
 */
// toBeInTheDocument など、画面を確かめるための書き方を使えるようにする
import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach } from 'vitest';

// 前のテストの画面とログインの状態が、次のテストに残らないようにする
afterEach(() => {
  cleanup();
  localStorage.clear();
});
