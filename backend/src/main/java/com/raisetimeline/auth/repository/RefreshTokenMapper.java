package com.raisetimeline.auth.repository;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.raisetimeline.entity.RefreshToken;

/**
 * refresh_tokens テーブルの読み書き（MyBatis）。SQL は resources/mapper/RefreshTokenMapper.xml に書く。
 */
@Mapper
public interface RefreshTokenMapper {

	void insert(RefreshToken token);

	/**
	 * トークンを削除し、削除した行を返す。無ければ null。
	 * 「探す」と「消す」を1つの SQL で行うので、同じトークンが同時に2回使われても、行を受け取れるのは片方だけになる。
	 */
	RefreshToken deleteByTokenHash(String tokenHash);

	/** このユーザーの、期限が切れたトークンを片付ける */
	void deleteExpired(@Param("userId") Long userId, @Param("now") LocalDateTime now);
}
