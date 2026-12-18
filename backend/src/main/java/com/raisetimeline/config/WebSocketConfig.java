package com.raisetimeline.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import com.raisetimeline.timeline.websocket.TimelineWebSocketHandler;

/**
 * WebSocket の設定。/api/ws/timeline で、新しい投稿の知らせを受け取れるようにする（TimelineWebSocketHandler）。
 * つないでよい画面は、CORS と同じ app.cors.allowed-origins だけ（ほかのサイトの画面からはつなげない）。
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

	public static final String TIMELINE_PATH = "/api/ws/timeline";

	private final TimelineWebSocketHandler timelineHandler;
	private final List<String> allowedOrigins;

	public WebSocketConfig(TimelineWebSocketHandler timelineHandler,
			@Value("${app.cors.allowed-origins}") List<String> allowedOrigins) {
		this.timelineHandler = timelineHandler;
		this.allowedOrigins = allowedOrigins;
	}

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		registry.addHandler(timelineHandler, TIMELINE_PATH).setAllowedOrigins(allowedOrigins.toArray(String[]::new));
	}
}
