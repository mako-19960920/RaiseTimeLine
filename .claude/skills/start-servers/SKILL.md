---
name: start-servers
description: RaiseTimeLine（X のようなタイムライン型 SNS）の DB・API・画面を、決められたポート（DB 5434 / API 8081 / 画面 5174）で起動・再起動する。ポートが使用中なら、そのプロセスを止めてから同じポートで起動する。RaiseTimeLine のサーバーの起動、再起動、動作確認、「localhost:5174 が開けない」「画面が表示されない」「API がつながらない」「ポートが使われている」などのときは、ユーザーが「起動して」と明示していなくても、npm run dev や gradlew bootRun を直接実行せずに必ずこのスキルを使う。
---

# サーバーの起動（RaiseTimeLine・ポート固定）

> **今の状態**：DB・API・画面（`frontend/`）の3つを起動する。`frontend/node_modules/` が無いと画面は起動しないので、先に `frontend` で `npm ci` を実行する（`README.md` の「はじめかた」）。`frontend/` が無い古いブランチでは、DB と API だけを起動する（5174 には触らない）。`backend/` か `docker-compose.yml` が無いときは、「まだアプリのコードがありません」と出て止まる（何も起動せず、ポートにも触らない）。
>
> 起動には、RaiseTimeLine フォルダの `.env`（Git の対象外）が要る。無いとき、または `DB_PASSWORD`・`JWT_SECRET` が空のときは、作り方を出して止まる。`.env` はユーザーが作る。Claude は中身を読まない・作らない。

## なぜポートを固定するのか

このアプリは、3つのポートがお互いを前提に作る。

- 画面（Vite）は `/api` へのリクエストを `http://localhost:8081` へ転送する（`frontend/vite.config.ts` の proxy）
- API（Spring Boot）の CORS は `http://localhost:5174` だけを許可する
- API はデータベースに `localhost:5434` でつなぐ（`docker-compose.yml` の `5434:5432`）

そのため、使用中だからといって別のポートで一時的に起動すると、画面から API が呼べず、アプリは動かない。ポートがぶつかったときは**今いるプロセスを止めて、決められたポートで起動し直す**のが正しい対応になる。

| 役割 | ポート | 書く場所 |
| --- | --- | --- |
| DB（PostgreSQL / Docker） | 5434 | `docker-compose.yml`（`5434:5432`） |
| API（Spring Boot） | 8081 | `backend/src/main/resources/application.yml`（`server.port`） |
| 画面（Vite + React） | 5174 | `frontend/vite.config.ts`（`server.port` と `strictPort: true`） |

番号は、TaskManagement（5433 / 8080 / 5173）と同時に動かせるよう、1つずつずらしている。ポートが使用中のときは、止める前に、そのプロセスが TaskManagement のものではないかを確かめる（下の「手順」の0）。

## 手順

0. **まず今の状態を確かめる。** 「開けない」と言われても、実際は動いていることがある。たとえば、起動の途中だった、別のアドレス（127.0.0.1）を開いていた、などの場合だ。確かめずに再起動すると、実際とは違う原因を伝えてしまう。

   ```powershell
   foreach ($u in "http://localhost:5174/", "http://localhost:8081/api/auth/me") { try { $r = Invoke-WebRequest $u -UseBasicParsing -TimeoutSec 3; "$u => $($r.StatusCode)" } catch { if ($_.Exception.Response) { "$u => $([int]$_.Exception.Response.StatusCode)" } else { "$u => 応答なし" } } }
   docker compose -f "C:\Users\Owner\Documents\RaiseTech\RaiseTimeLine\docker-compose.yml" ps
   foreach ($p in 5434, 8081, 5174) { Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue | ForEach-Object { "$p => $((Get-Process -Id $_.OwningProcess).ProcessName) (PID $($_.OwningProcess))" } }
   ```

   応答の見方：

   | 確かめる先 | 起動しているときの応答 | 理由 |
   | --- | --- | --- |
   | 画面 `http://localhost:5174/` | 200 | |
   | API `http://localhost:8081/api/auth/me` | **401**（認証 API を作る前は 404） | ログインしていないと 401 を返す API なので。401 は「API は動いている」という意味になる。認証 API ができる前は、このパスが無いので 404 になるが、これも「API は動いている」という意味 |

   - **画面が 200、API が 401、DB も Up** で、ユーザーが再起動をはっきり頼んでいないとき：再起動しない。「サーバーは動いている」ことを伝え、次の3つを案内する。
     - `http://localhost:5174` を開く（127.0.0.1 ではなく localhost）
     - Ctrl+F5 で再読み込みする
     - 最新のログ（`RaiseTimeLine/logs/`）
   - **どれかが応答しない**、またはユーザーが再起動を頼んだとき：手順1へ進む。報告では、確かめた事実（どれが応答しなかったか）を原因として伝える。
   - 8081 か 5174 を、RaiseTimeLine 以外のプロセス（TaskManagement など）が使っていそうなときは、止める前にユーザーに一言伝える。

1. 次のスクリプトを実行する。時間がかかるので、タイムアウトは 5 分程度にする。

   ```powershell
   powershell -ExecutionPolicy Bypass -File "C:\Users\Owner\Documents\RaiseTech\RaiseTimeLine\.claude\skills\start-servers\scripts\start-servers.ps1"
   ```

   スクリプトは次の順に動く。
   - `backend/`・`docker-compose.yml` があるかを確かめる。無ければ、何もせずに止まる。`frontend/` が無ければ、画面の起動だけを飛ばす
   - `.env` を読み、中の値を環境変数にする（API はこれを受け継ぐ）。記録に出すのは名前だけで、値は出さない
   - Docker Desktop が止まっていれば起動し、`docker compose up -d` で DB（5434）を立ち上げ、接続を受け付けるまで待つ
   - 8081（と、画面があれば 5174）を使っているプロセスを止め、ポートが空いたことを確かめる
   - API（と画面）を、ウィンドウを出さずに起動する。出力はログファイルに書く。API は起動するときに、Flyway で開発用 DB のテーブルを最新にする
   - 8081 が HTTP で応答するまで（初回は Java 25 のダウンロードがあるので最大 300 秒）、画面があれば `http://localhost:5174/` が 200 を返すまで待つ

2. 結果をユーザーに伝える。
   - **成功（exit 0）**：「API (8081): OK」「画面 (5174): OK」が出る。ユーザーが画面を見たいなら `Start-Process "http://localhost:5174"` でブラウザを開く。
   - **失敗（exit 1）**：「起動失敗」のあとに、次の3つが出る。これを日本語でユーザーに説明する。原因を直すのはユーザーの指示のあとにして、直したらもう一度スクリプトを実行する。
     - どれが失敗したか
     - ログの場所
     - ログ末尾と「考えられる原因」

## ログ

- 場所は `RaiseTimeLine/logs/`。起動ごとに日時付きで残し、消さない（`.gitignore` 済み）。
  - `<日時>-start.log`：スクリプトの記録（止めたプロセス名と PID、起動したもの、確認結果）
  - `<日時>-backend.log`：API の出力
  - `<日時>-frontend.log`：画面の出力
- 起動後に画面や API がおかしいときも、まず最新のログを読む。

## してはいけないこと

- `--port`、`--server.port`、`-Dserver.port`、`SERVER_PORT=`、`PORT=` など、起動コマンドでポートを変える指定。ポートは設定ファイルにだけ書く。
- `npm run dev` や `gradlew bootRun` を直接実行して起動すること。ポートの解放とログの記録が行われないため。
- スクリプトが「ポートを空けられませんでした」で失敗したときに、別のポートを試すこと。止められなかったプロセスの名前と PID をユーザーに伝えて、判断をあおぐ。
- 秘密の値（`.env` の中身、`DB_PASSWORD`、`JWT_SECRET` など）を、ログの説明や報告に書き写すこと。

## アプリのコードを作るときに合わせること

このスクリプトは、次のように作ることを前提にしている。違う作りにしたときは、スクリプトとこのファイルも直す。

- `docker-compose.yml` は `RaiseTimeLine/` の直下に置き、ポートは `5434:5432`。サービス名は `db`、DB 名・ユーザー名は `raisetimeline`、パスワードは `.env` の `DB_PASSWORD`
- `backend/` に `gradlew.bat` を置き、`.\gradlew.bat bootRun` で 8081 で起動する。API は `.env` の `DB_PASSWORD`・`JWT_SECRET` を環境変数として受け取る（無いと起動に失敗する）
- `frontend/` で `npm run dev` を動かすと、5174 で起動する（`strictPort: true`）
- `GET /api/auth/me` は、ログインしていないと 401 を返す

## Windows で気をつけること（前のプロジェクトで実際に起きたこと）

- `'gradlew.bat' は…認識されていません`：Claude Code の環境では、今いるフォルダのコマンドを名前だけでは探さない（`NoDefaultCurrentDirectoryInExePath`）。そのため `.\gradlew.bat` と場所をはっきり書く（スクリプトは対応済み）。
- docker の進み具合の表示がエラー扱いになる：PowerShell では `cmd /c "docker compose up -d 2>&1"` の形で実行する（スクリプトは対応済み）。
- Docker Desktop が止まっていると、`docker info` のエラー文でスクリプトが止まり、Docker Desktop を起動しない：`$ErrorActionPreference = "Stop"` のもとでは、PowerShell 5.1 が docker のエラー文を「止まるエラー」にする。`cmd /c "docker info >nul 2>&1"` の形で実行し、終了コードだけを見る（スクリプトは対応済み）。
- PowerShell 5.1 では、`Invoke-WebRequest` が 401 などを受けると例外になる：例外の中の `Response.StatusCode` を見て、401 を「起動している」と判断する（スクリプトは対応済み）。
- Windows PowerShell 5.1 で日本語入りの .ps1 が文字化けする：ファイルを UTF-8（BOM 付き）で保存する。
