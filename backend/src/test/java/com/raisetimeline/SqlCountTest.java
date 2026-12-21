package com.raisetimeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.raisetimeline.entity.User;

/**
 * SQL の回数のテスト。一覧の件数が1件でも20件でも、SQL の回数が変わらない（N+1 問題が起きていない）ことを確かめる。
 * 投稿とコメントには、1件ごとに別の人の名前・コメント・返信・いいねを付ける。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestUsers.class, SqlCounter.class })
@ActiveProfiles("test")
@Transactional
class SqlCountTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TestUsers testUsers;

	@Autowired
	private SqlCounter sqlCounter;

	/** 見ている人 */
	private User viewer;

	@BeforeEach
	void setUp() {
		viewer = testUsers.create("viewer");
	}

	// ---------- 一覧：件数が増えても、回数は変わらない ----------

	@ParameterizedTest
	@ValueSource(ints = { 1, 20 })
	void 全体タイムラインは件数に関係なくSQLが1回(int size) throws Exception {
		insertPostsByDifferentUsers(size);

		String body = send(get("/api/timeline/all"));

		assertThat(JsonPath.<Integer>read(body, "$.posts.length()")).isEqualTo(size);
		assertThat(JsonPath.<Integer>read(body, "$.posts[0].likeCount")).isEqualTo(1);
		assertThat(JsonPath.<Integer>read(body, "$.posts[0].commentCount")).isEqualTo(2);
		assertThat(sqlCounter.statements()).hasSize(1);
	}

	@ParameterizedTest
	@ValueSource(ints = { 1, 20 })
	void フォロー中タイムラインは件数に関係なくSQLが1回(int size) throws Exception {
		insertPostsByDifferentUsers(size);
		jdbc.update("INSERT INTO follows (follower_id, following_id) SELECT ?, id FROM users WHERE id != ?",
				viewer.getId(), viewer.getId());

		String body = send(get("/api/timeline/following"));

		assertThat(JsonPath.<Integer>read(body, "$.posts.length()")).isEqualTo(size);
		assertThat(sqlCounter.statements()).hasSize(1);
	}

	/** ユーザーを探す SQL と、一覧の SQL */
	@ParameterizedTest
	@ValueSource(ints = { 1, 20 })
	void プロフィールの投稿一覧は件数に関係なくSQLが2回(int size) throws Exception {
		for (int i = 0; i < size; i++) {
			insertCommentWithReply(insertPost(viewer), viewer);
		}

		String body = send(get("/api/users/viewer/posts"));

		assertThat(JsonPath.<Integer>read(body, "$.posts.length()")).isEqualTo(size);
		assertThat(sqlCounter.statements()).hasSize(2);
	}

	/** 投稿があるかを確かめる SQL と、コメントと返信をまとめて読む SQL */
	@ParameterizedTest
	@ValueSource(ints = { 1, 20 })
	void コメント一覧は件数に関係なくSQLが2回(int size) throws Exception {
		long postId = insertPost(viewer);
		for (int i = 0; i < size; i++) {
			insertCommentWithReply(postId, testUsers.create("user" + i));
		}

		String body = send(get("/api/posts/{id}/comments", postId));

		// コメントと、その返信
		assertThat(JsonPath.<Integer>read(body, "$.length()")).isEqualTo(size * 2);
		assertThat(JsonPath.<Integer>read(body, "$[0].likeCount")).isEqualTo(1);
		assertThat(sqlCounter.statements()).hasSize(2);
	}

	/** ユーザーを探す SQL と、名前やアイコンもまとめて読む一覧の SQL。20人で続きがあっても、数える SQL は足さない */
	@ParameterizedTest
	@CsvSource({ "following, 1", "following, 21", "followers, 1", "followers, 21" })
	void フォロー一覧とフォロワー一覧は人数に関係なくSQLが2回(String tab, int size) throws Exception {
		insertFollows(tab, size);

		String body = send(get("/api/users/viewer/" + tab));

		assertThat(JsonPath.<Integer>read(body, "$.users.length()")).isEqualTo(Math.min(size, 20));
		assertThat(sqlCounter.statements()).hasSize(2);
	}

	/** フォロー数・フォロワー数・フォロー中かも、1つの SQL でまとめて読む */
	@ParameterizedTest
	@ValueSource(ints = { 1, 20 })
	void プロフィールはフォロワーの人数に関係なくSQLが1回(int size) throws Exception {
		insertFollows("followers", size);

		String body = send(get("/api/users/viewer"));

		assertThat(JsonPath.<Integer>read(body, "$.followerCount")).isEqualTo(size);
		assertThat(sqlCounter.statements()).hasSize(1);
	}

	@ParameterizedTest
	@ValueSource(ints = { 1, 21 })
	void ユーザー検索は人数に関係なくSQLが1回(int size) throws Exception {
		insertFollows("following", size);

		String body = send(get("/api/search/users").param("q", "user"));

		assertThat(JsonPath.<Integer>read(body, "$.users.length()")).isEqualTo(Math.min(size, 20));
		assertThat(sqlCounter.statements()).hasSize(1);
	}

	@ParameterizedTest
	@ValueSource(ints = { 1, 10 })
	void おすすめユーザーは人数に関係なくSQLが1回(int size) throws Exception {
		insertFollows("followers", size);

		String body = send(get("/api/recommended-users"));

		assertThat(JsonPath.<Integer>read(body, "$.length()")).isEqualTo(size);
		assertThat(sqlCounter.statements()).hasSize(1);
	}

	// ---------- 投稿の作成と編集：保存したあとに、同じ投稿を読み直さない ----------

	/** ユーザーがいるかを確かめる SQL と、追加する SQL */
	@Test
	void 投稿の作成はSQLが2回で応答は読み直したものと同じ() throws Exception {
		String created = send(multipart("/api/posts").param("content", "こんにちは"), 201);
		assertThat(sqlCounter.statements()).hasSize(2);

		assertThat(created).isEqualTo(send(get("/api/posts/{id}", idOf(created))));
	}

	/** 自分の投稿かを確かめる SQL と、変える SQL */
	@Test
	void 投稿の編集はSQLが2回で応答は読み直したものと同じ() throws Exception {
		long id = insertPost(viewer);
		insertCommentWithReply(id, testUsers.create("hanako"));
		like(id, viewer);
		// テストは全体が1つのトランザクションで NOW() が進まないので、1分前に投稿したことにする
		jdbc.update("UPDATE posts SET created_at = created_at - INTERVAL '1 minute', "
				+ "updated_at = updated_at - INTERVAL '1 minute' WHERE id = ?", id);

		String updated = send(multipart(HttpMethod.PUT, "/api/posts/{id}", id).param("content", "新しい文章"), 200);
		assertThat(sqlCounter.statements()).hasSize(2);

		assertThat(JsonPath.<Boolean>read(updated, "$.edited")).isTrue();
		assertThat(JsonPath.<Integer>read(updated, "$.commentCount")).isEqualTo(2);
		assertThat(updated).isEqualTo(send(get("/api/posts/{id}", id)));
	}

	// ---------- 準備 ----------

	/** 別々の人の投稿を size 件作り、それぞれに、コメント・返信・いいねを付ける */
	private void insertPostsByDifferentUsers(int size) {
		for (int i = 0; i < size; i++) {
			User author = testUsers.create("user" + i);
			long postId = insertPost(author);
			insertCommentWithReply(postId, author);
			like(postId, author);
		}
	}

	/** 新しいユーザーを size 人作り、見ている人がフォローする（following）か、見ている人をフォローする（followers） */
	private void insertFollows(String tab, int size) {
		for (int i = 0; i < size; i++) {
			long otherId = testUsers.create("user" + i).getId();
			boolean following = tab.equals("following");
			jdbc.update("INSERT INTO follows (follower_id, following_id) VALUES (?, ?)",
					following ? viewer.getId() : otherId, following ? otherId : viewer.getId());
		}
	}

	private long insertPost(User author) {
		return jdbc.queryForObject("INSERT INTO posts (user_id, content) VALUES (?, 'こんにちは') RETURNING id",
				Long.class, author.getId());
	}

	/** コメント（いいね1つ）と、それへの返信を作る */
	private void insertCommentWithReply(long postId, User author) {
		Long commentId = insertComment(postId, author, null);
		insertComment(postId, author, commentId);
		jdbc.update("INSERT INTO comment_likes (comment_id, user_id) VALUES (?, ?)", commentId, author.getId());
	}

	private Long insertComment(long postId, User author, Long parentId) {
		return jdbc.queryForObject("""
				INSERT INTO comments (post_id, user_id, parent_comment_id, content)
				VALUES (?, ?, ?, 'いいですね') RETURNING id
				""", Long.class, postId, author.getId(), parentId);
	}

	private void like(long postId, User user) {
		jdbc.update("INSERT INTO likes (post_id, user_id) VALUES (?, ?)", postId, user.getId());
	}

	// ---------- 送る ----------

	private String send(AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
		return send(request, 200);
	}

	/** 見ている人として API を呼び、本文を返す。SQL は、この呼び出しの分だけを数える */
	private String send(AbstractMockHttpServletRequestBuilder<?> request, int expectedStatus) throws Exception {
		request.header(HttpHeaders.AUTHORIZATION, testUsers.bearer(viewer));
		sqlCounter.reset();
		return mockMvc.perform(request).andExpect(status().is(expectedStatus)).andReturn().getResponse()
				.getContentAsString(StandardCharsets.UTF_8);
	}

	private static long idOf(String json) {
		return JsonPath.<Number>read(json, "$.id").longValue();
	}
}
