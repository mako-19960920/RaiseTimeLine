package com.raisetimeline.search.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.raisetimeline.common.dto.UserCardResponse;
import com.raisetimeline.search.dto.UserSearchResponse;
import com.raisetimeline.search.service.SearchService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * ユーザー検索の API。ログインが必要。
 * - GET /api/search/users?q=検索語：ユーザー検索（20人ずつ。続きは &afterUsername=最後の人のユーザー名）
 * - GET /api/recommended-users：おすすめユーザー
 */
@Tag(name = "検索")
@RestController
@RequestMapping("/api")
public class SearchController {

	private final SearchService searchService;

	public SearchController(SearchService searchService) {
		this.searchService = searchService;
	}

	@Operation(summary = "ユーザー検索（20人ずつ。続きは afterUsername に最後の人のユーザー名を入れる）")
	@GetMapping("/search/users")
	public UserSearchResponse searchUsers(@RequestParam(defaultValue = "") String q,
			@RequestParam(defaultValue = "") String afterUsername) {
		return searchService.searchUsers(q, afterUsername);
	}

	@Operation(summary = "おすすめユーザー")
	@GetMapping("/recommended-users")
	public List<UserCardResponse> recommendedUsers(@AuthenticationPrincipal Long userId) {
		return searchService.recommendedUsers(userId);
	}
}
