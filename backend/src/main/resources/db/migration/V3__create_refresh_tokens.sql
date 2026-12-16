-- refresh_tokens（リフレッシュトークン）テーブル。docs/database-design.md の「2.7 refresh_tokens」「3. インデックス」「4. 制約」のとおりに作る

CREATE TABLE refresh_tokens (
    id         BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT      NOT NULL,
    -- トークンそのものは保存しない。SHA-256 のハッシュ（16進数で64文字）だけを入れる
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMP   NOT NULL,
    created_at TIMESTAMP   NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_refresh_tokens_token_hash UNIQUE (token_hash),
    -- ユーザーを削除すると、その人のトークンも削除する
    CONSTRAINT fk_refresh_tokens_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- 期限が切れたトークンの片付けと、ユーザーを削除したとき
CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens (user_id);
