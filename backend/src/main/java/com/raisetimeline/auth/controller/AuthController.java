package com.raisetimeline.auth.controller;

import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.raisetimeline.auth.dto.AuthResponse;
import com.raisetimeline.auth.dto.LoginRequest;
import com.raisetimeline.auth.dto.RegisterRequest;
import com.raisetimeline.auth.dto.UserResponse;
import com.raisetimeline.auth.security.RefreshTokenCookie;
import com.raisetimeline.auth.service.AuthService;
import com.raisetimeline.auth.service.LoginResult;
import com.raisetimeline.config.RequestLoggingFilter;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * 認証の API（README の「API」の表）。
 * - POST /api/auth/register：ユーザー登録（ログイン不要）
 * - POST /api/auth/login：ログイン。アクセストークンを JSON で、リフレッシュトークンを Cookie で返す（ログイン不要）
 * - POST /api/auth/refresh：Cookie のリフレッシュトークンを使って、両方のトークンを新しくする（アクセストークン不要）
 * - POST /api/auth/logout：リフレッシュトークンを無効にし、Cookie を消す（アクセストークン不要）
 * - GET /api/auth/me：ログイン中の自分の情報（ログインが必要）
 * ログイン不要の API には @SecurityRequirements を付けて、API 仕様書に鍵のマークを出さない（SecurityConfig の permitAll と合わせる）
 * 成功のログ（INFO）は、サービスが正常に戻ったあとに出す。途中で例外が出てロールバックしたときは、ここまで来ないので出ない
 * （ログ設計書「9. 成功のログとロールバック」）。値はユーザー ID だけで、メールアドレス・パスワード・トークンは出さない。
 * 登録・ログイン・トークンの更新は、まだログインしていないリクエストなので、結果のユーザー ID を MDC の user.id に入れる
 * （このあとのリクエストの終わりのログにも付く。MDC を空にするのは RequestLoggingFilter）
 */
@Tag(name = "認証")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private static final Logger log = LoggerFactory.getLogger(AuthController.class);

	private final AuthService authService;
	private final RefreshTokenCookie refreshTokenCookie;

	public AuthController(AuthService authService, RefreshTokenCookie refreshTokenCookie) {
		this.authService = authService;
		this.refreshTokenCookie = refreshTokenCookie;
	}

	@Operation(summary = "ユーザー登録")
	@SecurityRequirements
	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	public UserResponse register(@Valid @RequestBody RegisterRequest request) {
		UserResponse user = authService.register(request);
		MDC.put(RequestLoggingFilter.USER_ID, String.valueOf(user.id()));
		log.atInfo().addKeyValue("event.action", "user-register").log("ユーザーを登録しました");
		return user;
	}

	@Operation(summary = "ログイン")
	@SecurityRequirements
	@PostMapping("/login")
	public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
		LoginResult result = authService.login(request);
		MDC.put(RequestLoggingFilter.USER_ID, String.valueOf(result.response().userId()));
		log.atInfo().addKeyValue("event.action", "user-login").log("ログインしました");
		return withCookie(result);
	}

	@Operation(summary = "トークンの更新（Cookie のリフレッシュトークンを使う）")
	@SecurityRequirements
	@PostMapping("/refresh")
	public ResponseEntity<AuthResponse> refresh(
			@CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken) {
		LoginResult result = authService.refresh(refreshToken);
		MDC.put(RequestLoggingFilter.USER_ID, String.valueOf(result.response().userId()));
		log.atInfo().addKeyValue("event.action", "token-refresh").log("トークンを更新しました");
		return withCookie(result);
	}

	@Operation(summary = "ログアウト")
	@ApiResponse(responseCode = "204")
	@SecurityRequirements
	@PostMapping("/logout")
	public ResponseEntity<Void> logout(
			@CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken) {
		authService.logout(refreshToken);
		log.atInfo().addKeyValue("event.action", "user-logout").log("ログアウトしました");
		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, refreshTokenCookie.clear().toString())
				.build();
	}

	/** userId は、JwtAuthenticationFilter が JWT から取り出したもの */
	@Operation(summary = "ログイン中の自分の情報")
	@GetMapping("/me")
	public UserResponse me(@AuthenticationPrincipal Long userId) {
		return authService.me(userId);
	}

	private ResponseEntity<AuthResponse> withCookie(LoginResult result) {
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, refreshTokenCookie.create(result.refreshToken()).toString())
				.body(result.response());
	}
}
