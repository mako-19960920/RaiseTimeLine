package com.raisetimeline.post.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.LocalDateTime;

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
 * 新しい投稿の数を返す API のテスト（docs/features/timeline.md の 2.3。タイムラインの「N件の新しい投稿があります」に使う）。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
@Transactional
class NewPostCountApiTest {

	/** 画面に出ている一番新しい投稿の日時、という想定 */
	private static final LocalDateTime SINCE = LocalDateTime.of(2026, 12, 19, 10, 0, 0, 123_456_000);

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TestUsers testUsers;

	private User taro;
	private User hanako;
	private User jiro;

	@BeforeEach
	void setUp() {
		taro = testUsers.create("taro");
		hanako = testUsers.create("hanako");
		jiro = testUsers.create("jiro");
		// taro は hanako だけをフォローしている
		jdbc.update("INSERT INTO follows (follower_id, following_id) VALUES (?, ?)", taro.getId(), hanako.getId());
	}

	@Test
	void sinceより後の投稿だけを数える() throws Exception {
		insertPost(hanako, SINCE.minusSeconds(1));
		insertPost(hanako, SINCE);
		insertPost(hanako, SINCE.plusNanos(1_000));
		insertPost(jiro, SINCE.plusMinutes(1));

		count("?since=2026-12-19T10:00:00.123456").andExpect(status().isOk())
				.andExpect(jsonPath("$.count").value(2));
	}

	@Test
	void タイムラインの投稿の日時をそのまま渡すと一番上の投稿は数えない() throws Exception {
		jdbc.update("INSERT INTO posts (user_id, content) VALUES (?, '今の一番上')", hanako.getId());
		String page = mockMvc.perform(get("/api/timeline/all").header(HttpHeaders.AUTHORIZATION, testUsers.bearer(taro)))
				.andReturn().getResponse().getContentAsString();
		String createdAt = JsonPath.read(page, "$.posts[0].createdAt");

		count("?since=" + createdAt).andExpect(jsonPath("$.count").value(0));
	}

	@Test
	void フォロー中はフォローしている人と自分の投稿だけを数える() throws Exception {
		insertPost(taro, SINCE.plusMinutes(1));
		insertPost(hanako, SINCE.plusMinutes(2));
		insertPost(jiro, SINCE.plusMinutes(3));

		count("?since=2026-12-19T10:00:00.123456&tab=following").andExpect(jsonPath("$.count").value(2));
		count("?since=2026-12-19T10:00:00.123456&tab=all").andExpect(jsonPath("$.count").value(3));
	}

	@Test
	void sinceが無ければすべての投稿を数える() throws Exception {
		insertPost(hanako, SINCE);
		insertPost(jiro, SINCE.plusMinutes(1));

		count("").andExpect(jsonPath("$.count").value(2));
		count("?tab=following").andExpect(jsonPath("$.count").value(1));
	}

	@Test
	void sinceが日時でなければ400() throws Exception {
		count("?since=abc").andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
	}

	@Test
	void tabがallとfollowing以外なら400() throws Exception {
		count("?tab=user").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("tab は all か following にしてください"));
	}

	@Test
	void ログインしていないと401() throws Exception {
		mockMvc.perform(get("/api/posts/new-count"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("ログインしてください"));
	}

	private ResultActions count(String query) throws Exception {
		return mockMvc.perform(
				get("/api/posts/new-count" + query).header(HttpHeaders.AUTHORIZATION, testUsers.bearer(taro)));
	}

	private void insertPost(User user, LocalDateTime createdAt) {
		Timestamp at = Timestamp.valueOf(createdAt);
		jdbc.update("INSERT INTO posts (user_id, content, created_at, updated_at) VALUES (?, '投稿', ?, ?)",
				user.getId(), at, at);
	}
}
