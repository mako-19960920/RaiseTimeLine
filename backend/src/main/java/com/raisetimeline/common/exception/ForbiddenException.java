package com.raisetimeline.common.exception;

/**
 * ほかの人のものを操作しようとしたとき（403 になる）。
 */
public class ForbiddenException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public ForbiddenException(String message) {
		super(message);
	}
}
