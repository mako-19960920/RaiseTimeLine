-- posts（投稿）テーブル。docs/database-design.md の「2.2 posts」「3. インデックス」「4. 制約」のとおりに作る

CREATE TABLE posts (
    id         BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT       NOT NULL,
    content    VARCHAR(280) NOT NULL,
    image_url  VARCHAR(512),
    created_at TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP    NOT NULL DEFAULT NOW(),
    -- ユーザーを削除すると、その人の投稿も削除する
    CONSTRAINT fk_posts_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    -- 投稿テキストは1文字以上
    CONSTRAINT chk_posts_content_length CHECK (LENGTH(content) >= 1)
);

-- ユーザーの投稿一覧
CREATE INDEX idx_posts_user_id ON posts (user_id);
