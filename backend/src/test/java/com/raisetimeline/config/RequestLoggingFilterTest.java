package com.raisetimeline.config;

import static com.raisetimeline.LogCapture.mdc;
import static com.raisetimeline.LogCapture.value;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.raisetimeline.LogCapture;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;

/**
 * RequestLoggingFilter の単体テスト。Spring は起動せず、見本のリクエストでフィルターだけを動かす。
 * ログは LogCapture で、出来事のまま受け取る。
 */
class RequestLoggingFilterTest {

	private static final String REQUEST_LOG = "リクエストを処理しました";

	private final RequestLoggingFilter filter = new RequestLoggingFilter();

	private LogCapture logs;

	@BeforeEach
	void setUp() {
		MDC.clear();
		logs = LogCapture.start(RequestLoggingFilter.class.getName());
	}

	@AfterEach
	void tearDown() {
		logs.close();
		MDC.clear();
	}

	private static MockHttpServletRequest request(String method, String path) {
		MockHttpServletRequest request = new MockHttpServletRequest(method, path);
		request.setDispatcherType(DispatcherType.REQUEST);
		return request;
	}

	/** チェーンの中（コントローラーなどが動く所）の MDC を写し取る */
	private static FilterChain recordingMdc(Map<String, String> seen) {
		return (request, response) -> seen.putAll(MDC.getCopyOfContextMap() == null ? Map.of() : MDC.getCopyOfContextMap());
	}

	@Test
	void チェーンの中ではMDCに32文字の16進数のトレースIDが入り終わると空になる() throws Exception {
		Map<String, String> seen = new HashMap<>();

		filter.doFilter(request("GET", "/api/timeline/all"), new MockHttpServletResponse(), recordingMdc(seen));

		assertThat(seen.get("trace.id")).matches("[0-9a-f]{32}");
		assertThat(MDC.getCopyOfContextMap()).isNullOrEmpty();
	}

	@Test
	void 応答のヘッダーXRequestIdにMDCと同じトレースIDを返す() throws Exception {
		Map<String, String> seen = new HashMap<>();
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request("GET", "/api/timeline/all"), response, recordingMdc(seen));

		assertThat(response.getHeader("X-Request-Id")).isEqualTo(seen.get("trace.id"));
	}

	@Test
	void 終わりにINFOで1行メソッドとパスとステータスと処理時間を出しクエリ文字列は出さない() throws Exception {
		MockHttpServletRequest request = request("GET", "/api/search/users");
		request.setQueryString("q=secretword");
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request, response, (req, res) -> {
			MDC.put("user.id", "42");
			((MockHttpServletResponse) res).setStatus(404);
		});

		assertThat(logs.messages()).containsExactly(REQUEST_LOG);
		ILoggingEvent event = logs.event(REQUEST_LOG);
		assertThat(event.getLevel()).isEqualTo(Level.INFO);
		assertThat(value(event, "http.request.method")).isEqualTo("GET");
		assertThat(value(event, "url.path")).isEqualTo("/api/search/users");
		assertThat(value(event, "http.response.status_code")).isEqualTo(404);
		assertThat(mdc(event, "trace.id")).isEqualTo(response.getHeader("X-Request-Id"));
		assertThat(mdc(event, "user.id")).isEqualTo("42");
		assertThat(logs.everything()).doesNotContain("secretword");
		assertThat(MDC.getCopyOfContextMap()).isNullOrEmpty();
	}

	/** 少なくとも duration だけ待つ（早く戻ることがあるので、時間がたつまでくり返す） */
	private static void waitAtLeast(Duration duration) {
		long end = System.nanoTime() + duration.toNanos();
		for (long left = duration.toNanos(); left > 0; left = end - System.nanoTime()) {
			LockSupport.parkNanos(left);
		}
	}

	@Test
	void 処理時間はナノ秒の整数で出す() throws Exception {
		// 50 ミリ秒かかる処理。ナノ秒なら 50,000,000 以上になる（ミリ秒なら 50、マイクロ秒なら 50,000 で、下回る）
		filter.doFilter(request("GET", "/api/timeline/all"), new MockHttpServletResponse(),
				(req, res) -> waitAtLeast(Duration.ofMillis(50)));

		Object duration = value(logs.event(REQUEST_LOG), "event.duration");
		assertThat(duration).isInstanceOf(Long.class);
		assertThat((Long) duration).isBetween(50_000_000L, 10_000_000_000L);
	}

	@Test
	void 例外のときもステータス500でログを出しMDCを空にして例外はそのまま投げる() throws Exception {
		MockHttpServletResponse response = new MockHttpServletResponse();

		assertThatThrownBy(() -> filter.doFilter(request("POST", "/api/posts"), response, (req, res) -> {
			MDC.put("user.id", "42");
			throw new IllegalStateException("思いがけない例外");
		})).isInstanceOf(IllegalStateException.class);

		ILoggingEvent event = logs.event(REQUEST_LOG);
		assertThat(value(event, "http.response.status_code")).isEqualTo(500);
		assertThat(response.getHeader("X-Request-Id")).matches("[0-9a-f]{32}");
		assertThat(MDC.getCopyOfContextMap()).isNullOrEmpty();
	}

	@Test
	void リクエストごとに違うトレースIDを作る() throws Exception {
		MockHttpServletResponse first = new MockHttpServletResponse();
		MockHttpServletResponse second = new MockHttpServletResponse();

		filter.doFilter(request("GET", "/api/timeline/all"), first, (req, res) -> {
		});
		filter.doFilter(request("GET", "/api/timeline/all"), second, (req, res) -> {
		});

		assertThat(first.getHeader("X-Request-Id")).isNotEqualTo(second.getHeader("X-Request-Id"));
	}

	@Test
	void 前のリクエストのMDCが残っていても始めに空にする() throws Exception {
		MDC.put("user.id", "99");
		Map<String, String> seen = new HashMap<>();

		filter.doFilter(request("GET", "/api/timeline/all"), new MockHttpServletResponse(), recordingMdc(seen));

		assertThat(seen).doesNotContainKey("user.id");
	}

	@Test
	void エラーで回ってきたときは元のトレースIDとユーザーIDを戻しリクエストのログは出さず終わると空にする() throws Exception {
		MockHttpServletRequest request = request("GET", "/api/timeline/all");
		MockHttpServletResponse response = new MockHttpServletResponse();
		filter.doFilter(request, response, (req, res) -> {
			MDC.put("user.id", "42");
			((MockHttpServletResponse) res).sendError(500);
		});
		logs.clear();

		// Tomcat が /error へ回す（同じリクエストで、種類が ERROR になる）
		request.setDispatcherType(DispatcherType.ERROR);
		Map<String, String> seen = new HashMap<>();
		filter.doFilter(request, response, recordingMdc(seen));

		assertThat(seen.get("trace.id")).isEqualTo(response.getHeader("X-Request-Id"));
		assertThat(seen.get("user.id")).isEqualTo("42");
		assertThat(logs.messages()).isEmpty();
		assertThat(MDC.getCopyOfContextMap()).isNullOrEmpty();
	}

	@Test
	void エラーの回り道で例外が出てもMDCを空にする() throws Exception {
		MockHttpServletRequest request = request("GET", "/api/timeline/all");
		filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
		});
		request.setDispatcherType(DispatcherType.ERROR);

		assertThatThrownBy(() -> filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
			throw new IllegalStateException("エラーの画面でも例外");
		})).isInstanceOf(IllegalStateException.class);

		assertThat(MDC.getCopyOfContextMap()).isNullOrEmpty();
	}
}
