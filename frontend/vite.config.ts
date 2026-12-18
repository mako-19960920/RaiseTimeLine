import { fileURLToPath } from 'node:url';

import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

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
    // 画面から /api（API）と /images（投稿の画像）を呼ぶと、API（Spring Boot）へ転送する。
    // ws: true で、タイムラインの WebSocket（/api/ws/timeline）も転送する
    proxy: {
      '/api': { target: 'http://localhost:8081', ws: true },
      '/images': 'http://localhost:8081',
    },
  },
});
