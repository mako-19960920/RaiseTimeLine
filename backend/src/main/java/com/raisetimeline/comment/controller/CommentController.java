package com.raisetimeline.comment.controller;

import java.util.List;

import jakarta.validation.Valid;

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

/**
 * コメントの API。ログインが必要。
 * - GET /api/posts/{id}/comments：投稿のコメントと返信の一覧（古い順）
 * - POST /api/posts/{id}/comments：コメント・返信する（返信のときは parentCommentId を送る）
 * - DELETE /api/comments/{id}：自分のコメントを削除する
 */
@RestController
@RequestMapping("/api")
public class CommentController {

	private final CommentService commentService;

	public CommentController(CommentService commentService) {
		this.commentService = commentService;
	}

	@GetMapping("/posts/{postId}/comments")
	public List<CommentResponse> list(@AuthenticationPrincipal Long userId, @PathVariable Long postId) {
		return commentService.list(userId, postId);
	}

	@PostMapping("/posts/{postId}/comments")
	@ResponseStatus(HttpStatus.CREATED)
	public CommentResponse create(@AuthenticationPrincipal Long userId, @PathVariable Long postId,
			@Valid @RequestBody CommentRequest request) {
		return commentService.create(userId, postId, request);
	}

	@DeleteMapping("/comments/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
		commentService.delete(userId, id);
	}
}
