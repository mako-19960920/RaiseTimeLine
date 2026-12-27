# RaiseTimeLine のパフォーマンステストを、PC の中だけで動かす。自分で実行したときだけ動く。
#   powershell -ExecutionPolicy Bypass -File performance\run-perf.ps1 -Type smoke
#   -Type smoke   : 1人で全部の API を数回呼ぶ動作確認
#   -Type cleanup : 途中で強制終了したときの片付けだけを行う（API を開発用の DB に戻し、専用の DB を消す）
#   -KeepData     : 終わっても専用の DB を消さない（遅い SQL を調べるとき）。調べ終わったら -Type cleanup で消す
#
# 流れ：API を止める → 専用の DB を作る → API を専用の DB につないで起動 → データを入れる → 確認 → k6 → 片付け
# 開発用の DB（raisetimeline）には書き込まない。ポート（5434 / 8081 / 5174）も変えない。
# このファイルは UTF-8（BOM 付き）で保存する（Windows PowerShell 5.1 で日本語が文字化けしないように）。
param(
    [Parameter(Mandatory = $true)][ValidateSet("smoke", "cleanup")][string]$Type,
    [switch]$KeepData
)

$ErrorActionPreference = "Stop"

$root = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$composeFile = Join-Path $root "docker-compose.yml"
$startScript = Join-Path $root ".claude\skills\start-servers\scripts\start-servers.ps1"
$seedFile = Join-Path $PSScriptRoot "seed.sql"
$resultDir = Join-Path $PSScriptRoot "results"

# 作って消すのは、この名前の DB だけ。間違えて開発用の DB を消さないよう、引数では変えられないようにする
$perfDb = "raisetimeline_perf"
$devDb = "raisetimeline"
$cleanupCommand = "powershell -ExecutionPolicy Bypass -File performance\run-perf.ps1 -Type cleanup"

function Write-Step([string]$text) { Write-Host ""; Write-Host "== $text" }

# DB の中の psql で SQL を1つ流し、結果の文字を返す（パスワードは要らない。DB のコンテナの中から動かすため）
function Invoke-Sql([string]$db, [string]$sql) {
    $out = & docker compose -f $composeFile exec -T db psql -X -q -U raisetimeline -d $db -v ON_ERROR_STOP=1 -At -c $sql
    if ($LASTEXITCODE -ne 0) { throw "SQL に失敗しました（DB: $db）" }
    return ($out -join "`n")
}

function Test-PerfDb { return (Invoke-Sql "postgres" "SELECT COUNT(*) FROM pg_database WHERE datname = '$perfDb'") -eq "1" }

# API（Java）が、どの DB に何本つないでいるか
function Get-ApiConnections([string]$db) {
    return [int](Invoke-Sql "postgres" "SELECT COUNT(*) FROM pg_stat_activity WHERE datname = '$db' AND application_name = 'PostgreSQL JDBC Driver'")
}

# 開発用の DB の件数。テストの前後で同じかを比べて、触っていないことを確かめる
function Get-DevCounts {
    if ((Invoke-Sql $devDb "SELECT to_regclass('public.follows') IS NOT NULL") -ne "t") { return "テーブルなし" }
    $tables = "users", "posts", "comments", "likes", "comment_likes", "follows", "refresh_tokens"
    return Invoke-Sql $devDb ("SELECT " + (($tables | ForEach-Object { "'$_=' || (SELECT COUNT(*) FROM $_)" }) -join " || ' ' || "))
}

function Start-Db {
    # docker のエラー文で止まらないよう、cmd で動かして終了コードだけを見る（start-servers.ps1 と同じ）
    cmd /c "docker info >nul 2>&1"
    if ($LASTEXITCODE -ne 0) {
        Write-Host "Docker Desktop を起動します..."
        Start-Process "C:\Program Files\Docker\Docker\Docker Desktop.exe"
        for ($i = 0; $i -lt 60 -and $LASTEXITCODE -ne 0; $i++) { Start-Sleep 3; cmd /c "docker info >nul 2>&1" }
        if ($LASTEXITCODE -ne 0) { throw "Docker Desktop が起動しませんでした" }
    }
    cmd /c "docker compose -f `"$composeFile`" up -d --wait >nul 2>&1"
    if ($LASTEXITCODE -ne 0) { throw "DB（5434）を起動できませんでした" }
}

function Get-ApiPid {
    return Get-NetTCPConnection -LocalPort 8081 -State Listen -ErrorAction SilentlyContinue | Select-Object -ExpandProperty OwningProcess -First 1
}

function Stop-Api {
    $apiPid = Get-ApiPid
    if (-not $apiPid) { return }
    Write-Host "API（8081、PID $apiPid）を止めます"
    Stop-Process -Id $apiPid -Force
    for ($i = 0; $i -lt 20 -and (Get-ApiPid); $i++) { Start-Sleep -Milliseconds 500 }
    if (Get-ApiPid) { throw "API（8081）を止められませんでした" }
}

# 決められたポートで DB・API・画面を起動する。$settings の環境変数は、ここで起動するものにだけ渡し、すぐに元へ戻す
function Start-Servers([hashtable]$settings) {
    $before = @{}
    foreach ($name in $settings.Keys) {
        $before[$name] = [Environment]::GetEnvironmentVariable($name, "Process")
        [Environment]::SetEnvironmentVariable($name, $settings[$name], "Process")
    }
    try {
        & powershell -NoProfile -ExecutionPolicy Bypass -File $startScript | Out-Host
        if ($LASTEXITCODE -ne 0) { throw "サーバーを起動できませんでした（ログは logs フォルダ）" }
    } finally {
        foreach ($name in $settings.Keys) { [Environment]::SetEnvironmentVariable($name, $before[$name], "Process") }
    }
}

# 専用の DB を消す。FORCE は付けない（だれかがつないでいたら、消さずにエラーになる）
function Remove-PerfDb {
    if (-not (Test-PerfDb)) { return }
    # API を止めた直後は、接続が片付くまで少しかかるので、最大10秒待つ
    for ($i = 0; $i -lt 10; $i++) {
        if ((Invoke-Sql "postgres" "SELECT COUNT(*) FROM pg_stat_activity WHERE datname = '$perfDb'") -eq "0") { break }
        Start-Sleep 1
    }
    Invoke-Sql "postgres" "DROP DATABASE $perfDb" | Out-Null
    if (Test-PerfDb) { throw "専用の DB が残っています" }
}

# API のプロセスが、PC の外と通信していれば、その相手を返す
function Get-OutsideConnections([int]$apiPid) {
    return @(Get-NetTCPConnection -OwningProcess $apiPid -ErrorAction SilentlyContinue |
        Where-Object { $_.State -ne "Listen" -and $_.RemoteAddress -notmatch '^(127\.|::1$|::ffff:127\.|0\.0\.0\.0$|::$)' } |
        ForEach-Object { "$($_.RemoteAddress):$($_.RemotePort)" })
}

# 片付け。1つが失敗しても次へ進み、できなかったことを返す
function Invoke-Cleanup([bool]$keep) {
    $problems = @()
    try { Stop-Api } catch { $problems += "API を止める：$_" }
    try {
        if ($keep) { Write-Host "専用の DB（$perfDb）は残します。消すとき：$cleanupCommand" }
        else { Remove-PerfDb; Write-Host "専用の DB（$perfDb）を消しました" }
    } catch { $problems += "専用の DB を消す：$_" }
    try {
        if ($script:devCounts) {
            $after = Get-DevCounts
            if ($after -ne $script:devCounts) { throw "件数が変わっています（前：$($script:devCounts)／後：$after）" }
            Write-Host "開発用の DB は、テストの前後で件数が同じです（$after）"
        }
    } catch { $problems += "開発用の DB の確認：$_" }
    try {
        Start-Servers @{}
        if ((Get-ApiConnections $devDb) -eq 0 -or (Get-ApiConnections $perfDb) -ne 0) { throw "API の接続先が開発用の DB ではありません" }
        Write-Host "API は、開発用の DB（$devDb）につながっています"
    } catch { $problems += "開発用の DB に戻す：$_" }
    return , $problems
}

# 同時に2つ動かさない。Mutex は、このスクリプトが強制終了しても、Windows が自動で外す
$mutex = New-Object Threading.Mutex($false, "Local\RaiseTimeLinePerf")
try { $locked = $mutex.WaitOne(0) } catch [Threading.AbandonedMutexException] { $locked = $true }
if (-not $locked) { Write-Host "パフォーマンステストが、すでに動いています"; exit 1 }

$exitCode = 1
$touched = $false   # サーバーや DB に触ったか。触る前に止まったときは、片付けをしない
$devCounts = $null
$k6 = $null
try {
    # 1. 必要なものがあるか
    if (-not (Test-Path (Join-Path $root ".env"))) { throw ".env がありません（README の「1. .env を作る」）" }
    if ($Type -ne "cleanup") {
        $k6Path = (Get-Command k6 -ErrorAction SilentlyContinue).Source
        if (-not $k6Path) { $k6Path = "C:\Program Files\k6\k6.exe" }
        if (-not (Test-Path $k6Path)) { throw "k6 がありません。入れ方：winget install --id GrafanaLabs.k6 --version 2.4.0" }
        $version = [regex]::Match((& $k6Path version | Out-String), 'v(\d+\.\d+\.\d+)').Groups[1].Value
        if (-not $version.StartsWith("2.")) { throw "k6 の版が $version です。2.4.0 を入れてください" }
        if ($version -ne "2.4.0") { Write-Host "注意：k6 の版が $version です（確かめてあるのは 2.4.0）" }
    }

    Write-Step "DB の準備"
    Start-Db
    # 専用の DB が無くても、API が開発用の DB で動いていなければ（前の片付けが途中で失敗したとき）、片付けを続ける
    if ($Type -eq "cleanup" -and -not (Test-PerfDb) -and (Get-ApiConnections $devDb) -gt 0) {
        Write-Host "専用の DB は無く、API は開発用の DB で動いています。片付けるものはありません"
        $exitCode = 0
        return
    }
    $touched = $true
    if ($Type -eq "cleanup") { $exitCode = 0; return }

    # 2. API を止めてから、専用の DB を作る（前のものが残っていたら、作り直す）
    Stop-Api
    $devCounts = Get-DevCounts
    Remove-PerfDb
    Invoke-Sql "postgres" "CREATE DATABASE $perfDb" | Out-Null

    # 3. 専用の DB につなぎ、S3 を使わない設定で起動する。SPRING_APPLICATION_JSON は、.env の値（環境変数）より優先される
    #    s3-bucket が空なら、API は S3 につなぐ部品を作らない。base-url はわざと https ではない値にする
    #    （万一 s3-bucket が空にならなければ、API は「https で始まる URL を設定してください」と起動に失敗し、AWS にはつながらない）
    Write-Step "API を、専用の DB につないで起動"
    Start-Servers @{
        SPRING_APPLICATION_JSON = (@{
                "spring.datasource.url" = "jdbc:postgresql://localhost:5434/$perfDb"
                "app.image.s3-bucket"   = ""
                "app.image.base-url"    = "s3-disabled"
            } | ConvertTo-Json -Compress)
        # 本番（AWS）と同じログの量にする
        LOG_LEVEL = "INFO"
        LOG_FORMAT = "ecs"
    }

    # 4. データを入れる。パスワードは毎回ランダムに作り、環境変数で渡す（画面にもファイルにも出さない）
    Write-Step "テスト用のデータを作成"
    $bytes = New-Object byte[] 24
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    $env:PERF_PASSWORD = "Pf1" + (($bytes | ForEach-Object { $_.ToString("x2") }) -join "")
    cmd /c "docker compose -f `"$composeFile`" exec -T -e PERF_PASSWORD db psql -X -q -At -U raisetimeline -d $perfDb < `"$seedFile`""
    if ($LASTEXITCODE -ne 0) { throw "データを作れませんでした" }

    # 5. 負荷をかける前の確認。専用の DB にしかいないユーザーでログインできれば、上の設定が効いている
    Write-Step "確認"
    $body = @{ email = "perf_user_0001@example.com"; password = $env:PERF_PASSWORD } | ConvertTo-Json
    try { Invoke-RestMethod "http://localhost:8081/api/auth/login" -Method Post -ContentType "application/json" -Body $body | Out-Null }
    catch { throw "テスト用のユーザーでログインできません。API が専用の DB につながっていないおそれがあるので、止めます" }
    if ((Get-ApiConnections $perfDb) -eq 0 -or (Get-ApiConnections $devDb) -ne 0) { throw "API の接続先が、専用の DB だけになっていません" }
    Write-Host "API の接続先は、専用の DB（$perfDb）だけです"
    $apiPid = Get-ApiPid

    # 6. k6 を動かす。動いている間、API が PC の外と通信していないかを、くり返し確かめる
    Write-Step "k6 を実行（$Type）"
    New-Item -ItemType Directory -Force $resultDir | Out-Null
    $out = Join-Path $resultDir "$(Get-Date -Format 'yyyyMMdd-HHmmss')-$Type"
    $env:PERF_OUT = $out.Replace("\", "/")
    # --no-usage-report：k6 の利用状況を、作った会社に送らない
    $k6 = Start-Process $k6Path -NoNewWindow -PassThru -ArgumentList "run", "--no-usage-report", "--quiet", "`"$(Join-Path $PSScriptRoot 'k6\api.js')`""
    $null = $k6.Handle   # 先に読んでおかないと、終わったあとに ExitCode が取れない（PowerShell 5.1）
    $checks = 0
    do {
        $ended = $k6.WaitForExit(2000)
        $outside = Get-OutsideConnections $apiPid
        $checks++
        if ($outside.Count -gt 0) { throw "API が PC の外（$($outside -join '、')）と通信したので、止めました" }
    } until ($ended)
    Write-Host "API の通信先を $checks 回調べ、PC の外との通信はありませんでした"

    if (-not (Test-Path "$out.json")) { throw "k6 の結果がありません（終了コード $($k6.ExitCode)）" }
    $passed = (Get-Content "$out.json" -Raw -Encoding UTF8 | ConvertFrom-Json).passed
    Write-Host "結果：$out.html"
    if ($k6.ExitCode -eq 0 -and $passed) { $exitCode = 0 } else { Write-Host "不合格です（k6 の終了コード $($k6.ExitCode)）" }
} catch {
    Write-Host ""
    Write-Host "===== 失敗：$($_.Exception.Message) ====="
    $exitCode = 1
} finally {
    # 7. 片付け。成功・失敗・Ctrl+C のどれでも、ここを通る
    if ($k6 -and -not $k6.HasExited) { Stop-Process -Id $k6.Id -Force -ErrorAction SilentlyContinue }
    $env:PERF_PASSWORD = $null
    $env:PERF_OUT = $null
    if ($touched) {
        Write-Step "片付け"
        $problems = Invoke-Cleanup ([bool]$KeepData -and $Type -ne "cleanup")
        if ($problems.Count -gt 0) {
            Write-Host ""
            Write-Host "===== 片付けで、できなかったことがあります ====="
            $problems | ForEach-Object { Write-Host "・$_" }
            Write-Host "もう一度片付けるコマンド：$cleanupCommand"
            $exitCode = 1
        }
    }
    $mutex.ReleaseMutex()
    Write-Host ""
    Write-Host "終了コード：$exitCode（0 なら成功）"
    # Ctrl+C のときは、exit では終了コードが 0 になってしまうので、この書き方で終わる
    [Environment]::Exit($exitCode)
}
