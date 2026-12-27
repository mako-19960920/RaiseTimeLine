// API のテスト。run-perf.ps1 から動かす（直接は動かさない）
// smoke：1人で全部の API を数回呼び、テストの仕組みと API が正しく動くかを確かめる。速さの合否は付けない
import { fail, sleep } from 'k6';

import * as api from './lib/api.js';
import { buildSummary, reportThresholds } from './lib/report.js';

const ITERATIONS = 3;

export const options = {
  scenarios: {
    smoke: { executor: 'per-vu-iterations', vus: 1, iterations: ITERATIONS, maxDuration: '1m' },
  },
  thresholds: reportThresholds(),
  summaryTrendStats: ['med', 'max'],
};

export default function () {
  const token = api.login(10);
  if (!token) fail('ログインできないので、残りの API を呼べません');

  // 見る
  const first = api.timeline(token, 'all');
  if (!first) fail('タイムラインが読めないので、残りの API を呼べません');
  api.timeline(token, 'all', first.posts[first.posts.length - 1].id);
  api.timeline(token, 'following');
  api.newCount(token, 'all', first.posts[0].createdAt);
  api.newCount(token, 'following', first.posts[0].createdAt);

  // コメントが一番多い投稿（人気の投稿）で、詳細とコメント一覧を読む
  const post = first.posts.reduce((a, b) => (b.commentCount > a.commentCount ? b : a));
  api.postDetail(token, post.id);
  api.commentList(token, post.id);

  const popular = api.usernameOf(1);
  api.profile(token, popular);
  api.userPosts(token, popular);
  api.followList(token, popular, 'following');
  api.followList(token, popular, 'followers');
  api.searchUsers(token, 'user_00');
  const users = api.recommended(token);

  // 書き込む
  const created = api.createPost(token, `パフォーマンステストの投稿 ${__ITER + 1}`);
  if (created) {
    api.createComment(token, created.id, 'パフォーマンステストのコメント');
    api.setLike(token, created.id, true);
    api.setLike(token, created.id, false);
  }
  // おすすめに出るのは、まだフォローしていない人なので、フォローしてから元に戻す
  if (users) {
    api.setFollow(token, users[0].username, true);
    api.setFollow(token, users[0].username, false);
  }
  sleep(1);
}

export function handleSummary(data) {
  return buildSummary(data, {
    title: 'パフォーマンステスト（smoke：動作確認）',
    conditions: [
      `1人で、すべての API を${ITERATIONS}周呼ぶ`,
      'データ：ユーザー1,000人、投稿5万件、コメント10万件、いいね20万件、フォロー約2万件',
    ],
    note: 'smoke は、API が期待したステータスと中身を返すかだけを判定します。1人で数回呼んだだけなので、時間は参考です。',
  });
}
