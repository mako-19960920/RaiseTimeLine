package com.raisetimeline.post.dto;

/**
 * 新しい投稿の数の応答（GET /api/posts/new-count）。タイムライン画面の「N件の新しい投稿があります」に使う。
 *
 * @param count since より後に投稿された数
 */
public record NewPostCountResponse(long count) {
}
