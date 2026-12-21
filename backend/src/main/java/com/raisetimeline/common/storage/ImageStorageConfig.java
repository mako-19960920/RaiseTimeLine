package com.raisetimeline.common.storage;

import java.nio.file.Path;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * 画像の置き場所を決める。
 * - 環境変数 S3_BUCKET があれば、AWS S3 に置く
 * - 無ければ、PC のフォルダ（backend/uploads）に置く。AWS を使わずに開発やテストをするため
 */
@Configuration
public class ImageStorageConfig {

	/** S3 からの返事を待つ時間。返事が無いときに、画面をずっと待たせないため */
	private static final Duration TIMEOUT = Duration.ofSeconds(30);

	@Bean
	ImageStorage imageStorage(@Value("${app.image.upload-dir}") Path uploadDir,
			@Value("${app.image.s3-bucket}") String bucket,
			@Value("${app.image.s3-region}") String region,
			@Value("${app.image.base-url}") String baseUrl) {
		if (bucket.isBlank()) {
			return new LocalImageStorage(uploadDir);
		}
		if (!baseUrl.startsWith("https://")) {
			throw new IllegalStateException(
					"S3_BUCKET を設定したときは、IMAGE_BASE_URL に CloudFront の URL（https:// で始まる）を設定してください");
		}
		// AWS の鍵は、コードにも設定にも書かない。AWS SDK が、環境に合わせて自分で探す
		// （PC では環境変数 AWS_PROFILE のプロファイル、EC2 では EC2 に付けた IAM ロール）
		S3Client s3 = S3Client.builder()
				.region(Region.of(region))
				.overrideConfiguration(config -> config.apiCallTimeout(TIMEOUT))
				.build();
		return new S3ImageStorage(s3, bucket, baseUrl);
	}
}
