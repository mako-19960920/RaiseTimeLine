package com.raisetimeline.profile.repository;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.raisetimeline.entity.User;

/**
 * プロフィールの読み書き（MyBatis）。SQL は resources/mapper/ProfileMapper.xml に書く。
 */
@Mapper
public interface ProfileMapper {

	/**
	 * ユーザー名でプロフィールを探す。いなければ null。
	 * フォロー数・フォロワー数は保存せず、読むたびに数える。#{viewerId} は見ている人で、フォロー中かを調べるのに使う。
	 */
	ProfileRow findByUsername(@Param("username") String username, @Param("viewerId") Long viewerId);

	/** プロフィールを変える。変えた行の数を返す */
	int update(User user);
}
