-- users（ユーザー）テーブル。docs/database-design.md の「2.1 users」「3. インデックス」「4. 制約」のとおりに作る
-- ほかのテーブル（posts・comments など）は、その機能を作るときに V2 以降で足す

CREATE TABLE users (
    id             BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email          VARCHAR(255) NOT NULL,
    password_hash  VARCHAR(255) NOT NULL,
    username       VARCHAR(30)  NOT NULL,
    display_name   VARCHAR(50)  NOT NULL,
    bio            TEXT,
    icon_image_url VARCHAR(512),
    created_at     TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMP    NOT NULL DEFAULT NOW(),
    -- ユーザー名は英数字・アンダースコアで2〜30文字
    CONSTRAINT chk_users_username_format CHECK (username ~ '^[A-Za-z0-9_]{2,30}$'),
    -- 表示名は1文字以上
    CONSTRAINT chk_users_display_name_length CHECK (LENGTH(display_name) >= 1),
    -- 自己紹介は160文字以内
    CONSTRAINT chk_users_bio_length CHECK (LENGTH(bio) <= 160)
);

-- メールアドレスとユーザー名の重複防止（大文字小文字を区別しない）。
-- 「Taro@example.com」と「taro@example.com」も同じとみなすので、ただの UNIQUE より厳しい（UNIQUE の役目もこれで果たす）
CREATE UNIQUE INDEX uq_users_email_lower ON users (LOWER(email));
CREATE UNIQUE INDEX uq_users_username_lower ON users (LOWER(username));

-- ユーザー検索
CREATE INDEX idx_users_username ON users (username);
