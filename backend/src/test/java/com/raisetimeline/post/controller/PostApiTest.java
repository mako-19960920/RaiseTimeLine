package com.raisetimeline.post.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.raisetimeline.TestUsers;
import com.raisetimeline.TestcontainersConfiguration;
import com.raisetimeline.entity.User;

/**
 * 投稿の API（作成・取得・編集・削除）のテスト。
 * エラーの文言は、docs/features/post.md の「5. エラーケース」と同じかを確かめる。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
@Transactional
class PostApiTest {

	/** 先頭の印だけが本物の、小さな PNG と JPG */
	private static final byte[] PNG = { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3 };
	private static final byte[] JPG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3, 4, 5 };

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

	@BeforeEach
	void setUp() {
		taro = testUsers.create("taro");
		hanako = testUsers.create("hanako");
	}

	// ---------- 投稿する ----------

	@Test
	void 文章だけで投稿できる() throws Exception {
		create(taro, "こんにちは", null)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.content").value("こんにちは"))
				.andExpect(jsonPath("$.imageUrl").isEmpty())
				.andExpect(jsonPath("$.createdAt").isNotEmpty())
				.andExpect(jsonPath("$.edited").value(false))
				.andExpect(jsonPath("$.user.id").value(taro.getId()))
				.andExpect(jsonPath("$.user.username").value("taro"))
				.andExpect(jsonPath("$.user.displayName").value("taroさん"))
				.andExpect(jsonPath("$.user.email").doesNotExist());
	}

	@Test
	void PNGとJPGの画像を付けて投稿できる() throws Exception {
		String png = imageUrlOf(create(taro, "PNG", image("a.png", PNG)).andExpect(status().isCreated()));
		String jpg = imageUrlOf(create(taro, "JPG", image("a.jpg", JPG)).andExpect(status().isCreated()));

		assertThat(png).startsWith("/images/posts/").endsWith(".png");
		assertThat(jpg).startsWith("/images/posts/").endsWith(".jpg");
		assertThat(fileOf(png)).hasBinaryContent(PNG);
		assertThat(fileOf(jpg)).hasBinaryContent(JPG);
	}

	@ParameterizedTest
	@ValueSource(strings = { "", " ", "\n\n", "　" })
	void 文章が未入力か空白だけなら400(String content) throws Exception {
		create(taro, content, image("a.png", PNG))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("投稿テキストを入力してください"));
	}

	@Test
	void 文章を送らないと400() throws Exception {
		create(taro, null, null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("投稿テキストを入力してください"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "あ", "😀" })
	void 文章は絵文字も1文字と数えて280文字まで(String letter) throws Exception {
		create(taro, letter.repeat(280), null).andExpect(status().isCreated());

		create(taro, letter.repeat(281), null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("投稿テキストは280文字以内で入力してください"));
	}

	@Test
	void 改行は1文字と数える() throws Exception {
		// ブラウザは改行を \r\n で送ってくる
		create(taro, "あ\r\n".repeat(140), null)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.content").value("あ\n".repeat(140)));
	}

	@Test
	void 拡張子がPNGでも中身が画像でなければ400() throws Exception {
		create(taro, "こんにちは", image("a.png", "ただの文章です".getBytes()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("JPG・PNG形式の画像を選択してください"));
		assertThat(postCount()).isZero();
	}

	@Test
	void GIFや空のファイルは400() throws Exception {
		create(taro, "GIF", image("a.gif", "GIF89a......".getBytes()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("JPG・PNG形式の画像を選択してください"));
		create(taro, "空", image("a.png", new byte[0]))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("JPG・PNG形式の画像を選択してください"));
	}

	@Test
	void ファイルを選んでいない画像の欄は画像なしとして扱う() throws Exception {
		create(taro, "こんにちは", image("", new byte[0]))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.imageUrl").isEmpty());
	}

	@Test
	void 画像の欄に文字を送ると日本語の400() throws Exception {
		mockMvc.perform(multipart("/api/posts").param("content", "こんにちは").param("image", "文字")
				.header(HttpHeaders.AUTHORIZATION, testUsers.bearer(taro)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("入力の形式が正しくありません"));
	}

	@Test
	void ログインしていないと投稿できない() throws Exception {
		mockMvc.perform(multipart("/api/posts").param("content", "こんにちは"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("ログインしてください"));
	}

	@Test
	void JWTは正しいがユーザーがもういないと401() throws Exception {
		jdbc.update("DELETE FROM users WHERE id = ?", taro.getId());

		create(taro, "こんにちは", null)
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("ログインしてください"));
	}

	@Test
	void JSONで送ると415() throws Exception {
		mockMvc.perform(post("/api/posts").contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"a\"}")
				.header(HttpHeaders.AUTHORIZATION, testUsers.bearer(taro)))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(jsonPath("$.status").value(415));
	}

	// ---------- 投稿を1件見る ----------

	@Test
	void ほかの人の投稿も見られる() throws Exception {
		long id = idOf(create(taro, "こんにちは", null));

		mockMvc.perform(get("/api/posts/{id}", id).header(HttpHeaders.AUTHORIZATION, testUsers.bearer(hanako)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content").value("こんにちは"))
				.andExpect(jsonPath("$.user.username").value("taro"));
	}

	@Test
	void 無い投稿は404() throws Exception {
		mockMvc.perform(get("/api/posts/999999").header(HttpHeaders.AUTHORIZATION, testUsers.bearer(taro)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.message").value("投稿が見つかりません"));
	}

	@Test
	void ログインしていないと投稿を見られない() throws Exception {
		mockMvc.perform(get("/api/posts/1")).andExpect(status().isUnauthorized());
	}

	// ---------- 編集する ----------

	@Test
	void 文章だけ編集すると画像は残り編集済みになる() throws Exception {
		String created = json(create(taro, "前の文章", image("a.png", PNG)));
		long id = idOf(created);
		String imageUrl = JsonPath.read(created, "$.imageUrl");
		postedOneMinuteAgo(id);

		update(taro, id, "新しい文章", null, false)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content").value("新しい文章"))
				.andExpect(jsonPath("$.imageUrl").value(imageUrl))
				.andExpect(jsonPath("$.edited").value(true));
		assertThat(fileOf(imageUrl)).exists();
	}

	@Test
	void 画像を差し替えると古い画像のファイルは消える() throws Exception {
		String created = json(create(taro, "こんにちは", image("a.png", PNG)));
		String oldUrl = JsonPath.read(created, "$.imageUrl");

		String newUrl = imageUrlOf(update(taro, idOf(created), "こんにちは", image("b.jpg", JPG), false)
				.andExpect(status().isOk()));

		assertThat(newUrl).isNotEqualTo(oldUrl).endsWith(".jpg");
		assertThat(fileOf(newUrl)).exists();
		assertThat(fileOf(oldUrl)).doesNotExist();
	}

	@Test
	void 画像を外すと画像なしになりファイルも消える() throws Exception {
		String created = json(create(taro, "こんにちは", image("a.png", PNG)));
		String oldUrl = JsonPath.read(created, "$.imageUrl");

		update(taro, idOf(created), "こんにちは", null, true)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.imageUrl").isEmpty());

		assertThat(fileOf(oldUrl)).doesNotExist();
	}

	@Test
	void 差し替えの画像の形式が違うと400で元の投稿と画像は変わらない() throws Exception {
		String created = json(create(taro, "前の文章", image("a.png", PNG)));
		String oldUrl = JsonPath.read(created, "$.imageUrl");

		update(taro, idOf(created), "新しい文章", image("b.txt", "文章".getBytes()), false)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("JPG・PNG形式の画像を選択してください"));

		assertThat(jdbc.queryForObject("SELECT content FROM posts", String.class)).isEqualTo("前の文章");
		assertThat(fileOf(oldUrl)).exists();
	}

	@Test
	void 編集でも文章は必須() throws Exception {
		long id = idOf(create(taro, "こんにちは", null));

		update(taro, id, " ", null, false)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("投稿テキストを入力してください"));
	}

	@Test
	void ほかの人の投稿は編集できない() throws Exception {
		long id = idOf(create(taro, "こんにちは", null));

		update(hanako, id, "書き換え", null, false)
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.status").value(403))
				.andExpect(jsonPath("$.message").value("この投稿は編集・削除できません"));
		assertThat(jdbc.queryForObject("SELECT content FROM posts", String.class)).isEqualTo("こんにちは");
	}

	@Test
	void 無い投稿の編集は404() throws Exception {
		update(taro, 999999, "こんにちは", null, false)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("投稿が見つかりません"));
	}

	// ---------- 削除する ----------

	@Test
	void 自分の投稿を削除すると画像のファイルも消える() throws Exception {
		String created = json(create(taro, "こんにちは", image("a.png", PNG)));
		String imageUrl = JsonPath.read(created, "$.imageUrl");

		remove(taro, idOf(created)).andExpect(status().isNoContent());

		assertThat(postCount()).isZero();
		assertThat(fileOf(imageUrl)).doesNotExist();
	}

	@Test
	void ほかの人の投稿は削除できない() throws Exception {
		long id = idOf(create(taro, "こんにちは", null));

		remove(hanako, id)
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.message").value("この投稿は編集・削除できません"));
		assertThat(postCount()).isEqualTo(1);
	}

	@Test
	void 無い投稿の削除は404() throws Exception {
		remove(taro, 999999)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("投稿が見つかりません"));
	}

	@Test
	void ログインしていないと削除できない() throws Exception {
		long id = idOf(create(taro, "こんにちは", null));

		mockMvc.perform(delete("/api/posts/{id}", id)).andExpect(status().isUnauthorized());
		assertThat(postCount()).isEqualTo(1);
	}

	// ---------- 手伝い ----------

	private static MockMultipartFile image(String filename, byte[] bytes) {
		return new MockMultipartFile("image", filename, null, bytes);
	}

	private ResultActions create(User user, String content, MockMultipartFile image) throws Exception {
		return send(multipart("/api/posts"), user, content, image);
	}

	private ResultActions update(User user, long id, String content, MockMultipartFile image, boolean removeImage)
			throws Exception {
		MockMultipartHttpServletRequestBuilder request = multipart(HttpMethod.PUT, "/api/posts/{id}", id);
		request.param("removeImage", String.valueOf(removeImage));
		return send(request, user, content, image);
	}

	private ResultActions send(MockMultipartHttpServletRequestBuilder request, User user, String content,
			MockMultipartFile image) throws Exception {
		if (content != null) {
			request.param("content", content);
		}
		if (image != null) {
			request.file(image);
		}
		request.header(HttpHeaders.AUTHORIZATION, testUsers.bearer(user));
		return mockMvc.perform(request);
	}

	private ResultActions remove(User user, long id) throws Exception {
		return mockMvc.perform(
				delete("/api/posts/{id}", id).header(HttpHeaders.AUTHORIZATION, testUsers.bearer(user)));
	}

	/**
	 * 1分前に投稿したことにする。テストは全体が1つのトランザクションで、NOW() がずっと同じ時刻になり、
	 * そのままでは「編集したら更新日時が進む」ことを確かめられないため。
	 */
	private void postedOneMinuteAgo(long id) {
		jdbc.update("UPDATE posts SET created_at = created_at - INTERVAL '1 minute', "
				+ "updated_at = updated_at - INTERVAL '1 minute' WHERE id = ?", id);
	}

	private int postCount() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM posts", Integer.class);
	}

	private Path fileOf(String imageUrl) {
		return uploadDir.resolve(imageUrl.substring("/images/".length()));
	}

	private static String json(ResultActions result) throws Exception {
		return result.andReturn().getResponse().getContentAsString();
	}

	private static long idOf(ResultActions result) throws Exception {
		return idOf(json(result));
	}

	private static long idOf(String json) {
		return JsonPath.<Number>read(json, "$.id").longValue();
	}

	private static String imageUrlOf(ResultActions result) throws Exception {
		return JsonPath.read(json(result), "$.imageUrl");
	}
}
