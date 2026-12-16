package com.raisetimeline.timeline.dto;

import java.util.List;

import com.raisetimeline.post.dto.PostResponse;

/**
 * タイムラインの応答。
 *
 * @param posts 投稿（新しい順）
 * @param hasMore 続きがあるか（「もっと見る」を出すか）。続きは、最後の投稿の id を beforeId に付けて呼ぶと読める
 */
public record TimelineResponse(List<PostResponse> posts, boolean hasMore) {
}
