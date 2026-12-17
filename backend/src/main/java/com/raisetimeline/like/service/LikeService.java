package com.raisetimeline.like.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.like.dto.LikeResponse;
import com.raisetimeline.like.repository.LikeMapper;
import com.raisetimeline.post.repository.PostMapper;

/**
 * 投稿へのいいね・いいね取消（docs/features/like.md）。
 * 続けて2回いいねしても、いいねしていない投稿を取り消しても、エラーにはせず、今の状態を返す
 * （ほかのタブで先に押していたときなどに、画面の表示を正しい状態に直せるように）。
 */
@Service
public class LikeService {

	static final String POST_NOT_FOUND = "投稿が見つかりません";

	private final LikeMapper likeMapper;
	private final PostMapper postMapper;

	public LikeService(LikeMapper likeMapper, PostMapper postMapper) {
		this.likeMapper = likeMapper;
		this.postMapper = postMapper;
	}

	/** 投稿にいいねする。自分の投稿にもいいねできる */
	public LikeResponse likePost(Long userId, Long postId) {
		requirePost(postId);
		try {
			likeMapper.insert(postId, userId);
		} catch (DataIntegrityViolationException e) {
			// 上で確かめたあと、この投稿が削除されたとき（外部キーの制約で止まる）
			throw new ResourceNotFoundException(POST_NOT_FOUND);
		}
		return new LikeResponse(likeMapper.count(postId), true);
	}

	/** 投稿へのいいねを取り消す */
	public LikeResponse unlikePost(Long userId, Long postId) {
		requirePost(postId);
		likeMapper.delete(postId, userId);
		return new LikeResponse(likeMapper.count(postId), false);
	}

	private void requirePost(Long postId) {
		if (!postMapper.existsById(postId)) {
			throw new ResourceNotFoundException(POST_NOT_FOUND);
		}
	}
}
