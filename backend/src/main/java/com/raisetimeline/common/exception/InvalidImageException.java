package com.raisetimeline.common.exception;

/**
 * JPG・PNG ではない画像が送られてきたとき（400 になる）。
 */
public class InvalidImageException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public InvalidImageException(String message) {
		super(message);
	}
}
