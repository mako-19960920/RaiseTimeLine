package com.raisetimeline.timeline.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
 * 全体タイムラインの API のテスト（docs/features/timeline.md の 2.1・2.3）。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
@Transactional
class TimelineApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TestUsers testUsers;

	private User taro;
	private User hanako;

	@BeforeEach
	void setUp() {
		taro = testUsers.create("taro");
		hanako = testUsers.create("hanako");
	}

	@Test
	void 投稿が無ければ空の一覧が返る() throws Exception {
		all("").andExpect(status().isOk())
				.andExpect(jsonPath("$.posts", hasSize(0)))
				.andExpect(jsonPath("$.hasMore").value(false));
	}

	@Test
	void 全員の投稿が新しい順に投稿した人の情報つきで返る() throws Exception {
		insertPost(taro, "1番目");
		insertPost(hanako, "2番目");
		insertPost(taro, "3番目");

		all("").andExpect(status().isOk())
				.andExpect(jsonPath("$.posts[*].content", contains("3番目", "2番目", "1番目")))
				.andExpect(jsonPath("$.posts[*].user.username", contains("taro", "hanako", "taro")))
				.andExpect(jsonPath("$.posts[1].user.displayName").value("hanakoさん"))
				.andExpect(jsonPath("$.hasMore").value(false));
	}

	@Test
	void ちょうど20件なら続きは無い() throws Exception {
		insertPosts(20);

		all("").andExpect(jsonPath("$.posts", hasSize(20)))
				.andExpect(jsonPath("$.hasMore").value(false));
	}

	@Test
	void 二十件ずつ返り続きは重ならずに読める() throws Exception {
		insertPosts(21);

		String first = all("").andExpect(jsonPath("$.posts", hasSize(20)))
				.andExpect(jsonPath("$.posts[0].content").value("投稿21"))
				.andExpect(jsonPath("$.posts[19].content").value("投稿2"))
				.andExpect(jsonPath("$.hasMore").value(true))
				.andReturn().getResponse().getContentAsString();
		Number lastId = JsonPath.read(first, "$.posts[19].id");

		// 続きを読む前に新しい投稿が増えても、ずれない
		insertPost(hanako, "あとから増えた投稿");
		all("?beforeId=" + lastId)
				.andExpect(jsonPath("$.posts[*].content", contains("投稿1")))
				.andExpect(jsonPath("$.hasMore").value(false));
	}

	@Test
	void beforeIdが数字でなければ400() throws Exception {
		all("?beforeId=abc").andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
	}

	@Test
	void ログインしていないと401() throws Exception {
		mockMvc.perform(get("/api/timeline/all"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("ログインしてください"));
	}

	private ResultActions all(String query) throws Exception {
		return mockMvc.perform(
				get("/api/timeline/all" + query).header(HttpHeaders.AUTHORIZATION, testUsers.bearer(taro)));
	}

	private void insertPosts(int count) {
		for (int i = 1; i <= count; i++) {
			insertPost(taro, "投稿" + i);
		}
	}

	private void insertPost(User user, String content) {
		jdbc.update("INSERT INTO posts (user_id, content) VALUES (?, ?)", user.getId(), content);
	}
}
