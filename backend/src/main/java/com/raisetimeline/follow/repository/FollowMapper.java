package com.raisetimeline.follow.repository;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * follows テーブルの読み書き（MyBatis）。SQL は resources/mapper/FollowMapper.xml に書く。
 * 「A さんが B さんをフォローしている」は、follower_id = A、following_id = B の1行で表す。
 */
@Mapper
public interface FollowMapper {

	/** フォローする。すでにフォロー済みなら何もしない */
	void insert(@Param("followerId") Long followerId, @Param("followingId") Long followingId);

	/** フォローを解除する。フォローしていなければ何もしない */
	void delete(@Param("followerId") Long followerId, @Param("followingId") Long followingId);

	/** フォロワー数 */
	int countFollowers(Long userId);

	/** この人がフォローしている人の一覧（新しくフォローした順）。フォローの番号が beforeId より前のものを、limit 人まで */
	List<FollowRow> findFollowing(@Param("userId") Long userId, @Param("beforeId") long beforeId,
			@Param("limit") int limit);

	/** この人をフォローしている人の一覧（新しくフォローされた順）。フォローの番号が beforeId より前のものを、limit 人まで */
	List<FollowRow> findFollowers(@Param("userId") Long userId, @Param("beforeId") long beforeId,
			@Param("limit") int limit);
}
