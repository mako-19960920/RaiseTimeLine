package com.raisetimeline.post.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockMultipartFile;

import com.raisetimeline.auth.repository.UserMapper;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.common.exception.SaveFailedException;
import com.raisetimeline.common.storage.ImageStorage;
import com.raisetimeline.entity.Post;
import com.raisetimeline.entity.User;
import com.raisetimeline.post.dto.PostRequest;
import com.raisetimeline.post.event.PostCreatedEvent;
import com.raisetimeline.post.repository.PostMapper;
import com.raisetimeline.post.repository.PostWithUser;

/**
 * 保存に失敗したときに、画像のファイルが正しく片付くかと、投稿したときに新しい投稿の知らせを出すかのテスト。
 * 本物の DB では失敗を起こしにくいので、DB と画像の置き場所を、偽物（モック）に取り替えて確かめる。
 */
class PostServiceTest {

	private static final byte[] JPG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3, 4, 5 };
	private static final String NEW_URL = "/images/posts/new.jpg";
	private static final String OLD_URL = "/images/posts/old.jpg";
	private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 12, 18, 12, 0);

	private final PostMapper postMapper = mock(PostMapper.class);
	private final UserMapper userMapper = mock(UserMapper.class);
	private final ImageStorage imageStorage = mock(ImageStorage.class);
	private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
	private final PostService postService = new PostService(postMapper, userMapper, imageStorage, eventPublisher);

	private final PostRequest request = new PostRequest("こんにちは", new MockMultipartFile("image", "a.jpg", null, JPG),
			null);

	@BeforeEach
	void setUp() {
		given(userMapper.findById(1L)).willReturn(new User());
		given(imageStorage.save(any(), any(), any())).willReturn(NEW_URL);
		PostWithUser post = new PostWithUser();
		post.setId(10L);
		post.setUserId(1L);
		post.setImageUrl(OLD_URL);
		post.setCreatedAt(CREATED_AT);
		post.setUpdatedAt(CREATED_AT);
		given(postMapper.findById(10L, 1L)).willReturn(post);
	}

	@Test
	void 投稿したら新しい投稿の知らせを出す() {
		willAnswer(invocation -> {
			invocation.<Post>getArgument(0).setId(10L);
			return null;
		}).given(postMapper).insert(any());

		postService.create(1L, request);

		verify(eventPublisher).publishEvent(argThat((Object event) -> event.equals(new PostCreatedEvent(10L, 1L))));
	}

	@Test
	void 投稿をDBに書けなければ保存した画像を消す() {
		willThrow(new DataAccessResourceFailureException("DB が止まった")).given(postMapper).insert(any());

		assertThatThrownBy(() -> postService.create(1L, request))
				.isInstanceOf(SaveFailedException.class)
				.hasMessage("投稿に失敗しました。再度お試しください");
		verify(imageStorage).delete(NEW_URL);
		verify(eventPublisher, never()).publishEvent(any(Object.class));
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

	@Test
	void 編集をDBに書けなければ新しい画像だけを消し古い画像は残す() {
		given(postMapper.update(any(), any(), any())).willThrow(new DataAccessResourceFailureException("DB が止まった"));

		assertThatThrownBy(() -> postService.update(1L, 10L, request)).isInstanceOf(SaveFailedException.class);
		verify(imageStorage).delete(NEW_URL);
		verify(imageStorage, never()).delete(OLD_URL);
	}

	@Test
	void 編集の途中で投稿が削除されたら新しい画像を消して404() {
		given(postMapper.update(any(), any(), any())).willReturn(0);

		assertThatThrownBy(() -> postService.update(1L, 10L, request))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("投稿が見つかりません");
		verify(imageStorage).delete(NEW_URL);
	}
}
