package com.raisetimeline.auth.service;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.raisetimeline.auth.dto.AuthResponse;
import com.raisetimeline.auth.dto.LoginRequest;
import com.raisetimeline.auth.dto.RegisterRequest;
import com.raisetimeline.auth.dto.UserResponse;
import com.raisetimeline.auth.repository.UserMapper;
import com.raisetimeline.auth.security.JwtTokenProvider;
import com.raisetimeline.common.exception.DuplicateResourceException;
import com.raisetimeline.common.exception.UnauthorizedException;
import com.raisetimeline.entity.User;

/**
 * ユーザー登録・ログイン・ログイン中の自分の情報（docs/features/authentication.md）。
 */
@Service
public class AuthService {

	static final String EMAIL_TAKEN = "このメールアドレスは既に登録されています";
	static final String USERNAME_TAKEN = "このユーザー名は既に使用されています";
	static final String LOGIN_FAILED = "メールアドレスまたはパスワードが正しくありません";
	static final String LOGIN_REQUIRED = "ログインしてください";

	private final UserMapper userMapper;
	private final PasswordEncoder passwordEncoder;
	private final JwtTokenProvider jwtTokenProvider;

	/**
	 * 登録されていないメールアドレスでログインされたときに、照合に使うダミーのハッシュ。
	 * 照合をしないと、すぐに失敗が返るので、かかる時間の差で「そのメールアドレスが登録済みか」が分かってしまうため。
	 */
	private final String dummyPasswordHash;

	public AuthService(UserMapper userMapper, PasswordEncoder passwordEncoder, JwtTokenProvider jwtTokenProvider) {
		this.userMapper = userMapper;
		this.passwordEncoder = passwordEncoder;
		this.jwtTokenProvider = jwtTokenProvider;
		this.dummyPasswordHash = passwordEncoder.encode("dummy-password-for-timing-1");
	}

	/**
	 * ユーザーを登録する。
	 * パスワードは BCrypt でハッシュ化して保存し、表示名はユーザー名と同じにする（認証機能定義書 2.1）。
	 */
	@Transactional
	public UserResponse register(RegisterRequest request) {
		if (userMapper.existsByEmail(request.email())) {
			throw new DuplicateResourceException(EMAIL_TAKEN);
		}
		if (userMapper.existsByUsername(request.username())) {
			throw new DuplicateResourceException(USERNAME_TAKEN);
		}
		User user = new User();
		user.setEmail(request.email());
		user.setPasswordHash(passwordEncoder.encode(request.password()));
		user.setUsername(request.username());
		user.setDisplayName(request.username());
		try {
			userMapper.insert(user);
		} catch (DuplicateKeyException e) {
			// 上の確認のあと、同じ瞬間にほかの人が同じメールアドレスかユーザー名で登録したとき（DB の一意制約で止まる）
			String detail = String.valueOf(e.getMessage());
			throw new DuplicateResourceException(detail.contains("uq_users_email_lower") ? EMAIL_TAKEN : USERNAME_TAKEN);
		}
		return UserResponse.from(userMapper.findById(user.getId()));
	}

	/**
	 * ログインする。メールアドレスとパスワードが合えば、JWT を返す。
	 * メールアドレスが無いときも、パスワードが違うときも、同じ文言にする（どちらが違うかを教えない）。
	 */
	public AuthResponse login(LoginRequest request) {
		User user = userMapper.findByEmail(request.email());
		if (user == null) {
			passwordEncoder.matches(request.password(), dummyPasswordHash);
			throw new UnauthorizedException(LOGIN_FAILED);
		}
		if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
			throw new UnauthorizedException(LOGIN_FAILED);
		}
		String token = jwtTokenProvider.createToken(user);
		return new AuthResponse(token, user.getId(), user.getUsername(), user.getDisplayName());
	}

	/** ログイン中の自分の情報。JWT は正しいが、ユーザーがもういないときは 401 にする */
	public UserResponse me(Long userId) {
		User user = userMapper.findById(userId);
		if (user == null) {
			throw new UnauthorizedException(LOGIN_REQUIRED);
		}
		return UserResponse.from(user);
	}
}
