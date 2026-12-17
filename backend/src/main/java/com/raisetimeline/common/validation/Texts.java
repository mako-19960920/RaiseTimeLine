package com.raisetimeline.common.validation;

/**
 * 入力された文章の、改行のそろえ方と文字数の数え方（投稿・コメントで共通）。
 */
public final class Texts {

	private Texts() {
	}

	/**
	 * 改行を \n にそろえる。multipart/form-data で送ると、ブラウザが改行を \r\n（2文字）に変えるので、
	 * そのままだと、画面の残り文字数と合わなくなるため。
	 */
	public static String normalizeNewlines(String text) {
		return text == null ? null : text.replace("\r\n", "\n");
	}

	/**
	 * 文字数が max 以内か（null なら問題なしとする）。
	 * 絵文字は、Java の length() だと2文字以上になることがある。DB の LENGTH と同じ数え方（コードポイント）で数える。
	 */
	public static boolean isWithinLimit(String text, int max) {
		return text == null || text.codePointCount(0, text.length()) <= max;
	}
}
