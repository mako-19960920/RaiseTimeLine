package com.raisetimeline.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.raisetimeline.auth.dto.LoginRequest;
import com.raisetimeline.auth.dto.RegisterRequest;
import com.raisetimeline.auth.dto.UserResponse;
import com.raisetimeline.auth.repository.UserMapper;
import com.raisetimeline.auth.security.JwtTokenProvider;
import com.raisetimeline.common.exception.DuplicateResourceException;
import com.raisetimeline.common.exception.UnauthorizedException;
import com.raisetimeline.entity.User;

/**
 * 登録・ログイン・トークンの更新・ログアウトの処理のテスト（docs/features/authentication.md）。
 * DB・ハッシュ化・トークンの部品を偽物（モック）に取り替え、AuthService の処理だけを確かめる。
 */
class AuthServiceTest {

	private static final String EMAIL = "taro@example.com";
	private static final String PASSWORD = "password1";
	private static final String HASH = "hashed-password";
	private static final String DUMMY_HASH = "dummy-hash";

	private final UserMapper userMapper = mock(UserMapper.class);
	private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
	private final JwtTokenProvider jwtTokenProvider = mock(JwtTokenProvider.class);
	private final RefreshTokenService refreshTokenService = mock(RefreshTokenService.class);

	private final RegisterRequest registerRequest = new RegisterRequest(EMAIL, PASSWORD, PASSWORD, "taro");
	private final LoginRequest loginRequest = new LoginRequest(EMAIL, PASSWORD);

	private User taro;
	private AuthService authService;

	@BeforeEach
	void setUp() {
		taro = new User();
		taro.setId(1L);
		taro.setEmail(EMAIL);
		taro.setPasswordHash(HASH);
		taro.setUsername("taro");
		taro.setDisplayName("太郎");

		// AuthService は、作られるときにダミーのハッシュを1つ作るので、先に決めておく
		given(passwordEncoder.encode(anyString())).willReturn(DUMMY_HASH);
		authService = new AuthService(userMapper, passwordEncoder, jwtTokenProvider, refreshTokenService);
	}

	// ---------- 登録 ----------

	@Test
	void 登録するとパスワードはハッシュで表示名はユーザー名と同じで保存する() {
		given(passwordEncoder.encode(PASSWORD)).willReturn(HASH);
		// 本物の DB と同じように、追加したときに番号を付ける
		willAnswer(invocation -> {
			invocation.<User>getArgument(0).setId(1L);
			return null;
		}).given(userMapper).insert(any());
		given(userMapper.findById(1L)).willReturn(taro);

		UserResponse response = authService.register(registerRequest);

		ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
		verify(userMapper).insert(saved.capture());
		assertThat(saved.getValue().getEmail()).isEqualTo(EMAIL);
		assertThat(saved.getValue().getPasswordHash()).isEqualTo(HASH);
		assertThat(saved.getValue().getUsername()).isEqualTo("taro");
		assertThat(saved.getValue().getDisplayName()).isEqualTo("taro");
		assertThat(response).isEqualTo(UserResponse.from(taro));
	}

	@Test
	void メールアドレスが登録済みなら保存しない() {
		given(userMapper.existsByEmail(EMAIL)).willReturn(true);

		assertThatThrownBy(() -> authService.register(registerRequest))
				.isInstanceOf(DuplicateResourceException.class)
				.hasMessage("このメールアドレスは既に登録されています");
		verify(userMapper, never()).insert(any());
	}

	@Test
	void ユーザー名が使用済みなら保存しない() {
		given(userMapper.existsByUsername("taro")).willReturn(true);

		assertThatThrownBy(() -> authService.register(registerRequest))
				.isInstanceOf(DuplicateResourceException.class)
				.hasMessage("このユーザー名は既に使用されています");
		verify(userMapper, never()).insert(any());
	}

	/** 重複していないことを確かめたあと、保存するまでの間に、ほかの人が同じ値で登録したとき。DB の一意制約の名前で見分ける */
	@ParameterizedTest
	@CsvSource({
			"uq_users_email_lower, このメールアドレスは既に登録されています",
			"uq_users_username_lower, このユーザー名は既に使用されています" })
	void 登録する瞬間にほかの人が同じ値を使ったら重複のエラーにする(String constraint, String message) {
		willThrow(new DuplicateKeyException("duplicate key value violates unique constraint \"" + constraint + "\""))
				.given(userMapper).insert(any());

		assertThatThrownBy(() -> authService.register(registerRequest))
				.isInstanceOf(DuplicateResourceException.class)
				.hasMessage(message);
	}

	// ---------- ログイン ----------

	@Test
	void ログインできると両方のトークンとユーザーの情報を返す() {
		given(userMapper.findByEmail(EMAIL)).willReturn(taro);
		given(passwordEncoder.matches(PASSWORD, HASH)).willReturn(true);
		given(jwtTokenProvider.createToken(taro)).willReturn("access");
		given(refreshTokenService.issue(1L)).willReturn("refresh");

		LoginResult result = authService.login(loginRequest);

		assertThat(result.response().accessToken()).isEqualTo("access");
		assertThat(result.response().userId()).isEqualTo(1L);
		assertThat(result.response().username()).isEqualTo("taro");
		assertThat(result.response().displayName()).isEqualTo("太郎");
		assertThat(result.refreshToken()).isEqualTo("refresh");
	}

	@Test
	void パスワードが違うとエラーになりトークンを作らない() {
		given(userMapper.findByEmail(EMAIL)).willReturn(taro);
		given(passwordEncoder.matches(PASSWORD, HASH)).willReturn(false);

		assertThatThrownBy(() -> authService.login(loginRequest))
				.isInstanceOf(UnauthorizedException.class)
				.hasMessage("メールアドレスまたはパスワードが正しくありません");
		verifyNoInteractions(jwtTokenProvider, refreshTokenService);
	}

	@Test
	void 登録されていないメールアドレスでもパスワード違いと同じエラーで照合も行う() {
		assertThatThrownBy(() -> authService.login(loginRequest))
				.isInstanceOf(UnauthorizedException.class)
				.hasMessage("メールアドレスまたはパスワードが正しくありません");
		// かかる時間の差で「登録済みか」が分からないように、ダミーのハッシュと照合する
		verify(passwordEncoder).matches(PASSWORD, DUMMY_HASH);
		verifyNoInteractions(jwtTokenProvider, refreshTokenService);
	}

	// ---------- トークンの更新・ログアウト ----------

	@Test
	void 使えるリフレッシュトークンなら両方のトークンを新しくする() {
		given(refreshTokenService.consume("old")).willReturn(Optional.of(1L));
		given(userMapper.findById(1L)).willReturn(taro);
		given(jwtTokenProvider.createToken(taro)).willReturn("new-access");
		given(refreshTokenService.issue(1L)).willReturn("new-refresh");

		LoginResult result = authService.refresh("old");

		assertThat(result.response().accessToken()).isEqualTo("new-access");
		assertThat(result.refreshToken()).isEqualTo("new-refresh");
	}

	@Test
	void 使えないリフレッシュトークンならエラーになり新しいトークンを作らない() {
		given(refreshTokenService.consume("used")).willReturn(Optional.empty());

		assertThatThrownBy(() -> authService.refresh("used"))
				.isInstanceOf(UnauthorizedException.class)
				.hasMessage("ログインしてください");
		verifyNoInteractions(jwtTokenProvider);
		verify(refreshTokenService, never()).issue(any());
	}

	@Test
	void トークンは使えてもユーザーがもういないとエラーになる() {
		given(refreshTokenService.consume("old")).willReturn(Optional.of(1L));
		given(userMapper.findById(1L)).willReturn(null);

		assertThatThrownBy(() -> authService.refresh("old"))
				.isInstanceOf(UnauthorizedException.class)
				.hasMessage("ログインしてください");
		verify(refreshTokenService, never()).issue(any());
	}

	@Test
	void ログアウトするとリフレッシュトークンを使えなくする() {
		authService.logout("token");

		verify(refreshTokenService).consume("token");
	}

	@Test
	void もう使えないトークンでログアウトしてもエラーにならない() {
		given(refreshTokenService.consume("used")).willReturn(Optional.empty());

		assertThatCode(() -> authService.logout("used")).doesNotThrowAnyException();
	}

	// ---------- 自分の情報 ----------

	@Test
	void ログイン中の自分の情報を返す() {
		given(userMapper.findById(1L)).willReturn(taro);

		assertThat(authService.me(1L)).isEqualTo(UserResponse.from(taro));
	}

	@Test
	void ログイン中のユーザーがもういないとエラーになる() {
		assertThatThrownBy(() -> authService.me(1L))
				.isInstanceOf(UnauthorizedException.class)
				.hasMessage("ログインしてください");
	}
}
