package com.raisetimeline.auth.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.yml の app.jwt の設定。
 *
 * @param secret 署名の鍵（環境変数 JWT_SECRET から。コードと Git には書かない）
 * @param expiration 有効期限（24時間）
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret, Duration expiration) {
}
