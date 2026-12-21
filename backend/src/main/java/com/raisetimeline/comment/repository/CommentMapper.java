package com.raisetimeline.comment.repository;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.raisetimeline.entity.Comment;

/**
 * comments テーブルの読み書き（MyBatis）。SQL は resources/mapper/CommentMapper.xml に書く。
 */
@Mapper
public interface CommentMapper {

	/** 投稿のコメントと返信を、古い順に返す（id は書いた順に増える） */
	List<CommentWithUser> findByPostId(@Param("postId") Long postId, @Param("viewerId") Long viewerId);

	/** ID でコメントを探す。無ければ null */
	CommentWithUser findById(@Param("id") Long id, @Param("viewerId") Long viewerId);

	/** この ID のコメントがあるか */
	boolean existsById(Long id);

	/** この投稿に、この ID のコメントがあるか（返信先が正しいかを確かめる） */
	boolean existsInPost(@Param("id") Long id, @Param("postId") Long postId);

	/** コメントを追加する。追加したあと、comment の id に、DB が付けた番号が入る */
	void insert(Comment comment);

	/** コメントを削除する。返信と、それらへのいいねは、DB が一緒に消す（ON DELETE CASCADE） */
	void delete(Long id);
}
