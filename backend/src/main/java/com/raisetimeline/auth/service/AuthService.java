package com.raisetimeline.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
 * ユーザー登録・ログイン・トークンの更新・ログアウト・ログイン中の自分の情報（docs/features/authentication.md）。
 */
@Service
public class AuthService {

	static final String EMAIL_TAKEN = "このメールアドレスは既に登録されています";
	static final String USERNAME_TAKEN = "このユーザー名は既に使用されています";
	static final String LOGIN_FAILED = "メールアドレスまたはパスワードが正しくありません";
	static final String LOGIN_REQUIRED = "ログインしてください";

	private static final Logger log = LoggerFactory.getLogger(AuthService.class);

	private final UserMapper userMapper;
	private final PasswordEncoder passwordEncoder;
	private final JwtTokenProvider jwtTokenProvider;
	private final RefreshTokenService refreshTokenService;

	/**
	 * 登録されていないメールアドレスでログインされたときに、照合に使うダミーのハッシュ。
	 * 照合をしないと、すぐに失敗が返るので、かかる時間の差で「そのメールアドレスが登録済みか」が分かってしまうため。
	 */
	private final String dummyPasswordHash;

	public AuthService(UserMapper userMapper, PasswordEncoder passwordEncoder, JwtTokenProvider jwtTokenProvider,
			RefreshTokenService refreshTokenService) {
		this.userMapper = userMapper;
		this.passwordEncoder = passwordEncoder;
		this.jwtTokenProvider = jwtTokenProvider;
		this.refreshTokenService = refreshTokenService;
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
	 * ログインする。メールアドレスとパスワードが合えば、アクセストークン（JWT）とリフレッシュトークンを返す。
	 * メールアドレスが無いときも、パスワードが違うときも、同じ文言にする（どちらが違うかを教えない）。
	 */
	@Transactional
	public LoginResult login(LoginRequest request) {
		User user = userMapper.findByEmail(request.email());
		if (user == null) {
			passwordEncoder.matches(request.password(), dummyPasswordHash);
			throw loginFailed();
		}
		if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
			throw loginFailed();
		}
		return issueTokens(user);
	}

	/**
	 * ログインの失敗を WARN で残し、401 の例外を返す。くり返されると、パスワードを当てようとする攻撃のおそれがあるため。
	 * メールアドレスは個人情報なので出さない。どちらが違ったか（登録されていない・パスワード違い）も出さない
	 */
	private UnauthorizedException loginFailed() {
		log.atWarn().addKeyValue("event.action", "user-login-failed").log("ログインに失敗しました");
		return new UnauthorizedException(LOGIN_FAILED);
	}

	/**
	 * トークンを更新する。リフレッシュトークンは使い捨てなので、両方とも新しいものを返す。
	 * 無い・使用済み・期限切れのときは 401 にする（画面はログイン画面へ移る）。
	 */
	@Transactional
	public LoginResult refresh(String refreshToken) {
		return refreshTokenService.consume(refreshToken)
				.map(userMapper::findById)
				.map(this::issueTokens)
				.orElseThrow(() -> {
					// 期限切れ・使用済みのトークン。くり返されると、盗まれたトークンを使われたおそれがあるので WARN にする。
					// トークンは出さない。ログアウトは、もう使えないトークンでもエラーにしない決まりなので、ここでだけ出す
					log.atWarn().addKeyValue("event.action", "token-refresh-failed").log("リフレッシュトークンが使えませんでした");
					return new UnauthorizedException(LOGIN_REQUIRED);
				});
	}

	/**
	 * ログアウトする。リフレッシュトークンを使えなくする（もう使えないトークンでも、エラーにはしない）。
	 * アクセストークンはサーバーに保存していないので取り消せないが、15分で切れる。
	 */
	public void logout(String refreshToken) {
		refreshTokenService.consume(refreshToken);
	}

	/** ログイン中の自分の情報。JWT は正しいが、ユーザーがもういないときは 401 にする */
	public UserResponse me(Long userId) {
		User user = userMapper.findById(userId);
		if (user == null) {
			throw new UnauthorizedException(LOGIN_REQUIRED);
		}
		return UserResponse.from(user);
	}

	private LoginResult issueTokens(User user) {
		AuthResponse response = new AuthResponse(jwtTokenProvider.createToken(user), user.getId(), user.getUsername(),
				user.getDisplayName());
		return new LoginResult(response, refreshTokenService.issue(user.getId()));
	}
}
