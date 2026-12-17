package com.raisetimeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * comments・comment_likes テーブルが、docs/database-design.md のとおりにできているかを確かめるテスト。
 */
@SpringBootTest
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
@Transactional
class CommentsTableTest {

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TestUsers testUsers;

	private Long taro;
	private Long hanako;
	private Long postId;

	@BeforeEach
	void setUp() {
		taro = testUsers.create("taro").getId();
		hanako = testUsers.create("hanako").getId();
		postId = jdbc.queryForObject("INSERT INTO posts (user_id, content) VALUES (?, 'こんにちは') RETURNING id",
				Long.class, taro);
	}

	@Test
	void 本文は280文字まで入る() {
		insertComment(hanako, null, "あ".repeat(280));

		assertThat(count("comments")).isEqualTo(1);
	}

	@Test
	void 本文が281文字だと追加できない() {
		assertThatThrownBy(() -> insertComment(hanako, null, "あ".repeat(281)))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void 本文が空だと追加できない() {
		assertThatThrownBy(() -> insertComment(hanako, null, "")).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void 無いコメントには返信できない() {
		assertThatThrownBy(() -> insertComment(hanako, -1L, "返信"))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void 投稿を削除するとコメントもいいねも消える() {
		insertLike(insertComment(hanako, null, "コメント"), taro);

		jdbc.update("DELETE FROM posts WHERE id = ?", postId);

		assertThat(count("comments")).isZero();
		assertThat(count("comment_likes")).isZero();
	}

	@Test
	void コメントした人を削除するとその人のコメントと返信といいねも消える() {
		Long comment = insertComment(hanako, null, "コメント");
		insertComment(taro, comment, "返信");
		insertLike(insertComment(taro, null, "残るコメント"), hanako);

		jdbc.update("DELETE FROM users WHERE id = ?", hanako);

		assertThat(jdbc.queryForList("SELECT content FROM comments", String.class)).containsExactly("残るコメント");
		assertThat(count("comment_likes")).isZero();
	}

	@Test
	void 同じ人は同じコメントに2回いいねできない() {
		Long comment = insertComment(hanako, null, "コメント");
		insertLike(comment, taro);

		assertThatThrownBy(() -> insertLike(comment, taro)).isInstanceOf(DuplicateKeyException.class);
	}

	@Test
	void 設計書どおりのインデックスがある() {
		assertThat(jdbc.queryForList(
				"SELECT indexname FROM pg_indexes WHERE tablename IN ('comments', 'comment_likes')", String.class))
				.contains("idx_comments_post_id", "idx_comments_parent_comment_id", "idx_comment_likes_comment_id",
						"idx_comment_likes_user_comment");
	}

	private Long insertComment(Long userId, Long parentId, String content) {
		return jdbc.queryForObject(
				"INSERT INTO comments (post_id, user_id, parent_comment_id, content) VALUES (?, ?, ?, ?) RETURNING id",
				Long.class, postId, userId, parentId, content);
	}

	private void insertLike(Long commentId, Long userId) {
		jdbc.update("INSERT INTO comment_likes (comment_id, user_id) VALUES (?, ?)", commentId, userId);
	}

	private int count(String table) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
	}
}
