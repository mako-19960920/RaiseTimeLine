package com.raisetimeline.common.exception;

/**
 * メールアドレスかユーザー名が、すでに使われているとき（409 になる）。
 */
public class DuplicateResourceException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public DuplicateResourceException(String message) {
		super(message);
	}
}
