package com.raisetimeline.profile.service;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import com.raisetimeline.auth.repository.UserMapper;
import com.raisetimeline.common.exception.DuplicateResourceException;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.common.exception.UnauthorizedException;
import com.raisetimeline.common.storage.ImageStorage;
import com.raisetimeline.common.storage.ImageType;
import com.raisetimeline.entity.User;
import com.raisetimeline.profile.dto.ProfileRequest;
import com.raisetimeline.profile.dto.ProfileResponse;
import com.raisetimeline.profile.repository.ProfileMapper;
import com.raisetimeline.profile.repository.ProfileRow;

/**
 * プロフィールの表示と編集（docs/features/profile.md の 2.1・2.2）。
 * アイコン画像のファイルと DB を変える順番の決まりは、PostService と同じ。
 */
@Service
public class ProfileService {

	static final String NOT_FOUND = "ユーザーが見つかりません";
	static final String USERNAME_TAKEN = "このユーザー名は既に使用されています";
	static final String LOGIN_REQUIRED = "ログインしてください";

	/** アイコン画像を分けて置くフォルダの名前 */
	private static final String IMAGE_FOLDER = "icons";

	private final ProfileMapper profileMapper;
	private final UserMapper userMapper;
	private final ImageStorage imageStorage;

	public ProfileService(ProfileMapper profileMapper, UserMapper userMapper, ImageStorage imageStorage) {
		this.profileMapper = profileMapper;
		this.userMapper = userMapper;
		this.imageStorage = imageStorage;
	}

	/** プロフィールを返す。userId は見ている人（フォロー中かを調べるのに使う） */
	public ProfileResponse get(Long userId, String username) {
		ProfileRow row = profileMapper.findByUsername(username, userId);
		if (row == null) {
			throw new ResourceNotFoundException(NOT_FOUND);
		}
		return ProfileResponse.from(row);
	}

	/** 自分のプロフィールを編集する。アイコン画像は、新しい画像があるときだけ差し替える */
	public ProfileResponse update(Long userId, ProfileRequest request) {
		User user = userMapper.findById(userId);
		if (user == null) {
			throw new UnauthorizedException(LOGIN_REQUIRED);
		}
		// 大文字と小文字だけを変えるときは、自分の今のユーザー名なので、重複とはみなさない
		if (!user.getUsername().equalsIgnoreCase(request.username())
				&& userMapper.existsByUsername(request.username())) {
			throw new DuplicateResourceException(USERNAME_TAKEN);
		}

		String oldIconUrl = user.getIconImageUrl();
		String newIconUrl = saveIcon(request);
		user.setDisplayName(request.displayName());
		user.setUsername(request.username());
		user.setBio(request.bio());
		if (newIconUrl != null) {
			user.setIconImageUrl(newIconUrl);
		}
		try {
			profileMapper.update(user);
		} catch (DuplicateKeyException e) {
			// 上の確認のあと、同じ瞬間にほかの人が同じユーザー名を使ったとき（DB の一意制約で止まる）
			imageStorage.delete(newIconUrl);
			throw new DuplicateResourceException(USERNAME_TAKEN);
		} catch (RuntimeException e) {
			imageStorage.delete(newIconUrl);
			throw e;
		}
		if (newIconUrl != null) {
			imageStorage.delete(oldIconUrl);
		}
		return get(userId, user.getUsername());
	}

	/** アイコン画像が送られてきていれば保存し、その URL を返す。無ければ null */
	private String saveIcon(ProfileRequest request) {
		if (!ImageType.isSent(request.icon())) {
			return null;
		}
		return imageStorage.save(request.icon(), ImageType.detect(request.icon()), IMAGE_FOLDER);
	}
}
