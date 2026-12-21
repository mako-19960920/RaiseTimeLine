package com.raisetimeline.search.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.raisetimeline.common.dto.UserCardResponse;
import com.raisetimeline.entity.User;
import com.raisetimeline.search.dto.UserSearchResponse;
import com.raisetimeline.search.repository.SearchMapper;

/**
 * ユーザー検索と、おすすめユーザーの処理のテスト（docs/features/user-search.md）。DB を偽物（モック）に取り替えて確かめる。
 */
class SearchServiceTest {

	/** 検索は20人ずつ返す。続きがあるかを知るために、DB からは1人多く読む */
	private static final int LIMIT = 21;

	private final SearchMapper searchMapper = mock(SearchMapper.class);
	private final SearchService searchService = new SearchService(searchMapper);

	/** 3つ目は、全角の空白 */
	@ParameterizedTest
	@ValueSource(strings = { "", " ", "\u3000" })
	void 検索語が空ならDBを調べずに空の一覧を返す(String query) {
		assertThat(searchService.searchUsers(query, "")).isEqualTo(new UserSearchResponse(List.of(), false));
		verifyNoInteractions(searchMapper);
	}

	/** % と _ は、SQL の LIKE では特別な意味になるので、前に \ を付けて、ただの文字として探す */
	@ParameterizedTest
	@CsvSource({
			"taro, %taro%",
			"' taro ', %taro%",
			"100%, %100\\%%",
			"a_b, %a\\_b%",
			"a\\b, %a\\\\b%" })
	void 前後の空白を取り記号はただの文字として探す(String query, String pattern) {
		searchService.searchUsers(query, "");

		verify(searchMapper).findByName(pattern, "", LIMIT);
	}

	@Test
	void ちょうど20人なら続きは無い() {
		given(searchMapper.findByName("%user%", "", LIMIT)).willReturn(users(20));

		UserSearchResponse response = searchService.searchUsers("user", "");

		assertThat(response.users()).hasSize(20);
		assertThat(response.hasMore()).isFalse();
	}

	@Test
	void 二十一人いれば20人だけ返し続きがあると伝える() {
		given(searchMapper.findByName("%user%", "", LIMIT)).willReturn(users(21));

		UserSearchResponse response = searchService.searchUsers("user", "");

		assertThat(response.users()).extracting(UserCardResponse::id)
				.containsExactlyElementsOf(LongStream.rangeClosed(1, 20).boxed().toList());
		assertThat(response.hasMore()).isTrue();
	}

	@Test
	void 続きを読むときは渡されたユーザー名より後を読む() {
		given(searchMapper.findByName("%user%", "user20", LIMIT)).willReturn(users(1));

		assertThat(searchService.searchUsers("user", "user20").users()).hasSize(1);
	}

	@Test
	void おすすめは10人までを読む() {
		given(searchMapper.findRecommended(1L, 10)).willReturn(users(10));

		assertThat(searchService.recommendedUsers(1L)).hasSize(10);
	}

	private static List<User> users(int count) {
		return LongStream.rangeClosed(1, count).mapToObj(id -> {
			User user = new User();
			user.setId(id);
			user.setUsername("user" + id);
			return user;
		}).toList();
	}
}
