package com.raisetimeline.auth.security;

import java.io.IOException;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.raisetimeline.config.RequestLoggingFilter;

/**
 * リクエストごとに、「Authorization: Bearer トークン」の JWT を確かめるフィルター。
 * 正しければ、ログイン中のユーザー ID を SecurityContext に入れる（コントローラーでは @AuthenticationPrincipal Long userId で受け取れる）。
 * あわせて、MDC の user.id にも入れる（このリクエストで出すログに、自動で付く）。MDC を空にするのは RequestLoggingFilter が行う。
 * 無い・正しくないときは何もしない。ログインが必要な API なら、SecurityConfig の設定で 401 になる。
 * Spring にフィルターとして二重に登録されないよう、@Component は付けず、SecurityConfig で作る。
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private static final String BEARER_PREFIX = "Bearer ";

	private final JwtTokenProvider jwtTokenProvider;

	public JwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider) {
		this.jwtTokenProvider = jwtTokenProvider;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header != null && header.startsWith(BEARER_PREFIX)) {
			String token = header.substring(BEARER_PREFIX.length()).trim();
			jwtTokenProvider.getUserId(token).ifPresent(userId -> {
				var authentication = new UsernamePasswordAuthenticationToken(userId, null, List.of());
				SecurityContextHolder.getContext().setAuthentication(authentication);
				MDC.put(RequestLoggingFilter.USER_ID, String.valueOf(userId));
			});
		}
		chain.doFilter(request, response);
	}
}
