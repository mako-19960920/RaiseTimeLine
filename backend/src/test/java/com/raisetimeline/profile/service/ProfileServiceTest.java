package com.raisetimeline.profile.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.mock.web.MockMultipartFile;

import com.raisetimeline.auth.repository.UserMapper;
import com.raisetimeline.common.exception.DuplicateResourceException;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.common.exception.UnauthorizedException;
import com.raisetimeline.common.storage.ImageStorage;
import com.raisetimeline.entity.User;
import com.raisetimeline.profile.dto.ProfileRequest;
import com.raisetimeline.profile.repository.ProfileMapper;
import com.raisetimeline.profile.repository.ProfileRow;

/**
 * プロフィールの表示と編集の処理のテスト（docs/features/profile.md の 2.1・2.2）。DB と画像の置き場所を偽物（モック）に取り替えて確かめる。
 * 編集する人（ID 1）の今のユーザー名は taro で、アイコン画像がある。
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

	// ---------- 表示 ----------

	@Test
	void プロフィールを返す() {
		given(profileMapper.findByUsername("hanako", 1L)).willReturn(row("hanako"));

		assertThat(profileService.get(1L, "hanako").username()).isEqualTo("hanako");
	}

	@Test
	void いないユーザーは404() {
		assertThatThrownBy(() -> profileService.get(1L, "nobody"))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("ユーザーが見つかりません");
	}

	// ---------- 編集 ----------

	@Test
	void 新しいアイコンで編集すると差し替えて古い画像を消す() {
		given(profileMapper.findByUsername("taro2", 1L)).willReturn(row("taro2"));

		assertThat(profileService.update(1L, request).username()).isEqualTo("taro2");

		User saved = savedUser();
		assertThat(saved.getDisplayName()).isEqualTo("太郎");
		assertThat(saved.getUsername()).isEqualTo("taro2");
		assertThat(saved.getIconImageUrl()).isEqualTo(NEW_URL);
		verify(imageStorage).delete(OLD_URL);
	}

	@Test
	void アイコンを選ばずに編集すると今の画像を残す() {
		given(profileMapper.findByUsername("taro2", 1L)).willReturn(row("taro2"));

		profileService.update(1L, new ProfileRequest("太郎", "taro2", "よろしく", null));

		User saved = savedUser();
		assertThat(saved.getBio()).isEqualTo("よろしく");
		assertThat(saved.getIconImageUrl()).isEqualTo(OLD_URL);
		verifyNoInteractions(imageStorage);
	}

	@Test
	void ほかの人が使っているユーザー名ならエラーになり何も保存しない() {
		given(userMapper.existsByUsername("taro2")).willReturn(true);

		assertThatThrownBy(() -> profileService.update(1L, request))
				.isInstanceOf(DuplicateResourceException.class)
				.hasMessage("このユーザー名は既に使用されています");
		verify(profileMapper, never()).update(any());
		verifyNoInteractions(imageStorage);
	}

	@Test
	void 自分のユーザー名の大文字と小文字だけを変えるときは重複とみなさない() {
		// DB は大文字と小文字を区別しないので、自分の今のユーザー名が「使われている」と返る
		given(userMapper.existsByUsername("TARO")).willReturn(true);
		given(profileMapper.findByUsername("TARO", 1L)).willReturn(row("TARO"));

		profileService.update(1L, new ProfileRequest("太郎", "TARO", null, null));

		assertThat(savedUser().getUsername()).isEqualTo("TARO");
	}

	@Test
	void 編集する人がもういないとエラーになり何も保存しない() {
		given(userMapper.findById(1L)).willReturn(null);

		assertThatThrownBy(() -> profileService.update(1L, request))
				.isInstanceOf(UnauthorizedException.class)
				.hasMessage("ログインしてください");
		verifyNoInteractions(profileMapper, imageStorage);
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

	// ---------- 手伝い ----------

	/** DB に書こうとしたユーザー */
	private User savedUser() {
		ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
		verify(profileMapper).update(saved.capture());
		return saved.getValue();
	}

	private static ProfileRow row(String username) {
		ProfileRow row = new ProfileRow();
		row.setUsername(username);
		return row;
	}
}
