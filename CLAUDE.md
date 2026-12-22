# Claude Code ワークフロールール

このプロジェクトでClaude Codeが厳密に守るべきルールを定義する。

## 1. イシュー駆動開発

- 作業開始前に必ずGitHub Issueを作成する（または既存Issueを確認する）
- Issueには作業内容を簡潔に記載する
- `gh issue create` コマンドで作成すること

## 2. ブランチ命名規則

フォーマット: `<type>/#<issue番号>-<短い説明（英語ケバブケース）>`

| type | 用途 |
|------|------|
| `feature` | 新機能追加 |
| `fix` | バグ修正 |
| `docs` | ドキュメント変更 |
| `chore` | 設定・依存関係など |
| `refactor` | リファクタリング |

例:
- `feature/#12-add-login`
- `fix/#5-null-pointer-error`
- `docs/#8-update-readme`

## 3. mainブランチへの直接プッシュ禁止

- mainブランチに直接コミット・プッシュしてはならない
- 必ずfeatureブランチを作成し、Pull Request経由でマージする

## 4. Pull Request必須

- mainへの変更はPull Request経由のみ
- PRのタイトルはConventional Commits形式で記述
- PRの説明にはIssue番号を含める（`Closes #<番号>` で自動クローズ）

## 5. コミットメッセージ規則

- Conventional Commits形式: `<type>: <説明>`
- 説明は日本語で記述する
- typeは英語: `feat`, `fix`, `docs`, `chore`, `refactor`, `test`, `style`

例:
- `feat: ログイン機能を追加`
- `fix: タスク削除時のNullPointerExceptionを修正`
- `docs: API仕様書を更新`

## 6. 標準ワークフロー

```
1. GitHub Issueを作成 (gh issue create)
2. ブランチを作成 (git checkout -b feature/#<issue番号>-説明)
3. 実装とテストをセットで作り、コミット
4. リモートにプッシュ (git push -u origin <ブランチ名>)
5. Pull Requestを作成 (gh pr create)
6. ユーザーの確認後にマージ (gh pr merge)
```

- GitHub のリポジトリは `mako-19960920/RaiseTimeLine`。`main` は保護していて、直接プッシュできない（管理者も同じ）。マージしたブランチは自動で消える
- **マージは、ユーザーに確認してから行う**
- コミット・Pull Request の前に、`quality-check` スキル（`.claude/skills/quality-check/`）で確かめる

## 7. プロジェクトの概要

X（旧 Twitter）のような、テキスト中心のタイムライン型 SNS を、学習のために作る Web アプリ。複数の利用者が、短い文章（280文字まで）と画像1枚を投稿し、いいねとコメントで反応し合う。X との違いは、インプレッション数（閲覧数）を出さないことと、リツイート（リポスト）を作らないこと。

### 今の状態

- 設計書（`docs/`）と `README.md`、HTML・CSS・JavaScript だけのプロトタイプ（`prototype/`）、バックエンド（`backend/`）、画面（`frontend/`）、`docker-compose.yml` がある。設計書の7つの機能（認証・タイムライン・投稿・コメント・いいね・プロフィール/フォロー・ユーザー検索）は、すべて画面まで作ってあり、PC で動く。画像は S3 に保存し、CloudFront で配信する。`.env` に `S3_BUCKET` が無いときは、PC の `backend/uploads/`（Git の対象外）に置く
- `prototype/` は画面と操作の流れを確かめるためのもの。設計書を変えたら、プロトタイプも合わせて直す（本番のコードには使わない）
- `terraform/` にあるのは、画像用の S3・CloudFront・IAM だけ。EC2・RDS・ALB などは、デプロイするときに足す

### 設計書

| ファイル | 内容 |
| --- | --- |
| `docs/requirements.md` | 要件定義書（「3.5 API 共通ルール」「9. 制約事項」など） |
| `docs/features.md` | 機能要件定義書（機能一覧と、機能定義書へのリンク） |
| `docs/features/*.md` | 7つの機能定義書（認証・タイムライン・投稿・コメント・いいね・プロフィール・ユーザー検索） |
| `docs/screen-design.md` | 画面設計書（11画面。ほかの文書では `SCR-01`〜`SCR-11` と書く） |
| `docs/database-design.md` | データベース設計書（ER 図・テーブル定義・インデックス・制約） |
| `docs/tech-stack.md` | 技術スタック |
| `docs/infrastructure.md` | インフラ構成（AWS） |
| `docs/testing.md` | テストの考え方（種類・視点・書き方・今あるテスト） |
| `docs/logging.md` | ログ設計書（形式・項目・レベル・リクエストの追跡・出さない情報・出すログの一覧） |
| `docs/monitoring.md` | 運用監視設計書（目的と方針・監視項目と優先度・SLI と SLO・RED メトリクス・アラートと暫定の閾値・障害対応のフロー・Runbook・ポストモーテム・見直し） |

- 設計書は、講義と同じ形・同じ文言にそろえている。講義の文言を変えるときは、理由をユーザーに説明してから変える
- 機能定義書は、7つとも5章の形（機能概要・機能要件・ユースケース・バリデーションルール・エラーケース）にする
- 設計を変えたときは、関係する文書（要件定義書・機能定義書・画面設計書・データベース設計書・README）をまとめて直し、数字や名前を食い違わせない

### 技術スタック

| 層 | 技術 |
| --- | --- |
| フロントエンド | React 19.2 + TypeScript 5.9 + Vite 7.3 + Material UI 7.3（npm） |
| バックエンド | Java 25 + Spring Boot 4.0.3 + Gradle 9.3.1 |
| データベース | PostgreSQL 17 |
| インフラ | AWS（EC2 + RDS + ALB + S3、画像の配信に CloudFront）+ Terraform |

追加のライブラリ（Spring Security、Flyway など）は `docs/tech-stack.md` の「6. 追加ライブラリ」にある。

## 8. サーバーのポート（必ず守る）

開発中（PC）は、次のポートで動かす。TaskManagement（5433 / 8080 / 5173）と同時に動かせるよう、番号をずらしている。

| 役割 | ポート | 書く場所 |
| --- | --- | --- |
| DB（PostgreSQL / Docker） | 5434 | `docker-compose.yml`（`5434:5432`） |
| API（Spring Boot） | 8081 | `backend/src/main/resources/application.yml`（`server.port`） |
| 画面（Vite + React） | 5174 | `frontend/vite.config.ts`（`server.port` と `strictPort: true`） |

- 親フォルダの `RaiseTech/CLAUDE.md` にあるポート（5433 / 8080 / 5173）と `start-servers` の説明は、TaskManagement 用。RaiseTimeLine では、上のポートを使う
- ポートは設定ファイルにだけ書く。`--port`、`--server.port`、`SERVER_PORT=` などで変えない
- ポートが使用中なら、そのポートを使っているプロセスを止めて、決められたポートで起動する。別のポートに逃がさない
- 起動・再起動は、`npm run dev` や `gradlew bootRun` を直接動かさず、RaiseTimeLine の `start-servers` スキル（`.claude/skills/start-servers/`）を使う

## 9. 守ること

- 見つけた問題は、勝手に直さず報告して、ユーザーの指示を待つ
- AWS に接続しない。`terraform plan`・`apply`・`destroy` と `aws` コマンドは、ユーザーが指示したときだけ使う
- 秘密のファイル（`.env`、`terraform/*.tfvars`、`terraform/*.tfstate`、`~/.aws/`、`~/.ssh/` の鍵）の中身を読まない・出さない。データベースのパスワードや `JWT_SECRET` などは、コードと Git に書かず、環境変数で渡す
- TaskManagement など、ほかのプロジェクトのファイルは変更しない

## 10. 説明のしかた

- ユーザーは RaiseTech 受講中の未経験者。日本語で、一つずつ丁寧に説明する
- 回答・説明・確認の質問・選択肢・計画は日本語で書く。設計書とコードのコメントも日本語で書く
