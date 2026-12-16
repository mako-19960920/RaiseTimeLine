package com.raisetimeline.auth.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;

/**
 * Cookie の Secure の切り替えのテスト（ほかの設定は RefreshTokenApiTest で確かめる）。
 */
class RefreshTokenCookieTest {

	@Test
	void AWSで動かすときの設定ならHTTPSのときだけ送るCookieになる() {
		var cookie = new RefreshTokenCookie(new RefreshTokenProperties(Duration.ofDays(7), true));

		assertThat(cookie.create("token").isSecure()).isTrue();
		assertThat(cookie.clear().isSecure()).isTrue();
	}
}
