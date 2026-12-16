package com.raisetimeline.post.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.jayway.jsonpath.JsonPath;
import com.raisetimeline.TestUsers;
import com.raisetimeline.TestcontainersConfiguration;
import com.raisetimeline.entity.User;

/**
 * 画像の大きさの上限と、保存した画像の表示のテスト。
 * 大きさの上限は、MockMvc では働かない（本物のサーバーの Tomcat が確かめる）ので、空いているポートで本物のサーバーを動かし、HTTP で呼ぶ。
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
class PostImageHttpTest {

	private static final int MB = 1024 * 1024;
	private static final String BOUNDARY = "----raisetimeline-test";

	private final HttpClient client = HttpClient.newHttpClient();

	@LocalServerPort
	private int port;

	@Autowired
	private TestUsers testUsers;

	@Autowired
	private JdbcTemplate jdbc;

	private User taro;

	@BeforeEach
	void setUp() {
		taro = testUsers.create("taro");
	}

	/** 本物のサーバーとして動かすテストは、DB への変更が自動では元に戻らないので、自分で消す */
	@AfterEach
	void tearDown() {
		jdbc.update("DELETE FROM users");
	}

	@Test
	void ちょうど5MBの画像は投稿できログインしなくても画像を表示できる() throws Exception {
		byte[] png = png(5 * MB);

		HttpResponse<String> created = send("POST", "/api/posts", "こんにちは", png);
		assertThat(created.statusCode()).isEqualTo(201);

		String imageUrl = JsonPath.read(created.body(), "$.imageUrl");
		HttpResponse<byte[]> image = client.send(HttpRequest.newBuilder(uri(imageUrl)).build(),
				BodyHandlers.ofByteArray());
		assertThat(image.statusCode()).isEqualTo(200);
		assertThat(image.headers().firstValue("Content-Type")).hasValue("image/png");
		assertThat(image.body()).isEqualTo(png);
	}

	@Test
	void 画像が5MBを超えると400() throws Exception {
		assertTooLarge(send("POST", "/api/posts", "こんにちは", png(5 * MB + 1)));
	}

	@Test
	void もっと大きい画像でも通信が切れずに400が返る() throws Exception {
		assertTooLarge(send("POST", "/api/posts", "こんにちは", png(12 * MB)));
	}

	@Test
	void PUTでも画像を送って編集できる() throws Exception {
		Number id = JsonPath.read(send("POST", "/api/posts", "前の文章", null).body(), "$.id");

		HttpResponse<String> updated = send("PUT", "/api/posts/" + id, "新しい文章\r\n2行目", png(100));

		assertThat(updated.statusCode()).isEqualTo(200);
		assertThat(JsonPath.<String>read(updated.body(), "$.content")).isEqualTo("新しい文章\n2行目");
		assertThat(JsonPath.<String>read(updated.body(), "$.imageUrl")).endsWith(".png");
		assertThat(JsonPath.<Boolean>read(updated.body(), "$.edited")).isTrue();
	}

	@Test
	void 無い画像は404で画像のフォルダの外は読めない() throws Exception {
		assertThat(get("/images/posts/none.png").statusCode()).isEqualTo(404);
		assertThat(get("/images/..%2F..%2Fbuild.gradle.kts").statusCode()).isGreaterThanOrEqualTo(400);
		assertThat(get("/images/%2e%2e/%2e%2e/build.gradle.kts").statusCode()).isGreaterThanOrEqualTo(400);
	}

	private void assertTooLarge(HttpResponse<String> response) {
		assertThat(response.statusCode()).isEqualTo(400);
		assertThat(JsonPath.<String>read(response.body(), "$.message")).isEqualTo("画像は5MB以下にしてください");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM posts", Integer.class)).isZero();
	}

	private HttpResponse<String> get(String path) throws Exception {
		return client.send(HttpRequest.newBuilder(uri(path)).build(), BodyHandlers.ofString());
	}

	private HttpResponse<String> send(String method, String path, String content, byte[] image) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(uri(path))
				.header("Authorization", testUsers.bearer(taro))
				.header("Content-Type", "multipart/form-data; boundary=" + BOUNDARY)
				.method(method, BodyPublishers.ofByteArray(multipart(content, image)))
				.build();
		return client.send(request, BodyHandlers.ofString());
	}

	private URI uri(String path) {
		return URI.create("http://localhost:" + port + path);
	}

	/** ブラウザが送るのと同じ形の本体を作る */
	private static byte[] multipart(String content, byte[] image) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(("--" + BOUNDARY + "\r\nContent-Disposition: form-data; name=\"content\"\r\n\r\n" + content + "\r\n")
				.getBytes(StandardCharsets.UTF_8));
		if (image != null) {
			out.write(("--" + BOUNDARY + "\r\nContent-Disposition: form-data; name=\"image\"; filename=\"a.png\"\r\n"
					+ "Content-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
			out.write(image);
			out.write("\r\n".getBytes(StandardCharsets.UTF_8));
		}
		out.write(("--" + BOUNDARY + "--\r\n").getBytes(StandardCharsets.UTF_8));
		return out.toByteArray();
	}

	/** 先頭の印だけが本物の PNG */
	private static byte[] png(int size) {
		byte[] signature = { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n' };
		return Arrays.copyOf(signature, size);
	}
}
