package com.raisetimeline.common.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

/**
 * 設定に合わせて、画像の置き場所が切り替わるかのテスト。
 */
class ImageStorageConfigTest {

	private static final Path UPLOAD_DIR = Path.of("build/test-uploads");
	private static final String REGION = "ap-northeast-1";

	private final ImageStorageConfig config = new ImageStorageConfig();

	@Test
	void バケットの設定が無ければPCのフォルダに置く() {
		assertThat(config.imageStorage(UPLOAD_DIR, "", REGION, "")).isInstanceOf(LocalImageStorage.class);
	}

	@Test
	void バケットの設定があればS3に置く() {
		ImageStorage storage = config.imageStorage(UPLOAD_DIR, "test-bucket", REGION, "https://images.example.com");

		assertThat(storage).isInstanceOf(S3ImageStorage.class);
		((S3ImageStorage) storage).close();
	}

	@Test
	void バケットだけでURLが無ければ起動時にエラーにする() {
		assertThatThrownBy(() -> config.imageStorage(UPLOAD_DIR, "test-bucket", REGION, ""))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("IMAGE_BASE_URL");
	}
}
