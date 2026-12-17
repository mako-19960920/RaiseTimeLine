package com.raisetimeline.like.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.raisetimeline.comment.repository.CommentMapper;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.like.dto.LikeResponse;
import com.raisetimeline.like.repository.LikeMapper;
import com.raisetimeline.post.repository.PostMapper;

/**
 * 投稿とコメント（返信を含む）への、いいね・いいね取消（docs/features/like.md）。
 * 続けて2回いいねしても、いいねしていないものを取り消しても、エラーにはせず、今の状態を返す
 * （ほかのタブで先に押していたときなどに、画面の表示を正しい状態に直せるように）。
 */
@Service
public class LikeService {

	static final String POST_NOT_FOUND = "投稿が見つかりません";
	static final String COMMENT_NOT_FOUND = "コメントが見つかりません";

	private final LikeMapper likeMapper;
	private final PostMapper postMapper;
	private final CommentMapper commentMapper;

	public LikeService(LikeMapper likeMapper, PostMapper postMapper, CommentMapper commentMapper) {
		this.likeMapper = likeMapper;
		this.postMapper = postMapper;
		this.commentMapper = commentMapper;
	}

	/** 投稿にいいねする。自分の投稿にもいいねできる */
	public LikeResponse likePost(Long userId, Long postId) {
		requirePost(postId);
		try {
			likeMapper.insertPostLike(postId, userId);
		} catch (DataIntegrityViolationException e) {
			// 上で確かめたあと、この投稿が削除されたとき（外部キーの制約で止まる）
			throw new ResourceNotFoundException(POST_NOT_FOUND);
		}
		return new LikeResponse(likeMapper.countPostLikes(postId), true);
	}

	/** 投稿へのいいねを取り消す */
	public LikeResponse unlikePost(Long userId, Long postId) {
		requirePost(postId);
		likeMapper.deletePostLike(postId, userId);
		return new LikeResponse(likeMapper.countPostLikes(postId), false);
	}

	/** コメントにいいねする。自分のコメントにもいいねできる */
	public LikeResponse likeComment(Long userId, Long commentId) {
		requireComment(commentId);
		try {
			likeMapper.insertCommentLike(commentId, userId);
		} catch (DataIntegrityViolationException e) {
			throw new ResourceNotFoundException(COMMENT_NOT_FOUND);
		}
		return new LikeResponse(likeMapper.countCommentLikes(commentId), true);
	}

	/** コメントへのいいねを取り消す */
	public LikeResponse unlikeComment(Long userId, Long commentId) {
		requireComment(commentId);
		likeMapper.deleteCommentLike(commentId, userId);
		return new LikeResponse(likeMapper.countCommentLikes(commentId), false);
	}

	private void requirePost(Long postId) {
		if (!postMapper.existsById(postId)) {
			throw new ResourceNotFoundException(POST_NOT_FOUND);
		}
	}

	private void requireComment(Long commentId) {
		if (!commentMapper.existsById(commentId)) {
			throw new ResourceNotFoundException(COMMENT_NOT_FOUND);
		}
	}
}
