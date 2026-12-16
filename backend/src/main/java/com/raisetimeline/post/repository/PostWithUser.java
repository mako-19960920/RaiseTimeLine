package com.raisetimeline.post.repository;

import com.raisetimeline.entity.Post;

/**
 * 投稿と、投稿した人の情報を合わせたもの（posts と users を JOIN した結果の1行）。
 */
public class PostWithUser extends Post {

	private String username;
	private String displayName;
	private String iconImageUrl;

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getDisplayName() {
		return displayName;
	}

	public void setDisplayName(String displayName) {
		this.displayName = displayName;
	}

	public String getIconImageUrl() {
		return iconImageUrl;
	}

	public void setIconImageUrl(String iconImageUrl) {
		this.iconImageUrl = iconImageUrl;
	}
}
