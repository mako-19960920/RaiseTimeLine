package com.raisetimeline.auth.dto;

/**
 * ログインの応答。画面は token をブラウザ（localStorage）に保存し、そのあとの API に
 * 「Authorization: Bearer トークン」を付けて送る。
 */
public record AuthResponse(String token, Long userId, String username, String displayName) {
}
