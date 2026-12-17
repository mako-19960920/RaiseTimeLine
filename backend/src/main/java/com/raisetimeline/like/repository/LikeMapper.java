package com.raisetimeline.like.repository;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * likes テーブルの読み書き（MyBatis）。書き方の決まりは UserMapper と同じ。
 */
@Mapper
public interface LikeMapper {

	/** 投稿にいいねする。すでにいいね済みなら何もしない（同時に2回押されても、エラーにならずに1件だけ入る） */
	@Insert("""
			INSERT INTO likes (post_id, user_id) VALUES (#{postId}, #{userId})
			ON CONFLICT (user_id, post_id) DO NOTHING
			""")
	void insert(@Param("postId") Long postId, @Param("userId") Long userId);

	/** 投稿へのいいねを取り消す。いいねしていなければ何もしない */
	@Delete("DELETE FROM likes WHERE post_id = #{postId} AND user_id = #{userId}")
	void delete(@Param("postId") Long postId, @Param("userId") Long userId);

	/** 投稿のいいね数 */
	@Select("SELECT COUNT(*) FROM likes WHERE post_id = #{postId}")
	int count(Long postId);
}
