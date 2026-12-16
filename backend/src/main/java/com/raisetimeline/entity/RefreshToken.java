package com.raisetimeline.entity;

import java.time.LocalDateTime;

/**
 * refresh_tokens テーブルの1行（docs/database-design.md の「2.7 refresh_tokens」）。
 */
public class RefreshToken {

	private Long id;
	private Long userId;
	/** トークンのハッシュ。トークンそのものは保存しない */
	private String tokenHash;
	private LocalDateTime expiresAt;

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public Long getUserId() {
		return userId;
	}

	public void setUserId(Long userId) {
		this.userId = userId;
	}

	public String getTokenHash() {
		return tokenHash;
	}

	public void setTokenHash(String tokenHash) {
		this.tokenHash = tokenHash;
	}

	public LocalDateTime getExpiresAt() {
		return expiresAt;
	}

	public void setExpiresAt(LocalDateTime expiresAt) {
		this.expiresAt = expiresAt;
	}
}
