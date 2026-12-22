package com.raisetimeline.config;

import static com.raisetimeline.LogCapture.mdc;
import static com.raisetimeline.LogCapture.value;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.raisetimeline.LogCapture;
import com.raisetimeline.TestUsers;
import com.raisetimeline.TestcontainersConfiguration;
import com.raisetimeline.entity.User;

import ch.qos.logback.classic.spi.ILoggingEvent;
import jakarta.servlet.http.HttpServletResponse;

/**
 * エラーで /error に回ったとき（ApiErrorController）も、元のリクエストと同じトレース ID・ユーザー ID がログに付くことのテスト。
 * /error へ回すのは本物のサーバーの Tomcat なので（MockMvc では起きない）、空いているポートで本物のサーバーを動かし、HTTP で呼ぶ。
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import({ TestcontainersConfiguration.class, TestUsers.class, RequestLoggingHttpTest.SendErrorController.class })
@ActiveProfiles("test")
class RequestLoggingHttpTest {

	/** テストの中だけにある API。Tomcat に 500 のエラーを伝え、/error へ回させる */
	@TestComponent
	@RestController
	static class SendErrorController {

		@GetMapping("/api/test-only/send-error")
		void sendError(HttpServletResponse response) throws IOException {
			response.sendError(500);
		}
	}

	private final HttpClient client = HttpClient.newHttpClient();

	@LocalServerPort
	private int port;

	@Autowired
	private TestUsers testUsers;

	@Autowired
	private JdbcTemplate jdbc;

	private User taro;

	private LogCapture logs;

	@BeforeEach
	void setUp() {
		taro = testUsers.create("logtrace_http");
		logs = LogCapture.app();
	}

	/** 本物のサーバーとして動かすテストは、DB への変更が自動では元に戻らないので、作ったユーザーを自分で消す */
	@AfterEach
	void tearDown() {
		logs.close();
		jdbc.update("DELETE FROM users WHERE id = ?", taro.getId());
	}

	/** サーバーのスレッドがログを出し終わるまで、少し待つ（応答が先に届くことがあるため） */
	private ILoggingEvent awaitEvent(String message, String traceId) throws InterruptedException {
		for (int i = 0; i < 50; i++) {
			List<ILoggingEvent> found = logs.events().stream()
					.filter(event -> message.equals(event.getFormattedMessage()) && traceId.equals(mdc(event, "trace.id")))
					.toList();
			if (!found.isEmpty()) {
				return found.getFirst();
			}
			Thread.sleep(100);
		}
		throw new AssertionError("「" + message + "」のログがありません。あったログ：" + logs.messages());
	}

	@Test
	void エラーで回ったときのERRORのログにも元のリクエストと同じトレースIDとユーザーIDが付く() throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/test-only/send-error"))
				.header("Authorization", testUsers.bearer(taro))
				.build();

		HttpResponse<String> response = client.send(request, BodyHandlers.ofString());

		// 応答の形は今までどおり（ApiErrorController の { status, message }）で、ヘッダーにトレース ID が付く
		assertThat(response.statusCode()).isEqualTo(500);
		assertThat(response.body()).contains("\"status\":500");
		String traceId = response.headers().firstValue("X-Request-Id").orElseThrow();
		assertThat(traceId).matches("[0-9a-f]{32}");

		ILoggingEvent error = awaitEvent("思いがけないエラーが起きました（/api/test-only/send-error）", traceId);
		assertThat(mdc(error, "user.id")).isEqualTo(String.valueOf(taro.getId()));

		ILoggingEvent requestLog = awaitEvent("リクエストを処理しました", traceId);
		assertThat(value(requestLog, "http.response.status_code")).isEqualTo(500);
		assertThat(mdc(requestLog, "user.id")).isEqualTo(String.valueOf(taro.getId()));
	}
}
