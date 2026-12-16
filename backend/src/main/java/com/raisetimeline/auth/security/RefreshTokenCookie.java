package com.raisetimeline.auth.security;

import java.time.Duration;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * リフレッシュトークンを入れる Cookie を作る。
 * - HttpOnly：画面の JavaScript から読めない（XSS があっても盗まれにくい）
 * - SameSite=Strict：ほかのサイトからのリクエストには付かない（CSRF を防ぐ）
 * - Path=/api/auth：認証の API にだけ送る
 * - Secure：HTTPS のときだけ送る（環境変数 COOKIE_SECURE で切り替える）
 */
@Component
public class RefreshTokenCookie {

	/** localhost の Cookie は、ポートが違っても共有される。TaskManagement などと混ざらないよう、アプリの名前を付ける */
	public static final String NAME = "raisetimeline_refresh_token";

	private static final String PATH = "/api/auth";

	private final RefreshTokenProperties properties;

	public RefreshTokenCookie(RefreshTokenProperties properties) {
		this.properties = properties;
	}

	/** トークンを入れた Cookie */
	public ResponseCookie create(String refreshToken) {
		return build(refreshToken, properties.expiration());
	}

	/** ブラウザに Cookie を消してもらうための、期限が 0 秒の Cookie */
	public ResponseCookie clear() {
		return build("", Duration.ZERO);
	}

	private ResponseCookie build(String value, Duration maxAge) {
		return ResponseCookie.from(NAME, value)
				.httpOnly(true)
				.secure(properties.cookieSecure())
				.sameSite("Strict")
				.path(PATH)
				.maxAge(maxAge)
				.build();
	}
}
