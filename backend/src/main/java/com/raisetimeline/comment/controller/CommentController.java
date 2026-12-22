package com.raisetimeline.comment.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.raisetimeline.comment.dto.CommentRequest;
import com.raisetimeline.comment.dto.CommentResponse;
import com.raisetimeline.comment.service.CommentService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * コメントの API。ログインが必要。
 * - GET /api/posts/{id}/comments：投稿のコメントと返信の一覧（古い順）
 * - POST /api/posts/{id}/comments：コメント・返信する（返信のときは parentCommentId を送る）
 * - DELETE /api/comments/{id}：自分のコメントを削除する
 * 成功のログ（INFO）は、サービスが正常に戻ったあと（DB の変更が確定したあと）に出す。途中で例外が出たときは、
 * ここまで来ないので出ない（ログ設計書「9. 成功のログとロールバック」）。値は ID だけで、本文・画像の URL は出さない。
 * トレース ID とユーザー ID は、MDC で自動で付く
 */
@Tag(name = "コメント")
@RestController
@RequestMapping("/api")
public class CommentController {

	private static final Logger log = LoggerFactory.getLogger(CommentController.class);

	private final CommentService commentService;

	public CommentController(CommentService commentService) {
		this.commentService = commentService;
	}

	@Operation(summary = "投稿のコメントと返信の一覧")
	@GetMapping("/posts/{postId}/comments")
	public List<CommentResponse> list(@AuthenticationPrincipal Long userId, @PathVariable Long postId) {
		return commentService.list(userId, postId);
	}

	@Operation(summary = "コメント・返信する（返信のときは parentCommentId を送る）")
	@PostMapping("/posts/{postId}/comments")
	@ResponseStatus(HttpStatus.CREATED)
	public CommentResponse create(@AuthenticationPrincipal Long userId, @PathVariable Long postId,
			@Valid @RequestBody CommentRequest request) {
		CommentResponse comment = commentService.create(userId, postId, request);
		log.atInfo().addKeyValue("event.action", "comment-create").addKeyValue("comment.id", comment.id())
				.addKeyValue("post.id", postId).log("コメントしました");
		return comment;
	}

	@Operation(summary = "自分のコメントを削除する")
	@DeleteMapping("/comments/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
		commentService.delete(userId, id);
		log.atInfo().addKeyValue("event.action", "comment-delete").addKeyValue("comment.id", id).log("コメントを削除しました");
	}
}
