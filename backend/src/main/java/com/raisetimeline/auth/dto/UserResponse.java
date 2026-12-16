package com.raisetimeline.auth.dto;

import com.raisetimeline.entity.User;

/**
 * ユーザーの情報の応答（登録したユーザー、ログイン中の自分）。パスワードのハッシュは返さない。
 */
public record UserResponse(Long id, String email, String username, String displayName, String bio,
		String iconImageUrl) {

	public static UserResponse from(User user) {
		return new UserResponse(user.getId(), user.getEmail(), user.getUsername(), user.getDisplayName(),
				user.getBio(), user.getIconImageUrl());
	}
}
