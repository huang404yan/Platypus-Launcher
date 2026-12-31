<#
.SYNOPSIS
    Platypus 正式版一键出包：菜单选桌面绿色版 / msi / 桌面全套 / 移动端 APK / 全部，支持多选（如 1,4）。
    双击请用 build-release.cmd（本文件是脚本本体，双击会被 pwsh 关联跑掉）。
    本脚本只供用户手动出正式版；孵化版（preview）由智能体出包，不走这个脚本。
.DESCRIPTION
    前置条件：
      1) D:\ruanjian\kaifa\gongju\gradle\9.9.0\bin\gradle.bat 存在；
      2) D:\ruanjian\kaifa\gongju\wix314\bin\candle.exe 存在（msi 需要）；
      3) LobsterSec 保险箱里已存好凭据（一次性，用 sec.cmd 或 vault.ps1 set，值不落盘明文）：
           sec vault set platypus-ms-client-id     （值 = 微软应用 ID，必填）
           sec vault set platypus-cf-api-key      （值 = CurseForge API Key，可选）
         也可用 -FromClipboard：复制后 sec vault set platypus-ms-client-id -FromClipboard。
         出包时脚本问一次保险箱口令，取出两条值经环境变量传给 Gradle，构建期以
         AES-256-GCM 密文写进包内（core/platform/crypto/BuildSeal.kt）；口令与明文
         不落盘、不回显、不进日志，脚本结束即清。
    会改动什么：在 core / app-desktop / androidApp 的 build 目录产出构建物；
    包体写入 releases\test\<平台>\（按出包规则先入测试档，验证通过后再晋升）。
    失败时的表现：对应步骤日志在 dist\_rel-*.log，脚本打印日志尾部并以退出码 2 结束；
    保险箱读取失败会提示先运行 sec vault set <名字>。
.PARAMETER Menu
    1=桌面绿色版 zip（含 AOT）  2=桌面 msi  3=桌面全套（zip+msi）
    4=移动端 APK  5=全部（桌面全套+移动端）；缺省时交互询问。
.PARAMETER Apply
    不加此开关只打印计划（dry-run，不碰保险箱）；加上才真正构建并读保险箱。
.EXAMPLE
    .\build-release.ps1                 # 交互选单 + dry-run 预览
    .\build-release.ps1 -Menu 5 -Apply  # 全部构建（会问保险箱口令）
.NOTES
    退出码: 0 成功 / 1 参数或环境错误 / 2 构建失败
    依赖: PowerShell 5.1 及以上，无第三方模块；编码 UTF-8 with BOM
#>

[CmdletBinding()]
param(
    [string]$Menu = "",
    [switch]$Apply
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$exitOk   = 0
$exitArg  = 1
$exitRun  = 2
$Root     = Split-Path -Parent $PSScriptRoot
$Gradle   = 'D:\ruanjian\kaifa\gongju\gradle\9.9.0\bin\gradle.bat'
$WixDir   = 'D:\ruanjian\kaifa\gongju\wix314'
$SecVault = 'D:\ruanjian\zhinengti\security\bin\vault.ps1'
$IdName   = "platypus-ms-client-id"
$CfName   = "platypus-cf-api-key"

function Fail([string]$Message, [int]$Code) {
    Write-Host "[x] $Message" -ForegroundColor Red
    exit $Code
}

function Write-Step([string]$Message) {
    Write-Host "[*] $Message"
}

function Log-Tail([string]$Path) {
    if (Test-Path -LiteralPath $Path) {
        Write-Host ("    ---- " + $Path + " 尾部 ----") -ForegroundColor DarkGray
        Get-Content -LiteralPath $Path -Tail 30 | ForEach-Object { Write-Host ("    " + $_) }
    }
}

function Invoke-Build([string]$Name, [string]$Cmd, [string]$Log) {
    Write-Step ("构建 " + $Name + "（日志: " + $Log + "）")
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = "cmd.exe"
    $psi.Arguments = "/d /c " + $Cmd
    $psi.WorkingDirectory = $Root
    $psi.UseShellExecute = $false
    $psi.CreateNoWindow = $true
    $proc = [System.Diagnostics.Process]::Start($psi)
    $proc.WaitForExit()
    if ($proc.ExitCode -ne 0) {
        Log-Tail $Log
        Fail ("构建 " + $Name + " 失败，cmd 退出码 " + $proc.ExitCode) $exitRun
    }
}

# 从 LobsterSec 保险箱读一条值：stdout 只有值（-Quiet），口令经 LOBSTER_VAULT_PASS 供
# 给子进程（脚本只问一次）。读到的值只进变量与环境变量，不落盘、不回显。
function Read-VaultEntry([string]$Name) {
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = "powershell.exe"
    $psi.Arguments = "-NoProfile -ExecutionPolicy Bypass -File " + $SecVault + " -Quiet get " + $Name
    $psi.UseShellExecute = $false
    $psi.CreateNoWindow = $true
    $psi.RedirectStandardOutput = $true
    $psi.RedirectStandardError = $true
    $proc = [System.Diagnostics.Process]::Start($psi)
    $value = $proc.StandardOutput.ReadToEnd()
    $err = $proc.StandardError.ReadToEnd()
    $proc.WaitForExit()
    if ($proc.ExitCode -ne 0) {
        if ($err -match "没有这一条") { return "" }
        Fail ("保险箱读取失败（名字 " + $Name + "）。检查口令是否输对；还没存过就先运行: sec vault set " + $Name) $exitArg
    }
    return $value.Trim()
}

try {
    # --- 前置检查 ---
    if (-not (Test-Path -LiteralPath $Gradle)) { Fail ("Gradle 不存在: " + $Gradle) $exitArg }
    if (-not (Test-Path -LiteralPath $Root)) { Fail ("仓库根不存在: " + $Root) $exitArg }
    foreach ($c in @("candle.exe", "light.exe")) {
        $w = Join-Path (Join-Path $WixDir "bin") $c
        if (-not (Test-Path -LiteralPath $w)) { Fail ("WiX 不存在: " + $w + "（msi 构建需要）") $exitArg }
    }
    if (-not (Test-Path -LiteralPath $SecVault)) { Fail ("保险箱脚本不存在: " + $SecVault) $exitArg }

    # 版本号单真源：根 build.gradle.kts
    $buildTxt = Get-Content -LiteralPath (Join-Path $Root 'build.gradle.kts') -Raw -Encoding UTF8
    if ($buildTxt -notmatch 'version\s*=\s*"([^"]+)"') { Fail '根 build.gradle.kts 里找不到 version = "..."' $exitArg }
    $Ver = $Matches[1]
    $VerBase = ($Ver -replace '-.*$', '')
    Write-Step ("版本: " + $Ver)

    # 防呆：空壳开关不许在这个脚本里出现（本脚本只出正式版完整包）
    if ($null -ne (Get-Item Env:PLATYPUS_SHELL -ErrorAction SilentlyContinue)) {
        Remove-Item Env:PLATYPUS_SHELL -ErrorAction SilentlyContinue
        Write-Step '已清除残留环境变量 PLATYPUS_SHELL（本脚本只出完整包）'
    }

    # --- 选单：支持多选（1,4 / 1 4 逗号或空格分隔；单选 1-5 与预设 3、5 照旧可用） ---
    $sel = @()
    if ($Menu -ne "") {
        $sel = @($Menu -split "[,\s]+" | Where-Object { $_ -ne "" })
    } else {
        Write-Host '请选择要构建的目标（可多选，如 1,4）:'
        Write-Host '  1) 桌面端绿色版 zip（含 AOT 缓存）'
        Write-Host '  2) 桌面端 msi 安装包'
        Write-Host '  3) 桌面端全套（zip + msi）'
        Write-Host '  4) 移动端 APK'
        Write-Host '  5) 全部（桌面全套 + 移动端）'
        $sel = @((Read-Host "输入 1-5，多选用逗号分隔") -split "[,\s]+" | Where-Object { $_ -ne "" })
    }
    $bad = @($sel | Where-Object { $_ -notmatch "^[1-5]$" })
    if ($sel.Count -eq 0 -or $bad.Count -gt 0) {
        Fail ("无效选项: " + ($sel -join ",")) $exitArg
    }
    $sel = @($sel | Sort-Object -Unique)

    $outWin  = Join-Path $Root "releases\test\windows"
    $outAnd  = Join-Path $Root "releases\test\android"
    $zipName = 'Platypus-Launcher-' + $Ver + '-win-x64.zip'
    $msiName = 'Platypus-Launcher-' + $Ver + '-win-x64.msi'
    $apkName = 'Platypus-Launcher-' + $Ver + '-android.apk'
    $zipOut  = Join-Path $outWin $zipName
    $msiOut  = Join-Path $outWin $msiName
    $apkOut  = Join-Path $outAnd $apkName

    $wantZip = ($sel -contains "1" -or $sel -contains "3" -or $sel -contains "5")
    $wantMsi = ($sel -contains "2" -or $sel -contains "3" -or $sel -contains "5")
    $wantApk = ($sel -contains "4" -or $sel -contains "5")

    # --- 计划与产物占位检查（已存在则停，脚本不删文件） ---
    # 注意：cmd 对「带引号程序 + 带引号重定向」组合会解析失败，下列路径不得含空格
    $gradleArgs = "--no-daemon -PskipWix -PwixDir=" + $WixDir
    $plan = @()
    if ($wantZip) {
        $plan += @{ Name = "桌面绿色版 app-image"; Cmd = ($Gradle + " " + $gradleArgs + " :app-desktop:createDistributable > " + (Join-Path $PSScriptRoot "_rel-dist.log") + " 2>&1"); Log = (Join-Path $PSScriptRoot "_rel-dist.log") }
        $plan += @{ Name = "桌面 AOT 缓存录制";     Cmd = ($Gradle + " " + $gradleArgs + " :app-desktop:aotCache > " + (Join-Path $PSScriptRoot "_rel-aot.log") + " 2>&1"); Log = (Join-Path $PSScriptRoot "_rel-aot.log") }
    }
    if ($wantMsi) {
        $plan += @{ Name = "桌面 msi";              Cmd = ($Gradle + " " + $gradleArgs + " :app-desktop:packageMsi > " + (Join-Path $PSScriptRoot "_rel-msi.log") + " 2>&1"); Log = (Join-Path $PSScriptRoot "_rel-msi.log") }
    }
    if ($wantApk) {
        $plan += @{ Name = "移动端 APK";            Cmd = ($Gradle + " --no-daemon :androidApp:assembleDebug > " + (Join-Path $PSScriptRoot "_rel-apk.log") + " 2>&1"); Log = (Join-Path $PSScriptRoot "_rel-apk.log") }
    }
    $existing = @()
    if ($wantZip -and (Test-Path -LiteralPath $zipOut)) { $existing += $zipOut }
    if ($wantMsi -and (Test-Path -LiteralPath $msiOut)) { $existing += $msiOut }
    if ($wantApk -and (Test-Path -LiteralPath $apkOut)) { $existing += $apkOut }
    if ($existing.Count -gt 0) {
        Fail ("产物已存在，请先手动清理后再跑（脚本不删文件）: " + ($existing -join "; ")) $exitArg
    }

    Write-Step ("计划 " + $plan.Count + " 个构建步骤:")
    foreach ($s in $plan) { Write-Host ("    " + $s.Name) }
    if ($wantZip) { Write-Host ("    产物 -> " + $zipOut) }
    if ($wantMsi) { Write-Host ("    产物 -> " + $msiOut) }
    if ($wantApk) { Write-Host ("    产物 -> " + $apkOut) }
    Write-Step '凭据将从 LobsterSec 保险箱读取：platypus-ms-client-id（必填）、platypus-cf-api-key（可选）。'
    if (-not $Apply) {
        Write-Step 'dry-run：未执行任何构建、未读保险箱。确认无误后加 -Apply 重跑。'
        exit $exitOk
    }

    # --- 读保险箱：口令只问一次，经环境变量给 vault.ps1，明文不落盘 ---
    $sec = Read-Host '保险箱口令' -AsSecureString
    $b = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
    try { $env:LOBSTER_VAULT_PASS = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($b) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($b) }
    try {
        $id = Read-VaultEntry $IdName
        if ($id -eq "") {
            Fail ('保险箱里没有 platypus-ms-client-id（必填）。先运行: sec vault set platypus-ms-client-id') $exitArg
        }
        Write-Step ("已从保险箱读取注入 ID（长度 " + $id.Length + "，不回显）")
        $cfKey = Read-VaultEntry $CfName
        if ($cfKey -eq "") {
            Write-Step '保险箱里没有 platypus-cf-api-key（可选）：正式版将不内置 CurseForge Key。'
        } else {
            Write-Step ("已从保险箱读取 CurseForge Key（长度 " + $cfKey.Length + "，不回显）")
        }

        # --- 真正的构建：密钥经环境变量传给 Gradle，结束必须清除 ---
        $env:PLATYPUS_MS_CLIENT_ID = $id
        if ($cfKey -ne "") { $env:PLATYPUS_CF_API_KEY = $cfKey }
        foreach ($s in $plan) { Invoke-Build $s.Name $s.Cmd $s.Log }
    } finally {
        Remove-Item Env:PLATYPUS_MS_CLIENT_ID -ErrorAction SilentlyContinue
        Remove-Item Env:PLATYPUS_CF_API_KEY -ErrorAction SilentlyContinue
        Remove-Item Env:LOBSTER_VAULT_PASS -ErrorAction SilentlyContinue
    }

    # --- 归档产物 ---
    New-Item -ItemType Directory -Force -Path $outWin, $outAnd | Out-Null
    $srcMsi = Join-Path $Root ("app-desktop\build\compose\binaries\main\msi\Platypus Preview-" + $VerBase + ".msi")
    $srcApk = Join-Path $Root "androidApp\build\outputs\apk\debug\androidApp-debug.apk"
    if ($wantZip) {
        $zipCmd = Join-Path $PSScriptRoot ("_zip-" + $Ver + ".cmd")
        # PS 数组字面量会把「字符串 + 括号表达式」拆成两个元素，先拼好再进数组
        $srcLine = "set SRC=" + (Join-Path $Root "app-desktop\build\compose\binaries\main\app")
        $outLine = "set OUT=" + $zipOut
        $zipLines = @(
            "@echo off",
            $srcLine,
            $outLine,
            "tar -a -c -f `"%OUT%`" -C `"%SRC%`" `"Platypus Preview`"",
            "set RC=%ERRORLEVEL%",
            "echo tar_exit=%RC%",
            "exit /b %RC%"
        )
        [System.IO.File]::WriteAllLines($zipCmd, $zipLines)
        Invoke-Build "打 zip 包" $zipCmd $zipCmd
        if (-not (Test-Path -LiteralPath $zipOut)) { Fail ("zip 打包后产物不存在: " + $zipOut) $exitRun }
    }
    if ($wantMsi) {
        if (-not (Test-Path -LiteralPath $srcMsi)) { Fail ("msi 产物不存在: " + $srcMsi) $exitRun }
        Copy-Item -LiteralPath $srcMsi -Destination $msiOut
    }
    if ($wantApk) {
        if (-not (Test-Path -LiteralPath $srcApk)) { Fail ("APK 产物不存在: " + $srcApk) $exitRun }
        Copy-Item -LiteralPath $srcApk -Destination $apkOut
    }
    Write-Step "产物与校验:"
    foreach ($f in @($zipOut, $msiOut, $apkOut)) {
        if (Test-Path -LiteralPath $f) {
            $h = Get-FileHash -LiteralPath $f -Algorithm SHA256
            Write-Host ("    sha256 " + $h.Hash + "  " + $f + "  (" + (Get-Item -LiteralPath $f).Length + " B)")
        }
    }
    Write-Step "完成。按出包规则：验证通过后再从 releases\test 晋升。"
    exit $exitOk
}
catch {
    Write-Host ("[x] " + $_.Exception.Message) -ForegroundColor Red
    Write-Host ("    位置: " + $_.InvocationInfo.PositionMessage) -ForegroundColor DarkGray
    Remove-Item Env:PLATYPUS_MS_CLIENT_ID -ErrorAction SilentlyContinue
    Remove-Item Env:PLATYPUS_CF_API_KEY -ErrorAction SilentlyContinue
    Remove-Item Env:LOBSTER_VAULT_PASS -ErrorAction SilentlyContinue
    exit $exitRun
}
