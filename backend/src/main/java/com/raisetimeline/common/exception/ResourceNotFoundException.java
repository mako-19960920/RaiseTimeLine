package com.raisetimeline.common.exception;

/**
 * 対象が無いとき（404 になる）。
 */
public class ResourceNotFoundException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public ResourceNotFoundException(String message) {
		super(message);
	}
}
