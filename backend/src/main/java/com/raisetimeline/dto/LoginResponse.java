package com.raisetimeline.dto;

/**
 * ログインの応答。画面は token をブラウザ（localStorage）に保存し、そのあとの API に
 * 「Authorization: Bearer トークン」を付けて送る。
 */
public record LoginResponse(String token, Long userId, String username, String displayName) {
}
