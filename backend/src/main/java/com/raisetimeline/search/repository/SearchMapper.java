package com.raisetimeline.search.repository;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.raisetimeline.entity.User;

/**
 * ユーザー検索の読み込み（MyBatis）。書き方の決まりは UserMapper と同じ。
 */
@Mapper
public interface SearchMapper {

	/** ユーザー名か表示名が、pattern（LIKE の形）に合うユーザーを、ユーザー名の順に返す。ILIKE は大文字小文字を区別しない LIKE */
	@Select("""
			SELECT id, username, display_name, bio, icon_image_url
			FROM users
			WHERE username ILIKE #{pattern} OR display_name ILIKE #{pattern}
			ORDER BY LOWER(username)
			""")
	List<User> findByName(String pattern);

	/** 自分とフォロー済みのユーザーを除いたユーザーを、登録が新しい順に limit 人まで返す（id は登録した順に増える） */
	@Select("""
			SELECT u.id, u.username, u.display_name, u.bio, u.icon_image_url
			FROM users u
			WHERE u.id != #{userId}
			  AND NOT EXISTS (SELECT 1 FROM follows f WHERE f.follower_id = #{userId} AND f.following_id = u.id)
			ORDER BY u.id DESC
			LIMIT #{limit}
			""")
	List<User> findRecommended(@Param("userId") Long userId, @Param("limit") int limit);
}
