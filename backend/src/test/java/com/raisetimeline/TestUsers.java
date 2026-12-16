package com.raisetimeline;

import org.springframework.boot.test.context.TestComponent;

import com.raisetimeline.auth.repository.UserMapper;
import com.raisetimeline.auth.security.JwtTokenProvider;
import com.raisetimeline.entity.User;

/**
 * テスト用のユーザーを作る手伝い。登録・ログインの API は AuthApiTest で確かめているので、ここでは直接 DB に入れる。
 */
@TestComponent
public class TestUsers {

	private final UserMapper userMapper;
	private final JwtTokenProvider jwtTokenProvider;

	public TestUsers(UserMapper userMapper, JwtTokenProvider jwtTokenProvider) {
		this.userMapper = userMapper;
		this.jwtTokenProvider = jwtTokenProvider;
	}

	/** ユーザーを作る（表示名は「ユーザー名さん」） */
	public User create(String username) {
		User user = new User();
		user.setEmail(username + "@example.com");
		user.setPasswordHash("dummy-hash");
		user.setUsername(username);
		user.setDisplayName(username + "さん");
		userMapper.insert(user);
		return user;
	}

	/** Authorization ヘッダーの値 */
	public String bearer(User user) {
		return "Bearer " + jwtTokenProvider.createToken(user);
	}
}
