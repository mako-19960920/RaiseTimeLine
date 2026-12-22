package com.raisetimeline.config;

import static com.raisetimeline.LogCapture.mdc;
import static com.raisetimeline.LogCapture.value;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.raisetimeline.LogCapture;
import com.raisetimeline.TestUsers;
import com.raisetimeline.TestcontainersConfiguration;
import com.raisetimeline.auth.security.JwtProperties;
import com.raisetimeline.auth.security.JwtTokenProvider;
import com.raisetimeline.auth.security.RefreshTokenCookie;
import com.raisetimeline.entity.User;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import jakarta.servlet.http.Cookie;

/**
 * リクエストの追跡と、認証のログの結合テスト（ログ設計書の「7. リクエストの追跡」「10.1 リクエスト・認証」）。
 * 本物の API を MockMvc で呼び、ログの出来事（LogCapture）と、実際に出た文字（OutputCaptureExtension）の両方を調べる。
 * API の応答そのものは、今ある AuthApiTest・RefreshTokenApiTest で確かめている。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
@Transactional
@ExtendWith(OutputCaptureExtension.class)
class RequestLoggingApiTest {

	private static final String REQUEST_LOG = "リクエストを処理しました";
	private static final String COOKIE = RefreshTokenCookie.NAME;

	/** もれてはいけない値。テストのための仮の値 */
	private static final String EMAIL = "logtrace-taro@example.com";
	private static final String PASSWORD = "secretPass123";
	private static final String WRONG_PASSWORD = "wrongPass987";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private TestUsers testUsers;

	@Autowired
	private JwtProperties jwtProperties;

	private LogCapture logs;

	@BeforeEach
	void setUp() {
		logs = LogCapture.app();
	}

	@AfterEach
	void tearDown() {
		logs.close();
	}

	/** 呼んで、終わったあとに MDC が空になっていることも確かめる（MockMvc は同じスレッドで動くので、残っていれば分かる） */
	private MvcResult perform(MockHttpServletRequestBuilder request) throws Exception {
		MvcResult result = mockMvc.perform(request).andReturn();
		assertThat(MDC.getCopyOfContextMap()).as("リクエストのあとの MDC").isNullOrEmpty();
		assertThat(result.getResponse().getHeader("X-Request-Id")).matches("[0-9a-f]{32}");
		return result;
	}

	private static String traceIdOf(MvcResult result) {
		return result.getResponse().getHeader("X-Request-Id");
	}

	private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
		return builder.contentType(MediaType.APPLICATION_JSON).content(body);
	}

	/** 登録した EMAIL でログインする本体 */
	private static String loginBody(String password) {
		return "{\"email\":\"" + EMAIL + "\",\"password\":\"" + password + "\"}";
	}

	/** そのトレース ID のログ（出た順） */
	private List<ILoggingEvent> eventsOf(String traceId) {
		return logs.events().stream().filter(event -> traceId.equals(mdc(event, "trace.id"))).toList();
	}

	@Test
	void 登録からログアウトまで成功のINFOが出て同じリクエストのログは同じトレースIDになる(CapturedOutput output) throws Exception {
		List<String> secrets = new ArrayList<>(List.of(EMAIL, PASSWORD));

		MvcResult registered = perform(json(post("/api/auth/register"), "{\"email\":\"" + EMAIL + "\",\"password\":\""
				+ PASSWORD + "\",\"passwordConfirm\":\"" + PASSWORD + "\",\"username\":\"logtrace_taro\"}"));
		assertThat(registered.getResponse().getStatus()).isEqualTo(201);
		Integer userId = JsonPath.read(registered.getResponse().getContentAsString(), "$.id");
		ILoggingEvent register = logs.event("ユーザーを登録しました");
		assertThat(register.getLevel()).isEqualTo(Level.INFO);
		assertThat(value(register, "event.action")).isEqualTo("user-register");
		assertThat(mdc(register, "user.id")).isEqualTo(String.valueOf(userId));
		assertThat(value(register, "user.id")).as("key-value には入れない（MDC と名前がぶつからないように）").isNull();
		// 1つのリクエストのログは、すべて応答のヘッダーと同じトレース ID（成功のログと、リクエストの終わりのログ）
		assertThat(eventsOf(traceIdOf(registered))).extracting(ILoggingEvent::getFormattedMessage)
				.containsExactly("ユーザーを登録しました", REQUEST_LOG);

		MvcResult login = perform(json(post("/api/auth/login"), loginBody(PASSWORD)));
		assertThat(login.getResponse().getStatus()).isEqualTo(200);
		String accessToken = JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");
		String refreshToken = login.getResponse().getCookie(COOKIE).getValue();
		secrets.addAll(List.of(accessToken, refreshToken));
		ILoggingEvent loginEvent = logs.event("ログインしました");
		assertThat(value(loginEvent, "event.action")).isEqualTo("user-login");
		assertThat(mdc(loginEvent, "user.id")).isEqualTo(String.valueOf(userId));
		// 結果のユーザー ID は、そのリクエストの終わりのログにも付く
		assertThat(mdc(eventsOf(traceIdOf(login)).getLast(), "user.id")).isEqualTo(String.valueOf(userId));
		assertThat(mdc(loginEvent, "trace.id")).isEqualTo(traceIdOf(login));

		// ログイン中のリクエストは、リクエストの終わりのログに user.id が付く
		MvcResult me = perform(get("/api/auth/me").header("Authorization", "Bearer " + accessToken));
		assertThat(me.getResponse().getStatus()).isEqualTo(200);
		ILoggingEvent meLog = eventsOf(traceIdOf(me)).getLast();
		assertThat(meLog.getFormattedMessage()).isEqualTo(REQUEST_LOG);
		assertThat(mdc(meLog, "user.id")).isEqualTo(String.valueOf(userId));
		assertThat(value(meLog, "url.path")).isEqualTo("/api/auth/me");
		assertThat(value(meLog, "http.response.status_code")).isEqualTo(200);
		assertThat((Long) value(meLog, "event.duration")).isPositive();

		MvcResult refreshed = perform(post("/api/auth/refresh").cookie(new Cookie(COOKIE, refreshToken)));
		assertThat(refreshed.getResponse().getStatus()).isEqualTo(200);
		secrets.add(JsonPath.read(refreshed.getResponse().getContentAsString(), "$.accessToken"));
		String newRefreshToken = refreshed.getResponse().getCookie(COOKIE).getValue();
		secrets.add(newRefreshToken);
		ILoggingEvent refresh = logs.event("トークンを更新しました");
		assertThat(value(refresh, "event.action")).isEqualTo("token-refresh");
		assertThat(mdc(refresh, "user.id")).isEqualTo(String.valueOf(userId));

		MvcResult logout = perform(post("/api/auth/logout").cookie(new Cookie(COOKIE, newRefreshToken)));
		assertThat(logout.getResponse().getStatus()).isEqualTo(204);
		assertThat(value(logs.event("ログアウトしました"), "event.action")).isEqualTo("user-logout");
		assertThat(eventsOf(traceIdOf(logout))).extracting(ILoggingEvent::getFormattedMessage)
				.containsExactly("ログアウトしました", REQUEST_LOG);

		// 出来事と、実際に出た文字のどちらにも、メールアドレス・パスワード・トークン・Cookie・ヘッダーが無い
		assertThat(secrets).allSatisfy(secret -> {
			assertThat(logs.everything()).doesNotContain(secret);
			assertThat(output.getOut()).doesNotContain(secret);
		});
		assertThat(output.getOut()).doesNotContain(COOKIE).doesNotContain("Bearer").doesNotContain("Authorization");
	}

	@Test
	void ログインに失敗したらWARNだけで成功のINFOは出ずリクエストのログと同じトレースIDになる(CapturedOutput output) throws Exception {
		// 登録済みのユーザー（メールアドレスは logtrace_jiro@example.com）
		String registered = testUsers.create("logtrace_jiro").getEmail();

		// 登録されていないメールアドレスと、登録済みでパスワード違いの、どちらの失敗も同じに扱う
		for (String email : List.of(EMAIL, registered)) {
			logs.clear();
			MvcResult result = perform(json(post("/api/auth/login"),
					"{\"email\":\"" + email + "\",\"password\":\"" + WRONG_PASSWORD + "\"}"));

			assertThat(result.getResponse().getStatus()).isEqualTo(401);
			ILoggingEvent warn = logs.event("ログインに失敗しました");
			assertThat(warn.getLevel()).isEqualTo(Level.WARN);
			assertThat(value(warn, "event.action")).isEqualTo("user-login-failed");
			assertThat(eventsOf(traceIdOf(result))).extracting(ILoggingEvent::getFormattedMessage)
					.containsExactly("ログインに失敗しました", REQUEST_LOG);
			assertThat(logs.messages()).doesNotContain("ログインしました");
			assertThat(value(eventsOf(traceIdOf(result)).getLast(), "http.response.status_code")).isEqualTo(401);
			assertThat(logs.everything()).doesNotContain(email).doesNotContain(WRONG_PASSWORD);
		}
		assertThat(output.getOut()).doesNotContain(EMAIL).doesNotContain(registered).doesNotContain(WRONG_PASSWORD);
	}

	@Test
	void 使えないリフレッシュトークンではWARNだけで更新のINFOは出ずログアウトではWARNを出さない(CapturedOutput output)
			throws Exception {
		String unusable = "unusable-refresh-token-0123456789";

		MvcResult refresh = perform(post("/api/auth/refresh").cookie(new Cookie(COOKIE, unusable)));
		assertThat(refresh.getResponse().getStatus()).isEqualTo(401);
		ILoggingEvent warn = logs.event("リフレッシュトークンが使えませんでした");
		assertThat(warn.getLevel()).isEqualTo(Level.WARN);
		assertThat(value(warn, "event.action")).isEqualTo("token-refresh-failed");
		assertThat(mdc(warn, "trace.id")).isEqualTo(traceIdOf(refresh));
		assertThat(logs.messages()).doesNotContain("トークンを更新しました");

		logs.clear();
		MvcResult logout = perform(post("/api/auth/logout").cookie(new Cookie(COOKIE, unusable)));
		assertThat(logout.getResponse().getStatus()).isEqualTo(204);
		assertThat(logs.messages()).containsExactly("ログアウトしました", REQUEST_LOG);

		assertThat(output.getOut()).doesNotContain(unusable);
	}

	@Test
	void 期限切れや形の壊れたトークンでは理由の種類だけをDEBUGで出しトークンは出さない(CapturedOutput output) throws Exception {
		User taro = testUsers.create("logtrace_saburo");
		String expired = new JwtTokenProvider(jwtProperties,
				Clock.fixed(Instant.now().minus(Duration.ofHours(1)), ZoneOffset.UTC)).createToken(taro);
		String broken = "broken.token.value";

		for (String token : List.of(expired, broken)) {
			logs.clear();
			MvcResult result = perform(get("/api/auth/me").header("Authorization", "Bearer " + token));

			assertThat(result.getResponse().getStatus()).isEqualTo(401);
			ILoggingEvent debug = logs.event("アクセストークンが正しくありません");
			assertThat(debug.getLevel()).isEqualTo(Level.DEBUG);
			assertThat(debug.getThrowableProxy()).as("例外そのものは渡さない").isNull();
			assertThat(mdc(debug, "trace.id")).isEqualTo(traceIdOf(result));
			// ログインできていないので、user.id は付かない
			assertThat(mdc(eventsOf(traceIdOf(result)).getLast(), "user.id")).isNull();
			assertThat(logs.everything()).doesNotContain(token);
		}
		assertThat(value(logs.events().getFirst(), "error.type")).isNotNull();
		assertThat(output.getOut()).contains("io.jsonwebtoken.ExpiredJwtException")
				.doesNotContain(expired).doesNotContain(broken).doesNotContain("Bearer");
	}
}
