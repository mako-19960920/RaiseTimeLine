package com.raisetimeline.follow.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import java.util.stream.LongStream;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import com.raisetimeline.auth.repository.UserMapper;
import com.raisetimeline.common.exception.BadRequestException;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.entity.User;
import com.raisetimeline.follow.dto.FollowListResponse;
import com.raisetimeline.follow.dto.FollowResponse;
import com.raisetimeline.follow.repository.FollowMapper;
import com.raisetimeline.follow.repository.FollowRow;

/**
 * フォローと、その一覧の処理のテスト（docs/features/profile.md の 2.3〜2.5）。DB を偽物（モック）に取り替えて確かめる。
 * 見ている人（taro）の ID は 1、相手（hanako）の ID は 2。
 */
class FollowServiceTest {

	/** 一覧は20人ずつ返す。続きがあるかを知るために、DB からは1人多く読む */
	private static final int LIMIT = 21;

	private final FollowMapper followMapper = mock(FollowMapper.class);
	private final UserMapper userMapper = mock(UserMapper.class);
	private final FollowService followService = new FollowService(followMapper, userMapper);

	@BeforeEach
	void setUp() {
		given(userMapper.findByUsername("taro")).willReturn(user(1L, "taro"));
		given(userMapper.findByUsername("hanako")).willReturn(user(2L, "hanako"));
	}

	// ---------- フォロー・解除 ----------

	@Test
	void フォローするとフォロー中とフォロワー数を返す() {
		given(followMapper.countFollowers(2L)).willReturn(5);

		assertThat(followService.follow(1L, "hanako")).isEqualTo(new FollowResponse(true, 5));
		verify(followMapper).insert(1L, 2L);
	}

	@Test
	void 自分自身をフォローしようとするとエラーになり保存しない() {
		assertThatThrownBy(() -> followService.follow(1L, "taro"))
				.isInstanceOf(BadRequestException.class)
				.hasMessage("自分自身はフォローできません");
		verify(followMapper, never()).insert(any(), any());
	}

	@Test
	void フォローする瞬間に相手がいなくなったら404() {
		willThrow(new DataIntegrityViolationException("fk_follows_following_id")).given(followMapper).insert(1L, 2L);

		assertThatThrownBy(() -> followService.follow(1L, "hanako"))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("ユーザーが見つかりません");
	}

	@Test
	void 解除するとフォローしていない状態とフォロワー数を返す() {
		given(followMapper.countFollowers(2L)).willReturn(4);

		assertThat(followService.unfollow(1L, "hanako")).isEqualTo(new FollowResponse(false, 4));
		verify(followMapper).delete(1L, 2L);
	}

	@Test
	void いないユーザーならどの処理も404になりフォローを読み書きしない() {
		assertNotFound(() -> followService.follow(1L, "nobody"));
		assertNotFound(() -> followService.unfollow(1L, "nobody"));
		assertNotFound(() -> followService.following("nobody", null));
		assertNotFound(() -> followService.followers("nobody", null));
		verifyNoInteractions(followMapper);
	}

	// ---------- 一覧 ----------

	@Test
	void ちょうど20人なら続きは無い() {
		given(followMapper.findFollowing(1L, Long.MAX_VALUE, LIMIT)).willReturn(rows(20));

		FollowListResponse response = followService.following("taro", null);

		assertThat(response.users()).hasSize(20);
		assertThat(response.nextBeforeId()).isNull();
	}

	@Test
	void 二十一人いれば20人だけ返し最後の人のフォローの番号を続きの目印にする() {
		given(followMapper.findFollowing(1L, Long.MAX_VALUE, LIMIT)).willReturn(rows(21));

		FollowListResponse response = followService.following("taro", null);

		assertThat(response.users()).hasSize(20);
		// rows は、フォローの番号を 1000 から1つずつ減らして作る。20人目は 981（ユーザーの番号ではない）
		assertThat(response.nextBeforeId()).isEqualTo(981L);
	}

	@Test
	void フォロワー一覧も21人いれば20人だけ返す() {
		given(followMapper.findFollowers(1L, Long.MAX_VALUE, LIMIT)).willReturn(rows(21));

		FollowListResponse response = followService.followers("taro", null);

		assertThat(response.users()).hasSize(20);
		assertThat(response.nextBeforeId()).isEqualTo(981L);
	}

	@Test
	void 続きを読むときは渡された番号より前を読む() {
		given(followMapper.findFollowing(1L, 981L, LIMIT)).willReturn(rows(1));
		given(followMapper.findFollowers(1L, 981L, LIMIT)).willReturn(rows(2));

		assertThat(followService.following("taro", 981L).users()).hasSize(1);
		assertThat(followService.followers("taro", 981L).users()).hasSize(2);
	}

	// ---------- 手伝い ----------

	private static void assertNotFound(ThrowingCallable action) {
		assertThatThrownBy(action)
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("ユーザーが見つかりません");
	}

	private static User user(Long id, String username) {
		User user = new User();
		user.setId(id);
		user.setUsername(username);
		return user;
	}

	/** 新しい順に並んだ count 人。フォローの番号は 1000、999、998… */
	private static List<FollowRow> rows(int count) {
		return LongStream.range(0, count).mapToObj(i -> {
			FollowRow row = new FollowRow();
			row.setId(i + 1);
			row.setUsername("user" + i);
			row.setFollowId(1000 - i);
			return row;
		}).toList();
	}
}
