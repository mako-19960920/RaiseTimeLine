package com.raisetimeline.auth.repository;

import org.apache.ibatis.annotations.Mapper;

import com.raisetimeline.entity.User;

/**
 * users テーブルの読み書き（MyBatis）。SQL は、同じ名前の XML（src/main/resources/mapper/UserMapper.xml）に書く。
 * メソッドの名前と、XML の id を同じにすると、メソッドを呼んだときに、その SQL が動く。ほかの Mapper も同じ。
 * メールアドレスとユーザー名は、大文字小文字を区別しない。
 */
@Mapper
public interface UserMapper {

	/** メールアドレスでユーザーを探す。いなければ null */
	User findByEmail(String email);

	/** ID でユーザーを探す。いなければ null */
	User findById(Long id);

	/** ユーザー名でユーザーを探す。いなければ null */
	User findByUsername(String username);

	/** このメールアドレスのユーザーがいるか */
	boolean existsByEmail(String email);

	/** このユーザー名のユーザーがいるか */
	boolean existsByUsername(String username);

	/**
	 * ユーザーを登録する。登録後、user の id に、DB が付けた番号が入る。
	 * 作成日時と更新日時は、DB の既定値（NOW()）が入る。
	 */
	void insert(User user);
}
