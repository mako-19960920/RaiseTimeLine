package com.raisetimeline.follow.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.raisetimeline.auth.repository.UserMapper;
import com.raisetimeline.common.dto.UserCardResponse;
import com.raisetimeline.common.exception.BadRequestException;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.entity.User;
import com.raisetimeline.follow.dto.FollowListResponse;
import com.raisetimeline.follow.dto.FollowResponse;
import com.raisetimeline.follow.repository.FollowMapper;
import com.raisetimeline.follow.repository.FollowRow;

/**
 * フォロー・フォロー解除と、その一覧（docs/features/profile.md の 2.3〜2.5）。
 * いいねと同じく、2回続けてフォローしても、フォローしていない人を解除しても、エラーにはせず、今の状態を返す。
 */
@Service
public class FollowService {

	static final String USER_NOT_FOUND = "ユーザーが見つかりません";
	static final String CANNOT_FOLLOW_SELF = "自分自身はフォローできません";

	/** 一覧で1回に返す人数 */
	static final int PAGE_SIZE = 20;

	/** 1人多く読み、21人目がいれば「続きがある」と分かる */
	private static final int LIMIT = PAGE_SIZE + 1;

	private final FollowMapper followMapper;
	private final UserMapper userMapper;

	public FollowService(FollowMapper followMapper, UserMapper userMapper) {
		this.followMapper = followMapper;
		this.userMapper = userMapper;
	}

	/** フォローする */
	public FollowResponse follow(Long userId, String username) {
		User target = find(username);
		if (target.getId().equals(userId)) {
			throw new BadRequestException(CANNOT_FOLLOW_SELF);
		}
		try {
			followMapper.insert(userId, target.getId());
		} catch (DataIntegrityViolationException e) {
			// 上で確かめたあと、このユーザーがいなくなったとき（外部キーの制約で止まる）
			throw new ResourceNotFoundException(USER_NOT_FOUND);
		}
		return new FollowResponse(true, followMapper.countFollowers(target.getId()));
	}

	/** フォローを解除する */
	public FollowResponse unfollow(Long userId, String username) {
		User target = find(username);
		followMapper.delete(userId, target.getId());
		return new FollowResponse(false, followMapper.countFollowers(target.getId()));
	}

	/** フォロー一覧。beforeId は「このフォローの番号より前を返す」（null なら最新から） */
	public FollowListResponse following(String username, Long beforeId) {
		return toResponse(followMapper.findFollowing(find(username).getId(), orLatest(beforeId), LIMIT));
	}

	/** フォロワー一覧。beforeId はフォロー一覧と同じ */
	public FollowListResponse followers(String username, Long beforeId) {
		return toResponse(followMapper.findFollowers(find(username).getId(), orLatest(beforeId), LIMIT));
	}

	private static long orLatest(Long beforeId) {
		return beforeId == null ? Long.MAX_VALUE : beforeId;
	}

	private static FollowListResponse toResponse(List<FollowRow> rows) {
		List<UserCardResponse> users = rows.stream().limit(PAGE_SIZE).map(UserCardResponse::from).toList();
		Long nextBeforeId = rows.size() > PAGE_SIZE ? rows.get(PAGE_SIZE - 1).getFollowId() : null;
		return new FollowListResponse(users, nextBeforeId);
	}

	private User find(String username) {
		User user = userMapper.findByUsername(username);
		if (user == null) {
			throw new ResourceNotFoundException(USER_NOT_FOUND);
		}
		return user;
	}
}
