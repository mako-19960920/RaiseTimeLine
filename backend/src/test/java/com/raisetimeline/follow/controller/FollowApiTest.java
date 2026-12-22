package com.raisetimeline.follow.controller;

import static com.raisetimeline.LogCapture.mdc;
import static com.raisetimeline.LogCapture.value;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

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

import ch.qos.logback.classic.spi.ILoggingEvent;

/**
 * フォローの API と、フォロー中タイムラインのテスト（docs/features/profile.md の 2.3〜2.5、timeline.md の 2.2）。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
@Transactional
class FollowApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TestUsers testUsers;

	private User taro;
	private User hanako;
	private User jiro;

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
		jiro = testUsers.create("jiro");
	}

	@Test
	void フォローして解除できる() throws Exception {
		perform(jiro, post("/api/users/hanako/follow"));
		perform(taro, post("/api/users/hanako/follow"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.following").value(true))
				.andExpect(jsonPath("$.followerCount").value(2));

		perform(taro, get("/api/users/hanako"))
				.andExpect(jsonPath("$.following").value(true))
				.andExpect(jsonPath("$.followerCount").value(2))
				.andExpect(jsonPath("$.followingCount").value(0));
		perform(taro, get("/api/users/taro"))
				.andExpect(jsonPath("$.followerCount").value(0))
				.andExpect(jsonPath("$.followingCount").value(1));

		perform(taro, delete("/api/users/hanako/follow"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.following").value(false))
				.andExpect(jsonPath("$.followerCount").value(1));
		perform(taro, get("/api/users/hanako")).andExpect(jsonPath("$.following").value(false));
	}

	@Test
	void 二回フォローしても1件だけでフォローしていない人の解除もエラーにならない() throws Exception {
		perform(taro, post("/api/users/hanako/follow"));
		perform(taro, post("/api/users/HANAKO/follow"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.followerCount").value(1));

		perform(jiro, delete("/api/users/hanako/follow"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.followerCount").value(1));
	}

	@Test
	void 自分自身はフォローできない() throws Exception {
		perform(taro, post("/api/users/taro/follow"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("自分自身はフォローできません"));
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM follows", Integer.class)).isZero();
	}

	@Test
	void フォロー一覧とフォロワー一覧は新しい順に返る() throws Exception {
		jdbc.update("UPDATE users SET bio = 'はじめまして' WHERE id = ?", hanako.getId());
		perform(taro, post("/api/users/jiro/follow"));
		perform(taro, post("/api/users/hanako/follow"));
		perform(hanako, post("/api/users/jiro/follow"));

		// ほかの人の一覧も見られる
		perform(jiro, get("/api/users/taro/following"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.users[*].username", contains("hanako", "jiro")))
				.andExpect(jsonPath("$.users[0].id").value(hanako.getId()))
				.andExpect(jsonPath("$.users[0].displayName").value("hanakoさん"))
				.andExpect(jsonPath("$.users[0].bio").value("はじめまして"))
				.andExpect(jsonPath("$.users[0].email").doesNotExist())
				.andExpect(jsonPath("$.nextBeforeId").value(nullValue()));
		perform(jiro, get("/api/users/jiro/followers"))
				.andExpect(jsonPath("$.users[*].username", contains("hanako", "taro")));
		perform(jiro, get("/api/users/taro/followers"))
				.andExpect(jsonPath("$.users", hasSize(0)))
				.andExpect(jsonPath("$.nextBeforeId").value(nullValue()));
	}

	@ParameterizedTest
	@ValueSource(strings = { "following", "followers" })
	void 一覧は20人ずつ返り続きを読むと重なりも抜けもなく最後まで読める(String tab) throws Exception {
		List<String> newestFirst = followWithNewUsers(tab, 41);
		// ほかの人どうしのフォローは混ざらない
		perform(hanako, post("/api/users/jiro/follow"));

		List<String> read = new ArrayList<>();
		List<Integer> sizes = new ArrayList<>();
		Number beforeId = null;
		do {
			String url = "/api/users/taro/" + tab + (beforeId == null ? "" : "?beforeId=" + beforeId);
			String body = perform(jiro, get(url)).andExpect(status().isOk()).andReturn().getResponse()
					.getContentAsString(StandardCharsets.UTF_8);
			List<String> page = JsonPath.read(body, "$.users[*].username");
			read.addAll(page);
			sizes.add(page.size());
			beforeId = JsonPath.read(body, "$.nextBeforeId");
		} while (beforeId != null && sizes.size() < 10);

		assertThat(read).isEqualTo(newestFirst);
		assertThat(sizes).containsExactly(20, 20, 1);
	}

	@ParameterizedTest
	@ValueSource(strings = { "following", "followers" })
	void ちょうど20人なら続きは無い(String tab) throws Exception {
		followWithNewUsers(tab, 20);

		perform(jiro, get("/api/users/taro/" + tab))
				.andExpect(jsonPath("$.users", hasSize(20)))
				.andExpect(jsonPath("$.nextBeforeId").value(nullValue()));
	}

	@Test
	void いないユーザーはどれも404() throws Exception {
		for (ResultActions result : new ResultActions[] { perform(taro, post("/api/users/nobody/follow")),
				perform(taro, delete("/api/users/nobody/follow")), perform(taro, get("/api/users/nobody/following")),
				perform(taro, get("/api/users/nobody/followers")) }) {
			result.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.message").value("ユーザーが見つかりません"));
		}
	}

	@Test
	void ログインしていないと401() throws Exception {
		mockMvc.perform(post("/api/users/hanako/follow")).andExpect(status().isUnauthorized());
		mockMvc.perform(delete("/api/users/hanako/follow")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/users/hanako/following")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/users/hanako/followers")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/timeline/following")).andExpect(status().isUnauthorized());
	}

	// ---------- フォロー中タイムライン ----------

	@Test
	void フォロー中タイムラインにはフォローしている人と自分の投稿だけが出る() throws Exception {
		insertPost(hanako, "花子1");
		insertPost(jiro, "次郎");
		insertPost(taro, "太郎");
		insertPost(hanako, "花子2");
		perform(taro, post("/api/users/hanako/follow"));
		// 相手からフォローされているだけでは出ない
		perform(jiro, post("/api/users/taro/follow"));

		perform(taro, get("/api/timeline/following"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.posts[*].content", contains("花子2", "太郎", "花子1")))
				.andExpect(jsonPath("$.hasMore").value(false));
	}

	@Test
	void フォロー中タイムラインも20件ずつ返る() throws Exception {
		perform(taro, post("/api/users/hanako/follow"));
		for (int i = 1; i <= 21; i++) {
			insertPost(hanako, "投稿" + i);
			insertPost(jiro, "次郎" + i);
		}

		perform(taro, get("/api/timeline/following"))
				.andExpect(jsonPath("$.posts", hasSize(20)))
				.andExpect(jsonPath("$.posts[19].content").value("投稿2"))
				.andExpect(jsonPath("$.hasMore").value(true));
		long second = jdbc.queryForObject("SELECT id FROM posts WHERE content = '投稿2'", Long.class);
		perform(taro, get("/api/timeline/following?beforeId=" + second))
				.andExpect(jsonPath("$.posts[*].content", contains("投稿1")))
				.andExpect(jsonPath("$.hasMore").value(false));
	}

	private ResultActions perform(User user, AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
		return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, testUsers.bearer(user)));
	}

	/** 新しいユーザーを作り、太郎がフォローする（following）か、太郎をフォローする（followers）。名前を、フォローが新しい順に返す */
	private List<String> followWithNewUsers(String tab, int count) {
		List<String> newestFirst = new ArrayList<>();
		for (int i = 1; i <= count; i++) {
			User other = testUsers.create("user" + i);
			boolean following = tab.equals("following");
			jdbc.update("INSERT INTO follows (follower_id, following_id) VALUES (?, ?)",
					following ? taro.getId() : other.getId(), following ? other.getId() : taro.getId());
			newestFirst.addFirst(other.getUsername());
		}
		return newestFirst;
	}
	// ---------- 成功のログ（ログ設計書「10.2」） ----------

	@Test
	void フォローと解除ができたらINFOで相手のユーザー名を出し自分自身へのフォローでは出さない() throws Exception {
		perform(taro, post("/api/users/hanako/follow")).andExpect(status().isOk());
		perform(taro, delete("/api/users/hanako/follow")).andExpect(status().isOk());

		ILoggingEvent follow = logs.event("フォローしました");
		assertThat(value(follow, "event.action")).isEqualTo("user-follow");
		assertThat(value(follow, "user.target.name")).isEqualTo("hanako");
		assertThat(mdc(follow, "user.id")).isEqualTo(String.valueOf(taro.getId()));
		assertThat(value(logs.event("フォローを解除しました"), "event.action")).isEqualTo("user-unfollow");

		logs.clear();
		perform(taro, post("/api/users/taro/follow")).andExpect(status().isBadRequest());
		assertThat(logs.messages()).doesNotContain("フォローしました");
	}


	private void insertPost(User user, String content) {
		jdbc.update("INSERT INTO posts (user_id, content) VALUES (?, ?)", user.getId(), content);
	}
}
