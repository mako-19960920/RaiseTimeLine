package com.raisetimeline.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import com.raisetimeline.auth.repository.RefreshTokenMapper;
import com.raisetimeline.auth.security.RefreshTokenProperties;
import com.raisetimeline.entity.RefreshToken;

/**
 * リフレッシュトークンの発行と使用のテスト（docs/features/authentication.md の 2.2・2.4）。
 * DB を偽物（モック）に取り替え、時計を止めて、期限の境目を確かめる。
 */
class RefreshTokenServiceTest {

	private static final ZoneId ZONE = ZoneId.of("Asia/Tokyo");
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 21, 10, 0);

	private static final String TOKEN = "token";
	/** 上の TOKEN を SHA-256 でハッシュにした値。本体のコードを使わず、sha256sum コマンドで求めた */
	private static final String TOKEN_HASH = "3c469e9d6c5875d37a43f353d4f88e61fcf812c66eee3457465a40b0da4153e0";

	private final RefreshTokenMapper refreshTokenMapper = mock(RefreshTokenMapper.class);
	private final RefreshTokenService refreshTokenService = new RefreshTokenService(refreshTokenMapper,
			new RefreshTokenProperties(Duration.ofDays(7), false), Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));

	@Test
	void 発行するとハッシュだけを7日後の期限で保存する() {
		String token = refreshTokenService.issue(1L);

		ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
		verify(refreshTokenMapper).insert(saved.capture());
		assertThat(token).isNotBlank();
		assertThat(saved.getValue().getUserId()).isEqualTo(1L);
		// SHA-256 のハッシュは、16進数で64文字になる
		assertThat(saved.getValue().getTokenHash()).matches("[0-9a-f]{64}").isNotEqualTo(token);
		assertThat(saved.getValue().getExpiresAt()).isEqualTo(NOW.plusDays(7));
	}

	@Test
	void 発行するたびに違うトークンになる() {
		String first = refreshTokenService.issue(1L);
		String second = refreshTokenService.issue(1L);

		assertThat(first).isNotEqualTo(second);
		ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
		verify(refreshTokenMapper, times(2)).insert(saved.capture());
		assertThat(saved.getAllValues()).extracting(RefreshToken::getTokenHash).doesNotHaveDuplicates();
	}

	@Test
	void 発行するときに期限の切れた古いトークンを片付ける() {
		refreshTokenService.issue(1L);

		verify(refreshTokenMapper).deleteExpired(1L, NOW);
	}

	/** 期限の境目。ちょうど期限の時刻になったら、もう使えない */
	@ParameterizedTest
	@CsvSource({ "1, true", "0, false", "-1, false" })
	void 期限より前だけ使える(long secondsUntilExpiry, boolean usable) {
		RefreshToken row = new RefreshToken();
		row.setUserId(1L);
		row.setExpiresAt(NOW.plusSeconds(secondsUntilExpiry));
		given(refreshTokenMapper.deleteByTokenHash(TOKEN_HASH)).willReturn(row);

		var userId = refreshTokenService.consume(TOKEN);

		if (usable) {
			assertThat(userId).contains(1L);
		} else {
			assertThat(userId).isEmpty();
		}
	}

	@Test
	void 無いか使用済みのトークンなら空を返す() {
		given(refreshTokenMapper.deleteByTokenHash(TOKEN_HASH)).willReturn(null);

		assertThat(refreshTokenService.consume(TOKEN)).isEmpty();
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", " " })
	void トークンが送られてこなければDBを調べずに空を返す(String token) {
		assertThat(refreshTokenService.consume(token)).isEmpty();
		verifyNoInteractions(refreshTokenMapper);
	}
}
