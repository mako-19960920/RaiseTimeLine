package com.raisetimeline;

import static com.raisetimeline.LogCapture.value;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.AdditionalAnswers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.raisetimeline.auth.controller.AuthController;
import com.raisetimeline.auth.dto.RegisterRequest;
import com.raisetimeline.comment.controller.CommentController;
import com.raisetimeline.comment.dto.CommentRequest;
import com.raisetimeline.comment.repository.CommentMapper;
import com.raisetimeline.comment.service.CommentService;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.post.controller.PostController;
import com.raisetimeline.post.repository.PostMapper;

/**
 * 成功のログは、DB の変更が確定（コミット）したあとに出ることのテスト（ログ設計書「9. 成功のログとロールバック」）。
 * ログが出た瞬間に、別の DB の接続から読む。確定していない変更は、別の接続からは見えないので、
 * 見えれば「ログを出す前に確定していた」と言える。
 * そのため、このテストはテスト全体を1つのトランザクションにしない（すると、別の接続からは何も見えない）。作ったデータは自分で消す。
 * コントローラーは、HTTP を通さずに、直接呼ぶ（ログを出すのはコントローラーなので、HTTP は要らない）。
 */
@SpringBootTest
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
class SuccessLogCommitTest {

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TestUsers testUsers;

	@Autowired
	private CommentController commentController;

	@Autowired
	private PostController postController;

	@Autowired
	private AuthController authController;

	@Autowired
	private CommentMapper commentMapper;

	@Autowired
	private PostMapper postMapper;

	private LogCapture logs;

	/** ログが出た瞬間に、別の接続から読んだ件数（ログの文 → 件数） */
	private final Map<String, Integer> seenAtLog = new ConcurrentHashMap<>();

	private Long userId;
	private Long postId;

	@BeforeEach
	void setUp() {
		userId = testUsers.create("commit_check").getId();
		postId = jdbc.queryForObject("INSERT INTO posts (user_id, content) VALUES (?, 'こんにちは') RETURNING id",
				Long.class, userId);
		logs = LogCapture.app();
	}

	@AfterEach
	void tearDown() {
		logs.close();
		// 作ったユーザーを消す（投稿・コメントも一緒に消える）
		jdbc.update("DELETE FROM users WHERE username IN ('commit_check', 'commit_check_new')");
	}

	/** message のログが出た瞬間に、別の接続で sql を実行して、件数を記録する */
	private void countAtLog(String message, String sql, Object... args) {
		logs.onAppend(event -> {
			if (message.equals(event.getFormattedMessage())) {
				// テストにもサービスにもトランザクションが無いので、JdbcTemplate はプールから別の接続を使う
				seenAtLog.put(message, jdbc.queryForObject(sql, Integer.class, args));
			}
		});
	}

	@Test
	void コメントの成功のログを出す時点でコメントはもう確定している() {
		countAtLog("コメントしました", "SELECT COUNT(*) FROM comments WHERE post_id = ?", postId);

		Long commentId = commentController.create(userId, postId, new CommentRequest("確定の確認", null)).id();

		assertThat(value(logs.event("コメントしました"), "comment.id")).isEqualTo(commentId);
		assertThat(seenAtLog).containsEntry("コメントしました", 1);
	}

	@Test
	void 投稿の削除の成功のログを出す時点で投稿はもうDBから消えている() {
		countAtLog("投稿を削除しました", "SELECT COUNT(*) FROM posts WHERE id = ?", postId);

		postController.delete(userId, postId);

		assertThat(seenAtLog).containsEntry("投稿を削除しました", 0);
	}

	@Test
	void トランザクションのある登録でも成功のログを出す時点でユーザーはもう確定している() {
		// AuthService.register は @Transactional。コミットはサービスから戻るときなので、コントローラーのログより先
		countAtLog("ユーザーを登録しました", "SELECT COUNT(*) FROM users WHERE username = 'commit_check_new'");

		authController.register(new RegisterRequest("commit-check-new@example.com", "password123", "password123",
				"commit_check_new"));

		assertThat(seenAtLog).containsEntry("ユーザーを登録しました", 1);
	}

	@Test
	void DBが拒んだときは成功のログを出さずデータも残らない() {
		// 返信先の確認だけを「ある」にすり替え、本物の DB に外部キーの制約で拒ませる（返信先が同じ瞬間に消えた場合）
		CommentMapper comments = mock(CommentMapper.class, AdditionalAnswers.delegatesTo(commentMapper));
		doReturn(true).when(comments).existsInPost(anyLong(), anyLong());
		CommentController controller = new CommentController(new CommentService(comments, postMapper));

		assertThatThrownBy(() -> controller.create(userId, postId, new CommentRequest("拒まれるコメント", -1L)))
				.isInstanceOf(ResourceNotFoundException.class);

		assertThat(logs.messages()).doesNotContain("コメントしました");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM comments WHERE post_id = ?", Integer.class, postId))
				.isZero();
	}
}
