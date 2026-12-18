package com.raisetimeline.post.event;

/**
 * 投稿が作られた、という出来事。PostService が投稿を保存したあとに出す。
 * 受け取った TimelineWebSocketHandler が、タイムラインを開いている画面へ知らせる。
 * こうすると、投稿のコードは WebSocket のことを知らなくて済む。
 *
 * @param postId 作られた投稿の ID
 * @param userId 投稿した人の ID
 */
public record PostCreatedEvent(Long postId, Long userId) {
}
