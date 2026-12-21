package com.raisetimeline.post.repository;

import com.raisetimeline.entity.Post;

/**
 * 投稿と、投稿した人の情報・いいね数・コメント数を合わせたもの（PostMapper.xml の selectPostWithUser の結果の1行）。
 */
public class PostWithUser extends Post {

	private String username;
	private String displayName;
	private String iconImageUrl;
	private int likeCount;
	/** 見ている人が、いいね済みか */
	private boolean liked;
	private int commentCount;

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

	public int getLikeCount() {
		return likeCount;
	}

	public void setLikeCount(int likeCount) {
		this.likeCount = likeCount;
	}

	public boolean isLiked() {
		return liked;
	}

	public void setLiked(boolean liked) {
		this.liked = liked;
	}

	public int getCommentCount() {
		return commentCount;
	}

	public void setCommentCount(int commentCount) {
		this.commentCount = commentCount;
	}
}
