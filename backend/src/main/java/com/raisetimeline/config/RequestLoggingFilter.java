package com.raisetimeline.config;

import java.io.IOException;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * リクエストの追跡（ログ設計書 docs/logging.md の「7. リクエストの追跡」）。ほかのどのフィルターよりも先に動く。
 * - リクエストごとにトレース ID（32文字の16進数）を作り、MDC の trace.id に入れる。このリクエストで出すログには、すべて自動で付く
 * - 同じ値を、応答のヘッダー X-Request-Id に入れる（利用者から問い合わせを受けたときに、ログを探せるように）
 * - 終わりに、INFO で1行（メソッド・パス・ステータス・処理時間）を出し、MDC を空にする。例外のときも必ず空にする
 *   （スレッドは次のリクエストに使い回されるので、前のリクエストの値が残らないように）
 * - エラーで /error に回ってきたとき（Tomcat がもう一度呼ぶ）は、新しい ID を作らず、元のリクエストの trace.id と user.id を戻す
 * 外から送られたトレース ID は使わない（ほかのリクエストのふりをされないように）。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

	public static final String HEADER = "X-Request-Id";
	public static final String TRACE_ID = "trace.id";
	public static final String USER_ID = "user.id";

	/** エラーの回り道で MDC に戻すため、リクエストに預けておく値の名前 */
	private static final String TRACE_ID_ATTRIBUTE = RequestLoggingFilter.class.getName() + ".traceId";
	private static final String USER_ID_ATTRIBUTE = RequestLoggingFilter.class.getName() + ".userId";

	private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

	/** エラーで /error に回ってきたときも動かす（OncePerRequestFilter の標準では動かない） */
	@Override
	protected boolean shouldNotFilterErrorDispatch() {
		return false;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if (request.getDispatcherType() == DispatcherType.ERROR) {
			doFilterErrorDispatch(request, response, chain);
			return;
		}
		long start = System.nanoTime();
		String traceId = UUID.randomUUID().toString().replace("-", "");
		MDC.clear();
		MDC.put(TRACE_ID, traceId);
		request.setAttribute(TRACE_ID_ATTRIBUTE, traceId);
		response.setHeader(HEADER, traceId);
		boolean failed = true;
		try {
			chain.doFilter(request, response);
			failed = false;
		} finally {
			// 例外がここまで届いたときは、まだステータスが決まっていない（このあと Tomcat が 500 にする）
			int status = failed ? HttpServletResponse.SC_INTERNAL_SERVER_ERROR : response.getStatus();
			log.atInfo()
					.addKeyValue("http.request.method", request.getMethod())
					// パスだけを出す。クエリ文字列（? の後ろ）には検索語などが入るので出さない
					.addKeyValue("url.path", request.getRequestURI())
					.addKeyValue("http.response.status_code", status)
					// 処理時間はナノ秒（ECS の event.duration の決まり）
					.addKeyValue("event.duration", System.nanoTime() - start)
					.log("リクエストを処理しました");
			request.setAttribute(USER_ID_ATTRIBUTE, MDC.get(USER_ID));
			MDC.clear();
		}
	}

	/** /error に回ってきたとき。元のリクエストの trace.id と user.id を戻して、終わったら空にする（リクエストのログは出さない） */
	private void doFilterErrorDispatch(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if (request.getAttribute(TRACE_ID_ATTRIBUTE) instanceof String traceId) {
			MDC.put(TRACE_ID, traceId);
		}
		if (request.getAttribute(USER_ID_ATTRIBUTE) instanceof String userId) {
			MDC.put(USER_ID, userId);
		}
		try {
			chain.doFilter(request, response);
		} finally {
			MDC.clear();
		}
	}
}
