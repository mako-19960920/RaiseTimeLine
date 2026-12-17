package com.raisetimeline.common.dto;

/**
 * 投稿やコメントに付ける、書いた人の情報。メールアドレスは返さない。
 *
 * @param iconImageUrl アイコン画像の URL。無ければ null
 */
public record UserSummary(Long id, String username, String displayName, String iconImageUrl) {
}
