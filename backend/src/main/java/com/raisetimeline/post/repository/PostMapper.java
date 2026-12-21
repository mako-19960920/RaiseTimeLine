package com.raisetimeline.post.repository;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.raisetimeline.entity.Post;

/**
 * posts テーブルの読み書き（MyBatis）。SQL は resources/mapper/PostMapper.xml に書く。
 */
@Mapper
public interface PostMapper {

	/** ID で投稿を探す。無ければ null */
	PostWithUser findById(@Param("id") Long id, @Param("viewerId") Long viewerId);

	/** since より後に投稿された、全員の投稿の数（新しい投稿のお知らせに使う） */
	long countNewer(@Param("since") LocalDateTime since);

	/** since より後に投稿された、フォローしている人と自分の投稿の数。数える範囲はフォロー中タイムライン（TimelineMapper）と同じ */
	long countNewerFollowing(@Param("viewerId") Long viewerId, @Param("since") LocalDateTime since);

	/** この ID の投稿があるか */
	boolean existsById(Long id);

	/** 投稿を追加する。追加したあと、post の id と日時に、DB が付けた番号と日時が入る（読み直さなくてよいように） */
	void insert(Post post);

	/**
	 * 投稿の本文と画像を変える。更新日時も新しくする（「編集済み」の表示に使う）。変えた行の数を返す。
	 * 変えたあと、post の updatedAt に、DB が付けた日時が入る（読み直さなくてよいように）
	 */
	int update(Post post);

	/** 投稿を削除する。コメントといいねは、DB が一緒に消す（ON DELETE CASCADE） */
	void delete(Long id);
}
