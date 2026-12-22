package com.raisetimeline.like.controller;

import static com.raisetimeline.LogCapture.mdc;
import static com.raisetimeline.LogCapture.value;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.raisetimeline.LogCapture;
import com.raisetimeline.TestUsers;
import com.raisetimeline.TestcontainersConfiguration;
import com.raisetimeline.entity.User;

import ch.qos.logback.classic.spi.ILoggingEvent;

/**
 * 投稿へのいいねの API のテスト（docs/features/like.md の 2.1〜2.4・5）。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
@Transactional
class PostLikeApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TestUsers testUsers;

	private User taro;
	private User hanako;
	private long postId;

	/** このアプリのログを、出来事のまま受け取る（成功のログのテストで使う） */
	private LogCapture logs;

	@BeforeEach
	void startLogCapture() {
		logs = LogCapture.app();
	}

	@AfterEach
	void stopLogCapture() {
		logs.close();
	}

	@BeforeEach
	void setUp() {
		taro = testUsers.create("taro");
		hanako = testUsers.create("hanako");
		postId = insertPost(taro, "こんにちは");
	}

	@Test
	void いいねすると数が増えて取り消すと減る() throws Exception {
		perform(hanako, post("/api/posts/{id}/like", postId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.likeCount").value(1))
				.andExpect(jsonPath("$.liked").value(true));
		// 自分の投稿にもいいねできる
		perform(taro, post("/api/posts/{id}/like", postId)).andExpect(jsonPath("$.likeCount").value(2));

		perform(hanako, delete("/api/posts/{id}/like", postId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.likeCount").value(1))
				.andExpect(jsonPath("$.liked").value(false));
	}

	@Test
	void 同じ投稿に2回いいねしても1件だけ() throws Exception {
		perform(hanako, post("/api/posts/{id}/like", postId));

		perform(hanako, post("/api/posts/{id}/like", postId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.likeCount").value(1))
				.andExpect(jsonPath("$.liked").value(true));
		assertThat(likeCount()).isEqualTo(1);
	}

	@Test
	void いいねしていない投稿を取り消してもエラーにならない() throws Exception {
		perform(taro, post("/api/posts/{id}/like", postId));

		perform(hanako, delete("/api/posts/{id}/like", postId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.likeCount").value(1))
				.andExpect(jsonPath("$.liked").value(false));
	}

	@Test
	void 投稿にいいね数と自分がいいね済みかが入る() throws Exception {
		perform(hanako, post("/api/posts/{id}/like", postId));

		perform(hanako, get("/api/posts/{id}", postId))
				.andExpect(jsonPath("$.likeCount").value(1))
				.andExpect(jsonPath("$.liked").value(true));
		// ほかの人のいいねは、数にだけ入る
		perform(taro, get("/api/posts/{id}", postId))
				.andExpect(jsonPath("$.likeCount").value(1))
				.andExpect(jsonPath("$.liked").value(false));
	}

	@Test
	void タイムラインにもいいね数と自分がいいね済みかが入る() throws Exception {
		long second = insertPost(taro, "2番目");
		insertPost(taro, "3番目");
		perform(hanako, post("/api/posts/{id}/like", postId));
		perform(taro, post("/api/posts/{id}/like", postId));
		perform(taro, post("/api/posts/{id}/like", second));

		perform(hanako, get("/api/timeline/all"))
				.andExpect(jsonPath("$.posts[*].likeCount", contains(0, 1, 2)))
				.andExpect(jsonPath("$.posts[*].liked", contains(false, false, true)));
	}

	@Test
	void 投稿を編集してもいいねは残る() throws Exception {
		perform(hanako, post("/api/posts/{id}/like", postId));

		perform(taro, multipart(HttpMethod.PUT, "/api/posts/{id}", postId).param("content", "直しました"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.likeCount").value(1))
				.andExpect(jsonPath("$.liked").value(false));
	}

	@Test
	void 投稿を削除するといいねも消える() throws Exception {
		perform(hanako, post("/api/posts/{id}/like", postId));

		perform(taro, delete("/api/posts/{id}", postId)).andExpect(status().isNoContent());

		assertThat(likeCount()).isZero();
	}

	@Test
	void 無い投稿へのいいねと取り消しは404() throws Exception {
		for (ResultActions result : new ResultActions[] { perform(taro, post("/api/posts/999999/like")),
				perform(taro, delete("/api/posts/999999/like")) }) {
			result.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.status").value(404))
					.andExpect(jsonPath("$.message").value("投稿が見つかりません"));
		}
	}

	@Test
	void ログインしていないと401() throws Exception {
		mockMvc.perform(post("/api/posts/{id}/like", postId)).andExpect(status().isUnauthorized());
		mockMvc.perform(delete("/api/posts/{id}/like", postId)).andExpect(status().isUnauthorized());
		assertThat(likeCount()).isZero();
	}

	private ResultActions perform(User user, AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, testUsers.bearer(user)));
	}

	private long insertPost(User user, String content) {
		return jdbc.queryForObject("INSERT INTO posts (user_id, content) VALUES (?, ?) RETURNING id", Long.class,
				user.getId(), content);
	}
	// ---------- 成功のログ（ログ設計書「10.2」） ----------

	@Test
	void いいねと取り消しができたらINFOで投稿のIDを出し無い投稿では出さない() throws Exception {
		perform(hanako, post("/api/posts/{id}/like", postId)).andExpect(status().isOk());
		perform(hanako, delete("/api/posts/{id}/like", postId)).andExpect(status().isOk());

		ILoggingEvent like = logs.event("いいねしました");
		assertThat(value(like, "event.action")).isEqualTo("post-like");
		assertThat(value(like, "post.id")).isEqualTo(postId);
		assertThat(mdc(like, "user.id")).isEqualTo(String.valueOf(hanako.getId()));
		assertThat(value(logs.event("いいねを取り消しました"), "event.action")).isEqualTo("post-unlike");

		logs.clear();
		perform(hanako, post("/api/posts/999999/like")).andExpect(status().isNotFound());
		assertThat(logs.messages()).doesNotContain("いいねしました");
	}


	private int likeCount() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM likes", Integer.class);
	}
}
