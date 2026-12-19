package com.raisetimeline.common.exception;

import org.springframework.http.HttpStatusCode;

/**
 * エラーの応答。要件定義書「3.5 API 共通ルール」の形 { "status": 400, "message": "..." }。
 * 画面は message をそのまま表示する。
 */
public record ErrorResponse(int status, String message) {

	/**
	 * ステータスだけが分かっているときの、決まった文の応答。
	 * Spring が出すエラー（405 など）、/error、Tomcat が断ったときに使う。
	 */
	public static ErrorResponse of(HttpStatusCode status) {
		String message = switch (status.value()) {
		case 404 -> "見つかりません";
		case 405 -> "この操作はできません";
		default -> status.is4xxClientError() ? "リクエストが正しくありません" : "サーバーでエラーが起きました。時間をおいてもう一度お試しください";
		};
		return new ErrorResponse(status.value(), message);
	}

	/**
	 * JSON の文字列。Spring の JSON の変換を通らない場所（Spring Security のフィルター、Tomcat）で使う。
	 * message に " や \ が入っても JSON が壊れないよう、前に \ を付ける。
	 */
	public String toJson() {
		String escaped = message.replace("\\", "\\\\").replace("\"", "\\\"");
		return "{\"status\":" + status + ",\"message\":\"" + escaped + "\"}";
	}
}
