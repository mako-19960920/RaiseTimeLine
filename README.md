# RaiseTimeLine - SNSアプリ

X/Twitter風のテキストベースSNS Webアプリケーション。
プログラミング学習の一環として、フロントエンド・バックエンド・データベースの3層構成で開発。

## 主な機能

- ユーザー登録・ログイン（JWT認証。アクセストークン＋リフレッシュトークン）
- テキスト投稿（280文字制限）・画像添付（AWS S3）
- 投稿の編集・削除
- タイムライン表示（全体 / フォロー中のタブ切替。無限スクロール、新しい投稿のお知らせ）
- いいね・コメント（数の表示付き）
- ユーザープロフィール（アイコン・自己紹介）
- フォロー / フォロワー機能
- ユーザー検索

### X/Twitterとの差別化

- インプレッション数を表示しない
- リツイート（リポスト）機能を用意しない

## 技術スタック

| レイヤー | 主要技術 |
| --- | --- |
| フロントエンド | React 19 + TypeScript 5.9 + Vite 7 + Material UI 7 |
| バックエンド | Java 25 + Spring Boot 4.0 + Gradle |
| データベース | PostgreSQL 17 |
| インフラ | AWS (EC2 + RDS + ALB + S3) + Terraform |

詳細は [技術スタック](docs/tech-stack.md) を参照。

## プロジェクト構成

```
RaiseTimeLine/
├── frontend/          # フロントエンド (React + Vite)
│   ├── vite.config.ts           # ポート 5174 と、/api・/images の転送先、テストの設定
│   ├── scripts/vitest.mjs       # npm test から動く、テストの起動スクリプト
│   └── src/
│       ├── main.tsx、App.tsx    # 入口と、URL と画面の対応
│       ├── theme.ts             # 色や文字（Material UI のテーマ）
│       ├── pages/               # 画面
│       ├── components/          # ヘッダーなど、画面で共通の部品
│       ├── contexts/            # ログインの状態と、エラーの表示
│       ├── hooks/               # 投稿の一覧の読み込み、新しい投稿のお知らせなど、画面で共通の処理
│       ├── api/                 # API の呼び出し
│       ├── utils/               # 入力チェック、localStorage への保存、トークンの更新の順番待ち、コメントの並べ替え
│       └── test/                # テストの準備と、偽の API・見本のデータ（テストは、対象のファイルの隣に *.test.ts・*.test.tsx で置く）
├── backend/           # バックエンド (Spring Boot)
│   └── src/main/
│       ├── java/com/raisetimeline/
│       │   ├── auth/            # 認証（controller・dto・repository・security・service）
│       │   ├── post/            # 投稿（controller・dto・repository・service）
│       │   ├── timeline/        # タイムライン（controller・dto・repository・service）
│       │   ├── comment/         # コメント（controller・dto・repository・service）
│       │   ├── like/            # いいね（controller・dto・repository・service）
│       │   ├── profile/         # プロフィール（controller・dto・repository・service）
│       │   ├── follow/          # フォロー（controller・dto・repository・service）
│       │   ├── search/          # ユーザー検索（controller・repository・service）
│       │   ├── common/exception/  # エラーの応答
│       │   ├── common/storage/  # 画像の保存
│       │   ├── common/dto/、common/validation/  # 書いた人の情報と、文字数の数え方
│       │   ├── config/          # Spring Security・Tomcat・API 仕様書と、画像を表示するための設定
│       │   └── entity/          # テーブルの1行を表すクラス
│       └── resources/           # application.yml と、テーブルの作成（db/migration/）、SQL（mapper/）
├── performance/       # パフォーマンステスト（k6）。自分で実行したときだけ動く
│   ├── run-perf.ps1             # 入口。準備 → テスト → 片付けを順に行う
│   ├── seed.sql                 # テスト用のデータを作る SQL（専用の DB にだけ流す）
│   ├── k6/                      # k6 のスクリプト（API の呼び出し方、結果のまとめ）
│   └── results/                 # 結果の HTML と JSON（Git の対象外）
├── terraform/         # インフラ構成 (AWS / Terraform)
├── docs/              # 設計ドキュメント
│   ├── requirements.md          # 要件定義書
│   ├── features.md              # 機能一覧・ユースケース
│   ├── features/                # 機能定義書
│   │   ├── authentication.md    # 認証機能
│   │   ├── post.md              # 投稿機能
│   │   ├── timeline.md          # タイムライン機能
│   │   ├── comment.md           # コメント機能
│   │   ├── like.md              # いいね機能
│   │   ├── profile.md           # プロフィール・フォロー機能
│   │   └── user-search.md       # ユーザー検索機能
│   ├── screen-design.md         # 画面設計書
│   ├── database-design.md       # データベース設計書
│   ├── tech-stack.md            # 技術スタック
│   ├── infrastructure.md        # インフラ構成
│   ├── testing.md               # テストの考え方
│   ├── logging.md               # ログ設計書
│   └── monitoring.md            # 運用監視設計書
├── prototype/         # プロトタイプ (HTML / CSS / JavaScript)
│   ├── index.html               # 全画面の HTML（ブラウザで開くだけで動く）
│   ├── style.css                # スタイル
│   └── app.js                   # ダミーデータと、画面遷移・操作
├── .claude/skills/    # Claude Code のスキル（RaiseTimeLine 専用）
│   ├── quality-check/SKILL.md   # 品質チェック（設計書の整合性、コードができたらコマンドとレビュー）
│   └── start-servers/           # サーバーの起動（DB 5434 / API 8081 / 画面 5174）
│       ├── SKILL.md             # 起動の手順と、してはいけないこと
│       ├── scripts/start-servers.ps1  # 起動スクリプト（ログは logs/ に残す）
│       └── evals/               # スキルの評価用のテスト
├── docker-compose.yml # 開発用のデータベース (PostgreSQL 17 / Docker、ポート 5434)
├── .env.example       # .env（秘密の値。Git に入れない）の見本
├── CLAUDE.md          # Claude Code のワークフロールール（イシュー・ブランチ名・コミット・PR の決まり、ポート、守ること）
├── .gitignore         # Git に入れないファイル（.env、logs/、node_modules/ など）
└── README.md          # このファイル
```

> 今は、設計書（`docs/`）、HTML・CSS・JavaScript だけで作ったプロトタイプ（`prototype/`）、バックエンド（`backend/`）、画面（`frontend/`）、PostgreSQL を動かす `docker-compose.yml` があり、下の「できること」のすべての機能が、自分の PC で動きます。`terraform/` には、画像の保存と配信に使う AWS の構成（S3・CloudFront・IAM）があります。EC2・RDS・ALB などは、デプロイするときに足します。

## 目次

このあとに、くわしい内容を書いています。

- [できること](#できること)
- [プロトタイプ（Mock）](#プロトタイプmock)
- [技術スタックのバージョン](#技術スタックのバージョン)
- [しくみ](#しくみ)
- [はじめかた](#はじめかた)
- [API](#api)
- [データベース](#データベース)
- [AWS で動かす](#aws-で動かす)
- [ドキュメント](#ドキュメント)
- [開発の進め方](#開発の進め方)

## できること

ログインして使います。ログインしていない人が開けるのは、ユーザー登録画面とログイン画面だけです。

| 機能 | 内容 | 機能定義書 |
| --- | --- | --- |
| ユーザー登録・ログイン | メールアドレス・パスワード・ユーザー名で登録し、メールアドレスとパスワードでログインする。ログイン状態は、アクセストークン（JWT、有効期限15分）とリフレッシュトークン（有効期限7日）で管理する | [authentication.md](docs/features/authentication.md) |
| タイムライン | 「全体」と「フォロー中」の2種類をタブで切り替える。新しい順に並べ、下までスクロールすると続きを読み込む（無限スクロール）。30秒ごとに新しい投稿があるかを確かめ、あれば「N件の新しい投稿があります」を出す（押すと最新を読み込む） | [timeline.md](docs/features/timeline.md) |
| 投稿 | 本文（1〜280文字、必須）と画像1枚（JPG・PNG、5MB まで、付けなくてもよい）を投稿する。投稿と、自分の投稿の編集・削除は、タイムラインと自分のプロフィール画面でできる | [post.md](docs/features/post.md) |
| コメント | 投稿にコメントする。コメントへの返信もでき、返信への返信もできる（段数の制限なし）。コメント数は返信を含めて数える | [comment.md](docs/features/comment.md) |
| いいね | 投稿とコメント（返信を含む）にいいねする。もう一度押すと取り消す。1人1投稿（1コメント）1回まで。自分の投稿・コメントにもいいねできる | [like.md](docs/features/like.md) |
| プロフィール・フォロー | アイコン、表示名、ユーザー名、自己紹介の表示と編集。フォロー・フォロー解除（解除の前に確認する）。フォロー数・フォロワー数と、その一覧 | [profile.md](docs/features/profile.md) |
| ユーザー検索 | ヘッダーの検索アイコンからユーザー検索画面を開き、ユーザー名か表示名の部分一致で探す。検索欄が空のときは、おすすめユーザーを出す | [user-search.md](docs/features/user-search.md) |

### 画面

| No | 画面 | 内容 |
| --- | --- | --- |
| 1 | ユーザー登録画面 | メールアドレス、パスワード、パスワード確認、ユーザー名の入力 |
| 2 | ログイン画面 | メールアドレス、パスワードの入力 |
| 3 | タイムライン画面 | 全体／フォロー中のタブ、投稿カードの一覧 |
| 4 | 投稿作成モーダル | 本文と画像の入力 |
| 5 | 投稿編集モーダル | 自分の投稿の編集 |
| 6 | 投稿詳細画面 | 投稿の全文と、コメント・返信の一覧 |
| 7 | プロフィール画面 | ユーザーの情報と、その人の投稿一覧（自分の画面では、投稿・編集・削除もできる） |
| 8 | プロフィール編集画面 | アイコン、表示名、ユーザー名、自己紹介の編集 |
| 9 | ユーザー検索画面 | 検索欄、検索結果、おすすめユーザー |
| 10 | フォロー/フォロワー一覧画面 | フォロー中・フォロワーのユーザーの一覧 |
| 11 | 削除確認ダイアログ | 投稿・コメントの削除と、フォロー解除の確認 |

ワイヤーフレームと画面遷移図は [docs/screen-design.md](docs/screen-design.md) にあります。

### 作らないもの

- インプレッション数の表示、リツイート（リポスト）・引用
- ダイレクトメッセージ、通知、ハッシュタグ、ブックマーク、投稿の検索（将来の拡張候補）
- 動画の投稿、1投稿への複数画像
- パスワードの変更・再設定、メールアドレスの変更、退会
- スマートフォン向けの画面（PC の画面幅 1024px 以上が対象）

## プロトタイプ（Mock）

本番の実装の前に、画面と操作の流れを触って確かめるためのプロトタイプです。HTML・CSS・JavaScript だけで作っていて、データベースや API は使いません。11画面と、上の「できること」の機能をひととおり入れています。

### 開き方

`prototype/index.html` を、ブラウザ（Chrome か Edge）で開くだけで動きます。サーバーを起動する必要はありません。

| 項目 | 内容 |
| --- | --- |
| デモ用アカウント | メールアドレス `demo@example.com`、パスワード `password123`（ログイン画面の「デモ用アカウントを入力する」で入力できる） |
| ダミーデータ | ユーザー3人、投稿5件、コメントと返信（4段目より深い返信も1つ）、投稿とコメントへのいいね、フォロー |
| データの保存 | ブラウザのメモリの中だけ。再読み込みすると、最初の状態に戻る |

| ファイル | 内容 |
| --- | --- |
| `prototype/index.html` | 全画面を1ファイルに収めた HTML（画面はセクションの表示・非表示で切り替える） |
| `prototype/style.css` | 全画面のスタイル（Material UI に近い見た目） |
| `prototype/app.js` | ダミーデータ、画面遷移、入力チェック、いいね・コメント・フォローなどの操作 |

### プロトタイプでは再現しないもの

- パスワードのハッシュ化、JWT、S3 への画像の保存（すべてブラウザの中で、まねをしているだけ）
- 通信の失敗（「投稿の読み込みに失敗しました」など）。通信をしないため起きない
- ほかの人の操作が届くこと（データは開いているブラウザの中にだけある）

## 技術スタックのバージョン

| 層 | 役割 | 技術 | バージョン |
| --- | --- | --- | --- |
| フロントエンド | フレームワーク | React | 19.2.x |
| フロントエンド | 言語 | TypeScript | 5.9.x |
| フロントエンド | ビルドツール | Vite | 7.3.x |
| フロントエンド | UI コンポーネント | Material UI（@mui/material） | 7.3.x |
| フロントエンド | パッケージ管理 | npm | 11.x |
| バックエンド | 言語 | Java | 25 |
| バックエンド | フレームワーク | Spring Boot | 4.0.3 |
| バックエンド | ビルドツール | Gradle | 9.3.1 |
| データベース | RDBMS | PostgreSQL | 17 |
| インフラ | クラウド | AWS（EC2 + RDS + ALB + S3、画像の配信に CloudFront） | - |
| インフラ | IaC | Terraform | 1.x |

ログイン（Spring Security、jjwt）、DB アクセス（MyBatis）、テーブルの作成（Flyway）、画像の保存（AWS SDK for Java v2）、画面の移動（React Router）、API の呼び出し（axios）などのライブラリは、[docs/tech-stack.md](docs/tech-stack.md) の「6. 追加ライブラリ」にまとめています。

## しくみ

開発中（PC）の予定の構成です。

```mermaid
flowchart LR
  browser["ブラウザ<br>http://localhost:5174"]
  vite["画面<br>Vite + React<br>ポート 5174"]
  api["API<br>Spring Boot<br>ポート 8081"]
  db[("データベース<br>PostgreSQL（Docker）<br>ポート 5434")]
  s3[("画像<br>AWS S3（非公開）")]
  cf["画像の配信<br>AWS CloudFront"]

  browser --> vite
  vite -- "/api を転送" --> api
  api --> db
  api -- "保存・削除" --> s3
  browser -- "画像を見る" --> cf
  cf --> s3
```

1. ブラウザは画面（5174）を開く
2. 画面が `/api/...`（API）や `/images/...`（投稿の画像）を呼ぶと、Vite がそれを API（8081）へ転送する（`frontend/vite.config.ts` の proxy）
3. API はデータベース（5434）を読み書きして、JSON で返す。画像は S3 に保存し、画像の URL（CloudFront の URL）をデータベースに入れる（**`.env` に `S3_BUCKET` が無ければ、PC の `backend/uploads/` に保存する**）
4. ログインすると、API から2つのトークンを受け取る
   - **アクセストークン**（JWT、15分）：画面がブラウザの `localStorage` に保存し、そのあとの API に `Authorization: Bearer <アクセストークン>` を付けて送る
   - **リフレッシュトークン**（7日）：ブラウザが HttpOnly Cookie に保存する。画面のプログラムからは読めない
5. アクセストークンが切れて API が 401 を返すと、画面は `/api/auth/refresh` を呼んで両方のトークンを新しくし、元の API を呼び直す。利用者はログインしたままになる。リフレッシュトークンも切れていれば、ログイン画面へ移る
6. タイムライン画面は、30秒ごとに `/api/posts/new-count` で、表示している一番新しい投稿より後の投稿の数を聞く（ポーリング）。1件以上あれば「N件の新しい投稿があります」を出し、押されたら最新を読み直す。勝手に一覧へ足さないので、読んでいる途中で表示がずれない

画像は、S3 に保存したものは CloudFront の URL（`https://xxxx.cloudfront.net/posts/...`）、PC に保存したものは `/images/...` の URL で表示します。ブラウザの `<img>` は JWT を送れないので、画像の URL だけはログインしなくても読めます。そのため、ファイル名は推測できないランダムな名前にしています。CloudFront とブラウザは画像のコピーを1時間まで持つので、削除した画像の URL を知っている人には、最長で1時間見えることがあります（差し替えた画像は別の URL になるので、すぐに新しい画像が出ます）。

いいね数、コメント数、フォロー数、フォロワー数は、テーブルに保存せず、読むたびに数えます（数のずれを防ぐため）。

## はじめかた

DB（PostgreSQL）、API（Spring Boot）、画面（React）を、自分の PC で動かします。

### 必要なもの

| ツール | 用途 |
| --- | --- |
| [Docker Desktop](https://www.docker.com/products/docker-desktop/) | PostgreSQL を動かす。テストでも、使い捨ての PostgreSQL を立てるのに使う |
| Java 17 以上（JDK） | Gradle を動かす（TaskManagement の Java 21 のままでよい） |
| [Node.js](https://nodejs.org/) 24（npm 11 付き） | フロントエンドを動かす |

- Gradle は `gradlew.bat`（Gradle Wrapper）が自動で用意するので、別に入れる必要はありません
- アプリが使う Java 25 も、無ければ Gradle が初回だけ自動でダウンロードします（`backend/settings.gradle.kts` の foojay プラグイン）。`JAVA_HOME` は変えなくてよい

### 1. `.env` を作る（初回だけ）

DB のパスワードなどの秘密の値は、`RaiseTimeLine` フォルダの `.env` に書きます。`.env` は Git に入りません。

```powershell
Copy-Item .env.example .env
```

作った `.env` をエディタで開き、次の2つを書きます。

| 名前 | 書くもの |
| --- | --- |
| `DB_PASSWORD` | 好きな英数字（開発用 DB のパスワード） |
| `JWT_SECRET` | 32 文字以上のランダムな文字列（JWT の署名の鍵）。次の1行を PowerShell で実行すると出るので、それを貼る |

```powershell
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

- 一度 DB を作ったあとに `DB_PASSWORD` を変えると、前の DB（Docker のボリューム）とは合わなくなり、つながりません。変えるときは相談してください
- `JWT_SECRET` を変えると、それまでのアクセストークンは使えなくなります（ログイン中の人は、リフレッシュトークンで自動的に新しくなるので、ログインし直さなくてよい）
- `.env` の中身は、ほかの人や Claude に見せないでください
- `S3_BUCKET`・`IMAGE_BASE_URL`・`AWS_PROFILE` は、空のままで動きます（画像は PC に保存されます）。S3 に保存するときは、下の「画像を S3 に保存する」を見てください

### 2. 画面の部品を入れる（初回だけ）

```powershell
cd frontend
npm ci
```

- React などの部品が `frontend/node_modules/` に入ります（Git には入りません）
- `package-lock.json` が変わったとき（部品を足したときなど）も、もう一度実行します

### 3. 起動する

Claude Code に「起動して」と頼みます（サーバー起動スキル `.claude/skills/start-servers/` が動きます）。`docker compose up -d` や `gradlew bootRun` を直接動かさないでください（ポートの解放とログの記録が行われないため）。

- 起動のログは `logs/` に日時付きで残ります。API のログは `logs/<日時>-backend.log` です。ログの形と項目は [docs/logging.md](docs/logging.md) にあります
- API は起動するときに、Flyway で開発用 DB のテーブルを最新にします（`backend/src/main/resources/db/migration/`）
- 起動したら、ブラウザで `http://localhost:5174` を開きます。「新規登録はこちら」から登録して、ログインします

### 画像を S3 に保存する（使うときだけ）

画像用の S3 バケット、配信用の CloudFront、API の権限（IAM）を Terraform で作り、`.env` に書きます。AWS CLI と Terraform が要ります。AWS にリソースを作るので、作る前に `terraform plan` の内容を確かめてください。

```powershell
cd terraform
terraform init
terraform plan
terraform apply
```

次に、API 用の AWS CLI のプロファイル `raisetimeline-app` を作ります。このプロファイルでできるのは、画像の保存と削除だけです。管理者の権限を API に渡さないために使います。

```powershell
aws configure set role_arn (terraform output -raw app_dev_role_arn) --profile raisetimeline-app
aws configure set source_profile default --profile raisetimeline-app
aws configure set region ap-northeast-1 --profile raisetimeline-app
```

最後に、`.env` に次の3つを書き、サーバーを起動し直します。

| 名前 | 書くもの |
| --- | --- |
| `S3_BUCKET` | `terraform output -raw s3_bucket` で出る値 |
| `IMAGE_BASE_URL` | `terraform output -raw image_base_url` で出る値 |
| `AWS_PROFILE` | `raisetimeline-app` |

- AWS の鍵（アクセスキー）は `.env` に書きません。API は、上のプロファイルから、1時間で切れる一時的な鍵を受け取って使います
- `terraform.tfstate` は、作ったものの記録です。Git に入らないので、消さないでください

### 4. テストする

バックエンド：

```powershell
cd backend
.\gradlew.bat check --rerun-tasks
```

- Docker Desktop が起動している必要があります。テストは、Docker で使い捨ての PostgreSQL 17 を立てて動きます（開発用 DB と `.env` は使いません）
- Docker が止まっていると、テストは飛ばされずに失敗します（見た目だけ成功するのを防ぐため）
- 最後に「テストの結果：N 件（成功・失敗・飛ばした）」が出ます

フロントエンド：

```powershell
cd frontend
npm test         # 自動テスト
npm run build    # 型のチェックとビルド
```

- DB・API・画面のサーバーが動いていなくても、テストできます
- 最後に「Tests  N passed」が出れば、すべて成功です。失敗したテストがあると、「N failed」と、その名前と理由が出ます
- 新しいライブラリが足されたあとは、画面のサーバーを止めてから、先に `npm ci` を動かします

### 5. パフォーマンステストをする（使うときだけ）

[k6](https://grafana.com/docs/k6/latest/) という道具で、API を呼びます。`gradlew check` や `npm test` では動かず、下のコマンドを実行したときだけ動きます。

最初に1回だけ、k6 を入れます。

```powershell
winget install --id GrafanaLabs.k6 --version 2.4.0
```

`RaiseTimeLine` フォルダで実行します（1〜2分）。

```powershell
powershell -ExecutionPolicy Bypass -File performance\run-perf.ps1 -Type smoke
```

| 指定 | 内容 |
| --- | --- |
| `-Type smoke` | 1人で、測る対象の API を数回ずつ呼び、正しく動くかを確かめる（速さの合否は付けない） |
| `-Type cleanup` | 途中で強制終了したときの片付けだけを行う |
| `-KeepData` | 終わっても、テスト用のデータを消さない（調べ終わったら `-Type cleanup` で消す） |

- 動いているサーバーを止めて、専用の DB（`raisetimeline_perf`）につないだ API を起動します。ポートは同じなので、**テスト中はアプリを使わないでください**
- 終わると、専用の DB を消し、開発用の DB につないだサーバーを起動し直します。失敗したときや Ctrl+C で止めたときも同じです
- ウィンドウを閉じるなどで強制終了すると、片付けが動きません。API が専用の DB につながったまま残ることがあり、そのまま投稿すると片付けで消えるので、**先に `-Type cleanup` を実行してください**
- 開発用の DB には書き込みません。テスト中は S3 を使わない設定で API を起動し、画像も送らないので、AWS には通信しません
- 結果は `performance/results/` の HTML をブラウザで開いて見ます

### ポート（変えないこと）

TaskManagement（5433 / 8080 / 5173）と同時に動かせるよう、別の番号にします。

| 役割 | ポート | 書く場所 |
| --- | --- | --- |
| DB（PostgreSQL / Docker） | 5434 | `docker-compose.yml`（`5434:5432`） |
| API（Spring Boot） | 8081 | `backend/src/main/resources/application.yml`（`server.port`） |
| 画面（Vite + React） | 5174 | `frontend/vite.config.ts`（`server.port` と `strictPort: true`） |

- ポートは、上の設定ファイルに書く。起動コマンドに `--port` や `--server.port` を付けて変えない（RaiseTech フォルダのフックがブロックする）
- 画面の `/api` は 8081 へ転送し（`vite.config.ts` の proxy）、API の CORS は 5174 だけを許可する
- Vite は `strictPort: true` にするので、5174 が使用中だと別のポートにずれず、エラーで止まる

### 秘密の値

次の値は、コードと Git に書かず、環境変数で渡します。`.env` は Git に入れません（`.gitignore`）。

| 環境変数 | 中身 |
| --- | --- |
| `DB_URL`、`DB_USERNAME`、`DB_PASSWORD` | データベースの接続先とパスワード |
| `JWT_SECRET` | JWT の署名の鍵 |
| `COOKIE_SECURE` | リフレッシュトークンの Cookie を、HTTPS のときだけ送るか。AWS では `true`。書かなければ `false`（開発中はこのままでよい） |
| `S3_BUCKET` | 画像を置く S3 のバケット名。無ければ、画像は PC の `backend/uploads/` に保存する |
| `IMAGE_BASE_URL` | 画像の URL の頭に付ける CloudFront の URL。`S3_BUCKET` を書いたときは必ず書く |
| `API_DOCS_ENABLED` | API 仕様書（Swagger UI）を出すか。AWS では `false`。書かなければ `true`（開発中はこのままでよい） |
| `AWS_PROFILE` | PC の API が使う AWS CLI のプロファイル（`raisetimeline-app`）。EC2 では、EC2 に付けた IAM ロールを使うので書かない |
| `LOG_LEVEL` | このアプリのログのレベル。AWS では `INFO`。書かなければ `DEBUG`（開発中はこのままでよい） |
| `LOG_FORMAT` | ログの形。AWS では `ecs`（JSON）。書かなければ、読みやすい文字（開発中はこのままでよい） |
| `APP_ENV` | JSON のログに入れる環境の名前。AWS では `production`。書かなければ `local` |

## API

すべて `/api` の下に置き、JSON でやり取りします（画像を送るときは `multipart/form-data`）。ユーザー登録・ログイン・トークンの更新・ログアウト以外は、`Authorization: Bearer <アクセストークン>` のヘッダーが必要です。共通の決まりは [docs/requirements.md](docs/requirements.md) の「3.5 API 共通ルール」にあります。応答には、ヘッダー `X-Request-Id`（そのリクエストのログのトレース ID）が付きます。

### API 仕様書（Swagger UI）

サーバーを起動して `http://localhost:8081/swagger-ui.html` を開くと、API の入力と応答の形を見て、その場で試せます。仕様書は、API のコードから自動で作られます（springdoc-openapi）。

1. 「認証」の `POST /api/auth/login` を開き、「Try it out」を押す。メールアドレスとパスワードを入れて「Execute」を押す
2. 応答の `accessToken` の値をコピーし、右上の「Authorize」に貼る（`Bearer` は書かなくてよい）
3. 鍵のマークが付いた API を試せるようになる。15分で切れるので、401 になったら 1 からやり直す

- 「Execute」を押すと、本当にデータベースと S3 の中身が変わります
- 投稿の編集を試すときは、`removeImage` を `false` にします（最初は `true` が選ばれていて、そのままだと画像が外れます）
- ログインとログアウトを試すと、同じブラウザで開いているアプリのログインにも影響します（Cookie を共有するため）。別のブラウザか、シークレットウィンドウで使うと安全です
- API を足したら、コントローラーに `@Operation(summary = "短い説明")` を付けます（無いとテストが失敗します）

### API の一覧

| 機能 | メソッド | パス | 内容 |
| --- | --- | --- | --- |
| 認証 | POST | `/api/auth/register` | ユーザー登録 |
| 認証 | POST | `/api/auth/login` | ログイン。アクセストークンを JSON で、リフレッシュトークンを Cookie で返す |
| 認証 | POST | `/api/auth/refresh` | トークンの更新。Cookie のリフレッシュトークンを使い、両方を新しくする |
| 認証 | POST | `/api/auth/logout` | ログアウト。リフレッシュトークンを無効にし、Cookie を消す |
| 認証 | GET | `/api/auth/me` | ログイン中の自分の情報 |
| タイムライン | GET | `/api/timeline/all` | 全体タイムライン。新しい順に20件ずつ返す。続きは `?beforeId=最後の投稿のID` を付けて呼ぶ |
| タイムライン | GET | `/api/timeline/following` | フォロー中タイムライン（自分の投稿も含む）。20件ずつで、続きの読み方は全体と同じ |
| 投稿 | POST | `/api/posts` | 投稿する（`multipart/form-data`。`content` と、画像があれば `image`） |
| 投稿 | GET | `/api/posts/new-count` | `?since=日時` より後に投稿された数を返す（`{"count": 3}`）。`since` は表示している一番新しい投稿の `createdAt`。`&tab=following` を付けるとフォロー中タイムラインの範囲で数える |
| 投稿 | GET | `/api/posts/{id}` | 投稿を1件返す |
| 投稿 | PUT | `/api/posts/{id}` | 自分の投稿を編集する（`multipart/form-data`。画像を外すときは `removeImage=true`） |
| 投稿 | DELETE | `/api/posts/{id}` | 自分の投稿を削除する（コメントといいねも消える） |
| コメント | GET | `/api/posts/{id}/comments` | 投稿のコメントと返信の一覧 |
| コメント | POST | `/api/posts/{id}/comments` | コメント・返信する（返信のときは `parentCommentId` を送る） |
| コメント | DELETE | `/api/comments/{id}` | 自分のコメントを削除する（返信と、いいねも消える） |
| いいね | POST | `/api/posts/{id}/like` | いいねする |
| いいね | DELETE | `/api/posts/{id}/like` | いいねを取り消す |
| いいね | POST | `/api/comments/{id}/like` | コメントにいいねする |
| いいね | DELETE | `/api/comments/{id}/like` | コメントへのいいねを取り消す |
| プロフィール | GET | `/api/users/{username}` | プロフィール |
| プロフィール | GET | `/api/users/{username}/posts` | そのユーザーの投稿一覧。20件ずつで、続きの読み方はタイムラインと同じ |
| プロフィール | PUT | `/api/profile` | 自分のプロフィールを編集する（`multipart/form-data`。`displayName`・`username`・`bio` と、アイコン画像を変えるときは `icon`） |
| フォロー | POST | `/api/users/{username}/follow` | フォローする |
| フォロー | DELETE | `/api/users/{username}/follow` | フォローを解除する |
| フォロー | GET | `/api/users/{username}/following` | フォロー一覧。フォローが新しい順に20人ずつ、`{"users": [...], "nextBeforeId": 番号}` の形で返す。続きは `?beforeId=nextBeforeIdの値` を付けて呼ぶ（続きが無ければ `nextBeforeId` は `null`） |
| フォロー | GET | `/api/users/{username}/followers` | フォロワー一覧。返す形と続きの読み方は、フォロー一覧と同じ |
| 検索 | GET | `/api/search/users?q=検索語` | ユーザー検索（ユーザー名か表示名の部分一致）。ユーザー名の順に20人ずつ、`{"users": [...], "hasMore": true}` の形で返す。続きは `&afterUsername=最後の人のユーザー名` を付けて呼ぶ |
| 検索 | GET | `/api/recommended-users` | おすすめユーザー（自分とフォロー済みを除いて、登録が新しい順に10人） |

エラーのときは、次の形で理由を返します。画面は `message` をそのまま表示します。アドレスの書き方がおかしいときなど、Spring や Tomcat が先に断るエラーも、同じ形で返します。

```json
{ "status": 400, "message": "投稿テキストを入力してください" }
```

| ステータス | 意味 |
| --- | --- |
| 400 | 入力の値が不正 |
| 401 | 未ログイン、トークンの有効期限切れ、ログイン失敗 |
| 403 | 本人ではないので操作できない、許可していないサイト（画面）から呼ばれた |
| 404 | 対象が無い |
| 409 | メールアドレスかユーザー名が、すでに使われている |
| 500 | サーバーの中での失敗（投稿を保存できなかった、データベースにつながらない、など） |


## データベース

PostgreSQL に7つのテーブルを作ります。テーブルの作成と変更は Flyway で行います。

| テーブル | 内容 |
| --- | --- |
| `users` | ユーザー（メールアドレス、パスワードのハッシュ、ユーザー名、表示名、自己紹介、アイコン画像の URL） |
| `posts` | 投稿（本文、画像の URL） |
| `comments` | コメントと返信（`parent_comment_id` が返信先。NULL なら投稿へのコメント） |
| `likes` | 投稿へのいいね（同じ人が同じ投稿に2回いいねできないよう、ユニーク制約を付ける） |
| `comment_likes` | コメント（返信を含む）へのいいね（同じ人が同じコメントに2回いいねできないよう、ユニーク制約を付ける） |
| `follows` | フォロー（同じ人を2回フォローできない、自分自身はフォローできない） |
| `refresh_tokens` | リフレッシュトークン（トークンそのものではなく、ハッシュと有効期限） |

ER 図・テーブル定義・インデックス・制約は [docs/database-design.md](docs/database-design.md) にあります。

## AWS で動かす

画像用の S3・CloudFront・IAM は `terraform/` にあります。EC2・RDS・ALB などのサーバーは、まだ作っていません。作るときの予定の構成は、次のとおりです。構成図と設計方針は [docs/infrastructure.md](docs/infrastructure.md) にあります。

| 項目 | 内容 |
| --- | --- |
| 構成 | ALB → EC2（Nginx が画面のファイルを配り、`/api` を Spring Boot へ渡す）→ RDS for PostgreSQL |
| 画像 | S3 に保存し、CloudFront を通してブラウザに届ける（S3 は非公開） |
| HTTPS | 証明書は ACM で作って ALB に付ける。独自ドメインはインフラ設計時に決める |
| ネットワーク | ALB と RDS のため、サブネットは2つの AZ に1つずつ作る。RDS はプライベートサブネットに置く |
| 作り方 | Terraform（`terraform/`） |
| まだ決めていないこと | EC2 の台数、ドメイン |

## ドキュメント

| ファイル | 内容 |
| --- | --- |
| [docs/requirements.md](docs/requirements.md) | 要件定義書（概要、機能要件、非機能要件、API 共通ルール、将来の拡張候補、制約事項） |
| [docs/features.md](docs/features.md) | 機能要件定義書（機能一覧・主要ユースケース） |
| [docs/features/authentication.md](docs/features/authentication.md) | 認証機能定義書 |
| [docs/features/timeline.md](docs/features/timeline.md) | タイムライン機能定義書 |
| [docs/features/post.md](docs/features/post.md) | 投稿機能定義書 |
| [docs/features/comment.md](docs/features/comment.md) | コメント機能定義書 |
| [docs/features/like.md](docs/features/like.md) | いいね機能定義書 |
| [docs/features/profile.md](docs/features/profile.md) | プロフィール・フォロー機能定義書 |
| [docs/features/user-search.md](docs/features/user-search.md) | ユーザー検索機能定義書 |
| [docs/screen-design.md](docs/screen-design.md) | 画面設計書（画面一覧・ワイヤーフレーム・画面遷移図・画面要件） |
| [docs/database-design.md](docs/database-design.md) | データベース設計書（ER 図・テーブル定義・インデックス・制約） |
| [docs/tech-stack.md](docs/tech-stack.md) | 技術スタック |
| [docs/infrastructure.md](docs/infrastructure.md) | インフラ構成（AWS 構成図・サービス一覧・デプロイ手順） |
| [docs/testing.md](docs/testing.md) | テストの考え方（種類・視点・書き方・今あるテスト） |
| [docs/logging.md](docs/logging.md) | ログ設計書（形式・項目・レベル・リクエストの追跡・出さない情報・出すログの一覧） |
| [docs/monitoring.md](docs/monitoring.md) | 運用監視設計書（目的と方針・監視項目と優先度・SLI と SLO・RED メトリクス・アラートと暫定の閾値・障害対応のフロー・Runbook・ポストモーテム・見直し） |

## 開発の進め方

決まりの全体は [CLAUDE.md](CLAUDE.md)（Claude Code ワークフロールール）にあります。

- 作業の前に GitHub でイシューを作る（`gh issue create`）
- ブランチ名は `<type>/#<イシュー番号>-<短い説明（英語ケバブケース）>` にする（例：`feature/#12-add-login`、`docs/#8-update-readme`）。type は `feature`・`fix`・`docs`・`chore`・`refactor`
- コミットメッセージは Conventional Commits の形 `<type>: <説明>` にする。type は英語（`feat`・`fix`・`docs`・`chore`・`refactor`・`test`・`style`）、説明は日本語（例：`feat: ログイン機能を追加`）
- プルリクエストのタイトルも Conventional Commits の形にし、本文に `Closes #イシュー番号` を書く。マージしたブランチは自動で消える
- `main` には保護のルールがある。プルリクエストを通さないとマージできない。管理者も同じ
- コミットの前に、Claude Code の品質チェックスキル（`.claude/skills/quality-check/SKILL.md`）で確かめる。設計書の整合性と、`frontend/`・`backend/`・`terraform/` のコマンドとレビューを行う。見つけた問題は直さずに報告する
- サーバーの起動・再起動は、Claude Code のサーバー起動スキル（`.claude/skills/start-servers/SKILL.md`）を使う。決められたポートで起動し、ログを `logs/` に残す
- スキルは RaiseTimeLine 専用。TaskManagement のスキルを参考にしたが、TaskManagement 固有の仕様（ボード、ポート 5433 / 8080 / 5173 など）は引き継いでいない
- 設計を変えたときは、`docs/` の関係する文書も一緒に直す
