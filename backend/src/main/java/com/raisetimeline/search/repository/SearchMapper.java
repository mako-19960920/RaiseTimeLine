package com.raisetimeline.search.repository;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.raisetimeline.entity.User;

/**
 * ユーザー検索の読み込み（MyBatis）。SQL は resources/mapper/SearchMapper.xml に書く。
 */
@Mapper
public interface SearchMapper {

	/**
	 * ユーザー名か表示名が、pattern（LIKE の形）に合うユーザーを、ユーザー名の順に limit 人まで返す。
	 * ユーザー名が afterUsername より後の人だけを返す（空の文字列なら最初から）。
	 */
	List<User> findByName(@Param("pattern") String pattern, @Param("afterUsername") String afterUsername,
			@Param("limit") int limit);

	/** 自分とフォロー済みのユーザーを除いたユーザーを、登録が新しい順に limit 人まで返す（id は登録した順に増える） */
	List<User> findRecommended(@Param("userId") Long userId, @Param("limit") int limit);
}
