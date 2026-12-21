package com.raisetimeline.post.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockMultipartFile;

import com.raisetimeline.auth.repository.UserMapper;
import com.raisetimeline.common.exception.BadRequestException;
import com.raisetimeline.common.exception.ForbiddenException;
import com.raisetimeline.common.exception.InvalidImageException;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.common.exception.SaveFailedException;
import com.raisetimeline.common.exception.UnauthorizedException;
import com.raisetimeline.common.storage.ImageStorage;
import com.raisetimeline.entity.User;
import com.raisetimeline.post.dto.PostRequest;
import com.raisetimeline.post.dto.PostResponse;
import com.raisetimeline.post.repository.PostMapper;
import com.raisetimeline.post.repository.PostWithUser;

/**
 * 投稿の作成・編集・削除の処理のテスト（docs/features/post.md）。DB と画像の置き場所を、偽物（モック）に取り替えて確かめる。
 * 投稿 10 は、ユーザー 1 が書いた、画像の付いた投稿。
 */
class PostServiceTest {

	private static final byte[] JPG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3, 4, 5 };
	private static final String NEW_URL = "/images/posts/new.jpg";
	private static final String OLD_URL = "/images/posts/old.jpg";
	private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 12, 21, 10, 0);

	private final PostMapper postMapper = mock(PostMapper.class);
	private final UserMapper userMapper = mock(UserMapper.class);
	private final ImageStorage imageStorage = mock(ImageStorage.class);
	private final PostService postService = new PostService(postMapper, userMapper, imageStorage);

	private final MockMultipartFile image = new MockMultipartFile("image", "a.jpg", null, JPG);
	private final PostRequest request = new PostRequest("こんにちは", image, null);

	@BeforeEach
	void setUp() {
		User user = new User();
		user.setId(1L);
		user.setUsername("taro");
		user.setDisplayName("太郎");
		given(userMapper.findById(1L)).willReturn(user);
		given(imageStorage.save(any(), any(), any())).willReturn(NEW_URL);
		given(postMapper.findById(10L, 1L)).willReturn(savedPost());
		// 同じ投稿を、ユーザー 2 が見たとき
		given(postMapper.findById(10L, 2L)).willReturn(savedPost());
	}

	// ---------- 投稿する ----------

	@Test
	void 画像を付けて投稿すると保存した画像のURLと投稿した人の情報を返す() {
		givenInsertSucceeds();

		PostResponse response = postService.create(1L, request);

		assertThat(response.id()).isEqualTo(11L);
		assertThat(response.content()).isEqualTo("こんにちは");
		assertThat(response.imageUrl()).isEqualTo(NEW_URL);
		assertThat(response.edited()).isFalse();
		assertThat(response.user().id()).isEqualTo(1L);
		assertThat(response.user().username()).isEqualTo("taro");
		assertThat(response.user().displayName()).isEqualTo("太郎");
	}

	@Test
	void 文章だけで投稿すると画像は保存しない() {
		givenInsertSucceeds();

		assertThat(postService.create(1L, new PostRequest("こんにちは", null, null)).imageUrl()).isNull();
		verifyNoInteractions(imageStorage);
	}

	@Test
	void 投稿する人がもういないとエラーになり何も保存しない() {
		given(userMapper.findById(1L)).willReturn(null);

		assertThatThrownBy(() -> postService.create(1L, request))
				.isInstanceOf(UnauthorizedException.class)
				.hasMessage("ログインしてください");
		verifyNoInteractions(postMapper, imageStorage);
	}

	@Test
	void 画像の形式が違うとエラーになり何も保存しない() {
		var text = new MockMultipartFile("image", "a.png", null, "ただの文章です".getBytes());

		assertThatThrownBy(() -> postService.create(1L, new PostRequest("こんにちは", text, null)))
				.isInstanceOf(InvalidImageException.class)
				.hasMessage("JPG・PNG形式の画像を選択してください");
		verifyNoInteractions(postMapper, imageStorage);
	}

	@Test
	void 投稿をDBに書けなければ保存した画像を消す() {
		willThrow(new DataAccessResourceFailureException("DB が止まった")).given(postMapper).insert(any());

		assertThatThrownBy(() -> postService.create(1L, request))
				.isInstanceOf(SaveFailedException.class)
				.hasMessage("投稿に失敗しました。再度お試しください");
		verify(imageStorage).delete(NEW_URL);
	}

	@Test
	void 画像を保存できなければDBに書かない() {
		given(imageStorage.save(any(), any(), any()))
				.willThrow(new UncheckedIOException(new IOException("容量が足りない")));

		assertThatThrownBy(() -> postService.create(1L, request))
				.isInstanceOf(SaveFailedException.class)
				.hasMessage("投稿に失敗しました。再度お試しください");
		verify(postMapper, never()).insert(any());
	}

	// ---------- 見る ----------

	@Test
	void ほかの人の投稿も見られる() {
		assertThat(postService.get(2L, 10L).id()).isEqualTo(10L);
	}

	@Test
	void 無い投稿は見ることも編集も削除もできない() {
		assertThatThrownBy(() -> postService.get(1L, 99L))
				.isInstanceOf(ResourceNotFoundException.class).hasMessage("投稿が見つかりません");
		assertThatThrownBy(() -> postService.update(1L, 99L, request))
				.isInstanceOf(ResourceNotFoundException.class).hasMessage("投稿が見つかりません");
		assertThatThrownBy(() -> postService.delete(1L, 99L))
				.isInstanceOf(ResourceNotFoundException.class).hasMessage("投稿が見つかりません");
		verifyNothingChanged();
	}

	// ---------- 編集する ----------

	/**
	 * 編集したあとの画像のデシジョンテーブル（docs/testing.md の 3.3）。
	 * 新しい画像を選んだか・画像を外すか → 編集したあとの画像・古い画像を消すか
	 */
	@ParameterizedTest
	@CsvSource({
			"true, false, " + NEW_URL + ", true",
			"true, true, " + NEW_URL + ", true",
			"false, true, , true",
			"false, false, " + OLD_URL + ", false" })
	void 編集したあとの画像は新しい画像と外すの組み合わせで決まる(boolean hasNewImage, boolean removeImage, String imageUrl,
			boolean oldImageDeleted) {
		given(postMapper.update(any())).willReturn(1);

		PostResponse response = postService.update(1L, 10L,
				new PostRequest("直しました", hasNewImage ? image : null, removeImage));

		assertThat(response.content()).isEqualTo("直しました");
		assertThat(response.imageUrl()).isEqualTo(imageUrl);
		if (oldImageDeleted) {
			verify(imageStorage).delete(OLD_URL);
		} else {
			verify(imageStorage, never()).delete(any());
		}
	}

	@Test
	void ほかの人の投稿は編集できず何も変わらない() {
		assertThatThrownBy(() -> postService.update(2L, 10L, request))
				.isInstanceOf(ForbiddenException.class)
				.hasMessage("この投稿は編集・削除できません");
		verifyNothingChanged();
	}

	@Test
	void 編集をDBに書けなければ新しい画像だけを消し古い画像は残す() {
		given(postMapper.update(any())).willThrow(new DataAccessResourceFailureException("DB が止まった"));

		assertThatThrownBy(() -> postService.update(1L, 10L, request)).isInstanceOf(SaveFailedException.class);
		verify(imageStorage).delete(NEW_URL);
		verify(imageStorage, never()).delete(OLD_URL);
	}

	@Test
	void 編集の途中で投稿が削除されたら新しい画像を消して404() {
		given(postMapper.update(any())).willReturn(0);

		assertThatThrownBy(() -> postService.update(1L, 10L, request))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("投稿が見つかりません");
		verify(imageStorage).delete(NEW_URL);
	}

	// ---------- 削除する ----------

	@Test
	void 自分の投稿を削除すると画像も消す() {
		postService.delete(1L, 10L);

		verify(postMapper).delete(10L);
		verify(imageStorage).delete(OLD_URL);
	}

	@Test
	void ほかの人の投稿は削除できず何も変わらない() {
		assertThatThrownBy(() -> postService.delete(2L, 10L))
				.isInstanceOf(ForbiddenException.class)
				.hasMessage("この投稿は編集・削除できません");
		verifyNothingChanged();
	}

	// ---------- 新しい投稿の数 ----------

	@Test
	void 新しい投稿の数はタブに合った範囲で数える() {
		given(postMapper.countNewer(CREATED_AT)).willReturn(3L);
		given(postMapper.countNewerFollowing(1L, CREATED_AT)).willReturn(2L);

		assertThat(postService.countNew(1L, CREATED_AT, "all").count()).isEqualTo(3);
		assertThat(postService.countNew(1L, CREATED_AT, "following").count()).isEqualTo(2);
	}

	@Test
	void 決まっていないタブならエラーになり数えない() {
		assertThatThrownBy(() -> postService.countNew(1L, CREATED_AT, "popular"))
				.isInstanceOf(BadRequestException.class)
				.hasMessage("tab は all か following にしてください");
		verifyNoInteractions(postMapper);
	}

	// ---------- 手伝い ----------

	private static PostWithUser savedPost() {
		PostWithUser post = new PostWithUser();
		post.setId(10L);
		post.setUserId(1L);
		post.setContent("前の文章");
		post.setImageUrl(OLD_URL);
		post.setCreatedAt(CREATED_AT);
		post.setUpdatedAt(CREATED_AT);
		return post;
	}

	/** 本物の DB と同じように、追加したときに番号と日時を付ける */
	private void givenInsertSucceeds() {
		willAnswer(invocation -> {
			PostWithUser post = invocation.getArgument(0);
			post.setId(11L);
			post.setCreatedAt(CREATED_AT);
			post.setUpdatedAt(CREATED_AT);
			return null;
		}).given(postMapper).insert(any());
	}

	private void verifyNothingChanged() {
		verify(postMapper, never()).update(any());
		verify(postMapper, never()).delete(any());
		verifyNoInteractions(imageStorage);
	}
}
