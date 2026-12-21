package com.raisetimeline.follow.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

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

/**
 * フォローの SQL（FollowMapper.xml）のテスト。
 * 使い捨ての本物の PostgreSQL（Testcontainers）で動かし、Mapper を直接呼んで確かめる。
 * フォローには向きがあるので、「している」と「されている」を取り違えていないかも見る。
 */
@SpringBootTest
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
@Transactional
class FollowMapperTest {

	/** beforeId に渡すと、最新から読む */
	private static final long LATEST = Long.MAX_VALUE;

	@Autowired
	private FollowMapper followMapper;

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
	void 同じ人を2回フォローしてもエラーにならず1件だけ入る() {
		follow(taro, hanako);
		follow(taro, hanako);

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM follows", Integer.class)).isEqualTo(1);
	}

	@Test
	void 解除すると指定した向きのフォローだけが消える() {
		follow(taro, hanako);
		follow(hanako, taro);
		follow(taro, jiro);

		followMapper.delete(taro.getId(), hanako.getId());

		assertThat(following(taro)).containsExactly("jiro");
		assertThat(following(hanako)).containsExactly("taro");
	}

	@Test
	void フォローしていない人を解除してもエラーにならない() {
		follow(taro, hanako);

		followMapper.delete(taro.getId(), jiro.getId());

		assertThat(following(taro)).containsExactly("hanako");
	}

	@Test
	void フォロワー数はフォローされている数だけを数える() {
		follow(taro, hanako);
		follow(jiro, hanako);
		follow(hanako, taro);

		assertThat(followMapper.countFollowers(hanako.getId())).isEqualTo(2);
		assertThat(followMapper.countFollowers(taro.getId())).isEqualTo(1);
		assertThat(followMapper.countFollowers(jiro.getId())).isZero();
	}

	@Test
	void フォロー一覧とフォロワー一覧は向きを分けて新しい順に読む() {
		follow(taro, hanako);
		follow(taro, jiro);
		follow(jiro, hanako);

		assertThat(following(taro)).containsExactly("jiro", "hanako");
		assertThat(followers(hanako)).containsExactly("jiro", "taro");
		assertThat(following(hanako)).isEmpty();
		assertThat(followers(taro)).isEmpty();
	}

	@Test
	void 一覧にはフォローの番号と相手の情報が入る() {
		jdbc.update("UPDATE users SET bio = 'はじめまして', icon_image_url = '/images/icons/a.jpg' WHERE id = ?",
				hanako.getId());
		follow(taro, hanako);
		Long followId = jdbc.queryForObject("SELECT id FROM follows", Long.class);

		FollowRow row = followMapper.findFollowing(taro.getId(), LATEST, 10).getFirst();

		// 番号は2種類ある。followId はフォローの番号、id はユーザーの番号
		assertThat(row.getFollowId()).isEqualTo(followId);
		assertThat(row.getId()).isEqualTo(hanako.getId());
		assertThat(row.getUsername()).isEqualTo("hanako");
		assertThat(row.getDisplayName()).isEqualTo("hanakoさん");
		assertThat(row.getBio()).isEqualTo("はじめまして");
		assertThat(row.getIconImageUrl()).isEqualTo("/images/icons/a.jpg");
	}

	@Test
	void どちらの一覧も渡した番号より前だけをlimit人まで読む() {
		User saburo = testUsers.create("saburo");
		for (User other : List.of(hanako, jiro, saburo)) {
			follow(taro, other);
			follow(other, taro);
		}

		long lastFollowing = followMapper.findFollowing(taro.getId(), LATEST, 1).getFirst().getFollowId();
		assertThat(followMapper.findFollowing(taro.getId(), lastFollowing, 1)).extracting(User::getUsername)
				.containsExactly("jiro");

		long lastFollower = followMapper.findFollowers(taro.getId(), LATEST, 1).getFirst().getFollowId();
		assertThat(followMapper.findFollowers(taro.getId(), lastFollower, 1)).extracting(User::getUsername)
				.containsExactly("jiro");
	}

	// ---------- 手伝い ----------

	private void follow(User follower, User following) {
		followMapper.insert(follower.getId(), following.getId());
	}

	private List<String> following(User user) {
		return followMapper.findFollowing(user.getId(), LATEST, 10).stream().map(User::getUsername).toList();
	}

	private List<String> followers(User user) {
		return followMapper.findFollowers(user.getId(), LATEST, 10).stream().map(User::getUsername).toList();
	}
}
