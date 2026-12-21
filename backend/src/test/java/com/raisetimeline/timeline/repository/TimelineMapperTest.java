package com.raisetimeline.timeline.repository;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.raisetimeline.TestUsers;
import com.raisetimeline.TestcontainersConfiguration;
import com.raisetimeline.entity.User;
import com.raisetimeline.post.repository.PostWithUser;

/**
 * タイムラインの SQL（TimelineMapper.xml）のテスト。
 * SQL が正しいかはモックでは分からないので、使い捨ての本物の PostgreSQL（Testcontainers）で動かし、Mapper を直接呼んで確かめる。
 * テストごとに、@Transactional が、入れたデータを元に戻す。
 */
@SpringBootTest
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
@Transactional
class TimelineMapperTest {

	/** beforeId に渡すと、最新から読む */
	private static final long LATEST = Long.MAX_VALUE;

	@Autowired
	private TimelineMapper timelineMapper;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TestUsers testUsers;

	private User taro;
	private User hanako;
	private User jiro;

	@BeforeEach
	void setUp() {
		taro = testUsers.create("taro");
		hanako = testUsers.create("hanako");
		jiro = testUsers.create("jiro");
	}

	@Test
	void 全員の投稿をbeforeIdより前だけ新しい順にlimit件まで読む() {
		insertPost(taro, "1番目");
		insertPost(hanako, "2番目");
		insertPost(jiro, "3番目");
		long fourth = insertPost(taro, "4番目");

		assertThat(timelineMapper.findAll(taro.getId(), LATEST, 10)).extracting(PostWithUser::getContent)
				.containsExactly("4番目", "3番目", "2番目", "1番目");
		// 4番目そのものは入らない
		assertThat(timelineMapper.findAll(taro.getId(), fourth, 2)).extracting(PostWithUser::getContent)
				.containsExactly("3番目", "2番目");
	}

	@Test
	void 投稿した人の情報といいね数とコメント数と自分がいいね済みかを一緒に読む() {
		long postId = insertPost(hanako, "こんにちは");
		like(postId, taro);
		like(postId, jiro);
		long commentId = insertComment(postId, null);
		insertComment(postId, commentId);
		insertPost(hanako, "反応の無い投稿");

		PostWithUser post = timelineMapper.findAll(taro.getId(), LATEST, 10).get(1);

		assertThat(post.getId()).isEqualTo(postId);
		assertThat(post.getUserId()).isEqualTo(hanako.getId());
		assertThat(post.getUsername()).isEqualTo("hanako");
		assertThat(post.getDisplayName()).isEqualTo("hanakoさん");
		assertThat(post.getLikeCount()).isEqualTo(2);
		// 返信も数える
		assertThat(post.getCommentCount()).isEqualTo(2);
		assertThat(post.isLiked()).isTrue();
		// いいねしていない人が見ると、数は同じで、いいね済みにはならない
		PostWithUser seenByHanako = timelineMapper.findAll(hanako.getId(), LATEST, 10).get(1);
		assertThat(seenByHanako.getLikeCount()).isEqualTo(2);
		assertThat(seenByHanako.isLiked()).isFalse();
	}

	@Test
	void フォロー中はフォローしている人と自分の投稿だけを読む() {
		insertPost(hanako, "花子");
		insertPost(jiro, "次郎");
		insertPost(taro, "太郎");
		follow(taro, hanako);
		// 相手からフォローされているだけでは、入らない
		follow(jiro, taro);

		assertThat(timelineMapper.findFollowing(taro.getId(), LATEST, 10)).extracting(PostWithUser::getContent)
				.containsExactly("太郎", "花子");
	}

	@Test
	void フォロー中もbeforeIdより前だけをlimit件まで読む() {
		follow(taro, hanako);
		insertPost(hanako, "花子1");
		insertPost(taro, "太郎1");
		insertPost(hanako, "花子2");
		long beforeId = insertPost(taro, "太郎2");
		insertPost(hanako, "花子3");

		assertThat(timelineMapper.findFollowing(taro.getId(), beforeId, 2)).extracting(PostWithUser::getContent)
				.containsExactly("花子2", "太郎1");
	}

	@Test
	void ユーザーの投稿一覧はその人の投稿だけをbeforeIdより前からlimit件まで読む() {
		insertPost(hanako, "花子1");
		insertPost(hanako, "花子2");
		insertPost(taro, "太郎");
		insertPost(hanako, "花子3");
		long beforeId = insertPost(hanako, "花子4");

		assertThat(timelineMapper.findByUserId(taro.getId(), hanako.getId(), beforeId, 2))
				.extracting(PostWithUser::getContent)
				.containsExactly("花子3", "花子2");
	}

	// ---------- 手伝い ----------

	private long insertPost(User user, String content) {
		return jdbc.queryForObject("INSERT INTO posts (user_id, content) VALUES (?, ?) RETURNING id", Long.class,
				user.getId(), content);
	}

	/** 次郎のコメントを足す。parentId があれば、そのコメントへの返信にする */
	private long insertComment(long postId, Long parentId) {
		return jdbc.queryForObject("""
				INSERT INTO comments (post_id, user_id, parent_comment_id, content)
				VALUES (?, ?, ?, 'コメント') RETURNING id""", Long.class, postId, jiro.getId(), parentId);
	}

	private void like(long postId, User user) {
		jdbc.update("INSERT INTO likes (post_id, user_id) VALUES (?, ?)", postId, user.getId());
	}

	private void follow(User follower, User following) {
		jdbc.update("INSERT INTO follows (follower_id, following_id) VALUES (?, ?)", follower.getId(),
				following.getId());
	}
}
