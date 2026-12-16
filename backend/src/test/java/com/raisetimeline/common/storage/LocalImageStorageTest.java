package com.raisetimeline.common.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

/**
 * 画像を PC のフォルダに置くクラスのテスト。
 */
class LocalImageStorageTest {

	@TempDir
	private Path temp;

	@Test
	void 利用者が付けたファイル名は使わずフォルダの中に保存する() {
		LocalImageStorage storage = new LocalImageStorage(temp.resolve("uploads"));
		MockMultipartFile image = new MockMultipartFile("image", "../../evil.exe", null, new byte[] { 1 });

		String url = storage.save(image, ImageType.PNG, "posts");

		assertThat(url).matches("/images/posts/[0-9a-f-]{36}\\.png");
		assertThat(temp.resolve("uploads").resolve(url.substring("/images/".length()))).exists();
	}

	@Test
	void 画像のフォルダの外のファイルは消さない() throws Exception {
		LocalImageStorage storage = new LocalImageStorage(temp.resolve("uploads"));
		Path outside = Files.createFile(temp.resolve("secret.txt"));

		storage.delete("/images/../secret.txt");
		storage.delete("https://example.com/secret.txt");
		storage.delete(null);

		assertThat(outside).exists();
	}

	@Test
	void もう無い画像を消してもエラーにならない() {
		LocalImageStorage storage = new LocalImageStorage(temp.resolve("uploads"));

		assertThatCode(() -> storage.delete("/images/posts/none.png")).doesNotThrowAnyException();
	}
}
