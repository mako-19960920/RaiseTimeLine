package com.raisetimeline.auth.repository;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

import com.raisetimeline.entity.User;

/**
 * users テーブルの読み書き（MyBatis）。SQL は、メソッドの上のアノテーション（@Select・@Insert）に書く。
 * - SELECT * は使わず、必要な列を書く
 * - 値は #{...} で渡す（SQL に直接つながないので、SQL インジェクションを防げる）
 * - メールアドレスとユーザー名は、LOWER(...) で比べて、大文字小文字を区別しない（docs/database-design.md の uq_users_email_lower など）
 */
@Mapper
public interface UserMapper {

	/** メールアドレスでユーザーを探す。いなければ null */
	@Select("""
			SELECT id, email, password_hash, username, display_name, bio, icon_image_url, created_at, updated_at
			FROM users
			WHERE LOWER(email) = LOWER(#{email})
			""")
	User findByEmail(String email);

	/** ID でユーザーを探す。いなければ null */
	@Select("""
			SELECT id, email, password_hash, username, display_name, bio, icon_image_url, created_at, updated_at
			FROM users
			WHERE id = #{id}
			""")
	User findById(Long id);

	/** ユーザー名でユーザーを探す。いなければ null */
	@Select("""
			SELECT id, email, password_hash, username, display_name, bio, icon_image_url, created_at, updated_at
			FROM users
			WHERE LOWER(username) = LOWER(#{username})
			""")
	User findByUsername(String username);

	/** このメールアドレスのユーザーがいるか */
	@Select("SELECT EXISTS (SELECT 1 FROM users WHERE LOWER(email) = LOWER(#{email}))")
	boolean existsByEmail(String email);

	/** このユーザー名のユーザーがいるか */
	@Select("SELECT EXISTS (SELECT 1 FROM users WHERE LOWER(username) = LOWER(#{username}))")
	boolean existsByUsername(String username);

	/**
	 * ユーザーを登録する。登録後、user の id に、DB が付けた番号が入る。
	 * 作成日時と更新日時は、DB の既定値（NOW()）が入る。
	 */
	@Insert("""
			INSERT INTO users (email, password_hash, username, display_name)
			VALUES (#{email}, #{passwordHash}, #{username}, #{displayName})
			""")
	@Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
	void insert(User user);
}
