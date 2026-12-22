package com.raisetimeline.like.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.raisetimeline.like.dto.LikeResponse;
import com.raisetimeline.like.service.LikeService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * いいねの API。ログインが必要。どれも、そのあとのいいね数と、自分がいいね済みかを返す。
 * - POST /api/posts/{id}/like：投稿にいいねする
 * - DELETE /api/posts/{id}/like：投稿へのいいねを取り消す
 * - POST /api/comments/{id}/like：コメント（返信を含む）にいいねする
 * - DELETE /api/comments/{id}/like：コメントへのいいねを取り消す
 * 成功のログ（INFO）は、サービスが正常に戻ったあと（DB の変更が確定したあと）に出す。途中で例外が出たときは、
 * ここまで来ないので出ない（ログ設計書「9. 成功のログとロールバック」）。値は ID だけで、本文・画像の URL は出さない。
 * トレース ID とユーザー ID は、MDC で自動で付く
 */
@Tag(name = "いいね")
@RestController
@RequestMapping("/api")
public class LikeController {

	private static final Logger log = LoggerFactory.getLogger(LikeController.class);

	private final LikeService likeService;

	public LikeController(LikeService likeService) {
		this.likeService = likeService;
	}

	@Operation(summary = "投稿にいいねする")
	@PostMapping("/posts/{id}/like")
	public LikeResponse likePost(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
		LikeResponse like = likeService.likePost(userId, id);
		log.atInfo().addKeyValue("event.action", "post-like").addKeyValue("post.id", id).log("いいねしました");
		return like;
	}

	@Operation(summary = "投稿へのいいねを取り消す")
	@DeleteMapping("/posts/{id}/like")
	public LikeResponse unlikePost(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
		LikeResponse like = likeService.unlikePost(userId, id);
		log.atInfo().addKeyValue("event.action", "post-unlike").addKeyValue("post.id", id).log("いいねを取り消しました");
		return like;
	}

	@Operation(summary = "コメントにいいねする")
	@PostMapping("/comments/{id}/like")
	public LikeResponse likeComment(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
		LikeResponse like = likeService.likeComment(userId, id);
		log.atInfo().addKeyValue("event.action", "comment-like").addKeyValue("comment.id", id).log("いいねしました");
		return like;
	}

	@Operation(summary = "コメントへのいいねを取り消す")
	@DeleteMapping("/comments/{id}/like")
	public LikeResponse unlikeComment(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
		LikeResponse like = likeService.unlikeComment(userId, id);
		log.atInfo().addKeyValue("event.action", "comment-unlike").addKeyValue("comment.id", id).log("いいねを取り消しました");
		return like;
	}
}
