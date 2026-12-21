package com.raisetimeline.comment.dto;

import jakarta.validation.constraints.AssertTrue;

import com.raisetimeline.common.validation.Texts;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * コメント・返信の入力。
 * 決まりとエラーの文言は、docs/features/comment.md の「4. バリデーションルール」「5. エラーケース」のとおり。
 *
 * @param content コメントテキスト
 * @param parentCommentId 返信先のコメントの ID。投稿へのコメントなら送らない
 */
public record CommentRequest(String content, Long parentCommentId) {

	private static final int MAX_CONTENT = 280;

	public CommentRequest {
		content = Texts.normalizeNewlines(content);
	}

	/** 空白や改行だけのときも、未入力とみなす */
	@Schema(hidden = true)
	@AssertTrue(message = "コメントを入力してください")
	public boolean isContentPresent() {
		return content != null && !content.isBlank();
	}

	@Schema(hidden = true)
	@AssertTrue(message = "コメントは280文字以内で入力してください")
	public boolean isContentWithinLimit() {
		return Texts.isWithinLimit(content, MAX_CONTENT);
	}
}
