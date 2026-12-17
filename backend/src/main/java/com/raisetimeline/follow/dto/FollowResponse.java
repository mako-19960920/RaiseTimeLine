package com.raisetimeline.follow.dto;

/**
 * フォロー・フォロー解除のあとの状態（画面のボタンと数を、すぐに新しくするために使う）。
 *
 * @param following 自分が、この人をフォロー中か
 * @param followerCount この人のフォロワー数
 */
public record FollowResponse(boolean following, int followerCount) {
}
