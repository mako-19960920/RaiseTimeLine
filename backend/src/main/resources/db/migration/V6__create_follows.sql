-- follows（フォロー）テーブル。docs/database-design.md の「2.6 follows」「3. インデックス」「4. 制約」のとおりに作る

CREATE TABLE follows (
    id           BIGINT    GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- フォローする人
    follower_id  BIGINT    NOT NULL,
    -- フォローされる人
    following_id BIGINT    NOT NULL,
    created_at   TIMESTAMP NOT NULL DEFAULT NOW(),
    -- 同じ人を2回フォローできない
    CONSTRAINT uq_follows_follower_following UNIQUE (follower_id, following_id),
    -- 自分自身はフォローできない
    CONSTRAINT chk_follows_not_self CHECK (follower_id != following_id),
    -- ユーザーを削除すると、フォローも削除する
    CONSTRAINT fk_follows_follower_id FOREIGN KEY (follower_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_follows_following_id FOREIGN KEY (following_id) REFERENCES users (id) ON DELETE CASCADE
);

-- フォロー中の一覧
CREATE INDEX idx_follows_follower ON follows (follower_id);
-- フォロワーの一覧
CREATE INDEX idx_follows_following ON follows (following_id);
