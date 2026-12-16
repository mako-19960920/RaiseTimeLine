package com.raisetimeline.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.raisetimeline.auth.repository.RefreshTokenMapper;
import com.raisetimeline.auth.security.RefreshTokenProperties;
import com.raisetimeline.entity.RefreshToken;

/**
 * リフレッシュトークンの発行と使用。
 * - トークンは、意味を持たないランダムな文字列（JWT ではない）
 * - DB にはハッシュだけを入れる（DB の中身がもれても、トークンとして使えないように）
 * - 1回使うと消える（使い捨て）
 * ハッシュは、パスワードで使う BCrypt ではなく SHA-256 にする。トークンは推測できない長さのランダムな値なので、
 * わざと時間をかけるハッシュは要らず、毎回同じ値になる SHA-256 なら DB で探せるため。
 */
@Service
public class RefreshTokenService {

	private static final int TOKEN_BYTES = 32;

	private final SecureRandom random = new SecureRandom();
	private final RefreshTokenMapper refreshTokenMapper;
	private final RefreshTokenProperties properties;
	private final Clock clock;

	public RefreshTokenService(RefreshTokenMapper refreshTokenMapper, RefreshTokenProperties properties, Clock clock) {
		this.refreshTokenMapper = refreshTokenMapper;
		this.properties = properties;
		this.clock = clock;
	}

	/** 新しいトークンを作って保存し、トークンそのものを返す。期限が切れた古いトークンも、ここで片付ける */
	public String issue(Long userId) {
		LocalDateTime now = LocalDateTime.now(clock);
		refreshTokenMapper.deleteExpired(userId, now);

		byte[] bytes = new byte[TOKEN_BYTES];
		random.nextBytes(bytes);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

		RefreshToken row = new RefreshToken();
		row.setUserId(userId);
		row.setTokenHash(hash(token));
		row.setExpiresAt(now.plus(properties.expiration()));
		refreshTokenMapper.insert(row);
		return token;
	}

	/** トークンを使う（消す）。使えるトークンならユーザー ID を返し、無い・使用済み・期限切れなら空を返す */
	public Optional<Long> consume(String token) {
		if (token == null || token.isBlank()) {
			return Optional.empty();
		}
		return Optional.ofNullable(refreshTokenMapper.deleteByTokenHash(hash(token)))
				.filter(row -> row.getExpiresAt().isAfter(LocalDateTime.now(clock)))
				.map(RefreshToken::getUserId);
	}

	private static String hash(String token) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 が使えません", e);
		}
	}
}
