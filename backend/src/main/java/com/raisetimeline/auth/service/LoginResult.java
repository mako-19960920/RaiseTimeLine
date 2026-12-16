package com.raisetimeline.auth.service;

import com.raisetimeline.auth.dto.AuthResponse;

/**
 * ログインとトークンの更新の結果。
 * リフレッシュトークンは JSON では返さず Cookie に入れるので、応答の本体（AuthResponse）と分けて持つ。
 */
public record LoginResult(AuthResponse response, String refreshToken) {
}
