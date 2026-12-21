package com.raisetimeline.auth.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.raisetimeline.entity.User;

/**
 * アクセストークン（JWT）を作る・確かめる処理のテスト（docs/features/authentication.md の 2.2・2.4）。
 * 時計を止めて、有効期限の15分の前と後を確かめる。
 */
class JwtTokenProviderTest {

	/** テスト専用の仮の鍵（本物の秘密ではない） */
	private static final String SECRET = "test-only-secret-key-0123456789abcdef";
	private static final Duration EXPIRATION = Duration.ofMinutes(15);
	private static final Instant NOW = Instant.parse("2026-12-21T01:00:00Z");

	private User taro;

	@BeforeEach
	void setUp() {
		taro = new User();
		taro.setId(1L);
		taro.setEmail("taro@example.com");
	}

	@Test
	void 作ったトークンからユーザーのIDを読める() {
		JwtTokenProvider provider = provider(SECRET, NOW);

		assertThat(provider.getUserId(provider.createToken(taro))).contains(1L);
	}

	@Test
	void 有効期限の15分より前なら使え過ぎると使えない() {
		String token = provider(SECRET, NOW).createToken(taro);

		assertThat(provider(SECRET, NOW.plus(EXPIRATION).minusSeconds(1)).getUserId(token)).contains(1L);
		assertThat(provider(SECRET, NOW.plus(EXPIRATION).plusSeconds(1)).getUserId(token)).isEmpty();
	}

	@Test
	void ちがう鍵で署名したトークンは使えない() {
		String forged = provider("another-" + SECRET, NOW).createToken(taro);

		assertThat(provider(SECRET, NOW).getUserId(forged)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "abc", "a.b.c" })
	void 形が壊れたトークンは使えない(String broken) {
		assertThat(provider(SECRET, NOW).getUserId(broken)).isEmpty();
	}

	/** .env に JWT_SECRET が無いと、環境変数に置きかわらず、"${JWT_SECRET}" という文字のまま届くことがある */
	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", " ", "${JWT_SECRET}" })
	void 鍵が無ければ起動を止める(String secret) {
		assertThatThrownBy(() -> provider(secret, NOW))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("JWT_SECRET がありません");
	}

	@Test
	void 鍵は32バイトから使え31バイトなら起動を止める() {
		assertThatCode(() -> provider("a".repeat(32), NOW)).doesNotThrowAnyException();

		assertThatThrownBy(() -> provider("a".repeat(31), NOW))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("JWT_SECRET が短すぎます");
	}

	private static JwtTokenProvider provider(String secret, Instant now) {
		return new JwtTokenProvider(new JwtProperties(secret, EXPIRATION), Clock.fixed(now, ZoneOffset.UTC));
	}
}
