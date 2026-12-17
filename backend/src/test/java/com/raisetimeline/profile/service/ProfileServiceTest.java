package com.raisetimeline.profile.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.mock.web.MockMultipartFile;

import com.raisetimeline.auth.repository.UserMapper;
import com.raisetimeline.common.exception.DuplicateResourceException;
import com.raisetimeline.common.storage.ImageStorage;
import com.raisetimeline.entity.User;
import com.raisetimeline.profile.dto.ProfileRequest;
import com.raisetimeline.profile.repository.ProfileMapper;

/**
 * 保存に失敗したときに、アイコン画像のファイルが正しく片付くかのテスト。DB と画像の置き場所を偽物（モック）に取り替えて確かめる。
 */
class ProfileServiceTest {

	private static final byte[] JPG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3, 4, 5 };
	private static final String NEW_URL = "/images/icons/new.jpg";
	private static final String OLD_URL = "/images/icons/old.jpg";

	private final ProfileMapper profileMapper = mock(ProfileMapper.class);
	private final UserMapper userMapper = mock(UserMapper.class);
	private final ImageStorage imageStorage = mock(ImageStorage.class);
	private final ProfileService profileService = new ProfileService(profileMapper, userMapper, imageStorage);

	private final ProfileRequest request = new ProfileRequest("太郎", "taro2", null,
			new MockMultipartFile("icon", "a.jpg", null, JPG));

	@BeforeEach
	void setUp() {
		User user = new User();
		user.setId(1L);
		user.setUsername("taro");
		user.setIconImageUrl(OLD_URL);
		given(userMapper.findById(1L)).willReturn(user);
		given(imageStorage.save(any(), any(), any())).willReturn(NEW_URL);
	}

	@Test
	void DBに書けなければ新しい画像だけを消し古い画像は残す() {
		given(profileMapper.update(any())).willThrow(new DataAccessResourceFailureException("DB が止まった"));

		assertThatThrownBy(() -> profileService.update(1L, request))
				.isInstanceOf(DataAccessResourceFailureException.class);
		verify(imageStorage).delete(NEW_URL);
		verify(imageStorage, never()).delete(OLD_URL);
	}

	@Test
	void 書く瞬間にほかの人が同じユーザー名を使ったら重複のエラーにする() {
		given(profileMapper.update(any())).willThrow(new DuplicateKeyException("uq_users_username_lower"));

		assertThatThrownBy(() -> profileService.update(1L, request))
				.isInstanceOf(DuplicateResourceException.class)
				.hasMessage("このユーザー名は既に使用されています");
		verify(imageStorage).delete(NEW_URL);
		verify(imageStorage, never()).delete(OLD_URL);
	}
}
