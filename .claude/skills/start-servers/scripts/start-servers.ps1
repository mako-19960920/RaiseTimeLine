# RaiseTimeLine の DB・API・画面を、決められたポートで起動する。
# ポートが使用中なら、そのプロセスを止めてから同じポートで起動する（別のポートには逃がさない）。
#   DB  : 5434（Docker の PostgreSQL）
#   API : 8081（Spring Boot）
#   画面: 5174（Vite）
# 番号は、TaskManagement（5433 / 8080 / 5173）と同時に動かせるよう、ずらしている。
# ログは RaiseTimeLine/logs/ に日時付きで残す（消さない）。
# このファイルは UTF-8（BOM 付き）で保存する（Windows PowerShell 5.1 で日本語が文字化けしないように）。

$ErrorActionPreference = "Stop"

# このスクリプトは RaiseTimeLine/.claude/skills/start-servers/scripts/ にあるので、4つ上が RaiseTimeLine フォルダ
$root = (Resolve-Path (Join-Path $PSScriptRoot "..\..\..\..")).Path
$backendDir = Join-Path $root "backend"
$frontendDir = Join-Path $root "frontend"
$composeFile = Join-Path $root "docker-compose.yml"

$envFile = Join-Path $root ".env"

# 認証 API ができると、ログインしていないときは 401 を返す。まだ無いときは 404。どちらでも「API は動いている」とみなす
$apiUrl = "http://localhost:8081/api/auth/me"
$webUrl = "http://localhost:5174/"

# 0. アプリのコードがあるかを確かめる（まだ無ければ、何も起動せず、ポートにも触らずに止める）
#    画面（frontend/）はあとから作るので、無ければ API と DB だけを起動する
$missing = @()
if (-not (Test-Path (Join-Path $backendDir "gradlew.bat"))) { $missing += "backend\gradlew.bat" }
if (-not (Test-Path $composeFile)) { $missing += "docker-compose.yml" }
if ($missing.Count -gt 0) {
    Write-Host ""
    Write-Host "===== 起動できません: まだアプリのコードがありません ====="
    Write-Host "RaiseTimeLine フォルダ: $root"
    Write-Host "見つからないもの: $($missing -join '、')"
    Write-Host "アプリのコード（backend/・docker-compose.yml）を作ってから、もう一度実行してください。"
    Write-Host "何も起動しておらず、ポートやプロセスにも触っていません。"
    exit 1
}
$hasFrontend = Test-Path (Join-Path $frontendDir "package.json")

# 0-2. .env（秘密の値。Git の対象外）を読んで、このスクリプトの環境変数にする。
#      ここで起動する DB・API は、この環境変数を受け継ぐ。値は画面にもログにも出さない（名前だけを出す）
if (-not (Test-Path $envFile)) {
    Write-Host ""
    Write-Host "===== 起動できません: .env がありません ====="
    Write-Host "RaiseTimeLine フォルダで、次を実行して .env を作り、DB_PASSWORD などの値を自分で書いてください。"
    Write-Host "  Copy-Item .env.example .env"
    Write-Host "何も起動しておらず、ポートやプロセスにも触っていません。"
    exit 1
}
$loaded = @()
foreach ($line in Get-Content $envFile -Encoding UTF8) {
    $t = $line.Trim()
    if ($t -eq "" -or $t.StartsWith("#") -or -not $t.Contains("=")) { continue }
    $name = $t.Substring(0, $t.IndexOf("=")).Trim()
    $value = $t.Substring($t.IndexOf("=") + 1).Trim()
    if ($value -eq "") { continue }
    [Environment]::SetEnvironmentVariable($name, $value, "Process")
    $loaded += $name
}
$required = @("DB_PASSWORD", "JWT_SECRET") | Where-Object { -not ($loaded -contains $_) }
if ($required.Count -gt 0) {
    Write-Host ""
    Write-Host "===== 起動できません: .env に $($required -join '、') がありません ====="
    Write-Host ".env を開いて、値を書いてください。書き方は .env.example にあります。"
    Write-Host "何も起動しておらず、ポートやプロセスにも触っていません。"
    exit 1
}

$logDir = Join-Path $root "logs"
New-Item -ItemType Directory -Force $logDir | Out-Null
$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$startLog = Join-Path $logDir "$stamp-start.log"
$backendLog = Join-Path $logDir "$stamp-backend.log"
$frontendLog = Join-Path $logDir "$stamp-frontend.log"
Start-Transcript -Path $startLog | Out-Null
Write-Host ".env から読んだ環境変数（名前だけ）: $($loaded -join '、')"

function Get-ListeningPids([int]$port) {
    try {
        Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction Stop |
            Select-Object -ExpandProperty OwningProcess -Unique |
            Where-Object { $_ -gt 0 }
    } catch {
        @()
    }
}

function Free-Port([int]$port) {
    $pids = @(Get-ListeningPids $port)
    if ($pids.Count -eq 0) {
        Write-Host "ポート $port は空いています"
        return
    }
    foreach ($procId in $pids) {
        $proc = Get-Process -Id $procId -ErrorAction SilentlyContinue
        Write-Host "ポート $port を使っているプロセスを停止します: $($proc.ProcessName) (PID $procId)"
        Stop-Process -Id $procId -Force -ErrorAction SilentlyContinue
    }
    for ($i = 0; $i -lt 20; $i++) {
        if (-not (Get-ListeningPids $port)) {
            Write-Host "ポート $port が空きました"
            return
        }
        Start-Sleep -Milliseconds 500
    }
    Fail "ポート $port" "ポート $port を空けられませんでした。別のポートでは起動しません。" $null
}

# $okCodes のどれかのステータスが返るまで待つ。$okCodes が空なら、HTTP で応答があれば（どのステータスでも）よい。
# PowerShell 5.1 の Invoke-WebRequest は、401 などを受けると例外になるので、例外の中のステータスも見る。
function Wait-Http([string]$url, [int[]]$okCodes, [int]$seconds) {
    $deadline = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $deadline) {
        $code = $null
        try {
            $r = Invoke-WebRequest $url -UseBasicParsing -TimeoutSec 2
            $code = [int]$r.StatusCode
        } catch {
            if ($_.Exception.Response) { $code = [int]$_.Exception.Response.StatusCode }
        }
        if ($null -ne $code -and ($okCodes.Count -eq 0 -or $okCodes -contains $code)) { return $true }
        Start-Sleep 2
    }
    return $false
}

function Explain([string]$text) {
    $hints = @(
        @{ p = '認識されていません|is not recognized'; m = 'コマンド（gradlew.bat / npm など）が見つかりません。起動したフォルダか PATH を確認してください' },
        @{ p = 'already in use|EADDRINUSE|Port 5174 is in use'; m = 'ポートがまだ別のプロセスに使われています' },
        @{ p = 'Connection refused|Connection to localhost:5434'; m = 'データベース（Docker の 5434）につながりません。Docker と DB コンテナを確認してください' },
        @{ p = 'password authentication failed'; m = 'データベースのユーザー名かパスワードが違います（環境変数 DB_USERNAME・DB_PASSWORD）' },
        @{ p = 'Could not resolve placeholder'; m = '環境変数（DB_URL・DB_USERNAME・DB_PASSWORD・JWT_SECRET・S3_BUCKET・IMAGE_BASE_URL）が足りない可能性があります。値はログや報告に書き写さないでください' },
        @{ p = 'FlywayException|Migration .* failed|Validate failed'; m = 'Flyway のマイグレーション（テーブルの作成）に失敗しています' },
        @{ p = 'JWT_SECRET'; m = '.env の JWT_SECRET が無いか、短すぎます（32 文字以上）。.env.example を見て書いてください。値はログや報告に書き写さないでください' },
        @{ p = 'UnsupportedClassVersionError|invalid source release|release version 25 not supported'; m = 'Java 25 ではない Java で動いている可能性があります（TaskManagement の Java 21 など）。JAVA_HOME を確認してください' },
        @{ p = 'JAVA_HOME|java.*(not recognized|見つかりません)'; m = 'Java が見つかりません' },
        @{ p = "npm.*(not recognized|見つかりません)|'npm'"; m = 'npm（Node.js）が見つかりません' },
        @{ p = 'Cannot find module|ERR_MODULE_NOT_FOUND'; m = 'フロントの部品が足りません。frontend で npm install を実行してください' },
        @{ p = 'BUILD FAILED|COMPILATION ERROR|error:'; m = 'バックエンドのビルド（コンパイル）に失敗しています' }
    )
    $found = @()
    foreach ($h in $hints) { if ($text -match $h.p) { $found += $h.m } }
    if ($found.Count -eq 0) { $found = @('ログから原因を特定できませんでした。上のログ末尾を確認してください') }
    return $found
}

function Fail([string]$what, [string]$message, [string]$log) {
    Write-Host ""
    Write-Host "===== 起動失敗: $what ====="
    Write-Host $message
    if ($log -and (Test-Path $log)) {
        Write-Host "ログ: $log"
        Write-Host "----- ログ末尾 30 行 -----"
        # cmd のメッセージは Shift-JIS、Java/Node の出力は UTF-8 のことが多いので、文字化けの少ない方で読む
        $bytes = [IO.File]::ReadAllBytes($log)
        $utf8 = [Text.Encoding]::UTF8.GetString($bytes)
        $text = if ($utf8.Contains([char]0xFFFD)) { [Text.Encoding]::GetEncoding(932).GetString($bytes) } else { $utf8 }
        ($text -split "`r?`n" | Select-Object -Last 30) | ForEach-Object { Write-Host $_ }
        Write-Host "----- 考えられる原因 -----"
        Explain $text | ForEach-Object { Write-Host "・$_" }
    }
    Write-Host "スクリプトの記録: $startLog"
    Stop-Transcript | Out-Null
    exit 1
}

# 1. Docker と DB（5434）
# Docker が止まっていると docker info がエラー文を出す。PowerShell 5.1 は "Stop" の設定でそれを止まるエラーにしてしまうため、cmd で実行して終了コードだけを見る
cmd /c "docker info >nul 2>&1"
if ($LASTEXITCODE -ne 0) {
    Write-Host "Docker Desktop を起動します..."
    Start-Process "C:\Program Files\Docker\Docker\Docker Desktop.exe"
    for ($i = 0; $i -lt 60; $i++) {
        cmd /c "docker info >nul 2>&1"
        if ($LASTEXITCODE -eq 0) { break }
        Start-Sleep 3
    }
    if ($LASTEXITCODE -ne 0) { Fail "DB" "Docker Desktop が起動しませんでした。" $null }
}
Push-Location $root
cmd /c "docker compose up -d 2>&1" | ForEach-Object { Write-Host $_ }
$dbExit = $LASTEXITCODE
Pop-Location
if ($dbExit -ne 0) { Fail "DB (5434)" "docker compose up -d に失敗しました。5434 番をほかのものが使っていないかも確認してください。" $null }
Write-Host "DB (5434): 起動を指示しました"

# DB が接続を受け付けるまで待つ（API は起動するときに DB につなぎ、Flyway でテーブルを作るため）
$dbReady = $false
for ($i = 0; $i -lt 30; $i++) {
    cmd /c "docker compose -f `"$composeFile`" exec -T db pg_isready -U raisetimeline -d raisetimeline >nul 2>&1"
    if ($LASTEXITCODE -eq 0) { $dbReady = $true; break }
    Start-Sleep 2
}
if (-not $dbReady) { Fail "DB (5434)" "60 秒待っても DB が接続を受け付けません。" $null }
Write-Host "DB (5434): OK"

# 2. ポートを空ける（画面がまだ無いときは 5174 に触らない）
Free-Port 8081
if ($hasFrontend) { Free-Port 5174 }

# 3. 起動（画面は出さず、出力をログに残す）
Start-Process -FilePath "cmd.exe" -WindowStyle Hidden -WorkingDirectory $backendDir `
    -ArgumentList "/c", "cd /d `"$backendDir`" && .\gradlew.bat bootRun > `"$backendLog`" 2>&1"
Write-Host "API を起動しました。ログ: $backendLog"
if ($hasFrontend) {
    Start-Process -FilePath "cmd.exe" -WindowStyle Hidden -WorkingDirectory $frontendDir `
        -ArgumentList "/c", "cd /d `"$frontendDir`" && npm run dev > `"$frontendLog`" 2>&1"
    Write-Host "画面を起動しました。ログ: $frontendLog"
} else {
    Write-Host "画面（frontend/）はまだ無いので、起動しません"
}

# 4. 起動の確認（初回は Java 25 や部品のダウンロードがあるので、長めに待つ）
if (-not (Wait-Http $apiUrl @() 300)) {
    Fail "API (8081)" "300 秒待っても http://localhost:8081 が応答しません。" $backendLog
}
Write-Host "API  (8081): OK"
if ($hasFrontend) {
    if (-not (Wait-Http $webUrl @(200) 30)) {
        Fail "画面 (5174)" "30 秒待っても $webUrl が応答しません。" $frontendLog
    }
    Write-Host "画面 (5174): OK"
    Write-Host "ブラウザで http://localhost:5174 を開いてください。"
}
Write-Host "スクリプトの記録: $startLog"
Stop-Transcript | Out-Null
exit 0
