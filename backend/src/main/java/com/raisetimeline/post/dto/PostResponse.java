package com.raisetimeline.post.dto;

import java.time.LocalDateTime;

import com.raisetimeline.post.repository.PostWithUser;

/**
 * 投稿1件の応答（投稿カード・投稿詳細画面で使う）。
 * コメント数は、コメント機能を作るときに足す。
 *
 * @param imageUrl 添付画像の URL。無ければ null
 * @param edited 編集した投稿か（「編集済み」と表示する）
 * @param likeCount いいね数
 * @param liked 見ている人（自分）が、いいね済みか
 */
public record PostResponse(Long id, String content, String imageUrl, LocalDateTime createdAt, boolean edited,
		int likeCount, boolean liked, Author user) {

	/** 投稿した人 */
	public record Author(Long id, String username, String displayName, String iconImageUrl) {
	}

	public static PostResponse from(PostWithUser post) {
		return new PostResponse(post.getId(), post.getContent(), post.getImageUrl(), post.getCreatedAt(),
				// 更新日時が作成日時より後なら、編集した投稿（docs/database-design.md 2.8）
				post.getUpdatedAt().isAfter(post.getCreatedAt()),
				post.getLikeCount(), post.isLiked(),
				new Author(post.getUserId(), post.getUsername(), post.getDisplayName(), post.getIconImageUrl()));
	}
}
