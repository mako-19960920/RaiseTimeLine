package com.raisetimeline.config;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.raisetimeline.auth.security.JwtAuthenticationFilter;
import com.raisetimeline.auth.security.JwtProperties;
import com.raisetimeline.auth.security.JwtTokenProvider;
import com.raisetimeline.auth.security.RefreshTokenProperties;
import com.raisetimeline.common.storage.LocalImageStorage;

/**
 * ログイン（認証）と、API を呼べるか（認可）の設定（Spring Security）。
 * - ユーザー登録・ログイン・トークンの更新・ログアウトは、アクセストークンが無くても呼べる。ほかの API はログインが必要（要件定義書 3.5）
 * - 画像（/images/）は、ログインしなくても読める。ブラウザの <img> は JWT を送れないため（ファイル名は推測できないランダムな名前）
 * - タイムラインの WebSocket（/api/ws/timeline）は、つなぐところまでは通す。ブラウザの WebSocket は Authorization ヘッダーを
 *   付けられないので、ログインは、つないだあとの最初のメッセージで確かめる（TimelineWebSocketHandler）
 * - ログインの状態はサーバーに持たない（STATELESS）。毎回、JWT で確かめる
 * - Spring Security の CSRF 対策は使わない。ふつうの API は、JWT を Authorization ヘッダーで送るので、CSRF の攻撃が成り立たない。
 *   Cookie を使うトークンの更新とログアウトは、Cookie を SameSite=Strict にして、ほかのサイトからは送られないようにして防ぐ（RefreshTokenCookie）
 * - ログインしていない・JWT が正しくない・期限切れのときは 401 を { status, message } の形で返す
 */
@Configuration
@EnableConfigurationProperties({ JwtProperties.class, RefreshTokenProperties.class })
public class SecurityConfig {

	/** 401 のときの応答。文言は認証機能定義書「5. エラーケース」の「未ログイン・JWT の有効期限切れ」 */
	private static final String UNAUTHORIZED_BODY = "{\"status\":401,\"message\":\"ログインしてください\"}";

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, JwtTokenProvider jwtTokenProvider) throws Exception {
		http
				.csrf(csrf -> csrf.disable())
				.cors(cors -> {
				})
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				// ブラウザのログイン画面・Basic 認証は使わない
				.formLogin(form -> form.disable())
				.httpBasic(basic -> basic.disable())
				.authorizeHttpRequests(auth -> auth
						.requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login",
								"/api/auth/refresh", "/api/auth/logout").permitAll()
						.requestMatchers(HttpMethod.GET, LocalImageStorage.URL_PREFIX + "**").permitAll()
						.requestMatchers(HttpMethod.GET, WebSocketConfig.TIMELINE_PATH).permitAll()
						// Spring がエラーの応答を作るときの内部のパス
						.requestMatchers("/error").permitAll()
						.anyRequest().authenticated())
				.exceptionHandling(ex -> ex.authenticationEntryPoint(unauthorizedEntryPoint()))
				.addFilterBefore(new JwtAuthenticationFilter(jwtTokenProvider),
						UsernamePasswordAuthenticationFilter.class);
		return http.build();
	}

	private AuthenticationEntryPoint unauthorizedEntryPoint() {
		return (request, response, authException) -> {
			response.setStatus(HttpStatus.UNAUTHORIZED.value());
			response.setContentType(MediaType.APPLICATION_JSON_VALUE);
			response.setCharacterEncoding(StandardCharsets.UTF_8.name());
			response.getWriter().write(UNAUTHORIZED_BODY);
		};
	}

	/** パスワードのハッシュ化は BCrypt（要件定義書 3.4） */
	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	/** API を呼んでよい画面の URL を、このアプリの画面だけにする（要件定義書 3.4） */
	@Bean
	CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.allowed-origins}") List<String> allowedOrigins) {
		CorsConfiguration config = new CorsConfiguration();
		config.setAllowedOrigins(allowedOrigins);
		config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
		config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/api/**", config);
		return source;
	}

	/** 今の時刻。テストで時刻をずらせるよう、Bean にする */
	@Bean
	Clock clock() {
		return Clock.systemDefaultZone();
	}
}
