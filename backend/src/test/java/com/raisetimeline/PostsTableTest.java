package com.raisetimeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * posts テーブルが、docs/database-design.md のとおりにできているかを確かめるテスト。
 */
@SpringBootTest
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
@Transactional
class PostsTableTest {

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TestUsers testUsers;

	private Long userId;

	@BeforeEach
	void setUp() {
		userId = testUsers.create("taro").getId();
	}

	@Test
	void 正しい値なら追加でき作成日時と更新日時が同じ時刻で入る() {
		insertPost(userId, "こんにちは");

		Map<String, Object> row = jdbc.queryForMap("SELECT id, image_url, created_at, updated_at FROM posts");
		assertThat(row.get("id")).isNotNull();
		assertThat(row.get("image_url")).isNull();
		assertThat(row.get("created_at")).isNotNull().isEqualTo(row.get("updated_at"));
	}

	@Test
	void 本文は280文字まで入る() {
		insertPost(userId, "あ".repeat(280));

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM posts", Integer.class)).isEqualTo(1);
	}

	@Test
	void 本文が281文字だと追加できない() {
		assertThatThrownBy(() -> insertPost(userId, "あ".repeat(281)))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void 本文が空だと追加できない() {
		assertThatThrownBy(() -> insertPost(userId, "")).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void いないユーザーの投稿は追加できない() {
		assertThatThrownBy(() -> insertPost(-1L, "こんにちは")).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void ユーザーを削除すると投稿も消える() {
		insertPost(userId, "こんにちは");

		jdbc.update("DELETE FROM users WHERE id = ?", userId);

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM posts", Integer.class)).isZero();
	}

	@Test
	void ユーザーの投稿一覧のためのインデックスがある() {
		List<String> indexes = jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'posts'",
				String.class);

		assertThat(indexes).contains("idx_posts_user_id");
	}

	private void insertPost(Long userId, String content) {
		jdbc.update("INSERT INTO posts (user_id, content) VALUES (?, ?)", userId, content);
	}
}
