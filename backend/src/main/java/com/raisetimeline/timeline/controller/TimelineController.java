package com.raisetimeline.timeline.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.raisetimeline.timeline.dto.TimelineResponse;
import com.raisetimeline.timeline.service.TimelineService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * タイムラインの API。ログインが必要。
 * どちらも20件ずつ返す。続きは ?beforeId=最後の投稿のID を付けて呼ぶ。
 * - GET /api/timeline/all：全体タイムライン
 * - GET /api/timeline/following：フォロー中タイムライン（自分の投稿も含む）
 */
@Tag(name = "タイムライン")
@RestController
@RequestMapping("/api/timeline")
public class TimelineController {

	private final TimelineService timelineService;

	public TimelineController(TimelineService timelineService) {
		this.timelineService = timelineService;
	}

	@Operation(summary = "全体タイムライン（20件ずつ。続きは beforeId に最後の投稿の ID を入れる）")
	@GetMapping("/all")
	public TimelineResponse all(@AuthenticationPrincipal Long userId,
			@RequestParam(required = false) Long beforeId) {
		return timelineService.all(userId, beforeId);
	}

	@Operation(summary = "フォロー中タイムライン（続きの読み方は全体タイムラインと同じ）")
	@GetMapping("/following")
	public TimelineResponse following(@AuthenticationPrincipal Long userId,
			@RequestParam(required = false) Long beforeId) {
		return timelineService.following(userId, beforeId);
	}
}
