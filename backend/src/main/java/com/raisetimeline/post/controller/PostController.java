package com.raisetimeline.post.controller;

import java.time.LocalDateTime;

import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.raisetimeline.post.dto.NewPostCountResponse;
import com.raisetimeline.post.dto.PostRequest;
import com.raisetimeline.post.dto.PostResponse;
import com.raisetimeline.post.service.PostService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * 投稿の API（README の「API」の表）。どれもログインが必要。
 * - POST /api/posts：投稿する
 * - GET /api/posts/{id}：投稿を1件返す
 * - PUT /api/posts/{id}：自分の投稿を編集する
 * - DELETE /api/posts/{id}：自分の投稿を削除する
 * - GET /api/posts/new-count?since=日時&tab=all|following：since より後に投稿された数を返す（タイムラインの新しい投稿のお知らせ）
 * 画像も送るので、作成と編集は JSON ではなく multipart/form-data で受け取る（@ModelAttribute）。
 * 成功のログ（INFO）は、サービスが正常に戻ったあと（DB の変更が確定したあと）に出す。途中で例外が出たときは、
 * ここまで来ないので出ない（ログ設計書「9. 成功のログとロールバック」）。値は ID だけで、本文・画像の URL は出さない。
 * トレース ID とユーザー ID は、MDC で自動で付く
 */
@Tag(name = "投稿")
@RestController
@RequestMapping("/api/posts")
public class PostController {

	private static final Logger log = LoggerFactory.getLogger(PostController.class);

	private final PostService postService;

	public PostController(PostService postService) {
		this.postService = postService;
	}

	@Operation(summary = "投稿する")
	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public PostResponse create(@AuthenticationPrincipal Long userId, @Valid @ModelAttribute PostRequest request) {
		PostResponse post = postService.create(userId, request);
		log.atInfo().addKeyValue("event.action", "post-create").addKeyValue("post.id", post.id()).log("投稿しました");
		return post;
	}

	/** since は、画面に出ている一番新しい投稿の日時（例：2026-12-19T10:00:00.123456）。tab を付けなければ全体タイムライン */
	@Operation(summary = "since より後に投稿された数")
	@GetMapping("/new-count")
	public NewPostCountResponse newCount(@AuthenticationPrincipal Long userId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime since,
			@RequestParam(defaultValue = "all") String tab) {
		return postService.countNew(userId, since, tab);
	}

	@Operation(summary = "投稿を1件返す")
	@GetMapping("/{id}")
	public PostResponse get(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
		return postService.get(userId, id);
	}

	@Operation(summary = "自分の投稿を編集する")
	@PutMapping(path = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public PostResponse update(@AuthenticationPrincipal Long userId, @PathVariable Long id,
			@Valid @ModelAttribute PostRequest request) {
		PostResponse post = postService.update(userId, id, request);
		log.atInfo().addKeyValue("event.action", "post-update").addKeyValue("post.id", id).log("投稿を編集しました");
		return post;
	}

	@Operation(summary = "自分の投稿を削除する")
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
		postService.delete(userId, id);
		log.atInfo().addKeyValue("event.action", "post-delete").addKeyValue("post.id", id).log("投稿を削除しました");
	}
}
