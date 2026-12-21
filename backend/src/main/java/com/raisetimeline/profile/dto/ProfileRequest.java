package com.raisetimeline.profile.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import org.springframework.web.multipart.MultipartFile;

import com.raisetimeline.common.validation.Texts;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * プロフィール編集の入力（multipart/form-data）。
 * 決まりとエラーの文言は、docs/features/profile.md の「4. バリデーションルール」「5. エラーケース」のとおり。
 *
 * @param displayName 表示名（前後の空白は取る）
 * @param username ユーザー名（前後の空白は取る）
 * @param bio 自己紹介文。空なら、自己紹介なし（null）にする
 * @param icon 新しいアイコン画像。変えないときは送らない
 */
public record ProfileRequest(

		@NotBlank(message = "表示名を入力してください")
		String displayName,

		@NotBlank(message = "ユーザー名を入力してください")
		@Pattern(regexp = "^[A-Za-z0-9_]{2,30}$", message = "ユーザー名は2〜30文字の英数字・アンダースコアで入力してください")
		String username,

		String bio,

		MultipartFile icon) {

	private static final int MAX_DISPLAY_NAME = 50;
	private static final int MAX_BIO = 160;

	public ProfileRequest {
		displayName = displayName == null ? null : displayName.strip();
		username = username == null ? null : username.strip();
		bio = bio == null || bio.isBlank() ? null : Texts.normalizeNewlines(bio);
	}

	@Schema(hidden = true)
	@AssertTrue(message = "表示名は50文字以内で入力してください")
	public boolean isDisplayNameWithinLimit() {
		return Texts.isWithinLimit(displayName, MAX_DISPLAY_NAME);
	}

	@Schema(hidden = true)
	@AssertTrue(message = "自己紹介文は160文字以内で入力してください")
	public boolean isBioWithinLimit() {
		return Texts.isWithinLimit(bio, MAX_BIO);
	}
}
