package com.raisetimeline.follow.controller;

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
 */
@Tag(name = "フォロー")
@RestController
@RequestMapping("/api/users/{username}")
public class FollowController {

	private final FollowService followService;

	public FollowController(FollowService followService) {
		this.followService = followService;
	}

	@Operation(summary = "フォローする")
	@PostMapping("/follow")
	public FollowResponse follow(@AuthenticationPrincipal Long userId, @PathVariable String username) {
		return followService.follow(userId, username);
	}

	@Operation(summary = "フォローを解除する")
	@DeleteMapping("/follow")
	public FollowResponse unfollow(@AuthenticationPrincipal Long userId, @PathVariable String username) {
		return followService.unfollow(userId, username);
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
