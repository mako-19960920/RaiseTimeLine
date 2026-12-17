package com.raisetimeline.timeline.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.raisetimeline.auth.repository.UserMapper;
import com.raisetimeline.common.exception.ResourceNotFoundException;
import com.raisetimeline.entity.User;
import com.raisetimeline.post.dto.PostResponse;
import com.raisetimeline.post.repository.PostWithUser;
import com.raisetimeline.timeline.dto.TimelineResponse;
import com.raisetimeline.timeline.repository.TimelineMapper;

/**
 * 投稿の一覧を、新しい順に少しずつ返す（docs/features/timeline.md と、profile.md の「そのユーザーの投稿一覧」）。
 * どのメソッドも、userId は見ている人（いいね済みかなどを調べるのに使う）、beforeId は「この ID より前の投稿を返す」（null なら最新から）。
 */
@Service
public class TimelineService {

	/** 1回に返す件数（要件定義書 3.2） */
	static final int PAGE_SIZE = 20;

	/** 1件多く読み、21件目があれば「続きがある」と分かる */
	private static final int LIMIT = PAGE_SIZE + 1;

	private final TimelineMapper timelineMapper;
	private final UserMapper userMapper;

	public TimelineService(TimelineMapper timelineMapper, UserMapper userMapper) {
		this.timelineMapper = timelineMapper;
		this.userMapper = userMapper;
	}

	/** 全体タイムライン */
	public TimelineResponse all(Long userId, Long beforeId) {
		return toResponse(timelineMapper.findAll(userId, orLatest(beforeId), LIMIT));
	}

	/** フォロー中タイムライン。フォローしている人の投稿と、自分の投稿 */
	public TimelineResponse following(Long userId, Long beforeId) {
		return toResponse(timelineMapper.findFollowing(userId, orLatest(beforeId), LIMIT));
	}

	/** あるユーザーの投稿一覧（プロフィール画面） */
	public TimelineResponse ofUser(Long userId, String username, Long beforeId) {
		User author = userMapper.findByUsername(username);
		if (author == null) {
			throw new ResourceNotFoundException("ユーザーが見つかりません");
		}
		return toResponse(timelineMapper.findByUserId(userId, author.getId(), orLatest(beforeId), LIMIT));
	}

	private static long orLatest(Long beforeId) {
		return beforeId == null ? Long.MAX_VALUE : beforeId;
	}

	private static TimelineResponse toResponse(List<PostWithUser> rows) {
		List<PostResponse> posts = rows.stream().limit(PAGE_SIZE).map(PostResponse::from).toList();
		return new TimelineResponse(posts, rows.size() > PAGE_SIZE);
	}
}
