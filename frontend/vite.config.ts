import { fileURLToPath } from 'node:url';

import react from '@vitejs/plugin-react';
import { defineConfig } from 'vitest/config';

export default defineConfig({
  plugins: [react()],
  resolve: {
    // '@/api/auth' のように書くと、src/api/auth を指す（tsconfig.json の paths と同じにする）
    alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
  },
  server: {
    // ポートは固定（CLAUDE.md「8. サーバーのポート」）。使用中なら、別のポートにずれずにエラーで止まる
    port: 5174,
    strictPort: true,
    // 画面から /api（API）と /images（投稿の画像）を呼ぶと、API（Spring Boot）へ転送する
    proxy: { '/api': 'http://localhost:8081', '/images': 'http://localhost:8081' },
  },
  // テスト（npm test）のときだけ使う設定
  test: {
    // ブラウザの代わりに jsdom を使い、localStorage や画面の部品を Node.js の中で動かす
    environment: 'jsdom',
    // テストの前に読み込む準備のファイル
    setupFiles: './src/test/setup.ts',
  },
});
