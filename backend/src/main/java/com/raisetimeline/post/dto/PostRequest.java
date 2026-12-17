package com.raisetimeline.post.dto;

import jakarta.validation.constraints.AssertTrue;

import org.springframework.web.multipart.MultipartFile;

import com.raisetimeline.common.validation.Texts;

/**
 * 投稿の作成・編集の入力（multipart/form-data）。
 * 決まりとエラーの文言は、docs/features/post.md の「4. バリデーションルール」「5. エラーケース」のとおり。
 * 画像の形式は、中身を読まないと分からないので、ImageType で確かめる。
 *
 * @param content 投稿テキスト
 * @param image 添付画像。付けないときは送らない
 * @param removeImage 編集のとき、今の画像を外すなら true（新しい画像も送ったときは、差し替えになる）
 */
public record PostRequest(String content, MultipartFile image, Boolean removeImage) {

	private static final int MAX_CONTENT = 280;

	public PostRequest {
		content = Texts.normalizeNewlines(content);
	}

	/** 空白や改行だけのときも、未入力とみなす */
	@AssertTrue(message = "投稿テキストを入力してください")
	public boolean isContentPresent() {
		return content != null && !content.isBlank();
	}

	@AssertTrue(message = "投稿テキストは280文字以内で入力してください")
	public boolean isContentWithinLimit() {
		return Texts.isWithinLimit(content, MAX_CONTENT);
	}

	/** 画像が送られてきたか。ファイルを選んでいない入力欄は、名前の無い空のファイルとして届くことがある */
	public boolean hasImage() {
		return image != null && !(image.isEmpty() && (image.getOriginalFilename() == null
				|| image.getOriginalFilename().isEmpty()));
	}

	/** 今の画像を外すか */
	public boolean wantsImageRemoved() {
		return Boolean.TRUE.equals(removeImage);
	}
}
