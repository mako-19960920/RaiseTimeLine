package com.raisetimeline.comment.dto;

import java.time.LocalDateTime;

import com.raisetimeline.comment.repository.CommentWithUser;
import com.raisetimeline.common.dto.UserSummary;

/**
 * コメント1件の応答。
 *
 * @param parentCommentId 返信先のコメントの ID。投稿へのコメントなら null
 * @param likeCount いいね数
 * @param liked 見ている人（自分）が、いいね済みか
 * @param user 書いた人
 */
public record CommentResponse(Long id, Long parentCommentId, String content, LocalDateTime createdAt, int likeCount,
		boolean liked, UserSummary user) {

	public static CommentResponse from(CommentWithUser comment) {
		return new CommentResponse(comment.getId(), comment.getParentCommentId(), comment.getContent(),
				comment.getCreatedAt(), comment.getLikeCount(), comment.isLiked(), new UserSummary(comment.getUserId(),
						comment.getUsername(), comment.getDisplayName(), comment.getIconImageUrl()));
	}
}
