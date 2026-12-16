package com.raisetimeline.common.exception;

/**
 * エラーの応答。要件定義書「3.5 API 共通ルール」の形 { "status": 400, "message": "..." }。
 * 画面は message をそのまま表示する。
 */
public record ErrorResponse(int status, String message) {
}
