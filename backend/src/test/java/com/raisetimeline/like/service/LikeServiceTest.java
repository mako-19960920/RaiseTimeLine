package com.raisetimeline.like.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import com.raisetimeline.comment.repository.CommentMapper;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.like.dto.LikeResponse;
import com.raisetimeline.like.repository.LikeMapper;
import com.raisetimeline.post.repository.PostMapper;

/**
 * いいね・いいね取消の処理のテスト（docs/features/like.md）。DB を偽物（モック）に取り替えて確かめる。
 * 投稿 10 とコメント 20 がある。2回続けて押しても1件だけになることは、SQL が決めるので PostLikeApiTest で確かめる。
 */
class LikeServiceTest {

	private final LikeMapper likeMapper = mock(LikeMapper.class);
	private final PostMapper postMapper = mock(PostMapper.class);
	private final CommentMapper commentMapper = mock(CommentMapper.class);
	private final LikeService likeService = new LikeService(likeMapper, postMapper, commentMapper);

	@BeforeEach
	void setUp() {
		given(postMapper.existsById(10L)).willReturn(true);
		given(commentMapper.existsById(20L)).willReturn(true);
	}

	// ---------- 投稿 ----------

	@Test
	void 投稿にいいねするといいね済みといいね数を返す() {
		given(likeMapper.countPostLikes(10L)).willReturn(3);

		assertThat(likeService.likePost(1L, 10L)).isEqualTo(new LikeResponse(3, true));
		verify(likeMapper).insertPostLike(10L, 1L);
	}

	@Test
	void 投稿のいいねを取り消すといいねしていない状態といいね数を返す() {
		given(likeMapper.countPostLikes(10L)).willReturn(2);

		assertThat(likeService.unlikePost(1L, 10L)).isEqualTo(new LikeResponse(2, false));
		verify(likeMapper).deletePostLike(10L, 1L);
	}

	@Test
	void 無い投稿にはいいねも取り消しもできない() {
		assertThatThrownBy(() -> likeService.likePost(1L, 99L))
				.isInstanceOf(ResourceNotFoundException.class).hasMessage("投稿が見つかりません");
		assertThatThrownBy(() -> likeService.unlikePost(1L, 99L))
				.isInstanceOf(ResourceNotFoundException.class).hasMessage("投稿が見つかりません");
		verifyNoInteractions(likeMapper);
	}

	@Test
	void いいねする瞬間に投稿が削除されたら404() {
		willThrow(new DataIntegrityViolationException("fk_likes_post_id")).given(likeMapper).insertPostLike(10L, 1L);

		assertThatThrownBy(() -> likeService.likePost(1L, 10L))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("投稿が見つかりません");
	}

	// ---------- コメント ----------

	@Test
	void コメントにいいねするといいね済みといいね数を返す() {
		given(likeMapper.countCommentLikes(20L)).willReturn(3);

		assertThat(likeService.likeComment(1L, 20L)).isEqualTo(new LikeResponse(3, true));
		verify(likeMapper).insertCommentLike(20L, 1L);
	}

	@Test
	void コメントのいいねを取り消すといいねしていない状態といいね数を返す() {
		given(likeMapper.countCommentLikes(20L)).willReturn(2);

		assertThat(likeService.unlikeComment(1L, 20L)).isEqualTo(new LikeResponse(2, false));
		verify(likeMapper).deleteCommentLike(20L, 1L);
	}

	@Test
	void 無いコメントにはいいねも取り消しもできない() {
		assertThatThrownBy(() -> likeService.likeComment(1L, 99L))
				.isInstanceOf(ResourceNotFoundException.class).hasMessage("コメントが見つかりません");
		assertThatThrownBy(() -> likeService.unlikeComment(1L, 99L))
				.isInstanceOf(ResourceNotFoundException.class).hasMessage("コメントが見つかりません");
		verifyNoInteractions(likeMapper);
	}

	@Test
	void いいねする瞬間にコメントが削除されたら404() {
		willThrow(new DataIntegrityViolationException("fk_comment_likes_comment_id")).given(likeMapper)
				.insertCommentLike(20L, 1L);

		assertThatThrownBy(() -> likeService.likeComment(1L, 20L))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("コメントが見つかりません");
	}
}
