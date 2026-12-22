package com.raisetimeline.auth.security;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

import javax.crypto.SecretKey;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.raisetimeline.entity.User;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * アクセストークン（JWT。ログインの証明書）を作る・確かめる（jjwt）。
 * - 署名は HMAC-SHA256（HS256）。鍵は環境変数 JWT_SECRET
 * - subject（sub）にユーザー ID、email にメールアドレスを入れる
 * - 有効期限は 15 分（application.yml の app.jwt.expiration）。切れたら、リフレッシュトークンで新しくする
 * 時計（Clock）は外から渡すので、テストで「16 分前に作った JWT」を作って期限切れを確かめられる。
 */
@Component
public class JwtTokenProvider {

	/** HS256 の鍵は 256 ビット（32 バイト）以上が必要 */
	private static final int MIN_SECRET_BYTES = 32;

	private static final Logger log = LoggerFactory.getLogger(JwtTokenProvider.class);

	private final SecretKey key;
	private final JwtProperties properties;
	private final Clock clock;

	public JwtTokenProvider(JwtProperties properties, Clock clock) {
		String secret = properties.secret();
		if (secret == null || secret.isBlank() || secret.startsWith("${")) {
			throw new IllegalStateException(
					"JWT_SECRET がありません。RaiseTimeLine フォルダの .env に JWT_SECRET を書いてください（.env.example を参照）");
		}
		byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
		if (bytes.length < MIN_SECRET_BYTES) {
			throw new IllegalStateException("JWT_SECRET が短すぎます。32 文字以上のランダムな文字列にしてください（.env.example を参照）");
		}
		this.key = Keys.hmacShaKeyFor(bytes);
		this.properties = properties;
		this.clock = clock;
	}

	/** ログインしたユーザーの JWT を作る */
	public String createToken(User user) {
		Instant now = clock.instant();
		return Jwts.builder()
				.subject(String.valueOf(user.getId()))
				.claim("email", user.getEmail())
				.issuedAt(Date.from(now))
				.expiration(Date.from(now.plus(properties.expiration())))
				.signWith(key, Jwts.SIG.HS256)
				.compact();
	}

	/**
	 * JWT を確かめて、ユーザー ID を返す。
	 * 署名が合わない・形が壊れている・有効期限が切れているときは、空を返す。
	 */
	public Optional<Long> getUserId(String token) {
		try {
			Claims claims = Jwts.parser()
					.verifyWith(key)
					.clock(() -> Date.from(clock.instant()))
					.build()
					.parseSignedClaims(token)
					.getPayload();
			return Optional.of(Long.valueOf(claims.getSubject()));
		} catch (JwtException | IllegalArgumentException e) {
			// IllegalArgumentException は、空の文字列や、subject が数字でないとき
			// 理由は、例外の種類（期限切れ・署名が違うなど）だけを出す。例外の文とトークンは出さない（ログ設計書 8.2）
			log.atDebug().addKeyValue("error.type", e.getClass().getName()).log("アクセストークンが正しくありません");
			return Optional.empty();
		}
	}
}
