package com.raisetimeline.auth.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.yml の app.refresh-token の設定。
 *
 * @param expiration 有効期限（7日）
 * @param cookieSecure Cookie を HTTPS のときだけ送るか（開発中は http なので false、AWS では true）
 */
@ConfigurationProperties(prefix = "app.refresh-token")
public record RefreshTokenProperties(Duration expiration, boolean cookieSecure) {
}
