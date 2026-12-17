package com.raisetimeline.timeline.repository;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.raisetimeline.post.repository.PostMapper;
import com.raisetimeline.post.repository.PostWithUser;

/**
 * タイムラインの読み込み（MyBatis）。
 */
@Mapper
public interface TimelineMapper {

	/** 全員の投稿のうち、beforeId より前のものを、新しい順に limit 件まで返す（id は投稿した順に増える） */
	@Select(PostMapper.SELECT_POST_WITH_USER + """
			WHERE p.id < #{beforeId}
			ORDER BY p.id DESC
			LIMIT #{limit}
			""")
	List<PostWithUser> findAll(@Param("viewerId") Long viewerId, @Param("beforeId") long beforeId,
			@Param("limit") int limit);

	/** 見ている人がフォローしている人の投稿と、自分の投稿を返す。並べ方と件数は findAll と同じ */
	@Select(PostMapper.SELECT_POST_WITH_USER + """
			WHERE p.id < #{beforeId}
			  AND (p.user_id = #{viewerId}
			       OR p.user_id IN (SELECT f.following_id FROM follows f WHERE f.follower_id = #{viewerId}))
			ORDER BY p.id DESC
			LIMIT #{limit}
			""")
	List<PostWithUser> findFollowing(@Param("viewerId") Long viewerId, @Param("beforeId") long beforeId,
			@Param("limit") int limit);

	/** userId の人の投稿だけを返す。並べ方と件数は findAll と同じ */
	@Select(PostMapper.SELECT_POST_WITH_USER + """
			WHERE p.id < #{beforeId} AND p.user_id = #{userId}
			ORDER BY p.id DESC
			LIMIT #{limit}
			""")
	List<PostWithUser> findByUserId(@Param("viewerId") Long viewerId, @Param("userId") Long userId,
			@Param("beforeId") long beforeId, @Param("limit") int limit);
}
