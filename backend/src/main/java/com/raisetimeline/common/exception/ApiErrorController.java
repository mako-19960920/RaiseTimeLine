package com.raisetimeline.common.exception;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * /error の応答を、要件定義書「3.5 API 共通ルール」の形 { "status": 400, "message": "..." } にする。
 * コントローラーより前で止まったエラー（Spring Security のアドレスのチェック、フィルターの中で起きたエラーなど）は、
 * Tomcat がここへ回してくる。これが無いと、Spring Boot の標準の形（timestamp・error・path）で返る。
 * コントローラーの中で起きたエラーは、ここではなく GlobalExceptionHandler が受け持つ。
 */
@RestController
public class ApiErrorController implements ErrorController {

	private static final Logger log = LoggerFactory.getLogger(ApiErrorController.class);

	@RequestMapping("/error")
	public ResponseEntity<ErrorResponse> error(HttpServletRequest request) {
		Object code = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
		// エラーで回ってきたのではなく、/error を直接開いたときは「見つかりません」にする
		HttpStatusCode status = code instanceof Integer value ? HttpStatusCode.valueOf(value) : HttpStatus.NOT_FOUND;
		if (status.is5xxServerError()) {
			// 原因（SQL など）は利用者に見せず、ログにだけ残す（GlobalExceptionHandler と同じ考え方）
			Object cause = request.getAttribute(RequestDispatcher.ERROR_EXCEPTION);
			log.error("思いがけないエラーが起きました（{}）", request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI),
					cause instanceof Throwable throwable ? throwable : null);
		}
		return ResponseEntity.status(status).body(ErrorResponse.of(status));
	}
}
