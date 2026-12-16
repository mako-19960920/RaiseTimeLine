package com.raisetimeline.auth.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * ログインの入力（POST /api/auth/login）。
 * 形式のチェックはしない（間違っていれば「メールアドレスまたはパスワードが正しくありません」になる）。
 */
public record LoginRequest(

		@NotBlank(message = "メールアドレスを入力してください")
		String email,

		@NotBlank(message = "パスワードを入力してください")
		String password) {
}
