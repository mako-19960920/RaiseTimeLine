package com.raisetimeline.profile.repository;

import com.raisetimeline.entity.User;

/**
 * ユーザーと、フォロー数・フォロワー数を合わせたもの（ProfileMapper の結果の1行）。
 */
public class ProfileRow extends User {

	private int followingCount;
	private int followerCount;
	/** 見ている人が、この人をフォロー中か */
	private boolean following;

	public int getFollowingCount() {
		return followingCount;
	}

	public void setFollowingCount(int followingCount) {
		this.followingCount = followingCount;
	}

	public int getFollowerCount() {
		return followerCount;
	}

	public void setFollowerCount(int followerCount) {
		this.followerCount = followerCount;
	}

	public boolean isFollowing() {
		return following;
	}

	public void setFollowing(boolean following) {
		this.following = following;
	}
}
