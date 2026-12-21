package com.raisetimeline.search.dto;

import java.util.List;

import com.raisetimeline.common.dto.UserCardResponse;

/**
 * ユーザー検索の応答。
 *
 * @param users ユーザー（ユーザー名の順）
 * @param hasMore 続きがあるか。続きは、最後の人の username を afterUsername に付けて呼ぶと読める
 */
public record UserSearchResponse(List<UserCardResponse> users, boolean hasMore) {
}
