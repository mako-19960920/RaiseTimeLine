package com.raisetimeline.timeline.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.raisetimeline.post.dto.PostResponse;
import com.raisetimeline.post.repository.PostWithUser;
import com.raisetimeline.timeline.dto.TimelineResponse;
import com.raisetimeline.timeline.repository.TimelineMapper;

/**
 * タイムライン（docs/features/timeline.md）。「フォロー中」は、フォロー機能を作るときに足す。
 */
@Service
public class TimelineService {

	/** 1回に返す件数（要件定義書 3.2） */
	static final int PAGE_SIZE = 20;

	private final TimelineMapper timelineMapper;

	public TimelineService(TimelineMapper timelineMapper) {
		this.timelineMapper = timelineMapper;
	}

	/**
	 * 全体タイムライン。
	 *
	 * @param userId 見ている人（いいね済みかを調べるのに使う）
	 * @param beforeId この ID より前の投稿を返す。null なら最新から
	 */
	public TimelineResponse all(Long userId, Long beforeId) {
		// 1件多く読み、21件目があれば「続きがある」と分かる
		List<PostWithUser> rows = timelineMapper.findAll(userId, beforeId == null ? Long.MAX_VALUE : beforeId,
				PAGE_SIZE + 1);
		List<PostResponse> posts = rows.stream().limit(PAGE_SIZE).map(PostResponse::from).toList();
		return new TimelineResponse(posts, rows.size() > PAGE_SIZE);
	}
}
