package com.raisetimeline.common.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.raisetimeline.TestUsers;
import com.raisetimeline.TestcontainersConfiguration;

/**
 * エラーが、どれも { status, message } の形で、状況に合ったステータスで返るかのテスト（要件定義書 3.5）。
 * Tomcat や /error を通る動きは MockMvc では確かめられないので、本物のサーバーを立てて、本当の HTTP で確かめる。
 * おかしなアドレス（%zz など）は Java の HTTP クライアントでは送れないので、Socket で生の文字を送る。
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
class ErrorResponseApiTest {

	private static final String USERNAME = "errortest";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private TestUsers testUsers;

	@Autowired
	private JdbcTemplate jdbc;

	/** Authorization ヘッダーの値 */
	private String bearer;

	@BeforeEach
	void setUp() {
		// 本物のサーバーは別のスレッドで動くので、テストのトランザクションで戻せない。終わったら消す
		bearer = testUsers.bearer(testUsers.create(USERNAME));
	}

	@AfterEach
	void tearDown() {
		jdbc.update("DELETE FROM users WHERE username = ?", USERNAME);
	}

	@Test
	void 許可していないサイトから呼ぶと403を決まった形で返す() throws IOException {
		RawResponse response = get("/api/timeline/all", "Origin: http://evil.example");

		assertThat(response.status()).isEqualTo(403);
		assertThat(response.isJson()).isTrue();
		assertThat(response.body()).isEqualTo("{\"status\":403,\"message\":\"このサイトからは使えません\"}");
	}

	@Test
	void 許可しているサイトから呼ぶとCORSでは断られない() throws IOException {
		RawResponse response = get("/api/timeline/all", "Origin: http://localhost:5174");

		// ログインしていないので 401（CORS の 403 ではない）
		assertThat(response.status()).isEqualTo(401);
		assertThat(response.head()).contains("Access-Control-Allow-Origin: http://localhost:5174");
		assertThat(response.body()).isEqualTo("{\"status\":401,\"message\":\"ログインしてください\"}");
	}

	@Test
	void SpringSecurityがアドレスを断ったときも決まった形で返す() throws IOException {
		// ; を含むアドレスは、Spring Security のアドレスのチェックで止まり、/error に回される
		RawResponse response = get("/api/posts/1;x=1", "Authorization: " + bearer);

		assertThat(response.status()).isEqualTo(400);
		assertThat(response.isJson()).isTrue();
		assertThat(response.body()).isEqualTo("{\"status\":400,\"message\":\"リクエストが正しくありません\"}");
	}

	@Test
	void Tomcatがアドレスを断ったときもHTMLではなく決まった形で返す() throws IOException {
		// % の後ろが16進数でないアドレスは、Spring に届く前に Tomcat が断る
		RawResponse response = get("/api/posts/%zz");

		assertThat(response.status()).isEqualTo(400);
		assertThat(response.isJson()).isTrue();
		assertThat(response.body()).isEqualTo("{\"status\":400,\"message\":\"リクエストが正しくありません\"}");
	}

	@Test
	void ヘッダーが大きすぎるときもHTMLではなく決まった形で返す() throws IOException {
		// Tomcat が受け取るヘッダーは、標準で8KBまで
		RawResponse response = get("/api/timeline/all", "X-Big: " + "a".repeat(20_000));

		assertThat(response.status()).isEqualTo(400);
		assertThat(response.isJson()).isTrue();
		assertThat(response.body()).isEqualTo("{\"status\":400,\"message\":\"リクエストが正しくありません\"}");
	}

	@Test
	void ログインして無いAPIを呼ぶと404を決まった形で返す() throws IOException {
		RawResponse response = get("/api/nothing", "Authorization: " + bearer);

		assertThat(response.status()).isEqualTo(404);
		assertThat(response.body()).isEqualTo("{\"status\":404,\"message\":\"見つかりません\"}");
	}

	@Test
	void ログインしないで無いAPIを呼ぶと401を返す() throws IOException {
		// 先に「ログインしているか」を確かめる。ログインしていない人には、どの API があるかを教えない
		RawResponse response = get("/api/nothing");

		assertThat(response.status()).isEqualTo(401);
		assertThat(response.body()).isEqualTo("{\"status\":401,\"message\":\"ログインしてください\"}");
	}

	@Test
	void errorを直接開くと404を返す() throws IOException {
		RawResponse response = get("/error");

		assertThat(response.status()).isEqualTo(404);
		assertThat(response.body()).isEqualTo("{\"status\":404,\"message\":\"見つかりません\"}");
	}

	@Test
	void 正しいトークンならふつうのAPIは今までどおり動く() throws IOException {
		RawResponse response = get("/api/timeline/all", "Authorization: " + bearer, "Origin: http://localhost:5174");

		assertThat(response.status()).isEqualTo(200);
		assertThat(response.body()).contains("\"posts\"");
	}

	/**
	 * GET を生の文字で送る。HTTP/1.0 にすると、サーバーは本文を分割せず（chunked にせず）に返し、返し終わったら通信を切る。
	 */
	private RawResponse get(String path, String... headers) throws IOException {
		StringBuilder request = new StringBuilder("GET " + path + " HTTP/1.0\r\nHost: localhost:" + port + "\r\n");
		for (String header : headers) {
			request.append(header).append("\r\n");
		}
		request.append("\r\n");
		try (Socket socket = new Socket("localhost", port)) {
			socket.setSoTimeout(10_000);
			OutputStream out = socket.getOutputStream();
			out.write(request.toString().getBytes(StandardCharsets.UTF_8));
			out.flush();
			String text = new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
			int split = text.indexOf("\r\n\r\n");
			String head = split >= 0 ? text.substring(0, split) : text;
			String body = split >= 0 ? text.substring(split + 4) : "";
			int status = Integer.parseInt(head.split(" ", 3)[1]);
			return new RawResponse(status, head, body);
		}
	}

	/** 受け取った応答（ステータス、ヘッダーの部分、本文） */
	private record RawResponse(int status, String head, String body) {

		boolean isJson() {
			return head.toLowerCase().contains("content-type: application/json");
		}
	}
}
