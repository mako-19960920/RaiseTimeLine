package com.raisetimeline.like.dto;

/**
 * いいね・いいね取消のあとの状態（画面のボタンと数を、すぐに新しくするために使う）。
 *
 * @param likeCount いいね数
 * @param liked 自分がいいね済みか
 */
public record LikeResponse(int likeCount, boolean liked) {
}
