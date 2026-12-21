package com.raisetimeline.common.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;

import org.springframework.web.multipart.MultipartFile;

import com.raisetimeline.common.exception.InvalidImageException;

/**
 * 使える画像の形式（JPG・PNG）。
 * ファイル名の拡張子は変えられるので信じず、ファイルの先頭にある、形式ごとに決まった印（バイト列）で見分ける。
 */
public enum ImageType {

	JPEG(".jpg", "image/jpeg", new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF }),
	PNG(".png", "image/png", new byte[] { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n' });

	private final String extension;
	private final String contentType;
	private final byte[] signature;

	ImageType(String extension, String contentType, byte[] signature) {
		this.extension = extension;
		this.contentType = contentType;
		this.signature = signature;
	}

	public String extension() {
		return extension;
	}

	/** ブラウザに画像の種類を伝える値（Content-Type） */
	public String contentType() {
		return contentType;
	}

	/** 画像が送られてきたか。ファイルを選んでいない入力欄は、名前の無い空のファイルとして届くことがある */
	public static boolean isSent(MultipartFile image) {
		return image != null && !(image.isEmpty() && (image.getOriginalFilename() == null
				|| image.getOriginalFilename().isEmpty()));
	}

	/** 画像の形式を見分ける。JPG・PNG でなければ InvalidImageException（400）にする */
	public static ImageType detect(MultipartFile image) {
		byte[] head;
		try (InputStream in = image.getInputStream()) {
			head = in.readNBytes(PNG.signature.length);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return Arrays.stream(values())
				.filter(type -> head.length >= type.signature.length
						&& Arrays.equals(head, 0, type.signature.length, type.signature, 0, type.signature.length))
				.findFirst()
				.orElseThrow(() -> new InvalidImageException("JPG・PNG形式の画像を選択してください"));
	}
}
