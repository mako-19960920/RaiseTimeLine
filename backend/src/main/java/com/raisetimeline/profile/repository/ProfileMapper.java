package com.raisetimeline.profile.repository;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.raisetimeline.entity.User;

/**
 * プロフィールの読み書き（MyBatis）。書き方の決まりは UserMapper と同じ。
 */
@Mapper
public interface ProfileMapper {

	/**
	 * ユーザー名でプロフィールを探す。いなければ null。
	 * フォロー数・フォロワー数は保存せず、読むたびに数える。#{viewerId} は見ている人で、フォロー中かを調べるのに使う。
	 */
	@Select("""
			SELECT u.id, u.username, u.display_name, u.bio, u.icon_image_url,
			       (SELECT COUNT(*) FROM follows f WHERE f.follower_id = u.id) AS following_count,
			       (SELECT COUNT(*) FROM follows f WHERE f.following_id = u.id) AS follower_count,
			       EXISTS (SELECT 1 FROM follows f WHERE f.follower_id = #{viewerId} AND f.following_id = u.id) AS following
			FROM users u
			WHERE LOWER(u.username) = LOWER(#{username})
			""")
	ProfileRow findByUsername(@Param("username") String username, @Param("viewerId") Long viewerId);

	/** プロフィールを変える。変えた行の数を返す */
	@Update("""
			UPDATE users
			SET display_name = #{displayName}, username = #{username}, bio = #{bio}, icon_image_url = #{iconImageUrl},
			    updated_at = NOW()
			WHERE id = #{id}
			""")
	int update(User user);
}
