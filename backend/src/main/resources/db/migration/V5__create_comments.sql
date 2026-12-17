-- comments（コメント・返信）と comment_likes（コメントへのいいね）テーブル。
-- docs/database-design.md の「2.3 comments」「2.5 comment_likes」「3. インデックス」「4. 制約」のとおりに作る

CREATE TABLE comments (
    id                BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    post_id           BIGINT       NOT NULL,
    user_id           BIGINT       NOT NULL,
    -- 返信先のコメント。NULL なら投稿へのコメント
    parent_comment_id BIGINT,
    content           VARCHAR(280) NOT NULL,
    created_at        TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMP    NOT NULL DEFAULT NOW(),
    -- 投稿・ユーザー・返信先のコメントを削除すると、コメントも削除する（返信への返信も、次々に消える）
    CONSTRAINT fk_comments_post_id FOREIGN KEY (post_id) REFERENCES posts (id) ON DELETE CASCADE,
    CONSTRAINT fk_comments_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_comments_parent_comment_id FOREIGN KEY (parent_comment_id) REFERENCES comments (id) ON DELETE CASCADE,
    -- コメントテキストは1文字以上
    CONSTRAINT chk_comments_content_length CHECK (LENGTH(content) >= 1)
);

-- 投稿のコメント一覧と、コメント数
CREATE INDEX idx_comments_post_id ON comments (post_id);
-- コメントを削除するときに、返信を探す
CREATE INDEX idx_comments_parent_comment_id ON comments (parent_comment_id);

CREATE TABLE comment_likes (
    id         BIGINT    GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    comment_id BIGINT    NOT NULL,
    user_id    BIGINT    NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    -- コメントやユーザーを削除すると、いいねも削除する
    CONSTRAINT fk_comment_likes_comment_id FOREIGN KEY (comment_id) REFERENCES comments (id) ON DELETE CASCADE,
    CONSTRAINT fk_comment_likes_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- コメントのいいね数を数える
CREATE INDEX idx_comment_likes_comment_id ON comment_likes (comment_id);

-- いいね済みかを調べる。UNIQUE なので、同じ人が同じコメントに2回いいねできない（UNIQUE(user_id, comment_id) の役目もこれで果たす）
CREATE UNIQUE INDEX idx_comment_likes_user_comment ON comment_likes (user_id, comment_id);
