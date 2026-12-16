package com.raisetimeline.common.exception;

/**
 * 保存に失敗したとき（500 になる）。元のエラーはログに残し、利用者には message だけを見せる。
 */
public class SaveFailedException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public SaveFailedException(String message, Throwable cause) {
		super(message, cause);
	}
}
