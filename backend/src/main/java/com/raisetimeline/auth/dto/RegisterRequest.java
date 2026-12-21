package com.raisetimeline.auth.dto;

import java.nio.charset.StandardCharsets;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * ユーザー登録の入力（POST /api/auth/register）。
 * 入力の決まりとエラーの文言は、docs/features/authentication.md の「4. バリデーションルール」「5. エラーケース」のとおり。
 * 間違いが2つ以上あるときに、どれを返すかは GlobalExceptionHandler が決める（項目の順、項目の中では 未入力 → 長さ → 形式 の順）。
 */
public record RegisterRequest(

		@NotBlank(message = "メールアドレスを入力してください")
		@Size(max = 255, message = "メールアドレスは255文字以内で入力してください")
		@Email(regexp = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$", message = "正しいメールアドレスを入力してください")
		String email,

		@NotBlank(message = "パスワードを入力してください")
		@Size(min = 8, message = "パスワードは8文字以上で入力してください")
		// 英字と数字を、それぞれ1文字以上含む
		@Pattern(regexp = "^(?=.*[A-Za-z])(?=.*[0-9]).*$", message = "パスワードは英数字を含めて入力してください")
		String password,

		@NotBlank(message = "パスワード確認を入力してください")
		String passwordConfirm,

		@NotBlank(message = "ユーザー名を入力してください")
		@Pattern(regexp = "^[A-Za-z0-9_]{2,30}$", message = "ユーザー名は2〜30文字の英数字・アンダースコアで入力してください")
		String username) {

	/** BCrypt が受け付けるパスワードの長さ（バイト）。半角の英数字は1文字1バイト、ひらがななどの全角は1文字3バイト */
	private static final int MAX_PASSWORD_BYTES = 72;

	/**
	 * パスワードが長すぎないか。BCrypt は72バイトを超えるとエラーになるので、文字数ではなくバイト数で確かめる。
	 */
	@Schema(hidden = true)
	@AssertTrue(message = "パスワードは72文字以内で入力してください")
	public boolean isPasswordWithinLimit() {
		return password == null || password.getBytes(StandardCharsets.UTF_8).length <= MAX_PASSWORD_BYTES;
	}

	/**
	 * パスワードとパスワード確認が同じか。
	 * どちらかが未入力のときは、それぞれの「入力してください」を出すので、ここでは問題にしない。
	 */
	@Schema(hidden = true)
	@AssertTrue(message = "パスワードが一致しません")
	public boolean isPasswordMatching() {
		if (password == null || password.isBlank() || passwordConfirm == null || passwordConfirm.isBlank()) {
			return true;
		}
		return password.equals(passwordConfirm);
	}
}
