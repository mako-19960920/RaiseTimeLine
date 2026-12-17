package com.raisetimeline.search.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.raisetimeline.common.dto.UserCardResponse;
import com.raisetimeline.search.repository.SearchMapper;

/**
 * ユーザー検索と、おすすめユーザー（docs/features/user-search.md）。
 */
@Service
public class SearchService {

	/** おすすめユーザーの人数 */
	private static final int RECOMMEND_LIMIT = 10;

	private final SearchMapper searchMapper;

	public SearchService(SearchMapper searchMapper) {
		this.searchMapper = searchMapper;
	}

	/** ユーザー名か表示名の部分一致で探す。自分も含む。検索語が空なら、だれも返さない（1文字以上で検索する決まり） */
	public List<UserCardResponse> searchUsers(String query) {
		String word = query.strip();
		if (word.isEmpty()) {
			return List.of();
		}
		return searchMapper.findByName("%" + escapeLike(word) + "%").stream().map(UserCardResponse::from).toList();
	}

	/** おすすめユーザー */
	public List<UserCardResponse> recommendedUsers(Long userId) {
		return searchMapper.findRecommended(userId, RECOMMEND_LIMIT).stream().map(UserCardResponse::from).toList();
	}

	/**
	 * LIKE では、% は「何文字でも」、_ は「どれか1文字」という特別な意味になる。
	 * _ はユーザー名に使えるので、ただの文字として探せるよう、前に \ を付ける。
	 */
	private static String escapeLike(String word) {
		return word.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}
}
