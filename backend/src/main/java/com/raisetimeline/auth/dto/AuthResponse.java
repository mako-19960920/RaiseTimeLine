package com.raisetimeline.auth.dto;

/**
 * ログインとトークンの更新の応答。画面は accessToken をブラウザ（localStorage）に保存し、そのあとの API に
 * 「Authorization: Bearer トークン」を付けて送る。リフレッシュトークンはここには入れず、Cookie で返す。
 */
public record AuthResponse(String accessToken, Long userId, String username, String displayName) {
}
