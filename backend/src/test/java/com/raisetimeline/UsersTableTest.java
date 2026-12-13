package com.raisetimeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * users テーブルが、docs/database-design.md のとおりにできているかを確かめるテスト。
 * API を起動すると Flyway が V1 を流すので、そのテーブルに SQL で行を入れて確かめる。
 * テストごとに、DB への変更を取り消す（@Transactional）。
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class UsersTableTest {

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void 正しい値なら登録でき作成日時と更新日時が自動で入る() {
		insertUser("taro@example.com", "raise_taro", null);

		Map<String, Object> row = jdbc.queryForMap(
				"SELECT id, bio, created_at, updated_at FROM users WHERE username = 'raise_taro'");
		assertThat(row.get("id")).isNotNull();
		assertThat(row.get("created_at")).isNotNull();
		assertThat(row.get("updated_at")).isNotNull();
		assertThat(row.get("bio")).isNull();
	}

	@ParameterizedTest
	@ValueSource(strings = { "a", "taro-1", "taro.1", "たろう", "abcdefghijklmnopqrstuvwxyz12345" })
	void ユーザー名の形式が違うと登録できない(String username) {
		assertThatThrownBy(() -> insertUser("taro@example.com", username, null))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void メールアドレスは大文字小文字が違っても重複できない() {
		insertUser("taro@example.com", "taro", null);

		assertThatThrownBy(() -> insertUser("Taro@Example.com", "jiro", null))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void ユーザー名は大文字小文字が違っても重複できない() {
		insertUser("taro@example.com", "raise_taro", null);

		assertThatThrownBy(() -> insertUser("jiro@example.com", "Raise_Taro", null))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void 表示名が空だと登録できない() {
		assertThatThrownBy(() -> jdbc.update(
				"INSERT INTO users (email, password_hash, username, display_name) VALUES (?, ?, ?, ?)",
				"taro@example.com", "dummy-hash", "taro", ""))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void 自己紹介は160文字までで161文字だと登録できない() {
		insertUser("taro@example.com", "taro", "あ".repeat(160));

		assertThatThrownBy(() -> insertUser("jiro@example.com", "jiro", "あ".repeat(161)))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	/** 表示名はユーザー名と同じにして登録する（登録のときの決まりと同じ） */
	private void insertUser(String email, String username, String bio) {
		jdbc.update("INSERT INTO users (email, password_hash, username, display_name, bio) VALUES (?, ?, ?, ?, ?)",
				email, "dummy-hash", username, username, bio);
	}
}
