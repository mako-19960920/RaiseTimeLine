package com.raisetimeline.comment.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;

import com.raisetimeline.comment.dto.CommentRequest;
import com.raisetimeline.comment.repository.CommentMapper;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.common.exception.SaveFailedException;
import com.raisetimeline.post.repository.PostMapper;

/**
 * 保存に失敗したときのテスト。本物の DB では起こしにくいので、DB を偽物（モック）に取り替えて確かめる。
 */
class CommentServiceTest {

	private final CommentMapper commentMapper = mock(CommentMapper.class);
	private final PostMapper postMapper = mock(PostMapper.class);
	private final CommentService commentService = new CommentService(commentMapper, postMapper);

	private final CommentRequest reply = new CommentRequest("返信です", 5L);

	@BeforeEach
	void setUp() {
		given(postMapper.existsById(10L)).willReturn(true);
		given(commentMapper.existsInPost(5L, 10L)).willReturn(true);
	}

	@Test
	void DBに書けなければ500の文言にする() {
		willThrow(new DataAccessResourceFailureException("DB が止まった")).given(commentMapper).insert(any());

		assertThatThrownBy(() -> commentService.create(1L, 10L, reply))
				.isInstanceOf(SaveFailedException.class)
				.hasMessage("コメントに失敗しました。再度お試しください");
	}

	@Test
	void 書く瞬間に投稿が削除されたら404() {
		willThrow(new DataIntegrityViolationException("violates \"fk_comments_post_id\"")).given(commentMapper)
				.insert(any());

		assertThatThrownBy(() -> commentService.create(1L, 10L, reply))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("投稿が見つかりません");
	}

	@Test
	void 書く瞬間に返信先が削除されたら404() {
		willThrow(new DataIntegrityViolationException("violates \"fk_comments_parent_comment_id\""))
				.given(commentMapper).insert(any());

		assertThatThrownBy(() -> commentService.create(1L, 10L, reply))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("返信先のコメントが見つかりません");
	}
}
