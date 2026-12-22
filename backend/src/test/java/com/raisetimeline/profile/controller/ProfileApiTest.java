package com.raisetimeline.profile.controller;

import static com.raisetimeline.LogCapture.mdc;
import static com.raisetimeline.LogCapture.value;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.raisetimeline.LogCapture;
import com.raisetimeline.TestUsers;
import com.raisetimeline.TestcontainersConfiguration;
import com.raisetimeline.entity.User;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;

/**
 * プロフィールの表示と編集の API のテスト。
 * エラーの文言は、docs/features/profile.md の「5. エラーケース」と同じかを確かめる。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
@Transactional
class ProfileApiTest {

	private static final byte[] PNG = { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3 };

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TestUsers testUsers;

	@Value("${app.image.upload-dir}")
	private Path uploadDir;

	private User taro;
	private User hanako;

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
	}

	// ---------- 表示 ----------

	@Test
	void プロフィールを見られる() throws Exception {
		// ユーザー名は、大文字小文字を区別しない
		profile("Hanako")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(hanako.getId()))
				.andExpect(jsonPath("$.username").value("hanako"))
				.andExpect(jsonPath("$.displayName").value("hanakoさん"))
				.andExpect(jsonPath("$.bio").isEmpty())
				.andExpect(jsonPath("$.iconImageUrl").isEmpty())
				.andExpect(jsonPath("$.followingCount").value(0))
				.andExpect(jsonPath("$.followerCount").value(0))
				.andExpect(jsonPath("$.following").value(false))
				.andExpect(jsonPath("$.email").doesNotExist())
				.andExpect(jsonPath("$.passwordHash").doesNotExist());
	}

	@Test
	void いないユーザーは404() throws Exception {
		profile("nobody")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("ユーザーが見つかりません"));
		profile("nobody/posts")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("ユーザーが見つかりません"));
	}

	@Test
	void そのユーザーの投稿だけが新しい順に20件ずつ返る() throws Exception {
		for (int i = 1; i <= 21; i++) {
			insertPost(hanako, "投稿" + i);
			insertPost(taro, "太郎" + i);
		}

		String first = profile("hanako/posts")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.posts", hasSize(20)))
				.andExpect(jsonPath("$.posts[0].content").value("投稿21"))
				.andExpect(jsonPath("$.hasMore").value(true))
				.andReturn().getResponse().getContentAsString();
		Number lastId = JsonPath.read(first, "$.posts[19].id");
		profile("hanako/posts?beforeId=" + lastId)
				.andExpect(jsonPath("$.posts[*].content", contains("投稿1")))
				.andExpect(jsonPath("$.hasMore").value(false));
	}

	// ---------- 編集 ----------

	@Test
	void 編集すると前後の空白を取って保存し投稿にも新しい名前が出る() throws Exception {
		insertPost(taro, "こんにちは");

		update(taro, " 太郎 ", " taro_2 ", "一行目\r\n二行目", null)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.displayName").value("太郎"))
				.andExpect(jsonPath("$.username").value("taro_2"))
				.andExpect(jsonPath("$.bio").value("一行目\n二行目"));

		profile("taro_2/posts")
				.andExpect(jsonPath("$.posts[0].user.username").value("taro_2"))
				.andExpect(jsonPath("$.posts[0].user.displayName").value("太郎"));
		profile("taro").andExpect(status().isNotFound());
	}

	@Test
	void アイコン画像を保存し差し替えると前のファイルは消える() throws Exception {
		String first = iconOf(update(taro, "太郎", "taro", "", icon(PNG)).andExpect(status().isOk()));
		assertThat(first).startsWith("/images/icons/").endsWith(".png");
		assertThat(fileOf(first)).hasBinaryContent(PNG);

		// 画像を送らなければ、そのまま残る
		assertThat(iconOf(update(taro, "太郎2", "taro", "", null))).isEqualTo(first);
		assertThat(fileOf(first)).exists();

		String second = iconOf(update(taro, "太郎", "taro", "", icon(PNG)));
		assertThat(second).isNotEqualTo(first);
		assertThat(fileOf(first)).doesNotExist();
		assertThat(fileOf(second)).exists();
	}

	@Test
	void 自己紹介は空にすると消える() throws Exception {
		update(taro, "太郎", "taro", "はじめまして", null).andExpect(jsonPath("$.bio").value("はじめまして"));

		update(taro, "太郎", "taro", " ", null).andExpect(status().isOk()).andExpect(jsonPath("$.bio").isEmpty());
	}

	@Test
	void 文字数は絵文字も1文字と数えて上限まで入る() throws Exception {
		update(taro, "😀".repeat(50), "taro", "😀".repeat(160), null).andExpect(status().isOk());

		assertError(update(taro, "😀".repeat(51), "taro", "", null), 400, "表示名は50文字以内で入力してください");
		assertError(update(taro, "太郎", "taro", "😀".repeat(161), null), 400, "自己紹介文は160文字以内で入力してください");
	}

	@ParameterizedTest
	@ValueSource(strings = { "", " ", "　" })
	void 表示名が空白だけなら400(String displayName) throws Exception {
		assertError(update(taro, displayName, "taro", "", null), 400, "表示名を入力してください");
	}

	@ParameterizedTest
	@CsvSource({ "'',ユーザー名を入力してください", "a,ユーザー名は2〜30文字の英数字・アンダースコアで入力してください",
			"太郎太郎,ユーザー名は2〜30文字の英数字・アンダースコアで入力してください" })
	void ユーザー名の形式が違えば400(String username, String message) throws Exception {
		assertError(update(taro, "太郎", username, "", null), 400, message);
	}

	@Test
	void ほかの人が使っているユーザー名は409() throws Exception {
		assertError(update(taro, "太郎", "HANAKO", "", icon(PNG)), 409, "このユーザー名は既に使用されています");

		profile("taro").andExpect(jsonPath("$.displayName").value("taroさん"));
	}

	@Test
	void 自分のユーザー名は大文字小文字だけ変えられる() throws Exception {
		update(taro, "太郎", "Taro", "", null)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("Taro"));
	}

	@Test
	void 画像でないファイルは400() throws Exception {
		assertError(update(taro, "太郎", "taro", "", icon("ただの文章です".getBytes())), 400,
				"JPG・PNG形式の画像を選択してください");
	}

	@Test
	void ログインしていないと401() throws Exception {
		mockMvc.perform(get("/api/users/taro")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/users/taro/posts")).andExpect(status().isUnauthorized());
		mockMvc.perform(multipart(HttpMethod.PUT, "/api/profile").param("displayName", "a"))
				.andExpect(status().isUnauthorized());
	}

	// ---------- 成功のログ（ログ設計書「10.2」） ----------

	@Test
	void 編集できたらINFOで処理の種類だけを出し表示名と自己紹介とアイコンのURLは出さない() throws Exception {
		String iconUrl = iconOf(update(taro, "ログに出さない表示名", "taro", "ログに出さない自己紹介", icon(PNG))
				.andExpect(status().isOk()));

		ILoggingEvent event = logs.event("プロフィールを編集しました");
		assertThat(event.getLevel()).isEqualTo(Level.INFO);
		assertThat(value(event, "event.action")).isEqualTo("profile-update");
		assertThat(mdc(event, "user.id")).isEqualTo(String.valueOf(taro.getId()));
		assertThat(logs.everything()).doesNotContain("ログに出さない表示名").doesNotContain("ログに出さない自己紹介")
				.doesNotContain(iconUrl);
	}

	@Test
	void ほかの人が使っているユーザー名への編集は409で成功のログは出さない() throws Exception {
		update(taro, "太郎", "HANAKO", "", null).andExpect(status().isConflict());

		assertThat(logs.messages()).doesNotContain("プロフィールを編集しました");
	}

	// ---------- 手伝い ----------

	private ResultActions profile(String path) throws Exception {
		return mockMvc.perform(
				get("/api/users/" + path).header(HttpHeaders.AUTHORIZATION, testUsers.bearer(taro)));
	}

	private ResultActions update(User user, String displayName, String username, String bio, MockMultipartFile icon)
			throws Exception {
		MockMultipartHttpServletRequestBuilder request = multipart(HttpMethod.PUT, "/api/profile");
		if (icon != null) {
			request.file(icon);
		}
		request.param("displayName", displayName).param("username", username).param("bio", bio)
				.header(HttpHeaders.AUTHORIZATION, testUsers.bearer(user));
		return mockMvc.perform(request);
	}

	private static void assertError(ResultActions result, int status, String message) throws Exception {
		result.andExpect(status().is(status))
				.andExpect(jsonPath("$.status").value(status))
				.andExpect(jsonPath("$.message").value(message));
	}

	private static MockMultipartFile icon(byte[] bytes) {
		return new MockMultipartFile("icon", "a.png", null, bytes);
	}

	private static String iconOf(ResultActions result) throws Exception {
		return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.iconImageUrl");
	}

	private Path fileOf(String imageUrl) {
		return uploadDir.resolve(imageUrl.substring("/images/".length()));
	}

	private void insertPost(User user, String content) {
		jdbc.update("INSERT INTO posts (user_id, content) VALUES (?, ?)", user.getId(), content);
	}
}
