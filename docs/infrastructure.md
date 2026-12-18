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
| IAM | アクセス制御 | EC2 用ロール（S3 アクセス権限） |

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
- `/api/ws/` → WebSocket（新しい投稿の知らせ）。`proxy_http_version 1.1` と、`Upgrade`・`Connection` ヘッダーを Spring Boot へ渡す（渡さないと WebSocket につながらない）。ALB はそのまま WebSocket を通す。API が30秒ごとに ping を送るので、ALB のアイドルタイムアウト（60秒）で切れない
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
- S3 はパブリックアクセスをブロックする。画像を読めるのは CloudFront（OAC）だけ、書き込めるのは EC2 の IAM ロールだけにする（アクセスキーは使わない）
- EC2 はインターネットから直接は受けず、ALB からの 80 番だけを受ける

## 6. Terraform ディレクトリ構成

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
