-- パフォーマンステスト用のデータを作る。run-perf.ps1 が、専用の DB（raisetimeline_perf）に対して流す
-- 量：ユーザー1,000人、投稿5万件、コメント10万件、いいね20万件（投稿18万・コメント2万）、フォロー約2万件
-- 計算で決まる値だけでなく random() も使うが、setseed で乱数の種を固定するので、毎回同じデータになる
\set ON_ERROR_STOP on

-- 開発用の DB で間違って流したときは、何も変えずにここで止まる
DO $$
BEGIN
    IF current_database() <> 'raisetimeline_perf' THEN
        RAISE EXCEPTION '専用の DB（raisetimeline_perf）ではないので、止めました：%', current_database();
    END IF;
END $$;

-- テスト用のパスワードは、run-perf.ps1 が毎回ランダムに作り、環境変数で渡す（このファイルには書かない）
\getenv password PERF_PASSWORD

BEGIN;
SELECT setseed(0.42) \g /dev/null

TRUNCATE users, posts, comments, likes, comment_likes, follows, refresh_tokens RESTART IDENTITY CASCADE;

-- BCrypt のハッシュを SQL で作るための拡張機能。1回だけ計算し、全員に同じものを使う（1,000回計算すると時間がかかるため）
CREATE EXTENSION IF NOT EXISTS pgcrypto;

INSERT INTO users (email, password_hash, username, display_name, bio, created_at)
SELECT 'perf_user_' || lpad(g::text, 4, '0') || '@example.com', h.hash, 'perf_user_' || lpad(g::text, 4, '0'),
       'テスト利用者' || g, 'パフォーマンステスト用のユーザーです', NOW() - INTERVAL '90 days'
FROM generate_series(1, 1000) g
CROSS JOIN (SELECT crypt(:'password', gen_salt('bf', 10)) AS hash) h
ORDER BY g;

-- 投稿：2分おきに1件ずつ。番号の小さいユーザーほど、たくさん投稿する。画像は使わない（S3 を呼ばないため）
INSERT INTO posts (user_id, content, created_at, updated_at)
SELECT 1 + floor(1000 * power(random(), 1.5))::int,
       left('投稿' || g || '：' || repeat('今日の学習の記録です。', 1 + (g % 25)), 280),
       NOW() - (50001 - g) * INTERVAL '2 minutes', NOW() - (50001 - g) * INTERVAL '2 minutes'
FROM generate_series(1, 50000) g
ORDER BY g;

-- コメント：コメントとその返信の2件を1組にして、5万組。新しい10件の投稿は「人気の投稿」で、100組（200件）ずつ付ける
INSERT INTO comments (id, post_id, user_id, parent_comment_id, content, created_at, updated_at)
OVERRIDING SYSTEM VALUE
SELECT 2 * g - 1 + r, t.post_id, 1 + ((g * 17 + r * 101) % 1000),
       CASE WHEN r = 1 THEN 2 * g - 1 END,
       CASE WHEN r = 1 THEN '返信です' ELSE 'コメントです' END || g, NOW() - INTERVAL '1 minute', NOW() - INTERVAL '1 minute'
FROM (
    SELECT g, CASE WHEN g > 49000 THEN 49991 + (g % 10) ELSE 1 + floor(49990 * random())::int END AS post_id
    FROM generate_series(1, 50000) g
) t
CROSS JOIN generate_series(0, 1) r
ORDER BY 1;
SELECT setval(pg_get_serial_sequence('comments', 'id'), 100000) \g /dev/null

-- 投稿へのいいね：人気の10件に500人ずつ、そのほかの43,750件に4人ずつ
INSERT INTO likes (post_id, user_id)
SELECT p, u FROM generate_series(49991, 50000) p CROSS JOIN generate_series(1, 500) u
UNION ALL
SELECT p, 1 + ((p * 7919 + k * 251) % 1000) FROM generate_series(6241, 49990) p CROSS JOIN generate_series(0, 3) k;

-- コメントへのいいね：人気の投稿のコメント2,000件に5人ずつ、そのほかの1万件に1人ずつ
INSERT INTO comment_likes (comment_id, user_id)
SELECT c, 1 + ((c + k * 199) % 1000) FROM generate_series(98001, 100000) c CROSS JOIN generate_series(0, 4) k
UNION ALL
SELECT c, 1 + (c % 1000) FROM generate_series(1, 10000) c;

-- フォロー：1人が10〜30人をフォローする。1〜3番のユーザーは、300人以上からフォローされる「人気の人」
INSERT INTO follows (follower_id, following_id)
SELECT f, 1 + ((f - 1 + k * 37) % 1000)
FROM generate_series(1, 1000) f CROSS JOIN LATERAL generate_series(1, 10 + (f * 7) % 20) k
UNION ALL
SELECT f, 1 + (f % 3) FROM generate_series(4, 1000) f
ON CONFLICT DO NOTHING;

-- 決めた量になっているかを確かめる。違えば、すべて取り消して止まる
DO $$
BEGIN
    IF (SELECT COUNT(*) FROM users) <> 1000 OR (SELECT COUNT(*) FROM posts) <> 50000
       OR (SELECT COUNT(*) FROM comments) <> 100000
       OR (SELECT COUNT(*) FROM likes) + (SELECT COUNT(*) FROM comment_likes) <> 200000
       OR EXISTS (SELECT 1 FROM follows GROUP BY follower_id HAVING COUNT(*) NOT BETWEEN 10 AND 30)
       OR (SELECT COUNT(DISTINCT follower_id) FROM follows) <> 1000 THEN
        RAISE EXCEPTION 'テスト用データの件数が、決めた量と違います';
    END IF;
END $$;
COMMIT;

-- 件数や値のかたよりを PostgreSQL に調べさせ、本番と同じように、よい読み方（インデックスを使うかなど）を選ばせる
ANALYZE;
SELECT 'ユーザー ' || (SELECT COUNT(*) FROM users) || '、投稿 ' || (SELECT COUNT(*) FROM posts)
    || '、コメント ' || (SELECT COUNT(*) FROM comments)
    || '、いいね ' || (SELECT COUNT(*) FROM likes) + (SELECT COUNT(*) FROM comment_likes)
    || '、フォロー ' || (SELECT COUNT(*) FROM follows);
