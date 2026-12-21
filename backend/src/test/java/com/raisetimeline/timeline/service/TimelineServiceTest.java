package com.raisetimeline.timeline.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.raisetimeline.auth.repository.UserMapper;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.entity.User;
import com.raisetimeline.post.dto.PostResponse;
import com.raisetimeline.post.repository.PostWithUser;
import com.raisetimeline.timeline.dto.TimelineResponse;
import com.raisetimeline.timeline.repository.TimelineMapper;

/**
 * 投稿の一覧を20件ずつに分ける処理のテスト（docs/features/timeline.md）。DB を偽物（モック）に取り替えて確かめる。
 * 並び順や、だれの投稿が入るかは SQL が決めるので、本物の DB を使う TimelineApiTest・FollowApiTest で確かめる。
 */
class TimelineServiceTest {

	/** 20件ずつ返す。続きがあるかを知るために、DB からは1件多く読む */
	private static final int LIMIT = 21;

	private final TimelineMapper timelineMapper = mock(TimelineMapper.class);
	private final UserMapper userMapper = mock(UserMapper.class);
	private final TimelineService timelineService = new TimelineService(timelineMapper, userMapper);

	/** 1回分の境目。found は DB から読めた件数 */
	@ParameterizedTest
	@CsvSource({ "0, 0, false", "20, 20, false", "21, 20, true" })
	void 二十件までを返し21件目があるときだけ続きがあると伝える(int found, int returned, boolean hasMore) {
		given(timelineMapper.findAll(1L, Long.MAX_VALUE, LIMIT)).willReturn(posts(found));

		TimelineResponse response = timelineService.all(1L, null);

		assertThat(response.posts()).hasSize(returned);
		assertThat(response.hasMore()).isEqualTo(hasMore);
	}

	@Test
	void DBから読んだ順のまま前から20件を返す() {
		given(timelineMapper.findAll(1L, Long.MAX_VALUE, LIMIT)).willReturn(posts(21));

		// posts は、番号を 1000 から1つずつ減らして作る。21件目の 980 は返さない
		assertThat(timelineService.all(1L, null).posts()).extracting(PostResponse::id)
				.containsExactlyElementsOf(LongStream.range(0, 20).map(i -> 1000 - i).boxed().toList());
	}

	@Test
	void 続きを読むときは渡された番号より前を読む() {
		given(timelineMapper.findAll(1L, 981L, LIMIT)).willReturn(posts(3));

		assertThat(timelineService.all(1L, 981L).posts()).hasSize(3);
	}

	@Test
	void フォロー中タイムラインはフォロー中の投稿を読む() {
		given(timelineMapper.findFollowing(1L, Long.MAX_VALUE, LIMIT)).willReturn(posts(21));

		TimelineResponse response = timelineService.following(1L, null);

		assertThat(response.posts()).hasSize(20);
		assertThat(response.hasMore()).isTrue();
	}

	@Test
	void ユーザーの投稿一覧は見ている人とその人の番号を分けて渡す() {
		User hanako = new User();
		hanako.setId(2L);
		given(userMapper.findByUsername("hanako")).willReturn(hanako);
		given(timelineMapper.findByUserId(1L, 2L, Long.MAX_VALUE, LIMIT)).willReturn(posts(1));

		assertThat(timelineService.ofUser(1L, "hanako", null).posts()).hasSize(1);
	}

	@Test
	void いないユーザーの投稿一覧は404になり投稿を読まない() {
		assertThatThrownBy(() -> timelineService.ofUser(1L, "nobody", null))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("ユーザーが見つかりません");
		verifyNoInteractions(timelineMapper);
	}

	/** 新しい順に並んだ count 件。番号は 1000、999、998… */
	private static List<PostWithUser> posts(int count) {
		LocalDateTime now = LocalDateTime.of(2026, 12, 21, 10, 0);
		return LongStream.range(0, count).mapToObj(i -> {
			PostWithUser post = new PostWithUser();
			post.setId(1000 - i);
			post.setUserId(1L);
			post.setContent("投稿" + i);
			post.setCreatedAt(now);
			post.setUpdatedAt(now);
			return post;
		}).toList();
	}
}
