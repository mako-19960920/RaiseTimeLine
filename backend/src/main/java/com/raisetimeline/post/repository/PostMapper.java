package com.raisetimeline.post.repository;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.raisetimeline.entity.Post;

/**
 * posts テーブルの読み書き（MyBatis）。書き方の決まりは UserMapper と同じ（SELECT * を使わない、値は #{...} で渡す）。
 */
@Mapper
public interface PostMapper {

	/**
	 * 投稿と、投稿した人の情報・いいね数・コメント数を読む SELECT。タイムラインの SQL（TimelineMapper）でも使う。
	 * いいね数とコメント数（返信を含む）は保存せず、読むたびに数える（docs/database-design.md 2.8）。#{viewerId} は見ている人で、いいね済みかを調べるのに使う。
	 */
	String SELECT_POST_WITH_USER = """
			SELECT p.id, p.user_id, p.content, p.image_url, p.created_at, p.updated_at,
			       u.username, u.display_name, u.icon_image_url,
			       (SELECT COUNT(*) FROM likes l WHERE l.post_id = p.id) AS like_count,
			       EXISTS (SELECT 1 FROM likes l WHERE l.post_id = p.id AND l.user_id = #{viewerId}) AS liked,
			       (SELECT COUNT(*) FROM comments c WHERE c.post_id = p.id) AS comment_count
			FROM posts p
			JOIN users u ON u.id = p.user_id
			""";

	/** ID で投稿を探す。無ければ null */
	@Select(SELECT_POST_WITH_USER + "WHERE p.id = #{id}")
	PostWithUser findById(@Param("id") Long id, @Param("viewerId") Long viewerId);

	/** since より後に投稿された、全員の投稿の数（新しい投稿のお知らせに使う） */
	@Select("SELECT COUNT(*) FROM posts WHERE created_at > #{since}")
	long countNewer(@Param("since") LocalDateTime since);

	/** since より後に投稿された、フォローしている人と自分の投稿の数。数える範囲はフォロー中タイムライン（TimelineMapper）と同じ */
	@Select("""
			SELECT COUNT(*) FROM posts p
			WHERE p.created_at > #{since}
			  AND (p.user_id = #{viewerId}
			       OR p.user_id IN (SELECT f.following_id FROM follows f WHERE f.follower_id = #{viewerId}))
			""")
	long countNewerFollowing(@Param("viewerId") Long viewerId, @Param("since") LocalDateTime since);

	/** この ID の投稿があるか */
	@Select("SELECT EXISTS (SELECT 1 FROM posts WHERE id = #{id})")
	boolean existsById(Long id);

	/** 投稿を追加する。追加したあと、post の id と日時に、DB が付けた番号と日時が入る（読み直さなくてよいように） */
	@Insert("INSERT INTO posts (user_id, content, image_url) VALUES (#{userId}, #{content}, #{imageUrl})")
	@Options(useGeneratedKeys = true, keyProperty = "id,createdAt,updatedAt", keyColumn = "id,created_at,updated_at")
	void insert(Post post);

	/**
	 * 投稿の本文と画像を変える。更新日時も新しくする（「編集済み」の表示に使う）。変えた行の数を返す。
	 * 変えたあと、post の updatedAt に、DB が付けた日時が入る（読み直さなくてよいように）
	 */
	@Update("""
			UPDATE posts
			SET content = #{content}, image_url = #{imageUrl}, updated_at = NOW()
			WHERE id = #{id}
			""")
	@Options(useGeneratedKeys = true, keyProperty = "updatedAt", keyColumn = "updated_at")
	int update(Post post);

	/** 投稿を削除する。コメントといいねは、DB が一緒に消す（ON DELETE CASCADE） */
	@Delete("DELETE FROM posts WHERE id = #{id}")
	void delete(Long id);
}
