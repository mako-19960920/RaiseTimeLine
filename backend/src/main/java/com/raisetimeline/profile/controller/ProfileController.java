package com.raisetimeline.profile.controller;

import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.raisetimeline.profile.dto.ProfileRequest;
import com.raisetimeline.profile.dto.ProfileResponse;
import com.raisetimeline.profile.service.ProfileService;
import com.raisetimeline.timeline.dto.TimelineResponse;
import com.raisetimeline.timeline.service.TimelineService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * プロフィールの API。ログインが必要。
 * - GET /api/users/{username}：プロフィール
 * - GET /api/users/{username}/posts：そのユーザーの投稿一覧（タイムラインと同じく20件ずつ。続きは ?beforeId=最後の投稿のID）
 * - PUT /api/profile：自分のプロフィールを編集する（アイコン画像も送るので multipart/form-data）
 * 成功のログ（INFO）は、サービスが正常に戻ったあと（DB の変更が確定したあと）に出す。途中で例外が出たときは、
 * ここまで来ないので出ない（ログ設計書「9. 成功のログとロールバック」）。値は ID だけで、本文・画像の URL は出さない。
 * トレース ID とユーザー ID は、MDC で自動で付く
 */
@Tag(name = "プロフィール")
@RestController
@RequestMapping("/api")
public class ProfileController {

	private static final Logger log = LoggerFactory.getLogger(ProfileController.class);

	private final ProfileService profileService;
	private final TimelineService timelineService;

	public ProfileController(ProfileService profileService, TimelineService timelineService) {
		this.profileService = profileService;
		this.timelineService = timelineService;
	}

	@Operation(summary = "プロフィール")
	@GetMapping("/users/{username}")
	public ProfileResponse get(@AuthenticationPrincipal Long userId, @PathVariable String username) {
		return profileService.get(userId, username);
	}

	@Operation(summary = "そのユーザーの投稿一覧（続きの読み方はタイムラインと同じ）")
	@GetMapping("/users/{username}/posts")
	public TimelineResponse posts(@AuthenticationPrincipal Long userId, @PathVariable String username,
			@RequestParam(required = false) Long beforeId) {
		return timelineService.ofUser(userId, username, beforeId);
	}

	@Operation(summary = "自分のプロフィールを編集する")
	@PutMapping(path = "/profile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ProfileResponse update(@AuthenticationPrincipal Long userId, @Valid @ModelAttribute ProfileRequest request) {
		ProfileResponse profile = profileService.update(userId, request);
		// 表示名・自己紹介・アイコンの URL は出さない。だれが編集したかは、MDC の user.id で分かる
		log.atInfo().addKeyValue("event.action", "profile-update").log("プロフィールを編集しました");
		return profile;
	}
}
