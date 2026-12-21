# 技術スタック

## 1. フロントエンド

| 項目 | 技術 | バージョン |
| --- | --- | --- |
| フレームワーク | React | 19.2.x |
| 言語 | TypeScript | 5.9.x |
| ビルドツール | Vite | 7.3.x |
| UIコンポーネント | Material UI (@mui/material) | 7.3.x |
| パッケージ管理 | npm | 11.x |

## 2. バックエンド

| 項目 | 技術 | バージョン |
| --- | --- | --- |
| 言語 | Java | 25 |
| フレームワーク | Spring Boot | 4.0.3 |
| ビルドツール | Gradle | 9.3.1 |
| API形式 | REST API | - |

## 3. データベース

| 項目 | 技術 | バージョン |
| --- | --- | --- |
| RDBMS | PostgreSQL | 17 |

## 4. インフラ・デプロイ

| 項目 | 技術 | バージョン |
| --- | --- | --- |
| クラウド | AWS (EC2 + RDS + ALB + S3) | - |
| IaC | Terraform | 1.x |
| Webサーバー | Nginx | 最新 |
| プロセス管理 | systemd | - |

詳細は [インフラ構成](infrastructure.md) を参照。

## 5. 開発ツール

| 項目 | 技術 | バージョン |
| --- | --- | --- |
| バージョン管理 | Git + GitHub | - |

## 6. 追加ライブラリ

| 項目 | 技術 | バージョン |
| --- | --- | --- |
| 画面の移動 | React Router（react-router） | 7.18.x |
| API の呼び出し | axios | 1.22.x |
| 認証 | Spring Security | Spring Boot が決める版 |
| JWT | jjwt（io.jsonwebtoken） | 0.12.x |
| DB アクセス | MyBatis（mybatis-spring-boot-starter）。SQL は XML（`backend/src/main/resources/mapper/`）に書く | 4.0.x（Spring Boot 4.0 用） |
| 入力チェック | Bean Validation（spring-boot-starter-validation） | Spring Boot が決める版 |
| マイグレーション | Flyway | Spring Boot が決める版 |
| API 仕様書 | springdoc-openapi（springdoc-openapi-starter-webmvc-ui）。API のコードから、Swagger UI を自動で作る | 3.0.x（Spring Boot 4.0 用） |
| 画像の保存 | AWS SDK for Java v2（`s3` と、権限をしぼった IAM ロールを使うための `sts`）。環境変数 `S3_BUCKET` が無ければ、PC のフォルダ（`backend/uploads/`）に保存する | 2.61.x |
| 画面のテスト | Vitest。ブラウザの代わりに jsdom 31 を使う | 5.1.x |
| 画面の部品のテスト | React Testing Library（@testing-library/react 16・dom 10・user-event 14・jest-dom 8） | 16.3.x |
