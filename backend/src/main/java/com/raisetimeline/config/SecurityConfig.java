package com.raisetimeline.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.DefaultCorsProcessor;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import com.raisetimeline.auth.security.JwtAuthenticationFilter;
import com.raisetimeline.auth.security.JwtProperties;
import com.raisetimeline.auth.security.JwtTokenProvider;
import com.raisetimeline.auth.security.RefreshTokenProperties;
import com.raisetimeline.common.exception.ErrorResponse;
import com.raisetimeline.common.storage.LocalImageStorage;

/**
 * ログイン（認証）と、API を呼べるか（認可）の設定（Spring Security）。
 * - ユーザー登録・ログイン・トークンの更新・ログアウトは、アクセストークンが無くても呼べる。ほかの API はログインが必要（要件定義書 3.5）
 * - 画像（/images/）は、ログインしなくても読める。ブラウザの <img> は JWT を送れないため（ファイル名は推測できないランダムな名前）
 * - API 仕様書のページ（/swagger-ui.html など）は、ログインしなくても見られる。AWS では、設定でページそのものを出さない
 * - ログインの状態はサーバーに持たない（STATELESS）。毎回、JWT で確かめる
 * - Spring Security の CSRF 対策は使わない。ふつうの API は、JWT を Authorization ヘッダーで送るので、CSRF の攻撃が成り立たない。
 *   Cookie を使うトークンの更新とログアウトは、Cookie を SameSite=Strict にして、ほかのサイトからは送られないようにして防ぐ（RefreshTokenCookie）
 * - ログインしていない・JWT が正しくない・期限切れのときは 401、権限が無いときと、許可していないサイトから呼ばれたときは 403 を、
 *   どれも { status, message } の形で返す（要件定義書 3.5）
 */
@Configuration
@EnableConfigurationProperties({ JwtProperties.class, RefreshTokenProperties.class })
public class SecurityConfig {

	/** 401 のときの応答。文言は認証機能定義書「5. エラーケース」の「未ログイン・JWT の有効期限切れ」 */
	private static final ErrorResponse UNAUTHORIZED = new ErrorResponse(401, "ログインしてください");

	/** Spring Security が「権限が無い」と判断したときの応答。今は使う場面が無いが、英語や空の 403 にしないため */
	private static final ErrorResponse FORBIDDEN = new ErrorResponse(403, "この操作をする権限がありません");

	/** 許可していないサイト（画面）から API が呼ばれたときの応答 */
	private static final ErrorResponse CORS_REJECTED = new ErrorResponse(403, "このサイトからは使えません");

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, JwtTokenProvider jwtTokenProvider,
			@Value("${app.cors.allowed-origins}") List<String> allowedOrigins) throws Exception {
		http
				.csrf(csrf -> csrf.disable())
				// CORS は、断るときの応答を { status, message } にした CorsFilter を使う（下の corsFilter）
				.addFilter(corsFilter(allowedOrigins))
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				// ブラウザのログイン画面・Basic 認証は使わない
				.formLogin(form -> form.disable())
				.httpBasic(basic -> basic.disable())
				.authorizeHttpRequests(auth -> auth
						.requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login",
								"/api/auth/refresh", "/api/auth/logout").permitAll()
						.requestMatchers(HttpMethod.GET, LocalImageStorage.URL_PREFIX + "**").permitAll()
						// API 仕様書のページ。見るだけで、ここから呼ぶ API には、上と下の決まりがそのまま効く
						.requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
						// Spring がエラーの応答を作るときの内部のパス
						.requestMatchers("/error").permitAll()
						.anyRequest().authenticated())
				.exceptionHandling(ex -> ex
						.authenticationEntryPoint(
								(request, response, authException) -> writeError(response, UNAUTHORIZED))
						.accessDeniedHandler(accessDeniedHandler()))
				.addFilterBefore(new JwtAuthenticationFilter(jwtTokenProvider),
						UsernamePasswordAuthenticationFilter.class);
		return http.build();
	}

	private AccessDeniedHandler accessDeniedHandler() {
		return (request, response, accessDeniedException) -> writeError(response, FORBIDDEN);
	}

	/** フィルターの中で、エラーを { status, message } の JSON で書く（Spring の JSON の変換を通らないため） */
	private static void writeError(HttpServletResponse response, ErrorResponse error) throws IOException {
		response.setStatus(error.status());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.getWriter().write(error.toJson());
	}

	/** パスワードのハッシュ化は BCrypt（要件定義書 3.4） */
	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	/**
	 * API を呼んでよい画面の URL を、このアプリの画面だけにする（要件定義書 3.4）。
	 * - 断るときは、Spring の英語の文（Invalid CORS request）ではなく、403 を { status, message } の形で返す
	 * - Bean にはしない。CorsConfigurationSource や CorsFilter を Bean にすると、Spring Security や Spring Boot が
	 *   別の CorsFilter を自動で足し、英語の文で断るものと二重になるため
	 */
	private static CorsFilter corsFilter(List<String> allowedOrigins) {
		CorsConfiguration config = new CorsConfiguration();
		config.setAllowedOrigins(allowedOrigins);
		config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
		config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/api/**", config);

		CorsFilter filter = new CorsFilter(source);
		filter.setCorsProcessor(new DefaultCorsProcessor() {
			@Override
			protected void rejectRequest(ServerHttpResponse response) throws IOException {
				response.setStatusCode(HttpStatus.FORBIDDEN);
				response.getHeaders().setContentType(new MediaType(MediaType.APPLICATION_JSON, StandardCharsets.UTF_8));
				response.getBody().write(CORS_REJECTED.toJson().getBytes(StandardCharsets.UTF_8));
				response.flush();
			}
		});
		return filter;
	}

	/** 今の時刻。テストで時刻をずらせるよう、Bean にする */
	@Bean
	Clock clock() {
		return Clock.systemDefaultZone();
	}
}
