# インフラ構成

## 1. 構成概要

### 設計方針

- AWS 上に EC2 + RDS + ALB + S3 の構成でデプロイする
- ALB を前段に配置し、EC2 へのトラフィックを分散する
- 画像ファイルは S3 に保存し、CloudFront を通してブラウザに届ける（S3 は非公開のままにする）
- ALB と RDS のため、パブリックサブネットとプライベートサブネットは、2つのアベイラビリティゾーン（AZ）に1つずつ作る
- HTTPS の証明書は ACM で作って ALB に付ける。ALB から EC2 へは HTTP で渡す
- EC2 上で Nginx + Spring Boot（バックエンド）+ React（フロントエンド）を同居させる

AWS でサーバーを構築するかどうか、EC2 の台数などの詳細は、インフラ設計時に決める。この文書は、その前提となる予定の構成である。

このうち、画像の保存と配信に使うもの（S3・CloudFront・IAM）は、`terraform/` で作ってある。EC2・RDS・ALB・VPC・ACM は、まだ作っていない。

HTTPS で公開するには、独自ドメインと ACM の証明書が要る。ドメイン（Route 53 で取るかなど）も、インフラ設計時に決める。

### アーキテクチャ図

```
                  ┌──────────────────────────────────────────────┐
                  │                     VPC                      │
  Internet        │  ┌────────────────────────────────────────┐  │
     │            │  │      Public Subnets (AZ-a / AZ-c)      │  │
     │            │  │                                        │  │
     ▼            │  │  ┌───────┐      ┌──────────────────┐   │  │
 ┌────────┐       │  │  │  ALB  │─────▶│       EC2        │   │  │
 │ Client │──────▶│  │  │ HTTPS │      │ ┌──────────────┐ │   │  │
 └────────┘       │  │  └───────┘      │ │    Nginx     │ │   │  │
                  │  │                 │ │     :80      │ │   │  │
                  │  │                 │ └──────┬───────┘ │   │  │
                  │  │                 │        ▼         │   │  │
                  │  │                 │ ┌──────────────┐ │   │  │
                  │  │                 │ │ Spring Boot  │ │   │  │
                  │  │                 │ │    :8080     │ │   │  │
                  │  │                 │ └──────────────┘ │   │  │
                  │  │                 │  React static    │   │  │
                  │  │                 │  /var/www/html   │   │  │
                  │  │                 └──────────────────┘   │  │
                  │  └────────────────────────────────────────┘  │
                  │                                              │
                  │  ┌────────────────────────────────────────┐  │
                  │  │     Private Subnets (AZ-a / AZ-c)      │  │
                  │  │                                        │  │
                  │  │  ┌────────────────┐                    │  │
                  │  │  │      RDS       │                    │  │
                  │  │  │ PostgreSQL 17  │                    │  │
                  │  │  │     :5432      │                    │  │
                  │  │  └────────────────┘                    │  │
                  │  └────────────────────────────────────────┘  │
                  └──────────────────────────────────────────────┘

                  ┌──────────────────────┐      ┌──────────────────────┐
                  │      CloudFront      │─────▶│          S3          │
                  │    Image delivery    │      │    Image storage     │
                  └──────────────────────┘      │  (icons / posts)     │
                                                └──────────────────────┘
```

- Client（ブラウザ）は ALB に HTTPS でアクセスし、ALB が EC2 の Nginx（:80）へ振り分ける
- Nginx は React の静的ファイル（`/var/www/html`）を返し、`/api/` を Spring Boot（:8080）へ渡す
- Spring Boot は RDS（PostgreSQL 17）を読み書きし、画像（アイコン・投稿）を S3 に保存する
- ブラウザは、画像を CloudFront から読む。S3 を直接は読まない
- サブネットは、図では1つずつ描いているが、実際は2つの AZ に1つずつ（合わせて4つ）作る。ALB と RDS は、2つの AZ にサブネットが無いと作れないためである
- 図の中の文字は、枠がずれないよう英語で書いている（React static = React の静的ファイル、Image storage = 画像ストレージ、Image delivery = 画像の配信）

## 2. AWS サービス一覧

| サービス | 用途 | スペック |
| --- | --- | --- |
| VPC | ネットワーク分離 | カスタム VPC（パブリック・プライベートのサブネットを、2つの AZ に1つずつ） |
| EC2 | アプリケーションサーバー | t2.micro（Amazon Linux 2023） |
| RDS | データベース | db.t4g.micro（PostgreSQL 17） |
| ALB | ロードバランサー | Application Load Balancer |
| S3 | 画像ストレージ | Standard（パブリックアクセスはブロック） |
| CloudFront | 画像の配信 | S3 を配信元にする（OAC で CloudFront だけが S3 を読める） |
| ACM | HTTPS の証明書 | ALB に付ける |
| IAM | アクセス制御 | 画像の保存と削除だけを許すポリシー（`raisetimeline-images-write`）を、EC2 用ロールと、開発中（PC）の API 用ロール（`raisetimeline-app-dev`）に付ける |

## 3. EC2 サーバー構成

| 項目 | 技術 | バージョン |
| --- | --- | --- |
| OS | Amazon Linux 2023 | 最新 |
| 言語 | Java（OpenJDK） | 25 |
| ランタイム | Node.js | 22 |
| Web サーバー | Nginx | 最新 |

## 4. Nginx 構成

### リバースプロキシ設定

- `/api/*` → Spring Boot（localhost:8080）にプロキシ
- `/` → React 静的ファイルを配信
- SPA 対応：存在しないパスは `index.html` にフォールバック
- 画像のアップロード（5MB まで）を通すため、`client_max_body_size` は 6MB にする。Spring Boot 側も、`application.yml` で `spring.servlet.multipart.max-file-size` を 5MB、`max-request-size` を 6MB にする（設定しないと 1MB までしか受け取らない）

### ディレクトリ構成（EC2 上）

```
/var/www/html/            # React ビルド成果物
/opt/app/                 # Spring Boot jar ファイル
/etc/nginx/conf.d/        # Nginx 設定ファイル
/etc/systemd/system/      # systemd サービス定義
```

### systemd サービス

- `raisetimeline.service`：Spring Boot アプリケーション
- データベースの接続先とパスワード（`DB_URL`、`DB_USERNAME`、`DB_PASSWORD`）、JWT の署名の鍵（`JWT_SECRET`）、S3 のバケット名（`S3_BUCKET`）、画像の URL の頭に付ける CloudFront の URL（`IMAGE_BASE_URL`）は、環境変数として渡す。コードと Git には書かない
- `COOKIE_SECURE` を `true` にする（リフレッシュトークンの Cookie を、HTTPS のときだけ送るようにする）
- `API_DOCS_ENABLED` を `false` にする（API 仕様書のページを、外の人に見せないようにする）
- `LOG_LEVEL` を `INFO`、`LOG_FORMAT` を `ecs`、`APP_ENV` を `production` にする（ログを JSON にし、DEBUG を出さない。[ログ設計書](logging.md) の「4. 環境ごとの切り替え」）

## 5. セキュリティ

| ポート | プロトコル | アクセス元 | 用途 |
| --- | --- | --- | --- |
| 443 | HTTPS | インターネット | ALB（HTTPS。証明書は ACM） |
| 80 | HTTP | インターネット | ALB（HTTPS へリダイレクト） |
| 80 | HTTP | ALB のみ | Nginx（EC2） |
| 8080 | HTTP | localhost | Spring Boot |
| 5432 | TCP | EC2 のみ | PostgreSQL（RDS） |
| 22 | SSH | 管理者 IP のみ | SSH 接続 |

- RDS はプライベートサブネットに置き、インターネットからは接続できない
- S3 はパブリックアクセスをブロックする。画像を読めるのは CloudFront（OAC）だけ、書き込めるのは API 用の IAM ロール（EC2 用と、開発中の PC 用）だけにする（アクセスキーは使わない）
- API に許すのは、バケットの `posts/`（投稿の画像）と `icons/`（アイコン画像）への保存と削除だけにする。管理者の権限は使わない。開発中（PC）は、AWS CLI のプロファイル `raisetimeline-app` で、開発用のロールになって使う
- S3 は、HTTPS ではない通信を断り、保存するときに暗号化する（SSE-S3）
- CloudFront とブラウザが画像のコピーを持つ時間は、1時間までにする（保存するときに `Cache-Control: public, max-age=3600` を付ける）。削除した画像は、URL を知っていれば、最長で1時間見えることがある
- EC2 はインターネットから直接は受けず、ALB からの 80 番だけを受ける

## 6. Terraform ディレクトリ構成

今あるのは、`main.tf`・`variables.tf`・`outputs.tf`・`s3.tf`・`cloudfront.tf`・`iam.tf`。ほかは、デプロイするときに足す。

```
terraform/
├── main.tf                # プロバイダー設定
├── variables.tf           # 変数定義
├── terraform.tfvars       # 変数値（Git 管理外）
├── outputs.tf             # 出力定義
├── vpc.tf                 # VPC・サブネット
├── security_groups.tf     # セキュリティグループ
├── alb.tf                 # ALB 設定
├── ec2.tf                 # EC2 インスタンス
├── rds.tf                 # RDS インスタンス
├── s3.tf                  # S3 バケット
├── cloudfront.tf          # CloudFront（画像の配信）
├── acm.tf                 # ACM 証明書
└── iam.tf                 # IAM ロール・ポリシー
```

## 7. デプロイ手順（概要）

1. バックエンドビルド

```bash
cd backend && ./gradlew build
```

2. フロントエンドビルド

```bash
cd frontend && npm run build
```

3. ファイル転送

```bash
scp backend/build/libs/*.jar ec2-user@<EC2_IP>:/opt/app/
scp -r frontend/dist/* ec2-user@<EC2_IP>:/var/www/html/
```

4. サービス再起動

```bash
ssh ec2-user@<EC2_IP> "sudo systemctl restart raisetimeline"
```
