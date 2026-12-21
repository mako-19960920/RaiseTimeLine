package com.raisetimeline.timeline.repository;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.raisetimeline.post.repository.PostWithUser;

/**
 * タイムラインの読み込み（MyBatis）。SQL は resources/mapper/TimelineMapper.xml に書く。
 */
@Mapper
public interface TimelineMapper {

	/** 全員の投稿のうち、beforeId より前のものを、新しい順に limit 件まで返す（id は投稿した順に増える） */
	List<PostWithUser> findAll(@Param("viewerId") Long viewerId, @Param("beforeId") long beforeId,
			@Param("limit") int limit);

	/** 見ている人がフォローしている人の投稿と、自分の投稿を返す。並べ方と件数は findAll と同じ */
	List<PostWithUser> findFollowing(@Param("viewerId") Long viewerId, @Param("beforeId") long beforeId,
			@Param("limit") int limit);

	/** userId の人の投稿だけを返す。並べ方と件数は findAll と同じ */
	List<PostWithUser> findByUserId(@Param("viewerId") Long viewerId, @Param("userId") Long userId,
			@Param("beforeId") long beforeId, @Param("limit") int limit);
}
