package com.raisetimeline.like.repository;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * likes（投稿へのいいね）と comment_likes（コメントへのいいね）テーブルの読み書き（MyBatis）。SQL は resources/mapper/LikeMapper.xml に書く。
 */
@Mapper
public interface LikeMapper {

	/** 投稿にいいねする。すでにいいね済みなら何もしない（同時に2回押されても、エラーにならずに1件だけ入る） */
	void insertPostLike(@Param("postId") Long postId, @Param("userId") Long userId);

	/** 投稿へのいいねを取り消す。いいねしていなければ何もしない */
	void deletePostLike(@Param("postId") Long postId, @Param("userId") Long userId);

	/** 投稿のいいね数 */
	int countPostLikes(Long postId);

	/** コメント（返信を含む）にいいねする。すでにいいね済みなら何もしない */
	void insertCommentLike(@Param("commentId") Long commentId, @Param("userId") Long userId);

	/** コメントへのいいねを取り消す。いいねしていなければ何もしない */
	void deleteCommentLike(@Param("commentId") Long commentId, @Param("userId") Long userId);

	/** コメントのいいね数 */
	int countCommentLikes(Long commentId);
}
