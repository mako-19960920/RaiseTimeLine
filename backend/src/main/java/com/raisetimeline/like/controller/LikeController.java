package com.raisetimeline.like.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.raisetimeline.like.dto.LikeResponse;
import com.raisetimeline.like.service.LikeService;

/**
 * いいねの API。ログインが必要。どれも、そのあとのいいね数と、自分がいいね済みかを返す。
 * - POST /api/posts/{id}/like：投稿にいいねする
 * - DELETE /api/posts/{id}/like：投稿へのいいねを取り消す
 * - POST /api/comments/{id}/like：コメント（返信を含む）にいいねする
 * - DELETE /api/comments/{id}/like：コメントへのいいねを取り消す
 */
@RestController
@RequestMapping("/api")
public class LikeController {

	private final LikeService likeService;

	public LikeController(LikeService likeService) {
		this.likeService = likeService;
	}

	@PostMapping("/posts/{id}/like")
	public LikeResponse likePost(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
		return likeService.likePost(userId, id);
	}

	@DeleteMapping("/posts/{id}/like")
	public LikeResponse unlikePost(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
		return likeService.unlikePost(userId, id);
	}

	@PostMapping("/comments/{id}/like")
	public LikeResponse likeComment(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
		return likeService.likeComment(userId, id);
	}

	@DeleteMapping("/comments/{id}/like")
	public LikeResponse unlikeComment(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
		return likeService.unlikeComment(userId, id);
	}
}
