package com.raisetimeline.profile.dto;

import com.raisetimeline.profile.repository.ProfileRow;

/**
 * プロフィールの応答。ほかの人も見るので、メールアドレスは返さない。
 *
 * @param bio 自己紹介文。無ければ null
 * @param iconImageUrl アイコン画像の URL。無ければ null
 * @param followingCount フォロー数
 * @param followerCount フォロワー数
 * @param following 見ている人（自分）が、この人をフォロー中か
 */
public record ProfileResponse(Long id, String username, String displayName, String bio, String iconImageUrl,
		int followingCount, int followerCount, boolean following) {

	public static ProfileResponse from(ProfileRow row) {
		return new ProfileResponse(row.getId(), row.getUsername(), row.getDisplayName(), row.getBio(),
				row.getIconImageUrl(), row.getFollowingCount(), row.getFollowerCount(), row.isFollowing());
	}
}
