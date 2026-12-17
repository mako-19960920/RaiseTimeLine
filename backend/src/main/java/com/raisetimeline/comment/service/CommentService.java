package com.raisetimeline.comment.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.raisetimeline.comment.dto.CommentRequest;
import com.raisetimeline.comment.dto.CommentResponse;
import com.raisetimeline.comment.repository.CommentMapper;
import com.raisetimeline.comment.repository.CommentWithUser;
import com.raisetimeline.common.exception.ForbiddenException;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.common.exception.SaveFailedException;
import com.raisetimeline.entity.Comment;
import com.raisetimeline.post.repository.PostMapper;

/**
 * コメント・返信の一覧・作成・削除（docs/features/comment.md）。コメントの編集はできない。
 */
@Service
public class CommentService {

	static final String POST_NOT_FOUND = "投稿が見つかりません";
	static final String PARENT_NOT_FOUND = "返信先のコメントが見つかりません";
	static final String NOT_FOUND = "コメントが見つかりません";
	static final String NOT_OWNER = "このコメントは削除できません";
	static final String SAVE_FAILED = "コメントに失敗しました。再度お試しください";

	private final CommentMapper commentMapper;
	private final PostMapper postMapper;

	public CommentService(CommentMapper commentMapper, PostMapper postMapper) {
		this.commentMapper = commentMapper;
		this.postMapper = postMapper;
	}

	/** 投稿のコメントと返信を、すべて古い順に返す。返信を返信先の下に並べるのは、画面が parentCommentId を見て行う */
	public List<CommentResponse> list(Long userId, Long postId) {
		requirePost(postId);
		return commentMapper.findByPostId(postId, userId).stream().map(CommentResponse::from).toList();
	}

	/** コメント・返信する */
	public CommentResponse create(Long userId, Long postId, CommentRequest request) {
		requirePost(postId);
		Long parentId = request.parentCommentId();
		if (parentId != null && !commentMapper.existsInPost(parentId, postId)) {
			throw new ResourceNotFoundException(PARENT_NOT_FOUND);
		}
		Comment comment = new Comment();
		comment.setPostId(postId);
		comment.setUserId(userId);
		comment.setParentCommentId(parentId);
		comment.setContent(request.content());
		try {
			commentMapper.insert(comment);
		} catch (DataIntegrityViolationException e) {
			// 上で確かめたあと、投稿か返信先のコメントが削除されたとき（外部キーの制約で止まる）
			String detail = String.valueOf(e.getMessage());
			if (detail.contains("fk_comments_post_id")) {
				throw new ResourceNotFoundException(POST_NOT_FOUND);
			}
			if (detail.contains("fk_comments_parent_comment_id")) {
				throw new ResourceNotFoundException(PARENT_NOT_FOUND);
			}
			throw new SaveFailedException(SAVE_FAILED, e);
		} catch (RuntimeException e) {
			throw new SaveFailedException(SAVE_FAILED, e);
		}
		return CommentResponse.from(find(userId, comment.getId()));
	}

	/** 自分のコメントを削除する。投稿の持ち主でも、ほかの人のコメントは削除できない */
	public void delete(Long userId, Long id) {
		if (!find(userId, id).getUserId().equals(userId)) {
			throw new ForbiddenException(NOT_OWNER);
		}
		commentMapper.delete(id);
	}

	private CommentWithUser find(Long userId, Long id) {
		CommentWithUser comment = commentMapper.findById(id, userId);
		if (comment == null) {
			throw new ResourceNotFoundException(NOT_FOUND);
		}
		return comment;
	}

	private void requirePost(Long postId) {
		if (!postMapper.existsById(postId)) {
			throw new ResourceNotFoundException(POST_NOT_FOUND);
		}
	}
}
