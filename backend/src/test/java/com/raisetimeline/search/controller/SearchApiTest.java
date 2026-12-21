package com.raisetimeline.search.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.raisetimeline.TestUsers;
import com.raisetimeline.TestcontainersConfiguration;
import com.raisetimeline.entity.User;

/**
 * ユーザー検索と、おすすめユーザーの API のテスト（docs/features/user-search.md）。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
@Transactional
class SearchApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TestUsers testUsers;

	private User taro;

	@BeforeEach
	void setUp() {
		taro = createUser("taro", "太郎", "よろしく");
	}

	// ---------- ユーザー検索 ----------

	@Test
	void ユーザー名の一部で探せて自分も含まれる() throws Exception {
		createUser("kentaro", "健", null);
		createUser("hanako", "花子", null);

		search("TAR")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.users[*].username", contains("kentaro", "taro")))
				.andExpect(jsonPath("$.users[1].displayName").value("太郎"))
				.andExpect(jsonPath("$.users[1].bio").value("よろしく"))
				.andExpect(jsonPath("$.users[1].email").doesNotExist());
	}

	@Test
	void 表示名の一部でも前後に空白があっても探せる() throws Exception {
		createUser("hanako", "山田 花子", null);

		search(" 花 ").andExpect(jsonPath("$.users[*].username", contains("hanako")));
		search("田 花").andExpect(jsonPath("$.users[*].username", contains("hanako")));
	}

	@Test
	void 記号は特別な意味にせずただの文字として探す() throws Exception {
		createUser("a_b", "100%の人", null);
		createUser("axb", "\\円\\", null);

		search("a_b").andExpect(jsonPath("$.users[*].username", contains("a_b")));
		search("%").andExpect(jsonPath("$.users[*].username", contains("a_b")));
		search("\\").andExpect(jsonPath("$.users[*].username", contains("axb")));
		search("' OR 1=1 --").andExpect(status().isOk()).andExpect(jsonPath("$.users", hasSize(0)));
	}

	@ParameterizedTest
	@ValueSource(strings = { "", " ", "　", "だれもいない" })
	void 空か合う人がいなければ空の一覧が返る(String word) throws Exception {
		search(word).andExpect(status().isOk()).andExpect(jsonPath("$.users", hasSize(0)));
	}

	@Test
	void 二十人ずつ返り続きを読むと重なりも抜けもなくユーザー名の順に並ぶ() throws Exception {
		// 大文字小文字・数字・アンダースコアが混ざっても、続きの位置がずれない
		List<String> usernames = new ArrayList<>();
		for (int i = 1; i <= 41; i++) {
			usernames.add(List.of("Mix_", "mix", "MIX0", "miX_a").get(i % 4) + i);
		}
		for (String username : usernames) {
			createUser(username, "混ざった人", null);
		}
		createUser("other", "ほかの人", null);

		List<String> read = new ArrayList<>();
		List<Integer> sizes = new ArrayList<>();
		boolean hasMore = true;
		while (hasMore && sizes.size() < 10) {
			String body = search("混ざった", read.isEmpty() ? "" : read.getLast()).andExpect(status().isOk()).andReturn()
					.getResponse().getContentAsString(StandardCharsets.UTF_8);
			List<String> page = JsonPath.read(body, "$.users[*].username");
			read.addAll(page);
			sizes.add(page.size());
			hasMore = JsonPath.read(body, "$.hasMore");
		}

		assertThat(sizes).containsExactly(20, 20, 1);
		assertThat(read).containsExactlyInAnyOrderElementsOf(usernames);
		assertThat(read).isEqualTo(jdbc.queryForList(
				"SELECT username FROM users WHERE display_name = '混ざった人' ORDER BY LOWER(username)", String.class));
	}

	@Test
	void ちょうど20人なら続きは無い() throws Exception {
		for (int i = 1; i <= 20; i++) {
			createUser("user" + i, "ユーザー", null);
		}

		search("ユーザー").andExpect(jsonPath("$.users", hasSize(20))).andExpect(jsonPath("$.hasMore").value(false));
	}

	// ---------- おすすめユーザー ----------

	@Test
	void おすすめは自分とフォロー済みを除いて新しい順に返る() throws Exception {
		User first = createUser("first", "1", null);
		User followed = createUser("followed", "2", null);
		createUser("third", "3", "三番目です");
		follow(taro, followed);
		// 相手からフォローされているだけの人は、おすすめに出る
		follow(first, taro);

		recommended()
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[*].username", contains("third", "first")))
				.andExpect(jsonPath("$[0].bio").value("三番目です"));
	}

	@Test
	void おすすめは10人まで() throws Exception {
		for (int i = 1; i <= 11; i++) {
			createUser("user" + i, "ユーザー", null);
		}

		recommended().andExpect(jsonPath("$", hasSize(10)))
				.andExpect(jsonPath("$[0].username").value("user11"))
				.andExpect(jsonPath("$[9].username").value("user2"));
	}

	@Test
	void ログインしていないと401() throws Exception {
		mockMvc.perform(get("/api/search/users").param("q", "taro")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/recommended-users")).andExpect(status().isUnauthorized());
	}

	// ---------- 手伝い ----------

	private ResultActions search(String word) throws Exception {
		return search(word, "");
	}

	private ResultActions search(String word, String afterUsername) throws Exception {
		return mockMvc.perform(get("/api/search/users").param("q", word).param("afterUsername", afterUsername)
				.header(HttpHeaders.AUTHORIZATION, testUsers.bearer(taro)));
	}

	private ResultActions recommended() throws Exception {
		return mockMvc.perform(
				get("/api/recommended-users").header(HttpHeaders.AUTHORIZATION, testUsers.bearer(taro)));
	}

	private User createUser(String username, String displayName, String bio) {
		User user = testUsers.create(username);
		jdbc.update("UPDATE users SET display_name = ?, bio = ? WHERE id = ?", displayName, bio, user.getId());
		return user;
	}

	private void follow(User follower, User following) {
		jdbc.update("INSERT INTO follows (follower_id, following_id) VALUES (?, ?)", follower.getId(),
				following.getId());
	}
}
