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
 * follows テーブルが、docs/database-design.md のとおりにできているかを確かめるテスト。
 */
@SpringBootTest
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
@Transactional
class FollowsTableTest {

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TestUsers testUsers;

	private Long taro;
	private Long hanako;

	@BeforeEach
	void setUp() {
		taro = testUsers.create("taro").getId();
		hanako = testUsers.create("hanako").getId();
	}

	@Test
	void お互いにフォローできる() {
		insertFollow(taro, hanako);
		insertFollow(hanako, taro);

		assertThat(followCount()).isEqualTo(2);
	}

	@Test
	void 同じ人を2回フォローできない() {
		insertFollow(taro, hanako);

		assertThatThrownBy(() -> insertFollow(taro, hanako)).isInstanceOf(DuplicateKeyException.class);
	}

	@Test
	void 自分自身はフォローできない() {
		assertThatThrownBy(() -> insertFollow(taro, taro)).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void ユーザーを削除するとどちら向きのフォローも消える() {
		insertFollow(taro, hanako);
		insertFollow(hanako, taro);

		jdbc.update("DELETE FROM users WHERE id = ?", hanako);

		assertThat(followCount()).isZero();
	}

	@Test
	void 設計書どおりのインデックスがある() {
		assertThat(jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'follows'", String.class))
				.contains("idx_follows_follower", "idx_follows_following");
	}

	private void insertFollow(Long followerId, Long followingId) {
		jdbc.update("INSERT INTO follows (follower_id, following_id) VALUES (?, ?)", followerId, followingId);
	}

	private int followCount() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM follows", Integer.class);
	}
}
