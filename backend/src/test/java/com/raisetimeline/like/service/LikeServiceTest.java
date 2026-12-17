package com.raisetimeline.like.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import com.raisetimeline.comment.repository.CommentMapper;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.like.repository.LikeMapper;
import com.raisetimeline.post.repository.PostMapper;

/**
 * いいねする瞬間に、ほかの人が対象を削除したときのテスト。本物の DB では起こしにくいので、偽物（モック）で確かめる。
 */
class LikeServiceTest {

	private final LikeMapper likeMapper = mock(LikeMapper.class);
	private final PostMapper postMapper = mock(PostMapper.class);
	private final CommentMapper commentMapper = mock(CommentMapper.class);
	private final LikeService likeService = new LikeService(likeMapper, postMapper, commentMapper);

	@Test
	void いいねする瞬間に投稿が削除されたら404() {
		given(postMapper.existsById(10L)).willReturn(true);
		willThrow(new DataIntegrityViolationException("fk_likes_post_id")).given(likeMapper).insertPostLike(10L, 1L);

		assertThatThrownBy(() -> likeService.likePost(1L, 10L))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("投稿が見つかりません");
	}

	@Test
	void いいねする瞬間にコメントが削除されたら404() {
		given(commentMapper.existsById(20L)).willReturn(true);
		willThrow(new DataIntegrityViolationException("fk_comment_likes_comment_id")).given(likeMapper)
				.insertCommentLike(20L, 1L);

		assertThatThrownBy(() -> likeService.likeComment(1L, 20L))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("コメントが見つかりません");
	}
}
