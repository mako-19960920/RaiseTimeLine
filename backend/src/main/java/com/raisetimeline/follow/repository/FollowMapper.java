package com.raisetimeline.follow.repository;

import java.util.List;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.raisetimeline.entity.User;

/**
 * follows テーブルの読み書き（MyBatis）。書き方の決まりは UserMapper と同じ。
 * 「A さんが B さんをフォローしている」は、follower_id = A、following_id = B の1行で表す。
 */
@Mapper
public interface FollowMapper {

	/** フォローする。すでにフォロー済みなら何もしない */
	@Insert("""
			INSERT INTO follows (follower_id, following_id) VALUES (#{followerId}, #{followingId})
			ON CONFLICT (follower_id, following_id) DO NOTHING
			""")
	void insert(@Param("followerId") Long followerId, @Param("followingId") Long followingId);

	/** フォローを解除する。フォローしていなければ何もしない */
	@Delete("DELETE FROM follows WHERE follower_id = #{followerId} AND following_id = #{followingId}")
	void delete(@Param("followerId") Long followerId, @Param("followingId") Long followingId);

	/** フォロワー数 */
	@Select("SELECT COUNT(*) FROM follows WHERE following_id = #{userId}")
	int countFollowers(Long userId);

	/** この人がフォローしている人の一覧（新しくフォローした順） */
	@Select("""
			SELECT u.id, u.username, u.display_name, u.bio, u.icon_image_url
			FROM follows f
			JOIN users u ON u.id = f.following_id
			WHERE f.follower_id = #{userId}
			ORDER BY f.id DESC
			""")
	List<User> findFollowing(Long userId);

	/** この人をフォローしている人の一覧（新しくフォローされた順） */
	@Select("""
			SELECT u.id, u.username, u.display_name, u.bio, u.icon_image_url
			FROM follows f
			JOIN users u ON u.id = f.follower_id
			WHERE f.following_id = #{userId}
			ORDER BY f.id DESC
			""")
	List<User> findFollowers(Long userId);
}
