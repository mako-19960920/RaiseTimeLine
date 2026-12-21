package com.raisetimeline.common.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * 画像を S3 に置くクラスのテスト。本物の AWS にはつながず、S3 に送る内容だけを確かめる。
 */
@SuppressWarnings("unchecked")
class S3ImageStorageTest {

	private static final String BASE_URL = "https://images.example.com";

	private final S3Client s3 = mock(S3Client.class);
	private final S3ImageStorage storage = new S3ImageStorage(s3, "test-bucket", BASE_URL);

	@Test
	void ランダムな名前で保存しCloudFrontのURLを返す() throws IOException {
		// 利用者が付けた名前と形式（evil.html、text/html）は使わない
		MockMultipartFile image = new MockMultipartFile("image", "../../evil.html", "text/html", new byte[] { 1, 2, 3 });

		String url = storage.save(image, ImageType.PNG, "posts");

		assertThat(url).matches("https://images\\.example\\.com/posts/[0-9a-f-]{36}\\.png");
		ArgumentCaptor<Consumer<PutObjectRequest.Builder>> request = ArgumentCaptor.captor();
		ArgumentCaptor<RequestBody> body = ArgumentCaptor.captor();
		verify(s3).putObject(request.capture(), body.capture());
		PutObjectRequest sent = PutObjectRequest.builder().applyMutation(request.getValue()).build();
		assertThat(sent.bucket()).isEqualTo("test-bucket");
		assertThat(BASE_URL + "/" + sent.key()).isEqualTo(url);
		assertThat(sent.contentType()).isEqualTo("image/png");
		assertThat(sent.cacheControl()).isEqualTo("public, max-age=3600");
		assertThat(body.getValue().optionalContentLength()).contains(3L);
	}

	@Test
	void JPGはimage_jpegとして保存する() {
		MockMultipartFile image = new MockMultipartFile("icon", new byte[] { 1 });

		String url = storage.save(image, ImageType.JPEG, "icons");

		assertThat(url).startsWith(BASE_URL + "/icons/").endsWith(".jpg");
		ArgumentCaptor<Consumer<PutObjectRequest.Builder>> request = ArgumentCaptor.captor();
		verify(s3).putObject(request.capture(), any(RequestBody.class));
		assertThat(PutObjectRequest.builder().applyMutation(request.getValue()).build().contentType())
				.isEqualTo("image/jpeg");
	}

	@Test
	void 保存に失敗したら例外を投げる() {
		when(s3.putObject(any(Consumer.class), any(RequestBody.class)))
				.thenThrow(SdkClientException.create("つながらない"));

		assertThatThrownBy(() -> storage.save(new MockMultipartFile("image", new byte[] { 1 }), ImageType.PNG, "posts"))
				.isInstanceOf(SdkClientException.class);
	}

	@Test
	void 保存したURLの画像を消す() {
		storage.delete(BASE_URL + "/icons/a.png");

		ArgumentCaptor<Consumer<DeleteObjectRequest.Builder>> request = ArgumentCaptor.captor();
		verify(s3).deleteObject(request.capture());
		DeleteObjectRequest sent = DeleteObjectRequest.builder().applyMutation(request.getValue()).build();
		assertThat(sent.bucket()).isEqualTo("test-bucket");
		assertThat(sent.key()).isEqualTo("icons/a.png");
	}

	@Test
	void S3の画像ではないURLは消さない() {
		storage.delete(null);
		storage.delete("/images/posts/a.png");
		storage.delete("https://images.example.com.evil.example/posts/a.png");

		verifyNoInteractions(s3);
	}

	@Test
	void 消すのに失敗してもエラーにしない() {
		when(s3.deleteObject(any(Consumer.class))).thenThrow(SdkClientException.create("つながらない"));

		assertThatCode(() -> storage.delete(BASE_URL + "/posts/a.png")).doesNotThrowAnyException();
	}
}
