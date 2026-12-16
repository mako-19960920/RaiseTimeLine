package com.raisetimeline.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.raisetimeline.TestcontainersConfiguration;
import com.raisetimeline.auth.repository.UserMapper;
import com.raisetimeline.auth.security.JwtProperties;
import com.raisetimeline.auth.security.JwtTokenProvider;
import com.raisetimeline.entity.User;

/**
 * 認証の API（登録・ログイン・自分の情報）のテスト。
 * 本物の PostgreSQL（Testcontainers）を使い、API は MockMvc で呼ぶ（ポートは開かない）。
 * エラーの文言は、docs/features/authentication.md の「5. エラーケース」と同じかを確かめる。
 * テストごとに、DB への変更を取り消す（@Transactional）。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class AuthApiTest {

	private static final String PASSWORD = "password1";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private UserMapper userMapper;

	@Autowired
	private JwtProperties jwtProperties;

	// ---------- ユーザー登録 ----------

	@Test
	void 登録できると201でユーザーが返り表示名はユーザー名と同じになる() throws Exception {
		register("taro@example.com", PASSWORD, PASSWORD, "raise_taro")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.email").value("taro@example.com"))
				.andExpect(jsonPath("$.username").value("raise_taro"))
				.andExpect(jsonPath("$.displayName").value("raise_taro"))
				.andExpect(jsonPath("$.passwordHash").doesNotExist());
	}

	@Test
	void パスワードはそのままではなくBCryptのハッシュで保存される() throws Exception {
		register("taro@example.com", PASSWORD, PASSWORD, "raise_taro").andExpect(status().isCreated());

		String hash = jdbc.queryForObject("SELECT password_hash FROM users WHERE username = 'raise_taro'",
				String.class);
		assertThat(hash).isNotEqualTo(PASSWORD).startsWith("$2");
		assertThat(passwordEncoder.matches(PASSWORD, hash)).isTrue();
	}

	@ParameterizedTest(name = "{4}")
	@CsvSource(delimiter = '|', value = {
			"''                 | password1 | password1 | taro   | メールアドレスを入力してください",
			"LONG_EMAIL         | password1 | password1 | taro   | メールアドレスは255文字以内で入力してください",
			"taro.example.com   | password1 | password1 | taro   | 正しいメールアドレスを入力してください",
			"taro@example       | password1 | password1 | taro   | 正しいメールアドレスを入力してください",
			"taro@example.com   | ''        | ''        | taro   | パスワードを入力してください",
			"taro@example.com   | pass1     | pass1     | taro   | パスワードは8文字以上で入力してください",
			"taro@example.com   | password  | password  | taro   | パスワードは英数字を含めて入力してください",
			"taro@example.com   | 12345678  | 12345678  | taro   | パスワードは英数字を含めて入力してください",
			"taro@example.com   | password1 | ''        | taro   | パスワード確認を入力してください",
			"taro@example.com   | password1 | password2 | taro   | パスワードが一致しません",
			"taro@example.com   | password1 | password1 | ''     | ユーザー名を入力してください",
			"taro@example.com   | password1 | password1 | a      | ユーザー名は2〜30文字の英数字・アンダースコアで入力してください",
			"taro@example.com   | password1 | password1 | taro-1 | ユーザー名は2〜30文字の英数字・アンダースコアで入力してください",
			"''                 | ''        | ''        | ''     | メールアドレスを入力してください",
	})
	void 入力が正しくないと400で設計書の文言を返す(String email, String password, String passwordConfirm, String username,
			String message) throws Exception {
		String actualEmail = "LONG_EMAIL".equals(email) ? "a".repeat(244) + "@example.com" : email;
		register(actualEmail, password, passwordConfirm, username)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value(message));
	}

	@ParameterizedTest(name = "{0} を {1} 回")
	@CsvSource({ "a, 71", "あ, 24" })
	void パスワードが72バイトを超えると400(String character, int count) throws Exception {
		// 「a1」の2バイトに足して73バイト以上にする。ひらがなは1文字3バイトなので、24文字（72バイト）で超える
		String tooLong = "a1" + character.repeat(count);
		register("taro@example.com", tooLong, tooLong, "taro")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("パスワードは72文字以内で入力してください"));
	}

	@Test
	void パスワードがちょうど72文字なら登録もログインもできる() throws Exception {
		String longest = "a1" + "x".repeat(70);
		register("taro@example.com", longest, longest, "taro").andExpect(status().isCreated());

		login("taro@example.com", longest).andExpect(status().isOk());
	}

	@Test
	void メールアドレスが登録済みなら大文字小文字が違っても409() throws Exception {
		register("taro@example.com", PASSWORD, PASSWORD, "taro").andExpect(status().isCreated());

		register("Taro@Example.com", PASSWORD, PASSWORD, "jiro")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.message").value("このメールアドレスは既に登録されています"));
	}

	@Test
	void ユーザー名が使用済みなら大文字小文字が違っても409() throws Exception {
		register("taro@example.com", PASSWORD, PASSWORD, "raise_taro").andExpect(status().isCreated());

		register("jiro@example.com", PASSWORD, PASSWORD, "Raise_Taro")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value("このユーザー名は既に使用されています"));
	}

	@Test
	void 本体がJSONとして読めないと400() throws Exception {
		mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("{壊れた JSON"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("入力の形式が正しくありません"));
	}

	// ---------- ログイン ----------

	@Test
	void ログインできるとJWTとユーザーの情報が返る() throws Exception {
		register("taro@example.com", PASSWORD, PASSWORD, "raise_taro").andExpect(status().isCreated());

		login("taro@example.com", PASSWORD)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").value(not(emptyOrNullString())))
				.andExpect(jsonPath("$.userId").isNumber())
				.andExpect(jsonPath("$.username").value("raise_taro"))
				.andExpect(jsonPath("$.displayName").value("raise_taro"));
	}

	@Test
	void メールアドレスは大文字小文字が違ってもログインできる() throws Exception {
		register("taro@example.com", PASSWORD, PASSWORD, "raise_taro").andExpect(status().isCreated());

		login("TARO@example.com", PASSWORD).andExpect(status().isOk());
	}

	@Test
	void パスワードが違うと401() throws Exception {
		register("taro@example.com", PASSWORD, PASSWORD, "raise_taro").andExpect(status().isCreated());

		login("taro@example.com", "password2")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.message").value("メールアドレスまたはパスワードが正しくありません"));
	}

	@Test
	void 登録されていないメールアドレスでもパスワード違いと同じ401() throws Exception {
		login("nobody@example.com", PASSWORD)
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("メールアドレスまたはパスワードが正しくありません"));
	}

	@Test
	void ログインで72文字を超えるパスワードでも500にならず401() throws Exception {
		register("taro@example.com", PASSWORD, PASSWORD, "raise_taro").andExpect(status().isCreated());
		String tooLong = "a1" + "x".repeat(71);

		login("taro@example.com", tooLong)
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("メールアドレスまたはパスワードが正しくありません"));
		login("nobody@example.com", tooLong).andExpect(status().isUnauthorized());
	}

	@Test
	void ログインでメールアドレスが未入力なら400() throws Exception {
		login("", PASSWORD)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("メールアドレスを入力してください"));
	}

	@Test
	void ログインでパスワードが未入力なら400() throws Exception {
		login("taro@example.com", "")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("パスワードを入力してください"));
	}

	// ---------- 自分の情報（ログインが必要） ----------

	@Test
	void 正しいJWTがあれば自分の情報が返る() throws Exception {
		register("taro@example.com", PASSWORD, PASSWORD, "raise_taro").andExpect(status().isCreated());
		String token = tokenOf("taro@example.com");

		me("Bearer " + token)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value("taro@example.com"))
				.andExpect(jsonPath("$.username").value("raise_taro"))
				.andExpect(jsonPath("$.displayName").value("raise_taro"))
				.andExpect(jsonPath("$.passwordHash").doesNotExist());
	}

	@Test
	void JWTが無いと401() throws Exception {
		mockMvc.perform(get("/api/auth/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.message").value("ログインしてください"));
	}

	@Test
	void 壊れたJWTだと401() throws Exception {
		me("Bearer abc.def.ghi")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("ログインしてください"));
	}

	@Test
	void 有効期限の15分を過ぎたJWTだと401() throws Exception {
		register("taro@example.com", PASSWORD, PASSWORD, "raise_taro").andExpect(status().isCreated());
		User user = userMapper.findByEmail("taro@example.com");
		// 16 分前に作った JWT
		Clock past = Clock.offset(Clock.systemUTC(), Duration.ofMinutes(-16));
		String expired = new JwtTokenProvider(jwtProperties, past).createToken(user);

		me("Bearer " + expired)
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("ログインしてください"));
	}

	@Test
	void ちがう鍵で署名したJWTだと401() throws Exception {
		register("taro@example.com", PASSWORD, PASSWORD, "raise_taro").andExpect(status().isCreated());
		User user = userMapper.findByEmail("taro@example.com");
		var otherKey = new JwtProperties("another-test-only-secret-key-0123456789abcdef", Duration.ofMinutes(15));
		String forged = new JwtTokenProvider(otherKey, Clock.systemUTC()).createToken(user);

		me("Bearer " + forged).andExpect(status().isUnauthorized());
	}

	@Test
	void JWTは正しいがユーザーがもういないと401() throws Exception {
		register("taro@example.com", PASSWORD, PASSWORD, "raise_taro").andExpect(status().isCreated());
		String token = tokenOf("taro@example.com");
		jdbc.update("DELETE FROM users WHERE username = 'raise_taro'");

		me("Bearer " + token)
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("ログインしてください"));
	}

	// ---------- 手伝い ----------

	private ResultActions register(String email, String password, String passwordConfirm, String username)
			throws Exception {
		String body = """
				{"email":"%s","password":"%s","passwordConfirm":"%s","username":"%s"}
				""".formatted(email, password, passwordConfirm, username);
		return mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private ResultActions login(String email, String password) throws Exception {
		String body = """
				{"email":"%s","password":"%s"}
				""".formatted(email, password);
		return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private ResultActions me(String authorization) throws Exception {
		return mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, authorization));
	}

	/** ログインして JWT を受け取る */
	private String tokenOf(String email) throws Exception {
		String json = login(email, PASSWORD).andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString();
		return JsonPath.read(json, "$.accessToken");
	}
}
