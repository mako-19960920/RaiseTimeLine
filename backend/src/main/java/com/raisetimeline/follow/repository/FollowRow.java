package com.raisetimeline.follow.repository;

import com.raisetimeline.entity.User;

/**
 * ユーザーと、フォローの番号を合わせたもの（フォロー一覧・フォロワー一覧の結果の1行）。
 */
public class FollowRow extends User {

	/** フォローの番号（follows.id）。一覧の続きを読むときの目印に使う */
	private Long followId;

	public Long getFollowId() {
		return followId;
	}

	public void setFollowId(Long followId) {
		this.followId = followId;
	}
}
