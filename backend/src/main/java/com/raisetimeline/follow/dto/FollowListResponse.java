package com.raisetimeline.follow.dto;

import java.util.List;

import com.raisetimeline.common.dto.UserCardResponse;

/**
 * フォロー一覧・フォロワー一覧の応答。
 *
 * @param users ユーザー（フォローが新しい順）
 * @param nextBeforeId 続きを読むときに、beforeId に付ける番号。続きが無ければ null。
 *            ユーザーの番号ではなくフォローの番号なので、投稿の一覧と違って、users からは分からない
 */
public record FollowListResponse(List<UserCardResponse> users, Long nextBeforeId) {
}
