-- likes（投稿へのいいね）テーブル。docs/database-design.md の「2.4 likes」「3. インデックス」「4. 制約」のとおりに作る

CREATE TABLE likes (
    id         BIGINT    GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    post_id    BIGINT    NOT NULL,
    user_id    BIGINT    NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    -- 投稿やユーザーを削除すると、いいねも削除する
    CONSTRAINT fk_likes_post_id FOREIGN KEY (post_id) REFERENCES posts (id) ON DELETE CASCADE,
    CONSTRAINT fk_likes_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- 投稿のいいね数を数える
CREATE INDEX idx_likes_post_id ON likes (post_id);

-- いいね済みかを調べる。UNIQUE なので、同じ人が同じ投稿に2回いいねできない（UNIQUE(user_id, post_id) の役目もこれで果たす）
CREATE UNIQUE INDEX idx_likes_user_post ON likes (user_id, post_id);
