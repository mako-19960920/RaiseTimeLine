---
name: quality-check
description: タスクボード（TaskManagement）の品質チェックを行う。フロントエンド（整形・Lint・型・テスト・ビルド）、バックエンド（gradlew check）、Terraform（infra/ の fmt・validate と、ベストプラクティス・セキュリティグループ・セキュリティ設定・費用・ドキュメントと実装の整合性のレビュー）を確かめ、✅/⚠/❌ の表で報告する。「品質チェック」「チェックして」「レビューして」「コミット・PR の前に確かめて」「CI が通るか見て」「Terraform を見て」「セキュリティグループは大丈夫？」「ドキュメントと合っている？」など、コードや infra/ や docs/ を変えたあとに品質を確かめるときは、スキル名を言われなくても必ずこのスキルを使う。見つけた問題は直さずに報告する。
---

# 品質チェック（フロントエンド・バックエンド・Terraform）

コードを変えたあとに、CI と同じコマンドと、コードを読んで確かめるレビューで、品質を確かめて報告する。

## 守ること（理由つき）

- **見つけた問題は直さない。報告して、ユーザーの指示を待つ。** ユーザーは RaiseTech 受講中の未経験者で、変更を 1 つずつ確かめながら進めている。勝手に直すと、何が変わったのかが分からなくなる。直すときは、ユーザーの指示のあとに Issue を立てて進める。
- **AWS に接続しない。** `terraform plan`・`apply`・`destroy`・`import`・`refresh`、`aws` コマンドは使わない。料金がかかる操作や、権限・認証にかかわる操作は、ユーザーが指示したときだけ行う決まりだから。`terraform fmt`・`validate`・`init -backend=false` は AWS に接続しないので使ってよい。
- **機密のファイルの中身を読まない・出さない。** 次のファイルは、`.gitignore` で Git から外れているかだけを確かめ、中身は開かない。報告にも、IP アドレス・AWS アカウント番号・パスワード・アクセスキーを書かない。
  - `infra/terraform.tfvars`（自宅の IP）
  - `infra/terraform.tfstate`、`infra/terraform.tfstate.backup`（RDS のパスワード）
  - `~/.aws/`、`~/.ssh/` の秘密鍵、`.env`
- **サーバーを直接起動しない。ポートを変えない。** DB 5433・API 8080・画面 5173 は固定（`CLAUDE.md`、`start-servers` スキル）。E2E テストは `scripts/e2e.ps1` だけで動かす。このスクリプトは、決められたポートでサーバーを起動し、E2E 用のデータベースを使う。`npm run dev`・`gradlew bootRun`・`npx playwright test` を直接は動かさない。
- **1 つが失敗しても、残りのチェックも続ける。** 全部の結果がそろっていると、ユーザーは何を直せばよいかを一度に判断できる。

## 1. 対象を決める

`TaskManagement` フォルダで、変わったファイルを見る。

```bash
git status --short
git diff --name-only main...HEAD
```

| 変わった場所 | 対象 |
| --- | --- |
| `frontend/` | フロントエンド（2） |
| `backend/` | バックエンド（3） |
| `infra/` | Terraform（4〜8） |
| `docs/`、`README.md` | ドキュメントと実装の整合性（8）。関係する対象のコマンドも動かす |
| `.github/workflows/`、`docker-compose.yml`、`scripts/` | 全部 |

- ユーザーが「全体」「全部」と言ったときは、全部の対象と E2E テスト（9）を行う。
- 対象を絞ったときは、何を対象にして何を外したかを、始める前に一言伝える。

## 2. フロントエンド

`TaskManagement/frontend` で、CI と同じ順に動かす。`node_modules` が無いときは、`npm ci` をしてよいかをユーザーに聞く。

| 順 | コマンド | 確かめること |
| --- | --- | --- |
| 1 | `npm run format:check` | Prettier で整形されているか |
| 2 | `npm run lint` | Oxlint の指摘が 0 件か |
| 3 | `npm run typecheck` | 型のエラーが無いか（アプリと E2E の両方） |
| 4 | `npm test` | Vitest のテスト（件数も報告する） |
| 5 | `npm run build` | ビルドできるか（`dist/` は Git の対象外） |

## 3. バックエンド

`TaskManagement/backend` で、PowerShell から動かす。Claude Code の環境では、今のフォルダのコマンドを名前だけでは探さないので、`.\gradlew.bat` と書く。Bash から `cmd //c gradlew.bat` で呼ぶと動かなかったことがある。

```powershell
cmd /c "docker info >nul 2>&1"; "docker exit=$LASTEXITCODE"   # 0 なら Docker が動いている
.\gradlew.bat check --rerun-tasks
```

- **最初に Docker が動いているかを確かめる。** `TaskDatabaseIntegrationTest` は Testcontainers で PostgreSQL を立てる。Docker が止まっていると、このテストは失敗ではなく「飛ばし」になり、見た目は成功してしまう。止まっていたら ⚠ として報告し、Docker Desktop を起動してよいかを聞く。
- **`--rerun-tasks` を付ける。** 付けないと、前回の結果を使い回して（`UP-TO-DATE`）、テストが 1 件も動かないことがある（2026-12-02 に実際に起きた）。
- 終わったら、テストの件数（成功・失敗・飛ばし）を `build/test-results/test/*.xml` から数えて報告する。

```powershell
$t = 0; $f = 0; $s = 0
Get-ChildItem build\test-results\test\*.xml | ForEach-Object { [xml]$x = Get-Content $_ -Encoding UTF8; $t += [int]$x.testsuite.tests; $f += [int]$x.testsuite.failures + [int]$x.testsuite.errors; $s += [int]$x.testsuite.skipped }
"tests=$t failures=$f skipped=$s"
```

`gradlew.bat check` には、テスト・Checkstyle・Spotless（整形）・コンパイラの警告（`-Werror`）が入っている。

## 4. Terraform（コマンド）

`TaskManagement/infra` で動かす。どれも AWS には接続しない。

| 順 | コマンド | 確かめること |
| --- | --- | --- |
| 1 | `terraform fmt -check -recursive -diff` | 整形されているか（ずれていたら差分が出る） |
| 2 | `terraform init -backend=false -input=false` | `.terraform/` が無いときだけ。provider をダウンロードするだけで、state も AWS も触らない |
| 3 | `terraform validate -no-color` | 書き方と参照が正しいか（`terraform.tfvars` は読まない） |

## 5. Terraform：ベストプラクティス

`infra/*.tf`、`infra/user_data.sh`、`infra/.gitignore`、`infra/.gitattributes`、`infra/.terraform.lock.hcl` を読んで確かめる。見つけたものは、ファイルと行番号を付けて報告する。

- Terraform と provider の版に範囲の指定がある（`required_version`、`required_providers` の `version`）
- `.terraform.lock.hcl` が Git に入っている（`git ls-files infra/.terraform.lock.hcl`）
- `variable` に `type` と `description` がある。ユーザーが入れる値（`my_ip_cidr`）に `validation` がある
- IP アドレス・アカウント番号・AMI の ID・パスワードを、コードに直接書いていない（リージョンなども変数にしている）
- タグ：`default_tags` と、各リソースの `Name`
- `output` に `description` がある。秘密の値（`db_password`）は `sensitive = true`
- Git の除外：次のコマンドで、4 つとも除外されていることを確かめる（中身は開かない）

  ```bash
  git check-ignore -v infra/terraform.tfvars infra/terraform.tfstate infra/terraform.tfstate.backup infra/.terraform/
  git ls-files infra
  ```

- `user_data.sh` の改行が LF（`git ls-files --eol infra/user_data.sh` が `i/lf`）で、最初に `set -euxo pipefail` がある
- セキュリティグループのルールは、新しい書き方（`aws_vpc_security_group_ingress_rule` など）にそろっていて、`aws_security_group` の中の `ingress {}` と混ざっていない
- コメントが今のコードと合っている（作っていた途中の説明が残っていない）

## 6. Terraform：セキュリティグループ

- 入ってくる通信に、`0.0.0.0/0` と `::/0` が無い
- 開けているのは、EC2 の 22 番（SSH）と 80 番（HTTP）だけで、どちらも送り元が `var.my_ip_cidr`（`/32` の入力チェックつき）
- 8080 番（Spring Boot）・5173 番（Vite）・5432 番（PostgreSQL）を、インターネットに開けていない
- RDS の 5432 番は、送り元を IP ではなく EC2 のセキュリティグループ（`referenced_security_group_id`）で指定している
- 出ていく通信：EC2 はすべて許可（ソフトのインストールのため。設計どおり）、RDS はルールなし
- セキュリティグループとルールに `description` がある

## 7. Terraform：セキュリティ設定と費用

セキュリティ：

- RDS が `publicly_accessible = false` で、プライベートサブネットにある
- プライベートサブネットに、インターネットゲートウェイへのルートが付いていない
- EBS（`root_block_device`）と RDS（`storage_encrypted`）が暗号化されている
- EC2 のメタデータが IMDSv2 だけ（`http_tokens = "required"`）
- RDS のパスワードは `random_password` で作り、変数の `default` やコードに書いていない
- キーペアは公開鍵（`.pub`）だけを登録している
- `user_data.sh` に、パスワードや鍵などの秘密が入っていない

費用（無料プランのクレジットを減らしすぎないため）：

- NAT Gateway・Elastic IP・ロードバランサーが無い
- t3 の `cpu_credits = "standard"`
- `multi_az = false`、`max_allocated_storage` を書いていない（ディスクが自動で増えない）
- インスタンスの大きさが、`docs/infrastructure.md` と `docs/tech-stack.md` に書いた方針と合っている

### 設計で決めたこと（❌ にしない）

次は学習用の環境として決めたことで、`docs/infrastructure.md` に理由がある。「✅（設計どおり）」として報告する。ドキュメントに理由が書かれていないときだけ ⚠ にする。

- EC2 の出ていく通信をすべて許可
- RDS の自動バックアップなし（`backup_retention_period = 0`）、`skip_final_snapshot = true`、`deletion_protection = false`
- 1 台・1 つの AZ、HTTPS なし、state は PC に置く（S3 を使わない）
- RDS のディスクが gp2
- PC の Java 21 でビルドし、EC2 の Java 25 で動かす。EC2 の Node.js 22 は入れるだけで使わない

## 8. ドキュメントと実装の整合性

文書に書いたことと、実際のコード・設定を見比べる。食い違いは、両方のファイルと行番号を付けて報告する。

| 文書 | 見比べる先 | 確かめること |
| --- | --- | --- |
| `docs/infrastructure.md` | `infra/*.tf`、`infra/user_data.sh` | 部品と役割、ポート、通してよい通信の表、設計方針、作り方のコマンド、ファイル名 |
| `docs/requirements.md` の「8. 非機能要件」の「実行環境（AWS）」、「9. 技術選定」、「10. 対象外」 | `infra/`、`docs/infrastructure.md` | 構成（EC2 1 台・RDS 1 台・Nginx）、開けるポート、対象外のもの |
| `docs/tech-stack.md` の「インフラ（`infra/`）」 | `infra/versions.tf`、`infra/.terraform.lock.hcl`、`infra/user_data.sh`、`infra/variables.tf` | Terraform・provider の版、Java・Node.js の版、PostgreSQL の版 |
| `docs/tech-stack.md` のバックエンド・フロントエンド | `backend/build.gradle.kts`、`frontend/package.json`、`frontend/package-lock.json` | ライブラリの版 |
| `README.md` | 実際のフォルダ・ファイル・コマンド | フォルダ構成、コマンドの書き方（パスの `\` 抜けなど）、リンク先があるか |

リンクが切れていないかは、変わった Markdown の相対リンクの先が存在するかで確かめる。

## 9. E2E テスト（「全体」のときだけ）

時間がかかり（数分）、サーバーを起動し直すので、「全体」と言われたときだけ動かす。

1. 始める前に、ユーザーに次の 2 つを一言伝える。
   - 8080 と 5173 で動いているサーバーは、止めてから起動し直される
   - Docker Desktop が要る
2. `TaskManagement` フォルダで、タイムアウトを 10 分にして動かす。

   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\e2e.ps1
   ```

   スクリプトは、E2E 用のデータベース（`taskboard_e2e`）を作り直し、`start-servers.ps1` で決められたポートで起動してから、Playwright（Edge）を動かす。最後は、いつものデータベースで起動し直す。いつものデータは書き換えない。
3. 終わったあとも、サーバーは動いたままになる。そのことを報告に書く。
4. 失敗したときは、`logs/` の新しいログと、`frontend` で `npx playwright show-report` を打つと結果を見られることを伝える。直さない。

## 10. 報告

日本語で、未経験者にも分かる言葉で書く。この形を使う。

```markdown
## 品質チェックの結果（対象：フロントエンド・バックエンド・Terraform）

### まとめ
| 対象 | 結果 | ひとこと |
| --- | --- | --- |
| フロントエンド | ✅ | 5 つのコマンドがすべて成功。テスト 12 件 |
| バックエンド | ⚠ | 成功したが、Docker が止まっていて 1 件飛ばし |
| Terraform | ❌ | fmt でずれが 1 つ |

### コマンドの結果
| 対象 | コマンド | 結果 | メモ |
| --- | --- | --- | --- |

### レビューの結果（Terraform）
| 観点 | 項目 | 結果 | 根拠（ファイル:行） |
| --- | --- | --- | --- |

### 指摘の一覧
| # | 重さ | ファイル:行 | 内容 | 直し方の案 |
| --- | --- | --- | --- | --- |

### 確かめていないこと
（飛ばしたものと、その理由）

### 次の一歩
直すかどうかを決めていただければ、Issue を立てて 1 つずつ直します。
```

結果の記号：

| 記号 | 意味 |
| --- | --- |
| ✅ | 問題なし（設計どおりのものも含む） |
| ⚠ | 動くが、確かめたい・相談したいこと（ドキュメントのずれ、飛ばしたテストなど） |
| ❌ | 失敗した、または直すべきこと（コマンドの失敗、インターネットへの不要な開放、秘密の混入など） |

- 指摘には、ファイルと行番号、なぜ問題か、直し方の案を付ける
- 秘密の値は書かない。「`infra/terraform.tfvars` は Git から除外されている」のように、状態だけを書く
- 最後に、直すかどうかをユーザーに聞いて止まる
