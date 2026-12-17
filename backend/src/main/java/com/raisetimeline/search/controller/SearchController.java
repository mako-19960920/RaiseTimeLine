package com.raisetimeline.search.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.raisetimeline.common.dto.UserCardResponse;
import com.raisetimeline.search.service.SearchService;

/**
 * ユーザー検索の API。ログインが必要。
 * - GET /api/search/users?q=検索語：ユーザー検索
 * - GET /api/recommended-users：おすすめユーザー
 */
@RestController
@RequestMapping("/api")
public class SearchController {

	private final SearchService searchService;

	public SearchController(SearchService searchService) {
		this.searchService = searchService;
	}

	@GetMapping("/search/users")
	public List<UserCardResponse> searchUsers(@RequestParam(defaultValue = "") String q) {
		return searchService.searchUsers(q);
	}

	@GetMapping("/recommended-users")
	public List<UserCardResponse> recommendedUsers(@AuthenticationPrincipal Long userId) {
		return searchService.recommendedUsers(userId);
	}
}
