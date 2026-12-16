package com.raisetimeline.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.raisetimeline.TestcontainersConfiguration;

/**
 * リフレッシュトークン（発行・更新・ログアウト）のテスト（docs/features/authentication.md の 2.2〜2.4）。
 * 同時に使われたときの動きも確かめるため、テスト全体を1つのトランザクションにはせず、終わったら自分でデータを消す。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
class RefreshTokenApiTest {

	private static final String COOKIE = "raisetimeline_refresh_token";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void setUp() throws Exception {
		mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
				{"email":"taro@example.com","password":"password1","passwordConfirm":"password1","username":"taro"}
				""")).andExpect(status().isCreated());
	}

	@AfterEach
	void tearDown() {
		jdbc.update("DELETE FROM users");
	}

	@Test
	void ログインするとリフレッシュトークンが安全な設定のCookieで返る() throws Exception {
		MvcResult result = login().andExpect(status().isOk())
				.andExpect(cookie().httpOnly(COOKIE, true))
				.andExpect(cookie().path(COOKIE, "/api/auth"))
				.andExpect(cookie().maxAge(COOKIE, (int) Duration.ofDays(7).toSeconds()))
				.andExpect(cookie().sameSite(COOKIE, "Strict"))
				// 開発中は http なので、Secure は付けない
				.andExpect(cookie().secure(COOKIE, false))
				.andReturn();

		String token = result.getResponse().getCookie(COOKIE).getValue();
		assertThat(token).hasSizeGreaterThanOrEqualTo(43);
		assertThat(result.getResponse().getContentAsString()).as("JSON には入れない").doesNotContain(token);
	}

	@Test
	void DBにはハッシュだけが入り期限は7日後になる() throws Exception {
		String token = refreshTokenOf(login());

		assertThat(jdbc.queryForObject("SELECT token_hash FROM refresh_tokens", String.class))
				.matches("[0-9a-f]{64}")
				.isNotEqualTo(token);
		LocalDateTime expiresAt = jdbc.queryForObject("SELECT expires_at FROM refresh_tokens", LocalDateTime.class);
		assertThat(Duration.between(LocalDateTime.now().plusDays(7), expiresAt).abs()).isLessThan(Duration.ofMinutes(1));
	}

	@Test
	void リフレッシュすると両方のトークンが新しくなりAPIを呼べる() throws Exception {
		String before = refreshTokenOf(login());

		ResultActions refreshed = refresh(before).andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("taro"))
				.andExpect(cookie().httpOnly(COOKIE, true));

		assertThat(refreshTokenOf(refreshed)).isNotEqualTo(before);
		String accessToken = JsonPath.read(refreshed.andReturn().getResponse().getContentAsString(), "$.accessToken");
		mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("taro"));
	}

	@Test
	void 一度使ったリフレッシュトークンは使えず新しい方は使える() throws Exception {
		String first = refreshTokenOf(login());
		String second = refreshTokenOf(refresh(first).andExpect(status().isOk()));

		assertUnauthorized(refresh(first));
		refresh(second).andExpect(status().isOk());
	}

	@Test
	void 期限の切れたアクセストークンが付いていてもリフレッシュできる() throws Exception {
		mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie(COOKIE, refreshTokenOf(login())))
				.header(HttpHeaders.AUTHORIZATION, "Bearer a.b.c"))
				.andExpect(status().isOk());
	}

	@Test
	void Cookieが無いかでたらめなら401() throws Exception {
		assertUnauthorized(mockMvc.perform(post("/api/auth/refresh")));
		assertUnauthorized(refresh(""));
		assertUnauthorized(refresh("detarame"));
	}

	@Test
	void 期限の7日を過ぎると401() throws Exception {
		String token = refreshTokenOf(login());
		jdbc.update("UPDATE refresh_tokens SET expires_at = ?", LocalDateTime.now().minusSeconds(1));

		assertUnauthorized(refresh(token));
	}

	@Test
	void ログインすると期限の切れた古いトークンは片付き使えるものは残る() throws Exception {
		login();
		jdbc.update("UPDATE refresh_tokens SET expires_at = ?", LocalDateTime.now().minusSeconds(1));
		String otherBrowser = refreshTokenOf(login());
		login();

		assertThat(tokenCount()).isEqualTo(2);
		refresh(otherBrowser).andExpect(status().isOk());
	}

	@Test
	void ログアウトするとそのトークンは使えずCookieも消える() throws Exception {
		String token = refreshTokenOf(login());
		String otherBrowser = refreshTokenOf(login());

		mockMvc.perform(post("/api/auth/logout").cookie(new Cookie(COOKIE, token)))
				.andExpect(status().isNoContent())
				.andExpect(cookie().maxAge(COOKIE, 0))
				.andExpect(cookie().path(COOKIE, "/api/auth"));

		assertUnauthorized(refresh(token));
		// 別のブラウザのログインは、そのまま使える
		refresh(otherBrowser).andExpect(status().isOk());
	}

	@Test
	void Cookieが無くてもログアウトはエラーにならない() throws Exception {
		mockMvc.perform(post("/api/auth/logout")).andExpect(status().isNoContent());
	}

	@Test
	void ユーザーがもういないと401() throws Exception {
		String token = refreshTokenOf(login());
		jdbc.update("DELETE FROM users");

		assertThat(tokenCount()).isZero();
		assertUnauthorized(refresh(token));
	}

	@Test
	void 同じトークンを同時に使っても成功するのは1回だけ() throws Exception {
		String token = refreshTokenOf(login());
		Callable<Integer> call = () -> refresh(token).andReturn().getResponse().getStatus();

		List<Integer> statuses;
		try (ExecutorService executor = Executors.newFixedThreadPool(8)) {
			List<Future<Integer>> futures = executor.invokeAll(Collections.nCopies(8, call));
			statuses = futures.stream().map(Future::resultNow).toList();
		}

		assertThat(statuses).containsOnly(200, 401);
		assertThat(statuses).filteredOn(status -> status == 200).hasSize(1);
		assertThat(tokenCount()).isEqualTo(1);
	}

	private void assertUnauthorized(ResultActions result) throws Exception {
		result.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.message").value("ログインしてください"))
				.andExpect(cookie().doesNotExist(COOKIE));
	}

	private ResultActions login() throws Exception {
		return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"taro@example.com\",\"password\":\"password1\"}"));
	}

	private ResultActions refresh(String token) throws Exception {
		return mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie(COOKIE, token)));
	}

	private static String refreshTokenOf(ResultActions result) {
		return result.andReturn().getResponse().getCookie(COOKIE).getValue();
	}

	private int tokenCount() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM refresh_tokens", Integer.class);
	}
}
