package com.raisetimeline.timeline.websocket;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.raisetimeline.auth.security.JwtTokenProvider;
import com.raisetimeline.post.event.PostCreatedEvent;

import jakarta.annotation.PreDestroy;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * タイムラインの WebSocket（/api/ws/timeline）。新しい投稿を、タイムラインを開いている画面へすぐに知らせる（タイムライン機能定義書 2.3）。
 *
 * やり取りするメッセージ（どれも JSON）：
 * - 画面 → API：{"type":"auth","token":"アクセストークン"}。つないだ直後に送ってもらう
 * - API → 画面：{"type":"ready"}（ログインを確かめた）、{"type":"post_created","postId":1,"userId":2}（新しい投稿）、
 *   {"type":"ping"}（つながりを保つため、30秒ごと）
 *
 * ログインの確かめ方：ブラウザの WebSocket は Authorization ヘッダーを付けられない。URL にトークンを入れると、
 * サーバーの記録などに残るおそれがあるので、つないだあとの最初のメッセージで受け取る。
 * 確かめられない、または決まった時間（app.websocket.auth-timeout）までに送られないときは、コード 4001 で切る。
 * ログインを確かめる前の接続には、何も知らせない。
 *
 * 知らせるのは、投稿の ID と投稿した人の ID だけ。投稿の中身は、画面がタイムラインの API で読み直す
 * （フォロー中タブの絞り込みや、いいね済みかどうかなど、見る人ごとに違う情報を正しく出すため）。
 */
@Component
public class TimelineWebSocketHandler extends TextWebSocketHandler {

	/** ログインを確かめられなかったときに切るコード（4000〜4999 は、アプリが自由に使える） */
	public static final CloseStatus UNAUTHORIZED = new CloseStatus(4001, "unauthorized");

	private static final Logger log = LoggerFactory.getLogger(TimelineWebSocketHandler.class);

	/** つながりを保つための ping の間隔（AWS の ALB は、60秒やり取りが無いと切るため） */
	private static final Duration PING_INTERVAL = Duration.ofSeconds(30);

	/** 1つの画面へ送るのにかけてよい時間と、送り待ちにためてよい量。遅い画面のせいで、ほかの画面への知らせが止まらないようにする */
	private static final int SEND_TIME_LIMIT_MS = 5_000;
	private static final int BUFFER_SIZE_LIMIT = 64 * 1024;

	private final JwtTokenProvider jwtTokenProvider;
	private final JsonMapper jsonMapper;
	private final Duration authTimeout;

	/** ログインを確かめた接続（キーは接続の ID） */
	private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

	private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
		Thread thread = new Thread(runnable, "timeline-websocket");
		thread.setDaemon(true);
		return thread;
	});

	public TimelineWebSocketHandler(JwtTokenProvider jwtTokenProvider, JsonMapper jsonMapper,
			@Value("${app.websocket.auth-timeout}") Duration authTimeout) {
		this.jwtTokenProvider = jwtTokenProvider;
		this.jsonMapper = jsonMapper;
		this.authTimeout = authTimeout;
		long interval = PING_INTERVAL.toMillis();
		scheduler.scheduleAtFixedRate(() -> sendToAll(message(Map.of("type", "ping"))), interval, interval,
				TimeUnit.MILLISECONDS);
	}

	@Override
	public void afterConnectionEstablished(WebSocketSession session) {
		// 決まった時間までにログインを確かめられなければ、切る
		scheduler.schedule(() -> {
			if (session.isOpen() && !sessions.containsKey(session.getId())) {
				close(session, UNAUTHORIZED);
			}
		}, authTimeout.toMillis(), TimeUnit.MILLISECONDS);
	}

	@Override
	protected void handleTextMessage(WebSocketSession session, TextMessage message) {
		// ログインを確かめたあとのメッセージは、使わない
		if (sessions.containsKey(session.getId())) {
			return;
		}
		Optional<Long> userId = readToken(message.getPayload()).flatMap(jwtTokenProvider::getUserId);
		if (userId.isEmpty()) {
			close(session, UNAUTHORIZED);
			return;
		}
		// 知らせは別のスレッドからも送るので、同時に送っても壊れないように包む
		WebSocketSession safe = new ConcurrentWebSocketSessionDecorator(session, SEND_TIME_LIMIT_MS, BUFFER_SIZE_LIMIT);
		sessions.put(session.getId(), safe);
		send(safe, message(Map.of("type", "ready")));
	}

	@Override
	public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
		sessions.remove(session.getId());
	}

	@Override
	public void handleTransportError(WebSocketSession session, Throwable exception) {
		sessions.remove(session.getId());
	}

	/** 投稿が作られたら、ログインを確かめた全員に知らせる */
	@EventListener
	public void onPostCreated(PostCreatedEvent event) {
		sendToAll(message(Map.of("type", "post_created", "postId", event.postId(), "userId", event.userId())));
	}

	@PreDestroy
	void shutdown() {
		scheduler.shutdownNow();
	}

	/** {"type":"auth","token":"..."} から、トークンを取り出す。形が違えば空 */
	private Optional<String> readToken(String payload) {
		try {
			JsonNode json = jsonMapper.readTree(payload);
			if ("auth".equals(json.path("type").asString(null)) && json.path("token").isString()) {
				return Optional.of(json.path("token").asString());
			}
		} catch (JacksonException e) {
			// JSON でなければ、ログインできなかったものとして扱う
		}
		return Optional.empty();
	}

	private TextMessage message(Map<String, Object> body) {
		return new TextMessage(jsonMapper.writeValueAsString(body));
	}

	private void sendToAll(TextMessage message) {
		sessions.values().forEach(session -> send(session, message));
	}

	private void send(WebSocketSession session, TextMessage message) {
		try {
			session.sendMessage(message);
		} catch (IOException | RuntimeException e) {
			// 送れない接続は、切れたものとして一覧から外す（ほかの画面への知らせは続ける）
			log.debug("WebSocket に送れなかったので、接続を外します: {}", e.getMessage());
			sessions.remove(session.getId());
			close(session, CloseStatus.SESSION_NOT_RELIABLE);
		}
	}

	private void close(WebSocketSession session, CloseStatus status) {
		try {
			session.close(status);
		} catch (IOException e) {
			log.debug("WebSocket を閉じられませんでした: {}", e.getMessage());
		}
	}
}
