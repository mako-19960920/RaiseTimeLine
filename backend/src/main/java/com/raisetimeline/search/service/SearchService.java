package com.raisetimeline.search.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.raisetimeline.common.dto.UserCardResponse;
import com.raisetimeline.entity.User;
import com.raisetimeline.search.dto.UserSearchResponse;
import com.raisetimeline.search.repository.SearchMapper;

/**
 * ユーザー検索と、おすすめユーザー（docs/features/user-search.md）。
 */
@Service
public class SearchService {

	/** 検索で1回に返す人数 */
	static final int PAGE_SIZE = 20;

	/** 1人多く読み、21人目がいれば「続きがある」と分かる */
	private static final int LIMIT = PAGE_SIZE + 1;

	/** おすすめユーザーの人数 */
	private static final int RECOMMEND_LIMIT = 10;

	private final SearchMapper searchMapper;

	public SearchService(SearchMapper searchMapper) {
		this.searchMapper = searchMapper;
	}

	/**
	 * ユーザー名か表示名の部分一致で探す。自分も含む。検索語が空なら、だれも返さない（1文字以上で検索する決まり）。
	 * afterUsername は「このユーザー名より後の人を返す」（空の文字列なら最初から）。
	 */
	public UserSearchResponse searchUsers(String query, String afterUsername) {
		String word = query.strip();
		if (word.isEmpty()) {
			return new UserSearchResponse(List.of(), false);
		}
		List<User> found = searchMapper.findByName("%" + escapeLike(word) + "%", afterUsername, LIMIT);
		List<UserCardResponse> users = found.stream().limit(PAGE_SIZE).map(UserCardResponse::from).toList();
		return new UserSearchResponse(users, found.size() > PAGE_SIZE);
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
