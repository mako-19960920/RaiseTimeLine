package com.raisetimeline.common.exception;

/**
 * ログインに失敗したとき、ログイン中のユーザーが見つからないとき（401 になる）。
 */
public class UnauthorizedException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public UnauthorizedException(String message) {
		super(message);
	}
}
