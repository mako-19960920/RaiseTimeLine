package com.raisetimeline.common.exception;

import java.util.Comparator;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * エラーの応答を、要件定義書「3.5 API 共通ルール」の形 { "status": 400, "message": "..." } にそろえる。
 * - 入力の間違い → 400（間違いが2つ以上あっても、1つだけ返す）
 * - メールアドレス・ユーザー名の重複 → 409
 * - ログイン失敗など → 401
 * - ほかの人の投稿を編集・削除 → 403、対象が無い → 404
 * - 保存の失敗 → 500
 * ResponseEntityExceptionHandler を元にするので、Spring が出すほかのエラー（405 など）も同じ形になる。
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	/** 間違いが2つ以上あるときに、どの項目のものを返すか（前にあるものを優先する。画面の入力欄の順） */
	private static final List<String> FIELD_ORDER = List.of("email", "passwordWithinLimit", "password",
			"passwordConfirm", "passwordMatching", "displayName", "displayNameWithinLimit", "username", "bioWithinLimit",
			"contentPresent", "contentWithinLimit");

	/** 同じ項目に間違いが2つ以上あるときに、どれを返すか（未入力 → 長さ → 形式 の順） */
	private static final List<String> CODE_ORDER = List.of("NotBlank", "Size", "Email", "Pattern", "AssertTrue");

	@ExceptionHandler(DuplicateResourceException.class)
	public ResponseEntity<ErrorResponse> duplicate(DuplicateResourceException e) {
		return error(HttpStatus.CONFLICT, e.getMessage());
	}

	@ExceptionHandler(UnauthorizedException.class)
	public ResponseEntity<ErrorResponse> unauthorized(UnauthorizedException e) {
		return error(HttpStatus.UNAUTHORIZED, e.getMessage());
	}

	@ExceptionHandler(InvalidImageException.class)
	public ResponseEntity<ErrorResponse> invalidImage(InvalidImageException e) {
		return error(HttpStatus.BAD_REQUEST, e.getMessage());
	}

	@ExceptionHandler(BadRequestException.class)
	public ResponseEntity<ErrorResponse> badRequest(BadRequestException e) {
		return error(HttpStatus.BAD_REQUEST, e.getMessage());
	}

	@ExceptionHandler(ForbiddenException.class)
	public ResponseEntity<ErrorResponse> forbidden(ForbiddenException e) {
		return error(HttpStatus.FORBIDDEN, e.getMessage());
	}

	@ExceptionHandler(ResourceNotFoundException.class)
	public ResponseEntity<ErrorResponse> notFound(ResourceNotFoundException e) {
		return error(HttpStatus.NOT_FOUND, e.getMessage());
	}

	/** 保存の失敗。原因はログにだけ残す */
	@ExceptionHandler(SaveFailedException.class)
	public ResponseEntity<ErrorResponse> saveFailed(SaveFailedException e) {
		log.error("保存に失敗しました", e);
		return error(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage());
	}

	/** 思いがけないエラー。中身（SQL など）は利用者に見せず、ログにだけ残す */
	@ExceptionHandler(Exception.class)
	public ResponseEntity<ErrorResponse> unexpected(Exception e) {
		log.error("思いがけないエラーが起きました", e);
		return error(HttpStatus.INTERNAL_SERVER_ERROR, "サーバーでエラーが起きました。時間をおいてもう一度お試しください");
	}

	/** 本体の値が、@NotBlank・@Size などの決まりに合わないとき */
	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		String message = e.getBindingResult().getFieldErrors().stream()
				.min(Comparator.comparingInt((FieldError error) -> indexOf(FIELD_ORDER, error.getField()))
						.thenComparingInt(error -> indexOf(CODE_ORDER, error.getCode())))
				// 画像の欄に文字が送られてきたなど、型が合わないときは、Spring の英語の文ではなく、決まった文にする
				.map(error -> error.isBindingFailure() ? "入力の形式が正しくありません" : error.getDefaultMessage())
				.orElse("入力した値を確認してください");
		return new ResponseEntity<>(new ErrorResponse(HttpStatus.BAD_REQUEST.value(), message), HttpStatus.BAD_REQUEST);
	}

	/** 送られてきたファイルが大きすぎるとき（上限は application.yml の spring.servlet.multipart） */
	@Override
	protected ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException e,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return new ResponseEntity<>(new ErrorResponse(HttpStatus.BAD_REQUEST.value(), "画像は5MB以下にしてください"),
				HttpStatus.BAD_REQUEST);
	}

	/** 本体が JSON として読めないとき（形が壊れている、など） */
	@Override
	protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException e,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return new ResponseEntity<>(new ErrorResponse(HttpStatus.BAD_REQUEST.value(), "入力の形式が正しくありません"),
				HttpStatus.BAD_REQUEST);
	}

	/** Spring が出すそのほかのエラー（405 など）も、{ status, message } の形にする */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object body, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		String message = switch (status.value()) {
		case 404 -> "見つかりません";
		case 405 -> "この操作はできません";
		default -> status.is4xxClientError() ? "リクエストが正しくありません" : "サーバーでエラーが起きました。時間をおいてもう一度お試しください";
		};
		return new ResponseEntity<>(new ErrorResponse(status.value(), message), headers, status);
	}

	private static ResponseEntity<ErrorResponse> error(HttpStatus status, String message) {
		return new ResponseEntity<>(new ErrorResponse(status.value(), message), status);
	}

	private static int indexOf(List<String> order, String value) {
		int index = order.indexOf(value);
		return index == -1 ? order.size() : index;
	}
}
