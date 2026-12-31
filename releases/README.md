# 发布产物目录

两条产品线与测试候选分目录存放，互不覆盖（2026-12-31 更名：原 `stable/`、`preview/` 两目录合并为 `re/`；测试候选从 `test-artifacts/builds/` 改为固定的 `test/`，不再散放 `dist/` 或 app-desktop 产物目录）。

| 目录 | 产品 | 版本号规则 |
|---|---|---|
| `re/preview/` | 鸭嘴兽·孵化版（`0.x-preview.N`，旧称 re 测试版）；含 `-preview` 为孵化线 |
| `re/releases/` | 正式版（`1.0.0` 起进位）；文件名不含 `-preview` |
| `test/` | 测试版：自测候选、本地测试包（命名 `Platypus-Launcher-<版本>.<K>-…`，见下文命名节），验证通过后晋升进 `re/preview/` |

各自再按平台分目录：`android/`、`windows/`、`linux/`。

> **三档名称**：自测候选叫测试版，对应 `test/`；通过测试后留下的预发布包叫孵化版，对应 `re/preview/`；孵化确认无问题后才晋升正式版，对应 `re/releases/`。历史文档里的「re 测试版」是孵化线的旧称，指对外孵化线，不是未验证的测试候选。

**正式版三端都有**（`windows/`、`linux/`、`android/`）；**对外公开的 preview 孵化包只有桌面端**（`windows/`、`linux/`），
移动终端的孵化版（即开源版）只公开源码、不发安装包。

> **正式版目前还没有留存包。** 2026-11-16 曾按 `1.0.0` 出过一批（msi / zip / apk），
> 试用后判定问题较多、不足以作为第一个正式版，代码已退回 `0.8.0-preview.21` 继续修复，
> 该批产物随之作废，可以删除。正式线自修复完成后重新从 `1.0.0` 起算。

## 两条产品线：re 正式版、re 孵化版（preview 对外线）

自 1.0.0 起产物分为两条产品线。**发布前须确认本次发布的是哪一种。** 两条线用同一份代码，
区别只有版本号、打几个平台、是否注入应用 ID 与服务地址。

### 一、re 正式版（`re/releases/`，文件名不含 `-preview`）

- 平台：**桌面端 + 移动终端**，三端齐全。
- 完整包：下载、加载器安装、模组搜索、联机均已包含，自带服务地址，装完即可联网。
- 内置微软应用 ID 与 CurseForge API Key（`-Pplatypus.msClientId=` / `-Pplatypus.cfApiKey=` 或对应环境变量，均以 AES-256-GCM 密文进包，明文不在包内），下载者无需填写任何内容。
- **出包分工（2026-12-31 用户定）**：正式版由用户手动打包（`dist/build-release.cmd`，凭据存 LobsterSec 保险箱：`sec vault set platypus-ms-client-id` / `sec vault set platypus-cf-api-key`，脚本每次构建读取、用完即清，不落盘明文）；孵化版由智能体打包，不注入凭据。

  正式版出包三步（用户手动）：

  1. 一次性存入凭据（值不落盘明文，复制后可用 `-FromClipboard` 免手打）：

     ```
     sec vault set platypus-ms-client-id
     sec vault set platypus-cf-api-key      （可选：不内置则导 CurseForge 包时用户自己填）
     ```

  2. 双击 `dist/build-release.cmd`（或命令行 `build-release.ps1 -Menu 1..5 -Apply`）选构建目标；可多选，如 `-Menu 1,4` = 桌面绿色版 + 移动端 APK。
  3. 输一次保险箱口令；脚本取出两条值经环境变量传给 Gradle，构建完即清——口令与明文不落盘、
     不回显、不进日志，包内只留 AES-256-GCM 密文。dry-run（不加 `-Apply`）不读保险箱。
- 首次启动要求登录正版账号，**验证一次后长期有效**（PCL-CE、HMCL 均为同一口径）：
  登录成功后持续记住，之后启动不再询问。允许离线进入游戏等同于为盗版提供明确入口，
  而「该启动器不支持盗版」是此类项目得以立足的前提。
- 源码不随包分发，但与仓库主干为同一份代码，差别仅在于版本号与是否注入凭据。
- 所属产品线仅由版本号判定：含 `-preview` 属于 preview 孵化版线，不含则属于正式版（见 [`Brand.kt`](../core/src/main/kotlin/io/github/huang404yan/platypus/core/Brand.kt) 的 `isPreview`）。

### 二、re 孵化版（`re/preview/`，文件名含 `-preview`）

- 平台：**只有桌面端**。移动终端的孵化版（即开源版）只公开源码、不发安装包 —— 安卓端本来以正式版为主，
  且很少有人改动，再发一份安装包只会让人分不清该装哪个。
- **对外发布的那一份是空壳**：不内置应用 ID，也不含任何下载与搜索服务地址（由 `-Pplatypus.shell=true` 构建）。
  版本清单、加载器、模组搜索得先在「设置 → 下载设置 → 服务地址」填一个镜像根才有内容，填完立刻生效、以后一直用；
  没填之前界面照旧能浏览、本机已有实例照旧能改，下载页与模组搜索是空的 —— 那不是坏了。
  应用 ID 同理，自己申请一个填进「设置 → 账号」即可。
- **填过一次就一直记住**：覆盖安装、换新版本、升级都不回冲掉已填的 ID 与地址，
  这一点有专门的单测与冒烟守着（`SettingsRepositoryTest` 的 `keepUserFilled` 一组）。
- **面向其他构建者**：这条线存在的意义是「能编译者即可发布」。任何人 fork 本仓库并按下列
  命令构建出包，即为其自己的 preview 包；自己编一份带服务地址的也允许，那等于替使用它的人承担镜像流量。
- 源码完全公开，对可任意修改的代码设置校验并无实际作用：preview 孵化线不强制正版登录，
  首次启动仅弹出一次说明窗口。
- 发布时必须勾选 Pre-release，且不标记 Latest。



### 出包命令

```bash
# re 正式版（完整包，注入发行方自身的 client ID 与服务地址；三端都出）
./gradlew :app-desktop:createDistributable -Pplatypus.msClientId=<你的 ID>
./gradlew :androidApp:assembleRelease

# re 孵化版（空壳，不注入 ID：版本号含 -preview，并加 shell 开关；只出桌面端）
./gradlew :app-desktop:createDistributable -Pplatypus.shell=true
```

空壳开关写入 `core/build/generated/.../BuildInfo.kt` 的 `SHELL`，运行期不可更改；
所有联网地址均由 [`Endpoints.kt`](../core/src/main/kotlin/io/github/huang404yan/platypus/core/Endpoints.kt) 统一输出，在空壳包中全部指向用户填写的镜像根。
本机调试与单元测试跑在完整包一侧（不带该开关）。

### 禁止放入的内容

**对外 preview 孵化包（空壳，旧称 re 测试版）**不得携带私有凭据：任何随安装包分发的 ID，都等于让所有下载者共用
他人名下的应用注册，由此导致的限流、配额收紧或滥用认定，均超出获取安装包者所能处理的范围。
仓库中该项恒为空串，取值顺序见 [`ClientIds.kt`](../core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/auth/ClientIds.kt)。re 正式版恰好相反：必须
由发行方注入其自行申请的那一份，该 ID 归发行方所有，不随源码分发。

两侧的实现与设计理由见 [`Endpoints.kt`](../core/src/main/kotlin/io/github/huang404yan/platypus/core/Endpoints.kt)（地址的统一出口）与 [`edition/`](../core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/edition)（两条线的差异）。

## 孵化版不占正式版版本号

`0.x-preview.N` 与 `1.0.0` 是两条独立的号段，互不占用：

- preview 孵化版的版本号可发至 `0.9-preview.N`、`0.10-preview.N`，正式版仍从 `1.0.0` 起算。
- 正式版发布后版本号只向前推进；preview 孵化版继续停留于 `0.x-preview.N`，不会占用正式版号段。
- 在 GitHub 发布 preview 孵化包时**必须勾选 Pre-release**，不得标记为 Latest，否则用户易把孵化包误当正式版下载。
- 孵化版在 `re/preview/`、正式版在 `re/releases/`，靠子目录区分，不靠文件名互查；同一版本号在同一档只保留一份。

## 三档留存与晋升（2026-12-31 澄清：test → re/preview → re/releases）

留存流程分三个状态，不能把「测试版」和「孵化版」混着叫：**测试版**是还在验证、通过后成为孵化版的候选；**孵化版**是测试通过后的预发布版，确认无问题后才晋升为**正式版**。

- **测试版**：放在 `releases/test/<平台>/`（固定位置，不再散放 `dist/` 或 app-desktop 产物目录）；**所有包先进 test**，每平台最多保留 **3 个候选包**（Windows msi + zip 成对占 1 位）；验证通过后**只保留新版（晋升走的那一份）晋升孵化版**。
- **孵化版**：放在 `releases/re/preview/<平台>/`（文件名含 `-preview`），每平台最多保留 **3 份**；孵化确认无问题后晋升正式版；**晋升完成后孵化档仅保留最新 1 份**（晋升走的那一份），其余历史孵化包淘汰。
- **正式版**：放在 `releases/re/releases/<平台>/`（文件名不含 `-preview`），每平台最多保留 **3 份历史正式包**，包括刚晋升的那一份；正式历史位满时淘汰最旧的完整历史包。
- **一句话口径**：晋升完成后只有正式版存在 3 份，test 与孵化档各仅保留最新 1 份。
- Windows 同一版本、同一形态的安装包与绿色版成对交付：msi + zip 合起来占 **1 份包位**，清理时成对保留或成对淘汰，不拆开计数。名额按移动端、桌面端、Linux 分别计算，不跨平台借位。
- `releases/test/<平台>/` 是测试候选区，不占孵化或正式名额；`test-artifacts/`（仓库根）只放 e2e 夹具与日志，不放发布候选包。
- 官方发布的空壳预览包与自编带服务地址的 `-full-local-<批次>` 是不同产物，**文件名必须可区分**（见下节命名规则）；同版本号也不能覆盖或合并成一份。新旧的排序先看版本，再同版本看实际产出时间。

## 命名

```
Platypus-Launcher-<ver>-android.apk
Platypus-Launcher-<ver>-win-x64.msi
Platypus-Launcher-<ver>-win-x64.zip
Platypus-Launcher-<ver>-linux-x64.AppImage
```

`<ver>` 为完整版本号，含 preview 后缀时属于 preview 孵化版线，例如 `0.8.0-preview.1`；`1.0.0` 属于正式版线。文件名本身已可区分，无需附加其他标记。

**官方发布的产物一律不带附加后缀**：正式版是完整包、对外 preview 孵化包是空壳，版本号本身就分得开。
自己编一份带服务地址的 preview 包（不加 `-Pplatypus.shell=true`）时，文件名加 `-full` 后缀以区分，
例如 `Platypus-Launcher-0.8.0-preview.22-win-x64-full.zip`；不加后缀的按官方口径理解为空壳。

### 测试版命名：版本号后追加测试序号（仅文件名，2026-12-31 定）

测试版（`test/` 里的自测/本地测试包）文件名在当前发布版本号后追加 `.K` 递增：

```
Platypus-Launcher-0.8.0-preview.28.1-win-x64.zip
Platypus-Launcher-0.8.0-preview.28.2-win-x64.zip
```

- `K` 从 1 递增，**同一发布版本周期内不重置**（28 出多少个测试包就累到 28.K；下一个发布版本 `0.8.0-preview.29` 之后从 `29.1` 重新计）。
- **仅文件名**：版本号单真源（根 `build.gradle.kts`）与包内 `BuildInfo.VERSION` 不动，窗口标题仍显示 `0.8.0-preview.28`；防呆靠解压目录与文件名里的序号，防止拿旧包测新修复误判「改了没生效」。
- 测试序号**不占发布号段**：不打 tag、不发 Release，正式发布仍从干净的 `preview.N+1` 连号。
- 测试版只出桌面端（与孵化线口径一致）；`-full` 后缀与 `.K` 序号可并用（如 `…-preview.28.1-win-x64-full.zip`）。

### 测试包一键出包与验证（2027-01-01 加 `dist/build-test.ps1`）

```
dist\build-test.cmd -Seq 26 -Symbols "BuildSeal" -Apply
```

- 默认 dry-run（不加 `-Apply` 只打印计划）；`-Seq` 缺省取现有最大序号 +1；`-Keep` 默认 3；`-WaitSec` 默认 15。
- `-Apply` 依次跑 `:app-desktop:createDistributable :app-desktop:aotCache`（`-PskipWix`）→ `tar` 打 `releases\test\windows\Platypus-Launcher-<版本>.<Seq>-win-x64.zip` → sha256 → 解包到 `dist\_test-unpack-<Seq>` → 扫 `-Symbols` 在 core/ui jar 的 `.class` 字节里是否命中（0 即失败）→ 启动解包 exe 等窗口标题含「鸭嘴兽」→ 超 `-Keep` 的最旧测试包走回收站 → 解包目录与日志也走回收站。
- 任一步失败即停并保留 `dist\_test-build-<Seq>.log` 与解包目录；退出码 0 成功 / 1 参数环境 / 2 执行失败。

### Windows 为两种形态，并非二选一

jpackage 在 Windows 上只能产出 **msi 安装包** 或 **app-image 目录**，两者均需交付：

| 后缀 | 来源任务 | 获取后的使用方式 |
|---|---|---|
| `.msi` | `:app-desktop:packageMsi` | 双击安装，提供开始菜单快捷方式，可卸载 |
| `.zip` | `:app-desktop:createDistributable` 后打包 app-image 目录 | 解压至任意位置，双击 `<包名>\<包名>.exe` 直接运行，不写入注册表 |

**不存在 `-win-x64.exe` 单文件形态**：jpackage 不产出独立 exe，早期的 `.exe` 命名属于对产物形态的误判，已废弃。zip 中的 exe 必须与同目录的 `app/`、`runtime/` 配合使用，单独复制无法运行。

同一版本可同时存在两种官方形态（安装版面向普通用户，zip 面向不希望安装的用户）；它们合起来占 **1 份历史包位**，不能把安装版与绿色版分别计数。

### 打 msi 需要本机有 WiX

jpackage 打包 msi 依赖 WiX Toolset 3.x 的 `candle.exe` / `light.exe`。本机 WiX 置于仓库之外（**不安装、不进仓库**），构建时由根 `build.gradle.kts` 复制至 `build/wix311/`：

```
# 三种方式任选其一（按优先级）
gradle.bat -PskipWix -PwixDir=D:\ruanjian\kaifa\gongju\wix314 :app-desktop:packageMsi   # 1) 显式参数
set PLATYPUS_WIX_DIR=D:\ruanjian\kaifa\gongju\wix314                                    # 2) 环境变量
# 3) candle.exe 在 PATH 里，自动查找
```

`-PwixDir` 可指向 WiX 整包目录或其下的 `bin/`。**必须配合 `-PskipWix`**：该启动参数禁用 downloadWix（不访问 GitHub 下载），再由上述逻辑铺好 `build/wix311`。

`build/` 会被 `clean` 清除，因此 `clean` 之后首次打包 msi 需重新复制一次（约 117 MB，耗时数秒）。仅出 zip（`createDistributable`）时不需要 WiX。

## 产物不进仓库

本目录（除本文件外）已在 `.gitignore` 中，**仅作为本机暂存区**。对外分发通过 GitHub Releases 附件进行：仓库历史只保留源码与构建必需的文件，二进制文件一旦提交便无法从历史中移除，只会持续增大仓库体积（当前 5 个 Android 包约 60 MB，单个桌面安装包约 60 MB，一年累计可轻易超过 1 GB）。

出包流程：本地构建并验证 → 测试包放 `test/<平台>/`（最多 3 个候选），通过后只留 1 个最终测试包 → 晋升到 `re/<平台>/` 作孵化版（最多 3 份历史孵化包）→ 确认无问题后就地转正式版（仍在 `re/<平台>/`，最多 3 份历史正式包）。每次满额时淘汰对应阶段的完整历史包，不拿测试候选占正式名额。

## 不放什么

- 签名私钥、`keystore`、`*.jks`：永不进仓库
- 构建中间产物（`build/`、`.gradle/`）：已在 `.gitignore` 中
- 调试版：仅放对外可安装的包

### 公开分发的包不携带他人凭据，也不携带任何隐私内容

对外 preview 孵化包（空壳）是公开分发、由他人自行构建的包，以下为硬性约束，出包前须逐条核对：

- **不内置第三方 Client ID**。OAuth 的 `client_id` 并非密钥，但内置他人注册的 ID
  等于让所有下载者共用同一份配额，并共担该 ID 随时被关闭的风险。对外 preview 孵化包出包时既不得传入
  `-Pplatypus.msClientId`，也不得设置 `PLATYPUS_MS_CLIENT_ID`，`BuildInfo.MS_CLIENT_SEALED` 与
  `MicrosoftEndpoints.DEFAULT_CLIENT_ID` 均须为空串，正版登录由用户自行注册
  （步骤见界面「设置 → 账号」第一张卡片，取值顺序见 [`ClientIds.kt`](../core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/auth/ClientIds.kt)）。
  **正式版另作处理**：由构建方在本机注册并注入，该 ID 归发行方所有，不随源码分发。
  正式版未注入 ID 时程序不会无法启动（首启弹窗可关闭，正文已写明缺少 ID），但微软登录不可用，
  因此发布正式版前必须确认 ID 确已注入。三条取值路径的优先级见 [`ClientIds.kt`](../core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/auth/ClientIds.kt)。
- **对外 preview 孵化包还须确认不含服务地址**：以 `-Pplatypus.shell=true` 出包后，
  `BuildInfo.kt` 中的 `SHELL` 必须为 `true`，且包内不得残留任何内置镜像根。
  正式版相反，`SHELL` 应为 `false`（完整包，自带服务地址）。
- **不携带任何隐私内容**：真实账号、UUID、refresh_token、本机路径与用户名、
  诊断页导出的现场信息、日志文件、`settings.json`、`accounts.json` 以及 `.minecraft` 中的任何内容。
- **不得缺少申请指引**：Release 说明中必须包含一段说明「正版登录需先自行填写应用 ID」，
  并写明填写位置（界面「设置 → 账号」第一张卡片）。仅写在仓库中不算数，用户获取到的是附件。

出包前自检（自代码修改完成到打包之间执行一次）：

```bash
# 排除 src/test：单元测试中的 ID 仅为「格式合法的样本」，并非实际使用的凭据
grep -rn "04b07795\|1950a258" --include=*.kt --exclude-dir=test .   # 应无输出
grep -rn "C:\\Users\\|/home/[a-z]" --include=*.kt --include=*.json .   # 应无输出
grep -n "DEFAULT_CLIENT_ID" core/src/main/kotlin/io/github/huang404yan/platypus/core/auth/MicrosoftAuth.kt
# 第四条应输出：const val DEFAULT_CLIENT_ID = ""
```

对外 preview 孵化包（空壳）还须确认构建产物中该常量为空（上一条仅检查源码常量，注入值经由另一条路径）：

```bash
# 出包后在构建目录中核对：未注入时 MS_CLIENT_SEALED / KEY_A / KEY_B / KEY_C 四个常量均应为 ""
grep -n "MS_CLIENT_SEALED\|MS_CLIENT_KEY" core/build/generated/platypus/kotlin/io/github/huang404yan/platypus/core/BuildInfo.kt
# 确认环境变量未残留于 shell（Windows 的 set 与 bash 的 env 均需检查）
env | grep PLATYPUS_MS_CLIENT_ID    # 应无输出
# 空壳包：此行应输出 true
grep -n "SHELL" core/build/generated/platypus/kotlin/io/github/huang404yan/platypus/core/BuildInfo.kt
```

若曾为调试在 IDE 或命令行中设置过 `-Pplatypus.msClientId=` 或 `PLATYPUS_MS_CLIENT_ID`，
出包前必须清除，否则该开发用 ID 会静默进入对外 preview 孵化包。
