<#
.SYNOPSIS
    测试版一键出包与验证：构建、AOT、zip、解包扫符号、sha256、真跑核标题、回收站滚动删旧。

.DESCRIPTION
    前置：Gradle 9.9.0 与 WiX 3.14 就位；仓库根由脚本位置推出。
    改动：带 -Apply 时构建并打 releases\test\windows\ 下的测试包，解包到 dist\_test-unpack-<Seq> 验证，
          验完把解包目录走回收站；包留在 releases\test\windows\，超过 -Keep 份时最旧的走回收站删掉。
    失败：任一步失败即停并保留日志 dist\_test-build-<Seq>.log，退出码 1 参数/环境、2 执行失败。
    默认 dry-run，只打印计划。

.PARAMETER Seq
    测试包文件名序号（文件名 = Platypus-Launcher-<版本>.<Seq>-win-x64.zip）。缺省取现有最大序号 +1。

.PARAMETER Symbols
    逗号或空格分隔的符号名；到 core / ui jar 的 .class 字节里找，找不到即失败。空则跳过。

.PARAMETER Keep
    test\windows 最多保留几份 zip（含这次新出的），默认 3。

.PARAMETER WaitSec
    真跑后等窗口标题出现的秒数，默认 15。

.PARAMETER Apply
    不加此开关只打印计划；加上才真正构建、验证、删旧。
#>

[CmdletBinding()]
param(
    [int]$Seq = 0,
    [string]$Symbols = "",
    [int]$Keep = 3,
    [int]$WaitSec = 15,
    [switch]$Apply
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$exitOk    = 0
$exitArg   = 1
$exitRun   = 2
$Root      = Split-Path -Parent $PSScriptRoot
$Gradle    = 'D:\ruanjian\kaifa\gongju\gradle\9.9.0\bin\gradle.bat'
$WixDir    = 'D:\ruanjian\kaifa\gongju\wix314'
$OutDir    = Join-Path $Root 'releases\test\windows'
$DistDir   = Join-Path $Root 'dist'
$SrcParent = Join-Path $Root 'app-desktop\build\compose\binaries\main\app'

function Write-Step([string]$Message) { Write-Host ('[*] ' + $Message) }
function Fail([string]$Message, [int]$Code) {
    Write-Host ('[x] ' + $Message) -ForegroundColor Red
    exit $Code
}

function Recycle-File([string]$Path) {
    Add-Type -AssemblyName Microsoft.VisualBasic
    [Microsoft.VisualBasic.FileIO.FileSystem]::DeleteFile($Path, 'OnlyErrorDialogs', 'SendToRecycleBin')
}

function Recycle-Dir([string]$Path) {
    Add-Type -AssemblyName Microsoft.VisualBasic
    [Microsoft.VisualBasic.FileIO.FileSystem]::DeleteDirectory($Path, 'OnlyErrorDialogs', 'SendToRecycleBin')
}

function Get-SeqOf([string]$Name) {
    if ($Name -match '\.(\d+)-win-x64\.zip$') { return [int]$Matches[1] }
    return 0
}

function Count-SymbolInJar([string]$JarPath, [string]$Symbol) {
    [System.Reflection.Assembly]::LoadWithPartialName('System.IO.Compression.FileSystem') | Out-Null
    $zip = [System.IO.Compression.ZipFile]::OpenRead($JarPath)
    try {
        $n = 0
        foreach ($e in $zip.Entries) {
            if (-not $e.FullName.EndsWith('.class')) { continue }
            $stream = $e.Open()
            try {
                $ms = New-Object System.IO.MemoryStream
                $stream.CopyTo($ms)
                $text = [System.Text.Encoding]::UTF8.GetString($ms.ToArray())
            } finally { $stream.Dispose() }
            $idx = $text.IndexOf($Symbol)
            while ($idx -ge 0) { $n++; $idx = $text.IndexOf($Symbol, $idx + 1) }
        }
        return $n
    } finally { $zip.Dispose() }
}

try {
    # --- 1. 前置检查 ---
    if (-not (Test-Path -LiteralPath $Root)) { Fail ('仓库根不存在: ' + $Root) $exitArg }
    if (-not (Test-Path -LiteralPath $Gradle)) { Fail ('Gradle 不存在: ' + $Gradle) $exitArg }
    if (-not (Test-Path -LiteralPath $WixDir)) { Fail ('WiX 目录不存在: ' + $WixDir) $exitArg }
    if ($Keep -lt 1) { Fail '-Keep 必须 >= 1' $exitArg }
    if ($WaitSec -lt 1) { Fail '-WaitSec 必须 >= 1' $exitArg }

    $buildTxt = Get-Content -LiteralPath (Join-Path $Root 'build.gradle.kts') -Raw -Encoding UTF8
    if ($buildTxt -notmatch 'version\s*=\s*"([^"]+)"') { Fail '根 build.gradle.kts 里找不到 version = "..."' $exitArg }
    $Ver = $Matches[1]

    $existing = @()
    if (Test-Path -LiteralPath $OutDir) {
        $existing = @(Get-ChildItem -LiteralPath $OutDir -File -Filter 'Platypus-Launcher-*.zip')
    }
    $maxSeq = 0
    foreach ($f in $existing) {
        $s = Get-SeqOf $f.Name
        if ($s -gt $maxSeq) { $maxSeq = $s }
    }
    if ($Seq -le 0) { $Seq = $maxSeq + 1 }
    $zipName = 'Platypus-Launcher-' + $Ver + '.' + $Seq + '-win-x64.zip'
    $zipPath = Join-Path $OutDir $zipName
    foreach ($f in $existing) {
        if ($f.Name -eq $zipName) { Fail ('目标已存在，不覆盖: ' + $zipPath) $exitArg }
    }
    $symList = @($Symbols -split '[,\s]+' | Where-Object { $_ -ne '' })
    $unpack  = Join-Path $DistDir ('_test-unpack-' + $Seq)
    $log     = Join-Path $DistDir ('_test-build-' + $Seq + '.log')

    # --- 2. 计划 ---
    Write-Step ('版本: ' + $Ver + ' | 测试包序号: ' + $Seq)
    Write-Step ('目标包: ' + $zipPath)
    Write-Step ('解包验证目录: ' + $unpack + '（验完走回收站）')
    Write-Step ('符号检查: ' + $(if ($symList.Count -gt 0) { $symList -join ', ' } else { '跳过' }))
    Write-Step ('出包后保留 ' + $Keep + ' 份，最旧的走回收站删除')
    Write-Step '步骤: Gradle createDistributable + aotCache -> tar 打 zip -> sha256 -> 解包 -> 扫 jar 符号 -> 真跑核窗口标题 -> 回收站删旧包并清理解包目录'

    if (-not $Apply) {
        Write-Step 'dry-run：未执行构建、未改动文件。确认无误后加 -Apply 重跑。'
        exit $exitOk
    }

    if (Test-Path -LiteralPath $unpack) { Fail ('解包目录已存在，先处理它: ' + $unpack) $exitArg }
    if (-not (Test-Path -LiteralPath $OutDir)) { New-Item -ItemType Directory -Path $OutDir -Force | Out-Null }

    # --- 3. 构建（用参数数组直调 gradle.bat，不拼 cmd 字符串）---
    Write-Step ('构建 :app-desktop:createDistributable :app-desktop:aotCache，日志: ' + $log)
    & $Gradle '--no-daemon' ':app-desktop:createDistributable' ':app-desktop:aotCache' '-PskipWix' ('-PwixDir=' + $WixDir) '--console=plain' *> $log
    $code = $LASTEXITCODE
    if ($code -ne 0) {
        Write-Host ((Get-Content -LiteralPath $log -Tail 25) -join [Environment]::NewLine)
        Fail ('Gradle 失败，退出码 ' + $code + '；日志保留: ' + $log) $exitRun
    }
    $srcApp = Join-Path $SrcParent 'Platypus Preview'
    if (-not (Test-Path -LiteralPath (Join-Path $srcApp 'Platypus Preview.exe'))) { Fail ('构建产物不存在: ' + $srcApp) $exitRun }
    $srcAot = Join-Path $srcApp 'app\resources\app.aot'
    if (-not (Test-Path -LiteralPath $srcAot)) { Fail ('AOT 未生成: ' + $srcAot) $exitRun }
    Write-Step ('AOT: ' + (Get-Item -LiteralPath $srcAot).Length + ' B')

    # --- 4. 打 zip ---
    & tar.exe '-a' '-c' '-f' $zipPath '-C' $SrcParent 'Platypus Preview'
    if ($LASTEXITCODE -ne 0) { Fail ('tar 打包失败，退出码 ' + $LASTEXITCODE) $exitRun }
    if (-not (Test-Path -LiteralPath $zipPath)) { Fail ('zip 未生成: ' + $zipPath) $exitRun }
    $size = (Get-Item -LiteralPath $zipPath).Length
    $sha  = (Get-FileHash -LiteralPath $zipPath -Algorithm SHA256).Hash.ToLowerInvariant()
    Write-Step ('包: ' + $size + ' B | sha256 ' + $sha)

    # --- 5. 解包 ---
    New-Item -ItemType Directory -Path $unpack -Force | Out-Null
    & tar.exe '-xf' $zipPath '-C' $unpack
    if ($LASTEXITCODE -ne 0) { Fail ('tar 解包失败，退出码 ' + $LASTEXITCODE + '；解包目录保留: ' + $unpack) $exitRun }
    $appDir = Join-Path $unpack 'Platypus Preview\app'
    if (-not (Test-Path -LiteralPath (Join-Path $appDir 'resources\app.aot'))) { Fail ('解包后缺 app.aot: ' + $appDir) $exitRun }

    # --- 6. 扫 jar 符号 ---
    if ($symList.Count -gt 0) {
        $jars = @(Get-ChildItem -LiteralPath $appDir -File -Filter '*.jar')
        $uiJar   = @($jars | Where-Object { $_.Name -like 'ui-jvm-*.jar' }) | Select-Object -First 1
        $coreJar = @($jars | Where-Object { $_.Name -like 'core-*.jar' }) | Select-Object -First 1
        if ($null -eq $uiJar -or $null -eq $coreJar) { Fail ('解包目录里找不到 ui-jvm / core jar: ' + $appDir) $exitRun }
        foreach ($sym in $symList) {
            $total = (Count-SymbolInJar $uiJar.FullName $sym) + (Count-SymbolInJar $coreJar.FullName $sym)
            Write-Step ('符号 ' + $sym + ': ' + $total)
            if ($total -le 0) { Fail ('包内找不到符号: ' + $sym) $exitRun }
        }
    }

    # --- 7. 真跑核窗口标题 ---
    $exe = Join-Path $unpack 'Platypus Preview\Platypus Preview.exe'
    $hit = $null
    $foundTitle = ''
    $launchAt = Get-Date
    $p = Start-Process -FilePath $exe -PassThru
    try {
        for ($i = 0; $i -lt ($WaitSec * 2); $i++) {
            Start-Sleep -Milliseconds 500
            $cand = @(Get-Process | Where-Object { $_.MainWindowTitle -like '*鸭嘴兽*' })
            $mine = @($cand | Where-Object { $_.Id -eq $p.Id -or $_.StartTime -ge $launchAt.AddSeconds(-2) })
            if ($mine.Count -gt 0) { $hit = $mine[0]; $foundTitle = $hit.MainWindowTitle; break }
        }
    } finally {
        if ($null -ne $hit) { Stop-Process -Id $hit.Id -Force -ErrorAction SilentlyContinue }
        if (-not $p.HasExited) { Stop-Process -Id $p.Id -Force -ErrorAction SilentlyContinue }
    }
    if ($null -eq $hit) { Fail ('启动后 ' + $WaitSec + ' 秒内没等到含「鸭嘴兽」的窗口标题；解包目录保留: ' + $unpack) $exitRun }
    Write-Step ('窗口标题: ' + $foundTitle)

    # --- 8. 滚动删旧包（回收站）---
    $all = @(Get-ChildItem -LiteralPath $OutDir -File -Filter 'Platypus-Launcher-*.zip' | Sort-Object @{ Expression = { Get-SeqOf $_.Name } })
    $delCount = [Math]::Max(0, $all.Count - $Keep)
    $toDelete = @($all | Select-Object -First $delCount)
    foreach ($old in $toDelete) {
        if ($old.Name -eq $zipName) { continue }
        Recycle-File $old.FullName
        if (Test-Path -LiteralPath $old.FullName) { Fail ('旧包仍在: ' + $old.FullName) $exitRun }
        Write-Step ('回收站删旧包: ' + $old.Name)
    }

    # --- 9. 清理解包目录与日志 ---
    Recycle-Dir $unpack
    if (Test-Path -LiteralPath $unpack) { Fail ('解包目录仍在: ' + $unpack) $exitRun }
    Recycle-File $log
    if (Test-Path -LiteralPath $log) { Fail ('日志仍在: ' + $log) $exitRun }

    Write-Step ('完成: ' + $zipPath + ' | ' + $size + ' B | sha256 ' + $sha)
    Write-Step ('窗口标题: ' + $foundTitle + ' | test\windows 现存 ' + $Keep + ' 份以内')
    exit $exitOk
} catch {
    Fail ('异常: ' + $_.Exception.Message) $exitRun
}
