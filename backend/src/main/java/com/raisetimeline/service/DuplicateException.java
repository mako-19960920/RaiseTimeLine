package com.raisetimeline.service;

/**
 * メールアドレスかユーザー名が、すでに使われているとき（409 になる）。
 */
public class DuplicateException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public DuplicateException(String message) {
		super(message);
	}
}
