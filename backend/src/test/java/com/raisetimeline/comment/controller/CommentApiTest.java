package com.raisetimeline.comment.controller;

import static com.raisetimeline.LogCapture.mdc;
import static com.raisetimeline.LogCapture.value;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.raisetimeline.LogCapture;
import com.raisetimeline.TestUsers;
import com.raisetimeline.TestcontainersConfiguration;
import com.raisetimeline.entity.User;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;

/**
 * コメント・返信と、コメントへのいいねの API のテスト。
 * エラーの文言は、docs/features/comment.md と like.md の「5. エラーケース」と同じかを確かめる。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
@Transactional
class CommentApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TestUsers testUsers;

	private User taro;
	private User hanako;
	/** taro の投稿 */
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
		postId = insertPost("こんにちは");
	}

	// ---------- コメント・返信する ----------

	@Test
	void コメントできる() throws Exception {
		comment(hanako, postId, "いいですね", null)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.parentCommentId").isEmpty())
				.andExpect(jsonPath("$.content").value("いいですね"))
				.andExpect(jsonPath("$.createdAt").isNotEmpty())
				.andExpect(jsonPath("$.likeCount").value(0))
				.andExpect(jsonPath("$.liked").value(false))
				.andExpect(jsonPath("$.user.username").value("hanako"))
				.andExpect(jsonPath("$.user.displayName").value("hanakoさん"))
				.andExpect(jsonPath("$.user.email").doesNotExist());
	}

	@Test
	void 返信への返信もできて一覧は古い順に返る() throws Exception {
		long first = idOf(comment(hanako, postId, "1番目", null));
		long second = idOf(comment(hanako, postId, "2番目", null));
		long reply = idOf(comment(taro, postId, "1番目への返信", first));
		comment(hanako, postId, "返信への返信", reply).andExpect(status().isCreated());

		perform(taro, get("/api/posts/{id}/comments", postId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[*].content", contains("1番目", "2番目", "1番目への返信", "返信への返信")))
				.andExpect(jsonPath("$[1].id").value(second))
				.andExpect(jsonPath("$[2].parentCommentId").value(first))
				.andExpect(jsonPath("$[3].parentCommentId").value(reply));
	}

	@Test
	void コメント数は返信も含めて投稿とタイムラインに入る() throws Exception {
		insertPost("コメントの無い投稿");
		comment(hanako, postId, "返信", idOf(comment(hanako, postId, "コメント", null)));

		perform(taro, get("/api/posts/{id}", postId)).andExpect(jsonPath("$.commentCount").value(2));
		perform(taro, get("/api/timeline/all")).andExpect(jsonPath("$.posts[*].commentCount", contains(0, 2)));
	}

	@Test
	void ほかの投稿のコメントは一覧に入らない() throws Exception {
		comment(hanako, insertPost("別の投稿"), "別の投稿へのコメント", null);

		perform(taro, get("/api/posts/{id}/comments", postId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(0)));
	}

	@ParameterizedTest
	@ValueSource(strings = { "", " ", "\\n\\n", "　" })
	void 未入力か空白だけなら400(String content) throws Exception {
		comment(hanako, postId, content, null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("コメントを入力してください"));
	}

	@Test
	void 本文を送らないと400() throws Exception {
		perform(hanako, post("/api/posts/{id}/comments", postId).contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("コメントを入力してください"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "あ", "😀" })
	void 絵文字も1文字と数えて280文字まで(String letter) throws Exception {
		comment(hanako, postId, letter.repeat(280), null).andExpect(status().isCreated());

		comment(hanako, postId, letter.repeat(281), null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("コメントは280文字以内で入力してください"));
	}

	@Test
	void 無い投稿へのコメントと一覧は404() throws Exception {
		comment(hanako, 999999, "こんにちは", null)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("投稿が見つかりません"));
		perform(hanako, get("/api/posts/999999/comments"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("投稿が見つかりません"));
	}

	@Test
	void 返信先が無いか別の投稿のコメントなら404() throws Exception {
		long other = idOf(comment(hanako, insertPost("別の投稿"), "別の投稿へのコメント", null));

		for (long parentId : new long[] { 999999, other }) {
			comment(hanako, postId, "返信", parentId)
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.message").value("返信先のコメントが見つかりません"));
		}
	}

	// ---------- 削除する ----------

	@Test
	void 自分のコメントを削除すると返信といいねも消える() throws Exception {
		long target = idOf(comment(hanako, postId, "消すコメント", null));
		long reply = idOf(comment(taro, postId, "返信", target));
		long deep = idOf(comment(taro, postId, "返信への返信", reply));
		comment(taro, postId, "残るコメント", null);
		like(taro, target);
		like(hanako, deep);

		perform(hanako, delete("/api/comments/{id}", target)).andExpect(status().isNoContent());

		perform(taro, get("/api/posts/{id}/comments", postId))
				.andExpect(jsonPath("$[*].content", contains("残るコメント")));
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM comment_likes", Integer.class)).isZero();
	}

	@Test
	void 投稿の持ち主でもほかの人のコメントは削除できない() throws Exception {
		long id = idOf(comment(hanako, postId, "花子のコメント", null));

		perform(taro, delete("/api/comments/{id}", id))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.message").value("このコメントは削除できません"));
		perform(taro, get("/api/posts/{id}/comments", postId)).andExpect(jsonPath("$", hasSize(1)));
	}

	@Test
	void 無いコメントの削除は404() throws Exception {
		perform(taro, delete("/api/comments/999999"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("コメントが見つかりません"));
	}

	// ---------- コメントへのいいね ----------

	@Test
	void コメントにいいねして取り消せる() throws Exception {
		long id = idOf(comment(hanako, postId, "コメント", null));
		// 自分のコメントにもいいねできる
		like(hanako, id).andExpect(jsonPath("$.likeCount").value(1));
		// 2回続けても1件だけ
		like(taro, id).andExpect(jsonPath("$.likeCount").value(2)).andExpect(jsonPath("$.liked").value(true));
		like(taro, id).andExpect(status().isOk()).andExpect(jsonPath("$.likeCount").value(2));

		perform(taro, get("/api/posts/{id}/comments", postId))
				.andExpect(jsonPath("$[0].likeCount").value(2))
				.andExpect(jsonPath("$[0].liked").value(true));
		perform(taro, delete("/api/comments/{id}/like", id))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.likeCount").value(1))
				.andExpect(jsonPath("$.liked").value(false));
		perform(taro, get("/api/posts/{id}/comments", postId)).andExpect(jsonPath("$[0].liked").value(false));
		// 投稿へのいいねとは別に数える
		perform(taro, get("/api/posts/{id}", postId)).andExpect(jsonPath("$.likeCount").value(0));
	}

	@Test
	void 無いコメントへのいいねと取り消しは404() throws Exception {
		like(taro, 999999)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("コメントが見つかりません"));
		perform(taro, delete("/api/comments/999999/like"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("コメントが見つかりません"));
	}

	@Test
	void ログインしていないとどれも401() throws Exception {
		long id = idOf(comment(hanako, postId, "コメント", null));

		mockMvc.perform(get("/api/posts/{id}/comments", postId)).andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/posts/{id}/comments", postId).contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\":\"a\"}")).andExpect(status().isUnauthorized());
		mockMvc.perform(delete("/api/comments/{id}", id)).andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/comments/{id}/like", id)).andExpect(status().isUnauthorized());
		mockMvc.perform(delete("/api/comments/{id}/like", id)).andExpect(status().isUnauthorized());
	}

	// ---------- 成功のログ（ログ設計書「10.2」） ----------

	@Test
	void コメントできたらINFOでコメントと投稿のIDを出し本文は出さない() throws Exception {
		long id = idOf(comment(hanako, postId, "ログに出してはいけないコメント", null).andExpect(status().isCreated()));

		ILoggingEvent event = logs.event("コメントしました");
		assertThat(event.getLevel()).isEqualTo(Level.INFO);
		assertThat(value(event, "event.action")).isEqualTo("comment-create");
		assertThat(value(event, "comment.id")).isEqualTo(id);
		assertThat(value(event, "post.id")).isEqualTo(postId);
		assertThat(mdc(event, "user.id")).isEqualTo(String.valueOf(hanako.getId()));
		assertThat(mdc(event, "trace.id")).matches("[0-9a-f]{32}");
		assertThat(logs.everything()).doesNotContain("ログに出してはいけないコメント");
	}

	@Test
	void ほかの人のコメントの削除は403で成功のログは出さず自分のコメントなら出す() throws Exception {
		long id = idOf(comment(hanako, postId, "はなこのコメント", null));

		perform(taro, delete("/api/comments/{id}", id)).andExpect(status().isForbidden());
		assertThat(logs.messages()).doesNotContain("コメントを削除しました");

		perform(hanako, delete("/api/comments/{id}", id)).andExpect(status().isNoContent());
		ILoggingEvent event = logs.event("コメントを削除しました");
		assertThat(value(event, "event.action")).isEqualTo("comment-delete");
		assertThat(value(event, "comment.id")).isEqualTo(id);
	}

	// ---------- 手伝い ----------

	private ResultActions comment(User user, long postId, String content, Long parentId) throws Exception {
		return perform(user, post("/api/posts/{id}/comments", postId).contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\":\"" + content + "\",\"parentCommentId\":" + parentId + "}"));
	}

	private ResultActions like(User user, long commentId) throws Exception {
		return perform(user, post("/api/comments/{id}/like", commentId));
	}

	private ResultActions perform(User user, AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, testUsers.bearer(user)));
	}

	private long insertPost(String content) {
		return jdbc.queryForObject("INSERT INTO posts (user_id, content) VALUES (?, ?) RETURNING id", Long.class,
				taro.getId(), content);
	}

	private static long idOf(ResultActions result) throws Exception {
		return JsonPath.<Number>read(result.andReturn().getResponse().getContentAsString(), "$.id").longValue();
	}
}
