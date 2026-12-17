package com.raisetimeline.comment.repository;

import java.util.List;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.raisetimeline.entity.Comment;

/**
 * comments テーブルの読み書き（MyBatis）。書き方の決まりは UserMapper と同じ。
 */
@Mapper
public interface CommentMapper {

	/** コメントと、書いた人の情報・いいね数を読む SELECT。#{viewerId} は見ている人で、いいね済みかを調べるのに使う */
	String SELECT_COMMENT_WITH_USER = """
			SELECT c.id, c.post_id, c.user_id, c.parent_comment_id, c.content, c.created_at,
			       u.username, u.display_name, u.icon_image_url,
			       (SELECT COUNT(*) FROM comment_likes l WHERE l.comment_id = c.id) AS like_count,
			       EXISTS (SELECT 1 FROM comment_likes l WHERE l.comment_id = c.id AND l.user_id = #{viewerId}) AS liked
			FROM comments c
			JOIN users u ON u.id = c.user_id
			""";

	/** 投稿のコメントと返信を、古い順に返す（id は書いた順に増える） */
	@Select(SELECT_COMMENT_WITH_USER + "WHERE c.post_id = #{postId} ORDER BY c.id")
	List<CommentWithUser> findByPostId(@Param("postId") Long postId, @Param("viewerId") Long viewerId);

	/** ID でコメントを探す。無ければ null */
	@Select(SELECT_COMMENT_WITH_USER + "WHERE c.id = #{id}")
	CommentWithUser findById(@Param("id") Long id, @Param("viewerId") Long viewerId);

	/** この ID のコメントがあるか */
	@Select("SELECT EXISTS (SELECT 1 FROM comments WHERE id = #{id})")
	boolean existsById(Long id);

	/** この投稿に、この ID のコメントがあるか（返信先が正しいかを確かめる） */
	@Select("SELECT EXISTS (SELECT 1 FROM comments WHERE id = #{id} AND post_id = #{postId})")
	boolean existsInPost(@Param("id") Long id, @Param("postId") Long postId);

	/** コメントを追加する。追加したあと、comment の id に、DB が付けた番号が入る */
	@Insert("""
			INSERT INTO comments (post_id, user_id, parent_comment_id, content)
			VALUES (#{postId}, #{userId}, #{parentCommentId}, #{content})
			""")
	@Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
	void insert(Comment comment);

	/** コメントを削除する。返信と、それらへのいいねは、DB が一緒に消す（ON DELETE CASCADE） */
	@Delete("DELETE FROM comments WHERE id = #{id}")
	void delete(Long id);
}
