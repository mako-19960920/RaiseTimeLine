# データベース設計書

## 1. ER図

```mermaid
erDiagram
    users ||--o{ posts : "投稿する"
    users ||--o{ comments : "コメントする"
    users ||--o{ likes : "いいねする"
    users ||--o{ follows : "フォローする(follower)"
    users ||--o{ follows : "フォローされる(following)"
    posts ||--o{ comments : "コメントされる"
    posts ||--o{ likes : "いいねされる"
    users ||--o{ comment_likes : "コメントにいいねする"
    users ||--o{ refresh_tokens : "ログインする"
    comments ||--o{ comment_likes : "いいねされる"
    comments |o--o{ comments : "返信される(parent_comment_id)"

    users {
        BIGINT id PK
        VARCHAR email UK
        VARCHAR password_hash
        VARCHAR username UK
        VARCHAR display_name
        TEXT bio
        VARCHAR icon_image_url
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    posts {
        BIGINT id PK
        BIGINT user_id FK
        VARCHAR content
        VARCHAR image_url
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    comments {
        BIGINT id PK
        BIGINT post_id FK
        BIGINT user_id FK
        BIGINT parent_comment_id FK
        VARCHAR content
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    likes {
        BIGINT id PK
        BIGINT post_id FK
        BIGINT user_id FK
        TIMESTAMP created_at
    }

    comment_likes {
        BIGINT id PK
        BIGINT comment_id FK
        BIGINT user_id FK
        TIMESTAMP created_at
    }

    follows {
        BIGINT id PK
        BIGINT follower_id FK
        BIGINT following_id FK
        TIMESTAMP created_at
    }

    refresh_tokens {
        BIGINT id PK
        BIGINT user_id FK
        VARCHAR token_hash UK
        TIMESTAMP expires_at
        TIMESTAMP created_at
    }
```

## 2. テーブル定義

### 2.1 users（ユーザー）

| カラム名 | 型 | 制約 | 説明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO INCREMENT | ユーザーID |
| email | VARCHAR(255) | NOT NULL, UNIQUE | メールアドレス |
| password_hash | VARCHAR(255) | NOT NULL | ハッシュ化パスワード |
| username | VARCHAR(30) | NOT NULL, UNIQUE | ユーザー名（@表示用） |
| display_name | VARCHAR(50) | NOT NULL | 表示名 |
| bio | TEXT | | 自己紹介文（最大160文字） |
| icon_image_url | VARCHAR(512) | | アイコン画像URL（S3） |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW | 作成日時 |
| updated_at | TIMESTAMP | NOT NULL, DEFAULT NOW | 更新日時 |

### 2.2 posts（投稿）

| カラム名 | 型 | 制約 | 説明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO INCREMENT | 投稿ID |
| user_id | BIGINT | NOT NULL, FK(users.id) | 投稿したユーザーID |
| content | VARCHAR(280) | NOT NULL | 投稿テキスト（最大280文字） |
| image_url | VARCHAR(512) | | 投稿画像URL（S3、1枚まで） |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW | 作成日時 |
| updated_at | TIMESTAMP | NOT NULL, DEFAULT NOW | 更新日時 |

### 2.3 comments（コメント）

| カラム名 | 型 | 制約 | 説明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO INCREMENT | コメントID |
| post_id | BIGINT | NOT NULL, FK(posts.id) | 対象投稿ID |
| user_id | BIGINT | NOT NULL, FK(users.id) | コメントしたユーザーID |
| parent_comment_id | BIGINT | FK(comments.id) | 返信先のコメントID（NULL なら投稿へのコメント） |
| content | VARCHAR(280) | NOT NULL | コメントテキスト（最大280文字） |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW | 作成日時 |
| updated_at | TIMESTAMP | NOT NULL, DEFAULT NOW | 更新日時 |

### 2.4 likes（いいね）

| カラム名 | 型 | 制約 | 説明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO INCREMENT | いいねID |
| post_id | BIGINT | NOT NULL, FK(posts.id) | 対象投稿ID |
| user_id | BIGINT | NOT NULL, FK(users.id) | いいねしたユーザーID |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW | 作成日時 |

### 2.5 comment_likes（コメントへのいいね）

| カラム名 | 型 | 制約 | 説明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO INCREMENT | コメントへのいいねID |
| comment_id | BIGINT | NOT NULL, FK(comments.id) | 対象コメントID（返信も含む） |
| user_id | BIGINT | NOT NULL, FK(users.id) | いいねしたユーザーID |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW | 作成日時 |

### 2.6 follows（フォロー）

| カラム名 | 型 | 制約 | 説明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO INCREMENT | フォローID |
| follower_id | BIGINT | NOT NULL, FK(users.id) | フォローするユーザーID |
| following_id | BIGINT | NOT NULL, FK(users.id) | フォローされるユーザーID |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW | 作成日時 |

### 2.7 refresh_tokens（リフレッシュトークン）

| カラム名 | 型 | 制約 | 説明 |
| --- | --- | --- | --- |
| id | BIGINT | PK, AUTO INCREMENT | リフレッシュトークンID |
| user_id | BIGINT | NOT NULL, FK(users.id) | ログインしたユーザーID |
| token_hash | VARCHAR(64) | NOT NULL, UNIQUE | トークンのハッシュ（SHA-256） |
| expires_at | TIMESTAMP | NOT NULL | 有効期限（発行から7日後） |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW | 作成日時 |

### 2.8 補足

- 講義の ER 図との違いは、comments.parent_comment_id、comment_likes テーブル、refresh_tokens テーブルの3つである。parent_comment_id は、コメントへの返信（返信への返信も、段数の制限なし）を表すために足した。返信も post_id を持つので、「この投稿のコメントと返信をすべて」「コメント数（返信を含む）」を post_id だけで読める。
- refresh_tokens には、トークンそのものではなくハッシュだけを入れる（DB の中身がもれても、ログインに使えないように）。1回使うか、ログアウトすると行を消す。1人が複数のブラウザでログインすると、その数だけ行ができる。期限の切れた行は、その人が次にログインするかトークンを更新したときに消す。
- email と username は、大文字と小文字を区別せずにユニークにする（`Taro` と `taro` は同じ）。username はプロフィール編集で変えられる。
- display_name は、登録したときはユーザー名と同じ値を入れる。プロフィール編集で変えられる。
- posts の updated_at が created_at より後の投稿には「編集済み」と出す。
- posts.id は投稿した順に増えるので、タイムラインは id の大きい順に並べ、続きの読み込みにも id を使う。
- comment_likes は、コメント（返信を含む）へのいいねを表す。投稿へのいいね（likes）とテーブルを分けたのは、どちらも対象の ID を NOT NULL にして、ユニーク制約（同じ人が2回いいねできない）を素直に付けるためである。
- いいね数（投稿・コメント）、コメント数、フォロー数、フォロワー数は、列として持たない。読むたびに `COUNT` で数える。数を別に保存すると、いいねを足したのに数を増やし忘れる、といったずれが起きるためである。
- 投稿とコメントの一覧は、書いた人の情報・いいね数・コメント数・いいね済みかを、1回の SQL でまとめて読む。1件ごとに SQL を送ると、件数の分だけ回数が増えて遅くなるためである（N+1 問題）。件数が増えても回数が変わらないことを、自動テスト（`SqlCountTest`）で確かめる。
- 画像そのものは S3 に置き、icon_image_url と image_url には、画像を届ける CloudFront の URL を入れる（[infrastructure.md](infrastructure.md)）。URL は `https://xxxx.cloudfront.net/posts/ランダムな名前.jpg`（アイコンは `icons/`）の形になる。環境変数 `S3_BUCKET` が無いときは、画像を PC のフォルダ（`backend/uploads/`）に置き、`/images/posts/ランダムな名前.jpg` の形の URL を入れる。
- 「A さんが B さんをフォローしている」は、follower_id = A、following_id = B の1行で表す。フォロー一覧は `follower_id = A`、フォロワー一覧は `following_id = A` で探す。

## 3. インデックス

| テーブル | インデックス名 | カラム | 用途 |
| --- | --- | --- | --- |
| posts | idx_posts_user_id | user_id | ユーザーの投稿一覧取得 |
| comments | idx_comments_post_id | post_id | 投稿のコメント一覧取得 |
| comments | idx_comments_parent_comment_id | parent_comment_id | コメント削除時に返信を探す |
| likes | idx_likes_post_id | post_id | 投稿のいいね数集計 |
| likes | idx_likes_user_post | user_id, post_id | いいね済み判定 |
| comment_likes | idx_comment_likes_comment_id | comment_id | コメントのいいね数集計 |
| comment_likes | idx_comment_likes_user_comment | user_id, comment_id | コメントのいいね済み判定 |
| follows | idx_follows_follower | follower_id | フォロー中一覧取得 |
| follows | idx_follows_following | following_id | フォロワー一覧取得 |
| refresh_tokens | idx_refresh_tokens_user_id | user_id | 期限の切れたトークンの削除 |
| users | idx_users_username | username | ユーザー検索 |
| users | uq_users_email_lower | LOWER(email) | メールアドレスの重複防止（大文字小文字を区別しない） |
| users | uq_users_username_lower | LOWER(username) | ユーザー名の重複防止（大文字小文字を区別しない） |

- タイムライン（新着順）は posts.id の大きい順に並べるので、主キーのインデックスを使う。
- ユーザー検索は username と display_name の部分一致（`LIKE '%taro%'`）なので、idx_users_username は使われず、全員を順に調べる。学習で使う人数（数百人程度）なら十分速い。遅くなったときは、部分一致に強い `pg_trgm` のインデックスを足す。

## 4. 制約

| テーブル | 制約 | 内容 |
| --- | --- | --- |
| likes | UNIQUE(user_id, post_id) | 同一ユーザーが同一投稿に複数回いいね不可 |
| comment_likes | UNIQUE(user_id, comment_id) | 同一ユーザーが同一コメントに複数回いいね不可 |
| follows | UNIQUE(follower_id, following_id) | 同一ユーザーへの重複フォロー不可 |
| follows | CHECK(follower_id != following_id) | 自分自身のフォロー不可 |
| refresh_tokens | UNIQUE(token_hash) | 同じトークンは重複不可 |
| users | CHECK(username ~ '^[A-Za-z0-9_]{2,30}$') | ユーザー名は英数字・アンダースコアで2〜30文字 |
| users | CHECK(LENGTH(display_name) >= 1) | 表示名は1文字以上 |
| users | CHECK(LENGTH(bio) <= 160) | 自己紹介は160文字以内 |
| posts | CHECK(LENGTH(content) >= 1) | 投稿テキストは1文字以上 |
| comments | CHECK(LENGTH(content) >= 1) | コメントテキストは1文字以上 |
| posts | FK(user_id) ON DELETE CASCADE | ユーザー削除時に投稿も削除 |
| comments | FK(post_id) ON DELETE CASCADE | 投稿削除時にコメントも削除 |
| comments | FK(user_id) ON DELETE CASCADE | ユーザー削除時にコメントも削除 |
| comments | FK(parent_comment_id) ON DELETE CASCADE | コメント削除時に返信も削除 |
| likes | FK(post_id) ON DELETE CASCADE | 投稿削除時にいいねも削除 |
| likes | FK(user_id) ON DELETE CASCADE | ユーザー削除時にいいねも削除 |
| comment_likes | FK(comment_id) ON DELETE CASCADE | コメント削除時にいいねも削除 |
| comment_likes | FK(user_id) ON DELETE CASCADE | ユーザー削除時にいいねも削除 |
| follows | FK(follower_id) ON DELETE CASCADE | ユーザー削除時にフォローも削除 |
| follows | FK(following_id) ON DELETE CASCADE | ユーザー削除時にフォローも削除 |
| refresh_tokens | FK(user_id) ON DELETE CASCADE | ユーザー削除時にリフレッシュトークンも削除 |
