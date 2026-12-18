package com.raisetimeline.timeline.websocket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.raisetimeline.TestUsers;
import com.raisetimeline.TestcontainersConfiguration;
import com.raisetimeline.auth.security.JwtTokenProvider;
import com.raisetimeline.entity.User;
import com.raisetimeline.post.dto.PostRequest;
import com.raisetimeline.post.service.PostService;

/**
 * タイムラインの WebSocket（/api/ws/timeline）のテスト。本物のサーバーを立てて、実際につないで確かめる。
 * サーバーとテストは別のスレッドで動くので、@Transactional で取り消せない。作ったユーザーは、テストのたびに消す。
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "app.websocket.auth-timeout=1s")
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
class TimelineWebSocketTest {

	private static final String ALLOWED_ORIGIN = "http://localhost:5174";
	private static final long WAIT_SECONDS = 5;

	@LocalServerPort
	private int port;

	@Autowired
	private TestUsers testUsers;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	@Autowired
	private PostService postService;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@AfterEach
	void tearDown() {
		jdbcTemplate.update("DELETE FROM users WHERE username LIKE 'ws\\_%'");
	}

	@Test
	void ログインを確かめたあとに新しい投稿が届く() throws Exception {
		User viewer = testUsers.create("ws_viewer");
		User author = testUsers.create("ws_author");
		Client client = connect(ALLOWED_ORIGIN);

		client.send("{\"type\":\"auth\",\"token\":\"" + jwtTokenProvider.createToken(viewer) + "\"}");
		assertThat(client.next()).isEqualTo("{\"type\":\"ready\"}");

		Long postId = postService.create(author.getId(), new PostRequest("新しい投稿です", null, null)).id();
		assertThat(client.next()).contains("\"type\":\"post_created\"")
				.contains("\"postId\":" + postId)
				.contains("\"userId\":" + author.getId());
		client.session.close();
	}

	@Test
	void でたらめなトークンなら4001で切られる() throws Exception {
		Client client = connect(ALLOWED_ORIGIN);

		client.send("{\"type\":\"auth\",\"token\":\"not-a-jwt\"}");

		assertThat(client.closed.get(WAIT_SECONDS, TimeUnit.SECONDS).getCode()).isEqualTo(4001);
	}

	@Test
	void JSONでないメッセージなら4001で切られる() throws Exception {
		Client client = connect(ALLOWED_ORIGIN);

		client.send("hello");

		assertThat(client.closed.get(WAIT_SECONDS, TimeUnit.SECONDS).getCode()).isEqualTo(4001);
	}

	@Test
	void トークンを送らないと決まった時間で切られる() throws Exception {
		Client client = connect(ALLOWED_ORIGIN);

		assertThat(client.closed.get(WAIT_SECONDS, TimeUnit.SECONDS).getCode()).isEqualTo(4001);
	}

	@Test
	void ログインを確かめる前の接続には投稿を知らせない() throws Exception {
		User author = testUsers.create("ws_author");
		Client client = connect(ALLOWED_ORIGIN);

		postService.create(author.getId(), new PostRequest("新しい投稿です", null, null));

		// 届くのは、1秒後に切られることだけ
		assertThat(client.messages.poll(500, TimeUnit.MILLISECONDS)).isNull();
		assertThat(client.closed.get(WAIT_SECONDS, TimeUnit.SECONDS).getCode()).isEqualTo(4001);
		assertThat(client.messages).isEmpty();
	}

	@Test
	void 許可していない画面からはつなげない() {
		assertThatThrownBy(() -> connect("http://evil.example.com")).isInstanceOf(ExecutionException.class);
	}

	/** つないで、届いたメッセージと、切られたことを受け取れるようにする */
	private Client connect(String origin) throws Exception {
		Client client = new Client();
		WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
		headers.setOrigin(origin);
		client.session = new StandardWebSocketClient()
				.execute(client.handler, headers, URI.create("ws://localhost:" + port + "/api/ws/timeline"))
				.get(WAIT_SECONDS, TimeUnit.SECONDS);
		return client;
	}

	private static class Client {
		final BlockingQueue<String> messages = new LinkedBlockingQueue<>();
		final CompletableFuture<CloseStatus> closed = new CompletableFuture<>();
		WebSocketSession session;

		final TextWebSocketHandler handler = new TextWebSocketHandler() {
			@Override
			protected void handleTextMessage(WebSocketSession s, TextMessage message) {
				messages.add(message.getPayload());
			}

			@Override
			public void afterConnectionClosed(WebSocketSession s, CloseStatus status) {
				closed.complete(status);
			}
		};

		void send(String text) throws Exception {
			session.sendMessage(new TextMessage(text));
		}

		/** 次のメッセージ。来なければ null（テストは失敗する） */
		String next() throws InterruptedException {
			return messages.poll(WAIT_SECONDS, TimeUnit.SECONDS);
		}
	}
}
