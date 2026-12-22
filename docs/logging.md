# ログ設計書

バックエンド（Spring Boot）が出すログの決まりをまとめた文書。障害が起きたときに、ログから「いつ・だれの・どのリクエストで・何が起きたか」をたどれるようにする。監視と障害対応の決まりは、[運用監視設計書](monitoring.md) に書く。

> **今の状態**：ログの形（JSON と文字）、環境ごとの切り替え、例外の文からもらさない設定、リクエストの追跡と認証のログ、投稿・コメント・いいね・フォロー・プロフィールのログは、すべて作った（「10. 出すログの一覧」の「状態」がすべて「今ある」）。

## 1. 目的

| 目的 | 内容 |
| --- | --- |
| 障害の原因を調べる | エラーが起きたリクエストを、トレース ID で最初から最後までたどれるようにする |
| 利用者の問い合わせに答える | 「さっきエラーが出た」と言われたときに、応答のヘッダー `X-Request-Id` から、そのリクエストのログを探せるようにする |
| 監視の元にする | リクエスト数・エラー率・処理時間（RED 指標）と、登録・投稿などの数を、ログから数えられるようにする |
| 安全に残す | パスワード・トークン・個人情報をログに出さない |

## 2. 範囲

| 対象にするもの | 対象にしないもの |
| --- | --- |
| バックエンド（`backend/`）が標準出力に出すログ | 画面（`frontend/`）のログ（ブラウザで動くので、集める仕組みが別に要る） |
| ログの形・項目・レベル・出す場所の決まり | Datadog・CloudWatch・APM などの道具の導入、メトリクスの収集、アラートの通知、ダッシュボード |

## 3. 出力先と形式

### 3.1 出力先

ログは **標準出力だけ** に出し、アプリはファイルに書かない。ファイルへの保存や送り先は、動かす環境の側で決める。

| 環境 | ログを受け取るもの | 見る方法 |
| --- | --- | --- |
| 開発（PC） | 起動スクリプト（`start-servers` スキル）が、`logs/<日時>-backend.log` に書く | ファイルを開く |
| 本番（AWS の EC2） | systemd（journald）が受け取る（[インフラ構成](infrastructure.md) の「systemd サービス」の `raisetimeline.service`） | `journalctl -u raisetimeline` |

### 3.2 形式

| 環境 | 形式 | 理由 |
| --- | --- | --- |
| 開発 | 読みやすい文字（1行に1件） | 人が目で読むため |
| 本番 | JSON（1行に1件）。項目の名前は **ECS（Elastic Common Schema）** に合わせる | 機械で検索・集計するため。ECS は項目の名前が決まった規格で、Datadog なども JSON をそのまま読める |

- JSON は、Spring Boot 4.0 に入っている構造化ログの機能（`logging.structured.format.console: ecs`）で出す。ライブラリは足さない
- 開発の文字のログにも、本番の JSON と同じ情報（トレース ID・ユーザー ID・処理時間など）を出す。どちらの形でも、同じように追える

本番の JSON の実際の出力（自動テストで、トレース ID・ユーザー ID と `post.id` を付けて INFO を1行出したもの。実際は1行）：

```json
{"@timestamp":"2026-12-22T06:14:05.434120100Z","log":{"level":"INFO","logger":"com.raisetimeline.config.LoggingConfigTest"},"process":{"pid":12112,"thread":{"name":"Test worker"}},"service":{"name":"raise-timeline-backend","environment":"production","node":{}},"message":"JSONのログの確認","user":{"id":"42"},"trace":{"id":"0af7651916cd43dd8448eb211c80319c"},"post":{"id":10},"ecs":{"version":"8.11"}}
```

開発の文字のログの実際の出力（同じ内容を文字の形で出したもの）：

```text
2026-12-22T15:14:06.065+09:00  INFO 12112 --- [raise-timeline-backend] [    Test worker] [trace.id=0af7651916cd43dd8448eb211c80319c user.id=42] c.r.config.LoggingConfigTest             : 文字のログの確認 post.id=10
```

- 点の付いた名前は、JSON では入れ子（`"log":{"level":"INFO"}`）で出る
- 例外を渡すと、JSON では `error.type`・`error.message`・`error.stack_trace` に入り、スタックトレースも1行の JSON に収まる
- リクエストの外（起動のときなど）のログは、トレース ID とユーザー ID が無いので、文字のログでは `[trace.id= user.id=]` と空になり、JSON では項目が出ない
- `service.node` は、空（`{}`）で出る（Spring Boot の標準の動き。ノードの名前を設定していないため）

リクエストの終わりのログの実際の出力（本番の形で、ログイン中に `GET /api/auth/me` を呼んだもの。実際は1行）：

```json
{"@timestamp":"2026-12-22T06:44:57.903813800Z","log":{"level":"INFO","logger":"com.raisetimeline.config.RequestLoggingFilter"},"process":{"pid":25528,"thread":{"name":"http-nio-8081-exec-5"}},"service":{"name":"raise-timeline-backend","environment":"production","node":{}},"message":"リクエストを処理しました","user":{"id":"2674"},"trace":{"id":"98b1ff3e699f4df3baf384323c2537f6"},"http":{"request":{"method":"GET"},"response":{"status_code":200}},"url":{"path":"/api/auth/me"},"event":{"duration":51409700},"ecs":{"version":"8.11"}}
```

同じ API を、開発の形で動かしているときに呼ぶと、次のようになる（`event.duration=3910500` は 3.9 ミリ秒）：

```text
2026-12-22T15:44:21.254+09:00  INFO 15560 --- [raise-timeline-backend] [nio-8081-exec-5] [trace.id=00acf8d3f6444b9b94c4b9317d72f51d user.id=2674] c.r.config.RequestLoggingFilter          : リクエストを処理しました http.request.method=GET url.path=/api/auth/me http.response.status_code=200 event.duration=3910500
```

## 4. 環境ごとの切り替え

ほかの設定（`API_DOCS_ENABLED`・`COOKIE_SECURE` など）と同じく、**環境変数で切り替え、書かなければ開発用になる**。値は `backend/src/main/resources/application.yml` で読む。

| 環境変数 | 開発（PC。書かない） | 本番（AWS） | 意味 |
| --- | --- | --- | --- |
| `LOG_LEVEL` | `DEBUG` | `INFO` | このアプリ（`com.raisetimeline`）のログのレベル |
| `LOG_FORMAT` | （空）＝読みやすい文字 | `ecs` ＝ JSON | ログの形 |
| `APP_ENV` | `local` | `production` | JSON の `service.environment` に入れる環境の名前 |

- Spring Boot と、ほかのライブラリ（Spring・Tomcat・HikariCP など）のレベルは、標準の `INFO` のままにする
- DB を使う部品（Mapper。`com.raisetimeline.<機能>.repository`）は、`LOG_LEVEL` が `DEBUG` でも `INFO` に固定する。MyBatis は、`DEBUG` にすると SQL と値（メールアドレス・パスワードのハッシュ・トークンのハッシュなど）を出すため（「8. 出さない情報」）
- `LOG_FORMAT` が空のときは、Spring Boot が文字のログを使う（形の名前が空なら、構造化ログにしない作りになっている）
- 開発中に `.env` に書くときは、空のまま（`LOG_LEVEL=`）でよい。起動スクリプトは空の値を飛ばすので、書かないのと同じになる
- 文字のログの形は、`logging.pattern.console` に書く。Spring Boot の標準の形に、トレース ID・ユーザー ID（`%X{trace.id}`・`%X{user.id}`）と key-value（`%kvp{NONE}`）を足したもの

## 5. 1行のログの項目

| 項目 | JSON の名前（ECS） | 出し方 |
| --- | --- | --- |
| タイムスタンプ | `@timestamp` | 自動（UTC） |
| ログレベル | `log.level` | 自動 |
| ロガー（ログを出したクラス） | `log.logger` | 自動 |
| サービス名 | `service.name` | 自動（`spring.application.name` の `raise-timeline-backend`） |
| 環境 | `service.environment` | 設定（`APP_ENV`） |
| 処理内容 | `message` | ログを書く所で、日本語の短い文。値は入れず、下の項目に分ける |
| 処理の種類 | `event.action` | 登録・投稿などのログに付ける（「10. 出すログの一覧」）。数えるときに使う |
| トレース ID | `trace.id` | リクエストごとに作る（「7. リクエストの追跡」） |
| ユーザー ID | `user.id` | ログイン中のリクエストだけ |
| HTTP のメソッド | `http.request.method` | リクエストの終わりのログ |
| パス | `url.path` | リクエストの終わりのログ。クエリ文字列（`?` の後ろ）は出さない |
| ステータス | `http.response.status_code` | リクエストの終わりのログ |
| 処理時間 | `event.duration` | リクエストの終わりのログ。**単位はナノ秒**（下の「処理時間の単位」） |
| エラー | `error.type`・`error.message`・`error.stack_trace` | 例外をログに渡したときに自動 |
| スレッド・プロセス | `process.thread.name`・`process.pid` | 自動 |

- 点の付いた名前（`log.level` など）は、JSON では入れ子（`"log": { "level": ... }`）で出る（「3.2」の実際の出力）。ECS では、点の付いた名前のまま書いても同じ意味で、Datadog などもどちらも読める
- 値は、ログを書く所で SLF4J の key-value（`log.atInfo().addKeyValue("post.id", id)`）で付ける。JSON では項目になり、文字のログでは `post.id=10` の形で後ろに付く。トレース ID とユーザー ID は、SLF4J の MDC（そのリクエストのすべてのログに自動で付く値）に入れる
- ECS に無い項目（`post.id`・`comment.id`）は、このアプリで決めた名前にする

### 処理時間の単位

- `event.duration` は、ECS の決まりどおり **ナノ秒**（1秒 = 1,000,000,000 ナノ秒）で出す。測り方は、リクエストの始めと終わりの `System.nanoTime()` の差
- ログに出す時間の値は `event.duration` だけにする。ミリ秒の値や、`message` の中の「12ms」のような書き方はしない（単位が混ざると、集計を間違えるため）
- 文字のログでも、同じナノ秒の値を出す
- 人が読む文書（運用監視設計書のしきい値や目標）は、秒・ミリ秒で書き、ナノ秒との対応を並べて書く（例：1秒 = 1,000,000,000 ナノ秒）

## 6. ログレベルの使い分け

| レベル | 使う場面 | 例 |
| --- | --- | --- |
| ERROR | すぐに直す必要がある。利用者に 500 が返った | 思いがけない例外、保存の失敗 |
| WARN | 処理は続けたが、放っておくと困る。くり返すと攻撃や不具合のおそれがある | 画像を消せなかった、ログインの失敗、リフレッシュトークンが使えなかった |
| INFO | 正常な、記録しておく出来事 | リクエスト1件ごとの結果、ユーザー登録・ログイン・ログアウト、投稿・コメントの作成と削除、投稿の編集、いいね、フォロー、プロフィールの編集 |
| DEBUG | 開発中に原因を調べるための詳しい情報。本番では出さない | アクセストークンが正しくなかった理由（期限切れ・署名が違うなど） |

- 400・404 などの、利用者の入力が原因のエラーは、WARN にしない。リクエストの終わりのログ（INFO）のステータスで分かるようにする（WARN にすると数が多くなり、本当の異常が埋もれるため）
- 401 のうち、ログインの失敗とリフレッシュトークンの失敗だけは WARN にする。くり返されると、パスワードを当てようとする攻撃や、盗まれたトークンを使われたおそれがあるため
- 本番では `INFO` 以上を出す。`DEBUG` は開発中だけ

## 7. リクエストの追跡

1つのリクエストで出たログを、トレース ID でまとめて探せるようにする。

| 順 | 動く所 | すること |
| --- | --- | --- |
| 1 | `RequestLoggingFilter`（`config` パッケージ） | 一番先に動くフィルター。トレース ID を作り、MDC の `trace.id` に入れる。応答のヘッダー `X-Request-Id` にも同じ値を入れる。時間を測り始める |
| 2 | `JwtAuthenticationFilter`（`auth/security`） | アクセストークンが正しければ、ユーザー ID を MDC の `user.id` に入れる |
| 3 | コントローラー・サービスなど | ここで出すログには、MDC の `trace.id`・`user.id` が自動で付く |
| 4 | `RequestLoggingFilter` | 最後に、INFO で1行（メソッド・パス・ステータス・処理時間）を出し、MDC を空にする。例外のときも必ず空にする（スレッドは使い回されるので、次のリクエストに前の値が残らないように）。例外がフィルターまで届いたときは、ステータスを 500 として出す（このあと Tomcat が 500 にするため） |

- トレース ID は、32文字の16進数（W3C Trace Context の trace-id と同じ形）。リクエストごとに新しく作る
- 外（ブラウザなど）から送られたトレース ID は使わない（ほかのリクエストのふりをされないように）。ALB・Nginx から受け取るかは、デプロイするときに考える
- エラーで `/error`（`ApiErrorController`）に回った場合は、Tomcat がフィルターをもう一度呼ぶ。そのときは新しい ID を作らず、元のリクエストのトレース ID とユーザー ID を MDC に戻す（リクエストの終わりのログは、元のリクエストで1回だけ出す）
- 登録・ログイン・トークンの更新は、まだログインしていないリクエストなので、成功したときに結果のユーザー ID を MDC の `user.id` に入れる。そのあとのリクエストの終わりのログにも付く

## 8. 出さない情報

### 8.1 出さないもの

| 出さないもの | 理由 | どう表すか |
| --- | --- | --- |
| パスワード | 秘密 | 出さない |
| アクセストークン・リフレッシュトークン | 持っていれば、その人になりすませる | 出さない |
| `Authorization` と `Cookie` のヘッダー | トークンが入っている | ヘッダーはログに出さない |
| JWT の鍵（`JWT_SECRET`）、DB のパスワードなどの環境変数 | 秘密 | 出さない |
| メールアドレス | 個人情報 | ユーザーは `user.id`（数字）で表す |
| 投稿・コメント・自己紹介の本文、表示名 | 本人が書いた内容で、個人情報が入ることもある | 投稿は `post.id`、コメントは `comment.id` で表す |
| URL のクエリ文字列 | 検索語などが入る | パス（`url.path`）だけを出す |
| SQL と、SQL に渡す値 | メールアドレスやハッシュが入る | Mapper のログは `INFO` に固定する（「4. 環境ごとの切り替え」） |

- ユーザー名（`@taro` の部分）は、画面に公開している名前で、URL のパスにも入るので、出してよい
- 画像の URL は、ふだんは出さない。画像を消せなかったときの WARN だけは、あとで手で消せるように出す（今あるログ）

### 8.2 例外の文とスタックトレースからもらさない

例外をログに渡すと、例外の文（`error.message`）とスタックトレース（`error.stack_trace`）がそのまま出る。文字を置き換えて隠す仕組み（マスキング）は作らず、**機密情報が例外の文に入らないようにする**。

| もれる道 | 対策 |
| --- | --- |
| PostgreSQL のエラーの文。たとえば、重複のときに `Key (email)=(taro@example.com) already exists` のように値が入る | ドライバーの設定 `logServerErrorDetail=false` を、`application.yml` の DB の接続の設定（`spring.datasource.hikari.data-source-properties`）に入れる。値の部分（Detail）が文から消える。制約の名前（`uq_users_email_lower` など）は残るので、制約の名前で重複を見分けている処理（`AuthService`・`CommentService`）はそのまま動く |
| MyBatis のエラーの文 | SQL は `?` のままで、値は入らない。中に入っている PostgreSQL の例外は、上の設定で値が消える |
| JWT が正しくないときの例外 | 例外そのものはログに渡さない。DEBUG のログに、例外の種類（`ExpiredJwtException` など）を `error.type` として出すだけにする。例外の文とトークンは出さない |
| このアプリが作る例外（`UnauthorizedException` など） | 決まった日本語の文だけにする。**入力の値（メールアドレス・パスワード・本文・トークンなど）を、例外の文に入れない** |
| スタックトレース | 中身はクラス名・メソッド名・行番号だけ。原因の例外（Caused by）の文は、上の対策で値が入らない |

- 例外の文に値を入れないことは、コードを書くときの決まりにする。新しく例外を作るときも同じ
- 実際に値が出ないことは、テストで確かめる（「12. 確かめ方」）

## 9. 成功のログとロールバック

成功のログ（「投稿しました」など）は、**サービスが正常に終わって戻ったあとに、コントローラーで出す**。

- `@Transactional` を付けたサービス（`AuthService` など）は、サービスから戻るときに DB の変更を確定（コミット）する。途中で例外が出てロールバックしたときや、コミットに失敗したときは、例外のままコントローラーに戻るので、成功のログは出ない
- `@Transactional` の無いサービス（`PostService` など。SQL が1つなので、SQL が終わった時点で確定する）も、同じ形で扱える
- 失敗のログ（ログインの失敗など）は、ロールバックしても「失敗した」ことは変わらないので、失敗が分かった所（サービス）で出してよい
- トランザクションの仕組み（`TransactionSynchronization` など）は使わない（形が複雑になるため）

## 10. 出すログの一覧

「状態」の列：今ある＝今のコードにある（ログを足したり変えたりしたら、この表も直す）。

### 10.1 リクエスト・認証

| 場所 | レベル | message | 付ける項目 | 状態 |
| --- | --- | --- | --- | --- |
| `RequestLoggingFilter` | INFO | リクエストを処理しました | `http.request.method`・`url.path`・`http.response.status_code`・`event.duration` | 今ある |
| `JwtTokenProvider` | DEBUG | アクセストークンが正しくありません | `error.type`（例外の種類だけ） | 今ある |
| `AuthController`（登録） | INFO | ユーザーを登録しました | `event.action=user-register`・`user.id`（MDC） | 今ある |
| `AuthController`（ログイン） | INFO | ログインしました | `event.action=user-login`・`user.id`（MDC） | 今ある |
| `AuthController`（トークンの更新） | INFO | トークンを更新しました | `event.action=token-refresh`・`user.id`（MDC） | 今ある |
| `AuthController`（ログアウト） | INFO | ログアウトしました | `event.action=user-logout` | 今ある |
| `AuthService`（ログイン） | WARN | ログインに失敗しました | `event.action=user-login-failed`（メールアドレスは出さない） | 今ある |
| `AuthService`（トークンの更新） | WARN | リフレッシュトークンが使えませんでした | `event.action=token-refresh-failed` | 今ある |

- ログアウトは、もう使えないトークンでもエラーにしない決まりなので、WARN は出さない。WARN はトークンの更新のときだけ出す
- 登録・ログイン・トークンの更新は、まだログインしていないリクエストなので、結果のユーザー ID を MDC の `user.id` に入れてから出す（「7. リクエストの追跡」）。key-value にしないのは、MDC の `user.id` と名前がぶつかって、JSON に同じ項目が2つ出ないようにするため

### 10.2 投稿・コメント・いいね・フォロー・プロフィール

どれもコントローラーで、サービスが正常に戻ったあとに出す（「9. 成功のログとロールバック」）。値は ID だけにし、本文と画像の URL は出さない。

| 場所 | レベル | message | 付ける項目 | 状態 |
| --- | --- | --- | --- | --- |
| `PostController` | INFO | 投稿しました／投稿を編集しました／投稿を削除しました | `event.action`（`post-create`・`post-update`・`post-delete`）・`post.id` | 今ある |
| `CommentController` | INFO | コメントしました／コメントを削除しました | `event.action`（`comment-create`・`comment-delete`）・`comment.id`（作成のときは `post.id` も） | 今ある |
| `LikeController` | INFO | いいねしました／いいねを取り消しました | `event.action`（`post-like`・`post-unlike`・`comment-like`・`comment-unlike`）・`post.id` か `comment.id` | 今ある |
| `FollowController` | INFO | フォローしました／フォローを解除しました | `event.action`（`user-follow`・`user-unfollow`）・`user.target.name`（相手のユーザー名） | 今ある |
| `ProfileController` | INFO | プロフィールを編集しました | `event.action=profile-update` | 今ある |

- 読むだけの処理（タイムライン・投稿の一覧・検索・フォロー一覧など）は、リクエストの終わりのログで足りるので、足さない
- フォローの相手は、API がユーザー名で受け取るので、ユーザー名で表す（公開している名前で、`url.path` にも入る）
- だれが行ったかは、MDC の `user.id` で分かる（「7. リクエストの追跡」）。JSON では、`user.target.name` も `user.id` と同じ `user` の入れ子にまとまり、同じ項目が2つ出ることはない（下の実際の出力）
- いいね・フォローは、すでにいいね済み・フォロー済みでもエラーにならず、成功を返す作り（取り消しも同じ）なので、そのときも成功のログが1行出る。ログの数は「いいねの操作が成功した回数」で、「いいねが増えた数」とは限らない
- 失敗したとき（400・403・404・409、保存の失敗の 500）は、サービスが例外で終わるので、成功のログは出ない。リクエストの終わりのログ（ステータス付き）と、500 のときは ERROR のログだけが出る

実際の出力（確認用のユーザーで投稿したとき。開発の形と本番の形）：

```text
2026-12-22T16:15:12.058+09:00  INFO 10644 --- [raise-timeline-backend] [io-8081-exec-10] [trace.id=73c9cbc797434069953fdbe6ade03a05 user.id=2675] c.r.post.controller.PostController       : 投稿しました event.action=post-create post.id=1531
```

```json
{"@timestamp":"2026-12-22T07:16:06.992114100Z","log":{"level":"INFO","logger":"com.raisetimeline.follow.controller.FollowController"},"process":{"pid":16344,"thread":{"name":"http-nio-8081-exec-10"}},"service":{"name":"raise-timeline-backend","environment":"production","node":{}},"message":"フォローしました","user":{"id":"2679","target":{"name":"log_check_step4eb"}},"trace":{"id":"c8a6bcb6134e4b128d239dcdd06bf857"},"event":{"action":"user-follow"},"ecs":{"version":"8.11"}}
```

### 10.3 エラー・画像（今あるもの）

レベルは今のまま。トレース ID とユーザー ID が付く（`/error` に回ったときも、元のリクエストの値が付く）。

| 場所 | レベル | message | 付ける項目 | 状態 |
| --- | --- | --- | --- | --- |
| `GlobalExceptionHandler` | ERROR | 保存に失敗しました | 例外（`error.*`） | 今ある |
| `GlobalExceptionHandler` | ERROR | 思いがけないエラーが起きました | 例外（`error.*`） | 今ある |
| `ApiErrorController` | ERROR | 思いがけないエラーが起きました（パス） | 例外（`error.*`） | 今ある |
| `LocalImageStorage`・`S3ImageStorage` | WARN | 画像を消せませんでした、など | 画像の URL、例外（`error.*`） | 今ある |

## 11. Datadog と連携するときの考え方

今は Datadog を入れない。入れるときは、アプリのコードを変えずに、次の形でつなぐ。

- 本番の JSON（標準出力）を、EC2 に入れた Datadog Agent が journald から読んで送る
- Datadog は、`@timestamp`・`message` をそのまま読む。ほかの項目は、Datadog のログの設定（パイプライン）で、Datadog の標準の名前に付け替える

| このアプリの項目（ECS） | Datadog の標準の名前 |
| --- | --- |
| `log.level` | `status` |
| `service.name` | `service` |
| `service.environment` | `env` |
| `user.id` | `usr.id` |
| `http.request.method` | `http.method` |
| `http.response.status_code` | `http.status_code` |
| `url.path` | `http.url_details.path` |
| `event.duration` | `duration`（Datadog もナノ秒なので、そのまま使える） |

- `trace.id` は、このアプリが作るリクエストの ID で、Datadog APM のトレース ID とは別のもの。APM を入れるときに、つなぎ方を考える
- 付け替えは Datadog 側で行うので、アプリは ECS の名前のまま出す（ほかの道具に変えても、アプリを変えずに済むように）

## 12. 確かめ方

| 確かめること | 方法 |
| --- | --- |
| 本番の形で、1行ずつ JSON として読め、必要な項目があるか | 自動テスト（`LoggingConfigTest`）。`LOG_FORMAT=ecs` にして出力を受け取り、JSON として読む |
| 開発の形で、文字のログになるか | 自動テスト（`LoggingConfigTest`） |
| `LOG_LEVEL` でレベルが切り替わり、`DEBUG` でも SQL と値が出ないか | 自動テスト（`LoggingConfigTest`・`ExceptionLeakTest`）。すべての Mapper のロガーが INFO のままかも見る |
| 例外の文とスタックトレースに、メールアドレスなどの値が出ないか | 自動テスト（`ExceptionLeakTest`）。本物の DB で重複と CHECK の違反を起こし、例外の文と、実際に出る ERROR のログ（文字と JSON）を見る |
| `logServerErrorDetail=false` でも、制約の名前で見分ける処理が動くか | 自動テスト（`ExceptionLeakTest`）。本物のサービスと DB で、「確かめたあと、同じ瞬間に…」の場合を起こす |
| 1つのリクエストのログに同じトレース ID が付き、終わると MDC が空になるか | 自動テスト（`RequestLoggingFilterTest`・`RequestLoggingApiTest`）。例外のときと、`/error` に回ったとき（`RequestLoggingHttpTest`。本物のサーバーで確かめる）も見る |
| 処理時間がナノ秒か | 自動テスト（`RequestLoggingFilterTest`）。50 ミリ秒かかる処理で、50,000,000 以上になるかを見る |
| パスワード・トークン・メールアドレス・Cookie が、どのログにも出ないか | 自動テスト（`RequestLoggingApiTest`）。登録・ログイン・トークンの更新・ログアウト・正しくないトークンを呼んで、ログの出来事と実際に出た文字の両方を探す |
| 成功のログが、サービスが例外で終わったときに出ないか | 自動テスト。認証は `RequestLoggingApiTest`（ログインの失敗・使えないリフレッシュトークン）。投稿は `PostControllerTest`（保存の失敗＝500・403・404・400）、コメント・いいね・フォロー・プロフィールは各 `*ApiTest`（403・404・400・409）。`SuccessLogCommitTest` では、DB が拒んだとき（外部キーの違反）にも出ず、データも残らないことを見る |
| 成功のログを出す時点で、DB の変更が確定しているか | 自動テスト（`SuccessLogCommitTest`）。ログが出た瞬間に、別の接続で DB の件数を読む（コメントの作成・投稿の削除と、`@Transactional` のある登録） |
| 成功のログに決めた項目が付き、本文・表示名・自己紹介・画像の URL が出ないか | 自動テスト（`PostControllerTest`・`CommentApiTest`・`PostLikeApiTest`・`FollowApiTest`・`ProfileApiTest`）。`trace.id`・`user.id`・`event.action`・ID を見て、ログの出来事のすべての文字に本文などが無いことを見る。JSON で同じ項目が2つ出ないことは `LoggingConfigTest` |
| 実際の出力 | `start-servers` スキルで起動して API を呼び、`logs/<日時>-backend.log` を見る |

自動テストの一覧は、[テストの考え方](testing.md) の「5. 今あるテスト」に、作ったときに足す。
