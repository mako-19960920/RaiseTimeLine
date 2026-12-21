package com.raisetimeline.comment.repository;

import com.raisetimeline.entity.Comment;

/**
 * コメントと、書いた人の情報・いいね数を合わせたもの（CommentMapper.xml の selectCommentWithUser の結果の1行）。
 */
public class CommentWithUser extends Comment {

	private String username;
	private String displayName;
	private String iconImageUrl;
	private int likeCount;
	/** 見ている人が、いいね済みか */
	private boolean liked;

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
}
