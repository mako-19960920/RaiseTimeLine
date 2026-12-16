package com.raisetimeline.common.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * 画像を PC のフォルダ（application.yml の app.image.upload-dir）に置く。
 * ファイル名は、ほかの人が推測できないランダムな名前（UUID）にする。利用者が付けた名前は使わない。
 */
@Component
public class LocalImageStorage implements ImageStorage {

	/** 画像の URL の先頭。この URL で読めるようにする設定は WebConfig にある */
	public static final String URL_PREFIX = "/images/";

	private static final Logger log = LoggerFactory.getLogger(LocalImageStorage.class);

	private final Path root;

	public LocalImageStorage(@Value("${app.image.upload-dir}") Path uploadDir) {
		this.root = uploadDir.toAbsolutePath().normalize();
	}

	@Override
	public String save(MultipartFile image, ImageType type, String folder) {
		String path = folder + "/" + UUID.randomUUID() + type.extension();
		Path file = root.resolve(path);
		try (InputStream in = image.getInputStream()) {
			Files.createDirectories(file.getParent());
			Files.copy(in, file);
		} catch (IOException e) {
			throw new UncheckedIOException("画像を保存できませんでした", e);
		}
		return URL_PREFIX + path;
	}

	@Override
	public void delete(String imageUrl) {
		if (imageUrl == null) {
			return;
		}
		if (!imageUrl.startsWith(URL_PREFIX)) {
			log.warn("このフォルダの画像ではないので、消しませんでした：{}", imageUrl);
			return;
		}
		Path file = root.resolve(imageUrl.substring(URL_PREFIX.length())).normalize();
		// 「../」などで、画像のフォルダの外を指していないかを確かめる
		if (!file.startsWith(root)) {
			log.warn("画像のフォルダの外なので、消しませんでした：{}", imageUrl);
			return;
		}
		try {
			Files.deleteIfExists(file);
		} catch (IOException e) {
			log.warn("画像を消せませんでした：{}", imageUrl, e);
		}
	}
}
