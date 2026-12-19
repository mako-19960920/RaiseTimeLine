package com.raisetimeline.config;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.valves.ErrorReportValve;
import org.apache.coyote.ActionCode;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;

import com.raisetimeline.common.exception.ErrorResponse;

/**
 * Tomcat がエラーの画面を作る部品を、HTML の代わりに { "status": 400, "message": "..." } の JSON を書くものに置き換える。
 * アドレスの % の書き方がおかしい、ヘッダーが大きすぎる、など、Spring に届く前に Tomcat が断ったときに使われる。
 * Spring に届いたエラーは、ApiErrorController や GlobalExceptionHandler が JSON を書くので、ここでは何もしない。
 * TomcatConfig で、Tomcat にこのクラスを使わせる。
 */
public class JsonErrorReportValve extends ErrorReportValve {

	@Override
	protected void report(Request request, Response response, Throwable throwable) {
		// 元の ErrorReportValve と同じ条件：エラーでない、もう何か書いてある、ほかで書いた、のどれかなら書かない
		int status = response.getStatus();
		if (status < 400 || response.getContentWritten() > 0 || !response.setErrorReported()) {
			return;
		}
		// 通信が切れているなど、もう書けないときは書かない
		AtomicBoolean ioAllowed = new AtomicBoolean(true);
		response.getCoyoteResponse().action(ActionCode.IS_IO_ALLOWED, ioAllowed);
		if (!ioAllowed.get()) {
			return;
		}
		try {
			response.setContentType(MediaType.APPLICATION_JSON_VALUE);
			response.setCharacterEncoding(StandardCharsets.UTF_8.name());
			PrintWriter writer = response.getReporter();
			if (writer != null) {
				writer.write(ErrorResponse.of(HttpStatusCode.valueOf(status)).toJson());
				response.finishResponse();
			}
		} catch (IOException | IllegalStateException e) {
			// 書けなかったときは、元の ErrorReportValve と同じく、何もしない（ステータスだけが返る）
		}
	}
}
