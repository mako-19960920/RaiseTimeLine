package com.raisetimeline.follow.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.raisetimeline.follow.dto.FollowListResponse;
import com.raisetimeline.follow.dto.FollowResponse;
import com.raisetimeline.follow.service.FollowService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * フォローの API。ログインが必要。
 * - POST /api/users/{username}/follow：フォローする
 * - DELETE /api/users/{username}/follow：フォローを解除する
 * - GET /api/users/{username}/following：フォロー一覧
 * - GET /api/users/{username}/followers：フォロワー一覧
 * 一覧は、どちらも20人ずつ返す。続きは ?beforeId=応答の nextBeforeId を付けて呼ぶ。
 * 成功のログ（INFO）は、サービスが正常に戻ったあと（DB の変更が確定したあと）に出す。途中で例外が出たときは、
 * ここまで来ないので出ない（ログ設計書「9. 成功のログとロールバック」）。値は相手のユーザー名（user.target.name）だけにする。
 * トレース ID とユーザー ID は、MDC で自動で付く
 */
@Tag(name = "フォロー")
@RestController
@RequestMapping("/api/users/{username}")
public class FollowController {

	private static final Logger log = LoggerFactory.getLogger(FollowController.class);

	private final FollowService followService;

	public FollowController(FollowService followService) {
		this.followService = followService;
	}

	@Operation(summary = "フォローする")
	@PostMapping("/follow")
	public FollowResponse follow(@AuthenticationPrincipal Long userId, @PathVariable String username) {
		FollowResponse follow = followService.follow(userId, username);
		// 相手は、API が受け取るユーザー名で表す（画面に公開している名前で、url.path にも入る）
		log.atInfo().addKeyValue("event.action", "user-follow").addKeyValue("user.target.name", username).log("フォローしました");
		return follow;
	}

	@Operation(summary = "フォローを解除する")
	@DeleteMapping("/follow")
	public FollowResponse unfollow(@AuthenticationPrincipal Long userId, @PathVariable String username) {
		FollowResponse follow = followService.unfollow(userId, username);
		log.atInfo().addKeyValue("event.action", "user-unfollow").addKeyValue("user.target.name", username)
				.log("フォローを解除しました");
		return follow;
	}

	@Operation(summary = "フォロー一覧（20人ずつ。続きは beforeId に nextBeforeId の値を入れる）")
	@GetMapping("/following")
	public FollowListResponse following(@PathVariable String username, @RequestParam(required = false) Long beforeId) {
		return followService.following(username, beforeId);
	}

	@Operation(summary = "フォロワー一覧（続きの読み方はフォロー一覧と同じ）")
	@GetMapping("/followers")
	public FollowListResponse followers(@PathVariable String username, @RequestParam(required = false) Long beforeId) {
		return followService.followers(username, beforeId);
	}
}
