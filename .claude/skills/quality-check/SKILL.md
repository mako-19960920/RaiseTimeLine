---
name: quality-check
description: RaiseTimeLine（X のようなタイムライン型 SNS）の品質チェックを行う。設計書（docs/・README.md）の整合性（画面番号、入力の決まりの数字、機能定義書の5章の形、ポート、API のパス、DB の制約、リンク）を中心に、frontend/・backend/・terraform/ ができていればそのコマンドとレビューも行い、✅/⚠/❌ の表で日本語で報告する。「品質チェック」「チェックして」「レビューして」「設計書を見て」「ドキュメントと合っている？」「食い違いはない？」「コミット・PR の前に確かめて」「Terraform を見て」「セキュリティグループは大丈夫？」など、RaiseTimeLine の docs/ やコードを変えたあとに品質を確かめるときは、スキル名を言われなくても必ずこのスキルを使う。見つけた問題は直さずに報告する。
---

# 品質チェック（RaiseTimeLine）

設計書やコードを変えたあとに、コマンドと、ファイルを読んで確かめるレビューで品質を確かめて報告する。

今は `docs/`・`README.md`・`backend/`・`frontend/` と、画像用の S3・CloudFront・IAM だけの `terraform/` がある。5.3 の ALB・EC2・RDS などは、作ってから対象にする。

## 守ること（理由つき）

- **見つけた問題は直さない。報告して、ユーザーの指示を待つ。** ユーザーは RaiseTech 受講中の未経験者で、変更を1つずつ確かめながら進めている。勝手に直すと、何が変わったのかが分からなくなる。直すときは、ユーザーの指示のあとにイシューを立て、ブランチを切って進める。
- **AWS に接続しない。** `terraform plan`・`apply`・`destroy`・`import`・`refresh` と、`aws` コマンドは使わない。料金がかかる操作や、権限・認証にかかわる操作は、ユーザーが指示したときだけ行う決まりだから。`terraform fmt`・`validate`・`init -backend=false` は AWS に接続しないので使ってよい。
- **秘密のファイルの中身を読まない・出さない。** 次のファイルは、`.gitignore` で Git から外れているかだけを確かめ、中身は開かない。報告にも、IP アドレス・AWS アカウント番号・パスワード・アクセスキー・JWT の鍵を書かない。
  - `.env`、`.env.*`（`DB_PASSWORD`・`JWT_SECRET` などの環境変数）
  - `terraform/terraform.tfvars`（自宅の IP など）
  - `terraform/terraform.tfstate`、`terraform/terraform.tfstate.backup`（RDS のパスワードなど）
  - `~/.aws/`、`~/.ssh/` の秘密鍵
- **サーバーを直接起動しない。ポートを変えない。** DB 5434・API 8081・画面 5174 は固定（`README.md` の「ポート（変えないこと）」）。起動が要るときは `start-servers` スキルを使う。`npm run dev`・`gradlew bootRun` を直接は動かさない。
- **1つが失敗しても、残りのチェックも続ける。** 全部の結果がそろっていると、ユーザーは何を直せばよいかを一度に判断できる。
- **フォルダがまだ無い対象は飛ばす。** 「対象なし（まだ作っていない）」と報告する。無いことを ❌ にしない。

## 1. 対象を決める

`RaiseTimeLine` フォルダで、変わったファイルを見る。

```bash
git status --short
git diff --name-only main...HEAD
```

| 変わった場所 | 対象 |
| --- | --- |
| `docs/`、`README.md` | 設計書の整合性（2） |
| `frontend/` | フロントエンド（3）と、設計書との整合性（6） |
| `backend/` | バックエンド（4）と、設計書との整合性（6） |
| `terraform/` | Terraform（5）と、設計書との整合性（6） |
| `docker-compose.yml`、`.gitignore`、`.claude/` | 全部 |

- ユーザーが「全体」「全部」と言ったときは、あるものを全部対象にする。
- 対象を絞ったときは、何を対象にして何を外したかを、始める前に一言伝える。

## 2. 設計書の整合性

設計書どうしと README を見比べる。食い違いは、両方のファイルと行番号を付けて報告する。どちらが正しいかは決めつけず、「どちらに合わせるか」をユーザーに聞く。

文書の一覧：

| 文書 | 内容 |
| --- | --- |
| `docs/requirements.md` | 要件定義書（「3.5 API 共通ルール」、「9. 制約事項」など） |
| `docs/features.md` | 機能要件定義書（機能一覧と、機能定義書へのリンク） |
| `docs/features/*.md` | 7つの機能定義書（認証・タイムライン・投稿・コメント・いいね・プロフィール・ユーザー検索） |
| `docs/screen-design.md` | 画面設計書（画面一覧・ワイヤーフレーム・画面遷移図・画面要件） |
| `docs/database-design.md` | データベース設計書（ER 図・テーブル定義・インデックス・制約） |
| `docs/tech-stack.md` | 技術スタック |
| `docs/infrastructure.md` | インフラ構成 |
| `docs/testing.md` | テストの考え方（種類・視点・書き方・今あるテスト） |
| `docs/logging.md` | ログ設計書（形式・項目・レベル・リクエストの追跡・出さない情報・出すログの一覧） |
| `docs/monitoring.md` | 運用監視設計書（目的と方針・監視項目と優先度・SLI と SLO・RED メトリクス・アラートと暫定の閾値・障害対応のフロー・Runbook・ポストモーテム・見直し） |
| `README.md` | 全体のまとめ（主な機能・技術スタック・プロジェクト構成・できること・画面・API・ポート・秘密の値） |

### 2.1 画面

- 画面は11個。No と名前が、`docs/screen-design.md` の「1. 画面一覧」と `README.md` の「画面」の表で合っているか
- ほかの文書で `SCR-01`〜`SCR-11` と書いたとき、番号と画面が合っているか（例：SCR-11 は削除確認ダイアログ）。12 以上の番号が無いか
- 機能定義書に出てくる画面の名前が、画面一覧の名前と合っているか

### 2.2 入力の決まり（数字）

次の数字が、要件定義書・機能定義書の「4. バリデーションルール」・画面設計書・データベース設計書・README でそろっているか。

| 項目 | 決まり |
| --- | --- |
| ユーザー名 | 必須、2〜30文字、英数字・アンダースコア、重複不可 |
| パスワード | 必須、8文字以上72文字以内（全角は1文字を3文字分と数える）、英数字を含む |
| メールアドレス | 必須、メール形式、最大255文字、重複不可 |
| 投稿テキスト | 必須、1〜280文字 |
| 投稿の画像 | 任意、1枚まで、JPG・PNG形式、最大5MB |
| コメント・返信 | 必須、1〜280文字 |
| 表示名 | 必須、1〜50文字 |
| 自己紹介 | 任意、最大160文字 |
| アイコン画像 | 任意、JPG・PNG形式、最大5MB |
| アクセストークン（JWT） | 有効期限15分、`localStorage` に保存する |
| リフレッシュトークン | 有効期限7日、HttpOnly Cookie に保存する。1回使うと無効になる |

探すときは、次のように数字で grep すると、書いてある場所をまとめて見られる。

```bash
grep -rn "280\|5MB\|160\|50文字\|30文字\|8文字\|72文字\|255\|15分\|7日" docs README.md
```

### 2.3 機能定義書の形

- `docs/features/` の7つが、どれも講義と同じ5章の形になっているか

  | 章 | 名前 |
  | --- | --- |
  | 1 | 機能概要 |
  | 2 | 機能要件 |
  | 3 | ユースケース |
  | 4 | バリデーションルール |
  | 5 | エラーケース |

  ```bash
  grep -n "^## " docs/features/*.md
  ```

- 講義の形に無いもの（API の節、シーケンス図、要件 ID など）が入っていないか（入っていたら ⚠）
- `docs/features.md` の表から、7つの機能定義書へのリンクがあるか

### 2.4 講義と同じ文言にした部分

次の部分は、講義と同じ文言にしている。理由の書かれていない言い換えや削除があれば ⚠ にする。

- `docs/screen-design.md` の「4. 画面要件」
- `docs/tech-stack.md` の「1. フロントエンド」〜「5. 開発ツール」（「6. 追加ライブラリ」は RaiseTimeLine で足したもの）
- `docs/features/` の認証・タイムライン・いいね（ほぼ講義の文言のまま）

### 2.5 ポート

- 開発中（PC）のポートが、どこでも DB 5434・API 8081・画面 5174 になっているか
- `docs/infrastructure.md` の 8080 は、**AWS の EC2 の中**の Spring Boot のポートなので、食い違いではない。開発中のポートと混ざった書き方になっていないかだけを見る

### 2.6 API

- `README.md` の「API」の表のパスと、機能定義書・画面設計書に出てくる操作が合っているか（たとえば、画面にある操作に API が無い、など）
- エラーの形（`{ "status": ..., "message": ... }`）とステータス（400・401・403・404・409）が、`README.md` と `docs/requirements.md` の「3.5 API 共通ルール」で合っているか
- 機能定義書の「5. エラーケース」が、3.5 のステータスで表せるか

### 2.7 データベース

- `docs/database-design.md` の制約（`CHECK`・`UNIQUE`・`NOT NULL`・外部キー）が、2.2 の入力の決まりと合っているか（例：`username` の `CHECK` が 2〜30文字・英数字とアンダースコアになっているか）
- 削除したときの動き（投稿を消すとコメントといいねも消える、コメントを消すと返信とコメントへのいいねも消える）が、機能定義書と `ON DELETE` で合っているか
- テーブルが7つ（`users`・`posts`・`comments`・`likes`・`comment_likes`・`follows`・`refresh_tokens`）で、README の「データベース」の表と合っているか
- いいね数・コメント数・フォロー数・フォロワー数を、テーブルに列として持っていないか（読むたびに数える設計）

### 2.8 対象外のもの

- `docs/requirements.md` の「8. 将来の拡張候補」「9. 制約事項」と README の「作らないもの」が合っているか
- 対象外にしたもの（インプレッション数、リツイート、パスワードの変更、退会など）が、機能定義書や画面設計書に入り込んでいないか

### 2.9 リンクと図

- 変わった Markdown の相対リンクの先が、すべてあるか

  ```bash
  python - <<'EOF'
  import re, pathlib
  bad = []
  for md in [pathlib.Path("README.md"), *pathlib.Path("docs").rglob("*.md"), *pathlib.Path(".claude").rglob("*.md")]:
      for link in re.findall(r"\]\(([^)#\s]+)(?:#[^)]*)?\)", md.read_text(encoding="utf-8")):
          if link.startswith(("http://", "https://", "mailto:")):
              continue
          if not (md.parent / link).exists():
              bad.append(f"{md}: {link}")
  print("\n".join(bad) or "links ok")
  EOF
  ```

- Mermaid の図（画面遷移図、ER 図、README の「しくみ」）は、機械では正しく表示されるか確かめられない。「確かめていないこと」に書き、Cursor のプレビューか GitHub で見てもらうよう伝える

## 3. フロントエンド（`frontend/` ができたら）

`RaiseTimeLine/frontend` で動かす。`node_modules` が無いときは、`npm ci` をしてよいかをユーザーに聞く。

- テストの道具は Vitest（`npm test`）。整形・Lint の道具は、まだ決めていない。`package.json` の `scripts` を読み、**あるものだけ**を次の順に動かす。無いものは「スクリプトなし」と報告する

  | 順 | よくあるスクリプト名 | 確かめること |
  | --- | --- | --- |
  | 1 | `format:check` | 整形されているか |
  | 2 | `lint` | Lint の指摘が 0 件か |
  | 3 | `typecheck` | TypeScript の型のエラーが無いか |
  | 4 | `test` | Vitest のテストが通るか（件数も報告する。`no tests` は、1件も動いていないので失敗とみなす） |
  | 5 | `build` | ビルドできるか（`dist/` は Git の対象外） |

- 道具を決めたら、この表に道具の名前を書き足す
- `frontend/vite.config.ts` で、`server.port` が 5174、`strictPort: true`、`/api` の転送先が `http://localhost:8081` になっているか

## 4. バックエンド（`backend/` ができたら）

`RaiseTimeLine/backend` で、PowerShell から動かす。Claude Code の環境では、今のフォルダのコマンドを名前だけでは探さないので、`.\gradlew.bat` と書く。

```powershell
cmd /c "docker info >nul 2>&1"; "docker exit=$LASTEXITCODE"   # 0 なら Docker が動いている
.\gradlew.bat check --rerun-tasks
```

- **最初に Docker が動いているかを確かめる。** データベースを使うテスト（Testcontainers など）は、Docker が止まっていると失敗ではなく「飛ばし」になり、見た目は成功してしまうことがある。止まっていたら ⚠ として報告し、Docker Desktop を起動してよいかを聞く。
- **`--rerun-tasks` を付ける。** 付けないと、前回の結果を使い回して（`UP-TO-DATE`）、テストが1件も動かないことがある。
- 終わったら、テストの件数（成功・失敗・飛ばし）を `build/test-results/test/*.xml` から数えて報告する。

  ```powershell
  $t = 0; $f = 0; $s = 0
  Get-ChildItem build\test-results\test\*.xml | ForEach-Object { [xml]$x = Get-Content $_ -Encoding UTF8; $t += [int]$x.testsuite.tests; $f += [int]$x.testsuite.failures + [int]$x.testsuite.errors; $s += [int]$x.testsuite.skipped }
  "tests=$t failures=$f skipped=$s"
  ```

- 設定も読んで確かめる
  - `application.yml` の `server.port` が 8081
  - データベースの接続先・パスワード・`JWT_SECRET`・`S3_BUCKET`・`IMAGE_BASE_URL` を、直接書かずに環境変数から読んでいるか
  - `spring.servlet.multipart.max-file-size` が 5MB、`max-request-size` が 6MB
  - CORS で許可しているのが `http://localhost:5174` だけか
  - テーブルの作成が Flyway のマイグレーション（`db/migration/`）で、`docs/database-design.md` と合っているか

## 5. Terraform（`terraform/` ができたら）

### 5.1 コマンド

`RaiseTimeLine/terraform` で動かす。どれも AWS には接続しない。

| 順 | コマンド | 確かめること |
| --- | --- | --- |
| 1 | `terraform fmt -check -recursive -diff` | 整形されているか（ずれていたら差分が出る） |
| 2 | `terraform init -backend=false -input=false` | `.terraform/` が無いときだけ。provider をダウンロードするだけで、state も AWS も触らない |
| 3 | `terraform validate -no-color` | 書き方と参照が正しいか（`terraform.tfvars` は読まない） |

### 5.2 ベストプラクティス

`terraform/*.tf` などを読んで確かめる。見つけたものは、ファイルと行番号を付けて報告する。

- Terraform と provider の版に範囲の指定がある（`required_version`、`required_providers` の `version`）
- `.terraform.lock.hcl` が Git に入っている
- `variable` に `type` と `description` がある。ユーザーが入れる値（管理者の IP など）に `validation` がある
- IP アドレス・アカウント番号・AMI の ID・パスワードを、コードに直接書いていない
- タグ：`default_tags` と、各リソースの `Name`
- `output` に `description` がある。秘密の値は `sensitive = true`
- Git の除外：次のコマンドで確かめる（中身は開かない）

  ```bash
  git check-ignore -v terraform/terraform.tfvars terraform/terraform.tfstate terraform/terraform.tfstate.backup terraform/.terraform/
  git ls-files terraform
  ```

- ファイルの分け方が、`docs/infrastructure.md` の「6. Terraform ディレクトリ構成」と合っている
- コメントが今のコードと合っている

### 5.3 設計との見比べ（`docs/infrastructure.md`）

| 観点 | 確かめること |
| --- | --- |
| ネットワーク | パブリック・プライベートのサブネットが、2つの AZ に1つずつ（合わせて4つ）ある |
| ALB | インターネットから受けるのは 443（HTTPS）と 80（HTTPS へリダイレクト）だけ。証明書は ACM |
| EC2 | 受けるのは、ALB のセキュリティグループからの 80 番と、管理者 IP からの 22 番だけ。インターネットから直接は受けない |
| EC2 の中 | Spring Boot の 8080 番は、外に開けていない（Nginx から localhost で渡すだけ） |
| RDS | プライベートサブネットにあり、`publicly_accessible = false`。5432 番は、送り元を IP ではなく EC2 のセキュリティグループで指定している |
| S3 | パブリックアクセスをブロックしている。読めるのは CloudFront（OAC）だけ、書けるのは API 用の IAM ロール（EC2 用と、開発中の PC 用）だけ |
| IAM | EC2 は IAM ロールで S3 を使い、アクセスキーを使っていない |
| 暗号化 | EBS と RDS のストレージが暗号化されている |
| メタデータ | EC2 のメタデータが IMDSv2 だけ（`http_tokens = "required"`） |
| 秘密 | RDS のパスワードや `JWT_SECRET` を、変数の `default` やコード、`user_data` に書いていない |

セキュリティグループで、入ってくる通信に `0.0.0.0/0`・`::/0` が使えるのは ALB の 443 と 80 だけ。それ以外にあれば ❌ にする。

### 5.4 費用

- ALB と CloudFront は、設計で決めたもの（`docs/infrastructure.md` の「設計方針」）なので ❌ にしない。「✅（設計どおり）」と書き、費用がかかることだけを一言添える
- NAT Gateway が無いか（設計に無い。あれば ❌）
- インスタンスの大きさが、`docs/infrastructure.md` の「2. AWS サービス一覧」（EC2 t2.micro、RDS db.t4g.micro）と合っているか
- 設計書に理由が書かれていない、費用のかかるもの（Multi-AZ の RDS、Elastic IP など）があれば ⚠ にする

## 6. 設計書と実装の整合性（コードができたら）

文書に書いたことと、実際のコード・設定を見比べる。

| 文書 | 見比べる先 | 確かめること |
| --- | --- | --- |
| `docs/features/*.md` の「4. バリデーションルール」 | バックエンドの入力チェック（Bean Validation）、画面の入力チェック | 2.2 の数字 |
| `docs/features/*.md` の「5. エラーケース」、`docs/requirements.md` の「3.5」 | バックエンドのエラー処理 | ステータスとエラーの形、メッセージ |
| `docs/database-design.md` | Flyway のマイグレーション | テーブル・列・型・制約・インデックス |
| `docs/screen-design.md` | `frontend/` の画面 | 画面の数と名前、画面遷移 |
| `README.md` の「API」 | バックエンドのコントローラー | メソッドとパス |
| `docs/tech-stack.md` | `frontend/package.json`、`backend/build.gradle.kts`、`terraform/` の版の指定 | ライブラリと道具の版 |
| `docs/infrastructure.md` | `terraform/` | 5.3 の内容 |
| `README.md` | 実際のフォルダ・ファイル・コマンド | フォルダ構成、コマンドの書き方、リンク先があるか |

## 7. 報告

日本語で、未経験者にも分かる言葉で書く。この形を使う。

```markdown
## 品質チェックの結果（対象：設計書）

### まとめ
| 対象 | 結果 | ひとこと |
| --- | --- | --- |
| 設計書の整合性 | ⚠ | 自己紹介の文字数が1か所だけ違う |
| フロントエンド | - | 対象なし（まだ作っていない） |
| バックエンド | - | 対象なし（まだ作っていない） |
| Terraform | - | 対象なし（まだ作っていない） |

### コマンドの結果
| 対象 | コマンド | 結果 | メモ |
| --- | --- | --- | --- |

### レビューの結果
| 観点 | 項目 | 結果 | 根拠（ファイル:行） |
| --- | --- | --- | --- |

### 指摘の一覧
| # | 重さ | ファイル:行 | 内容 | 直し方の案 |
| --- | --- | --- | --- | --- |

### 確かめていないこと
（飛ばしたものと、その理由。Mermaid の図など）

### 次の一歩
直すかどうかを決めていただければ、イシューを立てて1つずつ直します。
```

結果の記号：

| 記号 | 意味 |
| --- | --- |
| ✅ | 問題なし（設計どおりのものも含む） |
| ⚠ | 動くが、確かめたい・相談したいこと（文書どうしの小さなずれ、講義の文言からの変更、飛ばしたテストなど） |
| ❌ | 失敗した、または直すべきこと（コマンドの失敗、文書どうしで決まりが矛盾している、インターネットへの不要な開放、秘密の混入など） |
| - | 対象なし（まだ作っていない） |

- 指摘には、ファイルと行番号、なぜ問題か、直し方の案を付ける
- 秘密の値は書かない。「`.env` は Git から除外されている」のように、状態だけを書く
- 最後に、直すかどうかをユーザーに聞いて止まる
