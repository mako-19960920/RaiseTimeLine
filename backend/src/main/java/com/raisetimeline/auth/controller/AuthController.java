package com.raisetimeline.auth.controller;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
import com.raisetimeline.auth.service.AuthService;

/**
 * 認証の API（README の「API」の表）。
 * - POST /api/auth/register：ユーザー登録（ログイン不要）
 * - POST /api/auth/login：ログイン。JWT を返す（ログイン不要）
 * - GET /api/auth/me：ログイン中の自分の情報（ログインが必要）
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	public UserResponse register(@Valid @RequestBody RegisterRequest request) {
		return authService.register(request);
	}

	@PostMapping("/login")
	public AuthResponse login(@Valid @RequestBody LoginRequest request) {
		return authService.login(request);
	}

	/** userId は、JwtAuthenticationFilter が JWT から取り出したもの */
	@GetMapping("/me")
	public UserResponse me(@AuthenticationPrincipal Long userId) {
		return authService.me(userId);
	}
}
