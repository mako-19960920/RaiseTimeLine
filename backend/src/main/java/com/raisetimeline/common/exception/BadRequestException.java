package com.raisetimeline.common.exception;

/**
 * 入力の値は読めるが、その操作はできないとき（400 になる。自分自身をフォローしようとしたときなど）。
 */
public class BadRequestException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public BadRequestException(String message) {
		super(message);
	}
}
