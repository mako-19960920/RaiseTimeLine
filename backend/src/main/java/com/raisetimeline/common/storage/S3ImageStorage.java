package com.raisetimeline.common.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.multipart.MultipartFile;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * 画像を AWS S3 に置く。使うかどうかは ImageStorageConfig で決める。
 * - バケットは非公開。ブラウザは CloudFront の URL で画像を読む（docs/infrastructure.md）
 * - ファイル名は、LocalImageStorage と同じく、ほかの人が推測できないランダムな名前（UUID）にする
 */
public class S3ImageStorage implements ImageStorage, AutoCloseable {

	/**
	 * CloudFront とブラウザが、画像のコピーを持ってよい時間（1時間）。
	 * 差し替えた画像は別の名前になるので、すぐに新しい画像が出る。削除した画像は、URL を知っていれば最長でこの時間だけ見える
	 */
	private static final String CACHE_CONTROL = "public, max-age=3600";

	private static final Logger log = LoggerFactory.getLogger(S3ImageStorage.class);

	private final S3Client s3;
	private final String bucket;
	private final String urlPrefix;

	/**
	 * @param baseUrl 画像の URL の頭に付ける CloudFront の URL（例：https://xxxx.cloudfront.net）
	 */
	public S3ImageStorage(S3Client s3, String bucket, String baseUrl) {
		this.s3 = s3;
		this.bucket = bucket;
		this.urlPrefix = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
	}

	@Override
	public String save(MultipartFile image, ImageType type, String folder) {
		String key = folder + "/" + UUID.randomUUID() + type.extension();
		try (InputStream in = image.getInputStream()) {
			// 形式（Content-Type）は、利用者が送ってきた値ではなく、中身を見て判定したものを付ける
			s3.putObject(request -> request.bucket(bucket).key(key)
					.contentType(type.contentType()).cacheControl(CACHE_CONTROL),
					RequestBody.fromInputStream(in, image.getSize()));
		} catch (IOException e) {
			throw new UncheckedIOException("画像を保存できませんでした", e);
		}
		return urlPrefix + key;
	}

	@Override
	public void delete(String imageUrl) {
		if (imageUrl == null) {
			return;
		}
		if (!imageUrl.startsWith(urlPrefix)) {
			log.warn("S3 の画像ではないので、消しませんでした：{}", imageUrl);
			return;
		}
		String key = imageUrl.substring(urlPrefix.length());
		try {
			s3.deleteObject(request -> request.bucket(bucket).key(key));
		} catch (SdkException e) {
			log.warn("画像を消せませんでした：{}", imageUrl, e);
		}
	}

	/** アプリを止めるときに、S3 との通信を片付ける */
	@Override
	public void close() {
		s3.close();
	}
}
