package com.raisetimeline.like.repository;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * likes（投稿へのいいね）と comment_likes（コメントへのいいね）テーブルの読み書き（MyBatis）。書き方の決まりは UserMapper と同じ。
 */
@Mapper
public interface LikeMapper {

	/** 投稿にいいねする。すでにいいね済みなら何もしない（同時に2回押されても、エラーにならずに1件だけ入る） */
	@Insert("""
			INSERT INTO likes (post_id, user_id) VALUES (#{postId}, #{userId})
			ON CONFLICT (user_id, post_id) DO NOTHING
			""")
	void insertPostLike(@Param("postId") Long postId, @Param("userId") Long userId);

	/** 投稿へのいいねを取り消す。いいねしていなければ何もしない */
	@Delete("DELETE FROM likes WHERE post_id = #{postId} AND user_id = #{userId}")
	void deletePostLike(@Param("postId") Long postId, @Param("userId") Long userId);

	/** 投稿のいいね数 */
	@Select("SELECT COUNT(*) FROM likes WHERE post_id = #{postId}")
	int countPostLikes(Long postId);

	/** コメント（返信を含む）にいいねする。すでにいいね済みなら何もしない */
	@Insert("""
			INSERT INTO comment_likes (comment_id, user_id) VALUES (#{commentId}, #{userId})
			ON CONFLICT (user_id, comment_id) DO NOTHING
			""")
	void insertCommentLike(@Param("commentId") Long commentId, @Param("userId") Long userId);

	/** コメントへのいいねを取り消す。いいねしていなければ何もしない */
	@Delete("DELETE FROM comment_likes WHERE comment_id = #{commentId} AND user_id = #{userId}")
	void deleteCommentLike(@Param("commentId") Long commentId, @Param("userId") Long userId);

	/** コメントのいいね数 */
	@Select("SELECT COUNT(*) FROM comment_likes WHERE comment_id = #{commentId}")
	int countCommentLikes(Long commentId);
}
