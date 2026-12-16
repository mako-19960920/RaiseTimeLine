package com.raisetimeline.common.storage;

import org.springframework.web.multipart.MultipartFile;

/**
 * 画像の置き場所。今は PC のフォルダに置く（LocalImageStorage）。
 * AWS を使い始めるときは、S3 に置くクラスを作って差し替える。使う側（PostService など）は変えなくてよい。
 */
public interface ImageStorage {

	/**
	 * 画像を保存し、ブラウザから見るための URL を返す。
	 *
	 * @param folder 分けて置くフォルダの名前（投稿の画像なら posts）
	 */
	String save(MultipartFile image, ImageType type, String folder);

	/**
	 * save が返した URL の画像を消す。null なら何もしない。
	 * 消せなくてもエラーにせず、ログに残す（投稿の保存や削除は終わっていて、利用者には影響が無いため）。
	 */
	void delete(String imageUrl);
}
