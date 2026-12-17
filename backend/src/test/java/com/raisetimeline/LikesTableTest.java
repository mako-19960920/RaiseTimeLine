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
 * likes テーブルが、docs/database-design.md のとおりにできているかを確かめるテスト。
 */
@SpringBootTest
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
@Transactional
class LikesTableTest {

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
	void 同じ投稿に別の人ならいいねできる() {
		insertLike(postId, taro);
		insertLike(postId, hanako);

		assertThat(likeCount()).isEqualTo(2);
	}

	@Test
	void 同じ人は同じ投稿に2回いいねできない() {
		insertLike(postId, hanako);

		assertThatThrownBy(() -> insertLike(postId, hanako)).isInstanceOf(DuplicateKeyException.class);
	}

	@Test
	void 無い投稿にはいいねできない() {
		assertThatThrownBy(() -> insertLike(-1L, hanako)).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void いいねした人を削除するといいねも消える() {
		insertLike(postId, hanako);

		jdbc.update("DELETE FROM users WHERE id = ?", hanako);

		assertThat(likeCount()).isZero();
	}

	@Test
	void 設計書どおりのインデックスがある() {
		assertThat(jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'likes'", String.class))
				.contains("idx_likes_post_id", "idx_likes_user_post");
	}

	private void insertLike(Long postId, Long userId) {
		jdbc.update("INSERT INTO likes (post_id, user_id) VALUES (?, ?)", postId, userId);
	}

	private int likeCount() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM likes", Integer.class);
	}
}
