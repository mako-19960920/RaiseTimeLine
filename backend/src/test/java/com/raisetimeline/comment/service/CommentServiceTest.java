package com.raisetimeline.comment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;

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
 * コメント・返信の一覧・作成・削除の処理のテスト（docs/features/comment.md）。DB を偽物（モック）に取り替えて確かめる。
 * 投稿 10 に、ユーザー 1 が書いたコメント 5 がある。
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

	// ---------- 一覧 ----------

	@Test
	void コメントをDBから読んだ順に返す() {
		given(commentMapper.findByPostId(10L, 1L)).willReturn(List.of(comment(5L, 1L), comment(6L, 2L)));

		assertThat(commentService.list(1L, 10L)).extracting(CommentResponse::id).containsExactly(5L, 6L);
	}

	@Test
	void 無い投稿には一覧もコメントもできない() {
		assertThatThrownBy(() -> commentService.list(1L, 99L))
				.isInstanceOf(ResourceNotFoundException.class).hasMessage("投稿が見つかりません");
		assertThatThrownBy(() -> commentService.create(1L, 99L, reply))
				.isInstanceOf(ResourceNotFoundException.class).hasMessage("投稿が見つかりません");
		verifyNoInteractions(commentMapper);
	}

	// ---------- コメント・返信する ----------

	@Test
	void 返信すると投稿と書いた人と返信先を付けて保存する() {
		// 本物の DB と同じように、追加したときに番号を付ける
		willAnswer(invocation -> {
			invocation.<Comment>getArgument(0).setId(7L);
			return null;
		}).given(commentMapper).insert(any());
		given(commentMapper.findById(7L, 1L)).willReturn(comment(7L, 1L));

		CommentResponse response = commentService.create(1L, 10L, reply);

		ArgumentCaptor<Comment> saved = ArgumentCaptor.forClass(Comment.class);
		verify(commentMapper).insert(saved.capture());
		assertThat(saved.getValue().getPostId()).isEqualTo(10L);
		assertThat(saved.getValue().getUserId()).isEqualTo(1L);
		assertThat(saved.getValue().getParentCommentId()).isEqualTo(5L);
		assertThat(saved.getValue().getContent()).isEqualTo("返信です");
		assertThat(response.id()).isEqualTo(7L);
	}

	@Test
	void 返信先がこの投稿のコメントでなければ404になり保存しない() {
		given(commentMapper.existsInPost(5L, 10L)).willReturn(false);

		assertThatThrownBy(() -> commentService.create(1L, 10L, reply))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("返信先のコメントが見つかりません");
		verify(commentMapper, never()).insert(any());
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

	@Test
	void そのほかの制約で書けなければ500の文言にする() {
		willThrow(new DataIntegrityViolationException("violates \"fk_comments_user_id\"")).given(commentMapper)
				.insert(any());

		assertThatThrownBy(() -> commentService.create(1L, 10L, reply))
				.isInstanceOf(SaveFailedException.class)
				.hasMessage("コメントに失敗しました。再度お試しください");
	}

	// ---------- 削除する ----------

	@Test
	void 自分のコメントを削除できる() {
		given(commentMapper.findById(5L, 1L)).willReturn(comment(5L, 1L));

		commentService.delete(1L, 5L);

		verify(commentMapper).delete(5L);
	}

	@Test
	void ほかの人のコメントは削除できない() {
		given(commentMapper.findById(5L, 2L)).willReturn(comment(5L, 1L));

		assertThatThrownBy(() -> commentService.delete(2L, 5L))
				.isInstanceOf(ForbiddenException.class)
				.hasMessage("このコメントは削除できません");
		verify(commentMapper, never()).delete(any());
	}

	@Test
	void 無いコメントの削除は404() {
		assertThatThrownBy(() -> commentService.delete(1L, 99L))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("コメントが見つかりません");
		verify(commentMapper, never()).delete(any());
	}

	private static CommentWithUser comment(Long id, Long userId) {
		CommentWithUser comment = new CommentWithUser();
		comment.setId(id);
		comment.setUserId(userId);
		return comment;
	}
}
