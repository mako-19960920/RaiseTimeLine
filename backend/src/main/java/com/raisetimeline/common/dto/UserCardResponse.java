package com.raisetimeline.common.dto;

import com.raisetimeline.entity.User;

/**
 * 一覧に並べるユーザー1人の応答（フォロー/フォロワー一覧など）。メールアドレスは返さない。
 *
 * @param bio 自己紹介文。無ければ null
 * @param iconImageUrl アイコン画像の URL。無ければ null
 */
public record UserCardResponse(Long id, String username, String displayName, String bio, String iconImageUrl) {

	public static UserCardResponse from(User user) {
		return new UserCardResponse(user.getId(), user.getUsername(), user.getDisplayName(), user.getBio(),
				user.getIconImageUrl());
	}
}
