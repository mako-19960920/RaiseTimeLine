package com.raisetimeline.auth.repository;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.raisetimeline.entity.RefreshToken;

/**
 * refresh_tokens テーブルの読み書き（MyBatis）。
 */
@Mapper
public interface RefreshTokenMapper {

	@Insert("""
			INSERT INTO refresh_tokens (user_id, token_hash, expires_at)
			VALUES (#{userId}, #{tokenHash}, #{expiresAt})
			""")
	void insert(RefreshToken token);

	/**
	 * トークンを削除し、削除した行を返す。無ければ null。
	 * 「探す」と「消す」を1つの SQL で行うので、同じトークンが同時に2回使われても、行を受け取れるのは片方だけになる。
	 * 結果を返す DELETE なので @Select に書き、データを変える SQL であることを affectData で MyBatis に伝える。
	 */
	@Select(value = """
			DELETE FROM refresh_tokens
			WHERE token_hash = #{tokenHash}
			RETURNING id, user_id, token_hash, expires_at
			""", affectData = true)
	RefreshToken deleteByTokenHash(String tokenHash);

	/** このユーザーの、期限が切れたトークンを片付ける */
	@Delete("DELETE FROM refresh_tokens WHERE user_id = #{userId} AND expires_at <= #{now}")
	void deleteExpired(@Param("userId") Long userId, @Param("now") LocalDateTime now);
}
