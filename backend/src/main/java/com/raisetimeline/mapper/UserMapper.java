package com.raisetimeline.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.raisetimeline.entity.User;

/**
 * users テーブルの読み書き（MyBatis）。SQL は src/main/resources/mapper/UserMapper.xml に書く。
 * メールアドレスとユーザー名は、大文字小文字を区別せずに比べる（docs/database-design.md の uq_users_email_lower など）。
 */
@Mapper
public interface UserMapper {

	/** メールアドレスでユーザーを探す。いなければ null */
	User findByEmail(String email);

	/** ID でユーザーを探す。いなければ null */
	User findById(Long id);

	/** このメールアドレスのユーザーがいるか */
	boolean existsByEmail(String email);

	/** このユーザー名のユーザーがいるか */
	boolean existsByUsername(String username);

	/** ユーザーを登録する。登録後、user の id に、DB が付けた番号が入る */
	void insert(User user);
}
