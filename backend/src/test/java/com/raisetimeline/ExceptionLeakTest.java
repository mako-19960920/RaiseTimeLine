package com.raisetimeline;

import static com.raisetimeline.TestLogging.field;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.AdditionalAnswers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.raisetimeline.auth.dto.RegisterRequest;
import com.raisetimeline.auth.repository.UserMapper;
import com.raisetimeline.auth.security.JwtTokenProvider;
import com.raisetimeline.auth.service.AuthService;
import com.raisetimeline.auth.service.RefreshTokenService;
import com.raisetimeline.comment.dto.CommentRequest;
import com.raisetimeline.comment.repository.CommentMapper;
import com.raisetimeline.comment.service.CommentService;
import com.raisetimeline.common.exception.DuplicateResourceException;
import com.raisetimeline.common.exception.GlobalExceptionHandler;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.entity.User;
import com.raisetimeline.post.repository.PostMapper;

import tools.jackson.databind.JsonNode;

/**
 * 例外の文とスタックトレースから、機密情報がもれないことのテスト（ログ設計書 8.2）。
 * 本物の PostgreSQL で制約の違反を起こし、例外の文と、実際に出る ERROR のログ（文字と JSON）を調べる。
 *
 * あわせて、application.yml の logServerErrorDetail=false を入れても、制約の名前で見分けている処理
 * （AuthService の重複、CommentService の消えた投稿・返信先）が今までどおり動くことを、本物の DB の例外で確かめる。
 * 今ある AuthServiceTest・CommentServiceTest は、例外の文をテストの中で作っているので、この設定の影響に気づけないため。
 */
@SpringBootTest
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
@Transactional
@ExtendWith(OutputCaptureExtension.class)
class ExceptionLeakTest {

	/** もれてはいけない値。テストのための仮の値で、本物のメールアドレスやハッシュではない */
	private static final String EMAIL = "leak-check-taro@example.com";
	private static final String PASSWORD_HASH = "leak-check-password-hash-0123456789";

	@Autowired
	private UserMapper userMapper;

	@Autowired
	private CommentMapper commentMapper;

	@Autowired
	private PostMapper postMapper;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	@Autowired
	private RefreshTokenService refreshTokenService;

	@Autowired
	private GlobalExceptionHandler globalExceptionHandler;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TestUsers testUsers;

	@AfterEach
	void tearDown() {
		TestLogging.reset();
	}

	private static User user(String email, String username) {
		User user = new User();
		user.setEmail(email);
		user.setPasswordHash(PASSWORD_HASH);
		user.setUsername(username);
		user.setDisplayName(username);
		return user;
	}

	/** 例外と、その原因（Caused by）すべての「クラス名: 文」をつなげたもの。スタックトレースに出る文と同じ */
	private static String allMessages(Throwable e) {
		List<String> messages = new ArrayList<>();
		for (Throwable t = e; t != null; t = t.getCause()) {
			messages.add(t.toString());
		}
		return String.join("\n", messages);
	}

	// --- 例外の文に、値が入らない ---

	@Test
	void メールアドレスの重複では制約の名前は残りメールアドレスは文に入らない() {
		userMapper.insert(user(EMAIL, "leak_taro"));

		Throwable e = catchThrowable(() -> userMapper.insert(user(EMAIL, "leak_jiro")));

		assertThat(e).isInstanceOf(DuplicateKeyException.class);
		assertThat(e.getMessage()).contains("uq_users_email_lower");
		assertThat(allMessages(e)).doesNotContainIgnoringCase(EMAIL).doesNotContain("Detail");
	}

	@Test
	void ユーザー名の重複では制約の名前は残り値は文に入らない() {
		userMapper.insert(user(EMAIL, "leak_taro"));

		Throwable e = catchThrowable(() -> userMapper.insert(user("leak-check-jiro@example.com", "LEAK_TARO")));

		assertThat(e).isInstanceOf(DuplicateKeyException.class);
		assertThat(e.getMessage()).contains("uq_users_username_lower");
		assertThat(allMessages(e)).doesNotContainIgnoringCase("leak_taro")
				.doesNotContain("leak-check-jiro@example.com");
	}

	@Test
	void CHECKの違反でも行の中身のメールアドレスとハッシュは文に入らない() {
		// ユーザー名の形が違う（1文字）。Detail には、行の中身（Failing row contains (...)）が入るはずのもの
		Throwable e = catchThrowable(() -> userMapper.insert(user(EMAIL, "x")));

		assertThat(e).isInstanceOf(DataIntegrityViolationException.class);
		assertThat(e.getMessage()).contains("chk_users_username_format");
		assertThat(allMessages(e)).doesNotContain(EMAIL).doesNotContain(PASSWORD_HASH).doesNotContain("Failing row");
	}

	// --- 実際に出る ERROR のログに、値が入らない ---

	@Test
	void 思いがけないエラーのログでは文字でもJSONでもスタックトレースにメールアドレスとハッシュが出ない(CapturedOutput output) {
		Throwable e = catchThrowable(() -> userMapper.insert(user(EMAIL, "x")));

		// 文字のログ（開発）
		globalExceptionHandler.unexpected((Exception) e);
		String text = output.getOut();
		assertThat(text).contains("思いがけないエラーが起きました")
				.contains("chk_users_username_format")
				.contains("at com.raisetimeline");

		// JSON のログ（本番）
		TestLogging.configure("LOG_FORMAT=ecs", "APP_ENV=production");
		globalExceptionHandler.unexpected((Exception) e);
		JsonNode json = TestLogging.json(output, "思いがけないエラーが起きました");
		assertThat(field(json, "log.level")).isEqualTo("ERROR");
		assertThat(field(json, "error.type")).isEqualTo(DataIntegrityViolationException.class.getName());
		assertThat(field(json, "error.stack_trace")).contains("chk_users_username_format").contains("Caused by");

		// 文字・JSON のどちらにも、メールアドレスとハッシュが無い
		assertThat(output.getOut()).doesNotContain(EMAIL).doesNotContain(PASSWORD_HASH);
	}

	@Test
	void DEBUGでもMapperのSQLと値はログに出ない(CapturedOutput output) {
		userMapper.insert(user(EMAIL, "leak_taro"));
		userMapper.findByEmail(EMAIL);

		assertThat(output.getOut()).doesNotContain(EMAIL).doesNotContain("Preparing:").doesNotContain("Parameters:");
	}

	// --- logServerErrorDetail=false でも、制約の名前で見分ける処理が今までどおり動く ---
	// 本物のサービスと本物の DB を使い、事前の確認だけを「問題なし」にすり替えて、
	// 「確かめたあと、同じ瞬間にほかの人が…」の場合（DB の制約で止まる）を起こす

	/** 本物の UserMapper に処理を渡すが、重複の確認だけは「重複なし」と答える */
	private AuthService authServiceSkippingDuplicateCheck() {
		UserMapper mapper = mock(UserMapper.class, AdditionalAnswers.delegatesTo(userMapper));
		doReturn(false).when(mapper).existsByEmail(anyString());
		doReturn(false).when(mapper).existsByUsername(anyString());
		return new AuthService(mapper, passwordEncoder, jwtTokenProvider, refreshTokenService);
	}

	@Test
	void 登録する瞬間にメールアドレスが重複したら本物のDBでもメールアドレスの重複と見分ける() {
		userMapper.insert(user(EMAIL, "leak_taro"));
		AuthService authService = authServiceSkippingDuplicateCheck();

		assertThatThrownBy(() -> authService.register(new RegisterRequest(EMAIL, "password123", "password123", "leak_jiro")))
				.isInstanceOf(DuplicateResourceException.class)
				.hasMessage("このメールアドレスは既に登録されています");
	}

	@Test
	void 登録する瞬間にユーザー名が重複したら本物のDBでもユーザー名の重複と見分ける() {
		userMapper.insert(user(EMAIL, "leak_taro"));
		AuthService authService = authServiceSkippingDuplicateCheck();

		assertThatThrownBy(() -> authService
				.register(new RegisterRequest("leak-check-jiro@example.com", "password123", "password123", "leak_taro")))
				.isInstanceOf(DuplicateResourceException.class)
				.hasMessage("このユーザー名は既に使用されています");
	}

	@Test
	void コメントする瞬間に投稿が消えていたら本物のDBでも投稿が見つからないと見分ける() {
		Long userId = testUsers.create("leak_taro").getId();
		PostMapper posts = mock(PostMapper.class, AdditionalAnswers.delegatesTo(postMapper));
		doReturn(true).when(posts).existsById(any());
		CommentService commentService = new CommentService(commentMapper, posts);

		assertThatThrownBy(() -> commentService.create(userId, -1L, new CommentRequest("こんにちは", null)))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("投稿が見つかりません");
	}

	@Test
	void 返信する瞬間に返信先が消えていたら本物のDBでも返信先が見つからないと見分ける() {
		Long userId = testUsers.create("leak_taro").getId();
		Long postId = jdbc.queryForObject("INSERT INTO posts (user_id, content) VALUES (?, 'こんにちは') RETURNING id",
				Long.class, userId);
		CommentMapper comments = mock(CommentMapper.class, AdditionalAnswers.delegatesTo(commentMapper));
		doReturn(true).when(comments).existsInPost(anyLong(), anyLong());
		CommentService commentService = new CommentService(comments, postMapper);

		assertThatThrownBy(() -> commentService.create(userId, postId, new CommentRequest("こんにちは", -1L)))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("返信先のコメントが見つかりません");
	}
}
