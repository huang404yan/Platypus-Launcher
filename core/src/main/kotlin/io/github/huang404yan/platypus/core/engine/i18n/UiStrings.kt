package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.Credits

/**
 * 一种语言的全部界面文案。
 *
 * 只是一个查表入口，不含任何状态：谁在用哪种语言由界面上那层 CompositionLocal 决定，
 * 这里不记「当前语言」。这样同一个进程里可以同时拿两份（测试要对照两种语言，
 * 关于页以后可能要把界面语言与游戏语言并列展示），也不必为「哪一份是当前的」
 * 造一个进程级变量。
 *
 * ## 为什么有的句子是 get、有的句子是方法
 *
 * 纯句子走 [get]，带数字的句子走方法。分界线是「在外面拼会不会拼错」：
 *
 * - 中文说「12 个文件」，量词是一个固定字，外面拼也不会错；
 * - 英文得在 `1 file` 与 `12 files` 之间变，单复数在实现里，外面拼必然错；
 * - 「合计 … 个文件 · …」这种句子两种语言的语序还不一样（中文先说合计，
 *   英文把 total 放末尾）。
 *
 * 所以凡是「数字 + 量词 + 单位」凑一句的，一律进这一层当方法，与 [goTo] 同一个理由。
 * 数字的格式化（几位小数、KB 还是 MB）不归这一层：调用方算好了再传进来，
 * 这一层只负责把算好的东西排成一句话。这条界线让翻译的人不用懂字节换算，
 * 也让 formatBytes 只有一份实现。
 */
interface UiStrings {
    /** 取这句话。键都在 [UiText] 里穷举过，取不到这种事不存在。 */
    operator fun get(key: UiText): String

    /** 「去「<某页>」」这种带页面名的句子。 */
    fun goTo(where: String): String

    /** 百宝箱 · 某一类垃圾的现状：「12 个文件 · 3.2 MB」，超上限时补一句。 */
    fun junkLine(files: Int, size: String, truncated: Boolean): String

    /** 百宝箱 · 三类垃圾合计：「合计 12 个文件 · 3.2 MB」。 */
    fun junkSummary(files: Int, size: String, truncated: Boolean): String

    /** 百宝箱 · 空间分析合计：「合计 3.2 MB」，条目被截断时说明这是下限。 */
    fun spaceSummary(size: String, truncated: Boolean): String

    /** 百宝箱 · 空间分析里被折叠掉的条目数：「…另有 3 项更小的没列出。」 */
    fun spaceHidden(count: Int): String

    /** 百宝箱 · 确认对话框正文：「将删除 12 个文件，约 3.2 MB。」 */
    fun confirmBody(files: Int, size: String): String

    /**
     * 百宝箱 · 清理结果的一句话，区分「全清了」「删了一些」「一个没删成」三种。
     *
     * 第三种不会从界面上走到（一个都没删成时 JunkCleaner 报的是 Outcome.Failed，
     * 界面直接显示那条失败原因），但函数留着这条分支：以后若改成部分失败也算成功，
     * 这里就是唯一要动的地方。
     */
    fun cleanResult(deleted: Int, freed: String, failed: Int): String

    /** 手机百宝箱的空间分析脚注：手机多一行「启动器数据」的说明，与桌面那句不是同一段话。 */
    val androidToolboxSpaceFootnote: String

    /** 百宝箱 · 空间分析顶上那行「根目录：C:/…」。 */
    fun rootPath(path: String): String

    /** 设置页 · 保存结果一句话：成功，加上被夹回允许区间的几项，末尾可能跟一句提醒。 */
    fun savedNote(
        memoryClamped: Triple<Int, Int, Int>?,
        hoursClamped: Triple<Int, Int, Int>?,
        keepClamped: Triple<Int, Int, Int>?,
        problem: String?,
    ): String

    /** 设置页 · 导入解析成功但写盘失败：要把「文件不对」与「盘写不进去」分开说。 */
    fun importSaveFailed(reason: String): String

    /** 设置页 · CurseForge 的 Key 存好了，只露出前几位。 */
    fun curseKeySaved(prefix: String): String

    /** 设置页 · 服务地址存好了。 */
    fun serverBaseSaved(base: String): String

    /** 设置页 · 其他：上次保存的时刻。 */
    fun lastSavedAt(stamp: String): String

    /** 设置 · 启动：自动内存那一行，说明本机物理内存算出来是多少。 */
    fun memoryAutoLine(totalGb: Int, autoMb: Int, preset: String, percent: Int): String

    /** 设置 · 启动：读不到物理内存时那一行。 */
    fun memoryNoTotalLine(autoMb: Int): String

    /** 设置 · 启动：手动模式下范围那一段。 */
    fun memoryManualHint(minMb: Int, maxMb: Int): String

    /** 设置 · 启动：游戏语言跟着系统时那一句。 */
    fun gameLanguageFollowLine(code: String, label: String): String

    /** 设置 · 启动：游戏语言固定成某种时那一句。 */
    fun gameLanguageFixedLine(code: String, label: String): String

    /** 设置 · 下载：同时下几个文件那张卡的说明，末尾带上限。 */
    fun connectionsHint(max: Int): String

    /** 设置 · 下载：自动档那一行的标题。 */
    fun connectionsAutoTitle(default: Int): String

    /** 设置 · 下载：现在到底开几条。 */
    fun connectionsNowLine(auto: Boolean, default: Int, current: Int): String

    /** 设置 · 下载：测速之后建议改哪条源。 */
    fun probeSuggestion(label: String): String

    /** 设置 · 下载：长任务并发那张卡的说明，末尾带默认值。 */
    fun parallelHint(default: Int): String

    /** 设置 · 下载：现在到底能同时跑几个。 */
    fun parallelNowLine(count: Int): String

    /** 设置 · 存档：备份间隔的说明，带区间与默认值。 */
    fun savesIntervalHint(minHours: Int, maxHours: Int, defaultHours: Int): String

    /** 设置 · 存档：保留份数的说明，带默认值。 */
    fun savesKeepHint(defaultKeep: Int): String

    /** 设置 · 其他：便携模式关着时怎么打开，顺带把启动器目录念出来。 */
    fun portableOffHowto(launcherDir: String): String

// ---- 实例详情页（docs/73 H3 第四批）----
    //
    // 这一页的句子几乎都带路径、数量或体积，所以方法多、键少：能整句说死的进键，
    // 中间要塞变量的进方法。数字的格式化仍归调用方（formatBytes 只有一份）。

    /** 实例详情 · 标题下那行「游戏 1.20.1 · 加载器 Forge 47.2.0」，没有加载器就只报版本。 */
    fun gameLine(version: String, loader: String?): String

    /** 实例详情 · 关掉隔离后把实例目录里的东西合并到游戏根目录，三种结果各一句。 */
    fun mergePartial(copied: Int, skipped: Int, failed: Int): String

    /** 实例详情 · 合并完成，但砸掉了几个同名文件。 */
    fun mergeDoneSkipped(copied: Int, skipped: Int): String

    /** 实例详情 · 合并完成，一个都没砸。 */
    fun mergeDone(copied: Int, toDir: String): String

    /** 实例详情 · 资源包 / 光影启用与停用之后那一句。 */
    fun packToggled(fileName: String, enabled: Boolean): String

    /** 实例详情 · 删掉一个包之后那一句。 */
    fun deletedFile(fileName: String): String

    /** 实例详情 · 那个文件本来就不在了。 */
    fun fileAlreadyGone(fileName: String): String

    /** 实例详情 · 文件删光了但登记没摘掉：前半句是删除结果，后半句是登记报错。 */
    fun deleteRegistryFailed(summary: String, detail: String): String

    /** 实例详情 · 开始补齐问题文件。 */
    fun repairStarted(problemFiles: Int): String

    /** 实例详情 · 补齐进度：「已补 3/10 个 · 1.2 MB / 5.0 MB」。 */
    fun repairProgress(done: Int, total: Int, doneSize: String, totalSize: String): String

    /** 实例详情 · 补齐结束但有失败：中间那句来自下载器，末尾保证会再核对一遍。 */
    fun repairDoneWithFailures(detail: String): String

    /** 实例详情 · 打包整个实例的进度。 */
    fun backupProgress(done: Int, total: Int): String

    /** 实例详情 · 内存被夹回允许区间之后那一句。 */
    fun memoryClampedLine(minMb: Int, maxMb: Int, memoryMb: Int): String

    /** 实例详情 · 关掉隔离之后说明数据现在读写在哪儿。 */
    fun isolationClosedLine(gameRoot: String): String

    /** 实例详情 · 打开隔离之后说明数据现在读写在哪儿。 */
    fun isolationOpenedLine(directory: String): String

    /** 实例详情 · 跟随默认内存的实例保存之后。 */
    fun followingDefaultLine(memoryMb: Int): String

    /** 实例详情 · 回列表时那句「已保存 … 的设置」，后面可能跟一句内存被夹的补充。 */
    fun savedNotice(name: String, aside: String?): String

    /** 实例详情 · 回列表那句补充：内存超出范围被改成了多少。 */
    fun memoryClampedAside(minMb: Int, maxMb: Int, memoryMb: Int): String

    /** 实例详情 · 删单个文件的确认框正文。 */
    fun deleteFileBody(fileName: String): String

    /** 实例详情 · 删实例确认框里「12 个文件，3.2 MB」。 */
    fun fileCountLine(count: Int, size: String): String

    /** 实例详情 · 删实例确认框里存档那一行，勾了连存档一起删就换成另一种说法。 */
    fun savesInDeleteLine(count: Int, size: String, deleteToo: Boolean): String

    /** 实例详情 · 删实例确认框里「先改名再删、失败改回原名」那段。 */
    fun deleteRenameNote(versionDirName: String): String

    /** 实例详情 · 资源包 / 光影列表的标题行：「资源包 · 3 个」。 */
    fun packListHeader(title: String, count: Int): String

    /** 实例详情 · 这类包一个都没有时那句，带上类别名与目录名。 */
    fun packEmptyHint(label: String, dirName: String): String

    /** 实例详情 · 一个包的元信息行：体积、pack_format、点一下会怎样。 */
    fun packMetaLine(size: String, packFormat: Int?, enabled: Boolean): String

    /** 实例详情 · 「已装资源包」那一行的值。 */
    fun installedCount(count: Int): String

    /** 实例详情 · 「库条目」那一行的值。 */
    fun libraryCount(count: Int): String

    /** 实例详情 · Java 列表里的一个候选，正好是版本要求的那个会单独标一句。 */
    fun javaRuntimeButton(major: Int, vendor: String?, exact: Boolean, path: String): String

    /** 实例详情 · 本机探测到几个 Java。 */
    fun runtimesFound(count: Int): String

    /** 实例详情 · 没有正好是要求版本那个 Java 时，解释为什么不用更高的顶替。 */
    fun noExactJava(required: Int): String

    /** 实例详情 · 「需要的 Java」那一行的值，清单里没写就说明是按规则推断的。 */
    fun requiredJavaLine(major: Int?, component: String?, inferred: Int): String

    /** 实例详情 · 备注卡的说明，带上限字数。 */
    fun noteHint(maxChars: Int): String

    /** 实例详情 · 输入框里还有首尾空白或超长时那句提醒。 */
    fun noteTrimHint(maxChars: Int): String

    /** 实例详情 · client jar 在，顺带报体积。 */
    fun clientJarPresent(size: String): String

    /** 实例详情 · 完整性检查的进度。 */
    fun integrityChecking(done: Int, total: Int): String

    /** 实例详情 · 问题文件太多只列了前几个。 */
    fun moreProblems(count: Int): String

    /** 实例详情 · 补齐按钮上写要补几个文件。 */
    fun repairButton(problemFiles: Int): String

    /** 实例详情 · 「占了多少地方」那张卡的合计。 */
    fun diskTotal(size: String): String

    /** 实例详情 · 一个目录占了多少：不存在就明说，存在就报文件数与体积。 */
    fun dirUsageLine(exists: Boolean, fileCount: Int, size: String): String

    /** 实例详情 · 隔离开关当前是开还是关。 */
    fun isolationStateLine(on: Boolean): String

    /** 实例详情 · 关着隔离时说明游戏读写的是游戏根目录下那一份。 */
    fun isolationSharedNote(gameRoot: String): String

    /** 实例详情 · 「存档与模组在」那一行后面缀的共用说明；开着隔离时没有。 */
    fun sharedSuffix(isolated: Boolean): String

    /** 实例详情 · 跟随设置里的默认隔离那一段。 */
    fun followDefaultLine(defaultIsolation: Boolean): String

    /** 实例详情 · 关掉隔离时实例目录里还有哪些东西会失联。 */
    fun pendingDirsLine(dirs: List<String>): String

    /** 实例详情 · 删整个实例那张卡的说明，开头要把版本目录念出来。 */
    fun deleteInstanceNote(versionDir: String): String

    /** 设置 · 失败提示：前缀与具体原因拼接，中文冒号后直接接，英文要补一个空格。 */
    fun failureLine(prefix: String, detail: String): String

    /** 实例页 · 游戏目录切过去了，提示去点「全部登记」。 */
    fun switchedRoot(path: String): String

    /** 实例页 · 登记好了一条。 */
    fun registeredOne(name: String): String

    /** 实例页 · 登记好了，但这台机器缺那个主版本的 Java。 */
    fun registeredOneNeedsJava(name: String, requiredMajor: String): String

    /** 实例页 · 一次登记了好几条。 */
    fun registeredCount(count: Int): String

    /** 实例页 · 批量登记里有几条没成，只报第一条原因。 */
    fun registeredPartial(ok: Int, failed: Int, firstError: String): String

    /** 实例页 · 内存存好了。 */
    fun memorySaved(mb: Int): String

    /** 实例页 · 内存存好了，而且这个值就是设置里的默认值，所以继续跟随。 */
    fun memorySavedFollowing(mb: Int): String

    /** 实例页 · 收藏了一条。 */
    fun pinned(name: String): String

    /** 实例页 · 取消收藏了一条。 */
    fun unpinned(name: String): String

    /** 实例页 · 锁上了一条。 */
    fun locked(name: String): String

    /** 实例页 · 解锁了一条。 */
    fun unlocked(name: String): String

    /** 实例页 · 备注被清空了。 */
    fun noteCleared(name: String): String

    /** 实例页 · 备注存好了，要把原文念出来给用户确认。 */
    fun noteSaved(note: String): String

    /** 实例页 · 把一条实例移出了分组。 */
    fun movedOutOfGroup(name: String): String

    /** 实例页 · 把一条实例放进某个组。 */
    fun putInGroup(name: String, group: String): String

    /** 实例页 · 把勾选的几条一起移出分组。 */
    fun batchMovedOut(count: Int): String

    /** 实例页 · 把勾选的几条一起放进某个组。 */
    fun batchPutIn(count: Int, group: String): String

    /** 实例页 · 批量写盘有几条没成，说清成了几条。 */
    fun batchPartial(failed: Int, firstError: String, saved: Int): String

    /** 实例页 · 要给整组改名，可那个组里一条实例都没有。 */
    fun groupHasNothing(from: String): String

    /** 实例页 · 整组解散，成员回到未分组。 */
    fun groupDissolved(from: String, count: Int): String

    /** 实例页 · 整组改名的结果。 */
    fun groupRenamed(from: String, to: String, count: Int): String

    /** 实例页 · 移除登记成功，说明文件还在。 */
    fun registrationRemoved(name: String): String

    /** 实例页 · 文件已经落地但索引没写进去，两件事要分开说。 */
    fun filesKeptNotRegistered(detail: String): String

    /** 实例页 · 存档没删，搬到哪儿了。 */
    fun savesKeptAt(path: String): String

    /** 实例页 · 新建完成，报实例名与耗时。 */
    fun createdInstance(name: String, seconds: Long): String

    /** 实例页 · 本地已有这份版本，没联网重下，直接登记。 */
    fun adoptedLocal(versionId: String): String

    /** 实例页 · 建好之后页面顶部那条提示。 */
    fun builtHint(name: String, mb: Int): String

    /** 实例页 · 已经分了组的概况：几条、几组、组名。 */
    fun groupSummary(grouped: Int, groups: Int, names: String): String

    /** 实例页 · 列表标题上那行计数：眼前几条、共几条、登记几条、只扫到几条。 */
    fun instanceCountLine(filtered: Boolean, shown: Int, total: Int, registered: Int, scannedOnly: Int, warnings: Int): String

    /** 实例页 · 批量登记按钮：搜索词生效时说的是眼前这批。 */
    fun registerAllButton(filtered: Boolean, count: Int): String

    /** 实例页 · 打开版本目录失败时补的路径说明。 */
    fun dirMissingLine(directory: String): String

    /** 实例页 · 分段标题旁边的条数。 */
    fun sectionCount(count: Int): String

    /** 实例页 · 删除确认框：多少个文件、多大。 */
    fun deleteFileLine(count: Int, size: String): String

    /** 实例页 · 删除确认框：存档几个文件多大，以及留还是删。 */
    fun deleteSavesLine(count: Int, size: String, deleteToo: Boolean): String

    /** 实例页 · 新建卡片顶上那句装到哪儿。 */
    fun newCardTarget(gameDir: String): String

    /** 实例页 · 新建进度行：阶段 · 细节 · 百分比。 */
    fun installProgressLine(step: String, detail: String, percent: Int?): String

    /** 实例页 · 新建卡在某个阶段。 */
    fun installStuckLine(step: String, message: String): String

    /** 实例页 · 新建完成，报 Java 是这次下的还是本机已有。 */
    fun installDoneLine(name: String, javaMajor: Int, freshDownload: Boolean): String

    /** 实例页 · 版本清单没读下来，但手填仍然可用。 */
    fun manifestFailedLine(detail: String): String

    /** 实例页 · 版本清单有几个版本。 */
    fun manifestCountLine(count: Int): String

    /** 实例页 · 手填的版本号不在清单里。 */
    fun manifestUnknownLine(id: String): String

    /** 实例卡片 · 游戏版本，有加载器就缀上。 */
    fun cardVersionLine(gameVersion: String, loaderVersion: String?): String

    /** 实例卡片 · 内存数值那一行，含是否跟随默认、是否已登记。 */
    fun cardMemoryLine(mb: Int, followsDefault: Boolean, registered: Boolean): String

    /** 实例卡片 · 分组那一行。 */
    fun cardGroupLine(group: String): String

    /** 实例卡片 · 备注那一行，没写过时提示去写。 */
    fun cardNoteLine(note: String): String

    /** 实例卡片 · Java 路径那一行。 */
    fun cardJavaLine(path: String): String

    /** 实例卡片 · 上次玩的时间那一行。 */
    fun cardLastPlayedLine(text: String): String

    // ---- 启动页（docs/73 H3 第六批）----
    /** 启动页 · 主按钮是灰的，因为还没选好 Java。 */
    fun launchNeedsJava(major: Int): String
    /** 启动页 · 静默准备 Java 时的阶段文字。 */
    fun javaPrepareLine(major: Int): String
    /** 启动页 · 正在下载 Java。 */
    fun javaDownloadLine(major: Int): String
    /** 启动页 · 准备开始下载 Java。 */
    fun javaDownloadPrepareLine(major: Int): String
    /** 启动页 · 这一版要哪个 Java。 */
    fun javaRequiredLine(major: Int): String
    /** 启动页 · 「自动补 Java N」按钮。 */
    fun javaInstallButton(major: Int): String
    /** 启动页 · 本机正好缺这一份 Java，说明点什么会下。 */
    fun javaMissingExactLine(major: Int): String
    /** 启动页 · 挑选还没跑完，先别报缺 Java。 */
    fun javaPreparingLine(major: Int): String
    /** 启动页 · 补 Java 的进度行。 */
    fun javaProgressLine(detail: String, percent: Int): String
    /** 启动页 · 自动备份没做成。 */
    fun autoBackupFailed(detail: String): String
    /** 启动页 · 自动备份做成了。 */
    fun autoBackupDone(detail: String): String
    /** 启动页 · 账号验证失败：服务器说什么 + 所以该做什么。 */
    fun authFailedLine(prefix: String, detail: String, advice: String): String
    /** 启动页 · 外置登录准备失败，后面跟一句该去哪重登。 */
    fun authSetupFailedLine(detail: String, retry: String): String
    /** 启动页 · 右列小标题「版本 · N 个」。 */
    fun versionCountLine(count: Int): String
    /** 启动页 · 目录里一条版本都没扫到。 */
    fun emptyRootHintLine(inPlace: Boolean): String
    /** 启动页 · 这次启动会直接进哪个存档。 */
    fun quickWorldLine(name: String): String
    /** 启动页 · 没有可复制的内容。 */
    fun copyEmptyLine(label: String): String
    /** 启动页 · 复制好了，带上字符数。 */
    fun copiedLine(label: String, chars: Int): String
    /** 启动页 · 目录打开好了。 */
    fun openedLine(where: String): String
    /** 启动页 · 崩溃报告过长时末尾那句「已截断」。 */
    fun truncatedNote(): String
    /** 启动页 · 崩溃卡片的标题。 */
    fun crashTitle(file: String): String
    /** 启动页 · 崩溃卡片里那句结论。 */
    fun crashAdviceLine(advice: String): String
    /** 启动页 · 状态行：正在起。 */
    fun statusStartingLine(stage: String): String
    /** 启动页 · 状态行：跑起来了，带 PID。 */
    fun statusRunningLine(pid: Long): String
    /** 启动页 · 状态行：退出了，带退出码与是否到过主菜单。 */
    fun statusExitedLine(code: Int, reachedMenu: Boolean, diagnosis: String?): String
    /** 启动页 · 卡片副标题：加载器 · 内存 · 是否跟随默认。 */
    fun cardLoaderLine(loaderLabel: String, mb: Int, followsDefault: Boolean): String
    /** 启动页 · 这个版本没读到要哪个 Java。 */
    fun javaMajorUnknownHint(inPlace: Boolean): String
    /** 启动页 · 本机一个 Java 都没有，说明去哪补。 */
    fun javaNoRuntimeHint(inPlace: Boolean): String
    /** 启动页 · 把 JavaRecommender 的结论接一句「点哪里补」。 */
    fun javaAdviceHint(advice: String, inPlace: Boolean): String
    /** 启动页 · 这一轮里不止一个版本在跑。 */
    fun runningTotalHint(count: Int): String
    /** 启动页 · 正在起新版、旧版还在跑。 */
    fun alsoRunningHint(count: Int): String
    /** 启动页 · Java 行的标题：主版本 · 发行方 · 是否托管。 */
    fun javaRowTitle(major: Int, vendor: String?, managed: Boolean): String
    /** 启动页 · 左栏那一行「游戏 1.20.1 · Fabric 0.15」。 */
    fun leftVersionLine(gameVersion: String, loaderName: String, loaderVersion: String?): String

    // ---- 帮助页（docs/73 H3 第七批）----

    /**
     * 帮助页整本手册。
     *
     * 之所以整本一次取，是因为它是一份连续文档：翻页时不该有逐章取的开销，界面也只需要
     * 知道章节 id 与排版。种语言各给一份，章节数与节数可以不一样。
     */
    fun helpChapters(): List<HelpChapterText>

    /**
     * 手机上的手册。
     *
     * 与桌面那份不是同一棵树：手机做不到「装 Forge」「开服」「备份存档」，换成了文件权限、
     * Java 运行时、ABI 过滤与局域网地址。两端各持一份，章节 id 有重合但正文不同。
     */
    fun androidHelpChapters(): List<HelpChapterText>

    // ---- 联机页（docs/73 H3 第八批）----
    /** 联机页 · 复制提示：中文用「」，英文用引号，冒号也各不相同。 */
    fun linkCopyLine(label: String, text: String): String
    /** 联机页 · 「我开的服务器」角标：几台。 */
    fun linkServerCountLine(count: Int): String
    /** 联机页 · 「在线玩家」角标：几个人。 */
    fun linkPlayerCountLine(count: Int): String
    /** 联机页 · 名单那一行：知道上限就写成 2 / 20。 */
    fun linkPlayersCapacityLine(online: Int, max: Int?): String
    /** 联机页 · 外部程序起来了。 */
    fun linkProgramStarted(name: String): String
    /** 联机页 · 外部程序没起来。 */
    fun linkProgramFailed(reason: String): String
    /** 联机页 · 从登记里去掉了一台（磁盘上的文件没动）。 */
    fun linkForgotServer(title: String): String
    /** 联机页 · 现在跑的是哪个目录。 */
    fun linkRunningDir(dir: String): String
    /** 联机页 · 公网 IPv4 那段：端口与内网地址都要用户去路由器里填。 */
    fun linkIpv4MappingHint(port: Int, lanHost: String): String
    /** 联机页 · 局域网那一条地址的副行，能带上网卡名。 */
    fun linkLanSubtitle(interfaceName: String): String
    /** 联机页 · 服务端回执看不懂，原样贴出来。 */
    fun linkUnknownReply(reply: String): String
    /** 联机页 · 问名单没问出来。 */
    fun linkAskFailed(reason: String): String
    /** 联机页 · 回执里那个名字不是合法用户名，命令没发。 */
    fun linkBadUsername(name: String): String
    /** 联机页 · 踢完那句后面补一句：名单没重问出来。 */
    fun linkRosterNote(note: String): String
    /** 联机页 · 踢掉了。 */
    fun linkKicked(name: String): String
    /** 联机页 · 走标准输入发的，服务端不回执。 */
    fun linkKickViaStdin(name: String): String
    /** 联机页 · 服务端没在跑，不用踢。 */
    fun linkKickNotRunning(name: String): String
    /** 联机页 · 没踢成，连接还通着。 */
    fun linkKickFailed(reason: String): String

    // ---- 实例详情 · 已装模组（docs/73 H3 第九批）----
    // 这一块全是「数量 + 对象」的句子：中文量词不变，英文要单复数，所以做成方法而不是键。

    /** 把共享 mods/ 里的模组搬进这个实例时的汇总。 */
    fun modAdoptSummary(copied: Int, skipped: Int, failed: Int): String

    /** 「已装 N 个（启用 A · 停用 B）」。 */
    fun modCountLine(total: Int, enabled: Int, disabled: Int): String

    /** 多选模式下顶部的「已选 N 个」。 */
    fun modPickedLine(count: Int): String

    /** 「更新选中 N 个」。 */
    fun modUpdateSelected(count: Int): String

    /** 停用分组的标题。 */
    fun modDisabledHeader(count: Int): String

    /** 启用分组的标题（只有存在停用项时才显示）。 */
    fun modEnabledHeader(count: Int): String

    /** 共享目录里还剩几个隔离前装的模组。 */
    fun modLegacyCount(count: Int): String

    /** 那些模组在哪儿、这个实例看不见它们。 */
    fun modLegacyDir(dir: String): String

    /** 检查更新跑完后的「查了 N 个，可更新 M 个」。 */
    fun modUpdateCountDone(found: Int, outdated: Int): String

    /** 单条条目的更新状态：已经是最新。 */
    fun modUpToDate(version: String): String

    /** 单条条目的更新状态：有新版本。 */
    fun modHasNew(version: String): String

    /** 单条条目的按钮：更新到某个版本。 */
    fun modUpdateTo(version: String): String

    /** 旧版换名停用成功后的说明。 */
    fun modOldDisabled(renamedName: String): String

    /** 「已更新到 V：文件名。」后面的停用说明直接接在句末。 */
    fun modUpdated(version: String, fileName: String, disableNote: String): String

    /** 批量更新里某一条失败时记的一行。 */
    fun modBatchItemFailed(fileName: String, reason: String): String

    /** 批量更新跑完的汇总。 */
    fun modBatchDone(done: Int, failedCount: Int): String

    /** 查冲突跑完：有已经装着的冲突。 */
    fun modConflictFound(present: Int): String

    /** 查冲突跑完：一个冲突都没有。 */
    fun modConflictScanned(scanned: Int, recognized: Int): String

    /** 冲突卡片标题里带数量那句。 */
    fun modConflictTitle(present: Int): String

    /** 一条「两个都装着」的冲突：谁和谁。 */
    fun modConflictPresentLine(sourceTitle: String, otherLabel: String, mutual: Boolean): String

    /** 那条冲突落在哪两个文件上。 */
    fun modConflictFilesLine(sourceFile: String, otherFile: String?): String

    /** 「作者提到但没装的还有 N 个」那段的标题。 */
    fun modConflictPotentialHeader(count: Int): String

    /** 一条「作者提到但没装」的冲突。 */
    fun modConflictPotentialLine(sourceTitle: String, otherLabel: String): String

    /** 有几个文件读不了、都是谁。 */
    fun modConflictUnreadable(count: Int, fileNames: String): String

    /** 有几个文件 Modrinth 不认识。 */
    fun modConflictUnrecognized(count: Int): String

    /** 冲突卡片的「展开全部 / 只看前几条」。 */
    fun modConflictToggle(expanded: Boolean, limit: Int, total: Int): String

    /** 存档页副标题：这一页读写的目录在哪、备份落在哪。 */
    fun savesScopeLine(dir: String, isolated: Boolean): String

    /** 世界清单的汇总：几个世界、共多少。 */
    fun savesWorldsSummary(count: Int, size: String): String

    /** 自动备份开着时的说明：多久一份、每个世界留几份。 */
    fun savesAutoBackupOn(intervalHours: Int, keep: Int): String

    /** 自动备份卡片里某个世界那一行。 */
    fun savesWorldBackupLine(name: String, last: String?): String

    /** 备份列表的汇总：几份、都在哪个目录。 */
    fun savesBackupSummary(count: Int, dir: String): String

    /** 删除确认里说明会删掉什么、备份占多少空间。 */
    fun savesDeleteBody(name: String, size: String): String

    /** 改设置时的忙碌提示。 */
    fun savesEditingBusy(name: String): String

    /** 改设置失败：写进去了但读不回来。 */
    fun savesEditUnreadable(path: String): String

    /** 改设置失败时指出动手之前那一份在哪。 */
    fun savesEditRestoreHint(backupName: String): String

    /** 改设置成功的收尾句。 */
    fun savesEditDone(summary: String, backupName: String): String

    /** 世界行上「几个文件」。 */
    fun savesFileCount(count: Int): String

    /** 世界行上「上次玩」。 */
    fun savesLastPlayed(time: String): String

    /** 世界设置对话框的标题。 */
    fun savesEditTitle(name: String): String

    /** 读 level.dat 时的说明。 */
    fun savesReadingFile(path: String): String

    /** 还原对话框的标题。 */
    fun savesRestoreTitle(name: String): String

    /** 还原对话框的说明：哪一次的备份、多大。 */
    fun savesRestoreBody(time: String, size: String): String

    /** 还原名被清洗过时的一句。 */
    fun savesRestoreCleanedName(cleaned: String): String

    /** 还原时覆盖已有世界的勾选项。 */
    fun savesRestoreOverwrite(cleaned: String): String

    /** 备份好了。 */
    fun savesBackupDone(zipName: String, size: String): String

    /** 删掉了并留了备份。 */
    fun savesDeleteDone(name: String, zipName: String): String

    /** 还原好了。 */
    fun savesRestoreDone(name: String, files: Int): String

    /** 导入好了。 */
    fun savesImportDone(name: String, files: Int): String

    /** 忙碌提示：正在备份。 */
    fun savesBusyBackup(name: String): String

    /** 忙碌提示：正在备份并删除。 */
    fun savesBusyDelete(name: String): String

    /** 忙碌提示：正在还原。 */
    fun savesBusyRestore(name: String): String

    /** 忙碌提示：正在导入。 */
    fun savesBusyImport(name: String): String

    /** 游戏模式名；越界返回 null（不猜）。 */
    fun savesGameTypeLabel(gameType: Int): String?

    /** 难度名；越界返回 null（不猜）。 */
    fun savesDifficultyLabel(difficulty: Int): String?

    /** 世界设置的一句话摘要。 */
    fun savesSettingsSummary(name: String, gameType: Int, difficulty: Int?, hardcore: Boolean): String


    // ---- 下载页（docs/73 H3 第十一批）----
    //
    // 这一页的句子多半是「前缀 + 变量 + 后缀」拼出来的，英文的语序与量词都得换位置，
    // 所以带变量的都做成方法：页面只递零件，拼法交回各语言。

    /** 「顺带装 Fabric」这类行标题。 */
    fun downloadsRowTitle(label: String): String

    /** 加载器那一行：正在查清单。 */
    fun downloadsLoaderChecking(label: String): String

    /** 加载器那一行：清单拉取失败。 */
    fun downloadsLoaderFailed(label: String): String

    /** 加载器那一行：这个游戏版本没有可用的它。 */
    fun downloadsLoaderNone(label: String): String

    /** 加载器那一行：选一个版本吧。 */
    fun downloadsLoaderPick(label: String): String

    /** 加载器那一行：已经选好了，括号里说有几个可选。 */
    fun downloadsLoaderPicked(version: String, count: Int): String

    /** Forge 那一行多一句：官方安装器约 3 分钟。 */
    fun downloadsLoaderPickedForge(version: String, count: Int): String

    /** 「只看稳定版」后面那个计数：稳定几条、共几条。 */
    fun downloadsStableCount(stable: Int, total: Int): String

    /** 勾了加载器却没选版本时的提醒。 */
    fun downloadsLoaderNotChosen(label: String): String

    /** 主按钮：[label] 为 null 是装原版，否则是装那个加载器。 */
    fun downloadsInstallButton(label: String?): String

    /** 版本清单拉到了几条。 */
    fun downloadsVersionCount(count: Int): String

    /** 下载中多久没收到字节的那一句。 */
    fun downloadsStallSuffix(seconds: Long): String

    /** 摘要卡正文：正在干什么、进度细节、速度、源、停顿、已用多久。 */
    fun downloadsRunningLine(
        step: String,
        detail: String,
        speed: String,
        source: String,
        stall: String,
        elapsed: String,
    ): String

    /** 摘要卡正文：卡在哪一步、原因是什么。 */
    fun downloadsFailedLine(step: String, detail: String): String

    /** 摘要卡正文：装完了，实例已经能启动。 */
    fun downloadsFinishedLine(name: String): String

    /** 摘要卡里「装在哪个目录」。 */
    fun downloadsGameDirLine(path: String): String

    /** 摘要卡里「用的是哪个 Java」。 */
    fun downloadsJavaLine(path: String): String

    /** 单个文件下载时「已下多少」。 */
    fun downloadsProgressDone(stepDetail: String, done: String): String

    /** Java 运行时下载那一句。 */
    fun downloadsJavaRuntimeProgress(percent: String): String

    /** 下拉按钮上已经选好的那个版本号。 */
    fun downloadsVersionButton(version: String): String

    /** Legacy Fabric 那一行：这个版本没有它，顺带说清它只到哪儿。 */
    fun downloadsLoaderNoneLegacy(label: String): String

    /** Legacy Fabric 勾了却没选版本时的提醒，末尾补一句版本上限。 */
    fun downloadsLoaderNotChosenLegacy(label: String): String

    /** 拉清单抛异常时的兜底句。 */
    fun downloadsLoaderFetchFailed(label: String): String

    /** 版本清单没拉下来时，在原文后面补一句「手填也能装」。 */
    fun downloadsManifestFallback(detail: String): String

    /** 加载器行上的错误：前缀、冒号、原文。 */
    fun downloadsLoaderError(prefix: String, error: String): String

    /**
     * 一句话里并列几项时的分隔符。
     *
     * 中文用全角分号，英文用分号加空格；写死在页面上会让英文里多出一个全角符号。
     */
    // ---- 服务端页（docs/73 H3 第十二批）----
    //
    // 服务端的文案有一半在 [ServerRunner] 里生成（那是 object，拿不到 CompositionLocal），
    // 所以这些方法都带默认参 UiStringsZhCn：页面调用时传当前语言，
    // 测试与单跑时退回中文。

    /** 「正在准备 Paper 服务端（1.20.1）…」—— 点下按钮到第一步之间的那句话。 */
    fun serverPreparingLine(kindLabel: String, version: String): String

    /** 任务中心那条标题：「开 Paper 服务端 1.20.1」。 */
    fun serverTaskTitle(kindLabel: String, version: String): String

    /** 读不出服务端登记。 */
    fun serverRegistryReadFailed(reason: String): String

    /** 装好了但登记写不进去。 */
    fun serverRegistrySaveFailed(reason: String): String

    /** Forge / NeoForge 要用 Java 跑安装器，一个 Java 都没选时的那句话。 */
    fun serverNeedsJavaHint(kindLabel: String): String

    /** 版本列表右上角那个「12 个版本」。 */
    fun serverVersionCount(count: Int): String

    /** 过滤后一条都不剩。 */
    fun serverFilterEmpty(filter: String, total: Int): String

    /** 「已打开 D:/mc-server」。 */
    fun serverOpenedPath(path: String): String

    /** 从登记列表里去掉之后那句说明。 */
    fun serverForgotten(title: String): String

    /** 删登记失败。 */
    fun serverForgetFailed(reason: String): String

    /** 备份策略没存进登记。 */
    fun serverPolicySaveFailed(reason: String): String

    /** 加载器版本输入框的标签：「Paper 版本」。 */
    fun serverLoaderVersionLabel(kindLabel: String): String

    /** 代理端的版本号不是游戏版本，pick 一个例子说清楚。 */
    fun serverProxyHint(example: String): String

    /** 版本清单没拉下来时的补充说明。 */
    fun serverManifestFallback(detail: String): String

    /** 装完那张卡上的目录行。 */
    fun serverDirLine(path: String): String

    /** 装完那张卡上的开服脚本行。 */
    fun serverStartScriptLine(name: String): String

    /** 登记列表每一行的内存。 */
    fun serverMemoryLine(mb: Int): String

    /** 「装过的服务端（3）」。 */
    fun serverRegistryTitle(count: Int): String

    // ---- 内核名与安装收尾（docs/73 H3 第十五批）----
    //
    // 十一种内核里只有「原版」是中文，其余十个是品牌名；构建号那句「构建 196（STABLE）」
    // 也只有中文侧有那几个字。这里都收成方法，因为 i18n 包不能反过来依赖 install 包，
    // 内核名只能由调用方算好传进来。

    /** 「构建 196（STABLE）」—— 构建站列表上那一行。 */
    fun coreBuildLabel(id: String, channel: String): String

    /** 「这个目录里已经有能用的 Paper 服务端了，没重复下载。」 */
    fun serverInstallAlreadyPresent(kindLabel: String): String

    /** 「服务端已就绪：server.jar（1.20.1）。」—— 原版没有构建号，单独一句。 */
    fun serverInstallReadyVanilla(jarName: String, version: String): String

    /** 「Paper 构建 196（STABLE）已就绪（1.20.1）。」—— [buildLabel] 为空时只剩「服务端已就绪」。 */
    fun serverInstallReady(kindLabel: String, buildLabel: String, version: String): String

    /** Purpur 的上游不给校验值，收尾时要说清楚这一趟没核对。 */
    fun serverNoteNoChecksum(): String

    /** Mohist 是混合端，第一次开服慢，得提前说一句。 */
    fun serverNoteMohistHybrid(): String

    /** 「接管了 Paper 1.20.1 196，识别依据：……；原开服脚本已备份为 start.bat.before-platypus」 */
    fun adoptionSummary(title: String, evidence: String, backup: String, backedUp: Boolean): String

    // ---- 账号页（docs/73 H3 第十三批）----

    // 账号页的通知与账号行都是「前缀 + 内容 + 后缀」拼出来的，语序中英不同，
    // 所以下面这些做成方法而不是键：键只放没有插值的整句。

    /** 「还剩 12 秒，输完不用点任何东西。」—— 设备码那行的倒计时；秒数为 0 时只说后半句。 */
    fun accountCodeRemaining(seconds: Int): String

    /** 「启动时还要往 JVM 参数里挂一个 authlib-injector（……存在 <目录> 下面）……」—— 中途要塞进解压目录。 */
    fun accountAuthlibNote(path: String): String

    /** 「已登录：<名字>，接下来启动游戏就用这个账号。」—— 重新登录时前半句换一个说法。 */
    fun accountLoginDone(relogin: Boolean, name: String): String

    /** 「登录失败：<原因>」—— 重新登录时前半句换一个说法。 */
    fun accountLoginFailed(relogin: Boolean, reason: String): String

    /** 「已登录外置服账号：<名字>，接下来启动游戏就用这个账号。」 */
    fun accountExternalLoginDone(name: String): String

    /** 「外置登录失败：<原因>」 */
    fun accountExternalLoginFailed(reason: String): String

    /** 「已从列表里移除 <名字>（只删本地令牌，账号本身没事）。」 */
    fun accountRemoved(name: String): String

    /** 「移除失败：<原因>」 */
    fun accountRemoveFailed(reason: String): String

    /** 「当前：离线模式（Dev）」—— 后面那截由 core 的 IdentityLabel 给出。 */
    fun accountCurrentLine(detail: String): String

    /** 账号行第二行里外置账号的那种：「外置登录 · https://…」。 */
    fun accountServerLine(address: String): String

    /** 账号行第二行里正版账号的那种：「微软账号 · 0000…」。 */
    fun accountMicrosoftLine(uuid: String): String

    /** 「上次登录：2026-12-06 10:51 · 已验证持有游戏」—— ownership 可能是空串。 */
    fun accountLastLoginLine(stamp: String, ownership: String): String

    // ---- 模组页（docs/73 H3 第十四批）----

    /** 读不了游戏目录。 */
    fun modsScanUnreadable(dir: String): String

    /** 某个模组的前置没查出来，接在已有的提示后面。 */
    fun modsDepLookupFailed(title: String, reason: String): String

    /** 装一个模组失败。 */
    fun modsInstallFailed(title: String, reason: String): String

    /** 装一个模组时点了取消。 */
    fun modsInstallCancelled(title: String): String

    /** 装好了，说清装进了哪个实例、哪个版本、多大。 */
    fun modsInstalledInto(instance: String, title: String, version: String, size: String): String

    /** 装完还要展开整棵依赖树。 */
    fun modsTailRequired(count: Int): String

    /** 装完还有可选依赖。 */
    fun modsTailOptional(count: Int): String

    /** 装完发现作者标了冲突项。 */
    fun modsTailIncompatible(count: Int): String

    /** 装完发现它自带依赖。 */
    fun modsTailEmbedded(count: Int): String

    /** 一次装齐之后，装成了几个、分别是哪些。 */
    fun modsDepsInstalled(count: Int, names: String): String

    /** 一次装齐之后还有几个没成。 */
    fun modsDepsMissing(count: Int, names: String): String

    /** 整批装前置时抛了异常。 */
    fun modsDepsInstallFailed(reason: String): String

    /** 拖了一批，其中几个不是 jar。 */
    fun modsDroppedNonJar(count: Int): String

    /** 正在复制某个本地 jar。 */
    fun modsCopying(file: String): String

    /** 搜索条件里那行加载器。 */
    fun modsLoaderLine(name: String): String

    /** 联网安装进行中那行提示。 */
    fun modsInstalling(slug: String, detail: String): String

    /** 进度括号：知道百分比就带百分比。 */
    fun modsProgressDetail(stage: String, percent: Int?): String

    /** 实例选择条上面那句。 */
    fun modsPickInstanceTitle(count: Int): String

    /** 实例选择条上那颗按钮里的字。 */
    fun modsInstanceChip(name: String, gameVersion: String, loaderName: String): String

    /** 结果卡片上的下载量。 */
    fun modsDownloadCount(label: String): String

    /** 结果卡片上的作者那行。 */
    fun modsAuthor(name: String): String

    /** 前置依赖那一段的标题。 */
    fun modsDepsRequiredTitle(count: Int): String

    /** 某个前置是被谁要来的。 */
    fun modsDepRequiredBy(names: String): String

    /** 可选依赖那一段的标题。 */
    fun modsOptionalTitle(count: Int): String

    /** 可选依赖后面接一句是谁建议装的。 */
    fun modsDepSuggestedBy(name: String): String

    /** 冲突那一段的标题。 */
    fun modsBlockingTitle(count: Int): String

    /** 冲突项后面接一句是谁声明的。 */
    fun modsDepDeclaredBy(names: String): String

    /** 已内置那一段的标题。 */
    fun modsEmbeddedTitle(count: Int): String

    /** 已内置项后面接一句是谁打包的。 */
    fun modsDepBundledBy(names: String): String

    /** 跳过那一段的标题。 */
    fun modsSkippedTitle(count: Int): String

    /** 被跳过的那项后面括号里是谁需要它。 */
    fun modsDepRequiredByShort(name: String): String

    // ---- 依赖解析（docs/73 H3 第七十五批）----

    /** 依赖数超过上限 [limit]，只展开了前 [shown] 个。 */
    fun modsDepTooManyShown(limit: Int, shown: Int): String

    /** 依赖数超过上限 [limit]，后面的没有再展开。 */
    fun modsDepTooManyRest(limit: Int): String

    /** 展开轮数超上限，疑似成环。 */
    fun modsDepCycle(): String

    /** 进度：解析 N 个前置模组。 */
    fun modsDepParsingRequired(count: Int): String

    /** 进度：核对 N 个不兼容声明。 */
    fun modsDepCheckingBlocking(count: Int): String

    /** 进度：解析 N 个可选依赖。 */
    fun modsDepParsingOptional(count: Int): String

    /** 进度：核对 N 个内置依赖。 */
    fun modsDepCheckingEmbedded(count: Int): String

    /** 进度：查询 N 个模组。 */
    fun modsDepQueryingMods(count: Int): String

    /** 进度：装第 [index] 个，共 [total] 个。 */
    fun modsDepInstalling(title: String, index: Int, total: Int): String

    /** 跳过理由：这个实例已经装了。 */
    fun modsDepAlreadyInstalled(): String

    /** 跳过理由：在依赖树里超过 [depth] 层。 */
    fun modsDepTooDeep(title: String, depth: Int): String

    /** 跳过理由：查版本失败。 */
    fun modsDepVersionLookupFailed(reason: String): String

    /** 跳过理由：没有适配当前游戏版本与加载器的文件。 */
    fun modsDepNoMatchingFile(): String

    /** 失败理由：异常里没有消息时用。 */
    fun modsDepUnknownReason(): String

    /** 跳过理由：查版本时网络断了，异常里没带消息。 */
    fun modsDepNetworkError(): String

    // ---- 查服务器状态（docs/73 H3 第七十五批）----

    /** 服务端回执读不成 JSON。 */
    fun serverStatusBadJson(reason: String): String

    /** 同上，怎么办。 */
    fun serverStatusBadJsonHint(): String

    /** 服务端回的不是 JSON 对象。 */
    fun serverStatusNotObject(): String

    /** 同上，怎么办。 */
    fun serverStatusNotObjectHint(): String

    /** 包下载失败时给的网络提示。 */
    val packsHintNetwork: String

    /** 请求本身没通，连 Modrinth 都没连上。 */
    val packsFetchFailed: String

    fun packsSearchParseFailed(reason: String): String

    /** 回执解析不出来，又没给具体原因。 */
    val packsBadResponse: String

    fun packsVersionsParseFailed(reason: String): String

    fun packsQueryingVersions(slug: String): String

    fun packsNoMatchingFile(slug: String, gameVersion: String): String

    /** 没有指定游戏版本时，句子里那两个字。 */
    val packsAnyVersion: String

    val packsNoMatchingFileHint: String

    fun packsDirUncreatable(dirName: String, path: String): String

    val packsDirUncreatableHint: String

    fun packsFileNameUnusable(fileName: String): String

    val packsFileNameUnusableHint: String

    fun packsDownloading(fileName: String): String

    fun packsVerifying(fileName: String): String

    fun packsDownloadFailed(fileName: String, reason: String): String

    /** 进度条里的一步：查版本。 */
    val packsStageVersions: String

    /** 进度条里的一步：下载文件。 */
    val packsStageDownload: String

    /** 进度条里的一步：校验文件。 */
    val packsStageVerify: String
    /** 删除实例：目录已改名，没有递归删除。 */
    fun instanceDeleteRenamed(from: String, to: String): String

    /** 删除实例：删掉了多少个文件、释放多少空间。 */
    fun instanceDeleteDone(name: String, files: Int, size: String): String

    /** 删除实例失败，目录名已改回。 */
    fun instanceDeleteFailedRolledBack(detail: String): String

    /** 删除实例失败，目录停在改名后的状态。 */
    fun instanceDeleteFailedKept(detail: String, path: String): String

    /** 删除实例：目标不在版本根目录之内。 */
    fun instanceDeleteOutsideRoot(root: String, target: String): String

    /** 删除实例：这一版被锁上了。 */
    fun instanceDeleteLocked(): String

    /** 删除实例：版本目录不存在。 */
    fun instanceDeleteDirMissing(path: String): String

    /** 删除实例：同一目录还被别的登记共用。[names] 由实现按语种拼分隔符。 */
    fun instanceDeleteShared(count: Int, names: List<String>): String

    /** 删除实例：存档目录搬移失败。 */
    fun instanceDeleteSavesMoveFailed(): String

    /** 删除实例：目录改名失败。 */
    fun instanceDeleteRenameFailed(): String

    /** 删除实例：文件删完了但目录还在。 */
    fun instanceDeleteDirStillThere(): String

    /** 删除实例：删除被拒绝。 */
    fun instanceDeleteDenied(): String

    /** 删除实例：文件已经不在了。 */
    fun instanceDeleteFileGone(): String

    /** 删除实例：未知错误。 */
    fun instanceDeleteUnknownError(): String

    /** 实例详情：目录名对应的显示名，[dirName] 是磁盘上的真实目录名。 */
    fun instanceDirLabel(dirName: String): String

    /** 实例详情：读版本 json 失败。 */
    fun instanceDetailsJsonReadFailed(reason: String): String

    /** 实例详情：版本 json 解析不出来。 */
    fun instanceDetailsJsonUnparsable(name: String): String

    /** 实例详情：找不到版本文件。 */
    fun instanceDetailsVersionFileMissing(path: String): String

    /** 完整性检查：没有可对照的清单。 */
    fun integritySummaryNoManifest(): String

    /** 完整性检查：清单里的文件都在。 */
    fun integritySummaryHealthy(total: Int): String

    /** 完整性检查：清单里有的好、有的缺、有的坏。 */
    fun integritySummaryProblems(total: Int, ok: Int, missing: Int, broken: Int): String

    /** 完整性检查：找不到版本 json。 */
    fun integrityVersionJsonMissing(versionId: String): String

    /** 完整性检查：资源索引读不了。 */
    fun integrityAssetIndexUnreadable(path: String): String

    /** 完整性检查：资源索引缺失，这一次跳过 assets 校验。 */
    fun integrityAssetIndexMissing(): String

    /** 完整性检查：版本 json 里没有文件条目。 */
    fun integrityNoEntries(): String
    /** 加载器元数据 · 服务器返回了空响应。 */
    fun loaderMetaEmpty(brand: String): String

    /** 加载器元数据 · loader 列表解析失败，reason 是底层异常。 */
    fun loaderListParseFailed(brand: String, reason: String): String

    /** 加载器元数据 · 一个 loader 版本都没有。 */
    fun loaderNoVersions(brand: String): String

    /** 加载器元数据 · 有版本条目但认不出可用版本（字段缺失）。 */
    fun loaderNoUsableVersions(brand: String): String

    /** 加载器元数据 · profile json 是空响应。 */
    fun loaderProfileEmpty(brand: String): String

    /** 加载器元数据 · profile json 解析失败，reason 是底层异常。 */
    fun loaderProfileParseFailed(brand: String, reason: String): String

    /** 加载器元数据 · profile json 里没有 libraries 字段。 */
    fun loaderProfileNoLibraries(brand: String): String

    /** 加载器元数据 · profile json 里没有 mainClass 字段。 */
    fun loaderProfileNoMainClass(brand: String): String

    /** 加载器元数据 · profile json 的 mainClass 不像这个加载器。 */
    fun loaderProfileNotBrand(brand: String, mainClass: String): String

    /** 加载器元数据 · 写版本 json 时被取消。 */
    fun loaderWriteProfileCancelled(): String

    /** 加载器版本 · 版本号是空的。 */
    fun loaderUnknownVersion(): String

    /** 加载器元数据 · 底层异常没有 message。 */
    fun loaderUnknownError(): String

    /** 加载器版本 · Forge 清单标了推荐。 */
    fun loaderRecommended(): String

    /** 加载器版本 · Forge 清单标了最新。 */
    fun loaderLatest(): String

    /** 加载器版本 · NeoForge 标了稳定。 */
    fun loaderStable(): String

    /** 加载器版本 · NeoForge 标了预发布。 */
    fun loaderPrerelease(): String

    /** Forge 版本清单 · 服务器返回了空响应。 */
    fun forgeListEmpty(): String

    /** Forge 版本清单 · 解析失败，reason 是底层异常。 */
    fun forgeListParseFailed(reason: String): String

    /** Forge 版本清单 · 没有 promos 字段。 */
    fun forgeNoPromosField(): String

    /** Forge 版本清单 · 没有为这个游戏版本发布。 */
    fun forgeNoVersionForGame(gameVersion: String): String

    /** Forge maven 清单 · 没有这个游戏版本号段的条目。 */
    fun forgeNoVersionInMaven(gameVersion: String, prefix: String): String

    /** NeoForge 版本清单 · 服务器返回了空响应。 */
    fun neoForgeListEmpty(): String

    /** NeoForge 版本清单 · 内容不像 maven-metadata.xml，head 是开头一段。 */
    fun neoForgeNotMaven(head: String): String

    /** NeoForge 版本清单 · 没有一条能认出对应的 Minecraft 版本。 */
    fun neoForgeNoMinecraftVersion(): String
    /** Modrinth 给的文件名不是 .mrpack。 */
    fun modpackBrowserFileNameNotMrpack(fileName: String): String

    val modpackBrowserFileNameNotMrpackHint: String

    fun modpackBrowserCacheDirUncreatable(path: String): String

    val modpackBrowserCacheDirUncreatableHint: String

    fun modpackBrowserDownloadFailed(reason: String): String

    /** 进度条里的一步：下载整合包。 */
    val modpackBrowserStageDownload: String

    /** 「换一个包 / 换一个版本」这类通用建议，三个远程来源共用。 */
    val modpackTryAnotherPack: String

    val modpackTryAnotherVersion: String

    /** 平台给的清单读不出来 / 是空的。 */
    val modpackManifestUnreadable: String

    val modpackManifestEmpty: String

    /** 清单没写目标游戏版本时的一条警告。 */
    val modpackWarnNoGameVersion: String

    fun modpackNoVersions(name: String): String

    fun modpackFetchHttpStatus(status: Int, url: String): String

    /** FTB / Technic 两个境外站点连不上时的提示。 */
    val modpackFetchHintNetwork: String

    /** Technic 平台返回空列表。 */
    val technicEmptyList: String

    val technicVersionsUnreadable: String

    val technicVersionsUnreadableHint: String

    /** Technic 清单只给 MD5 的警告。 */
    val technicWarnMd5Only: String

    fun technicWarnNoUrl(count: Int): String

    /** FTB 一个包的资料都没取到。 */
    val ftbNoDetail: String

    val ftbEmptyList: String

    val ftbVersionsFailed: String

    val ftbManifestUnreadableHint: String

    fun ftbWarnServerOnly(count: Int): String


    fun adoptNotDirectory(path: String): String

    val adoptNotDirectoryHint: String

    fun adoptNoScriptOrJar(path: String): String

    val adoptNoScriptOrJarHint: String

    val adoptEvidenceNeoForgeLib: String

    val adoptEvidenceNeoForgeJar: String

    val adoptEvidenceForgeLib: String

    val adoptEvidenceForgeJar: String

    val adoptEvidenceMohist: String

    val adoptEvidencePurpur: String

    val adoptEvidenceFolia: String

    val adoptEvidenceLeaves: String

    val adoptEvidenceVelocity: String

    val adoptEvidenceWaterfall: String

    val adoptEvidencePaper: String

    val adoptEvidenceFabric: String

    val adoptEvidenceVanilla: String

    /** 只有开服脚本，jar 名字认不出核心。 */
    val adoptEvidenceScriptOnly: String

    fun adoptBackupFailed(detail: String): String

    val adoptBackupFailedHint: String

    val httpDownloadCancelledMakeDir: String

    val httpDownloadNoUrl: String

    /** 还没拿到具体原因时的兜底。 */
    val httpDownloadFailed: String

    fun httpDownloadRetrying(reason: String): String

    val httpDownloadRangeRejected: String

    fun httpDownloadResumeMismatch(base: Long, from: Long): String

    fun httpDownloadPartShort(expected: Long, actual: Long): String

    fun httpDownloadNotReady(path: String): String

    val httpDownloadCancelled: String

    fun httpDownloadInterrupted(got: Long, total: Long): String

    fun httpDownloadSizeMismatch(expected: Long, actual: Long): String

    fun httpDownloadSha1Mismatch(expected: String, actual: String): String

    fun httpDownloadFailedWith(reason: String): String

    val httpDownloadProbeCancelled: String

    fun httpDownloadNoPartial(status: Int): String

    fun httpDownloadSegmentNotReady(path: String): String

    val httpDownloadSegmentCancelled: String

    fun httpDownloadSegmentShort(got: Long, expected: Long): String

    val httpDownloadPromoteCancelled: String

    /** 几个名字拼成一句：中文用顿号，英文用逗号。 */
    fun modsNameList(names: List<String>): String

    /** 失败原因跟在模组名后面的那种括号：「Sodium（连不上）」。 */
    fun modsFailReason(title: String, reason: String): String

    /** 版本清单没拉下来、退到本地缓存时那句话；stamp 是存盘时刻，已经格式化好。 */
    fun manifestCacheHint(stamp: String): String

    /** 同上，但存盘时刻读不出来 —— 只说用了缓存，不编时间。 */
    fun manifestCacheHintNoTime(): String

    // ---- 整合包页（docs/73 H3 第十六批）----

    /** 一次拖进来好几个包，说清只看第一个。 */
    fun modpackDropOneOnly(name: String): String

    /** 补文件时的进度。 */
    fun modpackRepairProgress(done: Int, total: Int, doneSize: String, totalSize: String): String

    /** 补完了，说清补了几个。 */
    fun modpackRepairDone(count: Int): String

    /** 预览卡上的格式行。 */
    fun modpackFormatLine(kindLabel: String, gameSummary: String): String

    /** 远程清单卡上的来源行。 */
    fun modpackSourceLine(kindLabel: String, summary: String): String

    /** 预览卡上要下载多少个文件、多大。 */
    fun modpackFileCountSize(files: Int, sizeText: String): String

    /** 预览卡上配置层的文件数。 */
    fun modpackContentFiles(total: Int, detail: String): String

    /** 远程清单卡上要下载的文件数，同名时把包名带出来。 */
    fun modpackRemoteFileCount(files: Int, title: String): String

    /** 预览卡上覆盖层那一行。 */
    fun modpackOverrideDirs(dirs: String): String

    /** 导入被取消，说清停在哪一步。 */
    fun modpackCanceledAt(step: String): String

    /** 装完了，说清装的是哪个实例、齐没齐。 */
    fun modpackFinishedTitle(name: String, incomplete: Boolean): String

    /** 装完的明细：下了几个、覆盖层写了几个、用时。 */
    fun modpackFinishedDetail(downloadedFiles: Int, downloadedBytes: String, overrideFiles: Int, contentFiles: Int, modJars: Int, duration: String): String

    /** 结果卡片上的作者与下载量，作者可能没有。 */
    fun modpackDownloadsLine(author: String, downloads: String): String

    /** 用时不到一分钟。 */
    fun modpackDurationSeconds(seconds: Long): String

    /** 用时不到一小时。 */
    fun modpackDurationMinutes(minutes: Long, seconds: Long): String

    /** 用时一小时以上。 */
    fun modpackDurationHours(hours: Long, minutes: Long): String

    // ---- 整合包解析（docs/73 H3 第六十七批）----

    /** 包里没写名字时用什么当名字。 */
    val modpackUnnamed: String

    /** JSON 解析报错但没带原因。 */
    val modpackParseFailed: String

    /** 某个清单文件不是合法 JSON。 */
    fun modpackBadJson(file: String, reason: String): String

    /** 包声明的 game 字段不是 minecraft。 */
    fun modpackNotMinecraft(game: String): String

    /** formatVersion 不是验证过的那个。 */
    fun modpackUnknownFormatVersion(format: Int, supported: Int): String

    /** 没声明 dependencies.minecraft，装不了。 */
    val modpackNoMinecraftDep: String

    /** 声明了不认识的加载器。 */
    fun modpackUnknownLoader(key: String): String

    /** 文件路径越出实例目录，跳过。 */
    fun modpackSkipEscapedPath(path: String): String

    /** 文件没有下载地址，跳过。 */
    fun modpackSkipNoUrl(path: String): String

    /** 汇总：多少个文件标注客户端不需要。 */
    fun modpackSkippedClientFiles(count: Int): String

    /** 汇总：多少个文件没有 sha1。 */
    fun modpackMissingSha1(count: Int): String

    /** 汇总：多少个文件路径越界被丢弃。 */
    fun modpackDroppedEscapedFiles(count: Int): String

    /** mcbbs.packmeta 不是合法 JSON。 */
    val modpackBadPackmeta: String

    /** manifest.json 也不是合法 JSON。 */
    val modpackBadManifest: String

    /** 两个清单都读不出来。 */
    val modpackNoMetaFile: String

    /** 包里没写游戏版本。 */
    val modpackNoGameVersion: String

    /** 声明了 OptiFine，忽略。 */
    fun modpackOptifineIgnored(version: String): String

    /** 声明了不认识的组件。 */
    fun modpackUnknownAddon(id: String): String

    /** 只有 manifest.json，按 MCBBS 字段读。 */
    val modpackManifestOnly: String

    /** 这是 CurseForge 格式。 */
    val modpackCurseManifest: String

    /** 压缩包文件不存在。 */
    fun modpackArchiveMissing(path: String): String

    /** 压缩包是空文件。 */
    fun modpackArchiveEmpty(name: String): String

    /** 压缩包里一个条目都没有。 */
    fun modpackZipNoEntries(name: String): String

    /** 压缩包里找不到某个标记文件。 */
    fun modpackMetaFileMissing(file: String): String

    /** 认不出这个整合包格式。 */
    fun modpackUnknownFormat(indexName: String, metaName: String): String

    /** 打不开压缩包。 */
    fun modpackZipOpenFailed(reason: String): String

    /** 打不开压缩包时的建议。 */
    val modpackZipOpenFailedHint: String

    /** 异常没带消息时的占位。 */
    val modpackUnknownError: String

    /** 正在读取哪个压缩包。 */
    fun modpackReadingArchive(name: String): String

    /** 正在为哪个（版本 + 加载器）准备安装。 */
    fun modpackPreparingInstall(summary: String): String

    /** 安装游戏本体时被取消。 */
    val modpackCanceledInstallingGame: String

    /** 建不出实例目录。 */
    fun modpackInstanceDirFailed(path: String): String

    /** 建不出实例目录时的建议。 */
    val modpackInstanceDirFailedHint: String

    /** 要下多少个文件。 */
    fun modpackFileCount(count: Int): String

    /** 已下多少 / 共多少个文件。 */
    fun modpackDownloadedProgress(done: Int, total: Int): String

    /** 下载中途报错。 */
    fun modpackDownloadInterrupted(reason: String): String

    /** 下载中途报错时的建议。 */
    val modpackDownloadInterruptedHint: String

    /** 整包一个文件都没下下来。 */
    fun modpackDownloadFailed(count: Int, detail: String): String

    /** 正在解哪几层 overrides。 */
    fun modpackExtracting(layers: List<String>): String

    /** 正在把包声明的启动参数写进实例。 */
    val modpackWritingSettings: String

    /** 启动参数写不进实例。 */
    fun modpackWriteArgsFailed(reason: String): String

    /** 整包已经落地，可以启动了。 */
    val modpackReadyToLaunch: String

    /** 要核对多少个文件。 */
    fun modpackVerifying(count: Int): String

    /** 核对进度。 */
    fun modpackVerifiedProgress(done: Int, total: Int): String

    /** 实例目录里建不出某个文件。 */
    fun modpackWriteFileFailed(path: String): String

    /** 某个 overrides 文件解不出来。 */
    fun modpackExtractFileFailed(path: String, reason: String): String

    /** 有 overrides 文件会覆盖已有存档，已跳过。 */
    fun modpackOverridesSkippedUserData(count: Int): String

    /** 有 overrides 文件路径越界，已丢弃。 */
    fun modpackOverridesSkippedEscape(count: Int): String

    /** 包里一个文件都没带。 */
    fun modpackOverridesEmpty(dirs: List<String>): String

    /** 包里 mods 目录是空的。 */
    val modpackModsEmpty: String

    // ---- Forge / NeoForge 安装器（docs/73 H3 第六十八批）----
    //
    // 两族的安装链同构，句式只差加载器名，所以这里按「loader 当参数」写一份。
    // 进度行、失败句、补齐版本 jar 的几句都是两条链共用的。

    /** 查询某个原版版本可用的加载器版本，进度行的第一句。 */
    fun installerLookupVersions(loader: String, gameVersion: String): String

    /** 已经装过同一版本，直接复用，不再跑安装器。 */
    fun installerAlreadyInstalled(versionId: String): String

    /** 安装器已经下过，直接复用。 */
    fun installerReuse(name: String): String

    /** 开始下载安装器。 */
    fun installerDownload(name: String): String

    /** 安装器下载进度，按文件数。 */
    fun installerDownloadProgress(done: Int, total: Int): String

    /** 安装器下载失败，附下载器给的原因。 */
    fun installerDownloadFailed(loader: String, reason: String): String

    /** 下下来的安装器不是有效 jar。 */
    fun installerNotJar(loader: String, path: String): String

    /** installer 硬性要求目标目录里有 launcher_profiles.json。 */
    val installerWriteProfiles: String

    /** 运行安装器那一行，带预计耗时与日志文件名。 */
    fun installerRunning(loader: String, minutes: String, logName: String): String

    /** 校验安装结果。 */
    val installerVerifying: String

    /** 安装器非零退出。 */
    fun installerExitCode(loader: String, code: Int, logPath: String): String

    /** 安装器退出码 0 但没产出版本 json。 */
    fun installerNoVersionJson(versionId: String, logPath: String): String

    /** 产出的版本 json 不像这个加载器。 */
    fun installerWrongProfile(loader: String, inheritsFrom: String?, mainClass: String, logPath: String): String

    /** 异常没带 message 时的兜底。 */
    val installerUnknownError: String

    /** 版本 jar 已存在，带大小。 */
    fun clientJarExists(mb: Long): String

    /** 缺原版 jar，无法补齐加载器的版本 jar。 */
    fun clientJarMissingVanilla(loader: String, vanillaVersion: String, path: String): String

    /** 复制原版 jar 到加载器版本目录。 */
    fun clientJarCopy(from: String, to: String): String

    /** 复制版本 jar 时被取消。 */
    val clientJarCopyCanceled: String

    /** Forge 既没有发布记录也没有 maven 清单。 */
    fun forgeNoVersions(gameVersion: String): String

    /** NeoForge 没有为这个原版版本发布过。 */
    fun neoforgeNoRelease(vanillaVersion: String): String

    /** NeoForge 清单里挑不出能装在这个原版版本上的。 */
    fun neoforgeCannotPick(vanillaVersion: String): String

    /** 安装器里没有 version.json，跳过目标复核。 */
    val neoforgeNoInstallerProfile: String

    /** 安装器声明的原版版本与用户选的不一致。 */
    fun neoforgeTargetMismatch(chosen: String, declared: String, wanted: String): String

    /** 已确认安装器对应的原版版本。 */
    fun neoforgeTargetConfirmed(chosen: String, declared: String): String

    /** 安装器里没有库清单，跳过预铺。 */
    val neoforgeNoLibraryList: String

    /** 依赖库全都在本地。 */
    fun neoforgeLibrariesPresent(count: Int): String

    /** 预铺依赖库开始，带已存在数量。 */
    fun neoforgePreparingLibraries(count: Int, skipped: Int): String

    /** 预铺依赖库进度。 */
    fun neoforgePreparingLibrariesProgress(done: Int, total: Int): String

    /** 依赖库没下全。 */
    fun neoforgeLibrariesFailed(count: Int, detail: String): String

    // ---- 下载失败的说法（docs/73 H3 第六十九批）----
    //
    // 下载器给的是「哪几个文件、每个为什么」，这里把一批失败说成人话：
    // 一句总结 + 一行一个文件 + 截断尾巴 + 下一步该做什么。
    // 句子里「几个文件」「什么性质」都由实现拼，调用方只报数与枚举。

    /** 一句话总结，带文件数与这批失败的性质。 */
    fun downloadHeadline(count: Int, kind: String): String

    /** 一批失败的性质，作 [downloadHeadline] 的后半句，不带句末标点。 */
    val downloadKindContent: String

    /** 一批失败的性质：网络断过。 */
    val downloadKindNetwork: String

    /** 一批失败的性质：服务器没给。 */
    val downloadKindServer: String

    /** 一批失败的性质：写不进磁盘。 */
    val downloadKindDisk: String

    /** 一批失败的性质：混合或没标性质。 */
    val downloadKindMixed: String

    /** 下一步该做什么：内容对不上。 */
    val downloadHintContent: String

    /** 下一步该做什么：网络断过。 */
    val downloadHintNetwork: String

    /** 下一步该做什么：服务器没给。 */
    val downloadHintServer: String

    /** 下一步该做什么：写不进磁盘。 */
    val downloadHintDisk: String

    /** 下一步该做什么：混合或没标性质。 */
    val downloadHintMixed: String

    /** 一行一个失败文件，形如「名字：原因」。 */
    fun downloadLine(name: String, reason: String): String

    /** [downloadLine] 截断之后接的尾巴。 */
    fun downloadMore(rest: Int): String

    /** 整合包补齐后仍有文件没下来。 */
    fun modpackRepairStillMissing(count: Int, detail: String): String

    /** 整合包补齐后文件下来了但和清单对不上。 */
    fun modpackRepairMismatch(summary: String): String

    // ---- 服务端运行期日志（docs/73 H3 第七十批）----

    /** 后端（进程实现）没装配，起不了服务端。 */
    val serverNoticeNoHost: String

    /** 服务端目录不存在。 */
    fun serverNoticeNoDir(dir: String): String

    /** 目录里没有开服脚本。 */
    val serverNoticeNoScript: String

    /** 还没同意 EULA。 */
    fun serverNoticeEula(url: String, fileName: String): String

    /** 控制台第一行：启动了哪个脚本。 */
    fun serverLogStart(script: String): String

    /** 进程起不来。 */
    fun serverNoticeStartFailed(reason: String): String

    /** 启动被取消。 */
    val serverNoticeStartCanceled: String

    /** 定时到点，重启服务端。 */
    fun serverLogScheduledRestart(clock: String): String

    /** 定时到点，执行一条命令。 */
    fun serverLogScheduledRun(clock: String, command: String): String

    /** 定时命令没发出去。 */
    fun serverLogScheduledSendFailed(reason: String): String

    /** 定时重启时服务端没停下来。 */
    val serverLogScheduledRestartGaveUp: String

    /** 已接上 RCON。 */
    fun serverLogRconAttached(port: Int): String

    /** RCON 连不上，改走标准输入。 */
    fun serverLogRconUnreachable(port: Int): String

    /** 进程退出码。 */
    fun serverLogExit(code: Int): String

    /** 连着崩到策略上限，不再自动重启。 */
    fun serverLogCrashGaveUp(count: Int): String

    /** 崩了，过几秒自动重启。 */
    fun serverLogCrashRetry(count: Int, seconds: Int): String

    /** 命令是空的。 */
    val serverCommandEmpty: String

    /** 回显一条发往标准输入的命令。 */
    fun serverLogLocalCommand(command: String): String

    /** RCON 回执的一行。 */
    fun serverLogRconReply(line: String): String

    /** RCON 发不出去。 */
    fun serverLogRconSendFailed(reason: String): String

    /** 标准输入已经关了（写进日志的那句）。 */
    val serverLogStdinClosed: String

    /** 标准输入已经关了（当作返回值的那句）。 */
    val serverCommandStdinClosed: String

    /** 用户点了停止。 */
    val serverLogStopRequested: String

    /** 宽限期过了还没退，强制结束。 */
    val serverLogForceKilled: String

    // ---- 服务端端口（docs/73 H3 第七十批）----

    /** 占着端口的进程清单，形如「现在占着它的是 A、B。」 */
    fun portOccupiedBy(people: List<String>): String

    /** 单个占用者，形如「java.exe（pid 1234）」。 */
    fun portOwner(name: String, pid: Long): String

    /** 占用者的进程名拿不到时的占位。 */
    val portOwnerUnknown: String

    /** 启动前就发现端口被占。 */
    fun portOccupied(port: Int, who: String, propertiesPath: String): String

    /** 日志里认领绑定失败。 */
    fun portBindFailure(port: Int, propertiesPath: String): String

    // ---- 诊断包（docs/73 H3 第七十一批）----

    /** 诊断包 README 的标题行。 */
    val diagBundleTitle: String

    /** README 的生成时间。 */
    fun diagBundleGeneratedAt(time: String): String

    /** README 的启动器版本行。 */
    fun diagBundleVersion(version: String): String

    /** README 的「里面有什么」。 */
    val diagBundleContents: String

    /** README 里七条内容清单。 */
    val diagBundleEntryDiagnosis: String
    val diagBundleEntrySystem: String
    val diagBundleEntrySettings: String
    val diagBundleEntryInstances: String
    val diagBundleEntryLogs: String
    val diagBundleEntryCrashes: String
    val diagBundleEntryInstance: String

    /** README 里「已经删掉的东西」。 */
    val diagBundleDeleted: String

    /** README 里「发出去之前自己扫一眼」。 */
    val diagBundleScanFirst: String

    /** system.txt 的启动器版本行。 */
    fun diagSysLauncher(value: String): String

    /** system.txt 的系统行。 */
    fun diagSysSystem(value: String): String

    /** system.txt 的系统版本行。 */
    fun diagSysOsVersion(value: String): String

    /** system.txt 自带的 Java 行。 */
    fun diagSysBundledJava(value: String): String

    /** system.txt 的处理器核数行。 */
    fun diagSysCores(count: Int): String

    /** system.txt 的可用内存行。 */
    fun diagSysMemory(mb: Long): String

    /** system.txt 的游戏目录行。 */
    fun diagSysGameRoot(value: String): String

    /** system.txt 的实例行。 */
    fun diagSysInstance(value: String): String

    /** 没选中实例时的占位。 */
    val diagSysNoInstance: String

    /** 「探到的 Java：」这一行。 */
    val diagSysJavaFound: String

    /** 一个 Java 都没探到。 */
    val diagSysJavaNone: String

    /** 一行 Java 明细里「启动器托管」那个标记。 */
    val diagSysJavaManaged: String

    /** 一行 Java 的明细，分隔符由实现拼。 */
    fun diagSysJavaRow(major: Int, path: String, vendor: String?, managed: Boolean): String

    /** 孵化版后缀。 */
    val diagSysPreview: String

    /** 日志被截断时的开头那句。 */
    fun diagTailOmitted(kb: Long): String

    /** 诊断包写不进去。 */
    fun diagBundleWriteFailed(path: String): String

    // ---- 陶瓦联机安装（docs/73 H3 第七十二批）----

    /** 安装过程没带原因的兜底。 */
    val terracottaInstallFailed: String

    /** 正在问官方最新版本。 */
    val terracottaCheckingLatest: String

    /** 已经是最新版本。 */
    fun terracottaUpToDate(version: String): String

    /** 已装版本与官方最新不一致，开始更新。 */
    fun terracottaUpdating(installed: String, latest: String): String

    /** 记不起来的已装版本。 */
    val terracottaVersionUnknown: String

    /** 正在校验下载到的文件。 */
    val terracottaVerifying: String

    /** 正在解压。 */
    val terracottaExtracting: String

    /** 装好了。 */
    fun terracottaInstalled(version: String): String

    /** 问不到官方最新，退回内置版本。 */
    fun terracottaLatestUnavailable(reason: String, builtin: String): String

    /** 官方这个版本没给 sha256。 */
    val terracottaNoSha256: String

    /** 正在从某个源下载。 */
    fun terracottaDownloading(host: String): String

    /** 下载完是空文件。 */
    val terracottaEmptyDownload: String

    /** 一个源失败的原因，分隔符由实现拼。 */
    fun terracottaSourceFailure(host: String, reason: String): String

    /** 几个源都试过了，列表分隔符由实现拼。 */
    fun terracottaAllSourcesFailed(tried: List<String>): String

    /** 自己下载的兜底做法。 */
    fun terracottaManualHint(asset: String, dir: String): String

    /** 没算出目录时的占位。 */
    val terracottaDirPlaceholder: String

    /** 解不开压缩包。 */
    fun terracottaUnzipFailed(path: String): String

    /** 装陶瓦的目录建不出来。 */
    fun terracottaDirUnwritable(path: String): String

    /** 目录建不出来时怎么办。 */
    val terracottaDirUnwritableHint: String

    /** 解压完目录里没有 exe。 */
    fun terracottaNoExe(path: String): String

    /** 没有 exe 时怎么办。 */
    val terracottaNoExeHint: String

    /** 摘要对不上。 */
    val terracottaChecksumMismatch: String

    /** 摘要对不上时怎么办。 */
    val terracottaChecksumMismatchHint: String

    /** 安卓 · 图形后端 GL4ES 的名字。 */
    val androidRendererGl4esLabel: String

    /** 安卓 · GL4ES 的一句说明。 */
    val androidRendererGl4esNote: String

    /** 安卓 · 图形后端 Zink 的名字。 */
    val androidRendererZinkLabel: String

    /** 安卓 · Zink 的一句说明。 */
    val androidRendererZinkNote: String

    /** 安卓 · 图形后端 LTW 的名字。 */
    val androidRendererLtwLabel: String

    /** 安卓 · LTW 的一句说明。 */
    val androidRendererLtwNote: String

    /** 安卓 · 启动参数里 -Xms/-Xmx 被丢掉的理由。 */
    val androidDropMemory: String

    /** 安卓 · 启动参数里 -d32/-d64 被丢掉的理由。 */
    val androidDropBits: String

    /** 安卓 · 启动参数里 -Xint 被丢掉的理由。 */
    val androidDropXint: String

    /** 安卓 · 启动参数里其余不支持项的丢掉理由。 */
    val androidDropUnsupported: String

    /** 安卓 · 自检条目：游戏目录。 */
    val androidCheckGameDir: String

    /** 安卓 · 自检条目：Java 运行时。 */
    val androidCheckJavaRuntime: String

    /** 安卓 · 自检条目：图形后端。 */
    val androidCheckRenderer: String

    /** 安卓 · 自检条目：渲染库文件。 */
    val androidCheckRendererLib: String

    /** 安卓 · 自检条目：临时目录。 */
    val androidCheckTmpDir: String

    /** 安卓 · 自检条目：原生库目录。 */
    val androidCheckNativeDir: String

    /** 安卓 · 自检详情：这个路径不存在。 */
    fun androidCheckMissing(path: String): String

    /** 安卓 · 自检详情：运行时整个没装。 */
    fun androidCheckJavaMissing(path: String): String

    /** 安卓 · 自检详情：目录在但没有 release 文件。 */
    fun androidCheckJavaNoRelease(path: String): String

    /** 安卓 · 自检详情：找不到 libjvm.so。 */
    fun androidCheckJavaNoLibjvm(path: String): String

    /** 安卓 · 自检详情：这个后端在这个 ABI 上有包。 */
    fun androidCheckRendererOnAbi(renderer: String, abi: String): String

    /** 安卓 · 自检详情：这个后端在这个 ABI 上没有包。 */
    fun androidCheckRendererNotOnAbi(renderer: String, abi: String): String

    /** 安卓 · 自检详情：渲染库还没解出来。 */
    fun androidCheckNotExtracted(path: String): String

    /** 安卓 · 自检详情：临时目录不存在，启动前要建。 */
    fun androidCheckTmpMissing(path: String): String

    /** 安卓 · 自检的一行：条目名 + 详情。 */
    fun androidCheckLine(label: String, detail: String): String

    /** 安卓 · 没过的那几条拼成一句。 */
    fun androidCheckBlocked(lines: List<String>): String

    /** 安卓 · 版本文件读不出来，什么都拼不了。 */
    val androidPrepVersionUnreadable: String

    /** 安卓 · 启动准备完成。 */
    fun androidPrepReady(mainClass: String, count: Int): String

    /** 安卓 · 一条额外参数被丢掉。 */
    fun androidPrepDroppedArg(arg: String, reason: String): String

    /** 安卓 · 版本文件读不出来（带文件名）。 */
    fun androidPrepVersionFile(name: String): String

    /** 安卓 · 图形后端一套有多大。 */
    fun androidGfxSummary(renderer: String, abi: String, count: Int, size: String): String

    /** 安卓 · 体积算不出来。 */
    val androidGfxUnknown: String

    /** 安卓 · 图形后端已经全在盘上。 */
    val androidGfxStepReady: String

    /** 安卓 · 正在下载图形后端。 */
    val androidGfxStepDownload: String

    /** 安卓 · 正在校验图形后端。 */
    val androidGfxStepVerify: String

    /** 安卓 · 图形后端装完了。 */
    val androidGfxStepDone: String

    /** 安卓 · 校验的是文件长度。 */
    val androidGfxVerifyDetail: String

    /** 安卓 · 下载进度：已下几个 / 共几个。 */
    fun androidGfxProgressDetail(done: Int, total: Int): String

    /** 安卓 · 图形后端下载失败。 */
    fun androidGfxDownloadFailed(reason: String, dir: String): String

    /** 安卓 · 原生库目录建不出来。 */
    fun androidGfxDirUnwritable(path: String): String

    /** 一键装 · 正在解析版本元数据。 */
    fun oneClickParsingMeta(versionId: String): String

    /** 一键装 · 拉版本元数据失败。 */
    fun oneClickMetaFailed(reason: String): String

    /** 一键装 · 这次要下几个文件。 */
    fun oneClickPlanFiles(count: Int): String

    /** 一键装 · 续传提示，接在下载进度句尾。 */
    fun oneClickResumed(count: Int, megabytes: Long): String

    /** 一键装 · 下载进度。 */
    fun oneClickDownloadProgress(done: Int, total: Int): String

    /** 一键装 · 下载中断。 */
    fun oneClickDownloadInterrupted(reason: String): String

    /** 一键装 · 下载中断的建议。 */
    val oneClickDownloadInterruptedHint: String

    /** 一键装 · 有几个文件没下下来。 */
    fun oneClickDownloadFailures(count: Int, detail: String): String

    /** 一键装 · 这个版本要 Java 几。 */
    fun oneClickJavaNeeded(major: Int): String

    /** 一键装 · 探测本机 Java 失败。 */
    fun oneClickJavaProbeFailed(reason: String): String

    /** 一键装 · 本机没有这个 Java，开始下载。 */
    fun oneClickJavaMissing(major: Int, component: String?): String

    /** 一键装 · 正在下载 Java。 */
    fun oneClickJavaDownloading(major: Int): String

    /** 一键装 · 装加载器时被取消。 */
    fun oneClickCancelled(loader: String): String

    /** 一键装 · 这个版本装过了，另存为新实例。 */
    val oneClickDuplicateCopying: String

    /** 一键装 · 复制版本目录失败。 */
    fun oneClickCopyFailed(reason: String): String

    /** 一键装 · 已经复制出新目录。 */
    fun oneClickCopiedFrom(oldId: String, newId: String): String

    /** 一键装 · 正在写实例登记。 */
    val oneClickRegistering: String

    /** 一键装 · 写实例登记失败。 */
    fun oneClickRegisterFailed(reason: String): String

    /** 一键装 · 写实例登记失败的建议。 */
    val oneClickRegisterFailedHint: String

    /** 一键装 · 装完了。 */
    val oneClickDone: String

    /** 本地文件 · 模组这一类叫什么。 */
    val localKindMod: String

    /** 本地文件 · 光影这一类叫什么。 */
    val localKindShader: String

    /** 本地文件 · 资源包这一类叫什么。 */
    val localKindResourcePack: String

    /** 本地文件 · 数据包这一类叫什么。 */
    val localKindDatapack: String

    /** 本地文件 · 一个文件都没选。 */
    val localNoFiles: String

    /** 本地文件 · 放进了哪些目录。 */
    fun localPlaced(dirs: String, names: String): String

    /** 本地文件 · 本来就有。 */
    fun localAlreadyThere(names: String): String

    /** 本地文件 · 这个没放进去。 */
    fun localRejected(name: String, reason: String, hint: String): String

    /** 本地文件 · 名字太多，只列前两个。 */
    fun localNamesMore(first: String, second: String, count: Int): String

    /** 本地文件 · 名字列表，分隔符由实现拼。 */
    fun localNameList(names: List<String>): String

    /** 本地文件 · 认不出这是什么文件。 */
    val localKindUnknown: String

    /** 本地文件 · 认不出时的建议。 */
    val localKindUnknownHint: String

    /** 本地文件 · 后缀不对。 */
    fun localWrongSuffix(label: String, suffixes: String): String

    /** 本地文件 · 后缀不对时的建议。 */
    val localWrongSuffixHint: String

    /** 本地文件 · 同名但内容不同。 */
    fun localNameConflict(label: String): String

    /** 本地文件 · 同名冲突时的建议。 */
    fun localNameConflictHint(dir: String, name: String): String

    /** 本地文件 · 复制失败时的兜底建议。 */
    val localCopyHint: String

    /** 本地文件 · 复制被中断。 */
    val localCopyCancelled: String

    /** 本地文件 · 复制被中断时的建议。 */
    val localCopyCancelledHint: String

    /** 本地文件 · 找不到文件时换一个。 */
    val localPickAgainHint: String

    /** 本地文件 · 建不出目录。 */
    fun localDirNotCreatable(path: String): String

    /** 本地文件 · 建不出目录时的建议。 */
    val localDirNotCreatableHint: String

    /** 本地文件 · 多条拒绝之间的分隔。 */
    val localRejectedSeparator: String

    /** 本地文件 · 整句之间的分隔。 */
    val localSentenceSeparator: String

    /** 本地文件 · 整句收尾。 */
    val localSentenceEnd: String

    /** 服务端配置 · 选项项填了不认识的值。 */
    fun propErrChoice(allowed: List<String>): String

    /** 服务端配置 · 数值项超出范围。 */
    fun propErrRange(min: Int, max: Int): String

    /** 服务端配置 · 保存前发现还有填错的项。 */
    fun serverConfigInvalid(count: Int): String

    /** 服务端配置 · 写盘成功。 */
    fun serverConfigSaved(path: String, running: Boolean): String

    /** 服务端配置 · 写盘失败。 */
    fun serverConfigSaveFailed(reason: String): String

    /** 服务端配置 · 服务端在跑时把人加进名单。 */
    fun serverConfigAddedToFile(who: String): String

    /** 服务端配置 · 服务端没在跑时把人加进名单。 */
    fun serverConfigAddedNextStart(who: String): String

    /** 服务端配置 · 网络不通时按离线规则加人。 */
    fun serverConfigAssumedOffline(who: String): String

    /** 服务端配置 · 加人失败。 */
    fun serverConfigAddFailed(reason: String): String

    /** 服务端配置 · 从白名单删掉。 */
    fun serverConfigWhitelistRemoved(name: String, running: Boolean): String

    /** 服务端配置 · 从白名单删掉失败。 */
    fun serverConfigWhitelistRemoveFailed(reason: String): String

    /** 服务端配置 · 撤掉管理员。 */
    fun serverConfigOpRemoved(name: String): String

    /** 服务端配置 · 撤掉管理员失败。 */
    fun serverConfigOpRemoveFailed(reason: String): String

    /** 服务端配置 · 白名单卡标题带人数。 */
    fun serverConfigWhitelistTitle(count: Int): String

    /** 服务端配置 · 管理员卡标题带人数。 */
    fun serverConfigOpsTitle(count: Int): String

    /** 服务端配置 · 管理员行尾的等级与撤掉按钮。 */
    fun serverConfigOpTrailing(levelLabel: String): String

    /** 服务端配置 · 名单存在哪两个文件里。 */
    fun serverConfigFilesNote(whitelistPath: String, opsPath: String): String

    /** 服务端配置 · 当前值不在选项里。 */
    fun serverConfigUnknownOption(value: String): String

    /** 服务端配置 · 命令走 RCON 送达。 */
    fun serverNoticeRcon(command: String): String

    /** 服务端配置 · 命令走标准输入送达。 */
    fun serverNoticeStdin(command: String): String

    /** 服务端配置 · 服务端没在跑，命令没发出去。 */
    fun serverNoticeNotRunning(command: String): String

    /** 服务端配置 · 命令发送失败。 */
    fun serverNoticeFailed(command: String, reason: String): String

    /** 服务端配置 · 对话框选的等级与文件里的不一致。 */
    fun serverLevelNotice(chosen: Int, configured: Int): String
    // ---- 光影与资源包页（docs/73 H3 第十八批）----
    /** 删除时文件已经不在了。 */
    fun packsMissing(name: String): String
    /** 拖动或按钮换位之后的一行结果。 */
    fun packsMoved(title: String, position: Int): String
    /** 关键词为空时给出示例。 */
    fun packsSearchNeedQuery(example: String): String
    /** 联网装好一个包。 */
    fun packsInstalled(file: String, version: String, size: String): String
    /** 本地安装时没选实例。 */
    fun packsLocalNeedInstance(dirName: String): String
    /** 拖进来的文件类型不对。 */
    fun packsDropNotZip(kindLabel: String): String
    /** 拖进来多个文件时有几个不是 .zip。 */
    fun packsDroppedNonZip(count: Int): String
    /** 拖拽中浮在页面上的落点说明。 */
    fun packsDropHint(dirName: String): String
    /** 选择本地文件对话框的标题。 */
    fun packsPickFile(kindLabel: String): String
    /** 搜索框标签。 */
    fun packsSearchLabel(kindLabel: String, example: String): String
    /** 已装清单标题带数量。 */
    fun packsInstalledTitleCount(count: Int): String
    /** 实例里还没有对应的包目录。 */
    fun packsNoDir(dirName: String): String
    /** 目录存在但是空的。 */
    fun packsEmpty(dirName: String): String
    /** 资源包条目上的位置与拖动提示。 */
    fun packsRowHint(position: Int): String
    /** 搜索结果里的安装按钮。 */
    fun packsInstallTo(dirName: String): String

    /** 中文搜空了，但这个叫法词库里有 —— 已经按英文搜过一轮。 */
    fun searchModrinthTried(translated: String): String

    /** 常用词按钮上的写法：两种语言各按自己的习惯并列中文叫法与英文词。 */
    fun searchTermChip(zh: String, en: String): String

    /** 身份短标签：种类 + 分隔号 + 名字。分隔号属语言，不写死在调用点。 */
    fun identityShort(kind: String, name: String): String

    /** 账号页「当前：…」的离线那一支。 */
    fun identityCurrentOffline(name: String): String

    /** 账号页「当前：…」的正版那一支。 */
    fun identityCurrentMicrosoft(name: String): String

    /** 账号页「当前：…」的外置登录那一支；host 为空时不带括号后缀。 */
    fun identityCurrentExternal(name: String, host: String): String

    /** 外置登录的悬停说明：挂在哪个服；host 为空时用「地址缺失」那句。 */
    fun identityDetailExternal(host: String): String

    /** 正版账号的悬停说明：UUID 末几位。 */
    fun identityDetailMicrosoft(uuid: String): String

    /** 进度行：步骤名与细节之间那个冒号随语言走。 */
    fun stepDetailLine(stepLabel: String, detail: String): String

    /** 加载器装失败那一行。 */
    fun loaderFailedLine(loader: String, stepLabel: String, message: String): String

    /** 整合包里装游戏本体失败那一行。 */
    fun gameInstallFailedLine(stepLabel: String, message: String): String

    /** 「卡在哪一步」那一句。 */
    fun stepStuckLine(stepLabel: String, reason: String): String

    fun stepLoaderInstall(loader: String, version: String): String

    fun stepNeoForgeLookup(gameVersion: String): String

    fun repairNetworkBroken(reason: String): String


    // ---- 诊断页与网络诊断文本（docs/73 H3 第四批）----

    /** 诊断文本 · 启动器那一行。 */
    fun diagLauncherLine(value: String): String

    /** 诊断文本 · 系统那一行。 */
    fun diagSystemLine(value: String): String

    /** 诊断文本 · 启动器自己跑在的 Java。 */
    fun diagJavaSelfLine(version: String, vendor: String): String

    /** 诊断文本 · 游戏目录，带存在与否。 */
    fun diagGameRootLine(path: String, exists: Boolean): String

    /** 诊断文本 · 设置里的默认目录。 */
    fun diagSettingsRootLine(path: String): String

    /** 诊断文本 · 已登记的版本。 */
    fun diagInstancesLine(count: Int): String

    /** 只有数量、光秃秃几个版本时用（卡片右边那格）。 */
    fun diagCountValue(count: Int): String

    /** 诊断文本 · 一个 Java 都没找到。 */
    fun diagJavaNoneLine(): String

    /** 诊断文本 · 找到的 Java。 */
    fun diagJavaLine(major: String, value: String): String

    /** Java 行 · 路径加厂商与托管后缀。 */
    fun diagJavaValue(path: String, vendor: String, managed: Boolean): String

    /** 诊断文本 · 没有登录过账号。 */
    fun diagAccountNoneLine(): String

    /** 账号名加种类括号。 */
    fun diagAccountName(name: String, kind: String): String

    /** 诊断文本 · 登录的账号。 */
    fun diagAccountLine(name: String, kind: String): String

    /** 诊断文本 · 没有 crash-reports。 */
    fun diagCrashNoneLine(): String

    /** 诊断文本 · 最近一次崩溃。 */
    fun diagCrashLine(file: String, description: String, exception: String): String

    /** 诊断文本 · 崩溃结论。 */
    fun diagCrashAdviceLine(advice: String): String

    /** 诊断页 · 探测 Java 失败的通知。 */
    fun diagDetectFailed(reason: String): String

    /** 诊断页 · 导出成功的通知。 */
    fun diagExportDone(entries: Int, path: String): String

    /** 诊断页 · 导出失败的通知。 */
    fun diagExportFailed(reason: String): String

    /** 网络诊断 · 三档计数那一行。 */
    fun networkCounts(problems: Int, warnings: Int, ok: Int): String

    /** 网络诊断 · 一行话结论。 */
    fun networkHeadline(tested: Int, problems: Int, warnings: Int): String

    /** 网络诊断文本 · 首行里那段结论。 */
    fun networkLineLabel(problems: Int, warnings: Int): String

    /** 网络诊断文本 · 首行。 */
    fun networkLinesHeader(label: String): String

    /** 网络诊断文本 · 一条判据那一行。 */
    fun networkFindingLine(levelText: String, title: String, detail: String): String

    /** 网络诊断 · 某个域名解析不出来。 */
    fun networkHostResolveTitle(host: String): String

    /** 网络诊断 · 某个域名解析到几个地址。 */
    fun networkResolveCountTitle(host: String, count: Int): String

    /** 网络诊断 · 地址列表与耗时。 */
    fun networkAddressDetail(addresses: List<String>, millis: Long): String

    /** 网络诊断 · 解析偏慢那几个域名。 */
    fun networkSlowTitle(hosts: List<String>): String

    /** 网络诊断 · 解析偏慢的说明。 */
    fun networkSlowDetail(seconds: Long): String

    /** 网络诊断 · 走系统代理那条判据。 */
    fun networkProxySystemTitle(address: String): String

    /** 网络诊断 · 代理信息认不出来时的说明。 */
    fun networkProxyUnknownDetail(address: String): String

    /** 网络诊断 · 有域名没测到。 */
    fun networkMissingTitle(count: Int): String

    /** 网络诊断 · 没测到那几个域名的说明。 */
    fun networkMissingDetail(hosts: List<String>): String


    // ---- 安装与导入运行器（docs/73 H3 第二十三批）----

    /** 一键安装的任务名。 */
    fun installTaskTitle(versionId: String): String

    /** 刚开始解析版本元数据时的第一句。 */
    fun installParsingVersion(versionId: String): String

    /** 装完的通知标题。 */
    fun installDoneTitle(versionId: String): String

    /** 装完的通知正文。 */
    fun installDoneBody(duration: String): String

    /** 结果页第一句。 */
    fun installOutcomeHead(versionId: String): String

    /** Fabric / Legacy Fabric 那一段：加载器版本、库个数、可选的下行字节数。 */
    fun installLoaderLibraries(loader: String, loaderVersion: String, libraries: Int, size: String): String

    /** Forge / NeoForge 那一段：官方安装器的退出码与日志文件。 */
    fun installLoaderInstaller(loader: String, version: String, exitCode: Int, logName: String): String

    /** 结果页末段：Java 版本、这次是不是新下的、内存，以及总用时。 */
    fun installOutcomeTail(javaMajor: Int, javaInstalled: Boolean, memoryMb: Int, duration: String): String

    /** 整合包导入的任务名。 */
    fun importTaskTitle(name: String): String

    /** 这个平台上一个可装的版本都没有。 */
    fun importNoVersionsOnPlatform(title: String): String

    /** 正在读某个版本的文件清单。 */
    fun importReadingManifest(name: String): String

    /** 清单到手，等用户确认。 */
    fun importManifestReady(manifestName: String, versionName: String, files: Int): String

    /** 导入完的通知标题。 */
    fun importDoneTitle(name: String): String

    /** 导入完的通知正文。 */
    fun importDoneBody(overrideFiles: Int, duration: String): String

    /** 有文件没下齐时的通知标题。 */
    fun importMissingTitle(missing: Int, name: String): String

    /** 有文件没下齐时的通知正文。 */
    fun importMissingBody(missing: Int): String

    /** Modrinth 上没有适配这个版本与加载器的包。 */
    fun importNoCompatiblePack(title: String, gameVersion: String?, loader: String): String

    /** 挑最新那个之前的说明。 */
    fun importVersionCount(count: Int): String

    /** 正在下哪个文件。 */
    fun importDownloading(fileName: String): String

    /** .mrpack 下好，等用户确认。 */
    fun importDownloaded(manifestName: String, versionNumber: String, size: String): String

    /** 槽位被别的任务占着；[titles] 是正在跑的那几个任务名。 */
    fun importBusyWithOthers(titles: List<String>): String

    fun listSeparator(): String

    // ---- 联机页 · 陶瓦卡（docs/73 H3 第二十四批）----
    //
    // 这里只放「语序会变」的句子：带房间码、版本号、路径的那几句。纯词条（按钮、标签、
    // 阶段名、异常说明）走 UiText 的 LINK_TC_* 键，由调用点自己取。
    //
    // 分界线是「直译还成不成立」：中文「版本：0.4.2，官方最新是 0.5.0。」逐词换成英文
    // 会变成一串冒号，所以这类整句交给各语言实现，键表只留单词。

    /** 复制成功的提示；[label] 是「房间码」「直连地址」这类名字。 */
    fun linkTerracottaCopied(label: String, text: String): String

    /** 装好之后的说法；[version] 可能为空（早期装的没写版本记录）。 */
    fun linkTerracottaInstalled(version: String, fileName: String): String

    /** 更新完之后的说法。 */
    fun linkTerracottaUpdated(version: String, fileName: String): String

    /** 下载体积与落盘位置；[size] 已经是「8 MB」这种给人看的形式。 */
    fun linkTerracottaDownloadSize(size: String, dir: String): String

    /** 有新版本时的按钮文字。 */
    fun linkTerracottaUpdateTo(version: String): String

    /** 版本行：本地有版本，但没查到官方最新；[problem] 为空时不加括号。 */
    fun linkTerracottaVersionNoLatest(installed: String, problem: String): String

    /** 版本行：本地没有版本记录，官方最新查到了。 */
    /** 本地这份是早期装的、没有版本记录，官方最新也查不到时的那一行。 */
    fun linkTerracottaVersionUnknownNoRecord(): String

    fun linkTerracottaVersionUnknownWithLatest(latest: String): String

    /** 版本行：本地与官方一致。 */
    fun linkTerracottaVersionLatest(version: String): String

    /** 版本行：本地与官方不同。 */
    fun linkTerracottaVersionDiff(installed: String, latest: String): String

    /** 加入失败；[reason] 是底层给的原文。 */
    fun linkTerracottaJoinFailed(reason: String): String

    /** 建房失败；[reason] 是底层给的原文。 */
    fun linkTerracottaStartHostFailed(reason: String): String

    /** 守护进程回了非 2xx；[body] 可能为空。 */
    fun linkTerracottaHttpError(status: Int, body: String): String

    /** 接管了旧房间，新码还在生成；[oldRoom] 是刚失效的那个。 */
    fun linkTerracottaTakeoverNewPending(oldRoom: String): String

    /** 接管了旧房间，新码已生成；[oldRoom] 是刚失效的那个。 */
    fun linkTerracottaTakeoverNew(room: String, oldRoom: String): String

    /** 建房请求已发出，[stage] 是当时的状态名。 */
    fun linkTerracottaHostRequested(stage: String): String

    /** 加入请求已发出；[code] 是归一化后的房间码。 */
    fun linkTerracottaJoinStarted(code: String): String

    /** 装了但守护进程没起来；[dir] 是陶瓦所在目录。 */
    fun linkTerracottaStartFailed(dir: String): String

    /** 状态句：正在创建房间，附带房间码。 */
    fun linkTerracottaStatusHostStarting(room: String): String

    /** 状态句：房间已就绪。 */
    fun linkTerracottaStatusHostOk(room: String): String

    /** 状态句：房间已就绪但本机断网。 */
    fun linkTerracottaStatusHostOkOffline(room: String): String

    /** 状态句：正在连接房间。 */
    fun linkTerracottaStatusGuestConnecting(room: String): String

    /** 状态句：正在打洞；[difficulty] 已经是翻好的人话。 */
    fun linkTerracottaStatusGuestStarting(difficulty: String): String

    /** 状态句：已连上，并给出连不上时的直连地址。 */
    fun linkTerracottaStatusGuestOkWithUrl(url: String): String

    /** 状态句：失败；[exception] 已经是翻好的人话。 */
    fun linkTerracottaStatusFailed(exception: String): String

    /** 状态句：认不出的阶段原样显示。 */
    fun linkTerracottaStatusRaw(stage: String): String

    // ---- Java 页（docs/73 H3 第二十五批）----

    /** Java 页 · 读官方清单失败。 */
    fun javaCatalogFailed(reason: String): String

    /** Java 页 · 下载完的通知。 */
    fun javaDownloadDone(major: Int, path: String): String

    /** Java 页 · 下载被取消。 */
    fun javaDownloadCancelled(): String

    /** Java 页 · 下载进度那一行。 */
    fun javaDownloadProgress(major: Int, percent: Int): String

    /** Java 页 · 下载进度的读屏标签（整句，不接后缀）。 */
    fun javaProgressLabel(major: Int): String

    /** Java 页 · 重新探测失败。 */
    fun javaRedetectFailed(reason: String): String

    /** Java 页 · 托管运行时路径后面的标记。 */
    fun javaManagedMark(): String

    /** Java 页 · 删除确认框的正文。 */
    fun javaDeleteConfirmBody(): String

    /** Java 页 · 删掉了的通知。 */
    fun javaDeleted(major: Int, path: String): String

    /** Java 页 · 删除失败的通知（带原因）。 */
    fun javaDeleteFailed(major: Int, reason: String): String

    /** Java 页 · 「A、B、C 等 N 个版本」那一行。 */
    fun javaNeedNames(names: List<String>, total: Int): String

    /** Java 诊断 · 三档计数那一行。 */
    fun javaCounts(problems: Int, warnings: Int, ok: Int): String

    /** Java 诊断 · 一行话结论。 */
    fun javaDiagnosisHeadline(tested: Int, problems: Int, warnings: Int): String

    /** Java 建议 · 读不出要哪一版。 */
    fun javaRecommendationUnknownNeed(): String

    /** Java 建议 · 本机已经有了。 */
    fun javaRecommendationReady(major: Int, managed: Boolean): String

    /** Java 建议 · 本机没有但能下。 */
    fun javaRecommendationCanDownload(major: Int): String

    /** Java 建议 · 本机没有、官方也没有。 */
    fun javaRecommendationNotAvailable(major: Int, installedMajors: List<Int>): String

    /** Java 诊断 · 一份 Java 都没找到（标题）。 */
    fun javaDiagEmptyTitle(): String

    /** Java 诊断 · 一份 Java 都没找到（说明）。 */
    fun javaDiagEmptyDetail(): String

    /** Java 诊断 · 路径指不到文件（标题）。 */
    fun javaDiagMissingPathTitle(major: Int): String

    /** Java 诊断 · 路径指不到文件（说明）。 */
    fun javaDiagMissingPathDetail(path: String): String

    /** Java 诊断 · 标着托管却不在托管目录（标题）。 */
    fun javaDiagManagedOutsideTitle(major: Int): String

    /** Java 诊断 · 标着托管却不在托管目录（说明）。 */
    fun javaDiagManagedOutsideDetail(path: String): String

    /** Java 诊断 · 位数不匹配（标题）。 */
    fun javaDiagBitsTitle(major: Int, bits: Int, hostBits: Int): String

    /** Java 诊断 · 位数不匹配（说明）。 */
    fun javaDiagBitsDetail(path: String, hostBits: Int): String

    /** Java 诊断 · 缺某一版（标题）。 */
    fun javaDiagMissingMajorTitle(major: Int): String

    /** Java 诊断 · 缺某一版（说明）。 */
    fun javaDiagMissingMajorDetail(major: Int): String

    /** Java 诊断 · 同一版有好几份（标题）。 */
    fun javaDiagDuplicateTitle(major: Int, count: Int): String

    /** Java 诊断 · 同一版有好几份（说明）。 */
    fun javaDiagDuplicateDetail(): String

    /** Java 诊断 · 全都好（标题）。 */
    fun javaDiagHealthyTitle(count: Int): String

    /** Java 诊断 · 全都好（说明）。 */
    fun javaDiagHealthyDetail(): String

    // ---- 导出整合包页（docs/73 H3 第二十六批）----

    /** 导出整合包 · 导出失败了，[reason] 是异常给的原因。 */
    fun exportFailed(reason: String): String

    /** 导出整合包 · 页头那句「把 X 打包成能发给别人的整合包」。 */
    fun exportIntro(name: String): String

    /** 导出整合包 · 数文件时那个转圈的读屏标签（整句，不接后缀）。 */
    fun exportCountingSpeech(): String

    /** 导出整合包 · 写入时那个转圈的读屏标签（整句，不接后缀）。 */
    fun exportWritingSpeech(): String

    /** 导出整合包 · 「N 个文件，共 X」。 */
    fun exportFileCount(count: Int, sizeText: String): String

    /** 导出整合包 · 每个分类一行「· 模组：3 个」。 */
    fun exportCategoryLine(label: String, count: Int): String

    /** 导出整合包 · 文件太多只数了前 [limit] 个。 */
    fun exportTruncated(limit: Int): String

    /** 导出整合包 · 「最大的几个」那一行，[entries] 是（路径，体积）。 */
    fun exportBiggest(entries: List<Pair<String, String>>): String

    /** 导出整合包 · 导出进度那一行「写入压缩包（3/9）」。 */
    fun exportProgressLine(step: String, done: Int, total: Int): String

    /** 导出整合包 · 导出完成后的明细：打进包里几个、只留下载地址几个、CurseForge ID 几个、共多大。 */
    fun exportResult(packaged: Int, hosted: Int, curseFiles: Int, sizeText: String): String

    /** 导出整合包 · 覆盖确认框的正文。 */
    fun exportOverwriteBody(path: String): String

    /** 导出整合包 · 读不了某个文件（带原因）。 */
    fun exportReadFailed(name: String, detail: String): String

    /** 导出整合包 · 读不了某个文件（只有名字）。 */
    fun exportReadEntryFailed(name: String): String

    /** 导出整合包 · 算摘要时被取消。 */
    fun exportHashCancelled(name: String): String

    /** 导出整合包 · 这个实例的分类目录里没有可导出的文件。 */
    fun exportNothingToExport(dirNames: List<String>): String

    /** 导出整合包 · 向某个站点核对文件失败。 */
    fun exportLookupFailed(service: String, detail: String): String

    /** 导出整合包 · 有多少文件对上了 CurseForge 上的项目。 */
    fun exportCurseMatched(count: Int): String

    /** 导出整合包 · 这个加载器两种格式都没有标准写法。 */
    fun exportLoaderUnsupported(loader: String): String

    /** 导出整合包 · 实例没记加载器版本。 */
    fun exportLoaderVersionMissing(loader: String): String

    /** 导出整合包 · 写不进目标文件。 */
    fun exportWriteFailed(path: String): String

    // ---- 设置 · 数据目录换盘（docs/73 H3 第二十七批）----

    /** 设置 · 数据目录换盘：进度条朗读的整句。 */
    fun relocateMovingSpeech(): String

    /** 设置 · 数据目录换盘：清点完能搬。 */
    fun relocatePlanOk(files: Int, sizeText: String): String

    /** 设置 · 数据目录换盘：复制进度。 */
    fun relocateCopied(files: Int, sizeText: String): String

    /** 设置 · 数据目录换盘：文件搬完了但改登记失败。 */
    fun relocateRewriteFailed(reason: String, newRoot: String): String

    /** 设置 · 数据目录换盘：全部搬完。 */
    fun relocateDone(files: Int, sizeText: String): String

    /** 设置 · 数据目录换盘：检查结果那一行。 */
    fun relocatePlanLine(files: Int, sizeText: String, freeSuffix: String): String

    /** 设置 · 数据目录换盘：检查结果里「那边还剩多少」那半句，算不出来时为空串。 */
    fun relocateFreeSuffix(sizeText: String): String

    /** 设置 · 数据目录换盘：拦下理由 —— 找不到源目录。 */
    fun relocateBlockerNoSource(path: String): String

    /** 设置 · 数据目录换盘：拦下理由 —— 空间不够。 */
    fun relocateBlockerNoSpace(needText: String, freeText: String): String

    /** 设置 · 数据目录换盘：拦下理由不止一条时，剩下的那些。 */
    fun relocateMoreProblems(count: Int, joined: String): String

    /** 设置 · 数据目录换盘：把几条理由接成一句时用的分隔符（中文用全角分号）。 */
    fun relocateListSeparator(): String

    /** 设置 · 数据目录换盘：建不出新目录。 */
    fun relocateCannotCreate(reason: String): String

    /** 设置 · 数据目录换盘：有文件没复制成功。 */
    fun relocateCopyFailed(count: Int, first: String): String

    /** 设置 · 数据目录换盘：写设置失败。 */
    fun relocateWriteSettingsFailed(detail: String): String

    /** 设置 · 数据目录换盘：改实例登记失败。 */
    fun relocateInstanceFailed(name: String, detail: String): String

    /** 设置 · 数据目录换盘：改服务端登记失败。 */
    fun relocateServerFailed(name: String, detail: String): String

    // ---- 关于页（docs/73 H3 第二十八批）----

    /** 关于页 · 用默认浏览器打开了一个网址，[url] 是那个地址。 */
    fun aboutOpenedIn(url: String): String

    /** 关于页 · 致谢条目上的「许可条款：」，[url] 是条款全文地址。 */
    fun aboutLicenseTerms(url: String): String

    /** 关于页 · 致谢分组标题「使用了代码 · 6」，[label] 是分组名、[count] 是条数。 */
    fun aboutKindGroup(label: String, count: Int): String

    // ---- 主框架与顶栏（docs/73 H3 第二十九批）----

    /** 主框架 · 关窗询问的标题，[games] 是还在跑的游戏个数。 */
    fun appCloseTitle(games: Int): String

    /** 主框架 · 运行中卡片的标题：[games] 个游戏、[tasks] 件长任务。 */
    fun appRunningTitle(games: Int, tasks: Int): String

    /** 主框架 · 长任务那一行，[title] 是任务名、[percent] 是 0–100 的整数进度。 */
    fun appTaskProgress(title: String, percent: Int): String

    // ---- 服务端 · 备份与定时卡（docs/73 H3 第三十批）----

    /** 备份与定时卡 · 备份那行说明：[existing] 是已有份数，[dirName] 是备份目录名，[keep] 是默认保留份数。 */
    fun schedBackupSummary(existing: Int, dirName: String, keep: Int): String

    /** 备份与定时卡 · 自动重启那行说明：[steps] 是形如 10→30→60 的退避序列，[stopAfter] 是停手阈值（0 表示不限）。 */
    fun schedRestartSummary(steps: String, stopAfter: Int): String

    // ---- 实例分组对话框（docs/73 H3 第三十一批）----

    /** 分组对话框 · 组名输入框的标签，[max] 是组名长度上限。 */
    fun groupNameLabel(max: Int): String

    /** 批量分组对话框 · 组名输入框的标签（空组名等于移出分组），[max] 是上限。 */
    fun groupBatchNameLabel(max: Int): String

    /** 整组改名对话框 · 新组名输入框的标签，[max] 是上限。 */
    fun groupRenameNameLabel(max: Int): String

    /** 分组对话框 · 标题：给 [name] 这条实例分组。 */
    fun groupDialogTitle(name: String): String

    /** 整组改名对话框 · 标题：给 [group] 这一组改名。 */
    fun groupRenameTitle(group: String): String

    /** 整组改名对话框 · 说明：这组有 [count] 条实例。 */
    fun groupRenameHint(count: Int): String

    /** 批量分组对话框 · 已选计数：[selected] / [total]。 */
    fun groupSelectedCount(selected: Int, total: Int): String

    /** 分组对话框 · 列表里那条实例所属的组名，[group] 是组名。 */
    fun groupEntryLabeled(group: String): String

    // ---- 检查更新卡 · 接管已有服务器卡 · 截图页（docs/73 H3 第三十三批）----

    /** 失败那一行：有建议就接在原因后面，没有建议只显示原因。 */
    fun reasonLine(message: String, hint: String): String

    /** 检查更新卡 · 正在查时那一行，[version] 是当前版本。 */
    fun updateChecking(version: String): String

    /** 检查更新卡 · 已经是最新时那一行，[version] 是当前版本。 */
    fun updateUpToDate(version: String): String

    /** 检查更新卡 · 有新版时那一行，[newVersion] 是新版、[currentVersion] 是当前版本。 */
    fun updateAvailable(newVersion: String, currentVersion: String): String

    /** 检查更新卡 · 新版发布日那一行，[date] 是 yyyy-MM-dd。 */
    fun updatePublishedOn(date: String): String

    /** 检查更新卡 · 「下载 .msi」按钮，[size] 是已经格式化好的体积。 */
    fun updateDownloadMsi(size: String): String

    /** 检查更新卡 · 发布说明被截断时补的那一句，[head] 是留下的开头、[count] 是被省掉的行数。 */
    fun updateMoreLines(head: String, count: Int): String

    /** 接管卡 · 检查成功那句，[title] 是认出来的核心名。 */
    fun adoptRecognized(title: String): String

    /** 接管卡 · 登记没写进去那句，[detail] 是底层报错。 */
    fun adoptSaveFailed(detail: String): String

    /** 接管卡 · 「依据」那一行，[evidence] 是识别依据。 */
    fun adoptEvidence(evidence: String): String

    /** 接管卡 · 原脚本里的内存与端口那一行。 */
    fun adoptMemory(memoryMb: Int, port: Int): String

    /** 接管卡 · 开服脚本那一行，[scriptName] 是文件名。 */
    fun adoptScript(scriptName: String): String

    /** 截图页 · 「共几张、占多大」那张卡的标题，[size] 是已经格式化好的体积。 */
    fun shotsTotal(count: Int, size: String): String

    /** 截图页 · 每一天那张卡的标题，[label] 是今天/昨天/日期，[count] 是这天的张数。 */
    fun shotsDayHeader(label: String, count: Int): String

    /** 截图页 · 交给系统打开成功的提示，[name] 是文件名。 */
    fun shotsOpened(name: String): String

    // ---- 复制实例对话框 · 多人服务器列表页 · 查服务器卡（docs/73 H3 第三十四批）----

    /** 复制对话框 · 撞名提示，[baseId] 是剥掉复制后缀的版本名。 */
    fun copyIdHint(baseId: String): String

    /** 复制对话框 · 带字节数的进度行，[files] 是已经拷了几个、[size] 是已经格式化好的体积。 */
    fun copyProgress(files: Int, size: String): String

    /** 复制结果 · 开头那句，[versionId] 是新实例、[files] 是文件数、[size] 是格式化好的体积。 */
    fun copyResultHead(versionId: String, files: Int, size: String): String

    /** 复制结果 · 带了哪几个目录；[extras] 为空时说「只带了版本文件」。 */
    fun copyResultCarried(extras: List<String>): String

    /** 复制结果 · 有几个文件没拷成，[count] 是数量。 */
    fun copyResultFailed(count: Int): String

    /** 复制结果 · 有几个文件目标里已经有了，[count] 是数量。 */
    fun copyResultSkipped(count: Int): String

    /** 多人服务器页 · 「这里的读写目标是」那句，[file] 是 servers.dat 的完整路径、[backup] 是备份文件名。 */
    fun serverListTargetNote(file: String, backup: String): String

    /** 多人服务器页 · 有 [count] 个服务器时的总结句。 */
    fun serverListCount(count: Int): String

    // ---- 日志过滤条 · 日志区标题（docs/73 H3 第三十五批）----

    /** 日志区标题：有 [total] 行、没筛时的「日志 · N 行」。 */
    fun logHeaderTotal(total: Int): String

    /** 日志区标题：筛过之后，[shown] 是显示几行、[total] 是一共几行、[condition] 是条件说明。 */
    fun logHeaderFiltered(shown: Int, total: Int, condition: String): String

    /** 日志区 · 还没启动、一行输出都没有时那句。 */
    fun logEmptyIdle(): String

    /** 日志过滤条 · 一个条件都没设时的条件说明。 */
    fun logDescNone(): String

    /** 日志区 · 筛完一行都不剩时那句，[condition] 是当前条件说明。 */
    fun logEmptyFiltered(condition: String): String

    /** 日志区 · 导出之后那句，[count] 是行数、[where] 是落盘路径。 */
    fun logExported(count: Int, where: String): String

    /** 日志区 · 筛过之后导出，[count] 是行数、[where] 是路径、[condition] 是条件说明。 */
    fun logExportedFiltered(count: Int, where: String, condition: String): String

    /** 日志过滤条 · 条件说明：级别下限，[level] 是级别名（不翻译）。 */
    fun logDescMinLevel(level: String): String

    /** 日志过滤条 · 条件说明：来源，[source] 是来源名。 */
    fun logDescSource(source: String): String

    /** 日志过滤条 · 条件说明：关键词，[keyword] 是用户填的词。 */
    fun logDescKeyword(keyword: String): String

    /** 日志过滤条 · 来源选择收起时那颗按钮，[source] 为空时说「全部」。 */
    fun logSourceButton(source: String): String

    /** 日志过滤条 · 各档计数里「无级别」那一段，[count] 是行数。 */
    fun logTallyUnknown(count: Int): String

    // ---- 已装组件行 · 已停用分组（docs/73 H3 第三十五批）----

    /** 组件行 · 删除确认框的标题，[fileName] 是文件名。 */
    fun compDeleteTitle(fileName: String): String

    /** 已停用分组 · 分组标题，[count] 是个数。 */
    fun compDisabledCount(count: Int): String

    // ---- 服务端控制台卡（docs/73 H3 第三十五批）----

    /** 控制台卡 · 退出码那一行，[code] 是退出码。 */
    fun consoleExitCode(code: Int): String

    /**
     * 控制台卡 · 命令通道那一行。
     *
     * [stdin] 为 true 是走进程的标准输入，false 是走 RCON。通道名是给人看的说明，
     * 不是日志里的原文，所以要跟着语言走 —— core 里那个 "标准输入" 只是状态值。
     */
    fun consoleChannel(stdin: Boolean): String

    // ---- 新闻页（docs/73 H3 第三十五批）----

    /** 新闻页 · 上游给的警告行，[warning] 是原文。 */
    fun newsWarning(warning: String): String

    // ---- 服务端报错横幅首行（docs/73 H3 第三十五批）----

    /** 报错横幅 · 认出 [count] 个原因时的首行。 */
    fun adviceHeadlineMany(count: Int): String

    /** 多人服务器页 · 写盘成功那句，[path] 是落盘路径。 */
    fun serverListSaved(path: String): String

    /** 查服务器卡 · 摘要里的在线人数那一段，[online] 与 [max] 是服务端报的数。 */
    fun serverStatusPlayers(online: Int, max: Int): String

    /** 查服务器卡 · 摘要里的延迟那一段，[millis] 是毫秒。 */
    fun serverStatusLatency(millis: Long): String

    /** 查服务器卡 · 地址、协议号与有没有图标那一行，[hasIcon] 决定尾巴上带不带「带图标」。 */
    fun serverStatusProtocol(address: String, protocol: Int, hasIcon: Boolean): String

    /** 查服务器卡 · 查询抛异常时那句，[detail] 是底层报错。 */
    fun serverStatusQueryFailed(detail: String): String

    // ---- 实例备份与还原的收尾句（docs/73 H3 第三十六批）----

    /** 实例备份 · 备份完成那一句，[file] 是包名，[count] 是文件数，[size] 是已格式化的大小。 */
    fun archiveBackupDone(file: String, count: Int, size: String): String

    /** 实例备份 · 有文件没进包时的补充，[count] 是没进包的个数。 */
    fun archiveBackupSkipped(count: Int): String

    /** 实例还原 · 还原完成那一句，[version] 是版本号。 */
    fun archiveRestoreDone(version: String, count: Int, size: String): String

    /** 实例还原 · 还原出来的实例在列表里叫别的名字时的补充，[name] 是列表里的名字。 */
    fun archiveRestoreRenamed(name: String): String

    // ---- 备注对话框（docs/73 H3 第三十六批）----

    /** 备注对话框 · 标题，[name] 是实例名。 */
    fun noteDialogTitle(name: String): String

    /** 备注对话框 · 正文，[max] 是字数上限。 */
    fun noteDialogBody(max: Int): String

    // ---- 换机迁移的提示（docs/73 H3 第三十六批）----

    /** 设置迁移 · 导出完成那一句，[path] 是导出到的路径。 */
    fun settingsExportNote(path: String): String

    /** 设置迁移 · 导进来了几项，[items] 是项名清单。 */
    fun settingsImportApplied(count: Int, items: List<String>): String

    /** 设置迁移 · 没导的那几项，[items] 是项名清单。 */
    fun settingsImportSkipped(count: Int, items: List<String>): String

    // ---- 界面缩放那两行（docs/73 H3 第三十六批）----

    /** 界面缩放 · 比系统大，[delta] 是百分比差。 */
    fun uiScaleBigger(delta: Int): String

    /** 界面缩放 · 比系统小，[delta] 是百分比差（正数）。 */
    fun uiScaleSmaller(delta: Int): String

    /** 界面缩放 · 放大之后那段说明，[delta] 是百分比差。 */
    fun uiScaleNoteBigger(delta: Int): String

    /** 界面缩放 · 缩小之后那段说明，[delta] 是百分比差（正数）。 */
    fun uiScaleNoteSmaller(delta: Int): String

    // ---- 系统外壳动作失败（docs/73 H3 第三十六批）----

    /** 外壳动作 · 后端没装配那句，[what] 是动作名（见 SHELL_ACTION_*）。 */
    fun shellUnavailable(what: String): String

    // ---- 文件选择器动作（docs/73 H3 第三十六批）----

    /** 选择器 · 后端没装配那句，[what] 是动作名（见 PICK_ACTION_*）。 */
    fun pickUnavailable(what: String): String

    // ---- 内存滑条（docs/73 H3 第三十六批）----

    /** 内存滑条 · 滑条下面那行字，[mb] 是兆数，[preset] 是档位缩写（如 4G）。 */
    fun memorySliderLabel(mb: Int, preset: String): String

    /** 内存滑条 · 给多了的告警，[value] 与 [total] 都是已格式化的大小。 */
    fun memoryPressureHint(value: String, total: String): String

    /** 内存滑条 · 本机内存探得到时的说明，[upper] 是上限（已格式化）。 */
    fun memorySliderNote(upper: String): String

    // ---- 全局搜索（docs/73 H3 第三十六批）----

    /** 全局搜索 · 一级页那条结果的说明，[shortcut] 是快捷键。 */
    fun searchPlaceTopLevel(shortcut: String): String

    /** 全局搜索 · 二级项那条结果的说明，[page] 是所属一级页。 */
    fun searchPlaceSub(page: String): String

    /** 全局搜索 · 结果头上那句，[count] 是总条数、[parts] 是各分组的「实例 2」这种片段。 */
    fun searchResultHeader(count: Int, parts: List<String>): String

    /** 全局搜索 · 搜空了那句，[query] 是用户打进去的词。 */
    fun searchEmptyMiss(query: String): String

    // ---- 首次运行选界面模式（docs/73 H3 第三十六批）----

    /** 模式选择 · 正文，[defaultMode] 是不选时按哪个模式来。 */
    fun uiModeChooserBody(defaultMode: String): String

    // ---- 联机页（docs/73 H3 第三十八批）----

    /** 联机页 · 顶部那句说明。 */
    val androidLinkIntro: String

    /** 联机页 · 开始听的那颗按钮。 */
    val androidLinkScan: String

    /** 联机页 · 正在听时按钮上的字。 */
    val androidLinkScanning: String

    /** 联机页 · 扫出来的世界那一节的标题。 */
    val androidLinkWorldsTitle: String

    /** 联机页 · 还没扫过时那句。 */
    val androidLinkIdleHint: String

    /** 联机页 · 扫描出错那张卡的标题。 */
    val androidLinkErrorTitle: String

    /** 联机页 · 一个世界都没听到时那句（含 AP 隔离提示）。 */
    val androidLinkNoWorld: String

    /** 联机页 · 手动填地址那一节的标题。 */
    val androidLinkManualTitle: String

    /** 联机页 · 手动填地址那一节的说明。 */
    val androidLinkManualIntro: String

    /** 联机页 · 地址输入框的标签。 */
    val androidLinkAddrLabel: String

    /** 联机页 · 手填地址格式不对时那句。 */
    val androidLinkAddrInvalid: String

    /** 联机页 · 让朋友连到你这节的标题。 */
    val androidLinkHostTitle: String

    /** 联机页 · 让朋友连到你这节的说明。 */
    val androidLinkHostNote: String

    /** 联机页 · 端口输入框的标签。 */
    val androidLinkPortLabel: String

    /** 联机页 · 重新读一次网卡地址的按钮。 */
    val androidLinkReload: String

    /** 联机页 · 读不到网卡地址时那句。 */
    val androidLinkNoAddr: String

    /** 联机页 · 地址种类说明：局域网。 */
    val androidLinkKindLan: String

    /** 联机页 · 地址种类说明：公网 IPv6。 */
    val androidLinkKindIpv6: String

    /** 联机页 · 地址种类说明：其它。 */
    val androidLinkKindOther: String

    /** 联机页 · 「为什么不在这里点一下就进」那张卡的标题。 */
    val androidLinkWhyTitle: String

    /** 联机页 · 那张卡的第一段。 */
    val androidLinkWhyBody: String

    /** 联机页 · 那张卡的第二段（跨网络怎么办）。 */
    val androidLinkWhyCross: String

    /** 联机页 · 扫描中的那一行，[seconds] 是打算听几秒。 */
    fun androidLinkScanningHint(seconds: Int): String

    /** 联机页 · 扫描结束那一行，[seconds] 是听了几秒（已格式化成「5 秒」这种），[count] 是找到几个世界。 */
    fun androidLinkScannedHint(seconds: String, count: Int): String

    // ---- 检查更新卡（手机端，docs/73 H3 第三十九批）----

    /** 手机端更新卡 · 下完 apk 之后怎么装。 */
    val androidUpdateInstallNote: String

    /** 手机端更新卡 · 这一版没挂 apk 时说什么。 */
    val androidUpdateNoApk: String

    /** 手机端更新卡 · 底部那句「不会自己把自己换掉」。比桌面短：手机端本来就没有自替换这回事。 */
    val androidUpdateSelfReplaceNote: String

    /** 手机端更新卡 · 「下载 .apk」按钮，[size] 是已经格式化好的体积。 */
    fun updateDownloadApk(size: String): String
    // ---- Java 页（手机端，docs/73 H3 第四十批）----
    //
    // 手机这一页跟桌面的 Java 页不是同一棵树：桌面问「本机装了哪些 java.exe」，
    // 手机是「启动器自己下几份常用 JRE，你挑版本」，没有探测列表、没有诊断卡、
    // 多一张「架构不支持」的卡。所以固定说法另开一组，只有「各版本要的 Java」
    // 「够用」「下载」「删除」「取消」「大小未知」这些同一件事的句子借桌面键。

    /** 手机 Java 页 · 顶部第一段说明：为什么是启动器自己下。 */
    val androidJavaIntro: String

    /** 手机 Java 页 · 顶部第二段说明：认版本靠 release 文件，图形转译在启动页。 */
    val androidJavaIntro2: String

    /** 手机 Java 页 · 「启动器认出来的：」后面跟一串版本名，[names] 是已经排好的。 */
    fun androidJavaDetectedLine(names: List<String>): String

    /** 手机 Java 页 · 「各版本要的 Java」那张卡的说明。 */
    val androidJavaNeedNote: String

    /** 手机 Java 页 · 设备架构不在支持列表里那张卡，[abis] 是本机报上来的架构。 */
    fun androidJavaUnsupportedAbi(abis: List<String>): String

    /** 手机 Java 页 · 下载进度条给读屏软件念的标签。 */
    val androidJavaDownloadingLabel: String

    /** 手机 Java 页 · 「装在这里：」后面跟应用私有目录。 */
    fun androidJavaInstallDir(path: String): String

    /** 手机 Java 页 · 删除确认框的标题，[label] 是「Java 17（17.0.9，aarch64）」这种。 */
    fun androidJavaRemoveTitle(label: String): String

    /** 手机 Java 页 · 删除确认框的正文，[path] 是那个 jre 目录。 */
    fun androidJavaRemoveBody(path: String): String

    /** 手机 Java 页 · 删除确认框的确认键。 */
    val androidJavaRemoveConfirm: String

    /** 手机 Java 页 · 删除确认框的取消键（说的是「先留着」而不是「取消」，因为它确实什么都不做）。 */
    val androidJavaRemoveKeep: String

    /** 手机 Java 页 · 「哪些实例要这个 Java」，[names] 最多三个，[total] 是总数。 */
    fun androidJavaOwnedLine(names: List<String>, total: Int): String

    /** 手机 Java 页 · 一行 Java 大版本的副标题「约 40 MB · arm64-v8a」。 */
    fun androidJavaSizeLine(size: String, abi: String): String

    /** 手机 Java 页 · 「已装：」后面跟装到的目录。 */
    fun androidJavaInstalledAt(path: String): String

    /** 手机 Java 页 · 位数后缀「32 位」/「32-bit」，[bits] 是 32 或 64。 */
    fun androidJavaBits(bits: Int): String

    /** 手机 Java 页 · 「Java 17，aarch64 64 位」这种一行摘要，[arch] 与 [bits] 缺就少写一段。 */
    fun androidJavaRuntimeLabel(major: Int, arch: String?, bits: Int?): String

    /** 手机 Java 页 · 点了下载、还没开始传时那句，[label] 是「Java 17（arm64-v8a）」，[size] 是「40 MB」。 */
    fun androidJavaDownloadStart(label: String, size: String): String

    /** 手机 Java 页 · 解包完那句，[label] 同上，[path] 是那个 jre 目录。 */
    fun androidJavaDownloadDone(label: String, path: String): String

    /** 手机 Java 页 · 用户中途按了取消。 */
    val androidJavaDownloadCancelled: String

    /** 手机 Java 页 · 装失败，[reason] 是底层抛上来的原文。 */
    fun androidJavaDownloadFailed(label: String, reason: String): String

    // ---- 安卓 Java 运行时的下载与解包（docs/73 H3 第八十批）----

    /** 「Java 17（arm64-v8a）」这种带架构的版本名。 */
    fun androidJavaVersionLabel(label: String, abi: String): String

    /** 进度步骤名：已经装好，不用再下。 */
    val androidJavaStepInstalled: String

    /** 进度步骤名：正在下两个压缩包。 */
    val androidJavaStepDownloading: String

    /** 进度步骤名：正在解包。 */
    val androidJavaStepExtracting: String

    /** 进度步骤名：正在核对 bin/java 与 release。 */
    val androidJavaStepVerifying: String

    /** 进度步骤名：全部做完。 */
    val androidJavaStepDone: String

    /** 解包进度里的细节：先解与架构无关的部分。 */
    val androidJavaExtractUniversalDetail: String

    /** 解包进度里的细节：再解本机架构的二进制。 */
    val androidJavaExtractBinDetail: String

    /** 校验进度里的细节：看那两个标志文件在不在。 */
    val androidJavaVerifyDetail: String

    /** 下载进度：已完成几个压缩包 / 共几个。 */
    fun androidJavaArchiveCount(done: Int, total: Int): String

    /** 两个压缩包里有一个没下成。 */
    fun androidJavaPackageDownloadFailed(label: String, reason: String, cachePath: String): String

    /** 解包完了但标志文件不全。 */
    fun androidJavaPackageIncomplete(workPath: String, cachePath: String): String

    /** tar 条目想写到目标目录之外。 */
    fun androidJavaEntryOutsideRoot(name: String): String

    /** tar 条目超过单文件上限。 */
    fun androidJavaEntryTooLarge(size: Long): String

    /** tar 读到一半流就结束了。 */
    fun androidJavaArchiveTruncated(missing: Long): String

    /** 这台设备的架构一套 JRE 都没有。 */
    fun androidJavaNoRuntimeForAbi(abis: List<String>): String

    /** 上一条的下一步。 */
    val androidJavaNoRuntimeForAbiHint: String

    /** 这个主版本在该架构上没有构建。 */
    fun androidJavaNoPackageForMajor(major: Int, abi: String, majors: List<Int>): String

    /** 上一条的下一步。 */
    val androidJavaNoPackageForMajorHint: String

    /** 下载这一层抛了异常。 */
    fun androidJavaDownloadFailedFor(major: Int, reason: String): String

    /** 上一条的下一步。 */
    val androidJavaDownloadFailedHint: String

    /** 下完了但 release 文件读不出主版本号。 */
    fun androidJavaReleaseUnreadable(path: String): String

    /** 上一条的下一步。 */
    val androidJavaReleaseUnreadableHint: String

    // ---- 安卓系统外壳的失败话术（docs/73 H3 第四十一批）----
    //
    // 这些句子以前写在 AndroidSystemShell 里。它是 class 不是 Composable，拿不到
    // CompositionLocal，所以由 ShellActions 的四个包装往下传（末位默认参只服务预览与测试）。
    // 桌面的 DesktopSystemShell 有自己一套（桌面能打开文件夹、能打开文件，话说得不一样），
    // 两边不共用。

    /** 安卓外壳 · 网址是空的。 */
    val androidShellNoUrl: String

    /** 安卓外壳 · 只放行 http / https，[url] 是那个被拦下的地址。 */
    fun androidShellSchemeBlocked(url: String): String

    /** 安卓外壳 · 上面那条的下一步。 */
    val androidShellSchemeHint: String

    /** 安卓外壳 · 设备上没有浏览器。 */
    val androidShellNoBrowser: String

    /** 安卓外壳 · 「手动把地址复制到浏览器里：」，[url] 是那个地址。 */
    fun androidShellCopyUrlHint(url: String): String

    /** 安卓外壳 · 调浏览器抛了别的异常，[reason] 是原文。 */
    fun androidShellBrowserFailed(reason: String): String

    /** 安卓外壳 · 没有剪贴板服务。 */
    val androidShellNoClipboard: String

    /** 安卓外壳 · 「手动选中那段文字再复制。」 */
    val androidShellSelectAndCopyHint: String

    /** 安卓外壳 · 往剪贴板写失败。 */
    val androidShellClipboardFailed: String

    /** 安卓外壳 · 安卓没有文件管理器可调，[what] 是动作名（见 SHELL_ACTION_*），[path] 是那个路径。 */
    fun androidShellNoFileManager(what: String, path: String): String

    /** 安卓外壳 · 「把路径复制出来，在手机的文件管理器里自己找。」 */
    val androidShellCopyPathHint: String

    /** 安卓外壳 · 复制成功后那句，[count] 是字符数。 */
    fun androidCopiedChars(count: Int): String

    // ---- 安装任务提示（手机端，docs/73 H3 第四十二批）----
    // 这些句子原来写死在 androidApp/InstallJobs.kt 的三个 object 里。三个 object 都拿不到
    // CompositionLocal，而提示一旦定进 state 就不再变，所以由 start 收一个末位 strings 参数。

    /** 取消但没说在取消什么的时候用，例如 Outcome.Cancelled 那一支。 */
    val androidInstallCancelledWord: String

    /** 「装 X 失败：why」；why 是上游给的原文，不翻译。 */
    fun androidInstallFailed(title: String, why: String): String

    /** 装好之后那条提示的标题。 */
    fun androidInstallDoneTitle(title: String): String

    /** 浮卡正文：「已放进 I，size」再接 extra。 */
    fun androidInstallDoneBody(instance: String, size: String, extra: String): String

    /** 页内那条 message：「已装进 I：X version（size）」再接 extra。 */
    fun androidInstallDoneMessage(
        instance: String,
        title: String,
        version: String,
        size: String,
        extra: String,
    ): String

    /** 取消安装那句；title 为空时退化成只说取消。 */
    fun androidInstallCancelNote(title: String): String

    /** 装完之后那句补充说明的开头；没有可说的就是一个句号。 */
    val androidInstallNothingExtra: String

    fun androidInstallNeedRequired(count: Int): String

    fun androidInstallNeedDeps(count: Int): String

    fun androidInstallBlocking(count: Int): String

    fun androidInstallOptional(count: Int): String

    fun androidInstallEmbedded(count: Int): String

    /** 批量装前置时那个任务的标题。 */
    val androidInstallDepsTitle: String

    /** 「装了 N 个：a、b。」 */
    fun androidInstallDepsInstalled(names: List<String>): String

    /** 「还有 N 个没装上：a（原因）；b（原因）」；列表为空时返回空串。 */
    fun androidInstallDepsFailedList(items: List<Pair<String, String>>): String

    /** 前置全部装上时补的那一句。 */
    val androidInstallDepsAllDone: String

    val androidInstallDepsDoneTitle: String

    val androidInstallDepsPartialTitle: String

    /** 「已装进 I 的 mods/：text」 */
    fun androidInstallDepsMessage(instance: String, text: String): String

    val androidInstallDepsCancelled: String

    fun androidInstallDepsFailed(why: String): String

    /** 光影 / 资源包装好时那条浮卡正文：「已放进 I，size。」 */
    fun androidPackInstallDoneBody(instance: String, size: String): String

    /** 「已装进 I：file（version，size）」 */
    fun androidPackInstallDoneMessage(instance: String, file: String, version: String, size: String): String

    /** 「正在准备 X 服务端（version）…」 */
    fun androidServerInstallPreparing(kind: String, version: String): String

    val androidServerInstallDoneTitle: String

    fun androidServerInstallFailed(reason: String): String

    // ---- 诊断页（手机端，docs/73 H3 第四十三批）----
    // 品牌名不在这里复制一份：中文取 Brand.NAME_ZH / PREVIEW_NAME_ZH，英文取对应的 _EN，
    // 所以这一族只暴露「按是否孵化版取哪一个」这一个入口，措辞的唯一真源仍在 Brand。
    fun androidDiagBrandName(preview: Boolean): String
    fun androidDiagExportHeadline(preview: Boolean): String
    val androidDiagIntro: String
    val androidDiagRedetect: String
    val androidDiagRunning: String
    val androidDiagProgress: String
    val androidDiagExportTime: String
    val androidDiagExportThread: String
    val androidDiagEmptyMessage: String
    val androidDiagSectionApp: String
    val androidDiagSectionSystem: String
    val androidDiagSectionStorage: String
    val androidDiagSectionMemory: String
    val androidDiagSectionNetwork: String
    val androidDiagSectionGraphics: String
    val androidDiagSectionLaunch: String
    val androidDiagSectionGameDirs: String
    val androidDiagYes: String
    val androidDiagNo: String
    val androidDiagGranted: String
    val androidDiagNotGranted: String
    val androidDiagEmpty: String
    val androidDiagNull: String
    val androidDiagLabelPackageInfo: String
    val androidDiagPackageInfoNull: String
    val androidDiagLabelBrand: String
    val androidDiagLabelChannel: String
    val androidDiagChannelPreview: String
    val androidDiagChannelStable: String
    val androidDiagLabelDataDir: String
    val androidDiagLabelVendorModel: String
    val androidDiagLabelDevice: String
    val androidDiagLabelAndroidVersion: String
    fun androidDiagAndroidVersionValue(release: String, sdk: Int): String
    val androidDiagLabelBuild: String
    val androidDiagLabelKernel: String
    val androidDiagLabelAbis: String
    val androidDiagLabelPrimaryAbi: String
    val androidDiagLabelCpuCores: String
    val androidDiagLabelLocale: String
    val androidDiagLabelScreen: String
    val androidDiagLabelAllFiles: String
    val androidDiagLabelStorageRoot: String
    val androidDiagLabelRootExists: String
    val androidDiagLabelRootReadable: String
    val androidDiagLabelRootWritable: String
    val androidDiagLabelTopCount: String
    val androidDiagListNull: String
    val androidDiagLabelTopTen: String
    val androidDiagLabelFreeSpace: String
    fun androidDiagFreeOfTotal(free: String, total: String): String
    val androidDiagLabelWriteProbe: String
    val androidDiagWriteProbeOk: String
    fun androidDiagWriteProbeMismatch(readBack: String): String
    val androidDiagLabelTotalMem: String
    val androidDiagLabelAvailMem: String
    val androidDiagLabelLowMem: String
    val androidDiagLowMemYes: String
    val androidDiagLabelLowMemThreshold: String
    val androidDiagLabelSystemMem: String
    val androidDiagLabelHeapMax: String
    val androidDiagLabelHeapAllocated: String
    val androidDiagLabelHeapFree: String
    val androidDiagLabelBigHeap: String
    val androidDiagLabelManifest: String
    val androidDiagExpect200: String
    val androidDiagLabelResources: String
    val androidDiagExpectResource: String
    fun androidDiagHttpLine(code: Int, elapsed: Long, bytes: Long, expectation: String): String
    fun androidDiagGiveUp(elapsed: Long): String
    val androidDiagLabelEglVersion: String
    val androidDiagEglNoDisplay: String
    fun androidDiagEglError(hex: String): String
    val androidDiagEglNoConfig: String
    fun androidDiagEglNoContext(hex: String): String
    val androidDiagLabelKeyExtensions: String
    val androidDiagNoExtension: String
    val androidDiagLabelExtensionCount: String
    val androidDiagLabelGraphicsError: String
    val androidDiagLabelMainAbi: String
    fun androidDiagUnknownAbi(supported: String): String
    val androidDiagLabelSystemVersion: String
    val androidDiagLabelJni: String
    val androidDiagJniLoaded: String
    fun androidDiagJniFailed(reason: String): String
    val androidDiagLabelWritableNative: String
    val androidDiagWritableNativeNote: String
    val androidDiagLabelRuntimes: String
    val androidDiagNoRuntime: String
    val androidDiagLabelUsableInstances: String
    fun androidDiagNoInstance(reason: String): String
    val androidDiagLabelLaunchPrep: String
    val androidDiagLaunchMissing: String
    val androidDiagLabelSelfCheckTarget: String
    val androidDiagPassed: String
    val androidDiagLabelArgCount: String
    val androidDiagLabelSelfCheckError: String
    val androidDiagLabelVerdict: String
    val androidDiagLabelDefaultGameRoot: String
    val androidDiagRootUnreadable: String
    val androidDiagListSeparator: String

    // ---- 手机端模组页（docs/73 H3 第四十四批）----
    //
    // 这一页与桌面 ui/ModsPage.kt 同源，能共用的句子都走 MOD_* / MODS_* 键；
    // 只在这里出现的（权限卡、手机窄框标签、「按这个顺序装」的措辞）另开一族。

    val androidModsPageHint: String
    val androidModsNoPermissionTitle: String
    val androidModsNoPermissionBody: String
    val androidModsGrant: String
    val androidModsGameDirLabel: String
    val androidModsScanning: String
    val androidModsCopying: String
    val androidModsLocalInstall: String
    val androidModsNoInstances: String
    val androidModsSearchLabel: String
    val androidModsGameVersionLabel: String
    val androidModsSearchResultsTitle: String
    val androidModsPickInstanceFirst: String
    val androidModsNoModsDir: String
    val androidModsNoJarsToCheck: String
    val androidModsNoConflicts: String
    val androidModsDisabledBadge: String
    val androidModsDisabledNote: String
    val androidModsDeleteTitle: String
    val androidModsDepsTitle: String
    val androidModsDepsIntro: String
    val androidModsLocalNoDepsHint: String
    val androidModsUpdateNeedVersion: String
    val androidModsLegacyNote: String
    fun androidModsPickFailed(picked: String, reason: String): String
    fun androidModsToggled(name: String, enabled: Boolean): String
    fun androidModsDeleted(name: String): String
    fun androidModsFileGone(name: String): String
    fun androidModsUpdateFailed(reason: String): String
    fun androidModsInstalledCount(total: Int, enabled: Int, disabled: Int): String
    fun androidModsDepsRequiredTitle(count: Int): String
    fun androidModsOptionalTitle(count: Int): String
    fun androidModsDepSuggestedBy(name: String): String
    fun androidModsDeleteBody(name: String): String
    fun androidModsDownloadCount(label: String): String

    // ---- 手机端光影与资源包页（docs/73 H3 第五十二批）----
    //
    // 与桌面 ui/PacksPage.kt 同源：三类包的标题、示例、已装计数、移动提示都走 PACKS_* 键；
    // 手机版说明比桌面短（不提「从 Modrinth 搜」，因为搜索框就在下面），另开三支。

    val androidPacksIntroShader: String
    val androidPacksIntroResource: String
    val androidPacksIntroDatapack: String
    val androidPacksNotGameDir: String
    val androidPacksSearchButton: String
    val androidPacksSearchErrorPrefix: String
    val androidPacksLowestPriority: String
    val androidPacksDeleteTitle: String
    val androidPacksFolderSuffix: String
    val androidPacksInstanceFallback: String
    fun androidPacksSearchLabel(kindLabel: String, example: String): String
    fun androidPacksInstallNeedInstance(dirName: String): String
    fun androidPacksPosition(position: Int, lowest: Boolean): String
    fun androidPacksSearchError(detail: String): String

    // ---- 安卓实例详情（docs/73 H3 第四十六批）----
    val androidDetailSharedDirNote: String
    val androidDetailCopyInstancePath: String
    val androidDetailCopyRootPath: String
    val androidDetailJavaNotSet: String
    val androidDetailJavaPathLabel: String
    val androidDetailJavaNoRuntimeNote: String
    val androidDetailJvmArgsLabel: String
    val androidDetailMemoryDesktopOnlyNote: String
    val androidDetailSavesHint: String
    val androidDetailOpenSaves: String
    val androidDetailDeleteCardTitle: String
    val androidDetailDeleteButton: String
    val androidDetailDeleteTitle: String
    val androidDetailDeleteSavesToo: String
    val androidDetailDeleteWarning: String
    fun androidDetailGameLine(gameVersion: String, loaderVersion: String?, registered: Boolean): String
    fun androidDetailMemoryMaxLabel(minMb: Int, maxMb: Int): String
    fun androidDetailMemoryFollowNote(memoryMb: Int): String
    fun androidDetailDiskTotal(size: String): String
    fun androidDetailDeleteNote(versionDir: String): String
    fun androidDetailFileCount(count: Int): String

    // ---- 实例设置话术（桌面与安卓共用，第四十六批从 core 挪过来）----
    val instanceBadMemory: String
    val instanceLocked: String
    fun instanceSavedLine(memoryMb: Int, jvmCount: Int, gameArgCount: Int): String


    val androidServerInstallCancelled: String

    // ---- 安卓启动页（docs/73 H3 第四十七批）----
    val androidLaunchHeaderNote: String
    val androidLaunchNoInstancesScanned: String
    val androidLaunchPickInstanceFirst: String
    fun androidLaunchNoJavaAbi(supported: List<String>): String
    val androidLaunchNeedRuntime: String
    fun androidLaunchIdentityFailed(stage: String, detail: String): String
    fun androidLaunchSelfCheckError(detail: String): String
    val androidLaunchSelfCheckFirst: String
    fun androidLaunchExtracted(count: Int, target: String, warnings: List<String>): String
    fun androidLaunchExtractFailed(detail: String): String
    val androidLaunchNothingToExport: String
    val androidLaunchWriteFailedPrefix: String

    fun androidLaunchWriteFailed(detail: String): String
    val androidLaunchWriteFailedNoLogDir: String
    fun androidLaunchArgsExportedTo(path: String): String
    val androidLaunchSelfCheckNotPassed: String
    fun androidLaunchLangAlready(lang: String): String
    fun androidLaunchLangWritten(lang: String): String
    fun androidLaunchLangFailed(lang: String, file: String): String
    fun androidLaunchStartThrew(detail: String): String
    val androidLaunchGameExited: String
    val androidLaunchNoInputStream: String
    fun androidLaunchWriteIntoFailed(detail: String): String
    fun androidLaunchLibraryCopied(target: String, bytes: Long): String
    fun androidLaunchCopyFailed(detail: String): String
    fun androidLaunchGfxCopied(count: Int, target: String): String
    val androidLaunchNoInstancesYet: String
    fun androidLaunchFoundInstances(count: Int): String
    val androidLaunchNoSelectableInstance: String
    fun androidLaunchInstanceLine(loader: String, version: String, requiredJava: Int): String
    val androidLaunchNoRuntimeInstalled: String
    val androidLaunchGfxTitle: String
    fun androidLaunchNoGfxAbi(supported: List<String>, catalog: List<String>): String
    val androidLaunchGfxUpstreamMissing: String
    val androidLaunchGfxReady: String
    fun androidLaunchGfxNeedDownload(size: String): String
    fun androidLaunchGfxTargetDir(dir: String): String
    val androidLaunchGfxInstallingAccessible: String
    val androidLaunchGfxCancel: String
    fun androidLaunchGfxDownload(size: String): String
    fun androidLaunchGfxManual(libraryName: String): String
    fun androidLaunchGfxRemoved(count: Int, dir: String): String
    val androidLaunchGfxRemove: String
    val androidLaunchExtractNatives: String
    val androidLaunchGfxNote: String
    val androidLaunchIdentityTitle: String
    val androidLaunchOfflineTitle: String
    val androidLaunchOfflineDetail: String
    val androidLaunchMsTitle: String
    val androidLaunchNoAccounts: String
    val androidLaunchNoSelfCheckIdentity: String
    fun androidLaunchUsingIdentity(label: String): String
    val androidLaunchIdentityChangedNote: String
    val androidLaunchSelfCheckRunning: String
    val androidLaunchSelfCheckButton: String
    val androidLaunchExportArgs: String
    val androidLaunchGameRunning: String
    val androidLaunchJniReady: String
    fun androidLaunchJniMissing(detail: String): String
    val androidLaunchSelfCheckOk: String
    val androidLaunchSelfCheckFailedTitle: String
    fun androidLaunchArgsTitle(count: Int): String
    fun androidLaunchArgsWrittenTo(path: String): String

    // ---- 安卓账号页（docs/73 H3 第八十七批）----

    /** 页头那句：登录之后启动游戏就用这个身份，账号文件与桌面端同一个。 */
    val androidAccountHeaderNote: String

    /** 第一张卡的名字：「当前身份」。 */
    val androidAccountCurrentTitle: String

    /** 那张卡下面那句：下一局用的就是这个身份。 */
    val androidAccountCurrentHint: String

    /** 「游戏目录」卡的说明：账号与设置都在这个目录下的 platypus/ 里。 */
    val androidAccountGameRootHint: String

    /** 目录输入框的标签。 */
    val androidAccountPathLabel: String

    /** 「重新读取」按钮。 */
    val androidAccountReload: String

    /** 「应用 ID」卡的标题（包里自带 ID 时显示的那张）。 */
    val androidAccountClientIdTitle: String

    /** 包里自带 ID 时那张卡的说明。 */
    val androidAccountPackagedIdHint: String

    /** 「第一步」那张卡的说明：为什么不内置一个通用 ID。 */
    val androidAccountIdStepHint: String

    /** 申请步骤那一整段（Azure 门户）。 */
    val androidAccountIdSteps: String

    /** 应用 ID 输入框的标签。 */
    val androidAccountClientIdLabel: String

    /** 「填回已保存的」按钮。 */
    val androidAccountRevertSaved: String

    /** 「第二步」那张卡的标题。 */
    val androidAccountLoginTitle: String

    /** 设备码流程的说明。 */
    val androidAccountLoginHint: String

    /** 短码上方那句，带冒号。 */
    val androidAccountEnterCode: String

    /** 「账号列表」卡的标题。 */
    val androidAccountListTitle: String

    /** 账号列表的说明：「启动时用这个」与移除各是什么意思。 */
    val androidAccountListHint: String

    /** 正在读账号时那一行。 */
    val androidAccountReading: String

    /** 一个账号都没有时的提示（手机上的离线用户名在「设置」页）。 */
    val androidAccountNoAccounts: String

    /** 「外置登录」卡的说明。 */
    val androidAccountExternalHint: String

    /** 认证服务器输入框的标签（手机上比桌面短两个字的那个）。 */
    val androidAccountServerLabel: String

    /** 外置登录的账号输入框标签（比桌面的「账号」多一句提示）。 */
    val androidAccountUserLabel: String

    /** 页尾那张小卡的标题：「账号文件」。 */
    val androidAccountFileTitle: String

    /** 「已改用离线模式。」—— 切换账号成功后的一种结果。 */
    val androidAccountSwitchedOffline: String

    /** 「启动游戏时会用这个账号。」—— 切换账号成功后的另一种结果。 */
    val androidAccountSwitchedTo: String

    /** 「应用 ID 已保存。」 */
    val androidAccountClientIdSaved: String

    /** 「切换失败：<原因>」 */
    fun androidAccountSwitchFailed(reason: String): String

    /** 「保存应用 ID 失败：<原因>」 */
    fun androidAccountClientIdSaveFailed(reason: String): String

    /** 「用的是这个包自己的应用注册（前 8 位 <前缀>…）。换成自己申请的那个……」 */
    fun androidAccountPackagedIdNote(prefix: String): String

    /** 「盘上现在是 <前缀>…」 */
    fun androidAccountSavedIdLine(prefix: String): String

    /** 「还剩 <秒> 秒」—— 设备码倒计时，手机上单独一行。 */
    fun androidAccountCodeRemaining(seconds: Int): String
    val androidLaunchNativeNote: String
    val androidLaunchSelected: String
    val androidLaunchSelect: String

    // ---- 实例页与关于页（docs/73 H3 第四十九批）----

    /** 浮卡标题：「没改动」。手机用浮卡说话，桌面用一行提示，两者形状不同。 */
    val androidInstanceNoticeNoChangeTitle: String

    /** 浮卡标题：「分组已保存」。 */
    val androidInstanceNoticeGroupSavedTitle: String

    /** 浮卡标题：「分组没存上」。 */
    val androidInstanceNoticeGroupFailedTitle: String

    /** 浮卡正文：「勾选的实例本来就分在这一组。」 */
    val androidInstanceNoticeUnchangedBody: String

    /** 实例页页头说明：扫哪个目录、扫出来的算什么。 */
    val androidInstanceHeaderNote: String

    /** 没拿到「所有文件访问权限」时的卡片标题。 */
    val androidInstanceNoFileAccessTitle: String

    /** 为什么安卓 11 起必须手动授权。 */
    val androidInstanceNoFileAccessBody: String

    /** 去系统设置授权。 */
    val androidInstanceGrantAction: String

    /** 还没扫过：先填目录再点扫描。 */
    val androidInstanceFillDirHint: String

    /** 填的目录里没有 versions/。 */
    val androidInstanceNotGameDir: String

    /** 认出了目录但没有可用版本。 */
    val androidInstanceNoVersions: String

    /** 搜索框标签。手机搜的是实例，桌面搜的是版本。 */
    val androidInstanceSearchLabel: String

    /** 批量分组按钮旁边那句说明。 */
    val androidInstanceBatchHint: String

    /** 关于页「怎么下载」的第一段。手机先提两端同页，桌面先提仓库只有源码。 */
    val androidAboutDownloadIntro: String

    /** 开源致谢的开场白。中文与英文各有一份原文，都在 core 的 Credits 里。 */
    val aboutCreditsIntro: String

    /** 浮卡标题：「有 <count> 个没存上」。 */
    fun androidInstanceNoticeSaveFailedTitle(count: Int): String

    /** 浮卡正文：「第一个报错：<firstError>。其余 <saved> 个已保存。」 */
    fun androidInstanceNoticePartialBody(firstError: String, saved: Int): String

    /** 浮卡正文：某条实例的分组没落盘，只在这一页生效。 */
    fun androidInstanceNoticeGroupNotSavedBody(name: String): String

    /** 「找到 <count> 个实例」。 */
    fun androidInstanceFound(count: Int): String

    /** 「共 <count> 个组」，搜索词生效时补一句只列搜到的。 */
    fun androidInstanceGroupCount(count: Int, filtered: Boolean): String

    /** 搜索一条都对不上。 */
    fun androidInstanceNoMatch(query: String): String

    /** 卡片上的组名，带「组」字前缀免得和版本名混在一起。 */
    fun androidInstanceGroupLine(group: String): String

    // ---- 安卓存档页（docs/73 H3 第八十九批）----

    /** 导入存档包时的忙碌文案。桌面上带文件名，手机上是固定的那一下。 */
    val androidSavesBusyImportPack: String

    /** 导入失败时 [io.github.huang404yan.platypus.core.contract.FailureReason] 的 stage。 */
    val androidSavesImportStage: String

    /** 系统没给出输入流。 */
    val androidSavesImportNoStream: String

    /** 上一条的下一步。 */
    val androidSavesImportNoStreamHint: String

    /** 手机上「打开目录」换成复制路径。 */
    val androidSavesCopySavesPath: String

    /** 备份目录同理。 */
    val androidSavesCopyBackupPath: String

    /** 导入卡的说明。 */
    val androidSavesImportHint: String

    /** 自动备份开关旁边的状态字。 */
    val androidSavesAutoBackupOn: String

    /** 三个值一起存的那个按钮。 */
    val androidSavesSavePolicy: String

    /** 手机把这三个格留在存档页，桌面在设置里；这句说明它们是一份数据。 */
    val androidSavesPolicySharedNote: String

    /** 关掉自动备份之后的回执。 */
    val androidSavesPolicyOff: String

    /** 存下三个值之后的回执。 */
    fun androidSavesPolicySaved(intervalHours: Int, keep: Int): String

    /** 页头那句「读写目标是 …」。手机多一个「备份在 <绝对路径>」。 */
    fun androidSavesScopeLine(dir: String, isolated: Boolean, backupDir: String): String

    /** 删除确认正文。手机写绝对路径，桌面写 platypus/saves-backup。 */
    fun androidSavesDeleteBody(name: String, dir: String, size: String): String
    // ---- 手机下载页（docs/73 H3 第五十一批）----

    /** 版本列表上方的过滤框。桌面那行叫「在版本列表里过滤」，手机只有一行宽，短一点。 */
    val androidDownloadSearchLabel: String

    /** 版本列表下面的勾选框。桌面是「只看稳定版」，手机默认只看正式版，开关方向相反。 */
    val androidDownloadShowSnapshots: String

    /** 清单还在拉时列表上方那句。 */
    val androidDownloadReadingManifestText: String

    /** 清单拉不回来时的标题。 */
    val androidDownloadReadManifestFailed: String

    /** 清单失败时下面那句原因猜测。 */
    val androidDownloadNetworkHint: String

    /** 右栏第一张卡的标题。桌面那句带「（会当作 .minecraft 用）」，手机屏幕窄，省掉。 */
    val androidDownloadTargetDir: String

    /** 目录输入框的标签。 */
    val androidDownloadGameDirLabel: String

    /** 已经有所有文件访问权限时按钮上的字。 */
    val androidDownloadGranted: String

    /** 还没有权限时按钮上的字。 */
    val androidDownloadGrantAction: String

    /** 没权限那张红卡的标题。 */
    val androidDownloadNoFileAccessTitle: String

    /** 没权限那张红卡的正文。 */
    val androidDownloadNoFileAccessBody: String

    /** 还没选版本时右栏那句。 */
    val androidDownloadPickVersionHint: String

    /** 选中版本后说明这一版要下什么。 */
    val androidDownloadNeedsFiles: String

    /** 按钮在任务跑着时的字。 */
    val androidDownloadInProgress: String

    /** 原版下载按钮的字。 */
    val androidDownloadVanilla: String

    /** 取消之后那个按钮。 */
    val androidDownloadClearNotice: String

    /** 加载器那一块的标题。 */
    val androidDownloadLoaderTitle: String

    /** 加载器那一块右边的说明：为什么只有三种。 */
    val androidDownloadLoaderNote: String

    /** 选原版时下面那句。 */
    val androidDownloadVanillaOnlyNote: String

    /** 加载器清单拉回来是空的时下面那句。 */
    val androidDownloadNoLoaderVersions: String

    /** 加载器版本留空时界面上显示的名字。 */
    val androidDownloadLatestStable: String

    /** 下载中那句「可以切走」。 */
    val androidDownloadDownloadHint: String

    /** 取消之后那句回执。 */
    val androidDownloadCancelled: String

    /** 装完原版、没叠加载器时的说明。 */
    val androidDownloadDoneVanillaNote: String

    /** 失败信息复制成功后的按钮字。 */
    val androidDownloadCopied: String

    /** 失败信息复制按钮平时的字。 */
    val androidDownloadCopyFailedInfo: String

    /** 复制出去那段文字里的「阶段：」行。 */
    val androidDownloadFailureDumpStage: String

    /** 复制出去那段文字里的「结果：」行首。 */
    val androidDownloadFailureDumpResult: String

    /** 复制出去那段文字里的「详情：」行首。 */
    val androidDownloadFailureDumpDetail: String

    /** 开始拉版本 json 时的阶段字。 */
    val androidDownloadFetchInfo: String

    /** 版本 json 写不进 versions/<id>/ 时的失败标题。 */
    val androidDownloadVersionJsonNotWritten: String

    /** 开始拉资源索引时的阶段字。 */
    val androidDownloadAssetIndexDownloading: String

    /** 规划出来一个文件都没有时的失败标题。 */
    val androidDownloadNoDownloadableFiles: String

    /** 准备阶段的进度条读屏文字。 */
    val androidDownloadPreparingAccessible: String

    /** 下载阶段的进度条读屏文字。 */
    val androidDownloadDownloadingAccessible: String

    /** 读清单阶段的进度条读屏文字。 */
    val androidDownloadReadingManifestAccessible: String

    /** 加载器装失败后那句「再点一次就行」。 */
    val androidDownloadLoaderRetryHint: String

    /** 「拉 X 版本清单失败：…。装的时候会退回最新稳定版。」 */
    fun androidDownloadLoaderFetchFailed(label: String, detail: String): String

    /** 「共 N 个版本，显示 M 个」——[shown] 是过滤之后看得见的。 */
    fun androidDownloadVersionCount(shown: Int, total: Int): String

    /** 加载器横向列表上面那句「共 N 个版本，当前 M」。 */
    fun androidDownloadLoaderCount(count: Int, current: String): String

    /** 「下载 X + Fabric」。 */
    fun androidDownloadWithLoader(version: String, label: String): String

    /** 「类型 X · 发布于 Y」。 */
    fun androidDownloadTypeAndDate(type: String, date: String): String

    /** 「读取 X 版本清单…」。 */
    fun androidDownloadReadingLoader(label: String): String

    /** 叠加载器时进度条的读屏文字。 */
    fun androidDownloadLoaderInstallingAccessible(label: String): String

    /** 「文件 3/9 · 1.2 MB / 5.0 MB · 24%」。 */
    fun androidDownloadProgressLine(
        files: Int,
        totalFiles: Int,
        doneSize: String,
        totalSize: String,
        percent: Int,
    ): String

    /** 「完成：N 个文件，S」。 */
    fun androidDownloadDone(files: Int, size: String): String

    /** 「已经叠上 X，它的版本目录是原版加一层加载器，「实例」页会自动扫成一条。」 */
    fun androidDownloadLoaderDone(label: String): String

    /** 叠加载器那一段的「装 X：Y」。 */
    fun androidDownloadLoaderLine(label: String, detail: String): String

    /** 开始叠加载器时的阶段字「准备安装 X」。 */
    fun androidDownloadPreparingLoader(name: String): String

    /** 「原版下好了，但 X 没装上：Y失败：Z」。 */
    fun androidDownloadLoaderFailedBody(label: String, step: String, detail: String): String

    /** 「装 X 时被取消」。 */
    fun androidDownloadLoaderCancelled(label: String): String

    /** 「资源索引下载失败（x.json）」。 */
    fun androidDownloadAssetIndexFailed(name: String): String

    /** 「HTTP 404（https://…）」。 */
    fun androidDownloadHttpError(code: Int, url: String): String

    /** 复制出去那段文字的抬头。品牌名仍取 [io.github.huang404yan.platypus.core.Brand]，不复制进键表。 */
    fun androidDownloadFailureDumpHeadline(preview: Boolean): String
    // ---- 手机端设置页（docs/73 H3 第五十三批）----

    /** 「存在游戏目录下的 platypus/settings.json，与桌面端同一个文件。」 */
    val androidSettingsIntro: String

    val androidSettingsBadMemory: String

    /** 存成功那行：路径 + 可选的「（注意：…）」。 */
    fun androidSettingsSavedTo(path: String, problem: String?): String

    val androidSettingsThemeTitle: String

    val androidSettingsThemeHint: String

    fun androidSettingsThemePicked(label: String): String

    val androidSettingsMotionTitle: String

    val androidSettingsMotionHint: String

    val androidSettingsMotionSwitch: String

    val androidSettingsMotionOn: String

    val androidSettingsMotionOff: String

    val androidSettingsMotionOnNotice: String

    val androidSettingsMotionOffNotice: String

    val androidSettingsMotionSaveFailed: String

    val androidSettingsUsernameTitle: String

    val androidSettingsUsernameHint: String

    val androidSettingsGameRootTitle: String

    val androidSettingsGameRootHint: String

    val androidSettingsRootExists: String

    val androidSettingsRootMissing: String

    /** 「新版默认放在 <path>：…」，路径由调用方给。 */
    fun androidSettingsRootNewDefault(target: String): String

    fun androidSettingsCopyingTo(name: String): String
    val androidSettingsCopying: String


    fun androidSettingsCopied(done: Int, size: String): String

    fun androidSettingsCopyDone(files: Int, size: String, skipped: Int): String

    fun androidSettingsCopyFailed(failed: Int, head: String): String
    /** 失败清单之间的分隔符：中文用全角分号，英文用逗号加空格。 */
    val androidSettingsListSeparator: String


    val androidSettingsCopyKeepNote: String

    val androidSettingsMemoryTitle: String

    val androidSettingsMemoryHint: String

    fun androidSettingsMemoryAutoNote(total: String, autoMb: Int, percent: Int): String

    val androidSettingsMemoryAutoValue: String

    val androidSettingsMemoryUnit: String

    /** 自动模式下那行「关掉上面那个开关才能手填。」+ 范围。 */
    fun androidSettingsMemoryRangeLocked(minMb: Int, maxMb: Int): String

    fun androidSettingsMemoryRange(minMb: Int, maxMb: Int): String

    val androidSettingsIsolationHint: String

    val androidSettingsIsolationOnNote: String

    val androidSettingsIsolationOffNote: String

    val androidSettingsLanguageHint: String

    fun androidSettingsLanguageFollowing(label: String, id: String): String

    fun androidSettingsLanguageFixed(label: String, id: String): String

    fun androidSettingsConnAutoValue(count: Int): String

    val androidSettingsConnAutoHint: String

    fun androidSettingsConnNowAuto(count: Int): String

    fun androidSettingsConnNow(count: Int): String

    fun androidSettingsConnHint(maxConnections: Int): String

    val androidSettingsFileWhere: String

    /** 手机服务端页的页头说明：手机只支持三种核心，与桌面那句不是同一段话。 */
    val androidServerSubtitle: String

    /** 版本号输入框下的示例字。 */
    val androidServerVersionPlaceholder: String

    /** 已登记服务端那一行右边：手机没有「打开目录」，改成复制路径。 */
    val androidServerCopyPath: String

    /** 装好之后那张卡：复制整个目录的路径。 */
    val androidServerCopyDir: String

    /** 去掉一条登记：手机上按钮只有两个字，桌面那句太长。 */
    val androidServerRemoveShort: String

    /** 上一条下面那句说明。 */
    val androidServerRemoveNote: String

    /** 手机上不开服，把目录拷走。 */
    val androidServerNoHostHint: String

    /** 拉版本清单失败：[detail] 是原始报错。 */
    fun androidServerManifestFailed(detail: String): String

    /** 还没填保存目录时的提示。 */
    val androidServerHintNoDir: String

    /** 装好之后那张卡的第一行：[name] 是脚本文件名。 */
    fun androidServerStartScriptLine(name: String): String

    /** 装好了但登记写不进去：[hint] 可能为空。 */
    fun androidServerRegistrySaveFailed(reason: String, hint: String?): String

    /** 删一条登记失败：[hint] 可能为空。 */
    fun androidServerForgetFailed(reason: String, hint: String?): String

    /** 安卓首次引导页：页头那句。 */
    val androidGuideTitle: String

    /** 三件事里第一件（Java）的标题。 */
    val androidGuideItemJava: String

    /** 三件事里第二件（图形后端）的标题。 */
    val androidGuideItemGraphics: String

    /** 三件事里第三件（检查更新）的标题。 */
    val androidGuideItemUpdate: String

    /** 一件都没准备好时页头下面那行。 */
    val androidGuideHeadlineFirstRun: String

    /** 三件都好了时页头下面那行。 */
    val androidGuideHeadlineAllReady: String

    /** 「还有 N 件没好：X。…」[names] 由实现按语种拼分隔符。 */
    fun androidGuideHeadlineRemaining(count: Int, names: List<String>): String

    /** 底部主按钮：三件都好了。 */
    val androidGuideStart: String

    /** 底部主按钮：还有没好的，仍能进。 */
    val androidGuideSkipIn: String

    /** 列表分隔符：中文「、」/ 英文 ", "。 */
    val androidGuideListSeparator: String

    /** 引导页的 Java 卡说明。 */
    val androidGuideJavaIntro: String

    /** Java 已经装好了。 */
    val androidGuideJavaReady: String

    /** 这台设备没有可用的运行时包。 */
    val androidGuideNoJavaPackage: String

    /** 下载中（Java 与图形库两处共用）。 */
    val androidGuideDownloading: String

    /** 「下载 X（约 Y）」。 */
    fun androidGuideDownload(label: String, size: String): String

    /** Java 进度条的读屏名。 */
    val androidGuideJavaInstallingAccessible: String

    /** 引导页的图形后端卡说明。 */
    val androidGuideGfxIntro: String

    /** 上游没有这个架构的包（按钮上的括号）。 */
    val androidGuideGfxUpstreamMissing: String

    /** 按钮上的「（约 Y）」。 */
    fun androidGuideGfxSize(size: String): String

    /** 这一套已经装好了。 */
    val androidGuideGfxReady: String

    /** 图形库装在哪。 */
    fun androidGuideGfxInstalledAt(dir: String): String

    /** 引导页的检查更新卡说明。 */
    val androidGuideUpdateIntro: String

    /** 正在查更新。 */
    val androidGuideChecking: String

    /** 查到有新版本。 */
    fun androidGuideUpdateAvailable(version: String): String

    /** 已经是最新的。 */
    fun androidGuideUpToDate(version: String): String

    /** 这次没查成。 */
    fun androidGuideCheckFailed(detail: String): String

    /** 这台设备的 CPU 架构不在支持列表里。 */
    fun androidGuideUnsupportedAbi(abis: List<String>): String

    /** 底部那句「没准备的也能先进去」。 */
    val androidGuideSkipNote: String

    /** 一张卡就绪时标题后挂的那个小字。 */
    val androidGuideReady: String

    /** 图形库进度条的读屏名。 */
    val androidGuideGfxInstallingAccessible: String

    /** 手机版「从别的启动器导入」：手机上只扫 .minecraft、minecraft、PojavLauncher，与桌面扫的不是同一批位置。 */
    val androidImportNoneFound: String

    /** 手机版扫到目录后的说明：手机端切过去之后要「一条条点进去改内存」，没有桌面那个「全部登记」按钮。 */
    val androidImportFoundNote: String

    /** 图形后端「渲染器（ABI）」这个标签的括号，按语种换全角半角。 */
    fun androidGfxBundleLabel(renderer: String, abi: String): String

    /** 图形后端开下时的那句提示。 */
    fun androidGfxDownloading(label: String, size: String): String

    /** 图形后端装好之后报一句装到哪了。 */
    fun androidGfxInstalled(label: String, dir: String): String

    /** 图形后端下完了但盘上的文件不齐：把缺的文件名逐个念出来。 */
    fun androidGfxIncomplete(label: String, files: List<String>): String

    /** 图形后端下载被取消。 */
    val androidGfxCancelled: String

    /** 图形后端下载抛异常。 */
    fun androidGfxFailed(label: String, detail: String): String

    /** 本地文件读不出内容（系统没给输入流）。 */
    val androidUriNoStream: String

    /** 把选中的文件复制进缓存失败。 */
    fun androidUriCopyFailed(detail: String): String

    /** 收藏星的读屏名（已收藏时说的是取消收藏）。 */
    val androidPinUnpin: String

    /** 收藏星的读屏名（未收藏时）。手机上说「排到最前面」，比桌面的「排到最前面」少一层括号。 */
    val androidPinPin: String

    /** JNI 层没编进安装包。 */
    fun androidJvmNoNativeLayer(detail: String): String

    /** 加载失败却拿不到异常原文时的兜底。 */
    val androidJvmUnknownReason: String

    /** 启动准备里读不出版本文件。 */
    val androidJvmPlanUnreadable: String

    /** 启动准备没通过时那一句；每个元素是「哪一项」与「为什么」。 */
    fun androidJvmPrepBlocked(items: List<Pair<String, String>>): String

    /** Java 运行时里找不到 libjvm.so。 */
    fun androidJvmNoLibjvm(dir: String): String

    /** 失败时把 native 侧的详情接在解释后面。 */
    fun androidJvmFailedWithDetail(headline: String, detail: String): String

    /** JNI 返回码 0：正常结束。 */
    val androidJvmExitOk: String

    /** JNI 返回码 -1：参数不全。 */
    val androidJvmArgs: String

    /** JNI 返回码 -2：dlopen 被系统挡住。 */
    val androidJvmDlopenBlocked: String

    /** JNI 返回码 -3：libjvm.so 里没有 JNI_CreateJavaVM。 */
    val androidJvmNoEntry: String

    /** JNI 返回码 -4：JNI_CreateJavaVM 失败。 */
    val androidJvmCreateFailed: String

    /** JNI 返回码 -5：classpath 里找不到主类。 */
    val androidJvmNoMainClass: String

    /** JNI 返回码 -6：主类上没有 main(String[])。 */
    val androidJvmNoMainMethod: String

    /** JNI 返回码 -7：游戏主类抛了异常。 */
    val androidJvmMainThrew: String

    /** JNI 返回码 -8：内存不够，参数表都拼不出来。 */
    val androidJvmNoMemory: String

    /** 其它返回码。 */
    fun androidJvmUnknownCode(code: Int): String

    // ---- 服务端安装的进度与失败话术（docs/73 H3 第五十九批）----
    //
    // 服务端安装这条链的 stage / message / hint 原来全是中文，界面把它们原样显示；
    // 这里按「步骤名 / 一句为什么 / 一句怎么办」拆开，带参数的做成方法。
    // stage 在服务端这条链上只被显示、不被界面反查（安装器那几条链才有 fromName），所以能跟着语言走。

    /** 服务端安装的九个步骤名。失败时进 FailureReason.stage，进度条也用它。 */
    val serverStepPrepareDir: String
    val serverStepResolveVersion: String
    val serverStepCheckFiles: String
    val serverStepDownloadServer: String
    val serverStepDownloadInstaller: String
    val serverStepRunInstaller: String
    val serverStepWriteEula: String
    val serverStepWriteScript: String
    val serverStepDone: String

    /** 兜底异常拿不到可用文本时顶上的那句。 */
    val serverFailUnknown: String

    /** 兜底异常的 hint：网络与上游数据类的意外都走这一句。 */
    val serverFailNetworkHint: String

    val serverFailEmptyVersion: String
    val serverFailEmptyVersionHint: String
    fun serverFailMakeDir(dir: String): String
    val serverFailMakeDirHint: String
    fun serverFailNoVanillaServer(id: String): String
    val serverFailNoVanillaServerHint: String
    fun serverFailEmptyServerUrl(id: String): String
    val serverFailEmptyServerUrlHint: String
    fun serverFailNotFill(kindLabel: String): String
    val serverFailNotFillHint: String
    fun serverFailNoBuild(kindLabel: String, gameVersion: String): String
    val serverFailNoBuildProxyHint: String
    val serverFailNoBuildHint: String

    /** 「Paper 服务端 sha256 对不上，坏文件已经删掉了：<地址>」——[algorithm] 传 sha256 或 md5。 */
    fun serverFailChecksum(kindLabel: String, algorithm: String, url: String): String
    val serverFailChecksumHint: String
    fun serverFailNoPurpurBuild(gameVersion: String): String
    val serverFailNoPurpurBuildHint: String
    fun serverFailNoLeavesBuild(gameVersion: String): String
    val serverFailNoLeavesBuildHint: String
    fun serverFailNoMohistBuild(gameVersion: String): String
    val serverFailNoMohistBuildHint: String

    /** 「Paper 1.20.1 没有构建 196，最新是 194。」——构建号是用户自己填的，得原样还回去。 */
    fun serverFailNoSuchBuild(kindLabel: String, gameVersion: String, wanted: String, latest: String): String
    val serverFailNoSuchBuildHint: String
    val serverFailFabricInstallerList: String
    val serverFailFabricInstallerListHint: String
    fun serverFailNeedJava(kindLabel: String): String
    val serverFailNeedJavaHint: String
    fun serverFailInstallerExit(kindLabel: String, exitCode: Int, logPath: String): String
    val serverFailInstallerExitHint: String
    fun serverFailInstallerNoOutput(logPath: String): String
    val serverFailInstallerNoOutputHint: String

    /** 「下载服务端失败：<原因>」——[step] 是步骤名，[reason] 是下载器给的那一句。 */
    fun serverFailDownload(step: String, reason: String): String
    val serverFailDownloadHint: String

    fun serverProgressPrepare(dir: String): String
    fun serverProgressQueryVersionMeta(id: String): String
    fun serverProgressAlreadyPresent(jarName: String): String
    fun serverProgressDownloading(name: String): String
    fun serverProgressQueryBuilds(kindLabel: String, gameVersion: String): String
    fun serverProgressQueryFabricLoaders(gameVersion: String): String
    val serverProgressQueryInstallerVersions: String
    fun serverProgressDownloadFabricServer(loaderVersion: String): String
    fun serverProgressQueryLoaderVersions(kindLabel: String): String
    fun serverProgressRunningInstaller(kindLabel: String, logName: String): String
    fun serverProgressInstallerLine(summary: String): String
    val serverProgressEula: String
    val serverProgressStartScript: String
    val serverProgressDone: String

    /** 「Fabric 0.16.14 服务端已就绪（1.20.1）。」 */
    fun serverNoteFabricReady(loaderVersion: String, gameVersion: String): String

    /** 「Quilt 0.20 已就绪（1.20.1）；开服脚本是安装器生成的 run.bat.」 */
    fun serverNoteInstallerScript(kindLabel: String, buildLabel: String, gameVersion: String, scriptName: String): String

    // ---- 空列表引导卡（docs/73 H3 第五十八批）----

    /** 空列表引导卡 · 搜/滤空了，标题里要把用户打的那个词原样还回去。 */
    fun guideFilteredTitle(query: String): String

    /** 空列表引导卡 · 实例页：目录里其实有几个版本，只是被搜索词筛掉了。 */
    fun guideFilteredDetailInstance(total: Int): String

    /** 空列表引导卡 · 下载页：清单里有几个版本，只是被过滤框筛掉了。 */
    fun guideFilteredDetailDownload(total: Int): String

    /** 空列表引导卡 · 实例页：第一步「清空搜索框，看全部 N 个」。 */
    fun guideFilteredStepInstance(total: Int): String

    /** 空列表引导卡 · 下载页：第一步「清空过滤框，看全部 N 个」。 */
    fun guideFilteredStepDownload(total: Int): String

    // ---- 存档备份与自动备份的进度与失败话术（docs/73 H3 第六十批）----

    /** 存档备份 · [FailureReason.stage] 的取值。 */
    val savesStageBackup: String

    /** 存档还原 · [FailureReason.stage] 的取值。 */
    val savesStageRestore: String

    /** 存档删除 · [FailureReason.stage] 的取值。 */
    val savesStageDelete: String

    /** 扫描时某个世界目录读不出来，[name] 是世界名，[detail] 是底层报错。 */
    fun savesWarnUnreadable(name: String, detail: String): String

    /** 备份 · 这个世界的目录里一个文件都没有，[dir] 是目录。 */
    fun savesFailNoFiles(dir: String): String

    /** 备份 · 上面那句的建议。 */
    val savesFailNoFilesHint: String

    /** 备份 · 文件数超过单次上限，[count] 是文件数，[max] 是上限。 */
    fun savesFailTooManyFiles(count: Int, max: Int): String

    /** 备份 · 上面那句的建议。 */
    val savesFailTooManyFilesHint: String

    /** 备份 · 建不出备份目录，[detail] 是底层报错。 */
    fun savesFailNoBackupDir(detail: String): String

    /** 备份与还原共用 · 「这个路径能不能写」那句建议。 */
    val savesFailCannotWriteHint: String

    /** 备份 · 建不出备份文件，[path] 是临时文件路径。 */
    fun savesErrNoBackupFile(path: String): String

    /** 备份 · 写备份文件失败，[detail] 是底层报错。 */
    fun savesFailWriteBackup(detail: String): String

    /** 备份 · 上面那句的建议。 */
    val savesFailWriteBackupHint: String

    /** 还原 · 找不到这个备份文件，[path] 是文件路径。 */
    fun savesFailNoBackupFile(path: String): String

    /** 还原 · 上面那句的建议。 */
    val savesFailNoBackupFileHint: String

    /** 还原 · 建不出存档目录，[detail] 是底层报错。 */
    fun savesFailNoSavesDir(detail: String): String

    /** 还原 · 不知道该还原成哪个世界名。 */
    val savesFailNoWorldName: String

    /** 还原 · 上面那句的建议。 */
    val savesFailNoWorldNameHint: String

    /** 还原 · 世界名里有不能用在目录名里的字符，[name] 是那个名字。 */
    fun savesFailBadWorldName(name: String): String

    /** 还原 · 上面那句的建议。 */
    val savesFailBadWorldNameHint: String

    /** 还原 · 存档目录里已经有同名的世界，[name] 是那个名字。 */
    fun savesFailWorldExists(name: String): String

    /** 还原 · 上面那句的建议。 */
    val savesFailWorldExistsHint: String

    /** 还原 · 这个文件不是 zip，或者正被别的程序占着。 */
    val savesErrNotZip: String

    /** 还原 · 这个 zip 打不开，[detail] 是底层报错。 */
    fun savesFailZipUnreadable(detail: String): String

    /** 还原 · 上面那句的建议。 */
    val savesFailZipUnreadableHint: String

    /** 还原 · 这个 zip 是空的。 */
    val savesFailZipEmpty: String

    /** 还原 · 上面那句的建议。 */
    val savesFailZipEmptyHint: String

    /** 还原 · 旧的同名目录搬不开，[name] 是世界名。 */
    fun savesErrOldBusy(name: String): String

    /** 还原 · 新的同名目录放不进去，[name] 是世界名。 */
    fun savesErrNewNotPlaced(name: String): String

    /** 还原 · 放不进存档目录，[path] 是目标路径。 */
    fun savesErrNotPlaced(path: String): String

    /** 还原 · 还原失败，[detail] 是底层报错。 */
    fun savesFailRestore(detail: String): String

    /** 还原 · 上面那句的建议。 */
    val savesFailRestoreHint: String

    /** 删除 · 删不干净，[dir] 是世界目录。 */
    fun savesFailDeleteDirty(dir: String): String

    /** 删除 · 上面那句的建议。 */
    val savesFailDeleteDirtyHint: String

    /** 自动备份 · 汇总里「备份了几个世界」，[count] 是世界数。 */
    fun savesAutoBackedUp(count: Int): String

    /** 自动备份 · 汇总里「清理了几份旧备份」，[count] 是份数。 */
    fun savesAutoRemoved(count: Int): String

    /** 自动备份 · 汇总里「几个备份失败」，[count] 是失败数。 */
    fun savesAutoFailed(count: Int): String

    /** 自动备份 · 汇总里三段之间的分隔符。 */
    val savesAutoSummarySeparator: String

    /** 自动备份那句话的句末标点。 */
    val savesAutoSummaryEnd: String

    /** 自动备份 · 某个世界备到一半被取消。 */
    val savesAutoCancelled: String

    // ---- 整实例备份与还原的进度与失败话术（docs/73 H3 第六十批）----

    /** 整实例备份 · [FailureReason.stage] 的取值。 */
    val instanceStageBackup: String

    /** 整实例还原 · [FailureReason.stage] 的取值。 */
    val instanceStageRestore: String

    /** 备份 · 实例的版本目录不存在，[dir] 是路径。 */
    fun instanceFailNoVersionDir(dir: String): String

    /** 备份 · 上面那句的建议。 */
    val instanceFailNoVersionDirHint: String

    /** 备份 · 版本目录里一个文件都没有，[dir] 是路径。 */
    fun instanceFailNoFiles(dir: String): String

    /** 备份 · 上面那句的建议。 */
    val instanceFailNoFilesHint: String

    /** 备份 · 文件数到上限，[count] 是文件数，[max] 是上限。 */
    fun instanceFailTooManyFiles(count: Int, max: Int): String

    /** 备份 · 上面那句的建议。 */
    val instanceFailTooManyFilesHint: String

    /** 备份 · 建不出临时文件，[path] 是路径。 */
    fun instanceErrNoBackupFile(path: String): String

    /** 备份 · 某个文件读不出来，[name] 是文件名。 */
    fun instanceErrUnreadable(name: String): String

    /** 备份 · 写包失败，[detail] 是底层报错。 */
    fun instanceFailWriteBackup(detail: String): String

    /** 备份 · 上面那句的建议。 */
    val instanceFailWriteBackupHint: String

    /** 还原 · 找不到备份文件，[path] 是路径。 */
    fun instanceFailNoBackupFile(path: String): String

    /** 还原 · 上面那句的建议。 */
    val instanceFailNoBackupFileHint: String

    /** 还原 · 包里的格式标记对不上，[format] 是包里写的那个值。 */
    fun instanceFailNotInstance(format: String): String

    /** 还原 · 上面那句的建议，[manifestName] 是元信息文件名。 */
    fun instanceFailNotInstanceHint(manifestName: String): String

    /** 还原 · 包是更新版本打的，[version] 是包里的格式版本。 */
    fun instanceFailNewerFormat(version: Int): String

    /** 还原 · 上面那句的建议。 */
    val instanceFailNewerFormatHint: String

    /** 还原 · 包里一个文件都没有。 */
    val instanceFailZipEmpty: String

    /** 还原 · 上面那句的建议。 */
    val instanceFailZipEmptyHint: String

    /** 还原 · 建不出实例目录，[detail] 是底层报错。 */
    fun instanceFailNoInstanceDir(detail: String): String

    /** 还原 · 上面那句的建议。 */
    val instanceFailNoInstanceDirHint: String

    /** 还原 · 解包失败，[detail] 是底层报错。 */
    fun instanceFailRestore(detail: String): String

    /** 还原 · 上面那句的建议。 */
    val instanceFailRestoreHint: String

    /** 还原 · 包里的元信息读不懂，[detail] 是底层报错。 */
    fun instanceFailManifestUnreadable(detail: String): String

    /** 还原 · 包里没有元信息文件，[manifestName] 是那个文件名。 */
    fun instanceFailMissingManifest(manifestName: String): String

    /** 还原 · 上面那句的建议。 */
    val instanceFailManifestUnreadableHint: String


    // ---- 改世界设置与账号失败的处置建议（docs/73 H3 第六十一批）----

    /** 改世界设置失败时的阶段名。 */
    val savesEditStageWrite: String

    /** 什么都没改就点了保存。 */
    val savesEditNothing: String

    /** 上面那句的建议。 */
    val savesEditNothingHint: String

    /** 游戏模式越界，[allowed] 是允许的取值、[got] 是收到的。 */
    fun savesEditBadGameType(allowed: String, got: Int): String

    /** 难度越界，[allowed] 是允许的取值、[got] 是收到的。 */
    fun savesEditBadDifficulty(allowed: String, got: Int): String

    /** 参数越界时的建议：这是启动器自己算错。 */
    val savesEditLauncherBugHint: String

    /** 读不出 level.dat，[path] 是那个文件的路径。 */
    fun savesEditReadFailed(path: String): String

    /** 上面那句的建议。 */
    val savesEditReadFailedHint: String

    /** level.dat 里没有 Data 这一层。 */
    val savesEditNoData: String

    /** 上面那句的建议。 */
    val savesEditNoDataHint: String

    /** 写出来的文件自己读不回来。 */
    val savesEditSelfUnreadable: String

    /** 上面那句的建议。 */
    val savesEditSelfUnreadableHint: String

    /** 留原文件备份失败，[detail] 是底层报错。 */
    fun savesEditKeepBackupFailed(detail: String): String

    /** 上面那句的建议。 */
    val savesEditKeepBackupFailedHint: String

    /** 写不进 level.dat，[detail] 是底层报错。 */
    fun savesEditWriteFailed(detail: String): String

    /** 上面那句的建议，[backupName] 是那份备份的文件名。 */
    fun savesEditWriteFailedHint(backupName: String): String

    /** 账号登录失败 · 网络不通：重登没用。 */
    val authAdviceNetwork: String

    /** 账号登录失败 · 凭据失效：重登能修好。 */
    val authAdviceCredentialExpired: String

    /** 账号登录失败 · 这次登录超时。 */
    val authAdviceLoginTimeout: String

    /** 账号登录失败 · 应用 ID 配置不对。 */
    val authAdviceClientConfig: String

    /** 账号登录失败 · 名下没有 Minecraft。 */
    val authAdviceNotOwned: String

    /** 账号登录失败 · 账号被封禁。 */
    val authAdviceBanned: String

    /** 账号登录失败 · 没注册过 Xbox。 */
    val authAdviceNoXbox: String

    /** 账号登录失败 · 所在地区不支持 Xbox Live。 */
    val authAdviceRegion: String

    /** 账号登录失败 · 未成年账号需要家长同意。 */
    val authAdviceMinor: String

    /** 账号登录失败 · 请求太频繁。 */
    val authAdviceTooFrequent: String

    /** 账号登录失败 · 没认出原因。 */
    val authAdviceUnknown: String

    // ---- 加载器版本预检与 RCON 通道的话术（docs/73 H3 第六十二批）----

    /** 加载器预检 · 这个游戏版本用不了 Fabric。 */
    val preflightFabricTitle: String

    /** 加载器预检 · Fabric 支持的最老版本。 */
    fun preflightFabricReason(minGame: String, gameVersion: String): String

    /** 加载器预检 · 改用 Legacy Fabric。 */
    fun preflightFabricAdvice(minGame: String): String

    /** 加载器预检 · 这个游戏版本用不了 Legacy Fabric。 */
    val preflightLegacyTitle: String

    /** 加载器预检 · Legacy Fabric 只到某个版本。 */
    fun preflightLegacyReason(maxGame: String, minGame: String, gameVersion: String): String

    /** 加载器预检 · 改用 Fabric。 */
    val preflightLegacyAdvice: String

    /** 加载器预检 · 这个游戏版本用不了 Quilt。 */
    val preflightQuiltTitle: String

    /** 加载器预检 · Quilt 支持的最老版本。 */
    fun preflightQuiltReason(minGame: String, gameVersion: String): String

    /** 加载器预检 · 1.14 到 1.14.3 用 Fabric。 */
    val preflightQuiltAdvice: String

    /** 加载器预检 · 这个游戏版本用不了 NeoForge。 */
    val preflightNeoForgeTitle: String

    /** 加载器预检 · NeoForge 从哪个版本分家。 */
    fun preflightNeoForgeReason(minGame: String, gameVersion: String): String

    /** 加载器预检 · 1.20.1 及更老改用 Forge。 */
    val preflightNeoForgeAdvice: String

    /** RCON 设置 · 没开。 */
    val rconSettingsDisabled: String

    /** RCON 设置 · 没设密码。 */
    val rconSettingsNoPassword: String

    /** RCON 设置 · 端口不合法。 */
    fun rconSettingsBadPort(port: Int): String

    /** RCON 连接 · 连不上。 */
    fun rconConnectFailed(host: String, port: Int, reason: String): String

    /** RCON 连接 · 登录时断了。 */
    fun rconLoginBroken(reason: String): String

    /** RCON 连接 · 密码不对。 */
    val rconWrongPassword: String

    /** RCON 连接 · 登录回执不是认证包。 */
    fun rconNotAuthReply(type: Int): String

    /** RCON 连接 · 还没连上就发命令。 */
    val rconNotConnected: String

    /** RCON 命令 · 等回执超时。 */
    fun rconReplyTimeout(millis: Int): String

    /** RCON 命令 · 发命令时断了。 */
    fun rconCommandBroken(reason: String): String

    /** RCON 命令 · 回执类型不对。 */
    fun rconUnexpectedPacket(type: Int): String

    /** RCON 命令 · 正文超长。 */
    fun rconPayloadTooLarge(bytes: Int, max: Int): String

    /** RCON 读包 · 长度不对。 */
    fun rconBadLength(length: Int): String

    /** RCON 读包 · 对端关了连接。 */
    val rconPeerClosed: String

    /** RCON 读包 · 包读到一半对端关了。 */
    val rconPeerClosedHalf: String

    /** RCON 读包 · 包没读完对端就关了。 */
    val rconPeerClosedPartial: String

    /** RCON 读包 · 把异常翻成一句原因：连接超时。 */
    val rconReasonTimeout: String

    /** RCON 读包 · 把异常翻成一句原因：网络错误。 */
    val rconReasonNetwork: String

    // ---- 设置的导出与导入（docs/73 H3 第六十三批）----

    /** 导出设置失败时的步骤名。 */
    val settingsStageExport: String

    /** 导入设置失败时的步骤名。 */
    val settingsStageImport: String

    /** 能跨机器带走的设置项：字段名 → 给人看的名字。 */
    fun settingsPortableName(field: String): String

    /** 文件里有、但刻意没导的项：字段名 → 为什么不导。 */
    fun settingsExcludedReason(field: String): String

    /** 导入：文件是空的。 */
    val settingsFailEmpty: String

    /** 导入：空文件的建议。 */
    val settingsFailEmptyHint: String

    /** 导入：不是合法 JSON。 */
    fun settingsFailBadJson(detail: String): String

    /** 导入：坏 JSON 的建议。 */
    val settingsFailBadJsonHint: String

    /** 导入：顶层不是对象。 */
    val settingsFailNotObject: String

    /** 导入：顶层不是对象的建议。 */
    val settingsFailNotObjectHint: String

    /** 导入：字段类型不对读不出来。 */
    fun settingsFailUnreadable(detail: String): String

    /** 导入：读不出来的建议。 */
    val settingsFailUnreadableHint: String

    /** 导入：不是本启动器的文件。 */
    fun settingsFailForeignFormat(format: String): String

    /** 导入：不是本启动器文件的建议。 */
    fun settingsFailForeignFormatHint(expected: String): String

    /** 导出：建不出保存目录。 */
    fun settingsFailNoDir(path: String): String

    /** 导出：建不出目录的建议。 */
    val settingsFailNoDirHint: String

    /** 导出：写不进文件。 */
    fun settingsFailWrite(path: String, detail: String): String

    /** 导出：写不进文件的建议。 */
    val settingsFailWriteHint: String

    /** 导入：找不到文件。 */
    fun settingsFailMissing(path: String): String

    /** 导入：找不到文件的建议。 */
    val settingsFailMissingHint: String

    /** 导入：读不出文件。 */
    fun settingsFailRead(path: String, detail: String): String

    /** 导入：读不出文件的建议。 */
    val settingsFailReadHint: String

    // ---- 微软登录的话术（docs/73 H3 第六十四批）----

    /** 校验 Client ID：一个都没填。 */
    val authClientIdMissing: String

    /** 校验 Client ID：形状不对。 */
    val authClientIdBadShape: String

    /** 解析响应时用来指代是哪个接口的回应。 */
    val authWhatDeviceCode: String
    val authWhatTokens: String
    val authWhatXbl: String
    val authWhatXsts: String
    val authWhatMcLogin: String
    val authWhatProfile: String
    val authWhatEntitlements: String

    /** 响应不是 JSON。[what] 取上面那组，[head] 是前 120 个字。 */
    fun authParseNotJson(what: String, head: String): String

    val authNoDeviceCode: String
    val authNoUserCode: String
    val authNoAccessToken: String
    val authXblNoToken: String
    val authXstsNoToken: String
    val authXstsNoUhs: String
    val authMcNoAccessToken: String
    val authProfileNoId: String
    val authProfileNoName: String

    val authOauthDeclined: String
    val authOauthExpired: String
    val authOauthBadCode: String
    val authOauthRevoked: String
    val authOauthClientRejected: String
    val authOauthSlowDown: String
    fun authOauthUnknown(code: String): String

    val authXstsBanned: String
    val authXstsNoXbox: String
    val authXstsRegion: String
    val authXstsChild: String
    fun authXstsUnknown(xerr: Long): String

    val authMcSuspended: String
    val authMc401: String
    val authMc403: String
    val authMc429: String
    val authMc503: String
    fun authMcFailed(status: Int): String

    fun authDeviceCodeTimeout(seconds: Int): String
    fun authTokenHttpError(status: Int): String
    val authNotOwned: String
    fun authNetwork(reason: String): String
    val authCancelled: String
    fun authServerHttpError(status: Int, head: String): String

    val authStageStore: String
    fun authStoreFailed(detail: String): String
    val authStoreFailedHint: String
    // ---- 外置登录与账号装配的话术（docs/73 H3 第六十五批）----

    /** 离线会话的短标签：「离线（X）」。 */
    fun accountOfflineLabel(name: String): String

    /** 外置登录会话的短标签：「外置登录 · X」。 */
    fun accountYggdrasilLabel(name: String): String

    /** 正版会话的短标签：「正版 · X」。 */
    fun accountMicrosoftLabel(name: String): String

    /** 外置登录：正在确认认证服务器。 */
    val yggStageConfirmServer: String

    /** 外置登录：正在登录（服务端没报名字）。 */
    val yggStageLogin: String

    /** 外置登录：正在登录某个服。 */
    fun yggStageLoginTo(serverName: String): String

    /** 外置登录：登录成功。 */
    val yggStageLoginDone: String

    /** 外置登录：authlib-injector 已挂上。 */
    val yggStageMounted: String

    /** 这条记录不是外置登录账号。 */
    val yggErrNotYggdrasil: String

    /** 外置登录记录没有服务器地址。 */
    val yggErrNoServer: String

    /** 拼不出 authlib-injector 的启动参数。 */
    fun yggErrNoArgs(root: String): String

    /** 用户名没填。 */
    val yggErrNeedUsername: String

    /** 密码没填。 */
    val yggErrNeedPassword: String

    /** 登录成功但没给 accessToken。 */
    val yggEmptyTokenLogin: String

    /** 续期成功但没给 accessToken。 */
    val yggEmptyTokenRefresh: String

    /** 没给 accessToken（通用兜底）。 */
    val yggEmptyTokenDefault: String

    /** 没有可以续期的令牌。 */
    val yggErrNoRefreshToken: String

    /** 令牌失效，让用户重新输密码。 */
    val yggErrTokenExpired: String

    /** 连不上认证服务器。 */
    fun yggErrNetwork(detail: String): String

    /** 请求被取消。 */
    val yggCancelled: String

    /** 响应不是 JSON。 */
    fun yggErrNotJson(head: String): String

    /** 登录成功但服务端没有角色。 */
    val yggErrNoProfile: String

    /** 要填认证服务器地址。 */
    val yggErrNeedAddress: String

    /** 地址要以 http 开头。 */
    val yggErrNeedScheme: String

    /** 地址里看不出域名。 */
    fun yggErrNoHost(host: String): String

    /** 读认证服务器信息。 */
    val yggActionMetadata: String

    /** 续期登录状态。 */
    val yggActionRefresh: String

    /** 校验登录状态。 */
    val yggActionValidate: String

    /** 作废登录状态。 */
    val yggActionInvalidate: String

    /** 服务端自己那句说明的附注。 */
    fun yggServerDetail(detail: String): String

    /** 登录失败：400。 */
    fun yggLoginRejected(detail: String): String

    /** 登录失败：401/403。 */
    fun yggLoginAuth(detail: String): String

    /** 登录失败：404。 */
    val yggLoginNoService: String

    /** 登录失败：429。 */
    val yggLoginTooFast: String

    /** 登录失败：5xx。 */
    fun yggLoginServerError(status: Int): String

    /** 登录失败：其它。 */
    fun yggLoginOther(status: Int, detail: String): String

    /** 其它接口失败：401/403。 */
    fun yggStatusAuth(action: String, status: Int, detail: String): String

    /** 其它接口失败：404。 */
    fun yggStatusNoService(action: String): String

    /** 其它接口失败：429。 */
    fun yggStatusTooFast(action: String): String

    /** 其它接口失败：5xx。 */
    fun yggStatusServerError(action: String, status: Int): String

    /** 其它接口失败：其它。 */
    fun yggStatusOther(action: String, status: Int, detail: String): String


    // ---- 首次启动引导的文案（docs/73 H3 第六十五批）----

    /** 包里没内置微软应用 ID 时补的那句话。 */
    val firstRunIdGap: String

    /** 弹窗标题：选中的正版账号没有持有记录。 */
    val firstRunTitleNotOwned: String

    /** 弹窗标题：正式版还没登录正版账号。 */
    val firstRunTitleNeedSignIn: String

    /** 弹窗标题：欢迎语。[preview] 为真时用孵化版的名字。 */
    fun firstRunTitleWelcome(preview: Boolean): String

    /** 正文：这个微软账号没有 Minecraft 的持有记录。 */
    val firstRunBodyNotOwned: String

    /** 正文：正式版要求正版账号，[gap] 是缺应用 ID 时补的那句（不缺就是空串）。 */
    fun firstRunBodyNeedSignIn(gap: String): String

    /** 正文：孵化版里那一份要求正版账号的包。 */
    fun firstRunBodyFormalPreview(gap: String): String

    /** 正文：开源空壳包缺服务地址。 */
    val firstRunBodyShell: String

    /** 正文：带完整服务端的孵化版。 */
    val firstRunBodyPreview: String

    /** 主按钮：已经够进游戏，收掉弹窗。 */
    val firstRunPrimaryStart: String

    /** 主按钮：去登录。 */
    val firstRunPrimarySignIn: String

    /** 主按钮：知道了。 */
    val firstRunPrimaryOk: String

    /** 次按钮：空壳包指向设置页。 */
    val firstRunSecondaryLater: String

    /** 次按钮：先随便看看。 */

    // ---- 启动日志归因与崩溃报告建议（docs/73 H3 第八十一批）----
    /** 启动日志 · 找不到主类。 */
    val launchRuleMainClass: String
    /** 启动日志 · Java 版本太低。 */
    val launchRuleJavaTooOld: String
    /** 启动日志 · 内存不足。 */
    val launchRuleOutOfMemory: String
    /** 启动日志 · 模组冲突或缺前置。 */
    val launchRuleModConflict: String
    /** 启动日志 · 模组文件损坏。 */
    val launchRuleBrokenMod: String
    /** 启动日志 · 加载器库文件不完整。 */
    val launchRuleLoaderLibraries: String
    /** 启动日志 · 缺少原生库。 */
    val launchRuleNatives: String
    /** 启动日志 · 模块开放参数没生效。 */
    val launchRuleJavaModules: String
    /** 启动日志 · 登录凭据无效。 */
    val launchRuleCredentials: String
    /** 启动日志 · 图形驱动异常。 */
    val launchRuleGraphicsDriver: String
    /** 启动日志 · 进过主菜单之后的非零退出码。 */
    fun launchExitedAfterMenu(code: Int): String
    /** 启动日志 · 没命中已知原因的兜底句。 */
    fun launchExitedUnknown(code: Int): String

    /** 崩溃报告 · 渲染界面时崩了。 */
    val crashDescRenderingScreen: String
    /** 崩溃报告 · 渲染世界时崩了。 */
    val crashDescRenderingLevel: String
    /** 崩溃报告 · 渲染实体时崩了。 */
    val crashDescRenderingEntity: String
    /** 崩溃报告 · 渲染粒子时崩了。 */
    val crashDescRenderingParticle: String
    /** 崩溃报告 · 方块实体每帧更新抛异常。 */
    val crashDescTickingBlockEntity: String
    /** 崩溃报告 · 处理网络包抛异常。 */
    val crashDescTickingConnection: String
    /** 崩溃报告 · 读取实体存档数据崩了。 */
    val crashDescEntityNbt: String
    /** 崩溃报告 · 服务端主循环抛异常。 */
    val crashDescServerTick: String
    /** 崩溃报告 · 初始化阶段崩了。 */
    val crashDescInitializing: String
    /** 崩溃报告 · 一条线索都对不上时的兜底。 */
    val crashAdviceFallback: String

    /** 多人列表 · 读不了文件。 */
    fun serverListReadFailed(file: String, reason: String): String
    /** 多人列表 · 读不了时的提示。 */
    val serverListReadFailedHint: String
    /** 多人列表 · 文件不是能读的 servers.dat。 */
    fun serverListNotReadable(file: String): String
    /** 多人列表 · 文件读不动时的提示。 */
    val serverListNotReadableHint: String
    /** 多人列表 · 游戏目录不在。 */
    fun serverListGameDirMissing(dir: String): String
    /** 多人列表 · 游戏目录不在时的提示。 */
    val serverListGameDirMissingHint: String
    /** 多人列表 · 备份失败。 */
    fun serverListBackupFailed(file: String, reason: String): String
    /** 多人列表 · 备份失败时的提示。 */
    val serverListBackupFailedHint: String
    /** 多人列表 · 备份之后找不到备份文件。 */
    fun serverListBackupMissing(file: String): String
    /** 多人列表 · 找不到备份文件时的提示。 */
    val serverListBackupMissingHint: String
    /** 多人列表 · 写不进文件。 */
    fun serverListWriteFailed(file: String, reason: String): String
    /** 多人列表 · 写不进文件时的提示。 */
    fun serverListWriteFailedHint(backup: String): String
    val firstRunSecondarySkip: String
    /** 屏幕阅读器念的那句话：只此一处，桌面与安卓共用（AccessibleNames）。 */
    val a11ySearch: String
    val a11yLabelCollapse: String
    val a11yLabelExpand: String
    val a11yLockLocked: String
    val a11yLockUnlocked: String
    val a11yPinPinned: String
    val a11yPinUnpinned: String
    fun a11yRefresh(name: String): String
    fun a11yRunningGames(count: Int): String
    fun a11yRunningTasks(count: Int): String
    val a11yBrandCollapse: String
    val a11yBrandExpand: String
    val a11yVersionCollapse: String
    val a11yVersionExpand: String
    fun a11yIdentity(text: String, detail: String): String
    fun a11yNotice(title: String, body: String): String
    fun a11yProgress(label: String): String

    /** Modrinth 来源的失败提示。 */
    fun modrinthSourceSearchParseFailed(reason: String): String
    fun modrinthSourceVersionsParseFailed(reason: String): String
    fun modrinthSourceProjectsParseFailed(reason: String): String
    val modrinthSourceBadResponse: String
    val modrinthSourceNoSlug: String
    val modrinthSourceNoEndpoint: String
    val modrinthSourceNoNetwork: String
    val modrinthSourceNetworkHint: String

    /** 装模组文件这一路。 */
    val modInstallModsDirFailed: String
    val modInstallModsDirHint: String
    val modInstallModsDirHintShort: String
    fun modInstallModsDirUncreatable(dir: String): String
    val modInstallNoFileName: String
    val modInstallNotJar: String
    fun modInstallDownloading(position: Int, count: Int, name: String): String
    val modInstallDownloadFailed: String
    fun modInstallDownloadMissing(path: String): String
    fun modInstallPlacing(name: String): String
    val modStageDownload: String
    val modStageVerify: String
    val modStagePlace: String

    /** 导入结束前的磁盘核对。 */
    fun modpackVerifyHalfDone(have: String, want: String): String
    val modpackVerifyMissing: String
    fun modpackVerifySizeMismatch(expect: String, actual: String): String
    val modpackVerifyUnreadable: String
    fun modpackVerifySha1Mismatch(expect: String, actual: String): String
    fun modpackVerifyHead(count: Int): String
    val modpackVerifyListSeparator: String
    fun modpackVerifyEntry(name: String, reason: String): String
    fun modpackVerifyRest(count: Int): String
    val modpackVerifyPartialTail: String
    val modpackVerifySizeUnknown: String
    val modpackVerifyBytesUnknown: String



    // ---- 启停/改名/删除的共用句子（docs/73 H3 第八十二批）----
    /** 「文件不在了：<路径>」。 */
    fun fileOpsMissing(path: String): String

    /** 「刷新一下清单；文件可能被别的程序移走了。」 */
    val fileOpsMissingHint: String

    /** 文件夹形态的包不支持停用。 */
    val fileOpsFolderNotSupported: String

    /** 「把整个文件夹移出 <目录>/ 或先压缩成 .zip。」 */
    fun fileOpsFolderNotSupportedHint(dirName: String): String

    /** 「已经有同名文件 <名字>，不覆盖。先把它处理掉再试。」 */
    fun fileOpsTargetExists(target: String): String

    /** 「把 <名字> 改名或删掉，再点一次。」 */
    fun fileOpsTargetExistsHint(target: String): String

    /** 「改名失败：<原名> → <新名>」。 */
    fun fileOpsRenameFailed(from: String, to: String): String

    /** 「删不掉：<路径>」。 */
    fun fileOpsDeleteFailed(path: String): String

    /** 「文件可能被游戏占着，先退出游戏再试。」 */
    val fileOpsBusyHint: String

    // ---- 已装组件清单（第八十二批）----
    val componentKindMod: String
    val componentKindResourcePack: String
    val componentKindShader: String
    val componentKindDatapack: String

    /** 「版本 <版本号>」。 */
    fun componentVersionLine(version: String): String

    /** 「停用中（不会加载）」。 */
    val componentDisabledNote: String

    /** 「文件夹」。 */
    val componentFolder: String

    /** 「算不出上级目录：<路径>」。 */
    fun componentNoParentDir(path: String): String

    /** 「刷新一下清单再试。」 */
    val componentNoParentDirHint: String

    // ---- 服务端备份（第八十二批）----
    fun serverBackupDirMissing(dir: String): String
    val serverBackupDirMissingHint: String
    fun serverBackupEmptyDir(dir: String): String
    val serverBackupEmptyDirHint: String
    fun serverBackupTooManyFiles(count: Int, max: Int): String
    val serverBackupTooManyFilesHint: String
    fun serverBackupMkdirFailed(reason: String): String
    val serverBackupMkdirFailedHint: String
    fun serverBackupWriteFailed(reason: String): String
    val serverBackupWriteFailedHint: String
    fun serverBackupTempFailed(path: String): String
    fun serverBackupSummary(files: Int, sizeMb: String, removed: Int, name: String): String

    // ---- authlib-injector 下载与挂载（第八十二批）----
    fun authlibNotJson(head: String): String
    val authlibNoDownloadUrl: String
    fun authlibFetchFailed(reason: String): String
    val authlibAlreadyThere: String
    val authlibCheckingVersion: String
    fun authlibVersionThere(version: String): String
    fun authlibDownloading(version: String): String
    fun authlibDownloadPercent(percent: Int): String
    val authlibReady: String
    fun authlibOldDeleteFailed(path: String): String
    fun authlibMkdirFailed(path: String): String
    fun authlibDownloadFailed(reason: String): String
    val authlibVerifyFailed: String
    val authlibFetchCancelled: String

    val authlibUnknownReason: String

    // ---- Modrinth 解析失败原因（第八十二批）----
    val modrinthSearchEmpty: String
    val modrinthSearchNotJson: String
    val modrinthSearchNoHits: String
    val modrinthVersionsEmpty: String
    val modrinthVersionsNotJson: String
    val modrinthLookupEmpty: String
    val modrinthLookupNotJson: String
    val modrinthProjectsEmpty: String
    val modrinthProjectsNotJson: String

    /** 下载量的数字单位：中文按 亿/万，英文按 M/K。 */
    fun downloadCountLabel(value: Long): String

    /** 加载器安装 · 正在查可用的 loader 版本。 */
    fun loaderQueryingVersions(): String

    /** 加载器安装 · 正在拉 profile json，brand 是加载器品牌名。 */
    fun loaderFetchingProfile(brand: String, version: String): String

    /** 加载器安装 · 正在写版本 json，versionId 是落盘的目录名。 */
    fun loaderWritingJson(versionId: String): String

    /** 加载器安装 · 开始下载库，brand 是加载器品牌名。 */
    fun loaderLibrariesDetail(brand: String, count: Int): String

    /** 加载器安装 · 开始下载库，filled 是从 maven 补上校验的库数。 */
    fun loaderLibrariesDetailFilled(brand: String, count: Int, filled: Int): String

    /** 加载器安装 · 库下载进度，version 是 loader 版本号。 */
    fun loaderLibraryProgress(version: String, done: Int, total: Int): String

    /** 加载器安装 · 有库没下下来，后面接失败清单。 */
    fun loaderLibrariesFailed(brand: String, count: Int): String

    /** 加载器安装 · 元数据里没有适用于该游戏版本的 loader。 */
    fun loaderNoVersionForGame(brand: String, gameVersion: String): String

    // ---- 配色方案的名字与说明（第八十五批）----

    /** 配色 · 还没选过，跟着系统的深浅色走。 */
    val themeAuto: String

    /** 配色 · 自然原色。 */
    val themeNatural: String

    /** 配色 · 特工蓝橙。 */
    val themePerry: String

    /** 配色 · 苔原绿。 */
    val themeMoss: String

    /** 配色 · 冰川蓝。 */
    val themeGlacier: String

    /** 配色 · 「跟随系统」那行的小字，effective 是它当前实际落到的配色名。 */
    fun themeNoteAuto(effective: String): String

    /** 配色 · 自然原色那行的小字。 */
    val themeNoteNatural: String

    /** 配色 · 特工蓝橙那行的小字。 */
    val themeNotePerry: String

    /** 配色 · 苔原绿那行的小字。 */
    val themeNoteMoss: String

    /** 配色 · 冰川蓝那行的小字。 */
    val themeNoteGlacier: String

    // ---- CurseForge 指纹反查（第八十五批）----

    /** CurseForge · 没填 API Key，整项功能关闭。 */
    val curseNoKey: String

    /** CurseForge · 连不上，reason 是底层原因。 */
    fun curseUnreachable(reason: String): String

    /** CurseForge · 连不上且底层异常自己也没说原因。 */
    val curseReasonMissing: String

    /** CurseForge · Key 长度明显不对。 */
    val curseKeyTooShort: String

    /** CurseForge · Key 里带了空白。 */
    val curseKeyHasSpace: String

    /** CurseForge · 查询被取消。 */
    val curseCancelled: String

    /** CurseForge · 403：Key 被拒。 */
    val curseForbidden: String

    /** CurseForge · 429：被限流。 */
    val curseRateLimited: String

    /** CurseForge · 5xx：对面出错，status 是状态码。 */
    fun curseServerError(status: Int): String

    /** CurseForge · 其它状态码，detail 是响应正文前 200 字。 */
    fun curseBadResponse(status: Int, detail: String): String

    // ---- 新闻拉取（第八十五批）----

    /** 新闻 · 没填服务地址。 */
    val newsNoServiceAddress: String

    /** 新闻 · 404：地址没了。 */
    val newsGoneMessage: String

    /** 新闻 · 404 的下一步。 */
    val newsGoneHint: String

    /** 新闻 · 403 / 429：被挡回来，status 是状态码。 */
    fun newsBlockedMessage(status: Int): String

    /** 新闻 · 被挡回来之后的下一步。 */
    val newsRetryHint: String

    /** 新闻 · 5xx：对面出错，status 是状态码。 */
    fun newsServerErrorMessage(status: Int): String

    /** 新闻 · 5xx 的下一步：不是本机的问题。 */
    val newsNotOurFaultHint: String

    /** 新闻 · 其它状态码，status 是状态码。 */
    fun newsUnexpectedStatusMessage(status: Int): String

    /** 新闻 · 其它状态码的下一步：先别看了，不影响启动。 */
    val newsIgnoreHint: String

    // ---- 陶瓦发行版检查（第八十八批）----

    /** GitHub 返回的不是 JSON 对象。 */
    val terracottaReleaseNotJson: String

    /** GitHub 的返回里没有 tag_name。 */
    val terracottaReleaseNoTagName: String

    /** GitHub 给的 tag 认不出版本号，tag 是原样的 tag。 */
    fun terracottaReleaseBadTag(tag: String): String

    /** 发行版里没有 Windows 包，tag 是哪个版本。 */
    fun terracottaReleaseNoWindowsAsset(tag: String): String

    /** 空壳包没配 GitHub 地址。 */
    val terracottaReleaseNoGitHub: String

    /** 边检查边被取消。 */
    val terracottaReleaseCheckCancelled: String

    /** 被限流，status 是状态码。 */
    fun terracottaReleaseRateLimited(status: Int): String

    /** 发布页 404。 */
    val terracottaReleasePageGone: String

    /** 其它状态码，status 是状态码。 */
    fun terracottaReleaseUnexpectedStatus(status: Int): String

    // ---- 模组更新检查（第八十八批）----

    /** 读不了某个 jar，fileName 是文件名。 */
    fun modUpdateReadFailed(fileName: String): String

    /** 读不了某个 jar 且底层给了原因。 */
    fun modUpdateReadFailedReason(fileName: String, reason: String): String

    /** 进度：正在读 count 个文件。 */
    fun modUpdateReadingFiles(count: Int): String

    /** 进度：正在向 Modrinth 反查 count 个文件。 */
    fun modUpdateLookingUp(count: Int): String

    /** 反查结果解析失败，reason 是解析器给的原因。 */
    fun modUpdateLookupParseFailed(reason: String): String

    /** 解析器没给原因时的兜底。 */
    val modUpdateUnknownReason: String

    /** 进度：正在查 count 个模组的最新版本。 */
    fun modUpdateQueryingLatest(count: Int): String

    // ---- 账号文件（第八十八批）----

    /** 账号记录里「刷新令牌」这个字段名。 */
    val accountFieldRefreshToken: String

    /** 账号文件格式版本比本程序新。 */
    fun accountFileFormatNewer(found: Int, supported: Int): String

    /** 格式版本比本程序新时怎么办。 */
    val accountFileFormatNewerHint: String

    /** 账号缺某个字段，field 是字段名。 */
    fun accountMissingField(field: String): String

    /** 账号缺字段时怎么办。 */
    val accountMissingFieldHint: String

    // ---- 模组冲突检查（第九十批）----

    /** 冲突检查的进度：正在读多少个 jar。 */
    fun modConflictReadFiles(count: Int): String

    /** 冲突检查的进度：正在向 Modrinth 反查多少个文件。 */
    fun modConflictLookupFiles(count: Int): String

    /** 反查结果解析不了，reason 是解析器给出的原因。 */
    fun modConflictParseFailed(reason: String): String

    /** 解析器没给出原因时的兜底说法。 */
    val modConflictBadResponse: String

    /** 冲突检查的进度：正在查多少个项目名。 */
    fun modConflictQueryProjects(count: Int): String

    // ---- 下载源测速（第九十批）----

    /** 测速被取消。 */
    val sourceProbeCancelled: String

    /** 这条地址没测成，reason 是失败原因。 */
    fun sourceProbeFailed(reason: String): String

    /** 失败原因没给出来时的兜底说法。 */
    val sourceProbeUnknownReason: String

    /** 连上了但一个字节都没读到。 */
    val sourceProbeNoData: String

    /** 一行的测速结果：读了多少、花了多久、约每秒多少。 */
    fun sourceProbeReading(bytes: String, millis: String, speed: String): String

    /** 不到一秒的耗时，millis 是毫秒数。 */
    fun sourceProbeMillis(millis: Long): String

    /** 一秒以上的耗时，seconds 是已经格式化成一位小数的秒数。 */
    fun sourceProbeSeconds(seconds: String): String

    // ---- 新闻列表解析（第九十批）----

    /** 新闻接口返回的正文不是 JSON。 */
    val newsFeedNotJson: String

    /** 新闻接口的 JSON 里没有 entries 这一段。 */
    val newsFeedNoEntries: String

    /** 有若干条新闻缺标题或结构不对被跳过。 */
    fun newsFeedSkipped(count: Int): String

    /** 新闻条数超过上限，只留最近的 shown 条。 */
    fun newsFeedTruncated(total: Int, shown: Int): String

    // ---- 模组安装流程（第八十九批）----

    /** 失败原因里「卡在哪一步」：挑版本。 */
    val modInstallStagePick: String

    /** Modrinth 上没有适配当前游戏版本与加载器的版本，target 是「版本 / 加载器」。 */
    fun modInstallNoMatchingVersion(slug: String, target: String): String

    /** 没有适配版本时的下一步。 */
    val modInstallNoMatchingHint: String

    /** 查到的文件里没有一个能用，count 是查到的个数。 */
    fun modInstallNoUsableFile(slug: String, count: Int): String

    /** 没有可用文件时的下一步。 */
    val modInstallNoUsableHint: String

    /** 没指定游戏版本时填进那句话的占位。 */
    val modInstallAnyGameVersion: String

    // ---- 服务器白名单与管理员（第八十九批）----

    /** 建不出白名单所在目录。 */
    fun serverPlayerDirUncreatable(path: String): String

    /** 写白名单时被取消，name 是文件名。 */
    fun serverPlayerWriteCancelled(name: String): String

    /** 玩家名字是空的。 */
    val serverPlayerNameEmpty: String

    /** 玩家名字超出 16 个字符。 */
    val serverPlayerNameTooLong: String

    /** 玩家名字里有不允许的字符。 */
    val serverPlayerNameBadChars: String

    /** 查 Mojang 档案时被取消。 */
    val serverPlayerLookupCancelled: String

    /** Mojang 档案接口给了非预期状态码。 */
    fun serverPlayerLookupStatus(status: Int): String

    // ---- 检查更新（第八十九批）----

    /** 失败原因里「卡在哪一步」：检查更新。 */
    val updateStage: String

    /** 空壳包没填服务地址。 */
    val updateNoServiceAddress: String

    /** 仓库发布页 404。 */
    val updateRepoGoneMessage: String

    /** 404 时的下一步。 */
    val updateRepoGoneHint: String

    /** 被限流，status 是状态码。 */
    fun updateRateLimitedMessage(status: Int): String

    /** 被限流时的下一步。 */
    val updateRateLimitedHint: String

    /** 其它状态码。 */
    fun updateUnexpectedMessage(status: Int): String

    /** 其它状态码时的下一步。 */
    val updateUnexpectedHint: String

    // ---- 启动前的提示（第九十一批）----

    /** 版本 json 找不到，path 是它应该在的位置。 */
    fun launchVersionFileMissing(path: String): String

    /** 这个版本没有 quickPlay，改用 --server/--port 直连。 */
    fun launchDegradeToServerArg(versionId: String): String

    /** 这个版本不支持进游戏直接开存档。 */
    fun launchNoQuickPlayWorld(versionId: String): String

    /** 同时选了存档和服务器，只认存档。 */
    val launchWorldOverServer: String

    // ---- 上次玩那一行（第九十一批）----

    /** 「上次玩」：这个实例从没启动过。 */
    val lastPlayedNever: String

    /** 「上次玩」：刚玩过，不足一分钟。 */
    val lastPlayedJustNow: String

    /** 「上次玩」：minutes 分钟前。 */
    fun lastPlayedMinutes(minutes: Long): String

    /** 「上次玩」：hours 小时前。 */
    fun lastPlayedHours(hours: Long): String

    /** 「上次玩」：今天什么时候玩的，clock 是 HH:mm。 */
    fun lastPlayedToday(clock: String): String

    /** 「上次玩」：昨天什么时候玩的，clock 是 HH:mm。 */
    fun lastPlayedYesterday(clock: String): String

    // ---- 清理游戏垃圾（第九十一批）----

    /** 失败原因里「卡在哪一步」：清理垃圾，与界面上那个按钮同名。 */
    val junkStage: String

    /** 垃圾类别：logs 目录。 */
    val junkLabelLogs: String

    /** 垃圾类别：crash-reports 目录。 */
    val junkLabelCrashReports: String

    /** 垃圾类别：.mixin.out。 */
    val junkLabelMixinOut: String

    /** 一个文件都没删掉，failed 个被占用。 */
    fun junkAllFailed(failed: Int): String

    /** 一个都没删掉时的下一步。 */
    val junkAllFailedHint: String

    // ---- 搬游戏目录（第九十一批）----

    /** 要复制的路径不是目录。 */
    fun gameRootCopyNotDirectory(path: String): String

    /** 源和目标是同一个目录。 */
    val gameRootCopySamePath: String

    /** 目标目录在源目录里面。 */
    val gameRootCopyTargetInside: String

    /** 目录嵌套超过上限，maxDepth 是上限层数。 */
    fun gameRootCopyTooDeep(path: String, maxDepth: Int): String

    /** 建不了目标目录。 */
    fun gameRootCopyCannotCreateDir(path: String): String

    /** 某个文件没复制成，reason 是底层给的原因。 */
    fun gameRootCopyFailed(path: String, reason: String): String

    /** 复制被取消。 */
    fun gameRootCopyCancelled(path: String): String

    // ---- 安装器子进程（第九十二批）----

    /** 命令行是空的，起不了安装器。 */
    val installerNoCommand: String

    /** 起安装器时被取消。 */
    val installerStartCancelled: String

    /** 建不了安装器日志，path 是它该在的位置。 */
    fun installerCannotCreateLog(path: String): String

    /** 安装器超时被强杀。duration 形如「5 分钟」，path 是日志位置。 */
    fun installerTimeout(duration: String, path: String): String

    /** 超时长度的分钟部分，minutes 分钟。 */
    fun installerTimeoutMinutes(minutes: Long): String

    /** 超时长度的秒部分（不足一分钟时用）。 */
    fun installerTimeoutSeconds(seconds: Long): String

    // ---- 整合包配置层内容（第九十二批）----

    /** 配置层一个文件都没有。 */
    val modpackContentEmpty: String

    /** 一个顶层目录的小计，name 是目录名，files 个文件、其中 jars 个 jar。 */
    fun modpackContentDirWithJars(name: String, files: Int, jars: Int): String

    /** 一个顶层目录的小计，目录里没有 jar。 */
    fun modpackContentDir(name: String, files: Int): String

    /** 目录太多被截断，还有 count 个没显示。 */
    fun modpackContentMoreDirs(count: Int): String

    // ---- 认出来装不了的加载器（第九十二批）----

    /** 详情页那张卡的标题。 */
    val loaderLiteLoaderTitle: String

    /** 详情页那张卡：为什么本启动器没有它的安装入口。 */
    val loaderLiteLoaderReason: String

    /** 详情页那张卡：想装的话该怎么办。 */
    val loaderLiteLoaderAdvice: String

    /** 启动页侧栏那一行。 */
    val loaderLiteLoaderSideHint: String

    // ---- 资源包顺序（第九十三批）----

    /** 复制（写）资源包顺序这一步的名字。 */
    val packOrderStage: String

    /** 顺序写不进 options.txt。 */
    fun packOrderCannotWrite(path: String): String

    /** 上一条的补救办法。 */
    val packOrderCannotWriteHint: String

    // ---- 复制版本目录（第九十三批）----

    /** 源版本 id 是空的。 */
    val instanceDupSourceIdEmpty: String

    /** 目标版本 id 是空的。 */
    val instanceDupTargetIdEmpty: String

    /** 源与目标同名。 */
    fun instanceDupSameName(id: String): String

    /** 源目录里没有版本 json。 */
    fun instanceDupSourceNotVersion(id: String, path: String): String

    /** 目标目录已经被占用。 */
    fun instanceDupTargetExists(path: String): String

    /** 目标目录建不出来。 */
    fun instanceDupCannotCreateDir(path: String): String

    // ---- 复制实例（第九十三批）----

    /** 复制实例失败时卡住的阶段名。 */
    val instanceCopyStage: String

    /** 源实例的版本目录里没有版本 json。 */
    fun instanceCopyMissingVersionJson(id: String): String

    /** 上一条的补救办法。 */
    val instanceCopyMissingVersionJsonHint: String

    /** 复制目录时抛了异常且异常没带消息。 */
    val instanceCopyFailed: String

    /** 上一条的补救办法。 */
    val instanceCopyFailedHint: String
    // ---- 运行时清单（第九十四批）----

    /** 从 Mojang 拿到的运行时索引不是一个 JSON 对象。 */
    val runtimeIndexNotJson: String

    /** 运行时 manifest 不是一个 JSON 对象。 */
    val runtimeManifestNotJson: String

    /** 运行时 manifest 缺少 files 字段。 */
    val runtimeManifestNoFiles: String

    /** 运行时清单的文件列表是空的，component 是组件名（如 java-runtime-gamma）。 */
    fun runtimePlanEmptyFiles(component: String): String

    /** 下完了但没找到 java 可执行文件，path 是期望的位置。 */
    fun runtimeJavaMissing(path: String): String

    // ---- 资源包扫描（第九十四批）----

    /** 目录里有个既不是 zip 也不是文件夹的东西被跳过，name 是文件名。 */
    fun packSkipNotZip(name: String): String

    /** 光影包 zip 里没有 shaders/ 目录。 */
    val packProblemNoShaders: String

    /** 资源包 zip 里没有 pack.mcmeta。 */
    val packProblemNoMcmetaResourcePack: String

    /** 数据包 zip 里没有 pack.mcmeta。 */
    val packProblemNoMcmetaDatapack: String

    // ---- CurseForge 指纹（第九十四批）----

    /** 算指纹时读不了文件，reason 是底层原因。 */
    fun fingerprintReadFailed(fileName: String, reason: String): String

    /** 算指纹时文件不在或打不开。 */
    val fingerprintFileMissing: String

    /** 文件太大算不了指纹，length 是字节数。 */
    fun fingerprintFileTooLarge(fileName: String, length: Long): String

    // ---- 实例扫描（第九十四批）----

    /** 扫描的游戏目录不存在，path 是那个路径。 */
    fun scanDirMissing(path: String): String

    /** 扫描的目录不像游戏目录，path 是那个路径。 */
    fun scanNotGameDir(path: String): String

    /** 游戏目录里没有 versions/ 目录。 */
    val scanNoVersionsDir: String

    /** 版本目录里缺少同名 json，id 是版本号。 */
    fun scanSkipNoJson(id: String): String

    /** 版本 json 解析失败，id 是版本号。 */
    fun scanSkipBadJson(id: String): String

    // ---- 安卓游戏目录来源（第九十四批）----

    /** 这个目录是鸭嘴兽自己的。 */
    val gameSourceOurHome: String

    /** 这个目录是老的 .minecraft。 */
    val gameSourceLegacyDotMinecraft: String

    /** 这个目录是老的 minecraft（不带点）。 */
    val gameSourceLegacyMinecraft: String

    /** 这个目录是 PojavLauncher 的。 */
    val gameSourcePojav: String

    /** 这个目录是用户自己填的路径。 */
    val gameSourceCustom: String

    // ---- 写版本 json（第九十四批）----

    /** 写版本 json 失败时卡住的阶段名。 */
    val versionJsonStage: String

    /** 版本号是空的，没法决定写到哪个目录。 */
    val versionJsonEmptyId: String

    /** 上一条的补救办法。 */
    val versionJsonEmptyIdHint: String

    /** 写不进版本 json，path 是目标路径，reason 是底层原因。 */
    fun versionJsonWriteFailed(path: String, reason: String): String

    /** 上一条的补救办法。 */
    val versionJsonWriteFailedHint: String

    // ---- 拉取与版本号（第九十四批）----

    /** 版本号是空的。 */
    val installVersionIdEmpty: String

    /** 所有地址都拉取失败，count 是地址数，urls 是地址清单。 */
    fun fetchAllFailed(count: Int, urls: String): String

    // ---- 服务端登记（第九十四批）----

    /** 登记服务端失败时卡住的阶段名。 */
    val serverRepoStageSave: String

    /** 要登记的服务端没有 id。 */
    val serverEntryNoId: String

    /** 上一条的补救办法。 */
    val serverEntryNoIdHint: String

    /** 要登记的服务端没有目录。 */
    val serverEntryNoDir: String

    /** 上一条的补救办法。 */
    val serverEntryNoDirHint: String

    // ---- 服务端配置写回（第九十五批）----

    /** 改配置时键名是空的。 */
    val serverPropertiesKeyEmpty: String

    /** 建不了服务端目录，path 是目标路径。 */
    fun serverPropertiesDirUncreatable(path: String): String

    /** 写 server.properties 时被取消，fileName 是文件名。 */
    fun serverPropertiesWriteCancelled(fileName: String): String

    // ---- 搬共享模组（第九十五批）----

    /** 实例的 mods/ 与游戏根目录的 mods/ 是同一个目录，没有可搬的。 */
    val instanceModsSameDir: String

    /** 共享目录里没有 mods/，path 是那个目录。 */
    fun instanceModsLegacyMissing(path: String): String

    /** 建不了实例的 mods 目录，path 是目标路径。 */
    fun instanceModsDirUncreatable(path: String): String

    /** 复制模组时被取消，name 是文件名。 */
    fun instanceModsCancelled(name: String): String

    // ---- 解压原生库（第九十五批）----

    /** 建不了 natives 目录，path 是目标路径。 */
    fun nativesDirUncreatable(path: String): String

    /** natives jar 不存在，path 是那个文件。 */
    fun nativesJarMissing(path: String): String

    /** zip 条目越出目标目录，name 是条目名。 */
    fun nativesEntryOutside(name: String): String

    /** 解压某个 jar 失败，name 是 jar 名，reason 是异常说明。 */
    fun nativesExtractFailed(name: String, reason: String): String

    // ---- 全局搜索的命中详情（第九十六批）----

    /** 实例详情里的「游戏 」前缀，后面接版本号。 */
    val searchDetailGame: String

    /** 实例详情里的「 · 加载器 」分隔段。 */
    val searchDetailLoader: String

    /** 实例详情里的「 · 分组 」分隔段。 */
    val searchDetailGroup: String

    /** 模组详情末尾说明它已被停用。 */
    val searchDetailDisabled: String

    // ---- 局域网扫描的失败说法（第九十六批）----

    /** 广播里没有 MOTD 段时给的占位名字。 */
    val lanUnnamedWorld: String

    /** 4445 端口绑不上，reason 是原始报错。 */
    fun lanBindBusy(reason: String): String

    /** 组播加不进去，reason 是原始报错。 */
    fun lanMulticastUnavailable(reason: String): String

    /** 其它监听失败，reason 是原始报错。 */
    fun lanListenFailed(reason: String): String

    // ---- 把实例目录合并回游戏根目录（第九十六批）----

    /** 目录不是 versions/<id> 的形状，path 是那个目录。 */
    fun instanceMigrationNotVersionDir(path: String): String

    /** 合并时建不了目录，path 是目标路径。 */
    fun instanceMigrationDirUncreatable(path: String): String

    /** 合并时建不了目录，不带路径的短说法。 */
    val instanceMigrationCannotCreateDir: String

    /** 合并单个文件时被取消。 */
    val instanceMigrationCopyCancelled: String

    // ---- 下载源选项与版本类型徽标与截图清单（第九十七批）----

    /** 下载源「官方源优先」的名字。 */
    val downloadSourceAutoLabel: String

    /** 下载源「官方源优先」的说明。 */
    val downloadSourceAutoNote: String

    /** 下载源「优先国内镜像」的名字。 */
    val downloadSourceMirrorLabel: String

    /** 下载源「优先国内镜像」的说明。 */
    val downloadSourceMirrorNote: String

    /** 版本类型徽标：快照。 */
    val versionTypeSnapshot: String

    /** 版本类型徽标：远古 beta。 */
    val versionTypeOldBeta: String

    /** 版本类型徽标：远古 alpha。 */
    val versionTypeOldAlpha: String

    /** 读不了截图目录，reason 是原始报错。 */
    fun screenshotsDirUnreadable(reason: String): String

    /** 截图太多只列最新的一批，limit 是上限。 */
    fun screenshotsTooMany(limit: Int): String

    // ---- 模组扫描与版本解析与安装器进度与游戏目录（第九十八批）----

    /** 扫 mods/ 时跳过的非 jar 文件，fileName 是文件名。 */
    fun modScannerNotJar(fileName: String): String

    /** jar 里的元数据读不出来，条目照列、只是没有模组信息。 */
    val modScannerUnreadableMeta: String

    /** 父版本的 json 不存在，parentId 是父版本目录名。 */
    fun versionResolverParentMissing(parentId: String): String

    /** 本版本没有 client jar，借用父版本 parent 的那份。 */
    fun versionResolverInheritedJar(parent: String): String

    /** 整条继承链上都没有 client jar，versionId 是要启动的版本目录名。 */
    fun versionResolverNoClientJar(versionId: String): String

    /** 安装器进度：跑了几行、用了几秒。 */
    fun installerRunElapsed(lines: Int, seconds: Int): String

    /** 安装器进度：在上一句后面接上最后一行日志。 */
    fun installerRunElapsedWithLine(lines: Int, seconds: Int, line: String): String

    /** 游戏目录存在，versions 下有几项。 */
    fun gameDirVersions(count: Int): String

    /** 游戏目录不存在。 */
    val gameDirAbsent: String

    // ---- 离线用户名与搬迁步骤与空间分析那两行（第九十九批）----

    /** 离线用户名是空的。 */
    val usernameEmpty: String

    /** 离线用户名长度不在范围内，min/max 是允许的区间，actual 是当前长度。 */
    fun usernameLength(min: Int, max: Int, actual: Int): String

    /** 离线用户名里有不允许的字符，bad 是第一个这样的字符。 */
    fun usernameBadChar(bad: String): String

    /** 搬迁卡在「检查能不能搬」这一步。 */
    val relocateStagePlan: String

    /** 搬迁卡在「搬迁数据目录」这一步。 */
    val relocateStageCopy: String

    /** 搬迁卡在「核对搬迁结果」这一步。 */
    val relocateStageVerify: String

    /** 空间分析里散在根目录下的那些文件那一行的名字。 */
    val spaceLooseFiles: String

    /** 空间分析里启动器数据目录那一行的名字。 */
    val spaceLauncherData: String
}

/** 简体中文。 */
object UiStringsZhCn : UiStrings {

    override fun get(key: UiText): String = when (key) {
        UiText.ADVICE_KIND_EULA -> "EULA 没同意"
        UiText.ADVICE_KIND_PORT_IN_USE -> "端口被占"
        UiText.ADVICE_KIND_JAVA_VERSION -> "Java 版本不对"
        UiText.ADVICE_KIND_MISSING_DEPENDENCY -> "缺前置模组"
        UiText.ADVICE_KIND_CLIENT_MOD_ON_SERVER -> "客户端模组"
        UiText.ADVICE_KIND_BROKEN_MOD_FILE -> "模组文件坏了"
        UiText.ADVICE_KIND_LOADER_LIBRARIES -> "加载器库不全"
        UiText.ADVICE_KIND_MAIN_CLASS -> "核心文件不全"
        UiText.ADVICE_KIND_WORLD_VERSION -> "世界版本不兼容"
        UiText.ADVICE_KIND_WORLD_CORRUPT -> "存档读不出来"
        UiText.ADVICE_KIND_PROPERTIES -> "配置文件写坏了"
        UiText.ADVICE_KIND_OUT_OF_MEMORY -> "内存不够"
        UiText.ADVICE_KIND_DISK -> "写不进磁盘"
        UiText.ADVICE_RULE_EULA_DETAIL -> "服务端第一次启动要你先同意 Mojang 的最终用户许可协议，没同意它就自己退出了。"
        UiText.ADVICE_RULE_PORT_IN_USE_DETAIL -> "服务端要用的那个端口已经被别的程序听着，它绑不上就退出了。"
        UiText.ADVICE_RULE_JAVA_VERSION_DETAIL -> "这个服务端要的 Java 版本比现在用的高（或者低），class 文件版本对不上。"
        UiText.ADVICE_RULE_MISSING_DEPENDENCY_DETAIL -> "加载器在加载模组时发现缺前置或者版本对不上，日志里点名了模组 ID 与它要的那一版。"
        UiText.ADVICE_RULE_CLIENT_MOD_ON_SERVER_DETAIL -> "mods 里混进了只在客户端运行的模组（小地图、界面增强这类），服务端加载它会直接报错。"
        UiText.ADVICE_RULE_BROKEN_MOD_FILE_DETAIL -> "mods 目录里有一个 jar 没下载完或者根本不是有效的 jar（常见于下载中断）。"
        UiText.ADVICE_RULE_LOADER_LIBRARIES_DETAIL -> "Forge / NeoForge 的库文件没装全，加载器自己起不来。"
        UiText.ADVICE_RULE_MAIN_CLASS_DETAIL -> "服务端核心 jar 不见了或者不完整，Java 找不到入口。"
        UiText.ADVICE_RULE_WORLD_VERSION_DETAIL -> "存档是这个服务端不认识的新版本写的，降级开服读不动。"
        UiText.ADVICE_RULE_WORLD_CORRUPT_DETAIL -> "世界目录里的元数据或区块文件读不动了，多半是上次异常退出或磁盘写坏。"
        UiText.ADVICE_RULE_PROPERTIES_DETAIL -> "server.properties 里有一行写坏了（反斜杠没转义、中文用了非法编码这类），服务端读配置时就崩了。"
        UiText.ADVICE_RULE_OUT_OF_MEMORY_DETAIL -> "服务端把分配到的内存用完了。刚开服就报多半是分配得太少，跑了几小时才报多半是内存泄漏。"
        UiText.ADVICE_RULE_DISK_DETAIL -> "服务端往盘上写东西时失败了：盘满、目录只读，或者被杀毒软件锁住。"
        UiText.ADVICE_RULE_EULA_ACTION -> "打开目录里的 eula.txt，把 eula=false 改成 eula=true 再点启动。"
        UiText.ADVICE_RULE_PORT_IN_USE_ACTION -> "改 server.properties 里的 server-port 换一个端口；如果原来那个服还开着，先关掉它。"
        UiText.ADVICE_RULE_JAVA_VERSION_ACTION -> "换一个对应大版本的 Java：1.17 起要 17，1.20.5 起要 21。换完重新点启动。"
        UiText.ADVICE_RULE_MISSING_DEPENDENCY_ACTION -> "按日志里点名的 ID 把前置补进 mods；两个模组要的版本互相打架时，先只留一个。"
        UiText.ADVICE_RULE_CLIENT_MOD_ON_SERVER_ACTION -> "把这个模组从服务端的 mods 目录里挪走，它只需要装在客户端。"
        UiText.ADVICE_RULE_BROKEN_MOD_FILE_ACTION -> "删掉日志里点名的那一个再启动；不知道是哪个就把 mods 里最近加的几个移出去试。"
        UiText.ADVICE_RULE_LOADER_LIBRARIES_ACTION -> "重跑一次服务端安装（选同一个版本），让安装器把 libraries 补齐。"
        UiText.ADVICE_RULE_MAIN_CLASS_ACTION -> "看目录里那个 server.jar / paper.jar 还在不在、多大；不在就重装一次。"
        UiText.ADVICE_RULE_WORLD_VERSION_ACTION -> "换回原来那个版本开一次；或者把 world 目录改名留作备份，让它生成一个新世界。"
        UiText.ADVICE_RULE_WORLD_CORRUPT_ACTION -> "先把 world 整个复制一份留底，再用备份里那份换回来。"
        UiText.ADVICE_RULE_PROPERTIES_ACTION -> "把 server.properties 里最近改过的那几行改回去；拿不准就删掉这个文件，让服务端重新生成一份。"
        UiText.ADVICE_RULE_OUT_OF_MEMORY_ACTION -> "先把内存调大一点重启；如果每次都是跑几小时后才报，把定时重启打开。"
        UiText.ADVICE_RULE_DISK_ACTION -> "看一眼那个盘还剩多少空间；装杀毒软件的话把服务端目录加进白名单。"
        UiText.GUIDE_STEP_TYPE_PARTIAL -> "或者只打版本号的一部分，比如 1.20"
        UiText.GUIDE_ACTION_CLEAR_SEARCH -> "清空搜索"
        UiText.GUIDE_STEP_TYPE_DIRECTLY -> "或者直接在版本号里手填，照样能装"
        UiText.GUIDE_ACTION_CLEAR_FILTER -> "清空过滤框"
        UiText.GUIDE_TITLE_NOT_SCANNED -> "还没扫过这个目录"
        UiText.GUIDE_DETAIL_NOT_SCANNED -> "启动器不知道这个目录里有哪些版本。扫一遍就知道——扫描只读，不动盘上任何文件。"
        UiText.GUIDE_STEP_CONFIRM_MINECRAFT -> "确认上面填的是 .minecraft（或它的上一级游戏目录）"
        UiText.GUIDE_STEP_CLICK_SCAN -> "点「扫描」，下面就会列出所有能识别的版本"
        UiText.GUIDE_ACTION_SCAN -> "扫描这个目录"
        UiText.GUIDE_TITLE_NOT_GAME_DIR -> "这个目录不像游戏目录"
        UiText.GUIDE_DETAIL_NOT_GAME_DIR -> "扫到了一些东西，但 versions/ 下没有能认出来的版本。选错目录是最常见的原因。"
        UiText.GUIDE_STEP_PICK_AGAIN -> "点「换一个目录…」重新挑，一般选到 .minecraft 这一层"
        UiText.GUIDE_STEP_IMPORT_FROM_OTHER -> "已经在别的启动器里装过？点「从别的启动器导入…」，让它自己去找"
        UiText.GUIDE_ACTION_PICK_DIR -> "换一个目录…"
        UiText.GUIDE_TITLE_NO_VERSIONS -> "这个目录里还没有版本"
        UiText.GUIDE_DETAIL_NO_VERSIONS -> "versions/ 下每个版本都要有同名 .json，缺了那个文件就不算一个版本。"
        UiText.GUIDE_STEP_CREATE_INSTANCE -> "点「新建实例」，挑一个版本下下来，Java 缺了会自动补"
        UiText.GUIDE_STEP_REINSTALL -> "文件其实在盘上？多半是版本 json 丢了，重新装一遍同一版本即可"
        UiText.GUIDE_ACTION_CREATE -> "新建实例"
        UiText.GUIDE_TITLE_LOADING -> "正在拉版本清单"
        UiText.GUIDE_DETAIL_LOADING_FIRST -> "第一次打开要下几 MB 的清单，通常一两秒。清单到手后这里会换成版本列表。"
        UiText.GUIDE_DETAIL_LOADING -> "清单到手后这里会换成版本列表。"
        UiText.GUIDE_TITLE_LOAD_FAILED -> "版本清单没拉下来"
        UiText.GUIDE_DETAIL_LOAD_FAILED -> "官方源不通时会自动退到 BMCLAPI 兜底，两个都不通才会空着。"
        UiText.GUIDE_STEP_RETRY -> "点「重新拉」再试一次"
        UiText.GUIDE_STEP_TYPE_VERSION -> "手填版本号也能装（比如 1.20.1），会走 BMCLAPI 的版本接口"
        UiText.GUIDE_ACTION_RETRY -> "重新拉版本清单"
        UiText.GUIDE_TITLE_NO_ENTRIES -> "这一档没有版本"
        UiText.GUIDE_DETAIL_NO_ENTRIES -> "现在只列正式版。快照和远古版要勾上才会出现在这里。"
        UiText.GUIDE_STEP_SWITCH_CHANNEL -> "换一个档位看看"
        UiText.GUIDE_STEP_TYPE_VERSION_SHORT -> "或者直接在版本号里手填"

        UiText.PAGE_LAUNCH -> "启动"
        UiText.PAGE_DOWNLOAD -> "下载"
        UiText.PAGE_LINK -> "联机"
        UiText.PAGE_SETTINGS -> "设置"
        UiText.PAGE_MORE -> "更多"

        // ---- 手机端侧栏（docs/73 H3 第三十七批）----
        UiText.ANDROID_TAB_LAUNCH -> "启动"
        UiText.ANDROID_TAB_INSTANCE -> "实例"
        UiText.ANDROID_TAB_DOWNLOAD -> "下载"
        UiText.ANDROID_TAB_LINK -> "联机"
        UiText.ANDROID_TAB_HELP -> "帮助"
        UiText.ANDROID_TAB_SETTINGS -> "设置"
        UiText.ANDROID_TAB_ABOUT -> "关于"

        UiText.ANDROID_SUB_VANILLA -> "原版与加载器"
        UiText.ANDROID_SUB_MODS -> "模组"
        UiText.ANDROID_SUB_SHADERS -> "光影资源包"
        UiText.ANDROID_SUB_SERVER -> "服务端"
        UiText.ANDROID_SUB_GENERAL -> "常规"
        UiText.ANDROID_SUB_ACCOUNT -> "账号"
        UiText.ANDROID_SUB_JAVA -> "Java"
        UiText.ANDROID_SUB_DIAG -> "诊断"
        UiText.ANDROID_SUB_TOOLBOX -> "百宝箱"

        UiText.SUB_VANILLA -> "原版游戏"
        // 「Mod」不是中文，但它是这个圈子里的通用写法，译成「模组」反而要多想一步。
        UiText.SUB_MODS -> "Mod"
        UiText.SUB_MODPACK -> "整合包"
        UiText.SUB_DATAPACKS -> "数据包"
        UiText.SUB_RESOURCEPACKS -> "资源包"
        UiText.SUB_SHADERS -> "光影包"
        UiText.SUB_SERVER -> "服务端"

        UiText.SUB_SETTINGS_LAUNCH -> "启动"
        UiText.SUB_SETTINGS_ACCOUNT -> "账号"
        UiText.SUB_SETTINGS_DOWNLOAD -> "下载"
        UiText.SUB_SETTINGS_SAVES -> "存档"
        UiText.SUB_SETTINGS_UI -> "界面"
        UiText.SUB_SETTINGS_OTHER -> "其他"

        UiText.SUB_HELP -> "帮助"
        UiText.SUB_NEWS -> "新闻"
        UiText.SUB_ABOUT -> "关于与鸣谢"
        UiText.SUB_DIAG -> "诊断"
        UiText.SUB_TOOLBOX -> "百宝箱"

        UiText.GROUP_MORE -> "更多"

        UiText.MODE_FULL -> "完整"
        UiText.MODE_SIMPLE -> "简洁"

        UiText.SHORTCUT_CLOSE_TOP -> "关掉压在最上面的那层（版本选择 / 版本设置）"

        UiText.SHORTCUT_SEARCH -> "搜一搜：实例、模组、页面"

        UiText.GO_INSTANCE_SELECT -> "版本选择"

        UiText.LANGUAGE_TITLE -> "语言"
        UiText.LANGUAGE_NOTE ->
            "只改启动器自己的字，不碰游戏里的语言（那个在「启动」那一页，写进实例的 options.txt）。" +
                "切换立刻生效，不用重启，也不用点保存。"
        UiText.LANGUAGE_FOLLOW_SYSTEM -> "跟随系统"

        UiText.TOOLBOX_TITLE -> "百宝箱"
        UiText.TOOLBOX_INTRO -> "两件事：清掉游戏自己写出来的日志垃圾，看清是哪个目录占着盘。"

        UiText.TOOLBOX_JUNK_TITLE -> "清理游戏垃圾"
        UiText.TOOLBOX_JUNK_HINT ->
            "只删游戏日志、崩溃报告和 Mixin 输出 —— 这三样游戏每次启动都会自己重写。" +
                "存档、模组、配置一个都不碰。"
        UiText.TOOLBOX_JUNK_NO_INSTANCE -> "这个游戏目录下还没有版本，没什么可清的。先去「下载」装一个。"
        UiText.TOOLBOX_JUNK_SCANNING -> "正在数…"
        UiText.TOOLBOX_JUNK_NOT_SCANNED -> "还没扫。"
        UiText.TOOLBOX_JUNK_EMPTY -> "没有可清理的垃圾，已经很干净了。"
        UiText.TOOLBOX_JUNK_SCANNING_SHORT -> "数着…"
        UiText.TOOLBOX_JUNK_RESCAN -> "重新扫"
        UiText.TOOLBOX_JUNK_CLEANING -> "清理中…"
        UiText.TOOLBOX_JUNK_CLEAN -> "清理"
        UiText.TOOLBOX_JUNK_KEEP_NOTE ->
            "日志目录本身会留着，游戏下次启动照常往里写。被游戏占着的文件删不掉，" +
                "清理结果里会如实告诉你几个没删成。"
        UiText.TOOLBOX_JUNK_CANCELLED -> "清理被取消了，一个文件都没动。"
        UiText.TOOLBOX_JUNK_TARGET_MISSING -> "没有这个目录"
        UiText.TOOLBOX_JUNK_TARGET_EMPTY -> "空的"

        UiText.TOOLBOX_SPACE_TITLE -> "空间分析"
        UiText.TOOLBOX_SPACE_HINT -> "游戏根目录下每一项各自占多少，只列最大的几项。只读，不会删任何东西。"
        UiText.TOOLBOX_SPACE_ANALYZING -> "正在算…"
        UiText.TOOLBOX_SPACE_NOT_ANALYZED -> "还没算。"
        UiText.TOOLBOX_SPACE_EMPTY -> "这个目录里没有可统计的东西。可能游戏目录还没建好。"
        UiText.TOOLBOX_SPACE_ANALYZING_SHORT -> "算着…"
        UiText.TOOLBOX_SPACE_REANALYZE -> "重新统计"
        UiText.TOOLBOX_SPACE_FOOTNOTE ->
            "日志与崩溃报告可以在上面「清理游戏垃圾」里删掉；其余目录删了游戏就跑不起来，" +
                "要动请从版本详情里确认它是什么。"

        UiText.TOOLBOX_CONFIRM_TITLE -> "要清掉这些吗"
        UiText.TOOLBOX_CONFIRM_BODY ->
            "删的是 logs（游戏日志）、crash-reports（崩溃报告）和 .mixin.out（Mixin 输出）。" +
                "不会动存档、模组和配置文件。要留着日志排查问题的话，先复制走再清。"
        UiText.TOOLBOX_CONFIRM_DELETE -> "删掉"
        UiText.TOOLBOX_CONFIRM_CANCEL -> "先不清"

        UiText.TOOLBOX_PICKER_LABEL -> "给哪个版本清"
        UiText.TOOLBOX_PICKER_PLACEHOLDER -> "选一个版本"
        UiText.TOOLBOX_LAYOUT_ISOLATED -> "隔离"
        UiText.TOOLBOX_LAYOUT_SHARED -> "共用"

        UiText.TOOLBOX_CLEAN_NOTHING -> "没有可清理的垃圾。"

        UiText.SETTINGS_SAVED -> "已保存。"
        UiText.SETTINGS_LAUNCH_LANGUAGE_HINT ->
            "游戏里的语言。进游戏之前写进 options.txt，第一次进世界就是中文（或者你选的那个）；" +
                "游戏里自己改过之后以你改的为准。跟随系统的话，这里显示的就是系统会写成的那个代码。"

        UiText.SETTINGS_TITLE -> "设置"
        UiText.SETTINGS_NO_BACKEND -> "后端未装配：设置页需要桌面端注入设置存储实现。"
        UiText.SETTINGS_NO_STORE -> "当前后端没有提供设置存储，设置项不可用。"
        UiText.SETTINGS_INTRO ->
            "这里的改动会存成一份 JSON，下次打开程序还在。" +
            "某一版要单独设内存，去那张卡片的「版本设置」改。"
        UiText.SETTINGS_INT_MEMORY -> "默认内存要填整数，单位 MB。"
        UiText.SETTINGS_INT_HOURS -> "自动备份的间隔要填整数，单位小时。"
        UiText.SETTINGS_INT_KEEP -> "自动备份的保留份数要填整数。"
        UiText.SETTINGS_SAVE_FAILED -> "保存失败："
        UiText.SETTINGS_OFFLINE_SWITCHED -> "已改用离线模式。"
        UiText.SETTINGS_ACCOUNT_ACTIVE -> "启动游戏时会用这个账号。"
        UiText.SETTINGS_FAIL_ACCOUNT -> "账号选择没能存下来："
        UiText.SETTINGS_FAIL_CLIENT_ID -> "Client ID 没能存下来："
        UiText.SETTINGS_FAIL_THEME -> "配色没能存下来："
        UiText.SETTINGS_FAIL_UI_MODE -> "界面模式没能存下来："
        UiText.SETTINGS_FAIL_LANGUAGE -> "界面语言没能存下来："
        UiText.SETTINGS_FAIL_UI_SCALE -> "界面缩放没能存下来："
        UiText.SETTINGS_FAIL_CONNECTIONS -> "下载连接数没能存下来："
        UiText.SETTINGS_FAIL_PARALLEL -> "长任务并发数没能存下来："
        UiText.SETTINGS_FAIL_TRAY -> "托盘开关没能存下来："
        UiText.SETTINGS_TRAY_ON_NOTICE ->
            "以后点「×」会收进通知区，游戏与下载照常跑；" +
            "想彻底退出就在托盘图标上右键选「退出」。"
        UiText.SETTINGS_TRAY_OFF_NOTICE -> "以后点「×」就是直接退出，托盘图标已经卸掉。"
        UiText.SETTINGS_RESET_FILLED -> "已填回默认值，点「保存」才生效。"
        UiText.SETTINGS_EXPORT_TITLE -> "导出设置到"
        UiText.SETTINGS_EXPORT_FAILED -> "没导成："
        UiText.SETTINGS_EXPORT_CANCELLED -> "导出被取消了，没有写任何文件。"
        UiText.SETTINGS_IMPORT_TITLE -> "选一份设置文件"
        UiText.SETTINGS_IMPORT_FAILED -> "没导进来："
        UiText.SETTINGS_IMPORT_CANCELLED -> "导入被取消了，设置没动。"
        UiText.SETTINGS_CURSE_CLEARED -> "已清空 CurseForge 的 Key。导出 CurseForge 包时不再查文件归属，文件全部打进包里。"
        UiText.SETTINGS_SERVER_BAD -> "这个地址不认：要写成 http:// 或 https:// 开头的完整地址，例如 https://你的镜像/。"
        UiText.SETTINGS_SERVER_CLEARED -> "已清空服务地址。下载与搜索都停用，界面照旧能看，只是没有内容。"
        UiText.SETTINGS_FAIL_SERVER -> "服务地址没能存下来："
        UiText.SETTINGS_FAIL_SOURCE -> "下载源没能存下来："
        UiText.SETTINGS_SAVE -> "保存"
        UiText.SETTINGS_RESET -> "填回默认值"
        UiText.SETTINGS_LAUNCH_ROOT_TITLE -> "默认游戏目录"
        UiText.SETTINGS_LAUNCH_ROOT_HINT ->
            "启动页与版本选择会用它做初值；下载页也默认往这里装。" +
            "留空表示每次按系统默认位置猜。"
        UiText.SETTINGS_LAUNCH_ROOT_LABEL -> "游戏目录（.minecraft）"
        UiText.SETTINGS_LAUNCH_ROOT_PLACEHOLDER -> "例如 C:\\Users\\你\\.minecraft"
        UiText.SETTINGS_LAUNCH_ROOT_PICK_TITLE -> "选择游戏目录"
        UiText.SETTINGS_LAUNCH_PICK -> "选择…"
        UiText.SETTINGS_LAUNCH_MEMORY_TITLE -> "默认内存"
        UiText.SETTINGS_LAUNCH_MEMORY_HINT ->
            "新建实例时用这个数。标着「跟随默认」的实例也跟着它走 —— 在这里改一次，" +
            "那些实例一起变；在版本卡片或「版本设置」里把滑条拖到别的数，就改成单独设了。" +
            "默认按本机物理内存算，不想要就关掉开关自己拖。"
        UiText.SETTINGS_LAUNCH_MEMORY_AUTO -> "自动（按物理内存算）"
        UiText.SETTINGS_LAUNCH_MEMORY_AUTO_HINT ->
            "自动按物理内存的四成算，按 128 MB 取整、最多到物理内存减 1 GB。" +
            "要固定一个数就把上面这个开关关掉，滑条跟着亮起来。"
        UiText.SETTINGS_LAUNCH_ISOLATION_TITLE -> "新建实例默认隔离"
        UiText.SETTINGS_LAUNCH_ISOLATION_HINT ->
            "刚装好的版本按这个来：开着，每一版自己一份 mods/、saves/、options.txt；" +
            "关掉，所有版本共用游戏根目录那一份。单个版本要例外，去它的「版本设置 → 高级 → 版本隔离」" +
            "把「跟随设置里的默认」关掉再改。"
        UiText.SETTINGS_LAUNCH_ISOLATION_ON -> "默认开隔离"
        UiText.SETTINGS_LAUNCH_ISOLATION_ON_NOTE -> "新装的实例默认各管各的。已经装好的不受影响 —— 它们记着自己的值。"
        UiText.SETTINGS_LAUNCH_ISOLATION_OFF_NOTE -> "新装的实例默认共用游戏根目录。整体包（mods/ 平铺在根目录）用这种更省事。"
        UiText.SETTINGS_LAUNCH_LANGUAGE_TITLE -> "游戏语言"
        UiText.SETTINGS_LAUNCH_LANGUAGE_FOLLOW -> "跟随系统语言"
        UiText.SETTINGS_DL_SERVER_TITLE -> "服务地址"
        UiText.SETTINGS_DL_SERVER_HINT -> "这个包不带下载与搜索服务。填一个镜像根地址，版本清单、加载器、模组搜索都从它拼。"
        UiText.SETTINGS_DL_SERVER_LABEL -> "镜像根地址"
        UiText.SETTINGS_DL_SERVER_PLACEHOLDER -> "例如 https://你的镜像/"
        UiText.SETTINGS_DL_SERVER_SAVE -> "保存地址"
        UiText.SETTINGS_DL_SERVER_CLEAR -> "清掉"
        UiText.SETTINGS_DL_SERVER_CONVENTION ->
            "约定：这个根替代所有官方主机，路径照抄 BMCLAPI 的布局。填 https://mirror.example.com，" +
            "版本清单就取 /mc/game/version_manifest_v2.json，资源文件取 /<前两位>/<sha1>。" +
            "也就是说填的人要自备一个能代理这些上游站的镜像，不填就什么都下载不了。"
        UiText.SETTINGS_DL_SERVER_MISSING -> "现在还没填，所以下载页与模组搜索都是空的 —— 这不是坏了。"
        UiText.SETTINGS_DL_SOURCE_TITLE -> "下载源"
        UiText.SETTINGS_DL_SOURCE_HINT ->
            "影响所有下载：游戏本体、模组、整合包、Java、服务端。" +
            "改完立刻生效，下次下载就按新顺序走。"
        UiText.SETTINGS_DL_PROBE_TITLE -> "测一下哪条源快"
        UiText.SETTINGS_DL_PROBE_HINT ->
            "在这台机器、这个时段各取一小段版本清单，看哪条真的快。" +
            "镜像不是永远快：实测过同一台机器上它从 8 秒掉到 200 毫秒，" +
            "这段时间里「优先国内镜像」反而是拖累。只读 256 KB，不会真去下游戏。"
        UiText.SETTINGS_DL_PROBE_START -> "开始测速"
        UiText.SETTINGS_DL_PROBE_RUNNING -> "正在测…"
        UiText.SETTINGS_DL_PROBE_EPHEMERAL -> "刚刚测的，关掉这一页就没了。"
        UiText.SETTINGS_DL_PROBE_NO_CANDIDATE -> "这个包没带现成的下载地址，先把上面那个服务地址填上，再来测。"
        UiText.SETTINGS_DL_PROBE_BOTH_FAILED -> "两条都没测成。可能是这会儿网络不通，也可能镜像暂时对这台机器限速了 —— 隔一会儿再试一次。"
        UiText.SETTINGS_DL_PROBE_APPLY -> "照这个改"
        UiText.SETTINGS_DL_PROBE_ALREADY -> "现在就是这个"
        UiText.SETTINGS_DL_PROBE_FOOTNOTE ->
            "测出来的数只代表刚才那一下：镜像会按 IP 限速，" +
            "不同时段能差十倍。真要判断，隔一会儿再测一次看看是不是同一个结论。"
        UiText.SETTINGS_DL_CONN_TITLE -> "同时下几个文件"
        UiText.SETTINGS_DL_CONN_AUTO_HINT -> "跟着代码里那套默认走。单独调过之后想退回，把上面开关打开就行。"
        UiText.SETTINGS_DL_CONN_SCOPE ->
            "这一项只管「同时下几个文件」。单个文件内部的分段不开放调整：" +
            "实测国内镜像对多段并发很敏感，段数开大反而慢，那个数写在下载器里不让人改。"
        UiText.SETTINGS_DL_PAR_TITLE -> "同时进行几个长任务"
        UiText.SETTINGS_DL_PAR_SCOPE ->
            "更高不开放：这三件事都要解压大量小文件，同时开太多反而互相抢盘。" +
            "真需要同时装很多个，先装完一个再点下一个，中间不用等它跑完。"
        UiText.SETTINGS_DL_MIRROR_TITLE -> "镜像到底是什么"
        UiText.SETTINGS_DL_MIRROR_HINT ->
            "镜像不是另一份内容，是同一批文件的另一台服务器。下载器按文件名与 sha1 校验，" +
            "镜像给的东西对不上就会被判失败并退回官方源，不会装上一个坏文件。"
        UiText.SETTINGS_DL_MIRROR_SHELL ->
            "游戏本体、libraries、assets 都走上面填的那个根。模组与整合包本来就是从 " +
            "Modrinth / CurseForge 直接下，这一项对它们没有影响。"
        UiText.SETTINGS_DL_MIRROR_FULL ->
            "游戏本体、libraries、assets 都走上面选的那条源。" +
            "模组与整合包本来就是从 Modrinth / CurseForge 直接下，没有国内镜像可用，" +
            "这一项对它们没有影响。"
        UiText.SETTINGS_DL_CURSE_TITLE -> "CurseForge API Key（可选）"
        UiText.SETTINGS_DL_CURSE_HINT ->
            "只在导出 CurseForge 格式的整合包时用到：靠它把包里的文件对上「哪个项目的哪个文件」，" +
            "写进 manifest.json 的 files 列表。不填也能导出，只是那份列表空着。"
        UiText.SETTINGS_DL_CURSE_LABEL -> "API Key"
        UiText.SETTINGS_DL_CURSE_PLACEHOLDER -> "粘贴 CurseForge 后台给你的那串字符"
        UiText.SETTINGS_DL_CURSE_SAVE -> "保存 Key"
        UiText.SETTINGS_DL_CURSE_WHY ->
            "为什么不内置一个：这个 Key 会随源码一起公开，轻则被刷爆额度，重则整个应用被封。" +
            "去 CurseForge 开发者后台（docs.curseforge.com 里的「Get an API key」）免费申请一个，填一次就行。" +
            "它只存在本机的设置文件里，不进安装包、不进仓库。"
        UiText.SETTINGS_PROBE_FASTEST -> "最快"
        UiText.SETTINGS_PROBE_MIRROR -> "国内镜像"
        UiText.SETTINGS_PROBE_HOME -> "官网"
        UiText.SETTINGS_PROBE_OFFICIAL -> "官方源"
        UiText.SETTINGS_SAVES_TITLE -> "自动备份存档"
        UiText.SETTINGS_SAVES_HINT ->
            "每次游戏正常退出后，把该备份的世界打成一个 zip 放进 platypus/saves-backup。" +
            "改完点下面的「保存」才生效。"
        UiText.SETTINGS_SAVES_ON -> "开"
        UiText.SETTINGS_SAVES_OFF_NOTE -> "关掉之后一份都不会自动备；手动备份（实例详情 → 存档与备份）不受影响。"
        UiText.SETTINGS_SAVES_INTERVAL_LABEL -> "间隔（小时）"
        UiText.SETTINGS_SAVES_KEEP_LABEL -> "每个世界留几份"
        UiText.SETTINGS_SAVES_WHEN_TITLE -> "什么时候备、备哪些"
        UiText.SETTINGS_SAVES_WHEN_HINT -> "这几条是刻意这么定的，不是漏了。"
        UiText.SETTINGS_SAVES_WHEN_TIME -> "时机"
        UiText.SETTINGS_SAVES_WHEN_TIME_NOTE -> "游戏正常退出之后；崩在启动阶段没进世界的那种不算，那时存档没变"
        UiText.SETTINGS_SAVES_WHEN_RULE -> "判据"
        UiText.SETTINGS_SAVES_WHEN_RULE_NOTE -> "按每个世界各自的「上次备份时间」算，不是全局一次 —— 新开的世界第一次就备"
        UiText.SETTINGS_SAVES_WHEN_SKIP -> "跳过"
        UiText.SETTINGS_SAVES_WHEN_SKIP_NOTE -> "目录里读不出 level.dat 的、文件数为 0 的（空目录）"
        UiText.SETTINGS_SAVES_WHEN_FAIL -> "失败"
        UiText.SETTINGS_SAVES_WHEN_FAIL_NOTE -> "某个世界备份失败只影响它自己，其余照备；失败时不会删它的旧备份"
        UiText.SETTINGS_SAVES_WHEN_RESTORE -> "还原"
        UiText.SETTINGS_SAVES_WHEN_RESTORE_NOTE -> "实例详情 →「存档与备份」里能看到并还原自动备份出来的 zip"
        UiText.SETTINGS_SAVES_TODO_TITLE -> "还没做的"
        UiText.SETTINGS_SAVES_TODO_HINT -> "没做的不摆控件。"
        UiText.SETTINGS_SAVES_TODO_TIMER -> "定时"
        UiText.SETTINGS_SAVES_TODO_TIMER_NOTE -> "只有「退出游戏后」这一个触发点，没有后台定时器 —— 启动器关着的时候不该在背后动文件"
        UiText.SETTINGS_SAVES_TODO_CLOUD -> "云备份"
        UiText.SETTINGS_SAVES_TODO_CLOUD_NOTE -> "只备到本机 platypus/saves-backup，没有上传"
        UiText.SETTINGS_SAVES_TODO_WHOLE -> "整目录"
        UiText.SETTINGS_SAVES_TODO_WHOLE_NOTE -> "一个世界一个 zip，不能把整个 saves/ 一次打包"
        UiText.SETTINGS_UI_THEME_TITLE -> "配色"
        UiText.SETTINGS_UI_THEME_HINT ->
            "「跟随系统」按你系统的深浅色挑：系统是深色走护眼的深色，系统是浅色走亮一点的蓝橙。" +
            "手动选过就记住你的选择，不再看系统。" +
            "改完立刻生效并记下来，这一页没有「保存」按钮。"
        UiText.SETTINGS_UI_THEME_TITLEBAR ->
            "窗口标题栏跟着当前这套配色换深浅：深色配色配深色标题栏，" +
            "浅色配色配浅色，切完立刻跟上。"
        UiText.SETTINGS_UI_MODE_TITLE -> "界面模式"
        UiText.SETTINGS_UI_MODE_HINT ->
            "两档看的是一份东西，只是收起来多少不一样。简洁模式把不常用的二级项收进「更多」，" +
            "启动页与版本设置页里也少几块；切回完整模式原样都在，盘上的实例、存档、模组一个字节不动。" +
            "改完立刻生效并记下来，这一页同样没有「保存」按钮。"
        UiText.SETTINGS_UI_MODE_FULL_NOTE -> "二级项全平铺；启动页能改目录、Java、内存；版本设置里有「高级」与「导出」"
        UiText.SETTINGS_UI_MODE_SIMPLE_NOTE -> "不常用的二级项收进「更多」；启动页只留身份、版本、启动；导出收成总览一行"
        UiText.SETTINGS_UI_SCALE_TITLE -> "界面缩放"
        UiText.SETTINGS_UI_SCALE_HINT ->
            "把整个启动器按比例放大或缩小，小屏幕看不清、大屏幕嫌空都能调。" +
            "系统自己的缩放不受影响，这一格是叠在它上面的：选 100% 就等于完全听系统的。" +
            "改完立刻生效并记下来，这一页没有「保存」按钮。"
        UiText.SETTINGS_UI_SCALE_RESET -> "恢复 100%"
        UiText.SETTINGS_UI_SCALE_SCOPE -> "只改大小，不改布局：简洁模式收起来的那些东西不会因为放大就露出来。"
        UiText.SETTINGS_UI_MOTION_TITLE -> "动效"
        UiText.SETTINGS_UI_MOTION_HINT ->
            "动效跟着上面那档模式走：简洁模式不留过渡（它同时当性能档用），" +
            "完整模式保留换页、副页面入栈那点过渡。原来那格「少动一点」已经去掉 —— " +
            "两个开关叠在一起，勾哪个都看不出差别，还容易以为没生效。改完立刻生效并记下来。"
        UiText.SETTINGS_UI_MOTION_SIMPLE -> "当前：简洁模式，界面切换与提示直接到位，不跑过渡动画。"
        UiText.SETTINGS_UI_MOTION_FULL -> "当前：完整模式，换页与副页面入栈带一点过渡。"
        UiText.SETTINGS_UI_TRAY_TITLE -> "关窗口时"
        UiText.SETTINGS_UI_TRAY_HINT ->
            "默认是「关了就是关了」：点右上角的 ×，进程结束，下载与游戏一并停下。" +
            "勾上这一格才会装上通知区那个图标，× 变成收起 —— 适合挂机下载或者把游戏留在后台的人。" +
            "开关本身也立刻落盘，关掉时托盘图标会当场卸掉，不留一个看不见的进程。"
        UiText.SETTINGS_UI_TRAY_ON -> "收进通知区"
        UiText.SETTINGS_UI_TRAY_ON_NOTE -> "已打开：× 只是把窗口收起来。要连进程一起退，在通知区图标上右键选「退出」。"
        UiText.SETTINGS_UI_TRAY_OFF_NOTE -> "已关闭：× 直接退出，不在通知区留图标。"
        UiText.SETTINGS_UI_KEYS_TITLE -> "键盘"
        UiText.SETTINGS_UI_KEYS_HINT ->
            "不管焦点停在哪，这些组合键都直接生效。表格是从顶栏那五项生成的，" +
            "以后加页面会自动多一行，不会出现「这里还写着旧顺序」的情况。"
        UiText.SETTINGS_UI_TODO_TITLE -> "还没做的"
        UiText.SETTINGS_UI_TODO_HINT -> "没做的不摆控件。"
        UiText.SETTINGS_UI_TODO_FONT -> "字号"
        UiText.SETTINGS_UI_TODO_FONT_NOTE -> "Material 3 默认五档，未提供整体缩放"
        UiText.SETTINGS_UI_TODO_NAV -> "导航"
        UiText.SETTINGS_UI_TODO_NAV_NOTE -> "左侧一级栏 + 选中项的二级项；二级项的选中状态随页面切换保留到本次运行结束"
        UiText.SETTINGS_UI_TODO_I18N -> "翻译范围"
        UiText.SETTINGS_UI_TODO_I18N_NOTE -> "导航、百宝箱与这一页已经是双语的；其余页面的正文仍是中文，一批一批往后搬"
        UiText.SETTINGS_OTHER_FILE_TITLE -> "设置文件"
        UiText.SETTINGS_OTHER_FILE_HINT -> "纯 JSON，可以直接用编辑器改；改坏了删掉它就会回到默认值。"
        UiText.SETTINGS_OTHER_NO_PATH -> "还没读到路径（可能是后端把设置存在别处）。"
        UiText.SETTINGS_OTHER_NEVER_SAVED -> "这次运行还没保存过。"
        UiText.SETTINGS_OTHER_MOVE_TITLE -> "换机迁移"
        UiText.SETTINGS_OTHER_MOVE_HINT ->
            "把这一份设置导成一个 JSON 文件带到别的机器上，或者从别人给的 JSON 里把偏好导过来。" +
            "导的是盘上那一份，这一页还没点保存的改动不跟走；账号、应用 ID、CurseForge Key 不在文件里。"
        UiText.SETTINGS_OTHER_EXPORT -> "导出设置…"
        UiText.SETTINGS_OTHER_IMPORT -> "导入设置…"
        UiText.SETTINGS_OTHER_BUSY -> "正在读写文件…"
        UiText.SETTINGS_OTHER_RESET_TITLE -> "恢复默认值"
        UiText.SETTINGS_OTHER_RESET_HINT -> "只是把输入框填回默认，要点「保存」才写进文件。"
        UiText.SETTINGS_PORTABLE_TITLE -> "便携模式"
        UiText.SETTINGS_PORTABLE_ON_HINT ->
            "这一份启动器不往系统用户目录写东西：设置、账号、实例清单都在下面这个目录里，" +
            "跟着启动器文件夹一起搬走或删掉。"
        UiText.SETTINGS_PORTABLE_DATA_DIR -> "数据目录"
        UiText.SETTINGS_PORTABLE_ON_HOWTO ->
            "想换回常规位置：关掉程序，删掉启动器目录里的 portable.txt（或取消环境变量 " +
            "PLATYPUS_PORTABLE）再打开。已经写在这份目录里的东西不会自己搬回去。"
        UiText.SETTINGS_PORTABLE_OFF_HINT -> "把启动器和它的数据装在一个文件夹里，不往 %APPDATA% 写东西，拷到 U 盘就能带走。"
        UiText.SETTINGS_PORTABLE_OFF_NOW -> "现在没用便携模式：设置、账号、实例清单放在游戏目录下的 platypus/ 里。"

        // ---- 实例详情页（docs/73 H3 第四批）----
        UiText.DETAIL_SECTION_OVERALL -> "总览"
        UiText.DETAIL_SECTION_LAUNCH -> "启动与 Java"
        UiText.DETAIL_SECTION_MODS -> "Mod"
        UiText.DETAIL_SECTION_PACKS -> "资源包与光影"
        UiText.DETAIL_SAVES_AND_BACKUPS -> "存档与备份"
        UiText.DETAIL_SECTION_ADV -> "高级"
        UiText.DETAIL_SECTION_EXPORT -> "导出整合包"
        UiText.DETAIL_UNKNOWN_REASON -> "未知原因"
        UiText.DETAIL_MERGE_FAILED -> "合并失败："
        UiText.DETAIL_RENAME_FAILED -> "改名失败："
        UiText.DETAIL_RENAME_CANCELLED -> "改名被取消。"
        UiText.DETAIL_MERGE_EMPTY -> "实例目录里没有需要合并的东西。"
        UiText.DETAIL_DELETE_FAILED -> "删除失败："
        UiText.DETAIL_DELETE_CANCELLED -> "删除被取消。"
        UiText.DETAIL_NO_BACKEND_DELETE -> "后端未装配：删不了实例。"
        UiText.DETAIL_CHECK_FAILED -> "检查失败："
        UiText.DETAIL_REPAIR_FAILED -> "补齐失败："
        UiText.DETAIL_REPAIR_DONE_VERIFYING -> "补完了，正在复核…"
        UiText.DETAIL_NO_BACKEND_NOTE -> "后端未装配：改不了备注。"
        UiText.DETAIL_NOTE_UNCHANGED -> "备注没有变化。"
        UiText.DETAIL_NOTE_SAVE_FAILED -> "备注没存上："
        UiText.DETAIL_BACKUP_PICK_TITLE -> "备份到"
        UiText.DETAIL_BACKUP_PACKING -> "正在打包…"
        UiText.DETAIL_BACKUP_FAILED -> "没备份成："
        UiText.DETAIL_BACKUP_CANCELLED -> "备份被取消了，没有写出完整的包。"
        UiText.DETAIL_NO_BACKEND_LOCK -> "后端未装配：改不了锁定状态。"
        UiText.DETAIL_LOCK_SAVE_FAILED -> "锁定状态没存上："
        UiText.DETAIL_LOCKED_ON -> "已锁上：这一版不会被误删，保存设置的按钮也会被拦下。"
        UiText.DETAIL_UNLOCKED -> "已解锁。"
        UiText.DETAIL_NO_BACKEND_SAVE -> "后端未装配：改不了实例设置。"
        UiText.DETAIL_SAVE_FAILED -> "保存失败："
        UiText.DETAIL_DELETE_FILE_TITLE -> "删掉这个文件？"
        UiText.DETAIL_DELETE_CONFIRM -> "删掉"
        UiText.DETAIL_CANCEL -> "算了"
        UiText.DETAIL_DELETE_INSTANCE_TITLE -> "删除这个实例？"
        UiText.DETAIL_DELETE_INSTANCE -> "删除这个实例"
        UiText.DETAIL_DELETING -> "删除中…"
        UiText.DETAIL_DELETE -> "删除"
        UiText.DETAIL_SAVES_TOO -> "连存档一起删（不可恢复）"
        UiText.DETAIL_HAS_MODS -> "目录里有 mods/。"
        UiText.DETAIL_BACK_TO_LAUNCH -> "← 返回启动页"
        UiText.DETAIL_LOCKED_BADGE -> "已锁定"
        UiText.DETAIL_LOADING -> "正在读实例目录…"
        UiText.DETAIL_RESOURCEPACK_DIR -> "资源包目录"
        UiText.DETAIL_RESOURCEPACKS_INSTALLED -> "已装资源包"
        UiText.DETAIL_SHADER_DIR -> "光影目录"
        UiText.DETAIL_SHADERS_INSTALLED -> "已装光影"
        UiText.DETAIL_PACKS_HINT -> "点一行就是启用 / 停用（改文件名成 .zip.disabled，文件还在原地）。先后顺序要在游戏的「选项 → 资源包」里调，启动器改不了那个顺序。"
        UiText.DETAIL_PACK_DIR_OPENED -> "已打开资源包目录。"
        UiText.DETAIL_OPEN_PACK_DIR -> "打开资源包目录"
        UiText.DETAIL_SHADER_DIR_OPENED -> "已打开光影目录。"
        UiText.DETAIL_OPEN_SHADER_DIR -> "打开光影目录"
        UiText.DETAIL_GO_DOWNLOAD_SHADERS -> "去下载光影"
        UiText.DETAIL_RESOURCEPACKS -> "资源包"
        UiText.DETAIL_SHADERS -> "光影"
        UiText.DETAIL_MEMORY_TITLE -> "内存与启动参数"
        UiText.DETAIL_MEMORY_HINT -> "内存这个数直接进 -Xmx：点「保存」写进实例，启动页左栏也是同一个数，两边改都算数。"
        UiText.DETAIL_JVM_ARGS_LABEL -> "额外 JVM 参数（一行一个，如 -XX:+UseG1GC）"
        UiText.DETAIL_JVM_ARGS_HINT -> "交给 java 本身，影响内存、GC、编码这类。不知道填什么就留空。"
        UiText.DETAIL_GAME_ARGS_LABEL -> "额外游戏参数（一行一个，如 --width 1280）"
        UiText.DETAIL_GAME_ARGS_HINT -> "交给游戏本体，影响窗口、画质这类（--width / --height / --fullscreen）。放到 JVM 那一栏不会生效，会直接启动失败。"
        UiText.DETAIL_ISOLATION -> "版本隔离"
        UiText.DETAIL_WHERE_TITLE -> "这个实例在哪"
        UiText.DETAIL_VERSION_DIR -> "版本目录"
        UiText.DETAIL_GAME_ROOT -> "游戏根目录"
        UiText.DETAIL_SAVES_MODS_AT -> "存档与模组在"
        UiText.DETAIL_INSTANCE_DIR_OPENED -> "已打开实例目录。"
        UiText.DETAIL_OPEN_INSTANCE_DIR -> "打开实例目录"
        UiText.DETAIL_SAVES_DIR_OPENED -> "已打开存档目录。"
        UiText.DETAIL_OPEN_SAVES_DIR -> "打开存档目录"
        UiText.DETAIL_SHARED_DIR -> "共享目录"
        UiText.DETAIL_SHARED_DIR_NOTE -> "libraries/ 与 assets/ 由所有实例共用（放不下第二份）。"
        UiText.DETAIL_SERVERS -> "多人服务器…"
        UiText.DETAIL_SCREENSHOTS -> "截图…"
        UiText.DETAIL_BACKUP_INSTANCE -> "备份整个实例…"
        UiText.DETAIL_NOTE_TITLE -> "备注"
        UiText.DETAIL_NOTE_INPUT_LABEL -> "备注（留空就是清掉）"
        UiText.DETAIL_SAVE_NOTE -> "保存备注"
        UiText.DETAIL_SAVING -> "保存中…"
        UiText.DETAIL_REVERT -> "还原"
        UiText.DETAIL_VERSION_FILES -> "版本文件"
        UiText.DETAIL_VERSION_JSON -> "版本 json"
        UiText.DETAIL_PRESENT -> "有"
        UiText.DETAIL_VERSION_JSON_MISSING -> "缺（这个实例起不来）"
        UiText.DETAIL_CLIENT_JAR_MISSING -> "缺（启动会报缺少客户端 jar）"
        UiText.DETAIL_INHERITS_FROM -> "继承自"
        UiText.DETAIL_LIBRARY_COUNT -> "库条目"
        UiText.DETAIL_REQUIRED_JAVA -> "需要的 Java"
        UiText.DETAIL_INTEGRITY_TITLE -> "检查文件完整性"
        UiText.DETAIL_INTEGRITY_HINT -> "按版本清单（含父版本）对一遍：client jar、资源索引、库、资源对象。只读本地，不联网；缺的坏的可以只补那几个，不用整份重下。"
        UiText.DETAIL_CHECK_SHA1 -> "检查（逐个算 sha1）"
        UiText.DETAIL_CHECK_FAST -> "快速检查（只比大小）"
        UiText.DETAIL_READING_MANIFEST -> "正在读版本清单…"
        UiText.DETAIL_MANIFEST_ENTRIES -> "清单条目"
        UiText.DETAIL_VERDICT -> "结论"
        UiText.DETAIL_MISSING_FILES -> "缺的文件"
        UiText.DETAIL_BROKEN_FILES -> "对不上的文件"
        UiText.DETAIL_TO_REPAIR -> "要补多少"
        UiText.DETAIL_STATE_MISSING -> "缺"
        UiText.DETAIL_STATE_BROKEN -> "坏"
        UiText.DETAIL_SIZE_ONLY_WARNING -> "这次只比了大小，同样大小的坏文件发现不了；想查细一点用「检查（逐个算 sha1）」。"
        UiText.DETAIL_CLEAR_RESULT -> "清掉结果"
        UiText.DETAIL_DISK_USAGE_TITLE -> "占了多少地方"
        UiText.DETAIL_ATTENTION -> "注意"
        UiText.DETAIL_SAVE -> "保存"
        UiText.DETAIL_JAVA_CURRENT -> "当前设置"
        UiText.DETAIL_JAVA_AUTO -> "没设，启动时按版本要求自动找"
        UiText.DETAIL_JAVA_RECOMMENDED -> "推荐"
        UiText.DETAIL_JAVA_PATH_LABEL -> "Java 可执行文件路径（留空 = 自动找）"
        UiText.DETAIL_JAVA_NONE_FOUND -> "本机没探测到 Java。去「设置 → 启动」那张卡里点「下载 Java」。"
        UiText.DETAIL_ISOLATION_FOLLOW -> "跟随设置里的默认"
        UiText.DETAIL_AFTER_SAVE -> "改完要点下面的「保存」才生效，下次启动游戏才用新目录。"
        UiText.DETAIL_MERGING -> "正在合并…"
        UiText.DETAIL_MERGE_TO_ROOT -> "复制到游戏根目录"
        UiText.DETAIL_MERGE_NOTE -> "复制而不是移动：原件留在实例目录里，想开回隔离随时能开。同名文件不会覆盖。"
        UiText.DETAIL_NONE -> "没有"
        UiText.DETAIL_NOTE_CLEARED -> "备注已清掉。"
        UiText.DETAIL_NOTE_SAVED -> "备注已保存。"
        UiText.DETAIL_COUNTING_DIR -> "正在统计目录…"
        UiText.DETAIL_ISOLATION_ON -> "开：这个实例自己一份存档、模组、配置"
        UiText.DETAIL_ISOLATION_OFF -> "关：与同目录下的其他版本共用一份"
        UiText.DETAIL_ISOLATION_ON_HINT -> "装模组、存档、改配置都只影响这一个实例。整合包把 mods/ 平铺在游戏根目录时，要关掉才看得见那些模组。"
        UiText.DETAIL_ISOLATION_NO_TOGGLE -> "这个目录不是 versions/<id> 的形状，开不开隔离都落在同一处，所以不给开关。"
        UiText.DETAIL_SHARED_NOTE -> "（与同目录其他版本共用）"
        UiText.DETAIL_REPAIRING -> "正在补齐…"
        UiText.INSTANCE_BACK -> "← 返回"
        UiText.INSTANCE_TITLE -> "版本选择"
        UiText.INSTANCE_INTRO -> "挑一个版本回启动页。扫描目录里已有的版本，或新建一个（下载 → 补 Java → 登记）；扫描只读，登记的实例才能改内存。"
        UiText.INSTANCE_ROOT_LABEL -> "游戏目录（.minecraft）"
        UiText.INSTANCE_PICK_ROOT_TITLE -> "选择游戏目录"
        UiText.INSTANCE_PICK -> "选择…"
        UiText.INSTANCE_SCAN -> "扫描"
        UiText.INSTANCE_FORM_CLOSE -> "收起新建"
        UiText.INSTANCE_FORM_OPEN -> "新建实例"
        UiText.INSTANCE_IMPORT -> "从别的启动器导入…"
        UiText.INSTANCE_PICK_BACKUP -> "选一份实例备份"
        UiText.INSTANCE_RESTORING -> "还原中…"
        UiText.INSTANCE_RESTORE -> "还原实例…"
        UiText.INSTANCE_SEARCH_LABEL -> "搜版本（名字、版本号、加载器、目录，用空格分词）"
        UiText.INSTANCE_SEARCH_CLEAR -> "清空"
        UiText.INSTANCE_GROUP_FLAT -> "不分段"
        UiText.INSTANCE_GROUP_SECTIONED -> "按组摆"
        UiText.INSTANCE_GROUP_EMPTY_HINT -> "还没有分组。卡片上的「分组」可以给实例归个类，之后这里能按组摆。"
        UiText.INSTANCE_GROUP_BATCH -> "批量分组…"
        UiText.INSTANCE_REGISTER_ALL -> "全部登记"
        UiText.INSTANCE_REGISTER_ALL_FILTERED -> "把搜到的全登记"
        UiText.INSTANCE_REGISTER_ALL_HINT -> "登记之后才能改内存与 Java，也会记住这一条。"
        UiText.INSTANCE_SECTION_UNGROUPED -> "未分组"
        UiText.INSTANCE_RENAME -> "改名…"
        UiText.INSTANCE_GROUP_NO_CHANGE -> "勾选的实例本来就分在这一组，没有改动。"
        UiText.INSTANCE_ERR_NO_REGISTRY -> "后端未装配：没法写实例登记。"
        UiText.INSTANCE_ERR_NO_PIN -> "后端未装配：没法保存收藏。"
        UiText.INSTANCE_ERR_NO_LOCK -> "后端未装配：没法保存锁定状态。"
        UiText.INSTANCE_ERR_NO_NOTE -> "后端未装配：没法保存备注。"
        UiText.INSTANCE_ERR_NO_GROUP -> "后端未装配：没法保存分组。"
        UiText.INSTANCE_ERR_NO_REMOVE -> "后端未装配：没法移除实例登记。"
        UiText.INSTANCE_ERR_NO_RESTORE -> "后端未装配：还原实例需要桌面端注入实例存储实现。"
        UiText.INSTANCE_ERR_NO_CREATE -> "后端未装配：新建实例需要桌面端注入 Java 与实例存储实现。"
        UiText.INSTANCE_FAIL_REGISTER -> "登记失败："
        UiText.INSTANCE_FAIL_SAVE -> "保存失败："
        UiText.INSTANCE_FAIL_PIN -> "收藏没存上："
        UiText.INSTANCE_FAIL_LOCK -> "锁定状态没存上："
        UiText.INSTANCE_FAIL_NOTE -> "备注没存上："
        UiText.INSTANCE_FAIL_GROUP -> "分组没存上："
        UiText.INSTANCE_FAIL_REMOVE -> "移除登记失败："
        UiText.INSTANCE_FAIL_RESTORE -> "没还原成："
        UiText.INSTANCE_FAIL_COPY -> "没复制成："
        UiText.INSTANCE_RESTORE_CANCELLED -> "还原被取消了，没有解出任何东西。"
        UiText.INSTANCE_COPY_CANCELLED -> "复制被取消了，已经拷过去的那份留在 versions/ 下，可以手动删掉。"
        UiText.INSTANCE_NEED_ROOT_FOR_DELETE -> "先在上面填游戏目录，才知道要删的是哪个路径。"
        UiText.INSTANCE_NEED_ROOT_FOR_CREATE -> "先填一个游戏目录，比如 D:/mc-test。"
        UiText.INSTANCE_NEED_VERSION -> "先填一个版本号，比如 1.20.1。"
        UiText.INSTANCE_CREATE_CANCELLED -> "已取消，已经下好的文件会跳过。"
        UiText.INSTANCE_STEP_PREPARING -> "准备中…"
        UiText.INSTANCE_DELETE_TITLE -> "删除实例文件？"
        UiText.INSTANCE_DELETE_SAVES_TOO -> "连存档一起删（不可恢复）"
        UiText.INSTANCE_DELETE_MODS -> "目录里有 mods/。"
        UiText.INSTANCE_DELETE_DELETING -> "删除中…"
        UiText.INSTANCE_DELETE_CONFIRM -> "删除"
        UiText.INSTANCE_CANCEL -> "取消"
        UiText.INSTANCE_NEW_TITLE -> "新建实例"
        UiText.INSTANCE_NEW_NEED_DIR -> "先在上面填游戏目录。"
        UiText.INSTANCE_NEW_NAME_LABEL -> "实例名（留空就用版本号）"
        UiText.INSTANCE_NEW_HINT -> "会下载原版客户端、库与资源，按需补 Java 运行时，最后登记成实例。本地已有该版本时不会重下。"
        UiText.INSTANCE_NEW_BUSY -> "正在创建…"
        UiText.INSTANCE_NEW_CREATE -> "创建"
        UiText.INSTANCE_NEW_FOLD -> "收起"
        UiText.INSTANCE_VERSION_LABEL -> "版本号（点下面的按钮选，或自己填）"
        UiText.INSTANCE_VERSION_LOADING -> "读取中…"
        UiText.INSTANCE_VERSION_RELOAD -> "刷新清单"
        UiText.INSTANCE_VERSION_READING -> "正在读版本清单…"
        UiText.INSTANCE_VERSION_EMPTY -> "版本清单是空的。上面照样能手填版本号。"
        UiText.INSTANCE_CARD_LAUNCH -> "去启动"
        UiText.INSTANCE_CARD_DETAILS -> "详情"
        UiText.INSTANCE_CARD_COPY -> "复制…"
        UiText.INSTANCE_CARD_DELETE -> "删除文件…"
        UiText.INSTANCE_CARD_GROUP -> "分组"
        UiText.INSTANCE_CARD_REGROUP -> "改组"
        UiText.INSTANCE_CARD_REMOVE -> "移除登记"
        UiText.INSTANCE_CARD_REGISTER -> "登记成实例"
        UiText.INSTANCE_CARD_ADD_NOTE -> "加备注"
        UiText.INSTANCE_UNKNOWN_ERROR -> "未知错误"
        UiText.INSTANCE_LOADER_VANILLA -> "原版"
        UiText.INSTANCE_LOADER_OTHER -> "其他"
        UiText.INSTANCE_STEP_IDLE -> "准备中"
        UiText.INSTANCE_STEP_PLANNING -> "解析版本元数据"
        UiText.INSTANCE_STEP_DOWNLOADING -> "下载游戏文件"
        UiText.INSTANCE_STEP_JAVA_CHECK -> "检查 Java 运行时"
        UiText.INSTANCE_STEP_JAVA_INSTALL -> "下载 Java 运行时"
        UiText.INSTANCE_STEP_LOADER -> "安装 Fabric 加载器"
        UiText.INSTANCE_STEP_REGISTERING -> "登记实例"
        UiText.INSTANCE_STEP_DONE -> "完成"
        UiText.LAUNCH_ERR_NO_BACKEND -> "后端未装配：启动页需要桌面端注入 Java 探测与游戏运行实现。"
        UiText.LAUNCH_INTRO -> "点一张卡就是选定它；身份在左边那一排 —— 正版 / 离线 / 第三方，不用进二级菜单找。"
        UiText.LAUNCH_MANAGE -> "管理版本…"
        UiText.LAUNCH_ADV_EXPAND -> "游戏目录与 Java（点开改）"
        UiText.LAUNCH_ADV_COLLAPSE -> "收起游戏目录与 Java"
        UiText.LAUNCH_JAVA_TITLE -> "Java 运行时"
        UiText.LAUNCH_JAVA_INSTALLING -> "补 Java 中…"
        UiText.LAUNCH_JAVA_DETECTING -> "探测中…"
        UiText.LAUNCH_JAVA_REDETECT -> "重新探测"
        UiText.LAUNCH_JAVA_NOT_DETECTED -> "还没有探测。"
        UiText.LAUNCH_JAVA_DETECTING_HINT -> "正在探测本机 Java…"
        UiText.LAUNCH_FAIL_JAVA_DETECT -> "探测 Java 失败："
        UiText.LAUNCH_FAIL_JAVA_INSTALL -> "补 Java 失败："
        UiText.LAUNCH_JAVA_NONE -> "没有找到任何 Java。可以点上面的「自动补 Java」现下一个。"
        UiText.LAUNCH_QUICK_SERVER_LABEL -> "直连服务器（留空 = 停在主菜单）"
        UiText.LAUNCH_QUICK_SERVER_HINT -> "填 192.168.1.10:54321 这种地址，启动后直接进那个世界。"
        UiText.LAUNCH_QUICK_SERVER_SET -> "启动后跳过主菜单，直连这个地址。"
        UiText.LAUNCH_QUICK_SERVER_FALLBACK -> "这个版本的版本文件里没有 --quickPlayMultiplayer（1.20 起才有），启动时会改用 --server/--port 直连，效果一样（同样跳过主菜单）。"
        UiText.LAUNCH_QUICK_WORLD_CLEAR -> "不进了"
        UiText.LAUNCH_QUICK_WORLD_UNSUPPORTED -> "这个版本的版本文件里没有 --quickPlaySingleplayer（1.20 起才有），进去会停在主菜单；世界本身不受影响。"
        UiText.LAUNCH_QUICK_WORLD_WINS -> "上面填了直连地址，这次以存档为准 —— 两个一起给游戏不知道听谁的。"
        UiText.LAUNCH_LOG_FILTERED -> "筛出的日志"
        UiText.LAUNCH_LOG_ALL -> "日志"
        UiText.LAUNCH_COPY -> "复制"
        UiText.LAUNCH_EXPORT -> "导出"
        UiText.LAUNCH_OPEN_CRASH_DIR -> "打开崩溃报告目录"
        UiText.LAUNCH_EXPORT_NO_INSTANCE -> "没有选中实例，无法确定导出位置。"
        UiText.LAUNCH_EXPORT_EMPTY -> "日志是空的，没有可导出的内容。"
        UiText.LAUNCH_FAIL_MKDIR -> "建不了目录："
        UiText.LAUNCH_FAIL_EXPORT -> "导出失败："
        UiText.LAUNCH_CRASH_NO_INSTANCE -> "没有选中实例，无法定位崩溃报告目录。"
        UiText.LAUNCH_FAIL_READ -> "读取失败："
        UiText.LAUNCH_CRASH_COLLAPSE -> "收起全文"
        UiText.LAUNCH_CRASH_EXPAND -> "查看全文"
        UiText.LAUNCH_CRASH_COPY_ALL -> "复制全文"
        UiText.LAUNCH_CRASH_REPORT_FULL -> "崩溃报告全文"
        UiText.LAUNCH_OPEN_DIR -> "打开目录"
        UiText.LAUNCH_STARTING_GAME -> "正在启动游戏"
        UiText.LAUNCH_CURRENT_STEP -> "当前步骤"
        UiText.LAUNCH_PROGRESS -> "启动进度"
        UiText.LAUNCH_CANCEL -> "取消启动"
        UiText.LAUNCH_STATUS_IDLE -> "未启动"
        UiText.LAUNCH_FAIL_LAUNCH -> "启动失败："
        UiText.LAUNCH_NOT_SELECTED -> "还没选版本"
        UiText.LAUNCH_NOT_SELECTED_HINT -> "右边点一张版本卡片挑一个，或者点「管理版本…」去装新的。"
        UiText.LAUNCH_OFFLINE_NAME -> "离线用户名"
        UiText.LAUNCH_OFFLINE_NAME_HINT -> "点「启动」会记住这个名字。"
        UiText.LAUNCH_BTN_RUNNING -> "这个版本正在运行"
        UiText.LAUNCH_BTN_STARTING -> "启动中…"
        UiText.LAUNCH_BTN_LAUNCH -> "启动游戏"
        UiText.LAUNCH_BTN_STOP -> "结束这个版本的游戏"
        UiText.LAUNCH_BTN_STARTING_WAIT -> "正在启动…"
        UiText.LAUNCH_TAG_RUNNING -> "运行中"
        UiText.LAUNCH_TAG_CURRENT -> "当前"
        UiText.LAUNCH_TILE_RUNNING_HINT -> "正在运行。点「结束游戏」会让它正常退出并存盘。"
        UiText.LAUNCH_STOP_GAME -> "结束游戏"
        UiText.LAUNCH_VERSION_SETTINGS -> "版本设置"
        UiText.LAUNCH_ID_MS_TITLE -> "正版账号"
        UiText.LAUNCH_ID_MS_DETAIL -> "微软账号登录，uuid 与皮肤都是官方的，能进正版服。"
        UiText.LAUNCH_ID_AUTH_TITLE -> "外置登录"
        UiText.LAUNCH_ID_AUTH_DETAIL -> "皮肤站账号（Authlib-Injector），LittleSkin 这类服认它。"
        UiText.LAUNCH_ID_OFFLINE_TITLE -> "离线模式"
        UiText.LAUNCH_ID_OFFLINE_DETAIL -> "不联网、名字随便起；别人看到的是默认皮肤。"
        UiText.LAUNCH_ID_TAB_MS -> "正版"
        UiText.LAUNCH_ID_TAB_OFFLINE -> "离线"
        UiText.LAUNCH_ID_TAB_AUTH -> "第三方"
        UiText.LAUNCH_ID_EMPTY_AUTH -> "还没有外置登录的账号。去「设置 → 账号」填一个认证服务器。"
        UiText.LAUNCH_ID_EMPTY_MS -> "还没有登录过微软账号。去「设置 → 账号」加一个。"
        UiText.LAUNCH_ID_KIND_AUTH -> "外置登录"
        UiText.LAUNCH_ID_KIND_MS -> "微软账号"
        UiText.LAUNCH_ID_ADD_AUTH -> "添加外置登录 →"
        UiText.LAUNCH_ID_MANAGE -> "管理账号 →"
        UiText.LAUNCH_ID_PICKED -> "已选"
        UiText.LAUNCH_ID_PICK -> "选这个"
        UiText.LAUNCH_BLOCK_NO_SELECTION -> "还没选版本。在右边点一张版本卡片。"
        UiText.LAUNCH_STAGE_VERIFY_MS -> "正在验证正版账号"
        UiText.LAUNCH_STAGE_VERIFY_AUTH -> "正在验证外置登录账号"
        UiText.LAUNCH_STAGE_PREPARE_AUTH -> "正在准备外置登录"
        UiText.LAUNCH_STAGE_STARTED -> "已启动"
        UiText.LAUNCH_STAGE_STOPPING -> "正在停止"
        UiText.LAUNCH_STAGE_CANCELLING -> "正在取消"
        UiText.LAUNCH_FAIL_AUTH_MS -> "正版账号验证失败："
        UiText.LAUNCH_FAIL_AUTH_EXTERNAL -> "外置登录验证失败："
        UiText.LAUNCH_FAIL_AUTH_SETUP -> "外置登录准备失败："
        UiText.LAUNCH_AUTH_SETUP_RETRY -> "去「设置 → 账号」重新登录一次。"
        UiText.LAUNCH_BACKUP_FAILED -> "自动备份没做成"
        UiText.LAUNCH_BACKUP_DONE -> "已自动备份存档"
        UiText.LAUNCH_TITLE_VERSION -> "版本"
        UiText.LAUNCH_EMPTY_ROOT_HEAD -> "这个目录里没扫到版本。点右上角「管理版本…」去下载、或者换个目录 ——"
        UiText.LAUNCH_EMPTY_ROOT_IN_PLACE -> "目录在下面的「游戏目录与 Java」里改。"
        UiText.LAUNCH_EMPTY_ROOT_ELSEWHERE -> "目录在「设置 → 启动 → 游戏目录」里改。"
        UiText.LAUNCH_JAVA_MANAGED -> "启动器托管"
        UiText.HELP_INTRO -> "每一章只讲「这件事该点哪里」。想知道为什么这么设计，去看源码里的注释（那是写给改代码的人看的）。"

        // ---- 联机页（docs/73 H3 第八批）----
        UiText.LINK_INTRO ->
            "同一个局域网里不用来这一页 —— 游戏里「对局域网开放」就够了。" +
                "这里管的是「不在一个网里也能一起玩」，还有自己开的服务器。"
        UiText.LINK_TAB_LOCAL -> "本地联机"
        UiText.LINK_TAB_SERVER -> "服务器"
        UiText.LINK_CROSS_TITLE -> "跨网直连（公网 IP + 端口映射）"
        UiText.LINK_CROSS_BADGE -> "不用装东西"
        UiText.LINK_CROSS_INTRO ->
            "不用装陶瓦的两条路：对方有公网 IPv6 时直接给他「[IPv6]:端口」；" +
                "只有公网 IPv4 时，得先在自家路由器上把这个端口映射到本机，再把「公网IP:端口」给他。" +
                "两条都要游戏先「对局域网开放」，端口填聊天栏里那串数字。"
        UiText.LINK_PORT_LABEL -> "端口"
        UiText.LINK_PORT_RELOAD -> "重新读取网卡"
        UiText.LINK_PORT_NOTE -> "游戏里「对局域网开放」后聊天栏写的那串数字。"
        UiText.LINK_PORT_INVALID -> "端口要填 1–65535 的数字。"
        UiText.LINK_NO_PUBLIC_ADDR ->
            "这台机器读不到公网地址：没有公网 IPv6，网卡上也没有公网 IPv4" +
                "（家用宽带通常就是这样，本机只有一个 192.168.x.x）。" +
                "先把局域网这条路走通，跨网络就用上面的陶瓦。"
        UiText.LINK_IPV6_HINT -> "公网 IPv6｜对方也有 IPv6 时，把下面这条发过去就能进，不用动路由器。"
        UiText.LINK_IPV6_ADDR -> "公网 IPv6 地址"
        UiText.LINK_IPV4_ADDR -> "公网 IPv4 地址"
        UiText.LINK_DIRECT_ADDR -> "直连地址"
        UiText.LINK_LAN_FALLBACK_HOST -> "本机在局域网里的那个地址"
        UiText.LINK_CARRIER_NAT ->
            "检测到运营商级 NAT 地址（100.64.x.x）：路由器上映射了也对不上外网，" +
                "要么找运营商要公网 IP，要么用上面的陶瓦。"
        UiText.LINK_PROGRAM_TITLE -> "本地程序联机"
        UiText.LINK_PROGRAM_BADGE -> "拉起一个程序"
        UiText.LINK_PROGRAM_INTRO ->
            "这张卡的用途是「手上还有一个别的客户端，想和这边一起开」。" +
                "这里只做最直接的部分：记住那个 exe，点一下就起来。"
        UiText.LINK_PROGRAM_LABEL -> "程序路径（.exe）"
        UiText.LINK_PROGRAM_PICK -> "选要联机启动的程序"
        UiText.LINK_PROGRAM_RESET -> "重置"
        UiText.LINK_PROGRAM_NO_BACKEND -> "后端没装配，起不了外部程序。"
        UiText.LINK_PROGRAM_NOT_FILE -> "这个路径下没有文件，先用「选择…」挑一个。"
        UiText.LINK_PROGRAM_STARTING -> "正在启动…"
        UiText.LINK_PROGRAM_START -> "启动这个程序"
        UiText.LINK_PROGRAM_CANCELLED -> "启动被取消了。"
        UiText.LINK_MANUAL_TITLE -> "手动填地址"
        UiText.LINK_MANUAL_INTRO ->
            "知道对方地址（比如他在群里发的 xxx.xxx:25565）就直接填，" +
                "点「直接进」会用官方的直接连接参数把游戏拉起来，跳过主菜单。"
        UiText.LINK_ADDR_LABEL -> "地址（如 mc.example.com:25565）"
        UiText.LINK_ADDR_INVALID -> "看不懂这个地址，要么填 IP，要么填 IP:端口。"
        UiText.LINK_ADDR_RESOLVE -> "解析并复制"
        UiText.LINK_ADDR_PLAY -> "直接进"
        UiText.LINK_QUICKPLAY_TITLE -> "「直接进」是怎么做到的"
        UiText.LINK_QUICKPLAY_INTRO ->
            "用的是游戏自带的 --quickPlayMultiplayer（1.20 起才有）或者老式的 --server / --port，都是官方参数。" +
                "不自己实现协议栈：绕过游戏连进去会丢皮肤、丢会话，和大部分模组不兼容。"
        UiText.LINK_SERVER_NO_BACKEND -> "后端没装配，读不到服务端登记。"
        UiText.LINK_SERVER_READ_FAILED -> "读服务端登记失败："
        UiText.LINK_MY_SERVERS -> "我开的服务器"
        UiText.LINK_MY_SERVERS_NOTE -> "这里只管开与关。「下载 → 服务端」那一栏负责装。"
        UiText.LINK_SERVER_EMPTY -> "还没有登记过的服务端。去「下载 → 服务端」装一个。"
        UiText.LINK_REFRESH_LIST -> "刷新列表"
        UiText.LINK_CONSOLE -> "控制台"
        UiText.LINK_RUNNING -> "运行中"
        UiText.LINK_STOPPED -> "已停止"
        UiText.LINK_CONSOLE_EMPTY -> "刚起来，还没有输出。"
        UiText.LINK_COMMAND_LABEL -> "命令（例如 list、op 名字）"
        UiText.LINK_SEND -> "发送"
        UiText.LINK_JOIN_OTHERS -> "进别人的服务器"
        UiText.LINK_JOIN_OTHERS_NOTE -> "填对方给你的地址。点「直接进」会用官方参数把游戏拉起来。"
        UiText.LINK_STARTBAT_TITLE -> "用 start.bat 自己开的服不会出现在上面"
        UiText.LINK_STARTBAT_NOTE ->
            "这里只认通过本启动器起的进程：命令能直进它的标准输入，输出能读到。" +
                "自己用脚本开的服要接管，得靠 RCON 连进去 —— 那件事还没做。"
        UiText.LINK_FORGET_NO_BACKEND -> "后端没装配，删不了登记。"
        UiText.LINK_FORGET_FAILED -> "从登记里去掉失败："
        UiText.LINK_START_SERVER -> "开服"
        UiText.LINK_STOP_SERVER -> "关服"
        UiText.LINK_CONFIG -> "配置"
        UiText.LINK_DIR -> "目录"
        UiText.LINK_FROM_LIST -> "从列表去掉"
        UiText.LINK_PLAYERS -> "在线玩家"
        UiText.LINK_CHECK_ONLINE -> "看谁在线"
        UiText.LINK_REFRESH -> "刷新"
        UiText.LINK_NOBODY_ONLINE -> "现在没人在线。"
        UiText.LINK_KICK -> "踢下线"
        UiText.LINK_KICK_NOTE -> "只能踢自己开的服务端。陶瓦联机的房间里没有成员表，别人的服务器也不给你这个权限。"
        UiText.LINK_PLAYERS_EMPTY_REPLY -> "服务端没给回执，没问出来。过一秒再点一次。"
        UiText.LINK_PLAYERS_STDIN -> "这条走的是标准输入，没有回执 —— 去下面的控制台里看 list 的输出。"
        UiText.LINK_PLAYERS_NOT_RUNNING -> "服务端已经不在跑了。"
        UiText.LINK_LAN_ADDR -> "局域网地址"
        UiText.LINK_IPV6_ROW -> "公网 IPv6，对方也有 IPv6 时可以直接连"
        UiText.LINK_IPV4_ROW -> "公网 IPv4，做完端口映射后对方才能连进来"
        UiText.LINK_COPY_ADDR -> "复制地址"
        UiText.DETAIL_DATAPACKS -> "数据包"

        // ---- 实例详情 · 已装模组（docs/73 H3 第九批）----
        UiText.MOD_SCANNING -> "正在扫描 mods 目录…"
        UiText.MOD_NOT_SCANNED_YET -> "还没有读到 mods 目录。"
        UiText.MOD_NO_MODS_DIR -> "还没有 mods/，装第一个模组时会自动建。"
        UiText.MOD_UPDATE_CHECKING -> "检查中…"
        UiText.MOD_CHECK_UPDATES -> "检查更新"
        UiText.MOD_EXIT_PICK -> "退出多选"
        UiText.MOD_PICK_UPDATES -> "多选更新"
        UiText.MOD_PICK_ALL -> "全选可更新"
        UiText.MOD_UNPICK_ALL -> "取消全选"
        UiText.MOD_UPDATING -> "更新中…"
        UiText.MOD_CONFLICT_CHECKING -> "查冲突…"
        UiText.MOD_CHECK_CONFLICTS -> "查冲突"
        UiText.MOD_GO_DOWNLOAD -> "去下载 Mod"
        UiText.MOD_RESCAN -> "重新扫描"
        UiText.MOD_UPDATE_FAILED -> "检查更新失败："
        UiText.MOD_CONFLICT_FAILED -> "查冲突失败："
        UiText.MOD_NOTHING_PICKED -> "没有勾上可更新的模组。"
        UiText.MOD_BATCH_FAILED -> "批量更新失败："
        UiText.MOD_BATCH_LIST_FAILED -> "这些没更新成功："
        UiText.MOD_EMPTY_HINT -> "这个实例还没有模组。去「下载 → Mod」搜一个装进来，或者点上面的「重新扫描」。"
        UiText.MOD_ALL_DISABLED_HINT -> "这个实例的模组全部停用了。点上面分组里的条目或「启用」就能恢复。"
        UiText.MOD_LEGACY_NOTE -> "搬过去是复制：不覆盖同名文件，共享目录原件不删。"
        UiText.MOD_ADOPT -> "搬进这个实例"
        UiText.MOD_PICKED_IN_QUEUE -> "已选入更新队列"
        UiText.MOD_PICK_TO_QUEUE -> "点这条选入更新队列"
        UiText.MOD_UNKNOWN_ON_MODRINTH -> "Modrinth 不认识这个文件"
        UiText.MOD_NO_COMPATIBLE -> "没有适配当前版本的更新"
        UiText.MOD_COLLAPSE -> "收起"
        UiText.MOD_EXPAND -> "展开"
        UiText.MOD_DISABLED_EXPLAIN -> "停用 = 文件名改成 .jar.disabled，游戏不会加载它。点条目或右边的「启用」就能恢复。"
        UiText.MOD_CONFLICT_SOURCE -> "来源是模组作者在 Modrinth 上写的「不兼容」声明，不是启动器猜的。功能重复的模组也会这么标，两个都装着不一定崩 —— 但作者这么说，出问题先从这里排查。"
        UiText.MOD_CONFLICT_NONE_TITLE -> "作者声明的模组冲突（没有两个都装着的）"
        UiText.MOD_CONFLICT_MUTUAL -> "（双方都声明了）"
        UiText.MOD_KNOW -> "知道了"
        UiText.MOD_NEW_VERSION -> "新版"
        UiText.MOD_INSTALL_FAILED -> "没装成："
        UiText.MOD_INSTALL_CANCELLED -> "安装已取消"
        UiText.MOD_NO_GAME_VERSION -> "这个实例没记游戏版本，不知道给哪个版本查更新，会把别的版本的包当成「最新」。"
        UiText.MOD_NOTHING_TO_CHECK -> "没有可检查的 .jar（停用的模组不算）。"
        UiText.MOD_CONFLICT_NOTHING -> "mods/ 里没有启用的 .jar，没什么可查的。"
        UiText.MOD_CONFLICT_POTENTIAL_ONLY -> "两个都装着的不兼容没发现；另有作者提到但没装的，列在卡片里。"
        UiText.MOD_OLD_NOT_DISABLED -> "旧版没停用："
        UiText.MOD_ADOPT_FAILED -> "搬模组失败："
        UiText.MOD_ONE_FAILED -> "失败"

        // ---- 实例详情 · 存档与备份（docs/73 H3 第十批）----
        UiText.SAVES_TITLE -> "存档"
        UiText.SAVES_BACK_TO_DETAIL -> "← 返回详情"
        UiText.SAVES_OPEN_BACKUP_DIR -> "打开备份目录"
        UiText.SAVES_BACKUP_DIR_OPENED -> "已打开备份目录。"
        UiText.SAVES_IMPORT_PACK -> "导入存档包…"
        UiText.SAVES_IMPORT_PICKER_TITLE -> "选一个世界 zip 导进来"
        UiText.SAVES_READING_DIR -> "正在读存档目录"
        UiText.SAVES_SECTION_DIR -> "存档目录"
        UiText.SAVES_SECTION_WORLDS -> "世界"
        UiText.SAVES_SECTION_AUTOBACKUP -> "自动备份"
        UiText.SAVES_SECTION_BACKUPS -> "备份"
        UiText.SAVES_EMPTY_NO_DIR -> "这个实例还没有存档目录。进一次游戏、新建一个世界，这里就会有了。"
        UiText.SAVES_EMPTY_NO_WORLDS -> "存档目录是空的。"
        UiText.SAVES_AUTOBACKUP_OFF ->
            "自动备份是关着的。每次游戏正常退出后不会自动备份，上面那些备份都是手动做的。要打开就去「设置 → 存档」。"
        UiText.SAVES_AUTOBACKUP_SETTINGS_NOTE -> "间隔与份数在「设置 → 存档」里改。"
        UiText.SAVES_NO_BACKUPS -> "还没有备份。备份是一个独立的 zip，删了世界也能从它还原回来。"
        UiText.SAVES_DELETE_TITLE -> "删除这个存档？"
        UiText.SAVES_DELETE_BACKUP -> "备份并删除"
        UiText.SAVES_BACKUP_BUTTON -> "备份"
        UiText.SAVES_SETTINGS_BUTTON -> "设置…"
        UiText.SAVES_LAUNCH_WORLD -> "进这个世界"
        UiText.SAVES_RESTORE_MORE -> "还原…"
        UiText.SAVES_RESTORE -> "还原"
        UiText.SAVES_FIELD_NAME -> "世界名"
        UiText.SAVES_NAME_BLANK_HINT -> "留空就不改这一项。"
        UiText.SAVES_NAME_SET_HINT -> "游戏世界列表里显示的就是这个名字。"
        UiText.SAVES_FIELD_GAMETYPE -> "游戏模式"
        UiText.SAVES_FIELD_DIFFICULTY -> "难度"
        UiText.SAVES_HARDCORE_TITLE -> "硬核模式"
        UiText.SAVES_HARDCORE_NOTE -> "打开后死亡会锁死这个世界，游戏中改不回来。"
        UiText.SAVES_CHEATS_TITLE -> "允许作弊"
        UiText.SAVES_CHEATS_NOTE -> "打开后可以用命令，也可以随时在游戏里关掉。"
        UiText.SAVES_SEED_NOTE ->
            "种子、生成器、地形类型改不了：那是世界生成时用掉的，改了已经生成过的区块不会重算，" +
                "只会让人以为换了一张图。要换地形就在游戏里新建一个世界。"
        UiText.SAVES_RESTORE_NAME_LABEL -> "还原成哪个名字"
        UiText.SAVES_RESTORE_NAME_SAME -> "就是存档目录里的世界文件夹名。"
        UiText.SAVES_RESTORE_OVERWRITE_WARN -> "不勾的话这一步会失败并提示你换个名字 —— 那个世界里可能有别的进度。"
        UiText.SAVES_EDIT_READING_TITLE -> "读这个世界的设置…"
        UiText.SAVES_UNKNOWN_META -> "读不出元数据"
        UiText.SAVES_NO_RECORD -> "没有记录"
        UiText.SAVES_HARDCORE -> "硬核"
        UiText.SAVES_GAME_TYPE_UNKNOWN -> "游戏模式未知"
        UiText.SAVES_ACTION_FAILED -> "操作失败："
        UiText.SAVES_ACTION_CANCELLED -> "操作被取消了，列表已刷新。"
        UiText.SAVES_WRITE_UNREADABLE -> "写进去了，但读不回来："
        // ---- 下载页（docs/73 H3 第十一批）----
        UiText.DOWNLOADS_TITLE -> "下载"
        UiText.DOWNLOADS_SUBTITLE_HEAD -> "选一个版本点「一键安装」：下载原版文件、按需补 Java 运行时、登记成实例，完成后直接去启动。"
        UiText.DOWNLOADS_SUBTITLE_TAIL -> "文件按 sha1 校验，已存在的会跳过，可以中断后再来一次。"
        UiText.DOWNLOADS_ONLY_STABLE -> "只看稳定版"
        UiText.DOWNLOADS_COLLAPSE -> "收起版本列表"
        UiText.DOWNLOADS_PICK_LOADER -> "选 loader 版本"
        UiText.DOWNLOADS_NEED_STABLE -> "勾上稳定版才有的选"
        UiText.DOWNLOADS_DIR_LABEL -> "目标目录（会当作 .minecraft 用）"
        UiText.DOWNLOADS_DIR_PICK -> "选择游戏目录"
        UiText.DOWNLOADS_ELLIPSIS -> "选择…"
        UiText.DOWNLOADS_VERSION_LABEL -> "版本号（可手填，如 1.20.1）"
        UiText.DOWNLOADS_CANCEL -> "取消"
        UiText.DOWNLOADS_FILTER_LABEL -> "在版本列表里过滤"
        UiText.DOWNLOADS_LIST_LOADING -> "正在拉取版本列表…"
        UiText.DOWNLOADS_LIST_FAILED -> "拉取版本列表失败"
        UiText.DOWNLOADS_RETRY_STEP -> "重试这一步"
        UiText.DOWNLOADS_RETRY_NOTE -> "已下好的文件会跳过，不会从头再来。"
        UiText.DOWNLOADS_STATUS_STUCK -> "安装卡住了"
        UiText.DOWNLOADS_STATUS_DONE -> "装好了"
        UiText.DOWNLOADS_STATUS_RUNNING -> "正在下载安装"
        UiText.DOWNLOADS_GO_LAUNCH -> "去启动"
        UiText.DOWNLOADS_SOURCE_MIRROR -> "镜像"
        UiText.DOWNLOADS_SOURCE_OFFICIAL -> "官方源"
        UiText.DOWNLOADS_HINT_BACKEND -> "后端未装配：一键安装需要桌面端注入 Java 与实例存储实现。"
        UiText.DOWNLOADS_HINT_NO_DIR -> "先填一个目标目录，比如 D:/mc-test。"
        UiText.DOWNLOADS_HINT_NO_VERSION -> "先选或手填一个版本号，比如 1.20.1。"
        UiText.DOWNLOADS_LOADER_NO_GAME -> "先选一个原版版本"
        // ---- 服务端页（docs/73 H3 第十二批）----
        UiText.SERVER_BUSY -> "现在还有别的长任务在跑，等它结束再试。"
        UiText.SERVER_CANCELLED -> "已取消。已经下到一半的 server.jar 还在，再点一次会接着下。"
        UiText.SERVER_NO_BACKEND_JAVA -> "后端没装配，探测不了 Java。"
        UiText.SERVER_DETECT_JAVA_FAILED -> "探测 Java 失败"
        UiText.SERVER_NO_BACKEND_REGISTRY -> "后端没装配，服务端登记不可用（这次装完只在本次运行里能用）。"
        UiText.SERVER_MANIFEST_FAILED -> "拉取版本列表失败"
        UiText.SERVER_HINT_NO_DIR -> "先填一个保存目录，比如 D:/mc-server。"
        UiText.SERVER_HINT_NO_VERSION -> "先选一个版本号，比如 1.20.1。"
        UiText.SERVER_HINT_BAD_MEMORY -> "内存填 512–32768 之间的整数（单位 MB）。"
        UiText.SERVER_TITLE -> "服务端"
        UiText.SERVER_SUBTITLE ->
            "下一个能直接开的服务端，顺手写好 eula.txt 和双击就能开的启动脚本。" +
            "十一种核心：原版走 Mojang 的 server.jar，Paper / Folia / Velocity / Waterfall " +
            "走同一个构建站（只是项目不同），Purpur / Leaves / Mohist 各有自己的构建站，" +
            "Fabric 用 meta 现成的 server jar，Forge 与 NeoForge 跑各自的 installer（要几分钟）。" +
            "Velocity 与 Waterfall 是代理端：它们没有 eula.txt，版本号也不是游戏版本。"
        UiText.SERVER_DIR_LABEL -> "保存目录"
        UiText.SERVER_DIR_PICK -> "选择服务端目录"
        UiText.SERVER_ELLIPSIS -> "选择…"
        UiText.SERVER_LOADER_LABEL -> "加载器"
        UiText.SERVER_VERSION_LABEL -> "版本号"
        UiText.SERVER_MEMORY_LABEL -> "内存 MB"
        UiText.SERVER_DOWNLOADING -> "下载中…"
        UiText.SERVER_START_DOWNLOAD -> "开始下载"
        UiText.SERVER_FILTER_LABEL -> "在版本列表里过滤"
        UiText.SERVER_LIST_LOADING -> "正在拉取版本列表…"
        UiText.SERVER_LIST_FAILED -> "版本列表拉取失败"
        UiText.SERVER_NO_BACKEND_REMOVE -> "后端没装配，删不掉登记。"
        UiText.SERVER_BACKUP_CANCELLED -> "这次备份取消了。"
        UiText.SERVER_NO_BACKEND_POLICY -> "后端没装配，策略只在本次运行里有效。"
        UiText.SERVER_POLICY_UNREGISTERED -> "这台服务端还没登记，策略先记在本次运行里。"
        UiText.SERVER_JAVA_DETECTING -> "正在探测 Java…"
        UiText.SERVER_JAVA_LABEL -> "安装器用的 Java"
        UiText.SERVER_JAVA_REDETECT -> "重新探测"
        UiText.SERVER_JAVA_NONE -> "本机没探测到 Java。去「启动」页点「自动补 Java」，回来再点「重新探测」。"
        UiText.SERVER_HINT_PAPER -> "填构建号，例如 196；留空取最新构建。"
        UiText.SERVER_HINT_FABRIC -> "填 loader 版本，例如 0.15.11；留空取最新稳定版。"
        UiText.SERVER_HINT_FORGE -> "填 Forge 版本，例如 47.4.0；留空取推荐版。"
        UiText.SERVER_HINT_NEOFORGE -> "填 NeoForge 版本，例如 21.1.266；留空取适配该游戏版本的版本。"
        UiText.SERVER_HINT_PURPUR -> "填构建号，例如 2062；留空取最新构建。Purpur 的构建号跟 Paper 的不是一套。"
        UiText.SERVER_HINT_LEAVES -> "填构建号，例如 4；留空取最新构建。"
        UiText.SERVER_HINT_FOLIA -> "填构建号，例如 17；留空取最新构建。Folia 的版本线比 Paper 少，老版本可能没有。"
        UiText.SERVER_HINT_MOHIST -> "填构建号，例如 1003；留空取最新构建。"
        UiText.SERVER_HINT_VELOCITY -> "填构建号，例如 566；留空取最新构建。"
        UiText.SERVER_HINT_WATERFALL -> "填构建号，例如 549；留空取最新构建。Waterfall 已停止新功能开发，只修安全问题。"
        UiText.SERVER_VHINT_VELOCITY -> "填代理版本，例如 3.4.0 或 4.0.0；这不是游戏版本。"
        UiText.SERVER_VHINT_WATERFALL -> "填代理版本，例如 1.20 或 1.21；这不是游戏版本。"
        UiText.SERVER_VHINT_DEFAULT -> "手填也行，例如 1.20.1；1.2.5 之前的版本没有服务端 jar。"
        UiText.SERVER_STATUS_RUNNING -> "正在下载服务端"
        UiText.SERVER_STATUS_FAILED -> "没有装成"
        UiText.SERVER_STATUS_DONE -> "服务端已就绪"
        UiText.SERVER_STATUS_IDLE -> "看看这里"
        UiText.SERVER_PROGRESS_LABEL -> "正在启动服务端"
        UiText.SERVER_MEMORY_NOTE -> "改内存改 user_jvm_args.txt（安装器生成的 run.bat 会读它），别改 run.bat 本身。"
        UiText.SERVER_EULA_NOTE ->
            "eula.txt 已经写成 eula=true，等于替你同意了 Minecraft 最终用户许可协议。" +
            "不同意的话把它改成 false，服务端会拒绝启动。"
        UiText.SERVER_VIEW_START_SCRIPT -> "看开服脚本"
        UiText.SERVER_START -> "启动"
        UiText.SERVER_CANCEL -> "取消"
        UiText.SERVER_CONFIG -> "配置"
        UiText.SERVER_OPEN_DIR -> "打开目录"
        UiText.SERVER_REMOVE -> "从列表里去掉"
        UiText.SERVER_REMOVE_NOTE -> "「从列表里去掉」只是不在这里显示，目录和里面的文件一个都不删。"
        // ---- 账号页（docs/73 H3 第十三批）----
        UiText.ACCOUNT_NO_BACKEND_LOGIN -> "当前后端没有提供登录实现，正版登录不可用。"
        UiText.ACCOUNT_NO_BACKEND_EXTERNAL -> "当前后端没有提供外置登录实现。"
        UiText.ACCOUNT_LOGIN_CANCELLED -> "已取消登录。"
        UiText.ACCOUNT_EXTERNAL_CANCELLED -> "已取消外置登录。"
        UiText.ACCOUNT_EXTERNAL_NEED_FIELDS -> "外置登录要填账号和密码（就是你在那个服务器网站上注册的那一对）。"
        UiText.ACCOUNT_EXTERNAL_STEP_START -> "正在登录"
        UiText.ACCOUNT_ID_UNSAVED -> "这个 ID 还没保存。先点上面的「保存 ID」—— 登录与刷新用的都是保存下来的那个。"
        UiText.ACCOUNT_ID_STEP_TITLE -> "第一步：填一个自己的应用 ID"
        UiText.ACCOUNT_ID_STEP_HINT -> "微软不发放通用的客户端 ID，任何「随安装包一起发」的 ID 都等于所有使用者共用一份别人的应用注册，出了限流或被收紧，拿到安装包的人无从处理；仓库公开后谁都能抄走。所以这一版不内置，需要你花三分钟自己申请一个 —— 只填这一次，之后一直用。"
        UiText.ACCOUNT_ID_STEPS_TITLE -> "申请步骤（Azure 门户，免费，不需要订阅）："
        UiText.ACCOUNT_ID_STEPS -> "1. 打开 portal.azure.com，用你的微软账号登录（哪个账号都行，跟要玩的游戏账号可以不同）。\\n2. 进「Microsoft Entra ID → 应用注册 → 新注册」，名字随便填，账户类型选「仅此组织目录中的账户」以外的任意一项都可以，重定向 URI 留空。\\n3. 建好后在「身份验证」里把「允许公共客户端流」打开（选「是」），保存。\\n4. 回到「概述」，把「应用程序(客户端) ID」那一串 36 位复制下来，粘到下面。"
        UiText.ACCOUNT_PORTAL_OPENED -> "已用默认浏览器打开。"
        UiText.ACCOUNT_OPEN_PORTAL -> "打开 Azure 门户"
        UiText.ACCOUNT_CLIENT_ID_LABEL -> "应用程序(客户端) ID"
        UiText.ACCOUNT_CLIENT_ID_HINT -> "格式没问题。点「保存 ID」生效，之后登录与刷新都用它。默认遮成圆点，按住下面的「按住显示」看明文。"
        UiText.ACCOUNT_COPY_BLOCKED -> "这个框不允许复制，只能粘贴。要看明文请按住「按住显示」。"
        UiText.ACCOUNT_REVEAL -> "按住显示"
        UiText.ACCOUNT_SAVE_ID -> "保存 ID"
        UiText.ACCOUNT_REVERT -> "撤销改动"
        UiText.ACCOUNT_ID_SAVED -> "已保存，现在可以登录了。"
        UiText.ACCOUNT_LOGIN_TITLE -> "第二步：登录"
        UiText.ACCOUNT_LOGIN_TITLE_PACKAGED -> "登录"
        UiText.ACCOUNT_LOGIN_HINT -> "登录走微软官方的设备码流程：点下面的按钮，拿手机或浏览器打开 microsoft.com/link 输一串短码，输完这边自动继续。登录成功后本地只留一枚 refresh_token，存在游戏目录下的 platypus/accounts.json 里 —— 那个文件等价于账号密码，别发给别人。"
        UiText.ACCOUNT_REQUESTING_CODE -> "正在向微软要短码…"
        UiText.ACCOUNT_REQUESTING_CODE_PLAIN -> "正在向微软要短码"
        UiText.ACCOUNT_ENTER_CODE -> "在浏览器里输入这串码"
        UiText.ACCOUNT_CODE_NO_WAIT -> "输完不用点任何东西。"
        UiText.ACCOUNT_CANCEL_LOGIN -> "取消登录"
        UiText.ACCOUNT_SIGN_IN -> "用微软账号登录"
        UiText.ACCOUNT_READING_ACCOUNTS -> "正在读已登录的账号…"
        UiText.ACCOUNT_NO_ACCOUNTS -> "还没有登录过任何账号。不登录也能玩：离线模式的用户名在「启动」那一页填。"
        UiText.ACCOUNT_EXTERNAL_TITLE -> "外置登录（自建服 / 第三方认证）"
        UiText.ACCOUNT_EXTERNAL_HINT -> "有些服务器不用微软账号，而是自己的一套认证（Yggdrasil 协议，LittleSkin、自建 authlib 服务端都属于这一类）。这里填那个服务器给的账号密码就行 —— 它们不经过微软，也不会从这里漏到别处；本地只留令牌，密码用完就丢。"
        UiText.ACCOUNT_SERVER_URL_LABEL -> "认证服务器地址"
        UiText.ACCOUNT_SERVER_URL_HINT -> "服务器主页或教程里会写明这个地址，通常以 /api/yggdrasil 结尾。填 /authserver 那种带后缀的也能认。"
        UiText.ACCOUNT_USER_LABEL -> "账号"
        UiText.ACCOUNT_PASSWORD_LABEL -> "密码"
        UiText.ACCOUNT_SIGNING_IN -> "正在登录…"
        UiText.ACCOUNT_SIGN_IN_SERVER -> "登录这个服务器"
        UiText.ACCOUNT_OFFLINE_TITLE -> "离线模式"
        UiText.ACCOUNT_OFFLINE_HINT -> "启动游戏时用「启动」页填的用户名，UUID 由名字算出来。原版服务器要开正版验证就进不去，但单机、局域网、关掉验证的服务器都能玩。"
        UiText.ACCOUNT_OFFLINE_STALE -> "离线模式（之前选的账号已不在列表里）"
        UiText.ACCOUNT_USE_OFFLINE -> "改用离线模式"
        UiText.ACCOUNT_ACTIVE_BADGE -> "启动时用这个"
        UiText.ACCOUNT_USE_THIS -> "用这个"
        UiText.ACCOUNT_RELOGIN -> "重新登录"
        UiText.ACCOUNT_REMOVE -> "移除"
        UiText.ACCOUNT_ADDRESS_MISSING -> "（地址缺失）"
        UiText.ACCOUNT_OWNS_GAME -> "已验证持有游戏"
        UiText.ACCOUNT_NOT_OWNS_GAME -> "未验证持有游戏"
        UiText.ACCOUNT_NO_RECORD -> "没有记录"
        // ---- 整合包页（docs/73 H3 第十六批）----
        UiText.MODPACK_DROP_NOT_PACK -> "拖进来的不是整合包：这一页只收 .mrpack 或 .zip。"
        UiText.MODPACK_DROP_HINT -> "松手就只读解析这个包 —— 先把里面的模组、配置、游戏版本列给你看，再决定装不装。"
        UiText.MODPACK_TITLE -> "整合包"
        UiText.MODPACK_PAGE_HINT -> "选一个 .mrpack 或 MCBBS v2 压缩包，直接装成能启动的实例：包里的模组、配置、光影都会解到实例目录里，缺的游戏文件与加载器会一起补。"
        UiText.MODPACK_GAME_DIR_LABEL -> "游戏目录（.minecraft）"
        UiText.MODPACK_PICK_GAME_DIR -> "选择游戏目录"
        UiText.MODPACK_PICK_ELLIPSIS -> "选择…"
        UiText.MODPACK_TARGET_DIR_FIRST -> "先在上面填一个目标目录，比如 D:/mc-test。"
        UiText.MODPACK_NEED_BACKEND -> "后端未装配：导入整合包需要桌面端注入 Java 与实例存储实现。"
        UiText.MODPACK_REPAIR_RUNNING -> "正在补没下齐的文件…"
        UiText.MODPACK_REPAIR_CANCELLED -> "补文件已取消。"
        UiText.MODPACK_SEARCH_EMPTY_NARROW -> "没搜到整合包。换个关键词，或者把游戏版本清空再试。"
        UiText.MODPACK_SEARCH_EMPTY_TECHNIC -> "没找到。Technic 平台上只有几个固定的大包（Tekkit、Hexxit 之类），换关键词也搜不到更多。"
        UiText.MODPACK_CARD_TITLE -> "导入整合包"
        UiText.MODPACK_SOURCE_LOCAL -> "本地文件"
        UiText.MODPACK_PICK_ARCHIVE -> "选择整合包"
        UiText.MODPACK_PICK_FILE_ELLIPSIS -> "选择文件…"
        UiText.MODPACK_LOCAL_HINT -> "选一个 .mrpack 或 .zip：会先只读解析给你看一眼，再决定装不装。包里的模组会下到实例的 mods 目录，overrides 按层覆盖。"
        UiText.MODPACK_NOTE_FTB -> "Feed The Beast 自家平台。搜到的是整个整合包，挑一个装：文件清单由平台直接下发，不再下整包，直接按清单装。"
        UiText.MODPACK_NOTE_TECHNIC -> "Technic 平台只有几个固定的大包。挑一个装：文件清单由平台直接下发，直接按清单装。"
        UiText.MODPACK_NOTE_MODRINTH -> "搜到的是整个整合包（含游戏版本、加载器、模组清单）。挑一个装：会自动下最新的 .mrpack 到系统临时目录，再走下面同一条导入流水线。"
        UiText.MODPACK_READING_ARCHIVE -> "正在读压缩包…"
        UiText.MODPACK_PREVIEW_NO_DOWNLOAD -> "清单里没有要从网上下载的文件，内容都在配置层里"
        UiText.MODPACK_SIZE_UNKNOWN -> "体积未知"
        UiText.MODPACK_SIZE_UNKNOWN_SHORT -> "未知"
        UiText.MODPACK_CONTENT_EMPTY -> "配置层里一个文件都没有"
        UiText.MODPACK_ALLOW_OVERWRITE -> "允许覆盖已有存档与设置（默认跳过）"
        UiText.MODPACK_REMOTE_NO_ARCHIVE -> "这种平台的包不带压缩包：没有配置层要解压，文件全在清单里一起下。"
        UiText.MODPACK_START_IMPORT -> "开始导入"
        UiText.MODPACK_CANCEL -> "取消"
        UiText.MODPACK_REPAIRING -> "正在补…"
        UiText.MODPACK_REPAIR_BUTTON -> "补齐这几个文件"
        UiText.MODPACK_REPAIR_HINT -> "只下缺的那几个，已经下好的不会再下一遍。"
        UiText.MODPACK_GO_LAUNCH -> "去启动"
        UiText.MODPACK_SEARCH_LABEL -> "搜整合包（如 cobblemon、fabulously optimized；留空看热门）"
        UiText.MODPACK_GAME_VERSION_LABEL -> "游戏版本"
        UiText.MODPACK_LOADER_ANY -> "不限加载器"
        UiText.MODPACK_SEARCHING -> "搜索中…"
        UiText.MODPACK_SEARCH -> "搜索"
        UiText.MODPACK_INSTALL_THIS -> "装这个包"
        UiText.MODPACK_KIND_UNKNOWN -> "未知格式"
        // ---- 模组页（docs/73 H3 第十四批）----
        UiText.MODS_NOT_GAME_DIR -> "这里不是游戏目录（缺少 versions/、libraries/ 或 assets/）"
        UiText.MODS_SEARCH_NEED_QUERY -> "先输入要搜的模组名（如 sodium、jei）。"
        UiText.MODS_SEARCH_NEED_INSTANCE -> "先在游戏目录里选一个实例：没有实例就不知道要给哪个版本找模组。"
        UiText.MODS_SEARCH_NEED_VERSION -> "先填游戏版本（如 1.20.1）。留空会搜到最新版模组，跟你的游戏对不上。"
        UiText.MODS_DEP_RESOLVING -> "查前置…"
        UiText.MODS_INSTALL_NEED_INSTANCE -> "先选一个实例：模组装进实例自己的 mods/，没有实例就没有目标目录。"
        UiText.MODS_INSTALL_NEED_VERSION -> "先填游戏版本，否则装进来的模组跟你的游戏对不上。"
        UiText.MODS_LOCAL_NEED_INSTANCE -> "先选一个实例：模组只能装进某个实例自己的 mods/。"
        UiText.MODS_LOCAL_NO_DEPS_HINT -> "它要是有前置，得自己去「版本设置 → Mod」里看冲突提示。"
        UiText.MODS_LOCAL_CANCELLED -> "已取消。"
        UiText.MODS_DROP_NOT_JAR -> "拖进来的不是模组：这一页只收 .jar。"
        UiText.MODS_DROP_HINT -> "松手就放进这个实例的 mods/ —— 同名不同内容的不覆盖，只提示。"
        UiText.MODS_TITLE -> "模组"
        UiText.MODS_PAGE_HINT -> "从 Modrinth 搜一个模组，装进选中实例自己的 mods/。已装的清单在「版本设置 → Mod」里。"
        UiText.MODS_GAME_DIR_LABEL -> "游戏目录（.minecraft）"
        UiText.MODS_PICK_GAME_DIR -> "选择游戏目录"
        UiText.MODS_PICK_ELLIPSIS -> "选择…"
        UiText.MODS_PICK_JAR -> "选一个模组文件"
        UiText.MODS_INSTALL_FROM_FILE -> "从本地文件安装…"
        UiText.MODS_COPYING_PLAIN -> "正在复制…"
        UiText.MODS_SEARCH_LABEL -> "在 Modrinth 搜模组（如 sodium、jei、iris）"
        UiText.MODS_GAME_VERSION_LABEL -> "游戏版本（必填）"
        UiText.MODS_SEARCHING -> "搜索中…"
        UiText.MODS_SEARCH -> "搜索"
        UiText.MODS_NO_RESULTS -> "没搜到。换个关键词，或放宽版本 / 加载器过滤。"
        UiText.MODS_SEARCH_IDLE -> "输入名字后点「搜索」。"
        UiText.MODS_FINDING_INSTANCES -> "正在找实例…"
        UiText.MODS_NO_INSTANCES -> "没有实例。先去「实例」页新建一个，或者把游戏目录改成装过版本的那个。"
        UiText.MODS_LOADER_ANY -> "不限"
        UiText.MODS_INSTALL_TO_MODS -> "装进 mods/"
        UiText.MODS_TAIL_DONE -> "。"
        UiText.MODS_DEPS_ALL_DONE -> "前置都装齐了。"
        UiText.MODS_CONFLICT_PRESENT -> "已经装着，两个得卸掉一个"
        UiText.MODS_CONFLICT_PLANNED -> "这次也会一起装，作者说别这么配"
        UiText.MODS_CONFLICT_OTHER -> "作者说别一起用"
        UiText.MODS_EMBEDDED_DUP -> "，但 mods/ 里还单独躺了一份，两份同名的库会打架"
        UiText.MODS_EMBEDDED_MARK -> "—— 已经在 jar 里了"
        UiText.MODS_DEPS_FOOTNOTE -> "不带前置启动会崩，或者进游戏后功能是空的；标了可选的不装不影响启动；「已内置」的那几个是打包在别人 jar 里的，再单独装一份就重复了。"
        UiText.MODS_DISMISS -> "先不管"
        UiText.MODS_INSTALLING_BUTTON -> "安装中…"
        UiText.MODS_INSTALL_ALL -> "一次装齐"

        // ---- 服务端配置页（docs/73 H3 第十七批）----
        UiText.PROP_GROUP_PLAYERS -> "玩家"
        UiText.PROP_GROUP_WORLD -> "世界生成"
        UiText.PROP_GROUP_VISIBILITY -> "谁能看见、能不能进"
        UiText.PROP_GROUP_PERFORMANCE -> "性能与超时"
        UiText.PROP_ERR_SWITCH -> "只能填 true 或 false。"
        UiText.PROP_ERR_INTEGER -> "要填整数。"
        UiText.PROP_ERR_BLANK -> "不能为空。"
        UiText.PROP_ERR_WORLD_NAME -> "世界文件夹名不能带 / \\ : * ? \" < > | 这些字符。"
        UiText.PROP_MOTD_LABEL -> "服务器描述"
        UiText.PROP_MOTD_NOTE -> "别人在多人列表里看到的那一行。不能换行（换行会变成两个键，这里会替换成空格）。"
        UiText.PROP_SERVER_PORT_LABEL -> "端口"
        UiText.PROP_SERVER_PORT_NOTE -> "别人连进来用的端口。改完要确认没人占着它。"
        UiText.PROP_MAX_PLAYERS_LABEL -> "最多几人"
        UiText.PROP_PLAYER_IDLE_TIMEOUT_LABEL -> "挂机多久踢下线（分钟）"
        UiText.PROP_PLAYER_IDLE_TIMEOUT_NOTE -> "0 表示不踢。开着小服又不想让人长期占位置时有用。"
        UiText.PROP_DIFFICULTY_LABEL -> "难度"
        UiText.PROP_DIFFICULTY_PEACEFUL -> "和平"
        UiText.PROP_DIFFICULTY_EASY -> "简单"
        UiText.PROP_DIFFICULTY_NORMAL -> "普通"
        UiText.PROP_DIFFICULTY_HARD -> "困难"
        UiText.PROP_GAMEMODE_LABEL -> "默认游戏模式"
        UiText.PROP_GAMEMODE_SURVIVAL -> "生存"
        UiText.PROP_GAMEMODE_CREATIVE -> "创造"
        UiText.PROP_GAMEMODE_ADVENTURE -> "冒险"
        UiText.PROP_GAMEMODE_SPECTATOR -> "旁观"
        UiText.PROP_HARDCORE_LABEL -> "极限模式"
        UiText.PROP_HARDCORE_NOTE -> "开了之后死了就是旁观，不能复活。"
        UiText.PROP_PVP_LABEL -> "允许玩家互相伤害"
        UiText.PROP_ONLINE_MODE_LABEL -> "验证正版"
        UiText.PROP_ONLINE_MODE_NOTE -> "关掉之后离线启动器也能进，但谁都能用别人的名字进来。"
        UiText.PROP_WHITE_LIST_LABEL -> "只允许白名单进"
        UiText.PROP_WHITE_LIST_NOTE -> "开了之后只有下面「白名单」里的人能进。"
        UiText.PROP_ENFORCE_WHITELIST_LABEL -> "白名单外的踢出去"
        UiText.PROP_ENFORCE_WHITELIST_NOTE -> "开着服务器时把人从白名单删掉，开了这个他会被立刻踢下线。"
        UiText.PROP_ALLOW_FLIGHT_LABEL -> "允许飞行"
        UiText.PROP_ALLOW_FLIGHT_NOTE -> "生存模式能飞会被判作弊踢掉；装了飞行类模组才需要开。"
        UiText.PROP_ALLOW_NETHER_LABEL -> "允许下界"
        UiText.PROP_ENABLE_COMMAND_BLOCK_LABEL -> "启用命令方块"
        UiText.PROP_VIEW_DISTANCE_LABEL -> "视距（区块）"
        UiText.PROP_VIEW_DISTANCE_NOTE -> "调小能明显减轻服务端和玩家两边的负担。"
        UiText.PROP_SIMULATION_DISTANCE_LABEL -> "模拟距离（区块）"
        UiText.PROP_SIMULATION_DISTANCE_NOTE -> "离得太远的区块不再刷怪、不再长作物。"
        UiText.PROP_SPAWN_PROTECTION_LABEL -> "出生点保护半径"
        UiText.PROP_SPAWN_PROTECTION_NOTE -> "这个范围内只有管理员能放方块。0 表示不保护。"
        UiText.PROP_OP_PERMISSION_LEVEL_LABEL -> "管理员权限等级"
        UiText.PROP_OP_PERMISSION_LEVEL_NOTE -> "4 是最高，能执行所有命令。"
        UiText.PROP_LEVEL_NAME_LABEL -> "世界文件夹名"
        UiText.PROP_LEVEL_NAME_NOTE -> "改这里等于换一张地图。名字就是服务端目录下的文件夹名。"
        UiText.PROP_LEVEL_SEED_LABEL -> "世界种子"
        UiText.PROP_LEVEL_SEED_NOTE -> "留空就是随机一个。已经有世界的服务器改这里没有任何效果 —— 种子只在生成时用一次。"
        UiText.PROP_LEVEL_TYPE_LABEL -> "世界类型"
        UiText.PROP_LEVEL_TYPE_NOTE -> "只在生成新世界时生效。1.19 之前的服务端把它写成 DEFAULT / FLAT 这种大写形式，也认。"
        UiText.PROP_LEVEL_TYPE_NORMAL -> "默认"
        UiText.PROP_LEVEL_TYPE_FLAT -> "超平坦"
        UiText.PROP_LEVEL_TYPE_LARGE_BIOMES -> "巨型生物群系"
        UiText.PROP_LEVEL_TYPE_AMPLIFIED -> "放大化"
        UiText.PROP_LEVEL_TYPE_SINGLE_BIOME_SURFACE -> "单一生物群系"
        UiText.PROP_GENERATE_STRUCTURES_LABEL -> "生成结构"
        UiText.PROP_GENERATE_STRUCTURES_NOTE -> "关掉之后村庄、神庙、要塞都不会生成。已经在跑的世界改它没用。"
        UiText.PROP_MAX_WORLD_SIZE_LABEL -> "世界边界半径"
        UiText.PROP_MAX_WORLD_SIZE_NOTE -> "方块数。默认值就是世界边界的理论上限，调小能把世界圈起来。"
        UiText.PROP_ENABLE_STATUS_LABEL -> "在多人列表里显示在线状态"
        UiText.PROP_ENABLE_STATUS_NOTE -> "关掉之后别人的多人列表里这个服务器会显示成「无法连接」，但仍然进得去。"
        UiText.PROP_HIDE_ONLINE_PLAYERS_LABEL -> "隐藏在线玩家名单"
        UiText.PROP_HIDE_ONLINE_PLAYERS_NOTE -> "开了之后查询服务器状态的人看不到有谁在线（只能看到人数）。"
        UiText.PROP_PREVENT_PROXY_CONNECTIONS_LABEL -> "拒绝通过代理连进来"
        UiText.PROP_PREVENT_PROXY_CONNECTIONS_NOTE -> "开了会挡掉一部分用代理的玩家（包括一些加速器）。不是防作弊，别指望它。"
        UiText.PROP_RCON_ENABLE_LABEL -> "开启 RCON"
        UiText.PROP_RCON_ENABLE_NOTE -> "开了之后可以用远程控制台发命令（启动器的服务端控制台会优先走它）。要同时设端口和密码，改完重启生效。"
        UiText.PROP_RCON_PORT_LABEL -> "RCON 端口"
        UiText.PROP_RCON_PORT_NOTE -> "只该在局域网/本机用。开在公网上等于把管理员权限挂在网上。"
        UiText.PROP_RCON_PASSWORD_LABEL -> "RCON 密码"
        UiText.PROP_RCON_PASSWORD_NOTE -> "留空的话服务端会拒绝所有 RCON 连接（宁可不连，也不要不设密码就开）。"
        UiText.PROP_NETWORK_COMPRESSION_THRESHOLD_LABEL -> "压缩阈值（字节）"
        UiText.PROP_NETWORK_COMPRESSION_THRESHOLD_NOTE -> "小于这个大小的包不压缩。-1 是完全不压缩（吃带宽省 CPU）。局域网内调大或关掉会更快。"
        UiText.PROP_MAX_TICK_TIME_LABEL -> "单次卡顿多久算崩（毫秒）"
        UiText.PROP_MAX_TICK_TIME_NOTE -> "一次 tick 超过这个时间服务端会自己停掉。-1 表示永不因卡顿退出。"
        UiText.PROP_ENTITY_BROADCAST_RANGE_LABEL -> "实体同步范围（百分比）"
        UiText.PROP_ENTITY_BROADCAST_RANGE_NOTE -> "调小能显著减带宽，代价是远处的怪和玩家会突然出现。100 是原版行为。"
        UiText.PROP_SYNC_CHUNK_WRITES_LABEL -> "区块写入同步落盘"
        UiText.PROP_SYNC_CHUNK_WRITES_NOTE -> "关掉能快一点，但断电时更容易丢最近的方块改动。宁可慢也别关。"
        UiText.SERVERPLAYER_KIND_MOJANG -> "正版账号"
        UiText.SERVERPLAYER_KIND_OFFLINE -> "离线（接口里没这个正版账号）"
        UiText.SERVERPLAYER_KIND_ASSUMED_OFFLINE -> "网络不通，先按离线规则算"
        UiText.SERVERPLAYER_LEVEL_1 -> "1 · 能绕过出生点保护"
        UiText.SERVERPLAYER_LEVEL_2 -> "2 · 能用大部分命令"
        UiText.SERVERPLAYER_LEVEL_3 -> "3 · 能踢人、封人"
        UiText.SERVERPLAYER_LEVEL_4 -> "4 · 全部权限"
        UiText.SERVERCFG_BACK -> "← 返回服务端"
        UiText.SERVERCFG_TITLE -> "服务端配置"
        UiText.SERVERCFG_DIRTY -> "有未保存的改动"
        UiText.SERVERCFG_SAVING -> "保存中…"
        UiText.SERVERCFG_SAVE -> "保存"
        UiText.SERVERCFG_RUNNING_TITLE -> "服务端正在跑，这里的改动要重启才生效"
        UiText.SERVERCFG_RUNNING_NOTE -> "原版服务端启动时把 server.properties 读进内存，之后会自己写回去；这时候只改磁盘上的文件，它一保存就盖掉了。白名单与管理员也一样 —— 想要立刻生效，把控制台那条命令发一次。"
        UiText.SERVERCFG_SECTION_PROPERTIES -> "服务器设置"
        UiText.SERVERCFG_READING -> "正在读 server.properties…"
        UiText.SERVERCFG_NO_FILE -> "这个目录里还没有 server.properties：现在显示的是原版默认值，保存一次才会写出文件。"
        UiText.SERVERCFG_WHITELIST_NOTE -> "只有白名单里的人能进 —— 前提是上面「只允许白名单进」开着。"
        UiText.SERVERCFG_WHITELIST_EMPTY -> "还没有人。"
        UiText.SERVERCFG_WHITELIST_REMOVE -> "从白名单删掉"
        UiText.SERVERCFG_WHITELIST_ADD -> "加一个白名单"
        UiText.SERVERCFG_OPS_NOTE -> "管理员能执行 /gamemode、/tp、/ban 这些命令。权限等级 4 是最高。"
        UiText.SERVERCFG_OPS_EMPTY -> "还没有管理员。"
        UiText.SERVERCFG_OPS_ADD -> "加一个管理员"
        UiText.SERVERCFG_UNKNOWN_OPTION_NOTE -> "不改它就不会被动；点上面任何一个都会换成新值。"
        UiText.SERVERCFG_RANDOM_PASSWORD -> "随机生成一个密码"
        UiText.SERVERCFG_PLAYER_NAME -> "玩家的游戏名字"
        UiText.SERVERCFG_PLAYER_NAME_NOTE -> "大小写要与游戏里一致。正版账号会去 Mojang 查 UUID，查不到就按离线规则算。"
        UiText.SERVERCFG_LEVEL -> "权限等级"
        UiText.SERVERCFG_CONFIRM -> "加进去"
        UiText.SERVERCFG_CANCEL -> "取消"
        UiText.SERVERCFG_NEXT_START -> "下次开服就生效。"

    // ---- 光影与资源包页（docs/73 H3 第十八批）----
        UiText.PACKS_PICK_INSTANCE_FIRST -> "先选一个实例。"
        UiText.PACKS_SEARCH_NEED_VERSION -> "先填游戏版本（如 1.20.1）。留空会搜到最新版的包，跟你的游戏对不上。"
        UiText.PACKS_SCANNING -> "扫描中…"
        UiText.PACKS_NO_RESULTS -> "没搜到。换个关键词，或者确认游戏版本填对了。"
        UiText.PACKS_INSTALLED_TITLE -> "已装"
        UiText.PACKS_ORDER_HINT -> "上面的盖住下面的：排得越高优先级越高，最后才生效。这条顺序就是游戏 options.txt 里记的那份，改完下次启动就按这个走。"
        UiText.PACKS_MOVE_UP -> "上移"
        UiText.PACKS_MOVE_DOWN -> "下移"
        UiText.PACKS_KIND_SHADER -> "光影"
        UiText.PACKS_KIND_RESOURCE -> "资源包"
        UiText.PACKS_KIND_DATAPACK -> "数据包"
        UiText.PACKS_TITLE_SHADER -> "光影包"
        UiText.PACKS_TITLE_RESOURCE -> "资源包"
        UiText.PACKS_TITLE_DATAPACK -> "数据包"
        UiText.PACKS_INTRO_SHADER -> "从 Modrinth 搜光影，装进选中实例的 shaderpacks/。要先用 Iris 或 OptiFine 才能加载。"
        UiText.PACKS_INTRO_RESOURCE -> "从 Modrinth 搜资源包，装进选中实例的 resourcepacks/。"
        UiText.PACKS_INTRO_DATAPACK -> "从 Modrinth 搜数据包，装进选中实例的 datapacks/，对所有存档生效。已经建好的世界要重新进一次才读取它。"
        UiText.PACKS_EXAMPLE_SHADER -> "complementary、bsl、photon"
        UiText.PACKS_EXAMPLE_RESOURCE -> "fresh、faithful、xali"
        UiText.PACKS_EXAMPLE_DATAPACK -> "terralith、veinminer、tectonic"
        UiText.SEARCH_HINT_NO_TERM -> "这个词库里还没有中文叫法"
        UiText.SEARCH_HINT_TRIED -> "按英文词搜过了，没有结果"
        UiText.SEARCH_HINT_MODRINTH_NOTE -> "Modrinth 只认英文名或 slug。词库里没有这个中文叫法，换成英文名再搜，或者去仓库提一条，我们把它加进词库。"
        UiText.SEARCH_HINT_FEEDBACK -> "没有你要的？把叫法告诉我们"
        UiText.SEARCH_HINT_POPULAR -> "常用关键词，点一个直接搜："
        UiText.SEARCH_FEEDBACK_OPENED -> "已在浏览器里打开反馈页，把没搜到的叫法写在标题里就行。"
        UiText.IDENTITY_KIND_OFFLINE -> "离线"
        UiText.IDENTITY_KIND_MICROSOFT -> "正版"
        UiText.IDENTITY_KIND_YGGDRASIL -> "外置"
        UiText.IDENTITY_NAME_MISSING -> "（名字缺失）"
        UiText.IDENTITY_DETAIL_OFFLINE -> "离线模式：启动时用「启动」页填的用户名，UUID 由名字算出来。"
        UiText.IDENTITY_DETAIL_EXTERNAL_MISSING -> "外置登录：认证服务器地址缺失。"
        UiText.REPAIR_NO_SOURCE -> "不知道这几个文件该从哪下，补不了。"
        UiText.REPAIR_NO_SOURCE_HINT -> "把整个包重新导入一次可以解决；如果反复出现，多半是包本身缺下载地址。"
        UiText.REPAIR_NETWORK_ERROR -> "网络异常"
        UiText.REPAIR_NETWORK_BROKEN_HINT -> "检查网络后再补一次即可，已经下好的不会重下。"
        UiText.STEP_MODPACK_PARSING -> "解析整合包"
        UiText.STEP_MODPACK_INSTALLING_GAME -> "安装游戏与加载器"
        UiText.STEP_MODPACK_DOWNLOADING_FILES -> "下载整合包文件"
        UiText.STEP_MODPACK_VERIFYING -> "核对包内文件"
        UiText.STEP_MODPACK_EXTRACTING -> "解压 overrides"
        UiText.STEP_MODPACK_FINISHING -> "写入实例设置"
        UiText.STEP_LOADER_LOOKUP_FABRIC -> "查询 Fabric 最新稳定版"
        UiText.STEP_LOADER_LOOKUP_FORGE -> "查询 Forge 推荐版本"
        UiText.STEP_LOADER_LOOKUP_QUILT -> "查询 Quilt 最新稳定版"
        UiText.STEP_LOADER_LOOKUP_LEGACY_FABRIC -> "查询 Legacy Fabric 最新稳定版"
        UiText.STEP_FABRIC_LOADER_LIST -> "查询 Fabric 版本"
        UiText.STEP_FABRIC_LOADER_LIST_HINT -> "检查网络后重试；Fabric 的版本清单在 meta.fabricmc.net。"
        UiText.STEP_FABRIC_PROFILE -> "拉取 Fabric 配置"
        UiText.STEP_FABRIC_PROFILE_HINT -> "检查网络后重试；能查到版本却拉不到配置，通常是镜像暂时不可用。"
        UiText.STEP_FABRIC_WRITE_JSON -> "写入版本 json"
        UiText.STEP_FABRIC_WRITE_JSON_HINT -> "看看游戏目录能不能写、磁盘是不是满了，然后重试。"
        UiText.STEP_FABRIC_LIBRARIES -> "下载 Fabric 库"
        UiText.STEP_FABRIC_LIBRARIES_HINT -> "再点一次会跳过已下完的部分；一直卡在同一个库就换个下载源试试。"
        UiText.STEP_QUILT_LOADER_LIST -> "查询 Quilt 版本"
        UiText.STEP_QUILT_LOADER_LIST_HINT -> "检查网络后重试；Quilt 的版本清单在 meta.quiltmc.org。"
        UiText.STEP_QUILT_PROFILE -> "拉取 Quilt 配置"
        UiText.STEP_QUILT_PROFILE_HINT -> "检查网络后重试；能查到版本却拉不到配置，通常是镜像暂时不可用。"
        UiText.STEP_QUILT_WRITE_JSON -> "写入版本 json"
        UiText.STEP_QUILT_WRITE_JSON_HINT -> "看看游戏目录能不能写、磁盘是不是满了，然后重试。"
        UiText.STEP_QUILT_LIBRARIES -> "下载 Quilt 库"
        UiText.STEP_QUILT_LIBRARIES_HINT -> "再点一次会跳过已下完的部分；一直卡在同一个库就换个下载源试试。"
        UiText.STEP_LEGACY_FABRIC_LOADER_LIST -> "查询 Legacy Fabric 版本"
        UiText.STEP_LEGACY_FABRIC_LOADER_LIST_HINT -> "检查网络后重试；Legacy Fabric 的版本清单在 meta.legacyfabric.net。"
        UiText.STEP_LEGACY_FABRIC_PROFILE -> "拉取 Legacy Fabric 配置"
        UiText.STEP_LEGACY_FABRIC_PROFILE_HINT -> "检查网络后重试；能查到版本却拉不到配置，通常是镜像暂时不可用。"
        UiText.STEP_LEGACY_FABRIC_WRITE_JSON -> "写入版本 json"
        UiText.STEP_LEGACY_FABRIC_WRITE_JSON_HINT -> "看看游戏目录能不能写、磁盘是不是满了，然后重试。"
        UiText.STEP_LEGACY_FABRIC_LIBRARIES -> "下载 Legacy Fabric 库"
        UiText.STEP_LEGACY_FABRIC_LIBRARIES_HINT -> "再点一次会跳过已下完的部分；一直卡在同一个库就换个下载源试试。"
        UiText.STEP_FORGE_VERSIONS -> "查询 Forge 版本"
        UiText.STEP_FORGE_VERSIONS_HINT -> "检查网络后重试；Forge 的版本清单在 files.minecraftforge.net。"
        UiText.STEP_FORGE_INSTALLER -> "下载 Forge 安装器"
        UiText.STEP_FORGE_INSTALLER_HINT -> "安装器来自 Forge 官方；下载失败多半是网络，重试即可，已下完的部分会跳过。"
        UiText.STEP_FORGE_PREPARE -> "准备启动器档案"
        UiText.STEP_FORGE_PREPARE_HINT -> "看看游戏目录能不能写；launcher_profiles.json 是你自己的档案，已有就不会覆盖。"
        UiText.STEP_FORGE_RUN -> "运行 Forge 安装器"
        UiText.STEP_FORGE_RUN_HINT -> "安装器要跑三分钟，日志里能看到卡在哪；超时或退出码非零就重试，或换低一档的 Forge 版本。"
        UiText.STEP_FORGE_VERIFY -> "校验安装结果"
        UiText.STEP_FORGE_VERIFY_HINT -> "安装器说成功但没产出 json，先看日志；磁盘满或杀软拦截都会这样。"
        UiText.STEP_FORGE_CLIENT_JAR -> "补齐版本 jar"
        UiText.STEP_FORGE_CLIENT_JAR_HINT -> "缺原版 jar 就先装一遍原版；补齐只是把原版 client jar 复制过来。"
        UiText.STEP_NEOFORGE_VERSIONS -> "查询 NeoForge 版本"
        UiText.STEP_NEOFORGE_VERSIONS_HINT -> "检查网络后重试；NeoForge 的版本清单在 maven.neoforged.net。"
        UiText.STEP_NEOFORGE_INSTALLER -> "下载 NeoForge 安装器"
        UiText.STEP_NEOFORGE_INSTALLER_HINT -> "安装器来自 NeoForge 官方；下载失败多半是网络，重试即可，已下完的部分会跳过。"
        UiText.STEP_NEOFORGE_VERIFY_TARGET -> "复核目标游戏版本"
        UiText.STEP_NEOFORGE_VERIFY_TARGET_HINT -> "安装器里写的原版版本与你选的不一致，换一个对得上的 NeoForge 版本再装。"
        UiText.STEP_NEOFORGE_PREPARE -> "准备启动器档案"
        UiText.STEP_NEOFORGE_PREPARE_HINT -> "看看游戏目录能不能写；launcher_profiles.json 是你自己的档案，已有就不会覆盖。"
        UiText.STEP_NEOFORGE_PREPARE_LIBS -> "预铺 NeoForge 依赖库"
        UiText.STEP_NEOFORGE_PREPARE_LIBS_HINT -> "预铺只是省安装器的等待；失败不致命，重试或让它自己在安装器里下。"
        UiText.STEP_NEOFORGE_RUN -> "运行 NeoForge 安装器"
        UiText.STEP_NEOFORGE_RUN_HINT -> "安装器要跑几分钟，日志里能看到卡在哪；超时或退出码非零就重试。"
        UiText.STEP_NEOFORGE_VERIFY -> "校验安装结果"
        UiText.STEP_NEOFORGE_VERIFY_HINT -> "安装器说成功但没产出 json，先看日志；磁盘满或杀软拦截都会这样。"
        UiText.STEP_NEOFORGE_CLIENT_JAR -> "补齐版本 jar"
        UiText.STEP_NEOFORGE_CLIENT_JAR_HINT -> "缺原版 jar 就先装一遍原版；补齐只是把原版 client jar 复制过来。"

    // ---- 诊断页与网络诊断文本（docs/73 H3 第四批）----

        UiText.DIAG_TITLE -> "诊断"
        UiText.DIAG_INTRO -> "这一页只把排查要问的东西摆出来，不改任何东西。要报问题就把下面这段整个复制走。"
        UiText.DIAG_COPY -> "复制诊断信息"
        UiText.DIAG_COLLECTING -> "探测中…"
        UiText.DIAG_RECOLLECT -> "重新收集"
        UiText.DIAG_PACKING -> "打包中…"
        UiText.DIAG_EXPORT -> "导出诊断包"
        UiText.DIAG_NET_BUSY -> "诊断中…"
        UiText.DIAG_NET_START -> "开始诊断"
        UiText.DIAG_NET_UNAVAILABLE -> "这个界面拿不到网络探测的实现，按钮先置灰。"
        UiText.DIAG_SECTION_SYSTEM -> "系统"
        UiText.DIAG_SECTION_GAME_ROOT -> "游戏目录"
        UiText.DIAG_SECTION_JAVA -> "Java 运行时"
        UiText.DIAG_SECTION_NET -> "网络"
        UiText.DIAG_SECTION_ACCOUNT -> "登录的账号"
        UiText.DIAG_SECTION_CRASH -> "最近一次崩溃"
        UiText.DIAG_PASTE_TITLE -> "可以粘贴出去的版本"
        UiText.DIAG_LABEL_LAUNCHER -> "启动器"
        UiText.DIAG_LABEL_JAVA_SELF -> "Java（启动器自己跑在）"
        UiText.DIAG_LABEL_USER_HOME -> "用户目录"
        UiText.DIAG_LABEL_ROOT -> "根目录"
        UiText.DIAG_LABEL_IS_GAME_DIR -> "这个目录是游戏目录吗"
        UiText.DIAG_YES -> "是"
        UiText.DIAG_MISSING -> "不存在"
        UiText.DIAG_LABEL_INSTANCES -> "已登记的版本"
        UiText.DIAG_LABEL_SETTINGS_ROOT -> "设置里的默认目录"
        UiText.DIAG_LABEL_RESULT -> "结果"
        UiText.DIAG_DETECTING -> "还在探测…"
        UiText.DIAG_NONE_FOUND -> "一个都没找到"
        UiText.DIAG_LABEL_HEADLINE -> "结论"
        UiText.DIAG_LABEL_COUNTS -> "计数"
        UiText.DIAG_LABEL_FILE -> "文件"
        UiText.DIAG_LABEL_SIZE -> "大小"
        UiText.DIAG_LABEL_DESCRIPTION -> "Description"
        UiText.DIAG_LABEL_FIRST_EXCEPTION -> "第一个异常"
        UiText.DIAG_COPY_DONE -> "已复制：粘到哪儿都行，聊天窗口、issue 都认这段文字。"
        UiText.DIAG_SAVE_TITLE -> "把诊断包存到哪"
        UiText.DIAG_NO_PROBE -> "这个界面拿不到网络探测的实现，没法诊断。"
        UiText.DIAG_CANCELED -> "诊断被取消了。"
        UiText.DIAG_NET_DONE -> "网络诊断完成。"
        UiText.DIAG_ACCOUNT_NONE -> "没有登录过账号，启动时用离线身份"
        UiText.DIAG_CRASH_NONE -> "这个版本目录下没有 crash-reports"
        UiText.NET_HEADLINE_UNTESTED -> "还没测过，先点一下开始诊断。"
        UiText.NET_HEADLINE_HEALTHY -> "网络这块没问题。"
        UiText.NET_FINDING_ALL_FAILED_TITLE -> "所有域名都解析不出来"
        UiText.NET_FINDING_ALL_FAILED_DETAIL -> "这通常是本机 DNS 或整个网络断了，不是某个网站的问题。先确认能打开网页；能打开网页却全都解析不出来，多半是启动器所在的网络环境与浏览器不同（例如浏览器走代理、这里没走）。"
        UiText.NET_FINDING_HOST_TOGETHER_DETAIL -> "和其它域名一起失败的，属于同一次网络问题。"
        UiText.NET_FINDING_HOST_ALONE_DETAIL -> "别的域名能解析、就这个不行：可能是域名写错了，也可能是这个域名被挡了。换一个下载源试试（设置 -> 下载 -> 优先国内镜像）。"
        UiText.NET_PROXY_DIRECT_TITLE -> "直连，没走系统代理"
        UiText.NET_PROXY_DIRECT_DETAIL -> "请求直接发出去。如果这台机器其实要靠代理才能上网，这就是下载不动的原因。"
        UiText.NET_PROXY_SYSTEM_DETAIL -> "代理没起来、或者它不认 Mojang 与镜像的地址时，下载会卡在连接上。确认那个端口上的程序还活着；不需要代理的话，关掉系统代理再试。"
        UiText.NET_PROXY_UNKNOWN_TITLE -> "代理设置读不出来"
        UiText.NET_PROXY_UNKNOWN_BLANK_DETAIL -> "系统没给出代理信息。下载会照常尝试直连。"
        UiText.NET_FINDING_HEALTHY_TITLE -> "网络这块没问题"
        UiText.NET_FINDING_HEALTHY_DETAIL -> "域名解析得出来，代理设置也正常。"
        UiText.NET_COUNTS_UNTESTED -> "还没测过。"
        UiText.NET_COUNTS_NONE -> "没问题。"
        UiText.NET_LEVEL_PROBLEM -> "问题"
        UiText.NET_LEVEL_WARN -> "提醒"
        UiText.NET_LEVEL_OK -> "正常"
        UiText.NET_LINE_LABEL_OK -> "正常"
        UiText.NET_LINE_LABEL_WARN -> "有提醒"
        UiText.INSTALL_BUSY_HINT -> "现在还有别的长任务在跑，等它结束再试。"
        UiText.INSTALL_CANCELED_NOTE -> "已取消。已下好的文件不会丢，再点一次会跳过校验通过的部分。"
        UiText.IMPORT_CANCELED_REASON -> "导入已取消"
        UiText.IMPORT_CHECKING_VERSIONS -> "查版本…"
        UiText.IMPORT_READING_ARCHIVE -> "读取压缩包…"
        UiText.IMPORT_NO_MANIFEST_FOR_SOURCE -> "这个来源没有文件清单可用。"
        UiText.LINK_TC_TITLE -> "陶瓦联机（跨网络）"
        UiText.LINK_TC_STATUS_PICK_ROOT -> "先在上面填游戏目录"
        UiText.LINK_TC_STATUS_NOT_INSTALLED -> "未安装"
        UiText.LINK_TC_INTRO -> "不在同一个网络时用它：一台机器建房，把房间码发给朋友，对方填进来就能进。走的是陶瓦自己的中转与打洞，双方都不用改路由器。"
        UiText.LINK_TC_NEED_ROOT -> "先在上面的「让朋友连到你」那一块把游戏目录填好，陶瓦装在它下面的 platypus 目录里。"
        UiText.LINK_TC_WHY_NOT_BUNDLED -> "为什么不让启动器直接带着它：陶瓦是 AGPL-3.0，鸭嘴兽是 Apache-2.0 且公开发布产物，把它的二进制打进我们的包里会触发传染条款。所以这里只是替你下载，你自己装一份。"
        UiText.LINK_TC_ACTION_INSTALL -> "安装 / 更新陶瓦"
        UiText.LINK_TC_ACTION_CHECK_UPDATE -> "检查更新"
        UiText.LINK_TC_ACTION_HOST -> "创建房间"
        UiText.LINK_TC_ACTION_RESET -> "复位"
        UiText.LINK_TC_ACTION_SHUTDOWN -> "关闭陶瓦"
        UiText.LINK_TC_ROOM_CODE -> "房间码"
        UiText.LINK_TC_COPY_ROOM_CODE -> "复制房间码"
        UiText.LINK_TC_DIRECT_ADDR -> "直连地址"
        UiText.LINK_TC_COPY_DIRECT_ADDR -> "复制直连地址"
        UiText.LINK_TC_HOST_NO_DIRECT -> "房主这一侧没有可以发给别人的直连地址 —— 陶瓦给房主的那个地址是游客本机的回环地址，发出去对方也连不上。发给朋友的是上面的房间码。"
        UiText.LINK_TC_JOIN_LABEL -> "朋友的房间码（U/XXXX-XXXX-XXXX-XXXX）"
        UiText.LINK_TC_ACTION_JOIN -> "加入房间"
        UiText.LINK_TC_HOWTO -> "建房那一步要你先在游戏里按 Esc →「对局域网开放」→「开始」，陶瓦才拿得到那个世界。连上之后进游戏「多人游戏」，双击「陶瓦联机大厅」即可。"
        UiText.LINK_TC_BUSY_INSTALL -> "正在安装陶瓦…"
        UiText.LINK_TC_BUSY_HOST -> "正在建房…"
        UiText.LINK_TC_BUSY_RESET -> "正在复位…"
        UiText.LINK_TC_BUSY_SHUTDOWN -> "正在关闭陶瓦…"
        UiText.LINK_TC_BUSY_UPDATE -> "正在更新陶瓦…"
        UiText.LINK_TC_BUSY_JOIN -> "正在加入房间…"
        UiText.LINK_TC_RESET_DONE -> "已复位，当前房间码作废。"
        UiText.LINK_TC_SHUTDOWN_DONE -> "已请求关闭陶瓦，房间码作废，游戏里的联机会随之断开。"
        UiText.LINK_TC_NOT_INSTALLED_HINT -> "状态：陶瓦未安装。点「安装 / 更新陶瓦」自动下载（约 8 MB）。"
        UiText.LINK_TC_NOT_INSTALLED_START -> "还没装陶瓦联机：点「安装 / 更新陶瓦」自动下载（约 8 MB）。"
        UiText.LINK_TC_REQUEST_CANCELLED -> "陶瓦请求已取消"
        UiText.LINK_TC_CANCELLED -> "操作被取消了，陶瓦那边没动。"
        UiText.LINK_TC_CANNOT_REACH -> "连不上陶瓦"
        UiText.LINK_TC_VERSION_UNKNOWN -> "版本未知"
        UiText.LINK_TC_STAGE_WAITING -> "空闲"
        UiText.LINK_TC_STAGE_HOST_SCANNING -> "正在等待游戏开启局域网"
        UiText.LINK_TC_STAGE_HOST_STARTING -> "正在创建房间"
        UiText.LINK_TC_STAGE_HOST_OK -> "房间已就绪"
        UiText.LINK_TC_STAGE_GUEST_CONNECTING -> "正在连接房间"
        UiText.LINK_TC_STAGE_GUEST_STARTING -> "正在打洞连接"
        UiText.LINK_TC_STAGE_GUEST_OK -> "已连上"
        UiText.LINK_TC_STAGE_EXCEPTION -> "失败"
        UiText.LINK_TC_STAGE_IDLE_NOT_RUNNING -> "未运行"
        UiText.LINK_TC_DIFFICULTY_EASIEST -> "网络极佳"
        UiText.LINK_TC_DIFFICULTY_SIMPLE -> "网络良好"
        UiText.LINK_TC_DIFFICULTY_MEDIUM -> "网络一般，可能要多等几秒"
        UiText.LINK_TC_DIFFICULTY_TOUGH -> "网络较差，可能连不上"
        UiText.LINK_TC_DIFFICULTY_EVALUATING -> "正在评估网络"
        UiText.LINK_TC_EXCEPTION_PEER_GONE -> "连不上房主（对方可能已关房或离线，也可能是网络被限制）。"
        UiText.LINK_TC_EXCEPTION_HOST_LEFT -> "房主主动断开了连接。"
        UiText.LINK_TC_EXCEPTION_LOCAL_CRASH -> "本机的组网组件崩了，重试一次；反复失败就换个联机方式。"
        UiText.LINK_TC_EXCEPTION_PEER_CRASH -> "房主那边的组网组件崩了，让对方重开房间。"
        UiText.LINK_TC_EXCEPTION_HOST_GAME_CLOSED -> "房主那边的游戏已关闭（退出世界或退了游戏）。"
        UiText.LINK_TC_EXCEPTION_CODE_MISMATCH -> "房间码或版本对不上，确认双方都用同一个版本。"
        UiText.LINK_TC_EXCEPTION_UNKNOWN -> "未知错误，可看陶瓦的运行日志。"
        UiText.LINK_TC_CODE_FORMAT -> "房间码格式不对：应为 U/XXXX-XXXX-XXXX-XXXX，共 21 个字符。"
        UiText.LINK_TC_CODE_CHECKSUM -> "房间码校验位不对，可能抄错了一个字符，请核对后重试。"
        UiText.LINK_TC_NOTE_HOST_ENDED -> "房间已结束（游戏可能已关闭或退出了世界）。重新建房会生成新的房间码。"
        UiText.LINK_TC_NOTE_GUEST_ENDED -> "房主已断开（对方可能关掉了游戏或退出了世界）。可以再点一次「加入」重试；若仍失败，请向房主索要新的房间码。"
        UiText.LINK_TC_STATUS_NOT_RUNNING -> "状态：陶瓦未运行（点「创建房间」或「加入房间」时会自动启动）。"
        UiText.LINK_TC_STATUS_IDLE -> "状态：空闲，可以创建或加入房间。"
        UiText.LINK_TC_STATUS_HOST_SCANNING -> "状态：正在等待游戏开启局域网 —— 请切到游戏按 Esc →「对局域网开放」→「开始」。"
        UiText.LINK_TC_STATUS_STARTED_NO_ROOM -> "状态：陶瓦已启动，还没有房间 —— 点「创建房间」或「加入房间」开始。"
        UiText.LINK_TC_STATUS_GUEST_OK -> "已连上！进游戏「多人游戏」双击「陶瓦联机大厅」即可。"
        UiText.LINK_TC_WAITING_FOR_LAN -> "已开始等待：请切到游戏，按 Esc →「对局域网开放」→ 点「开始」，房间码随后出现。"
        UiText.JAVA_NO_BACKEND -> "后端没装配，读不到 Java 清单。"
        UiText.JAVA_NO_ROOT -> "不知道启动器装在哪儿，也没填游戏目录 —— 托管运行时没地方放。"
        UiText.JAVA_CATALOG_EMPTY -> "这台机器一份可下载的运行时都没列出来。可能是断网，也可能是当前平台官方没提供。"
        UiText.JAVA_RUNTIME_CARD_TITLE -> "Java 运行时"
        UiText.JAVA_RUNTIME_CARD_DESC -> "启动器可以自己下官方运行时，装在启动器自己的 java/ 里（便携版就是解压出来那个文件夹）。"
        UiText.JAVA_RUNTIME_CARD_HINT -> "挑一个版本下回来；已经装好的那几行会标出来。不用手动找 java.exe。" +
            "装在别处的 Java（PATH、JAVA_HOME、其它启动器的 runtime）不会显示在这一栏里，但启动时会自动扫到。"
        UiText.JAVA_READING_CATALOG -> "正在读官方清单…"
        UiText.JAVA_NEED_CARD_TITLE -> "各版本要的 Java"
        UiText.JAVA_NEED_CARD_DESC -> "按每个版本要的主版本算了一遍。同一份 Java 能覆盖的归到一行，省得逐个点开看。"
        UiText.JAVA_NO_INSTANCES -> "还没有登记过版本。先去「启动」页装一个，这里才有东西可算。"
        UiText.JAVA_DETECTED_CARD_TITLE -> "本机已经找到的 Java"
        UiText.JAVA_DETECTED_CARD_DESC -> "启动游戏时会从这些里挑；一个都对不上才用上面的托管版本。"
        UiText.JAVA_REDETECT -> "重新探测"
        UiText.JAVA_DETECTING -> "探测中…"
        UiText.JAVA_NONE_DETECTED -> "一个都没探测到。上表下载一份托管运行时之后就会出现在这里。"
        UiText.JAVA_DELETE -> "删除"
        UiText.JAVA_DELETING -> "删除中…"
        UiText.JAVA_DELETE_TITLE -> "删掉这份 Java？"
        UiText.JAVA_DELETE_FAILED -> "没能删掉这份 Java。可能它不是启动器下的，或者文件正被占用 —— 关掉游戏再试。"
        UiText.JAVA_DELETE_CANCEL -> "取消"
        UiText.JAVA_DIAG_CARD_TITLE -> "Java 环境诊断"
        UiText.JAVA_DIAG_CARD_DESC -> "把上面那份列表按「能不能用」再判一遍：路径还在不在、位数对不对、实例要的那一版有没有。"
        UiText.JAVA_LEVEL_PROBLEM -> "问题"
        UiText.JAVA_LEVEL_WARN -> "提醒"
        UiText.JAVA_LEVEL_OK -> "正常"
        UiText.JAVA_DOWNLOADING -> "下载中…"
        UiText.JAVA_INSTALLED -> "已装"
        UiText.JAVA_DOWNLOAD -> "下载"
        UiText.JAVA_ENOUGH -> "够用"
        UiText.JAVA_COUNTS_NONE -> "还没探测到任何 Java。"
        UiText.JAVA_DIAG_CLEAN -> "没发现问题。"
        UiText.EXPORT_TITLE -> "导出整合包"
        UiText.EXPORT_BACK -> "← 返回详情"
        UiText.EXPORT_PICK_TITLE -> "导出整合包到"
        UiText.EXPORT_FORMAT_CARD -> "包格式"
        UiText.EXPORT_FORMAT_MIX_HINT -> "两种格式不能混写：解析方一见到 modrinth.index.json 就按 Modrinth 包读，加载器版本对不上会整个导入失败。"
        UiText.EXPORT_FORMAT_MCBBS_NOTE -> "HMCL、PCL 都认，文件全打在包里，离线也能装。包会比较大。"
        UiText.EXPORT_FORMAT_MRPACK_NOTE -> "Modrinth 包。认得出的模组只留下载地址，包小；认不出的仍然打进去。"
        UiText.EXPORT_FORMAT_CURSE_NOTE -> "CurseForge 包。只写 manifest.json，模组、配置、资源包全打在包里，离线也能装。体积与 MCBBS 一样大。"
        UiText.EXPORT_CATEGORY_CARD -> "打进去什么"
        UiText.EXPORT_INFO_CARD -> "包信息"
        UiText.EXPORT_NAME_LABEL -> "整合包名称"
        UiText.EXPORT_VERSION_LABEL -> "版本号"
        UiText.EXPORT_VERSION_HINT -> "你自己给这版包起的号，跟游戏版本不是一回事。"
        UiText.EXPORT_AUTHOR_LABEL -> "作者（可留空）"
        UiText.EXPORT_DESCRIPTION_LABEL -> "简介（可留空）"
        UiText.EXPORT_MANIFEST_CARD -> "清单"
        UiText.EXPORT_COUNTING -> "正在数文件…"
        UiText.EXPORT_EMPTY -> "选中的目录里没有文件。换一下上面的勾选项。"
        UiText.EXPORT_EXPORTING -> "正在导出…"
        UiText.EXPORT_CHOOSE_TARGET -> "选择保存位置并导出"
        UiText.EXPORT_CANCEL -> "取消"
        UiText.EXPORT_PREPARING -> "准备中…"
        UiText.EXPORT_DONE_TITLE -> "导出完成"
        UiText.EXPORT_OPEN_FOLDER -> "打开所在文件夹"
        UiText.EXPORT_OVERWRITE_TITLE -> "文件已经存在"
        UiText.EXPORT_OVERWRITE -> "覆盖"
        UiText.EXPORT_CATEGORY_MODS_LABEL -> "模组"
        UiText.EXPORT_CATEGORY_MODS_NOTE -> "mods/ 下的 jar 与配置文件"
        UiText.EXPORT_CATEGORY_CONFIG_LABEL -> "配置"
        UiText.EXPORT_CATEGORY_CONFIG_NOTE -> "config/ 整个目录"
        UiText.EXPORT_CATEGORY_RESOURCE_PACKS_LABEL -> "资源包"
        UiText.EXPORT_CATEGORY_RESOURCE_PACKS_NOTE -> "resourcepacks/"
        UiText.EXPORT_CATEGORY_SHADER_PACKS_LABEL -> "光影"
        UiText.EXPORT_CATEGORY_SHADER_PACKS_NOTE -> "shaderpacks/"
        UiText.EXPORT_CATEGORY_SAVES_LABEL -> "存档"
        UiText.EXPORT_CATEGORY_SAVES_NOTE -> "saves/（默认不勾：里面有别人的世界）"

        UiText.EXPORT_STEP_COLLECT -> "收集文件"
        UiText.EXPORT_STEP_CHECK_MODRINTH -> "向 Modrinth 核对"
        UiText.EXPORT_STEP_FINGERPRINT -> "计算文件指纹"
        UiText.EXPORT_STEP_CHECK_CURSEFORGE -> "向 CurseForge 核对"
        UiText.EXPORT_STEP_WRITE_ZIP -> "写入压缩包"
        UiText.EXPORT_STEP_HASH -> "计算文件哈希"
        UiText.EXPORT_STEP_DONE -> "完成"
        UiText.EXPORT_NETWORK_DOWN -> "网络不通"
        UiText.EXPORT_OFFLINE_NOTE -> "没有联网核对，所有文件都打进了 overrides/（包会大一些，但不再依赖下载地址）"
        UiText.EXPORT_CANCELLED -> "导出时被取消"
        UiText.EXPORT_DEFAULT_AUTHOR -> "鸭嘴兽启动器导出"
        UiText.EXPORT_FORMAT_MCBBS_LABEL -> "MCBBS v2（.zip）"
        UiText.EXPORT_FORMAT_CURSE_LABEL -> "CurseForge（.zip）"
        UiText.EXPORT_FORMAT_MRPACK_LABEL -> "Modrinth（.mrpack）"

        // ---- 设置 · 数据目录换盘（docs/73 H3 第二十七批）----
        UiText.SETTINGS_RELOCATE_TITLE -> "数据目录换盘"
        UiText.SETTINGS_RELOCATE_SUBTITLE ->
            "把整个游戏目录（版本、存档、模组、库）搬到另一块盘。" +
                "只复制、不删除：旧目录会原封不动留在那儿，确认新的能进游戏之后你再自己删。"
        UiText.SETTINGS_RELOCATE_TARGET_LABEL -> "搬到（新目录，必须不存在或为空）"
        UiText.SETTINGS_RELOCATE_PLACEHOLDER -> "例如 E:\\mc"
        UiText.SETTINGS_RELOCATE_PICK_TITLE -> "选择新位置"
        UiText.SETTINGS_RELOCATE_CHECK -> "检查"
        UiText.SETTINGS_RELOCATE_START -> "开始搬迁"
        UiText.SETTINGS_RELOCATE_NO_ROOT -> "还没设置游戏目录，没有可搬的东西。"
        UiText.SETTINGS_RELOCATE_PICK_FIRST -> "先选一个新位置。"
        UiText.SETTINGS_RELOCATE_SCANNING -> "正在清点…"
        UiText.SETTINGS_RELOCATE_COPYING -> "正在复制…"
        UiText.SETTINGS_RELOCATE_COUNT_MISMATCH ->
            "复制完了，但两个目录的文件数对不上。旧目录一个文件都没动，" +
                "先去看看新位置缺了什么，或者对着磁盘空间查一查。"
        UiText.SETTINGS_RELOCATE_CANCELLED -> "这次搬迁取消了。"
        UiText.SETTINGS_RELOCATE_BLOCKER_SAME_PATH -> "新旧位置是同一个目录，不用搬。"
        UiText.SETTINGS_RELOCATE_BLOCKER_TARGET_INSIDE_SOURCE ->
            "新位置在旧目录里面。复制时会把刚复制出来的东西再复制一遍，换个位置。"
        UiText.SETTINGS_RELOCATE_BLOCKER_SOURCE_INSIDE_TARGET ->
            "旧目录在新位置里面。这样搬完之后新位置里会套着旧目录，等于多出一份，换个位置。"
        UiText.SETTINGS_RELOCATE_BLOCKER_TARGET_IS_FILE -> "新位置已经有一个同名的文件，不是一个目录。"
        UiText.SETTINGS_RELOCATE_BLOCKER_NOT_EMPTY ->
            "新位置不是空目录。搬家不覆盖已有内容 —— 请换一个空目录，或者先把里面清空。"
        UiText.SETTINGS_RELOCATE_HINT_RETRY -> "改一下新位置再试。旧目录没有被改动。"
        UiText.SETTINGS_RELOCATE_HINT_CANNOT_CREATE -> "看看这个路径能不能写、盘有没有插好。旧目录没有被改动。"
        UiText.SETTINGS_RELOCATE_HINT_COPY_FAILED -> "旧目录没有被改动。修好权限或换一块盘再试一次。"

        UiText.ABOUT_TITLE -> "关于"
        UiText.ABOUT_VERSION_LABEL -> "版本"
        UiText.ABOUT_CHANNEL_LABEL -> "通道"
        UiText.ABOUT_CHANNEL_SHELL -> "孵化版 · 开源版（空壳，不含下载与搜索服务地址）"
        UiText.ABOUT_CHANNEL_PREVIEW -> "孵化版（Platypus Preview）"
        UiText.ABOUT_CHANNEL_STABLE -> "正式版（Platypus Launcher）"
        UiText.ABOUT_LICENSE_LABEL -> "协议"
        UiText.ABOUT_REPO_LABEL -> "仓库"
        UiText.ABOUT_DISCLAIMER_TITLE -> "免责声明"
        UiText.ABOUT_DOWNLOAD_TITLE -> "怎么下载"
        UiText.ABOUT_DOWNLOAD_INTRO ->
            "编译好的包只放在发布页，仓库里只有源码。桌面端（Windows / Linux）与安卓端都在同一页。"
        UiText.ABOUT_DOWNLOAD_DESKTOP ->
            "桌面端分两条线。正式版是完整包，内置应用 ID 与服务地址，装完就能联网。" +
                "孵化版发布出去的那一份是空壳，应用 ID 与下载地址都得自己填；" +
                "填过一次就一直记住，程序升级不会冲掉。"
        UiText.ABOUT_DOWNLOAD_ANDROID ->
            "安卓端以正式版为主，另一条线也是孵化版（也就是开源版），只公开源码、不发安装包，想要就自己编一份。"
        UiText.ABOUT_OPEN_RELEASES -> "打开发布页"
        UiText.ABOUT_NO_URL -> "这里没有填地址。"
        UiText.ABOUT_CREDITS_TITLE -> "开源致谢"
        UiText.ABOUT_DONATE_TITLE -> "打赏"
        UiText.ABOUT_DONATE_INTRO ->
            "以下入口都是各位原作者自己公开的。这个启动器的设计参考了他们的作品，觉得好用请直接支持他们。"
        UiText.ABOUT_DONATE_GO -> "去支持"
        UiText.ABOUT_SELF_TITLE -> "本项目"
        UiText.ABOUT_SELF_DONATE -> "支持鸭嘴兽"
        UiText.ABOUT_KIND_CODE ->
            "这些项目的实现被用进了本项目，版权归原作者，按各自的许可使用；本项目的修改同样以 Apache-2.0 发布。"
        UiText.ABOUT_KIND_REFERENCE ->
            "只看过它们的文档、issue 与源码来理解问题怎么解，代码是自己重写的；上面这些项目的 GPL 或专有代码没有进入本项目。"
        UiText.ABOUT_KIND_SPEC -> "用的是公开的接口、数据格式或社区约定，没有链接也没有修改对方的代码。"
        UiText.ABOUT_KIND_LIBRARY ->
            "运行时要用的第三方库与资产，各自保留原版权与许可；其中由用户自己触发的下载不进安装包。"
        UiText.CREDIT_KIND_CODE -> "使用了代码"
        UiText.CREDIT_KIND_REFERENCE -> "设计参考（未使用代码）"
        UiText.CREDIT_KIND_SPEC -> "格式与协议"
        UiText.CREDIT_KIND_LIBRARY -> "运行时依赖与资产"
        UiText.SCHED_CARD_TITLE -> "备份与定时"
        UiText.SCHED_BACKUP_TITLE -> "整目录备份"
        UiText.SCHED_BACKUP_BUSY -> "正在备份…"
        UiText.SCHED_BACKUP_NOW -> "立即备份"
        UiText.SCHED_RESTART_TITLE -> "崩了自动重启"
        UiText.SCHED_RESTART_OFF ->
            "默认关。配置写错的服会一直崩，自动重启只会把日志刷满。"
        UiText.SCHED_RESTART_UNLIMITED -> "不限次数"
        UiText.SCHED_TASKS_TITLE -> "按点做事"
        UiText.SCHED_TASKS_HINT ->
            "时间写 24 小时制的 04:00。命令留空表示这一刻重启服务端。"
        UiText.SCHED_TASK_AT_LABEL -> "时刻"
        UiText.SCHED_TASK_COMMAND_LABEL -> "命令（留空 = 重启）"
        UiText.SCHED_TASK_DELETE -> "删"
        UiText.SCHED_TASK_BAD_TIME ->
            "这个时刻认不出来，这条不会触发。写成 04:00 这样。"
        UiText.SCHED_TASK_ADD -> "加一条"
        UiText.GROUP_DIALOG_HINT ->
            "组名随便起，比如「1.20 联机」「Mod 战斗」。留空就是不分组。" +
                "分组只影响这一页怎么摆，不动磁盘上的任何文件。"
        UiText.GROUP_BATCH_TITLE -> "批量分组"
        UiText.GROUP_BATCH_HINT ->
            "勾上要一起归类的实例，填一个组名。组名留空就是把这些移出分组。" +
                "分组只影响这一页怎么摆，不动磁盘上的任何文件。"
        UiText.GROUP_KNOWN_HEADER -> "已经有的组："
        UiText.GROUP_SELECT_ALL -> "全选"
        UiText.GROUP_CLEAR -> "清空"
        UiText.GROUP_SAVE -> "保存"
        UiText.GROUP_CANCEL -> "取消"
        UiText.GROUP_MERGE_HINT -> "改成一个已有的组就是合并："
        UiText.GROUP_ENTRY_LABELED -> "组"
        UiText.GROUP_RENAME_TITLE -> "给「"
        UiText.GROUP_RENAME_HINT -> "改完一起换名字。留空就是解散这一组"
        UiText.APP_CLOSE_HIDE_TO_BODY ->
            "选「收进托盘」，游戏照常在后台跑，双击通知区的图标就能把启动器叫回来。" +
                "想让它们正常退出，选「结束游戏并退出」——那条会让游戏自己走一遍存盘再关。"
        UiText.APP_CLOSE_NO_TRAY_BODY ->
            "选「只关启动器」，游戏会在后台继续跑，但启动器退出后就不再记得它们 ——" +
                "下次打开看不到这几条记录，要停只能在任务管理器里找 java。" +
                "想让它们正常退出，选「结束游戏并退出」：那条会让游戏自己走一遍存盘再关。"
        UiText.APP_CLOSE_KEEP_OPEN -> "先不关"
        UiText.APP_CLOSE_HIDE_TO_TRAY -> "收进托盘"
        UiText.APP_CLOSE_QUIT_ONLY -> "只关启动器"
        UiText.APP_CLOSE_STOP_GAMES -> "结束游戏并退出"
        UiText.APP_RUNNING_NONE -> "现在没有在跑的东西"
        UiText.APP_RUNNING_TASKS_HEADER -> "后台任务"
        UiText.APP_RUNNING_CANCEL_HINT ->
            "取消要去对应的页面：装模组在「下载 → 模组」，整合包在「下载 → 整合包」，服务端在「联机」。"
        UiText.APP_RUNNING_GO_LAUNCH -> "去启动页"
        UiText.APP_RUNNING_OK -> "知道了"
        UiText.APP_RUNNING_LATER -> "先不看"
        UiText.APP_SEARCH_TOOLTIP -> "搜索  ·  Ctrl+F"

        UiText.UPDATE_TITLE -> "更新"
        UiText.UPDATE_STATUS_UP_TO_DATE -> "已是最新"
        UiText.UPDATE_STATUS_CHECKING -> "正在检查…"
        UiText.UPDATE_STATUS_AVAILABLE -> "有新版本"
        UiText.UPDATE_STATUS_FAILED -> "没查到"
        UiText.UPDATE_IDLE -> "还没查过。"
        UiText.UPDATE_DOWNLOAD_ZIP -> "下载 .zip"
        UiText.UPDATE_OPEN_RELEASES -> "打开发布页"
        UiText.UPDATE_CHECK_AGAIN -> "再查一次"
        UiText.UPDATE_CHECK_NOW -> "检查更新"
        UiText.UPDATE_SELF_REPLACE_NOTE ->
            "启动器不会自己把自己换掉：下载安装都交给你，装完再打开就是新版。"
        UiText.UPDATE_SIZE_UNKNOWN -> "大小未知"
        UiText.ADOPT_NEED_DIR -> "先选一个已有的服务端目录。"
        UiText.ADOPT_CHECK_CANCELLED -> "这次检查取消了。"
        UiText.ADOPT_NO_BACKEND -> "后端没装配，接管后无法登记。"
        UiText.ADOPT_CANCELLED -> "这次接管取消了。"
        UiText.ADOPT_TITLE -> "接管已有服务器"
        UiText.ADOPT_INTRO ->
            "手上已经有一份服务端目录（朋友拷来的、自己以前搭的），直接登记进来，不用重下一遍。" +
                "只读识别，唯一的写操作是把原开服脚本备份一份 —— 原文件一个字都不动。"
        UiText.ADOPT_DIR_LABEL -> "服务端目录（含 server.jar 或 start.bat）"
        UiText.ADOPT_DIR_PLACEHOLDER -> "例如 D:\\mc-server"
        UiText.ADOPT_PICK_DIR -> "选择服务端目录"
        UiText.ADOPT_PICK_BUTTON -> "选择…"
        UiText.ADOPT_CHECK -> "检查"
        UiText.ADOPT_ADOPT -> "接管"
        UiText.SHOTS_TITLE -> "截图"
        UiText.SHOTS_INTRO ->
            "点一张图用系统自带的看图程序打开。启动器不删截图 —— 要删请在文件管理器里删，" +
                "那样还能在回收站里找回来。"
        UiText.SHOTS_DIR_TITLE -> "截图目录"
        UiText.SHOTS_DIR_OPENED -> "已打开截图目录。"
        UiText.SHOTS_OPEN_DIR -> "打开截图目录"
        UiText.SHOTS_READING -> "正在读截图目录"
        UiText.SHOTS_READING_ELLIPSIS -> "正在读截图目录…"
        UiText.SHOTS_UNREADABLE -> "读不了截图目录。稍后点「刷新」再试一次。"
        UiText.SHOTS_NONE_TITLE -> "还没有截图"
        UiText.SHOTS_NONE_BODY -> "进游戏按 F2 截一张，回来点「刷新」就能看到了。"
        UiText.SHOTS_EMPTY_TITLE -> "空的"
        UiText.SHOTS_EMPTY_BODY -> "截图目录在，但里面没有图。"
        UiText.SHOTS_GROUP_HINT -> "按截图时间分组，最新的在最上面。"
        UiText.SHOTS_CANNOT_OPEN -> "打不开"
        UiText.SHOTS_TODAY -> "今天"
        UiText.SHOTS_YESTERDAY -> "昨天"

        // ---- 复制实例对话框 · 多人服务器列表页 · 查服务器卡（docs/73 H3 第三十四批）----
        UiText.COPY_TITLE -> "复制这个实例？"
        UiText.COPY_ID_LABEL -> "新实例的版本名（留空自动排号）"
        UiText.COPY_SCOPE_TITLE -> "带什么过去"
        UiText.COPY_SCOPE_VERSION_ONLY_LABEL -> "只复制版本文件"
        UiText.COPY_SCOPE_VERSION_ONLY_DETAIL -> "mods/、saves/ 这些都不带，新实例是干净的。"
        UiText.COPY_SCOPE_WITH_SAVES_LABEL -> "连存档一起"
        UiText.COPY_SCOPE_WITH_SAVES_DETAIL -> "带上 saves/。模组、配置、资源包不带。"
        UiText.COPY_SCOPE_WITH_DATA_LABEL -> "连存档和模组一起"
        UiText.COPY_SCOPE_WITH_DATA_DETAIL -> "带上 saves/、mods/、config/、resourcepacks/、shaderpacks/。日志与截图不带。"
        UiText.COPY_PROGRESS_FILES -> "正在复制版本文件…"
        UiText.COPY_BUSY -> "复制中…"
        UiText.COPY_CONFIRM -> "复制"
        UiText.COPY_RESULT_VERSION_ONLY -> "只带了版本文件。"
        UiText.SLIST_TITLE -> "多人服务器"
        UiText.SLIST_CARD_TITLE -> "服务器"
        UiText.SLIST_READING -> "正在读 servers.dat"
        UiText.SLIST_READING_ELLIPSIS -> "正在读 servers.dat…"
        UiText.SLIST_ADD -> "添加一条"
        UiText.SLIST_SAVING -> "正在保存…"
        UiText.SLIST_DIR_OPENED -> "已打开游戏目录。"
        UiText.SLIST_OPEN_DIR -> "打开游戏目录"
        UiText.SLIST_DIRTY -> "有改动还没保存。"
        UiText.SLIST_NAME_LABEL -> "名字"
        UiText.SLIST_ADDR_LABEL -> "地址（host 或 host:port）"
        UiText.SLIST_DELETE -> "删掉"
        UiText.SLIST_SUMMARY_EMPTY -> "这个版本还没有服务器。下面加一个，下次进游戏就能直接连。"
        UiText.SLIST_ADDR_EMPTY -> "地址是空的。"
        UiText.SLIST_ADDR_BROKEN -> "这个地址读不出主机和端口。写 host 或 host:port，IPv6 要加方括号，例如 [::1]:25565。"
        UiText.SLIST_NOTICE_CANCELLED -> "这次没写，磁盘上那份还是原来的。"
        UiText.SRVSTATUS_TITLE -> "查一个服务器"
        UiText.SRVSTATUS_INTRO -> "填地址就能看到它在不在、几个人在线、MOTD 写了什么、延迟多少。这一问走的是游戏自己的状态协议，不问本机 DNS —— 那个在「更多 → 诊断」里。"
        UiText.SRVSTATUS_ADDR_LABEL -> "服务器地址"
        UiText.SRVSTATUS_BUSY -> "查询中…"
        UiText.SRVSTATUS_QUERY -> "查询"
        UiText.SRVSTATUS_PARSE_ERROR -> "地址填得不对。写成 play.example.com 或 play.example.com:25566，IPv6 要加方括号，例如 [::1]:25565。"
        UiText.SRVSTATUS_NO_IMPL -> "这个界面拿不到服务器查询的实现。"
        UiText.SRVSTATUS_NO_IMPL_HINT -> "桌面端才会装配它；如果这是桌面端，说明后端没接上。"
        UiText.SRVSTATUS_PLAYERS_UNKNOWN -> "人数没报"
        UiText.SRVSTATUS_MOTD_EMPTY -> "这个服没写 MOTD。"
        UiText.SRVSTATUS_CANCELLED -> "这次查询取消了，服务器那边没动。"

        UiText.LOG_TITLE -> "日志"
        UiText.LOG_LEVEL_ANY -> "不限"
        UiText.LOG_KEYWORD_LABEL -> "关键词"
        UiText.LOG_CLEAR -> "清空条件"
        UiText.LOG_SOURCE_ALL_OPTION -> "全部来源"

        UiText.COMP_HINT_ENABLED -> "已启用 · 点这条可停用"
        UiText.COMP_HINT_DISABLED -> "已停用 · 点这条可启用"
        UiText.COMP_DISABLE -> "停用"
        UiText.COMP_ENABLE -> "启用"
        UiText.COMP_DELETE -> "删除"
        UiText.COMP_DELETE_BODY ->
            "会直接删掉这个文件，不进回收站。只是暂时不想用的话，点「停用」就行 —— " +
                "停用只是改文件名，游戏不加载它，随时能点回来。"
        UiText.COMP_DELETE_FILE -> "删除文件"
        UiText.COMP_CANCEL -> "取消"
        UiText.COMP_COLLAPSE -> "收起"
        UiText.COMP_EXPAND -> "展开"
        UiText.COMP_DISABLED_NOTE ->
            "停用 = 文件名后面加 .disabled，游戏不会加载它。点条目或右边的「启用」就能恢复。"

        UiText.CONSOLE_TITLE_STARTING -> "服务端控制台 · 正在启动"
        UiText.CONSOLE_TITLE_RUNNING -> "服务端控制台 · 运行中"
        UiText.CONSOLE_TITLE_STOPPED -> "服务端控制台 · 已停止"
        UiText.CONSOLE_STOP -> "停止"
        UiText.CONSOLE_NO_OUTPUT -> "还没有输出。"
        UiText.CONSOLE_INPUT_PLACEHOLDER -> "输入服务端命令，比如 list / say 你好 / op 玩家名"
        UiText.CONSOLE_SEND -> "发送"
        UiText.CONSOLE_COMMON_HINTS ->
            "常用：list 看在线玩家 · say 广播 · op <玩家> 给管理员 · stop 关服（与上面的「停止」等价）"

        UiText.NEWS_TITLE -> "新闻"
        UiText.NEWS_REFRESH -> "刷新"
        UiText.NEWS_INTRO -> "来自官方的公告，只显示与 Java 版有关的那些。点「阅读全文」会用浏览器打开原文。"
        UiText.NEWS_LOADING_ACCESSIBLE -> "正在拉取新闻"
        UiText.NEWS_LOADING -> "正在拉取新闻…"
        UiText.NEWS_FAIL_TITLE -> "没有拉到新闻"
        UiText.NEWS_FAIL_NOTE -> "这跟启动游戏没关系，别的功能都不受影响。"
        UiText.NEWS_FAIL_RETRY -> "这次没有拿到内容，点「刷新」再试一次。"
        UiText.NEWS_EMPTY_TITLE -> "暂时没有新闻"
        UiText.NEWS_EMPTY_NOTE -> "内容站上没有跟 Java 版有关的公告。过一段再看。"
        UiText.NEWS_OPENED -> "已在浏览器里打开这篇公告。"
        UiText.NEWS_READ_MORE -> "阅读全文"

        UiText.ADVICE_HEADLINE_ONE -> "服务端起不来，原因基本能确定："


        // ---- 第三十六批的键（docs/73 H3 第三十六批）----
        UiText.ARCHIVE_RESTORE_REGISTERED -> "已经出现在列表里，点「登记」就能改内存、改 Java 设置。"
        UiText.IMPORT_FROM_TITLE -> "从别的启动器导入"
        UiText.IMPORT_FROM_SCANNING -> "正在找…"
        UiText.IMPORT_FROM_NONE_FOUND -> "这台机器上没找到别的启动器目录。可以在上面那行点「选择…」自己指一个。（只认各系统上那几个固定位置：官方的 .minecraft、Prism 与 MultiMC 的实例目录。）"
        UiText.IMPORT_FROM_FOUND_NOTE -> "扫到这几处游戏目录。选一个就切过去 —— 只读扫描，不动对方的文件；扫到的实例要收进鸭嘴兽，切过去之后点「全部登记」。"
        UiText.IMPORT_FROM_USE -> "用这个"
        UiText.IMPORT_FROM_CLOSE -> "关掉"
        UiText.IMPORT_FROM_SOURCE_VANILLA -> "这个系统上常见的 .minecraft"
        UiText.SETTINGS_XFER_NOTHING -> "这个文件里只有本机状态那几格，没有能搬过来的设置。"
        UiText.UI_SCALE_SAME -> "与系统一致"
        UiText.UI_SCALE_NOTE_SAME -> "现在就是系统本来的大小。这一格只影响启动器自己，不动系统的显示缩放。"
        UiText.SHELL_ACTION_OPEN_DIR -> "打开文件夹"
        UiText.SHELL_ACTION_OPEN_FILE -> "打开文件"
        UiText.SHELL_ACTION_OPEN_URL -> "打开浏览器"
        UiText.SHELL_ACTION_COPY_TEXT -> "复制到剪贴板"
        UiText.SHELL_UNAVAILABLE_HINT -> "这是启动器自己的问题，不是你的操作有错；换成安装版再试。"
        UiText.SHELL_CANCELLED -> "已取消。"
        UiText.PICK_ACTION_DIR -> "选目录"
        UiText.PICK_ACTION_FILE -> "选文件"
        UiText.PICK_ACTION_SAVE -> "选保存位置"
        UiText.PICK_UNAVAILABLE_HINT -> "这是启动器自己的问题，不是你的操作有错；路径可以直接手动填。"
        UiText.MEMORY_SLIDER_NOTE -> "滑条是连续的，下面这排是常停的几档，点一下就跳过去。"
        UiText.SEARCH_KIND_INSTANCE -> "实例"
        UiText.SEARCH_KIND_MOD -> "模组"
        UiText.SEARCH_KIND_PLACE -> "页面"
        UiText.SEARCH_DLG_EMPTY_HINT -> "打一个词试试：实例名、模组文件名，或者「内存」「配色」这类页面名。"
        UiText.SEARCH_DLG_TITLE -> "搜索"
        UiText.SEARCH_DLG_PLACEHOLDER -> "实例名、模组文件名、页面名…"
        UiText.SEARCH_DLG_LOADING -> "正在读实例与模组清单…"
        UiText.SEARCH_DLG_CLOSE -> "关闭"
        UiText.UI_MODE_CHOOSER_TITLE -> "先选一下怎么看"
        UiText.UI_MODE_CHOOSER_USE -> "用这个"
        UiText.UI_MODE_CHOOSER_LATER -> "以后再说"
        UiText.VERSION_SCOPE_LABEL -> "范围"
        UiText.VERSION_SCOPE_SNAPSHOT -> "测试版"
        UiText.VERSION_SCOPE_ANCIENT -> "远古版本"
        UiText.LOCK_MARK_UNLOCK_TIP -> "解锁（解锁后才能删除或改设置）"
        UiText.LOCK_MARK_LOCK_TIP -> "锁定（防止误删、误改）"
        UiText.PIN_MARK_UNPIN_TIP -> "取消收藏"
        UiText.PIN_MARK_PIN_TIP -> "收藏（排到最前面）"
        UiText.LOG_RETURN_LATEST -> "回到最新"
    }

    override fun goTo(where: String): String = "去「" + where + "」"

    override fun junkLine(files: Int, size: String, truncated: Boolean): String =
        files.toString() + " 个文件 · " + size + if (truncated) "（超过上限）" else ""

    override fun junkSummary(files: Int, size: String, truncated: Boolean): String =
        "合计 " + files + " 个文件 · " + size + if (truncated) "（超过上限，实际更多）" else ""

    override fun spaceSummary(size: String, truncated: Boolean): String =
        "合计 " + size + if (truncated) "（有的目录文件太多，是估的下限）" else ""

    override fun spaceHidden(count: Int): String = "…另有 " + count + " 项更小的没列出。"

    override fun confirmBody(files: Int, size: String): String =
        "将删除 " + files + " 个文件，约 " + size + "。"

    override fun cleanResult(deleted: Int, freed: String, failed: Int): String = when {
        deleted == 0 -> get(UiText.TOOLBOX_CLEAN_NOTHING)
        failed == 0 -> "已清理 " + deleted + " 个文件，释放 " + freed + "。"
        else -> "已清理 " + deleted + " 个文件，释放 " + freed + "；还有 " + failed +
            " 个被占着没删成，关掉游戏再试一次。"
    }

    override fun rootPath(path: String): String = "根目录：" + path

    override val androidToolboxSpaceFootnote: String =
        "「启动器数据」是应用私有目录里的 Java 运行时与缓存，卸载启动器才会没。" +
            "其余目录删了游戏就跑不起来，要动请从版本详情里确认它是什么。"

    override fun savedNote(
        memoryClamped: Triple<Int, Int, Int>?,
        hoursClamped: Triple<Int, Int, Int>?,
        keepClamped: Triple<Int, Int, Int>?,
        problem: String?,
    ): String = buildString {
        append(get(UiText.SETTINGS_SAVED))
        if (memoryClamped != null) {
            append("默认内存按允许范围（" + memoryClamped.first + "–" + memoryClamped.second +
                " MB）改成了 " + memoryClamped.third + " MB。")
        }
        if (hoursClamped != null) {
            append("备份间隔按允许范围（" + hoursClamped.first + "–" + hoursClamped.second +
                " 小时）改成了 " + hoursClamped.third + " 小时。")
        }
        if (keepClamped != null) {
            append("保留份数按允许范围（" + keepClamped.first + "–" + keepClamped.second +
                "）改成了 " + keepClamped.third + " 份。")
        }
        if (problem != null) append("注意：").append(problem)
    }

    override fun importSaveFailed(reason: String): String =
        "设置读出来了，但没写进去：" + reason + " 这些改动没有生效，可以稍后再点一次导入。"

    override fun curseKeySaved(prefix: String): String =
        "CurseForge 的 Key 已保存（" + prefix + "…）。导出 CurseForge 包时会用它查文件归属。"

    override fun serverBaseSaved(base: String): String =
        "服务地址已保存：" + base + "。下载与搜索从这一刻起走它。"

    override fun lastSavedAt(stamp: String): String = "上次保存：" + stamp

    override fun memoryAutoLine(totalGb: Int, autoMb: Int, preset: String, percent: Int): String =
        "本机物理内存约 " + totalGb + " GB，自动值 " + autoMb + " MB（" + preset + "，" + percent + "%）。"

    override fun memoryNoTotalLine(autoMb: Int): String =
        "读不到本机物理内存，自动值退回 " + autoMb + " MB。"

    override fun memoryManualHint(minMb: Int, maxMb: Int): String =
        "范围 " + minMb + "–" + maxMb + " MB，按 128 MB 一档；" +
            "上限再看本机物理内存收窄（留 1 GB 给系统）。下面那排是常停的几档，点一下就跳过去。"

    override fun gameLanguageFollowLine(code: String, label: String): String =
        "现在跟随系统语言：这台电脑会写成 " + code + "（" + label + "）。" +
            "改这条只在进游戏那一刻生效，游戏里自己再改一次以你改的为准。"

    override fun gameLanguageFixedLine(code: String, label: String): String =
        "现在固定用 " + code + "（" + label + "）。"

    override fun connectionsHint(max: Int): String =
        "一次装多少个文件并发下。调大能压满带宽，但开过头会让镜像把这一批请求当抓取限流 —— " +
            "反而比默认还慢，所以上限只到 " + max + "。"

    override fun connectionsAutoTitle(default: Int): String = "自动（" + default + " 条）"

    override fun connectionsNowLine(auto: Boolean, default: Int, current: Int): String =
        if (auto) "现在是自动：" + default + " 条。" else "现在是 " + current + " 条。"

    override fun probeSuggestion(label: String): String = "按这次的结果，建议用「" + label + "」。"

    override fun parallelHint(default: Int): String =
        "一键安装、整合包导入、服务端安装共用这一个上限。默认 " + default + " 个：" +
            "两三个包一起装时能同时跑，再往上开的意义不大 —— " +
            "它们读的是同一块盘、走的是同一条网，真正卡住的是那两样。"

    override fun parallelNowLine(count: Int): String =
        if (count <= 1) {
            "现在是 " + count + " 个：第二个会被挡住，提示「等它结束再试」。"
        } else {
            "现在是 " + count + " 个：多出来的那件会立刻被挡住并说明原因，不会排队等着。"
        }

    override fun savesIntervalHint(minHours: Int, maxHours: Int, defaultHours: Int): String =
        minHours.toString() + "–" + maxHours + " 小时。默认 " + defaultHours +
            " 小时：一天玩一次的人第二天就会有一份新的。"

    override fun savesKeepHint(defaultKeep: Int): String =
        "按世界分别算，不是所有世界一共几张。超出时从最旧的那份开始删，" +
            "最新那份永远留着。默认 " + defaultKeep + " 份。"

    override fun portableOffHowto(launcherDir: String): String =
        "想开：在启动器目录" + (if (launcherDir.isBlank()) "" else "（" + launcherDir + "）") +
            "里新建一个空的 portable.txt，重开程序。之后设置、账号、实例清单会写到那下面的 data/ 里 —— " +
            "已经写在别处的不搬，所以先用便携模式跑一次确认没问题，再考虑清理旧位置。"

    // ---- 实例详情页（docs/73 H3 第四批）----

    override fun gameLine(version: String, loader: String?): String =
        "游戏 " + version + (loader?.let { " · 加载器 " + it } ?: "")

    override fun mergePartial(copied: Int, skipped: Int, failed: Int): String =
        "合并了一部分：复制 " + copied + " 个，跳过 " + skipped + " 个（同名），失败 " + failed +
            " 个。失败的写进了日志以外的清单，可以手动把实例目录里那些文件拷过去。"

    override fun mergeDoneSkipped(copied: Int, skipped: Int): String =
        "合并完成：复制 " + copied + " 个，跳过 " + skipped + " 个同名文件（游戏根目录里已经有的没覆盖）。"

    override fun mergeDone(copied: Int, toDir: String): String =
        "合并完成：复制了 " + copied + " 个文件到 " + toDir + "。"

    override fun packToggled(fileName: String, enabled: Boolean): String =
        (if (enabled) "已启用 " else "已停用 ") + fileName

    override fun deletedFile(fileName: String): String = "已删除 " + fileName

    override fun fileAlreadyGone(fileName: String): String = "文件本来就不在了：" + fileName

    override fun repairStarted(problemFiles: Int): String = "正在补齐 " + problemFiles + " 个文件…"

    override fun repairProgress(done: Int, total: Int, doneSize: String, totalSize: String): String =
        "已补 " + done + "/" + total + " 个 · " + doneSize + " / " + totalSize

    override fun repairDoneWithFailures(detail: String): String =
        "补完了，但" + detail + "\n下面会自动再核对一遍。"

    override fun backupProgress(done: Int, total: Int): String =
        "正在打包：" + done + " / " + total + " 个文件"

    override fun memoryClampedLine(minMb: Int, maxMb: Int, memoryMb: Int): String =
        "已按允许范围（" + minMb + "–" + maxMb + " MB）改成 " + memoryMb + " MB。"

    override fun isolationClosedLine(gameRoot: String): String =
        "已关掉版本隔离：存档、模组、配置现在读写 " + gameRoot + " 下那一份（和同目录其他版本共用）。"

    override fun isolationOpenedLine(directory: String): String =
        "已打开版本隔离：存档、模组、配置读写 " + directory + " 下那一份。"

    override fun followingDefaultLine(memoryMb: Int): String =
        "已保存：这一版跟随设置里的默认内存（" + memoryMb + " MB）。"

    override fun savedNotice(name: String, aside: String?): String =
        "已保存 " + name + " 的设置。" + (aside ?: "")

    override fun memoryClampedAside(minMb: Int, maxMb: Int, memoryMb: Int): String =
        "内存超出允许范围（" + minMb + "–" + maxMb + " MB），已改成 " + memoryMb + " MB。"

    override fun deleteFileBody(fileName: String): String =
        "会直接从磁盘删掉 " + fileName + "，不进回收站。" +
            "只是暂时不想用的话，点那一行改成停用更稳 —— 停用是改文件名，随时能改回来。"

    override fun fileCountLine(count: Int, size: String): String = count.toString() + " 个文件，" + size

    override fun savesInDeleteLine(count: Int, size: String, deleteToo: Boolean): String =
        "存档 " + count + " 个文件，" + size +
            if (deleteToo) "，会一起删掉。" else "，会搬到 platypus/saves-backup/ 保留。"

    override fun deleteRenameNote(versionDirName: String): String =
        "文件会先改名为 " + versionDirName + ".deleting-<时间戳> 再逐个删除；" +
            "中途失败会自动改回原名。删完这条登记也一并从列表里移除。"

    override fun packListHeader(title: String, count: Int): String = title + " · " + count + " 个"

    override fun packEmptyHint(label: String, dirName: String): String =
        "还没有" + label + "。放进 " + dirName + "/ 就生效。"

    override fun packMetaLine(size: String, packFormat: Int?, enabled: Boolean): String =
        size + (packFormat?.let { " · pack_format " + it } ?: "") +
            " · " + if (enabled) "已启用，点这条可停用" else "已停用，点这条可启用"

    override fun installedCount(count: Int): String = count.toString() + " 个"

    override fun libraryCount(count: Int): String = count.toString() + " 个"

    override fun javaRuntimeButton(major: Int, vendor: String?, exact: Boolean, path: String): String =
        "Java " + major + (vendor?.let { " · " + it } ?: "") +
            (if (exact) "  ← 这个版本要求的" else "") + "   " + path

    override fun runtimesFound(count: Int): String = "本机探测到 " + count + " 个，点一下填进上面的框："

    override fun noExactJava(required: Int): String =
        "没有正好是 Java " + required + " 的也不会拿更高版本顶替：1.16.5 这类版本在 Java 16+ 上会直接崩，" +
            "悄悄换一份比明确报错更难查。"

    override fun requiredJavaLine(major: Int?, component: String?, inferred: Int): String =
        (major?.let { "Java " + it } ?: "版本 json 没写，按规则推断 Java " + inferred) +
            (component?.let { "（" + it + "）" } ?: "")

    override fun noteHint(maxChars: Int): String =
        "写给自己看的，比如「试 TACZ 的，崩了就删」。只存在 instances.json 里，" +
            "不往版本目录写文件，也会被实例页的搜索框搜到。最多 " + maxChars + " 个字。"

    override fun noteTrimHint(maxChars: Int): String =
        "保存时会去掉首尾空白，超过 " + maxChars + " 字的部分会被截掉。"

    override fun clientJarPresent(size: String): String = "有，" + size

    override fun integrityChecking(done: Int, total: Int): String =
        if (total > 0) "正在检查 " + done + "/" + total + " 个文件…" else get(UiText.DETAIL_READING_MANIFEST)

    override fun moreProblems(count: Int): String = "还有 " + count + " 个没列出来。"

    override fun repairButton(problemFiles: Int): String = "补齐这 " + problemFiles + " 个文件"

    override fun diskTotal(size: String): String =
        "合计 " + size + "（只算上面这些目录，不含共享的 libraries/ 与 assets/）"

    override fun dirUsageLine(exists: Boolean, fileCount: Int, size: String): String =
        if (!exists) get(UiText.DETAIL_NONE) else fileCount.toString() + " 个文件 · " + size

    override fun isolationStateLine(on: Boolean): String =
        get(if (on) UiText.DETAIL_ISOLATION_ON else UiText.DETAIL_ISOLATION_OFF)

    override fun isolationSharedNote(gameRoot: String): String =
        "游戏读写 " + gameRoot + " 下的 mods/、saves/、options.txt。别的版本改了配置、换了模组，这边也会跟着变。"

    override fun sharedSuffix(isolated: Boolean): String =
        if (isolated) "" else get(UiText.DETAIL_SHARED_NOTE)

    override fun followDefaultLine(defaultIsolation: Boolean): String =
        "设置里现在是「" + (if (defaultIsolation) "默认开隔离" else "默认不隔离") + "」。" +
            "勾着这一项，这一版就跟着那个走，上面那个开关跟着变灰；要把这版单独定下来，先把它关掉。"

    override fun pendingDirsLine(dirs: List<String>): String =
        "这个实例目录里还有 " + dirs.joinToString("、") + "，关掉隔离后游戏就读不到它们了（它会去游戏根目录找）。"

    override fun deleteInstanceNote(versionDir: String): String =
        "把 " + versionDir + " 整个删掉，并移除这条登记。" +
            "存档默认保留（搬到 platypus/saves-backup/），也可以勾成一起删。" +
            "删了不进回收站，下载不回来的只有存档与你自己放的模组。"


    override fun switchedRoot(path: String): String =
        "已切到 " + path + "。扫到的实例点「全部登记」收进来。"

    override fun registeredOne(name: String): String =
        "已登记 " + name + "。"

    override fun registeredOneNeedsJava(name: String, requiredMajor: String): String =
        "已登记 " + name + "。本机没有 Java " + requiredMajor + "，去「启动」页点「自动补 Java」现下一个。"

    override fun registeredCount(count: Int): String =
        "已登记 " + count + " 个实例。"

    override fun registeredPartial(ok: Int, failed: Int, firstError: String): String =
        "登记了 " + ok + " 个，" + failed + " 个没成：" + firstError

    override fun memorySaved(mb: Int): String =
        "已保存：" + mb + " MB。"

    override fun memorySavedFollowing(mb: Int): String =
        "已保存：" + mb + " MB（跟随设置里的默认内存）。"

    override fun pinned(name: String): String =
        "已收藏 " + name + "，它会排在列表最前面。"

    override fun unpinned(name: String): String =
        "已取消收藏 " + name + "。"

    override fun locked(name: String): String =
        "已锁上 " + name + "，删除与改设置都会被拦下。"

    override fun unlocked(name: String): String =
        "已解锁 " + name + "。"

    override fun noteCleared(name: String): String =
        "已清掉 " + name + " 的备注。"

    override fun noteSaved(note: String): String =
        "备注已存：" + note

    override fun movedOutOfGroup(name: String): String =
        "已把 " + name + " 移出分组。"

    override fun putInGroup(name: String, group: String): String =
        "已把 " + name + " 放进「" + group + "」。"

    override fun batchMovedOut(count: Int): String =
        "已把 " + count + " 个实例移出分组。"

    override fun batchPutIn(count: Int, group: String): String =
        "已把 " + count + " 个实例放进「" + group + "」。"

    override fun batchPartial(failed: Int, firstError: String, saved: Int): String =
        "有 " + failed + " 个没存上（" + firstError + "），其余 " + saved + " 个已保存。"

    override fun groupHasNothing(from: String): String =
        "「" + from + "」里没有要改的实例。"

    override fun groupDissolved(from: String, count: Int): String =
        "已解散「" + from + "」，" + count + " 个实例回到未分组。"

    override fun groupRenamed(from: String, to: String, count: Int): String =
        "已把「" + from + "」改名为「" + to + "」，共 " + count + " 个实例。"

    override fun registrationRemoved(name: String): String =
        "已移除 " + name + " 的登记。文件没删，随时可以再登记回来。"

    override fun filesKeptNotRegistered(detail: String): String =
        " 文件都在，但没登记上：" + detail

    override fun deleteRegistryFailed(summary: String, detail: String): String =
        summary + " 但移除登记失败：" + detail

    override fun savesKeptAt(path: String): String =
        " 存档保留在 " + path

    override fun createdInstance(name: String, seconds: Long): String =
        "已建好实例 " + name + "，用时 " + seconds + " 秒。"

    override fun adoptedLocal(versionId: String): String =
        "本地已经有 " + versionId + "，没有联网下载，直接登记成实例。"

    override fun builtHint(name: String, mb: Int): String =
        "已建好：" + name + "（" + mb + " MB）"

    override fun groupSummary(grouped: Int, groups: Int, names: String): String =
        "已分组 " + grouped + " 个实例，共 " + groups + " 组：" + names + "。"

    override fun instanceCountLine(filtered: Boolean, shown: Int, total: Int, registered: Int, scannedOnly: Int, warnings: Int): String =
        (if (filtered) "搜到 " else "找到 ") + shown + " 个实例（共 " + total + " 个，已登记 " + registered + " · 仅扫描到 " + scannedOnly + "）" + if (warnings == 0) "" else "，" + warnings + " 条提示"

    override fun registerAllButton(filtered: Boolean, count: Int): String =
        (if (filtered) get(UiText.INSTANCE_REGISTER_ALL_FILTERED) else get(UiText.INSTANCE_REGISTER_ALL)) +
            "（" + count + " 个）"

    override fun dirMissingLine(directory: String): String =
        " 版本目录在 " + directory

    override fun sectionCount(count: Int): String =
        count.toString() + " 个"

    override fun deleteFileLine(count: Int, size: String): String =
        count.toString() + " 个文件，" + size

    override fun deleteSavesLine(count: Int, size: String, deleteToo: Boolean): String =
        "存档 " + count + " 个文件，" + size + if (deleteToo) "，会一起删掉。" else "，会搬到 platypus/saves-backup/ 保留。"

    override fun newCardTarget(gameDir: String): String =
        if (gameDir.isBlank()) get(UiText.INSTANCE_NEW_NEED_DIR) else "装到 " + gameDir

    override fun installProgressLine(step: String, detail: String, percent: Int?): String =
        step + (if (detail.isBlank()) "" else " · " + detail) + (if (percent == null) "" else " · " + percent + "%")

    override fun installStuckLine(step: String, message: String): String =
        "卡在「" + step + "」：" + message

    override fun installDoneLine(name: String, javaMajor: Int, freshDownload: Boolean): String =
        "完成：" + name + "，Java " + javaMajor + (if (freshDownload) "（这次新下的）" else "（本机已有）")

    override fun manifestFailedLine(detail: String): String =
        "版本清单没读下来：" + detail + "。上面照样能手填版本号。"

    override fun manifestCountLine(count: Int): String =
        count.toString() + " 个版本，新的在前（横着划）："

    override fun manifestUnknownLine(id: String): String =
        "「" + id + "」不在清单里：会照着这个号去装或登记，号写错了要到下载那一边才会报错。"

    override fun cardVersionLine(gameVersion: String, loaderVersion: String?): String =
        "游戏 " + gameVersion + (loaderVersion?.let { " · 加载器 " + it } ?: "")

    override fun cardMemoryLine(mb: Int, followsDefault: Boolean, registered: Boolean): String =
        mb.toString() + " MB" + (if (followsDefault) " · 跟随默认" else "") + (if (registered) " · 已登记" else " · 仅扫描到")

    override fun cardGroupLine(group: String): String =
        "组 " + group

    override fun cardNoteLine(note: String): String =
        if (note.isBlank()) this[UiText.INSTANCE_CARD_ADD_NOTE] else "备注 " + note

    override fun cardJavaLine(path: String): String =
        "Java：" + path

    override fun cardLastPlayedLine(text: String): String =
        "上次玩 " + text

    override fun failureLine(prefix: String, detail: String): String = prefix + detail

    // ---- 启动页（docs/73 H3 第六批）----

    override fun launchNeedsJava(major: Int): String =
        "还没选 Java：本机没有 Java " + major + "，先点「自动补 Java " + major + "」，或在列表里选一个。"

    override fun javaPrepareLine(major: Int): String = "本机还没有 Java，正在自动准备 Java " + major

    override fun javaDownloadLine(major: Int): String = "正在下载 Java " + major

    override fun javaDownloadPrepareLine(major: Int): String = "准备下载 Java " + major

    override fun javaRequiredLine(major: Int): String = "游戏需要 Java " + major

    override fun javaInstallButton(major: Int): String = "自动补 Java " + major

    override fun javaMissingExactLine(major: Int): String =
        "本机没有 Java " + major + "。点「自动补 Java " + major +
            "」会从 Mojang 下一份到启动器自己的 java/ 里。"

    override fun javaPreparingLine(major: Int): String = "正在准备 Java " + major + "…"

    override fun javaProgressLine(detail: String, percent: Int): String = detail + "（" + percent + "%）"

    override fun autoBackupFailed(detail: String): String = get(UiText.LAUNCH_BACKUP_FAILED) + "：" + detail

    override fun autoBackupDone(detail: String): String = get(UiText.LAUNCH_BACKUP_DONE) + "：" + detail

    override fun authFailedLine(prefix: String, detail: String, advice: String): String =
        prefix + detail + " " + advice

    override fun authSetupFailedLine(detail: String, retry: String): String =
        get(UiText.LAUNCH_FAIL_AUTH_SETUP) + detail + " " + retry

    override fun versionCountLine(count: Int): String = get(UiText.LAUNCH_TITLE_VERSION) + " · " + count + " 个"

    override fun emptyRootHintLine(inPlace: Boolean): String =
        get(UiText.LAUNCH_EMPTY_ROOT_HEAD) + " " +
            (if (inPlace) get(UiText.LAUNCH_EMPTY_ROOT_IN_PLACE) else get(UiText.LAUNCH_EMPTY_ROOT_ELSEWHERE))

    override fun quickWorldLine(name: String): String = "这次启动会直接进存档「" + name + "」（目录名）。"

    override fun copyEmptyLine(label: String): String = label + "是空的，没有可复制的内容。"

    override fun copiedLine(label: String, chars: Int): String = "已复制" + label + "（" + chars + " 字符）"

    override fun openedLine(where: String): String = "已打开 " + where

    override fun truncatedNote(): String = "\n…（已截断，全文见文件本身）"

    override fun crashTitle(file: String): String = "崩溃报告 · " + file

    override fun crashAdviceLine(advice: String): String = "所以：" + advice

    override fun statusStartingLine(stage: String): String = "启动中：" + stage

    override fun statusRunningLine(pid: Long): String = "运行中 · PID " + pid

    override fun statusExitedLine(code: Int, reachedMenu: Boolean, diagnosis: String?): String = buildString {
        append("已退出，退出码 ").append(code)
        if (reachedMenu) append(" · 日志里出现过主菜单信号") else append(" · 未见主菜单信号")
        diagnosis?.let { append(" · ").append(it) }
    }

    override fun cardLoaderLine(loaderLabel: String, mb: Int, followsDefault: Boolean): String =
        loaderLabel + " · " + mb + " MB" + if (followsDefault) " · 跟随默认" else ""

    override fun javaMajorUnknownHint(inPlace: Boolean): String =
        "这个版本没读到要哪个 Java。" +
            if (inPlace) "展开下面「游戏目录与 Java」手选一个。" else "去「版本设置 → 启动与 Java」手选一个。"

    override fun javaNoRuntimeHint(inPlace: Boolean): String =
        "本机一个 Java 都没有。" +
            if (inPlace) "点下面「游戏目录与 Java（点开改）」，里面能一键补 Java。" else "去「版本设置 → 启动与 Java」，里面能一键补 Java。"

    override fun javaAdviceHint(advice: String, inPlace: Boolean): String =
        advice + if (inPlace) "点下面「游戏目录与 Java（点开改）」，里面能一键补。" else "去「版本设置 → 启动与 Java」，里面能一键补。"

    override fun runningTotalHint(count: Int): String =
        "这一轮里一共 " + count + " 个版本在跑。右边卡片上标着「运行中」的那些，点进去也能单独结束。"

    override fun alsoRunningHint(count: Int): String =
        "另外还有 " + count + " 个版本在跑，可以从右边卡片上单独结束。"

    override fun javaRowTitle(major: Int, vendor: String?, managed: Boolean): String =
        "Java " + major + (vendor?.let { " · " + it } ?: "") + if (managed) " · " + get(UiText.LAUNCH_JAVA_MANAGED) else ""

    override fun leftVersionLine(gameVersion: String, loaderName: String, loaderVersion: String?): String =
        "游戏 " + gameVersion + " · " + loaderName + (loaderVersion?.let { " " + it } ?: "")

    // ---- 帮助页（docs/73 H3 第七批）----

    override fun helpChapters(): List<HelpChapterText> = helpChaptersZhCn()

    override fun androidHelpChapters(): List<HelpChapterText> = androidHelpChaptersZhCn()

    // ---- 联机页（docs/73 H3 第八批）----

    override fun linkCopyLine(label: String, text: String): String =
        "已复制「" + label + "」：" + text

    override fun linkServerCountLine(count: Int): String = count.toString() + " 个"

    override fun linkPlayerCountLine(count: Int): String = count.toString() + " 人"

    override fun linkPlayersCapacityLine(online: Int, max: Int?): String =
        if (max == null) online.toString() + " 人在线" else online.toString() + " / " + max + " 人在线"

    override fun linkProgramStarted(name: String): String = "已启动：" + name

    override fun linkProgramFailed(reason: String): String = "起不来：" + reason

    override fun linkForgotServer(title: String): String =
        "已从登记里去掉「" + title + "」，磁盘上的文件一个没动。"

    override fun linkRunningDir(dir: String): String = "正在跑：" + dir

    override fun linkIpv4MappingHint(port: Int, lanHost: String): String = buildString {
        append("公网 IPv4｜先在路由器上把这个端口映射到本机")
        append("（路由器后台找「端口转发 / 虚拟服务器」，外部端口与本机端口都填 ")
        append(port)
        append("，内网地址填 ")
        append(lanHost)
        append("），映射完再把下面这条发过去。")
    }

    override fun linkLanSubtitle(interfaceName: String): String =
        if (interfaceName.isBlank()) this[UiText.LINK_LAN_ADDR] else "局域网地址（网卡 " + interfaceName + "）"

    override fun linkUnknownReply(reply: String): String = "看不懂服务端的回执，原样贴在这里：" + reply

    override fun linkAskFailed(reason: String): String = "没问出来：" + reason

    override fun linkBadUsername(name: String): String = "「" + name + "」不是一个合法的用户名，没发出去。"

    override fun linkRosterNote(note: String): String = note + "（顺带没问出最新的名单）"

    override fun linkKicked(name: String): String = "已踢掉 " + name + "，他会被断开连接。"

    override fun linkKickViaStdin(name: String): String =
        "已把 kick " + name + " 发进标准输入，但服务端不回执，踢没踢掉要去控制台看。"

    override fun linkKickNotRunning(name: String): String = "服务端已经不在跑了，" + name + " 不用踢。"

    override fun linkKickFailed(reason: String): String = "没踢成（" + reason + "），他和服务端的连接还是通的。"

    // ---- 实例详情 · 已装模组（docs/73 H3 第九批）----

    override fun modAdoptSummary(copied: Int, skipped: Int, failed: Int): String = buildString {
        append("从共享 mods/ 搬进这个实例 ").append(copied).append(" 个")
        if (skipped > 0) append("；").append(skipped).append(" 个同名跳过（不覆盖已有文件）")
        if (failed > 0) append("；").append(failed).append(" 个失败")
        append("。共享目录里的原件没删。")
    }

    override fun modCountLine(total: Int, enabled: Int, disabled: Int): String =
        "已装 " + total + " 个（启用 " + enabled + " · 停用 " + disabled + "）"

    override fun modPickedLine(count: Int): String =
        "已选 " + count + " 个（只认带可更新版本的条目）"

    override fun modUpdateSelected(count: Int): String = "更新选中 " + count + " 个"

    override fun modDisabledHeader(count: Int): String = "已停用 " + count + " 个"

    override fun modEnabledHeader(count: Int): String = "已启用 " + count + " 个"

    override fun modLegacyCount(count: Int): String = "共享 mods/ 里还有 " + count + " 个模组（隔离前装的）"

    override fun modLegacyDir(dir: String): String = "在 " + dir + "。这个实例现在看不到它们。"

    override fun modUpdateCountDone(found: Int, outdated: Int): String =
        "查了 " + found + " 个，可更新 " + outdated + " 个。"

    override fun modUpToDate(version: String): String = "已是最新 " + version

    override fun modHasNew(version: String): String = "有新版本 " + version

    override fun modUpdateTo(version: String): String = "更新到 " + version

    override fun modOldDisabled(renamedName: String): String =
        "旧版已停用（改名成 " + renamedName + "），想回退就删掉新版再启用它。"

    override fun modUpdated(version: String, fileName: String, disableNote: String): String =
        "已更新到 " + version + "：" + fileName + "。" + disableNote

    override fun modBatchItemFailed(fileName: String, reason: String): String =
        fileName + "（" + reason + "）"

    override fun modBatchDone(done: Int, failedCount: Int): String =
        "批量更新完成：" + done + " 个装好" + if (failedCount == 0) "。" else "，" + failedCount + " 个失败。"

    override fun modConflictFound(present: Int): String =
        "查出 " + present + " 条已经装着的冲突，见下面的卡片。"

    override fun modConflictScanned(scanned: Int, recognized: Int): String =
        "查了 " + scanned + " 个文件（认得出 " + recognized + " 个），没发现冲突。"

    override fun modConflictTitle(present: Int): String = "模组冲突 · " + present + " 条已经装着"

    override fun modConflictPresentLine(sourceTitle: String, otherLabel: String, mutual: Boolean): String =
        "· " + sourceTitle + "  ↔  " + otherLabel + if (mutual) this[UiText.MOD_CONFLICT_MUTUAL] else ""

    override fun modConflictFilesLine(sourceFile: String, otherFile: String?): String =
        "　都装在这个实例里：" + sourceFile + (otherFile?.let { " 与 " + it } ?: "")

    override fun modConflictPotentialHeader(count: Int): String =
        "作者提到但不兼容的还有 " + count + " 个项目（没装，别去装就行）："

    override fun modConflictPotentialLine(sourceTitle: String, otherLabel: String): String =
        "· " + sourceTitle + "  ✕  " + otherLabel

    override fun modConflictUnreadable(count: Int, fileNames: String): String =
        count.toString() + " 个文件读不了，没参与比对：" + fileNames

    override fun modConflictUnrecognized(count: Int): String =
        "另有 " + count + " 个文件 Modrinth 不认识（自己改过、或不是从 Modrinth 下的），查不到它们的声明。"

    override fun modConflictToggle(expanded: Boolean, limit: Int, total: Int): String =
        if (expanded) "只看前 " + limit + " 条" else "展开全部 " + total + " 条"

    override fun savesScopeLine(dir: String, isolated: Boolean): String =
        "这里的读写目标是 " + dir +
            (if (isolated) "（这个实例开着版本隔离）" else "（与同目录其他版本共用）") +
            "。删世界会先备份，备份在原目录的 platypus/saves-backup 里。"

    override fun savesWorldsSummary(count: Int, size: String): String =
        count.toString() + " 个世界，共 " + size + "。"

    override fun savesAutoBackupOn(intervalHours: Int, keep: Int): String =
        "每次游戏正常退出后自动备份。每 " + intervalHours + " 小时最多一份，" +
            "每个世界留最新的 " + keep + " 份，超出时从最旧的开始删。"

    override fun savesWorldBackupLine(name: String, last: String?): String =
        "「" + name + "」· " + (if (last == null) "还没备份过，下次退出就会备" else "上次 " + last)

    override fun savesBackupSummary(count: Int, dir: String): String =
        count.toString() + " 份备份，都在 " + dir

    override fun savesDeleteBody(name: String, size: String): String =
        "「" + name + "」会被删掉。删之前会自动备份一份到 platypus/saves-backup，" +
            "要反悔就在备份列表里还原回来。备份（" + size + "）会占一份空间。"

    override fun savesEditingBusy(name: String): String = "正在改「" + name + "」的设置"

    override fun savesEditUnreadable(path: String): String =
        this[UiText.SAVES_WRITE_UNREADABLE] + path

    override fun savesEditRestoreHint(backupName: String): String =
        "动手之前那一份在 " + backupName + "，把它改回 level.dat 就能恢复。"

    override fun savesEditDone(summary: String, backupName: String): String =
        "改好了，下次进游戏生效。现在是「" + summary + "」，" +
            "动手之前那一份留在 " + backupName + "。"

    override fun savesFileCount(count: Int): String = count.toString() + " 个文件"

    override fun savesLastPlayed(time: String): String = "上次玩：" + time

    override fun savesEditTitle(name: String): String = "「" + name + "」的设置"

    override fun savesReadingFile(path: String): String =
        "正在读 " + path + "。读不出来就改不了 —— 那种情况先让游戏打开一次这个世界。"

    override fun savesRestoreTitle(name: String): String = "还原 " + name

    override fun savesRestoreBody(time: String, size: String): String =
        time + " 的备份，共 " + size + "。"

    override fun savesRestoreCleanedName(cleaned: String): String =
        "非法字符会换成下划线，实际用「" + cleaned + "」。"

    override fun savesRestoreOverwrite(cleaned: String): String =
        "已经有一个叫「" + cleaned + "」的世界，覆盖它"

    override fun savesBackupDone(zipName: String, size: String): String =
        "备份好了：" + zipName + "（" + size + "）。"

    override fun savesDeleteDone(name: String, zipName: String): String =
        "已删除「" + name + "」。删之前留了一份备份：" + zipName +
            "，要反悔就在下面的备份列表里还原。"

    override fun savesRestoreDone(name: String, files: Int): String =
        "还原好了：" + name + "（" + files + " 个文件）。"

    override fun savesImportDone(name: String, files: Int): String =
        "导入好了：" + name + "（" + files + " 个文件）。"

    override fun savesBusyBackup(name: String): String = "正在备份 " + name

    override fun savesBusyDelete(name: String): String = "正在备份并删除 " + name

    override fun savesBusyRestore(name: String): String = "正在还原 " + name

    override fun savesBusyImport(name: String): String = "正在导入 " + name

    override fun savesGameTypeLabel(gameType: Int): String? = when (gameType) {
        0 -> "生存"
        1 -> "创造"
        2 -> "冒险"
        3 -> "旁观"
        else -> null
    }

    override fun savesDifficultyLabel(difficulty: Int): String? = when (difficulty) {
        0 -> "和平"
        1 -> "简单"
        2 -> "普通"
        3 -> "困难"
        else -> null
    }

    override fun savesSettingsSummary(
        name: String,
        gameType: Int,
        difficulty: Int?,
        hardcore: Boolean,
    ): String {
        val parts = ArrayList<String>()
        name.takeIf { it.isNotBlank() }?.let { parts += it }
        parts += savesGameTypeLabel(gameType) ?: this[UiText.SAVES_GAME_TYPE_UNKNOWN]
        difficulty?.let { value -> savesDifficultyLabel(value)?.let { parts += it } }
        if (hardcore) parts += this[UiText.SAVES_HARDCORE]
        return parts.joinToString(" · ")
    }

    // ---- 下载页（docs/73 H3 第十一批）----

    override fun downloadsRowTitle(label: String): String = "顺带装 " + label

    override fun downloadsLoaderChecking(label: String): String = "正在查 " + label + " 版本…"

    override fun downloadsLoaderFailed(label: String): String = label + " 版本拉取失败"

    override fun downloadsLoaderNone(label: String): String = "这个版本没有可用的 " + label

    override fun downloadsLoaderPick(label: String): String = "选一个 " + label + " 版本"

    override fun downloadsLoaderPicked(version: String, count: Int): String =
        version + "（" + count + " 个可选）"

    override fun downloadsLoaderPickedForge(version: String, count: Int): String =
        version + "（" + count + " 个可选 · 官方安装器约 3 分钟）"

    override fun downloadsStableCount(stable: Int, total: Int): String =
        "（" + stable + " / " + total + "）"

    override fun downloadsLoaderNotChosen(label: String): String =
        "还没选 " + label + " 版本：等下面的版本列表拉出来，或者取消「装 " + label + "」。"

    override fun downloadsInstallButton(label: String?): String =
        if (label == null) "一键安装" else "安装 " + label

    override fun downloadsVersionCount(count: Int): String = count.toString() + " 个版本"

    override fun downloadsStallSuffix(seconds: Long): String =
        " · 已 " + seconds + " 秒没收到数据"

    override fun downloadsRunningLine(
        step: String,
        detail: String,
        speed: String,
        source: String,
        stall: String,
        elapsed: String,
    ): String = "正在" + step + detail + speed + source + stall + " · 已用 " + elapsed

    override fun downloadsFailedLine(step: String, detail: String): String =
        "卡在「" + step + "」：" + detail

    override fun downloadsFinishedLine(name: String): String = "安装完成：" + name + " 已就绪"

    override fun downloadsGameDirLine(path: String): String = "游戏目录 " + path

    override fun downloadsJavaLine(path: String): String = "Java：" + path

    override fun downloadsProgressDone(stepDetail: String, done: String): String =
        stepDetail + " · 已下 " + done

    override fun downloadsJavaRuntimeProgress(percent: String): String =
        "Java 运行时下载 " + percent

    override fun downloadsVersionButton(version: String): String = "版本 " + version

    override fun downloadsLoaderNoneLegacy(label: String): String =
        "这个版本没有 " + label + "（它最高支持到 1.13.2）"

    override fun downloadsLoaderNotChosenLegacy(label: String): String =
        "还没选 " + label + " 版本：等下面的版本列表拉出来，或者取消「装 " + label + "」。" +
            "这个版本可能根本没有——它最高只支持到 1.13.2。"

    override fun downloadsLoaderFetchFailed(label: String): String = "拉取 " + label + " 版本失败"

    override fun downloadsManifestFallback(detail: String): String =
        detail + "（不影响手填版本号：会走 BMCLAPI 的版本接口兜底）"

    override fun downloadsLoaderError(prefix: String, error: String): String =
        prefix + "：" + error

    // ---- 服务端页（docs/73 H3 第十二批）----

    override fun serverPreparingLine(kindLabel: String, version: String): String =
        "正在准备 " + kindLabel + " 服务端（" + version + "）…"

    override fun serverTaskTitle(kindLabel: String, version: String): String =
        "开 " + kindLabel + " 服务端 " + version

    override fun serverRegistryReadFailed(reason: String): String = "读服务端登记失败：" + reason

    override fun serverRegistrySaveFailed(reason: String): String =
        "装好了，但写不进服务端登记：" + reason

    override fun serverNeedsJavaHint(kindLabel: String): String =
        "装 " + kindLabel + " 服务端要用 Java 跑安装器：先在下面选一个 Java，" +
            "本机一个都没探测到的话，去「启动」页点「自动补 Java」。"

    override fun serverVersionCount(count: Int): String = count.toString() + " 个版本"

    override fun serverFilterEmpty(filter: String, total: Int): String =
        "没有名字里带「" + filter + "」的版本。清空过滤框能看全部 " + total +
            " 个；也可以直接在版本号里手填。"

    override fun serverOpenedPath(path: String): String = "已打开 " + path

    override fun serverForgotten(title: String): String =
        "已从列表里去掉 " + title + "（目录和文件都还在）。"

    override fun serverForgetFailed(reason: String): String = "删登记失败：" + reason

    override fun serverPolicySaveFailed(reason: String): String = "策略没存进去：" + reason

    override fun serverLoaderVersionLabel(kindLabel: String): String = kindLabel + " 版本"

    override fun serverProxyHint(example: String): String =
        "上面这份列表是游戏版本，代理端用不上：直接在「版本号」里填代理版本（例如 " + example + "）。"

    override fun serverManifestFallback(detail: String): String =
        detail + "（不影响手填版本号：会走 BMCLAPI 的版本接口兜底）"

    override fun serverDirLine(path: String): String = "目录：" + path

    override fun serverStartScriptLine(name: String): String =
        "开服脚本：" + name + "（双击就能开）"

    override fun serverMemoryLine(mb: Int): String = "内存 " + mb + " MB"

    override fun serverRegistryTitle(count: Int): String = "装过的服务端（" + count + "）"

    override fun coreBuildLabel(id: String, channel: String): String =
        if (channel.isBlank()) "构建 " + id else "构建 " + id + "（" + channel + "）"

    override fun serverInstallAlreadyPresent(kindLabel: String): String =
        "这个目录里已经有能用的 " + kindLabel + " 服务端了，没重复下载。"

    override fun serverInstallReadyVanilla(jarName: String, version: String): String =
        "服务端已就绪：" + jarName + "（" + version + "）。"

    override fun serverInstallReady(kindLabel: String, buildLabel: String, version: String): String =
        if (buildLabel.isBlank()) {
            kindLabel + " 服务端已就绪（" + version + "）。"
        } else {
            kindLabel + " " + buildLabel + " 已就绪（" + version + "）。"
        }

    override fun serverNoteNoChecksum(): String = "上游没给校验值，这一次没核对文件完整性。"

    override fun serverNoteMohistHybrid(): String = "Mohist 是混合端，第一次开服会比纯服务端慢，它在展开模组。"

    override fun adoptionSummary(title: String, evidence: String, backup: String, backedUp: Boolean): String =
        buildString {
            append("接管了 ")
            append(title)
            append("，识别依据：")
            append(evidence)
            if (backup.isNotEmpty()) {
                append(if (backedUp) "；原开服脚本已备份为 " else "；原开服脚本的备份已存在：")
                append(backup)
            }
        }

    // ---- 账号页（docs/73 H3 第十三批）----

    override fun accountCodeRemaining(seconds: Int): String =
        if (seconds > 0) "还剩 " + seconds + " 秒，输完不用点任何东西。" else this[UiText.ACCOUNT_CODE_NO_WAIT]

    override fun accountAuthlibNote(path: String): String =
        "启动时还要往 JVM 参数里挂一个 authlib-injector（第一次会下几十 KB，存在 " + path +
        " 下面），不挂它游戏拿不到你的身份。"

    override fun accountLoginDone(relogin: Boolean, name: String): String =
        (if (relogin) "已重新登录：" else "已登录：") + name + "，接下来启动游戏就用这个账号。"

    override fun accountLoginFailed(relogin: Boolean, reason: String): String =
        (if (relogin) "重新登录失败：" else "登录失败：") + reason

    override fun accountExternalLoginDone(name: String): String =
        "已登录外置服账号：" + name + "，接下来启动游戏就用这个账号。"

    override fun accountExternalLoginFailed(reason: String): String =
        "外置登录失败：" + reason

    override fun accountRemoved(name: String): String =
        "已从列表里移除 " + name + "（只删本地令牌，账号本身没事）。"

    override fun accountRemoveFailed(reason: String): String =
        "移除失败：" + reason

    override fun accountCurrentLine(detail: String): String =
        "当前：" + detail

    override fun accountServerLine(address: String): String =
        "外置登录 · " + address

    override fun accountMicrosoftLine(uuid: String): String =
        "微软账号 · " + uuid

    override fun accountLastLoginLine(stamp: String, ownership: String): String =
        "上次登录：" + stamp + (if (ownership.isEmpty()) "" else " · " + ownership)

    // ---- 模组页（docs/73 H3 第十四批）----

    override fun modsScanUnreadable(dir: String): String =
        "读不了这个目录：" + dir

    override fun modsDepLookupFailed(title: String, reason: String): String =
        title + " 的前置没查出来：" + reason

    override fun modsInstallFailed(title: String, reason: String): String =
        "装 " + title + " 失败：" + reason

    override fun modsInstallCancelled(title: String): String =
        "已取消装 " + title + "。"

    override fun modsInstalledInto(instance: String, title: String, version: String, size: String): String =
        "已装进 " + instance + "：" + title + " " + version + "（" + size + "）"

    override fun modsTailRequired(count: Int): String =
        "。它还要 " + count + " 个前置，正在展开整棵依赖树，展开后在下面点「一次装齐」。"

    override fun modsTailOptional(count: Int): String =
        "。它自己就能跑，作者另外标了 " + count + " 个建议一起装的，已列在下面的卡片里。"

    override fun modsTailIncompatible(count: Int): String =
        "。作者标了它跟 " + count + " 个模组不能一起用，已列在下面的卡片里。"

    override fun modsTailEmbedded(count: Int): String =
        "。它自带 " + count + " 个依赖，不用再装，已列在下面的卡片里。"

    override fun modsDepsInstalled(count: Int, names: String): String =
        "装了 " + count + " 个：" + names + "。"

    override fun modsDepsMissing(count: Int, names: String): String =
        "还有 " + count + " 个没装上：" + names

    override fun modsDepsInstallFailed(reason: String): String =
        "装前置失败：" + reason

    override fun modsDroppedNonJar(count: Int): String =
        "另外 " + count + " 个不是 .jar，没动它们。"

    override fun modsCopying(file: String): String =
        "正在复制 " + file

    override fun modsLoaderLine(name: String): String =
        "加载器：" + name

    override fun modsInstalling(slug: String, detail: String): String =
        "正在装 " + slug + "…" + detail

    override fun modsProgressDetail(stage: String, percent: Int?): String =
        if (percent == null) "（" + stage + "）" else "（" + stage + " " + percent + "%）"

    override fun modsPickInstanceTitle(count: Int): String =
        "装在哪个实例里（共 " + count + " 个）："

    override fun modsInstanceChip(name: String, gameVersion: String, loaderName: String): String =
        name + "  ·  " + gameVersion + "  " + loaderName

    override fun modsDownloadCount(label: String): String =
        label + " 次下载"

    override fun modsAuthor(name: String): String =
        "作者 " + name

    override fun modsDepsRequiredTitle(count: Int): String =
        "前置依赖 · " + count + " 个要保持顺序安装"

    override fun modsDepRequiredBy(names: String): String =
        "被 " + names + " 需要"

    override fun modsOptionalTitle(count: Int): String =
        "可选依赖 · " + count + " 个（不装也能启动）："

    override fun modsDepSuggestedBy(name: String): String =
        " —— " + name + " 建议一起装"

    override fun modsBlockingTitle(count: Int): String =
        "冲突 · " + count + " 个不能一起用："

    override fun modsDepDeclaredBy(names: String): String =
        "（" + names + " 声明）"

    override fun modsEmbeddedTitle(count: Int): String =
        "已内置 · " + count + " 个不用另装："

    override fun modsDepBundledBy(names: String): String =
        "（" + names + " 自带）"

    override fun modsSkippedTitle(count: Int): String =
        "跳过 " + count + " 个："

    override fun modsDepRequiredByShort(name: String): String =
        "（" + name + " 需要）"

    // ---- 依赖解析（docs/73 H3 第七十五批）----

    override fun modsDepTooManyShown(limit: Int, shown: Int): String =
        "依赖超过 " + limit + " 个，只展开了前 " + shown + " 个。"

    override fun modsDepTooManyRest(limit: Int): String =
        "依赖超过 " + limit + " 个，后面的没有再展开。"

    override fun modsDepCycle(): String =
        "依赖关系疑似成环，已停止展开。"

    override fun modsDepParsingRequired(count: Int): String =
        "解析 " + count + " 个前置模组"

    override fun modsDepCheckingBlocking(count: Int): String =
        "核对 " + count + " 个不兼容声明"

    override fun modsDepParsingOptional(count: Int): String =
        "解析 " + count + " 个可选依赖"

    override fun modsDepCheckingEmbedded(count: Int): String =
        "核对 " + count + " 个内置依赖"

    override fun modsDepQueryingMods(count: Int): String =
        "查询 " + count + " 个模组"

    override fun modsDepInstalling(title: String, index: Int, total: Int): String =
        "装 " + title + "（" + index + "/" + total + "）"

    override fun modsDepAlreadyInstalled(): String =
        "这个实例已经装了"

    override fun modsDepTooDeep(title: String, depth: Int): String =
        title + " 在依赖树里超过 " + depth + " 层，没有继续展开。"

    override fun modsDepVersionLookupFailed(reason: String): String =
        "查版本失败：" + reason

    override fun modsDepNoMatchingFile(): String =
        "没有适配当前游戏版本/加载器的文件"

    override fun modsDepUnknownReason(): String =
        "未知原因"

    override fun modsDepNetworkError(): String =
        "网络错误"

    // ---- 查服务器状态（docs/73 H3 第七十五批）----

    override fun serverStatusBadJson(reason: String): String =
        "服务端回的不是能读的 JSON：" + reason

    override fun serverStatusBadJsonHint(): String =
        "这个端口上跑的可能不是 Minecraft 服务端，或者中间有个代理改写了回执。"

    override fun serverStatusNotObject(): String =
        "服务端回的不是一个 JSON 对象。"

    override fun serverStatusNotObjectHint(): String =
        "这个端口上跑的可能不是 Minecraft 服务端。"

    override val packsHintNetwork: String =
        "检查网络后重试；Modrinth 在大陆偶尔连不上，换个时间或挂代理再试。"

    override val packsFetchFailed: String = "连不上 Modrinth"

    override fun packsSearchParseFailed(reason: String): String =
        "解析 Modrinth 搜索结果失败：" + reason

    override val packsBadResponse: String = "响应格式不对"

    override fun packsVersionsParseFailed(reason: String): String =
        "解析 Modrinth 版本列表失败：" + reason

    override fun packsQueryingVersions(slug: String): String =
        "查询 " + slug + " 的版本列表"

    override fun packsNoMatchingFile(slug: String, gameVersion: String): String =
        "Modrinth 上 " + slug + " 没有适配 " + gameVersion + " 的文件"

    override val packsAnyVersion: String = "任意版本"

    override val packsNoMatchingFileHint: String =
        "换一个游戏版本，或者到这个包的主页看它都支持哪些版本。"

    override fun packsDirUncreatable(dirName: String, path: String): String =
        "建不了 " + dirName + " 目录：" + path

    override val packsDirUncreatableHint: String =
        "看这个目录在不在、有没有写权限；实例目录整个不见了就重新建一个实例。"

    override fun packsFileNameUnusable(fileName: String): String =
        "Modrinth 给的文件名不可用：" + fileName

    override val packsFileNameUnusableHint: String =
        "这个版本上传得有问题，换一个版本或换一个包试试。"

    override fun packsDownloading(fileName: String): String = "下载 " + fileName

    override fun packsVerifying(fileName: String): String = "校验 " + fileName

    override fun packsDownloadFailed(fileName: String, reason: String): String =
        "下载 " + fileName + " 失败：" + reason

    override val packsStageVersions: String = "查询版本"

    override val packsStageDownload: String = "下载文件"

    override val packsStageVerify: String = "校验文件"
    override fun instanceDeleteRenamed(from: String, to: String): String =
        "已把 " + from + " 改名为 " + to + "，没有递归删除。"

    override fun instanceDeleteDone(name: String, files: Int, size: String): String =
        "已删除 " + name + "：" + files + " 个文件，释放 " + size + "。"

    override fun instanceDeleteFailedRolledBack(detail: String): String =
        "删除失败：" + detail + "（目录已改回原名）"

    override fun instanceDeleteFailedKept(detail: String, path: String): String =
        "删除失败：" + detail + "（目录保持改名状态：" + path + "）"

    override fun instanceDeleteOutsideRoot(root: String, target: String): String =
        "目标不在 " + root + " 之内，拒绝删除：" + target

    override fun instanceDeleteLocked(): String = "这一版被锁上了，先把锁解开再删。"

    override fun instanceDeleteDirMissing(path: String): String = "版本目录不存在：" + path

    override fun instanceDeleteShared(count: Int, names: List<String>): String =
        "同一目录还被另外 " + count + " 个实例登记着：" + names.joinToString("；") + "。先移除那些登记再删。"

    override fun instanceDeleteSavesMoveFailed(): String = "存档目录搬移失败（可能被占用）"

    override fun instanceDeleteRenameFailed(): String = "目录改名失败（很可能有进程占用）"

    override fun instanceDeleteDirStillThere(): String = "文件已删完但目录仍然存在"

    override fun instanceDeleteDenied(): String = "删除被拒绝（只读或被占用）"

    override fun instanceDeleteFileGone(): String = "文件已不存在"

    override fun instanceDeleteUnknownError(): String = "未知错误"

    override fun instanceDirLabel(dirName: String): String = when (dirName) {
        "mods" -> "模组"
        "saves" -> "存档"
        "config" -> "配置"
        "logs" -> "日志"
        "crash-reports" -> "崩溃报告"
        "resourcepacks" -> "资源包"
        "shaderpacks" -> "光影"
        "screenshots" -> "截图"
        else -> dirName
    }

    override fun instanceDetailsJsonReadFailed(reason: String): String = "读版本 json 失败：" + reason

    override fun instanceDetailsJsonUnparsable(name: String): String =
        "版本 " + name + " 解析不出来（可能是 json 格式不对）"

    override fun instanceDetailsVersionFileMissing(path: String): String = "找不到版本文件：" + path

    override fun integritySummaryNoManifest(): String = "没有可对照的清单"

    override fun integritySummaryHealthy(total: Int): String = "对照清单的 " + total + " 个文件都在"

    override fun integritySummaryProblems(total: Int, ok: Int, missing: Int, broken: Int): String =
        "对照清单的 " + total + " 个文件里，" + ok + " 个没问题，" + missing + " 个缺了，" + broken + " 个坏了"

    override fun integrityVersionJsonMissing(versionId: String): String =
        "找不到版本 json：versions/" + versionId + "/" + versionId + ".json 不存在或读不了，没有清单就没法对照。"

    override fun integrityAssetIndexUnreadable(path: String): String =
        "资源索引读不了：" + path + "（内容不是合法的 asset index）"

    override fun integrityAssetIndexMissing(): String =
        "资源索引缺失，这一次没法检查 assets/objects 里的资源文件；补上索引后再查一次就能一并校验。"

    override fun integrityNoEntries(): String = "版本 json 里没有任何文件条目，没有什么可校验的。"
    override fun loaderMetaEmpty(brand: String): String = brand + " 元数据为空：服务器返回了空响应"

    override fun loaderListParseFailed(brand: String, reason: String): String =
        brand + " loader 列表解析失败：" + reason

    override fun loaderNoVersions(brand: String): String = brand + " 元数据里没有任何 loader 版本"

    override fun loaderNoUsableVersions(brand: String): String = brand + " 元数据里没有可用的 loader 版本（字段缺失）"

    override fun loaderProfileEmpty(brand: String): String = brand + " profile json 为空：服务器返回了空响应"

    override fun loaderProfileParseFailed(brand: String, reason: String): String =
        brand + " profile json 解析失败：" + reason

    override fun loaderProfileNoLibraries(brand: String): String = brand + " profile json 里没有 libraries 字段"

    override fun loaderProfileNoMainClass(brand: String): String = brand + " profile json 里没有 mainClass 字段"

    override fun loaderProfileNotBrand(brand: String, mainClass: String): String =
        brand + " profile json 的 mainClass 不像 " + brand + "：" + mainClass

    override fun loaderWriteProfileCancelled(): String = "写版本 json 时被取消"

    override fun loaderUnknownVersion(): String = "未知版本"

    override fun loaderUnknownError(): String = "未知错误"

    override fun loaderRecommended(): String = "推荐"

    override fun loaderLatest(): String = "最新"

    override fun loaderStable(): String = "稳定"

    override fun loaderPrerelease(): String = "预发布"

    override fun forgeListEmpty(): String = "Forge 版本清单为空：服务器返回了空响应"

    override fun forgeListParseFailed(reason: String): String = "Forge 版本清单解析失败：" + reason

    override fun forgeNoPromosField(): String = "Forge 版本清单里没有 promos 字段"

    override fun forgeNoVersionForGame(gameVersion: String): String =
        "Forge 没有为 " + gameVersion + " 发布版本（清单里没有 " + gameVersion + "-recommended / -latest）"

    override fun forgeNoVersionInMaven(gameVersion: String, prefix: String): String =
        "Forge 没有为 " + gameVersion + " 发布版本（maven 清单里没有 " + prefix + " 开头的条目）"

    override fun neoForgeListEmpty(): String = "NeoForge 版本清单为空：服务器返回了空响应"

    override fun neoForgeNotMaven(head: String): String =
        "NeoForge 版本清单不像 maven-metadata.xml（开头是：" + head + "）"

    override fun neoForgeNoMinecraftVersion(): String = "NeoForge 版本清单里没有一条能认出对应的 Minecraft 版本"
    override fun modpackBrowserFileNameNotMrpack(fileName: String): String =
        "Modrinth 给的文件名不是 .mrpack：" + fileName

    override val modpackBrowserFileNameNotMrpackHint: String =
        "这个版本上传得有问题，换一个版本或换一个整合包试试。"

    override fun modpackBrowserCacheDirUncreatable(path: String): String =
        "建不了整合包缓存目录：" + path

    override val modpackBrowserCacheDirUncreatableHint: String =
        "看这个目录的上级在不在、有没有写权限；磁盘满了也会这样。"

    override fun modpackBrowserDownloadFailed(reason: String): String =
        "下载整合包失败：" + reason

    override val modpackBrowserStageDownload: String = "下载整合包"

    override val modpackTryAnotherPack: String = "换一个整合包试试。"

    override val modpackTryAnotherVersion: String = "换一个版本再试。"

    override val modpackManifestUnreadable: String =
        "这个版本的文件清单读不出来，平台返回的格式不对"

    override val modpackManifestEmpty: String =
        "这个版本的文件清单是空的，装了也没有内容"

    override val modpackWarnNoGameVersion: String =
        "这个版本没写目标游戏版本，导入时可能对不上"

    override fun modpackNoVersions(name: String): String =
        "《" + name + "》在平台上还没有任何一个版本"

    override fun modpackFetchHttpStatus(status: Int, url: String): String =
        "服务器返回 HTTP " + status + "：" + url

    override val modpackFetchHintNetwork: String =
        "检查网络后重试；这两个站点都在境外，偶尔连不上，换个时间或挂代理再试。"

    override val technicEmptyList: String = "平台返回的整合包列表是空的"

    override val technicVersionsUnreadable: String =
        "这个 Technic 整合包的版本列表读不出来，平台返回的格式不对"

    override val technicVersionsUnreadableHint: String =
        "换一个整合包试试，或者到 Technic 的网站上看看这个包还在不在。"

    override val technicWarnMd5Only: String =
        "这个平台的清单只给 MD5 校验值，装完不会逐个核对文件是否完整"

    override fun technicWarnNoUrl(count: Int): String =
        "有 " + count + " 个文件平台没给下载地址，装不了"

    override val ftbNoDetail: String = "一个 FTB 整合包的资料都没取到"

    override val ftbEmptyList: String = "平台返回的整合包列表里一个包都没有"

    override val ftbVersionsFailed: String = "取不到这个 FTB 整合包的版本列表"

    override val ftbManifestUnreadableHint: String =
        "换一个版本再试，或者到 FTB 的网站上看看这个包还在不在。"

    override fun ftbWarnServerOnly(count: Int): String =
        "有 " + count + " 个服务端专用的文件没装（客户端用不到）"


    override fun adoptNotDirectory(path: String): String = "这个路径不是目录：" + path

    override val adoptNotDirectoryHint: String = "选一个服务端文件夹再试。"

    override fun adoptNoScriptOrJar(path: String): String =
        "这里既没有开服脚本（start.bat / run.bat），也没有任何 jar：" + path

    override val adoptNoScriptOrJarHint: String =
        "确认一下是不是少选了一层 —— 服务端目录里应当有 server.jar 或 start.bat。"

    override val adoptEvidenceNeoForgeLib: String = "libraries/net/neoforged 目录"

    override val adoptEvidenceNeoForgeJar: String = "jar 文件名 neoforge-"

    override val adoptEvidenceForgeLib: String = "libraries/net/minecraftforge 目录"

    override val adoptEvidenceForgeJar: String = "jar 文件名 forge-"

    override val adoptEvidenceMohist: String = "jar 文件名 mohist"

    override val adoptEvidencePurpur: String = "jar 文件名 purpur"

    override val adoptEvidenceFolia: String = "jar 文件名 folia"

    override val adoptEvidenceLeaves: String = "jar 文件名 leaves"

    override val adoptEvidenceVelocity: String = "jar 文件名 velocity"

    override val adoptEvidenceWaterfall: String = "jar 文件名 waterfall"

    override val adoptEvidencePaper: String = "jar 文件名 paper"

    override val adoptEvidenceFabric: String = "jar 文件名 fabric-server"

    override val adoptEvidenceVanilla: String = "jar 文件名 server.jar / minecraft_server"

    override val adoptEvidenceScriptOnly: String =
        "只有开服脚本，jar 名字认不出核心；按原版记，可在配置里改"

    override fun adoptBackupFailed(detail: String): String = "备份开服脚本失败：" + detail

    override val adoptBackupFailedHint: String =
        "原脚本没有被改动。检查一下目录是不是只读，或者换个位置再接管。"

    override val httpDownloadCancelledMakeDir: String = "建目录时被取消"

    override val httpDownloadNoUrl: String = "没有可用的下载地址"

    override val httpDownloadFailed: String = "下载失败"

    override fun httpDownloadRetrying(reason: String): String = reason + "（重试中）"

    override val httpDownloadRangeRejected: String =
        "服务器拒绝了断点（HTTP 416），已清掉半成品，将从零重下"

    override fun httpDownloadResumeMismatch(base: Long, from: Long): String =
        "续传起点对不上（要 " + base + "，服务器给 " + from + "），已清掉半成品"

    override fun httpDownloadPartShort(expected: Long, actual: Long): String =
        "半成品读不全（期望 " + expected + " 字节，读到 " + actual + "），已清掉"

    override fun httpDownloadNotReady(path: String): String = "还没准备好写盘" + path

    override val httpDownloadCancelled: String = "下载已取消"

    override fun httpDownloadInterrupted(got: Long, total: Long): String =
        "下载中断：已收到 " + got + " / " + total + " 字节"

    override fun httpDownloadSizeMismatch(expected: Long, actual: Long): String =
        "大小不符：期望 " + expected + "，实际 " + actual

    override fun httpDownloadSha1Mismatch(expected: String, actual: String): String =
        "sha1 校验失败：期望 " + expected + "，实际 " + actual

    override fun httpDownloadFailedWith(reason: String): String = "下载失败：" + reason

    override val httpDownloadProbeCancelled: String = "探测分段已取消"

    override fun httpDownloadNoPartial(status: Int): String =
        "分段请求没有拿到 206（HTTP " + status + "）"

    override fun httpDownloadSegmentNotReady(path: String): String =
        "分段还没准备好写盘：" + path

    override val httpDownloadSegmentCancelled: String = "分段下载已取消"

    override fun httpDownloadSegmentShort(got: Long, expected: Long): String =
        "这一段只收到 " + got + " / " + expected + " 字节"

    override val httpDownloadPromoteCancelled: String = "写入目标文件时被取消"

    override fun modsNameList(names: List<String>): String =
        names.joinToString("、")

    override fun modsFailReason(title: String, reason: String): String =
        title + "（" + reason + "）"

    override fun manifestCacheHint(stamp: String): String =
        "联不上版本服务器，用的是本地缓存的版本列表（更新于 " + stamp + "）。"

    override fun manifestCacheHintNoTime(): String =
        "联不上版本服务器，用的是本地缓存的版本列表（更新于 上次联网时）。"

    // ---- 整合包页（docs/73 H3 第十六批）----

    override fun modpackDropOneOnly(name: String): String =
        "一次只解析一个：先看 " + name + "，其余的等这个装完再拖。"

    override fun modpackRepairProgress(done: Int, total: Int, doneSize: String, totalSize: String): String =
        "已补 " + done + " / " + total + " 个（" + doneSize + " / " + totalSize + "）"

    override fun modpackRepairDone(count: Int): String =
        "补齐了：" + count + " 个文件都落到磁盘上了，去启动就行。"

    override fun modpackFormatLine(kindLabel: String, gameSummary: String): String =
        "格式 " + kindLabel + " · 游戏 " + gameSummary

    override fun modpackSourceLine(kindLabel: String, summary: String): String =
        "来源 " + kindLabel + " · 游戏 " + summary

    override fun modpackFileCountSize(files: Int, sizeText: String): String =
        files.toString() + " 个文件要下载，共 " + sizeText

    override fun modpackContentFiles(total: Int, detail: String): String =
        "配置层 " + total + " 个文件：" + detail

    override fun modpackRemoteFileCount(files: Int, title: String): String =
        files.toString() + " 个文件要下载" + (if (title.isEmpty()) "" else "（" + title + "）")

    override fun modpackOverrideDirs(dirs: String): String =
        "覆盖层：" + dirs

    override fun modpackCanceledAt(step: String): String =
        "导入已中断（停在「" + step + "」）。已经下好的文件留在实例目录里，但这条导入流程停了：再点「开始导入」会整包重来一遍，并且可能另存一个新实例。"

    override fun modpackFinishedTitle(name: String, incomplete: Boolean): String =
        (if (incomplete) "导入没装齐：" else "导入完成：") + name

    override fun modpackFinishedDetail(downloadedFiles: Int, downloadedBytes: String, overrideFiles: Int, contentFiles: Int, modJars: Int, duration: String): String =
        "包内文件 " + downloadedFiles + " 个（" + downloadedBytes + "），overrides 写进去 " + overrideFiles + " 个（包里共 " + contentFiles + " 个，其中模组 jar " + modJars + " 个），用时 " + duration

    override fun modpackDownloadsLine(author: String, downloads: String): String =
        (if (author.isEmpty()) "" else author + " · ") + downloads + " 次下载"

    override fun modpackDurationSeconds(seconds: Long): String =
        seconds.toString() + " 秒"

    override fun modpackDurationMinutes(minutes: Long, seconds: Long): String =
        minutes.toString() + " 分 " + seconds + " 秒"

    override fun modpackDurationHours(hours: Long, minutes: Long): String =
        hours.toString() + " 小时 " + minutes + " 分"

    // ---- 整合包解析（docs/73 H3 第六十七批）----

    override val modpackUnnamed: String = "未命名整合包"

    override val modpackParseFailed: String = "解析失败"

    override fun modpackBadJson(file: String, reason: String): String = file + " 不是合法 JSON：" + reason

    override fun modpackNotMinecraft(game: String): String = "这个包是给「" + game + "」的，不是 Minecraft 整合包"

    override fun modpackUnknownFormatVersion(format: Int, supported: Int): String =
        "包的 formatVersion 是 " + format + "，本启动器只验证过 " + supported + "，仍按 " + supported + " 读"

    override val modpackNoMinecraftDep: String = "包里没声明 dependencies.minecraft，无法确定要装哪个游戏版本"

    override fun modpackUnknownLoader(key: String): String = "包声明了本启动器不认识的加载器「" + key + "」，已忽略"

    override fun modpackSkipEscapedPath(path: String): String = "跳过越界路径：" + path

    override fun modpackSkipNoUrl(path: String): String = "跳过没有下载地址的文件：" + path

    override fun modpackSkippedClientFiles(count: Int): String = count.toString() + " 个文件标注为客户端不需要，已跳过"

    override fun modpackMissingSha1(count: Int): String = count.toString() + " 个文件没有 sha1，下载后无法校验完整性"

    override fun modpackDroppedEscapedFiles(count: Int): String = count.toString() + " 个文件的路径越出了实例目录，已丢弃"

    override val modpackBadPackmeta: String = "mcbbs.packmeta 不是合法 JSON，改读 manifest.json"

    override val modpackBadManifest: String = "manifest.json 也不是合法 JSON"

    override val modpackNoMetaFile: String = "整合包里的 mcbbs.packmeta / manifest.json 都读不出来"

    override val modpackNoGameVersion: String =
        "该整合包未提供游戏版本信息（addons 里缺 game，CurseForge 的 manifest.json 里也没有 minecraft.version），无法安装"

    override fun modpackOptifineIgnored(version: String): String =
        "包声明了 OptiFine " + version + "，本启动器暂不支持，已忽略（不影响启动，只是没高清修复）"

    override fun modpackUnknownAddon(id: String): String = "包声明了不认识的组件「" + id + "」，已忽略"

    override val modpackManifestOnly: String = "包只有 manifest.json（没有 mcbbs.packmeta），按 MCBBS 字段读"

    override val modpackCurseManifest: String = "这是 CurseForge 格式的 manifest.json，按 manifest.json 的 minecraft 字段读"

    override fun modpackArchiveMissing(path: String): String = "文件不存在：" + path

    override fun modpackArchiveEmpty(name: String): String = "文件是空的：" + name

    override fun modpackZipNoEntries(name: String): String = "压缩包里没有任何文件：" + name

    override fun modpackMetaFileMissing(file: String): String = "包里找不到 " + file

    override fun modpackUnknownFormat(indexName: String, metaName: String): String =
        "认不出这个整合包格式（既没有 " + indexName + "，也没有 " + metaName +
            "）。如果是 Prism/HMCL 的 mmc-pack.json 包，本启动器还没实现。"

    override fun modpackZipOpenFailed(reason: String): String = "打不开压缩包（不是 zip 或文件损坏）：" + reason

    override val modpackZipOpenFailedHint: String = "确认文件完整、没有被别的程序占着，再选一次。"

    override val modpackUnknownError: String = "未知错误"

    override fun modpackReadingArchive(name: String): String = "读取 " + name

    override fun modpackPreparingInstall(summary: String): String = "准备安装 " + summary

    override val modpackCanceledInstallingGame: String = "装游戏本体时被取消"

    override fun modpackInstanceDirFailed(path: String): String = "无法创建实例目录：" + path

    override val modpackInstanceDirFailedHint: String = "看游戏目录能不能写、磁盘是不是满了。"

    override fun modpackFileCount(count: Int): String = "共 " + count + " 个文件"

    override fun modpackDownloadedProgress(done: Int, total: Int): String = "已完成 " + done + " / " + total + " 个文件"

    override fun modpackDownloadInterrupted(reason: String): String = "下载整合包文件中断：" + reason

    override val modpackDownloadInterruptedHint: String = "检查网络或换一个下载源再试。"

    override fun modpackDownloadFailed(count: Int, detail: String): String = count.toString() + " 个文件没下下来：" + detail

    override fun modpackExtracting(layers: List<String>): String = "解压 " + layers.joinToString(" → ")

    override val modpackWritingSettings: String = "写入实例设置"

    override fun modpackWriteArgsFailed(reason: String): String = "把整合包的启动参数写进实例失败：" + reason

    override val modpackReadyToLaunch: String = "可以启动了"

    override fun modpackVerifying(count: Int): String = "核对 " + count + " 个文件"

    override fun modpackVerifiedProgress(done: Int, total: Int): String = "已核对 " + done + " / " + total + " 个文件"

    override fun modpackWriteFileFailed(path: String): String = "建不出这个文件：" + path

    override fun modpackExtractFileFailed(path: String, reason: String): String = "解压 " + path + " 失败：" + reason

    override fun modpackOverridesSkippedUserData(count: Int): String =
        count.toString() + " 个 overrides 文件会覆盖已有存档/截图/日志，已跳过（" +
            "需要覆盖请允许后再导入）"

    override fun modpackOverridesSkippedEscape(count: Int): String =
        count.toString() + " 个 overrides 文件的目标路径越出了实例目录，已丢弃"

    override fun modpackOverridesEmpty(dirs: List<String>): String =
        "包里的 " + dirs.joinToString("/") + "/ 是空的：这个包没有带任何文件，" +
            "导入后只有游戏本体和加载器。想要模组请在导出时勾上「模组」再导一次"

    override val modpackModsEmpty: String =
        "包里的 mods/ 是空的（0 个 jar）：导入后不会有任何模组。" +
            "如果这份包是导出的，导出时请确认勾选了「模组」"

    // ---- Forge / NeoForge 安装器（docs/73 H3 第六十八批）----

    override fun installerLookupVersions(loader: String, gameVersion: String): String =
        "查询 " + gameVersion + " 可用的 " + loader + " 版本…"

    override fun installerAlreadyInstalled(versionId: String): String =
        "本机已装好 " + versionId + "，跳过安装"

    override fun installerReuse(name: String): String = "复用已下载的安装器 " + name

    override fun installerDownload(name: String): String = "下载 " + name

    override fun installerDownloadProgress(done: Int, total: Int): String =
        "下载安装器 " + done + "/" + total

    override fun installerDownloadFailed(loader: String, reason: String): String =
        loader + " 安装器下载失败：" + reason

    override fun installerNotJar(loader: String, path: String): String =
        "下载到的 " + loader + " 安装器不是有效的 jar：" + path

    override val installerWriteProfiles: String =
        "写入 launcher_profiles.json（installer 的前置要求）"

    override fun installerRunning(loader: String, minutes: String, logName: String): String =
        "运行 " + loader + " 安装器（约 " + minutes + " 分钟，日志：" + logName + "）"

    override val installerVerifying: String = "校验安装结果"

    override fun installerExitCode(loader: String, code: Int, logPath: String): String =
        loader + " 安装器退出码 " + code + "，日志在 " + logPath

    override fun installerNoVersionJson(versionId: String, logPath: String): String =
        "安装器跑完了但没有产出 " + versionId + ".json，日志在 " + logPath

    override fun installerWrongProfile(
        loader: String,
        inheritsFrom: String?,
        mainClass: String,
        logPath: String,
    ): String =
        "产出的版本 json 不像 " + loader + "（inheritsFrom=" + inheritsFrom +
            "，mainClass=" + mainClass + "），日志在 " + logPath

    override val installerUnknownError: String = "未知错误"

    override fun clientJarExists(mb: Long): String = "版本 jar 已存在（" + mb + " MB）"

    override fun clientJarMissingVanilla(loader: String, vanillaVersion: String, path: String): String =
        "缺原版 " + vanillaVersion + ".jar，无法补齐 " + loader + " 的版本 jar；" +
            "请先安装原版 " + vanillaVersion + "（路径：" + path + "）"

    override fun clientJarCopy(from: String, to: String): String = "复制原版 " + from + " → " + to

    override val clientJarCopyCanceled: String = "复制版本 jar 时被取消"

    override fun forgeNoVersions(gameVersion: String): String =
        "Forge 没有为 " + gameVersion + " 发布版本，也没有拉到 maven 版本清单"

    override fun neoforgeNoRelease(vanillaVersion: String): String =
        "NeoForge 没有为 " + vanillaVersion + " 发布版本；" +
            "可以先去「下载」页装原版，或换一个 NeoForge 支持的游戏版本。"

    override fun neoforgeCannotPick(vanillaVersion: String): String =
        "从 NeoForge 清单里挑不出能装在 " + vanillaVersion + " 上的版本"

    override val neoforgeNoInstallerProfile: String =
        "安装器里没有可读的 version.json，跳过目标复核"

    override fun neoforgeTargetMismatch(chosen: String, declared: String, wanted: String): String =
        "NeoForge " + chosen + " 是给 Minecraft " + declared + " 的，不是 " + wanted +
            "；请换一个版本，或先装 " + declared + "。"

    override fun neoforgeTargetConfirmed(chosen: String, declared: String): String =
        "已确认 " + chosen + " 对应 Minecraft " + declared

    override val neoforgeNoLibraryList: String = "安装器里没有可读的库清单，跳过预铺"

    override fun neoforgeLibrariesPresent(count: Int): String =
        "依赖库 " + count + " 个都已在本地"

    override fun neoforgePreparingLibraries(count: Int, skipped: Int): String =
        "预铺依赖库 " + count + " 个" + if (skipped > 0) "（" + skipped + " 个已存在）" else ""

    override fun neoforgePreparingLibrariesProgress(done: Int, total: Int): String =
        "预铺依赖库 " + done + "/" + total

    override fun neoforgeLibrariesFailed(count: Int, detail: String): String =
        "NeoForge 依赖库有 " + count + " 个没下下来，安装器会因此装不全。\n" + detail

    // ---- 下载失败的说法（docs/73 H3 第六十九批）----

    override fun downloadHeadline(count: Int, kind: String): String =
        "还有 " + count + " 个文件没下下来：" + kind

    override val downloadKindContent: String = "下下来的内容和清单对不上，需要重新下载"

    override val downloadKindNetwork: String = "多半是网络断过，重试一次通常就好"

    override val downloadKindServer: String = "服务器那边没给，可能是地址或镜像出了问题"

    override val downloadKindDisk: String = "写不进磁盘，检查一下剩余空间和目录权限"

    override val downloadKindMixed: String = "原因不止一种，见下面几行"

    override val downloadHintContent: String = "内容和清单对不上，重下这几个文件才有用；已经下好的会跳过。"

    override val downloadHintNetwork: String = "检查网络后重试一次；已经下好的会跳过。"

    override val downloadHintServer: String = "换一个下载源重试；已经下好的会跳过。"

    override val downloadHintDisk: String = "腾出磁盘空间或检查目录权限后再试；已经下好的会跳过。"

    override val downloadHintMixed: String = "重试一次看看；已经下好的会跳过。"

    override fun downloadLine(name: String, reason: String): String = name + "：" + reason

    override fun downloadMore(rest: Int): String = "另有 " + rest + " 个没列出来"

    override fun modpackRepairStillMissing(count: Int, detail: String): String =
        count.toString() + " 个文件还是没下下来：" + detail

    override fun modpackRepairMismatch(summary: String): String =
        "文件下来了但和清单还是对不上：" + summary

    // ---- 服务端运行期日志（docs/73 H3 第七十批）----

    override val serverNoticeNoHost: String = "后端没装配，起不了服务端。"

    override fun serverNoticeNoDir(dir: String): String = "目录不存在：" + dir

    override val serverNoticeNoScript: String =
        "这个目录里没有开服脚本（start.bat / run.bat）。先在上面装一次服务端，或者把脚本放进来。"

    override fun serverNoticeEula(url: String, fileName: String): String =
        "还没同意 EULA：目录里没有 eula=true。点上面的「安装」会自动写；" +
            "手动开服要先看过 " + url + " 再改 " + fileName + "。"

    override fun serverLogStart(script: String): String = "[启动] " + script

    override fun serverNoticeStartFailed(reason: String): String = "起不来：" + reason

    override val serverNoticeStartCanceled: String = "启动被取消了。"

    override fun serverLogScheduledRestart(clock: String): String = "[定时] " + clock + " 到点，重启服务端"

    override fun serverLogScheduledRun(clock: String, command: String): String =
        "[定时] " + clock + " 到点，执行：" + command

    override fun serverLogScheduledSendFailed(reason: String): String = "[定时] 没发出去：" + reason

    override val serverLogScheduledRestartGaveUp: String = "[定时] 没停下来，放弃这次重启"

    override fun serverLogRconAttached(port: Int): String =
        "[本地] 已接上 RCON（127.0.0.1:" + port + "），之后的命令走它"

    override fun serverLogRconUnreachable(port: Int): String =
        "[本地] RCON 连不上（127.0.0.1:" + port + "），命令改走标准输入"

    override fun serverLogExit(code: Int): String = "[退出] 退出码 " + code

    override fun serverLogCrashGaveUp(count: Int): String =
        "[崩溃] 连续 " + count + " 次没起来，按设置不再自动重启。" +
            "先看控制台里第一条报错，改完再手动启动。"

    override fun serverLogCrashRetry(count: Int, seconds: Int): String =
        "[崩溃] 第 " + count + " 次异常退出，" + seconds + " 秒后自动重启"

    override val serverCommandEmpty: String = "命令是空的，没发出去。"

    override fun serverLogLocalCommand(command: String): String = "[本地] " + command

    override fun serverLogRconReply(line: String): String = "[RCON] " + line

    override fun serverLogRconSendFailed(reason: String): String = "[RCON] 发不出去：" + reason

    override val serverLogStdinClosed: String = "[本地] 发不出去：标准输入已经关了"

    override val serverCommandStdinClosed: String = "标准输入已经关了"

    override val serverLogStopRequested: String = "[本地] stop"

    override val serverLogForceKilled: String = "[本地] 15 秒没有退出，强制结束"

    // ---- 服务端端口（docs/73 H3 第七十批）----

    override fun portOccupiedBy(people: List<String>): String =
        "现在占着它的是 " + people.joinToString("、") + "。"

    override fun portOwner(name: String, pid: Long): String = name + "（pid " + pid + "）"

    override val portOwnerUnknown: String = "某个程序"

    override fun portOccupied(port: Int, who: String, propertiesPath: String): String =
        port.toString() + " 端口已经被别的程序占着，服务端绑不上，启动会立刻退出。" + who +
            "要改的是 " + propertiesPath + " 里的 server-port 那一行，" +
            "换一个没人用的端口再点启动。另一种可能是你原来那个服务端还开着 —— 那就先把它关掉，不用改端口。"

    override fun portBindFailure(port: Int, propertiesPath: String): String =
        "服务端在绑定 " + port + " 端口时失败了（日志里那句 FAILED TO BIND TO PORT / " +
            "Address already in use 就是这个意思）。最常见的原因是这个端口已经有别的程序在听，" +
            "包括你自己已经开着的另一个服务端。改 " + propertiesPath +
            " 里的 server-port 换一个端口是最快的办法；如果你确定没别人占，重启一次电脑也能清掉。"

    // ---- 诊断包（docs/73 H3 第七十一批）----

    override val diagBundleTitle: String = "鸭嘴兽启动器诊断包"

    override fun diagBundleGeneratedAt(time: String): String = "生成时间：" + time

    override fun diagBundleVersion(version: String): String = "启动器版本：" + version

    override val diagBundleContents: String = "里面有什么："

    override val diagBundleEntryDiagnosis: String =
        "  diagnosis.txt            —— 界面「诊断」页那段文字，最省事的是先看这个"

    override val diagBundleEntrySystem: String = "  system.txt               —— 系统、Java、游戏目录"

    override val diagBundleEntrySettings: String =
        "  settings-redacted.json   —— 设置，微软应用 ID 与 CurseForge key 已清空"

    override val diagBundleEntryInstances: String = "  instances.json           —— 实例登记（只有目录与名称）"

    override val diagBundleEntryLogs: String = "  logs/                    —— 最近几份启动日志"

    override val diagBundleEntryCrashes: String = "  crash-reports/           —— 最近一份崩溃报告（有的话）"

    override val diagBundleEntryInstance: String = "  instance/                —— 那个实例的版本 json"

    override val diagBundleDeleted: String =
        "已经删掉的东西：账号令牌、微软应用 ID、CurseForge key、路径里的用户名（换成了 <home>）。"

    override val diagBundleScanFirst: String =
        "发出去之前自己扫一眼还是值得的：目录名有时会带别人的昵称。"

    override fun diagSysLauncher(value: String): String = "启动器：" + value

    override fun diagSysSystem(value: String): String = "系统：" + value

    override fun diagSysOsVersion(value: String): String = "系统版本：" + value

    override fun diagSysBundledJava(value: String): String = "自带的 Java：" + value

    override fun diagSysCores(count: Int): String = "处理器核数：" + count

    override fun diagSysMemory(mb: Long): String = "可用内存（JVM 视角）：" + mb + " MB"

    override fun diagSysGameRoot(value: String): String = "游戏目录：" + value

    override fun diagSysInstance(value: String): String = "实例：" + value

    override val diagSysNoInstance: String = "没有选中实例"

    override val diagSysJavaFound: String = "探到的 Java："

    override val diagSysJavaNone: String = "  一个都没有"

    override val diagSysJavaManaged: String = "启动器托管"

    override fun diagSysJavaRow(major: Int, path: String, vendor: String?, managed: Boolean): String =
        "  " + major + " · " + path + (vendor?.let { " · " + it } ?: "") +
            (if (managed) " · " + diagSysJavaManaged else "")

    override val diagSysPreview: String = "（孵化版）"

    override fun diagTailOmitted(kb: Long): String = "……（前面 " + kb + " KB 已省略）"

    override fun diagBundleWriteFailed(path: String): String = "写不进这个文件：" + path

    // ---- 陶瓦联机安装（docs/73 H3 第七十二批）----

    override val terracottaInstallFailed: String = "装陶瓦失败"

    override val terracottaCheckingLatest: String = "正在查官方最新版本…"

    override fun terracottaUpToDate(version: String): String = "已经是最新版本（" + version + "）"

    override fun terracottaUpdating(installed: String, latest: String): String =
        "已装的是 " + installed + "，官方最新是 " + latest + "，开始更新…"

    override val terracottaVersionUnknown: String = "未知版本"

    override val terracottaVerifying: String = "正在校验下载到的文件…"

    override val terracottaExtracting: String = "正在解压…"

    override fun terracottaInstalled(version: String): String = "装好了（" + version + "）"

    override fun terracottaLatestUnavailable(reason: String, builtin: String): String =
        "没查到官方最新版（" + reason + "），改用内置的 " + builtin + "。"

    override val terracottaNoSha256: String =
        "官方这个版本没给 sha256，跳过摘要校验（渠道仍要求是 https 官方地址）。"

    override fun terracottaDownloading(host: String): String = "正在下载陶瓦（" + host + "）…"

    override val terracottaEmptyDownload: String = "下载完是空文件"

    override fun terracottaSourceFailure(host: String, reason: String): String = host + "：" + reason

    override fun terracottaAllSourcesFailed(tried: List<String>): String =
        "陶瓦下载失败，几个源都试过了：" + tried.joinToString("；")

    override fun terracottaManualHint(asset: String, dir: String): String =
        "也可以自己下载 " + asset + " 解压到 " + dir + "；装好之后点「检查更新」会认出来。"

    override val terracottaDirPlaceholder: String = "陶瓦目录"

    override fun terracottaUnzipFailed(path: String): String = "解不开下载到的压缩包：" + path

    override fun terracottaDirUnwritable(path: String): String = "装陶瓦的目录建不出来：" + path

    override val terracottaDirUnwritableHint: String = "看看这个路径能不能写，或者换一个游戏根目录。"

    override fun terracottaNoExe(path: String): String =
        "解压完了但目录里没有 terracotta 开头的 exe：" + path

    override val terracottaNoExeHint: String = "压缩包可能只下到一半。把这个目录整个删掉，再点一次安装。"

    override val terracottaChecksumMismatch: String =
        "下载到的陶瓦校验不对（可能是网络中间层改了内容），已删掉。请再点一次安装。"

    override val terracottaChecksumMismatchHint: String =
        "如果反复这样，多半是网络中间层在动内容：换个网络，或者自己下载收据页上的包解压到陶瓦目录。"

    // ---- 安卓启动（docs/73 H3 第七十三批）----

    override val androidRendererGl4esLabel: String = "GL4ES（稳妥，最高 GL 2.1）"

    override val androidRendererGl4esNote: String =
        "几乎任何手机都能开，但只能到 GL 2.1 —— 1.17 之后的原版要 GL 3.2，会崩在启动早期。"

    override val androidRendererZinkLabel: String = "Zink（能上 GL 4.x，要 Vulkan）"

    override val androidRendererZinkNote: String =
        "走 Vulkan 转 GL，能吃 GL 3.2+ 与新模组；要求手机有可用的 Vulkan 驱动，且只有 64 位包。"

    override val androidRendererLtwLabel: String = "LTW（实验）"

    override val androidRendererLtwNote: String = "实验性的一层，问题最多，只在你已经知道自己在做什么时选。"

    override val androidDropMemory: String = "内存由实例设置里的「最大内存」统一决定，这一条会让两边打架。"

    override val androidDropBits: String = "安卓上没有得选 32/64 位虚拟机，这一条没有作用。"

    override val androidDropXint: String = "关掉 JIT 之后游戏会卡到不能玩。"

    override val androidDropUnsupported: String = "这一条在安卓的运行时上没有对应支持。"

    override val androidCheckGameDir: String = "游戏目录"

    override val androidCheckJavaRuntime: String = "Java 运行时"

    override val androidCheckRenderer: String = "图形后端"

    override val androidCheckRendererLib: String = "渲染库文件"

    override val androidCheckTmpDir: String = "临时目录"

    override val androidCheckNativeDir: String = "原生库目录"

    override fun androidCheckMissing(path: String): String = "不存在：" + path

    override fun androidCheckJavaMissing(path: String): String = "没装：" + path

    override fun androidCheckJavaNoRelease(path: String): String =
        "目录在，但没有 release 文件，多半是解包断在一半：" + path

    override fun androidCheckJavaNoLibjvm(path: String): String = "找不到 libjvm.so，这份运行时是残缺的：" + path

    override fun androidCheckRendererOnAbi(renderer: String, abi: String): String = renderer + "（" + abi + " 上有这个包）"

    override fun androidCheckRendererNotOnAbi(renderer: String, abi: String): String =
        renderer + " 在 " + abi + " 上没有对应的库，换 GL4ES。"

    override fun androidCheckNotExtracted(path: String): String = "还没解出来：" + path

    override fun androidCheckTmpMissing(path: String): String = "不存在，启动前要建出来：" + path

    override fun androidCheckLine(label: String, detail: String): String = label + "：" + detail

    override fun androidCheckBlocked(lines: List<String>): String = lines.joinToString("；")

    override val androidPrepVersionUnreadable: String = "版本文件读不出来，先把游戏文件下全。"

    override fun androidPrepReady(mainClass: String, count: Int): String =
        "启动准备完成：" + mainClass + "，共 " + count + " 个参数。"

    override fun androidPrepDroppedArg(arg: String, reason: String): String = "忽略了 " + arg + "：" + reason

    override fun androidPrepVersionFile(name: String): String = "版本文件读不出来：" + name + ".json"

    override fun androidGfxSummary(renderer: String, abi: String, count: Int, size: String): String =
        renderer + "（" + abi + "）共 " + count + " 个文件，约 " + size

    override val androidGfxUnknown: String = "未知"

    override val androidGfxStepReady: String = "已就绪"

    override val androidGfxStepDownload: String = "下载"

    override val androidGfxStepVerify: String = "校验"

    override val androidGfxStepDone: String = "完成"

    override val androidGfxVerifyDetail: String = "文件长度"

    override fun androidGfxProgressDetail(done: Int, total: Int): String = done.toString() + "/" + total + " 个文件"

    override fun androidGfxDownloadFailed(reason: String, dir: String): String =
        "下载图形后端失败：" + reason + "（已经下完的部分留在 " + dir + "，再点一次会接着下）"

    override fun androidGfxDirUnwritable(path: String): String = "建不出原生库目录 " + path + "，检查一下存储权限"

    override fun oneClickParsingMeta(versionId: String): String = "解析 " + versionId + " 的版本元数据"

    override fun oneClickMetaFailed(reason: String): String = "拉取版本元数据失败：" + reason

    override fun oneClickPlanFiles(count: Int): String = "共 " + count + " 个文件"

    override fun oneClickResumed(count: Int, megabytes: Long): String =
        "，其中 " + count + " 个接着上次下（省了 " + megabytes + " MB）"

    override fun oneClickDownloadProgress(done: Int, total: Int): String =
        "已完成 " + done + " / " + total + " 个文件"

    override fun oneClickDownloadInterrupted(reason: String): String = "下载中断：" + reason

    override val oneClickDownloadInterruptedHint: String = "检查网络或换一个下载源再试。"

    override fun oneClickDownloadFailures(count: Int, detail: String): String =
        count.toString() + " 个文件没下下来：" + detail

    override fun oneClickJavaNeeded(major: Int): String = "游戏需要 Java " + major

    override fun oneClickJavaProbeFailed(reason: String): String = "探测本机 Java 失败：" + reason

    override fun oneClickJavaMissing(major: Int, component: String?): String =
        "本机没有 Java " + major + "，开始下载" + (component?.let { "（" + it + "）" } ?: "")

    override fun oneClickJavaDownloading(major: Int): String = "正在下载 Java " + major

    override fun oneClickCancelled(loader: String): String = "装 " + loader + " 时被取消"

    override val oneClickDuplicateCopying: String = "这个版本已经装过，另存为新实例…"

    override fun oneClickCopyFailed(reason: String): String = "复制版本目录失败：" + reason

    override fun oneClickCopiedFrom(oldId: String, newId: String): String =
        "已从 " + oldId + " 复制出 " + newId

    override val oneClickRegistering: String = "写入实例登记"

    override fun oneClickRegisterFailed(reason: String): String = "写实例登记失败：" + reason

    override val oneClickRegisterFailedHint: String = "看游戏目录能不能写、磁盘是不是满了。"

    override val oneClickDone: String = "可以启动了"

    override val localKindMod: String = "模组"

    override val localKindShader: String = "光影"

    override val localKindResourcePack: String = "资源包"

    override val localKindDatapack: String = "数据包"

    override val localNoFiles: String = "没有选文件。"

    override fun localPlaced(dirs: String, names: String): String = "已放进 " + dirs + "：" + names

    override fun localAlreadyThere(names: String): String = "本来就在：" + names

    override fun localRejected(name: String, reason: String, hint: String): String =
        name + " 没放进去 —— " + reason + " " + hint

    override fun localNamesMore(first: String, second: String, count: Int): String =
        first + "、" + second + " 等 " + count + " 个"

    override fun localNameList(names: List<String>): String = names.joinToString("、")

    override val localKindUnknown: String =
        "认不出这是什么文件：只能放模组（.jar）和光影 / 资源包 / 数据包（.zip）。"

    override val localKindUnknownHint: String =
        "普通的压缩包要先解压成文件夹，或者到「下载」页里搜同一个包。"

    override fun localWrongSuffix(label: String, suffixes: String): String =
        label + "只收 " + suffixes + "，这个不是。"

    override val localWrongSuffixHint: String = "确认一下是不是选错了文件。"

    override fun localNameConflict(label: String): String =
        label + "目录里已经有一个同名的文件，内容不一样。"

    override fun localNameConflictHint(dir: String, name: String): String =
        "先删掉或改名 " + dir + "/ 里那个 " + name + "，再拖一次。"

    override val localCopyHint: String = "确认目标目录能写、磁盘还有空间。"

    override val localCopyCancelled: String = "复制被中断了"

    override val localCopyCancelledHint: String = "再拖一次。"

    override val localPickAgainHint: String = "换一个文件，或者先在资源管理器里确认它还在。"

    override fun localDirNotCreatable(path: String): String = "建不出目录：" + path

    override val localDirNotCreatableHint: String =
        "看这个目录在不在、有没有写权限；实例目录整个不见了就重新建一个实例。"

    override val localRejectedSeparator: String = "；"

    override val localSentenceSeparator: String = "。"

    override val localSentenceEnd: String = "。"


    // ---- 服务端配置页（docs/73 H3 第十七批）----

    override fun propErrChoice(allowed: List<String>): String = "只能选 " + allowed.joinToString("、") + " 之一。"

    override fun propErrRange(min: Int, max: Int): String = "要在 " + min + " 到 " + max + " 之间。"

    override fun serverConfigInvalid(count: Int): String = "有 " + count + " 项填得不对，先改掉再保存。"

    override fun serverConfigSaved(path: String, running: Boolean): String =
        if (running) "已写入 " + path + "。服务端还在跑，**重启之后才生效**。"
        else "已写入 " + path + "。"

    override fun serverConfigSaveFailed(reason: String): String = "写不进 server.properties：" + reason

    override fun serverConfigAddedToFile(who: String): String = "文件里已经加上了 " + who + "。"

    override fun serverConfigAddedNextStart(who: String): String = "已加上 " + who + "。下次开服就生效。"

    override fun serverConfigAssumedOffline(who: String): String =
        "已加上 " + who + "，但**网络不通，UUID 是按离线规则算的**。" +
        "如果这是个正版服，这个人很可能进不来 —— 联网后重加一次。"

    override fun serverConfigAddFailed(reason: String): String = "加不上：" + reason

    override fun serverConfigWhitelistRemoved(name: String, running: Boolean): String = if (running) "已从白名单文件里删掉 " + name + "。" else "已从白名单里删掉 " + name + "。"

    override fun serverConfigWhitelistRemoveFailed(reason: String): String = "删不掉：" + reason

    override fun serverConfigOpRemoved(name: String): String = "已从 ops.json 里撤掉 " + name + " 的管理员。"

    override fun serverConfigOpRemoveFailed(reason: String): String = "撤不掉：" + reason

    override fun serverConfigWhitelistTitle(count: Int): String = "白名单（" + count + "）"

    override fun serverConfigOpsTitle(count: Int): String = "管理员（" + count + "）"

    override fun serverConfigOpTrailing(levelLabel: String): String = levelLabel + " · 撤掉"

    override fun serverConfigFilesNote(whitelistPath: String, opsPath: String): String = "以上名单存成 " + whitelistPath + " 与 " + opsPath + "。服务端自己也会写这两个文件。"

    override fun serverConfigUnknownOption(value: String): String = "现在写的是「" + value + "」，不在上面的选项里（多半是老版本或模组写的）。"

    override fun serverNoticeRcon(command: String): String = "已把 " + command + " 发进控制台，当场生效。"

    override fun serverNoticeStdin(command: String): String = "已把 " + command + " 发进控制台的标准输入，回执去服务端那一页看。"

    override fun serverNoticeNotRunning(command: String): String = "文件改好了，但服务端进程已经不在了，" + command + " 没发出去，下次开服生效。"

    override fun serverNoticeFailed(command: String, reason: String): String = "文件改好了，但 " + command + " 没发出去（" + reason + "），回上一页手动发一次。"

    override fun serverLevelNotice(chosen: Int, configured: Int): String =
        if (chosen <= 0 || chosen == configured) ""
        else "注意等级：op 命令当场给的是 server.properties 里的 " + configured +
        " 级；对话框里选的 " + chosen + " 级只写在 ops.json 里，" +
        "要按它来就得把「管理员权限等级」改成 " + chosen + " 再重启。"

    // ---- 光影与资源包页（docs/73 H3 第十八批）----
    override fun packsMissing(name: String): String =
        "文件已经不在了：" + name
    override fun packsMoved(title: String, position: Int): String =
        "已把 " + title + " 挪到第 " + position + " 位"
    override fun packsSearchNeedQuery(example: String): String =
        "先输入关键词，比如 " + example
    override fun packsInstalled(file: String, version: String, size: String): String =
        "已装 " + file + "（" + version + "，" + size + "）"
    override fun packsLocalNeedInstance(dirName: String): String =
        "先选一个实例：包要放进这个实例自己的 " + dirName + "/。"
    override fun packsDropNotZip(kindLabel: String): String =
        "拖进来的不是 " + kindLabel + "：这一页只收 .zip。"
    override fun packsDroppedNonZip(count: Int): String =
        "另外 " + count + " 个不是 .zip，没动它们。"
    override fun packsDropHint(dirName: String): String =
        "松手就放进这个实例的 " + dirName + "/ —— 同名不同内容的不覆盖，只提示。"
    override fun packsPickFile(kindLabel: String): String =
        "选一个" + kindLabel
    override fun packsSearchLabel(kindLabel: String, example: String): String =
        "在 Modrinth 搜" + kindLabel + "（如 " + example + "）"
    override fun packsInstalledTitleCount(count: Int): String =
        "已装 · " + count + " 个"
    override fun packsNoDir(dirName: String): String =
        "这个实例还没有 " + dirName + "/ 目录。从上面搜一个装进来，或者把 .zip 手动放进去。"
    override fun packsEmpty(dirName: String): String =
        "空的。从上面搜一个装进来，或者把 .zip 手动放进 " + dirName + "/。"
    override fun packsRowHint(position: Int): String =
        "第 " + position + " 位 · 点条目可停用，按住可拖动换位置"
    override fun packsInstallTo(dirName: String): String =
        "装进 " + dirName + "/"

    override fun searchModrinthTried(translated: String): String =
        "Modrinth 上已按「" + translated + "」搜过，可能是版本或加载器过滤把它排掉了。换个英文名再搜，或者放宽版本 / 加载器。"

    override fun searchTermChip(zh: String, en: String): String = zh + " · " + en

    override fun identityShort(kind: String, name: String): String = kind + " · " + name
    override fun identityCurrentOffline(name: String): String = "离线模式（" + name + "）"
    override fun identityCurrentMicrosoft(name: String): String = "正版账号 " + name
    override fun identityCurrentExternal(name: String, host: String): String =
        "外置登录账号 " + name + if (host.isEmpty()) "" else "（" + host + "）"
    override fun identityDetailExternal(host: String): String =
        if (host.isEmpty()) this[UiText.IDENTITY_DETAIL_EXTERNAL_MISSING] else "外置登录：" + host
    override fun identityDetailMicrosoft(uuid: String): String = "正版账号 UUID " + uuid

    override fun stepDetailLine(stepLabel: String, detail: String): String =
        stepLabel + "：" + detail

    override fun loaderFailedLine(loader: String, stepLabel: String, message: String): String =
        loader + " " + stepLabel + "失败：" + message

    override fun gameInstallFailedLine(stepLabel: String, message: String): String =
        "安装游戏本体失败（" + stepLabel + "）：" + message

    override fun stepStuckLine(stepLabel: String, reason: String): String =
        "卡在「" + stepLabel + "」：" + reason

    override fun stepLoaderInstall(loader: String, version: String): String =
        "安装 " + loader + " " + version

    override fun stepNeoForgeLookup(gameVersion: String): String =
        "查询 " + gameVersion + " 对应的 NeoForge 版本"

    override fun repairNetworkBroken(reason: String): String =
        "补文件时断了：" + reason


    // ---- 诊断页与网络诊断文本（docs/73 H3 第四批）----

    override fun diagLauncherLine(value: String) = "启动器：" + value
    override fun diagSystemLine(value: String) = "系统：" + value
    override fun diagJavaSelfLine(version: String, vendor: String) = "自带的 Java：" + version + "（" + vendor + "）"
    override fun diagGameRootLine(path: String, exists: Boolean) = "游戏目录：" + path + if (exists) "（存在）" else "（不存在）"
    override fun diagSettingsRootLine(path: String) = "设置里的默认目录：" + path
    override fun diagInstancesLine(count: Int) = "已登记的版本：" + count + " 个"
    override fun diagCountValue(count: Int) = count.toString() + " 个"
    override fun diagJavaNoneLine() = "找到的 Java：一个都没有"
    override fun diagJavaLine(major: String, value: String) = "找到的 Java：" + major + " · " + value
    override fun diagJavaValue(path: String, vendor: String, managed: Boolean) = path + (if (vendor.isEmpty()) "" else " · " + vendor) + (if (managed) " · 启动器托管" else "")
    override fun diagAccountNoneLine() = "登录的账号：没有（用的是离线身份）"
    override fun diagAccountName(name: String, kind: String) = name + "（" + kind + "）"
    override fun diagAccountLine(name: String, kind: String) = "登录的账号：" + diagAccountName(name, kind)
    override fun diagCrashNoneLine() = "最近崩溃：没有 crash-reports"
    override fun diagCrashLine(file: String, description: String, exception: String) = "最近崩溃：" + file + (if (description.isEmpty()) "" else " · " + description) + (if (exception.isEmpty()) "" else " · " + exception)
    override fun diagCrashAdviceLine(advice: String) = "崩溃结论：" + advice
    override fun diagDetectFailed(reason: String) = "探测 Java 失败：" + reason
    override fun diagExportDone(entries: Int, path: String) = "已导出 " + entries + " 个文件到 " + path
    override fun diagExportFailed(reason: String) = "导出失败：" + reason
    override fun networkLinesHeader(label: String) = "网络：" + label
    override fun networkFindingLine(levelText: String, title: String, detail: String) = if (detail.isEmpty()) "网络 · " + levelText + " · " + title else "网络 · " + levelText + " · " + title + "（" + detail + "）"
    override fun networkHostResolveTitle(host: String) = host + " 解析不出来"
    override fun networkResolveCountTitle(host: String, count: Int) = host + " 解析到 " + count + " 个地址"
    override fun networkAddressDetail(addresses: List<String>, millis: Long) = addresses.joinToString("、") + "（用了 " + millis + " 毫秒）"
    override fun networkSlowTitle(hosts: List<String>) = "解析偏慢（" + hosts.joinToString("、") + "）"
    override fun networkSlowDetail(seconds: Long) = "超过 " + seconds + " 秒。换一个 DNS 通常能好，或者在设置里改用国内镜像绕开这些域名的解析。"
    override fun networkProxySystemTitle(address: String) = "请求会走系统代理 " + address
    override fun networkProxyUnknownDetail(address: String) = "系统给的信息认不出来：" + address + "。下载会照常尝试，出问题时从这里查。"
    override fun networkMissingTitle(count: Int) = "有 " + count + " 个域名没测到"
    override fun networkMissingDetail(hosts: List<String>) = hosts.joinToString("、") + " 这一次没测成，结论只覆盖测到的那些。"


    /** 三档计数，只列非零的那些。 */
    override fun networkCounts(problems: Int, warnings: Int, ok: Int): String {
        val parts = mutableListOf<String>()
        if (problems > 0) parts += this[UiText.NET_LEVEL_PROBLEM] + " " + problems
        if (warnings > 0) parts += this[UiText.NET_LEVEL_WARN] + " " + warnings
        if (ok > 0) parts += this[UiText.NET_LEVEL_OK] + " " + ok
        return if (parts.isEmpty()) this[UiText.NET_COUNTS_NONE] else parts.joinToString(" · ")
    }

    /** 一行话结论：没测过 / 先解决问题 / 有提醒 / 全都好。 */
    override fun networkHeadline(tested: Int, problems: Int, warnings: Int): String = when {
        tested == 0 -> this[UiText.NET_HEADLINE_UNTESTED]
        problems > 0 -> "有 " + problems + " 个问题要先解决。"
        warnings > 0 -> "能连上，有 " + warnings + " 处值得看一眼。"
        else -> this[UiText.NET_HEADLINE_HEALTHY]
    }

    /** 网络那一行开头的结论词。 */
    override fun networkLineLabel(problems: Int, warnings: Int): String = when {
        problems == 0 && warnings == 0 -> this[UiText.NET_LINE_LABEL_OK]
        problems == 0 -> this[UiText.NET_LINE_LABEL_WARN]
        else -> "有 " + problems + " 个问题"
    }

    override fun listSeparator(): String = "；"


    // ---- 安装与导入运行器（docs/73 H3 第二十三批）----

    /** 一键安装的任务名。 */
    override fun installTaskTitle(versionId: String): String = "安装 " + versionId

    /** 刚开始解析版本元数据时的第一句。 */
    override fun installParsingVersion(versionId: String): String =
        "正在解析 " + versionId + " 的版本元数据…"

    /** 装完的通知标题。 */
    override fun installDoneTitle(versionId: String): String = "装好了：" + versionId

    /** 装完的通知正文。 */
    override fun installDoneBody(duration: String): String =
        "用时 " + duration + "。点这里去启动它。"

    /** 结果页第一句。 */
    override fun installOutcomeHead(versionId: String): String = "已完成：" + versionId

    /** Fabric / Legacy Fabric 那一段：加载器版本、库个数、可选的下行字节数。 */
    override fun installLoaderLibraries(
        loader: String,
        loaderVersion: String,
        libraries: Int,
        size: String,
    ): String {
        val body = loader + " " + loaderVersion + "，" + libraries + " 个库"
        return "（" + (if (size.isEmpty()) body else body + "，" + size) + "）"
    }

    /** Forge / NeoForge 那一段：官方安装器的退出码与日志文件。 */
    override fun installLoaderInstaller(
        loader: String,
        version: String,
        exitCode: Int,
        logName: String,
    ): String =
        "（" + loader + " " + version + "，官方安装器退出码 " + exitCode + "，日志 " + logName + "）"

    /** 结果页末段：Java 版本、这次是不是新下的、内存，以及总用时。 */
    override fun installOutcomeTail(
        javaMajor: Int,
        javaInstalled: Boolean,
        memoryMb: Int,
        duration: String,
    ): String =
        "，Java " + javaMajor +
            (if (javaInstalled) "（这次新下的）" else "（本机已有）") +
            "，内存 " + memoryMb + " MB（可在启动页改），用时 " + duration

    /** 整合包导入的任务名。 */
    override fun importTaskTitle(name: String): String = "导入 " + name

    /** 这个平台上一个可装的版本都没有。 */
    override fun importNoVersionsOnPlatform(title: String): String =
        "《" + title + "》在平台上没有可装的版本。"

    /** 正在读某个版本的文件清单。 */
    override fun importReadingManifest(name: String): String =
        "读取 " + name + " 的文件清单…"

    /** 清单到手，等用户确认。 */
    override fun importManifestReady(manifestName: String, versionName: String, files: Int): String =
        "已取到《" + manifestName + "》" + versionName + " 的清单（" + files + " 个文件），下面确认后开始导入。"

    /** 导入完的通知标题。 */
    override fun importDoneTitle(name: String): String = "整合包装好了：" + name

    /** 导入完的通知正文。 */
    override fun importDoneBody(overrideFiles: Int, duration: String): String =
        "写了 " + overrideFiles + " 个包内文件，用时 " + duration + "。点这里去启动它。"

    /** 有文件没下齐时的通知标题。 */
    override fun importMissingTitle(missing: Int, name: String): String =
        "整合包装好了，还差 " + missing + " 个文件：" + name

    /** 有文件没下齐时的通知正文。 */
    override fun importMissingBody(missing: Int): String =
        "有 " + missing + " 个包内文件没下下来。在整合包页点「补齐这几个文件」只补它们，不用整包重来。"

    /** Modrinth 上没有适配这个版本与加载器的包。 */
    override fun importNoCompatiblePack(title: String, gameVersion: String?, loader: String): String =
        "《" + title + "》没有适配" + (if (gameVersion.isNullOrBlank()) "" else " " + gameVersion) +
            " / " + loader + " 的 .mrpack。换个游戏版本或加载器再试。"

    /** 挑最新那个之前的说明。 */
    override fun importVersionCount(count: Int): String =
        "共 " + count + " 个 .mrpack，挑最新的一个…"

    /** 正在下哪个文件。 */
    override fun importDownloading(fileName: String): String = "下载 " + fileName

    /** .mrpack 下好，等用户确认。 */
    override fun importDownloaded(manifestName: String, versionNumber: String, size: String): String =
        "已下载《" + manifestName + "》" + versionNumber + "（" + size + "），下面确认后开始导入。"

    /** 槽位被别的任务占着；[titles] 是正在跑的那几个任务名。 */
    override fun importBusyWithOthers(titles: List<String>): String {
        val busy = this[UiText.INSTALL_BUSY_HINT]
        return if (titles.isEmpty()) busy else busy + "（现在在跑：" + titles.joinToString("、") + "）"
    }

    // ---- 联机页 · 陶瓦卡（docs/73 H3 第二十四批）----

    /** 复制成功后的回执：要带上复制的标签与内容。 */
    override fun linkTerracottaCopied(label: String, text: String): String =
        "已复制「" + label + "」：" + text

    override fun linkTerracottaInstalled(version: String, fileName: String): String =
        "陶瓦装好了（" + version + "）：" + fileName + "。可以点「创建房间」了。"

    override fun linkTerracottaUpdated(version: String, fileName: String): String =
        "陶瓦现在是 " + version + "：" + fileName

    override fun linkTerracottaDownloadSize(size: String, dir: String): String =
        "约 " + size + "，下到 " + dir

    override fun linkTerracottaUpdateTo(version: String): String = "更新到 " + version

    override fun linkTerracottaVersionNoLatest(installed: String, problem: String): String =
        "版本：" + installed + "。没查到官方最新版" + (if (problem.isBlank()) "" else "（" + problem + "）") + "。"

    override fun linkTerracottaVersionUnknownNoRecord(): String = "版本：未知（这份是早期装的，没有版本记录）"

    override fun linkTerracottaVersionUnknownWithLatest(latest: String): String =
        "版本：未知（这份是早期装的）。官方最新是 " + latest + "。"

    override fun linkTerracottaVersionLatest(version: String): String = "版本：" + version + "（已是最新）。"

    override fun linkTerracottaVersionDiff(installed: String, latest: String): String =
        "版本：" + installed + "，官方最新是 " + latest + "。"

    override fun linkTerracottaJoinFailed(reason: String): String = "加入失败：" + reason

    override fun linkTerracottaStartHostFailed(reason: String): String = "启动建房失败：" + reason

    override fun linkTerracottaHttpError(status: Int, body: String): String =
        "陶瓦返回 " + status + (if (body.isBlank()) "" else "：" + body)

    override fun linkTerracottaTakeoverNewPending(oldRoom: String): String =
        "已接管原有房间，旧码 " + oldRoom + " 已失效，正在生成新的房间码，稍等几秒。"

    override fun linkTerracottaTakeoverNew(room: String, oldRoom: String): String =
        "已接管原有房间，房间码已更换为 " + room + "；旧码 " + oldRoom + " 已失效，请把新码发给朋友。"

    override fun linkTerracottaHostRequested(stage: String): String = "已发出建房请求，当前状态：" + stage

    override fun linkTerracottaJoinStarted(code: String): String =
        "正在加入房间 " + code + "，连上后进游戏「多人游戏」双击「陶瓦联机大厅」即可。"

    override fun linkTerracottaStartFailed(dir: String): String =
        "陶瓦装了，但守护进程没起来（文件在：" + dir + "）。" +
            "先等几秒再点一次；反复失败就把它删掉，再点「安装 / 更新陶瓦」重下一份。"

    override fun linkTerracottaStatusHostStarting(room: String): String = "状态：正在创建房间…（房间码 " + room + "）"

    override fun linkTerracottaStatusHostOk(room: String): String = "房间已就绪，把房间码发给朋友：" + room

    override fun linkTerracottaStatusHostOkOffline(room: String): String =
        "房间已就绪，把房间码发给朋友：" + room +
            "\n（注意：当前网络不可用。本机房间已建好，但其他人现在可能连不上。）"

    override fun linkTerracottaStatusGuestConnecting(room: String): String = "状态：正在连接房间 " + room + "…"

    override fun linkTerracottaStatusGuestStarting(difficulty: String): String =
        "状态：正在打洞连接…（" + difficulty + "）"

    override fun linkTerracottaStatusGuestOkWithUrl(url: String): String =
        "已连上！进游戏「多人游戏」双击「陶瓦联机大厅」。\n" +
            "连不上时改用「直接连接」填：" + url

    override fun linkTerracottaStatusFailed(exception: String): String = "状态：失败 —— " + exception

    override fun linkTerracottaStatusRaw(stage: String): String = "状态：" + stage

    // ---- Java 页（docs/73 H3 第二十五批）----

    override fun javaCatalogFailed(reason: String): String = "读 Java 清单失败：" + reason

    override fun javaDownloadDone(major: Int, path: String): String = "Java " + major + " 已就绪：" + path

    override fun javaDownloadCancelled(): String = "已取消，这次没有下完。"

    override fun javaDownloadProgress(major: Int, percent: Int): String =
        "正在下载 Java " + major + "（" + percent + "%）"

    override fun javaProgressLabel(major: Int): String = "正在下载 Java " + major + "，进行中"

    override fun javaRedetectFailed(reason: String): String = "重新探测失败：" + reason

    override fun javaManagedMark(): String = "（启动器下载的）"

    override fun javaDeleteConfirmBody(): String =
        "\n\n会直接删掉整个运行时目录，不进回收站。" +
            "删完之后这个版本要用的 Java 会重新探测；本机一份都不剩的话，" +
            "下次启动时启动器会自己下一份 Java 17。"

    override fun javaDeleted(major: Int, path: String): String = "已删掉 Java " + major + "：" + path

    override fun javaDeleteFailed(major: Int, reason: String): String =
        "删除 Java " + major + " 失败：" + reason

    override fun javaNeedNames(names: List<String>, total: Int): String {
        val shown = names.take(3).joinToString("、")
        return if (total > 3) shown + " 等 " + total + " 个版本" else shown
    }

    override fun javaCounts(problems: Int, warnings: Int, ok: Int): String {
        val parts = mutableListOf<String>()
        if (problems > 0) parts += this[UiText.JAVA_LEVEL_PROBLEM] + " " + problems
        if (warnings > 0) parts += this[UiText.JAVA_LEVEL_WARN] + " " + warnings
        if (ok > 0) parts += this[UiText.JAVA_LEVEL_OK] + " " + ok
        return if (parts.isEmpty()) this[UiText.JAVA_COUNTS_NONE] else parts.joinToString(" · ")
    }

    override fun javaDiagnosisHeadline(tested: Int, problems: Int, warnings: Int): String = when {
        tested == 0 -> this[UiText.JAVA_COUNTS_NONE]
        problems > 0 -> "有 " + problems + " 个问题要先解决。"
        warnings > 0 -> "能用，有 " + warnings + " 处值得看一眼。"
        else -> this[UiText.JAVA_DIAG_CLEAN]
    }

    override fun javaRecommendationUnknownNeed(): String =
        "读不出这个版本要哪个 Java。可以手动挑一份，或者先启动一次看看报错。"

    override fun javaRecommendationReady(major: Int, managed: Boolean): String =
        "这个版本要 Java " + major + "，本机已经有" + (if (managed) javaManagedMark() else "") + "。"

    override fun javaRecommendationCanDownload(major: Int): String =
        "这个版本要 Java " + major + "，本机没有。启动器可以下一份到自己的 java/ 里，" +
            "不会动系统里现有的 Java。"

    override fun javaRecommendationNotAvailable(major: Int, installedMajors: List<Int>): String =
        "这个版本要 Java " + major + "，本机没有，官方清单里也没有这一版。" +
            (if (installedMajors.isEmpty()) {
                "可能是断网，也可能官方没为当前平台提供。"
            } else {
                "本机现有的是 Java " + installedMajors.joinToString("、") + "。"
            }) + "自己装一份 Java " + major + "，再回来在列表里选。"

    override fun javaDiagEmptyTitle(): String = "一个 Java 都没找到"

    override fun javaDiagEmptyDetail(): String =
        "启动器可以自己下一份：设置 → Java → 挑一个版本。装在别处的 Java 如果不在 PATH 与 JAVA_HOME 里，" +
            "探测扫不到，可以在那里手动指过去。"

    override fun javaDiagMissingPathTitle(major: Int): String = "Java " + major + " 的路径指不到文件"

    override fun javaDiagMissingPathDetail(path: String): String =
        path + " 那里现在没有 java 可执行文件。多半是这份 Java 被卸载或挪走了；重新探测一次就能把这条清掉。"

    override fun javaDiagManagedOutsideTitle(major: Int): String =
        "Java " + major + " 标着「启动器托管」，但不在启动器的 java/ 下"

    override fun javaDiagManagedOutsideDetail(path: String): String =
        path + " 不在托管目录里。这通常是老版本留下的记录；" +
            "界面上不会给它画删除按钮，删它请自己到目录里删。"

    override fun javaDiagBitsTitle(major: Int, bits: Int, hostBits: Int): String =
        "Java " + major + " 是 " + bits + " 位的，这台机器是 " + hostBits + " 位"

    override fun javaDiagBitsDetail(path: String, hostBits: Int): String =
        path + " 。32 位 Java 在 64 位系统上跑 1.17 之后的版本会直接崩，" +
            "而且崩得没有日志。换一份 " + hostBits + " 位的更稳。"

    override fun javaDiagMissingMajorTitle(major: Int): String = "缺少 Java " + major

    override fun javaDiagMissingMajorDetail(major: Int): String =
        "已登记的实例里有用到 Java " + major + " 的，本机没有这一版。" +
            "可以在设置 → Java 里下回来，启动时也会提示。"

    override fun javaDiagDuplicateTitle(major: Int, count: Int): String =
        "Java " + major + " 有 " + count + " 份"

    override fun javaDiagDuplicateDetail(): String =
        "用不着都留着；启动器会优先用自己下的那份。多出来的可以在设置 → Java 里删掉（托管的才行）。"

    override fun javaDiagHealthyTitle(count: Int): String = "找到 " + count + " 份 Java，都能用"

    override fun javaDiagHealthyDetail(): String =
        "位数与路径都对得上。启动时会自动挑主版本正好匹配的那一份。"

    // ---- 导出整合包页（docs/73 H3 第二十六批）----

    override fun exportFailed(reason: String): String = "导出失败：" + reason

    override fun exportIntro(name: String): String = "把 " + name + " 打包成能发给别人的整合包。"

    override fun exportCountingSpeech(): String = "正在数文件，进行中"

    override fun exportWritingSpeech(): String = "正在导出文件，进行中"

    override fun exportFileCount(count: Int, sizeText: String): String =
        count.toString() + " 个文件，共 " + sizeText

    override fun exportCategoryLine(label: String, count: Int): String =
        "· " + label + "：" + count + " 个"

    override fun exportTruncated(limit: Int): String =
        "文件太多，清单只数了前 " + limit + " 个；导出时也只打这些。"

    override fun exportBiggest(entries: List<Pair<String, String>>): String =
        "最大的几个：" + entries.joinToString("、") { it.first + "（" + it.second + "）" }

    override fun exportProgressLine(step: String, done: Int, total: Int): String =
        step + "（" + done + "/" + total + "）"

    override fun exportResult(packaged: Int, hosted: Int, curseFiles: Int, sizeText: String): String =
        "打进包里 " + packaged + " 个，只留下载地址 " + hosted + " 个" +
            (if (curseFiles > 0) "，清单里写了 " + curseFiles + " 个文件的 CurseForge ID" else "") +
            "，共 " + sizeText + "。"

    override fun exportOverwriteBody(path: String): String = path + " 已经有了。继续会覆盖它。"

    override fun exportReadFailed(name: String, detail: String): String =
        "读不了 " + name + "：" + detail

    override fun exportReadEntryFailed(name: String): String = "读不了 " + name

    override fun exportHashCancelled(name: String): String = "算 " + name + " 的摘要时被取消"

    override fun exportNothingToExport(dirNames: List<String>): String =
        "这个实例的 " + dirNames.joinToString("、") + " 里没有可导出的文件。换一个实例，或者先装点模组。"

    override fun exportLookupFailed(service: String, detail: String): String =
        "向 " + service + " 核对文件失败（" + detail + "），全部文件都打进包里了"

    override fun exportCurseMatched(count: Int): String =
        "有 " + count + " 个文件能对上 CurseForge 上的项目，清单里写了它们的 ID；" +
            "文件实体也在包里的 overrides/ 里，所以不联网也装得上（CurseForge App 会多下一次）。"

    override fun exportLoaderUnsupported(loader: String): String =
        "这个实例的加载器是 " + loader + "，两种整合包格式都没有它的标准写法：" +
            "导入方只会装原版，模组大概率跑不起来"

    override fun exportLoaderVersionMissing(loader: String): String =
        "实例没记加载器版本，" + loader + " 这一项没能写进包里，导入方要自己选一个"

    override fun exportWriteFailed(path: String): String = "写不进这个文件：" + path

    // ---- 设置 · 数据目录换盘（docs/73 H3 第二十七批）----

    override fun relocateMovingSpeech(): String = "正在搬游戏目录，进行中"

    override fun relocatePlanOk(files: Int, sizeText: String): String =
        "可以搬：" + files + " 个文件，" + sizeText + "。"

    override fun relocateCopied(files: Int, sizeText: String): String =
        "已复制 " + files + " 个文件（" + sizeText + "）"

    override fun relocateRewriteFailed(reason: String, newRoot: String): String =
        "文件都复制好了，但改登记时出错：" + reason + "。新目录是 " + newRoot + "，可以手动在下面改成它。"

    override fun relocateDone(files: Int, sizeText: String): String =
        "搬好了：" + files + " 个文件（" + sizeText + "）。" +
            "旧目录还在原地，确认新的能进游戏之后再自己删 —— 启动器不替你删。"

    override fun relocatePlanLine(files: Int, sizeText: String, freeSuffix: String): String =
        "要搬 " + files + " 个文件，共 " + sizeText + freeSuffix

    override fun relocateFreeSuffix(sizeText: String): String = "；新位置可用 " + sizeText

    override fun relocateBlockerNoSource(path: String): String = "找不到要搬的目录：" + path

    override fun relocateBlockerNoSpace(needText: String, freeText: String): String =
        "新位置空间不够：要搬 " + needText + "，那边只剩 " + freeText + "。"

    override fun relocateMoreProblems(count: Int, joined: String): String =
        "另外还有 " + count + " 个问题：" + joined

    override fun relocateListSeparator(): String = "；"

    override fun relocateCannotCreate(reason: String): String = "建不出新目录：" + reason

    override fun relocateCopyFailed(count: Int, first: String): String =
        "有 " + count + " 个文件没复制成功，最先一个：" + first

    override fun relocateWriteSettingsFailed(detail: String): String = failureLine("写设置失败：", detail)

    override fun relocateInstanceFailed(name: String, detail: String): String =
        failureLine("改实例登记失败（" + name + "）：", detail)

    override fun relocateServerFailed(name: String, detail: String): String =
        failureLine("改服务端登记失败（" + name + "）：", detail)

    override fun aboutOpenedIn(url: String): String = "已用默认浏览器打开：" + url

    override fun aboutLicenseTerms(url: String): String = "许可条款：" + url

    override fun aboutKindGroup(label: String, count: Int): String = label + " · " + count

    override fun appCloseTitle(games: Int): String =
        if (games == 1) "还有一个游戏在跑" else "还有 " + games + " 个游戏在跑"

    override fun appRunningTitle(games: Int, tasks: Int): String = when {
        games == 0 && tasks == 0 -> this[UiText.APP_RUNNING_NONE]
        games == 0 -> "后台还有 " + tasks + " 件事"
        games == 1 -> "有一个游戏在跑"
        else -> "有 " + games + " 个游戏在跑"
    }

    override fun appTaskProgress(title: String, percent: Int): String =
        title + "（" + percent + "%）"

    override fun schedBackupSummary(existing: Int, dirName: String, keep: Int): String {
        val where = "放在服务端目录的 " + dirName + " 里，默认留 " + keep + " 份"
        return if (existing <= 0) "还没有备份。" + where else "已有 " + existing + " 份备份，" + where
    }

    override fun schedRestartSummary(steps: String, stopAfter: Int): String {
        val tail = if (stopAfter <= 0) {
            this[UiText.SCHED_RESTART_UNLIMITED]
        } else {
            "连续 " + stopAfter + " 次没起来就停手"
        }
        return "退出码不是 0 就当作崩了，等 " + steps + " 秒再拉起；" + tail + "。"
    }

    override fun groupNameLabel(max: Int): String = "组名（最多 " + max + " 个字）"

    override fun groupBatchNameLabel(max: Int): String = "组名（最多 " + max + " 个字，留空即移出分组）"

    override fun groupRenameNameLabel(max: Int): String = "新组名（最多 " + max + " 个字）"

    override fun groupDialogTitle(name: String): String = "给「" + name + "」分组"

    override fun groupRenameTitle(group: String): String = "给「" + group + "」改名"

    override fun groupRenameHint(count: Int): String =
        "这组现在有 " + count + " 个实例，改完一起换名字。留空就是解散这一组" +
            "（实例本身不动，只是回到未分组）。"

    override fun groupSelectedCount(selected: Int, total: Int): String =
        "选了 " + selected + " / " + total + " 个"

    override fun groupEntryLabeled(group: String): String = "组 " + group

    override fun reasonLine(message: String, hint: String): String =
        if (hint.isBlank()) message else message + " " + hint

    override fun updateChecking(version: String): String =
        "正在问 GitHub 上有没有比 " + version + " 更新的发布。"

    override fun updateUpToDate(version: String): String = "这一版（" + version + "）就是最新的。"

    override fun updateAvailable(newVersion: String, currentVersion: String): String =
        "新版 " + newVersion + " 已经发布（你现在是 " + currentVersion + "）。"

    override fun updatePublishedOn(date: String): String = "发布于 " + date

    override fun updateDownloadMsi(size: String): String = "下载 .msi（" + size + "）"

    override fun updateMoreLines(head: String, count: Int): String =
        head + "\n（还有 " + count + " 行，去发布页看全部）"

    override fun adoptRecognized(title: String): String = "认出来了：" + title + "。"

    override fun adoptSaveFailed(detail: String): String =
        "文件都看过了，但登记没写进去：" + detail

    override fun adoptEvidence(evidence: String): String = "依据：" + evidence

    override fun adoptMemory(memoryMb: Int, port: Int): String =
        "原脚本里的内存：" + memoryMb + " MB；端口 " + port

    override fun adoptScript(scriptName: String): String =
        "开服脚本：" + scriptName + "（接管时备份一份，原件不动）"

    override fun shotsTotal(count: Int, size: String): String = "共 " + count + " 张，占 " + size

    override fun shotsDayHeader(label: String, count: Int): String = label + " · " + count + " 张"

    override fun shotsOpened(name: String): String = "已交给系统打开 " + name + "。"

    // ---- 复制实例对话框 · 多人服务器列表页 · 查服务器卡（docs/73 H3 第三十四批）----

    override fun copyIdHint(baseId: String): String =
        "撞名不会覆盖：真被占了会自动往后找 " + baseId + "_3、_4。"

    override fun copyProgress(files: Int, size: String): String =
        "正在复制：" + files + " 个文件，" + size

    override fun copyResultHead(versionId: String, files: Int, size: String): String =
        "复制好了：" + versionId + "（" + files + " 个文件，" + size + "）。"

    override fun copyResultCarried(extras: List<String>): String =
        if (extras.isEmpty()) {
            this[UiText.COPY_RESULT_VERSION_ONLY]
        } else {
            "带上了 " + extras.joinToString("、") + "。"
        }

    override fun copyResultFailed(count: Int): String =
        "有 " + count + " 个文件没拷成，那个目录可能读不了，自己看一眼。"

    override fun copyResultSkipped(count: Int): String =
        "有 " + count + " 个文件目标里已经有了，没覆盖。"

    override fun serverListTargetNote(file: String, backup: String): String =
        "这里的读写目标是 " + file + "。保存前会把原文件复制成 " + backup + "，写坏了还能拿回来。"

    override fun serverListCount(count: Int): String = count.toString() + " 个服务器。"

    // ---- 日志过滤条 · 日志区标题（docs/73 H3 第三十五批）----

    override fun logHeaderTotal(total: Int): String = this[UiText.LOG_TITLE] + " · " + total + " 行"

    override fun logHeaderFiltered(shown: Int, total: Int, condition: String): String =
        this[UiText.LOG_TITLE] + " · 显示 " + shown + " / " + total + " 行 · " + condition

    override fun logEmptyIdle(): String = "启动后游戏的 stdout/stderr 会实时出现在这里。"

    override fun logEmptyFiltered(condition: String): String =
        "当前条件（" + condition + "）下没有匹配的行。把条件放宽一点，或者点「清空条件」。"

    override fun logExported(count: Int, where: String): String = "已导出 " + count + " 行到 " + where

    override fun logExportedFiltered(count: Int, where: String, condition: String): String =
        "已导出 " + count + " 行到 " + where + "（只含当前条件：" + condition + "）"

    override fun logDescNone(): String = "没设条件"

    override fun logDescMinLevel(level: String): String = level + " 以上"

    override fun logDescSource(source: String): String = "来源 " + source

    override fun logDescKeyword(keyword: String): String = "含「" + keyword + "」"

    override fun logSourceButton(source: String): String =
        if (source.isBlank()) "来源：全部" else "来源：" + source

    override fun logTallyUnknown(count: Int): String = "无级别 " + count

    // ---- 已装组件行 · 已停用分组（docs/73 H3 第三十五批）----

    override fun compDeleteTitle(fileName: String): String = "删掉 " + fileName + "？"

    override fun compDisabledCount(count: Int): String = "已停用 " + count + " 个"

    // ---- 服务端控制台卡（docs/73 H3 第三十五批）----

    override fun consoleExitCode(code: Int): String = "退出码 " + code

    override fun consoleChannel(stdin: Boolean): String =
        if (stdin) {
            "命令通道：标准输入（只有本启动器起的这个服务端收得到）"
        } else {
            "命令通道：RCON（服务端开着 RCON，和谁起的进程无关）"
        }

    // ---- 新闻页（docs/73 H3 第三十五批）----

    override fun newsWarning(warning: String): String = "· " + warning

    // ---- 服务端报错横幅首行（docs/73 H3 第三十五批）----

    override fun adviceHeadlineMany(count: Int): String = "服务端起不来，认出了 " + count + " 个原因，按顺序处理："


    override fun serverListSaved(path: String): String =
        "已保存到 " + path + "，下次打开游戏就能在多人列表里看到。"

    override fun serverStatusPlayers(online: Int, max: Int): String = "在线 " + online + " / " + max

    override fun serverStatusLatency(millis: Long): String = "延迟 " + millis + " ms"

    override fun serverStatusProtocol(address: String, protocol: Int, hasIcon: Boolean): String =
        address + " · 协议 " + protocol + if (hasIcon) " · 带图标" else ""

    override fun serverStatusQueryFailed(detail: String): String = "查询失败：" + detail

    // ---- 实例备份与还原的收尾句（docs/73 H3 第三十六批）----

    override fun archiveBackupDone(file: String, count: Int, size: String): String =
        "备份好了：" + file + "（" + count + " 个文件，" + size + "）。"

    override fun archiveBackupSkipped(count: Int): String =
        "有 " + count + " 个文件没进包（路径不规范，或者和包里的元信息重名），自己看一眼。"

    override fun archiveRestoreDone(version: String, count: Int, size: String): String =
        "还原好了：" + version + "（" + count + " 个文件，" + size + "）。"

    override fun archiveRestoreRenamed(name: String): String =
        "列表里叫「" + name + "」，点「登记」就能改内存、改 Java 设置。"

    // ---- 备注对话框（docs/73 H3 第三十六批）----

    override fun noteDialogTitle(name: String): String = "给「" + name + "」写备注"

    override fun noteDialogBody(max: Int): String =
        "记点什么，比如「试 TACZ 的，崩了就删」「存档在 D 盘那份」。" +
            "备注只存在启动器自己的 instances.json 里，不往版本目录写文件，" +
            "也会被搜索框搜到。最多 " + max + " 个字。"

    // ---- 换机迁移的提示（docs/73 H3 第三十六批）----

    override fun settingsExportNote(path: String): String =
        "设置已导出到 " + path + "。这份文件里没有账号、应用 ID 和 CurseForge Key，换台机器要重新登录。"

    override fun settingsImportApplied(count: Int, items: List<String>): String =
        "导进来了 " + count + " 项：" + items.joinToString("、") + "。"

    override fun settingsImportSkipped(count: Int, items: List<String>): String =
        "没导的有 " + count + " 项（" + items.joinToString("、") + "），它们要么是本机状态、要么是凭据。"

    // ---- 界面缩放那两行（docs/73 H3 第三十六批）----

    override fun uiScaleBigger(delta: Int): String = "比系统大 " + delta + "%"

    override fun uiScaleSmaller(delta: Int): String = "比系统小 " + delta + "%"

    override fun uiScaleNoteBigger(delta: Int): String =
        "比系统本来的大小放大了 " + delta + "%，点「恢复 100%」就回默认。"

    override fun uiScaleNoteSmaller(delta: Int): String =
        "比系统本来的大小缩小了 " + delta + "%，点「恢复 100%」就回默认。"

    // ---- 系统外壳动作失败（docs/73 H3 第三十六批）----

    override fun shellUnavailable(what: String): String = "后端没装配，没法" + what + "。"

    // ---- 文件选择器动作（docs/73 H3 第三十六批）----

    override fun pickUnavailable(what: String): String = "后端没装配，没法" + what + "。"

    // ---- 内存滑条（docs/73 H3 第三十六批）----

    override fun memorySliderLabel(mb: Int, preset: String): String =
        "内存 " + mb + " MB（" + preset + "）"

    override fun memoryPressureHint(value: String, total: String): String =
        "本机物理内存约 " + total + "，给游戏 " + value + " 已经超过八成 —— 系统会开始换页，进游戏后大概率卡顿。"

    override fun memorySliderNote(upper: String): String =
        "滑条是连续的，上限按本机物理内存算（" + upper + "）；下面这排是常停的几档，点一下就跳过去。"

    // ---- 全局搜索（docs/73 H3 第三十六批）----

    override fun searchPlaceTopLevel(shortcut: String): String = "一级页 · " + shortcut

    override fun searchPlaceSub(page: String): String = page + " 下的二级项"

    override fun searchResultHeader(count: Int, parts: List<String>): String =
        "找到 " + count + " 条 · " + parts.joinToString(" · ")

    override fun searchEmptyMiss(query: String): String =
        "没有找到「" + query + "」。试试只打一部分，或者换个说法。"

    // ---- 首次运行选界面模式（docs/73 H3 第三十六批）----

    override fun uiModeChooserBody(defaultMode: String): String =
        "两档看的是同一份东西，只是收起来多少不一样。以后想换，" +
            "去「设置 → 界面」点一下就行，不用重装。不选的话按" + defaultMode + "模式来。"

    // ---- 联机页（docs/73 H3 第三十八批）----

    override val androidLinkIntro: String =
        "在游戏里对局域网开放后，这里能听到那个世界的地址。连进去仍然在游戏里「多人游戏 → 直接连接」。"

    override val androidLinkScan: String = "扫描局域网"

    override val androidLinkScanning: String = "正在听…"

    override val androidLinkWorldsTitle: String = "局域网里的世界"

    override val androidLinkIdleHint: String = "点「扫描局域网」开始听，只花 5 秒。"

    override val androidLinkErrorTitle: String = "扫描出了问题"

    override val androidLinkNoWorld: String =
        "没听到世界。确认房主已经在游戏里「对局域网开放」、两台设备在同一个 Wi-Fi 下，" +
            "并且路由器没有开「AP 隔离」（开了隔离，设备之间互相看不见）。"

    override val androidLinkManualTitle: String = "手动直连"

    override val androidLinkManualIntro: String = "知道房主的内网 IP 但没听到广播时用。不写端口按 25565。"

    override val androidLinkAddrLabel: String = "地址（如 192.168.1.5:25565）"

    override val androidLinkAddrInvalid: String = "地址格式不对：要写成「IP」或「IP:端口」。"

    override val androidLinkHostTitle: String = "让朋友连到你"

    override val androidLinkHostNote: String =
        "你在游戏里对局域网开放后，聊天栏会给一个端口。把这里的地址配上那个端口发给朋友，" +
            "他粘到游戏「多人游戏 → 直接连接」就能进。"

    override val androidLinkPortLabel: String = "端口（对局域网开放时聊天栏给的数字）"

    override val androidLinkReload: String = "重新读取"

    override val androidLinkNoAddr: String =
        "没读到可用的网卡地址。可能只有回环地址（没联网），或者被系统限制读网卡信息。"

    override val androidLinkKindLan: String = "同一 Wi-Fi/局域网，朋友直接用这个"

    override val androidLinkKindIpv6: String = "公网 IPv6，对方也有 IPv6 时能跨网络连"

    override val androidLinkKindOther: String = "其它地址，多半要配合端口转发才能连"

    override val androidLinkWhyTitle: String = "为什么不在这里「点一下就进」"

    override val androidLinkWhyBody: String =
        "进别人世界要正版账号的会话校验，那一步在游戏里做，启动器拿不到也替不了。" +
            "这里只负责把地址摆出来，你复制、粘到游戏里，少的是在路由器后台翻 IP 那几步。"

    override val androidLinkWhyCross: String =
        "跨网络要先有公网 IPv6（两台设备都有），或者在路由器上做端口转发；" +
            "UDP 打洞没做，别指望在两种网络之间自动连上。"

    override fun androidLinkScanningHint(seconds: Int): String = "听了 " + seconds + " 秒左右，稍等。"

    override fun androidLinkScannedHint(seconds: String, count: Int): String =
        "听了 " + seconds + "，找到 " + count + " 个世界。"

    override val androidUpdateInstallNote: String =
        "下完点开那个 apk 手装一次，覆盖安装即可。存档与设置都保存在应用数据中，不会被清除。"

    override val androidUpdateNoApk: String = "这一版没挂 apk 安装包，去发布页看看。"

    override val androidUpdateSelfReplaceNote: String =
        "启动器不会自己把自己换掉：下载安装都交给你。"

    override fun updateDownloadApk(size: String): String = "下载 .apk（" + size + "）"
    // ---- Java 页（手机端，docs/73 H3 第四十批）----

    override val androidJavaIntro: String =
        "手机不能像电脑那样随便找一个 java.exe。这里由启动器自己下几份常用运行时，" +
            "下好就存在应用私有目录里，删掉应用才会没。"

    override val androidJavaIntro2: String =
        "下好之后启动页会自己认出它是几版、整不完整。图形转译库在启动页的「图形后端」那里下。"

    override fun androidJavaDetectedLine(names: List<String>): String =
        "启动器认出来的：" + names.joinToString("、")

    override val androidJavaNeedNote: String =
        "手机上不用自己去外面找 Java，缺哪个直接在这里下。这里只认主版本完全相等 ——" +
            "拿更高版本顶替，1.16.5 那一代带 Forge 的会直接崩。"

    override fun androidJavaUnsupportedAbi(abis: List<String>): String =
        "这台设备的 CPU 架构不在支持列表里（" + abis.joinToString("、") + "）。" +
            "现在只有 arm64-v8a、armeabi-v7a、x86_64、x86 四种包。"

    override val androidJavaDownloadingLabel: String = "正在下载 Java"

    override fun androidJavaInstallDir(path: String): String = "装在这里：" + path

    override fun androidJavaRemoveTitle(label: String): String = "删掉 " + label + "？"

    override fun androidJavaRemoveBody(path: String): String =
        "会直接删掉 " + path + "。想再用的话重新下一遍。"

    override val androidJavaRemoveConfirm: String = "删掉"

    override val androidJavaRemoveKeep: String = "留着"

    override fun androidJavaOwnedLine(names: List<String>, total: Int): String {
        val shown = names.joinToString("、")
        return if (total > names.size) shown + " 等 " + total + " 个版本" else shown
    }

    override fun androidJavaSizeLine(size: String, abi: String): String = "约 " + size + " · " + abi

    override fun androidJavaInstalledAt(path: String): String = "已装：" + path

    override fun androidJavaBits(bits: Int): String = bits.toString() + " 位"

    override fun androidJavaRuntimeLabel(major: Int, arch: String?, bits: Int?): String {
        val out = StringBuilder("Java ").append(major)
        if (!arch.isNullOrBlank()) out.append("，").append(arch)
        if (bits != null) out.append(" ").append(androidJavaBits(bits))
        return out.toString()
    }

    override fun androidJavaDownloadStart(label: String, size: String): String =
        "正在下载 " + label + "（约 " + size + "）…"

    override fun androidJavaDownloadDone(label: String, path: String): String = label + " 装好了：" + path

    override val androidJavaDownloadCancelled: String =
        "已取消。下了一半的文件留在盘上，再点一次会接着下。"

    override fun androidJavaDownloadFailed(label: String, reason: String): String =
        "装 " + label + " 失败：" + reason

    // ---- 安卓 Java 运行时的下载与解包（docs/73 H3 第八十批）----

    override fun androidJavaVersionLabel(label: String, abi: String): String = label + "（" + abi + "）"

    override val androidJavaStepInstalled: String = "已装"

    override val androidJavaStepDownloading: String = "下载"

    override val androidJavaStepExtracting: String = "解包"

    override val androidJavaStepVerifying: String = "校验"

    override val androidJavaStepDone: String = "完成"

    override val androidJavaExtractUniversalDetail: String = "通用部分（lib/modules、conf）"

    override val androidJavaExtractBinDetail: String = "本机架构的二进制（bin、lib）"

    override val androidJavaVerifyDetail: String = "bin/java 与 release"

    override fun androidJavaArchiveCount(done: Int, total: Int): String =
        done.toString() + "/" + total + " 个包"

    override fun androidJavaPackageDownloadFailed(label: String, reason: String, cachePath: String): String =
        "下载 " + label + " 失败：" + reason +
            "（已经下完的部分留在 " + cachePath + "，再点一次会接着下）"

    override fun androidJavaPackageIncomplete(workPath: String, cachePath: String): String =
        "解包完了但 " + workPath + " 里没有 bin/java 或 release，" +
            "压缩包可能不完整；把 " + cachePath + " 删掉重下一次。"

    override fun androidJavaEntryOutsideRoot(name: String): String =
        "压缩包里的条目想写到目标目录之外：" + name

    override fun androidJavaEntryTooLarge(size: Long): String =
        "压缩包里有条目标称 " + size + " 字节，超过上限"

    override fun androidJavaArchiveTruncated(missing: Long): String =
        "压缩包在半路结束了：还差 " + missing + " 字节"

    override fun androidJavaNoRuntimeForAbi(abis: List<String>): String =
        "这台设备的 CPU 架构没有对应的 Java 运行时（" +
            abis.joinToString("、") + " 才有）。"

    override val androidJavaNoRuntimeForAbiHint: String =
        "这台机器装不了托管 Java；如果别处有能用的 JRE，用「指定 java」那一项手动挑。"

    override fun androidJavaNoPackageForMajor(major: Int, abi: String, majors: List<Int>): String =
        "Java " + major + " 在 " + abi + " 上没有可用的包。" +
            "能下的是 " + majors.joinToString("、") + "。"

    override val androidJavaNoPackageForMajorHint: String =
        "换一个能下的版本；游戏一定要这一版，就得手动放一份 JRE 进去。"

    override fun androidJavaDownloadFailedFor(major: Int, reason: String): String =
        "下载 Java " + major + " 失败：" + reason

    override val androidJavaDownloadFailedHint: String = "检查网络后重试；已经下完的那部分会跳过。"

    override fun androidJavaReleaseUnreadable(path: String): String =
        "下完了但 " + path + " 里认不出版本号（release 文件缺失或读不动）。"

    override val androidJavaReleaseUnreadableHint: String =
        "删掉这个目录再下一次；一直这样就说明下载包本身有问题。"

    // ---- 安卓系统外壳的失败话术（docs/73 H3 第四十一批）----

    override val androidShellNoUrl: String = "没有网址可打开。"

    override fun androidShellSchemeBlocked(url: String): String = "只自动打开 http / https 的地址：" + url

    override val androidShellSchemeHint: String = "手动复制到浏览器里。"

    override val androidShellNoBrowser: String = "这台设备上没有能打开浏览器的应用。"

    override fun androidShellCopyUrlHint(url: String): String = "手动把地址复制到浏览器里：" + url

    override fun androidShellBrowserFailed(reason: String): String = "这台设备打不开浏览器：" + reason

    override val androidShellNoClipboard: String = "这台设备没有剪贴板服务。"

    override val androidShellSelectAndCopyHint: String = "手动选中那段文字再复制。"

    override val androidShellClipboardFailed: String = "这段文字没能放进剪贴板。"

    override fun androidShellNoFileManager(what: String, path: String): String =
        "安卓上没有文件管理器可以调，没法" + what + "：" + path

    override val androidShellCopyPathHint: String = "把路径复制出来，在手机的文件管理器里自己找。"

    override fun androidCopiedChars(count: Int): String =
        "已复制 " + count + " 个字符，粘到聊天窗口发回来就行。"

    // ---- 安装任务提示（手机端，docs/73 H3 第四十二批）----

    override val androidInstallCancelledWord: String = "已取消"

    override fun androidInstallFailed(title: String, why: String): String =
        "装 " + title + " 失败：" + why

    override fun androidInstallDoneTitle(title: String): String = "装好了：" + title

    override fun androidInstallDoneBody(instance: String, size: String, extra: String): String =
        "已放进 " + instance + "，" + size + extra

    override fun androidInstallDoneMessage(
        instance: String,
        title: String,
        version: String,
        size: String,
        extra: String,
    ): String = "已装进 " + instance + "：" + title + " " + version +
        "（" + size + "）" + extra

    override fun androidInstallCancelNote(title: String): String =
        if (title.isBlank()) {
            "已取消。已经下完的文件留在盘上，再点一次会跳过校验通过的部分。"
        } else {
            "已取消安装 " + title + "。已经下完的文件留在盘上，再点一次会跳过校验通过的部分。"
        }

    override val androidInstallNothingExtra: String = "。"

    override fun androidInstallNeedRequired(count: Int): String =
        "。还差 " + count + " 个前置模组，需要自己再装。"

    override fun androidInstallNeedDeps(count: Int): String =
        "。还差 " + count + " 个前置，点下面的卡片一次装齐。"

    override fun androidInstallBlocking(count: Int): String =
        "。作者还标了 " + count + " 个不能一起用的，已列在下面的卡片里。"

    override fun androidInstallOptional(count: Int): String =
        "。作者另外标了 " + count + " 个建议一起装的，已列在下面的卡片里。"

    override fun androidInstallEmbedded(count: Int): String =
        "。它自带 " + count + " 个依赖，不用再装。"

    override val androidInstallDepsTitle: String = "前置"

    override fun androidInstallDepsInstalled(names: List<String>): String =
        "装了 " + names.size + " 个：" + names.joinToString("、") + "。"

    override fun androidInstallDepsFailedList(items: List<Pair<String, String>>): String =
        if (items.isEmpty()) {
            ""
        } else {
            "还有 " + items.size + " 个没装上：" +
                items.joinToString("；") { it.first + "（" + it.second + "）" }
        }

    override val androidInstallDepsAllDone: String = "前置都装齐了。"

    override val androidInstallDepsDoneTitle: String = "前置装齐了"

    override val androidInstallDepsPartialTitle: String = "前置没装全"

    override fun androidInstallDepsMessage(instance: String, text: String): String =
        "已装进 " + instance + " 的 mods/：" + text

    override val androidInstallDepsCancelled: String =
        "已取消装前置。已经下完的文件留在盘上，再点一次会跳过校验通过的部分。"

    override fun androidInstallDepsFailed(why: String): String = "装前置失败：" + why

    override fun androidPackInstallDoneBody(instance: String, size: String): String =
        "已放进 " + instance + "，" + size + "。"

    override fun androidPackInstallDoneMessage(instance: String, file: String, version: String, size: String): String =
        "已装进 " + instance + "：" + file + "（" + version + "，" + size + "）"

    override fun androidServerInstallPreparing(kind: String, version: String): String =
        "正在准备 " + kind + " 服务端（" + version + "）…"

    override val androidServerInstallDoneTitle: String = "服务端装好了"

    override fun androidServerInstallFailed(reason: String): String = "装服务端失败：" + reason

    override val androidServerInstallCancelled: String =
        "已取消。下了一半的文件留在盘上，再点一次会接着下。"

    // ---- 安卓启动页（docs/73 H3 第四十七批）----

    override val androidLaunchHeaderNote: String =
        "手机上要在应用内起 JVM 再把 OpenGL 转译成 GLES。这一页做到：挑运行时、六条自检、" +
            "拼出完整的启动参数表，自检全过之后可以试着启动。" +
            "但 Android 10 起系统禁止从可写目录加载原生库，这一步大概率起不来 —— 起不来不是参数问题。"

    override val androidLaunchNoInstancesScanned: String = "这个目录里没找到实例。先去「下载」页装一个版本。"

    override val androidLaunchPickInstanceFirst: String = "先选一个实例。"

    override fun androidLaunchNoJavaAbi(supported: List<String>): String =
        "这台机器的架构没有对应的 Java 包（支持的是 " + supported.joinToString("、") + "）。"

    override val androidLaunchNeedRuntime: String = "先到「Java」页装一个运行时，再回来做自检。"

    override fun androidLaunchIdentityFailed(stage: String, detail: String): String =
        (if (stage.isBlank()) "" else "（" + stage + "）") + "换登录身份失败：" + detail

    override fun androidLaunchSelfCheckError(detail: String): String = "自检本身出错了：" + detail

    override val androidLaunchSelfCheckFirst: String = "先做一次自检。"

    override fun androidLaunchExtracted(count: Int, target: String, warnings: List<String>): String =
        "解压了 " + count + " 个文件到 " + target +
            if (warnings.isEmpty()) "" else "；" + warnings.joinToString("；")

    override fun androidLaunchExtractFailed(detail: String): String = "解压失败：" + detail

    override val androidLaunchNothingToExport: String = "自检还没过，没有参数表可导出。"

    override val androidLaunchWriteFailedPrefix: String = "写文件失败："

    override fun androidLaunchWriteFailed(detail: String): String = androidLaunchWriteFailedPrefix + detail

    override val androidLaunchWriteFailedNoLogDir: String = "写文件失败：日志目录写不进去。"

    override fun androidLaunchArgsExportedTo(path: String): String = "参数表已写到 " + path

    override val androidLaunchSelfCheckNotPassed: String = "自检还没过，先把上面标红的几条处理掉。"

    override fun androidLaunchLangAlready(lang: String): String = "游戏语言已经是 " + lang + "。"

    override fun androidLaunchLangWritten(lang: String): String = "游戏语言写成 " + lang + "。"

    override fun androidLaunchLangFailed(lang: String, file: String): String =
        "没能把游戏语言写成 " + lang + "（" + file + " 可能没有写权限）。"

    override fun androidLaunchStartThrew(detail: String): String = "启动时抛了异常：" + detail

    override val androidLaunchGameExited: String = "游戏进程结束了。"

    override val androidLaunchNoInputStream: String = "读不到这个文件（系统没给出输入流）。"

    override fun androidLaunchWriteIntoFailed(detail: String): String = "写不进去：" + detail

    override fun androidLaunchLibraryCopied(target: String, bytes: Long): String =
        "已放入 " + target + "（" + bytes + " 字节）"

    override fun androidLaunchCopyFailed(detail: String): String = "复制失败：" + detail

    override fun androidLaunchGfxCopied(count: Int, target: String): String =
        "从 natives/default 复制了 " + count + " 个图形后端文件到 " + target

    override val androidLaunchNoInstancesYet: String = "还没扫到实例"

    override fun androidLaunchFoundInstances(count: Int): String = "认出 " + count + " 个实例"

    override val androidLaunchNoSelectableInstance: String =
        "没有可选实例。先去「下载」页装一个版本，或者把上面那个目录改对。"

    override fun androidLaunchInstanceLine(loader: String, version: String, requiredJava: Int): String =
        loader + " · " + version + " · 需要 Java " + requiredJava

    override val androidLaunchNoRuntimeInstalled: String =
        "还没有装好的运行时。去「Java」页装一个（版本要对上实例需要的那一档）。"

    override val androidLaunchGfxTitle: String = "图形后端"

    override fun androidLaunchNoGfxAbi(supported: List<String>, catalog: List<String>): String =
        "这台机器的架构（" + supported.joinToString("、") +
            "）没有对应的图形后端预编译库。现在只有 " + catalog.joinToString("、") + " 四套。"

    override val androidLaunchGfxUpstreamMissing: String = "上游没有这个后端的预编译库，暂时选不了"

    override val androidLaunchGfxReady: String = "已就绪"

    override fun androidLaunchGfxNeedDownload(size: String): String = "要下载 " + size

    override fun androidLaunchGfxTargetDir(dir: String): String = "放这里：" + dir

    override val androidLaunchGfxInstallingAccessible: String = "正在装图形库"

    override val androidLaunchGfxCancel: String = "取消下载"

    override fun androidLaunchGfxDownload(size: String): String = "下载图形后端（约 " + size + "）"

    override fun androidLaunchGfxManual(libraryName: String): String = "手动放入 " + libraryName

    override fun androidLaunchGfxRemoved(count: Int, dir: String): String =
        "删掉了 " + count + " 个文件（" + dir + "）"

    override val androidLaunchGfxRemove: String = "删掉这套后端"

    override val androidLaunchExtractNatives: String = "解压原版 natives"

    override val androidLaunchGfxNote: String =
        "这套 .so 有四十来兆，随包分发等于让所有人替一个人付体积，所以按需下载：" +
            "选一个后端、点下载，装到上面那个目录里。下过一次就不再下。"

    override val androidLaunchIdentityTitle: String = "登录身份"

    override val androidLaunchOfflineTitle: String = "离线"

    override val androidLaunchOfflineDetail: String = "不用联网，用户名可以随时改"

    override val androidLaunchMsTitle: String = "微软账号"

    override val androidLaunchNoAccounts: String =
        "还没有登录过任何账号。去「设置 → 账号」加一个，回来这里就能选。"

    override val androidLaunchNoSelfCheckIdentity: String =
        "还没做自检，下面那句是上次自检时用的身份。"

    override fun androidLaunchUsingIdentity(label: String): String = "这一局用的是 " + label

    override val androidLaunchIdentityChangedNote: String =
        "换身份之后要重新做一次自检，令牌是自检那一刻换的，不是启动那一刻。"

    override val androidLaunchSelfCheckRunning: String = "正在检查…"

    override val androidLaunchSelfCheckButton: String = "做启动自检"

    override val androidLaunchExportArgs: String = "导出参数表"

    override val androidLaunchGameRunning: String = "游戏运行中…"

    override val androidLaunchJniReady: String = "JNI 层已就位"

    override fun androidLaunchJniMissing(detail: String): String = "这个包没带 JNI 层：" + detail

    override val androidLaunchSelfCheckOk: String = "自检通过"

    override val androidLaunchSelfCheckFailedTitle: String = "自检没过"

    override fun androidLaunchArgsTitle(count: Int): String = "启动参数（" + count + " 条）"

    override fun androidLaunchArgsWrittenTo(path: String): String = "已经写到：" + path

    // ---- 实例页与关于页（docs/73 H3 第四十九批）----

    override val androidInstanceNoticeNoChangeTitle: String = "没改动"
    override val androidInstanceNoticeGroupSavedTitle: String = "分组已保存"
    override val androidInstanceNoticeGroupFailedTitle: String = "分组没存上"
    override val androidInstanceNoticeUnchangedBody: String = "勾选的实例本来就分在这一组。"
    override val androidInstanceHeaderNote: String =
        "扫描手机上的游戏目录，把 versions/ 下的每个版本识别成实例。点一个看详情、改内存。"
    override val androidInstanceNoFileAccessTitle: String = "还没有文件访问权限"
    override val androidInstanceNoFileAccessBody: String =
        "Android 11 起要读 /storage/emulated/0 下的目录，必须手动开「所有文件访问权限」。"
    override val androidInstanceGrantAction: String = "去授权"
    override val androidInstanceFillDirHint: String = "填入目录后点「扫描」。"
    override val androidInstanceNotGameDir: String = "这个目录不是游戏目录。"
    override val androidInstanceNoVersions: String =
        "没有识别到版本。检查 versions/ 下是否每个版本都有同名 .json。"
    override val androidInstanceSearchLabel: String = "搜实例（名字、版本号、加载器、目录）"
    override val androidInstanceBatchHint: String = "一次把好几条归到同一个组"
    override val androidAboutDownloadIntro: String =
        "桌面的 Windows / Linux 版本与安卓版都放在同一个发布页，仓库里只有源码。"
    override val aboutCreditsIntro: String = Credits.INTRO_ZH

    override fun androidInstanceNoticeSaveFailedTitle(count: Int): String = "有 " + count + " 个没存上"

    override fun androidInstanceNoticePartialBody(firstError: String, saved: Int): String =
        "第一个报错：" + firstError + "。其余 " + saved + " 个已保存。"

    override fun androidInstanceNoticeGroupNotSavedBody(name: String): String =
        "「" + name + "」的分组只在这一页生效，下次扫描会回到原来的样子。"

    override fun androidInstanceFound(count: Int): String = "找到 " + count + " 个实例"

    override fun androidInstanceGroupCount(count: Int, filtered: Boolean): String =
        "共 " + count + " 个组" + if (filtered) "，下面只列搜到的" else ""

    override fun androidInstanceNoMatch(query: String): String = "没有一条对得上「" + query + "」。"

    override fun androidInstanceGroupLine(group: String): String = "组 " + group

    // ---- 安卓存档页（docs/73 H3 第八十九批）----

    override val androidSavesBusyImportPack: String = "正在导入存档包"
    override val androidSavesImportStage: String = "导入存档包"
    override val androidSavesImportNoStream: String = "读不到这个文件（系统没给出输入流）。"
    override val androidSavesImportNoStreamHint: String =
        "换一个文件再试；如果是从网盘选的，先把文件下载到本机。"
    override val androidSavesCopySavesPath: String = "复制存档路径"
    override val androidSavesCopyBackupPath: String = "复制备份路径"
    override val androidSavesImportHint: String =
        "导入支持世界 zip（多世界整合包的那种也行），选好之后先复制到临时目录再解开。"
    override val androidSavesAutoBackupOn: String = "开着"
    override val androidSavesSavePolicy: String = "保存这两个数"
    override val androidSavesPolicySharedNote: String = "这三个值与桌面端共用（桌面在「设置 → 存档」）。"
    override val androidSavesPolicyOff: String = "自动备份已关掉。"

    override fun androidSavesPolicySaved(intervalHours: Int, keep: Int): String =
        "自动备份设置已保存：每 " + intervalHours + " 小时最多一份，每个世界留 " + keep + " 份。"

    override fun androidSavesScopeLine(dir: String, isolated: Boolean, backupDir: String): String =
        "读写目标是 " + dir +
            (if (isolated) "（这一版开着版本隔离）" else "（与同目录其他版本共用）") +
            "。删世界会先自动备份，备份在 " + backupDir + "。"

    override fun androidSavesDeleteBody(name: String, dir: String, size: String): String =
        "「" + name + "」会被删掉。删之前会自动备份一份到 " + dir +
            "，要反悔就在备份列表里还原回来。备份（" + size + "）会占一份空间。"

    // ---- 手机下载页（docs/73 H3 第五十一批）----

    override val androidDownloadSearchLabel: String = "搜索版本"

    override val androidDownloadShowSnapshots: String = "显示测试版"

    override val androidDownloadReadingManifestText: String = "读取版本清单…"

    override val androidDownloadReadManifestFailed: String = "读取版本清单失败"

    override val androidDownloadNetworkHint: String = "检查网络；Mojang 主站在国内可能连不上。"

    override val androidDownloadTargetDir: String = "目标目录"

    override val androidDownloadGameDirLabel: String = "游戏目录"

    override val androidDownloadGranted: String = "已授权"

    override val androidDownloadGrantAction: String = "去授权"

    override val androidDownloadNoFileAccessTitle: String = "还没有文件访问权限"

    override val androidDownloadNoFileAccessBody: String =
        "下载要往 /storage/emulated/0 写文件，必须先开「所有文件访问权限」。"

    override val androidDownloadPickVersionHint: String = "从左边选一个版本。"

    override val androidDownloadNeedsFiles: String =
        "要下载：客户端 jar、libraries 里当前平台的库、assets 索引与全部资源对象。"

    override val androidDownloadInProgress: String = "进行中…"

    override val androidDownloadVanilla: String = "下载原版到上面这个目录"

    override val androidDownloadClearNotice: String = "清除提示"

    override val androidDownloadLoaderTitle: String = "加载器"

    override val androidDownloadLoaderNote: String =
        "原版 / Fabric / Quilt；Forge 与 NeoForge 要跑安装器进程，手机上装不了。"

    override val androidDownloadVanillaOnlyNote: String = "只装原版文件，不加任何加载器。"

    override val androidDownloadNoLoaderVersions: String = "没有可选的版本，装的时候会取最新稳定版。"

    override val androidDownloadLatestStable: String = "最新稳定版"

    override val androidDownloadDownloadHint: String =
        "下载中可以切到别的页，回来进度还在跑；退出应用会中断，已完成的文件下次会跳过。"

    override val androidDownloadCancelled: String =
        "已取消。已下载完的文件会保留，下次继续时按 sha1 校验跳过。"

    override val androidDownloadDoneVanillaNote: String =
        "装的是原版。要加加载器就在上面选 Fabric 或 Quilt 再下一次（已下过的文件会跳过）。"

    override val androidDownloadCopied: String = "已复制"

    override val androidDownloadCopyFailedInfo: String = "复制失败信息"

    override val androidDownloadFailureDumpStage: String = "阶段：下载"

    override val androidDownloadFailureDumpResult: String = "结果："

    override val androidDownloadFailureDumpDetail: String = "详情："

    override val androidDownloadFetchInfo: String = "获取版本信息…"

    override val androidDownloadVersionJsonNotWritten: String = "版本文件没写进去"

    override val androidDownloadAssetIndexDownloading: String = "下载资源索引…"

    override val androidDownloadNoDownloadableFiles: String = "这个版本没有可下载的文件"

    override val androidDownloadPreparingAccessible: String = "正在准备安装"

    override val androidDownloadDownloadingAccessible: String = "正在下载游戏文件"

    override val androidDownloadReadingManifestAccessible: String = "正在读取版本清单"

    override val androidDownloadLoaderRetryHint: String =
        "文件都已经在盘上，再点一次会跳过已下完的部分，只补加载器。"

    override fun androidDownloadLoaderFetchFailed(label: String, detail: String): String =
        "拉 " + label + " 版本清单失败：" + detail + "。装的时候会退回最新稳定版。"

    override fun androidDownloadVersionCount(shown: Int, total: Int): String =
        "共 " + total + " 个版本，显示 " + shown + " 个"

    override fun androidDownloadLoaderCount(count: Int, current: String): String =
        "共 " + count + " 个版本，当前 " + current

    override fun androidDownloadWithLoader(version: String, label: String): String =
        "下载 " + version + " + " + label

    override fun androidDownloadTypeAndDate(type: String, date: String): String =
        "类型 " + type + " · 发布于 " + date

    override fun androidDownloadReadingLoader(label: String): String =
        "读取 " + label + " 版本清单…"

    override fun androidDownloadLoaderInstallingAccessible(label: String): String =
        "正在装 " + label

    override fun androidDownloadProgressLine(
        files: Int,
        totalFiles: Int,
        doneSize: String,
        totalSize: String,
        percent: Int,
    ): String = "文件 " + files + "/" + totalFiles + " · " + doneSize + " / " + totalSize + " · " + percent + "%"

    override fun androidDownloadDone(files: Int, size: String): String =
        "完成：" + files + " 个文件，" + size

    override fun androidDownloadLoaderDone(label: String): String =
        "已经叠上 " + label + "，它的版本目录是原版加一层加载器，「实例」页会自动扫成一条。"

    override fun androidDownloadLoaderLine(label: String, detail: String): String =
        "装 " + label + "：" + detail

    override fun androidDownloadPreparingLoader(name: String): String = "准备安装 " + name

    override fun androidDownloadLoaderFailedBody(label: String, step: String, detail: String): String =
        if (step.isBlank()) {
            "原版下好了，但 " + label + " 没装上：" + detail
        } else {
            "原版下好了，但 " + label + " 没装上：" + step + "失败：" + detail
        }

    override fun androidDownloadLoaderCancelled(label: String): String =
        "装 " + label + " 时被取消"

    override fun androidDownloadAssetIndexFailed(name: String): String =
        "资源索引下载失败（" + name + "）"

    override fun androidDownloadHttpError(code: Int, url: String): String = "HTTP " + code + "（" + url + "）"

    override fun androidDownloadFailureDumpHeadline(preview: Boolean): String =
        (if (preview) Brand.PREVIEW_NAME_ZH else Brand.NAME_ZH) + " · 下载失败"

    // ---- 安卓账号页（docs/73 H3 第八十七批）----

    override val androidAccountHeaderNote: String =
        "登录之后启动游戏就用这个身份。账号存在游戏目录下的 platypus/accounts.json，与桌面端同一个文件。"

    override val androidAccountCurrentTitle: String = "当前身份"

    override val androidAccountCurrentHint: String = "下一局启动游戏时用的就是这个身份。"

    override val androidAccountGameRootHint: String =
        "账号与设置都放在这个目录下的 platypus/ 里。换了目录等于换了一整套登录状态。"

    override val androidAccountPathLabel: String = "路径"

    override val androidAccountReload: String = "重新读取"

    override val androidAccountClientIdTitle: String = "应用 ID"

    override val androidAccountPackagedIdHint: String =
        "这个安装包已经自带一个应用 ID，正版登录不需要你填任何东西。"

    override val androidAccountIdStepHint: String =
        "微软不发放通用的应用 ID。随包发一个等于所有使用者共用别人的注册，被限流或收紧时拿到包的人没法处理，" +
        "所以这一版不内置 —— 只填这一次，之后一直用。"

    override val androidAccountIdSteps: String =
        "申请步骤（Azure 门户，免费）：「Microsoft Entra ID」→「应用注册」→「新注册」，重定向 URI 留空；" +
        "再到「身份验证」里打开「允许公共客户端流」；最后在「概述」里复制 36 位「应用程序（客户端）ID」。"

    override val androidAccountClientIdLabel: String = "应用程序（客户端）ID"

    override val androidAccountRevertSaved: String = "填回已保存的"

    override val androidAccountLoginTitle: String = "第二步：登录微软账号"

    override val androidAccountLoginHint: String =
        "走微软官方的设备码流程：点下面的按钮，屏幕上会显示一串短码，去浏览器输进去、再确认是你本人就行。" +
        "登录后本地只留一枚 refresh_token —— 那个文件等价于账号密码，别发给别人。"

    override val androidAccountEnterCode: String = "在浏览器里输入这串码："

    override val androidAccountListTitle: String = "账号列表"

    override val androidAccountListHint: String =
        "「启动时用这个」是接下来启动游戏的身份。移除只删本地这一条，服务端上的记录不受影响。"

    override val androidAccountReading: String = "正在读账号…"

    override val androidAccountNoAccounts: String =
        "还没有登录过任何账号。不登录也能玩：离线模式的用户名在「设置」那一页填。"

    override val androidAccountExternalHint: String =
        "填认证服务器地址与你在那个站注册的账号密码。第一次用会下一份 authlib-injector（约 350 KB），它不随包分发。"

    override val androidAccountServerLabel: String = "认证服务器"

    override val androidAccountUserLabel: String = "账号（邮箱或用户名）"

    override val androidAccountFileTitle: String = "账号文件"

    override val androidAccountSwitchedOffline: String = "已改用离线模式。"

    override val androidAccountSwitchedTo: String = "启动游戏时会用这个账号。"

    override val androidAccountClientIdSaved: String = "应用 ID 已保存。"

    override fun androidAccountSwitchFailed(reason: String): String =
        "切换失败：" + reason

    override fun androidAccountClientIdSaveFailed(reason: String): String =
        "保存应用 ID 失败：" + reason

    override fun androidAccountPackagedIdNote(prefix: String): String =
        "用的是这个包自己的应用注册（前 8 位 " + prefix +
        "…）。换成自己申请的那个只会让已经存下来的登录凭据对不上 —— 微软把 refresh_token 绑在应用上，换了 ID 一律要重登。"

    override fun androidAccountSavedIdLine(prefix: String): String =
        "盘上现在是 " + prefix + "…"

    override fun androidAccountCodeRemaining(seconds: Int): String =
        "还剩 " + seconds + " 秒"

    override val androidLaunchNativeNote: String =
        "「启动」走的是 native 层（libplatypus-jvm.so）：dlopen 运行时的 libjvm.so、" +
            "dlsym 拿到 JNI_CreateJavaVM、带着上面那张参数表造一个 JVM、再调游戏主类。" +
            "这条路被 Android 10 的「不许从可写目录加载原生库」挡着，起不来是常态；" +
            "图形转译（GL4ES / Zink）也还没接到这一层，即使 JVM 起来了窗口也挂不上去。"

    override val androidLaunchSelected: String = "已选"

    override val androidLaunchSelect: String = "选这个"


    // ---- 诊断页（手机端，docs/73 H3 第四十三批）----

    override fun androidDiagBrandName(preview: Boolean): String =
        if (preview) Brand.PREVIEW_NAME_ZH else Brand.NAME_ZH

    override fun androidDiagExportHeadline(preview: Boolean): String = androidDiagBrandName(preview) + " · 诊断信息"

    override val androidDiagIntro: String = "这一页就是日志。手机上拿不到 logcat 时，点「复制诊断信息」，把整段文字发回来即可。"

    override val androidDiagRedetect: String = "重新检测"

    override val androidDiagRunning: String = "检测中…"

    override val androidDiagProgress: String = "正在自检"

    override val androidDiagExportTime: String = "导出时间："

    override val androidDiagExportThread: String = "导出线程："

    override val androidDiagEmptyMessage: String = "(message 为空)"

    override val androidDiagSectionApp: String = "应用"

    override val androidDiagSectionSystem: String = "系统"

    override val androidDiagSectionStorage: String = "存储"

    override val androidDiagSectionMemory: String = "内存"

    override val androidDiagSectionNetwork: String = "网络（每次都实测，失败会带异常类名）"

    override val androidDiagSectionGraphics: String = "图形（EGL / GLES）"

    override val androidDiagSectionLaunch: String = "启动准备（安卓）"

    override val androidDiagSectionGameDirs: String = "游戏目录"

    override val androidDiagYes: String = "是"

    override val androidDiagNo: String = "否"

    override val androidDiagGranted: String = "已授予"

    override val androidDiagNotGranted: String = "未授予"

    override val androidDiagEmpty: String = "(空)"

    override val androidDiagNull: String = "(null)"

    override val androidDiagLabelPackageInfo: String = "包信息"

    override val androidDiagPackageInfoNull: String = "PackageManager.getPackageInfo 返回 null"

    override val androidDiagLabelBrand: String = "品牌名"

    override val androidDiagLabelChannel: String = "通道"

    override val androidDiagChannelPreview: String = "孵化版"

    override val androidDiagChannelStable: String = "正式版"

    override val androidDiagLabelDataDir: String = "数据目录"

    override val androidDiagLabelVendorModel: String = "厂商 / 型号"

    override val androidDiagLabelDevice: String = "设备代号"

    override val androidDiagLabelAndroidVersion: String = "Android 版本"

    override fun androidDiagAndroidVersionValue(release: String, sdk: Int): String = release + "（SDK " + sdk + "）"

    override val androidDiagLabelBuild: String = "系统构建"

    override val androidDiagLabelKernel: String = "内核"

    override val androidDiagLabelAbis: String = "支持的 ABI"

    override val androidDiagLabelPrimaryAbi: String = "首选 ABI"

    override val androidDiagLabelCpuCores: String = "CPU 核数"

    override val androidDiagLabelLocale: String = "系统语言"

    override val androidDiagLabelScreen: String = "屏幕"

    override val androidDiagLabelAllFiles: String = "所有文件访问权限"

    override val androidDiagLabelStorageRoot: String = "外部存储根"

    override val androidDiagLabelRootExists: String = "根目录存在"

    override val androidDiagLabelRootReadable: String = "根目录可读"

    override val androidDiagLabelRootWritable: String = "根目录可写"

    override val androidDiagLabelTopCount: String = "顶层条目数"

    override val androidDiagListNull: String = "list() 返回 null：被拒绝或目录不可读"

    override val androidDiagLabelTopTen: String = "顶层前 10 项"

    override val androidDiagLabelFreeSpace: String = "可用空间"

    override fun androidDiagFreeOfTotal(free: String, total: String): String = free + " / 共 " + total

    override val androidDiagLabelWriteProbe: String = "写入探针"

    override val androidDiagWriteProbeOk: String = "成功（建目录 + 写 + 读回一致 + 已清理）"

    override fun androidDiagWriteProbeMismatch(readBack: String): String = "读回内容不一致：" + readBack

    override val androidDiagLabelTotalMem: String = "系统总内存"

    override val androidDiagLabelAvailMem: String = "系统可用内存"

    override val androidDiagLabelLowMem: String = "低内存状态"

    override val androidDiagLowMemYes: String = "是（系统认为内存紧张）"

    override val androidDiagLabelLowMemThreshold: String = "低内存阈值"

    override val androidDiagLabelSystemMem: String = "系统内存"

    override val androidDiagLabelHeapMax: String = "应用堆上限"

    override val androidDiagLabelHeapAllocated: String = "应用堆已分配"

    override val androidDiagLabelHeapFree: String = "应用堆空闲"

    override val androidDiagLabelBigHeap: String = "堆上限是否 >= 1 GB"

    override val androidDiagLabelManifest: String = "版本清单"

    override val androidDiagExpect200: String = "期望 200"

    override val androidDiagLabelResources: String = "资源 CDN"

    override val androidDiagExpectResource: String = "期望 403/404，能回状态码就算通"

    override fun androidDiagHttpLine(code: Int, elapsed: Long, bytes: Long, expectation: String): String =
        "HTTP " + code + " · " + elapsed + " ms · 读 " + bytes + " B · " + expectation

    override fun androidDiagGiveUp(elapsed: Long): String = "（" + elapsed + " ms 后放弃）"

    override val androidDiagLabelEglVersion: String = "EGL 版本"

    override val androidDiagEglNoDisplay: String = "返回 EGL_NO_DISPLAY"

    override fun androidDiagEglError(hex: String): String = "失败，eglGetError = 0x" + hex

    override val androidDiagEglNoConfig: String = "没有可用的 ES2 + Pbuffer 配置"

    override fun androidDiagEglNoContext(hex: String): String = "ES3 与 ES2 都建不出来，eglGetError = 0x" + hex

    override val androidDiagLabelKeyExtensions: String = "关键扩展命中"

    override val androidDiagNoExtension: String = "（一条都没命中）"

    override val androidDiagLabelExtensionCount: String = "扩展总数"

    override val androidDiagLabelGraphicsError: String = "图形探测异常"

    override val androidDiagLabelMainAbi: String = "主 ABI"

    override fun androidDiagUnknownAbi(supported: String): String = "不认识（已支持：" + supported + "）"

    override val androidDiagLabelSystemVersion: String = "系统版本"

    override val androidDiagLabelJni: String = "JNI 层"

    override val androidDiagJniLoaded: String = "已加载 libplatypus-jvm.so"

    override fun androidDiagJniFailed(reason: String): String = "加载失败：" + reason

    override val androidDiagLabelWritableNative: String = "可写目录加载原生库"

    override val androidDiagWritableNativeNote: String = "Android 10 起禁止 —— 应用内 JVM 的 libjvm.so 就在可写目录里，这一步很可能起不来"

    override val androidDiagLabelRuntimes: String = "可用运行时"

    override val androidDiagNoRuntime: String = "没有（去「Java」页装一个）"

    override val androidDiagLabelUsableInstances: String = "启动页能用的实例"

    override fun androidDiagNoInstance(reason: String): String = "没有（" + reason + "）"

    override val androidDiagLabelLaunchPrep: String = "启动准备"

    override val androidDiagLaunchMissing: String = "上面缺一项，算不出自检 —— 这不代表启动器坏了。"

    override val androidDiagLabelSelfCheckTarget: String = "自检对象"

    override val androidDiagPassed: String = "通过"

    override val androidDiagLabelArgCount: String = "参数表条数"

    override val androidDiagLabelSelfCheckError: String = "自检异常"

    override val androidDiagLabelVerdict: String = "结论"

    override val androidDiagLabelDefaultGameRoot: String = "默认游戏目录"
    override val androidDiagRootUnreadable: String = "目录读不到"

    override val androidDiagListSeparator: String = "、"

    override val androidModsPageHint: String =
        "每个实例有自己的 mods/。先选实例，下面是它已装的，再往下从 Modrinth 搜。"

    override val androidModsNoPermissionTitle: String = "还没有文件访问权限"

    override val androidModsNoPermissionBody: String =
        "Android 11 起要读 /storage/emulated/0，必须手动开「所有文件访问权限」。"

    override val androidModsGrant: String = "去授权"

    override val androidModsGameDirLabel: String = "游戏目录"

    override val androidModsScanning: String = "扫描中…"

    override val androidModsCopying: String = "复制中…"

    override val androidModsLocalInstall: String = "本地安装"

    override val androidModsNoInstances: String = "没有实例。先去「实例」页看看这个目录下有什么。"

    override val androidModsSearchLabel: String = "搜模组（sodium、jei、iris）"

    override val androidModsGameVersionLabel: String = "游戏版本"

    override val androidModsSearchResultsTitle: String = "Modrinth 搜索结果"

    override val androidModsPickInstanceFirst: String = "先选一个实例。"

    override val androidModsNoModsDir: String = "这个实例还没有 mods/（装第一个时自动建）。"

    override val androidModsNoJarsToCheck: String = "这个实例没有可查的 .jar。"

    override val androidModsNoConflicts: String = "没查到作者声明的不兼容。"

    override val androidModsDisabledBadge: String = "停用"

    override val androidModsDisabledNote: String = " · 停用中（不会加载）"

    override val androidModsDeleteTitle: String = "删除这个模组文件？"

    override val androidModsDepsTitle: String = "这个模组还要别的东西才能跑"

    override val androidModsDepsIntro: String =
        "作者在 Modrinth 上写明的依赖关系，不是启动器猜的。不带前置启动会崩，或者进游戏后功能是空的。"

    override val androidModsLocalNoDepsHint: String = "它要是有前置，点上面的「检查冲突」看缺什么。"

    override val androidModsUpdateNeedVersion: String =
        "先填游戏版本：不知道给哪个版本查更新，会把别的版本的包当成「最新」。"

    override val androidModsLegacyNote: String =
        "这个实例现在看不到它们。搬过去是复制：不覆盖同名文件，共享目录原件不删。"

    override fun androidModsPickFailed(picked: String, reason: String): String =
        "选不了 " + picked + "：" + reason

    override fun androidModsToggled(name: String, enabled: Boolean): String =
        (if (enabled) "已启用 " else "已停用 ") + name

    override fun androidModsDeleted(name: String): String = "已删除 " + name

    override fun androidModsFileGone(name: String): String = "文件本来就不在了：" + name

    override fun androidModsUpdateFailed(reason: String): String = "更新失败：" + reason

    override fun androidModsInstalledCount(total: Int, enabled: Int, disabled: Int): String =
        "这个实例已装 " + total + " 个（启用 " + enabled + " · 停用 " + disabled + "）"

    override fun androidModsDepsRequiredTitle(count: Int): String =
        "前置依赖 · " + count + " 个（按这个顺序装）："

    override fun androidModsOptionalTitle(count: Int): String =
        "可选 · " + count + " 个（不装也能开）："

    override fun androidModsDepSuggestedBy(name: String): String = "（" + name + " 提到）"

    override fun androidModsDeleteBody(name: String): String =
        "会直接删掉 " + name + "，不进回收站。只是暂时不想用的话，把左边的勾去掉就行。"

    override fun androidModsDownloadCount(label: String): String = label + " 次"

    // ---- 手机端光影与资源包页（docs/73 H3 第五十二批）----

    override val androidPacksIntroShader: String =
        "每个实例有自己的 shaderpacks/。装进实例目录，互不影响。光影要先用 Iris 或 OptiFine 才能加载。"

    override val androidPacksIntroResource: String =
        "每个实例有自己的 resourcepacks/。装进实例目录，互不影响。"

    override val androidPacksIntroDatapack: String =
        "每个实例有自己的 datapacks/，对这一版的所有存档生效。已经建好的世界要重新进一次才读取它。"

    override val androidPacksNotGameDir: String =
        "这个目录不是游戏目录（缺少 versions/、libraries/ 或 assets/）。"

    override val androidPacksSearchButton: String = "在 Modrinth 搜索"

    override val androidPacksSearchErrorPrefix: String = "Modrinth："

    override val androidPacksLowestPriority: String = "（优先级最低）"

    override val androidPacksDeleteTitle: String = "删掉这个包？"

    override val androidPacksFolderSuffix: String = " · 文件夹"

    override val androidPacksInstanceFallback: String = "实例"

    override fun androidPacksSearchLabel(kindLabel: String, example: String): String =
        "搜" + kindLabel + "（" + example + "）"

    override fun androidPacksInstallNeedInstance(dirName: String): String =
        "先选一个实例：包要装进实例自己的 " + dirName + "/，没有实例就没有目标目录。"

    override fun androidPacksPosition(position: Int, lowest: Boolean): String =
        "第 " + position + " 位" + (if (lowest) androidPacksLowestPriority else "")

    override fun androidPacksSearchError(detail: String): String =
        androidPacksSearchErrorPrefix + detail

    // ---- 安卓实例详情（docs/73 H3 第四十六批）----
    override val androidDetailSharedDirNote: String =
        "libraries/ 与 assets/ 由所有实例共用；存档、模组、配置、日志都在版本目录里。"

    override val androidDetailCopyInstancePath: String = "复制实例路径"

    override val androidDetailCopyRootPath: String = "复制根目录"

    override val androidDetailJavaNotSet: String = "没设"

    override val androidDetailJavaPathLabel: String = "Java 路径（留空 = 桌面端自动找）"

    override val androidDetailJavaNoRuntimeNote: String =
        "手机端还不能启动游戏：应用内起 JVM 与图形转译属于 runtime-android 模块，现在还不存在。" +
            "这个值先存着，桌面端读到同一份 instances.json 会用它。"

    override val androidDetailJvmArgsLabel: String = "额外 JVM 参数（一行一个）"

    override val androidDetailMemoryDesktopOnlyNote: String =
        "只在桌面端启动时生效；手机端现在不启动游戏。"

    override val androidDetailSavesHint: String =
        "每个世界都能单独备份成一个 zip；删世界会先自动备份。自动备份的开关与间隔也在这里。"

    override val androidDetailOpenSaves: String = "打开存档…"

    override val androidDetailDeleteCardTitle: String = "删掉这个实例"

    override val androidDetailDeleteButton: String = "删除这个实例…"

    override val androidDetailDeleteTitle: String = "删除实例文件？"

    override val androidDetailDeleteSavesToo: String = "连存档一起删掉"

    override val androidDetailDeleteWarning: String =
        "会直接从磁盘删掉，不进回收站。删掉之后要重新下载。"

    override fun androidDetailGameLine(
        gameVersion: String,
        loaderVersion: String?,
        registered: Boolean,
    ): String =
        "游戏 " + gameVersion + (loaderVersion?.let { " · 加载器 " + it } ?: "") +
            (if (registered) " · 已登记" else " · 仅扫描到")

    override fun androidDetailMemoryMaxLabel(minMb: Int, maxMb: Int): String =
        "最大内存（MB，" + minMb + "–" + maxMb + "）"

    override fun androidDetailMemoryFollowNote(memoryMb: Int): String =
        "这一版现在跟随设置里的默认内存（" + memoryMb + " MB）。" +
            "填回这个数、或者干脆不动它，保存后就继续跟随；填成别的数就只对这一版生效。"

    override fun androidDetailDiskTotal(size: String): String =
        "合计 " + size + "（不含共享的 libraries/ 与 assets/）"

    override fun androidDetailDeleteNote(versionDir: String): String =
        "会删掉版本目录 " + versionDir + " 里的文件，并把 instances.json 里那条登记一起移除。" +
            "共享的 libraries/ 与 assets/ 不动。删掉之后只能重新下载。"

    override fun androidDetailFileCount(count: Int): String = count.toString() + " 个文件"

    // ---- 实例设置话术（桌面与安卓共用）----
    override val instanceBadMemory: String = "内存要填整数，单位 MB。"

    override val instanceLocked: String = "这一版被锁上了，先解锁再改设置。"

    override fun instanceSavedLine(memoryMb: Int, jvmCount: Int, gameArgCount: Int): String =
        "已保存：" + memoryMb + " MB" +
            (if (jvmCount > 0) "，" + jvmCount + " 个 JVM 参数" else "") +
            (if (gameArgCount > 0) "，" + gameArgCount + " 个游戏参数" else "")
    // ---- 手机端设置页（docs/73 H3 第五十三批）----

    override val androidSettingsIntro: String =
        "存在游戏目录下的 platypus/settings.json，与桌面端同一个文件。"

    override val androidSettingsBadMemory: String = "内存要填数字（MB），比如 2048。"

    override fun androidSettingsSavedTo(path: String, problem: String?): String =
        "已保存到 " + path + (if (problem != null) "（注意：" + problem + "）" else "")

    override val androidSettingsThemeTitle: String = "配色"

    override val androidSettingsThemeHint: String =
        "「跟随系统」按你系统的深浅色挑：系统是深色走护眼的深色，系统是浅色走亮一点的蓝橙。" +
            "手动选过就记住，不再看系统。点一下立刻生效，不用再点下面的「保存」。"

    override fun androidSettingsThemePicked(label: String): String = "配色已改成「" + label + "」。"

    override val androidSettingsMotionTitle: String = "动效"

    override val androidSettingsMotionHint: String =
        "勾上之后，换页、选中这些过渡都瞬间到位，只保留颜色变化，省电也更稳。" +
            "老机型、开着省电模式、或者单纯看着晃眼，都可以关掉。点一下立刻生效。"

    override val androidSettingsMotionSwitch: String = "少动一点"

    override val androidSettingsMotionOn: String = "过渡已经收起来了。"

    override val androidSettingsMotionOff: String = "现在是正常动效。"

    override val androidSettingsMotionOnNotice: String = "界面上那些过渡都收起来了。"

    override val androidSettingsMotionOffNotice: String = "过渡动画回来了。"

    override val androidSettingsMotionSaveFailed: String = "这个开关没能存下来："

    override val androidSettingsUsernameTitle: String = "离线用户名"

    override val androidSettingsUsernameHint: String =
        "离线模式进游戏用的名字；3–16 位，字母数字下划线。"

    override val androidSettingsGameRootTitle: String = "游戏目录"

    override val androidSettingsGameRootHint: String =
        "扫描实例、下载、装模组都指向这里。存档就在这个目录里，卸载启动器不会删它。"

    override val androidSettingsRootExists: String = "目录存在"

    override val androidSettingsRootMissing: String = "目录不存在（第一次下载时会建）"

    override fun androidSettingsRootNewDefault(target: String): String =
        "新版默认放在 " + target + "：一层看得见的目录，卸载启动器也不动它。" +
            "现在这个位置换成新版会「多一个文件夹」，旧的不动，想合并可以复制过去。"

    override val androidSettingsCopying: String = "复制中…"

    override fun androidSettingsCopyingTo(name: String): String = "复制到 " + name

    override fun androidSettingsCopied(done: Int, size: String): String =
        "已复制 " + done + " 个文件 · " + size

    override fun androidSettingsCopyDone(files: Int, size: String, skipped: Int): String =
        "复制完成：" + files + " 个文件 · " + size +
            (if (skipped > 0) "，跳过 " + skipped + " 个同名文件" else "")

    override fun androidSettingsCopyFailed(failed: Int, head: String): String =
        "复制没全成：" + failed + " 个文件失败（" + head + "）"

    override val androidSettingsListSeparator: String = "；"

    override val androidSettingsCopyKeepNote: String = "只复制不删原件，确认新的能进游戏再去删旧的。"

    override val androidSettingsMemoryTitle: String = "新实例拿多少内存"

    override val androidSettingsMemoryHint: String = "之后可以在实例页单独改。"

    override fun androidSettingsMemoryAutoNote(total: String, autoMb: Int, percent: Int): String =
        "本机物理内存约 " + total + "，自动值 " + autoMb + " MB（" + percent + "%）。"

    override val androidSettingsMemoryAutoValue: String = "自动算出来的值"

    override val androidSettingsMemoryUnit: String = "MB"

    override fun androidSettingsMemoryRangeLocked(minMb: Int, maxMb: Int): String =
        "关掉上面那个开关才能手填。允许范围 " + minMb + "–" + maxMb + " MB。"

    override fun androidSettingsMemoryRange(minMb: Int, maxMb: Int): String =
        "允许范围 " + minMb + "–" + maxMb + " MB。"

    override val androidSettingsIsolationHint: String =
        "刚装好的版本按这个来：开着是各自一个目录（存档、模组都各管各的），关掉是共用游戏根目录。" +
            "已经单独设过的版本不受影响 —— 去它的「版本设置 → 高级 → 版本隔离」把「跟随设置里的默认」关掉再改。"

    override val androidSettingsIsolationOnNote: String = "新装的版本各用各的目录。"

    override val androidSettingsIsolationOffNote: String = "新装的版本共用游戏根目录。"

    override val androidSettingsLanguageHint: String =
        "每次进游戏前都写一次 options.txt 的 lang: 那一行。只改这一行，别的键不动。"

    override fun androidSettingsLanguageFollowing(label: String, id: String): String =
        "现在跟随系统语言：这台手机映射成「" + label + "」（" + id + "）。"

    override fun androidSettingsLanguageFixed(label: String, id: String): String =
        "现在固定用「" + label + "」（" + id + "）。"

    override fun androidSettingsConnAutoValue(count: Int): String = "自动（" + count + " 条）"

    override val androidSettingsConnAutoHint: String =
        "跟着代码里那套默认走。单独调过之后想退回，把右边开关打开就行。"

    override fun androidSettingsConnNowAuto(count: Int): String = "现在是自动：" + count + " 条。"

    override fun androidSettingsConnNow(count: Int): String = "现在是 " + count + " 条。"

    override fun androidSettingsConnHint(maxConnections: Int): String =
        "一次装多少个文件并发下。手机上的网络本来就比电脑差，开太多反而会被镜像当成抓取，" +
            "比默认还慢，所以上限只到 " + maxConnections + "。"

    override val androidSettingsFileWhere: String = "这个设置文件在哪"

    /** 手机服务端页的页头说明：手机只支持三种核心，与桌面那句不是同一段话。 */
    override val androidServerSubtitle: String =
        "下一个能直接开的服务端，顺手写好 eula.txt 和启动脚本。" +
            "手机上支持原版、Paper、Fabric 三种；Forge 与 NeoForge 要跑安装器，" +
            "那要有一个 java 子进程，去电脑上装。"

    override val androidServerVersionPlaceholder: String = "例如 1.20.1"

    override val androidServerCopyPath: String = "复制路径"

    override val androidServerCopyDir: String = "复制目录路径"

    override val androidServerRemoveShort: String = "去掉"

    override val androidServerRemoveNote: String = "「去掉」只是不在这里显示，目录和里面的文件一个都不删。"

    override val androidServerNoHostHint: String =
        "手机上没有应用内开服：把整个目录拷到电脑、或者在有 java 的环境里跑 start.sh。"

    override fun androidServerManifestFailed(detail: String): String =
        "读取版本清单失败：" + detail + "（不影响手填版本号）"

    override val androidServerHintNoDir: String =
        "先填一个保存目录，比如 /storage/emulated/0/mc-server。"

    override fun androidServerStartScriptLine(name: String): String = "启动脚本：" + name

    override fun androidServerRegistrySaveFailed(reason: String, hint: String?): String =
        "装好了，但写不进服务端登记：" + reason +
            (if (hint.isNullOrBlank()) "" else "（" + hint + "）")

    override fun androidServerForgetFailed(reason: String, hint: String?): String =
        "删登记失败：" + reason + (if (hint.isNullOrBlank()) "" else "（" + hint + "）")

    override val androidGuideTitle: String = "先准备三件事"

    override val androidGuideItemJava: String = "Java 运行时"

    override val androidGuideItemGraphics: String = "图形后端"

    override val androidGuideItemUpdate: String = "检查更新"

    override val androidGuideHeadlineFirstRun: String =
        "第一次用，先把三件事办好；下载会自己接着上次没下完的部分继续。"

    override val androidGuideHeadlineAllReady: String = "都准备好了，点下面的按钮进去。"

    override fun androidGuideHeadlineRemaining(count: Int, names: List<String>): String =
        "还有 " + count + " 件没好：" + names.joinToString(androidGuideListSeparator) +
            "。没好的也能先进去，只是那一项在主界面里还会提醒一次。"

    override val androidGuideStart: String = "开始使用"

    override val androidGuideSkipIn: String = "先进去看看"

    override val androidGuideListSeparator: String = "、"

    override val androidGuideJavaIntro: String =
        "手机不能像电脑那样找一个 java.exe。这里由启动器自己下一份，下好存在应用私有目录里。"

    override val androidGuideJavaReady: String = "已经装好了，启动页会自己认出它。"

    override val androidGuideNoJavaPackage: String = "这台设备没有可用的运行时包。"

    override val androidGuideDownloading: String = "正在下载…"

    override fun androidGuideDownload(label: String, size: String): String =
        "下载 " + label + "（约 " + size + "）"

    override val androidGuideJavaInstallingAccessible: String = "正在装 Java"

    override val androidGuideGfxIntro: String =
        "手机上的 OpenGL 要靠一层转译库翻成 GLES，那几份 .so 不随安装包发（四十来兆），" +
            "这里按需下一套。"

    override val androidGuideGfxUpstreamMissing: String = "（上游没有这个架构的包）"

    override fun androidGuideGfxSize(size: String): String = "（约 " + size + "）"

    override val androidGuideGfxReady: String = "这一套已经装好了"

    override fun androidGuideGfxInstalledAt(dir: String): String = "装在这里：" + dir

    override val androidGuideUpdateIntro: String =
        "看一眼有没有新版。安卓上装新版要你手动点安装包，所以这里只查不装。"

    override val androidGuideChecking: String = "正在查…"

    override fun androidGuideUpdateAvailable(version: String): String =
        "有新版本 " + version + "。装完这几件再去「关于」页下载就行。"

    override fun androidGuideUpToDate(version: String): String = "已经是最新的 " + version + "。"

    override fun androidGuideCheckFailed(detail: String): String =
        "这次没查成：" + detail + "。不影响用，稍后再查也行。"

    override fun androidGuideUnsupportedAbi(abis: List<String>): String =
        "这台设备的 CPU 架构（" + abis.joinToString(androidGuideListSeparator) +
            "）不在支持列表里，Java 与图形后端都没有对应的包。"

    override val androidGuideSkipNote: String =
        "没准备的也能先进去：设置里的「Java」、启动页的「图形后端」随时能补，跳过的只是少看一遍这段说明。"

    override val androidGuideReady: String = "已就绪"

    override val androidGuideGfxInstallingAccessible: String = "正在装图形库"

    override val androidImportNoneFound: String =
        "这台机器的常见位置里没找到游戏目录。可以在「游戏目录」那行自己填一个路径再点「扫描」。" +
            "（只看这几个地方：老的 .minecraft、minecraft、PojavLauncher 的目录。）"

    override val androidImportFoundNote: String =
        "扫到这几处游戏目录。选一个就切过去 —— 只读扫描，不动对方的文件；" +
            "扫到的实例要收进鸭嘴兽，切过去之后再一条条点进去改内存。"

    override fun androidGfxBundleLabel(renderer: String, abi: String): String =
        renderer + "（" + abi + "）"

    override fun androidGfxDownloading(label: String, size: String): String =
        "正在下载 " + label + " 的图形后端（约 " + size + "）…"

    override fun androidGfxInstalled(label: String, dir: String): String =
        label + " 装好了：" + dir

    override fun androidGfxIncomplete(label: String, files: List<String>): String =
        label + " 没装齐，缺的是：" + files.joinToString("、") +
            "。再点一次下载会补上；一直这样说明上游改过这几个文件。"

    override val androidGfxCancelled: String = "已取消。下了一半的文件留在盘上，再点一次会接着下。"

    override fun androidGfxFailed(label: String, detail: String): String =
        "装 " + label + " 失败：" + detail

    override val androidUriNoStream: String = "读不到这个文件（系统没给出输入流）。"

    override fun androidUriCopyFailed(detail: String): String = "复制失败：" + detail

    override val androidPinUnpin: String = "取消收藏"

    override val androidPinPin: String = "收藏，排到最前面"

    override fun androidJvmNoNativeLayer(detail: String): String =
        "这个安装包没带 JNI 层（libplatypus-jvm.so 加载失败：" + detail + "）。" +
            "要么是装的 APK 与手机架构不匹配，要么是打包时漏了这个库。"

    override val androidJvmUnknownReason: String = "原因未知"

    override val androidJvmPlanUnreadable: String = "版本文件读不出来，先把游戏文件下全再来。"

    override fun androidJvmPrepBlocked(items: List<Pair<String, String>>): String =
        "启动准备没通过：" + items.joinToString("；") { it.first + "：" + it.second }

    override fun androidJvmNoLibjvm(dir: String): String =
        "在 " + dir + " 里找不到 libjvm.so —— 这份运行时是残缺的，去「Java 运行时」里重装一次。"

    override fun androidJvmFailedWithDetail(headline: String, detail: String): String =
        headline + "\n\n详情：" + detail

    override val androidJvmExitOk: String = "启动结束了。"

    override val androidJvmArgs: String = "参数没传对：lib 目录、libjvm 文件名、主类名三个都不能为空。"

    override val androidJvmDlopenBlocked: String =
        "没能加载 libjvm.so。最常见的原因是 Android 10 起禁止从可写目录 dlopen 原生库 —— " +
            "这台设备如果升到了那个版本，应用内起 JVM 这条路就走不通，只能等图形层与运行时的另一套做法。"

    override val androidJvmNoEntry: String = "libjvm.so 里没有 JNI_CreateJavaVM，它不是一份完整的 JVM。"

    override val androidJvmCreateFailed: String = "JNI_CreateJavaVM 失败了，详情见下面与 logcat。"

    override val androidJvmNoMainClass: String =
        "JVM 起来了，但 classpath 里找不到游戏主类。检查客户端 jar 与版本文件里的 mainClass。"

    override val androidJvmNoMainMethod: String = "主类上没有 public static void main(String[])。"

    override val androidJvmMainThrew: String = "游戏主类抛出了异常（完整堆栈在 logcat 里）。"

    override val androidJvmNoMemory: String = "内存不够，参数表都拼不出来。"

    override fun androidJvmUnknownCode(code: Int): String = "JNI 层返回了未知错误码 " + code + "。"

    // ---- 服务端安装的进度与失败话术（docs/73 H3 第五十九批）----

    override val serverStepPrepareDir: String = "准备目录"

    override val serverStepResolveVersion: String = "解析版本"

    override val serverStepCheckFiles: String = "检查文件"

    override val serverStepDownloadServer: String = "下载服务端"

    override val serverStepDownloadInstaller: String = "下载安装器"

    override val serverStepRunInstaller: String = "运行安装器"

    override val serverStepWriteEula: String = "写 eula.txt"

    override val serverStepWriteScript: String = "写开服脚本"

    override val serverStepDone: String = "完成"

    override val serverFailUnknown: String = "未知错误"

    override val serverFailNetworkHint: String = "检查网络后重试；已经下好的文件会跳过。"

    override val serverFailEmptyVersion: String = "版本号不能为空"

    override val serverFailEmptyVersionHint: String = "在「游戏版本」里填一个版本号，例如 1.20.1。"

    override fun serverFailMakeDir(dir: String): String = "建不了目录：" + dir

    override val serverFailMakeDirHint: String =
        "看这个目录的上级在不在、有没有写权限；磁盘满了也会这样。"

    override fun serverFailNoVanillaServer(id: String): String =
        "Mojang 没有给 " + id + " 提供服务端 jar。1.2.5 之前的服务端要单独下载，这一版只做能从版本 json 里直接拿到的版本。"

    override val serverFailNoVanillaServerHint: String =
        "换一个能直接拿到服务端 jar 的游戏版本（1.2.5 之后都行）。"

    override fun serverFailEmptyServerUrl(id: String): String = id + " 的服务端地址是空的，Mojang 那边数据有问题。"

    override val serverFailEmptyServerUrlHint: String =
        "换个时间再试；一直这样就是上游清单坏了，先换一个游戏版本。"

    override fun serverFailNotFill(kindLabel: String): String = kindLabel + " 不在 fill 家族里，没有构建站可以查。"

    override val serverFailNotFillHint: String = "这是分派错了，换一个核心再试。"

    override fun serverFailNoBuild(kindLabel: String, gameVersion: String): String =
        kindLabel + " 没有 " + gameVersion + " 的构建：构建站返回了空列表。"

    override val serverFailNoBuildProxyHint: String =
        "代理端的版本号不是游戏版本：Velocity 填 3.4.0 这种，Waterfall 填 1.20 这种。"

    override val serverFailNoBuildHint: String = "换个游戏版本，或者先用原版服务端。"

    override fun serverFailChecksum(kindLabel: String, algorithm: String, url: String): String =
        kindLabel + " 服务端 " + algorithm + " 对不上，坏文件已经删掉了：" + url

    override val serverFailChecksumHint: String =
        "再点一次会重新下载；一直对不上就换一个构建，或者换下载源。"

    override fun serverFailNoPurpurBuild(gameVersion: String): String =
        "Purpur 没有 " + gameVersion + " 的构建：构建站返回了空列表。"

    override val serverFailNoPurpurBuildHint: String = "换个游戏版本；Purpur 只跟到 Paper 有的版本。"

    override fun serverFailNoLeavesBuild(gameVersion: String): String =
        "Leaves 没有 " + gameVersion + " 的构建：构建站返回了空列表。"

    override val serverFailNoLeavesBuildHint: String = "换个游戏版本；Leaves 只跟到它自己发过版的版本。"

    override fun serverFailNoMohistBuild(gameVersion: String): String =
        "Mohist 没有 " + gameVersion + " 的构建：构建站返回了空列表。"

    override val serverFailNoMohistBuildHint: String = "换个游戏版本；Mohist 只跟到它自己发过版的版本。"

    override fun serverFailNoSuchBuild(kindLabel: String, gameVersion: String, wanted: String, latest: String): String =
        kindLabel + " " + gameVersion + " 没有构建 " + wanted + "，最新是 " + latest + "。"

    override val serverFailNoSuchBuildHint: String =
        "构建号留空就会用最新的；想指定版本就照着构建站上的号填。"

    override val serverFailFabricInstallerList: String = "Fabric 的 installer 版本列表形状变了，解析不出来。"

    override val serverFailFabricInstallerListHint: String =
        "上游接口改了形状，换个时间再试；一直这样先装原版或 Paper 服务端。"

    override fun serverFailNeedJava(kindLabel: String): String =
        "装 " + kindLabel + " 服务端要用 Java 跑安装器，还没选 Java。"

    override val serverFailNeedJavaHint: String = "先选一个 Java，或者点「自动补 Java」。"

    override fun serverFailInstallerExit(kindLabel: String, exitCode: Int, logPath: String): String =
        kindLabel + " 服务端安装器退出码 " + exitCode + "，日志在 " + logPath

    override val serverFailInstallerExitHint: String =
        "打开那份日志看第一个报错；多半是 Java 版本不对，或者装到一半网断了。"

    override fun serverFailInstallerNoOutput(logPath: String): String =
        "安装器跑完了，但既没有 run 脚本也没有服务端 jar，日志在 " + logPath

    override val serverFailInstallerNoOutputHint: String =
        "看日志确认安装器真装完了；也可以换个加载器版本再来一次。"

    override fun serverFailDownload(step: String, reason: String): String = step + "失败：" + reason

    override val serverFailDownloadHint: String = "检查网络或换一个下载源重试；已经下好的文件会跳过。"

    override fun serverProgressPrepare(dir: String): String = "准备 " + dir

    override fun serverProgressQueryVersionMeta(id: String): String = "查询 " + id + " 的版本元数据"

    override fun serverProgressAlreadyPresent(jarName: String): String = "本机已有可用的 " + jarName + "，跳过下载"

    override fun serverProgressDownloading(name: String): String = "下载 " + name

    override fun serverProgressQueryBuilds(kindLabel: String, gameVersion: String): String =
        "查询 " + kindLabel + " " + gameVersion + " 的构建列表"

    override fun serverProgressQueryFabricLoaders(gameVersion: String): String = "查询 Fabric " + gameVersion + " 的 loader 列表"

    override val serverProgressQueryInstallerVersions: String = "查询 Fabric installer 版本"

    override fun serverProgressDownloadFabricServer(loaderVersion: String): String =
        "下载 Fabric " + loaderVersion + " 服务端"

    override fun serverProgressQueryLoaderVersions(kindLabel: String): String = "查询 " + kindLabel + " 版本列表"

    override fun serverProgressRunningInstaller(kindLabel: String, logName: String): String =
        "跑 " + kindLabel + " installer（要几分钟，日志：" + logName + "）"

    override fun serverProgressInstallerLine(summary: String): String = "安装器：" + summary

    override val serverProgressEula: String = "同意 Minecraft 最终用户许可协议"

    override val serverProgressStartScript: String = "生成双击就能开的脚本"

    override val serverProgressDone: String = "服务端已就绪"

    override fun serverNoteFabricReady(loaderVersion: String, gameVersion: String): String =
        "Fabric " + loaderVersion + " 服务端已就绪（" + gameVersion + "）。"

    override fun serverNoteInstallerScript(
        kindLabel: String,
        buildLabel: String,
        gameVersion: String,
        scriptName: String,
    ): String = kindLabel + " " + buildLabel + " 已就绪（" + gameVersion + "）；开服脚本是安装器生成的 " + scriptName + "."


    override fun guideFilteredTitle(query: String): String = "没有名字里带「" + query.trim() + "」的版本"

    override fun guideFilteredDetailInstance(total: Int): String =
        "目录里有 " + total + " 个版本，只是都被搜索词筛掉了。"

    override fun guideFilteredDetailDownload(total: Int): String =
        "清单里有 " + total + " 个版本，只是都被过滤框筛掉了。"

    override fun guideFilteredStepInstance(total: Int): String = "清空搜索框，看全部 " + total + " 个"

    override fun guideFilteredStepDownload(total: Int): String = "清空过滤框，看全部 " + total + " 个"

    // ---- 存档备份与自动备份的进度与失败话术（docs/73 H3 第六十批）----

    override val savesStageBackup: String = "备份存档"

    override val savesStageRestore: String = "还原存档"

    override val savesStageDelete: String = "删除存档"

    override fun savesWarnUnreadable(name: String, detail: String): String = name + "：读不出来（" + detail + "）"

    override fun savesFailNoFiles(dir: String): String = "这个存档目录里没有文件：" + dir

    override val savesFailNoFilesHint: String =
        "空目录打不成备份。要留就先把文件放进去，不要了就直接删掉这个目录。"

    override fun savesFailTooManyFiles(count: Int, max: Int): String =
        "这个存档有 " + count + " 个文件，超过单次备份上限 " + max + "。"

    override val savesFailTooManyFilesHint: String = "先把存档里用不上的文件清一清，再备份。"

    override fun savesFailNoBackupDir(detail: String): String = "建不出备份目录：" + detail

    override val savesFailCannotWriteHint: String = "看看这个路径能不能写，或者换一个游戏根目录。"

    override fun savesErrNoBackupFile(path: String): String = "建不出备份文件：" + path

    override fun savesFailWriteBackup(detail: String): String = "写备份文件失败：" + detail

    override val savesFailWriteBackupHint: String = "磁盘可能满了，或者备份目录被别的程序占着。"

    override fun savesFailNoBackupFile(path: String): String = "找不到这个备份文件：" + path

    override val savesFailNoBackupFileHint: String = "它可能已经被删了，或者落在别的备份目录里。"

    override fun savesFailNoSavesDir(detail: String): String = "建不出存档目录：" + detail

    override val savesFailNoWorldName: String = "不知道该还原成哪个世界名。"

    override val savesFailNoWorldNameHint: String = "备份文件名里没带名字，填一个再还原。"

    override fun savesFailBadWorldName(name: String): String = "世界名里有不能用在目录名里的字符：" + name

    override val savesFailBadWorldNameHint: String = "换成字母、数字、汉字或空格再试。"

    override fun savesFailWorldExists(name: String): String =
        "存档目录里已经有一个叫「" + name + "」的世界了。换个名字，或者先把它备份掉再覆盖。"

    override val savesFailWorldExistsHint: String =
        "这是可预期的情况，不是出错：给个新名字，或者先把旧的备份掉。"

    override val savesErrNotZip: String = "这个文件不是 zip，或者正被别的程序占着"

    override fun savesFailZipUnreadable(detail: String): String = "这个 zip 打不开：" + detail

    override val savesFailZipUnreadableHint: String = "备份文件可能没写完或者已经损坏，换一个备份试试。"

    override val savesFailZipEmpty: String = "这个 zip 是空的。"

    override val savesFailZipEmptyHint: String = "里面一个文件都没有，还原出来也是空目录。"

    override fun savesErrOldBusy(name: String): String = "旧的「" + name + "」搬不开，可能被游戏占着"

    override fun savesErrNewNotPlaced(name: String): String = "新的「" + name + "」放不进去"

    override fun savesErrNotPlaced(path: String): String = "放不进存档目录：" + path

    override fun savesFailRestore(detail: String): String = "还原失败：" + detail

    override val savesFailRestoreHint: String = "先把这个世界在游戏里关掉，再试一次。"

    override fun savesFailDeleteDirty(dir: String): String = "删不干净：" + dir + "（可能被游戏或资源管理器占着）"

    override val savesFailDeleteDirtyHint: String = "备份已经打好了，先把游戏和文件管理器关掉，再删一次。"

    override fun savesAutoBackedUp(count: Int): String = "备份了 " + count + " 个世界"

    override fun savesAutoRemoved(count: Int): String = "清理了 " + count + " 份旧备份"

    override fun savesAutoFailed(count: Int): String = count.toString() + " 个备份失败"

    override val savesAutoSummarySeparator: String = "，"

    override val savesAutoSummaryEnd: String = "。"

    override val savesAutoCancelled: String = "自动备份被取消"

    // ---- 整实例备份与还原的进度与失败话术（docs/73 H3 第六十批）----

    override val instanceStageBackup: String = "备份实例"

    override val instanceStageRestore: String = "还原实例"

    override fun instanceFailNoVersionDir(dir: String): String = "找不到这个实例的版本目录：" + dir

    override val instanceFailNoVersionDirHint: String =
        "它可能已经被删了。回列表刷新一次，确认它还在盘上再备份。"

    override fun instanceFailNoFiles(dir: String): String = "这个实例目录里一个文件都没有：" + dir

    override val instanceFailNoFilesHint: String =
        "空目录打不成备份。这个实例多半已经坏了，先看看它还能不能启动。"

    override fun instanceFailTooManyFiles(count: Int, max: Int): String =
        "这个实例有 " + count + " 个以上的文件，超过单次备份上限 " + max + "。"

    override val instanceFailTooManyFilesHint: String =
        "先把 logs/、crash-reports/ 里用不上的东西清一清，再备份。"

    override fun instanceErrNoBackupFile(path: String): String = "建不出备份文件：" + path

    override fun instanceErrUnreadable(name: String): String = "读不了 " + name + "（可能正被游戏占着）"

    override fun instanceFailWriteBackup(detail: String): String = "写备份文件失败：" + detail

    override val instanceFailWriteBackupHint: String =
        "磁盘可能满了，或者目标目录被别的程序占着。换一个位置再试。"

    override fun instanceFailNoBackupFile(path: String): String = "找不到这个备份文件：" + path

    override val instanceFailNoBackupFileHint: String = "它可能已经被删了，或者落在别的目录里。"

    override fun instanceFailNotInstance(format: String): String =
        "这个包不是实例备份（里面写的是「" + format + "」）。"

    override fun instanceFailNotInstanceHint(manifestName: String): String =
        "整实例备份的文件名一般以 .zip 结尾，里面有一份 " + manifestName + "。"

    override fun instanceFailNewerFormat(version: Int): String =
        "这个包是更新版本的启动器打的（格式 " + version + "），这份还不认识。"

    override val instanceFailNewerFormatHint: String = "换用同一个或更新版本的启动器来还原。"

    override val instanceFailZipEmpty: String = "这个包里一个文件都没有。"

    override val instanceFailZipEmptyHint: String = "里面只有元信息，还原出来是个空实例，起不了。"

    override fun instanceFailNoInstanceDir(detail: String): String = "建不出实例目录：" + detail

    override val instanceFailNoInstanceDirHint: String =
        "看看这个游戏目录能不能写，或者换一个游戏根目录。"

    override fun instanceFailRestore(detail: String): String = "还原失败：" + detail

    override val instanceFailRestoreHint: String =
        "磁盘可能满了，或者目标目录被别的程序占着。已经解了一半的目录清掉了，重试一次。"

    override fun instanceFailManifestUnreadable(detail: String): String = "包里的元信息读不懂：" + detail

    override fun instanceFailMissingManifest(manifestName: String): String =
        "这个包里没有 " + manifestName + "，不是实例备份"

    override val instanceFailManifestUnreadableHint: String =
        "包可能被改过或者没写完。重新备份一份再试。"


    override val savesEditStageWrite: String = "改世界设置"

    override val savesEditNothing: String = "没有要改的项。"

    override val savesEditNothingHint: String = "世界名、游戏模式、难度至少改一项再保存。"

    override fun savesEditBadGameType(allowed: String, got: Int): String =
        "游戏模式只能是 " + allowed + "，收到 " + got + "。"

    override fun savesEditBadDifficulty(allowed: String, got: Int): String =
        "难度只能是 " + allowed + "，收到 " + got + "。"

    override val savesEditLauncherBugHint: String = "这是启动器自己算错了，不是你填的问题。"

    override fun savesEditReadFailed(path: String): String = "读不出这个世界的 level.dat：" + path

    override val savesEditReadFailedHint: String =
        "文件可能没写完、被别的程序占着，或者根本不是存档。先去游戏里进一次这个世界，再回来改。"

    override val savesEditNoData: String = "这个 level.dat 里没有 Data 这一层，认不出是什么格式。"

    override val savesEditNoDataHint: String =
        "为了不弄坏它，启动器不会往里加东西。用游戏打开一次这个存档，它会补全。"

    override val savesEditSelfUnreadable: String = "写出来的 level.dat 自己都读不回来，已中止，盘上那份没动。"

    override val savesEditSelfUnreadableHint: String =
        "这是启动器的 bug，不是你操作的问题。请把这个世界的 level.dat 留一份反馈。"

    override fun savesEditKeepBackupFailed(detail: String): String = "先把原文件留一份失败：" + detail

    override val savesEditKeepBackupFailedHint: String =
        "原文件没动。看看这个世界的目录能不能写，或者是不是被游戏占着。"

    override fun savesEditWriteFailed(detail: String): String = "写不进 level.dat：" + detail

    override fun savesEditWriteFailedHint(backupName: String): String =
        "原文件保留在 " + backupName + "。先把游戏关掉再试。"

    override val authAdviceNetwork: String =
        "先确认这台机器能打开网页；挂了代理的话关掉或换成全局，再点一次启动。这一类不用重新登录。"

    override val authAdviceCredentialExpired: String =
        "这个账号的登录凭据失效了（改过密码，或在别处点过退出）。去「设置 → 账号」" +
            "点那一行的「重新登录」，走一遍设备码就好，不用删账号。"

    override val authAdviceLoginTimeout: String =
        "重新点一次登录，这回在浏览器里把短码输完 —— 短码只有十几分钟寿命。"

    override val authAdviceClientConfig: String =
        "问题不在账号，在应用 ID：设置里填的那个要么填错了，要么没在 Azure 里开" +
            "「允许公共客户端流」。去「设置 → 账号」重新检查，那页第一步写着申请步骤。"

    override val authAdviceNotOwned: String =
        "这个微软账号名下没有 Minecraft。要么没买过（Xbox Game Pass 到期也算），" +
            "要么游戏买在了另一个微软账号上 —— 重新登录解决不了，得换账号。"

    override val authAdviceBanned: String =
        "这个账号被微软或 Minecraft 封了，重新登录也一样。换账号，或者去申诉。"

    override val authAdviceNoXbox: String =
        "这个微软账号还没建 Xbox 档案。先去 xbox.com 用同一个账号登录一次把档案建起来，" +
            "再回来点启动。"

    override val authAdviceRegion: String =
        "你所在的国家或地区不支持 Xbox Live，这个账号登录不了 Minecraft，换账号也一样。"

    override val authAdviceMinor: String =
        "未成年账号需要家长同意。用家长账号去 account.microsoft.com/family 把它加进家庭组。"

    override val authAdviceTooFrequent: String =
        "请求太频繁了。等一分钟再点启动，别连着点 —— 反复重试只会更慢。"

    override val authAdviceUnknown: String =
        "去「设置 → 账号」重新登录一次；还不行就在那一页改用离线模式，先把游戏开起来。"

    // ---- 加载器版本预检与 RCON 通道的话术（docs/73 H3 第六十二批）----

    override val preflightFabricTitle: String = "这个游戏版本用不了 Fabric"

    override fun preflightFabricReason(minGame: String, gameVersion: String): String =
        "Fabric 的版本清单最老只到 " + minGame + "，这里是 " + gameVersion +
            "。官方源对这种请求直接回一个空清单，不是网络问题。"

    override fun preflightFabricAdvice(minGame: String): String =
        minGame + " 之前的版本请改选 Legacy Fabric —— 它是从 Fabric 分出去、专门给老版本用的那条线。"

    override val preflightLegacyTitle: String = "这个游戏版本用不了 Legacy Fabric"

    override fun preflightLegacyReason(maxGame: String, minGame: String, gameVersion: String): String =
        "Legacy Fabric 只服务 " + maxGame + " 及更老的版本，" + minGame +
            " 起归 Fabric 主线维护，它那边没有这个版本的清单。"

    override val preflightLegacyAdvice: String = "请改选 Fabric；老版本才需要 Legacy Fabric。"

    override val preflightQuiltTitle: String = "这个游戏版本用不了 Quilt"

    override fun preflightQuiltReason(minGame: String, gameVersion: String): String =
        "Quilt 的版本清单最老只到 " + minGame + "，这里是 " + gameVersion + "。它的元数据服务对没有的版本回 404。"

    override val preflightQuiltAdvice: String = "换个加载器：1.14 到 1.14.3 之间用 Fabric，再老用 Legacy Fabric。"

    override val preflightNeoForgeTitle: String = "这个游戏版本用不了 NeoForge"

    override fun preflightNeoForgeReason(minGame: String, gameVersion: String): String =
        "NeoForge 是 Forge 在 " + minGame + " 分家之后的新线，没有这个版本之前的任何发布，这里是 " + gameVersion + "。"

    override val preflightNeoForgeAdvice: String = "1.20.1 及更老请改选 Forge。"

    override val rconSettingsDisabled: String = "RCON 没开：server.properties 里 enable-rcon 还是 false。"

    override val rconSettingsNoPassword: String = "RCON 开了但没设密码，服务端不会接受任何连接。"

    override fun rconSettingsBadPort(port: Int): String = "RCON 端口 " + port + " 不是一个合法端口。"

    override fun rconConnectFailed(host: String, port: Int, reason: String): String =
        "连不上 RCON（" + host + ":" + port + "）：" + reason

    override fun rconLoginBroken(reason: String): String = "RCON 登录时连接断了：" + reason

    override val rconWrongPassword: String =
        "RCON 密码不对（服务端拒绝了登录）。去 server.properties 里核对 rcon.password。"

    override fun rconNotAuthReply(type: Int): String =
        "RCON 登录后收到的不是认证回执（type=" + type + "），这个端口可能不是 RCON。"

    override val rconNotConnected: String = "RCON 还没连上。"

    override fun rconReplyTimeout(millis: Int): String =
        "服务端 " + millis + " 毫秒没有回应。这条命令可能没被执行。"

    override fun rconCommandBroken(reason: String): String = "发命令时连接断了：" + reason

    override fun rconUnexpectedPacket(type: Int): String =
        "服务端对命令回了一个意料之外的包（type=" + type + "）。"

    override fun rconPayloadTooLarge(bytes: Int, max: Int): String =
        "这条命令太长（" + bytes + " 字节），RCON 一包最多 " + max + " 字节。"

    override fun rconBadLength(length: Int): String =
        "RCON 返回的包长度不对（" + length + "），这个地址多半不是 RCON 服务。"

    override val rconPeerClosed: String = "RCON 连接被对端关了。"

    override val rconPeerClosedHalf: String = "RCON 连接被对端关了（包读到一半就没了）。"

    override val rconPeerClosedPartial: String = "RCON 连接被对端关了（包读到一半）。"

    override val rconReasonTimeout: String = "连接超时"

    override val rconReasonNetwork: String = "网络错误"

    // ---- 设置的导出与导入（docs/73 H3 第六十三批）----

    override val settingsStageExport: String = "导出设置"
    override val settingsStageImport: String = "导入设置"

    override fun settingsPortableName(field: String): String = when (field) {
        "offlineUsername" -> "离线用户名"
        "defaultMemoryMb" -> "默认内存"
        "defaultMemoryAuto" -> "默认内存自动算"
        "defaultIsolation" -> "默认版本隔离"
        "gameLanguage" -> "游戏语言"
        "theme" -> "配色"
        "uiMode" -> "界面模式"
        "launcherLanguage" -> "界面语言"
        "reduceMotion" -> "减少动画"
        "trayEnabled" -> "关窗口收进通知区"
        "uiScalePercent" -> "界面缩放"
        "downloadSource" -> "下载源"
        "downloadConnections" -> "同时下几个文件"
        "parallelTasks" -> "同时跑几个长任务"
        "autoBackupEnabled" -> "自动备份"
        "autoBackupHours" -> "自动备份间隔"
        "autoBackupKeep" -> "自动备份保留份数"
        else -> field
    }

    override fun settingsExcludedReason(field: String): String = when (field) {
        "defaultGameRoot" -> "游戏目录是本机路径"
        "activeAccountUuid" -> "账号清单没跟着文件走"
        "microsoftClientId" -> "属于凭据"
        "curseForgeApiKey" -> "属于凭据"
        "serverBase" -> "是本机部署的服务地址"
        "lastInstanceKey" -> "是本机上次启动的实例"
        "firstRunAt" -> "是本机的首次启动时间"
        "androidGuideAt" -> "是本机的引导记录"
        "updatedAt" -> "是本机上次保存时间"
        "memoryAuto" -> "是已废弃的字段"
        else -> field
    }

    override val settingsFailEmpty: String = "这个文件是空的，里面没有设置。"
    override val settingsFailEmptyHint: String = "确认选的是导出设置时生成的那份 JSON。"
    override fun settingsFailBadJson(detail: String): String =
        "这个文件不是合法的 JSON：" + detail
    override val settingsFailBadJsonHint: String = "重新导出一份；手改过的话，先确认引号、逗号没漏。"
    override val settingsFailNotObject: String = "这个文件的顶层不是一个 JSON 对象。"
    override val settingsFailNotObjectHint: String =
        "导出设置生成的文件开头是花括号；这个可能是别的 JSON。"
    override fun settingsFailUnreadable(detail: String): String =
        "这份设置读不出来：" + detail
    override val settingsFailUnreadableHint: String =
        "里面可能有字段的类型不对（比如内存写成了文字）。重新导出一份最省事。"
    override fun settingsFailForeignFormat(format: String): String =
        "这个 JSON 不是鸭嘴兽的设置文件（format 是「" + format + "」）。"
    override fun settingsFailForeignFormatHint(expected: String): String =
        "导出设置生成的文件里 format 固定是「" + expected + "」。"
    override fun settingsFailNoDir(path: String): String =
        "建不出保存目录：" + path
    override val settingsFailNoDirHint: String = "换一个能写的位置（比如桌面），再试一次。"
    override fun settingsFailWrite(path: String, detail: String): String =
        "写不进 " + path + "：" + detail
    override val settingsFailWriteHint: String = "确认这个位置还写得进去（权限、剩余空间），再试一次。"
    override fun settingsFailMissing(path: String): String =
        "找不到这个文件：" + path
    override val settingsFailMissingHint: String = "它可能被删掉或改名了；重新导出一份最省事。"
    override fun settingsFailRead(path: String, detail: String): String =
        "读不出 " + path + "：" + detail
    override val settingsFailReadHint: String = "确认这个文件没被别的程序占着、也没加密，再试一次。"

    // ---- 微软登录的话术（docs/73 H3 第六十四批）----

    override val authClientIdMissing: String =
        "还没有填 Client ID，正版登录用不了。申请办法见「设置 → 账号」页里的说明。"
    override val authClientIdBadShape: String =
        "这不像一个应用 ID。Azure 给的是 36 位、带四个横线的形式，例如 00000000-0000-0000-0000-000000000000。"
    override val authWhatDeviceCode: String = "设备码"
    override val authWhatTokens: String = "令牌"
    override val authWhatXbl: String = "Xbox Live 令牌"
    override val authWhatXsts: String = "XSTS 令牌"
    override val authWhatMcLogin: String = "Minecraft 令牌"
    override val authWhatProfile: String = "玩家档案"
    override val authWhatEntitlements: String = "持有记录"
    override fun authParseNotJson(what: String, head: String): String =
        what + "的响应不是 JSON（前 120 个字：" + head + "）"
    override val authNoDeviceCode: String = "微软没返回 device_code，设备码流程走不下去。"
    override val authNoUserCode: String = "微软没返回 user_code，界面上没有可抄的短码。"
    override val authNoAccessToken: String = "微软没返回 access_token。"
    override val authXblNoToken: String = "Xbox Live 认证没返回 Token。"
    override val authXstsNoToken: String = "XSTS 认证没返回 Token。"
    override val authXstsNoUhs: String = "XSTS 认证没返回用户哈希（uhs），换不了 Minecraft 令牌。"
    override val authMcNoAccessToken: String = "Minecraft 登录没返回 access_token。"
    override val authProfileNoId: String = "玩家档案里没有 id。"
    override val authProfileNoName: String = "玩家档案里没有名字。"
    override val authOauthDeclined: String = "你在微软页面上拒绝了授权，登录没继续。"
    override val authOauthExpired: String = "这段短码过期了，重新点一次登录拿新的。"
    override val authOauthBadCode: String = "短码对不上，微软没认出来。重新点一次登录。"
    override val authOauthRevoked: String =
        "登录凭据已经被微软作废了（改过密码，或者在这个账号上点了退出登录），需要重新登录。"
    override val authOauthClientRejected: String =
        "这个 Client ID 不被微软接受。它要么填错了，要么没在 Azure 里开「允许公共客户端流」——" +
            "去「设置 → 账号」重新检查一遍，那页第一步写着申请步骤。"
    override val authOauthSlowDown: String = "请求太频繁了，微软要求放慢轮询。"
    override fun authOauthUnknown(code: String): String = "微软返回了没见过的错误：" + code
    override val authXstsBanned: String = "这个微软账号被封禁了（Xbox 那边下的），换账号或者去申诉。"
    override val authXstsNoXbox: String =
        "这个微软账号还没注册 Xbox 账号。先去 xbox.com 登录一次把档案建起来，再回来。"
    override val authXstsRegion: String = "你所在的国家或地区不支持 Xbox Live，这个账号登录不了 Minecraft。"
    override val authXstsChild: String =
        "未成年账号需要家长同意。用家长账号去 account.microsoft.com/family 把它加进家庭组。"
    override fun authXstsUnknown(xerr: Long): String = "Xbox 认证失败（错误码 " + xerr + "）。"
    override val authMcSuspended: String = "这个账号被 Minecraft 封禁了，换账号也没用，得去申诉。"
    override val authMc401: String = "Minecraft 不认这份 Xbox 凭据，重新登录一次试试。"
    override val authMc403: String = "Mojang 认为这次请求的来源 IP 有问题（挂代理时常见），换网络再试。"
    override val authMc429: String = "请求太频繁，等一分钟再点。"
    override val authMc503: String = "Mojang 的登录服务暂时不可用，过一会儿再试。"
    override fun authMcFailed(status: Int): String = "Minecraft 登录失败（HTTP " + status + "）。"
    override fun authDeviceCodeTimeout(seconds: Int): String =
        "等了 " + seconds + " 秒还没输完短码，重新点一次登录。"
    override fun authTokenHttpError(status: Int): String = "换令牌时微软回了 HTTP " + status + "。"
    override val authNotOwned: String =
        "这个微软账号没有 Minecraft 的持有记录。要么没买过（Xbox Game Pass 到期也算），" +
            "要么游戏买在了另一个微软账号上。"
    override fun authNetwork(reason: String): String =
        "连不上微软的服务器（" + reason + "），检查网络或代理。"
    override val authCancelled: String = "微软登录已取消"
    override fun authServerHttpError(status: Int, head: String): String =
        "微软服务器回了 HTTP " + status + "（" + head + "）。"
    override val authStageStore: String = "保存账号"
    override fun authStoreFailed(detail: String): String =
        "登录成功了，但这个账号存不下来：" + detail
    override val authStoreFailedHint: String =
        "看游戏目录能不能写、磁盘是不是满了；腾出空间再登录一次。"
    override fun accountOfflineLabel(name: String): String = "离线（" + name + "）"

    override fun accountYggdrasilLabel(name: String): String = "外置登录 · " + name

    override fun accountMicrosoftLabel(name: String): String = "正版 · " + name

    override val yggStageConfirmServer: String = "正在确认认证服务器"

    override val yggStageLogin: String = "正在登录"

    override fun yggStageLoginTo(serverName: String): String = "正在登录 " + serverName

    override val yggStageLoginDone: String = "登录成功"

    override val yggStageMounted: String = "外置登录已挂上"

    override val yggErrNotYggdrasil: String = "这条记录不是外置登录账号。"

    override val yggErrNoServer: String = "这条外置登录记录没有服务器地址，重新登录一次。"

    override fun yggErrNoArgs(root: String): String =
        "拼不出 authlib-injector 的启动参数，检查服务器地址：" + root

    override val yggErrNeedUsername: String = "要填用户名（或邮箱），不能空着。"

    override val yggErrNeedPassword: String = "要填密码，不能空着。"

    override val yggEmptyTokenLogin: String = "登录成功，但服务端没有返回 accessToken。"

    override val yggEmptyTokenRefresh: String = "续期成功，但服务端没有返回 accessToken。"

    override val yggEmptyTokenDefault: String = "服务端没有返回 accessToken。"

    override val yggErrNoRefreshToken: String = "没有可以续期的令牌，需要重新登录。"

    override val yggErrTokenExpired: String =
        "登录状态已经失效（服务端不认这枚令牌了），去「设置 → 账号」的外置登录里重新输一次密码。"

    override fun yggErrNetwork(detail: String): String =
        "连不上认证服务器（" + detail + "），检查网络或代理。"

    override val yggCancelled: String = "外置登录请求已取消"

    override fun yggErrNotJson(head: String): String =
        "认证服务器的响应不是 JSON（前 120 个字：" + head + "）。"

    override val yggErrNoProfile: String =
        "登录成功了，但这个账号在服务端没有任何游戏角色。先去服务端网站建一个角色再回来。"

    override val yggErrNeedAddress: String =
        "要填认证服务器地址，比如 https://littleskin.cn/api/yggdrasil"

    override val yggErrNeedScheme: String = "地址要以 http:// 或 https:// 开头。"

    override fun yggErrNoHost(host: String): String = "地址里看不出域名（" + host + "）。"

    override val yggActionMetadata: String = "读认证服务器信息"

    override val yggActionRefresh: String = "续期登录状态"

    override val yggActionValidate: String = "校验登录状态"

    override val yggActionInvalidate: String = "作废登录状态"

    override fun yggServerDetail(detail: String): String =
        if (detail.isBlank()) "" else "（服务端说：" + detail + "）"

    override fun yggLoginRejected(detail: String): String =
        "服务端不接受这次请求（400）" + yggServerDetail(detail) + "。多半是用户名里有非法字符。"

    override fun yggLoginAuth(detail: String): String =
        "用户名或密码不对" + yggServerDetail(detail) + "。注意有些服务端要求用邮箱而不是游戏名。"

    override val yggLoginNoService: String =
        "这个地址上没有认证服务（404）。检查地址末尾是不是漏了 /api/yggdrasil。"

    override val yggLoginTooFast: String = "请求太频繁，等一分钟再试。"

    override fun yggLoginServerError(status: Int): String =
        "认证服务器自己出错了（" + status + "），过一会儿再试。"

    override fun yggLoginOther(status: Int, detail: String): String =
        "登录失败（" + status + "）" + yggServerDetail(detail) + "。"

    override fun yggStatusAuth(action: String, status: Int, detail: String): String =
        action + "失败：服务端不认这枚令牌（" + status + "）" + yggServerDetail(detail) +
            "。令牌可能过期或被服务端作废了，回上一页重新登录一次。"

    override fun yggStatusNoService(action: String): String =
        action + "失败：这个地址上没有对应的接口（404），检查认证服务器地址。"

    override fun yggStatusTooFast(action: String): String =
        action + "失败：请求太频繁，等一分钟再试。"

    override fun yggStatusServerError(action: String, status: Int): String =
        action + "失败：认证服务器自己出错了（" + status + "）。"

    override fun yggStatusOther(action: String, status: Int, detail: String): String =
        action + "失败（" + status + "）" + yggServerDetail(detail) + "。"


    override val firstRunIdGap: String =
        "这一份包没内置应用 ID，得先在「设置 → 账号」填一个。"
    override val firstRunTitleNotOwned: String = "这个账号不能进正式版"
    override val firstRunTitleNeedSignIn: String = "先登录一个正版账号"
    override fun firstRunTitleWelcome(preview: Boolean): String =
        "欢迎使用" + if (preview) Brand.PREVIEW_NAME_ZH else Brand.NAME_ZH
    override val firstRunBodyNotOwned: String =
        "这个微软账号没有 Minecraft 的持有记录。要么没买过（Xbox Game Pass 到期也算），" +
            "要么游戏买在了另一个微软账号上。换一个买过游戏的账号登录，或者退出登录改用别的身份。"
    override fun firstRunBodyNeedSignIn(gap: String): String =
        "正式版要求用正版账号进游戏。验证只做一次：登录时启动器会向微软确认这个账号" +
            "确实拥有 Minecraft，通过之后一直记着，之后打开不会再问。" +
            "点下面的「去登录」，用微软账号登录一次。" + gap
    override fun firstRunBodyFormalPreview(gap: String): String =
        "这一版要求用正版账号进游戏。验证只做一次，之后打开不会再问。" + gap
    override val firstRunBodyShell: String =
        "这个是孵化版的开源空壳，里面什么也没有：不带下载与搜索服务地址，" +
            "版本清单、加载器、模组搜索、整合包都得先有个地址才拉得下来。" +
            "先去「设置 → 下载 → 服务地址」填一个镜像根（http:// 或 https:// 开头，" +
            "路径按 BMCLAPI 的布局），填完立刻生效、以后一直用。" +
            "没填之前，界面照旧能看、本机已有的实例照旧能改，" +
            "下载页与模组搜索是空的 —— 那不是坏了。"
    override val firstRunBodyPreview: String =
        "孵化版是开源版：源码完全公开，谁都能自己编一份发出去。包里带不带下载与搜索服务地址、" +
            "有没有内置微软应用 ID，都由编它的那个人决定。" +
            "这一份包里带着服务地址，下载、加载器、模组搜索都能用；要用正版账号，" +
            "仍得自己申请一个应用 ID（免费、大约三分钟），填进「设置 → 账号」第一张卡，" +
            "之后一直用。没填 ID 也能用离线身份进游戏，只是正版账号这条路走不通。"
    override val firstRunPrimaryStart: String = "开始使用"
    override val firstRunPrimarySignIn: String = "去登录"
    override val firstRunPrimaryOk: String = "知道了"
    override val firstRunSecondaryLater: String = "稍后去填"

    override val launchRuleMainClass: String =
        "找不到主类：classpath 不完整，或游戏的 jar/库文件缺失。"
    override val launchRuleJavaTooOld: String =
        "Java 版本太低：游戏是用更高版本编译的，请改用对应版本的 Java。"
    override val launchRuleOutOfMemory: String =
        "内存不足：请在实例设置里调大最大内存。"
    override val launchRuleModConflict: String =
        "模组冲突或缺依赖：日志里点名了模组 ID 与它缺的前置，" +
            "把缺的前置装上、或先停用最近装的那个再启动。完整清单在 crash-reports/ 里。"
    override val launchRuleBrokenMod: String =
        "模组文件损坏：mods 目录里有一个 jar 没下载完或根本不是有效 jar（常见于下载中断）。" +
            "删掉它再启动。"
    override val launchRuleLoaderLibraries: String =
        "加载器未能启动：Forge/NeoForge 的库文件可能不完整。"
    override val launchRuleNatives: String =
        "缺少原生库：natives 没有解压到 -Djava.library.path，或位数不匹配。"
    override val launchRuleJavaModules: String =
        "Java 版本不匹配：游戏运行需要的模块开放参数没生效。"
    override val launchRuleCredentials: String =
        "登录凭据无效：离线启动需要 32 位十六进制的 UUID 且 accessToken 非空（离线时这段 401 堆栈通常不影响进游戏）。"
    override val launchRuleGraphicsDriver: String =
        "图形驱动异常：显卡驱动过旧或远程桌面环境不支持 OpenGL。"
    override fun launchExitedAfterMenu(code: Int): String =
        "游戏在进入主菜单后退出（退出码 " + code + "）：通常是手动停止或正常关闭，日志里没有崩溃迹象。"
    override fun launchExitedUnknown(code: Int): String =
        "游戏以退出码 " + code + " 结束，日志里没有匹配到已知原因。"

    override val crashDescRenderingScreen: String =
        "渲染某个界面时崩了：先把光影关掉、把最近装的界面类模组（物品管理器、小地图）停用再试。"
    override val crashDescRenderingLevel: String =
        "渲染世界时崩了：多半是光影、着色器或显卡驱动，先把光影关掉再试。"
    override val crashDescRenderingEntity: String =
        "渲染某个实体时崩了：那个实体所属的模组最可疑，先把它的模型/皮肤相关模组停用。"
    override val crashDescRenderingParticle: String =
        "渲染粒子时崩了：粒子相关的模组或光影最可疑。"
    override val crashDescTickingBlockEntity: String =
        "某个方块实体在每帧更新时抛了异常：堆栈里第一个非原版类所属的模组最可疑。"
    override val crashDescTickingConnection: String =
        "处理网络包时抛了异常：通常是联机相关模组，或服务端那边的问题。"
    override val crashDescEntityNbt: String =
        "读取实体存档数据时崩了：这个实体多半来自已被删掉或降级的模组，装回那个模组，或删掉该实体再进。"
    override val crashDescServerTick: String =
        "服务端主循环抛了异常：看堆栈里第一个非原版类，通常是那个模组或它的配置。"
    override val crashDescInitializing: String =
        "游戏初始化阶段就崩了：先核对 Java 大版本对不对、前置模组齐不齐。"
    override val crashAdviceFallback: String =
        "报告里没写清直接原因。贴出去问之前，先试一步：停用最近装的那个模组。"

    override fun serverListReadFailed(file: String, reason: String): String =
        "读不了 " + file + "：" + reason
    override val serverListReadFailedHint: String =
        "确认这个文件没被杀毒软件锁住。读不了不影响玩游戏，只是这里看不到列表。"
    override fun serverListNotReadable(file: String): String =
        file + " 不是一份能读的 servers.dat。"
    override val serverListNotReadableHint: String =
        "文件可能被别的工具改坏了。删掉它，游戏下次打开会重新生成一份空的。"
    override fun serverListGameDirMissing(dir: String): String =
        "游戏目录不在：" + dir
    override val serverListGameDirMissingHint: String =
        "先在设置里选好游戏目录，再回来改多人列表。"
    override fun serverListBackupFailed(file: String, reason: String): String =
        "备份 " + file + " 失败：" + reason
    override val serverListBackupFailedHint: String =
        "备份不成功就不敢改原文件 —— 万一写坏了你的列表就没了。确认目录能写再试。"
    override fun serverListBackupMissing(file: String): String =
        "备份 " + file + " 之后没找到备份文件。"
    override val serverListBackupMissingHint: String =
        "目录可能被别的程序改动了。重试一次；还不行就先手动复制一份 servers.dat。"
    override fun serverListWriteFailed(file: String, reason: String): String =
        "写不进 " + file + "：" + reason
    override fun serverListWriteFailedHint(backup: String): String =
        "原文件已经备份成 " + backup + "。确认目录能写（存储权限、剩余空间）再试。"
    override val firstRunSecondarySkip: String = "先随便看看"
    override val a11ySearch: String = "搜索（Ctrl+F）"
    override val a11yLabelCollapse: String = "隐藏一级项文字，只留图标"
    override val a11yLabelExpand: String = "显示一级项的文字"
    override val a11yLockLocked: String = "已锁定，点一下解锁（解锁后才能删除或改设置）"
    override val a11yLockUnlocked: String = "未锁定，点一下锁上"
    override val a11yPinPinned: String = "已收藏，点一下取消收藏"
    override val a11yPinUnpinned: String = "未收藏，点一下收藏并排到最前面"
    override fun a11yRefresh(name: String): String = "刷新" + name
    override fun a11yRunningGames(count: Int): String = count.toString() + " 个游戏在运行，点一下查看"
    override fun a11yRunningTasks(count: Int): String = count.toString() + " 个任务在进行，点一下查看"
    override val a11yBrandCollapse: String = "收起名字，只留标志"
    override val a11yBrandExpand: String = "显示启动器名称"
    override val a11yVersionCollapse: String = "收起版本号"
    override val a11yVersionExpand: String = "显示版本号"
    override fun a11yIdentity(text: String, detail: String): String {
        val base = if (detail.isBlank()) text else text + "，" + detail
        return base + "，点一下打开账号设置"
    }
    override fun a11yNotice(title: String, body: String): String =
        if (body.isBlank()) title else title + "。" + body
    override fun a11yProgress(label: String): String = label + "，进行中"

    override fun modrinthSourceSearchParseFailed(reason: String): String =
        "解析 Modrinth 搜索结果失败：" + reason
    override fun modrinthSourceVersionsParseFailed(reason: String): String =
        "解析 Modrinth 版本列表失败：" + reason
    override fun modrinthSourceProjectsParseFailed(reason: String): String =
        "解析 Modrinth 项目列表失败：" + reason
    override val modrinthSourceBadResponse: String = "响应格式不对"
    override val modrinthSourceNoSlug: String = "没有给出模组标识，查不了版本"
    override val modrinthSourceNoEndpoint: String = "还没有填服务地址，查不了 Modrinth"
    override val modrinthSourceNoNetwork: String = "网络没通"
    override val modrinthSourceNetworkHint: String = "检查网络与下载源设置后重试"

    override val modInstallModsDirFailed: String = "mods 目录建不出来"
    override val modInstallModsDirHint: String = "检查游戏目录是否可写后重试"
    override val modInstallModsDirHintShort: String = "检查游戏目录是否可写"
    override fun modInstallModsDirUncreatable(dir: String): String = "建不出 mods 目录：" + dir
    override val modInstallNoFileName: String = "文件没有名字，不知道存成什么"
    override val modInstallNotJar: String = "不是 .jar 文件，模组目录只收 jar"
    override fun modInstallDownloading(position: Int, count: Int, name: String): String =
        "第 " + position + "/" + count + " 个：" + name
    override val modInstallDownloadFailed: String = "下载失败"
    override fun modInstallDownloadMissing(path: String): String =
        "下载报告说成功了，但文件不在：" + path
    override fun modInstallPlacing(name: String): String = "放进 mods 目录：" + name
    override val modStageDownload: String = "下载模组"
    override val modStageVerify: String = "校验文件"
    override val modStagePlace: String = "放进 mods 目录"

    override fun modpackVerifyHalfDone(have: String, want: String): String =
        "只下到一半（" + have + " / " + want + "），还没落到最终位置"
    override val modpackVerifyMissing: String = "文件不存在"
    override fun modpackVerifySizeMismatch(expect: String, actual: String): String =
        "大小不符（期望 " + expect + "，实际 " + actual + "）"
    override val modpackVerifyUnreadable: String = "读不了这个文件"
    override fun modpackVerifySha1Mismatch(expect: String, actual: String): String =
        "内容与清单不一致（sha1 不符：期望 " + expect + "，实际 " + actual + "）"
    override fun modpackVerifyHead(count: Int): String = "核对包内文件时有 " + count + " 个不对："
    override val modpackVerifyListSeparator: String = "、"
    override fun modpackVerifyEntry(name: String, reason: String): String = name + "（" + reason + "）"
    override fun modpackVerifyRest(count: Int): String = "等 " + count + " 个"
    override val modpackVerifyPartialTail: String = "。补这几个文件会接着没下完的那半截继续。"
    override val modpackVerifySizeUnknown: String = "大小未知"
    override val modpackVerifyBytesUnknown: String = "未知"


    // ---- 启停/改名/删除的共用句子（第八十二批）----
    override fun fileOpsMissing(path: String): String = "文件不在了：" + path

    override val fileOpsMissingHint: String = "刷新一下清单；文件可能被别的程序移走了。"

    override val fileOpsFolderNotSupported: String = "文件夹形态的包不支持直接停用（改名后游戏照样认这个目录）。"

    override fun fileOpsFolderNotSupportedHint(dirName: String): String =
        "把整个文件夹移出 " + dirName + "/ 或先压缩成 .zip。"

    override fun fileOpsTargetExists(target: String): String =
        "已经有同名文件 " + target + "，不覆盖。先把它处理掉再试。"

    override fun fileOpsTargetExistsHint(target: String): String =
        "把 " + target + " 改名或删掉，再点一次。"

    override fun fileOpsRenameFailed(from: String, to: String): String = "改名失败：" + from + " → " + to

    override fun fileOpsDeleteFailed(path: String): String = "删不掉：" + path

    override val fileOpsBusyHint: String = "文件可能被游戏占着，先退出游戏再试。"

    // ---- 已装组件清单（第八十二批）----
    override val componentKindMod: String = "Mod"

    override val componentKindResourcePack: String = "资源包"

    override val componentKindShader: String = "光影"

    override val componentKindDatapack: String = "数据包"

    override fun componentVersionLine(version: String): String = "版本 " + version

    override val componentDisabledNote: String = "停用中（不会加载）"

    override val componentFolder: String = "文件夹"

    override fun componentNoParentDir(path: String): String = "算不出上级目录：" + path

    override val componentNoParentDirHint: String = "刷新一下清单再试。"

    // ---- 服务端备份（第八十二批）----
    override fun serverBackupDirMissing(dir: String): String = "找不到这个服务端目录：" + dir

    override val serverBackupDirMissingHint: String =
        "它可能已经被挪走或删了。回列表刷新一次，确认它还在盘上再备份。"

    override fun serverBackupEmptyDir(dir: String): String = "这个服务端目录里一个文件都没有：" + dir

    override val serverBackupEmptyDirHint: String =
        "空目录打不成备份。先装一次服务端，或者确认目录填对了。"

    override fun serverBackupTooManyFiles(count: Int, max: Int): String =
        "这个目录有 " + count + " 个以上的文件，超过单次备份上限 " + max + "。"

    override val serverBackupTooManyFilesHint: String =
        "先把 logs/、crash-reports/ 里用不上的东西清一清，再备份。"

    override fun serverBackupMkdirFailed(reason: String): String = "建不出备份目录：" + reason

    override val serverBackupMkdirFailedHint: String = "看看这个路径能不能写，或者换一个服务端目录。"

    override fun serverBackupWriteFailed(reason: String): String = "写备份文件失败：" + reason

    override val serverBackupWriteFailedHint: String =
        "磁盘可能满了，或者备份目录被别的程序占着。服务端还在跑的话先停一下再备份。"

    override fun serverBackupTempFailed(path: String): String = "建不出备份文件：" + path

    override fun serverBackupSummary(files: Int, sizeMb: String, removed: Int, name: String): String {
        val tail = if (removed == 0) "" else "，清掉了 " + removed + " 份旧备份"
        return "备份了 " + files + " 个文件（" + sizeMb + " MB）" + tail + " → " + name
    }

    // ---- authlib-injector 下载与挂载（第八十二批）----
    override fun authlibNotJson(head: String): String =
        "authlib-injector 的版本信息不是 JSON（前 120 个字：" + head + "）。"

    override val authlibNoDownloadUrl: String = "authlib-injector 的版本信息里没有 download_url。"

    override fun authlibFetchFailed(reason: String): String =
        "拉不到 authlib-injector 的版本信息（官方源与 BMCLAPI 镜像都没通）：" + reason

    override val authlibAlreadyThere: String = "authlib-injector 已经在了"

    override val authlibCheckingVersion: String = "正在查 authlib-injector 的版本"

    override fun authlibVersionThere(version: String): String = "authlib-injector " + version + " 已经在了"

    override fun authlibDownloading(version: String): String =
        "正在下载 authlib-injector" + (if (version.isBlank()) "" else " " + version)

    override fun authlibDownloadPercent(percent: Int): String =
        "正在下载 authlib-injector（" + percent + "%）"

    override val authlibReady: String = "authlib-injector 准备好了"

    override fun authlibOldDeleteFailed(path: String): String =
        "旧的 authlib-injector 删不掉（可能还被别的进程占着）：" + path

    override fun authlibMkdirFailed(path: String): String = "建不了目录：" + path

    override fun authlibDownloadFailed(reason: String): String = "下载 authlib-injector 失败：" + reason

    override val authlibVerifyFailed: String =
        "authlib-injector 下载完了但校验不对（可能是网络中间层改了内容），已删掉重试一次。"

    override val authlibFetchCancelled: String = "拉版本信息已取消"

    override val authlibUnknownReason: String = "未知原因"

    // ---- Modrinth 解析失败原因（第八十二批）----
    override val modrinthSearchEmpty: String = "搜索结果是空的"

    override val modrinthSearchNotJson: String = "搜索结果不是合法 JSON（可能是接口改版或被墙的提示页）"

    override val modrinthSearchNoHits: String = "搜索结果里没有 hits 字段"

    override val modrinthVersionsEmpty: String = "版本列表是空的"

    override val modrinthVersionsNotJson: String = "版本列表不是合法 JSON"

    override val modrinthLookupEmpty: String = "反查结果是空的"

    override val modrinthLookupNotJson: String = "反查结果不是合法 JSON"

    override val modrinthProjectsEmpty: String = "项目列表是空的"

    override val modrinthProjectsNotJson: String = "项目列表不是合法 JSON"

    override fun downloadCountLabel(value: Long): String = when {
        value >= 100_000_000L -> trimCount(value / 10_000_000L / 10.0) + " 亿"
        value >= 10_000L -> trimCount(value / 1_000L / 10.0) + " 万"
        else -> value.toString()
    }

    override fun loaderQueryingVersions(): String = "查询可用 loader 版本…"

    override fun loaderFetchingProfile(brand: String, version: String): String =
        "拉取 " + brand + " " + version + " 的 profile json…"

    override fun loaderWritingJson(versionId: String): String = "写入版本 json：" + versionId

    override fun loaderLibrariesDetail(brand: String, count: Int): String =
        "下载 " + count + " 个 " + brand + " 库"

    override fun loaderLibrariesDetailFilled(brand: String, count: Int, filled: Int): String =
        "下载 " + count + " 个 " + brand + " 库（补齐 " + filled + " 个库的 sha1/体积）"

    override fun loaderLibraryProgress(version: String, done: Int, total: Int): String =
        version + " 库 " + done + "/" + total

    override fun loaderLibrariesFailed(brand: String, count: Int): String =
        count.toString() + " 个 " + brand + " 库没下下来："

    override fun loaderNoVersionForGame(brand: String, gameVersion: String): String =
        brand + " 元数据里没有可用于 " + gameVersion + " 的 loader 版本"

    // ---- 配色方案的名字与说明（第八十五批）----

    override val themeAuto: String = "跟随系统"
    override val themeNatural: String = "自然原色"
    override val themePerry: String = "特工蓝橙"
    override val themeMoss: String = "苔原绿"
    override val themeGlacier: String = "冰川蓝"

    override fun themeNoteAuto(effective: String): String = "现在用的是「" + effective + "」"

    override val themeNoteNatural: String = "深潭青底、泥土棕卡片、鸭嘴橙；夜里不刺眼"
    override val themeNotePerry: String = "灰白底、泰瑞蓝绿模块、亮橙；清爽高对比"
    override val themeNoteMoss: String = "墨绿底、苔藓灰绿卡片、嫩芽黄绿；绿得克制"
    override val themeNoteGlacier: String = "雾白底、冰蓝模块、砖红；明亮不刺眼"

    // ---- CurseForge 指纹反查（第八十五批）----

    override val curseNoKey: String = "没有填 CurseForge 的 API Key，查不了文件归属。"

    override fun curseUnreachable(reason: String): String = "连不上 CurseForge：" + reason

    override val curseReasonMissing: String = "连不上 CurseForge"

    override val curseKeyTooShort: String = "这个 Key 太短了，CurseForge 的 Key 一般有几十个字符。"

    override val curseKeyHasSpace: String = "Key 里不能有空格或换行，复制的时候多带了一段。"

    override val curseCancelled: String = "查询 CurseForge 已取消"

    override val curseForbidden: String =
        "CurseForge 拒绝了这个 API Key（403）。去「设置 → 下载」里核对一下，" +
            "或者去 CurseForge 开发者后台重新生成一个。"

    override val curseRateLimited: String = "CurseForge 限流了（429），等一会儿再导出。"

    override fun curseServerError(status: Int): String =
        "CurseForge 自己出错了（" + status + "），过一会儿再试。"

    override fun curseBadResponse(status: Int, detail: String): String =
        "CurseForge 说这次查询有问题（" + status + "）：" + detail

    // ---- 新闻拉取（第八十五批）----

    override val newsNoServiceAddress: String = "还没有填服务地址，拉不到新闻"

    override val newsGoneMessage: String = "新闻地址不在了（404）"

    override val newsGoneHint: String = "可能是上游改了接口。别的功能不受影响，过一段再看。"

    override fun newsBlockedMessage(status: Int): String = "内容站把请求挡回来了（" + status + "）"

    override val newsRetryHint: String = "过一会儿再试。"

    override fun newsServerErrorMessage(status: Int): String = "内容站自己出错了（" + status + "）"

    override val newsNotOurFaultHint: String = "这是对方的问题，过一会儿再试。"

    override fun newsUnexpectedStatusMessage(status: Int): String = "内容站返回 " + status

    override val newsIgnoreHint: String = "过一会儿再试；一直这样就先不看新闻，它不影响启动游戏。"

    // ---- 陶瓦发行版检查（第八十八批）----

    override val terracottaReleaseNotJson: String =
        "GitHub 返回的不是一个 JSON 对象，可能被中间层改过。"

    override val terracottaReleaseNoTagName: String = "GitHub 的返回里没有 tag_name。"

    override fun terracottaReleaseBadTag(tag: String): String = "GitHub 给的 tag 认不出版本号：" + tag

    override fun terracottaReleaseNoWindowsAsset(tag: String): String =
        "发行版 " + tag + " 里没有 windows-x86_64 的包，可能这次只发了一部分平台。"

    override val terracottaReleaseNoGitHub: String = "这个包没配 GitHub 地址，跳过在线检查。"

    override val terracottaReleaseCheckCancelled: String = "检查陶瓦版本已取消"

    override fun terracottaReleaseRateLimited(status: Int): String =
        "GitHub 把这个 IP 的请求限流了（" + status + "），过一会儿再试。"

    override val terracottaReleasePageGone: String = "GitHub 上找不到 Terracotta 的发布页（404）。"

    override fun terracottaReleaseUnexpectedStatus(status: Int): String = "GitHub 返回 " + status + "。"

    // ---- 模组更新检查（第八十八批）----

    override fun modUpdateReadFailed(fileName: String): String =
        "读不了 " + fileName + "：文件不在或打不开"

    override fun modUpdateReadFailedReason(fileName: String, reason: String): String =
        "读不了 " + fileName + "：" + reason

    override fun modUpdateReadingFiles(count: Int): String = "读取 " + count + " 个文件"

    override fun modUpdateLookingUp(count: Int): String = "向 Modrinth 反查 " + count + " 个文件"

    override fun modUpdateLookupParseFailed(reason: String): String = "解析反查结果失败：" + reason

    override val modUpdateUnknownReason: String = "响应格式不对"

    override fun modUpdateQueryingLatest(count: Int): String = "查询 " + count + " 个模组的最新版本"

    // ---- 账号文件（第八十八批）----

    override val accountFieldRefreshToken: String = "刷新令牌"

    override fun accountFileFormatNewer(found: Int, supported: Int): String =
        "这份账号文件的格式版本是 " + found + "，比这个程序认识的 " + supported + " 新。"

    override val accountFileFormatNewerHint: String =
        "它是被更新的版本写的。这个程序继续写会丢掉那些新字段，所以只读不写。" +
            "要用它登录没问题；要改账号请用写它的那个版本。"

    override fun accountMissingField(field: String): String = "这个账号没有 " + field + "，存不了。"

    override val accountMissingFieldHint: String =
        "重新登录一次就会补上；一直这样就到「账号」页把这一条移除再登。"

    // ---- 模组冲突检查（第九十批）----

    override fun modConflictReadFiles(count: Int): String = "读取 " + count + " 个文件"

    override fun modConflictLookupFiles(count: Int): String = "向 Modrinth 反查 " + count + " 个文件"

    override fun modConflictParseFailed(reason: String): String = "解析反查结果失败：" + reason

    override val modConflictBadResponse: String = "响应格式不对"

    override fun modConflictQueryProjects(count: Int): String = "查询 " + count + " 个项目名"

    // ---- 下载源测速（第九十批）----

    override val sourceProbeCancelled: String = "测速已取消"

    override fun sourceProbeFailed(reason: String): String = "没测成：" + reason

    override val sourceProbeUnknownReason: String = "未知原因"

    override val sourceProbeNoData: String = "连上了但没读到数据"

    override fun sourceProbeReading(bytes: String, millis: String, speed: String): String =
        bytes + " / " + millis + "（约 " + speed + "/秒）"

    override fun sourceProbeMillis(millis: Long): String = millis.toString() + " 毫秒"

    override fun sourceProbeSeconds(seconds: String): String = seconds + " 秒"

    // ---- 新闻列表解析（第九十批）----

    override val newsFeedNotJson: String = "新闻接口返回的不是预期格式，这次没能读出来。"

    override val newsFeedNoEntries: String = "新闻接口里没有 entries 这一段，这次没能读出来。"

    override fun newsFeedSkipped(count: Int): String =
        "有 " + count + " 条新闻缺标题或结构不对，已跳过。"

    override fun newsFeedTruncated(total: Int, shown: Int): String =
        "共 " + total + " 条新闻，这里只显示最近的 " + shown + " 条。"

    // ---- 模组安装流程（第八十九批）----

    override val modInstallStagePick: String = "挑选版本"

    override fun modInstallNoMatchingVersion(slug: String, target: String): String =
        "Modrinth 上 " + slug + " 没有适配 " + target + " 的版本"

    override val modInstallNoMatchingHint: String = "换一个游戏版本或加载器再试"

    override fun modInstallNoUsableFile(slug: String, count: Int): String =
        slug + " 的 " + count + " 个文件里没有能用的"

    override val modInstallNoUsableHint: String = "这个模组可能只发了开发版，换个来源或手动下载"

    override val modInstallAnyGameVersion: String = "任意游戏版本"

    // ---- 服务器白名单与管理员（第八十九批）----

    override fun serverPlayerDirUncreatable(path: String): String = "建不了目录：" + path

    override fun serverPlayerWriteCancelled(name: String): String = "写 " + name + " 时被取消"

    override val serverPlayerNameEmpty: String = "名字不能为空"

    override val serverPlayerNameTooLong: String = "Minecraft 名字最长 16 个字符"

    override val serverPlayerNameBadChars: String = "Minecraft 名字只能用字母、数字和下划线"

    override val serverPlayerLookupCancelled: String = "查 Mojang 档案已取消"

    override fun serverPlayerLookupStatus(status: Int): String =
        "Mojang 档案接口返回 " + status

    // ---- 检查更新（第八十九批）----

    override val updateStage: String = "检查更新"

    override val updateNoServiceAddress: String = "还没有填服务地址，查不了更新"

    override val updateRepoGoneMessage: String = "GitHub 上没有这个仓库的发布页（404）"

    override val updateRepoGoneHint: String =
        "看看设置里的服务地址填得对不对；自己编译的版本改过仓库地址就会这样。"

    override fun updateRateLimitedMessage(status: Int): String =
        "GitHub 把这个 IP 的请求限流了（" + status + "）"

    override val updateRateLimitedHint: String =
        "过一会儿再试。GitHub 对同一个 IP 每小时有次数上限，临时挂个代理也能绕开。"

    override fun updateUnexpectedMessage(status: Int): String = "GitHub 返回 " + status

    override val updateUnexpectedHint: String =
        "过一会儿再试；一直这样就到发布页自己看一眼有没有新版。"

    // ---- 启动前的提示（第九十一批）----

    override fun launchVersionFileMissing(path: String): String = "版本文件不存在：" + path

    override fun launchDegradeToServerArg(versionId: String): String =
        "这个版本（" + versionId + "）的版本文件里没有 --quickPlayMultiplayer，改用 --server/--port 直连。"

    override fun launchNoQuickPlayWorld(versionId: String): String =
        "这个版本（" + versionId + "）没有 --quickPlaySingleplayer，进去会停在主菜单；" +
            "想要直接进存档，得 1.20 及以后。"

    override val launchWorldOverServer: String =
        "同时选了存档和服务器，这次只进存档 —— 两个一起给游戏会无所适从。"

    // ---- 上次玩那一行（第九十一批）----

    override val lastPlayedNever: String = "还没启动过"

    override val lastPlayedJustNow: String = "刚刚玩过"

    override fun lastPlayedMinutes(minutes: Long): String = minutes.toString() + " 分钟前"

    override fun lastPlayedHours(hours: Long): String = hours.toString() + " 小时前"

    override fun lastPlayedToday(clock: String): String = "今天 " + clock

    override fun lastPlayedYesterday(clock: String): String = "昨天 " + clock

    // ---- 清理游戏垃圾（第九十一批）----

    override val junkStage: String = "清理垃圾"

    override val junkLabelLogs: String = "游戏日志"

    override val junkLabelCrashReports: String = "崩溃报告"

    override val junkLabelMixinOut: String = "Mixin 输出"

    override fun junkAllFailed(failed: Int): String = "一个文件都没删成，有 " + failed + " 个被占着。"

    override val junkAllFailedHint: String = "先把游戏关掉，再清一次。"

    // ---- 搬游戏目录（第九十一批）----

    override fun gameRootCopyNotDirectory(path: String): String = path + " 不是目录"

    override val gameRootCopySamePath: String = "源和目标是同一个目录"

    override val gameRootCopyTargetInside: String = "目标目录不能放在源目录里面"

    override fun gameRootCopyTooDeep(path: String, maxDepth: Int): String =
        path + "：目录层级超过 " + maxDepth + " 层，跳过"

    override fun gameRootCopyCannotCreateDir(path: String): String = path + "：建不了目录"

    override fun gameRootCopyFailed(path: String, reason: String): String = path + "：" + reason

    override fun gameRootCopyCancelled(path: String): String = path + "：复制被取消"

    // ---- 安装器子进程（第九十二批）----

    override val installerNoCommand: String = "没有可执行的命令"

    override val installerStartCancelled: String = "启动安装器已取消"

    override fun installerCannotCreateLog(path: String): String = "建不了安装器日志：" + path

    override fun installerTimeout(duration: String, path: String): String =
        "安装器超过 " + duration + "没跑完，已强制结束；日志在 " + path

    override fun installerTimeoutMinutes(minutes: Long): String = " " + minutes + " 分钟"

    override fun installerTimeoutSeconds(seconds: Long): String = " " + seconds + " 秒"

    // ---- 整合包配置层内容（第九十二批）----

    override val modpackContentEmpty: String = "一个文件都没有"

    override fun modpackContentDirWithJars(name: String, files: Int, jars: Int): String =
        name + " " + files + " 个文件（" + jars + " 个 jar）"

    override fun modpackContentDir(name: String, files: Int): String = name + " " + files + " 个文件"

    override fun modpackContentMoreDirs(count: Int): String = " · …还有 " + count + " 个目录"

    // ---- 认出来装不了的加载器（第九十二批）----

    override val loaderLiteLoaderTitle: String = "这个实例用的是 LiteLoader"

    override val loaderLiteLoaderReason: String =
        "LiteLoader 不换主类，而是往 Forge 的启动参数里叠一段 tweakClass，" +
            "本启动器没有对应的安装链路，所以下载页里找不到它。"

    override val loaderLiteLoaderAdvice: String =
        "要装 LiteLoader，用它自己的安装器装进游戏目录，再回实例页点「重新扫描」，" +
            "这个版本就会被列出来（不会被当成原版）。"

    override val loaderLiteLoaderSideHint: String =
        "这个实例用的是 LiteLoader，本启动器没有它的安装链路；装的时候要用它自己的安装器。"

    // ---- 资源包顺序（第九十三批）----

    override val packOrderStage: String = "写资源包顺序"

    override fun packOrderCannotWrite(path: String): String = "写不进 " + path + "：资源包顺序没保存。"

    override val packOrderCannotWriteHint: String = "游戏可能正开着，先退出游戏再试。"

    // ---- 复制版本目录（第九十三批）----

    override val instanceDupSourceIdEmpty: String = "源版本 id 不能为空"

    override val instanceDupTargetIdEmpty: String = "目标版本 id 不能为空"

    override fun instanceDupSameName(id: String): String = "源版本与目标版本不能同名：" + id

    override fun instanceDupSourceNotVersion(id: String, path: String): String =
        "源目录不是版本目录（缺少 " + id + ".json）：" + path

    override fun instanceDupTargetExists(path: String): String = "目标目录已经存在，不能覆盖：" + path

    override fun instanceDupCannotCreateDir(path: String): String = "建不出目标目录：" + path

    // ---- 复制实例（第九十三批）----

    override val instanceCopyStage: String = "复制实例"

    override fun instanceCopyMissingVersionJson(id: String): String =
        "这个实例的版本目录里没有 " + id + ".json，没法照着它复制。"

    override val instanceCopyMissingVersionJsonHint: String =
        "先回列表刷新一次；要是它本来就缺版本文件，那这个实例也启动不了，先补齐再复制。"

    override val instanceCopyFailed: String = "复制不出新目录。"

    override val instanceCopyFailedHint: String = "刷新列表看看有没有同名目录刚被建出来，再试一次。"
    // ---- 运行时清单（第九十四批）----

    override val runtimeIndexNotJson: String = "运行时索引不是 JSON 对象"

    override val runtimeManifestNotJson: String = "运行时 manifest 不是 JSON 对象"

    override val runtimeManifestNoFiles: String = "运行时 manifest 缺少 files 字段"

    override fun runtimePlanEmptyFiles(component: String): String =
        component + " 的文件清单是空的，清单结构可能变了。"

    override fun runtimeJavaMissing(path: String): String =
        "下完了，但没找到 java 可执行文件：" + path

    // ---- 资源包扫描（第九十四批）----

    override fun packSkipNotZip(name: String): String =
        "跳过 " + name + "：不是 .zip，也不是文件夹"

    override val packProblemNoShaders: String = "zip 里没有 shaders/ 目录（游戏的「光影」页面多半不认它）"

    override val packProblemNoMcmetaResourcePack: String = "zip 里没有 pack.mcmeta（游戏不认这个资源包）"

    override val packProblemNoMcmetaDatapack: String = "zip 里没有 pack.mcmeta（游戏不认这个数据包）"

    // ---- CurseForge 指纹（第九十四批）----

    override fun fingerprintReadFailed(fileName: String, reason: String): String =
        "读不了 " + fileName + "：" + reason

    override val fingerprintFileMissing: String = "文件不在或打不开"

    override fun fingerprintFileTooLarge(fileName: String, length: Long): String =
        fileName + " 太大（" + length + " 字节），算不了指纹"

    // ---- 实例扫描（第九十四批）----

    override fun scanDirMissing(path: String): String = "目录不存在：" + path

    override fun scanNotGameDir(path: String): String =
        "不是游戏目录（缺少 versions/、libraries/ 或 assets/）：" + path

    override val scanNoVersionsDir: String = "没有 versions/ 目录，也没有可用的版本"

    override fun scanSkipNoJson(id: String): String = "跳过 " + id + "：缺少 " + id + ".json"

    override fun scanSkipBadJson(id: String): String = "跳过 " + id + "：" + id + ".json 解析失败"

    // ---- 安卓游戏目录来源（第九十四批）----

    override val gameSourceOurHome: String = "鸭嘴兽自己的目录"

    override val gameSourceLegacyDotMinecraft: String = "老位置 .minecraft"

    override val gameSourceLegacyMinecraft: String = "老位置 minecraft"

    override val gameSourcePojav: String = "PojavLauncher 的目录"

    override val gameSourceCustom: String = "自定义路径"

    // ---- 写版本 json（第九十四批）----

    override val versionJsonStage: String = "写版本 json"

    override val versionJsonEmptyId: String = "版本号是空的，没法决定写到哪个目录。"

    override val versionJsonEmptyIdHint: String = "检查一下版本清单里这一项是不是缺了 id。"

    override fun versionJsonWriteFailed(path: String, reason: String): String =
        "写不进 " + path + "：" + reason

    override val versionJsonWriteFailedHint: String =
        "确认这个目录还写得进去（存储权限、剩余空间），再试一次。"

    // ---- 拉取与版本号（第九十四批）----

    override val installVersionIdEmpty: String = "版本号不能为空"

    override fun fetchAllFailed(count: Int, urls: String): String =
        "拉取失败（已尝试 " + count + " 个地址）：" + urls

    // ---- 服务端登记（第九十四批）----

    override val serverRepoStageSave: String = "登记服务端"

    override val serverEntryNoId: String = "这条服务端没有 id，登记不了。"

    override val serverEntryNoIdHint: String =
        "id 是装的时候自动生成的；刷新一下列表，重新装一次或手工改 servers.json 里那一条。"

    override val serverEntryNoDir: String = "这条服务端没有目录，登记不了。"

    override val serverEntryNoDirHint: String =
        "重新装一次就会带上目录；装好的服务端也可以手工填 servers.json 里的 directory。"

    // ---- 服务端配置写回（第九十五批）----

    override val serverPropertiesKeyEmpty: String = "键不能为空"

    override fun serverPropertiesDirUncreatable(path: String): String = "建不了目录：" + path

    override fun serverPropertiesWriteCancelled(fileName: String): String =
        "写 " + fileName + " 时被取消"

    // ---- 搬共享模组（第九十五批）----

    override val instanceModsSameDir: String = "这个实例的 mods/ 与共享 mods/ 是同一个目录，不需要搬。"

    override fun instanceModsLegacyMissing(path: String): String = "共享目录里没有 mods/：" + path

    override fun instanceModsDirUncreatable(path: String): String = "建不了实例的 mods 目录：" + path

    override fun instanceModsCancelled(name: String): String = "搬模组时被取消：" + name

    // ---- 解压原生库（第九十五批）----

    override fun nativesDirUncreatable(path: String): String = "无法创建 natives 目录：" + path

    override fun nativesJarMissing(path: String): String = "natives jar 不存在，已跳过：" + path

    override fun nativesEntryOutside(name: String): String = "跳过越界条目：" + name

    override fun nativesExtractFailed(name: String, reason: String): String =
        "解压失败：" + name + "（" + reason + "）"

    // ---- 全局搜索的命中详情（第九十六批）----

    override val searchDetailGame: String = "游戏 "

    override val searchDetailLoader: String = " · 加载器 "

    override val searchDetailGroup: String = " · 分组 "

    override val searchDetailDisabled: String = " · 已停用"

    // ---- 局域网扫描的失败说法（第九十六批）----

    override val lanUnnamedWorld: String = "未命名世界"

    override fun lanBindBusy(reason: String): String =
        "端口 4445 被占用（可能有另一个启动器正在扫局域网），关掉它再试。原始报错：" + reason

    override fun lanMulticastUnavailable(reason: String): String =
        "本机组播不可用（常见原因是防火墙拦了 UDP 4445）。原始报错：" + reason

    override fun lanListenFailed(reason: String): String = "监听失败：" + reason

    // ---- 把实例目录合并回游戏根目录（第九十六批）----

    override fun instanceMigrationNotVersionDir(path: String): String =
        "这个目录不是 versions/<id> 的形状，推不出游戏根目录：" + path

    override fun instanceMigrationDirUncreatable(path: String): String = "建不了目录：" + path

    override val instanceMigrationCannotCreateDir: String = "建不了目录"

    override val instanceMigrationCopyCancelled: String = "复制被取消"

    // ---- 下载源选项与版本类型徽标与截图清单（第九十七批）----

    override val downloadSourceAutoLabel: String = "官方源优先"

    override val downloadSourceAutoNote: String =
        "先试官方源，失败才换镜像。国内网络下通常要等到超时才换过去，慢一些但一定拿到官方原件。"

    override val downloadSourceMirrorLabel: String = "优先国内镜像"

    override val downloadSourceMirrorNote: String =
        "先试 BMCLAPI 等国内镜像，失败才回官方源。国内网络下明显快，镜像内容坏掉时靠 sha1 校验兜住。"

    override val versionTypeSnapshot: String = "测试版"

    override val versionTypeOldBeta: String = "远古 beta"

    override val versionTypeOldAlpha: String = "远古 alpha"

    override fun screenshotsDirUnreadable(reason: String): String = "读不了截图目录：" + reason

    override fun screenshotsTooMany(limit: Int): String =
        "截图超过 " + limit + " 张，只列了最新的这些。早的先在文件管理器里看一眼。"

    // ---- 模组扫描与版本解析与安装器进度与游戏目录（第九十八批）----

    override fun modScannerNotJar(fileName: String): String = "跳过 " + fileName + "：不是 .jar"

    override val modScannerUnreadableMeta: String = "读不出模组信息（jar 可能损坏，或不是模组）"

    override fun versionResolverParentMissing(parentId: String): String =
        "父版本 " + parentId + " 的 json 不存在，按不完整版本继续"

    override fun versionResolverInheritedJar(parent: String): String =
        "本版本没有 client jar，使用父版本 " + parent + " 的 jar"

    override fun versionResolverNoClientJar(versionId: String): String =
        "找不到 client jar：versions/" + versionId + "/" + versionId + ".jar"

    override fun installerRunElapsed(lines: Int, seconds: Int): String =
        "已跑 " + lines + " 行 · 已用 " + seconds + " 秒"

    override fun installerRunElapsedWithLine(lines: Int, seconds: Int, line: String): String =
        installerRunElapsed(lines, seconds) + " · " + line

    override fun gameDirVersions(count: Int): String = "存在，versions 下 " + count + " 项"

    override val gameDirAbsent: String = "不存在"

    // ---- 离线用户名与搬迁步骤与空间分析那两行（第九十九批）----

    override val usernameEmpty: String = "用户名不能为空。"

    override fun usernameLength(min: Int, max: Int, actual: Int): String =
        "用户名要 " + min + "–" + max + " 个字符，现在是 " + actual + " 个。"

    override fun usernameBadChar(bad: String): String =
        "用户名只能用英文字母、数字和下划线，「" + bad + "」不行。"

    override val relocateStagePlan: String = "检查能不能搬"

    override val relocateStageCopy: String = "搬迁数据目录"

    override val relocateStageVerify: String = "核对搬迁结果"

    override val spaceLooseFiles: String = "（散装文件）"

    override val spaceLauncherData: String = "启动器数据"
}

/** English. */
object UiStringsEnUs : UiStrings {

    override fun get(key: UiText): String = when (key) {
        UiText.ADVICE_KIND_EULA -> "EULA not accepted"
        UiText.ADVICE_KIND_PORT_IN_USE -> "Port in use"
        UiText.ADVICE_KIND_JAVA_VERSION -> "Wrong Java version"
        UiText.ADVICE_KIND_MISSING_DEPENDENCY -> "Missing dependency mod"
        UiText.ADVICE_KIND_CLIENT_MOD_ON_SERVER -> "Client-only mod"
        UiText.ADVICE_KIND_BROKEN_MOD_FILE -> "Broken mod file"
        UiText.ADVICE_KIND_LOADER_LIBRARIES -> "Incomplete loader libraries"
        UiText.ADVICE_KIND_MAIN_CLASS -> "Incomplete server jar"
        UiText.ADVICE_KIND_WORLD_VERSION -> "Incompatible world version"
        UiText.ADVICE_KIND_WORLD_CORRUPT -> "World cannot be read"
        UiText.ADVICE_KIND_PROPERTIES -> "Broken properties file"
        UiText.ADVICE_KIND_OUT_OF_MEMORY -> "Not enough memory"
        UiText.ADVICE_KIND_DISK -> "Cannot write to disk"
        UiText.ADVICE_RULE_EULA_DETAIL -> "On its first start the server asks you to accept Mojang's end user licence agreement; without that it exits on its own."
        UiText.ADVICE_RULE_PORT_IN_USE_DETAIL -> "The port the server wants is already listened on by something else, so it could not bind and exited."
        UiText.ADVICE_RULE_JAVA_VERSION_DETAIL -> "This server wants a newer (or older) Java than the one in use; the class file version does not match."
        UiText.ADVICE_RULE_MISSING_DEPENDENCY_DETAIL -> "While loading mods the loader found a missing dependency or a version mismatch; the log names the mod ID and the version it wants."
        UiText.ADVICE_RULE_CLIENT_MOD_ON_SERVER_DETAIL -> "A client-only mod (a minimap, a UI tweak, that sort of thing) ended up in mods; the server errors out as soon as it loads it."
        UiText.ADVICE_RULE_BROKEN_MOD_FILE_DETAIL -> "One jar in mods is incomplete or not a valid jar at all (a download that was cut off, usually)."
        UiText.ADVICE_RULE_LOADER_LIBRARIES_DETAIL -> "Forge / NeoForge libraries were not installed completely, so the loader cannot start on its own."
        UiText.ADVICE_RULE_MAIN_CLASS_DETAIL -> "The server jar is gone or incomplete, so Java cannot find the entry point."
        UiText.ADVICE_RULE_WORLD_VERSION_DETAIL -> "The world was written by a newer version this server does not know, so it cannot be read when running downgraded."
        UiText.ADVICE_RULE_WORLD_CORRUPT_DETAIL -> "The metadata or region files in the world folder can no longer be read; usually the last exit was abnormal or the disk wrote badly."
        UiText.ADVICE_RULE_PROPERTIES_DETAIL -> "One line in server.properties is malformed (an unescaped backslash, non-ASCII in an illegal encoding, that sort of thing), so the server crashes while reading its config."
        UiText.ADVICE_RULE_OUT_OF_MEMORY_DETAIL -> "The server used up all the memory it was given. Reporting right after start usually means too little was allocated; reporting after hours usually means a leak."
        UiText.ADVICE_RULE_DISK_DETAIL -> "Writing to disk failed: the disk is full, the folder is read-only, or antivirus locked it."
        UiText.ADVICE_RULE_EULA_ACTION -> "Open eula.txt in the folder, change eula=false to eula=true, then press Start again."
        UiText.ADVICE_RULE_PORT_IN_USE_ACTION -> "Change server-port in server.properties to another port; if the old server is still running, stop it first."
        UiText.ADVICE_RULE_JAVA_VERSION_ACTION -> "Switch to a Java of the right major version: 17 from 1.17 on, 21 from 1.20.5 on. Then press Start again."
        UiText.ADVICE_RULE_MISSING_DEPENDENCY_ACTION -> "Add the dependency named in the log to mods; when two mods want conflicting versions, keep only one of them for now."
        UiText.ADVICE_RULE_CLIENT_MOD_ON_SERVER_ACTION -> "Move that mod out of the server's mods folder — it only needs to be on the client."
        UiText.ADVICE_RULE_BROKEN_MOD_FILE_ACTION -> "Delete the one named in the log and start again; if you cannot tell which, move the mods added most recently out and try."
        UiText.ADVICE_RULE_LOADER_LIBRARIES_ACTION -> "Run the server install again (same version) and let the installer fill in libraries."
        UiText.ADVICE_RULE_MAIN_CLASS_ACTION -> "Check whether server.jar / paper.jar is still in the folder and how big it is; if it is gone, install again."
        UiText.ADVICE_RULE_WORLD_VERSION_ACTION -> "Go back to the original version and start once; or rename the world folder as a backup and let it generate a new world."
        UiText.ADVICE_RULE_WORLD_CORRUPT_ACTION -> "Copy the whole world once as a safety net, then restore the copy from your backup."
        UiText.ADVICE_RULE_PROPERTIES_ACTION -> "Revert the lines you changed most recently; if unsure, delete the file and let the server generate a fresh one."
        UiText.ADVICE_RULE_OUT_OF_MEMORY_ACTION -> "Raise the memory a bit and restart; if it only happens after hours, turn on scheduled restarts."
        UiText.ADVICE_RULE_DISK_ACTION -> "Check how much space is left on that disk; if antivirus is installed, add the server folder to its allow list."
        UiText.GUIDE_STEP_TYPE_PARTIAL -> "Or type just part of the version, such as 1.20"
        UiText.GUIDE_ACTION_CLEAR_SEARCH -> "Clear search"
        UiText.GUIDE_STEP_TYPE_DIRECTLY -> "Or type the version in yourself; it installs the same way"
        UiText.GUIDE_ACTION_CLEAR_FILTER -> "Clear filter"
        UiText.GUIDE_TITLE_NOT_SCANNED -> "This folder has not been scanned yet"
        UiText.GUIDE_DETAIL_NOT_SCANNED -> "The launcher does not know which versions are in this folder. One scan tells you — the scan only reads, it does not touch any file on disk."
        UiText.GUIDE_STEP_CONFIRM_MINECRAFT -> "Make sure the row above is .minecraft (or the game folder just above it)"
        UiText.GUIDE_STEP_CLICK_SCAN -> "Press Scan and every version it recognizes appears below"
        UiText.GUIDE_ACTION_SCAN -> "Scan this folder"
        UiText.GUIDE_TITLE_NOT_GAME_DIR -> "This folder does not look like a game folder"
        UiText.GUIDE_DETAIL_NOT_GAME_DIR -> "Something was scanned, but nothing under versions/ could be recognized. Picking the wrong folder is the usual cause."
        UiText.GUIDE_STEP_PICK_AGAIN -> "Press Choose another folder… and pick again; .minecraft is usually the right level"
        UiText.GUIDE_STEP_IMPORT_FROM_OTHER -> "Already installed through another launcher? Press Import from another launcher… and let it look"
        UiText.GUIDE_ACTION_PICK_DIR -> "Choose another folder…"
        UiText.GUIDE_TITLE_NO_VERSIONS -> "There are no versions in this folder yet"
        UiText.GUIDE_DETAIL_NO_VERSIONS -> "Every version under versions/ needs a .json of the same name; without that file it does not count as a version."
        UiText.GUIDE_STEP_CREATE_INSTANCE -> "Press New instance, pick a version to download, and a missing Java is installed for you"
        UiText.GUIDE_STEP_REINSTALL -> "Files already on disk? The version json is probably missing; just install the same version again"
        UiText.GUIDE_ACTION_CREATE -> "New instance"
        UiText.GUIDE_TITLE_LOADING -> "Fetching the version list"
        UiText.GUIDE_DETAIL_LOADING_FIRST -> "The first visit downloads a list of a few MB, usually a second or two. Once it arrives, this turns into the version list."
        UiText.GUIDE_DETAIL_LOADING -> "Once the list arrives, this turns into the version list."
        UiText.GUIDE_TITLE_LOAD_FAILED -> "The version list could not be fetched"
        UiText.GUIDE_DETAIL_LOAD_FAILED -> "When the official source is unreachable it falls back to BMCLAPI; only when both fail does this stay empty."
        UiText.GUIDE_STEP_RETRY -> "Press Fetch again to try once more"
        UiText.GUIDE_STEP_TYPE_VERSION -> "Typing a version yourself (say 1.20.1) also works; it goes through the BMCLAPI version endpoint"
        UiText.GUIDE_ACTION_RETRY -> "Fetch the version list again"
        UiText.GUIDE_TITLE_NO_ENTRIES -> "No versions in this channel"
        UiText.GUIDE_DETAIL_NO_ENTRIES -> "Only releases are listed right now. Snapshots and old versions appear here once you tick them."
        UiText.GUIDE_STEP_SWITCH_CHANNEL -> "Try another channel"
        UiText.GUIDE_STEP_TYPE_VERSION_SHORT -> "Or type the version in yourself"

        UiText.PAGE_LAUNCH -> "Launch"
        UiText.PAGE_DOWNLOAD -> "Download"
        UiText.PAGE_LINK -> "Multiplayer"
        UiText.PAGE_SETTINGS -> "Settings"
        UiText.PAGE_MORE -> "More"

        UiText.ANDROID_TAB_LAUNCH -> "Launch"
        UiText.ANDROID_TAB_INSTANCE -> "Instances"
        UiText.ANDROID_TAB_DOWNLOAD -> "Download"
        UiText.ANDROID_TAB_LINK -> "Multiplayer"
        UiText.ANDROID_TAB_HELP -> "Help"
        UiText.ANDROID_TAB_SETTINGS -> "Settings"
        UiText.ANDROID_TAB_ABOUT -> "About"

        UiText.ANDROID_SUB_VANILLA -> "Vanilla & Loaders"
        UiText.ANDROID_SUB_MODS -> "Mods"
        UiText.ANDROID_SUB_SHADERS -> "Shaders & Resource Packs"
        UiText.ANDROID_SUB_SERVER -> "Server"
        UiText.ANDROID_SUB_GENERAL -> "General"
        UiText.ANDROID_SUB_ACCOUNT -> "Account"
        UiText.ANDROID_SUB_JAVA -> "Java"
        UiText.ANDROID_SUB_DIAG -> "Diagnostics"
        UiText.ANDROID_SUB_TOOLBOX -> "Toolbox"

        UiText.SUB_VANILLA -> "Vanilla"
        UiText.SUB_MODS -> "Mods"
        UiText.SUB_MODPACK -> "Modpacks"
        UiText.SUB_DATAPACKS -> "Data Packs"
        UiText.SUB_RESOURCEPACKS -> "Resource Packs"
        UiText.SUB_SHADERS -> "Shaders"
        UiText.SUB_SERVER -> "Server"

        UiText.SUB_SETTINGS_LAUNCH -> "Launch"
        UiText.SUB_SETTINGS_ACCOUNT -> "Account"
        UiText.SUB_SETTINGS_DOWNLOAD -> "Download"
        UiText.SUB_SETTINGS_SAVES -> "Saves"
        UiText.SUB_SETTINGS_UI -> "Interface"
        UiText.SUB_SETTINGS_OTHER -> "Other"

        UiText.SUB_HELP -> "Help"
        UiText.SUB_NEWS -> "News"
        UiText.SUB_ABOUT -> "About"
        UiText.SUB_DIAG -> "Diagnostics"
        UiText.SUB_TOOLBOX -> "Toolbox"

        UiText.GROUP_MORE -> "More"

        UiText.MODE_FULL -> "Full"
        UiText.MODE_SIMPLE -> "Simple"

        UiText.SHORTCUT_CLOSE_TOP -> "Close the layer on top (version picker / version settings)"

        UiText.SHORTCUT_SEARCH -> "Search instances, mods and pages"

        UiText.GO_INSTANCE_SELECT -> "Version picker"

        UiText.LANGUAGE_TITLE -> "Language"
        UiText.LANGUAGE_NOTE ->
            "Changes only the launcher's own text, not the in-game language " +
                "(that one is under Launch and goes into the instance's options.txt). " +
                "Switching takes effect immediately — no restart, no save button."
        UiText.LANGUAGE_FOLLOW_SYSTEM -> "Follow system"

        UiText.TOOLBOX_TITLE -> "Toolbox"
        UiText.TOOLBOX_INTRO ->
            "Two jobs: clear out the log litter the game writes itself, and see which folder is eating the disk."

        UiText.TOOLBOX_JUNK_TITLE -> "Clear game junk"
        UiText.TOOLBOX_JUNK_HINT ->
            "Only logs, crash reports and Mixin output — the game rewrites all three on every launch. " +
                "Saves, mods and configs are not touched."
        UiText.TOOLBOX_JUNK_NO_INSTANCE ->
            "No versions under this game folder yet, so there is nothing to clear. Install one from Download first."
        UiText.TOOLBOX_JUNK_SCANNING -> "Counting…"
        UiText.TOOLBOX_JUNK_NOT_SCANNED -> "Not scanned yet."
        UiText.TOOLBOX_JUNK_EMPTY -> "Nothing to clear — already clean."
        UiText.TOOLBOX_JUNK_SCANNING_SHORT -> "Counting…"
        UiText.TOOLBOX_JUNK_RESCAN -> "Scan again"
        UiText.TOOLBOX_JUNK_CLEANING -> "Clearing…"
        UiText.TOOLBOX_JUNK_CLEAN -> "Clear"
        UiText.TOOLBOX_JUNK_KEEP_NOTE ->
            "The log folders stay where they are; the game keeps writing into them. " +
                "Files the game still holds open cannot be deleted — the result says exactly how many were left behind."
        UiText.TOOLBOX_JUNK_CANCELLED -> "Clearing cancelled — no file was touched."
        UiText.TOOLBOX_JUNK_TARGET_MISSING -> "Folder not present"
        UiText.TOOLBOX_JUNK_TARGET_EMPTY -> "Empty"

        UiText.TOOLBOX_SPACE_TITLE -> "Disk usage"
        UiText.TOOLBOX_SPACE_HINT ->
            "How much each item under the game root takes, biggest few only. Read-only — nothing gets deleted."
        UiText.TOOLBOX_SPACE_ANALYZING -> "Measuring…"
        UiText.TOOLBOX_SPACE_NOT_ANALYZED -> "Not measured yet."
        UiText.TOOLBOX_SPACE_EMPTY -> "Nothing to measure here. The game folder may not be set up yet."
        UiText.TOOLBOX_SPACE_ANALYZING_SHORT -> "Measuring…"
        UiText.TOOLBOX_SPACE_REANALYZE -> "Measure again"
        UiText.TOOLBOX_SPACE_FOOTNOTE ->
            "Logs and crash reports can go through Clear game junk above; anything else stops the game " +
                "from starting, so check the version details first to see what it is."

        UiText.TOOLBOX_CONFIRM_TITLE -> "Clear these?"
        UiText.TOOLBOX_CONFIRM_BODY ->
            "This deletes logs, crash-reports and .mixin.out (Mixin output). " +
                "Saves, mods and config files are left alone. " +
                "If you want the logs for troubleshooting, copy them somewhere first."
        UiText.TOOLBOX_CONFIRM_DELETE -> "Delete"
        UiText.TOOLBOX_CONFIRM_CANCEL -> "Keep them"

        UiText.TOOLBOX_PICKER_LABEL -> "Clear for which version"
        UiText.TOOLBOX_PICKER_PLACEHOLDER -> "Pick a version"
        UiText.TOOLBOX_LAYOUT_ISOLATED -> "Isolated"
        UiText.TOOLBOX_LAYOUT_SHARED -> "Shared"

        UiText.TOOLBOX_CLEAN_NOTHING -> "Nothing to clear."

        UiText.SETTINGS_SAVED -> "Saved."
        UiText.SETTINGS_LAUNCH_LANGUAGE_HINT ->
            "The in-game language, written to options.txt before the game starts, so the first world " +
                "opens in Chinese (or whatever you picked here). Changing it in-game afterwards wins. " +
                "On follow the system, this shows the code the system would produce."

        UiText.SETTINGS_TITLE -> "Settings"
        UiText.SETTINGS_NO_BACKEND -> "No backend: this page needs a settings store injected by the desktop side."
        UiText.SETTINGS_NO_STORE -> "This backend provides no settings store, so nothing here can be changed."
        UiText.SETTINGS_INTRO ->
            "Changes here go into a JSON file and survive a restart. " +
            "For one version's memory, use that version's own settings instead."
        UiText.SETTINGS_INT_MEMORY -> "Default memory must be a whole number of MB."
        UiText.SETTINGS_INT_HOURS -> "The backup interval must be a whole number of hours."
        UiText.SETTINGS_INT_KEEP -> "The number of backups to keep must be a whole number."
        UiText.SETTINGS_SAVE_FAILED -> "Could not save:"
        UiText.SETTINGS_OFFLINE_SWITCHED -> "Switched to the offline identity."
        UiText.SETTINGS_ACCOUNT_ACTIVE -> "The game will launch with this account."
        UiText.SETTINGS_FAIL_ACCOUNT -> "Could not save the account choice:"
        UiText.SETTINGS_FAIL_CLIENT_ID -> "Could not save the Client ID:"
        UiText.SETTINGS_FAIL_THEME -> "Could not save the colour scheme:"
        UiText.SETTINGS_FAIL_UI_MODE -> "Could not save the interface mode:"
        UiText.SETTINGS_FAIL_LANGUAGE -> "Could not save the interface language:"
        UiText.SETTINGS_FAIL_UI_SCALE -> "Could not save the interface scale:"
        UiText.SETTINGS_FAIL_CONNECTIONS -> "Could not save the download connection count:"
        UiText.SETTINGS_FAIL_PARALLEL -> "Could not save the long-task limit:"
        UiText.SETTINGS_FAIL_TRAY -> "Could not save the tray setting:"
        UiText.SETTINGS_TRAY_ON_NOTICE ->
            "From now on × hides the window into the notification area and the game and downloads keep running. " +
            "To quit for real, right-click the tray icon and choose Quit."
        UiText.SETTINGS_TRAY_OFF_NOTICE -> "From now on × quits straight away; the tray icon has been removed."
        UiText.SETTINGS_RESET_FILLED -> "Filled back with the defaults — click Save to apply them."
        UiText.SETTINGS_EXPORT_TITLE -> "Export settings to"
        UiText.SETTINGS_EXPORT_FAILED -> "Export failed:"
        UiText.SETTINGS_EXPORT_CANCELLED -> "Export cancelled — no file was written."
        UiText.SETTINGS_IMPORT_TITLE -> "Choose a settings file"
        UiText.SETTINGS_IMPORT_FAILED -> "Import failed:"
        UiText.SETTINGS_IMPORT_CANCELLED -> "Import cancelled — nothing was changed."
        UiText.SETTINGS_CURSE_CLEARED -> "The CurseForge key has been cleared. Exported CurseForge packs no longer resolve file ownership; every file is bundled as-is."
        UiText.SETTINGS_SERVER_BAD -> "Unrecognised address: use a full URL starting with http:// or https://, for example https://your-mirror/."
        UiText.SETTINGS_SERVER_CLEARED -> "The service address has been cleared. Downloads and search are off; the interface still opens, just without content."
        UiText.SETTINGS_FAIL_SERVER -> "Could not save the service address:"
        UiText.SETTINGS_FAIL_SOURCE -> "Could not save the download source:"
        UiText.SETTINGS_SAVE -> "Save"
        UiText.SETTINGS_RESET -> "Fill defaults"
        UiText.SETTINGS_LAUNCH_ROOT_TITLE -> "Default game folder"
        UiText.SETTINGS_LAUNCH_ROOT_HINT ->
            "The launch page and the version picker start from it, and downloads install here by default. " +
            "Leave it empty to guess the system default every time."
        UiText.SETTINGS_LAUNCH_ROOT_LABEL -> "Game folder (.minecraft)"
        UiText.SETTINGS_LAUNCH_ROOT_PLACEHOLDER -> "for example C:\\Users\\you\\.minecraft"
        UiText.SETTINGS_LAUNCH_ROOT_PICK_TITLE -> "Choose the game folder"
        UiText.SETTINGS_LAUNCH_PICK -> "Choose…"
        UiText.SETTINGS_LAUNCH_MEMORY_TITLE -> "Default memory"
        UiText.SETTINGS_LAUNCH_MEMORY_HINT ->
            "New instances start from this number, and instances marked as following the default move with it — change it once here and they all follow. " +
            "Dragging the slider elsewhere on a version card or in its settings pins that version to its own value. " +
            "The default comes from physical memory; switch it off to drag the slider yourself."
        UiText.SETTINGS_LAUNCH_MEMORY_AUTO -> "Automatic (from physical memory)"
        UiText.SETTINGS_LAUNCH_MEMORY_AUTO_HINT ->
            "Automatic takes 40% of physical memory, rounds down to 128 MB and stops 1 GB below the total. " +
            "To pin an exact number, switch the toggle off and the slider wakes up."
        UiText.SETTINGS_LAUNCH_ISOLATION_TITLE -> "Isolate new instances"
        UiText.SETTINGS_LAUNCH_ISOLATION_HINT ->
            "Applies to freshly installed versions: on means every version keeps its own mods/, saves/ and options.txt; " +
            "off means they all share the one in the game root. To exempt a single version, open its settings, go to Advanced, " +
            "turn off Follow the default, and change it there."
        UiText.SETTINGS_LAUNCH_ISOLATION_ON -> "Isolated by default"
        UiText.SETTINGS_LAUNCH_ISOLATION_ON_NOTE -> "Newly installed versions keep their own files. Existing ones are untouched — each already remembers its own value."
        UiText.SETTINGS_LAUNCH_ISOLATION_OFF_NOTE -> "Newly installed versions share the game root. Whole-pack setups, with mods/ sitting loose in the root, are easier this way."
        UiText.SETTINGS_LAUNCH_LANGUAGE_TITLE -> "Game language"
        UiText.SETTINGS_LAUNCH_LANGUAGE_FOLLOW -> "Follow the system language"
        UiText.SETTINGS_DL_SERVER_TITLE -> "Service address"
        UiText.SETTINGS_DL_SERVER_HINT -> "This build ships without a download and search service. Enter a mirror root; the version manifest, loaders and mod search are all built from it."
        UiText.SETTINGS_DL_SERVER_LABEL -> "Mirror root"
        UiText.SETTINGS_DL_SERVER_PLACEHOLDER -> "for example https://your-mirror/"
        UiText.SETTINGS_DL_SERVER_SAVE -> "Save address"
        UiText.SETTINGS_DL_SERVER_CLEAR -> "Clear"
        UiText.SETTINGS_DL_SERVER_CONVENTION ->
            "The rule: this root replaces every official host and follows the BMCLAPI layout. Given https://mirror.example.com, " +
            "the version manifest comes from /mc/game/version_manifest_v2.json and assets from /<first two chars>/<sha1>. " +
            "In other words you bring your own mirror that proxies those upstreams; leave it empty and nothing can be downloaded."
        UiText.SETTINGS_DL_SERVER_MISSING -> "Nothing is filled in yet, so the download page and mod search are empty — that is expected, not a fault."
        UiText.SETTINGS_DL_SOURCE_TITLE -> "Download source"
        UiText.SETTINGS_DL_SOURCE_HINT ->
            "Applies to every download: the game itself, mods, modpacks, Java, servers. " +
            "Takes effect at once; the next download follows the new order."
        UiText.SETTINGS_DL_PROBE_TITLE -> "Which source is faster"
        UiText.SETTINGS_DL_PROBE_HINT ->
            "Pull a small range of the version manifest from each source, on this machine, right now. " +
            "A mirror is not always fast: on one machine it went from 8 seconds to 200 ms, and in that window preferring the mirror was the slower choice. " +
            "It reads 256 KB and never downloads the game."
        UiText.SETTINGS_DL_PROBE_START -> "Start the test"
        UiText.SETTINGS_DL_PROBE_RUNNING -> "Testing…"
        UiText.SETTINGS_DL_PROBE_EPHEMERAL -> "Just measured — it disappears when you leave this page."
        UiText.SETTINGS_DL_PROBE_NO_CANDIDATE -> "This build carries no ready-made download address. Fill in the service address above first, then test."
        UiText.SETTINGS_DL_PROBE_BOTH_FAILED -> "Neither source answered. The network may be down, or the mirror may be throttling this machine right now — try again in a while."
        UiText.SETTINGS_DL_PROBE_APPLY -> "Use it"
        UiText.SETTINGS_DL_PROBE_ALREADY -> "Already selected"
        UiText.SETTINGS_DL_PROBE_FOOTNOTE ->
            "These numbers describe that one moment: a mirror throttles per IP, and different hours can differ tenfold. " +
            "To be sure, run the test again later and see whether the conclusion holds."
        UiText.SETTINGS_DL_CONN_TITLE -> "Files at once"
        UiText.SETTINGS_DL_CONN_AUTO_HINT -> "Follows the default baked into the code. To go back after tuning by hand, switch the toggle on."
        UiText.SETTINGS_DL_CONN_SCOPE ->
            "This one only covers how many files run at once. Splitting a single file is not adjustable: " +
            "mirrors here turned out to be touchy about parallel ranges, and more ranges made things slower, so that number stays fixed in the downloader."
        UiText.SETTINGS_DL_PAR_TITLE -> "Long tasks at once"
        UiText.SETTINGS_DL_PAR_SCOPE ->
            "Higher is not offered: all three jobs unpack a lot of small files, and too many at once fight over the same disk. " +
            "To install many in a row, start the next one after the previous finishes starting — you do not have to wait for it to finish."
        UiText.SETTINGS_DL_MIRROR_TITLE -> "What a mirror actually is"
        UiText.SETTINGS_DL_MIRROR_HINT ->
            "A mirror is not different content — it is another server holding the same files. The downloader checks names and sha1, " +
            "so anything that does not match is rejected and retried from the official source instead of installing a broken file."
        UiText.SETTINGS_DL_MIRROR_SHELL ->
            "The game itself, libraries and assets all go through the root filled in above. Mods and modpacks already come straight from " +
            "Modrinth / CurseForge, so this does not affect them."
        UiText.SETTINGS_DL_MIRROR_FULL ->
            "The game itself, libraries and assets all go through the source picked above. " +
            "Mods and modpacks already come straight from Modrinth / CurseForge and have no mirror, " +
            "so this does not affect them."
        UiText.SETTINGS_DL_CURSE_TITLE -> "CurseForge API key (optional)"
        UiText.SETTINGS_DL_CURSE_HINT ->
            "Only used when exporting a modpack in CurseForge format: it maps each bundled file to a project and file id " +
            "for the files list in manifest.json. Exporting works without it; that list is just empty."
        UiText.SETTINGS_DL_CURSE_LABEL -> "API key"
        UiText.SETTINGS_DL_CURSE_PLACEHOLDER -> "Paste the string the CurseForge dashboard gave you"
        UiText.SETTINGS_DL_CURSE_SAVE -> "Save key"
        UiText.SETTINGS_DL_CURSE_WHY ->
            "Why no built-in key: it would be published with the source, and the quota would be burned through at best, the whole app blocked at worst. " +
            "Apply for one for free in the CurseForge developer dashboard (Get an API key on docs.curseforge.com) and paste it once. " +
            "It lives only in the settings file on this machine — not in the installer, not in the repository."
        UiText.SETTINGS_PROBE_FASTEST -> "Fastest"
        UiText.SETTINGS_PROBE_MIRROR -> "Mirror"
        UiText.SETTINGS_PROBE_HOME -> "Home site"
        UiText.SETTINGS_PROBE_OFFICIAL -> "Official"
        UiText.SETTINGS_SAVES_TITLE -> "Back up saves automatically"
        UiText.SETTINGS_SAVES_HINT ->
            "After every clean exit, worlds that are due get zipped into platypus/saves-backup. " +
            "Changes apply once you click Save below."
        UiText.SETTINGS_SAVES_ON -> "On"
        UiText.SETTINGS_SAVES_OFF_NOTE -> "Once off, nothing is backed up automatically; manual backups (instance details, Saves and backups) are unaffected."
        UiText.SETTINGS_SAVES_INTERVAL_LABEL -> "Interval (hours)"
        UiText.SETTINGS_SAVES_KEEP_LABEL -> "Copies kept per world"
        UiText.SETTINGS_SAVES_WHEN_TITLE -> "When and what gets backed up"
        UiText.SETTINGS_SAVES_WHEN_HINT -> "These rules are deliberate, not oversights."
        UiText.SETTINGS_SAVES_WHEN_TIME -> "When"
        UiText.SETTINGS_SAVES_WHEN_TIME_NOTE -> "After a clean exit; a crash during startup never reached the world, so there is nothing to back up"
        UiText.SETTINGS_SAVES_WHEN_RULE -> "Rule"
        UiText.SETTINGS_SAVES_WHEN_RULE_NOTE -> "Measured per world against its own last backup, not once globally — a new world is backed up the first time"
        UiText.SETTINGS_SAVES_WHEN_SKIP -> "Skipped"
        UiText.SETTINGS_SAVES_WHEN_SKIP_NOTE -> "Folders with no readable level.dat, and empty ones holding no files"
        UiText.SETTINGS_SAVES_WHEN_FAIL -> "Failure"
        UiText.SETTINGS_SAVES_WHEN_FAIL_NOTE -> "A failed world affects only itself and the rest still run; its older backups are never deleted on failure"
        UiText.SETTINGS_SAVES_WHEN_RESTORE -> "Restore"
        UiText.SETTINGS_SAVES_WHEN_RESTORE_NOTE -> "You can see and restore the automatic zips under instance details, Saves and backups"
        UiText.SETTINGS_SAVES_TODO_TITLE -> "Not built yet"
        UiText.SETTINGS_SAVES_TODO_HINT -> "Nothing is shown for what is not built."
        UiText.SETTINGS_SAVES_TODO_TIMER -> "Timer"
        UiText.SETTINGS_SAVES_TODO_TIMER_NOTE -> "Only the after-exit trigger, no background timer — a closed launcher should not be touching files"
        UiText.SETTINGS_SAVES_TODO_CLOUD -> "Cloud"
        UiText.SETTINGS_SAVES_TODO_CLOUD_NOTE -> "Local platypus/saves-backup only, nothing uploaded"
        UiText.SETTINGS_SAVES_TODO_WHOLE -> "Whole folder"
        UiText.SETTINGS_SAVES_TODO_WHOLE_NOTE -> "One world, one zip; saves/ as a whole cannot be packed in one go"
        UiText.SETTINGS_UI_THEME_TITLE -> "Colour scheme"
        UiText.SETTINGS_UI_THEME_HINT ->
            "Follow system picks by your system's light or dark setting: dark gets the low-glare dark scheme, light gets the brighter blue-and-orange one. " +
            "Once you pick one by hand, that choice sticks regardless of the system. " +
            "Changes apply and are recorded at once — this page has no Save button."
        UiText.SETTINGS_UI_THEME_TITLEBAR ->
            "The window title bar follows the scheme: dark schemes get a dark bar, " +
            "light ones a light bar, and it catches up the moment you switch."
        UiText.SETTINGS_UI_MODE_TITLE -> "Interface mode"
        UiText.SETTINGS_UI_MODE_HINT ->
            "Both modes show the same things, only folded differently. Simple tucks the rarely used sub-pages into More " +
            "and leaves a few blocks out of the launch and version views; switching back restores everything, and not a byte on disk changes. " +
            "Changes apply and are recorded at once — no Save button here either."
        UiText.SETTINGS_UI_MODE_FULL_NOTE -> "Everything is laid out flat; the launch page can change directory, Java and memory; version settings keeps Advanced and Export."
        UiText.SETTINGS_UI_MODE_SIMPLE_NOTE -> "Rarely used sub-tabs fold into More; the launch page keeps only identity, version and launch; export collapses to one summary row."
        UiText.SETTINGS_UI_SCALE_TITLE -> "Interface scale"
        UiText.SETTINGS_UI_SCALE_HINT ->
            "Scales the whole launcher up or down — for text too small on a small screen or too much air on a large one. " +
            "Your system scaling is untouched; this stacks on top of it, so 100% means follow the system exactly. " +
            "Changes apply and are recorded at once — this page has no Save button."
        UiText.SETTINGS_UI_SCALE_RESET -> "Reset to 100%"
        UiText.SETTINGS_UI_SCALE_SCOPE -> "Size only, not layout: what simple mode folds away does not reappear just because things are bigger."
        UiText.SETTINGS_UI_MOTION_TITLE -> "Motion"
        UiText.SETTINGS_UI_MOTION_HINT ->
            "Motion follows the mode above: simple leaves no transitions (it doubles as the performance mode), " +
            "full keeps the short transition on page changes and pushed sub-pages. The old motion toggle is gone — " +
            "stacked on top of the mode it made no visible difference and looked broken. Changes apply at once."
        UiText.SETTINGS_UI_MOTION_SIMPLE -> "Current: simple mode — page changes and notices land immediately, with no transition."
        UiText.SETTINGS_UI_MOTION_FULL -> "Current: full mode — page changes and pushed sub-pages keep a short transition."
        UiText.SETTINGS_UI_TRAY_TITLE -> "When closing the window"
        UiText.SETTINGS_UI_TRAY_HINT ->
            "The default is that closing means closing: × ends the process, and downloads and the game go with it. " +
            "Tick this and the notification-area icon appears and × only hides the window — for people leaving downloads or the game running. " +
            "The toggle is saved at once; turning it off removes the tray icon on the spot, leaving no invisible process behind."
        UiText.SETTINGS_UI_TRAY_ON -> "Hide to the notification area"
        UiText.SETTINGS_UI_TRAY_ON_NOTE -> "On: × only hides the window. To end the process too, right-click the tray icon and choose Quit."
        UiText.SETTINGS_UI_TRAY_OFF_NOTE -> "Off: × quits outright and leaves no icon in the notification area."
        UiText.SETTINGS_UI_KEYS_TITLE -> "Keyboard"
        UiText.SETTINGS_UI_KEYS_HINT ->
            "These combinations work no matter where the focus is. The table is generated from the five top-level pages, " +
            "so adding a page adds a row instead of leaving an outdated list behind."
        UiText.SETTINGS_UI_TODO_TITLE -> "Not built yet"
        UiText.SETTINGS_UI_TODO_HINT -> "Nothing is shown as a control until it exists."
        UiText.SETTINGS_UI_TODO_FONT -> "Type size"
        UiText.SETTINGS_UI_TODO_FONT_NOTE -> "Material 3 offers five sizes; no separate text-only scaling"
        UiText.SETTINGS_UI_TODO_NAV -> "Navigation"
        UiText.SETTINGS_UI_TODO_NAV_NOTE -> "Top-level bar plus the selected page's sub-pages on the left; the sub-page selection lasts until the launcher is closed"
        UiText.SETTINGS_UI_TODO_I18N -> "Translation scope"
        UiText.SETTINGS_UI_TODO_I18N_NOTE -> "Navigation, the toolbox and this page are bilingual now; the rest of the pages are still Chinese and are being moved over page by page"
        UiText.SETTINGS_OTHER_FILE_TITLE -> "Settings file"
        UiText.SETTINGS_OTHER_FILE_HINT -> "Plain JSON, editable by hand; delete it and the defaults come back."
        UiText.SETTINGS_OTHER_NO_PATH -> "No path yet — the backend may keep settings somewhere else."
        UiText.SETTINGS_OTHER_NEVER_SAVED -> "Not saved yet in this run."
        UiText.SETTINGS_OTHER_MOVE_TITLE -> "Moving to another machine"
        UiText.SETTINGS_OTHER_MOVE_HINT ->
            "Export this settings file to carry to another machine, or bring preferences in from a JSON someone shared. " +
            "It exports what is on disk, not unsaved edits on this page; accounts, the app ID and the CurseForge key are not included."
        UiText.SETTINGS_OTHER_EXPORT -> "Export settings…"
        UiText.SETTINGS_OTHER_IMPORT -> "Import settings…"
        UiText.SETTINGS_OTHER_BUSY -> "Reading or writing a file…"
        UiText.SETTINGS_OTHER_RESET_TITLE -> "Restore defaults"
        UiText.SETTINGS_OTHER_RESET_HINT -> "Only fills the fields back in; click Save to write them to the file."
        UiText.SETTINGS_PORTABLE_TITLE -> "Portable mode"
        UiText.SETTINGS_PORTABLE_ON_HINT ->
            "This launcher writes nothing into the system user folder: settings, accounts and the instance list all live in the folder below, " +
            "so they move or disappear together with the launcher folder."
        UiText.SETTINGS_PORTABLE_DATA_DIR -> "Data folder"
        UiText.SETTINGS_PORTABLE_ON_HOWTO ->
            "To go back to the usual location, close the launcher, delete portable.txt from the launcher folder (or unset the " +
            "PLATYPUS_PORTABLE environment variable) and start it again. Whatever is already written here does not move back by itself."
        UiText.SETTINGS_PORTABLE_OFF_HINT -> "Keeps the launcher and its data in one folder, writes nothing to %APPDATA%, and travels on a USB stick."
        UiText.SETTINGS_PORTABLE_OFF_NOW -> "Portable mode is off: settings, accounts and the instance list sit in platypus/ under the game folder."

        // ---- 实例详情页（docs/73 H3 第四批）----
        UiText.DETAIL_SECTION_OVERALL -> "Overview"
        UiText.DETAIL_SECTION_LAUNCH -> "Launch & Java"
        UiText.DETAIL_SECTION_MODS -> "Mods"
        UiText.DETAIL_SECTION_PACKS -> "Resource & shader packs"
        UiText.DETAIL_SAVES_AND_BACKUPS -> "Saves & backups"
        UiText.DETAIL_SECTION_ADV -> "Advanced"
        UiText.DETAIL_SECTION_EXPORT -> "Export modpack"
        UiText.DETAIL_UNKNOWN_REASON -> "unknown reason"
        UiText.DETAIL_MERGE_FAILED -> "Could not merge:"
        UiText.DETAIL_RENAME_FAILED -> "Could not rename:"
        UiText.DETAIL_RENAME_CANCELLED -> "The rename was cancelled."
        UiText.DETAIL_MERGE_EMPTY -> "There is nothing in the instance folder to merge."
        UiText.DETAIL_DELETE_FAILED -> "Could not delete:"
        UiText.DETAIL_DELETE_CANCELLED -> "The delete was cancelled."
        UiText.DETAIL_NO_BACKEND_DELETE -> "The backend is not wired up, so the instance cannot be deleted."
        UiText.DETAIL_CHECK_FAILED -> "Check failed:"
        UiText.DETAIL_REPAIR_FAILED -> "Repair failed:"
        UiText.DETAIL_REPAIR_DONE_VERIFYING -> "Repair finished, verifying again…"
        UiText.DETAIL_NO_BACKEND_NOTE -> "The backend is not wired up, so the note cannot be edited."
        UiText.DETAIL_NOTE_UNCHANGED -> "The note is unchanged."
        UiText.DETAIL_NOTE_SAVE_FAILED -> "Could not save the note:"
        UiText.DETAIL_BACKUP_PICK_TITLE -> "Back up to"
        UiText.DETAIL_BACKUP_PACKING -> "Packing…"
        UiText.DETAIL_BACKUP_FAILED -> "Backup failed:"
        UiText.DETAIL_BACKUP_CANCELLED -> "The backup was cancelled and no complete archive was written."
        UiText.DETAIL_NO_BACKEND_LOCK -> "The backend is not wired up, so the lock cannot be changed."
        UiText.DETAIL_LOCK_SAVE_FAILED -> "Could not save the lock state:"
        UiText.DETAIL_LOCKED_ON -> "Locked: this instance can no longer be deleted by accident, and saving settings is refused."
        UiText.DETAIL_UNLOCKED -> "Unlocked."
        UiText.DETAIL_NO_BACKEND_SAVE -> "The backend is not wired up, so the instance settings cannot be changed."
        UiText.DETAIL_SAVE_FAILED -> "Could not save:"
        UiText.DETAIL_DELETE_FILE_TITLE -> "Delete this file?"
        UiText.DETAIL_DELETE_CONFIRM -> "Delete"
        UiText.DETAIL_CANCEL -> "Cancel"
        UiText.DETAIL_DELETE_INSTANCE_TITLE -> "Delete this instance?"
        UiText.DETAIL_DELETE_INSTANCE -> "Delete this instance"
        UiText.DETAIL_DELETING -> "Deleting…"
        UiText.DETAIL_DELETE -> "Delete"
        UiText.DETAIL_SAVES_TOO -> "Delete saves too (cannot be undone)"
        UiText.DETAIL_HAS_MODS -> "The folder has mods/ in it."
        UiText.DETAIL_BACK_TO_LAUNCH -> "← Back to Launch"
        UiText.DETAIL_LOCKED_BADGE -> "Locked"
        UiText.DETAIL_LOADING -> "Reading the instance folder…"
        UiText.DETAIL_RESOURCEPACK_DIR -> "Resource pack folder"
        UiText.DETAIL_RESOURCEPACKS_INSTALLED -> "Resource packs installed"
        UiText.DETAIL_SHADER_DIR -> "Shader pack folder"
        UiText.DETAIL_SHADERS_INSTALLED -> "Shader packs installed"
        UiText.DETAIL_PACKS_HINT -> "Clicking a row toggles it (the file is renamed to .zip.disabled and stays where it is). The order is set in Options → Resource Packs inside the game; the launcher cannot change it."
        UiText.DETAIL_PACK_DIR_OPENED -> "Opened the resource pack folder."
        UiText.DETAIL_OPEN_PACK_DIR -> "Open resource pack folder"
        UiText.DETAIL_SHADER_DIR_OPENED -> "Opened the shader pack folder."
        UiText.DETAIL_OPEN_SHADER_DIR -> "Open shader pack folder"
        UiText.DETAIL_GO_DOWNLOAD_SHADERS -> "Download shader packs"
        UiText.DETAIL_RESOURCEPACKS -> "Resource packs"
        UiText.DETAIL_SHADERS -> "Shader packs"
        UiText.DETAIL_MEMORY_TITLE -> "Memory & launch arguments"
        UiText.DETAIL_MEMORY_HINT -> "This number goes straight into -Xmx: Save writes it to the instance, and the Launch page shows the same number, so changing either one counts."
        UiText.DETAIL_JVM_ARGS_LABEL -> "Extra JVM arguments (one per line, e.g. -XX:+UseG1GC)"
        UiText.DETAIL_JVM_ARGS_HINT -> "Handed to java itself; it covers memory, GC, encoding and the like. Leave it empty if you are unsure."
        UiText.DETAIL_GAME_ARGS_LABEL -> "Extra game arguments (one per line, e.g. --width 1280)"
        UiText.DETAIL_GAME_ARGS_HINT -> "Handed to the game itself; these cover the window and rendering (--width / --height / --fullscreen). Putting them in the JVM box silently does nothing and the game fails to start."
        UiText.DETAIL_ISOLATION -> "Version isolation"
        UiText.DETAIL_WHERE_TITLE -> "Where this instance lives"
        UiText.DETAIL_VERSION_DIR -> "Version folder"
        UiText.DETAIL_GAME_ROOT -> "Game root"
        UiText.DETAIL_SAVES_MODS_AT -> "Saves and mods in"
        UiText.DETAIL_INSTANCE_DIR_OPENED -> "Opened the instance folder."
        UiText.DETAIL_OPEN_INSTANCE_DIR -> "Open instance folder"
        UiText.DETAIL_SAVES_DIR_OPENED -> "Opened the saves folder."
        UiText.DETAIL_OPEN_SAVES_DIR -> "Open saves folder"
        UiText.DETAIL_SHARED_DIR -> "Shared folder"
        UiText.DETAIL_SHARED_DIR_NOTE -> "libraries/ and assets/ are shared by every instance; a second copy would not fit anyway."
        UiText.DETAIL_SERVERS -> "Servers…"
        UiText.DETAIL_SCREENSHOTS -> "Screenshots…"
        UiText.DETAIL_BACKUP_INSTANCE -> "Back up the whole instance…"
        UiText.DETAIL_NOTE_TITLE -> "Note"
        UiText.DETAIL_NOTE_INPUT_LABEL -> "Note (empty it to clear)"
        UiText.DETAIL_SAVE_NOTE -> "Save note"
        UiText.DETAIL_SAVING -> "Saving…"
        UiText.DETAIL_REVERT -> "Revert"
        UiText.DETAIL_VERSION_FILES -> "Version files"
        UiText.DETAIL_VERSION_JSON -> "Version json"
        UiText.DETAIL_PRESENT -> "Present"
        UiText.DETAIL_VERSION_JSON_MISSING -> "Missing (this instance cannot start)"
        UiText.DETAIL_CLIENT_JAR_MISSING -> "Missing (launching will report a missing client jar)"
        UiText.DETAIL_INHERITS_FROM -> "Inherits from"
        UiText.DETAIL_LIBRARY_COUNT -> "Library entries"
        UiText.DETAIL_REQUIRED_JAVA -> "Java required"
        UiText.DETAIL_INTEGRITY_TITLE -> "Check file integrity"
        UiText.DETAIL_INTEGRITY_HINT -> "Compares the instance against the version manifest (parents included): client jar, asset indexes, libraries and asset objects. Local reads only, no network; missing or broken files can be repaired individually instead of downloading everything again."
        UiText.DETAIL_CHECK_SHA1 -> "Check (hash every file)"
        UiText.DETAIL_CHECK_FAST -> "Quick check (size only)"
        UiText.DETAIL_READING_MANIFEST -> "Reading the version manifest…"
        UiText.DETAIL_MANIFEST_ENTRIES -> "Manifest entries"
        UiText.DETAIL_VERDICT -> "Verdict"
        UiText.DETAIL_MISSING_FILES -> "Missing files"
        UiText.DETAIL_BROKEN_FILES -> "Mismatched files"
        UiText.DETAIL_TO_REPAIR -> "To repair"
        UiText.DETAIL_STATE_MISSING -> "Missing"
        UiText.DETAIL_STATE_BROKEN -> "Broken"
        UiText.DETAIL_SIZE_ONLY_WARNING -> "This pass only compared sizes, so a broken file of the same size slips through; use Check (hash every file) for a closer look."
        UiText.DETAIL_CLEAR_RESULT -> "Clear result"
        UiText.DETAIL_DISK_USAGE_TITLE -> "Disk usage"
        UiText.DETAIL_ATTENTION -> "Heads up"
        UiText.DETAIL_SAVE -> "Save"
        UiText.DETAIL_JAVA_CURRENT -> "Current setting"
        UiText.DETAIL_JAVA_AUTO -> "Not set; picked automatically from the version requirement at launch"
        UiText.DETAIL_JAVA_RECOMMENDED -> "Recommended"
        UiText.DETAIL_JAVA_PATH_LABEL -> "Path to the Java executable (empty = find it automatically)"
        UiText.DETAIL_JAVA_NONE_FOUND -> "No Java was found on this machine. Use Download Java on the Settings → Launch card."
        UiText.DETAIL_ISOLATION_FOLLOW -> "Follow the default in Settings"
        UiText.DETAIL_AFTER_SAVE -> "Press Save below to apply this; the next launch uses the new folder."
        UiText.DETAIL_MERGING -> "Merging…"
        UiText.DETAIL_MERGE_TO_ROOT -> "Copy to the game root"
        UiText.DETAIL_MERGE_NOTE -> "Copied, not moved: the originals stay in the instance folder so isolation can be turned back on at any time. Files with the same name are not overwritten."
        UiText.DETAIL_NONE -> "None"
        UiText.DETAIL_NOTE_CLEARED -> "The note was cleared."
        UiText.DETAIL_NOTE_SAVED -> "The note was saved."
        UiText.DETAIL_COUNTING_DIR -> "Counting the folder…"
        UiText.DETAIL_ISOLATION_ON -> "On: this instance has its own saves, mods and config"
        UiText.DETAIL_ISOLATION_OFF -> "Off: shared with the other versions in the same folder"
        UiText.DETAIL_ISOLATION_ON_HINT -> "Mods, saves and config only affect this one instance. When a modpack drops its mods/ straight into the game root, this has to be off for those mods to show up."
        UiText.DETAIL_ISOLATION_NO_TOGGLE -> "This folder is not shaped like versions/<id>, so isolation makes no difference here and there is no switch."
        UiText.DETAIL_SHARED_NOTE -> "(shared with the other versions in this folder)"
        UiText.DETAIL_REPAIRING -> "Repairing…"
        UiText.INSTANCE_BACK -> "← Back"
        UiText.INSTANCE_TITLE -> "Versions"
        UiText.INSTANCE_INTRO -> "Pick a version to take back to the launch page. Scan the versions already in the folder, or create one (download → add Java → register); scanning only reads, and only registered instances can have their memory changed."
        UiText.INSTANCE_ROOT_LABEL -> "Game folder (.minecraft)"
        UiText.INSTANCE_PICK_ROOT_TITLE -> "Choose the game folder"
        UiText.INSTANCE_PICK -> "Choose…"
        UiText.INSTANCE_SCAN -> "Scan"
        UiText.INSTANCE_FORM_CLOSE -> "Hide the form"
        UiText.INSTANCE_FORM_OPEN -> "New instance"
        UiText.INSTANCE_IMPORT -> "Import from another launcher…"
        UiText.INSTANCE_PICK_BACKUP -> "Pick an instance backup"
        UiText.INSTANCE_RESTORING -> "Restoring…"
        UiText.INSTANCE_RESTORE -> "Restore an instance…"
        UiText.INSTANCE_SEARCH_LABEL -> "Search versions (name, version, loader, folder; separate words with spaces)"
        UiText.INSTANCE_SEARCH_CLEAR -> "Clear"
        UiText.INSTANCE_GROUP_FLAT -> "One list"
        UiText.INSTANCE_GROUP_SECTIONED -> "Grouped"
        UiText.INSTANCE_GROUP_EMPTY_HINT -> "Nothing is grouped yet. The Group button on a card sorts an instance into a group, and then this list can be laid out by group."
        UiText.INSTANCE_GROUP_BATCH -> "Group several…"
        UiText.INSTANCE_REGISTER_ALL -> "Register all"
        UiText.INSTANCE_REGISTER_ALL_FILTERED -> "Register what was found"
        UiText.INSTANCE_REGISTER_ALL_HINT -> "Registering is what lets you change memory and Java, and it is what makes this entry stick."
        UiText.INSTANCE_SECTION_UNGROUPED -> "Ungrouped"
        UiText.INSTANCE_RENAME -> "Rename…"
        UiText.INSTANCE_GROUP_NO_CHANGE -> "The ticked instances are already in this group, so nothing changed."
        UiText.INSTANCE_ERR_NO_REGISTRY -> "Backend not wired up: there is no way to write the instance registry."
        UiText.INSTANCE_ERR_NO_PIN -> "Backend not wired up: there is no way to save favourites."
        UiText.INSTANCE_ERR_NO_LOCK -> "Backend not wired up: there is no way to save the lock."
        UiText.INSTANCE_ERR_NO_NOTE -> "Backend not wired up: there is no way to save notes."
        UiText.INSTANCE_ERR_NO_GROUP -> "Backend not wired up: there is no way to save groups."
        UiText.INSTANCE_ERR_NO_REMOVE -> "Backend not wired up: there is no way to remove an instance entry."
        UiText.INSTANCE_ERR_NO_RESTORE -> "Backend not wired up: restoring needs the desktop side to provide an instance store."
        UiText.INSTANCE_ERR_NO_CREATE -> "Backend not wired up: creating needs the desktop side to provide Java and an instance store."
        UiText.INSTANCE_FAIL_REGISTER -> "Could not register:"
        UiText.INSTANCE_FAIL_SAVE -> "Could not save:"
        UiText.INSTANCE_FAIL_PIN -> "Could not save the favourite:"
        UiText.INSTANCE_FAIL_LOCK -> "Could not save the lock:"
        UiText.INSTANCE_FAIL_NOTE -> "Could not save the note:"
        UiText.INSTANCE_FAIL_GROUP -> "Could not save the group:"
        UiText.INSTANCE_FAIL_REMOVE -> "Could not remove the entry:"
        UiText.INSTANCE_FAIL_RESTORE -> "Could not restore:"
        UiText.INSTANCE_FAIL_COPY -> "Could not copy:"
        UiText.INSTANCE_RESTORE_CANCELLED -> "The restore was cancelled and nothing was unpacked."
        UiText.INSTANCE_COPY_CANCELLED -> "The copy was cancelled; the part already copied is left under versions/ and you can delete it by hand."
        UiText.INSTANCE_NEED_ROOT_FOR_DELETE -> "Fill in the game folder above first, so it is clear which path would be deleted."
        UiText.INSTANCE_NEED_ROOT_FOR_CREATE -> "Fill in a game folder first, such as D:/mc-test."
        UiText.INSTANCE_NEED_VERSION -> "Fill in a version first, such as 1.20.1."
        UiText.INSTANCE_CREATE_CANCELLED -> "Cancelled; files that were already downloaded will be skipped next time."
        UiText.INSTANCE_STEP_PREPARING -> "Getting ready…"
        UiText.INSTANCE_DELETE_TITLE -> "Delete the instance files?"
        UiText.INSTANCE_DELETE_SAVES_TOO -> "Delete the saves too (cannot be undone)"
        UiText.INSTANCE_DELETE_MODS -> "The folder contains mods/."
        UiText.INSTANCE_DELETE_DELETING -> "Deleting…"
        UiText.INSTANCE_DELETE_CONFIRM -> "Delete"
        UiText.INSTANCE_CANCEL -> "Cancel"
        UiText.INSTANCE_NEW_TITLE -> "New instance"
        UiText.INSTANCE_NEW_NEED_DIR -> "Fill in the game folder above first."
        UiText.INSTANCE_NEW_NAME_LABEL -> "Instance name (blank uses the version)"
        UiText.INSTANCE_NEW_HINT -> "Downloads the vanilla client, libraries and assets, adds a Java runtime if one is needed, and registers the result as an instance. If the version is already on disk it is not downloaded again."
        UiText.INSTANCE_NEW_BUSY -> "Creating…"
        UiText.INSTANCE_NEW_CREATE -> "Create"
        UiText.INSTANCE_NEW_FOLD -> "Hide"
        UiText.INSTANCE_VERSION_LABEL -> "Version (pick a button below, or type your own)"
        UiText.INSTANCE_VERSION_LOADING -> "Reading…"
        UiText.INSTANCE_VERSION_RELOAD -> "Reload the list"
        UiText.INSTANCE_VERSION_READING -> "Reading the version list…"
        UiText.INSTANCE_VERSION_EMPTY -> "The version list is empty. You can still type a version above."
        UiText.INSTANCE_CARD_LAUNCH -> "Launch"
        UiText.INSTANCE_CARD_DETAILS -> "Details"
        UiText.INSTANCE_CARD_COPY -> "Copy…"
        UiText.INSTANCE_CARD_DELETE -> "Delete files…"
        UiText.INSTANCE_CARD_GROUP -> "Group"
        UiText.INSTANCE_CARD_REGROUP -> "Regroup"
        UiText.INSTANCE_CARD_REMOVE -> "Remove entry"
        UiText.INSTANCE_CARD_REGISTER -> "Register as instance"
        UiText.INSTANCE_CARD_ADD_NOTE -> "Add a note"
        UiText.INSTANCE_UNKNOWN_ERROR -> "Unknown error"
        UiText.INSTANCE_LOADER_VANILLA -> "Vanilla"
        UiText.INSTANCE_LOADER_OTHER -> "Other"
        UiText.INSTANCE_STEP_IDLE -> "Getting ready"
        UiText.INSTANCE_STEP_PLANNING -> "Reading the version metadata"
        UiText.INSTANCE_STEP_DOWNLOADING -> "Downloading game files"
        UiText.INSTANCE_STEP_JAVA_CHECK -> "Checking the Java runtime"
        UiText.INSTANCE_STEP_JAVA_INSTALL -> "Downloading a Java runtime"
        UiText.INSTANCE_STEP_LOADER -> "Installing the Fabric loader"
        UiText.INSTANCE_STEP_REGISTERING -> "Registering the instance"
        UiText.INSTANCE_STEP_DONE -> "Done"
        UiText.LAUNCH_ERR_NO_BACKEND -> "The desktop backend is not wired up: the launch page needs Java detection and a game runtime."
        UiText.LAUNCH_INTRO -> "Click a card to pick that version. Your identity is the column on the left — official, offline or third-party, no submenu to dig through."
        UiText.LAUNCH_MANAGE -> "Manage versions…"
        UiText.LAUNCH_ADV_EXPAND -> "Game folder and Java (click to edit)"
        UiText.LAUNCH_ADV_COLLAPSE -> "Collapse game folder and Java"
        UiText.LAUNCH_JAVA_TITLE -> "Java runtime"
        UiText.LAUNCH_JAVA_INSTALLING -> "Installing Java…"
        UiText.LAUNCH_JAVA_DETECTING -> "Detecting…"
        UiText.LAUNCH_JAVA_REDETECT -> "Detect again"
        UiText.LAUNCH_JAVA_NOT_DETECTED -> "Not detected yet."
        UiText.LAUNCH_JAVA_DETECTING_HINT -> "Looking for Java on this machine…"
        UiText.LAUNCH_FAIL_JAVA_DETECT -> "Could not detect Java:"
        UiText.LAUNCH_FAIL_JAVA_INSTALL -> "Could not install Java:"
        UiText.LAUNCH_JAVA_NONE -> "No Java found. Use “Install Java” above to fetch one now."
        UiText.LAUNCH_QUICK_SERVER_LABEL -> "Direct connect (empty = stay on the main menu)"
        UiText.LAUNCH_QUICK_SERVER_HINT -> "Fill in something like 192.168.1.10:54321 to join that world right after launch."
        UiText.LAUNCH_QUICK_SERVER_SET -> "Skips the main menu and connects straight to this address."
        UiText.LAUNCH_QUICK_SERVER_FALLBACK -> "This version's file has no --quickPlayMultiplayer (only from 1.20), so the launcher falls back to --server/--port. Same result: the main menu is skipped."
        UiText.LAUNCH_QUICK_WORLD_CLEAR -> "Not this time"
        UiText.LAUNCH_QUICK_WORLD_UNSUPPORTED -> "This version's file has no --quickPlaySingleplayer (only from 1.20), so the game stops at the main menu. The world itself is untouched."
        UiText.LAUNCH_QUICK_WORLD_WINS -> "A direct-connect address is filled in above; this launch goes to the save instead — giving the game both would leave it guessing."
        UiText.LAUNCH_LOG_FILTERED -> "Filtered log"
        UiText.LAUNCH_LOG_ALL -> "Log"
        UiText.LAUNCH_COPY -> "Copy"
        UiText.LAUNCH_EXPORT -> "Export"
        UiText.LAUNCH_OPEN_CRASH_DIR -> "Open crash report folder"
        UiText.LAUNCH_EXPORT_NO_INSTANCE -> "No instance selected, so there is nowhere to export to."
        UiText.LAUNCH_EXPORT_EMPTY -> "The log is empty, nothing to export."
        UiText.LAUNCH_FAIL_MKDIR -> "Could not create the folder:"
        UiText.LAUNCH_FAIL_EXPORT -> "Export failed:"
        UiText.LAUNCH_CRASH_NO_INSTANCE -> "No instance selected, so the crash report folder cannot be located."
        UiText.LAUNCH_FAIL_READ -> "Read failed:"
        UiText.LAUNCH_CRASH_COLLAPSE -> "Collapse"
        UiText.LAUNCH_CRASH_EXPAND -> "Show all"
        UiText.LAUNCH_CRASH_COPY_ALL -> "Copy all"
        UiText.LAUNCH_CRASH_REPORT_FULL -> "Full crash report"
        UiText.LAUNCH_OPEN_DIR -> "Open folder"
        UiText.LAUNCH_STARTING_GAME -> "Starting the game"
        UiText.LAUNCH_CURRENT_STEP -> "Current step"
        UiText.LAUNCH_PROGRESS -> "Progress"
        UiText.LAUNCH_CANCEL -> "Cancel launch"
        UiText.LAUNCH_STATUS_IDLE -> "Not started"
        UiText.LAUNCH_FAIL_LAUNCH -> "Launch failed:"
        UiText.LAUNCH_NOT_SELECTED -> "No version picked"
        UiText.LAUNCH_NOT_SELECTED_HINT -> "Click a version card on the right, or open “Manage versions…” to install one."
        UiText.LAUNCH_OFFLINE_NAME -> "Offline username"
        UiText.LAUNCH_OFFLINE_NAME_HINT -> "The launcher remembers this name when you press Launch."
        UiText.LAUNCH_BTN_RUNNING -> "This version is running"
        UiText.LAUNCH_BTN_STARTING -> "Starting…"
        UiText.LAUNCH_BTN_LAUNCH -> "Launch game"
        UiText.LAUNCH_BTN_STOP -> "Stop this version"
        UiText.LAUNCH_BTN_STARTING_WAIT -> "Starting…"
        UiText.LAUNCH_TAG_RUNNING -> "Running"
        UiText.LAUNCH_TAG_CURRENT -> "Current"
        UiText.LAUNCH_TILE_RUNNING_HINT -> "Running. “Stop game” lets it exit cleanly and save."
        UiText.LAUNCH_STOP_GAME -> "Stop game"
        UiText.LAUNCH_VERSION_SETTINGS -> "Version settings"
        UiText.LAUNCH_ID_MS_TITLE -> "Official account"
        UiText.LAUNCH_ID_MS_DETAIL -> "Signed in with a Microsoft account: the UUID and skin are official, so official servers accept it."
        UiText.LAUNCH_ID_AUTH_TITLE -> "External login"
        UiText.LAUNCH_ID_AUTH_DETAIL -> "A skin-site account (Authlib-Injector); servers like LittleSkin accept it."
        UiText.LAUNCH_ID_OFFLINE_TITLE -> "Offline mode"
        UiText.LAUNCH_ID_OFFLINE_DETAIL -> "No network, any name you like; everyone else sees the default skin."
        UiText.LAUNCH_ID_TAB_MS -> "Official"
        UiText.LAUNCH_ID_TAB_OFFLINE -> "Offline"
        UiText.LAUNCH_ID_TAB_AUTH -> "Third-party"
        UiText.LAUNCH_ID_EMPTY_AUTH -> "No external accounts yet. Add an authentication server in Settings → Account."
        UiText.LAUNCH_ID_EMPTY_MS -> "No Microsoft account has been signed in. Add one in Settings → Account."
        UiText.LAUNCH_ID_KIND_AUTH -> "External login"
        UiText.LAUNCH_ID_KIND_MS -> "Microsoft account"
        UiText.LAUNCH_ID_ADD_AUTH -> "Add external login →"
        UiText.LAUNCH_ID_MANAGE -> "Manage accounts →"
        UiText.LAUNCH_ID_PICKED -> "Selected"
        UiText.LAUNCH_ID_PICK -> "Pick this"
        UiText.LAUNCH_BLOCK_NO_SELECTION -> "No version picked yet. Click a version card on the right."
        UiText.LAUNCH_STAGE_VERIFY_MS -> "Verifying the official account"
        UiText.LAUNCH_STAGE_VERIFY_AUTH -> "Verifying the external account"
        UiText.LAUNCH_STAGE_PREPARE_AUTH -> "Preparing the external login"
        UiText.LAUNCH_STAGE_STARTED -> "Started"
        UiText.LAUNCH_STAGE_STOPPING -> "Stopping"
        UiText.LAUNCH_STAGE_CANCELLING -> "Cancelling"
        UiText.LAUNCH_FAIL_AUTH_MS -> "Official account check failed:"
        UiText.LAUNCH_FAIL_AUTH_EXTERNAL -> "External login check failed:"
        UiText.LAUNCH_FAIL_AUTH_SETUP -> "Could not prepare the external login:"
        UiText.LAUNCH_AUTH_SETUP_RETRY -> "Sign in again in Settings → Account."
        UiText.LAUNCH_BACKUP_FAILED -> "Automatic backup could not run"
        UiText.LAUNCH_BACKUP_DONE -> "Saves backed up automatically"
        UiText.LAUNCH_TITLE_VERSION -> "Versions"
        UiText.LAUNCH_EMPTY_ROOT_HEAD -> "No versions found in this folder. Use “Manage versions…” at the top right to download one, or point the folder somewhere else —"
        UiText.LAUNCH_EMPTY_ROOT_IN_PLACE -> "the folder can be changed in “Game folder and Java” below."
        UiText.LAUNCH_EMPTY_ROOT_ELSEWHERE -> "the folder can be changed in Settings → Launch → Game folder."
        UiText.LAUNCH_JAVA_MANAGED -> "Managed by the launcher"
        UiText.HELP_INTRO -> "Every chapter only says where to click. For why it is built this way, read the comments in the source — those are written for people changing the code."

        // ---- 联机页（docs/73 H3 第八批）----
        UiText.LINK_INTRO ->
            "You do not need this page on the same LAN — the game’s own “Open to LAN” is enough there. " +
                "This page is for playing together across networks, and for the servers you run yourself."
        UiText.LINK_TAB_LOCAL -> "LAN"
        UiText.LINK_TAB_SERVER -> "Servers"
        UiText.LINK_CROSS_TITLE -> "Across networks (public IP + port forwarding)"
        UiText.LINK_CROSS_BADGE -> "Nothing to install"
        UiText.LINK_CROSS_INTRO ->
            "Two routes that need no Terracotta: if the other side has a public IPv6, just send them “[IPv6]:port”; " +
                "with only a public IPv4 you first map that port to this machine on your router, then send “public IP:port”. " +
                "Both start with “Open to LAN” in the game, using the port the chat line prints."
        UiText.LINK_PORT_LABEL -> "Port"
        UiText.LINK_PORT_RELOAD -> "Scan adapters again"
        UiText.LINK_PORT_NOTE -> "The number the chat line shows after “Open to LAN” in the game."
        UiText.LINK_PORT_INVALID -> "The port must be a number from 1 to 65535."
        UiText.LINK_NO_PUBLIC_ADDR ->
            "No public address could be read on this machine: no public IPv6, and no public IPv4 on any adapter " +
                "(home broadband is usually like that, with only a 192.168.x.x here). " +
                "Get the LAN route working first; use Terracotta above for anything across networks."
        UiText.LINK_IPV6_HINT -> "Public IPv6 · if the other side has IPv6 too, send the address below and they are in, with no router changes."
        UiText.LINK_IPV6_ADDR -> "Public IPv6 address"
        UiText.LINK_IPV4_ADDR -> "Public IPv4 address"
        UiText.LINK_DIRECT_ADDR -> "Direct address"
        UiText.LINK_LAN_FALLBACK_HOST -> "this machine’s address on the LAN"
        UiText.LINK_CARRIER_NAT ->
            "Carrier-grade NAT detected (100.64.x.x): forwarding the port on the router still will not line up with the internet. " +
                "Ask your provider for a public IP, or use Terracotta above."
        UiText.LINK_PROGRAM_TITLE -> "Launch another client"
        UiText.LINK_PROGRAM_BADGE -> "Starts a program"
        UiText.LINK_PROGRAM_INTRO ->
            "This card is for “I have another client at hand and want to start it alongside this one”. " +
                "It only does the direct part: remember that exe, start it in one click."
        UiText.LINK_PROGRAM_LABEL -> "Program path (.exe)"
        UiText.LINK_PROGRAM_PICK -> "Pick the program to launch"
        UiText.LINK_PROGRAM_RESET -> "Reset"
        UiText.LINK_PROGRAM_NO_BACKEND -> "The backend is not wired up, so no external program can be started."
        UiText.LINK_PROGRAM_NOT_FILE -> "There is no file at this path; pick one with “Choose…” first."
        UiText.LINK_PROGRAM_STARTING -> "Starting…"
        UiText.LINK_PROGRAM_START -> "Start this program"
        UiText.LINK_PROGRAM_CANCELLED -> "The start was cancelled."
        UiText.LINK_MANUAL_TITLE -> "Type an address"
        UiText.LINK_MANUAL_INTRO ->
            "If the other side gave you an address (say xxx.xxx:25565 in a group chat), just type it: " +
                "“Join now” starts the game with the official direct-connect arguments and skips the main menu."
        UiText.LINK_ADDR_LABEL -> "Address (e.g. mc.example.com:25565)"
        UiText.LINK_ADDR_INVALID -> "That address makes no sense; type an IP, or IP:port."
        UiText.LINK_ADDR_RESOLVE -> "Parse and copy"
        UiText.LINK_ADDR_PLAY -> "Join now"
        UiText.LINK_QUICKPLAY_TITLE -> "How “Join now” works"
        UiText.LINK_QUICKPLAY_INTRO ->
            "It uses the game’s own --quickPlayMultiplayer (1.20 and later) or the older --server / --port — all official arguments. " +
                "No protocol stack of our own: connecting around the game loses skins and sessions, and breaks with most mods."
        UiText.LINK_SERVER_NO_BACKEND -> "The backend is not wired up, so the server list cannot be read."
        UiText.LINK_SERVER_READ_FAILED -> "Could not read the server list:"
        UiText.LINK_MY_SERVERS -> "Servers I run"
        UiText.LINK_MY_SERVERS_NOTE -> "This page only starts and stops them; Download → Server installs them."
        UiText.LINK_SERVER_EMPTY -> "No server registered yet. Install one under Download → Server."
        UiText.LINK_REFRESH_LIST -> "Refresh list"
        UiText.LINK_CONSOLE -> "Console"
        UiText.LINK_RUNNING -> "Running"
        UiText.LINK_STOPPED -> "Stopped"
        UiText.LINK_CONSOLE_EMPTY -> "Just started, nothing printed yet."
        UiText.LINK_COMMAND_LABEL -> "Command (for example list, or a player name for op)"
        UiText.LINK_SEND -> "Send"
        UiText.LINK_JOIN_OTHERS -> "Join someone else’s server"
        UiText.LINK_JOIN_OTHERS_NOTE -> "Type the address they gave you. “Join now” starts the game with the official arguments."
        UiText.LINK_STARTBAT_TITLE -> "A server you start from start.bat will not show up above"
        UiText.LINK_STARTBAT_NOTE ->
            "Only processes started by this launcher are listed: commands go straight into their standard input and their output can be read. " +
                "Taking over a server you started from a script needs RCON — that is not built yet."
        UiText.LINK_FORGET_NO_BACKEND -> "The backend is not wired up, so the entry cannot be removed."
        UiText.LINK_FORGET_FAILED -> "Could not remove it from the list:"
        UiText.LINK_START_SERVER -> "Start"
        UiText.LINK_STOP_SERVER -> "Stop"
        UiText.LINK_CONFIG -> "Settings"
        UiText.LINK_DIR -> "Folder"
        UiText.LINK_FROM_LIST -> "Remove from list"
        UiText.LINK_PLAYERS -> "Players online"
        UiText.LINK_CHECK_ONLINE -> "Who is online"
        UiText.LINK_REFRESH -> "Refresh"
        UiText.LINK_NOBODY_ONLINE -> "Nobody is online right now."
        UiText.LINK_KICK -> "Kick"
        UiText.LINK_KICK_NOTE -> "Only a server you run yourself can do this. Terracotta rooms have no member list, and other people’s servers will not give you that permission."
        UiText.LINK_PLAYERS_EMPTY_REPLY -> "The server sent no reply, so nothing came back. Try again in a second."
        UiText.LINK_PLAYERS_STDIN -> "This went in over standard input, so there is no reply — check the console below for the output of list."
        UiText.LINK_PLAYERS_NOT_RUNNING -> "The server is no longer running."
        UiText.LINK_LAN_ADDR -> "LAN address"
        UiText.LINK_IPV6_ROW -> "Public IPv6; anyone with IPv6 can connect straight away"
        UiText.LINK_IPV4_ROW -> "Public IPv4; others can only connect after the port is mapped"
        UiText.LINK_COPY_ADDR -> "Copy address"
        UiText.DETAIL_DATAPACKS -> "Datapacks"

        // ---- 已装模组（docs/73 H3 第九批）----
        UiText.MOD_SCANNING -> "Scanning the mods folder…"
        UiText.MOD_NOT_SCANNED_YET -> "The mods folder has not been read yet."
        UiText.MOD_NO_MODS_DIR -> "There is no mods/ yet; it appears with the first mod you install."
        UiText.MOD_UPDATE_CHECKING -> "Checking…"
        UiText.MOD_CHECK_UPDATES -> "Check for updates"
        UiText.MOD_EXIT_PICK -> "Leave multi-select"
        UiText.MOD_PICK_UPDATES -> "Update several"
        UiText.MOD_PICK_ALL -> "Select all updatable"
        UiText.MOD_UNPICK_ALL -> "Clear selection"
        UiText.MOD_UPDATING -> "Updating…"
        UiText.MOD_CONFLICT_CHECKING -> "Checking conflicts…"
        UiText.MOD_CHECK_CONFLICTS -> "Check conflicts"
        UiText.MOD_GO_DOWNLOAD -> "Get mods"
        UiText.MOD_RESCAN -> "Scan again"
        UiText.MOD_UPDATE_FAILED -> "Update check failed:"
        UiText.MOD_CONFLICT_FAILED -> "Conflict check failed:"
        UiText.MOD_NOTHING_PICKED -> "No updatable mod is selected."
        UiText.MOD_BATCH_FAILED -> "Batch update failed:"
        UiText.MOD_BATCH_LIST_FAILED -> "These were not updated:"
        UiText.MOD_EMPTY_HINT -> "This instance has no mods yet. Get one from Download → Mods, or press Scan again above."
        UiText.MOD_ALL_DISABLED_HINT -> "Every mod in this instance is disabled. Click an entry in the group above, or press Enable, to bring them back."
        UiText.MOD_LEGACY_NOTE -> "Copying, not moving: existing files are kept and nothing in the shared folder is deleted."
        UiText.MOD_ADOPT -> "Copy them in"
        UiText.MOD_PICKED_IN_QUEUE -> "Queued for update"
        UiText.MOD_PICK_TO_QUEUE -> "Click to queue this one"
        UiText.MOD_UNKNOWN_ON_MODRINTH -> "Modrinth does not know this file"
        UiText.MOD_NO_COMPATIBLE -> "No update for this game version"
        UiText.MOD_COLLAPSE -> "Collapse"
        UiText.MOD_EXPAND -> "Expand"
        UiText.MOD_DISABLED_EXPLAIN -> "Disabled means the file is renamed to .jar.disabled, so the game never loads it. Click the entry or press Enable on the right to restore it."
        UiText.MOD_CONFLICT_SOURCE -> "This comes from the incompatible declaration the authors wrote on Modrinth, not from a guess by the launcher. Mods that do the same thing are often marked this way and may run fine together — but since the authors say so, look here first when something breaks."
        UiText.MOD_CONFLICT_NONE_TITLE -> "Conflicts declared by the authors (none installed together)"
        UiText.MOD_CONFLICT_MUTUAL -> "(both sides declare it)"
        UiText.MOD_KNOW -> "Got it"
        UiText.MOD_NEW_VERSION -> "the new version"
        UiText.MOD_INSTALL_FAILED -> "Install failed:"
        UiText.MOD_INSTALL_CANCELLED -> "Install cancelled"
        UiText.MOD_NO_GAME_VERSION -> "This instance has no game version recorded, so there is no way to tell which version to ask about; packages for other versions would be reported as the newest."
        UiText.MOD_NOTHING_TO_CHECK -> "No .jar to check (disabled mods do not count)."
        UiText.MOD_CONFLICT_NOTHING -> "There is no enabled .jar in mods/, so there is nothing to check."
        UiText.MOD_CONFLICT_POTENTIAL_ONLY -> "No incompatible pair is installed together; the ones the authors mention but you have not installed are listed in the card."
        UiText.MOD_OLD_NOT_DISABLED -> "The old version was not disabled:"
        UiText.MOD_ADOPT_FAILED -> "Copying the mods failed:"
        UiText.MOD_ONE_FAILED -> "failed"

        // ---- Instance detail · saves and backups (docs/73 H3, batch 10) ----
        UiText.SAVES_TITLE -> "Saves"
        UiText.SAVES_BACK_TO_DETAIL -> "← Back to details"
        UiText.SAVES_OPEN_BACKUP_DIR -> "Open backups folder"
        UiText.SAVES_BACKUP_DIR_OPENED -> "Opened the backups folder."
        UiText.SAVES_IMPORT_PACK -> "Import a save archive…"
        UiText.SAVES_IMPORT_PICKER_TITLE -> "Pick a world zip to import"
        UiText.SAVES_READING_DIR -> "Reading the saves folder"
        UiText.SAVES_SECTION_DIR -> "Saves folder"
        UiText.SAVES_SECTION_WORLDS -> "Worlds"
        UiText.SAVES_SECTION_AUTOBACKUP -> "Auto backup"
        UiText.SAVES_SECTION_BACKUPS -> "Backups"
        UiText.SAVES_EMPTY_NO_DIR -> "This instance has no saves folder yet. Start the game once and create a world, and it will show up here."
        UiText.SAVES_EMPTY_NO_WORLDS -> "The saves folder is empty."
        UiText.SAVES_AUTOBACKUP_OFF ->
            "Auto backup is off. Nothing is copied after a normal exit; the backups above were all made by hand. " +
                "Turn it on under Settings → Saves."
        UiText.SAVES_AUTOBACKUP_SETTINGS_NOTE -> "Interval and how many to keep are set under Settings → Saves."
        UiText.SAVES_NO_BACKUPS -> "No backups yet. A backup is a standalone zip, so a world can be restored from it even after deleting the world."
        UiText.SAVES_DELETE_TITLE -> "Delete this save?"
        UiText.SAVES_DELETE_BACKUP -> "Back up, then delete"
        UiText.SAVES_BACKUP_BUTTON -> "Back up"
        UiText.SAVES_SETTINGS_BUTTON -> "Settings…"
        UiText.SAVES_LAUNCH_WORLD -> "Play this world"
        UiText.SAVES_RESTORE_MORE -> "Restore…"
        UiText.SAVES_RESTORE -> "Restore"
        UiText.SAVES_FIELD_NAME -> "World name"
        UiText.SAVES_NAME_BLANK_HINT -> "Leave it empty to keep this field unchanged."
        UiText.SAVES_NAME_SET_HINT -> "This is the name shown in the game's world list."
        UiText.SAVES_FIELD_GAMETYPE -> "Game mode"
        UiText.SAVES_FIELD_DIFFICULTY -> "Difficulty"
        UiText.SAVES_HARDCORE_TITLE -> "Hardcore"
        UiText.SAVES_HARDCORE_NOTE -> "Once on, dying locks the world for good; it cannot be turned off from inside the game."
        UiText.SAVES_CHEATS_TITLE -> "Allow cheats"
        UiText.SAVES_CHEATS_NOTE -> "When on, commands work, and it can still be switched off in the game at any time."
        UiText.SAVES_SEED_NOTE ->
            "Seed, generator and terrain type cannot be changed: they were used up when the world was generated. " +
                "Changing them does not recompute chunks that already exist, it only makes the map look swapped. " +
                "To change the terrain, create a new world in the game."
        UiText.SAVES_RESTORE_NAME_LABEL -> "Restore under which name"
        UiText.SAVES_RESTORE_NAME_SAME -> "This is the world folder name inside the saves folder."
        UiText.SAVES_RESTORE_OVERWRITE_WARN -> "If this stays unchecked the step fails and asks for another name — that world may hold other progress."
        UiText.SAVES_EDIT_READING_TITLE -> "Reading this world's settings…"
        UiText.SAVES_UNKNOWN_META -> "Cannot read the metadata"
        UiText.SAVES_NO_RECORD -> "No record"
        UiText.SAVES_HARDCORE -> "Hardcore"
        UiText.SAVES_GAME_TYPE_UNKNOWN -> "Game mode unknown"
        UiText.SAVES_ACTION_FAILED -> "Action failed:"
        UiText.SAVES_ACTION_CANCELLED -> "The action was cancelled and the list was refreshed."
        UiText.SAVES_WRITE_UNREADABLE -> "Written, but cannot be read back:"
        // ---- Downloads page (docs/73 H3 batch 11) ----
        UiText.DOWNLOADS_TITLE -> "Download"
        UiText.DOWNLOADS_SUBTITLE_HEAD -> "Pick a version and hit \u201CInstall\u201D: it downloads the vanilla files, adds a Java runtime if needed, registers an instance, and you can launch right away."
        UiText.DOWNLOADS_SUBTITLE_TAIL -> "Files are checked against their sha1; existing ones are skipped, so you can stop and come back later."
        UiText.DOWNLOADS_ONLY_STABLE -> "Stable only"
        UiText.DOWNLOADS_COLLAPSE -> "Hide the version list"
        UiText.DOWNLOADS_PICK_LOADER -> "Pick a loader version"
        UiText.DOWNLOADS_NEED_STABLE -> "Tick \u201CStable only\u201D to see the options"
        UiText.DOWNLOADS_DIR_LABEL -> "Target folder (used as .minecraft)"
        UiText.DOWNLOADS_DIR_PICK -> "Choose game folder"
        UiText.DOWNLOADS_ELLIPSIS -> "Choose…"
        UiText.DOWNLOADS_VERSION_LABEL -> "Version (you can type one, e.g. 1.20.1)"
        UiText.DOWNLOADS_CANCEL -> "Cancel"
        UiText.DOWNLOADS_FILTER_LABEL -> "Filter the version list"
        UiText.DOWNLOADS_LIST_LOADING -> "Loading the version list…"
        UiText.DOWNLOADS_LIST_FAILED -> "Could not load the version list"
        UiText.DOWNLOADS_RETRY_STEP -> "Retry this step"
        UiText.DOWNLOADS_RETRY_NOTE -> "Files already downloaded are skipped, so it will not start over."
        UiText.DOWNLOADS_STATUS_STUCK -> "Install got stuck"
        UiText.DOWNLOADS_STATUS_DONE -> "Installed"
        UiText.DOWNLOADS_STATUS_RUNNING -> "Downloading and installing"
        UiText.DOWNLOADS_GO_LAUNCH -> "Launch"
        UiText.DOWNLOADS_SOURCE_MIRROR -> "Mirror"
        UiText.DOWNLOADS_SOURCE_OFFICIAL -> "Official"
        UiText.DOWNLOADS_HINT_BACKEND -> "No desktop backend: one-click install needs Java and instance storage wired in by the desktop app."
        UiText.DOWNLOADS_HINT_NO_DIR -> "Fill in a target folder first, e.g. D:/mc-test."
        UiText.DOWNLOADS_HINT_NO_VERSION -> "Pick or type a version first, e.g. 1.20.1."
        UiText.DOWNLOADS_LOADER_NO_GAME -> "Pick a vanilla version first"
        // ---- 服务端页（docs/73 H3 第十二批）----
        UiText.SERVER_BUSY -> "Another long task is running; wait for it to finish and try again."
        UiText.SERVER_CANCELLED -> "Cancelled. The half-downloaded server.jar stays, so pressing the button again picks up where it stopped."
        UiText.SERVER_NO_BACKEND_JAVA -> "No desktop backend, so Java cannot be detected."
        UiText.SERVER_DETECT_JAVA_FAILED -> "Java detection failed"
        UiText.SERVER_NO_BACKEND_REGISTRY -> "No desktop backend, so the server registry is unavailable (this install only lasts for the current run)."
        UiText.SERVER_MANIFEST_FAILED -> "Could not load the version list"
        UiText.SERVER_HINT_NO_DIR -> "Fill in a folder to keep the server in first, e.g. D:/mc-server."
        UiText.SERVER_HINT_NO_VERSION -> "Pick a version first, e.g. 1.20.1."
        UiText.SERVER_HINT_BAD_MEMORY -> "Memory must be a whole number between 512 and 32768 (in MB)."
        UiText.SERVER_TITLE -> "Servers"
        UiText.SERVER_SUBTITLE ->
            "Set up a server you can start right away; eula.txt and a start script are written for you." +
            "Eleven cores: vanilla uses Mojang's server.jar, Paper / Folia / Velocity / Waterfall come from the same build site " +
            "(different projects), Purpur / Leaves / Mohist each have their own build site, " +
            "Fabric takes the ready-made server jar from meta, and Forge and NeoForge run their own installers (a few minutes each). " +
            "Velocity and Waterfall are proxies: they have no eula.txt and their version numbers are not game versions."
        UiText.SERVER_DIR_LABEL -> "Server folder"
        UiText.SERVER_DIR_PICK -> "Choose a server folder"
        UiText.SERVER_ELLIPSIS -> "Choose…"
        UiText.SERVER_LOADER_LABEL -> "Core"
        UiText.SERVER_VERSION_LABEL -> "Version"
        UiText.SERVER_MEMORY_LABEL -> "Memory (MB)"
        UiText.SERVER_DOWNLOADING -> "Downloading…"
        UiText.SERVER_START_DOWNLOAD -> "Download"
        UiText.SERVER_FILTER_LABEL -> "Filter the version list"
        UiText.SERVER_LIST_LOADING -> "Loading the version list…"
        UiText.SERVER_LIST_FAILED -> "Could not load the version list"
        UiText.SERVER_NO_BACKEND_REMOVE -> "No desktop backend, so the entry cannot be removed."
        UiText.SERVER_BACKUP_CANCELLED -> "The backup was cancelled."
        UiText.SERVER_NO_BACKEND_POLICY -> "No desktop backend, so the policy only lasts for the current run."
        UiText.SERVER_POLICY_UNREGISTERED -> "This server is not registered yet, so the policy is only kept for the current run."
        UiText.SERVER_JAVA_DETECTING -> "Detecting Java…"
        UiText.SERVER_JAVA_LABEL -> "Java for the installer"
        UiText.SERVER_JAVA_REDETECT -> "Detect again"
        UiText.SERVER_JAVA_NONE -> "No Java found on this machine. Go to the Launch page, hit “Get Java”, then come back and hit “Detect again”."
        UiText.SERVER_HINT_PAPER -> "Type a build number such as 196; leave it empty for the latest build."
        UiText.SERVER_HINT_FABRIC -> "Type a loader version such as 0.15.11; leave it empty for the latest stable one."
        UiText.SERVER_HINT_FORGE -> "Type a Forge version such as 47.4.0; leave it empty for the recommended build."
        UiText.SERVER_HINT_NEOFORGE -> "Type a NeoForge version such as 21.1.266; leave it empty for the build that matches this game version."
        UiText.SERVER_HINT_PURPUR -> "Type a build number such as 2062; leave it empty for the latest build. Purpur's build numbers are not the same as Paper's."
        UiText.SERVER_HINT_LEAVES -> "Type a build number such as 4; leave it empty for the latest build."
        UiText.SERVER_HINT_FOLIA -> "Type a build number such as 17; leave it empty for the latest build. Folia has fewer version lines than Paper, so old versions may be missing."
        UiText.SERVER_HINT_MOHIST -> "Type a build number such as 1003; leave it empty for the latest build."
        UiText.SERVER_HINT_VELOCITY -> "Type a build number such as 566; leave it empty for the latest build."
        UiText.SERVER_HINT_WATERFALL -> "Type a build number such as 549; leave it empty for the latest build. Waterfall no longer gets new features, only security fixes."
        UiText.SERVER_VHINT_VELOCITY -> "Type a proxy version such as 3.4.0 or 4.0.0; this is not a game version."
        UiText.SERVER_VHINT_WATERFALL -> "Type a proxy version such as 1.20 or 1.21; this is not a game version."
        UiText.SERVER_VHINT_DEFAULT -> "Typing it by hand works too, e.g. 1.20.1; versions before 1.2.5 have no server jar."
        UiText.SERVER_STATUS_RUNNING -> "Downloading the server"
        UiText.SERVER_STATUS_FAILED -> "It did not install"
        UiText.SERVER_STATUS_DONE -> "The server is ready"
        UiText.SERVER_STATUS_IDLE -> "Heads-up"
        UiText.SERVER_PROGRESS_LABEL -> "Starting the server"
        UiText.SERVER_MEMORY_NOTE -> "To change the memory edit user_jvm_args.txt (the run.bat the installer generates reads it), not run.bat itself."
        UiText.SERVER_EULA_NOTE ->
            "eula.txt was written with eula=true, which accepts the Minecraft end user licence agreement on your behalf. " +
            "Set it to false if you disagree; the server will then refuse to start."
        UiText.SERVER_VIEW_START_SCRIPT -> "Show the start script"
        UiText.SERVER_START -> "Start"
        UiText.SERVER_CANCEL -> "Cancel"
        UiText.SERVER_CONFIG -> "Settings"
        UiText.SERVER_OPEN_DIR -> "Open folder"
        UiText.SERVER_REMOVE -> "Remove from list"
        UiText.SERVER_REMOVE_NOTE -> "“Remove from list” only hides the entry here; the folder and every file in it stay."
        // ---- 账号页（docs/73 H3 第十三批）----
        UiText.ACCOUNT_NO_BACKEND_LOGIN -> "This backend has no sign-in implementation, so a Microsoft account cannot be used."
        UiText.ACCOUNT_NO_BACKEND_EXTERNAL -> "This backend has no external sign-in implementation."
        UiText.ACCOUNT_LOGIN_CANCELLED -> "Sign-in cancelled."
        UiText.ACCOUNT_EXTERNAL_CANCELLED -> "External sign-in cancelled."
        UiText.ACCOUNT_EXTERNAL_NEED_FIELDS -> "External sign-in needs both a username and a password (the pair you registered on that server)."
        UiText.ACCOUNT_EXTERNAL_STEP_START -> "Signing in"
        UiText.ACCOUNT_ID_UNSAVED -> "This ID is not saved yet. Press “Save ID” above first — sign-in and refresh both use the saved one."
        UiText.ACCOUNT_ID_STEP_TITLE -> "Step one: bring your own application ID"
        UiText.ACCOUNT_ID_STEP_HINT -> "Microsoft does not hand out a generic client ID, and any ID shipped inside an installer makes every user share one application registration. Run into a rate limit or a tightened policy and the people holding the installer can do nothing about it; once the repository is public anyone can copy it. So this build ships without one and asks you to spend three minutes applying for your own — fill it in once and it stays."
        UiText.ACCOUNT_ID_STEPS_TITLE -> "How to apply (Azure portal, free, no subscription needed):"
        UiText.ACCOUNT_ID_STEPS -> "1. Open portal.azure.com and sign in with any Microsoft account (it can differ from the account you play with).\\n2. Go to “Microsoft Entra ID → App registrations → New registration”, pick any name, choose any account type other than “Accounts in this organizational directory only”, and leave the redirect URI empty.\\n3. Once created, open “Authentication”, turn on “Allow public client flows” (select “Yes”) and save.\\n4. Back on “Overview”, copy the 36-character “Application (client) ID” and paste it below."
        UiText.ACCOUNT_PORTAL_OPENED -> "Opened in your default browser."
        UiText.ACCOUNT_OPEN_PORTAL -> "Open the Azure portal"
        UiText.ACCOUNT_CLIENT_ID_LABEL -> "Application (client) ID"
        UiText.ACCOUNT_CLIENT_ID_HINT -> "The format looks fine. Press “Save ID” to make it take effect; sign-in and refresh both use it. It is masked by default — hold “Show” below to read it."
        UiText.ACCOUNT_COPY_BLOCKED -> "This box cannot be copied from, only pasted into. To read it, hold “Show”."
        UiText.ACCOUNT_REVEAL -> "Hold to show"
        UiText.ACCOUNT_SAVE_ID -> "Save ID"
        UiText.ACCOUNT_REVERT -> "Revert"
        UiText.ACCOUNT_ID_SAVED -> "Saved — you can sign in now."
        UiText.ACCOUNT_LOGIN_TITLE -> "Step two: sign in"
        UiText.ACCOUNT_LOGIN_TITLE_PACKAGED -> "Sign in"
        UiText.ACCOUNT_LOGIN_HINT -> "Sign-in uses Microsoft’s official device code flow: press the button below, open microsoft.com/link on your phone or in a browser, and type the short code — this window continues on its own. Afterwards only one refresh_token stays on disk, in platypus/accounts.json under the game folder — treat that file like a password and do not send it to anyone."
        UiText.ACCOUNT_REQUESTING_CODE -> "Asking Microsoft for a code…"
        UiText.ACCOUNT_REQUESTING_CODE_PLAIN -> "Asking Microsoft for a code"
        UiText.ACCOUNT_ENTER_CODE -> "Type this code in the browser"
        UiText.ACCOUNT_CODE_NO_WAIT -> "Nothing else to press once it is typed in."
        UiText.ACCOUNT_CANCEL_LOGIN -> "Cancel sign-in"
        UiText.ACCOUNT_SIGN_IN -> "Sign in with a Microsoft account"
        UiText.ACCOUNT_READING_ACCOUNTS -> "Reading the accounts already signed in…"
        UiText.ACCOUNT_NO_ACCOUNTS -> "No account has been signed in yet. You can play without one: the offline username lives on the “Launch” page."
        UiText.ACCOUNT_EXTERNAL_TITLE -> "External sign-in (own server / third-party auth)"
        UiText.ACCOUNT_EXTERNAL_HINT -> "Some servers skip Microsoft accounts and run their own authentication (the Yggdrasil protocol — LittleSkin and self-hosted authlib servers are both in that family). Just fill in the username and password that server gave you — they never pass through Microsoft and do not leak from here; only the token is kept locally, and the password is dropped once used."
        UiText.ACCOUNT_SERVER_URL_LABEL -> "Auth server address"
        UiText.ACCOUNT_SERVER_URL_HINT -> "The server page or its tutorial will spell this out; it usually ends with /api/yggdrasil. An address with a suffix such as /authserver works too."
        UiText.ACCOUNT_USER_LABEL -> "Username"
        UiText.ACCOUNT_PASSWORD_LABEL -> "Password"
        UiText.ACCOUNT_SIGNING_IN -> "Signing in…"
        UiText.ACCOUNT_SIGN_IN_SERVER -> "Sign in to this server"
        UiText.ACCOUNT_OFFLINE_TITLE -> "Offline mode"
        UiText.ACCOUNT_OFFLINE_HINT -> "Uses the username from the “Launch” page; the UUID is derived from the name. A vanilla server with online-mode on will refuse it, but single player, LAN worlds and servers with verification off all work."
        UiText.ACCOUNT_OFFLINE_STALE -> "Offline mode (the account picked earlier is no longer in the list)"
        UiText.ACCOUNT_USE_OFFLINE -> "Switch to offline mode"
        UiText.ACCOUNT_ACTIVE_BADGE -> "Used when launching"
        UiText.ACCOUNT_USE_THIS -> "Use this"
        UiText.ACCOUNT_RELOGIN -> "Sign in again"
        UiText.ACCOUNT_REMOVE -> "Remove"
        UiText.ACCOUNT_ADDRESS_MISSING -> "(address missing)"
        UiText.ACCOUNT_OWNS_GAME -> "owns the game"
        UiText.ACCOUNT_NOT_OWNS_GAME -> "game ownership unverified"
        UiText.ACCOUNT_NO_RECORD -> "no record"
        // ---- 整合包页（docs/73 H3 第十六批）----
        UiText.MODPACK_DROP_NOT_PACK -> "That is not a modpack: this page only takes .mrpack or .zip files."
        UiText.MODPACK_DROP_HINT -> "Drop to read the pack without installing — it lists the mods, configs and game version first, then you decide."
        UiText.MODPACK_TITLE -> "Modpacks"
        UiText.MODPACK_PAGE_HINT -> "Pick a .mrpack or MCBBS v2 archive and it turns into a launchable instance: the mods, configs and shaders unpack into the instance folder, and any missing game files or loader are brought in as well."
        UiText.MODPACK_GAME_DIR_LABEL -> "Game folder (.minecraft)"
        UiText.MODPACK_PICK_GAME_DIR -> "Choose the game folder"
        UiText.MODPACK_PICK_ELLIPSIS -> "Choose…"
        UiText.MODPACK_TARGET_DIR_FIRST -> "Fill in a target folder above first, for example D:/mc-test."
        UiText.MODPACK_NEED_BACKEND -> "Backend not wired up: importing a modpack needs the desktop side to provide Java and the instance store."
        UiText.MODPACK_REPAIR_RUNNING -> "Filling in the files that did not finish downloading…"
        UiText.MODPACK_REPAIR_CANCELLED -> "Filling in the missing files was cancelled."
        UiText.MODPACK_SEARCH_EMPTY_NARROW -> "No modpacks found. Try another keyword, or clear the game version and search again."
        UiText.MODPACK_SEARCH_EMPTY_TECHNIC -> "Nothing found. Technic only carries a handful of fixed packs (Tekkit, Hexxit and the like), so another keyword will not find more either."
        UiText.MODPACK_CARD_TITLE -> "Import a modpack"
        UiText.MODPACK_SOURCE_LOCAL -> "Local file"
        UiText.MODPACK_PICK_ARCHIVE -> "Choose a modpack"
        UiText.MODPACK_PICK_FILE_ELLIPSIS -> "Choose a file…"
        UiText.MODPACK_LOCAL_HINT -> "Pick a .mrpack or .zip: it is read once without installing so you can look first, then you decide. The mods go into the instance mods folder and overrides are applied layer by layer."
        UiText.MODPACK_NOTE_FTB -> "Feed The Beast runs its own platform. What you find is the whole pack, so pick one: the file list comes straight from the platform and installs from that list, with no archive to download."
        UiText.MODPACK_NOTE_TECHNIC -> "Technic only carries a handful of fixed packs. Pick one: the file list comes straight from the platform and installs from that list."
        UiText.MODPACK_NOTE_MODRINTH -> "What you find is the whole pack, game version, loader and mod list included. Pick one: the newest .mrpack is downloaded to the system temp folder and then goes through the same import pipeline below."
        UiText.MODPACK_READING_ARCHIVE -> "Reading the archive…"
        UiText.MODPACK_PREVIEW_NO_DOWNLOAD -> "The manifest lists nothing to download; everything sits in the config layer"
        UiText.MODPACK_SIZE_UNKNOWN -> "unknown size"
        UiText.MODPACK_SIZE_UNKNOWN_SHORT -> "unknown"
        UiText.MODPACK_CONTENT_EMPTY -> "The config layer holds no files at all"
        UiText.MODPACK_ALLOW_OVERWRITE -> "Allow overwriting existing worlds and settings (skipped by default)"
        UiText.MODPACK_REMOTE_NO_ARCHIVE -> "Packs from this platform come without an archive: there is no config layer to unpack, and every file is downloaded from the list."
        UiText.MODPACK_START_IMPORT -> "Start the import"
        UiText.MODPACK_CANCEL -> "Cancel"
        UiText.MODPACK_REPAIRING -> "Filling in…"
        UiText.MODPACK_REPAIR_BUTTON -> "Fill in these files"
        UiText.MODPACK_REPAIR_HINT -> "Only the missing ones are downloaded; anything already on disk is not fetched again."
        UiText.MODPACK_GO_LAUNCH -> "Go launch it"
        UiText.MODPACK_SEARCH_LABEL -> "Search modpacks (such as cobblemon, fabulously optimized; leave it empty to see popular ones)"
        UiText.MODPACK_GAME_VERSION_LABEL -> "Game version"
        UiText.MODPACK_LOADER_ANY -> "Any loader"
        UiText.MODPACK_SEARCHING -> "Searching…"
        UiText.MODPACK_SEARCH -> "Search"
        UiText.MODPACK_INSTALL_THIS -> "Install this pack"
        UiText.MODPACK_KIND_UNKNOWN -> "Unknown format"
        // ---- 模组页（docs/73 H3 第十四批）----
        UiText.MODS_NOT_GAME_DIR -> "This is not a game folder (versions/, libraries/ or assets/ is missing)."
        UiText.MODS_SEARCH_NEED_QUERY -> "Type a mod name first (such as sodium or jei)."
        UiText.MODS_SEARCH_NEED_INSTANCE -> "Pick an instance in the game folder first: without one there is no version to search mods for."
        UiText.MODS_SEARCH_NEED_VERSION -> "Fill in the game version first (such as 1.20.1). Leaving it empty finds the newest mods, which will not match your game."
        UiText.MODS_DEP_RESOLVING -> "Checking dependencies…"
        UiText.MODS_INSTALL_NEED_INSTANCE -> "Pick an instance first: a mod goes into that instance's own mods/ folder, and without one there is nowhere to put it."
        UiText.MODS_INSTALL_NEED_VERSION -> "Fill in the game version first, otherwise the mod you install will not match your game."
        UiText.MODS_LOCAL_NEED_INSTANCE -> "Pick an instance first: a mod can only go into an instance's own mods/ folder."
        UiText.MODS_LOCAL_NO_DEPS_HINT -> "If it has dependencies, check the conflict hints under Version settings → Mod yourself."
        UiText.MODS_LOCAL_CANCELLED -> "Cancelled."
        UiText.MODS_DROP_NOT_JAR -> "That is not a mod: this page only takes .jar files."
        UiText.MODS_DROP_HINT -> "Drop to put it into this instance's mods/ — files with the same name but different content are not overwritten, only reported."
        UiText.MODS_TITLE -> "Mods"
        UiText.MODS_PAGE_HINT -> "Search Modrinth for a mod and install it into the selected instance's own mods/ folder. Installed mods are listed under Version settings → Mod."
        UiText.MODS_GAME_DIR_LABEL -> "Game folder (.minecraft)"
        UiText.MODS_PICK_GAME_DIR -> "Choose the game folder"
        UiText.MODS_PICK_ELLIPSIS -> "Choose…"
        UiText.MODS_PICK_JAR -> "Choose a mod file"
        UiText.MODS_INSTALL_FROM_FILE -> "Install from a local file…"
        UiText.MODS_COPYING_PLAIN -> "Copying…"
        UiText.MODS_SEARCH_LABEL -> "Search Modrinth for mods (such as sodium, jei, iris)"
        UiText.MODS_GAME_VERSION_LABEL -> "Game version (required)"
        UiText.MODS_SEARCHING -> "Searching…"
        UiText.MODS_SEARCH -> "Search"
        UiText.MODS_NO_RESULTS -> "Nothing found. Try another keyword, or loosen the version / loader filter."
        UiText.MODS_SEARCH_IDLE -> "Type a name and press Search."
        UiText.MODS_FINDING_INSTANCES -> "Looking for instances…"
        UiText.MODS_NO_INSTANCES -> "No instances. Create one on the Instances page first, or point the game folder at the one that already has versions."
        UiText.MODS_LOADER_ANY -> "Any"
        UiText.MODS_INSTALL_TO_MODS -> "Install into mods/"
        UiText.MODS_TAIL_DONE -> "."
        UiText.MODS_DEPS_ALL_DONE -> "All dependencies are installed."
        UiText.MODS_CONFLICT_PRESENT -> "already installed — one of the two has to go"
        UiText.MODS_CONFLICT_PLANNED -> "would be installed together — the author says do not pair them"
        UiText.MODS_CONFLICT_OTHER -> "the author says do not use them together"
        UiText.MODS_EMBEDDED_DUP -> ", but a separate copy also sits in mods/ — two libraries with the same name will fight"
        UiText.MODS_EMBEDDED_MARK -> "— already inside the jar"
        UiText.MODS_DEPS_FOOTNOTE -> "Starting without a dependency crashes the game, or leaves the feature empty; anything marked optional is safe to skip; the ones marked as bundled live inside someone else's jar, so installing a separate copy duplicates them."
        UiText.MODS_DISMISS -> "Not for now"
        UiText.MODS_INSTALLING_BUTTON -> "Installing…"
        UiText.MODS_INSTALL_ALL -> "Install them all"

        // ---- 服务端配置页（docs/73 H3 第十七批）----
        UiText.PROP_GROUP_PLAYERS -> "Players"
        UiText.PROP_GROUP_WORLD -> "World generation"
        UiText.PROP_GROUP_VISIBILITY -> "Who can see and join"
        UiText.PROP_GROUP_PERFORMANCE -> "Performance and timeouts"
        UiText.PROP_ERR_SWITCH -> "Must be true or false."
        UiText.PROP_ERR_INTEGER -> "Must be an integer."
        UiText.PROP_ERR_BLANK -> "Cannot be empty."
        UiText.PROP_ERR_WORLD_NAME -> "The world folder name cannot contain / \\ : * ? \" < > |."
        UiText.PROP_MOTD_LABEL -> "Server description"
        UiText.PROP_MOTD_NOTE -> "The line others see in the server list. No line breaks (a break would become a second key, so it is replaced with a space)."
        UiText.PROP_SERVER_PORT_LABEL -> "Port"
        UiText.PROP_SERVER_PORT_NOTE -> "The port others connect to. After changing it, make sure nothing else is using it."
        UiText.PROP_MAX_PLAYERS_LABEL -> "Max players"
        UiText.PROP_PLAYER_IDLE_TIMEOUT_LABEL -> "Kick idle players after (minutes)"
        UiText.PROP_PLAYER_IDLE_TIMEOUT_NOTE -> "0 means never kick. Useful on a small server when you do not want seats held forever."
        UiText.PROP_DIFFICULTY_LABEL -> "Difficulty"
        UiText.PROP_DIFFICULTY_PEACEFUL -> "Peaceful"
        UiText.PROP_DIFFICULTY_EASY -> "Easy"
        UiText.PROP_DIFFICULTY_NORMAL -> "Normal"
        UiText.PROP_DIFFICULTY_HARD -> "Hard"
        UiText.PROP_GAMEMODE_LABEL -> "Default game mode"
        UiText.PROP_GAMEMODE_SURVIVAL -> "Survival"
        UiText.PROP_GAMEMODE_CREATIVE -> "Creative"
        UiText.PROP_GAMEMODE_ADVENTURE -> "Adventure"
        UiText.PROP_GAMEMODE_SPECTATOR -> "Spectator"
        UiText.PROP_HARDCORE_LABEL -> "Hardcore"
        UiText.PROP_HARDCORE_NOTE -> "With this on, dying puts you in spectator mode; there is no respawn."
        UiText.PROP_PVP_LABEL -> "Players can damage each other"
        UiText.PROP_ONLINE_MODE_LABEL -> "Verify accounts"
        UiText.PROP_ONLINE_MODE_NOTE -> "With this off, offline launchers can join too, but then anyone can join under another player's name."
        UiText.PROP_WHITE_LIST_LABEL -> "Whitelist only"
        UiText.PROP_WHITE_LIST_NOTE -> "With this on, only the people in the whitelist below can join."
        UiText.PROP_ENFORCE_WHITELIST_LABEL -> "Kick players not on the whitelist"
        UiText.PROP_ENFORCE_WHITELIST_NOTE -> "With this on, removing someone from the whitelist while the server runs kicks them right away."
        UiText.PROP_ALLOW_FLIGHT_LABEL -> "Allow flight"
        UiText.PROP_ALLOW_FLIGHT_NOTE -> "In survival, flying counts as cheating and gets you kicked; only turn this on if you run flight mods."
        UiText.PROP_ALLOW_NETHER_LABEL -> "Allow the Nether"
        UiText.PROP_ENABLE_COMMAND_BLOCK_LABEL -> "Enable command blocks"
        UiText.PROP_VIEW_DISTANCE_LABEL -> "View distance (chunks)"
        UiText.PROP_VIEW_DISTANCE_NOTE -> "Lowering it clearly reduces load on both the server and the players."
        UiText.PROP_SIMULATION_DISTANCE_LABEL -> "Simulation distance (chunks)"
        UiText.PROP_SIMULATION_DISTANCE_NOTE -> "Chunks further out stop spawning mobs and stop growing crops."
        UiText.PROP_SPAWN_PROTECTION_LABEL -> "Spawn protection radius"
        UiText.PROP_SPAWN_PROTECTION_NOTE -> "Only operators can place blocks inside this radius. 0 means no protection."
        UiText.PROP_OP_PERMISSION_LEVEL_LABEL -> "Operator permission level"
        UiText.PROP_OP_PERMISSION_LEVEL_NOTE -> "4 is the highest and allows every command."
        UiText.PROP_LEVEL_NAME_LABEL -> "World folder name"
        UiText.PROP_LEVEL_NAME_NOTE -> "Changing this is changing the map. The name is the folder under the server directory."
        UiText.PROP_LEVEL_SEED_LABEL -> "World seed"
        UiText.PROP_LEVEL_SEED_NOTE -> "Leave it empty for a random seed. On a server that already has a world this does nothing; the seed is only used while generating."
        UiText.PROP_LEVEL_TYPE_LABEL -> "World type"
        UiText.PROP_LEVEL_TYPE_NOTE -> "Only takes effect when generating a new world. Servers before 1.19 wrote it as DEFAULT / FLAT in caps, which is also accepted."
        UiText.PROP_LEVEL_TYPE_NORMAL -> "Default"
        UiText.PROP_LEVEL_TYPE_FLAT -> "Superflat"
        UiText.PROP_LEVEL_TYPE_LARGE_BIOMES -> "Large biomes"
        UiText.PROP_LEVEL_TYPE_AMPLIFIED -> "Amplified"
        UiText.PROP_LEVEL_TYPE_SINGLE_BIOME_SURFACE -> "Single biome"
        UiText.PROP_GENERATE_STRUCTURES_LABEL -> "Generate structures"
        UiText.PROP_GENERATE_STRUCTURES_NOTE -> "With this off, villages, temples and strongholds are never generated. Changing it on a world that already exists does nothing."
        UiText.PROP_MAX_WORLD_SIZE_LABEL -> "World border radius"
        UiText.PROP_MAX_WORLD_SIZE_NOTE -> "In blocks. The default is the theoretical maximum; lowering it fences the world in."
        UiText.PROP_ENABLE_STATUS_LABEL -> "Show online status in server lists"
        UiText.PROP_ENABLE_STATUS_NOTE -> "With this off, the server shows as unreachable in other people's server lists, but you can still join."
        UiText.PROP_HIDE_ONLINE_PLAYERS_LABEL -> "Hide the online player list"
        UiText.PROP_HIDE_ONLINE_PLAYERS_NOTE -> "With this on, anyone querying the server sees the player count but not who is online."
        UiText.PROP_PREVENT_PROXY_CONNECTIONS_LABEL -> "Reject proxy connections"
        UiText.PROP_PREVENT_PROXY_CONNECTIONS_NOTE -> "This blocks some players behind proxies (including some accelerators). It is not anti-cheat, do not count on it."
        UiText.PROP_RCON_ENABLE_LABEL -> "Enable RCON"
        UiText.PROP_RCON_ENABLE_NOTE -> "With this on you can send commands from a remote console (the launcher console prefers it). Set the port and the password too; changes take effect after a restart."
        UiText.PROP_RCON_PORT_LABEL -> "RCON port"
        UiText.PROP_RCON_PORT_NOTE -> "Keep it on your LAN or this machine. Exposed to the internet it is admin access hanging on the wire."
        UiText.PROP_RCON_PASSWORD_LABEL -> "RCON password"
        UiText.PROP_RCON_PASSWORD_NOTE -> "If left empty the server refuses all RCON connections (better no connection than one without a password)."
        UiText.PROP_NETWORK_COMPRESSION_THRESHOLD_LABEL -> "Compression threshold (bytes)"
        UiText.PROP_NETWORK_COMPRESSION_THRESHOLD_NOTE -> "Packets smaller than this are not compressed. -1 disables compression entirely (saves CPU, costs bandwidth). On a LAN, raising it or turning it off is faster."
        UiText.PROP_MAX_TICK_TIME_LABEL -> "Crash watchdog (ms)"
        UiText.PROP_MAX_TICK_TIME_NOTE -> "If a single tick takes longer than this the server stops itself. -1 never exits over a stall."
        UiText.PROP_ENTITY_BROADCAST_RANGE_LABEL -> "Entity broadcast range (%)"
        UiText.PROP_ENTITY_BROADCAST_RANGE_NOTE -> "Lowering it saves a lot of bandwidth, at the cost of distant mobs and players popping in. 100 is vanilla behavior."
        UiText.PROP_SYNC_CHUNK_WRITES_LABEL -> "Sync chunk writes to disk"
        UiText.PROP_SYNC_CHUNK_WRITES_NOTE -> "Turning it off is a bit faster but loses recent block changes more easily on a power cut. Better slow than off."
        UiText.SERVERPLAYER_KIND_MOJANG -> "Premium account"
        UiText.SERVERPLAYER_KIND_OFFLINE -> "Offline (no such premium account)"
        UiText.SERVERPLAYER_KIND_ASSUMED_OFFLINE -> "Offline rule (network unreachable)"
        UiText.SERVERPLAYER_LEVEL_1 -> "1 · Can bypass spawn protection"
        UiText.SERVERPLAYER_LEVEL_2 -> "2 · Can use most commands"
        UiText.SERVERPLAYER_LEVEL_3 -> "3 · Can kick and ban"
        UiText.SERVERPLAYER_LEVEL_4 -> "4 · Full permissions"
        UiText.SERVERCFG_BACK -> "← Back to servers"
        UiText.SERVERCFG_TITLE -> "Server settings"
        UiText.SERVERCFG_DIRTY -> "Unsaved changes"
        UiText.SERVERCFG_SAVING -> "Saving…"
        UiText.SERVERCFG_SAVE -> "Save"
        UiText.SERVERCFG_RUNNING_TITLE -> "The server is running, so changes here need a restart to take effect"
        UiText.SERVERCFG_RUNNING_NOTE -> "Vanilla reads server.properties into memory at startup and writes it back itself; editing the file on disk now just gets overwritten on its next save. Same for the whitelist and operators: to take effect right away, send that console command once."
        UiText.SERVERCFG_SECTION_PROPERTIES -> "Server properties"
        UiText.SERVERCFG_READING -> "Reading server.properties…"
        UiText.SERVERCFG_NO_FILE -> "There is no server.properties in this folder yet: these are the vanilla defaults, and the file is only written when you save."
        UiText.SERVERCFG_WHITELIST_NOTE -> "Only people on the whitelist can join, as long as Whitelist only above is on."
        UiText.SERVERCFG_WHITELIST_EMPTY -> "Nobody yet."
        UiText.SERVERCFG_WHITELIST_REMOVE -> "Remove from whitelist"
        UiText.SERVERCFG_WHITELIST_ADD -> "Add to whitelist"
        UiText.SERVERCFG_OPS_NOTE -> "Operators can run /gamemode, /tp, /ban and the like. Permission level 4 is the highest."
        UiText.SERVERCFG_OPS_EMPTY -> "No operators yet."
        UiText.SERVERCFG_OPS_ADD -> "Add an operator"
        UiText.SERVERCFG_UNKNOWN_OPTION_NOTE -> "Leave it alone and it stays as is; clicking any option above replaces it."
        UiText.SERVERCFG_RANDOM_PASSWORD -> "Generate a random password"
        UiText.SERVERCFG_PLAYER_NAME -> "Player name"
        UiText.SERVERCFG_PLAYER_NAME_NOTE -> "Case must match the game. For a premium account the UUID is looked up from Mojang; if that fails the offline rule is used."
        UiText.SERVERCFG_LEVEL -> "Permission level"
        UiText.SERVERCFG_CONFIRM -> "Add"
        UiText.SERVERCFG_CANCEL -> "Cancel"
        UiText.SERVERCFG_NEXT_START -> "It takes effect the next time the server starts."

    // ---- 光影与资源包页（docs/73 H3 第十八批）----
        UiText.PACKS_PICK_INSTANCE_FIRST -> "Pick an instance first."
        UiText.PACKS_SEARCH_NEED_VERSION -> "Fill in the game version first (e.g. 1.20.1). Leaving it empty returns the newest packs, which will not match your game."
        UiText.PACKS_SCANNING -> "Scanning…"
        UiText.PACKS_NO_RESULTS -> "Nothing found. Try another keyword, or check the game version."
        UiText.PACKS_INSTALLED_TITLE -> "Installed"
        UiText.PACKS_ORDER_HINT -> "Top overrides bottom: the higher the position, the higher the priority. This order is the one recorded in options.txt, and the next launch follows it."
        UiText.PACKS_MOVE_UP -> "Up"
        UiText.PACKS_MOVE_DOWN -> "Down"
        UiText.PACKS_KIND_SHADER -> "shader pack"
        UiText.PACKS_KIND_RESOURCE -> "resource pack"
        UiText.PACKS_KIND_DATAPACK -> "data pack"
        UiText.PACKS_TITLE_SHADER -> "Shader Packs"
        UiText.PACKS_TITLE_RESOURCE -> "Resource Packs"
        UiText.PACKS_TITLE_DATAPACK -> "Data Packs"
        UiText.PACKS_INTRO_SHADER -> "Search Modrinth for shaders and install them into the selected instance shaderpacks/. Iris or OptiFine is required to load them."
        UiText.PACKS_INTRO_RESOURCE -> "Search Modrinth for resource packs and install them into the selected instance resourcepacks/."
        UiText.PACKS_INTRO_DATAPACK -> "Search Modrinth for data packs and install them into the selected instance datapacks/, where every world sees them. A world that already exists has to be entered once more before it picks the pack up."
        UiText.PACKS_EXAMPLE_SHADER -> "complementary, bsl, photon"
        UiText.PACKS_EXAMPLE_RESOURCE -> "fresh, faithful, xali"
        UiText.PACKS_EXAMPLE_DATAPACK -> "terralith, veinminer, tectonic"
        UiText.SEARCH_HINT_NO_TERM -> "No Chinese name for this one yet"
        UiText.SEARCH_HINT_TRIED -> "Searched by the English name, nothing came back"
        UiText.SEARCH_HINT_MODRINTH_NOTE -> "Modrinth only matches English names and slugs. This Chinese name is not in the word list — try the English name, or open an issue and we will add it."
        UiText.SEARCH_HINT_FEEDBACK -> "Missing something? Tell us the name"
        UiText.SEARCH_HINT_POPULAR -> "Common keywords, click one to search:"
        UiText.SEARCH_FEEDBACK_OPENED -> "Opened the feedback page in your browser. Put the missing name in the title."
        UiText.IDENTITY_KIND_OFFLINE -> "Offline"
        UiText.IDENTITY_KIND_MICROSOFT -> "Official"
        UiText.IDENTITY_KIND_YGGDRASIL -> "External"
        UiText.IDENTITY_NAME_MISSING -> "(name missing)"
        UiText.IDENTITY_DETAIL_OFFLINE -> "Offline mode: uses the username from the Launch page; the UUID is derived from the name."
        UiText.IDENTITY_DETAIL_EXTERNAL_MISSING -> "External login: the auth server address is missing."
        UiText.REPAIR_NO_SOURCE -> "These files have no download address, so they cannot be repaired."
        UiText.REPAIR_NO_SOURCE_HINT -> "Importing the whole pack again fixes it; if it keeps happening, the pack itself is missing download addresses."
        UiText.REPAIR_NETWORK_ERROR -> "network error"
        UiText.REPAIR_NETWORK_BROKEN_HINT -> "Check your network and repair again; files already downloaded will not be fetched twice."
        UiText.STEP_MODPACK_PARSING -> "Reading the modpack"
        UiText.STEP_MODPACK_INSTALLING_GAME -> "Installing the game and loader"
        UiText.STEP_MODPACK_DOWNLOADING_FILES -> "Downloading files in the pack"
        UiText.STEP_MODPACK_VERIFYING -> "Checking files in the pack"
        UiText.STEP_MODPACK_EXTRACTING -> "Unpacking overrides"
        UiText.STEP_MODPACK_FINISHING -> "Saving the instance settings"
        UiText.STEP_LOADER_LOOKUP_FABRIC -> "Looking up the latest stable Fabric build"
        UiText.STEP_LOADER_LOOKUP_FORGE -> "Looking up the recommended Forge build"
        UiText.STEP_LOADER_LOOKUP_QUILT -> "Looking up the latest stable Quilt build"
        UiText.STEP_LOADER_LOOKUP_LEGACY_FABRIC -> "Looking up the latest stable Legacy Fabric build"
        UiText.STEP_FABRIC_LOADER_LIST -> "Looking up Fabric versions"
        UiText.STEP_FABRIC_LOADER_LIST_HINT -> "Check your network and retry; Fabric's version list is at meta.fabricmc.net."
        UiText.STEP_FABRIC_PROFILE -> "Fetching the Fabric profile"
        UiText.STEP_FABRIC_PROFILE_HINT -> "Check your network and retry; if versions load but the profile does not, the mirror is usually down."
        UiText.STEP_FABRIC_WRITE_JSON -> "Writing the version json"
        UiText.STEP_FABRIC_WRITE_JSON_HINT -> "Check that the game folder is writable and the disk is not full, then retry."
        UiText.STEP_FABRIC_LIBRARIES -> "Downloading Fabric libraries"
        UiText.STEP_FABRIC_LIBRARIES_HINT -> "Clicking again skips what is already downloaded; if one library keeps failing, try another download source."
        UiText.STEP_QUILT_LOADER_LIST -> "Looking up Quilt versions"
        UiText.STEP_QUILT_LOADER_LIST_HINT -> "Check your network and retry; Quilt's version list is at meta.quiltmc.org."
        UiText.STEP_QUILT_PROFILE -> "Fetching the Quilt profile"
        UiText.STEP_QUILT_PROFILE_HINT -> "Check your network and retry; if versions load but the profile does not, the mirror is usually down."
        UiText.STEP_QUILT_WRITE_JSON -> "Writing the version json"
        UiText.STEP_QUILT_WRITE_JSON_HINT -> "Check that the game folder is writable and the disk is not full, then retry."
        UiText.STEP_QUILT_LIBRARIES -> "Downloading Quilt libraries"
        UiText.STEP_QUILT_LIBRARIES_HINT -> "Clicking again skips what is already downloaded; if one library keeps failing, try another download source."
        UiText.STEP_LEGACY_FABRIC_LOADER_LIST -> "Looking up Legacy Fabric versions"
        UiText.STEP_LEGACY_FABRIC_LOADER_LIST_HINT -> "Check your network and retry; Legacy Fabric's version list is at meta.legacyfabric.net."
        UiText.STEP_LEGACY_FABRIC_PROFILE -> "Fetching the Legacy Fabric profile"
        UiText.STEP_LEGACY_FABRIC_PROFILE_HINT -> "Check your network and retry; if versions load but the profile does not, the mirror is usually down."
        UiText.STEP_LEGACY_FABRIC_WRITE_JSON -> "Writing the version json"
        UiText.STEP_LEGACY_FABRIC_WRITE_JSON_HINT -> "Check that the game folder is writable and the disk is not full, then retry."
        UiText.STEP_LEGACY_FABRIC_LIBRARIES -> "Downloading Legacy Fabric libraries"
        UiText.STEP_LEGACY_FABRIC_LIBRARIES_HINT -> "Clicking again skips what is already downloaded; if one library keeps failing, try another download source."
        UiText.STEP_FORGE_VERSIONS -> "Looking up Forge versions"
        UiText.STEP_FORGE_VERSIONS_HINT -> "Check your network and retry; Forge's version list is at files.minecraftforge.net."
        UiText.STEP_FORGE_INSTALLER -> "Downloading the Forge installer"
        UiText.STEP_FORGE_INSTALLER_HINT -> "The installer comes from Forge itself; a failed download is usually the network, so just retry — finished parts are reused."
        UiText.STEP_FORGE_PREPARE -> "Preparing the launcher profiles"
        UiText.STEP_FORGE_PREPARE_HINT -> "Check that the game folder is writable; launcher_profiles.json is your own file and is never overwritten."
        UiText.STEP_FORGE_RUN -> "Running the Forge installer"
        UiText.STEP_FORGE_RUN_HINT -> "The installer runs for about three minutes and the log shows where it stalls; on a timeout or non-zero exit, retry or pick an older Forge."
        UiText.STEP_FORGE_VERIFY -> "Checking the install result"
        UiText.STEP_FORGE_VERIFY_HINT -> "The installer said success but produced no json; check the log — a full disk or antivirus blocking does this."
        UiText.STEP_FORGE_CLIENT_JAR -> "Filling in the version jar"
        UiText.STEP_FORGE_CLIENT_JAR_HINT -> "If the vanilla jar is missing, install vanilla once; filling in only copies the vanilla client jar over."
        UiText.STEP_NEOFORGE_VERSIONS -> "Looking up NeoForge versions"
        UiText.STEP_NEOFORGE_VERSIONS_HINT -> "Check your network and retry; NeoForge's version list is at maven.neoforged.net."
        UiText.STEP_NEOFORGE_INSTALLER -> "Downloading the NeoForge installer"
        UiText.STEP_NEOFORGE_INSTALLER_HINT -> "The installer comes from NeoForge itself; a failed download is usually the network, so just retry — finished parts are reused."
        UiText.STEP_NEOFORGE_VERIFY_TARGET -> "Re-checking the target game version"
        UiText.STEP_NEOFORGE_VERIFY_TARGET_HINT -> "The vanilla version inside the installer does not match the one you picked; choose a NeoForge version that matches."
        UiText.STEP_NEOFORGE_PREPARE -> "Preparing the launcher profiles"
        UiText.STEP_NEOFORGE_PREPARE_HINT -> "Check that the game folder is writable; launcher_profiles.json is your own file and is never overwritten."
        UiText.STEP_NEOFORGE_PREPARE_LIBS -> "Pre-fetching NeoForge libraries"
        UiText.STEP_NEOFORGE_PREPARE_LIBS_HINT -> "Pre-fetching only saves the installer some waiting; failure is not fatal — retry or let the installer download them."
        UiText.STEP_NEOFORGE_RUN -> "Running the NeoForge installer"
        UiText.STEP_NEOFORGE_RUN_HINT -> "The installer runs for a few minutes and the log shows where it stalls; on a timeout or non-zero exit, retry."
        UiText.STEP_NEOFORGE_VERIFY -> "Checking the install result"
        UiText.STEP_NEOFORGE_VERIFY_HINT -> "The installer said success but produced no json; check the log — a full disk or antivirus blocking does this."
        UiText.STEP_NEOFORGE_CLIENT_JAR -> "Filling in the version jar"
        UiText.STEP_NEOFORGE_CLIENT_JAR_HINT -> "If the vanilla jar is missing, install vanilla once; filling in only copies the vanilla client jar over."

    // ---- 诊断页与网络诊断文本（docs/73 H3 第四批）----

        UiText.DIAG_TITLE -> "Diagnostics"
        UiText.DIAG_INTRO -> "This page only lays out what a bug report needs; it changes nothing. Copy the whole block below when reporting a problem."
        UiText.DIAG_COPY -> "Copy diagnostics"
        UiText.DIAG_COLLECTING -> "Detecting…"
        UiText.DIAG_RECOLLECT -> "Collect again"
        UiText.DIAG_PACKING -> "Packing…"
        UiText.DIAG_EXPORT -> "Export bundle"
        UiText.DIAG_NET_BUSY -> "Diagnosing…"
        UiText.DIAG_NET_START -> "Run network check"
        UiText.DIAG_NET_UNAVAILABLE -> "This screen has no network probe, so the button is greyed out."
        UiText.DIAG_SECTION_SYSTEM -> "System"
        UiText.DIAG_SECTION_GAME_ROOT -> "Game folder"
        UiText.DIAG_SECTION_JAVA -> "Java runtime"
        UiText.DIAG_SECTION_NET -> "Network"
        UiText.DIAG_SECTION_ACCOUNT -> "Signed-in accounts"
        UiText.DIAG_SECTION_CRASH -> "Latest crash"
        UiText.DIAG_PASTE_TITLE -> "Copyable block"
        UiText.DIAG_LABEL_LAUNCHER -> "Launcher"
        UiText.DIAG_LABEL_JAVA_SELF -> "Java (the launcher runs on it)"
        UiText.DIAG_LABEL_USER_HOME -> "Home folder"
        UiText.DIAG_LABEL_ROOT -> "Root folder"
        UiText.DIAG_LABEL_IS_GAME_DIR -> "Is this a game folder?"
        UiText.DIAG_YES -> "Yes"
        UiText.DIAG_MISSING -> "Missing"
        UiText.DIAG_LABEL_INSTANCES -> "Registered versions"
        UiText.DIAG_LABEL_SETTINGS_ROOT -> "Default folder in settings"
        UiText.DIAG_LABEL_RESULT -> "Result"
        UiText.DIAG_DETECTING -> "Still detecting…"
        UiText.DIAG_NONE_FOUND -> "None found"
        UiText.DIAG_LABEL_HEADLINE -> "Verdict"
        UiText.DIAG_LABEL_COUNTS -> "Counts"
        UiText.DIAG_LABEL_FILE -> "File"
        UiText.DIAG_LABEL_SIZE -> "Size"
        UiText.DIAG_LABEL_DESCRIPTION -> "Description"
        UiText.DIAG_LABEL_FIRST_EXCEPTION -> "First exception"
        UiText.DIAG_COPY_DONE -> "Copied: paste it anywhere — chat or an issue both work."
        UiText.DIAG_SAVE_TITLE -> "Where to save the bundle"
        UiText.DIAG_NO_PROBE -> "This screen has no network probe, so nothing can be diagnosed."
        UiText.DIAG_CANCELED -> "The check was cancelled."
        UiText.DIAG_NET_DONE -> "Network check finished."
        UiText.DIAG_ACCOUNT_NONE -> "No account signed in; the offline identity is used at launch"
        UiText.DIAG_CRASH_NONE -> "No crash-reports under this version folder"
        UiText.NET_HEADLINE_UNTESTED -> "Not tested yet - run a check first."
        UiText.NET_HEADLINE_HEALTHY -> "Network looks fine."
        UiText.NET_FINDING_ALL_FAILED_TITLE -> "No hostname resolves"
        UiText.NET_FINDING_ALL_FAILED_DETAIL -> "This usually means local DNS or the whole network is down, not one site. First confirm a page opens in a browser; if it does but nothing resolves here, the launcher probably sits in a different network environment than the browser (the browser may use a proxy while this does not)."
        UiText.NET_FINDING_HOST_TOGETHER_DETAIL -> "Failed together with the other hostnames, so it is the same network problem."
        UiText.NET_FINDING_HOST_ALONE_DETAIL -> "Other hostnames resolve but this one does not: the name may be mistyped, or it may be blocked. Try another download source (Settings -> Downloads -> prefer a domestic mirror)."
        UiText.NET_PROXY_DIRECT_TITLE -> "Direct connection, no system proxy"
        UiText.NET_PROXY_DIRECT_DETAIL -> "Requests go straight out. If this machine actually needs a proxy to reach the internet, that is why downloads stall."
        UiText.NET_PROXY_SYSTEM_DETAIL -> "When the proxy is down or does not know Mojang and mirror addresses, downloads hang on connect. Confirm the program on that port is alive; if no proxy is needed, turn the system proxy off and retry."
        UiText.NET_PROXY_UNKNOWN_TITLE -> "Proxy settings unreadable"
        UiText.NET_PROXY_UNKNOWN_BLANK_DETAIL -> "The system reported no proxy. Downloads still try a direct connection."
        UiText.NET_FINDING_HEALTHY_TITLE -> "Network looks fine"
        UiText.NET_FINDING_HEALTHY_DETAIL -> "Hostnames resolve and the proxy settings are sane."
        UiText.NET_COUNTS_UNTESTED -> "Not tested yet."
        UiText.NET_COUNTS_NONE -> "No problems found."
        UiText.NET_LEVEL_PROBLEM -> "Problem"
        UiText.NET_LEVEL_WARN -> "Warning"
        UiText.NET_LEVEL_OK -> "OK"
        UiText.NET_LINE_LABEL_OK -> "OK"
        UiText.NET_LINE_LABEL_WARN -> "Has warnings"
        UiText.INSTALL_BUSY_HINT -> "Another long task is running; wait for it to finish."
        UiText.INSTALL_CANCELED_NOTE -> "Canceled. Files already downloaded are kept; starting again skips whatever passed its check."
        UiText.IMPORT_CANCELED_REASON -> "Import canceled"
        UiText.IMPORT_CHECKING_VERSIONS -> "Checking versions..."
        UiText.IMPORT_READING_ARCHIVE -> "Reading the archive..."
        UiText.IMPORT_NO_MANIFEST_FOR_SOURCE -> "This source has no file list to offer."
        UiText.LINK_TC_TITLE -> "Terracotta link (cross-network)"
        UiText.LINK_TC_STATUS_PICK_ROOT -> "Pick the game folder above first"
        UiText.LINK_TC_STATUS_NOT_INSTALLED -> "Not installed"
        UiText.LINK_TC_INTRO -> "Use it when you are not on the same network: one machine hosts, you send the room code to a friend, and the friend enters it to join. Traffic goes through Terracotta's own relay and hole punching, so neither side has to touch a router."
        UiText.LINK_TC_NEED_ROOT -> "First fill in the game folder in “Let a friend connect to you” above; Terracotta is installed under the platypus folder there."
        UiText.LINK_TC_WHY_NOT_BUNDLED -> "Why the launcher does not ship it: Terracotta is AGPL-3.0 while Platypus is Apache-2.0 and publishes binaries, so bundling Terracotta's binary would trigger the copyleft terms. This page only downloads it for you; you install your own copy."
        UiText.LINK_TC_ACTION_INSTALL -> "Install / update Terracotta"
        UiText.LINK_TC_ACTION_CHECK_UPDATE -> "Check for updates"
        UiText.LINK_TC_ACTION_HOST -> "Create room"
        UiText.LINK_TC_ACTION_RESET -> "Reset"
        UiText.LINK_TC_ACTION_SHUTDOWN -> "Stop Terracotta"
        UiText.LINK_TC_ROOM_CODE -> "Room code"
        UiText.LINK_TC_COPY_ROOM_CODE -> "Copy room code"
        UiText.LINK_TC_DIRECT_ADDR -> "Direct address"
        UiText.LINK_TC_COPY_DIRECT_ADDR -> "Copy direct address"
        UiText.LINK_TC_HOST_NO_DIRECT -> "The host side has no direct address worth sending: the one Terracotta reports for the host is a loopback address on the host machine, so a guest cannot reach it. What you send your friend is the room code above."
        UiText.LINK_TC_JOIN_LABEL -> "Your friend's room code (U/XXXX-XXXX-XXXX-XXXX)"
        UiText.LINK_TC_ACTION_JOIN -> "Join room"
        UiText.LINK_TC_HOWTO -> "Hosting needs you to press Esc → “Open to LAN” → “Start” in the game first; only then does Terracotta get the world. Once connected, open “Multiplayer” in the game and double-click “Terracotta lobby”."
        UiText.LINK_TC_BUSY_INSTALL -> "Installing Terracotta…"
        UiText.LINK_TC_BUSY_HOST -> "Creating room…"
        UiText.LINK_TC_BUSY_RESET -> "Resetting…"
        UiText.LINK_TC_BUSY_SHUTDOWN -> "Stopping Terracotta…"
        UiText.LINK_TC_BUSY_UPDATE -> "Updating Terracotta…"
        UiText.LINK_TC_BUSY_JOIN -> "Joining room…"
        UiText.LINK_TC_RESET_DONE -> "Reset done; the current room code is no longer valid."
        UiText.LINK_TC_SHUTDOWN_DONE -> "Terracotta has been asked to shut down; the room code is no longer valid and the in-game link will drop."
        UiText.LINK_TC_NOT_INSTALLED_HINT -> "Status: Terracotta is not installed. Click “Install / update Terracotta” to download it (about 8 MB)."
        UiText.LINK_TC_NOT_INSTALLED_START -> "Terracotta is not installed yet: click “Install / update Terracotta” to download it (about 8 MB)."
        UiText.LINK_TC_REQUEST_CANCELLED -> "Terracotta request cancelled"
        UiText.LINK_TC_CANCELLED -> "Cancelled; nothing changed on the Terracotta side."
        UiText.LINK_TC_CANNOT_REACH -> "Cannot reach Terracotta"
        UiText.LINK_TC_VERSION_UNKNOWN -> "version unknown"
        UiText.LINK_TC_STAGE_WAITING -> "Idle"
        UiText.LINK_TC_STAGE_HOST_SCANNING -> "Waiting for the game to open to LAN"
        UiText.LINK_TC_STAGE_HOST_STARTING -> "Creating the room"
        UiText.LINK_TC_STAGE_HOST_OK -> "Room ready"
        UiText.LINK_TC_STAGE_GUEST_CONNECTING -> "Connecting to the room"
        UiText.LINK_TC_STAGE_GUEST_STARTING -> "Hole punching"
        UiText.LINK_TC_STAGE_GUEST_OK -> "Connected"
        UiText.LINK_TC_STAGE_EXCEPTION -> "Failed"
        UiText.LINK_TC_STAGE_IDLE_NOT_RUNNING -> "Not running"
        UiText.LINK_TC_DIFFICULTY_EASIEST -> "Network is excellent"
        UiText.LINK_TC_DIFFICULTY_SIMPLE -> "Network is good"
        UiText.LINK_TC_DIFFICULTY_MEDIUM -> "Network is average; it may take a few extra seconds"
        UiText.LINK_TC_DIFFICULTY_TOUGH -> "Network is poor; the connection may fail"
        UiText.LINK_TC_DIFFICULTY_EVALUATING -> "Assessing the network"
        UiText.LINK_TC_EXCEPTION_PEER_GONE -> "Cannot reach the host (they may have closed the room or gone offline, or the network is restricted)."
        UiText.LINK_TC_EXCEPTION_HOST_LEFT -> "The host closed the connection."
        UiText.LINK_TC_EXCEPTION_LOCAL_CRASH -> "This machine's networking component crashed. Try once more; if it keeps failing, use a different way to play together."
        UiText.LINK_TC_EXCEPTION_PEER_CRASH -> "The host's networking component crashed. Ask them to reopen the room."
        UiText.LINK_TC_EXCEPTION_HOST_GAME_CLOSED -> "The game on the host side is closed (they left the world or quit)."
        UiText.LINK_TC_EXCEPTION_CODE_MISMATCH -> "The room code or version does not match. Make sure both sides run the same version."
        UiText.LINK_TC_EXCEPTION_UNKNOWN -> "Unknown error. Check Terracotta's log."
        UiText.LINK_TC_CODE_FORMAT -> "Wrong room code format: expected U/XXXX-XXXX-XXXX-XXXX, 21 characters in total."
        UiText.LINK_TC_CODE_CHECKSUM -> "The room code checksum does not match; one character may have been mistyped. Check it and try again."
        UiText.LINK_TC_NOTE_HOST_ENDED -> "The room has ended (the game may have been closed or the world left). Hosting again produces a new room code."
        UiText.LINK_TC_NOTE_GUEST_ENDED -> "The host disconnected (they may have closed the game or left the world). You can click “Join” once more; if it still fails, ask the host for a new room code."
        UiText.LINK_TC_STATUS_NOT_RUNNING -> "Status: Terracotta is not running (it starts automatically when you click “Create room” or “Join room”)."
        UiText.LINK_TC_STATUS_IDLE -> "Status: idle. You can create or join a room."
        UiText.LINK_TC_STATUS_HOST_SCANNING -> "Status: waiting for the game to open to LAN — switch to the game and press Esc → “Open to LAN” → “Start”."
        UiText.LINK_TC_STATUS_STARTED_NO_ROOM -> "Status: Terracotta is running but there is no room yet — click “Create room” or “Join room” to start."
        UiText.LINK_TC_STATUS_GUEST_OK -> "Connected! Open “Multiplayer” in the game and double-click “Terracotta lobby”."
        UiText.LINK_TC_WAITING_FOR_LAN -> "Waiting: switch to the game, press Esc → “Open to LAN” → “Start”; the room code appears shortly after."
        UiText.JAVA_NO_BACKEND -> "The backend is not wired up, so the Java list cannot be read."
        UiText.JAVA_NO_ROOT -> "Cannot tell where the launcher lives, and no game folder is set — there is nowhere to put a managed runtime."
        UiText.JAVA_CATALOG_EMPTY -> "The list has no downloadable runtime for this machine. Either the network is down or the official site offers none for this platform."
        UiText.JAVA_RUNTIME_CARD_TITLE -> "Java runtimes"
        UiText.JAVA_RUNTIME_CARD_DESC -> "The launcher can download official runtimes into its own java/ folder (in the portable build, that is the folder you unpacked)."
        UiText.JAVA_RUNTIME_CARD_HINT -> "Pick a version and download it; rows already installed are marked. You never have to look for java.exe yourself. " +
            "Java installed elsewhere (PATH, JAVA_HOME, another launcher's runtime) is not listed here, but it is found automatically when starting."
        UiText.JAVA_READING_CATALOG -> "Reading the official list…"
        UiText.JAVA_NEED_CARD_TITLE -> "Java needed per version"
        UiText.JAVA_NEED_CARD_DESC -> "Worked out from the major version each instance needs. Versions one Java can cover share a row, so you do not have to open them one by one."
        UiText.JAVA_NO_INSTANCES -> "No version registered yet. Install one on the Launch page and there will be something to work out here."
        UiText.JAVA_DETECTED_CARD_TITLE -> "Java found on this machine"
        UiText.JAVA_DETECTED_CARD_DESC -> "Starting a game picks from these; the managed versions above are used only when none matches."
        UiText.JAVA_REDETECT -> "Detect again"
        UiText.JAVA_DETECTING -> "Detecting…"
        UiText.JAVA_NONE_DETECTED -> "Nothing detected. A managed runtime downloaded above shows up here."
        UiText.JAVA_DELETE -> "Delete"
        UiText.JAVA_DELETING -> "Deleting…"
        UiText.JAVA_DELETE_TITLE -> "Delete this Java?"
        UiText.JAVA_DELETE_FAILED -> "Could not delete this Java. It may not be one of the launcher's, or a file is in use — close the game and try again."
        UiText.JAVA_DELETE_CANCEL -> "Cancel"
        UiText.JAVA_DIAG_CARD_TITLE -> "Java environment check"
        UiText.JAVA_DIAG_CARD_DESC -> "Goes through the list above once more asking whether each one works: is the path still there, are the bits right, is the version the instances need present."
        UiText.JAVA_LEVEL_PROBLEM -> "Problem"
        UiText.JAVA_LEVEL_WARN -> "Warning"
        UiText.JAVA_LEVEL_OK -> "OK"
        UiText.JAVA_DOWNLOADING -> "Downloading…"
        UiText.JAVA_INSTALLED -> "Installed"
        UiText.JAVA_DOWNLOAD -> "Download"
        UiText.JAVA_ENOUGH -> "Good enough"
        UiText.JAVA_COUNTS_NONE -> "No Java detected yet."
        UiText.JAVA_DIAG_CLEAN -> "No problems found."
        UiText.EXPORT_TITLE -> "Export as modpack"
        UiText.EXPORT_BACK -> "← Back to details"
        UiText.EXPORT_PICK_TITLE -> "Export modpack to"
        UiText.EXPORT_FORMAT_CARD -> "Pack format"
        UiText.EXPORT_FORMAT_MIX_HINT -> "The two formats cannot be mixed: a reader that sees modrinth.index.json treats the pack as a Modrinth one, and a loader version that does not match fails the whole import."
        UiText.EXPORT_FORMAT_MCBBS_NOTE -> "HMCL and PCL both read it, and every file ships inside the pack, so it installs offline. The pack ends up fairly large."
        UiText.EXPORT_FORMAT_MRPACK_NOTE -> "Modrinth pack. Recognised mods keep only a download address, so the pack stays small; unrecognised ones still go inside."
        UiText.EXPORT_FORMAT_CURSE_NOTE -> "CurseForge pack. Only manifest.json is written; mods, configs and resource packs all ship inside, so it installs offline. Same size as MCBBS."
        UiText.EXPORT_CATEGORY_CARD -> "What goes in"
        UiText.EXPORT_INFO_CARD -> "Pack info"
        UiText.EXPORT_NAME_LABEL -> "Modpack name"
        UiText.EXPORT_VERSION_LABEL -> "Version"
        UiText.EXPORT_VERSION_HINT -> "The number you give this pack; it is not the game version."
        UiText.EXPORT_AUTHOR_LABEL -> "Author (optional)"
        UiText.EXPORT_DESCRIPTION_LABEL -> "Description (optional)"
        UiText.EXPORT_MANIFEST_CARD -> "File list"
        UiText.EXPORT_COUNTING -> "Counting files…"
        UiText.EXPORT_EMPTY -> "The selected folders hold no files. Change the ticks above."
        UiText.EXPORT_EXPORTING -> "Exporting…"
        UiText.EXPORT_CHOOSE_TARGET -> "Choose a location and export"
        UiText.EXPORT_CANCEL -> "Cancel"
        UiText.EXPORT_PREPARING -> "Preparing…"
        UiText.EXPORT_DONE_TITLE -> "Export finished"
        UiText.EXPORT_OPEN_FOLDER -> "Open containing folder"
        UiText.EXPORT_OVERWRITE_TITLE -> "File already exists"
        UiText.EXPORT_OVERWRITE -> "Overwrite"
        UiText.EXPORT_CATEGORY_MODS_LABEL -> "Mods"
        UiText.EXPORT_CATEGORY_MODS_NOTE -> "jars and configs under mods/"
        UiText.EXPORT_CATEGORY_CONFIG_LABEL -> "Config"
        UiText.EXPORT_CATEGORY_CONFIG_NOTE -> "the whole config/ directory"
        UiText.EXPORT_CATEGORY_RESOURCE_PACKS_LABEL -> "Resource packs"
        UiText.EXPORT_CATEGORY_RESOURCE_PACKS_NOTE -> "resourcepacks/"
        UiText.EXPORT_CATEGORY_SHADER_PACKS_LABEL -> "Shader packs"
        UiText.EXPORT_CATEGORY_SHADER_PACKS_NOTE -> "shaderpacks/"
        UiText.EXPORT_CATEGORY_SAVES_LABEL -> "Saves"
        UiText.EXPORT_CATEGORY_SAVES_NOTE -> "saves/ (off by default: other people's worlds live there)"

        UiText.EXPORT_STEP_COLLECT -> "Collecting files"
        UiText.EXPORT_STEP_CHECK_MODRINTH -> "Checking with Modrinth"
        UiText.EXPORT_STEP_FINGERPRINT -> "Fingerprinting files"
        UiText.EXPORT_STEP_CHECK_CURSEFORGE -> "Checking with CurseForge"
        UiText.EXPORT_STEP_WRITE_ZIP -> "Writing the archive"
        UiText.EXPORT_STEP_HASH -> "Hashing files"
        UiText.EXPORT_STEP_DONE -> "Done"
        UiText.EXPORT_NETWORK_DOWN -> "network unreachable"
        UiText.EXPORT_OFFLINE_NOTE ->
            "Nothing was checked online; every file went into overrides/ " +
                "(the pack is bigger, but it no longer depends on download URLs)"
        UiText.EXPORT_CANCELLED -> "Export cancelled"
        UiText.EXPORT_DEFAULT_AUTHOR -> "Exported with Platypus Launcher"
        UiText.EXPORT_FORMAT_MCBBS_LABEL -> "MCBBS v2 (.zip)"
        UiText.EXPORT_FORMAT_CURSE_LABEL -> "CurseForge (.zip)"
        UiText.EXPORT_FORMAT_MRPACK_LABEL -> "Modrinth (.mrpack)"

        // ---- 设置 · 数据目录换盘（docs/73 H3 第二十七批）----
        UiText.SETTINGS_RELOCATE_TITLE -> "Move the game folder to another drive"
        UiText.SETTINGS_RELOCATE_SUBTITLE ->
            "Moves the whole game folder (versions, saves, mods, libraries) to another drive. " +
                "Copy only, never delete: the old folder stays exactly where it is, and you delete it yourself " +
                "once the new one launches the game."
        UiText.SETTINGS_RELOCATE_TARGET_LABEL -> "Move to (a new folder that is missing or empty)"
        UiText.SETTINGS_RELOCATE_PLACEHOLDER -> "e.g. E:\\mc"
        UiText.SETTINGS_RELOCATE_PICK_TITLE -> "Choose the new location"
        UiText.SETTINGS_RELOCATE_CHECK -> "Check"
        UiText.SETTINGS_RELOCATE_START -> "Start moving"
        UiText.SETTINGS_RELOCATE_NO_ROOT -> "No game folder is set yet, so there is nothing to move."
        UiText.SETTINGS_RELOCATE_PICK_FIRST -> "Pick a new location first."
        UiText.SETTINGS_RELOCATE_SCANNING -> "Counting files…"
        UiText.SETTINGS_RELOCATE_COPYING -> "Copying…"
        UiText.SETTINGS_RELOCATE_COUNT_MISMATCH ->
            "Copied, but the two folders do not hold the same number of files. " +
                "The old folder was not touched at all: go look at what the new one is missing, " +
                "or compare it against the free space on that drive."
        UiText.SETTINGS_RELOCATE_CANCELLED -> "Move cancelled."
        UiText.SETTINGS_RELOCATE_BLOCKER_SAME_PATH ->
            "The old and the new location are the same folder, so there is nothing to move."
        UiText.SETTINGS_RELOCATE_BLOCKER_TARGET_INSIDE_SOURCE ->
            "The new location is inside the old folder. Copying would copy what was just copied, " +
                "over and over. Pick a different location."
        UiText.SETTINGS_RELOCATE_BLOCKER_SOURCE_INSIDE_TARGET ->
            "The old folder is inside the new location. After the move the new location would hold " +
                "the old folder as well, so you would end up with two copies. Pick a different location."
        UiText.SETTINGS_RELOCATE_BLOCKER_TARGET_IS_FILE ->
            "The new location already has a file with that name; it is not a folder."
        UiText.SETTINGS_RELOCATE_BLOCKER_NOT_EMPTY ->
            "The new location is not empty. Moving never overwrites what is already there: " +
                "pick an empty folder, or clear that one first."
        UiText.SETTINGS_RELOCATE_HINT_RETRY -> "Adjust the new location and try again. The old folder was not touched."
        UiText.SETTINGS_RELOCATE_HINT_CANNOT_CREATE ->
            "Check that this path is writable and that the drive is plugged in. The old folder was not touched."
        UiText.SETTINGS_RELOCATE_HINT_COPY_FAILED ->
            "The old folder was not touched. Fix the permissions or try another drive."

        UiText.ABOUT_TITLE -> "About"
        UiText.ABOUT_VERSION_LABEL -> "Version"
        UiText.ABOUT_CHANNEL_LABEL -> "Channel"
        UiText.ABOUT_CHANNEL_SHELL -> "Preview · open source (shell build, no download or search service)"
        UiText.ABOUT_CHANNEL_PREVIEW -> "Preview (Platypus Preview)"
        UiText.ABOUT_CHANNEL_STABLE -> "Stable (Platypus Launcher)"
        UiText.ABOUT_LICENSE_LABEL -> "License"
        UiText.ABOUT_REPO_LABEL -> "Repository"
        UiText.ABOUT_DISCLAIMER_TITLE -> "Disclaimer"
        UiText.ABOUT_DOWNLOAD_TITLE -> "How to download"
        UiText.ABOUT_DOWNLOAD_INTRO ->
            "Ready-to-run builds live on the releases page; the repository only holds the source. " +
                "Desktop (Windows / Linux) and Android are on that same page."
        UiText.ABOUT_DOWNLOAD_DESKTOP ->
            "Desktop ships two lines. The stable build is complete: the app ID and the service address " +
                "are baked in, so it works online right after installing. The preview build that gets " +
                "published is a shell — you fill in the app ID and the download address yourself, and " +
                "they are remembered, so upgrading does not wipe them."
        UiText.ABOUT_DOWNLOAD_ANDROID ->
            "Android is mainly the stable line; the other line is the preview (that is, the open-source " +
                "one), which publishes source only and no installer — build it yourself if you want it."
        UiText.ABOUT_OPEN_RELEASES -> "Open the releases page"
        UiText.ABOUT_NO_URL -> "There is no address here."
        UiText.ABOUT_CREDITS_TITLE -> "Open source credits"
        UiText.ABOUT_DONATE_TITLE -> "Support the authors"
        UiText.ABOUT_DONATE_INTRO ->
            "These are the entry points each original author published themselves. This launcher took " +
                "its design cues from their work — if it serves you well, support them directly."
        UiText.ABOUT_DONATE_GO -> "Support"
        UiText.ABOUT_SELF_TITLE -> "This project"
        UiText.ABOUT_SELF_DONATE -> "Support Platypus"
        UiText.ABOUT_KIND_CODE ->
            "Code from these projects was reused here. Copyright stays with the original authors and the " +
                "code is used under each of their licenses; this project's own changes ship under Apache-2.0."
        UiText.ABOUT_KIND_REFERENCE ->
            "Only their docs, issues and source were read, to understand how the problem was solved; the " +
                "code here was written from scratch. No GPL or proprietary code from these projects was copied in."
        UiText.ABOUT_KIND_SPEC ->
            "Only public interfaces, data formats or community conventions are used; no code of theirs is " +
                "linked or modified."
        UiText.ABOUT_KIND_LIBRARY ->
            "Third-party libraries and assets needed at runtime. Each keeps its own copyright and license; " +
                "assets that the user downloads themselves are not bundled in the installer."
        UiText.CREDIT_KIND_CODE -> "Code reused"
        UiText.CREDIT_KIND_REFERENCE -> "Design reference (no code used)"
        UiText.CREDIT_KIND_SPEC -> "Formats and protocols"
        UiText.CREDIT_KIND_LIBRARY -> "Runtime dependencies and assets"
        UiText.SCHED_CARD_TITLE -> "Backups and schedule"
        UiText.SCHED_BACKUP_TITLE -> "Whole-folder backup"
        UiText.SCHED_BACKUP_BUSY -> "Backing up…"
        UiText.SCHED_BACKUP_NOW -> "Back up now"
        UiText.SCHED_RESTART_TITLE -> "Restart after a crash"
        UiText.SCHED_RESTART_OFF ->
            "Off by default. A server with a bad config crashes forever, and auto-restart just fills the log."
        UiText.SCHED_RESTART_UNLIMITED -> "no limit"
        UiText.SCHED_TASKS_TITLE -> "Run on a schedule"
        UiText.SCHED_TASKS_HINT ->
            "Time is 24-hour, like 04:00. Leave the command empty to restart the server at that moment."
        UiText.SCHED_TASK_AT_LABEL -> "Time"
        UiText.SCHED_TASK_COMMAND_LABEL -> "Command (empty = restart)"
        UiText.SCHED_TASK_DELETE -> "Remove"
        UiText.SCHED_TASK_BAD_TIME ->
            "This time is not readable, so this entry will never fire. Write it like 04:00."
        UiText.SCHED_TASK_ADD -> "Add one"
        UiText.GROUP_DIALOG_HINT ->
            "Name the group whatever you like, such as “1.20 multiplayer” or “modded combat”. " +
                "An empty name means no group. Grouping only changes how this page is laid out; no file on disk is touched."
        UiText.GROUP_BATCH_TITLE -> "Group several"
        UiText.GROUP_BATCH_HINT ->
            "Tick the instances to group together and type a group name. An empty name removes them " +
                "from their group. Grouping only changes how this page is laid out; no file on disk is touched."
        UiText.GROUP_KNOWN_HEADER -> "Existing groups:"
        UiText.GROUP_SELECT_ALL -> "Select all"
        UiText.GROUP_CLEAR -> "Clear"
        UiText.GROUP_SAVE -> "Save"
        UiText.GROUP_CANCEL -> "Cancel"
        UiText.GROUP_MERGE_HINT -> "Typing an existing group name merges into it:"
        UiText.GROUP_ENTRY_LABELED -> "Group"
        UiText.GROUP_RENAME_TITLE -> "Rename"
        UiText.GROUP_RENAME_HINT -> "The instances in this group get the new name together."
        UiText.APP_CLOSE_HIDE_TO_BODY ->
            "Pick \u201cHide to tray\u201d and the game keeps running in the background; double-click the tray " +
                "icon to bring the launcher back. To let it exit cleanly, pick \u201cStop the game and quit\u201d \u2014 " +
                "that one sends the game its own shutdown so it can save first."
        UiText.APP_CLOSE_NO_TRAY_BODY ->
            "Pick \u201cQuit the launcher only\u201d and the games keep running in the background, but once the " +
                "launcher exits it no longer knows about them \u2014 you will not see these entries next time, and " +
                "stopping them means finding java in the task manager. To let them exit cleanly, pick " +
                "\u201cStop the game and quit\u201d: that one sends the game its own shutdown so it can save first."
        UiText.APP_CLOSE_KEEP_OPEN -> "Stay here"
        UiText.APP_CLOSE_HIDE_TO_TRAY -> "Hide to tray"
        UiText.APP_CLOSE_QUIT_ONLY -> "Quit launcher only"
        UiText.APP_CLOSE_STOP_GAMES -> "Stop the game and quit"
        UiText.APP_RUNNING_NONE -> "Nothing is running right now"
        UiText.APP_RUNNING_TASKS_HEADER -> "Background tasks"
        UiText.APP_RUNNING_CANCEL_HINT ->
            "Cancel from the page that started it: mods under \u201cDownload \u2192 Mods\u201d, modpacks under " +
                "\u201cDownload \u2192 Modpacks\u201d, servers under \u201cMultiplayer\u201d."
        UiText.APP_RUNNING_GO_LAUNCH -> "Go to Launch"
        UiText.APP_RUNNING_OK -> "Got it"
        UiText.APP_RUNNING_LATER -> "Not now"
        UiText.APP_SEARCH_TOOLTIP -> "Search  \u00b7  Ctrl+F"

        UiText.UPDATE_TITLE -> "Updates"
        UiText.UPDATE_STATUS_UP_TO_DATE -> "Up to date"
        UiText.UPDATE_STATUS_CHECKING -> "Checking\u2026"
        UiText.UPDATE_STATUS_AVAILABLE -> "New version"
        UiText.UPDATE_STATUS_FAILED -> "Check failed"
        UiText.UPDATE_IDLE -> "Not checked yet."
        UiText.UPDATE_DOWNLOAD_ZIP -> "Download .zip"
        UiText.UPDATE_OPEN_RELEASES -> "Open releases"
        UiText.UPDATE_CHECK_AGAIN -> "Check again"
        UiText.UPDATE_CHECK_NOW -> "Check for updates"
        UiText.UPDATE_SELF_REPLACE_NOTE ->
            "The launcher never replaces itself: downloading and installing are up to you; " +
                "reopen it after installing to run the new version."
        UiText.UPDATE_SIZE_UNKNOWN -> "Size unknown"
        UiText.ADOPT_NEED_DIR -> "Pick an existing server folder first."
        UiText.ADOPT_CHECK_CANCELLED -> "The check was cancelled."
        UiText.ADOPT_NO_BACKEND -> "The backend is not wired up, so adopting cannot be recorded."
        UiText.ADOPT_CANCELLED -> "Adoption was cancelled."
        UiText.ADOPT_TITLE -> "Adopt an existing server"
        UiText.ADOPT_INTRO ->
            "You already have a server folder (copied from a friend, or one you set up before): " +
                "register it here instead of downloading it again. Detection is read-only; the only " +
                "write is a backup copy of the original start script \u2014 the original is not touched."
        UiText.ADOPT_DIR_LABEL -> "Server folder (contains server.jar or start.bat)"
        UiText.ADOPT_DIR_PLACEHOLDER -> "e.g. D:\\mc-server"
        UiText.ADOPT_PICK_DIR -> "Choose a server folder"
        UiText.ADOPT_PICK_BUTTON -> "Choose\u2026"
        UiText.ADOPT_CHECK -> "Check"
        UiText.ADOPT_ADOPT -> "Adopt"
        UiText.SHOTS_TITLE -> "Screenshots"
        UiText.SHOTS_INTRO ->
            "Click one to open it in the system image viewer. The launcher never deletes screenshots " +
                "\u2014 delete them in your file manager instead, so they can still be restored from the recycle bin."
        UiText.SHOTS_DIR_TITLE -> "Screenshots folder"
        UiText.SHOTS_DIR_OPENED -> "Opened the screenshots folder."
        UiText.SHOTS_OPEN_DIR -> "Open screenshots folder"
        UiText.SHOTS_READING -> "Reading the screenshots folder"
        UiText.SHOTS_READING_ELLIPSIS -> "Reading the screenshots folder\u2026"
        UiText.SHOTS_UNREADABLE ->
            "Could not read the screenshots folder. Click \u201cRefresh\u201d in a moment to try again."
        UiText.SHOTS_NONE_TITLE -> "No screenshots yet"
        UiText.SHOTS_NONE_BODY ->
            "Press F2 in game to take one, then click \u201cRefresh\u201d here to see it."
        UiText.SHOTS_EMPTY_TITLE -> "Empty"
        UiText.SHOTS_EMPTY_BODY -> "The screenshots folder exists but holds no images."
        UiText.SHOTS_GROUP_HINT -> "Grouped by capture time, newest first."
        UiText.SHOTS_CANNOT_OPEN -> "Cannot open"
        UiText.SHOTS_TODAY -> "Today"
        UiText.SHOTS_YESTERDAY -> "Yesterday"

        // ---- 复制实例对话框 · 多人服务器列表页 · 查服务器卡（docs/73 H3 第三十四批）----
        UiText.COPY_TITLE -> "Copy this instance?"
        UiText.COPY_ID_LABEL -> "Version name for the new instance (leave blank to number it)"
        UiText.COPY_SCOPE_TITLE -> "What to carry over"
        UiText.COPY_SCOPE_VERSION_ONLY_LABEL -> "Version files only"
        UiText.COPY_SCOPE_VERSION_ONLY_DETAIL -> "mods/ and saves/ stay behind; the new instance starts clean."
        UiText.COPY_SCOPE_WITH_SAVES_LABEL -> "Saves too"
        UiText.COPY_SCOPE_WITH_SAVES_DETAIL -> "saves/ comes along. Mods, config and resource packs do not."
        UiText.COPY_SCOPE_WITH_DATA_LABEL -> "Saves and mods"
        UiText.COPY_SCOPE_WITH_DATA_DETAIL -> "saves/, mods/, config/, resourcepacks/ and shaderpacks/ come along. Logs and screenshots do not."
        UiText.COPY_PROGRESS_FILES -> "Copying version files…"
        UiText.COPY_BUSY -> "Copying…"
        UiText.COPY_CONFIRM -> "Copy"
        UiText.COPY_RESULT_VERSION_ONLY -> "Only version files were carried over."
        UiText.SLIST_TITLE -> "Multiplayer servers"
        UiText.SLIST_CARD_TITLE -> "Servers"
        UiText.SLIST_READING -> "Reading servers.dat"
        UiText.SLIST_READING_ELLIPSIS -> "Reading servers.dat…"
        UiText.SLIST_ADD -> "Add one"
        UiText.SLIST_SAVING -> "Saving…"
        UiText.SLIST_DIR_OPENED -> "Game folder opened."
        UiText.SLIST_OPEN_DIR -> "Open game folder"
        UiText.SLIST_DIRTY -> "There are unsaved changes."
        UiText.SLIST_NAME_LABEL -> "Name"
        UiText.SLIST_ADDR_LABEL -> "Address (host or host:port)"
        UiText.SLIST_DELETE -> "Delete"
        UiText.SLIST_SUMMARY_EMPTY -> "This version has no servers yet. Add one below and the game can connect to it next time."
        UiText.SLIST_ADDR_EMPTY -> "The address is empty."
        UiText.SLIST_ADDR_BROKEN -> "This address does not give a host and port. Write host or host:port; IPv6 needs brackets, for example [::1]:25565."
        UiText.SLIST_NOTICE_CANCELLED -> "Nothing was written; the file on disk is unchanged."
        UiText.SRVSTATUS_TITLE -> "Look up a server"
        UiText.SRVSTATUS_INTRO -> "Type an address to see whether it is up, how many players are on, what the MOTD says and how much latency it has. This uses the game's own status protocol, not local DNS — that lives under More → Diagnostics."
        UiText.SRVSTATUS_ADDR_LABEL -> "Server address"
        UiText.SRVSTATUS_BUSY -> "Querying…"
        UiText.SRVSTATUS_QUERY -> "Query"
        UiText.SRVSTATUS_PARSE_ERROR -> "That address is not right. Write play.example.com or play.example.com:25566; IPv6 needs brackets, for example [::1]:25565."
        UiText.SRVSTATUS_NO_IMPL -> "This screen has no server query implementation."
        UiText.SRVSTATUS_NO_IMPL_HINT -> "Only the desktop build provides it; if this is the desktop build, the backend is not wired up."
        UiText.SRVSTATUS_PLAYERS_UNKNOWN -> "Player count not reported"
        UiText.SRVSTATUS_MOTD_EMPTY -> "This server does not set a MOTD."
        UiText.SRVSTATUS_CANCELLED -> "The query was cancelled; nothing changed on the server."

        UiText.LOG_TITLE -> "Log"
        UiText.LOG_LEVEL_ANY -> "Any level"
        UiText.LOG_KEYWORD_LABEL -> "Keyword"
        UiText.LOG_CLEAR -> "Clear filters"
        UiText.LOG_SOURCE_ALL_OPTION -> "All sources"

        UiText.COMP_HINT_ENABLED -> "Enabled · click this row to disable it"
        UiText.COMP_HINT_DISABLED -> "Disabled · click this row to enable it"
        UiText.COMP_DISABLE -> "Disable"
        UiText.COMP_ENABLE -> "Enable"
        UiText.COMP_DELETE -> "Delete"
        UiText.COMP_DELETE_BODY ->
            "The file is deleted outright, not moved to the recycle bin. If you only want it out of " +
                "the way for now, use Disable instead — disabling just renames the file, the game " +
                "stops loading it, and you can turn it back on at any time."
        UiText.COMP_DELETE_FILE -> "Delete file"
        UiText.COMP_CANCEL -> "Cancel"
        UiText.COMP_COLLAPSE -> "Collapse"
        UiText.COMP_EXPAND -> "Expand"
        UiText.COMP_DISABLED_NOTE ->
            "Disabled means a .disabled suffix is appended to the file name, so the game skips it. " +
                "Click the row or Enable on the right to bring it back."

        UiText.CONSOLE_TITLE_STARTING -> "Server console · starting"
        UiText.CONSOLE_TITLE_RUNNING -> "Server console · running"
        UiText.CONSOLE_TITLE_STOPPED -> "Server console · stopped"
        UiText.CONSOLE_STOP -> "Stop"
        UiText.CONSOLE_NO_OUTPUT -> "No output yet."
        UiText.CONSOLE_INPUT_PLACEHOLDER -> "Type a server command, e.g. list / say hi / op <player>"
        UiText.CONSOLE_SEND -> "Send"
        UiText.CONSOLE_COMMON_HINTS ->
            "Common: list shows who is online · say broadcasts · op <player> grants admin · " +
                "stop shuts the server down (same as Stop above)"

        UiText.NEWS_TITLE -> "News"
        UiText.NEWS_REFRESH -> "Refresh"
        UiText.NEWS_INTRO ->
            "Official announcements, filtered to the ones about the Java edition. " +
                "Read more opens the original in your browser."
        UiText.NEWS_LOADING_ACCESSIBLE -> "Loading news"
        UiText.NEWS_LOADING -> "Loading news…"
        UiText.NEWS_FAIL_TITLE -> "Could not load news"
        UiText.NEWS_FAIL_NOTE -> "This has nothing to do with launching the game; everything else still works."
        UiText.NEWS_FAIL_RETRY -> "Nothing came back this time. Try Refresh again."
        UiText.NEWS_EMPTY_TITLE -> "No news right now"
        UiText.NEWS_EMPTY_NOTE -> "The content site has no announcements about the Java edition. Check back later."
        UiText.NEWS_OPENED -> "Opened that announcement in your browser."
        UiText.NEWS_READ_MORE -> "Read more"

        UiText.ADVICE_HEADLINE_ONE -> "The server will not start, and the cause is fairly certain:"


        // ---- 第三十六批的键（英文）（docs/73 H3 第三十六批）----
        UiText.ARCHIVE_RESTORE_REGISTERED -> "It is already in the list; press Register to change its memory or Java settings."
        UiText.IMPORT_FROM_TITLE -> "Import from another launcher"
        UiText.IMPORT_FROM_SCANNING -> "Looking…"
        UiText.IMPORT_FROM_NONE_FOUND -> "No other launcher folder on this machine. Use Choose… on the row above to point at one yourself. (Only the fixed spots per system are checked: the official .minecraft, plus the Prism and MultiMC instances folders.)"
        UiText.IMPORT_FROM_FOUND_NOTE -> "Found these game folders. Pick one to switch over — the scan only reads, it does not touch the other launcher's files; to take the instances it found into Platypus, switch over and press Register all."
        UiText.IMPORT_FROM_USE -> "Use this"
        UiText.IMPORT_FROM_CLOSE -> "Close"
        UiText.IMPORT_FROM_SOURCE_VANILLA -> "the usual .minecraft on this system"
        UiText.SETTINGS_XFER_NOTHING -> "This file only holds the machine-local boxes; there are no settings that can move over."
        UiText.UI_SCALE_SAME -> "Same as the system"
        UiText.UI_SCALE_NOTE_SAME -> "This is the system size as it is. This box only affects the launcher itself; the system display scaling is left alone."
        UiText.SHELL_ACTION_OPEN_DIR -> "open the folder"
        UiText.SHELL_ACTION_OPEN_FILE -> "open the file"
        UiText.SHELL_ACTION_OPEN_URL -> "open the browser"
        UiText.SHELL_ACTION_COPY_TEXT -> "copy to the clipboard"
        UiText.SHELL_UNAVAILABLE_HINT -> "This is the launcher's own problem, not a mistake on your side; try the installed build instead."
        UiText.SHELL_CANCELLED -> "Cancelled."
        UiText.PICK_ACTION_DIR -> "pick a folder"
        UiText.PICK_ACTION_FILE -> "pick a file"
        UiText.PICK_ACTION_SAVE -> "pick where to save"
        UiText.PICK_UNAVAILABLE_HINT -> "This is the launcher's own problem, not a mistake on your side; you can type the path by hand."
        UiText.MEMORY_SLIDER_NOTE -> "The slider is continuous; the row below is the stops people usually take, and one click jumps there."
        UiText.SEARCH_KIND_INSTANCE -> "instance"
        UiText.SEARCH_KIND_MOD -> "mod"
        UiText.SEARCH_KIND_PLACE -> "page"
        UiText.SEARCH_DLG_EMPTY_HINT -> "Type a word: an instance name, a mod file name, or a page name such as Memory or Colours."
        UiText.SEARCH_DLG_TITLE -> "Search"
        UiText.SEARCH_DLG_PLACEHOLDER -> "Instance name, mod file name, page name…"
        UiText.SEARCH_DLG_LOADING -> "Reading the instance and mod list…"
        UiText.SEARCH_DLG_CLOSE -> "Close"
        UiText.UI_MODE_CHOOSER_TITLE -> "Pick how it looks first"
        UiText.UI_MODE_CHOOSER_USE -> "Use this"
        UiText.UI_MODE_CHOOSER_LATER -> "Later"
        UiText.VERSION_SCOPE_LABEL -> "Scope"
        UiText.VERSION_SCOPE_SNAPSHOT -> "Snapshot"
        UiText.VERSION_SCOPE_ANCIENT -> "Ancient"
        UiText.LOCK_MARK_UNLOCK_TIP -> "Unlock (only an unlocked instance can be deleted or have its settings changed)"
        UiText.LOCK_MARK_LOCK_TIP -> "Lock (guards against deleting it or changing it by accident)"
        UiText.PIN_MARK_UNPIN_TIP -> "Remove from favourites"
        UiText.PIN_MARK_PIN_TIP -> "Add to favourites (moves it to the top)"
        UiText.LOG_RETURN_LATEST -> "Back to the latest"
    }

    override fun goTo(where: String): String = "Go to “" + where + "”"

    override fun junkLine(files: Int, size: String, truncated: Boolean): String =
        countOf(files, "file") + " · " + size + if (truncated) " (over the cap)" else ""

    override fun junkSummary(files: Int, size: String, truncated: Boolean): String =
        countOf(files, "file") + " · " + size + " total" +
            if (truncated) " (over the cap, there may be more)" else ""

    override fun spaceSummary(size: String, truncated: Boolean): String =
        size + " total" + if (truncated) " (some folders hold too many files, this is a lower bound)" else ""

    override fun spaceHidden(count: Int): String =
        "…plus " + countOf(count, "smaller item") + " not listed."

    override fun confirmBody(files: Int, size: String): String =
        "This deletes " + countOf(files, "file") + ", about " + size + "."

    override fun cleanResult(deleted: Int, freed: String, failed: Int): String = when {
        deleted == 0 -> get(UiText.TOOLBOX_CLEAN_NOTHING)
        failed == 0 -> "Cleared " + countOf(deleted, "file") + " and freed " + freed + "."
        else -> "Cleared " + countOf(deleted, "file") + " and freed " + freed + "; " +
            countOf(failed, "file") + (if (failed == 1) " was" else " were") +
            " held open by the game and left in place — close it and try again."
    }

    override fun rootPath(path: String): String = "Root: " + path

    override val androidToolboxSpaceFootnote: String =
        "\"Launcher data\" is the Java runtime and cache inside the app's private folder — only uninstalling the launcher removes it. " +
            "Deleting any other folder breaks the game; check what it is from the version detail page before touching it."

    override fun savedNote(
        memoryClamped: Triple<Int, Int, Int>?,
        hoursClamped: Triple<Int, Int, Int>?,
        keepClamped: Triple<Int, Int, Int>?,
        problem: String?,
    ): String = buildString {
        append(get(UiText.SETTINGS_SAVED))
        if (memoryClamped != null) {
            append("Default memory was outside the allowed range (" + memoryClamped.first + "–" +
                memoryClamped.second + " MB) and was set to " + memoryClamped.third + " MB.")
        }
        if (hoursClamped != null) {
            append("The backup interval was outside the allowed range (" + hoursClamped.first + "–" +
                hoursClamped.second + " hours) and was set to " + hoursClamped.third + " hours.")
        }
        if (keepClamped != null) {
            append("The number of backups kept was outside the allowed range (" + keepClamped.first + "–" +
                keepClamped.second + ") and was set to " + keepClamped.third + ".")
        }
        if (problem != null) append(" Note: ").append(problem)
    }

    override fun importSaveFailed(reason: String): String =
        "The file parsed, but writing it failed: " + reason +
            " None of the changes took effect — you can try importing again later."

    override fun curseKeySaved(prefix: String): String =
        "CurseForge key saved (" + prefix + "…). Exported CurseForge packs will use it to resolve file ownership."

    override fun serverBaseSaved(base: String): String =
        "Service address saved: " + base + ". Downloads and search use it from now on."

    override fun lastSavedAt(stamp: String): String = "Last saved: " + stamp

    override fun memoryAutoLine(totalGb: Int, autoMb: Int, preset: String, percent: Int): String =
        "This machine has about " + totalGb + " GB of RAM, so the automatic value is " + autoMb +
            " MB (" + preset + ", " + percent + "%)."

    override fun memoryNoTotalLine(autoMb: Int): String =
        "Physical memory could not be read, so the automatic value falls back to " + autoMb + " MB."

    override fun memoryManualHint(minMb: Int, maxMb: Int): String =
        "Range " + minMb + "–" + maxMb + " MB in 128 MB steps; the upper end narrows with physical memory " +
            "(1 GB is left for the system). The buttons below jump to the usual stops."

    override fun gameLanguageFollowLine(code: String, label: String): String =
        "Following the system language: this machine writes " + code + " (" + label + "). " +
            "It only applies at the moment the game starts; changing it in-game afterwards wins."

    override fun gameLanguageFixedLine(code: String, label: String): String =
        "Fixed at " + code + " (" + label + ")."

    override fun connectionsHint(max: Int): String =
        "How many files download at once. Raising it can fill the pipe, but too many makes a mirror treat " +
            "the batch as scraping and throttle it — slower than the default — so the ceiling is " + max + "."

    override fun connectionsAutoTitle(default: Int): String =
        "Automatic (" + default + " connection" + (if (default == 1) "" else "s") + ")"

    override fun connectionsNowLine(auto: Boolean, default: Int, current: Int): String =
        if (auto) "Automatic right now: " + default + "." else "Using " + current + " right now."

    override fun probeSuggestion(label: String): String = "Based on this run, " + label + " looks like the one to use."

    override fun parallelHint(default: Int): String =
        "One-click installs, modpack imports and server installs share this limit. The default is " + default +
            " so two or three packs can run together; beyond that there is little to gain — " +
            "they read the same disk and share the same network, and those two are the real bottleneck."

    override fun parallelNowLine(count: Int): String =
        if (count <= 1) {
            "One at a time: the second is refused with \u201Cwait for it to finish\u201D."
        } else {
            "Up to " + count + ": anything beyond that is refused immediately with a reason instead of queuing."
        }

    override fun savesIntervalHint(minHours: Int, maxHours: Int, defaultHours: Int): String =
        minHours.toString() + "–" + maxHours + " hours. The default, " + defaultHours +
            ", means playing once a day gives you a fresh copy the next day."

    override fun savesKeepHint(defaultKeep: Int): String =
        "Counted per world, not across all worlds. When there are too many, the oldest go first and " +
            "the newest is always kept. The default is " + defaultKeep + "."

    override fun portableOffHowto(launcherDir: String): String =
        "To turn it on, create an empty portable.txt in the launcher folder" +
            (if (launcherDir.isBlank()) "" else " (" + launcherDir + ")") +
            " and start the launcher again. Settings, accounts and the instance list then go into data/ under it — " +
            "whatever already lives elsewhere is not moved, so try portable mode for a run before cleaning up the old spot."


    override fun switchedRoot(path: String): String =
        "Switched to " + path + ". Hit \"Register all\" to pull in what was found."

    override fun registeredOne(name: String): String =
        name + " is registered."

    override fun registeredOneNeedsJava(name: String, requiredMajor: String): String =
        name + " is registered, but Java " + requiredMajor + " is missing here. Open Launch and hit \"Get Java\" to fetch one."

    override fun registeredCount(count: Int): String =
        countOf(count, "instance") + " registered."

    override fun registeredPartial(ok: Int, failed: Int, firstError: String): String =
        countOf(ok, "instance") + " registered, " + failed + " did not make it: " + firstError

    override fun memorySaved(mb: Int): String =
        "Saved: " + mb + " MB."

    override fun memorySavedFollowing(mb: Int): String =
        "Saved: " + mb + " MB (follows the default from settings)."

    override fun pinned(name: String): String =
        name + " is pinned and sits at the top of the list."

    override fun unpinned(name: String): String =
        name + " is no longer pinned."

    override fun locked(name: String): String =
        name + " is locked. Deleting and settings changes are blocked."

    override fun unlocked(name: String): String =
        name + " is unlocked."

    override fun noteCleared(name: String): String =
        "Cleared the note on " + name + "."

    override fun noteSaved(note: String): String =
        "Note saved: " + note

    override fun movedOutOfGroup(name: String): String =
        name + " was taken out of its group."

    override fun putInGroup(name: String, group: String): String =
        name + " was moved into \"" + group + "\"."

    override fun batchMovedOut(count: Int): String =
        countOf(count, "instance") + " taken out of their groups."

    override fun batchPutIn(count: Int, group: String): String =
        countOf(count, "instance") + " moved into \"" + group + "\"."

    override fun batchPartial(failed: Int, firstError: String, saved: Int): String =
        failed.toString() + " could not be saved (" + firstError + "); the other " + saved + " are stored."

    override fun groupHasNothing(from: String): String =
        "Nothing in \"" + from + "\" needs renaming."

    override fun groupDissolved(from: String, count: Int): String =
        "\"" + from + "\" is gone; " + countOf(count, "instance") + " went back to ungrouped."

    override fun groupRenamed(from: String, to: String, count: Int): String =
        "Renamed \"" + from + "\" to \"" + to + "\", " + countOf(count, "instance") + "."

    override fun registrationRemoved(name: String): String =
        name + " is no longer registered. The files stayed put and can be registered again any time."

    override fun filesKeptNotRegistered(detail: String): String =
        " The files are in place but were not registered: " + detail

    override fun savesKeptAt(path: String): String =
        " Saves kept at " + path

    override fun createdInstance(name: String, seconds: Long): String =
        "Created " + name + " in " + seconds + " s."

    override fun adoptedLocal(versionId: String): String =
        versionId + " was already on disk, so nothing was downloaded; it is registered as an instance."

    override fun builtHint(name: String, mb: Int): String =
        "Ready: " + name + " (" + mb + " MB)"

    override fun groupSummary(grouped: Int, groups: Int, names: String): String =
        grouped.toString() + " of them are grouped into " + countOf(groups, "group") + ": " + names + "."

    override fun instanceCountLine(filtered: Boolean, shown: Int, total: Int, registered: Int, scannedOnly: Int, warnings: Int): String =
        (if (filtered) "Found " else "Showing ") + shown + " of " + total + " instances (registered " + registered + " · scanned only " + scannedOnly + ")" + if (warnings == 0) "" else ", " + warnings + " hints"

    override fun registerAllButton(filtered: Boolean, count: Int): String =
        (if (filtered) get(UiText.INSTANCE_REGISTER_ALL_FILTERED) else get(UiText.INSTANCE_REGISTER_ALL)) +
            " (" + count + ")"

    override fun dirMissingLine(directory: String): String =
        " Version folder: " + directory

    override fun sectionCount(count: Int): String =
        countOf(count, "instance")

    override fun deleteFileLine(count: Int, size: String): String =
        countOf(count, "file") + ", " + size

    override fun deleteSavesLine(count: Int, size: String, deleteToo: Boolean): String =
        countOf(count, "file") + " of saves, " + size + if (deleteToo) ", deleted as well." else ", moved to platypus/saves-backup/ and kept."

    override fun newCardTarget(gameDir: String): String =
        if (gameDir.isBlank()) get(UiText.INSTANCE_NEW_NEED_DIR) else "Installs into " + gameDir

    override fun installProgressLine(step: String, detail: String, percent: Int?): String =
        step + (if (detail.isBlank()) "" else " · " + detail) + (if (percent == null) "" else " · " + percent + "%")

    override fun installStuckLine(step: String, message: String): String =
        "Stuck at \"" + step + "\": " + message

    override fun installDoneLine(name: String, javaMajor: Int, freshDownload: Boolean): String =
        "Done: " + name + ", Java " + javaMajor + (if (freshDownload) " (downloaded just now)" else " (already here)")

    override fun manifestFailedLine(detail: String): String =
        "Could not read the version list: " + detail + ". You can still type a version by hand."

    override fun manifestCountLine(count: Int): String =
        countOf(count, "version") + ", newest first (scroll sideways):"

    override fun manifestUnknownLine(id: String): String =
        "\"" + id + "\" is not in the list: it will be installed or registered as typed, and a typo only shows up later on the download side."

    override fun cardVersionLine(gameVersion: String, loaderVersion: String?): String =
        "Game " + gameVersion + (loaderVersion?.let { " · loader " + it } ?: "")

    override fun cardMemoryLine(mb: Int, followsDefault: Boolean, registered: Boolean): String =
        mb.toString() + " MB" + (if (followsDefault) " · follows default" else "") + (if (registered) " · registered" else " · scanned only")

    override fun cardGroupLine(group: String): String =
        "Group " + group

    override fun cardNoteLine(note: String): String =
        if (note.isBlank()) this[UiText.INSTANCE_CARD_ADD_NOTE] else "Note: " + note

    override fun cardJavaLine(path: String): String =
        "Java: " + path

    override fun cardLastPlayedLine(text: String): String =
        "Last played " + text

    override fun failureLine(prefix: String, detail: String): String = prefix + " " + detail

    // ---- 启动页（docs/73 H3 第六批）----

    override fun launchNeedsJava(major: Int): String =
        "No Java picked yet: this machine has no Java " + major + ". Press “Install Java " + major + "” first, or pick one in the list."

    override fun javaPrepareLine(major: Int): String = "No Java on this machine yet, preparing Java " + major + " automatically"

    override fun javaDownloadLine(major: Int): String = "Downloading Java " + major

    override fun javaDownloadPrepareLine(major: Int): String = "Getting Java " + major + " ready to download"

    override fun javaRequiredLine(major: Int): String = "This game needs Java " + major

    override fun javaInstallButton(major: Int): String = "Install Java " + major

    override fun javaMissingExactLine(major: Int): String =
        "This machine has no Java " + major + ". “Install Java " + major +
            "” fetches one from Mojang into the launcher's own java/ folder."

    override fun javaPreparingLine(major: Int): String = "Preparing Java " + major + "…"

    override fun javaProgressLine(detail: String, percent: Int): String = detail + " (" + percent + "%)"

    override fun autoBackupFailed(detail: String): String = get(UiText.LAUNCH_BACKUP_FAILED) + ": " + detail

    override fun autoBackupDone(detail: String): String = get(UiText.LAUNCH_BACKUP_DONE) + ": " + detail

    override fun authFailedLine(prefix: String, detail: String, advice: String): String =
        prefix + " " + detail + " " + advice

    override fun authSetupFailedLine(detail: String, retry: String): String =
        get(UiText.LAUNCH_FAIL_AUTH_SETUP) + " " + detail + " " + retry

    override fun versionCountLine(count: Int): String =
        countOf(count, "version") + " in this folder"

    override fun emptyRootHintLine(inPlace: Boolean): String =
        get(UiText.LAUNCH_EMPTY_ROOT_HEAD) + " " +
            (if (inPlace) get(UiText.LAUNCH_EMPTY_ROOT_IN_PLACE) else get(UiText.LAUNCH_EMPTY_ROOT_ELSEWHERE))

    override fun quickWorldLine(name: String): String =
        "This launch goes straight into the save “" + name + "” (folder name)."

    override fun copyEmptyLine(label: String): String = label + " is empty, there is nothing to copy."

    override fun copiedLine(label: String, chars: Int): String =
        "Copied " + label + " (" + countOf(chars, "character") + ")"

    override fun openedLine(where: String): String = "Opened " + where

    override fun truncatedNote(): String = "\n… (truncated, the file itself has the rest)"

    override fun crashTitle(file: String): String = "Crash report · " + file

    override fun crashAdviceLine(advice: String): String = "What to do: " + advice

    override fun statusStartingLine(stage: String): String = "Starting: " + stage

    override fun statusRunningLine(pid: Long): String = "Running · PID " + pid

    override fun statusExitedLine(code: Int, reachedMenu: Boolean, diagnosis: String?): String = buildString {
        append("Exited with code ").append(code)
        if (reachedMenu) append(" · the log shows the main menu was reached") else append(" · no main menu signal in the log")
        diagnosis?.let { append(" · ").append(it) }
    }

    override fun cardLoaderLine(loaderLabel: String, mb: Int, followsDefault: Boolean): String =
        loaderLabel + " · " + mb + " MB" + if (followsDefault) " · follows the default" else ""

    override fun javaMajorUnknownHint(inPlace: Boolean): String =
        "This version does not say which Java it needs." +
            if (inPlace) " Expand “Game folder and Java” below and pick one." else " Pick one in Version settings → Launch and Java."

    override fun javaNoRuntimeHint(inPlace: Boolean): String =
        "There is no Java on this machine at all." +
            if (inPlace) " “Game folder and Java” below can fetch one in a click." else " Version settings → Launch and Java can fetch one in a click."

    override fun javaAdviceHint(advice: String, inPlace: Boolean): String =
        advice + if (inPlace) " “Game folder and Java” below can fetch one." else " Version settings → Launch and Java can fetch one."

    override fun runningTotalHint(count: Int): String =
        countOf(count, "version") + " running right now. The cards marked “Running” on the right can be stopped one by one."

    override fun alsoRunningHint(count: Int): String =
        countOf(count, "other version") + " still running; stop them from the cards on the right."

    override fun javaRowTitle(major: Int, vendor: String?, managed: Boolean): String =
        "Java " + major + (vendor?.let { " · " + it } ?: "") + if (managed) " · " + get(UiText.LAUNCH_JAVA_MANAGED) else ""

    override fun leftVersionLine(gameVersion: String, loaderName: String, loaderVersion: String?): String =
        "Minecraft " + gameVersion + " · " + loaderName + (loaderVersion?.let { " " + it } ?: "")

    // ---- 帮助页（docs/73 H3 第七批）----

    override fun helpChapters(): List<HelpChapterText> = helpChaptersEnUs()

    override fun androidHelpChapters(): List<HelpChapterText> = androidHelpChaptersEnUs()

    // ---- 联机页（docs/73 H3 第八批）----

    override fun linkCopyLine(label: String, text: String): String =
        "Copied “" + label + "”: " + text

    override fun linkServerCountLine(count: Int): String = countOf(count, "server")

    override fun linkPlayerCountLine(count: Int): String = countOf(count, "player")

    override fun linkPlayersCapacityLine(online: Int, max: Int?): String =
        if (max == null) countOf(online, "player") + " online" else online.toString() + " / " + max + " online"

    override fun linkProgramStarted(name: String): String = "Started: " + name

    override fun linkProgramFailed(reason: String): String = "Could not start: " + reason

    override fun linkForgotServer(title: String): String =
        "Removed “" + title + "” from the list. The files on disk were left alone."

    override fun linkRunningDir(dir: String): String = "Running: " + dir

    override fun linkIpv4MappingHint(port: Int, lanHost: String): String = buildString {
        append("Public IPv4 · map this port to this machine on the router first")
        append(" (look for “port forwarding” or “virtual server”, set both the external and the local port to ")
        append(port)
        append(", and the local address to ")
        append(lanHost)
        append("). Then send the address below.")
    }

    override fun linkLanSubtitle(interfaceName: String): String =
        if (interfaceName.isBlank()) {
            this[UiText.LINK_LAN_ADDR]
        } else {
            "LAN address (adapter " + interfaceName + ")"
        }

    override fun linkUnknownReply(reply: String): String =
        "Could not read the server reply; pasted as it came: " + reply

    override fun linkAskFailed(reason: String): String = "Could not ask: " + reason

    override fun linkBadUsername(name: String): String =
        "“" + name + "” is not a valid username, so nothing was sent."

    override fun linkRosterNote(note: String): String =
        note + " (the fresh roster could not be fetched either)"

    override fun linkKicked(name: String): String = "Kicked " + name + "; the connection is dropped."

    override fun linkKickViaStdin(name: String): String =
        "Sent “kick " + name + "” to standard input, but the server does not answer, so check the console to see whether it went through."

    override fun linkKickNotRunning(name: String): String =
        "The server is no longer running, so " + name + " does not need a kick."

    override fun linkKickFailed(reason: String): String =
        "Kick failed (" + reason + "); the connection is still up."

    // ---- 已装模组（docs/73 H3 第九批）----

    override fun modAdoptSummary(copied: Int, skipped: Int, failed: Int): String = buildString {
        append("Copied ").append(countOf(copied, "mod")).append(" from the shared mods/ into this instance")
        if (skipped > 0) {
            append("; skipped ").append(skipped).append(" with the same name (existing files are not overwritten)")
        }
        if (failed > 0) append("; ").append(countOf(failed, "mod")).append(" failed")
        append(". Nothing in the shared folder was deleted.")
    }

    override fun modCountLine(total: Int, enabled: Int, disabled: Int): String =
        countOf(total, "mod") + " installed (" + enabled + " enabled · " + disabled + " disabled)"

    override fun modPickedLine(count: Int): String =
        countOf(count, "mod") + " selected (only entries with a newer version count)"

    override fun modUpdateSelected(count: Int): String = "Update " + countOf(count, "selected mod")

    override fun modDisabledHeader(count: Int): String = countOf(count, "mod") + " disabled"

    override fun modEnabledHeader(count: Int): String = countOf(count, "mod") + " enabled"

    override fun modLegacyCount(count: Int): String =
        countOf(count, "mod") + " left over in the shared mods/ (installed before isolation)"

    override fun modLegacyDir(dir: String): String =
        "They sit in " + dir + ". This instance cannot see them."

    override fun modUpdateCountDone(found: Int, outdated: Int): String =
        "Checked " + countOf(found, "mod") + "; " + outdated + " can be updated."

    override fun modUpToDate(version: String): String = "Up to date, " + version

    override fun modHasNew(version: String): String = "Newer version " + version

    override fun modUpdateTo(version: String): String = "Update to " + version

    override fun modOldDisabled(renamedName: String): String =
        "The old version was disabled (renamed to " + renamedName +
            "); to roll back, delete the new one and enable it again."

    override fun modUpdated(version: String, fileName: String, disableNote: String): String =
        "Updated to " + version + ": " + fileName + ". " + disableNote

    override fun modBatchItemFailed(fileName: String, reason: String): String =
        fileName + " (" + reason + ")"

    override fun modBatchDone(done: Int, failedCount: Int): String =
        "Batch update finished: " + countOf(done, "mod") + " installed" +
            if (failedCount == 0) "." else "; " + countOf(failedCount, "mod") + " failed."

    override fun modConflictFound(present: Int): String =
        "Found " + countOf(present, "conflict") + " already installed together; see the card below."

    override fun modConflictScanned(scanned: Int, recognized: Int): String =
        "Scanned " + countOf(scanned, "file") + " (" + recognized + " recognized), no conflicts found."

    override fun modConflictTitle(present: Int): String =
        "Mod conflicts · " + countOf(present, "conflict") + " already installed"

    override fun modConflictPresentLine(sourceTitle: String, otherLabel: String, mutual: Boolean): String =
        "· " + sourceTitle + "  ↔  " + otherLabel + if (mutual) " " + this[UiText.MOD_CONFLICT_MUTUAL] else ""

    override fun modConflictFilesLine(sourceFile: String, otherFile: String?): String =
        "  Both are installed in this instance: " + sourceFile + (otherFile?.let { " and " + it } ?: "")

    override fun modConflictPotentialHeader(count: Int): String =
        countOf(count, "other project") + " named by their authors but not installed (just do not install them):"

    override fun modConflictPotentialLine(sourceTitle: String, otherLabel: String): String =
        "· " + sourceTitle + "  ✕  " + otherLabel

    override fun modConflictUnreadable(count: Int, fileNames: String): String =
        countOf(count, "file") + " could not be read and was left out: " + fileNames

    override fun modConflictUnrecognized(count: Int): String =
        "Another " + countOf(count, "file") + " is unknown to Modrinth (edited locally, or not from Modrinth), " +
            "so its declarations cannot be read."

    override fun modConflictToggle(expanded: Boolean, limit: Int, total: Int): String =
        if (expanded) "Show first " + limit + " only" else "Show all " + total

    override fun savesScopeLine(dir: String, isolated: Boolean): String =
        "This page reads and writes " + dir +
            (if (isolated) " (this instance keeps its own game folder)" else " (shared with the other versions in the same folder)") +
            ". Deleting a world backs it up first, into platypus/saves-backup inside the original folder."

    override fun savesWorldsSummary(count: Int, size: String): String =
        countOf(count, "world") + ", " + size + " in total."

    override fun savesAutoBackupOn(intervalHours: Int, keep: Int): String =
        "Auto backup runs after every normal exit. At most one per " + countOf(intervalHours, "hour") +
            ", the newest " + countOf(keep, "copy") + " per world, and the oldest goes first once the cap is reached."

    override fun savesWorldBackupLine(name: String, last: String?): String =
        "“" + name + "” · " + (if (last == null) "never backed up, the next exit will do it" else "last " + last)

    override fun savesBackupSummary(count: Int, dir: String): String =
        countOf(count, "backup") + ", all in " + dir

    override fun savesDeleteBody(name: String, size: String): String =
        "“" + name + "” will be deleted. A copy is backed up to platypus/saves-backup first, " +
            "and can be restored from the backup list afterwards. The backup (" + size + ") takes up space."

    override fun savesEditingBusy(name: String): String = "Updating the settings of “" + name + "”"

    override fun savesEditUnreadable(path: String): String =
        this[UiText.SAVES_WRITE_UNREADABLE] + " " + path

    override fun savesEditRestoreHint(backupName: String): String =
        "The copy from before the change is " + backupName + "; put it back as level.dat to recover."

    override fun savesEditDone(summary: String, backupName: String): String =
        "Done, it takes effect the next time the game starts. Now “" + summary + "”, " +
            "and the copy from before the change stays at " + backupName + "."

    override fun savesFileCount(count: Int): String = countOf(count, "file")

    override fun savesLastPlayed(time: String): String = "Last played: " + time

    override fun savesEditTitle(name: String): String = "Settings of “" + name + "”"

    override fun savesReadingFile(path: String): String =
        "Reading " + path + ". Without it nothing can be changed — if that happens, open the world in the game once first."

    override fun savesRestoreTitle(name: String): String = "Restore " + name

    override fun savesRestoreBody(time: String, size: String): String =
        "The backup from " + time + ", " + size + " in total."

    override fun savesRestoreCleanedName(cleaned: String): String =
        "Characters that are not allowed become underscores, so it will be “" + cleaned + "”."

    override fun savesRestoreOverwrite(cleaned: String): String =
        "A world named “" + cleaned + "” already exists — overwrite it"

    override fun savesBackupDone(zipName: String, size: String): String =
        "Backed up: " + zipName + " (" + size + ")."

    override fun savesDeleteDone(name: String, zipName: String): String =
        "Deleted “" + name + "”. A backup was kept first: " + zipName +
            ", restore it from the backup list below if you change your mind."

    override fun savesRestoreDone(name: String, files: Int): String =
        "Restored: " + name + " (" + countOf(files, "file") + ")."

    override fun savesImportDone(name: String, files: Int): String =
        "Imported: " + name + " (" + countOf(files, "file") + ")."

    override fun savesBusyBackup(name: String): String = "Backing up " + name

    override fun savesBusyDelete(name: String): String = "Backing up and deleting " + name

    override fun savesBusyRestore(name: String): String = "Restoring " + name

    override fun savesBusyImport(name: String): String = "Importing " + name

    override fun savesGameTypeLabel(gameType: Int): String? = when (gameType) {
        0 -> "Survival"
        1 -> "Creative"
        2 -> "Adventure"
        3 -> "Spectator"
        else -> null
    }

    override fun savesDifficultyLabel(difficulty: Int): String? = when (difficulty) {
        0 -> "Peaceful"
        1 -> "Easy"
        2 -> "Normal"
        3 -> "Hard"
        else -> null
    }

    override fun savesSettingsSummary(
        name: String,
        gameType: Int,
        difficulty: Int?,
        hardcore: Boolean,
    ): String {
        val parts = ArrayList<String>()
        name.takeIf { it.isNotBlank() }?.let { parts += it }
        parts += savesGameTypeLabel(gameType) ?: this[UiText.SAVES_GAME_TYPE_UNKNOWN]
        difficulty?.let { value -> savesDifficultyLabel(value)?.let { parts += it } }
        if (hardcore) parts += this[UiText.SAVES_HARDCORE]
        return parts.joinToString(" · ")
    }

    // ---- 下载页（docs/73 H3 第十一批）----

    override fun downloadsRowTitle(label: String): String = "Also install " + label

    override fun downloadsLoaderChecking(label: String): String = "Checking " + label + " versions…"

    override fun downloadsLoaderFailed(label: String): String = "Could not load " + label + " versions"

    override fun downloadsLoaderNone(label: String): String = "No " + label + " for this game version"

    override fun downloadsLoaderPick(label: String): String = "Pick a " + label + " version"

    override fun downloadsLoaderPicked(version: String, count: Int): String =
        version + " (" + countOf(count, "version") + " available)"

    override fun downloadsLoaderPickedForge(version: String, count: Int): String =
        version + " (" + countOf(count, "version") + " available · the official installer takes about 3 minutes)"

    override fun downloadsStableCount(stable: Int, total: Int): String =
        "(" + stable + " / " + total + ")"

    override fun downloadsLoaderNotChosen(label: String): String =
        "No " + label + " version picked yet: wait for the version list below, " +
            "or untick \u201CInstall " + label + "\u201D."

    override fun downloadsInstallButton(label: String?): String =
        if (label == null) "Install" else "Install " + label

    override fun downloadsVersionCount(count: Int): String = countOf(count, "version")

    override fun downloadsStallSuffix(seconds: Long): String =
        " · no data for " + seconds + " s"

    override fun downloadsRunningLine(
        step: String,
        detail: String,
        speed: String,
        source: String,
        stall: String,
        elapsed: String,
    ): String = "Installing " + step + detail + speed + source + stall + " · " + elapsed + " elapsed"

    override fun downloadsFailedLine(step: String, detail: String): String =
        "Stuck at \u201C" + step + "\u201D: " + detail

    override fun downloadsFinishedLine(name: String): String = name + " is ready."

    override fun downloadsGameDirLine(path: String): String = "Game folder " + path

    override fun downloadsJavaLine(path: String): String = "Java: " + path

    override fun downloadsProgressDone(stepDetail: String, done: String): String =
        stepDetail + " · " + done + " downloaded"

    override fun downloadsJavaRuntimeProgress(percent: String): String =
        "Java runtime " + percent

    override fun downloadsVersionButton(version: String): String = "Version " + version

    override fun downloadsLoaderNoneLegacy(label: String): String =
        "No " + label + " for this game version (it only goes up to 1.13.2)"

    override fun downloadsLoaderNotChosenLegacy(label: String): String =
        "No " + label + " version picked yet: wait for the version list below, " +
            "or untick \u201CInstall " + label + "\u201D. This version may simply not exist — " +
            label + " only goes up to 1.13.2."

    override fun downloadsLoaderFetchFailed(label: String): String =
        "Could not fetch " + label + " versions"

    override fun downloadsManifestFallback(detail: String): String =
        detail + " (typing a version by hand still works: it falls back to the BMCLAPI version endpoint)"

    override fun downloadsLoaderError(prefix: String, error: String): String =
        prefix + ": " + error

    // ---- 服务端页（docs/73 H3 第十二批）----

    override fun serverPreparingLine(kindLabel: String, version: String): String =
        "Preparing a " + kindLabel + " server (" + version + ")…"

    override fun serverTaskTitle(kindLabel: String, version: String): String =
        "Start a " + kindLabel + " server " + version

    override fun serverRegistryReadFailed(reason: String): String =
        "Could not read the server registry: " + reason

    override fun serverRegistrySaveFailed(reason: String): String =
        "Installed, but could not write it to the server registry: " + reason

    override fun serverNeedsJavaHint(kindLabel: String): String =
        "Installing a " + kindLabel + " server runs the installer with Java: pick one below first, " +
            "or go to the Launch page and use “Install Java” if nothing was detected."

    override fun serverVersionCount(count: Int): String = countOf(count, "version")

    override fun serverFilterEmpty(filter: String, total: Int): String =
        "No version has “" + filter + "” in its name. Clear the filter to see all " +
            countOf(total, "version") + ", or just type one into Version."

    override fun serverOpenedPath(path: String): String = "Opened " + path

    override fun serverForgotten(title: String): String =
        "Removed " + title + " from the list (the folder and its files are still there)."

    override fun serverForgetFailed(reason: String): String = "Could not remove the entry: " + reason

    override fun serverPolicySaveFailed(reason: String): String =
        "The policy was not saved: " + reason

    override fun serverLoaderVersionLabel(kindLabel: String): String = kindLabel + " version"

    override fun serverProxyHint(example: String): String =
        "The list above is for game versions, which proxy servers do not use: type the proxy " +
            "version into “Version” instead (for example " + example + ")."

    override fun serverManifestFallback(detail: String): String =
        detail + " (typing a version by hand still works: it falls back to the BMCLAPI version endpoint)"

    override fun serverDirLine(path: String): String = "Folder: " + path

    override fun serverStartScriptLine(name: String): String =
        "Start script: " + name + " (double-click it to start)"

    override fun serverMemoryLine(mb: Int): String = "Memory " + mb + " MB"

    override fun serverRegistryTitle(count: Int): String = "Installed servers (" + count + ")"

    override fun coreBuildLabel(id: String, channel: String): String =
        if (channel.isBlank()) "Build " + id else "Build " + id + " (" + channel + ")"

    override fun serverInstallAlreadyPresent(kindLabel: String): String =
        "There is already a working " + kindLabel + " server in this directory; nothing was downloaded again."

    override fun serverInstallReadyVanilla(jarName: String, version: String): String =
        "Server ready: " + jarName + " (" + version + ")."

    override fun serverInstallReady(kindLabel: String, buildLabel: String, version: String): String =
        if (buildLabel.isBlank()) {
            kindLabel + " server is ready (" + version + ")."
        } else {
            kindLabel + " " + buildLabel + " is ready (" + version + ")."
        }

    override fun serverNoteNoChecksum(): String =
        " The upstream published no checksum, so this download was not verified."

    override fun serverNoteMohistHybrid(): String =
        " Mohist is a hybrid server; the first start is slower than a pure server because it unpacks the mods."

    override fun adoptionSummary(title: String, evidence: String, backup: String, backedUp: Boolean): String =
        buildString {
            append("Took over ")
            append(title)
            append("; detected from: ")
            append(evidence)
            if (backup.isNotEmpty()) {
                append(if (backedUp) "; the original start script was backed up as " else "; the original start script's backup is already there: ")
                append(backup)
            }
        }

    // ---- 模组页（docs/73 H3 第十四批）----

    override fun modsScanUnreadable(dir: String): String =
        "Cannot read this folder: " + dir

    override fun modsDepLookupFailed(title: String, reason: String): String =
        "Dependencies of " + title + " could not be resolved: " + reason

    override fun modsInstallFailed(title: String, reason: String): String =
        "Installing " + title + " failed: " + reason

    override fun modsInstallCancelled(title: String): String =
        "Cancelled installing " + title + "."

    override fun modsInstalledInto(instance: String, title: String, version: String, size: String): String =
        "Installed into " + instance + ": " + title + " " + version + " (" + size + ")"

    override fun modsTailRequired(count: Int): String =
        ". It needs " + count + " more dependencies; the whole tree is being expanded — press Install them all below once it is done."

    override fun modsTailOptional(count: Int): String =
        ". It runs on its own; the author flagged " + count + " more worth installing together, listed in the card below."

    override fun modsTailIncompatible(count: Int): String =
        ". The author flagged " + count + " mods that cannot be used with it, listed in the card below."

    override fun modsTailEmbedded(count: Int): String =
        ". It bundles " + count + " dependencies, so nothing else is needed; they are listed in the card below."

    override fun modsDepsInstalled(count: Int, names: String): String =
        "Installed " + count + ": " + names + "."

    override fun modsDepsMissing(count: Int, names: String): String =
        "Still missing " + count + ": " + names

    override fun modsDepsInstallFailed(reason: String): String =
        "Installing dependencies failed: " + reason

    override fun modsDroppedNonJar(count: Int): String =
        count.toString() + " more were not .jar files and were left alone."

    override fun modsCopying(file: String): String =
        "Copying " + file

    override fun modsLoaderLine(name: String): String =
        "Loader: " + name

    override fun modsInstalling(slug: String, detail: String): String =
        "Installing " + slug + "…" + detail

    override fun modsProgressDetail(stage: String, percent: Int?): String =
        if (percent == null) "(" + stage + ")" else "(" + stage + " " + percent + "%)"

    override fun modsPickInstanceTitle(count: Int): String =
        "Install into which instance (" + count + " total):"

    override fun modsInstanceChip(name: String, gameVersion: String, loaderName: String): String =
        name + "  ·  " + gameVersion + "  " + loaderName

    override fun modsDownloadCount(label: String): String =
        label + " downloads"

    override fun modsAuthor(name: String): String =
        "by " + name

    override fun modsDepsRequiredTitle(count: Int): String =
        "Required dependencies · " + count + ", installed in order"

    override fun modsDepRequiredBy(names: String): String =
        "required by " + names

    override fun modsOptionalTitle(count: Int): String =
        "Optional dependencies · " + count + " (not needed to start):"

    override fun modsDepSuggestedBy(name: String): String =
        " — suggested by " + name

    override fun modsBlockingTitle(count: Int): String =
        "Conflicts · " + count + " that cannot be used together:"

    override fun modsDepDeclaredBy(names: String): String =
        " (declared by " + names + ")"

    override fun modsEmbeddedTitle(count: Int): String =
        "Bundled · " + count + " that need no separate install:"

    override fun modsDepBundledBy(names: String): String =
        " (bundled by " + names + ")"

    override fun modsSkippedTitle(count: Int): String =
        "Skipped " + count + ":"

    override fun modsDepRequiredByShort(name: String): String =
        " (needed by " + name + ")"

    // ---- 依赖解析（docs/73 H3 第七十五批）----

    override fun modsDepTooManyShown(limit: Int, shown: Int): String =
        "More than " + limit + " dependencies; expanded only the first " + shown + "."

    override fun modsDepTooManyRest(limit: Int): String =
        "More than " + limit + " dependencies; the rest were not expanded."

    override fun modsDepCycle(): String =
        "The dependency graph looks circular; stopped expanding."

    override fun modsDepParsingRequired(count: Int): String =
        "Resolving " + count + " required dependencies"

    override fun modsDepCheckingBlocking(count: Int): String =
        "Checking " + count + " incompatible declarations"

    override fun modsDepParsingOptional(count: Int): String =
        "Resolving " + count + " optional dependencies"

    override fun modsDepCheckingEmbedded(count: Int): String =
        "Checking " + count + " bundled dependencies"

    override fun modsDepQueryingMods(count: Int): String =
        "Looking up " + count + " mods"

    override fun modsDepInstalling(title: String, index: Int, total: Int): String =
        "Installing " + title + " (" + index + "/" + total + ")"

    override fun modsDepAlreadyInstalled(): String =
        "already installed in this instance"

    override fun modsDepTooDeep(title: String, depth: Int): String =
        title + " is more than " + depth + " levels deep in the dependency tree; not expanded further."

    override fun modsDepVersionLookupFailed(reason: String): String =
        "Could not look up versions: " + reason

    override fun modsDepNoMatchingFile(): String =
        "No file matches this game version and loader"

    override fun modsDepUnknownReason(): String =
        "Unknown reason"

    override fun modsDepNetworkError(): String =
        "network error"

    // ---- 查服务器状态（docs/73 H3 第七十五批）----

    override fun serverStatusBadJson(reason: String): String =
        "The server did not return readable JSON: " + reason

    override fun serverStatusBadJsonHint(): String =
        "Whatever runs on that port is probably not a Minecraft server, or a proxy in between rewrote the reply."

    override fun serverStatusNotObject(): String =
        "The server did not return a JSON object."

    override fun serverStatusNotObjectHint(): String =
        "Whatever runs on that port is probably not a Minecraft server."

    override val packsHintNetwork: String =
        "Check the connection and retry; Modrinth is sometimes unreachable from mainland China, so try later or through a proxy."

    override val packsFetchFailed: String = "could not reach Modrinth"

    override fun packsSearchParseFailed(reason: String): String =
        "Could not parse the Modrinth search result: " + reason

    override val packsBadResponse: String = "the response was not in the expected shape"

    override fun packsVersionsParseFailed(reason: String): String =
        "Could not parse the Modrinth version list: " + reason

    override fun packsQueryingVersions(slug: String): String =
        "Looking up the versions of " + slug

    override fun packsNoMatchingFile(slug: String, gameVersion: String): String =
        "Modrinth has no file for " + slug + " that fits " + gameVersion

    override val packsAnyVersion: String = "any game version"

    override val packsNoMatchingFileHint: String =
        "Try another game version, or check the pack page to see which versions it supports."

    override fun packsDirUncreatable(dirName: String, path: String): String =
        "Could not create the " + dirName + " folder: " + path

    override val packsDirUncreatableHint: String =
        "Check that the folder exists and is writable; if the whole instance folder is gone, create the instance again."

    override fun packsFileNameUnusable(fileName: String): String =
        "The file name Modrinth gave cannot be used: " + fileName

    override val packsFileNameUnusableHint: String =
        "That upload looks broken; try another version or another pack."

    override fun packsDownloading(fileName: String): String = "Downloading " + fileName

    override fun packsVerifying(fileName: String): String = "Verifying " + fileName

    override fun packsDownloadFailed(fileName: String, reason: String): String =
        "Could not download " + fileName + ": " + reason

    override val packsStageVersions: String = "Checking versions"

    override val packsStageDownload: String = "Downloading files"

    override val packsStageVerify: String = "Verifying files"
    override fun instanceDeleteRenamed(from: String, to: String): String =
        "Renamed " + from + " to " + to + " instead of deleting it recursively."

    override fun instanceDeleteDone(name: String, files: Int, size: String): String =
        "Deleted " + name + ": " + countOf(files, "file") + ", freed " + size + "."

    override fun instanceDeleteFailedRolledBack(detail: String): String =
        "Delete failed: " + detail + " (the directory got its old name back)"

    override fun instanceDeleteFailedKept(detail: String, path: String): String =
        "Delete failed: " + detail + " (the directory keeps its new name: " + path + ")"

    override fun instanceDeleteOutsideRoot(root: String, target: String): String =
        "Refusing to delete " + target + ": it is not inside " + root + "."

    override fun instanceDeleteLocked(): String = "This version is locked. Unlock it before deleting."

    override fun instanceDeleteDirMissing(path: String): String = "No such version directory: " + path

    override fun instanceDeleteShared(count: Int, names: List<String>): String =
        "The same directory is registered by " + countOf(count, "other instance") + ": " +
            names.joinToString("; ") + ". Remove those entries first."

    override fun instanceDeleteSavesMoveFailed(): String = "Could not move the saves directory (probably in use)"

    override fun instanceDeleteRenameFailed(): String = "Could not rename the directory (something is very likely holding it)"

    override fun instanceDeleteDirStillThere(): String = "The files are gone but the directory is still there"

    override fun instanceDeleteDenied(): String = "Delete refused (read-only or in use)"

    override fun instanceDeleteFileGone(): String = "The file is already gone"

    override fun instanceDeleteUnknownError(): String = "Unknown error"

    override fun instanceDirLabel(dirName: String): String = when (dirName) {
        "mods" -> "Mods"
        "saves" -> "Saves"
        "config" -> "Config"
        "logs" -> "Logs"
        "crash-reports" -> "Crash reports"
        "resourcepacks" -> "Resource packs"
        "shaderpacks" -> "Shader packs"
        "screenshots" -> "Screenshots"
        else -> dirName
    }

    override fun instanceDetailsJsonReadFailed(reason: String): String = "Could not read the version json: " + reason

    override fun instanceDetailsJsonUnparsable(name: String): String =
        "Version " + name + " could not be parsed (the json is probably malformed)"

    override fun instanceDetailsVersionFileMissing(path: String): String = "No such version file: " + path

    override fun integritySummaryNoManifest(): String = "Nothing to compare against"

    override fun integritySummaryHealthy(total: Int): String = "All " + countOf(total, "file") + " in the manifest are present"

    override fun integritySummaryProblems(total: Int, ok: Int, missing: Int, broken: Int): String =
        "Of the " + countOf(total, "file") + " in the manifest, " + ok + " are fine, " +
            missing + " are missing and " + broken + " are broken"

    override fun integrityVersionJsonMissing(versionId: String): String =
        "No version json: versions/" + versionId + "/" + versionId + ".json is missing or unreadable, " +
            "and without it there is nothing to compare against."

    override fun integrityAssetIndexUnreadable(path: String): String =
        "Could not read the asset index: " + path + " (it is not a valid asset index)"

    override fun integrityAssetIndexMissing(): String =
        "The asset index is missing, so this run cannot check the files under assets/objects. " +
            "Add the index and check again to cover them too."

    override fun integrityNoEntries(): String = "The version json lists no files at all, so there is nothing to check."
    override fun loaderMetaEmpty(brand: String): String =
        brand + " metadata is empty: the server returned an empty response"

    override fun loaderListParseFailed(brand: String, reason: String): String =
        "Could not parse the " + brand + " loader list: " + reason

    override fun loaderNoVersions(brand: String): String = brand + " metadata lists no loader versions"

    override fun loaderNoUsableVersions(brand: String): String =
        brand + " metadata has no usable loader version (fields missing)"

    override fun loaderProfileEmpty(brand: String): String =
        brand + " profile json is empty: the server returned an empty response"

    override fun loaderProfileParseFailed(brand: String, reason: String): String =
        "Could not parse the " + brand + " profile json: " + reason

    override fun loaderProfileNoLibraries(brand: String): String =
        "The " + brand + " profile json has no libraries field"

    override fun loaderProfileNoMainClass(brand: String): String =
        "The " + brand + " profile json has no mainClass field"

    override fun loaderProfileNotBrand(brand: String, mainClass: String): String =
        "The " + brand + " profile json mainClass does not look like " + brand + ": " + mainClass

    override fun loaderWriteProfileCancelled(): String = "Writing the version json was cancelled"

    override fun loaderUnknownVersion(): String = "Unknown version"

    override fun loaderUnknownError(): String = "Unknown error"

    override fun loaderRecommended(): String = "Recommended"

    override fun loaderLatest(): String = "Latest"

    override fun loaderStable(): String = "Stable"

    override fun loaderPrerelease(): String = "Pre-release"

    override fun forgeListEmpty(): String = "The Forge version list is empty: the server returned an empty response"

    override fun forgeListParseFailed(reason: String): String =
        "Could not parse the Forge version list: " + reason

    override fun forgeNoPromosField(): String = "The Forge version list has no promos field"

    override fun forgeNoVersionForGame(gameVersion: String): String =
        "Forge has no release for " + gameVersion + " (the list has no " + gameVersion + "-recommended / -latest)"

    override fun forgeNoVersionInMaven(gameVersion: String, prefix: String): String =
        "Forge has no release for " + gameVersion + " (the maven list has no entries starting with " + prefix + ")"

    override fun neoForgeListEmpty(): String = "The NeoForge version list is empty: the server returned an empty response"

    override fun neoForgeNotMaven(head: String): String =
        "The NeoForge version list does not look like maven-metadata.xml (starts with: " + head + ")"

    override fun neoForgeNoMinecraftVersion(): String =
        "No entry in the NeoForge version list maps to a Minecraft version"
    override fun modpackBrowserFileNameNotMrpack(fileName: String): String =
        "Modrinth gave a file name that is not .mrpack: " + fileName

    override val modpackBrowserFileNameNotMrpackHint: String =
        "That upload looks broken; try another version or another modpack."

    override fun modpackBrowserCacheDirUncreatable(path: String): String =
        "Cannot create the modpack cache directory: " + path

    override val modpackBrowserCacheDirUncreatableHint: String =
        "Check that the parent directory exists and is writable; a full disk does this too."

    override fun modpackBrowserDownloadFailed(reason: String): String =
        "Modpack download failed: " + reason

    override val modpackBrowserStageDownload: String = "Downloading modpack"

    override val modpackTryAnotherPack: String = "Try another modpack."

    override val modpackTryAnotherVersion: String = "Try another version."

    override val modpackManifestUnreadable: String =
        "Cannot read this version's file list; the platform returned an unexpected format"

    override val modpackManifestEmpty: String =
        "This version's file list is empty, so installing it would give you nothing"

    override val modpackWarnNoGameVersion: String =
        "This version does not say which game version it targets, so the import may mismatch"

    override fun modpackNoVersions(name: String): String =
        name + " has no versions on the platform yet"

    override fun modpackFetchHttpStatus(status: Int, url: String): String =
        "Server returned HTTP " + status + ": " + url

    override val modpackFetchHintNetwork: String =
        "Check your connection and retry; both sites are overseas and occasionally unreachable, so try later or use a proxy."

    override val technicEmptyList: String = "The platform returned an empty modpack list"

    override val technicVersionsUnreadable: String =
        "Cannot read this Technic modpack's version list; the platform returned an unexpected format"

    override val technicVersionsUnreadableHint: String =
        "Try another modpack, or check the Technic site to see if this one still exists."

    override val technicWarnMd5Only: String =
        "This platform's manifest only carries MD5 checksums, so files are not verified one by one after install"

    override fun technicWarnNoUrl(count: Int): String =
        count.toString() + " files have no download URL on the platform and cannot be installed"

    override val ftbNoDetail: String = "Could not fetch the details of a single FTB modpack"

    override val ftbEmptyList: String = "The platform returned a modpack list with no packs in it"

    override val ftbVersionsFailed: String = "Cannot fetch this FTB modpack's version list"

    override val ftbManifestUnreadableHint: String =
        "Try another version, or check the FTB site to see if this pack still exists."

    override fun ftbWarnServerOnly(count: Int): String =
        count.toString() + " server-only files were skipped (the client does not need them)"


    override fun adoptNotDirectory(path: String): String = "This path is not a folder: " + path

    override val adoptNotDirectoryHint: String = "Pick a server folder and try again."

    override fun adoptNoScriptOrJar(path: String): String =
        "There is no start script (start.bat / run.bat) and no jar here: " + path

    override val adoptNoScriptOrJarHint: String =
        "Check whether you went one level too deep; a server folder should hold server.jar or start.bat."

    override val adoptEvidenceNeoForgeLib: String = "libraries/net/neoforged folder"

    override val adoptEvidenceNeoForgeJar: String = "jar named neoforge-"

    override val adoptEvidenceForgeLib: String = "libraries/net/minecraftforge folder"

    override val adoptEvidenceForgeJar: String = "jar named forge-"

    override val adoptEvidenceMohist: String = "jar named mohist"

    override val adoptEvidencePurpur: String = "jar named purpur"

    override val adoptEvidenceFolia: String = "jar named folia"

    override val adoptEvidenceLeaves: String = "jar named leaves"

    override val adoptEvidenceVelocity: String = "jar named velocity"

    override val adoptEvidenceWaterfall: String = "jar named waterfall"

    override val adoptEvidencePaper: String = "jar named paper"

    override val adoptEvidenceFabric: String = "jar named fabric-server"

    override val adoptEvidenceVanilla: String = "jar named server.jar / minecraft_server"

    override val adoptEvidenceScriptOnly: String =
        "Only a start script was found and the jar name does not identify the core; recorded as vanilla, changeable in the settings"

    override fun adoptBackupFailed(detail: String): String =
        "Could not back up the start script: " + detail

    override val adoptBackupFailedHint: String =
        "The original script was not touched. Check whether the folder is read-only, or adopt from another location."

    override val httpDownloadCancelledMakeDir: String = "Cancelled while creating the folder"

    override val httpDownloadNoUrl: String = "No download address is available"

    override val httpDownloadFailed: String = "The download failed"

    override fun httpDownloadRetrying(reason: String): String = reason + " (retrying)"

    override val httpDownloadRangeRejected: String =
        "The server rejected the resume point (HTTP 416); the partial file was removed and the download starts from zero"

    override fun httpDownloadResumeMismatch(base: Long, from: Long): String =
        "The resume point does not match (wanted " + base + ", the server offered " + from + "); the partial file was removed"

    override fun httpDownloadPartShort(expected: Long, actual: Long): String =
        "The partial file is incomplete (expected " + expected + " bytes, read " + actual + "); it was removed"

    override fun httpDownloadNotReady(path: String): String = "Not ready to write yet: " + path

    override val httpDownloadCancelled: String = "The download was cancelled"

    override fun httpDownloadInterrupted(got: Long, total: Long): String =
        "Download interrupted: " + got + " of " + total + " bytes received"

    override fun httpDownloadSizeMismatch(expected: Long, actual: Long): String =
        "Size mismatch: expected " + expected + ", got " + actual

    override fun httpDownloadSha1Mismatch(expected: String, actual: String): String =
        "sha1 check failed: expected " + expected + ", got " + actual

    override fun httpDownloadFailedWith(reason: String): String = "Download failed: " + reason

    override val httpDownloadProbeCancelled: String = "Cancelled while probing segments"

    override fun httpDownloadNoPartial(status: Int): String =
        "The segment request did not get a 206 (HTTP " + status + ")"

    override fun httpDownloadSegmentNotReady(path: String): String =
        "The segment is not ready to be written: " + path

    override val httpDownloadSegmentCancelled: String = "The segment download was cancelled"

    override fun httpDownloadSegmentShort(got: Long, expected: Long): String =
        "This segment only received " + got + " of " + expected + " bytes"

    override val httpDownloadPromoteCancelled: String = "Cancelled while writing the target file"

    override fun modsNameList(names: List<String>): String =
        names.joinToString(", ")

    override fun modsFailReason(title: String, reason: String): String =
        title + " (" + reason + ")"

    // ---- 整合包页（docs/73 H3 第十六批）----

    override fun modpackDropOneOnly(name: String): String =
        "One pack at a time: starting with " + name + ", drop the rest once this one is done."

    override fun modpackRepairProgress(done: Int, total: Int, doneSize: String, totalSize: String): String =
        "Filled in " + done + " / " + total + " (" + doneSize + " / " + totalSize + ")"

    override fun modpackRepairDone(count: Int): String =
        "All caught up: " + count + " files are on disk now, go launch it."

    override fun modpackFormatLine(kindLabel: String, gameSummary: String): String =
        "Format " + kindLabel + " · game " + gameSummary

    override fun modpackSourceLine(kindLabel: String, summary: String): String =
        "Source " + kindLabel + " · game " + summary

    override fun modpackFileCountSize(files: Int, sizeText: String): String =
        files.toString() + " files to download, " + sizeText + " in total"

    override fun modpackContentFiles(total: Int, detail: String): String =
        "Config layer, " + total + " files: " + detail

    override fun modpackRemoteFileCount(files: Int, title: String): String =
        files.toString() + " files to download" + (if (title.isEmpty()) "" else " (" + title + ")")

    override fun modpackOverrideDirs(dirs: String): String =
        "Override layers: " + dirs

    override fun modpackCanceledAt(step: String): String =
        "The import stopped at (" + step + "). Files already downloaded stay in the instance folder, but this run is over: pressing Start the import again redoes the whole pack and may create a second instance."

    override fun modpackFinishedTitle(name: String, incomplete: Boolean): String =
        (if (incomplete) "Import incomplete: " else "Import finished: ") + name

    override fun modpackFinishedDetail(downloadedFiles: Int, downloadedBytes: String, overrideFiles: Int, contentFiles: Int, modJars: Int, duration: String): String =
        "Downloaded " + downloadedFiles + " files (" + downloadedBytes + "), wrote " + overrideFiles + " overrides (of " + contentFiles + " in the pack, " + modJars + " of them mod jars), took " + duration

    override fun modpackDownloadsLine(author: String, downloads: String): String =
        (if (author.isEmpty()) "" else author + " · ") + downloads + " downloads"

    override fun modpackDurationSeconds(seconds: Long): String =
        seconds.toString() + " seconds"

    override fun modpackDurationMinutes(minutes: Long, seconds: Long): String =
        minutes.toString() + " min " + seconds + " s"

    override fun modpackDurationHours(hours: Long, minutes: Long): String =
        hours.toString() + " h " + minutes + " min"

    // ---- 整合包解析（docs/73 H3 第六十七批）----

    override val modpackUnnamed: String = "Unnamed modpack"

    override val modpackParseFailed: String = "parse failed"

    override fun modpackBadJson(file: String, reason: String): String = file + " is not valid JSON: " + reason

    override fun modpackNotMinecraft(game: String): String = "This pack targets \"" + game + "\", not Minecraft."

    override fun modpackUnknownFormatVersion(format: Int, supported: Int): String =
        "The pack declares formatVersion " + format + "; this launcher has only been verified against " + supported + ", so it is read as " + supported + "."

    override val modpackNoMinecraftDep: String = "The pack declares no dependencies.minecraft, so the game version to install is unknown."

    override fun modpackUnknownLoader(key: String): String = "The pack declares a loader this launcher does not know (\"" + key + "\"); ignored."

    override fun modpackSkipEscapedPath(path: String): String = "Skipped a path that escapes the instance directory: " + path

    override fun modpackSkipNoUrl(path: String): String = "Skipped a file with no download URL: " + path

    override fun modpackSkippedClientFiles(count: Int): String = count.toString() + " files are marked as not needed on the client and were skipped."

    override fun modpackMissingSha1(count: Int): String = count.toString() + " files have no sha1, so their integrity cannot be verified after download."

    override fun modpackDroppedEscapedFiles(count: Int): String = count.toString() + " files pointed outside the instance directory and were dropped."

    override val modpackBadPackmeta: String = "mcbbs.packmeta is not valid JSON; falling back to manifest.json."

    override val modpackBadManifest: String = "manifest.json is not valid JSON either."

    override val modpackNoMetaFile: String = "Neither mcbbs.packmeta nor manifest.json in this pack could be read."

    override val modpackNoGameVersion: String =
        "This pack does not say which game version it needs (addons has no game, and the CurseForge manifest.json has no minecraft.version), so it cannot be installed."

    override fun modpackOptifineIgnored(version: String): String =
        "The pack declares OptiFine " + version + "; this launcher does not support it yet, so it was ignored (launching still works, just without HD fixes)."

    override fun modpackUnknownAddon(id: String): String = "The pack declares an unknown component (\"" + id + "\"); ignored."

    override val modpackManifestOnly: String = "The pack only has manifest.json (no mcbbs.packmeta), so its MCBBS fields are read."

    override val modpackCurseManifest: String = "This is a CurseForge-style manifest.json, so its minecraft fields are read."

    override fun modpackArchiveMissing(path: String): String = "This file does not exist: " + path

    override fun modpackArchiveEmpty(name: String): String = "This file is empty: " + name

    override fun modpackZipNoEntries(name: String): String = "The archive contains no files: " + name

    override fun modpackMetaFileMissing(file: String): String = "Could not find " + file + " inside the pack."

    override fun modpackUnknownFormat(indexName: String, metaName: String): String =
        "This modpack format is not recognised (it has neither " + indexName + " nor " + metaName +
            "). Prism/HMCL mmc-pack.json packs are not implemented yet."

    override fun modpackZipOpenFailed(reason: String): String = "Could not open the archive (not a zip, or the file is damaged): " + reason

    override val modpackZipOpenFailedHint: String = "Make sure the file is complete and not held open by another program, then pick it again."

    override val modpackUnknownError: String = "unknown error"

    override fun modpackReadingArchive(name: String): String = "Reading " + name

    override fun modpackPreparingInstall(summary: String): String = "Preparing to install " + summary

    override val modpackCanceledInstallingGame: String = "canceled while installing the game itself"

    override fun modpackInstanceDirFailed(path: String): String = "Could not create the instance folder: " + path

    override val modpackInstanceDirFailedHint: String = "Check whether the game folder is writable and whether the disk is full."

    override fun modpackFileCount(count: Int): String = count.toString() + " files"

    override fun modpackDownloadedProgress(done: Int, total: Int): String = "Done " + done + " / " + total + " files"

    override fun modpackDownloadInterrupted(reason: String): String = "Downloading the pack files was interrupted: " + reason

    override val modpackDownloadInterruptedHint: String = "Check the network or try another download source."

    override fun modpackDownloadFailed(count: Int, detail: String): String = count.toString() + " files could not be downloaded: " + detail

    override fun modpackExtracting(layers: List<String>): String = "Extracting " + layers.joinToString(" → ")

    override val modpackWritingSettings: String = "Writing the instance settings"

    override fun modpackWriteArgsFailed(reason: String): String = "Could not write the pack's launch arguments into the instance: " + reason

    override val modpackReadyToLaunch: String = "Ready to launch"

    override fun modpackVerifying(count: Int): String = "Verifying " + count + " files"

    override fun modpackVerifiedProgress(done: Int, total: Int): String = "Verified " + done + " / " + total + " files"

    override fun modpackWriteFileFailed(path: String): String = "Could not create this file: " + path

    override fun modpackExtractFileFailed(path: String, reason: String): String = "Could not extract " + path + ": " + reason

    override fun modpackOverridesSkippedUserData(count: Int): String =
        count.toString() + " overrides files would overwrite existing saves/screenshots/logs and were skipped (allow overwriting and import again to replace them)."

    override fun modpackOverridesSkippedEscape(count: Int): String =
        count.toString() + " overrides files pointed outside the instance folder and were dropped."

    override fun modpackOverridesEmpty(dirs: List<String>): String =
        "The " + dirs.joinToString("/") + "/ folder in the pack is empty: this pack carries no files at all, so the import only gets the game itself and its loader. Tick \"mods\" when exporting and export again to include them."

    override val modpackModsEmpty: String =
        "The mods/ folder in the pack is empty (0 jars): the import will have no mods. If this pack was exported here, make sure \"mods\" was ticked when exporting."

    // ---- Forge / NeoForge installers (docs/73 H3 batch 68) ----

    override fun installerLookupVersions(loader: String, gameVersion: String): String =
        "Looking up " + loader + " builds for " + gameVersion + "…"

    override fun installerAlreadyInstalled(versionId: String): String =
        versionId + " is already installed here; skipping the install"

    override fun installerReuse(name: String): String = "Reusing the downloaded installer " + name

    override fun installerDownload(name: String): String = "Downloading " + name

    override fun installerDownloadProgress(done: Int, total: Int): String =
        "Downloading the installer " + done + "/" + total

    override fun installerDownloadFailed(loader: String, reason: String): String =
        "The " + loader + " installer download failed: " + reason

    override fun installerNotJar(loader: String, path: String): String =
        "The " + loader + " installer that was downloaded is not a valid jar: " + path

    override val installerWriteProfiles: String =
        "Writing launcher_profiles.json (the installer requires it)"

    override fun installerRunning(loader: String, minutes: String, logName: String): String =
        "Running the " + loader + " installer (about " + minutes + " minutes; log: " + logName + ")"

    override val installerVerifying: String = "Verifying the install result"

    override fun installerExitCode(loader: String, code: Int, logPath: String): String =
        "The " + loader + " installer exited with code " + code + "; log at " + logPath

    override fun installerNoVersionJson(versionId: String, logPath: String): String =
        "The installer finished but produced no " + versionId + ".json; log at " + logPath

    override fun installerWrongProfile(
        loader: String,
        inheritsFrom: String?,
        mainClass: String,
        logPath: String,
    ): String =
        "The version json that came out does not look like " + loader + " (inheritsFrom=" + inheritsFrom +
            ", mainClass=" + mainClass + "); log at " + logPath

    override val installerUnknownError: String = "Unknown error"

    override fun clientJarExists(mb: Long): String = "The version jar is already there (" + mb + " MB)"

    override fun clientJarMissingVanilla(loader: String, vanillaVersion: String, path: String): String =
        "Missing the vanilla " + vanillaVersion + ".jar, so the " + loader + " version jar cannot be completed; " +
            "install vanilla " + vanillaVersion + " first (path: " + path + ")"

    override fun clientJarCopy(from: String, to: String): String = "Copying the vanilla jar " + from + " → " + to

    override val clientJarCopyCanceled: String = "Canceled while copying the version jar"

    override fun forgeNoVersions(gameVersion: String): String =
        "Forge has no release for " + gameVersion + ", and the maven version list could not be fetched either"

    override fun neoforgeNoRelease(vanillaVersion: String): String =
        "NeoForge has no release for " + vanillaVersion + "; install vanilla from the Downloads page first, " +
            "or pick a game version that NeoForge supports."

    override fun neoforgeCannotPick(vanillaVersion: String): String =
        "No NeoForge build in the list can be installed on " + vanillaVersion

    override val neoforgeNoInstallerProfile: String =
        "The installer has no readable version.json, so the target check is skipped"

    override fun neoforgeTargetMismatch(chosen: String, declared: String, wanted: String): String =
        "NeoForge " + chosen + " is for Minecraft " + declared + ", not " + wanted +
            "; pick another version, or install " + declared + " first."

    override fun neoforgeTargetConfirmed(chosen: String, declared: String): String =
        "Confirmed that " + chosen + " targets Minecraft " + declared

    override val neoforgeNoLibraryList: String =
        "The installer has no readable library list, so pre-fetching is skipped"

    override fun neoforgeLibrariesPresent(count: Int): String =
        "All " + count + " libraries are already present"

    override fun neoforgePreparingLibraries(count: Int, skipped: Int): String =
        "Pre-fetching " + count + " libraries" +
            (if (skipped > 0) " (" + skipped + " already present)" else "")

    override fun neoforgePreparingLibrariesProgress(done: Int, total: Int): String =
        "Pre-fetching libraries " + done + "/" + total

    override fun neoforgeLibrariesFailed(count: Int, detail: String): String =
        "NeoForge libraries: " + count + " could not be downloaded, so the installer will come up short.\n" + detail

    // ---- 下载失败的说法（docs/73 H3 第六十九批）----

    override fun downloadHeadline(count: Int, kind: String): String =
        (if (count == 1) "1 file could not be downloaded: " else count.toString() + " files could not be downloaded: ") + kind

    override val downloadKindContent: String = "what arrived does not match the manifest, so it has to be downloaded again"

    override val downloadKindNetwork: String = "the connection probably dropped; retrying usually fixes it"

    override val downloadKindServer: String = "the server did not hand it over; the address or mirror may be wrong"

    override val downloadKindDisk: String = "it could not be written to disk; check free space and folder permissions"

    override val downloadKindMixed: String = "more than one cause, see the lines below"

    override val downloadHintContent: String = "Download these files again; what already arrived is skipped."

    override val downloadHintNetwork: String = "Check the connection and retry once; what already arrived is skipped."

    override val downloadHintServer: String = "Try another download source; what already arrived is skipped."

    override val downloadHintDisk: String = "Free up disk space or check folder permissions, then retry; what already arrived is skipped."

    override val downloadHintMixed: String = "Retry once and see; what already arrived is skipped."

    override fun downloadLine(name: String, reason: String): String = name + ": " + reason

    override fun downloadMore(rest: Int): String =
        if (rest == 1) "1 more not listed" else rest.toString() + " more not listed"

    override fun modpackRepairStillMissing(count: Int, detail: String): String =
        (if (count == 1) "1 file still could not be downloaded: " else count.toString() + " files still could not be downloaded: ") + detail

    override fun modpackRepairMismatch(summary: String): String =
        "The files arrived but still do not match the manifest: " + summary

    // ---- 服务端运行期日志（docs/73 H3 第七十批）----

    override val serverNoticeNoHost: String = "The process backend is not wired up, so the server cannot start."

    override fun serverNoticeNoDir(dir: String): String = "No such folder: " + dir

    override val serverNoticeNoScript: String =
        "There is no start script (start.bat / run.bat) in this folder. Install the server above first, or drop the script in."

    override fun serverNoticeEula(url: String, fileName: String): String =
        "The EULA is not accepted: the folder has no eula=true. Clicking Install above writes it for you; " +
            "to start it by hand, read " + url + " first and then edit " + fileName + "."

    override fun serverLogStart(script: String): String = "[start] " + script

    override fun serverNoticeStartFailed(reason: String): String = "Could not start: " + reason

    override val serverNoticeStartCanceled: String = "The start was cancelled."

    override fun serverLogScheduledRestart(clock: String): String = "[schedule] " + clock + " hit, restarting the server"

    override fun serverLogScheduledRun(clock: String, command: String): String =
        "[schedule] " + clock + " hit, running: " + command

    override fun serverLogScheduledSendFailed(reason: String): String = "[schedule] could not send: " + reason

    override val serverLogScheduledRestartGaveUp: String = "[schedule] it did not stop, so this restart is skipped"

    override fun serverLogRconAttached(port: Int): String =
        "[local] RCON attached (127.0.0.1:" + port + "); commands now go through it"

    override fun serverLogRconUnreachable(port: Int): String =
        "[local] RCON is unreachable (127.0.0.1:" + port + "); commands fall back to stdin"

    override fun serverLogExit(code: Int): String = "[exit] exit code " + code

    override fun serverLogCrashGaveUp(count: Int): String =
        "[crash] " + count + " failures in a row, so auto-restart is off per your settings. " +
            "Read the first error in the console, fix it, then start it by hand."

    override fun serverLogCrashRetry(count: Int, seconds: Int): String =
        "[crash] abnormal exit number " + count + ", restarting in " + seconds + " s"

    override val serverCommandEmpty: String = "The command is empty, so nothing was sent."

    override fun serverLogLocalCommand(command: String): String = "[local] " + command

    override fun serverLogRconReply(line: String): String = "[RCON] " + line

    override fun serverLogRconSendFailed(reason: String): String = "[RCON] could not send: " + reason

    override val serverLogStdinClosed: String = "[local] could not send: stdin is already closed"

    override val serverCommandStdinClosed: String = "stdin is already closed"

    override val serverLogStopRequested: String = "[local] stop"

    override val serverLogForceKilled: String = "[local] it did not exit within 15 s, killing it"

    // ---- 服务端端口（docs/73 H3 第七十批）----

    override fun portOccupiedBy(people: List<String>): String =
        "Currently held by " + people.joinToString(", ") + "."

    override fun portOwner(name: String, pid: Long): String = name + " (pid " + pid + ")"

    override val portOwnerUnknown: String = "some program"

    override fun portOccupied(port: Int, who: String, propertiesPath: String): String =
        "Port " + port + " is already taken by another program, so the server cannot bind and will exit right away. " + who +
            "The line to change is server-port in " + propertiesPath + "; " +
            "pick a free port and start it again. Another possibility is that your old server is still running — close it instead of changing the port."

    override fun portBindFailure(port: Int, propertiesPath: String): String =
        "The server failed to bind port " + port + " (that FAILED TO BIND TO PORT / " +
            "Address already in use line in the log means exactly this). The most common cause is another program already listening on that port, " +
            "including another server you left running. Changing server-port in " + propertiesPath +
            " to a free port is the quickest fix; if you are sure nothing else holds it, a reboot clears it too."

    // ---- 诊断包（docs/73 H3 第七十一批）----

    override val diagBundleTitle: String = "Platypus Launcher diagnostic bundle"

    override fun diagBundleGeneratedAt(time: String): String = "Generated at: " + time

    override fun diagBundleVersion(version: String): String = "Launcher version: " + version

    override val diagBundleContents: String = "What is inside:"

    override val diagBundleEntryDiagnosis: String =
        "  diagnosis.txt            -- the text from the Diagnosis page; start here, it is the quickest"

    override val diagBundleEntrySystem: String = "  system.txt               -- system, Java, game folder"

    override val diagBundleEntrySettings: String =
        "  settings-redacted.json   -- settings, with the Microsoft app ID and CurseForge key cleared"

    override val diagBundleEntryInstances: String = "  instances.json           -- registered instances (folder and name only)"

    override val diagBundleEntryLogs: String = "  logs/                    -- the most recent launch logs"

    override val diagBundleEntryCrashes: String = "  crash-reports/           -- the most recent crash report, if there is one"

    override val diagBundleEntryInstance: String = "  instance/                -- the version json of that instance"

    override val diagBundleDeleted: String =
        "Removed: account tokens, the Microsoft app ID, the CurseForge key, and the user name in paths (replaced with <home>)."

    override val diagBundleScanFirst: String =
        "Still worth a look before you send it: folder names sometimes carry someone else's nickname."

    override fun diagSysLauncher(value: String): String = "Launcher: " + value

    override fun diagSysSystem(value: String): String = "System: " + value

    override fun diagSysOsVersion(value: String): String = "System version: " + value

    override fun diagSysBundledJava(value: String): String = "Bundled Java: " + value

    override fun diagSysCores(count: Int): String = "Processor cores: " + count

    override fun diagSysMemory(mb: Long): String = "Available memory (from the JVM): " + mb + " MB"

    override fun diagSysGameRoot(value: String): String = "Game folder: " + value

    override fun diagSysInstance(value: String): String = "Instance: " + value

    override val diagSysNoInstance: String = "no instance selected"

    override val diagSysJavaFound: String = "Java found:"

    override val diagSysJavaNone: String = "  none at all"

    override val diagSysJavaManaged: String = "managed by the launcher"

    override fun diagSysJavaRow(major: Int, path: String, vendor: String?, managed: Boolean): String =
        "  " + major + " · " + path + (vendor?.let { " · " + it } ?: "") +
            (if (managed) " · " + diagSysJavaManaged else "")

    override val diagSysPreview: String = " (preview)"

    override fun diagTailOmitted(kb: Long): String = "... (" + kb + " KB above omitted)"

    override fun diagBundleWriteFailed(path: String): String = "Could not write this file: " + path

    // ---- 陶瓦联机安装（docs/73 H3 第七十二批）----

    override val terracottaInstallFailed: String = "Could not install Terracotta"

    override val terracottaCheckingLatest: String = "Asking for the official latest version…"

    override fun terracottaUpToDate(version: String): String = "Already up to date (" + version + ")"

    override fun terracottaUpdating(installed: String, latest: String): String =
        "Installed: " + installed + ", official latest: " + latest + ". Updating…"

    override val terracottaVersionUnknown: String = "unknown version"

    override val terracottaVerifying: String = "Verifying the downloaded file…"

    override val terracottaExtracting: String = "Extracting…"

    override fun terracottaInstalled(version: String): String = "Installed (" + version + ")"

    override fun terracottaLatestUnavailable(reason: String, builtin: String): String =
        "Could not reach the official latest version (" + reason + "), using the bundled " + builtin + "."

    override val terracottaNoSha256: String =
        "This official version ships no sha256, so the checksum is skipped (the channel still has to be the official https address)."

    override fun terracottaDownloading(host: String): String = "Downloading Terracotta (" + host + ")…"

    override val terracottaEmptyDownload: String = "the download came back empty"

    override fun terracottaSourceFailure(host: String, reason: String): String = host + ": " + reason

    override fun terracottaAllSourcesFailed(tried: List<String>): String =
        "Could not download Terracotta; every source was tried: " + tried.joinToString("; ")

    override fun terracottaManualHint(asset: String, dir: String): String =
        "You can also download " + asset + " yourself and extract it into " + dir +
            "; once it is there, \"Check for updates\" will pick it up."

    override val terracottaDirPlaceholder: String = "the Terracotta folder"

    override fun terracottaUnzipFailed(path: String): String = "Could not open the downloaded archive: " + path

    override fun terracottaDirUnwritable(path: String): String = "Could not create the Terracotta folder: " + path

    override val terracottaDirUnwritableHint: String = "Check whether that path is writable, or pick another game root."

    override fun terracottaNoExe(path: String): String =
        "Extraction finished but there is no terracotta executable in " + path

    override val terracottaNoExeHint: String =
        "The archive may be only half downloaded. Delete that folder and install again."

    override val terracottaChecksumMismatch: String =
        "The downloaded Terracotta failed its checksum (something in between may have altered it); it has been deleted. Install again."

    override val terracottaChecksumMismatchHint: String =
        "If this keeps happening, something in the network path is rewriting the content: switch networks, or download the package from the receipt page yourself and extract it into the Terracotta folder."

    // ---- 安卓启动（docs/73 H3 第七十三批）----

    override val androidRendererGl4esLabel: String = "GL4ES (safe, tops out at GL 2.1)"

    override val androidRendererGl4esNote: String =
        "Works on almost any phone but only reaches GL 2.1 — vanilla 1.17+ needs GL 3.2 and will crash early during startup."

    override val androidRendererZinkLabel: String = "Zink (reaches GL 4.x, needs Vulkan)"

    override val androidRendererZinkNote: String =
        "Translates GL through Vulkan, so GL 3.2+ and newer mods work; needs a working Vulkan driver, and 64-bit packages only."

    override val androidRendererLtwLabel: String = "LTW (experimental)"

    override val androidRendererLtwNote: String =
        "An experimental layer with the most problems; pick it only if you already know what you are doing."

    override val androidDropMemory: String =
        "Memory is set by the instance's max memory setting; this line would fight with it."

    override val androidDropBits: String = "There is no 32/64-bit VM choice on Android, so this line does nothing."

    override val androidDropXint: String = "With JIT off the game drops to single-digit frame rates."

    override val androidDropUnsupported: String = "The Android runtime has no support for this line."

    override val androidCheckGameDir: String = "Game directory"

    override val androidCheckJavaRuntime: String = "Java runtime"

    override val androidCheckRenderer: String = "Renderer"

    override val androidCheckRendererLib: String = "Renderer library"

    override val androidCheckTmpDir: String = "Temp directory"

    override val androidCheckNativeDir: String = "Native library directory"

    override fun androidCheckMissing(path: String): String = "Missing: " + path

    override fun androidCheckJavaMissing(path: String): String = "Not installed: " + path

    override fun androidCheckJavaNoRelease(path: String): String =
        "The folder exists but has no release file; extraction probably stopped halfway: " + path

    override fun androidCheckJavaNoLibjvm(path: String): String =
        "libjvm.so not found, so this runtime is incomplete: " + path

    override fun androidCheckRendererOnAbi(renderer: String, abi: String): String =
        renderer + " (package available on " + abi + ")"

    override fun androidCheckRendererNotOnAbi(renderer: String, abi: String): String =
        renderer + " has no library on " + abi + "; switch to GL4ES."

    override fun androidCheckNotExtracted(path: String): String = "Not extracted yet: " + path

    override fun androidCheckTmpMissing(path: String): String =
        "Missing; it must be created before launching: " + path

    override fun androidCheckLine(label: String, detail: String): String = label + ": " + detail

    override fun androidCheckBlocked(lines: List<String>): String = lines.joinToString("; ")

    override val androidPrepVersionUnreadable: String =
        "The version file cannot be read; download the game files first."

    override fun androidPrepReady(mainClass: String, count: Int): String =
        "Launch preparation complete: " + mainClass + ", " + count + " arguments in total."

    override fun androidPrepDroppedArg(arg: String, reason: String): String = "Dropped " + arg + ": " + reason

    override fun androidPrepVersionFile(name: String): String = "The version file cannot be read: " + name + ".json"

    override fun androidGfxSummary(renderer: String, abi: String, count: Int, size: String): String =
        renderer + " (" + abi + "), " + count + " files, about " + size

    override val androidGfxUnknown: String = "unknown"

    override val androidGfxStepReady: String = "Ready"

    override val androidGfxStepDownload: String = "Downloading"

    override val androidGfxStepVerify: String = "Verifying"

    override val androidGfxStepDone: String = "Done"

    override val androidGfxVerifyDetail: String = "file sizes"

    override fun androidGfxProgressDetail(done: Int, total: Int): String = done.toString() + "/" + total + " files"

    override fun androidGfxDownloadFailed(reason: String, dir: String): String =
        "Could not download the renderer: " + reason + " (whatever finished stays in " + dir + "; start again to resume)"

    override fun androidGfxDirUnwritable(path: String): String =
        "Could not create the native library directory " + path + "; check storage permissions"

    override fun oneClickParsingMeta(versionId: String): String = "Reading version metadata for " + versionId

    override fun oneClickMetaFailed(reason: String): String = "Could not fetch version metadata: " + reason

    override fun oneClickPlanFiles(count: Int): String = count.toString() + " files in total"

    override fun oneClickResumed(count: Int, megabytes: Long): String =
        " (" + count + " resumed from last time, saved " + megabytes + " MB)"

    override fun oneClickDownloadProgress(done: Int, total: Int): String =
        "Downloaded " + done + " / " + total + " files"

    override fun oneClickDownloadInterrupted(reason: String): String = "Download interrupted: " + reason

    override val oneClickDownloadInterruptedHint: String =
        "Check the network or pick another download source."

    override fun oneClickDownloadFailures(count: Int, detail: String): String =
        count.toString() + " files failed to download: " + detail

    override fun oneClickJavaNeeded(major: Int): String = "This version needs Java " + major

    override fun oneClickJavaProbeFailed(reason: String): String =
        "Could not detect the local Java: " + reason

    override fun oneClickJavaMissing(major: Int, component: String?): String =
        "No Java " + major + " on this machine, downloading" +
            (component?.let { " (" + it + ")" } ?: "")

    override fun oneClickJavaDownloading(major: Int): String = "Downloading Java " + major

    override fun oneClickCancelled(loader: String): String = "Cancelled while installing " + loader

    override val oneClickDuplicateCopying: String =
        "This version is already installed; saving as a new instance…"

    override fun oneClickCopyFailed(reason: String): String =
        "Could not copy the version directory: " + reason

    override fun oneClickCopiedFrom(oldId: String, newId: String): String =
        "Copied " + oldId + " to " + newId

    override val oneClickRegistering: String = "Writing the instance registry"

    override fun oneClickRegisterFailed(reason: String): String =
        "Could not write the instance registry: " + reason

    override val oneClickRegisterFailedHint: String =
        "Check that the game directory is writable and the disk is not full."

    override val oneClickDone: String = "Ready to launch"

    override val localKindMod: String = "Mods"

    override val localKindShader: String = "Shaders"

    override val localKindResourcePack: String = "Resource packs"

    override val localKindDatapack: String = "Data packs"

    override val localNoFiles: String = "No files selected."

    override fun localPlaced(dirs: String, names: String): String = "Placed into " + dirs + ": " + names

    override fun localAlreadyThere(names: String): String = "Already there: " + names

    override fun localRejected(name: String, reason: String, hint: String): String =
        name + " was not placed — " + reason + " " + hint

    override fun localNamesMore(first: String, second: String, count: Int): String =
        first + ", " + second + " and " + count + " in total"

    override fun localNameList(names: List<String>): String = names.joinToString(", ")

    override val localKindUnknown: String =
        "Cannot tell what this file is: only mods (.jar) and shaders / resource packs / data packs (.zip) can go in."

    override val localKindUnknownHint: String =
        "Unzip plain archives into a folder first, or search for the same pack on the Download page."

    override fun localWrongSuffix(label: String, suffixes: String): String =
        label + " only take " + suffixes + "; this is not one."

    override val localWrongSuffixHint: String = "Double-check that you picked the right file."

    override fun localNameConflict(label: String): String =
        "There is already a file with the same name in the " + label + " folder, with different contents."

    override fun localNameConflictHint(dir: String, name: String): String =
        "Delete or rename " + dir + "/" + name + " first, then drop it again."

    override val localCopyHint: String =
        "Check that the target directory is writable and the disk has room."

    override val localCopyCancelled: String = "The copy was interrupted"

    override val localCopyCancelledHint: String = "Drop it again."

    override val localPickAgainHint: String =
        "Pick another file, or check in your file manager that it is still there."

    override fun localDirNotCreatable(path: String): String = "Could not create the directory: " + path

    override val localDirNotCreatableHint: String =
        "Check that the directory exists and is writable; if the whole instance folder is gone, create a new instance."

    override val localRejectedSeparator: String = "; "

    override val localSentenceSeparator: String = ". "

    override val localSentenceEnd: String = "."


    // ---- 服务端配置页（docs/73 H3 第十七批）----

    override fun propErrChoice(allowed: List<String>): String = "Must be one of " + allowed.joinToString(", ") + "."

    override fun propErrRange(min: Int, max: Int): String = "Must be between " + min + " and " + max + "."

    override fun serverConfigInvalid(count: Int): String = count.toString() + " fields are still wrong; fix them before saving."

    override fun serverConfigSaved(path: String, running: Boolean): String = if (running) {
        "Wrote " + path + ". The server is still running, so **this needs a restart to take effect**."
    } else {
        "Wrote " + path + "."
    }

    override fun serverConfigSaveFailed(reason: String): String = "Could not write server.properties: " + reason

    override fun serverConfigAddedToFile(who: String): String = "Added " + who + " to the file."

    override fun serverConfigAddedNextStart(who: String): String = "Added " + who + ". Takes effect the next time the server starts."

    override fun serverConfigAssumedOffline(who: String): String =
        "Added " + who + ", but **the network is unreachable, so the UUID was computed by the offline rule**." +
        " If this is a premium server, this player probably cannot join; add them again once you are online."

    override fun serverConfigAddFailed(reason: String): String = "Could not add: " + reason

    override fun serverConfigWhitelistRemoved(name: String, running: Boolean): String = (if (running) "Removed " + name + " from the whitelist file." else "Removed " + name + " from the whitelist.")

    override fun serverConfigWhitelistRemoveFailed(reason: String): String = "Could not remove: " + reason

    override fun serverConfigOpRemoved(name: String): String = "Removed " + name + " from ops.json."

    override fun serverConfigOpRemoveFailed(reason: String): String = "Could not remove: " + reason

    override fun serverConfigWhitelistTitle(count: Int): String = "Whitelist (" + count + ")"

    override fun serverConfigOpsTitle(count: Int): String = "Operators (" + count + ")"

    override fun serverConfigOpTrailing(levelLabel: String): String = levelLabel + " · Remove"

    override fun serverConfigFilesNote(whitelistPath: String, opsPath: String): String = "These lists live in " + whitelistPath + " and " + opsPath + ". The server writes these two files itself as well."

    override fun serverConfigUnknownOption(value: String): String = "The file says \"" + value + "\", which is not one of the options above (usually written by an older version or by a mod)."

    override fun serverNoticeRcon(command: String): String = "Sent " + command + " to the console; it takes effect immediately."

    override fun serverNoticeStdin(command: String): String = "Sent " + command + " to the console standard input; the receipt is on the servers page."

    override fun serverNoticeNotRunning(command: String): String = "The file was written, but the server process is gone, so " + command + " was not sent. It takes effect the next time the server starts."

    override fun serverNoticeFailed(command: String, reason: String): String = "The file was written, but " + command + " was not sent (" + reason + "). Go back a page and send it by hand."

    override fun serverLevelNotice(chosen: Int, configured: Int): String =
        if (chosen <= 0 || chosen == configured) ""
        else "Mind the level: the op command grants level " + configured +
        " from server.properties, while the level " + chosen + " you picked in the dialog only goes into ops.json. To use it, change Operator permission level to " + chosen + " and restart."

    override fun stepDetailLine(stepLabel: String, detail: String): String =
        stepLabel + ": " + detail

    override fun loaderFailedLine(loader: String, stepLabel: String, message: String): String =
        loader + " failed at " + stepLabel + ": " + message

    override fun gameInstallFailedLine(stepLabel: String, message: String): String =
        "Installing the game itself failed (" + stepLabel + "): " + message

    override fun stepStuckLine(stepLabel: String, reason: String): String =
        "Stuck at \"" + stepLabel + "\": " + reason

    override fun stepLoaderInstall(loader: String, version: String): String =
        "Installing " + loader + " " + version

    override fun stepNeoForgeLookup(gameVersion: String): String =
        "Looking up NeoForge builds for " + gameVersion

    override fun repairNetworkBroken(reason: String): String =
        "Repair was interrupted: " + reason


    // ---- 诊断页与网络诊断文本（docs/73 H3 第四批）----

    override fun diagLauncherLine(value: String) = "Launcher: " + value
    override fun diagSystemLine(value: String) = "System: " + value
    override fun diagJavaSelfLine(version: String, vendor: String) = "Bundled Java: " + version + " (" + vendor + ")"
    override fun diagGameRootLine(path: String, exists: Boolean) = "Game folder: " + path + if (exists) " (exists)" else " (missing)"
    override fun diagSettingsRootLine(path: String) = "Default folder in settings: " + path
    override fun diagInstancesLine(count: Int) = "Registered versions: " + count
    override fun diagCountValue(count: Int) = count.toString()
    override fun diagJavaNoneLine() = "Java runtimes: none found"
    override fun diagJavaLine(major: String, value: String) = "Java runtimes: " + major + " · " + value
    override fun diagJavaValue(path: String, vendor: String, managed: Boolean) = path + (if (vendor.isEmpty()) "" else " · " + vendor) + (if (managed) " · managed by the launcher" else "")
    override fun diagAccountNoneLine() = "Signed-in accounts: none (the offline identity is used)"
    override fun diagAccountName(name: String, kind: String) = name + " (" + kind + ")"
    override fun diagAccountLine(name: String, kind: String) = "Signed-in accounts: " + diagAccountName(name, kind)
    override fun diagCrashNoneLine() = "Latest crash: no crash-reports"
    override fun diagCrashLine(file: String, description: String, exception: String) = "Latest crash: " + file + (if (description.isEmpty()) "" else " · " + description) + (if (exception.isEmpty()) "" else " · " + exception)
    override fun diagCrashAdviceLine(advice: String) = "Crash verdict: " + advice
    override fun diagDetectFailed(reason: String) = "Java detection failed: " + reason
    override fun diagExportDone(entries: Int, path: String) = "Exported " + countOf(entries, "file") + " to " + path
    override fun diagExportFailed(reason: String) = "Export failed: " + reason
    override fun networkLinesHeader(label: String) = "Network: " + label
    override fun networkFindingLine(levelText: String, title: String, detail: String) = if (detail.isEmpty()) "Network · " + levelText + " · " + title else "Network · " + levelText + " · " + title + " (" + detail + ")"
    override fun networkHostResolveTitle(host: String) = host + " does not resolve"
    override fun networkResolveCountTitle(host: String, count: Int) = host + " resolves to " + countOf(count, "address")
    override fun networkAddressDetail(addresses: List<String>, millis: Long) = addresses.joinToString(", ") + " (" + millis + " ms)"
    override fun networkSlowTitle(hosts: List<String>) = "Slow resolve (" + hosts.joinToString(", ") + ")"
    override fun networkSlowDetail(seconds: Long) = "Over " + seconds + " seconds. A different DNS usually helps, or switch to a domestic mirror in settings to skip resolving these hosts."
    override fun networkProxySystemTitle(address: String) = "Requests go through the system proxy " + address
    override fun networkProxyUnknownDetail(address: String) = "The system value is not understood: " + address + ". Downloads still try; look here when something fails."
    override fun networkMissingTitle(count: Int) = countOf(count, "hostname") + " not tested"
    override fun networkMissingDetail(hosts: List<String>) = hosts.joinToString(", ") + " could not be tested this time, so the verdict only covers the ones that were."


    /** 三档计数，只列非零的那些。 */
    override fun networkCounts(problems: Int, warnings: Int, ok: Int): String {
        val parts = mutableListOf<String>()
        if (problems > 0) parts += countOf(problems, "problem")
        if (warnings > 0) parts += countOf(warnings, "warning")
        if (ok > 0) parts += countOf(ok, "passing check")
        return if (parts.isEmpty()) this[UiText.NET_COUNTS_NONE] else parts.joinToString(" · ")
    }

    /** 一行话结论：没测过 / 先解决问题 / 有提醒 / 全都好。 */
    override fun networkHeadline(tested: Int, problems: Int, warnings: Int): String = when {
        tested == 0 -> this[UiText.NET_HEADLINE_UNTESTED]
        problems > 0 -> countOf(problems, "problem") + " to fix first."
        warnings > 0 -> countOf(warnings, "thing") + " worth a look, but it connects."
        else -> this[UiText.NET_HEADLINE_HEALTHY]
    }

    /** 网络那一行开头的结论词。 */
    override fun networkLineLabel(problems: Int, warnings: Int): String = when {
        problems == 0 && warnings == 0 -> this[UiText.NET_LINE_LABEL_OK]
        problems == 0 -> this[UiText.NET_LINE_LABEL_WARN]
        else -> countOf(problems, "problem")
    }

    override fun listSeparator(): String = "; "


    // ---- 安装与导入运行器（docs/73 H3 第二十三批）----

    /** 一键安装的任务名。 */
    override fun installTaskTitle(versionId: String): String = "Install " + versionId

    /** 刚开始解析版本元数据时的第一句。 */
    override fun installParsingVersion(versionId: String): String =
        "Reading version metadata for " + versionId + "..."

    /** 装完的通知标题。 */
    override fun installDoneTitle(versionId: String): String = "Installed: " + versionId

    /** 装完的通知正文。 */
    override fun installDoneBody(duration: String): String =
        "Took " + duration + ". Click here to launch it."

    /** 结果页第一句。 */
    override fun installOutcomeHead(versionId: String): String = "Done: " + versionId

    /** Fabric / Legacy Fabric 那一段：加载器版本、库个数、可选的下行字节数。 */
    override fun installLoaderLibraries(
        loader: String,
        loaderVersion: String,
        libraries: Int,
        size: String,
    ): String {
        val body = loader + " " + loaderVersion + ", " + countOf(libraries, "library")
        return " (" + (if (size.isEmpty()) body else body + ", " + size) + ")"
    }

    /** Forge / NeoForge 那一段：官方安装器的退出码与日志文件。 */
    override fun installLoaderInstaller(
        loader: String,
        version: String,
        exitCode: Int,
        logName: String,
    ): String =
        " (" + loader + " " + version + ", installer exit code " + exitCode + ", log " + logName + ")"

    /** 结果页末段：Java 版本、这次是不是新下的、内存，以及总用时。 */
    override fun installOutcomeTail(
        javaMajor: Int,
        javaInstalled: Boolean,
        memoryMb: Int,
        duration: String,
    ): String =
        ", Java " + javaMajor +
            (if (javaInstalled) " (downloaded this time)" else " (already on this machine)") +
            ", " + memoryMb + " MB of memory (change it on the launch page), " + duration + " elapsed"

    /** 整合包导入的任务名。 */
    override fun importTaskTitle(name: String): String = "Import " + name

    /** 这个平台上一个可装的版本都没有。 */
    override fun importNoVersionsOnPlatform(title: String): String =
        "No installable version of " + title + " on this platform."

    /** 正在读某个版本的文件清单。 */
    override fun importReadingManifest(name: String): String =
        "Reading the file list for " + name + "..."

    /** 清单到手，等用户确认。 */
    override fun importManifestReady(manifestName: String, versionName: String, files: Int): String =
        "Got the file list for " + manifestName + " " + versionName + " (" + countOf(files, "file") +
            "). Review it below, then start the import."

    /** 导入完的通知标题。 */
    override fun importDoneTitle(name: String): String = "Modpack installed: " + name

    /** 导入完的通知正文。 */
    override fun importDoneBody(overrideFiles: Int, duration: String): String =
        "Wrote " + countOf(overrideFiles, "file") + " from the pack, took " + duration +
            ". Click here to launch it."

    /** 有文件没下齐时的通知标题。 */
    override fun importMissingTitle(missing: Int, name: String): String =
        "Modpack installed, " + countOf(missing, "file") + " short: " + name

    /** 有文件没下齐时的通知正文。 */
    override fun importMissingBody(missing: Int): String =
        countOf(missing, "file") + " from the pack did not download. On the modpack page, use " +
            "“Fill in the missing files” to fetch just those — no need to redo the whole pack."

    /** Modrinth 上没有适配这个版本与加载器的包。 */
    override fun importNoCompatiblePack(title: String, gameVersion: String?, loader: String): String =
        "No .mrpack for " + title + " matches" + (if (gameVersion.isNullOrBlank()) "" else " " + gameVersion) +
            " / " + loader + ". Try another game version or loader."

    /** 挑最新那个之前的说明。 */
    override fun importVersionCount(count: Int): String =
        "Found " + countOf(count, ".mrpack file") + ", picking the newest..."

    /** 正在下哪个文件。 */
    override fun importDownloading(fileName: String): String = "Downloading " + fileName

    /** .mrpack 下好，等用户确认。 */
    override fun importDownloaded(manifestName: String, versionNumber: String, size: String): String =
        "Downloaded " + manifestName + " " + versionNumber + " (" + size +
            "). Review it below, then start the import."

    /** 槽位被别的任务占着；[titles] 是正在跑的那几个任务名。 */
    override fun importBusyWithOthers(titles: List<String>): String {
        val busy = this[UiText.INSTALL_BUSY_HINT]
        return if (titles.isEmpty()) busy else busy + " (running now: " + titles.joinToString(", ") + ")"
    }


    // ---- 账号页（docs/73 H3 第十三批）----


    override fun accountCodeRemaining(seconds: Int): String =
        if (seconds > 0) seconds.toString() + " seconds left — nothing else to press once it is typed in."
        else this[UiText.ACCOUNT_CODE_NO_WAIT]

    override fun accountAuthlibNote(path: String): String =
        "Launching also needs an authlib-injector in the JVM arguments (the first run downloads a few " +
        "dozen KB into " + path + "); without it the game cannot see who you are."

    override fun accountLoginDone(relogin: Boolean, name: String): String =
        (if (relogin) "Signed in again: " else "Signed in: ") + name +
        ". Launching the game will use this account from now on."

    override fun accountLoginFailed(relogin: Boolean, reason: String): String =
        (if (relogin) "Signing in again failed: " else "Sign-in failed: ") + reason

    override fun accountExternalLoginDone(name: String): String =
        "Signed in to the external server as " + name +
        ". Launching the game will use this account from now on."

    override fun accountExternalLoginFailed(reason: String): String =
        "External sign-in failed: " + reason

    override fun accountRemoved(name: String): String =
        "Removed " + name + " from the list (only the local token is deleted; the account itself is fine)."

    override fun accountRemoveFailed(reason: String): String =
        "Remove failed: " + reason

    override fun accountCurrentLine(detail: String): String =
        "Current: " + detail

    override fun accountServerLine(address: String): String =
        "External sign-in · " + address

    override fun accountMicrosoftLine(uuid: String): String =
        "Microsoft account · " + uuid

    override fun accountLastLoginLine(stamp: String, ownership: String): String =
        "Last sign-in: " + stamp + (if (ownership.isEmpty()) "" else " · " + ownership)

    // ---- 实例详情页（docs/73 H3 第四批）----

    override fun gameLine(version: String, loader: String?): String =
        "Minecraft " + version + (loader?.let { " · Loader " + it } ?: "")

    override fun mergePartial(copied: Int, skipped: Int, failed: Int): String =
        "Merged part of it: copied " + countOf(copied, "file") + ", skipped " + skipped +
            " with the same name, " + countOf(failed, "file") + " failed. The failures went to a list " +
            "outside the log; you can copy those files over from the instance folder by hand."

    override fun mergeDoneSkipped(copied: Int, skipped: Int): String =
        "Merged: copied " + countOf(copied, "file") + " and skipped " + skipped +
            " with the same name (whatever the game root already had was left alone)."

    override fun mergeDone(copied: Int, toDir: String): String =
        "Merged: copied " + countOf(copied, "file") + " to " + toDir + "."

    override fun packToggled(fileName: String, enabled: Boolean): String =
        (if (enabled) "Enabled " else "Disabled ") + fileName

    override fun deletedFile(fileName: String): String = "Deleted " + fileName

    override fun fileAlreadyGone(fileName: String): String = "The file was already gone: " + fileName

    override fun deleteRegistryFailed(summary: String, detail: String): String =
        summary + " But removing the registration failed: " + detail

    override fun repairStarted(problemFiles: Int): String =
        "Repairing " + countOf(problemFiles, "file") + "…"

    override fun repairProgress(done: Int, total: Int, doneSize: String, totalSize: String): String =
        "Repaired " + done + "/" + total + " · " + doneSize + " / " + totalSize

    override fun repairDoneWithFailures(detail: String): String =
        "The repair finished, but " + detail + "\nIt will be verified again automatically below."

    override fun backupProgress(done: Int, total: Int): String =
        "Packing: " + done + " / " + total

    override fun memoryClampedLine(minMb: Int, maxMb: Int, memoryMb: Int): String =
        "Set to " + memoryMb + " MB, the closest value the allowed range (" + minMb + "–" + maxMb + " MB) permits."

    override fun isolationClosedLine(gameRoot: String): String =
        "Version isolation is off: saves, mods and config now read and write the copy under " + gameRoot +
            " (shared with the other versions in the same folder)."

    override fun isolationOpenedLine(directory: String): String =
        "Version isolation is on: saves, mods and config read and write the copy under " + directory + "."

    override fun followingDefaultLine(memoryMb: Int): String =
        "Saved: this instance follows the default memory in Settings (" + memoryMb + " MB)."

    override fun savedNotice(name: String, aside: String?): String =
        "Saved the settings for " + name + "." + (aside?.let { " " + it } ?: "")

    override fun memoryClampedAside(minMb: Int, maxMb: Int, memoryMb: Int): String =
        "The memory was outside the allowed range (" + minMb + "–" + maxMb +
            " MB) and was set to " + memoryMb + " MB."

    override fun deleteFileBody(fileName: String): String =
        "This deletes " + fileName + " straight off the disk, with no trip to the recycle bin. " +
            "If you only want it out of the way for now, turning the row off is safer — that just renames the file and can be undone."

    override fun fileCountLine(count: Int, size: String): String =
        countOf(count, "file") + ", " + size

    override fun savesInDeleteLine(count: Int, size: String, deleteToo: Boolean): String =
        "Saves: " + countOf(count, "file") + ", " + size +
            if (deleteToo) ", deleted along with it." else ", moved to platypus/saves-backup/ and kept."

    override fun deleteRenameNote(versionDirName: String): String =
        "The folder is first renamed to " + versionDirName + ".deleting-<timestamp> and then removed file by file; " +
            "any failure along the way renames it back. Once it is gone, this entry is dropped from the list too."

    override fun packListHeader(title: String, count: Int): String =
        title + " · " + countOf(count, "file")

    override fun packEmptyHint(label: String, dirName: String): String =
        "No " + label + " yet. Drop one into " + dirName + "/ and it takes effect."

    override fun packMetaLine(size: String, packFormat: Int?, enabled: Boolean): String =
        size + (packFormat?.let { " · pack_format " + it } ?: "") +
            " · " + if (enabled) "enabled, click to disable" else "disabled, click to enable"

    override fun installedCount(count: Int): String = countOf(count, "file")

    override fun libraryCount(count: Int): String = countOf(count, "file")

    override fun javaRuntimeButton(major: Int, vendor: String?, exact: Boolean, path: String): String =
        "Java " + major + (vendor?.let { " · " + it } ?: "") +
            (if (exact) "  ← required by this version" else "") + "   " + path

    override fun runtimesFound(count: Int): String =
        "Found " + countOf(count, "Java runtime") + " on this machine; click one to fill the box above:"

    override fun noExactJava(required: Int): String =
        "There is no Java " + required + " either, and a newer one is never substituted: versions like 1.16.5 " +
            "crash outright on Java 16+, and a silent swap is harder to track down than a clear error."

    override fun requiredJavaLine(major: Int?, component: String?, inferred: Int): String =
        (major?.let { "Java " + it } ?: "Not in the version json; inferred as Java " + inferred) +
            (component?.let { " (" + it + ")" } ?: "")

    override fun noteHint(maxChars: Int): String =
        "Just for you, e.g. \u201Ctrying TACZ, delete it if it crashes\u201D. It lives in instances.json only, " +
            "writes nothing into the version folder, and the search box on the instance list finds it. " +
            "Up to " + maxChars + " characters."

    override fun noteTrimHint(maxChars: Int): String =
        "Saving trims the leading and trailing spaces and cuts anything past " + maxChars + " characters."

    override fun clientJarPresent(size: String): String = "Present, " + size

    override fun integrityChecking(done: Int, total: Int): String =
        if (total > 0) "Checking " + done + "/" + total + "…" else get(UiText.DETAIL_READING_MANIFEST)

    override fun moreProblems(count: Int): String =
        countOf(count, "file") + " more are not listed."

    override fun repairButton(problemFiles: Int): String = "Repair " + countOf(problemFiles, "file")

    override fun diskTotal(size: String): String =
        size + " total (the folders above only; the shared libraries/ and assets/ are not counted)"

    override fun dirUsageLine(exists: Boolean, fileCount: Int, size: String): String =
        if (!exists) get(UiText.DETAIL_NONE) else countOf(fileCount, "file") + " · " + size

    override fun isolationStateLine(on: Boolean): String =
        get(if (on) UiText.DETAIL_ISOLATION_ON else UiText.DETAIL_ISOLATION_OFF)

    override fun isolationSharedNote(gameRoot: String): String =
        "The game reads and writes mods/, saves/ and options.txt under " + gameRoot +
            ". Change the config or the mods in another version and this one changes with it."

    override fun sharedSuffix(isolated: Boolean): String =
        if (isolated) "" else " " + get(UiText.DETAIL_SHARED_NOTE)

    override fun followDefaultLine(defaultIsolation: Boolean): String =
        "Settings currently say \u201C" + (if (defaultIsolation) "isolate by default" else "do not isolate by default") +
            "\u201D. With this ticked, this version follows that and the switch above greys out; " +
            "to pin this version down, turn this off first."

    override fun pendingDirsLine(dirs: List<String>): String =
        "The instance folder still holds " + dirs.joinToString(", ") +
            ", and the game will not see them once isolation is off (it looks in the game root instead)."

    override fun deleteInstanceNote(versionDir: String): String =
        "Deletes " + versionDir + " entirely and removes this entry. " +
            "Saves are kept by default (moved to platypus/saves-backup/), and you can tick them for deletion too. " +
            "Nothing goes to the recycle bin; the parts you cannot download again are the saves and the mods you added."


    override fun manifestCacheHint(stamp: String): String =
        "Cannot reach the version server; using the cached version list (saved " + stamp + ")."

    override fun manifestCacheHintNoTime(): String =
        "Cannot reach the version server; using the cached version list (saved during the last successful connection)."

    // ---- 光影与资源包页（docs/73 H3 第十八批）----
    override fun packsMissing(name: String): String =
        "The file is already gone: " + name
    override fun packsMoved(title: String, position: Int): String =
        "Moved " + title + " to position " + position
    override fun packsSearchNeedQuery(example: String): String =
        "Type a keyword first, such as " + example
    override fun packsInstalled(file: String, version: String, size: String): String =
        "Installed " + file + " (" + version + ", " + size + ")"
    override fun packsLocalNeedInstance(dirName: String): String =
        "Pick an instance first: packs go into its own " + dirName + "/."
    override fun packsDropNotZip(kindLabel: String): String =
        "Not a " + kindLabel + ": this page only takes .zip."
    override fun packsDroppedNonZip(count: Int): String =
        "Left " + count + " other file(s) untouched: not .zip."
    override fun packsDropHint(dirName: String): String =
        "Drop to copy it into " + dirName + "/. Same name with different content is reported, not overwritten."
    override fun packsPickFile(kindLabel: String): String =
        "Pick a " + kindLabel
    override fun packsSearchLabel(kindLabel: String, example: String): String =
        "Search Modrinth for a " + kindLabel + " (e.g. " + example + ")"
    override fun packsInstalledTitleCount(count: Int): String =
        "Installed · " + count
    override fun packsNoDir(dirName: String): String =
        "This instance has no " + dirName + "/ folder yet. Install one from the search above, or copy a .zip in yourself."
    override fun packsEmpty(dirName: String): String =
        "Empty. Install one from the search above, or drop a .zip into " + dirName + "/ yourself."
    override fun packsRowHint(position: Int): String =
        "Position " + position + " · click to disable, hold and drag to reorder"
    override fun packsInstallTo(dirName: String): String =
        "Into " + dirName + "/"

    override fun searchModrinthTried(translated: String): String =
        "Already searched Modrinth for “" + translated + "” — the version or loader filter may have ruled it out. Try another English name, or loosen the version / loader."

    override fun searchTermChip(zh: String, en: String): String = en + " (" + zh + ")"

    override fun identityShort(kind: String, name: String): String = kind + " · " + name
    override fun identityCurrentOffline(name: String): String = "Offline mode (" + name + ")"
    override fun identityCurrentMicrosoft(name: String): String = "Official account " + name
    override fun identityCurrentExternal(name: String, host: String): String =
        "External login account " + name + if (host.isEmpty()) "" else " (" + host + ")"
    override fun identityDetailExternal(host: String): String =
        if (host.isEmpty()) this[UiText.IDENTITY_DETAIL_EXTERNAL_MISSING] else "External login: " + host
    override fun identityDetailMicrosoft(uuid: String): String = "Official account UUID " + uuid

    /** 「1 file」「12 files」—— 单复数只在这里处理一次。 */
    private fun countOf(count: Int, noun: String): String =
        count.toString() + " " + if (count == 1) noun else pluralOf(noun)

    private fun libraries(count: Int): String = if (count == 1) "library" else "libraries"

    private fun pluralOf(noun: String): String = when (noun) {
        "file" -> "files"
        "smaller item" -> "smaller items"
        "mod" -> "mods"
        "selected mod" -> "selected mods"
        "required mod" -> "required mods"
        "conflicting mod" -> "conflicting mods"
        "optional mod" -> "optional mods"
        "dependency" -> "dependencies"
        "conflict" -> "conflicts"
        "other project" -> "other projects"
        "other instance" -> "other instances"
        "world" -> "worlds"
        "hour" -> "hours"
        "copy" -> "copies"
        "backup" -> "backups"
        "version" -> "versions"
        "problem" -> "problems"
        "warning" -> "warnings"
        "thing" -> "things"
        "failed attempt" -> "failed attempts"
        "instance" -> "instances"
        "group" -> "groups"
        "second" -> "seconds"
        "entry" -> "entries"
        "graphics backend file" -> "graphics backend files"
        "address" -> "addresses"
        "hostname" -> "hostnames"
        "passing check" -> "passing checks"
        "library" -> "libraries"
        else -> noun + "s"
    }

    // ---- 联机页 · 陶瓦卡（docs/73 H3 第二十四批）----

    override fun linkTerracottaCopied(label: String, text: String): String =
        "Copied \u201c" + label + "\u201d: " + text

    override fun linkTerracottaInstalled(version: String, fileName: String): String =
        "Terracotta installed (" + version + "): " + fileName + ". You can click \u201cCreate room\u201d now."

    override fun linkTerracottaUpdated(version: String, fileName: String): String =
        "Terracotta is now " + version + ": " + fileName

    override fun linkTerracottaDownloadSize(size: String, dir: String): String =
        "About " + size + ", downloaded to " + dir

    override fun linkTerracottaUpdateTo(version: String): String = "Update to " + version

    override fun linkTerracottaVersionNoLatest(installed: String, problem: String): String =
        "Version: " + installed + ". Could not find the official latest release" +
            (if (problem.isBlank()) "" else " (" + problem + ")") + "."

    override fun linkTerracottaVersionUnknownNoRecord(): String =
        "Version: unknown (installed early, no version record)"

    override fun linkTerracottaVersionUnknownWithLatest(latest: String): String =
        "Version: unknown (installed early). The official latest is " + latest + "."

    override fun linkTerracottaVersionLatest(version: String): String = "Version: " + version + " (already the latest)."

    override fun linkTerracottaVersionDiff(installed: String, latest: String): String =
        "Version: " + installed + "; the official latest is " + latest + "."

    override fun linkTerracottaJoinFailed(reason: String): String = "Could not join: " + reason

    override fun linkTerracottaStartHostFailed(reason: String): String = "Could not start hosting: " + reason

    override fun linkTerracottaHttpError(status: Int, body: String): String =
        "Terracotta returned " + status + (if (body.isBlank()) "" else ": " + body)

    override fun linkTerracottaTakeoverNewPending(oldRoom: String): String =
        "Took over the existing room; the old code " + oldRoom +
            " is no longer valid. Generating a new room code, one moment."

    override fun linkTerracottaTakeoverNew(room: String, oldRoom: String): String =
        "Took over the existing room; the room code is now " + room + ". The old code " + oldRoom +
            " is no longer valid, so send the new one to your friends."

    override fun linkTerracottaHostRequested(stage: String): String = "Hosting requested; current state: " + stage

    override fun linkTerracottaJoinStarted(code: String): String =
        "Joining room " + code + ". Once connected, open \u201cMultiplayer\u201d in the game and double-click " +
            "\u201cTerracotta lobby\u201d."

    override fun linkTerracottaStartFailed(dir: String): String =
        "Terracotta is installed but its daemon did not start (files in: " + dir + "). Wait a few seconds " +
            "and click again; if it keeps failing, delete it and click \u201cInstall / update Terracotta\u201d " +
            "to download a fresh copy."

    override fun linkTerracottaStatusHostStarting(room: String): String =
        "Status: creating the room… (room code " + room + ")"

    override fun linkTerracottaStatusHostOk(room: String): String =
        "Room ready. Send the room code to your friend: " + room

    override fun linkTerracottaStatusHostOkOffline(room: String): String =
        "Room ready. Send the room code to your friend: " + room +
            "\n(Note: the network is currently unavailable. The room is up on this machine, " +
            "but others may not be able to connect right now.)"

    override fun linkTerracottaStatusGuestConnecting(room: String): String =
        "Status: connecting to room " + room + "…"

    override fun linkTerracottaStatusGuestStarting(difficulty: String): String =
        "Status: hole punching… (" + difficulty + ")"

    override fun linkTerracottaStatusGuestOkWithUrl(url: String): String =
        "Connected! Open \u201cMultiplayer\u201d in the game and double-click \u201cTerracotta lobby\u201d.\n" +
            "If that fails, use \u201cDirect connect\u201d with: " + url

    override fun linkTerracottaStatusFailed(exception: String): String = "Status: failed — " + exception

    override fun linkTerracottaStatusRaw(stage: String): String = "Status: " + stage

    // ---- Java page (docs/73 H3 batch 25) ----

    override fun javaCatalogFailed(reason: String): String = "Could not read the Java list: " + reason

    override fun javaDownloadDone(major: Int, path: String): String = "Java " + major + " is ready: " + path

    override fun javaDownloadCancelled(): String = "Cancelled. Nothing was finished downloading."

    override fun javaDownloadProgress(major: Int, percent: Int): String =
        "Downloading Java " + major + " (" + percent + "%)"

    override fun javaProgressLabel(major: Int): String = "Downloading Java " + major + ", in progress"

    override fun javaRedetectFailed(reason: String): String = "Re-detection failed: " + reason

    override fun javaManagedMark(): String = " (downloaded by the launcher)"

    override fun javaDeleteConfirmBody(): String =
        "\n\nThe whole runtime directory is deleted directly, not sent to the recycle bin. " +
            "After that, the Java this version needs is detected again; if none is left, " +
            "the launcher downloads a Java 17 by itself next time you start."

    override fun javaDeleted(major: Int, path: String): String = "Deleted Java " + major + ": " + path

    override fun javaDeleteFailed(major: Int, reason: String): String =
        "Could not delete Java " + major + ": " + reason

    override fun javaNeedNames(names: List<String>, total: Int): String {
        val shown = names.take(3).joinToString(", ")
        if (total <= 3) return shown
        val rest = total - 3
        return shown + " and " + rest + " more " + if (rest == 1) "version" else "versions"
    }

    override fun javaCounts(problems: Int, warnings: Int, ok: Int): String {
        val parts = mutableListOf<String>()
        if (problems > 0) parts += countOf(problems, "problem")
        if (warnings > 0) parts += countOf(warnings, "warning")
        if (ok > 0) parts += countOf(ok, "passing check")
        return if (parts.isEmpty()) this[UiText.JAVA_COUNTS_NONE] else parts.joinToString(" · ")
    }

    override fun javaDiagnosisHeadline(tested: Int, problems: Int, warnings: Int): String = when {
        tested == 0 -> this[UiText.JAVA_COUNTS_NONE]
        problems > 0 -> countOf(problems, "problem") + " to fix first."
        warnings > 0 -> "It works, but " + countOf(warnings, "thing") + " worth a look."
        else -> this[UiText.JAVA_DIAG_CLEAN]
    }

    override fun javaRecommendationUnknownNeed(): String =
        "Cannot tell which Java this version needs. Pick one by hand, or start it once and read the error."

    override fun javaRecommendationReady(major: Int, managed: Boolean): String =
        "This version needs Java " + major + ", and this machine already has it" +
            (if (managed) javaManagedMark() else "") + "."

    override fun javaRecommendationCanDownload(major: Int): String =
        "This version needs Java " + major + ", which is not on this machine. The launcher can download one " +
            "into its own java/ folder without touching the Java already installed on the system."

    override fun javaRecommendationNotAvailable(major: Int, installedMajors: List<Int>): String =
        "This version needs Java " + major + ", which is not on this machine and not in the official list. " +
            (if (installedMajors.isEmpty()) {
                "Either the network is down or there is no build for this platform."
            } else {
                "What this machine has: " + installedMajors.joinToString(", ") + "."
            }) + " Install a Java " + major + " yourself, then pick it in the list."

    override fun javaDiagEmptyTitle(): String = "No Java found at all"

    override fun javaDiagEmptyDetail(): String =
        "The launcher can download one: Settings → Java → pick a version. Java installed elsewhere is not " +
            "found by detection unless it is on PATH or JAVA_HOME; point to it there instead."

    override fun javaDiagMissingPathTitle(major: Int): String = "The path for Java " + major + " points at nothing"

    override fun javaDiagMissingPathDetail(path: String): String =
        "There is no java executable at " + path + " any more. That Java was most likely uninstalled or moved; " +
            "detecting again clears this entry."

    override fun javaDiagManagedOutsideTitle(major: Int): String =
        "Java " + major + " is marked as launcher-managed but sits outside the launcher java/ folder"

    override fun javaDiagManagedOutsideDetail(path: String): String =
        path + " is not in a managed folder. That is usually a record left by an older version; " +
            "no delete button is drawn for it, so remove it from the folder yourself."

    override fun javaDiagBitsTitle(major: Int, bits: Int, hostBits: Int): String =
        "Java " + major + " is " + bits + "-bit, this machine is " + hostBits + "-bit"

    override fun javaDiagBitsDetail(path: String, hostBits: Int): String =
        path + " . 32-bit Java on a 64-bit system crashes outright on versions after 1.17, " +
            "and leaves no log. A " + hostBits + "-bit build is safer."

    override fun javaDiagMissingMajorTitle(major: Int): String = "Java " + major + " is missing"

    override fun javaDiagMissingMajorDetail(major: Int): String =
        "A registered instance needs Java " + major + ", which is not on this machine. " +
            "Download it in Settings → Java; starting also prompts for it."

    override fun javaDiagDuplicateTitle(major: Int, count: Int): String =
        countOf(count, "copy") + " of Java " + major

    override fun javaDiagDuplicateDetail(): String =
        "You do not need to keep them all; the launcher prefers the one it downloaded. " +
            "Remove the extras in Settings → Java (managed ones only)."

    override fun javaDiagHealthyTitle(count: Int): String =
        "Found " + countOf(count, "Java runtime") + ", all usable"

    override fun javaDiagHealthyDetail(): String =
        "Bits and paths all check out. Starting picks the one whose major version matches exactly."

    // ---- 导出整合包页（docs/73 H3 第二十六批）----

    override fun exportFailed(reason: String): String = "Export failed: " + reason

    override fun exportIntro(name: String): String =
        "Package " + name + " into a modpack you can hand to someone else."

    override fun exportCountingSpeech(): String = "Counting files, in progress"

    override fun exportWritingSpeech(): String = "Exporting files, in progress"

    override fun exportFileCount(count: Int, sizeText: String): String =
        countOf(count, "file") + ", " + sizeText + " in total"

    override fun exportCategoryLine(label: String, count: Int): String =
        "· " + label + ": " + countOf(count, "file")

    override fun exportTruncated(limit: Int): String =
        "Too many files: the list counted only the first " + limit + ", and the export packs just those."

    override fun exportBiggest(entries: List<Pair<String, String>>): String =
        "Biggest few: " + entries.joinToString(", ") { it.first + " (" + it.second + ")" }

    override fun exportProgressLine(step: String, done: Int, total: Int): String =
        step + " (" + done + "/" + total + ")"

    override fun exportResult(packaged: Int, hosted: Int, curseFiles: Int, sizeText: String): String =
        "Packaged " + countOf(packaged, "file") + ", kept only a download address for " + countOf(hosted, "file") +
            (if (curseFiles > 0) ", recorded a CurseForge ID for " + countOf(curseFiles, "file") else "") +
            ", " + sizeText + " in total."

    override fun exportOverwriteBody(path: String): String = path + " already exists. Continuing overwrites it."

    override fun exportReadFailed(name: String, detail: String): String =
        "Cannot read " + name + ": " + detail

    override fun exportReadEntryFailed(name: String): String = "Cannot read " + name

    override fun exportHashCancelled(name: String): String = "Cancelled while hashing " + name

    override fun exportNothingToExport(dirNames: List<String>): String =
        "There is nothing to export in " + dirNames.joinToString(", ") + " of this instance. " +
            "Pick another instance, or install a few mods first."

    override fun exportLookupFailed(service: String, detail: String): String =
        "Could not check files against " + service + " (" + detail + "); " +
            "every file was packed into the archive instead."

    override fun exportCurseMatched(count: Int): String =
        if (count == 1) {
            "One file matches a project on CurseForge and its ID is in the manifest; " +
                "the file itself is in overrides/ too, so the pack installs without a network " +
                "(the CurseForge App will download it once more)."
        } else {
            countOf(count, "file") + " match projects on CurseForge and their IDs are in the manifest; " +
                "the files themselves are in overrides/ too, so the pack installs without a network " +
                "(the CurseForge App will download them once more)."
        }

    override fun exportLoaderUnsupported(loader: String): String =
        "This instance uses " + loader + ", which neither pack format has a standard way to describe: " +
            "the importing side will install vanilla only, and the mods most likely will not run"

    override fun exportLoaderVersionMissing(loader: String): String =
        "The instance did not record a " + loader + " version, so this field could not be written " +
            "into the pack; the importing side has to pick one"

    override fun exportWriteFailed(path: String): String = "Cannot write " + path

    // ---- 设置 · 数据目录换盘（docs/73 H3 第二十七批）----

    override fun relocateMovingSpeech(): String = "Moving the game folder, in progress"

    override fun relocatePlanOk(files: Int, sizeText: String): String =
        "Ready to move: " + countOf(files, "file") + ", " + sizeText + "."

    override fun relocateCopied(files: Int, sizeText: String): String =
        "Copied " + countOf(files, "file") + " (" + sizeText + ")"

    override fun relocateRewriteFailed(reason: String, newRoot: String): String =
        "All files were copied, but updating the records failed: " + reason +
            ". The new folder is " + newRoot + "; you can point the launcher at it below."

    override fun relocateDone(files: Int, sizeText: String): String =
        "Moved: " + countOf(files, "file") + " (" + sizeText + "). " +
            "The old folder is still there; delete it yourself once the new one launches the game — " +
            "the launcher will not do it for you."

    override fun relocatePlanLine(files: Int, sizeText: String, freeSuffix: String): String =
        "About to move " + countOf(files, "file") + ", " + sizeText + " in total" + freeSuffix

    override fun relocateFreeSuffix(sizeText: String): String = "; " + sizeText + " free at the new location"

    override fun relocateBlockerNoSource(path: String): String = "The folder to move is not there: " + path

    override fun relocateBlockerNoSpace(needText: String, freeText: String): String =
        "Not enough room at the new location: this needs " + needText + " and only " + freeText + " is left."

    override fun relocateMoreProblems(count: Int, joined: String): String =
        "There " + (if (count == 1) "is " else "are ") + countOf(count, "problem") + " more: " + joined

    override fun relocateListSeparator(): String = "; "

    override fun relocateCannotCreate(reason: String): String = "Could not create the new folder: " + reason

    override fun relocateCopyFailed(count: Int, first: String): String =
        countOf(count, "file") + " could not be copied; the first one: " + first

    override fun relocateWriteSettingsFailed(detail: String): String = failureLine("Saving the settings failed:", detail)

    override fun relocateInstanceFailed(name: String, detail: String): String =
        failureLine("Updating the instance record of " + name + " failed:", detail)

    override fun relocateServerFailed(name: String, detail: String): String =
        failureLine("Updating the server record of " + name + " failed:", detail)

    override fun aboutOpenedIn(url: String): String = "Opened in your default browser: " + url

    override fun aboutLicenseTerms(url: String): String = "License terms: " + url

    override fun aboutKindGroup(label: String, count: Int): String = label + " · " + count

    override fun appCloseTitle(games: Int): String =
        if (games == 1) "A game is still running" else countOf(games, "game") + " are still running"

    override fun appRunningTitle(games: Int, tasks: Int): String = when {
        games == 0 && tasks == 0 -> this[UiText.APP_RUNNING_NONE]
        games == 0 -> countOf(tasks, "thing") + " running in the background"
        games == 1 -> "One game is running"
        else -> countOf(games, "game") + " are running"
    }

    override fun appTaskProgress(title: String, percent: Int): String =
        title + " (" + percent + "%)"

    override fun schedBackupSummary(existing: Int, dirName: String, keep: Int): String {
        val where = "Kept in " + dirName + " inside the server folder, " + countOf(keep, "backup") + " by default"
        return if (existing <= 0) {
            "No backups yet. " + where
        } else {
            countOf(existing, "backup") + " so far. " + where
        }
    }

    override fun schedRestartSummary(steps: String, stopAfter: Int): String {
        val tail = if (stopAfter <= 0) {
            this[UiText.SCHED_RESTART_UNLIMITED]
        } else {
            "give up after " + countOf(stopAfter, "failed attempt")
        }
        return "A non-zero exit counts as a crash; wait " + steps + " seconds before retrying; " + tail + "."
    }

    override fun groupNameLabel(max: Int): String = "Group name (up to " + max + " characters)"

    override fun groupBatchNameLabel(max: Int): String =
        "Group name (up to " + max + " characters; empty removes from the group)"

    override fun groupRenameNameLabel(max: Int): String = "New group name (up to " + max + " characters)"

    override fun groupDialogTitle(name: String): String = "Group “" + name + "”"

    override fun groupRenameTitle(group: String): String = "Rename “" + group + "”"

    override fun groupRenameHint(count: Int): String =
        countOf(count, "instance") + " in this group get the new name together. An empty name " +
            "disbands the group (the instances stay where they are, just back under Ungrouped)."

    override fun groupSelectedCount(selected: Int, total: Int): String =
        selected.toString() + " of " + total + " selected"

    override fun groupEntryLabeled(group: String): String = "Group " + group

    override fun reasonLine(message: String, hint: String): String =
        if (hint.isBlank()) message else message + " " + hint

    override fun updateChecking(version: String): String =
        "Asking GitHub whether a release newer than " + version + " exists."

    override fun updateUpToDate(version: String): String = version + " is the latest version."

    override fun updateAvailable(newVersion: String, currentVersion: String): String =
        newVersion + " has been released (you are on " + currentVersion + ")."

    override fun updatePublishedOn(date: String): String = "Released " + date

    override fun updateDownloadMsi(size: String): String = "Download .msi (" + size + ")"

    override fun updateMoreLines(head: String, count: Int): String =
        head + "\n(" + countOf(count, "more line") + "; see the release page for all of it)"

    override fun adoptRecognized(title: String): String = "Recognised: " + title + "."

    override fun adoptSaveFailed(detail: String): String =
        "Everything checked out, but the record could not be written: " + detail

    override fun adoptEvidence(evidence: String): String = "Evidence: " + evidence

    override fun adoptMemory(memoryMb: Int, port: Int): String =
        "Memory in the original script: " + memoryMb + " MB; port " + port

    override fun adoptScript(scriptName: String): String =
        "Start script: " + scriptName + " (a backup copy is made on adoption; the original stays untouched)"

    override fun shotsTotal(count: Int, size: String): String =
        countOf(count, "screenshot") + ", " + size + " in total"

    override fun shotsDayHeader(label: String, count: Int): String = label + " · " + countOf(count, "shot")

    override fun shotsOpened(name: String): String = "Handed " + name + " to the system."

    // ---- 复制实例对话框 · 多人服务器列表页 · 查服务器卡（docs/73 H3 第三十四批）----

    override fun copyIdHint(baseId: String): String =
        "An existing name is never overwritten: if " + baseId + "_2 is taken, " +
            baseId + "_3 and _4 are tried next."

    override fun copyProgress(files: Int, size: String): String =
        "Copying: " + countOf(files, "file") + ", " + size

    override fun copyResultHead(versionId: String, files: Int, size: String): String =
        "Copied: " + versionId + " (" + countOf(files, "file") + ", " + size + ")."

    override fun copyResultCarried(extras: List<String>): String =
        if (extras.isEmpty()) {
            this[UiText.COPY_RESULT_VERSION_ONLY]
        } else {
            "Included " + extras.joinToString(", ") + "."
        }

    override fun copyResultFailed(count: Int): String =
        countOf(count, "file") + " could not be copied; that folder may be unreadable, so check it yourself."

    override fun copyResultSkipped(count: Int): String =
        countOf(count, "file") + " already existed in the target and was left alone."

    override fun serverListTargetNote(file: String, backup: String): String =
        "This page reads and writes " + file + ". Before saving, the current file is copied to " +
            backup + ", so a bad write can still be undone."

    override fun serverListCount(count: Int): String = countOf(count, "server") + "."

    // ---- 日志过滤条 · 日志区标题（docs/73 H3 第三十五批）----

    override fun logHeaderTotal(total: Int): String = this[UiText.LOG_TITLE] + " · " + countOf(total, "line")

    override fun logHeaderFiltered(shown: Int, total: Int, condition: String): String =
        this[UiText.LOG_TITLE] + " · showing " + shown + " of " + countOf(total, "line") + " · " + condition

    override fun logEmptyIdle(): String = "The game's stdout/stderr shows up here live once it starts."

    override fun logEmptyFiltered(condition: String): String =
        "No line matches the current filter (" + condition + "). Loosen it, or click Clear filters."

    override fun logExported(count: Int, where: String): String =
        "Exported " + countOf(count, "line") + " to " + where

    override fun logExportedFiltered(count: Int, where: String, condition: String): String =
        "Exported " + countOf(count, "line") + " to " + where + " (current filter only: " + condition + ")"

    override fun logDescNone(): String = "no filter set"

    override fun logDescMinLevel(level: String): String = level + " and above"

    override fun logDescSource(source: String): String = "source " + source

    override fun logDescKeyword(keyword: String): String = "contains \"" + keyword + "\""

    override fun logSourceButton(source: String): String =
        if (source.isBlank()) "Source: all" else "Source: " + source

    override fun logTallyUnknown(count: Int): String = "unlevelled " + count

    // ---- 已装组件行 · 已停用分组（docs/73 H3 第三十五批）----

    override fun compDeleteTitle(fileName: String): String = "Delete " + fileName + "?"

    override fun compDisabledCount(count: Int): String = countOf(count, "disabled item")

    // ---- 服务端控制台卡（docs/73 H3 第三十五批）----

    override fun consoleExitCode(code: Int): String = "Exit code " + code

    override fun consoleChannel(stdin: Boolean): String =
        if (stdin) {
            "Command channel: stdin (only the server this launcher started reads it)"
        } else {
            "Command channel: RCON (RCON is on, so who started the process does not matter)"
        }

    // ---- 新闻页（docs/73 H3 第三十五批）----

    override fun newsWarning(warning: String): String = "· " + warning

    // ---- 服务端报错横幅首行（docs/73 H3 第三十五批）----

    override fun adviceHeadlineMany(count: Int): String =
        "The server will not start; " + countOf(count, "cause") + " identified, handle them in order:"


    override fun serverListSaved(path: String): String =
        "Saved to " + path + "; the multiplayer list will show it the next time the game opens."

    override fun serverStatusPlayers(online: Int, max: Int): String = online.toString() + " / " + max + " online"

    override fun serverStatusLatency(millis: Long): String = millis.toString() + " ms latency"

    override fun serverStatusProtocol(address: String, protocol: Int, hasIcon: Boolean): String =
        address + " · protocol " + protocol + if (hasIcon) " · with icon" else ""

    override fun serverStatusQueryFailed(detail: String): String = "Query failed: " + detail

    // ---- 实例备份与还原的收尾句（docs/73 H3 第三十六批）----

    override fun archiveBackupDone(file: String, count: Int, size: String): String =
        "Backed up " + file + " (" + countOf(count, "file") + ", " + size + ")."

    override fun archiveBackupSkipped(count: Int): String =
        countOf(count, "file") + " did not make it into the archive " +
            "(non-standard path, or a name clash with the metadata); worth a look."

    override fun archiveRestoreDone(version: String, count: Int, size: String): String =
        "Restored " + version + " (" + countOf(count, "file") + ", " + size + ")."

    override fun archiveRestoreRenamed(name: String): String =
        "It shows up in the list as \"" + name + "\"; click Register to change its memory and Java settings."

    // ---- 备注对话框（docs/73 H3 第三十六批）----

    override fun noteDialogTitle(name: String): String = "Note for \"" + name + "\""

    override fun noteDialogBody(max: Int): String =
        "Something to remember, like \"trying TACZ, delete it if it crashes\" or " +
            "\"the D drive copy is the one\". Notes live only in the launcher's own instances.json, " +
            "nothing is written into the version folder, and the search box can find them. " +
            "Up to " + max + " characters."

    // ---- 换机迁移的提示（docs/73 H3 第三十六批）----

    override fun settingsExportNote(path: String): String =
        "Settings exported to " + path + ". The file holds no account, application ID or CurseForge key; " +
            "you will have to sign in again on another machine."

    override fun settingsImportApplied(count: Int, items: List<String>): String =
        "Imported " + countOf(count, "item") + ": " + items.joinToString(", ") + "."

    override fun settingsImportSkipped(count: Int, items: List<String>): String =
        countOf(count, "item") + " skipped (" + items.joinToString(", ") + "); " +
            "they are either machine-local state or credentials."

    // ---- 界面缩放那两行（docs/73 H3 第三十六批）----

    override fun uiScaleBigger(delta: Int): String = delta.toString() + "% larger than the system"

    override fun uiScaleSmaller(delta: Int): String = delta.toString() + "% smaller than the system"

    override fun uiScaleNoteBigger(delta: Int): String =
        "That is " + delta + "% larger than the system's own size. Click Reset to 100% to go back."

    override fun uiScaleNoteSmaller(delta: Int): String =
        "That is " + delta + "% smaller than the system's own size. Click Reset to 100% to go back."

    // ---- 系统外壳动作失败（docs/73 H3 第三十六批）----

    override fun shellUnavailable(what: String): String =
        "The backend is not wired up, so " + what + " is not possible."

    // ---- 文件选择器动作（docs/73 H3 第三十六批）----

    override fun pickUnavailable(what: String): String =
        "The backend is not wired up, so " + what + " is not possible."

    // ---- 内存滑条（docs/73 H3 第三十六批）----

    override fun memorySliderLabel(mb: Int, preset: String): String =
        mb.toString() + " MB (" + preset + ")"

    override fun memoryPressureHint(value: String, total: String): String =
        "This machine has about " + total + " of physical memory; giving the game " + value +
            " is over 80% — the system will start paging and the game will likely stutter."

    override fun memorySliderNote(upper: String): String =
        "The slider is continuous and capped by this machine's physical memory (" + upper + "); " +
            "the row below is the usual stops, one click to jump there."

    // ---- 全局搜索（docs/73 H3 第三十六批）----

    override fun searchPlaceTopLevel(shortcut: String): String = "top-level page · " + shortcut

    override fun searchPlaceSub(page: String): String = "item under " + page

    override fun searchResultHeader(count: Int, parts: List<String>): String =
        countOf(count, "result") + " · " + parts.joinToString(" · ")

    override fun searchEmptyMiss(query: String): String =
        "Nothing found for \"" + query + "\". Try part of the word, or another wording."

    // ---- 首次运行选界面模式（docs/73 H3 第三十六批）----

    override fun uiModeChooserBody(defaultMode: String): String =
        "Both modes show the same things, only folded differently. You can switch later under " +
            "Settings → Interface with one click, no reinstall. If you skip, it starts in " +
            defaultMode + " mode."

    // ---- 联机页（docs/73 H3 第三十八批）----

    override val androidLinkIntro: String =
        "Once the host opens the world to LAN in game, this page hears its address. " +
            "Joining still happens in game under Multiplayer → Direct Connection."

    override val androidLinkScan: String = "Scan the network"

    override val androidLinkScanning: String = "Listening…"

    override val androidLinkWorldsTitle: String = "Worlds on this network"

    override val androidLinkIdleHint: String = "Tap Scan the network to listen; it takes five seconds."

    override val androidLinkErrorTitle: String = "The scan ran into a problem"

    override val androidLinkNoWorld: String =
        "No world heard. Make sure the host opened it to LAN in game, both devices are on the " +
            "same Wi-Fi, and the router is not running AP isolation (with it on, devices cannot see each other)."

    override val androidLinkManualTitle: String = "Connect by address"

    override val androidLinkManualIntro: String =
        "For when you know the host's LAN address but the broadcast never arrived. No port means 25565."

    override val androidLinkAddrLabel: String = "Address (such as 192.168.1.5:25565)"

    override val androidLinkAddrInvalid: String = "That address is not right: write it as IP or IP:port."

    override val androidLinkHostTitle: String = "Let a friend reach you"

    override val androidLinkHostNote: String =
        "After you open the world to LAN in game, chat gives you a port. Pair this page's address " +
            "with that port, send it over, and your friend can paste it into Multiplayer → Direct Connection."

    override val androidLinkPortLabel: String = "Port (the number chat gave you)"

    override val androidLinkReload: String = "Read again"

    override val androidLinkNoAddr: String =
        "No usable network address. Maybe there is only a loopback address (no network), " +
            "or the system will not hand out interface details."

    override val androidLinkKindLan: String = "Same Wi-Fi or LAN; friends can use this directly"

    override val androidLinkKindIpv6: String = "Public IPv6; works across networks when the other side has it too"

    override val androidLinkKindOther: String = "Another address; it will usually need port forwarding"

    override val androidLinkWhyTitle: String = "Why this page does not join for you"

    override val androidLinkWhyBody: String =
        "Joining someone else's world needs a session check against a premium account, and that happens " +
            "in game; the launcher can neither see nor do it. This page just puts the address in front of you, " +
            "so what you skip is digging the IP out of the router."

    override val androidLinkWhyCross: String =
        "Going across networks needs public IPv6 on both sides, or port forwarding on the router. " +
            "There is no UDP hole punching here, so do not expect two different networks to just connect."

    override fun androidLinkScanningHint(seconds: Int): String =
        "Listening for about " + seconds + " seconds, hold on."

    override fun androidLinkScannedHint(seconds: String, count: Int): String =
        "Listened for " + seconds + ", found " + countOf(count, "world") + "."

    override val androidUpdateInstallNote: String =
        "Tap the downloaded apk to install it once; installing over the old one is enough. " +
            "Saves and settings live in app data, so nothing is lost."

    override val androidUpdateNoApk: String =
        "This release has no apk attached; check the release page."

    override val androidUpdateSelfReplaceNote: String =
        "The launcher never replaces itself: downloading and installing are up to you."

    override fun updateDownloadApk(size: String): String = "Download .apk (" + size + ")"
    // ---- Java page (Android, docs/73 H3 batch 40) ----

    override val androidJavaIntro: String =
        "A phone cannot just find a java.exe the way a computer can. The launcher downloads a few " +
            "common runtimes itself and keeps them in app-private storage, so they only disappear " +
            "when the app is uninstalled."

    override val androidJavaIntro2: String =
        "Once installed, the launch page works out which version each one is and whether it is " +
            "complete. The graphics translation layer is downloaded on the launch page, under " +
            "\"Graphics backend\"."

    override fun androidJavaDetectedLine(names: List<String>): String =
        "Found by the launcher: " + names.joinToString(", ")

    override val androidJavaNeedNote: String =
        "You do not have to hunt for Java outside the app; download whatever is missing right here. " +
            "Only an exact major version counts — standing in a newer one makes Forge on 1.16.5 " +
            "generation crash outright."

    override fun androidJavaUnsupportedAbi(abis: List<String>): String =
        "This device's CPU architecture is not on the supported list (" +
            abis.joinToString(", ") + "). " +
            "Only arm64-v8a, armeabi-v7a, x86_64 and x86 packages exist right now."

    override val androidJavaDownloadingLabel: String = "Downloading Java"

    override fun androidJavaInstallDir(path: String): String = "Installed here: " + path

    override fun androidJavaRemoveTitle(label: String): String = "Delete " + label + "?"

    override fun androidJavaRemoveBody(path: String): String =
        path + " is deleted outright. Download it again if you need it later."

    override val androidJavaRemoveConfirm: String = "Delete"

    override val androidJavaRemoveKeep: String = "Keep it"

    override fun androidJavaOwnedLine(names: List<String>, total: Int): String {
        val shown = names.joinToString(", ")
        return if (total > names.size) shown + " and " + (total - names.size) + " more" else shown
    }

    override fun androidJavaSizeLine(size: String, abi: String): String = "About " + size + " · " + abi

    override fun androidJavaInstalledAt(path: String): String = "Installed: " + path

    override fun androidJavaBits(bits: Int): String = bits.toString() + "-bit"

    override fun androidJavaRuntimeLabel(major: Int, arch: String?, bits: Int?): String {
        val out = StringBuilder("Java ").append(major)
        if (!arch.isNullOrBlank()) out.append(", ").append(arch)
        if (bits != null) out.append(" ").append(androidJavaBits(bits))
        return out.toString()
    }

    override fun androidJavaDownloadStart(label: String, size: String): String =
        "Downloading " + label + " (about " + size + ")…"

    override fun androidJavaDownloadDone(label: String, path: String): String = label + " is installed: " + path

    override val androidJavaDownloadCancelled: String =
        "Cancelled. The half-downloaded files stay on disk; tapping again picks up from there."

    override fun androidJavaDownloadFailed(label: String, reason: String): String =
        "Could not install " + label + ": " + reason

    // ---- Android Java runtime download and unpacking (docs/73 H3 batch 80) ----

    override fun androidJavaVersionLabel(label: String, abi: String): String = label + " (" + abi + ")"

    override val androidJavaStepInstalled: String = "Installed"

    override val androidJavaStepDownloading: String = "Downloading"

    override val androidJavaStepExtracting: String = "Extracting"

    override val androidJavaStepVerifying: String = "Verifying"

    override val androidJavaStepDone: String = "Done"

    override val androidJavaExtractUniversalDetail: String = "Shared parts (lib/modules, conf)"

    override val androidJavaExtractBinDetail: String = "Binaries for this device (bin, lib)"

    override val androidJavaVerifyDetail: String = "bin/java and release"

    override fun androidJavaArchiveCount(done: Int, total: Int): String =
        done.toString() + " of " + total + " archives"

    override fun androidJavaPackageDownloadFailed(label: String, reason: String, cachePath: String): String =
        "Could not download " + label + ": " + reason +
            " (what already finished stays in " + cachePath + "; tapping again picks up from there)"

    override fun androidJavaPackageIncomplete(workPath: String, cachePath: String): String =
        "Unpacking finished but " + workPath + " has no bin/java or release, so the archive may be incomplete. " +
            "Delete " + cachePath + " and download again."

    override fun androidJavaEntryOutsideRoot(name: String): String =
        "An entry in the archive tries to write outside the target directory: " + name

    override fun androidJavaEntryTooLarge(size: Long): String =
        "An entry in the archive claims to be " + size + " bytes, over the limit"

    override fun androidJavaArchiveTruncated(missing: Long): String =
        "The archive ended halfway: " + missing + " more bytes were expected"

    override fun androidJavaNoRuntimeForAbi(abis: List<String>): String =
        "This device's CPU architecture has no matching Java runtime (only " +
            abis.joinToString(", ") + " have one)."

    override val androidJavaNoRuntimeForAbiHint: String =
        "This machine cannot take a managed Java. If a usable JRE exists elsewhere, pick it with the \"Point to java\" option."

    override fun androidJavaNoPackageForMajor(major: Int, abi: String, majors: List<Int>): String =
        "Java " + major + " has no package for " + abi + ". " +
            "The downloadable ones are " + majors.joinToString(", ") + "."

    override val androidJavaNoPackageForMajorHint: String =
        "Pick a version that can be downloaded; if the game insists on this one, put a JRE there by hand."

    override fun androidJavaDownloadFailedFor(major: Int, reason: String): String =
        "Could not download Java " + major + ": " + reason

    override val androidJavaDownloadFailedHint: String =
        "Check the network and try again; what already finished is skipped."

    override fun androidJavaReleaseUnreadable(path: String): String =
        "The download finished but no version number could be read from " + path + " (the release file is missing or unreadable)."

    override val androidJavaReleaseUnreadableHint: String =
        "Delete that directory and download again; if it keeps happening the download package itself is broken."

    // ---- Android system shell failures (docs/73 H3 batch 41) ----

    override val androidShellNoUrl: String = "There is no address to open."

    override fun androidShellSchemeBlocked(url: String): String =
        "Only http / https addresses are opened automatically: " + url

    override val androidShellSchemeHint: String = "Copy it into a browser by hand."

    override val androidShellNoBrowser: String = "No app on this device can open a browser."

    override fun androidShellCopyUrlHint(url: String): String = "Copy the address into a browser by hand: " + url

    override fun androidShellBrowserFailed(reason: String): String =
        "This device cannot open a browser: " + reason

    override val androidShellNoClipboard: String = "This device has no clipboard service."

    override val androidShellSelectAndCopyHint: String = "Select the text and copy it by hand."

    override val androidShellClipboardFailed: String = "The text could not be put on the clipboard."

    override fun androidShellNoFileManager(what: String, path: String): String =
        "Android has no file manager to hand this to, so it cannot " + what + ": " + path

    override val androidShellCopyPathHint: String = "Copy the path and find it yourself in the phone's file manager."

    override fun androidCopiedChars(count: Int): String =
        "Copied " + count + " characters; paste it into the chat and send it back."

    // ---- 安装任务提示（手机端，docs/73 H3 第四十二批）----

    override val androidInstallCancelledWord: String = "Cancelled"

    override fun androidInstallFailed(title: String, why: String): String =
        "Could not install " + title + ": " + why

    override fun androidInstallDoneTitle(title: String): String = "Installed: " + title

    override fun androidInstallDoneBody(instance: String, size: String, extra: String): String =
        "Put into " + instance + ", " + size + extra

    override fun androidInstallDoneMessage(
        instance: String,
        title: String,
        version: String,
        size: String,
        extra: String,
    ): String = "Installed into " + instance + ": " + title + " " + version +
        " (" + size + ")" + extra

    override fun androidInstallCancelNote(title: String): String =
        if (title.isBlank()) {
            "Cancelled. Files already downloaded stay on disk; starting again skips whatever passed its check."
        } else {
            "Cancelled installing " + title +
                ". Files already downloaded stay on disk; starting again skips whatever passed its check."
        }

    override val androidInstallNothingExtra: String = "."

    override fun androidInstallNeedRequired(count: Int): String =
        ". " + countOf(count, "required mod") + " still missing; install them yourself."

    override fun androidInstallNeedDeps(count: Int): String =
        ". " + countOf(count, "dependency") + " still missing; the cards below install them in one go."

    override fun androidInstallBlocking(count: Int): String =
        ". The author also flagged " + countOf(count, "conflicting mod") +
            "; they are listed on the cards below."

    override fun androidInstallOptional(count: Int): String =
        ". The author also suggests " + countOf(count, "optional mod") +
            "; they are listed on the cards below."

    override fun androidInstallEmbedded(count: Int): String =
        ". It bundles " + countOf(count, "dependency") + ", so nothing else to install."

    override val androidInstallDepsTitle: String = "Dependencies"

    override fun androidInstallDepsInstalled(names: List<String>): String =
        "Installed " + countOf(names.size, "mod") + ": " + names.joinToString(", ") + "."

    override fun androidInstallDepsFailedList(items: List<Pair<String, String>>): String =
        if (items.isEmpty()) {
            ""
        } else {
            countOf(items.size, "mod") + " did not install: " +
                items.joinToString("; ") { it.first + " (" + it.second + ")" }
        }

    override val androidInstallDepsAllDone: String = "Every dependency is installed."

    override val androidInstallDepsDoneTitle: String = "Dependencies installed"

    override val androidInstallDepsPartialTitle: String = "Some dependencies missing"

    override fun androidInstallDepsMessage(instance: String, text: String): String =
        "Installed into " + instance + "'s mods/: " + text

    override val androidInstallDepsCancelled: String =
        "Cancelled installing dependencies. Files already downloaded stay on disk; starting again skips whatever passed its check."

    override fun androidInstallDepsFailed(why: String): String = "Could not install dependencies: " + why

    override fun androidPackInstallDoneBody(instance: String, size: String): String =
        "Put into " + instance + ", " + size + "."

    override fun androidPackInstallDoneMessage(instance: String, file: String, version: String, size: String): String =
        "Installed into " + instance + ": " + file + " (" + version + ", " + size + ")"

    override fun androidServerInstallPreparing(kind: String, version: String): String =
        "Preparing a " + kind + " server (" + version + ")…"

    override val androidServerInstallDoneTitle: String = "Server installed"

    override fun androidServerInstallFailed(reason: String): String = "Could not install the server: " + reason

    override val androidServerInstallCancelled: String =
        "Cancelled. The half-downloaded files stay on disk; tapping again picks up from there."

    // ---- 安卓启动页（docs/73 H3 第四十七批）----

    override val androidLaunchHeaderNote: String =
        "On a phone the JVM has to start inside the app and OpenGL has to be translated to GLES. " +
            "This page does that much: pick a runtime, run six checks, build the full launch argument " +
            "list, and try to start once every check passes. Since Android 10 the system forbids " +
            "loading native libraries from writable folders, so this step will most likely not work — " +
            "and when it does not, it is not an argument problem."

    override val androidLaunchNoInstancesScanned: String =
        "No instances found in this folder. Go to Download and install a version first."

    override val androidLaunchPickInstanceFirst: String = "Pick an instance first."

    override fun androidLaunchNoJavaAbi(supported: List<String>): String =
        "No Java build for this device architecture (supported: " + supported.joinToString(", ") + ")."

    override val androidLaunchNeedRuntime: String =
        "Install a runtime on the Java page first, then come back to run the checks."

    override fun androidLaunchIdentityFailed(stage: String, detail: String): String =
        (if (stage.isBlank()) "" else "(" + stage + ") ") + "Could not switch the login: " + detail

    override fun androidLaunchSelfCheckError(detail: String): String = "The check itself failed: " + detail

    override val androidLaunchSelfCheckFirst: String = "Run the checks first."

    override fun androidLaunchExtracted(count: Int, target: String, warnings: List<String>): String =
        "Extracted " + countOf(count, "file") + " to " + target +
            if (warnings.isEmpty()) "" else "; " + warnings.joinToString("; ")

    override fun androidLaunchExtractFailed(detail: String): String = "Could not extract: " + detail

    override val androidLaunchNothingToExport: String =
        "The checks have not passed, so there is no argument list to export."

    override val androidLaunchWriteFailedPrefix: String = "Could not write the file:"

    override fun androidLaunchWriteFailed(detail: String): String =
        androidLaunchWriteFailedPrefix + " " + detail

    override val androidLaunchWriteFailedNoLogDir: String =
        "Could not write the file: the log folder is not writable."

    override fun androidLaunchArgsExportedTo(path: String): String = "Argument list written to " + path

    override val androidLaunchSelfCheckNotPassed: String =
        "The checks have not passed. Clear the red items above first."

    override fun androidLaunchLangAlready(lang: String): String = "The game language is already " + lang + "."

    override fun androidLaunchLangWritten(lang: String): String = "Game language set to " + lang + "."

    override fun androidLaunchLangFailed(lang: String, file: String): String =
        "Could not set the game language to " + lang + " (" + file + " may not be writable)."

    override fun androidLaunchStartThrew(detail: String): String = "Starting threw an exception: " + detail

    override val androidLaunchGameExited: String = "The game process has exited."

    override val androidLaunchNoInputStream: String =
        "Could not read this file (the system gave no input stream)."

    override fun androidLaunchWriteIntoFailed(detail: String): String = "Could not write: " + detail

    override fun androidLaunchLibraryCopied(target: String, bytes: Long): String =
        "Put into " + target + " (" + bytes + " bytes)"

    override fun androidLaunchCopyFailed(detail: String): String = "Could not copy: " + detail

    override fun androidLaunchGfxCopied(count: Int, target: String): String =
        "Copied " + countOf(count, "graphics backend file") + " from natives/default to " + target

    override val androidLaunchNoInstancesYet: String = "No instances scanned yet"

    override fun androidLaunchFoundInstances(count: Int): String = "Found " + countOf(count, "instance")

    override val androidLaunchNoSelectableInstance: String =
        "No instance to pick. Install a version on the Download page first, or fix the folder above."

    override fun androidLaunchInstanceLine(loader: String, version: String, requiredJava: Int): String =
        loader + " · " + version + " · needs Java " + requiredJava

    override val androidLaunchNoRuntimeInstalled: String =
        "No runtime installed yet. Install one on the Java page (it has to match the level the instance needs)."

    override val androidLaunchGfxTitle: String = "Graphics backend"

    override fun androidLaunchNoGfxAbi(supported: List<String>, catalog: List<String>): String =
        "This device architecture (" + supported.joinToString(", ") +
            ") has no prebuilt graphics backend. Only these " + catalog.size +
            " sets exist right now: " + catalog.joinToString(", ") + "."

    override val androidLaunchGfxUpstreamMissing: String =
        "Upstream ships no prebuilt library for this backend, so it cannot be picked yet"

    override val androidLaunchGfxReady: String = "Ready"

    override fun androidLaunchGfxNeedDownload(size: String): String = "Download " + size

    override fun androidLaunchGfxTargetDir(dir: String): String = "Goes here: " + dir

    override val androidLaunchGfxInstallingAccessible: String = "Installing the graphics library"

    override val androidLaunchGfxCancel: String = "Cancel download"

    override fun androidLaunchGfxDownload(size: String): String =
        "Download the graphics backend (about " + size + ")"

    override fun androidLaunchGfxManual(libraryName: String): String = "Add " + libraryName + " manually"

    override fun androidLaunchGfxRemoved(count: Int, dir: String): String =
        "Removed " + countOf(count, "file") + " (" + dir + ")"

    override val androidLaunchGfxRemove: String = "Remove this backend"

    override val androidLaunchExtractNatives: String = "Extract the original natives"

    override val androidLaunchGfxNote: String =
        "This .so is about forty megabytes. Shipping it in the package would make everyone pay the " +
            "size for one person, so it is downloaded on demand: pick a backend, tap download, and it " +
            "goes into the folder above. Once downloaded it is never fetched again."

    override val androidLaunchIdentityTitle: String = "Login identity"

    override val androidLaunchOfflineTitle: String = "Offline"

    override val androidLaunchOfflineDetail: String =
        "No network needed; the username can be changed anytime"

    override val androidLaunchMsTitle: String = "Microsoft account"

    override val androidLaunchNoAccounts: String =
        "No account has been signed in yet. Add one in Settings → Account and it will show up here."

    override val androidLaunchNoSelfCheckIdentity: String =
        "No checks run yet; the line below is the identity used by the last check."

    override fun androidLaunchUsingIdentity(label: String): String = "This session uses " + label

    override val androidLaunchIdentityChangedNote: String =
        "After switching identity you have to run the checks again — the token is issued at the " +
            "moment of the check, not at launch."

    override val androidLaunchSelfCheckRunning: String = "Checking…"

    override val androidLaunchSelfCheckButton: String = "Run the launch check"

    override val androidLaunchExportArgs: String = "Export the argument list"

    override val androidLaunchGameRunning: String = "Game running…"

    override val androidLaunchJniReady: String = "JNI layer ready"

    override fun androidLaunchJniMissing(detail: String): String = "This build ships no JNI layer: " + detail

    override val androidLaunchSelfCheckOk: String = "Checks passed"

    override val androidLaunchSelfCheckFailedTitle: String = "Checks failed"

    override fun androidLaunchArgsTitle(count: Int): String =
        "Launch arguments (" + countOf(count, "entry") + ")"

    override fun androidLaunchArgsWrittenTo(path: String): String = "Written to: " + path

    // ---- 实例页与关于页（docs/73 H3 第四十九批）----

    override val androidInstanceNoticeNoChangeTitle: String = "Nothing changed"
    override val androidInstanceNoticeGroupSavedTitle: String = "Group saved"
    override val androidInstanceNoticeGroupFailedTitle: String = "The group was not saved"
    override val androidInstanceNoticeUnchangedBody: String = "The ticked instances were already in this group."
    override val androidInstanceHeaderNote: String =
        "Scans the game folder on this phone and treats every version under versions/ as an instance. Tap one for details or to change its memory."
    override val androidInstanceNoFileAccessTitle: String = "No file access yet"
    override val androidInstanceNoFileAccessBody: String =
        "Reading folders under /storage/emulated/0 needs the \"All files access\" permission on Android 11 and later; it has to be granted by hand."
    override val androidInstanceGrantAction: String = "Grant it"
    override val androidInstanceFillDirHint: String = "Fill in the folder, then tap Scan."
    override val androidInstanceNotGameDir: String = "That folder is not a game folder."
    override val androidInstanceNoVersions: String =
        "No version recognised. Check that every version under versions/ has a .json of the same name."
    override val androidInstanceSearchLabel: String = "Search instances (name, version, loader, folder)"
    override val androidInstanceBatchHint: String = "Put several of them in one group at once"
    override val androidAboutDownloadIntro: String =
        "The desktop Windows / Linux builds and the Android build are all on the same releases page; the repository only holds the source."
    override val aboutCreditsIntro: String = Credits.INTRO_EN

    override fun androidInstanceNoticeSaveFailedTitle(count: Int): String =
        countOf(count, "instance") + " could not be saved"

    override fun androidInstanceNoticePartialBody(firstError: String, saved: Int): String =
        "First error: " + firstError + ". The other " + countOf(saved, "instance") + " are stored."

    override fun androidInstanceNoticeGroupNotSavedBody(name: String): String =
        "\"" + name + "\" keeps this group on this page only; the next scan puts it back."

    override fun androidInstanceFound(count: Int): String = "Found " + countOf(count, "instance")

    override fun androidInstanceGroupCount(count: Int, filtered: Boolean): String =
        countOf(count, "group") + " in total" + if (filtered) ", only the matches are listed below" else ""

    override fun androidInstanceNoMatch(query: String): String = "Nothing matches \"" + query + "\"."

    override fun androidInstanceGroupLine(group: String): String = "Group " + group

    // ---- 安卓存档页（docs/73 H3 第八十九批）----

    override val androidSavesBusyImportPack: String = "Importing a save archive"
    override val androidSavesImportStage: String = "Importing a save archive"
    override val androidSavesImportNoStream: String =
        "Cannot read this file (the system did not hand over an input stream)."
    override val androidSavesImportNoStreamHint: String =
        "Try another file; if it was picked from a cloud drive, download it to this device first."
    override val androidSavesCopySavesPath: String = "Copy saves path"
    override val androidSavesCopyBackupPath: String = "Copy backups path"
    override val androidSavesImportHint: String =
        "World zips are supported (multi-world modpacks work too). The picked file is copied to a temporary folder before it is unpacked."
    override val androidSavesAutoBackupOn: String = "On"
    override val androidSavesSavePolicy: String = "Save these two numbers"
    override val androidSavesPolicySharedNote: String =
        "These three values are shared with the desktop app (Settings → Saves there)."
    override val androidSavesPolicyOff: String = "Auto backup is off."

    override fun androidSavesPolicySaved(intervalHours: Int, keep: Int): String =
        "Auto backup settings saved: at most one per " + countOf(intervalHours, "hour") + ", " +
            countOf(keep, "copy") + " kept per world."

    override fun androidSavesScopeLine(dir: String, isolated: Boolean, backupDir: String): String =
        "Reading and writing " + dir +
            (if (isolated) " (this instance keeps its own game folder)" else " (shared with the other versions in the same folder)") +
            ". Deleting a world backs it up first, into " + backupDir + "."

    override fun androidSavesDeleteBody(name: String, dir: String, size: String): String =
        "“" + name + "” will be deleted. A copy is backed up to " + dir +
            " first and can be restored from the backup list afterwards. The backup (" + size + ") takes up space."

    // ---- Phone download page (docs/73 H3 batch 51) ----

    override val androidDownloadSearchLabel: String = "Search versions"

    override val androidDownloadShowSnapshots: String = "Show snapshots"

    override val androidDownloadReadingManifestText: String = "Reading the version list…"

    override val androidDownloadReadManifestFailed: String = "Could not read the version list"

    override val androidDownloadNetworkHint: String =
        "Check the network; the Mojang endpoints are often unreachable from mainland China."

    override val androidDownloadTargetDir: String = "Target folder"

    override val androidDownloadGameDirLabel: String = "Game folder"

    override val androidDownloadGranted: String = "Granted"

    override val androidDownloadGrantAction: String = "Grant access"

    override val androidDownloadNoFileAccessTitle: String = "No file access yet"

    override val androidDownloadNoFileAccessBody: String =
        "Downloading writes under /storage/emulated/0, so \"All files access\" has to be turned on first."

    override val androidDownloadPickVersionHint: String = "Pick a version on the left."

    override val androidDownloadNeedsFiles: String =
        "This downloads the client jar, the libraries for this platform, the asset index and every asset object."

    override val androidDownloadInProgress: String = "Working…"

    override val androidDownloadVanilla: String = "Download vanilla into the folder above"

    override val androidDownloadClearNotice: String = "Clear the notice"

    override val androidDownloadLoaderTitle: String = "Loader"

    override val androidDownloadLoaderNote: String =
        "Vanilla / Fabric / Quilt. Forge and NeoForge need to run an installer process, which a phone cannot do."

    override val androidDownloadVanillaOnlyNote: String = "Vanilla files only, no loader on top."

    override val androidDownloadNoLoaderVersions: String =
        "No versions to pick from; the newest stable one is used when installing."

    override val androidDownloadLatestStable: String = "newest stable"

    override val androidDownloadDownloadHint: String =
        "You can switch to another page while it downloads and the progress keeps running; closing the app stops it, and finished files are skipped next time."

    override val androidDownloadCancelled: String =
        "Cancelled. Files already downloaded are kept and skipped by sha1 next time."

    override val androidDownloadDoneVanillaNote: String =
        "That was vanilla. To add a loader, pick Fabric or Quilt above and download again (files already here are skipped)."

    override val androidDownloadCopied: String = "Copied"

    override val androidDownloadCopyFailedInfo: String = "Copy failure details"

    override val androidDownloadFailureDumpStage: String = "Stage: download"

    override val androidDownloadFailureDumpResult: String = "Result: "

    override val androidDownloadFailureDumpDetail: String = "Detail: "

    override val androidDownloadFetchInfo: String = "Fetching version info…"

    override val androidDownloadVersionJsonNotWritten: String = "Could not write the version file"

    override val androidDownloadAssetIndexDownloading: String = "Downloading the asset index…"

    override val androidDownloadNoDownloadableFiles: String = "This version has no downloadable files"

    override val androidDownloadPreparingAccessible: String = "Preparing the install"

    override val androidDownloadDownloadingAccessible: String = "Downloading game files"

    override val androidDownloadReadingManifestAccessible: String = "Reading the version list"

    override val androidDownloadLoaderRetryHint: String =
        "The files are already on disk; tapping again skips what is done and only adds the loader."

    override fun androidDownloadLoaderFetchFailed(label: String, detail: String): String =
        "Could not fetch the " + label + " version list: " + detail +
            ". Installing falls back to the newest stable one."

    override fun androidDownloadVersionCount(shown: Int, total: Int): String =
        countOf(total, "version") + ", " + shown + " shown"

    override fun androidDownloadLoaderCount(count: Int, current: String): String =
        countOf(count, "version") + ", currently " + current

    override fun androidDownloadWithLoader(version: String, label: String): String =
        "Download " + version + " + " + label

    override fun androidDownloadTypeAndDate(type: String, date: String): String =
        "Type " + type + " · released " + date

    override fun androidDownloadReadingLoader(label: String): String =
        "Reading the " + label + " version list…"

    override fun androidDownloadLoaderInstallingAccessible(label: String): String =
        "Installing " + label

    override fun androidDownloadProgressLine(
        files: Int,
        totalFiles: Int,
        doneSize: String,
        totalSize: String,
        percent: Int,
    ): String = "File " + files + "/" + totalFiles + " · " + doneSize + " / " + totalSize + " · " + percent + "%"

    override fun androidDownloadDone(files: Int, size: String): String =
        "Done: " + countOf(files, "file") + ", " + size

    override fun androidDownloadLoaderDone(label: String): String =
        "On top of it sits " + label + "; its version folder is vanilla plus one loader layer, and the Instances page picks it up as one entry."

    override fun androidDownloadLoaderLine(label: String, detail: String): String =
        "Installing " + label + ": " + detail

    override fun androidDownloadPreparingLoader(name: String): String = "Preparing to install " + name

    override fun androidDownloadLoaderFailedBody(label: String, step: String, detail: String): String =
        if (step.isBlank()) {
            "Vanilla is down, but " + label + " did not install: " + detail
        } else {
            "Vanilla is down, but " + label + " did not install: " + step + " failed: " + detail
        }

    override fun androidDownloadLoaderCancelled(label: String): String =
        "Cancelled while installing " + label

    override fun androidDownloadAssetIndexFailed(name: String): String =
        "Could not download the asset index (" + name + ")"

    override fun androidDownloadHttpError(code: Int, url: String): String = "HTTP " + code + " (" + url + ")"

    override fun androidDownloadFailureDumpHeadline(preview: Boolean): String =
        (if (preview) Brand.PREVIEW_NAME_EN else Brand.NAME_EN) + " · download failed"

    // ---- 安卓账号页（docs/73 H3 第八十七批）----

    override val androidAccountHeaderNote: String =
        "Once signed in, launching the game uses this identity. Accounts live in platypus/accounts.json " +
        "under the game folder, the same file the desktop app uses."

    override val androidAccountCurrentTitle: String = "Current identity"

    override val androidAccountCurrentHint: String = "The next launch uses this identity."

    override val androidAccountGameRootHint: String =
        "Accounts and settings live under platypus/ in this folder. Pointing it elsewhere means a " +
        "whole different set of sign-ins."

    override val androidAccountPathLabel: String = "Path"

    override val androidAccountReload: String = "Read again"

    override val androidAccountClientIdTitle: String = "Application ID"

    override val androidAccountPackagedIdHint: String =
        "This build already carries an application ID, so official sign-in needs nothing from you."

    override val androidAccountIdStepHint: String =
        "Microsoft does not hand out a shared application ID. Shipping one would make every user " +
        "share someone else's registration, and whoever got the build could do nothing once it is " +
        "rate-limited or locked down — so this build has none. Fill it in once and it stays."

    override val androidAccountIdSteps: String =
        "How to register (Azure portal, free): open Microsoft Entra ID → App registrations → New " +
        "registration, leave the redirect URI empty; then under Authentication turn on " +
        "\"Allow public client flows\"; finally copy the 36-character Application (client) ID from Overview."

    override val androidAccountClientIdLabel: String = "Application (client) ID"

    override val androidAccountRevertSaved: String = "Back to the saved one"

    override val androidAccountLoginTitle: String = "Step 2: sign in to a Microsoft account"

    override val androidAccountLoginHint: String =
        "This uses Microsoft's device code flow: tap the button below, a short code shows up, type it " +
        "in a browser and confirm it is you. Afterwards only a refresh token stays on this device — " +
        "that file is as good as your password, do not hand it to anyone."

    override val androidAccountEnterCode: String = "Type this code in the browser:"

    override val androidAccountListTitle: String = "Accounts"

    override val androidAccountListHint: String =
        "\"Use this on launch\" is the identity the next launch picks. Removing only drops the local " +
        "entry; nothing on the server changes."

    override val androidAccountReading: String = "Reading accounts…"

    override val androidAccountNoAccounts: String =
        "No account has been signed in yet. You can still play: the offline username is set on the " +
        "Settings page."

    override val androidAccountExternalHint: String =
        "Fill in the auth server address and the account you registered there. The first use downloads " +
        "an authlib-injector (about 350 KB); it is not bundled with the app."

    override val androidAccountServerLabel: String = "Auth server"

    override val androidAccountUserLabel: String = "Account (email or username)"

    override val androidAccountFileTitle: String = "Account file"

    override val androidAccountSwitchedOffline: String = "Switched to offline mode."

    override val androidAccountSwitchedTo: String = "Launching the game will use this account."

    override val androidAccountClientIdSaved: String = "Application ID saved."

    override fun androidAccountSwitchFailed(reason: String): String =
        "Could not switch: " + reason

    override fun androidAccountClientIdSaveFailed(reason: String): String =
        "Could not save the application ID: " + reason

    override fun androidAccountPackagedIdNote(prefix: String): String =
        "This uses the build's own app registration (starts with " + prefix +
        "…). Switching to one you registered only breaks the credentials already stored — Microsoft " +
        "binds the refresh token to the app, so any ID change means signing in again."

    override fun androidAccountSavedIdLine(prefix: String): String =
        "On disk right now: " + prefix + "…"

    override fun androidAccountCodeRemaining(seconds: Int): String =
        countOf(seconds, "second") + " left"

    override val androidLaunchNativeNote: String =
        "Launch goes through the native layer (libplatypus-jvm.so): dlopen the runtime's libjvm.so, " +
            "dlsym to get JNI_CreateJavaVM, build a JVM with the argument list above, then call the " +
            "game's main class. Android 10's ban on loading native libraries from writable folders " +
            "blocks this path, so failing is the normal outcome; graphics translation (GL4ES / Zink) " +
            "is not wired into this layer either, so even a running JVM has no window to draw into."

    override val androidLaunchSelected: String = "Selected"

    override val androidLaunchSelect: String = "Pick this"


    // ---- 诊断页（手机端，docs/73 H3 第四十三批）----

    override fun androidDiagBrandName(preview: Boolean): String =
        if (preview) Brand.PREVIEW_NAME_EN else Brand.NAME_EN

    override fun androidDiagExportHeadline(preview: Boolean): String =
        androidDiagBrandName(preview) + " · diagnostics"

    override val androidDiagIntro: String =
        "This page is the log. When logcat is out of reach on a phone, tap \"Copy diagnostics\" and send the whole block back."

    override val androidDiagRedetect: String = "Detect again"

    override val androidDiagRunning: String = "Detecting…"

    override val androidDiagProgress: String = "Self-check running"

    override val androidDiagExportTime: String = "Exported at: "

    override val androidDiagExportThread: String = "Exporting thread: "

    override val androidDiagEmptyMessage: String = "(empty message)"

    override val androidDiagSectionApp: String = "App"

    override val androidDiagSectionSystem: String = "System"

    override val androidDiagSectionStorage: String = "Storage"

    override val androidDiagSectionMemory: String = "Memory"

    override val androidDiagSectionNetwork: String =
        "Network (probed every time; a failure carries the exception class)"

    override val androidDiagSectionGraphics: String = "Graphics (EGL / GLES)"

    override val androidDiagSectionLaunch: String = "Launch preparation (Android)"

    override val androidDiagSectionGameDirs: String = "Game directories"

    override val androidDiagYes: String = "Yes"

    override val androidDiagNo: String = "No"

    override val androidDiagGranted: String = "Granted"

    override val androidDiagNotGranted: String = "Not granted"

    override val androidDiagEmpty: String = "(empty)"

    override val androidDiagNull: String = "(null)"

    override val androidDiagLabelPackageInfo: String = "Package info"

    override val androidDiagPackageInfoNull: String = "PackageManager.getPackageInfo returned null"

    override val androidDiagLabelBrand: String = "Brand"

    override val androidDiagLabelChannel: String = "Channel"

    override val androidDiagChannelPreview: String = "Preview"

    override val androidDiagChannelStable: String = "Stable"

    override val androidDiagLabelDataDir: String = "Data directory"

    override val androidDiagLabelVendorModel: String = "Vendor / model"

    override val androidDiagLabelDevice: String = "Device"

    override val androidDiagLabelAndroidVersion: String = "Android version"

    override fun androidDiagAndroidVersionValue(release: String, sdk: Int): String =
        release + " (SDK " + sdk + ")"

    override val androidDiagLabelBuild: String = "Build"

    override val androidDiagLabelKernel: String = "Kernel"

    override val androidDiagLabelAbis: String = "Supported ABIs"

    override val androidDiagLabelPrimaryAbi: String = "Primary ABI"

    override val androidDiagLabelCpuCores: String = "CPU cores"

    override val androidDiagLabelLocale: String = "System locale"

    override val androidDiagLabelScreen: String = "Screen"

    override val androidDiagLabelAllFiles: String = "All-files access"

    override val androidDiagLabelStorageRoot: String = "External storage root"

    override val androidDiagLabelRootExists: String = "Root exists"

    override val androidDiagLabelRootReadable: String = "Root readable"

    override val androidDiagLabelRootWritable: String = "Root writable"

    override val androidDiagLabelTopCount: String = "Top-level entries"

    override val androidDiagListNull: String = "list() returned null: denied or unreadable"

    override val androidDiagLabelTopTen: String = "First 10 entries"

    override val androidDiagLabelFreeSpace: String = "Free space"

    override fun androidDiagFreeOfTotal(free: String, total: String): String = free + " / " + total + " total"

    override val androidDiagLabelWriteProbe: String = "Write probe"

    override val androidDiagWriteProbeOk: String = "OK (mkdir + write + read back + cleaned up)"

    override fun androidDiagWriteProbeMismatch(readBack: String): String = "Read back differs: " + readBack

    override val androidDiagLabelTotalMem: String = "Total memory"

    override val androidDiagLabelAvailMem: String = "Available memory"

    override val androidDiagLabelLowMem: String = "Low-memory state"

    override val androidDiagLowMemYes: String = "Yes (the system thinks memory is tight)"

    override val androidDiagLabelLowMemThreshold: String = "Low-memory threshold"

    override val androidDiagLabelSystemMem: String = "System memory"

    override val androidDiagLabelHeapMax: String = "App heap limit"

    override val androidDiagLabelHeapAllocated: String = "App heap allocated"

    override val androidDiagLabelHeapFree: String = "App heap free"

    override val androidDiagLabelBigHeap: String = "Heap limit >= 1 GB"

    override val androidDiagLabelManifest: String = "Version manifest"

    override val androidDiagExpect200: String = "Expect 200"

    override val androidDiagLabelResources: String = "Resource CDN"

    override val androidDiagExpectResource: String = "Expect 403/404; any status code means it is reachable"

    override fun androidDiagHttpLine(code: Int, elapsed: Long, bytes: Long, expectation: String): String =
        "HTTP " + code + " · " + elapsed + " ms · read " + bytes + " B · " + expectation

    override fun androidDiagGiveUp(elapsed: Long): String = " (gave up after " + elapsed + " ms)"

    override val androidDiagLabelEglVersion: String = "EGL version"

    override val androidDiagEglNoDisplay: String = "returned EGL_NO_DISPLAY"

    override fun androidDiagEglError(hex: String): String = "failed, eglGetError = 0x" + hex

    override val androidDiagEglNoConfig: String = "no ES2 + Pbuffer config available"

    override fun androidDiagEglNoContext(hex: String): String =
        "neither ES3 nor ES2 could be created, eglGetError = 0x" + hex

    override val androidDiagLabelKeyExtensions: String = "Key extensions present"

    override val androidDiagNoExtension: String = "(none matched)"

    override val androidDiagLabelExtensionCount: String = "Extension count"

    override val androidDiagLabelGraphicsError: String = "Graphics probe error"

    override val androidDiagLabelMainAbi: String = "Primary ABI"

    override fun androidDiagUnknownAbi(supported: String): String = "Unrecognised (supported: " + supported + ")"

    override val androidDiagLabelSystemVersion: String = "System version"

    override val androidDiagLabelJni: String = "JNI layer"

    override val androidDiagJniLoaded: String = "libplatypus-jvm.so loaded"

    override fun androidDiagJniFailed(reason: String): String = "Load failed: " + reason

    override val androidDiagLabelWritableNative: String = "Native libs from a writable directory"

    override val androidDiagWritableNativeNote: String =
        "Forbidden since Android 10 — the in-app JVM's libjvm.so sits in a writable directory, so this step will likely fail"

    override val androidDiagLabelRuntimes: String = "Available runtimes"

    override val androidDiagNoRuntime: String = "None (install one on the Java page)"

    override val androidDiagLabelUsableInstances: String = "Instances the launch page can use"

    override fun androidDiagNoInstance(reason: String): String = "None (" + reason + ")"

    override val androidDiagLabelLaunchPrep: String = "Launch preparation"

    override val androidDiagLaunchMissing: String =
        "One of the above is missing, so the self-check cannot run — this does not mean the launcher is broken."

    override val androidDiagLabelSelfCheckTarget: String = "Self-check target"

    override val androidDiagPassed: String = "Passed"

    override val androidDiagLabelArgCount: String = "Command-line entries"

    override val androidDiagLabelSelfCheckError: String = "Self-check error"

    override val androidDiagLabelVerdict: String = "Verdict"

    override val androidDiagLabelDefaultGameRoot: String = "Default game directory"
    override val androidDiagRootUnreadable: String = "directory unreadable"

    override val androidDiagListSeparator: String = ", "

    override val androidModsPageHint: String =
        "Each instance has its own mods/. Pick an instance first: what it already has is below, and the Modrinth search is further down."

    override val androidModsNoPermissionTitle: String = "No file access permission yet"

    override val androidModsNoPermissionBody: String =
        "Since Android 11, reading /storage/emulated/0 requires turning on \"All files access\" by hand."

    override val androidModsGrant: String = "Grant access"

    override val androidModsGameDirLabel: String = "Game directory"

    override val androidModsScanning: String = "Scanning…"

    override val androidModsCopying: String = "Copying…"

    override val androidModsLocalInstall: String = "Install from file"

    override val androidModsNoInstances: String =
        "No instances. Check what is in this directory on the Instances page first."

    override val androidModsSearchLabel: String = "Search mods (sodium, jei, iris)"

    override val androidModsGameVersionLabel: String = "Game version"

    override val androidModsSearchResultsTitle: String = "Modrinth search results"

    override val androidModsPickInstanceFirst: String = "Pick an instance first."

    override val androidModsNoModsDir: String =
        "This instance has no mods/ yet (it is created when the first mod is installed)."

    override val androidModsNoJarsToCheck: String = "This instance has no .jar to check."

    override val androidModsNoConflicts: String = "No author-declared incompatibility found."

    override val androidModsDisabledBadge: String = "Disabled"

    override val androidModsDisabledNote: String = " · disabled (will not load)"

    override val androidModsDeleteTitle: String = "Delete this mod file?"

    override val androidModsDepsTitle: String = "This mod needs other things to run"

    override val androidModsDepsIntro: String =
        "These dependencies are declared by the author on Modrinth, not guessed by the launcher. Starting without the prerequisites crashes, or the feature is empty in game."

    override val androidModsLocalNoDepsHint: String =
        "If it has prerequisites, tap Check conflicts above to see what is missing."

    override val androidModsUpdateNeedVersion: String =
        "Fill in the game version first: without it, packages for other versions would be treated as the latest."

    override val androidModsLegacyNote: String =
        "This instance cannot see them right now. Moving copies the files: same-name files are not overwritten, and the originals stay in the shared directory."

    override fun androidModsPickFailed(picked: String, reason: String): String =
        "Could not pick " + picked + ": " + reason

    override fun androidModsToggled(name: String, enabled: Boolean): String =
        (if (enabled) "Enabled " else "Disabled ") + name

    override fun androidModsDeleted(name: String): String = "Deleted " + name

    override fun androidModsFileGone(name: String): String = "The file was already gone: " + name

    override fun androidModsUpdateFailed(reason: String): String = "Update failed: " + reason

    override fun androidModsInstalledCount(total: Int, enabled: Int, disabled: Int): String =
        "This instance has " + total + " installed (" + enabled + " enabled · " + disabled + " disabled)"

    override fun androidModsDepsRequiredTitle(count: Int): String =
        "Required · " + count + " to install in this order:"

    override fun androidModsOptionalTitle(count: Int): String =
        "Optional · " + count + " (runs without them):"

    override fun androidModsDepSuggestedBy(name: String): String = " (mentioned by " + name + ")"

    override fun androidModsDeleteBody(name: String): String =
        "This deletes " + name + " outright — it does not go to the recycle bin. If you only want it off for now, clear the checkbox on the left."

    override fun androidModsDownloadCount(label: String): String = label + " downloads"

    // ---- Android shader and resource pack page (docs/73 H3 batch 52) ----

    override val androidPacksIntroShader: String =
        "Each instance has its own shaderpacks/. Packs go into that instance and do not affect the others. Iris or OptiFine is required to load shaders."

    override val androidPacksIntroResource: String =
        "Each instance has its own resourcepacks/. Packs go into that instance and do not affect the others."

    override val androidPacksIntroDatapack: String =
        "Each instance has its own datapacks/, where every world of this version sees them. A world that already exists has to be entered once more before it picks the pack up."

    override val androidPacksNotGameDir: String =
        "This is not a game folder (versions/, libraries/ or assets/ is missing)."

    override val androidPacksSearchButton: String = "Search Modrinth"

    override val androidPacksSearchErrorPrefix: String = "Modrinth: "

    override val androidPacksLowestPriority: String = " (lowest priority)"

    override val androidPacksDeleteTitle: String = "Delete this pack?"

    override val androidPacksFolderSuffix: String = " · folder"

    override val androidPacksInstanceFallback: String = "instance"

    override fun androidPacksSearchLabel(kindLabel: String, example: String): String =
        "Search " + kindLabel + " (" + example + ")"

    override fun androidPacksInstallNeedInstance(dirName: String): String =
        "Pick an instance first: packs go into its own " + dirName + "/, and without one there is no target folder."

    override fun androidPacksPosition(position: Int, lowest: Boolean): String =
        "Position " + position + (if (lowest) androidPacksLowestPriority else "")

    override fun androidPacksSearchError(detail: String): String =
        androidPacksSearchErrorPrefix + detail

    // ---- Android instance detail (docs/73 H3 batch 46) ----
    override val androidDetailSharedDirNote: String =
        "libraries/ and assets/ are shared by every instance; saves, mods, configs and logs all live in the version directory."

    override val androidDetailCopyInstancePath: String = "Copy instance path"

    override val androidDetailCopyRootPath: String = "Copy game root"

    override val androidDetailJavaNotSet: String = "not set"

    override val androidDetailJavaPathLabel: String = "Java path (blank = the desktop finds it)"

    override val androidDetailJavaNoRuntimeNote: String =
        "The phone cannot launch the game yet: running a JVM and translating graphics in-app belongs to the " +
            "runtime-android module, which does not exist yet. The value is stored, and the desktop reads the " +
            "same instances.json and uses it."

    override val androidDetailJvmArgsLabel: String = "Extra JVM args (one per line)"

    override val androidDetailMemoryDesktopOnlyNote: String =
        "Only takes effect when the desktop launches it; the phone does not launch the game yet."

    override val androidDetailSavesHint: String =
        "Each world can be backed up to its own zip; deleting a world backs it up first. The automatic backup switch and interval live here too."

    override val androidDetailOpenSaves: String = "Open saves…"

    override val androidDetailDeleteCardTitle: String = "Delete this instance"

    override val androidDetailDeleteButton: String = "Delete this instance…"

    override val androidDetailDeleteTitle: String = "Delete the instance files?"

    override val androidDetailDeleteSavesToo: String = "Delete the saves too"

    override val androidDetailDeleteWarning: String =
        "Deleted straight from the disk, not the recycle bin. Getting it back means downloading it again."

    override fun androidDetailGameLine(
        gameVersion: String,
        loaderVersion: String?,
        registered: Boolean,
    ): String =
        "Game " + gameVersion + (loaderVersion?.let { " · Loader " + it } ?: "") +
            (if (registered) " · registered" else " · scanned only")

    override fun androidDetailMemoryMaxLabel(minMb: Int, maxMb: Int): String =
        "Max memory (MB, " + minMb + "–" + maxMb + ")"

    override fun androidDetailMemoryFollowNote(memoryMb: Int): String =
        "This instance follows the default memory from settings (" + memoryMb + " MB). " +
            "Keep this number, or leave the field alone, and it keeps following; type another number and it applies to this instance only."

    override fun androidDetailDiskTotal(size: String): String =
        "Total " + size + " (the shared libraries/ and assets/ are not counted)"

    override fun androidDetailDeleteNote(versionDir: String): String =
        "Deletes the files in " + versionDir + " and removes the entry from instances.json. " +
            "The shared libraries/ and assets/ are left alone. Once it is gone, downloading again is the only way back."

    override fun androidDetailFileCount(count: Int): String = countOf(count, "file")

    // ---- Instance settings wording (shared by desktop and Android) ----
    override val instanceBadMemory: String = "Memory has to be a whole number of MB."

    override val instanceLocked: String = "This instance is locked; unlock it before changing settings."

    override fun instanceSavedLine(memoryMb: Int, jvmCount: Int, gameArgCount: Int): String =
        "Saved: " + memoryMb + " MB" +
            (if (jvmCount > 0) ", " + countOf(jvmCount, "JVM arg") else "") +
            (if (gameArgCount > 0) ", " + countOf(gameArgCount, "game arg") else "")
    // ---- Android settings page (docs/73 H3 batch 53) ----

    override val androidSettingsIntro: String =
        "Lives in platypus/settings.json inside the game folder — the same file the desktop build reads."

    override val androidSettingsBadMemory: String = "Memory has to be a number of MB, such as 2048."

    override fun androidSettingsSavedTo(path: String, problem: String?): String =
        "Saved to " + path + (if (problem != null) " (note: " + problem + ")" else "")

    override val androidSettingsThemeTitle: String = "Colour scheme"

    override val androidSettingsThemeHint: String =
        "Follow the system picks by your light or dark setting: dark gets the dimmed dark scheme, light gets the brighter blue and orange one. " +
            "A manual pick sticks and the system is ignored from then on. " +
            "Changes apply the moment you tap, no need to press Save below."

    override fun androidSettingsThemePicked(label: String): String =
        "Colour scheme switched to " + label + "."

    override val androidSettingsMotionTitle: String = "Motion"

    override val androidSettingsMotionHint: String =
        "With this on, page changes and selections land instantly with only the colour fading, which saves power and feels steadier. " +
            "Worth turning off on older phones, with battery saver on, or if the movement bothers you. It applies right away."

    override val androidSettingsMotionSwitch: String = "Less motion"

    override val androidSettingsMotionOn: String = "Transitions are switched off."

    override val androidSettingsMotionOff: String = "Normal motion is on."

    override val androidSettingsMotionOnNotice: String = "Transitions across the interface are switched off."

    override val androidSettingsMotionOffNotice: String = "Transitions are back."

    override val androidSettingsMotionSaveFailed: String = "Could not save this switch:"

    override val androidSettingsUsernameTitle: String = "Offline username"

    override val androidSettingsUsernameHint: String =
        "The name used when playing offline: 3–16 characters, letters, digits and underscores."

    override val androidSettingsGameRootTitle: String = "Game folder"

    override val androidSettingsGameRootHint: String =
        "Instance scanning, downloads and mod installs all point here. Saves live in this folder too, and uninstalling the launcher leaves it alone."

    override val androidSettingsRootExists: String = "Folder exists"

    override val androidSettingsRootMissing: String = "Folder missing (it is created on the first download)"

    override fun androidSettingsRootNewDefault(target: String): String =
        "New versions go to " + target + " by default: a visible folder that uninstalling the launcher will not touch. " +
            "Switching this location to a new version adds one more folder instead of replacing it; the old one stays put, and you can copy things over to merge them."

    override val androidSettingsCopying: String = "Copying…"

    override fun androidSettingsCopyingTo(name: String): String = "Copy to " + name

    override fun androidSettingsCopied(done: Int, size: String): String =
        "Copied " + countOf(done, "file") + " · " + size

    override fun androidSettingsCopyDone(files: Int, size: String, skipped: Int): String =
        "Copy finished: " + countOf(files, "file") + " · " + size +
            (if (skipped > 0) ", skipped " + countOf(skipped, "file") + " of the same name" else "")

    override fun androidSettingsCopyFailed(failed: Int, head: String): String =
        "Copy did not fully succeed: " + countOf(failed, "file") + " failed (" + head + ")"

    override val androidSettingsListSeparator: String = "; "

    override val androidSettingsCopyKeepNote: String =
        "This only copies and never deletes the original — remove the old one once the new copy launches the game."

    override val androidSettingsMemoryTitle: String = "Memory for new instances"

    override val androidSettingsMemoryHint: String = "Each instance can still change it later."

    override fun androidSettingsMemoryAutoNote(total: String, autoMb: Int, percent: Int): String =
        "This phone has about " + total + " of physical memory, so the automatic value is " + autoMb + " MB (" + percent + "%)."

    override val androidSettingsMemoryAutoValue: String = "Automatic value"

    override val androidSettingsMemoryUnit: String = "MB"

    override fun androidSettingsMemoryRangeLocked(minMb: Int, maxMb: Int): String =
        "Switch the toggle above off to type a number. Allowed range " + minMb + "–" + maxMb + " MB."

    override fun androidSettingsMemoryRange(minMb: Int, maxMb: Int): String =
        "Allowed range " + minMb + "–" + maxMb + " MB."

    override val androidSettingsIsolationHint: String =
        "Applies to freshly installed versions: on means each one gets its own folder for saves and mods, off means they share the game root. " +
            "Versions that already have their own setting are untouched — open that version's settings, go to Advanced, then Version isolation, " +
            "turn off Follow the default and change it there."

    override val androidSettingsIsolationOnNote: String = "Newly installed versions keep separate folders."

    override val androidSettingsIsolationOffNote: String = "Newly installed versions share the game root."

    override val androidSettingsLanguageHint: String =
        "The lang: line of options.txt is written once before every launch. Only that line changes; other keys stay as they are."

    override fun androidSettingsLanguageFollowing(label: String, id: String): String =
        "Following the system language right now: this phone maps to " + label + " (" + id + ")."

    override fun androidSettingsLanguageFixed(label: String, id: String): String =
        "Pinned to " + label + " (" + id + ") right now."

    override fun androidSettingsConnAutoValue(count: Int): String = "Automatic (" + count + " at a time)"

    override val androidSettingsConnAutoHint: String =
        "Follows the default baked into the code. To go back after tuning by hand, switch the toggle on the right on."

    override fun androidSettingsConnNowAuto(count: Int): String = "Automatic right now: " + count + " at a time."

    override fun androidSettingsConnNow(count: Int): String = count.toString() + " at a time right now."

    override fun androidSettingsConnHint(maxConnections: Int): String =
        "How many files install at the same time. Phone networks are worse than a desktop to begin with, and pushing this too high " +
            "makes mirrors treat the traffic as scraping, which ends up slower than the default — so the ceiling is " + maxConnections + "."

    override val androidSettingsFileWhere: String = "Where this settings file lives"

    /** 手机服务端页的页头说明：手机只支持三种核心，与桌面那句不是同一段话。 */
    override val androidServerSubtitle: String =
        "Set up a server you can start right away, with eula.txt and a start script written for you. " +
            "A phone can run vanilla, Paper and Fabric; Forge and NeoForge need an installer run, " +
            "which takes a java child process — install those on a computer."

    override val androidServerVersionPlaceholder: String = "e.g. 1.20.1"

    override val androidServerCopyPath: String = "Copy path"

    override val androidServerCopyDir: String = "Copy folder path"

    override val androidServerRemoveShort: String = "Remove"

    override val androidServerRemoveNote: String =
        "“Remove” only hides the entry here; the folder and every file in it stay."

    override val androidServerNoHostHint: String =
        "A phone cannot start a server inside the app: copy the whole folder to a computer, " +
            "or run start.sh somewhere that has java."

    override fun androidServerManifestFailed(detail: String): String =
        "Could not load the version list: " + detail + " (typing a version by hand still works)"

    override val androidServerHintNoDir: String =
        "Fill in a folder to keep the server in first, e.g. /storage/emulated/0/mc-server."

    override fun androidServerStartScriptLine(name: String): String = "Start script: " + name

    override fun androidServerRegistrySaveFailed(reason: String, hint: String?): String =
        "Installed, but could not write it to the server registry: " + reason +
            (if (hint.isNullOrBlank()) "" else " (" + hint + ")")

    override fun androidServerForgetFailed(reason: String, hint: String?): String =
        "Could not remove the entry: " + reason + (if (hint.isNullOrBlank()) "" else " (" + hint + ")")

    override val androidGuideTitle: String = "Three things to set up first"

    override val androidGuideItemJava: String = "Java runtime"

    override val androidGuideItemGraphics: String = "Graphics backend"

    override val androidGuideItemUpdate: String = "Check for updates"

    override val androidGuideHeadlineFirstRun: String =
        "First time here: get these three done first. Downloads pick up where they left off."

    override val androidGuideHeadlineAllReady: String = "Everything is ready — tap the button below to go in."

    override fun androidGuideHeadlineRemaining(count: Int, names: List<String>): String =
        countOf(count, "item") + " still not ready: " + names.joinToString(androidGuideListSeparator) +
            ". You can still go in; the main screen reminds you once more."

    override val androidGuideStart: String = "Start using"

    override val androidGuideSkipIn: String = "Go in anyway"

    override val androidGuideListSeparator: String = ", "

    override val androidGuideJavaIntro: String =
        "A phone cannot just find a java.exe the way a computer can. The launcher downloads one " +
            "itself and keeps it in app-private storage."

    override val androidGuideJavaReady: String = "Already installed; the launch page picks it up on its own."

    override val androidGuideNoJavaPackage: String = "No usable runtime package for this device."

    override val androidGuideDownloading: String = "Downloading…"

    override fun androidGuideDownload(label: String, size: String): String =
        "Download " + label + " (about " + size + ")"

    override val androidGuideJavaInstallingAccessible: String = "Installing Java"

    override val androidGuideGfxIntro: String =
        "OpenGL on a phone needs a translation layer to reach GLES. Those .so files are not shipped " +
            "in the APK (about forty megabytes), so this page downloads a set on demand."

    override val androidGuideGfxUpstreamMissing: String = " (no upstream build for this architecture)"

    override fun androidGuideGfxSize(size: String): String = " (about " + size + ")"

    override val androidGuideGfxReady: String = "This set is already installed"

    override fun androidGuideGfxInstalledAt(dir: String): String = "Installed at: " + dir

    override val androidGuideUpdateIntro: String =
        "Check whether a new version exists. On Android you install the APK yourself, so this only checks."

    override val androidGuideChecking: String = "Checking…"

    override fun androidGuideUpdateAvailable(version: String): String =
        "New version " + version + ". Once these three are done, download it from the About page."

    override fun androidGuideUpToDate(version: String): String = "Already the latest (" + version + ")."

    override fun androidGuideCheckFailed(detail: String): String =
        "This check did not work: " + detail + ". Nothing is blocked; try again later."

    override fun androidGuideUnsupportedAbi(abis: List<String>): String =
        "This device's CPU architecture (" + abis.joinToString(androidGuideListSeparator) +
            ") is not on the supported list, so there are no Java or graphics packages for it."

    override val androidGuideSkipNote: String =
        "You can go in without preparing everything: \"Java\" in settings and \"Graphics backend\" " +
            "on the launch page can be filled in later. Skipping only means you see this explanation one time fewer."

    override val androidGuideReady: String = "Ready"

    override val androidGuideGfxInstallingAccessible: String = "Installing graphics libraries"

    override val androidImportNoneFound: String =
        "No game folder was found in the usual places on this device. You can type a path on the \"Game folder\" row " +
            "and press Scan. (Only these spots are checked: the old .minecraft, minecraft, and the PojavLauncher folder.)"

    override val androidImportFoundNote: String =
        "Found these game folders. Pick one to switch over — the scan only reads, it does not touch the other " +
            "launcher's files; to take the instances it found into Platypus, switch over and open them one by one to fix memory."

    override fun androidGfxBundleLabel(renderer: String, abi: String): String =
        renderer + " (" + abi + ")"

    override fun androidGfxDownloading(label: String, size: String): String =
        "Downloading the graphics backend for " + label + " (about " + size + ")…"

    override fun androidGfxInstalled(label: String, dir: String): String =
        label + " installed: " + dir

    override fun androidGfxIncomplete(label: String, files: List<String>): String =
        label + " did not install completely; missing: " + files.joinToString(", ") +
            ". Press download again to fill them in; if this keeps happening, upstream changed these files."

    override val androidGfxCancelled: String =
        "Cancelled. The partly downloaded files stay on disk; pressing download again resumes from there."

    override fun androidGfxFailed(label: String, detail: String): String =
        "Installing " + label + " failed: " + detail

    override val androidUriNoStream: String =
        "Could not read this file (the system did not give an input stream)."

    override fun androidUriCopyFailed(detail: String): String = "Copy failed: " + detail

    override val androidPinUnpin: String = "Remove from favourites"

    override val androidPinPin: String = "Add to favourites, moves it to the front"

    override fun androidJvmNoNativeLayer(detail: String): String =
        "This package does not carry the JNI layer (loading libplatypus-jvm.so failed: " + detail + "). " +
            "Either the APK does not match the phone's architecture, or the library was left out when packaging."

    override val androidJvmUnknownReason: String = "unknown reason"

    override val androidJvmPlanUnreadable: String =
        "Could not read the version file; download all the game files first."

    override fun androidJvmPrepBlocked(items: List<Pair<String, String>>): String =
        "Launch preparation did not pass: " + items.joinToString("; ") { it.first + ": " + it.second }

    override fun androidJvmNoLibjvm(dir: String): String =
        "Could not find libjvm.so in " + dir + " — this runtime is incomplete; reinstall it from \"Java runtime\"."

    override fun androidJvmFailedWithDetail(headline: String, detail: String): String =
        headline + "\n\nDetails: " + detail

    override val androidJvmExitOk: String = "The launch ended."

    override val androidJvmArgs: String =
        "Arguments are not right: the lib folder, the libjvm file name and the main class name must all be non-empty."

    override val androidJvmDlopenBlocked: String =
        "Could not load libjvm.so. The most common reason is that since Android 10 loading native libraries " +
            "from a writable folder is forbidden — if this device is on that version, starting a JVM inside the app " +
            "is a dead end; only another approach in the graphics layer and runtime can work."

    override val androidJvmNoEntry: String =
        "libjvm.so has no JNI_CreateJavaVM; it is not a complete JVM."

    override val androidJvmCreateFailed: String =
        "JNI_CreateJavaVM failed; see below and logcat for details."

    override val androidJvmNoMainClass: String =
        "The JVM started but the game main class is not on the classpath. " +
            "Check the client jar and the mainClass in the version file."

    override val androidJvmNoMainMethod: String =
        "The main class has no public static void main(String[])."

    override val androidJvmMainThrew: String =
        "The game main class threw an exception (the full stack trace is in logcat)."

    override val androidJvmNoMemory: String =
        "Not enough memory; not even the argument list could be built."

    override fun androidJvmUnknownCode(code: Int): String =
        "The JNI layer returned an unknown error code " + code + "."

    // ---- 服务端安装的进度与失败话术（docs/73 H3 第五十九批）----

    override val serverStepPrepareDir: String = "Preparing the folder"

    override val serverStepResolveVersion: String = "Resolving the version"

    override val serverStepCheckFiles: String = "Checking files"

    override val serverStepDownloadServer: String = "Downloading the server"

    override val serverStepDownloadInstaller: String = "Downloading the installer"

    override val serverStepRunInstaller: String = "Running the installer"

    override val serverStepWriteEula: String = "Writing eula.txt"

    override val serverStepWriteScript: String = "Writing the start script"

    override val serverStepDone: String = "Done"

    override val serverFailUnknown: String = "unknown error"

    override val serverFailNetworkHint: String =
        "Check the network and try again; files that already downloaded are skipped."

    override val serverFailEmptyVersion: String = "The version is empty"

    override val serverFailEmptyVersionHint: String =
        "Type a version into \"Game version\", for example 1.20.1."

    override fun serverFailMakeDir(dir: String): String = "Could not create the folder: " + dir

    override val serverFailMakeDirHint: String =
        "Check that the parent folder exists and is writable; a full disk looks like this too."

    override fun serverFailNoVanillaServer(id: String): String =
        "Mojang publishes no server jar for " + id + ". Servers older than 1.2.5 have to be fetched separately; " +
            "this build only handles versions whose jar the version json points at."

    override val serverFailNoVanillaServerHint: String =
        "Pick a game version whose server jar is directly available (anything after 1.2.5)."

    override fun serverFailEmptyServerUrl(id: String): String =
        "The server address for " + id + " is empty; Mojang's data is broken."

    override val serverFailEmptyServerUrlHint: String =
        "Try again later; if it keeps happening the upstream manifest is broken, so switch to another game version."

    override fun serverFailNotFill(kindLabel: String): String =
        kindLabel + " is not part of the fill family, so there is no build site to query."

    override val serverFailNotFillHint: String = "This is a dispatch bug; try another core."

    override fun serverFailNoBuild(kindLabel: String, gameVersion: String): String =
        kindLabel + " has no build for " + gameVersion + ": the build site returned an empty list."

    override val serverFailNoBuildProxyHint: String =
        "For proxies the version is not a game version: Velocity takes something like 3.4.0, Waterfall takes 1.20."

    override val serverFailNoBuildHint: String = "Try another game version, or use a vanilla server for now."

    override fun serverFailChecksum(kindLabel: String, algorithm: String, url: String): String =
        "The " + kindLabel + " server " + algorithm + " does not match; the bad file was deleted: " + url

    override val serverFailChecksumHint: String =
        "Click again to download it anew; if it never matches, switch builds or download mirrors."

    override fun serverFailNoPurpurBuild(gameVersion: String): String =
        "Purpur has no build for " + gameVersion + ": the build site returned an empty list."

    override val serverFailNoPurpurBuildHint: String =
        "Try another game version; Purpur only follows the versions Paper has."

    override fun serverFailNoLeavesBuild(gameVersion: String): String =
        "Leaves has no build for " + gameVersion + ": the build site returned an empty list."

    override val serverFailNoLeavesBuildHint: String =
        "Try another game version; Leaves only follows the versions it has released."

    override fun serverFailNoMohistBuild(gameVersion: String): String =
        "Mohist has no build for " + gameVersion + ": the build site returned an empty list."

    override val serverFailNoMohistBuildHint: String =
        "Try another game version; Mohist only follows the versions it has released."

    override fun serverFailNoSuchBuild(kindLabel: String, gameVersion: String, wanted: String, latest: String): String =
        kindLabel + " " + gameVersion + " has no build " + wanted + "; the latest is " + latest + "."

    override val serverFailNoSuchBuildHint: String =
        "Leave the build number empty to get the latest one; to pin a build, copy the number from the build site."

    override val serverFailFabricInstallerList: String =
        "The Fabric installer version list changed shape and cannot be parsed."

    override val serverFailFabricInstallerListHint: String =
        "The upstream API changed; try again later, and meanwhile install a vanilla or Paper server."

    override fun serverFailNeedJava(kindLabel: String): String =
        "Installing a " + kindLabel + " server runs an installer with Java, but no Java is selected."

    override val serverFailNeedJavaHint: String = "Pick a Java first, or click \"Fetch Java automatically\"."

    override fun serverFailInstallerExit(kindLabel: String, exitCode: Int, logPath: String): String =
        "The " + kindLabel + " server installer exited with code " + exitCode + "; the log is at " + logPath

    override val serverFailInstallerExitHint: String =
        "Open that log and read the first error; usually it is a wrong Java version or the network dropping mid-install."

    override fun serverFailInstallerNoOutput(logPath: String): String =
        "The installer finished, but there is neither a run script nor a server jar; the log is at " + logPath

    override val serverFailInstallerNoOutputHint: String =
        "Check the log to see whether the installer really finished; you can also retry with another loader version."

    override fun serverFailDownload(step: String, reason: String): String = step + " failed: " + reason

    override val serverFailDownloadHint: String =
        "Check the network or switch download mirrors and retry; files that already downloaded are skipped."

    override fun serverProgressPrepare(dir: String): String = "Preparing " + dir

    override fun serverProgressQueryVersionMeta(id: String): String = "Looking up the version metadata for " + id

    override fun serverProgressAlreadyPresent(jarName: String): String =
        "A usable " + jarName + " is already here; skipping the download"

    override fun serverProgressDownloading(name: String): String = "Downloading " + name

    override fun serverProgressQueryBuilds(kindLabel: String, gameVersion: String): String =
        "Looking up the " + kindLabel + " " + gameVersion + " builds"

    override fun serverProgressQueryFabricLoaders(gameVersion: String): String =
        "Looking up the Fabric " + gameVersion + " loader list"

    override val serverProgressQueryInstallerVersions: String = "Looking up the Fabric installer versions"

    override fun serverProgressDownloadFabricServer(loaderVersion: String): String =
        "Downloading the Fabric " + loaderVersion + " server"

    override fun serverProgressQueryLoaderVersions(kindLabel: String): String =
        "Looking up the " + kindLabel + " version list"

    override fun serverProgressRunningInstaller(kindLabel: String, logName: String): String =
        "Running the " + kindLabel + " installer (this takes a few minutes; log: " + logName + ")"

    override fun serverProgressInstallerLine(summary: String): String = "Installer: " + summary

    override val serverProgressEula: String = "Accepting the Minecraft end user licence agreement"

    override val serverProgressStartScript: String = "Writing a script you can double-click"

    override val serverProgressDone: String = "Server ready"

    override fun serverNoteFabricReady(loaderVersion: String, gameVersion: String): String =
        "The Fabric " + loaderVersion + " server is ready (" + gameVersion + ")."

    override fun serverNoteInstallerScript(
        kindLabel: String,
        buildLabel: String,
        gameVersion: String,
        scriptName: String,
    ): String = kindLabel + " " + buildLabel + " is ready (" + gameVersion + "); " +
        "the start script is " + scriptName + ", generated by the installer."


    override fun guideFilteredTitle(query: String): String =
        "No version with \"" + query.trim() + "\" in its name"

    override fun guideFilteredDetailInstance(total: Int): String =
        "The folder holds " + countOf(total, "version") + "; the search term filtered them all out."

    override fun guideFilteredDetailDownload(total: Int): String =
        "The list holds " + countOf(total, "version") + "; the filter box filtered them all out."

    override fun guideFilteredStepInstance(total: Int): String =
        "Clear the search box to see all " + total

    override fun guideFilteredStepDownload(total: Int): String =
        "Clear the filter box to see all " + total

    // ---- 存档备份与自动备份的进度与失败话术（docs/73 H3 第六十批）----

    override val savesStageBackup: String = "Backing up the save"

    override val savesStageRestore: String = "Restoring the save"

    override val savesStageDelete: String = "Deleting the save"

    override fun savesWarnUnreadable(name: String, detail: String): String =
        name + ": could not read it (" + detail + ")"

    override fun savesFailNoFiles(dir: String): String = "There is nothing in this save folder: " + dir

    override val savesFailNoFilesHint: String =
        "An empty folder cannot be backed up. Put the files in first if you want to keep it; if not, just delete the folder."

    override fun savesFailTooManyFiles(count: Int, max: Int): String =
        "This save holds " + countOf(count, "file") + ", past the per-backup limit of " + max + "."

    override val savesFailTooManyFilesHint: String =
        "Clear out what you do not need in the save, then back it up."

    override fun savesFailNoBackupDir(detail: String): String = "Could not create the backup folder: " + detail

    override val savesFailCannotWriteHint: String =
        "Check whether this path is writable, or use a different game root."

    override fun savesErrNoBackupFile(path: String): String = "Could not create the backup file: " + path

    override fun savesFailWriteBackup(detail: String): String = "Writing the backup file failed: " + detail

    override val savesFailWriteBackupHint: String =
        "The disk may be full, or another program is holding the backup folder."

    override fun savesFailNoBackupFile(path: String): String = "Could not find this backup file: " + path

    override val savesFailNoBackupFileHint: String =
        "It may have been deleted, or it lives in a different backup folder."

    override fun savesFailNoSavesDir(detail: String): String = "Could not create the saves folder: " + detail

    override val savesFailNoWorldName: String = "No world name to restore under."

    override val savesFailNoWorldNameHint: String =
        "The backup file name carries no name; type one and restore again."

    override fun savesFailBadWorldName(name: String): String =
        "The world name has characters a folder name cannot hold: " + name

    override val savesFailBadWorldNameHint: String =
        "Use letters, digits, spaces or plain words and try again."

    override fun savesFailWorldExists(name: String): String =
        "The saves folder already has a world called \"" + name + "\". Pick another name, or back the old one up before overwriting."

    override val savesFailWorldExistsHint: String =
        "This is expected rather than an error: give a new name, or back the old world up first."

    override val savesErrNotZip: String = "This file is not a zip, or another program is holding it"

    override fun savesFailZipUnreadable(detail: String): String = "This zip will not open: " + detail

    override val savesFailZipUnreadableHint: String =
        "The backup may be incomplete or damaged; try another backup."

    override val savesFailZipEmpty: String = "This zip is empty."

    override val savesFailZipEmptyHint: String =
        "There is not a single file inside, so restoring it gives you an empty folder."

    override fun savesErrOldBusy(name: String): String =
        "Could not move the old \"" + name + "\" aside; the game may be holding it"

    override fun savesErrNewNotPlaced(name: String): String = "Could not put the new \"" + name + "\" in place"

    override fun savesErrNotPlaced(path: String): String = "Could not move it into the saves folder: " + path

    override fun savesFailRestore(detail: String): String = "Restore failed: " + detail

    override val savesFailRestoreHint: String =
        "Close this world in the game first, then try again."

    override fun savesFailDeleteDirty(dir: String): String =
        "Could not delete it cleanly: " + dir + " (the game or a file manager may be holding it)"

    override val savesFailDeleteDirtyHint: String =
        "The backup is already made; close the game and the file manager, then delete it again."

    override fun savesAutoBackedUp(count: Int): String = "Backed up " + countOf(count, "world")

    override fun savesAutoRemoved(count: Int): String = "Cleaned up " + countOf(count, "old backup")

    override fun savesAutoFailed(count: Int): String = countOf(count, "backup") + " failed"

    override val savesAutoSummarySeparator: String = "; "

    override val savesAutoSummaryEnd: String = "."

    override val savesAutoCancelled: String = "The automatic backup was cancelled"

    // ---- 整实例备份与还原的进度与失败话术（docs/73 H3 第六十批）----

    override val instanceStageBackup: String = "Backing up the instance"

    override val instanceStageRestore: String = "Restoring the instance"

    override fun instanceFailNoVersionDir(dir: String): String =
        "Could not find the version folder of this instance: " + dir

    override val instanceFailNoVersionDirHint: String =
        "It may have been deleted. Refresh the list and confirm it is still on disk before backing it up."

    override fun instanceFailNoFiles(dir: String): String =
        "There is not a single file in this instance folder: " + dir

    override val instanceFailNoFilesHint: String =
        "An empty folder cannot be backed up. The instance is probably broken; check whether it still starts."

    override fun instanceFailTooManyFiles(count: Int, max: Int): String =
        "This instance holds " + count + " or more files, past the per-backup limit of " + max + "."

    override val instanceFailTooManyFilesHint: String =
        "Clear out what you do not need under logs/ and crash-reports/, then back it up."

    override fun instanceErrNoBackupFile(path: String): String = "Could not create the backup file: " + path

    override fun instanceErrUnreadable(name: String): String =
        "Could not read " + name + " (the game may be holding it)"

    override fun instanceFailWriteBackup(detail: String): String = "Writing the backup file failed: " + detail

    override val instanceFailWriteBackupHint: String =
        "The disk may be full, or another program is holding the target folder. Try another location."

    override fun instanceFailNoBackupFile(path: String): String = "Could not find this backup file: " + path

    override val instanceFailNoBackupFileHint: String =
        "It may have been deleted, or it lives in a different folder."

    override fun instanceFailNotInstance(format: String): String =
        "This archive is not an instance backup (it says \"" + format + "\" inside)."

    override fun instanceFailNotInstanceHint(manifestName: String): String =
        "An instance backup usually ends in .zip and holds a " + manifestName + "."

    override fun instanceFailNewerFormat(version: Int): String =
        "A newer launcher made this archive (format " + version + "), which this build does not know yet."

    override val instanceFailNewerFormatHint: String =
        "Restore it with the same or a newer launcher version."

    override val instanceFailZipEmpty: String = "This archive holds no files at all."

    override val instanceFailZipEmptyHint: String =
        "It carries only metadata, so restoring it gives you an empty instance that will not start."

    override fun instanceFailNoInstanceDir(detail: String): String =
        "Could not create the instance folder: " + detail

    override val instanceFailNoInstanceDirHint: String =
        "Check whether this game folder is writable, or use a different game root."

    override fun instanceFailRestore(detail: String): String = "Restore failed: " + detail

    override val instanceFailRestoreHint: String =
        "The disk may be full, or another program is holding the target folder. The half-extracted folder was removed; try again."

    override fun instanceFailManifestUnreadable(detail: String): String =
        "The metadata inside the archive makes no sense: " + detail

    override fun instanceFailMissingManifest(manifestName: String): String =
        "This archive holds no " + manifestName + ", so it is not an instance backup"

    override val instanceFailManifestUnreadableHint: String =
        "The archive may have been edited or left incomplete. Back it up again and retry."


    override val savesEditStageWrite: String = "Changing world settings"

    override val savesEditNothing: String = "Nothing to change."

    override val savesEditNothingHint: String =
        "Change at least one of the world name, game mode or difficulty before saving."

    override fun savesEditBadGameType(allowed: String, got: Int): String =
        "Game mode can only be " + allowed + ", got " + got + "."

    override fun savesEditBadDifficulty(allowed: String, got: Int): String =
        "Difficulty can only be " + allowed + ", got " + got + "."

    override val savesEditLauncherBugHint: String =
        "The launcher got this wrong on its own; it is not something you did."

    override fun savesEditReadFailed(path: String): String =
        "Could not read this world's level.dat: " + path

    override val savesEditReadFailedHint: String =
        "The file may be half-written, held by another program, or not a save at all. Open the world in the game once, then come back."

    override val savesEditNoData: String =
        "This level.dat has no Data layer, so its format is not recognised."

    override val savesEditNoDataHint: String =
        "The launcher will not add anything to it, so as not to break it. Open the save in the game once and it will fill it in."

    override val savesEditSelfUnreadable: String =
        "The level.dat written out cannot even be read back; aborted, and the copy on disk is untouched."

    override val savesEditSelfUnreadableHint: String =
        "This is a launcher bug, not something you did. Please keep a copy of this world's level.dat for a bug report."

    override fun savesEditKeepBackupFailed(detail: String): String =
        "Could not keep a copy of the original first: " + detail

    override val savesEditKeepBackupFailedHint: String =
        "The original is untouched. Check whether this world's folder is writable, or whether the game is holding it."

    override fun savesEditWriteFailed(detail: String): String = "Could not write level.dat: " + detail

    override fun savesEditWriteFailedHint(backupName: String): String =
        "The original is kept at " + backupName + ". Close the game and try again."

    override val authAdviceNetwork: String =
        "First make sure this machine can open web pages; if a proxy is on, turn it off or switch it to global, then start once more. This kind of failure does not need a fresh login."

    override val authAdviceCredentialExpired: String =
        "This account's login credential has expired (the password was changed, or you signed out elsewhere). " +
            "Go to Settings → Accounts, click “Sign in again” on that row and walk through the device code once; you do not need to delete the account."

    override val authAdviceLoginTimeout: String =
        "Start the sign-in again and finish typing the short code in the browser this time — the code only lives for about fifteen minutes."

    override val authAdviceClientConfig: String =
        "The problem is not the account but the application ID: the one in Settings is either wrong or that Azure app has not enabled " +
            "“Allow public client flows”. Go to Settings → Accounts and check again; the first step on that page covers how to register it."

    override val authAdviceNotOwned: String =
        "This Microsoft account does not own Minecraft. Either it was never bought (an expired Xbox Game Pass counts too), " +
            "or the game was bought on another Microsoft account — signing in again will not help; you need a different account."

    override val authAdviceBanned: String =
        "This account has been banned by Microsoft or Minecraft, and signing in again changes nothing. Use another account, or appeal."

    override val authAdviceNoXbox: String =
        "This Microsoft account has no Xbox profile yet. Sign in once at xbox.com with the same account to create one, " +
            "then come back and start the game."

    override val authAdviceRegion: String =
        "Xbox Live is not available in your country or region, so this account cannot sign in to Minecraft; another account will not help either."

    override val authAdviceMinor: String =
        "A minor's account needs parental consent. Use the parent account at account.microsoft.com/family to add it to the family group."

    override val authAdviceTooFrequent: String =
        "Too many requests. Wait a minute before starting again, and do not click repeatedly — retrying over and over only makes it slower."

    override val authAdviceUnknown: String =
        "Sign in again at Settings → Accounts; if it still fails, switch that page to offline mode and get the game running first."

    // ---- 加载器版本预检与 RCON 通道的话术（docs/73 H3 第六十二批）----

    override val preflightFabricTitle: String = "This game version cannot use Fabric"

    override fun preflightFabricReason(minGame: String, gameVersion: String): String =
        "Fabric's version list only goes back to " + minGame + ", and this is " + gameVersion +
            ". The official source answers such a request with an empty list, so this is not a network problem."

    override fun preflightFabricAdvice(minGame: String): String =
        "For versions older than " + minGame + ", pick Legacy Fabric — it split off from Fabric and serves the old versions."

    override val preflightLegacyTitle: String = "This game version cannot use Legacy Fabric"

    override fun preflightLegacyReason(maxGame: String, minGame: String, gameVersion: String): String =
        "Legacy Fabric only serves " + maxGame + " and older. From " + minGame +
            " on, Fabric itself maintains the line, and Legacy Fabric has no list for this version."

    override val preflightLegacyAdvice: String =
        "Pick Fabric instead; only old versions need Legacy Fabric."

    override val preflightQuiltTitle: String = "This game version cannot use Quilt"

    override fun preflightQuiltReason(minGame: String, gameVersion: String): String =
        "Quilt's version list only goes back to " + minGame + ", and this is " + gameVersion +
            ". Its metadata service answers 404 for versions it does not have."

    override val preflightQuiltAdvice: String =
        "Pick another loader: Fabric for 1.14 to 1.14.3, Legacy Fabric for anything older."

    override val preflightNeoForgeTitle: String = "This game version cannot use NeoForge"

    override fun preflightNeoForgeReason(minGame: String, gameVersion: String): String =
        "NeoForge is the new line that split off from Forge at " + minGame +
            " and has no release before it. This is " + gameVersion + "."

    override val preflightNeoForgeAdvice: String = "For 1.20.1 and older, pick Forge instead."

    override val rconSettingsDisabled: String =
        "RCON is off: enable-rcon in server.properties is still false."

    override val rconSettingsNoPassword: String =
        "RCON is on but has no password, so the server will not accept any connection."

    override fun rconSettingsBadPort(port: Int): String = "RCON port " + port + " is not a valid port."

    override fun rconConnectFailed(host: String, port: Int, reason: String): String =
        "Cannot reach RCON (" + host + ":" + port + "): " + reason

    override fun rconLoginBroken(reason: String): String = "The connection dropped while logging in to RCON: " + reason

    override val rconWrongPassword: String =
        "Wrong RCON password (the server refused the login). Check rcon.password in server.properties."

    override fun rconNotAuthReply(type: Int): String =
        "The reply after logging in was not an auth response (type=" + type + "), so this port is probably not RCON."

    override val rconNotConnected: String = "RCON is not connected yet."

    override fun rconReplyTimeout(millis: Int): String =
        "The server did not answer within " + millis + " ms. This command may not have run."

    override fun rconCommandBroken(reason: String): String = "The connection dropped while sending the command: " + reason

    override fun rconUnexpectedPacket(type: Int): String =
        "The server replied to the command with an unexpected packet (type=" + type + ")."

    override fun rconPayloadTooLarge(bytes: Int, max: Int): String =
        "This command is too long (" + bytes + " bytes); one RCON packet holds at most " + max + " bytes."

    override fun rconBadLength(length: Int): String =
        "RCON returned a packet with a bad length (" + length + "), so this address is probably not an RCON service."

    override val rconPeerClosed: String = "RCON connection was closed by the other side."

    override val rconPeerClosedHalf: String =
        "RCON connection was closed by the other side (the packet was cut off half way)."

    override val rconPeerClosedPartial: String =
        "RCON connection was closed by the other side (packet incomplete)."

    override val rconReasonTimeout: String = "Connection timed out"

    override val rconReasonNetwork: String = "Network error"

    // ---- 设置的导出与导入（docs/73 H3 第六十三批）----

    override val settingsStageExport: String = "Exporting settings"
    override val settingsStageImport: String = "Importing settings"

    override fun settingsPortableName(field: String): String = when (field) {
        "offlineUsername" -> "Offline username"
        "defaultMemoryMb" -> "Default memory"
        "defaultMemoryAuto" -> "Default memory picked automatically"
        "defaultIsolation" -> "Isolate versions by default"
        "gameLanguage" -> "In-game language"
        "theme" -> "Colour scheme"
        "uiMode" -> "Interface mode"
        "launcherLanguage" -> "Interface language"
        "reduceMotion" -> "Reduce motion"
        "trayEnabled" -> "Keep running in the notification area when the window closes"
        "uiScalePercent" -> "Interface scale"
        "downloadSource" -> "Download source"
        "downloadConnections" -> "Files downloaded at once"
        "parallelTasks" -> "Long tasks running at once"
        "autoBackupEnabled" -> "Automatic backups"
        "autoBackupHours" -> "Backup interval"
        "autoBackupKeep" -> "Backups kept"
        else -> field
    }

    override fun settingsExcludedReason(field: String): String = when (field) {
        "defaultGameRoot" -> "the game folder is a path on this machine"
        "activeAccountUuid" -> "the account list did not travel with the file"
        "microsoftClientId" -> "it is a credential"
        "curseForgeApiKey" -> "it is a credential"
        "serverBase" -> "it is the service address deployed on this machine"
        "lastInstanceKey" -> "it is the instance started last on this machine"
        "firstRunAt" -> "it is this machine's first launch time"
        "androidGuideAt" -> "it is this machine's guide record"
        "updatedAt" -> "it is the time this machine last saved"
        "memoryAuto" -> "it is a retired field"
        else -> field
    }

    override val settingsFailEmpty: String = "This file is empty; there are no settings in it."
    override val settingsFailEmptyHint: String = "Make sure you picked the JSON produced by exporting settings."
    override fun settingsFailBadJson(detail: String): String =
        "This file is not valid JSON: " + detail
    override val settingsFailBadJsonHint: String =
        "Export a fresh copy; if you edited it by hand, check for a missing quote or comma first."
    override val settingsFailNotObject: String = "The top level of this file is not a JSON object."
    override val settingsFailNotObjectHint: String =
        "A file produced by exporting settings starts with a brace; this may be some other JSON."
    override fun settingsFailUnreadable(detail: String): String =
        "These settings cannot be read: " + detail
    override val settingsFailUnreadableHint: String =
        "A field may have the wrong type (memory written as text, for example). Exporting a fresh copy is the quickest fix."
    override fun settingsFailForeignFormat(format: String): String =
        "This JSON is not a Platypus settings file (its format is \"" + format + "\")."
    override fun settingsFailForeignFormatHint(expected: String): String =
        "The file produced by exporting settings always has \"" + expected + "\" as its format."
    override fun settingsFailNoDir(path: String): String =
        "Could not create the folder to save into: " + path
    override val settingsFailNoDirHint: String =
        "Pick a location you can write to (the desktop, for example) and try again."
    override fun settingsFailWrite(path: String, detail: String): String =
        "Could not write " + path + ": " + detail
    override val settingsFailWriteHint: String =
        "Check that this location is still writable (permissions, free space) and try again."
    override fun settingsFailMissing(path: String): String =
        "Cannot find this file: " + path
    override val settingsFailMissingHint: String =
        "It may have been deleted or renamed; exporting a fresh copy is the quickest fix."
    override fun settingsFailRead(path: String, detail: String): String =
        "Could not read " + path + ": " + detail
    override val settingsFailReadHint: String =
        "Check that no other program is holding the file and that it is not encrypted, then try again."

    // ---- 微软登录的话术（docs/73 H3 第六十四批）----

    override val authClientIdMissing: String =
        "No Client ID yet, so Microsoft sign-in will not work. The Account settings page explains how to get one."
    override val authClientIdBadShape: String =
        "This does not look like an application ID. Azure issues a 36-character form with four dashes, " +
            "such as 00000000-0000-0000-0000-000000000000."
    override val authWhatDeviceCode: String = "device code"
    override val authWhatTokens: String = "token"
    override val authWhatXbl: String = "Xbox Live token"
    override val authWhatXsts: String = "XSTS token"
    override val authWhatMcLogin: String = "Minecraft token"
    override val authWhatProfile: String = "player profile"
    override val authWhatEntitlements: String = "entitlement record"
    override fun authParseNotJson(what: String, head: String): String =
        "The " + what + " response is not JSON (first 120 characters: " + head + ")"
    override val authNoDeviceCode: String =
        "Microsoft did not return device_code, so the device-code flow cannot continue."
    override val authNoUserCode: String =
        "Microsoft did not return user_code, so there is no short code to copy."
    override val authNoAccessToken: String = "Microsoft did not return access_token."
    override val authXblNoToken: String = "Xbox Live authentication did not return a Token."
    override val authXstsNoToken: String = "XSTS authentication did not return a Token."
    override val authXstsNoUhs: String =
        "XSTS authentication did not return a user hash (uhs), so the Minecraft token cannot be obtained."
    override val authMcNoAccessToken: String = "Minecraft login did not return access_token."
    override val authProfileNoId: String = "The player profile has no id."
    override val authProfileNoName: String = "The player profile has no name."
    override val authOauthDeclined: String =
        "You declined the authorisation on the Microsoft page, so sign-in stopped."
    override val authOauthExpired: String =
        "This short code has expired; start the sign-in again to get a new one."
    override val authOauthBadCode: String =
        "The short code did not match, so Microsoft did not recognise it. Start the sign-in again."
    override val authOauthRevoked: String =
        "Microsoft has revoked these credentials (the password changed, or the account was signed out), " +
            "so you need to sign in again."
    override val authOauthClientRejected: String =
        "Microsoft does not accept this Client ID. Either it is wrong, or the public client flow is not " +
            "enabled in Azure — check it again on the Account settings page; the first step there explains " +
            "how to register the app."
    override val authOauthSlowDown: String =
        "Requests are too frequent; Microsoft wants the polling slowed down."
    override fun authOauthUnknown(code: String): String = "Microsoft returned an unrecognised error: " + code
    override val authXstsBanned: String =
        "This Microsoft account is banned (by Xbox); use another account or appeal the ban."
    override val authXstsNoXbox: String =
        "This Microsoft account has no Xbox account yet. Sign in once at xbox.com to create the profile, " +
            "then come back."
    override val authXstsRegion: String =
        "Xbox Live is not available in your country or region, so this account cannot sign in to Minecraft."
    override val authXstsChild: String =
        "A child account needs a parent's consent. Use the parent account at account.microsoft.com/family " +
            "to add it to the family group."
    override fun authXstsUnknown(xerr: Long): String = "Xbox authentication failed (error code " + xerr + ")."
    override val authMcSuspended: String =
        "This account is banned by Minecraft; switching accounts will not help, you have to appeal."
    override val authMc401: String =
        "Minecraft does not accept this Xbox credential; try signing in again."
    override val authMc403: String =
        "Mojang thinks the source IP of this request is suspicious (common behind a proxy); try another network."
    override val authMc429: String = "Too many requests; wait a minute and try again."
    override val authMc503: String =
        "Mojang's login service is temporarily unavailable; try again in a moment."
    override fun authMcFailed(status: Int): String = "Minecraft login failed (HTTP " + status + ")."
    override fun authDeviceCodeTimeout(seconds: Int): String =
        "Waited " + seconds + " seconds without the short code being entered; start the sign-in again."
    override fun authTokenHttpError(status: Int): String =
        "Microsoft returned HTTP " + status + " while exchanging the token."
    override val authNotOwned: String =
        "This Microsoft account does not own Minecraft. Either it was never bought (an expired Xbox Game Pass " +
            "counts as not owned), or the game was bought on another Microsoft account."
    override fun authNetwork(reason: String): String =
        "Cannot reach Microsoft's servers (" + reason + "); check the network or proxy."
    override val authCancelled: String = "Microsoft sign-in cancelled"
    override fun authServerHttpError(status: Int, head: String): String =
        "Microsoft's server returned HTTP " + status + " (" + head + ")."
    override val authStageStore: String = "Saving account"
    override fun authStoreFailed(detail: String): String =
        "Signed in, but the account could not be saved: " + detail
    override val authStoreFailedHint: String =
        "Check that the game folder is writable and that the disk is not full; free some space and sign in again."
    override fun accountOfflineLabel(name: String): String = "Offline (" + name + ")"

    override fun accountYggdrasilLabel(name: String): String = "External · " + name

    override fun accountMicrosoftLabel(name: String): String = "Official · " + name

    override val yggStageConfirmServer: String = "Confirming the auth server"

    override val yggStageLogin: String = "Signing in"

    override fun yggStageLoginTo(serverName: String): String = "Signing in to " + serverName

    override val yggStageLoginDone: String = "Signed in"

    override val yggStageMounted: String = "External sign-in is attached"

    override val yggErrNotYggdrasil: String = "This record is not an external sign-in account."

    override val yggErrNoServer: String =
        "This external sign-in record has no server address; sign in again."

    override fun yggErrNoArgs(root: String): String =
        "Could not build the authlib-injector launch arguments; check the server address: " + root

    override val yggErrNeedUsername: String = "Enter a username (or email); it cannot be empty."

    override val yggErrNeedPassword: String = "Enter a password; it cannot be empty."

    override val yggEmptyTokenLogin: String = "Signed in, but the server returned no accessToken."

    override val yggEmptyTokenRefresh: String = "Renewed, but the server returned no accessToken."

    override val yggEmptyTokenDefault: String = "The server returned no accessToken."

    override val yggErrNoRefreshToken: String = "There is no token to renew; sign in again."

    override val yggErrTokenExpired: String =
        "The sign-in has expired (the server no longer accepts this token); enter the password " +
            "again under Settings → Accounts → External."

    override fun yggErrNetwork(detail: String): String =
        "Cannot reach the auth server (" + detail + "); check the network or proxy."

    override val yggCancelled: String = "The external sign-in request was cancelled"

    override fun yggErrNotJson(head: String): String =
        "The auth server response is not JSON (first 120 characters: " + head + ")."

    override val yggErrNoProfile: String =
        "Signed in, but this account has no game profile on the server. " +
            "Create one on the server's website first."

    override val yggErrNeedAddress: String =
        "Enter the auth server address, for example https://littleskin.cn/api/yggdrasil"

    override val yggErrNeedScheme: String = "The address must start with http:// or https://."

    override fun yggErrNoHost(host: String): String =
        "The address has no recognisable domain (" + host + ")."

    override val yggActionMetadata: String = "read the auth server info"

    override val yggActionRefresh: String = "renew the sign-in"

    override val yggActionValidate: String = "check the sign-in"

    override val yggActionInvalidate: String = "revoke the sign-in"

    override fun yggServerDetail(detail: String): String =
        if (detail.isBlank()) "" else " (server said: " + detail + ")"

    override fun yggLoginRejected(detail: String): String =
        "The server rejected this request (400)" + yggServerDetail(detail) +
            ". Usually the username has characters it does not allow."

    override fun yggLoginAuth(detail: String): String =
        "Wrong username or password" + yggServerDetail(detail) +
            ". Some servers want the email address rather than the game name."

    override val yggLoginNoService: String =
        "There is no auth service at this address (404). Check whether the address is missing /api/yggdrasil."

    override val yggLoginTooFast: String = "Too many requests; wait a minute and try again."

    override fun yggLoginServerError(status: Int): String =
        "The auth server itself failed (" + status + "); try again later."

    override fun yggLoginOther(status: Int, detail: String): String =
        "Sign-in failed (" + status + ")" + yggServerDetail(detail) + "."

    override fun yggStatusAuth(action: String, status: Int, detail: String): String =
        "Could not " + action + ": the server does not accept this token (" + status + ")" +
            yggServerDetail(detail) + ". It may have expired or been revoked; go back and sign in again."

    override fun yggStatusNoService(action: String): String =
        "Could not " + action + ": there is no such endpoint at this address (404); " +
            "check the auth server address."

    override fun yggStatusTooFast(action: String): String =
        "Could not " + action + ": too many requests; wait a minute and try again."

    override fun yggStatusServerError(action: String, status: Int): String =
        "Could not " + action + ": the auth server itself failed (" + status + ")."

    override fun yggStatusOther(action: String, status: Int, detail: String): String =
        "Could not " + action + " (" + status + ")" + yggServerDetail(detail) + "."


    override val firstRunIdGap: String =
        "This build has no built-in application ID; fill one in under Settings → Account."
    override val firstRunTitleNotOwned: String = "This account cannot use the full edition"
    override val firstRunTitleNeedSignIn: String = "Sign in with an official account first"
    override fun firstRunTitleWelcome(preview: Boolean): String =
        "Welcome to " + if (preview) Brand.PREVIEW_NAME_EN else Brand.NAME_EN
    override val firstRunBodyNotOwned: String =
        "This Microsoft account has no Minecraft ownership record. Either the game was never bought " +
            "(an expired Xbox Game Pass counts as not bought), or it was bought on a different " +
            "Microsoft account. Sign in with an account that owns the game, or sign out and use " +
            "another identity."
    override fun firstRunBodyNeedSignIn(gap: String): String =
        "The full edition requires an official account to play. Verification happens once: at " +
            "sign-in the launcher asks Microsoft whether this account really owns Minecraft, and " +
            "after that it is remembered — you will not be asked again. Click \"Sign in\" below " +
            "and sign in with a Microsoft account." + gap
    override fun firstRunBodyFormalPreview(gap: String): String =
        "This edition requires an official account to play. Verification happens once and you " +
            "will not be asked again." + gap
    override val firstRunBodyShell: String =
        "This is the open-source shell of the preview edition and comes with nothing: no download " +
            "or search service address, so version lists, loaders, mod search and modpacks all " +
            "need an address before they can be fetched. First go to Settings → Downloads → Service " +
            "address and fill in a mirror root (starting with http:// or https://, laid out like " +
            "BMCLAPI); it takes effect immediately and stays. Until then the interface still works " +
            "and existing instances can still be edited — the downloads page and mod search being " +
            "empty is not a fault."
    override val firstRunBodyPreview: String =
        "The preview edition is the open-source one: the source is fully public and anyone can " +
            "build and ship their own copy. Whether it carries download and search service " +
            "addresses, and whether it has a built-in Microsoft application ID, is up to whoever " +
            "built it. This particular build does carry service addresses, so downloads, loaders " +
            "and mod search all work; to use an official account you still need to apply for an " +
            "application ID yourself (free, about three minutes) and put it in the first card " +
            "under Settings → Account, and it stays from then on. Without an ID you can still " +
            "play offline — only the official-account path is closed."
    override val firstRunPrimaryStart: String = "Start"
    override val firstRunPrimarySignIn: String = "Sign in"
    override val firstRunPrimaryOk: String = "Got it"
    override val firstRunSecondaryLater: String = "Fill it in later"

    override val launchRuleMainClass: String =
        "Main class not found: the classpath is incomplete, or the game's jar/library files are missing."
    override val launchRuleJavaTooOld: String =
        "Java is too old: the game was compiled with a newer version; switch to a matching Java."
    override val launchRuleOutOfMemory: String =
        "Out of memory: raise the maximum memory in the instance settings."
    override val launchRuleModConflict: String =
        "Mod conflict or missing dependency: the log names the mod ID and the dependency it lacks. " +
            "Install the missing dependency, or disable the mod you installed most recently and start again. " +
            "The full list is in crash-reports/."
    override val launchRuleBrokenMod: String =
        "Broken mod file: a jar in the mods folder is incomplete or is not a valid jar at all " +
            "(usually an interrupted download). Delete it and start again."
    override val launchRuleLoaderLibraries: String =
        "The loader could not start: Forge/NeoForge library files may be incomplete."
    override val launchRuleNatives: String =
        "Missing native libraries: natives were not extracted into -Djava.library.path, or the bitness does not match."
    override val launchRuleJavaModules: String =
        "Java version mismatch: the module-open arguments the game needs did not take effect."
    override val launchRuleCredentials: String =
        "Invalid sign-in credentials: offline launch needs a 32-digit hex UUID and a non-empty accessToken " +
            "(offline, this 401 stack usually does not stop the game from starting)."
    override val launchRuleGraphicsDriver: String =
        "Graphics driver problem: the driver is too old, or a remote-desktop session does not support OpenGL."
    override fun launchExitedAfterMenu(code: Int): String =
        "The game exited after reaching the main menu (exit code " + code + "): usually a manual stop or a normal " +
            "shutdown; the log shows no sign of a crash."
    override fun launchExitedUnknown(code: Int): String =
        "The game ended with exit code " + code + ", and the log matched no known cause."

    override val crashDescRenderingScreen: String =
        "It crashed while rendering a screen: turn shaders off first, and disable the screen-related mods " +
            "you installed recently (item managers, minimaps), then try again."
    override val crashDescRenderingLevel: String =
        "It crashed while rendering the world: most likely shaders, a shader pack or the graphics driver; " +
            "turn shaders off first and try again."
    override val crashDescRenderingEntity: String =
        "It crashed while rendering an entity: the mod that entity comes from is the prime suspect; " +
            "disable its model/skin related mods first."
    override val crashDescRenderingParticle: String =
        "It crashed while rendering particles: particle-related mods or shaders are the prime suspect."
    override val crashDescTickingBlockEntity: String =
        "A block entity threw while updating every tick: the mod owning the first non-vanilla class in the " +
            "stack is the prime suspect."
    override val crashDescTickingConnection: String =
        "It threw while handling a network packet: usually a multiplayer-related mod, or a problem on the " +
            "server side."
    override val crashDescEntityNbt: String =
        "It crashed while reading entity save data: this entity most likely comes from a mod that was removed " +
            "or downgraded; install that mod back, or delete the entity and enter again."
    override val crashDescServerTick: String =
        "The server main loop threw: look at the first non-vanilla class in the stack; usually that mod or " +
            "its config."
    override val crashDescInitializing: String =
        "It crashed during game initialisation: first check the Java major version and whether prerequisites " +
            "are all installed."
    override val crashAdviceFallback: String =
        "The report does not state a direct cause. Before posting it somewhere, try one thing: " +
            "disable the mod you installed most recently."

    override fun serverListReadFailed(file: String, reason: String): String =
        "Could not read " + file + ": " + reason
    override val serverListReadFailedHint: String =
        "Make sure the file is not locked by antivirus software. Not being able to read it does not affect " +
            "playing; you just cannot see the list here."
    override fun serverListNotReadable(file: String): String =
        file + " is not a servers.dat that can be read."
    override val serverListNotReadableHint: String =
        "Another tool may have damaged the file. Delete it and the game will generate a fresh empty one next " +
            "time it starts."
    override fun serverListGameDirMissing(dir: String): String =
        "Game directory is missing: " + dir
    override val serverListGameDirMissingHint: String =
        "Pick a game directory in the settings first, then come back to edit the multiplayer list."
    override fun serverListBackupFailed(file: String, reason: String): String =
        "Could not back up " + file + ": " + reason
    override val serverListBackupFailedHint: String =
        "Without a backup it is not safe to touch the original file — if the write goes wrong your whole " +
            "list is gone. Make sure the directory is writable and try again."
    override fun serverListBackupMissing(file: String): String =
        "After backing up " + file + " the backup file could not be found."
    override val serverListBackupMissingHint: String =
        "Another program may have changed the directory. Try again; if it still fails, copy servers.dat by hand first."
    override fun serverListWriteFailed(file: String, reason: String): String =
        "Could not write " + file + ": " + reason
    override fun serverListWriteFailedHint(backup: String): String =
        "The original file has been backed up as " + backup + ". Make sure the directory is writable " +
            "(storage permission, free space) and try again."
    override val firstRunSecondarySkip: String = "Just look around"
    override val a11ySearch: String = "Search (Ctrl+F)"
    override val a11yLabelCollapse: String = "Hide top-level labels, icons only"
    override val a11yLabelExpand: String = "Show top-level labels"
    override val a11yLockLocked: String = "Locked, activate to unlock (unlock first to delete or change settings)"
    override val a11yLockUnlocked: String = "Unlocked, activate to lock"
    override val a11yPinPinned: String = "Pinned, activate to unpin"
    override val a11yPinUnpinned: String = "Not pinned, activate to pin and move to the front"
    override fun a11yRefresh(name: String): String = "Refresh " + name
    override fun a11yRunningGames(count: Int): String =
        count.toString() + (if (count == 1) " game is running, activate to view" else " games are running, activate to view")
    override fun a11yRunningTasks(count: Int): String =
        count.toString() + (if (count == 1) " task is running, activate to view" else " tasks are running, activate to view")
    override val a11yBrandCollapse: String = "Hide the name, keep the logo"
    override val a11yBrandExpand: String = "Show the launcher name"
    override val a11yVersionCollapse: String = "Hide the version"
    override val a11yVersionExpand: String = "Show the version"
    override fun a11yIdentity(text: String, detail: String): String {
        val base = if (detail.isBlank()) text else text + ", " + detail
        return base + ", activate to open account settings"
    }
    override fun a11yNotice(title: String, body: String): String =
        if (body.isBlank()) title else title + ". " + body
    override fun a11yProgress(label: String): String = label + ", in progress"

    override fun modrinthSourceSearchParseFailed(reason: String): String =
        "Failed to parse the Modrinth search result: " + reason
    override fun modrinthSourceVersionsParseFailed(reason: String): String =
        "Failed to parse the Modrinth version list: " + reason
    override fun modrinthSourceProjectsParseFailed(reason: String): String =
        "Failed to parse the Modrinth project list: " + reason
    override val modrinthSourceBadResponse: String = "unexpected response format"
    override val modrinthSourceNoSlug: String = "No mod id given, cannot look up versions"
    override val modrinthSourceNoEndpoint: String = "No service address configured, cannot query Modrinth"
    override val modrinthSourceNoNetwork: String = "No network"
    override val modrinthSourceNetworkHint: String = "Check the network and download source settings, then retry"

    override val modInstallModsDirFailed: String = "Cannot create the mods directory"
    override val modInstallModsDirHint: String = "Check that the game directory is writable, then retry"
    override val modInstallModsDirHintShort: String = "Check that the game directory is writable"
    override fun modInstallModsDirUncreatable(dir: String): String =
        "Cannot create the mods directory: " + dir
    override val modInstallNoFileName: String = "The file has no name, cannot decide what to save it as"
    override val modInstallNotJar: String = "Not a .jar file; the mods directory only takes jars"
    override fun modInstallDownloading(position: Int, count: Int, name: String): String =
        "File " + position + "/" + count + ": " + name
    override val modInstallDownloadFailed: String = "Download failed"
    override fun modInstallDownloadMissing(path: String): String =
        "The download reported success, but the file is missing: " + path
    override fun modInstallPlacing(name: String): String = "Placing into the mods directory: " + name
    override val modStageDownload: String = "Downloading mods"
    override val modStageVerify: String = "Verifying files"
    override val modStagePlace: String = "Placing into mods"

    override fun modpackVerifyHalfDone(have: String, want: String): String =
        "Only partly downloaded (" + have + " / " + want + "), not in place yet"
    override val modpackVerifyMissing: String = "File is missing"
    override fun modpackVerifySizeMismatch(expect: String, actual: String): String =
        "Size mismatch (expected " + expect + ", actual " + actual + ")"
    override val modpackVerifyUnreadable: String = "Cannot read this file"
    override fun modpackVerifySha1Mismatch(expect: String, actual: String): String =
        "Content differs from the manifest (sha1 mismatch: expected " + expect + ", actual " + actual + ")"
    override fun modpackVerifyHead(count: Int): String =
        count.toString() + (if (count == 1) " file in the pack does not match:" else " files in the pack do not match:")
    override val modpackVerifyListSeparator: String = ", "
    override fun modpackVerifyEntry(name: String, reason: String): String = name + " (" + reason + ")"
    override fun modpackVerifyRest(count: Int): String = "and " + count + " more"
    override val modpackVerifyPartialTail: String = ". Repairing these files resumes from the unfinished part."
    override val modpackVerifySizeUnknown: String = "size unknown"
    override val modpackVerifyBytesUnknown: String = "unknown"


    // ---- 启停/改名/删除的共用句子（第八十二批）----
    override fun fileOpsMissing(path: String): String = "That file is gone: " + path

    override val fileOpsMissingHint: String = "Refresh the list; another program may have moved it."

    override val fileOpsFolderNotSupported: String =
        "A pack stored as a folder cannot be turned off (the game still sees the folder after a rename)."

    override fun fileOpsFolderNotSupportedHint(dirName: String): String =
        "Move the whole folder out of " + dirName + "/ or zip it up first."

    override fun fileOpsTargetExists(target: String): String =
        "A file named " + target + " already exists. Nothing was overwritten; deal with it and try again."

    override fun fileOpsTargetExistsHint(target: String): String =
        "Rename or delete " + target + ", then click again."

    override fun fileOpsRenameFailed(from: String, to: String): String =
        "Rename failed: " + from + " -> " + to

    override fun fileOpsDeleteFailed(path: String): String = "Could not delete: " + path

    override val fileOpsBusyHint: String = "The game may still hold the file. Close it and try again."

    // ---- 已装组件清单（第八十二批）----
    override val componentKindMod: String = "Mod"

    override val componentKindResourcePack: String = "Resource pack"

    override val componentKindShader: String = "Shader"

    override val componentKindDatapack: String = "Data pack"

    override fun componentVersionLine(version: String): String = "version " + version

    override val componentDisabledNote: String = "disabled (will not load)"

    override val componentFolder: String = "folder"

    override fun componentNoParentDir(path: String): String = "Cannot work out the parent folder of " + path

    override val componentNoParentDirHint: String = "Refresh the list and try again."

    // ---- 服务端备份（第八十二批）----
    override fun serverBackupDirMissing(dir: String): String = "No such server folder: " + dir

    override val serverBackupDirMissingHint: String =
        "It may have been moved or deleted. Go back to the list, refresh, and confirm it is still there."

    override fun serverBackupEmptyDir(dir: String): String = "There is not a single file in this server folder: " + dir

    override val serverBackupEmptyDirHint: String =
        "An empty folder cannot be backed up. Install the server first, or check that the folder is right."

    override fun serverBackupTooManyFiles(count: Int, max: Int): String =
        "This folder holds more than " + count + " files, over the per-backup limit of " + max + "."

    override val serverBackupTooManyFilesHint: String =
        "Clear what you do not need out of logs/ and crash-reports/, then back up again."

    override fun serverBackupMkdirFailed(reason: String): String = "Could not create the backup folder: " + reason

    override val serverBackupMkdirFailedHint: String =
        "Check whether that path is writable, or pick a different server folder."

    override fun serverBackupWriteFailed(reason: String): String = "Could not write the backup: " + reason

    override val serverBackupWriteFailedHint: String =
        "The disk may be full, or another program is holding the backup folder. Stop the server first if it is running."

    override fun serverBackupTempFailed(path: String): String = "Could not create the backup file: " + path

    override fun serverBackupSummary(files: Int, sizeMb: String, removed: Int, name: String): String {
        val tail = if (removed == 0) "" else ", removed " + removed + " old backup" + (if (removed == 1) "" else "s")
        val count = files.toString() + " file" + (if (files == 1) "" else "s")
        return "Backed up " + count + " (" + sizeMb + " MB)" + tail + " -> " + name
    }

    // ---- authlib-injector 下载与挂载（第八十二批）----
    override fun authlibNotJson(head: String): String =
        "The authlib-injector build info is not JSON (first 120 characters: " + head + ")."

    override val authlibNoDownloadUrl: String = "The authlib-injector build info has no download_url."

    override fun authlibFetchFailed(reason: String): String =
        "Could not fetch the authlib-injector build info (neither the official source nor the BMCLAPI mirror answered): " + reason

    override val authlibAlreadyThere: String = "authlib-injector is already in place"

    override val authlibCheckingVersion: String = "Looking up the authlib-injector version"

    override fun authlibVersionThere(version: String): String = "authlib-injector " + version + " is already in place"

    override fun authlibDownloading(version: String): String =
        "Downloading authlib-injector" + (if (version.isBlank()) "" else " " + version)

    override fun authlibDownloadPercent(percent: Int): String = "Downloading authlib-injector (" + percent + "%)"

    override val authlibReady: String = "authlib-injector is ready"

    override fun authlibOldDeleteFailed(path: String): String =
        "The old authlib-injector cannot be deleted (another process may still hold it): " + path

    override fun authlibMkdirFailed(path: String): String = "Could not create the folder: " + path

    override fun authlibDownloadFailed(reason: String): String = "Downloading authlib-injector failed: " + reason

    override val authlibVerifyFailed: String =
        "authlib-injector finished downloading but the checksum does not match (something in the network may have altered it). Deleted it, will retry once."

    override val authlibFetchCancelled: String = "Cancelled while fetching the build info"

    override val authlibUnknownReason: String = "unknown reason"

    // ---- Modrinth 解析失败原因（第八十二批）----
    override val modrinthSearchEmpty: String = "The search response is empty"

    override val modrinthSearchNotJson: String =
        "The search response is not valid JSON (the API may have changed, or a blocked-page notice came back)"

    override val modrinthSearchNoHits: String = "The search response has no hits field"

    override val modrinthVersionsEmpty: String = "The version list is empty"

    override val modrinthVersionsNotJson: String = "The version list is not valid JSON"

    override val modrinthLookupEmpty: String = "The lookup response is empty"

    override val modrinthLookupNotJson: String = "The lookup response is not valid JSON"

    override val modrinthProjectsEmpty: String = "The project list is empty"

    override val modrinthProjectsNotJson: String = "The project list is not valid JSON"

    override fun downloadCountLabel(value: Long): String = when {
        value >= 1_000_000L -> trimCount(value / 100_000L / 10.0) + "M"
        value >= 1_000L -> trimCount(value / 100L / 10.0) + "K"
        else -> value.toString()
    }

    override fun loaderQueryingVersions(): String = "Looking up available loader versions..."

    override fun loaderFetchingProfile(brand: String, version: String): String =
        "Fetching the " + brand + " " + version + " profile json..."

    override fun loaderWritingJson(versionId: String): String = "Writing version json: " + versionId

    override fun loaderLibrariesDetail(brand: String, count: Int): String =
        "Downloading " + count + " " + brand + " " + libraries(count)

    override fun loaderLibrariesDetailFilled(brand: String, count: Int, filled: Int): String =
        "Downloading " + count + " " + brand + " " + libraries(count) +
            " (filled in sha1/size for " + filled + ")"

    override fun loaderLibraryProgress(version: String, done: Int, total: Int): String =
        version + " libraries " + done + "/" + total

    override fun loaderLibrariesFailed(brand: String, count: Int): String =
        count.toString() + " " + brand + " " + libraries(count) + " failed to download: "

    override fun loaderNoVersionForGame(brand: String, gameVersion: String): String =
        brand + " metadata has no loader version for " + gameVersion

    // ---- Theme names and notes (batch 85) ----

    override val themeAuto: String = "Follow system"
    override val themeNatural: String = "Natural"
    override val themePerry: String = "Perry"
    override val themeMoss: String = "Tundra"
    override val themeGlacier: String = "Glacier"

    override fun themeNoteAuto(effective: String): String = "Currently using " + effective

    override val themeNoteNatural: String = "Deep-teal base, clay cards, duck orange; gentle at night"
    override val themeNotePerry: String = "Off-white base, teal-green blocks, bright orange; crisp, high contrast"
    override val themeNoteMoss: String = "Ink-green base, moss cards, sprout yellow-green; green without shouting"
    override val themeNoteGlacier: String = "Mist-white base, ice-blue blocks, brick red; bright and clean"

    // ---- CurseForge fingerprint lookup (batch 85) ----

    override val curseNoKey: String = "No CurseForge API key is set, so file ownership cannot be resolved."

    override fun curseUnreachable(reason: String): String = "Could not reach CurseForge: " + reason

    override val curseReasonMissing: String = "Could not reach CurseForge"

    override val curseKeyTooShort: String = "That key is too short; CurseForge keys are usually several dozen characters."

    override val curseKeyHasSpace: String = "A key cannot contain spaces or line breaks; an extra chunk came along with the copy."

    override val curseCancelled: String = "The CurseForge lookup was cancelled"

    override val curseForbidden: String =
        "CurseForge rejected this API key (403). Check it under Settings -> Downloads, " +
            "or generate a new one in the CurseForge developer dashboard."

    override val curseRateLimited: String = "CurseForge is rate limiting (429); export again in a moment."

    override fun curseServerError(status: Int): String =
        "CurseForge itself returned an error (" + status + "); try again shortly."

    override fun curseBadResponse(status: Int, detail: String): String =
        "CurseForge called this lookup a problem (" + status + "): " + detail

    // ---- News feed (batch 85) ----

    override val newsNoServiceAddress: String = "No service address is set, so news cannot be fetched"

    override val newsGoneMessage: String = "The news address is gone (404)"

    override val newsGoneHint: String = "Upstream may have changed its API. Nothing else is affected; check back later."

    override fun newsBlockedMessage(status: Int): String = "The content site turned the request away (" + status + ")"

    override val newsRetryHint: String = "Try again in a moment."

    override fun newsServerErrorMessage(status: Int): String = "The content site itself errored (" + status + ")"

    override val newsNotOurFaultHint: String = "This one is on their side; try again in a moment."

    override fun newsUnexpectedStatusMessage(status: Int): String = "The content site returned " + status

    override val newsIgnoreHint: String =
        "Try again in a moment; if it keeps happening, skip the news. It does not block launching the game."

    // ---- 陶瓦发行版检查（第八十八批）----

    override val terracottaReleaseNotJson: String =
        "GitHub did not return a JSON object; something in between may have rewritten it."

    override val terracottaReleaseNoTagName: String = "GitHub's response has no tag_name."

    override fun terracottaReleaseBadTag(tag: String): String =
        "Cannot read a version out of the tag GitHub gave: " + tag

    override fun terracottaReleaseNoWindowsAsset(tag: String): String =
        "Release " + tag + " has no windows-x86_64 package; it may only have shipped some platforms this time."

    override val terracottaReleaseNoGitHub: String =
        "This build has no GitHub address configured, so the online check is skipped."

    override val terracottaReleaseCheckCancelled: String = "Checking the Terracotta version was cancelled"

    override fun terracottaReleaseRateLimited(status: Int): String =
        "GitHub is rate limiting this IP (" + status + "); try again in a while."

    override val terracottaReleasePageGone: String = "Cannot find Terracotta's release page on GitHub (404)."

    override fun terracottaReleaseUnexpectedStatus(status: Int): String = "GitHub returned " + status + "."

    // ---- 模组更新检查（第八十八批）----

    override fun modUpdateReadFailed(fileName: String): String =
        "Cannot read " + fileName + ": the file is missing or cannot be opened"

    override fun modUpdateReadFailedReason(fileName: String, reason: String): String =
        "Cannot read " + fileName + ": " + reason

    override fun modUpdateReadingFiles(count: Int): String =
        "Reading " + count + " " + (if (count == 1) "file" else "files")

    override fun modUpdateLookingUp(count: Int): String =
        "Looking up " + count + " " + (if (count == 1) "file" else "files") + " on Modrinth"

    override fun modUpdateLookupParseFailed(reason: String): String =
        "Could not parse the lookup response: " + reason

    override val modUpdateUnknownReason: String = "the response format is wrong"

    override fun modUpdateQueryingLatest(count: Int): String =
        "Checking the latest version of " + count + " " + (if (count == 1) "mod" else "mods")

    // ---- 账号文件（第八十八批）----

    override val accountFieldRefreshToken: String = "refresh token"

    override fun accountFileFormatNewer(found: Int, supported: Int): String =
        "This account file's format version is " + found + ", newer than the " + supported + " this program knows."

    override val accountFileFormatNewerHint: String =
        "It was written by a newer version. Writing with this program would drop those new fields, so it is read-only. " +
            "Signing in with it is fine; to change the account, use the version that wrote it."

    override fun accountMissingField(field: String): String =
        "This account has no " + field + ", so it cannot be saved."

    override val accountMissingFieldHint: String =
        "Signing in again fills it in; if that keeps happening, remove this entry on the Account page and sign in again."

    // ---- 模组冲突检查（第九十批）----

    override fun modConflictReadFiles(count: Int): String = "Reading " + count + " files"

    override fun modConflictLookupFiles(count: Int): String = "Looking up " + count + " files on Modrinth"

    override fun modConflictParseFailed(reason: String): String = "Could not read the lookup result: " + reason

    override val modConflictBadResponse: String = "unexpected response format"

    override fun modConflictQueryProjects(count: Int): String = "Looking up " + count + " project names"

    // ---- 下载源测速（第九十批）----

    override val sourceProbeCancelled: String = "Speed test cancelled"

    override fun sourceProbeFailed(reason: String): String = "Test failed: " + reason

    override val sourceProbeUnknownReason: String = "unknown reason"

    override val sourceProbeNoData: String = "Connected but received no data"

    override fun sourceProbeReading(bytes: String, millis: String, speed: String): String =
        bytes + " in " + millis + " (about " + speed + "/s)"

    override fun sourceProbeMillis(millis: Long): String = millis.toString() + " ms"

    override fun sourceProbeSeconds(seconds: String): String = seconds + " s"

    // ---- 新闻列表解析（第九十批）----

    override val newsFeedNotJson: String =
        "The news endpoint did not return the expected format, so nothing could be read this time."

    override val newsFeedNoEntries: String =
        "The news endpoint has no entries section, so nothing could be read this time."

    override fun newsFeedSkipped(count: Int): String =
        "Skipped " + count + " news items with no title or an unexpected structure."

    override fun newsFeedTruncated(total: Int, shown: Int): String =
        "There are " + total + " news items in total; only the latest " + shown + " are shown here."

    // ---- 模组安装流程（第八十九批）----

    override val modInstallStagePick: String = "Picking a version"

    override fun modInstallNoMatchingVersion(slug: String, target: String): String =
        "No " + slug + " version on Modrinth fits " + target

    override val modInstallNoMatchingHint: String = "Try another game version or loader"

    override fun modInstallNoUsableFile(slug: String, count: Int): String =
        "None of the " + count + " files of " + slug + " can be used"

    override val modInstallNoUsableHint: String =
        "This mod may only have development builds; try another source or download it manually"

    override val modInstallAnyGameVersion: String = "any game version"

    // ---- 服务器白名单与管理员（第八十九批）----

    override fun serverPlayerDirUncreatable(path: String): String =
        "Cannot create the directory: " + path

    override fun serverPlayerWriteCancelled(name: String): String =
        "Writing " + name + " was cancelled"

    override val serverPlayerNameEmpty: String = "The name cannot be empty"

    override val serverPlayerNameTooLong: String = "A Minecraft name is at most 16 characters"

    override val serverPlayerNameBadChars: String =
        "A Minecraft name may only use letters, digits and underscores"

    override val serverPlayerLookupCancelled: String = "Looking up the Mojang profile was cancelled"

    override fun serverPlayerLookupStatus(status: Int): String =
        "The Mojang profile API returned " + status

    // ---- 检查更新（第八十九批）----

    override val updateStage: String = "Checking for updates"

    override val updateNoServiceAddress: String = "No service address is set, so updates cannot be checked"

    override val updateRepoGoneMessage: String = "There is no release page for this repository on GitHub (404)"

    override val updateRepoGoneHint: String =
        "Check the service address in the settings; a self-built version with a changed repository address does this."

    override fun updateRateLimitedMessage(status: Int): String =
        "GitHub is rate limiting this IP (" + status + ")"

    override val updateRateLimitedHint: String =
        "Try again later. GitHub has an hourly limit per IP; a temporary proxy also gets around it."

    override fun updateUnexpectedMessage(status: Int): String = "GitHub returned " + status

    override val updateUnexpectedHint: String =
        "Try again later; if it keeps happening, check the release page yourself for a new version."

    // ---- 启动前的提示（第九十一批）----

    override fun launchVersionFileMissing(path: String): String = "Version file not found: " + path

    override fun launchDegradeToServerArg(versionId: String): String =
        "The version file for " + versionId + " has no --quickPlayMultiplayer, so --server/--port is used instead."

    override fun launchNoQuickPlayWorld(versionId: String): String =
        "This version (" + versionId + ") has no --quickPlaySingleplayer, so the game stops at the main menu; " +
            "jumping straight into a world needs 1.20 or newer."

    override val launchWorldOverServer: String =
        "Both a world and a server were picked; only the world is used this time — the game cannot do both."

    // ---- 上次玩那一行（第九十一批）----

    override val lastPlayedNever: String = "Never launched"

    override val lastPlayedJustNow: String = "Just played"

    override fun lastPlayedMinutes(minutes: Long): String = minutes.toString() + " min ago"

    override fun lastPlayedHours(hours: Long): String = hours.toString() + " h ago"

    override fun lastPlayedToday(clock: String): String = "Today " + clock

    override fun lastPlayedYesterday(clock: String): String = "Yesterday " + clock

    // ---- 清理游戏垃圾（第九十一批）----

    override val junkStage: String = "Cleaning up junk"

    override val junkLabelLogs: String = "Game logs"

    override val junkLabelCrashReports: String = "Crash reports"

    override val junkLabelMixinOut: String = "Mixin output"

    override fun junkAllFailed(failed: Int): String =
        "Not a single file could be deleted; " + failed + " are in use."

    override val junkAllFailedHint: String = "Close the game first, then clean again."

    // ---- 搬游戏目录（第九十一批）----

    override fun gameRootCopyNotDirectory(path: String): String = path + " is not a directory"

    override val gameRootCopySamePath: String = "Source and target are the same directory"

    override val gameRootCopyTargetInside: String = "The target cannot be inside the source directory"

    override fun gameRootCopyTooDeep(path: String, maxDepth: Int): String =
        path + ": more than " + maxDepth + " levels deep, skipped"

    override fun gameRootCopyCannotCreateDir(path: String): String = path + ": cannot create the directory"

    override fun gameRootCopyFailed(path: String, reason: String): String = path + ": " + reason

    override fun gameRootCopyCancelled(path: String): String = path + ": copy cancelled"

    // ---- 安装器子进程（第九十二批）----

    override val installerNoCommand: String = "No command to run"

    override val installerStartCancelled: String = "Starting the installer was cancelled"

    override fun installerCannotCreateLog(path: String): String = "Cannot create the installer log: " + path

    override fun installerTimeout(duration: String, path: String): String =
        "The installer did not finish within " + duration + " and was stopped; the log is at " + path

    override fun installerTimeoutMinutes(minutes: Long): String = " " + minutes + " min"

    override fun installerTimeoutSeconds(seconds: Long): String = " " + seconds + " s"

    // ---- 整合包配置层内容（第九十二批）----

    override val modpackContentEmpty: String = "No files at all"

    override fun modpackContentDirWithJars(name: String, files: Int, jars: Int): String =
        name + " " + files + " files (" + jars + " jars)"

    override fun modpackContentDir(name: String, files: Int): String = name + " " + files + " files"

    override fun modpackContentMoreDirs(count: Int): String = " · …and " + count + " more directories"

    // ---- 认出来装不了的加载器（第九十二批）----

    override val loaderLiteLoaderTitle: String = "This instance uses LiteLoader"

    override val loaderLiteLoaderReason: String =
        "LiteLoader does not replace the main class; it stacks a tweakClass onto Forge's launch arguments. " +
            "This launcher has no install path for it, which is why the download page does not list it."

    override val loaderLiteLoaderAdvice: String =
        "To install LiteLoader, run its own installer into the game directory, then reopen the instance page " +
            "and hit \"rescan\"; this version will show up (it will not be treated as vanilla)."

    override val loaderLiteLoaderSideHint: String =
        "This instance uses LiteLoader, which this launcher cannot install; use LiteLoader's own installer."

    // ---- 资源包顺序（第九十三批）----

    override val packOrderStage: String = "Writing pack order"

    override fun packOrderCannotWrite(path: String): String =
        "Cannot write to " + path + ": the pack order was not saved."

    override val packOrderCannotWriteHint: String = "The game may still be running; quit it and try again."

    // ---- 复制版本目录（第九十三批）----

    override val instanceDupSourceIdEmpty: String = "The source version id cannot be empty."

    override val instanceDupTargetIdEmpty: String = "The target version id cannot be empty."

    override fun instanceDupSameName(id: String): String =
        "The source and target version must not have the same name: " + id

    override fun instanceDupSourceNotVersion(id: String, path: String): String =
        "The source directory is not a version directory (missing " + id + ".json): " + path

    override fun instanceDupTargetExists(path: String): String =
        "The target directory already exists and cannot be overwritten: " + path

    override fun instanceDupCannotCreateDir(path: String): String = "Cannot create the target directory: " + path

    // ---- 复制实例（第九十三批）----

    override val instanceCopyStage: String = "Copying instance"

    override fun instanceCopyMissingVersionJson(id: String): String =
        "This instance's version directory has no " + id + ".json, so it cannot be copied."

    override val instanceCopyMissingVersionJsonHint: String =
        "Refresh the list first; if the version file is really missing, the instance cannot start either, " +
            "so fix that before copying."

    override val instanceCopyFailed: String = "Cannot create the new directory."

    override val instanceCopyFailedHint: String =
        "Refresh the list to see whether a directory with the same name just appeared, then try again."
    // ---- 运行时清单（第九十四批）----

    override val runtimeIndexNotJson: String = "The runtime index is not a JSON object"

    override val runtimeManifestNotJson: String = "The runtime manifest is not a JSON object"

    override val runtimeManifestNoFiles: String = "The runtime manifest has no files field"

    override fun runtimePlanEmptyFiles(component: String): String =
        "The file list for " + component + " is empty; the manifest layout may have changed."

    override fun runtimeJavaMissing(path: String): String =
        "It downloaded, but no java executable was found at " + path

    // ---- 资源包扫描（第九十四批）----

    override fun packSkipNotZip(name: String): String =
        "Skipped " + name + ": neither a .zip nor a folder"

    override val packProblemNoShaders: String =
        "The zip has no shaders/ directory, so the game's Shaders page probably will not list it"

    override val packProblemNoMcmetaResourcePack: String =
        "The zip has no pack.mcmeta, so the game will not load this resource pack"

    override val packProblemNoMcmetaDatapack: String =
        "The zip has no pack.mcmeta, so the game will not load this data pack"

    // ---- CurseForge 指纹（第九十四批）----

    override fun fingerprintReadFailed(fileName: String, reason: String): String =
        "Could not read " + fileName + ": " + reason

    override val fingerprintFileMissing: String = "the file is missing or cannot be opened"

    override fun fingerprintFileTooLarge(fileName: String, length: Long): String =
        fileName + " is too large (" + length + " bytes) to fingerprint"

    // ---- 实例扫描（第九十四批）----

    override fun scanDirMissing(path: String): String = "Directory does not exist: " + path

    override fun scanNotGameDir(path: String): String =
        "Not a game directory (versions/, libraries/ or assets/ is missing): " + path

    override val scanNoVersionsDir: String = "There is no versions/ directory, and no usable version"

    override fun scanSkipNoJson(id: String): String = "Skipped " + id + ": " + id + ".json is missing"

    override fun scanSkipBadJson(id: String): String = "Skipped " + id + ": could not parse " + id + ".json"

    // ---- 安卓游戏目录来源（第九十四批）----

    override val gameSourceOurHome: String = "Platypus's own directory"

    override val gameSourceLegacyDotMinecraft: String = "Old location .minecraft"

    override val gameSourceLegacyMinecraft: String = "Old location minecraft"

    override val gameSourcePojav: String = "PojavLauncher's directory"

    override val gameSourceCustom: String = "Custom path"

    // ---- 写版本 json（第九十四批）----

    override val versionJsonStage: String = "Writing the version json"

    override val versionJsonEmptyId: String = "The version id is empty, so there is no directory to write to."

    override val versionJsonEmptyIdHint: String = "Check whether this entry in the version list is missing its id."

    override fun versionJsonWriteFailed(path: String, reason: String): String =
        "Could not write " + path + ": " + reason

    override val versionJsonWriteFailedHint: String =
        "Make sure this directory is still writable (storage permission, free space), then try again."

    // ---- 拉取与版本号（第九十四批）----

    override val installVersionIdEmpty: String = "The version id cannot be empty"

    override fun fetchAllFailed(count: Int, urls: String): String =
        "Fetching failed (tried " + count + " addresses): " + urls

    // ---- 服务端登记（第九十四批）----

    override val serverRepoStageSave: String = "Registering the server"

    override val serverEntryNoId: String = "This server has no id, so it cannot be registered."

    override val serverEntryNoIdHint: String =
        "The id is generated during installation; refresh the list, install it again, " +
            "or add the entry in servers.json by hand."

    override val serverEntryNoDir: String = "This server has no directory, so it cannot be registered."

    override val serverEntryNoDirHint: String =
        "Installing it again will fill it in; you can also set directory for that entry in servers.json by hand."

    // ---- 服务端配置写回（第九十五批）----

    override val serverPropertiesKeyEmpty: String = "The key cannot be empty"

    override fun serverPropertiesDirUncreatable(path: String): String =
        "Could not create the directory: " + path

    override fun serverPropertiesWriteCancelled(fileName: String): String =
        "Cancelled while writing " + fileName

    // ---- 搬共享模组（第九十五批）----

    override val instanceModsSameDir: String =
        "This instance's mods/ folder is the same directory as the shared mods/, so there is nothing to move."

    override fun instanceModsLegacyMissing(path: String): String =
        "There is no mods/ folder in the shared directory: " + path

    override fun instanceModsDirUncreatable(path: String): String =
        "Could not create this instance's mods directory: " + path

    override fun instanceModsCancelled(name: String): String = "Cancelled while moving mods: " + name

    // ---- 解压原生库（第九十五批）----

    override fun nativesDirUncreatable(path: String): String =
        "Could not create the natives directory: " + path

    override fun nativesJarMissing(path: String): String = "The natives jar is missing, skipped: " + path

    override fun nativesEntryOutside(name: String): String = "Skipped an entry outside the target directory: " + name

    override fun nativesExtractFailed(name: String, reason: String): String =
        "Extraction failed: " + name + " (" + reason + ")"

    // ---- 全局搜索的命中详情（第九十六批）----

    override val searchDetailGame: String = "Game "

    override val searchDetailLoader: String = " · Loader "

    override val searchDetailGroup: String = " · Group "

    override val searchDetailDisabled: String = " · Disabled"

    // ---- 局域网扫描的失败说法（第九十六批）----

    override val lanUnnamedWorld: String = "Unnamed world"

    override fun lanBindBusy(reason: String): String =
        "Port 4445 is taken (another launcher may be scanning the LAN). Close it and try again. " +
            "Original error: " + reason

    override fun lanMulticastUnavailable(reason: String): String =
        "Multicast is unavailable on this machine (a firewall usually blocks UDP 4445). " +
            "Original error: " + reason

    override fun lanListenFailed(reason: String): String = "Listening failed: " + reason

    // ---- 把实例目录合并回游戏根目录（第九十六批）----

    override fun instanceMigrationNotVersionDir(path: String): String =
        "This directory is not shaped like versions/<id>, so the game root cannot be derived: " + path

    override fun instanceMigrationDirUncreatable(path: String): String =
        "Could not create the directory: " + path

    override val instanceMigrationCannotCreateDir: String = "Could not create the directory"

    override val instanceMigrationCopyCancelled: String = "Copy cancelled"

    // ---- 下载源选项与版本类型徽标与截图清单（第九十七批）----

    override val downloadSourceAutoLabel: String = "Official source first"

    override val downloadSourceAutoNote: String =
        "Try the official source first and switch to a mirror only if it fails. On mainland " +
            "networks this usually waits for a timeout before switching — slower, but you always " +
            "get the official file."

    override val downloadSourceMirrorLabel: String = "Domestic mirror first"

    override val downloadSourceMirrorNote: String =
        "Try domestic mirrors such as BMCLAPI first and fall back to the official source only if " +
            "they fail. Noticeably faster on mainland networks; a broken mirror file is caught by " +
            "the sha1 check."

    override val versionTypeSnapshot: String = "Snapshot"

    override val versionTypeOldBeta: String = "Ancient beta"

    override val versionTypeOldAlpha: String = "Ancient alpha"

    override fun screenshotsDirUnreadable(reason: String): String =
        "Could not read the screenshots directory: " + reason

    override fun screenshotsTooMany(limit: Int): String =
        "There are more than " + limit + " screenshots, so only the newest ones are listed. " +
            "Check the file manager for the older ones."

    // ---- 模组扫描与版本解析与安装器进度与游戏目录（第九十八批）----

    override fun modScannerNotJar(fileName: String): String = "Skipped " + fileName + ": not a .jar"

    override val modScannerUnreadableMeta: String =
        "Could not read the mod metadata (the jar may be damaged, or it is not a mod)"

    override fun versionResolverParentMissing(parentId: String): String =
        "The json for parent version " + parentId + " is missing, continuing with an incomplete version"

    override fun versionResolverInheritedJar(parent: String): String =
        "This version has no client jar, using the one from parent version " + parent

    override fun versionResolverNoClientJar(versionId: String): String =
        "Client jar not found: versions/" + versionId + "/" + versionId + ".jar"

    override fun installerRunElapsed(lines: Int, seconds: Int): String =
        "Ran " + lines + " lines · " + seconds + " s elapsed"

    override fun installerRunElapsedWithLine(lines: Int, seconds: Int, line: String): String =
        installerRunElapsed(lines, seconds) + " · " + line

    override fun gameDirVersions(count: Int): String = "Exists, " + count + " entries under versions"

    override val gameDirAbsent: String = "Does not exist"

    // ---- 离线用户名与搬迁步骤与空间分析那两行（第九十九批）----

    override val usernameEmpty: String = "The username cannot be empty."

    override fun usernameLength(min: Int, max: Int, actual: Int): String =
        "The username must be " + min + "–" + max + " characters long, it is " + actual + " now."

    override fun usernameBadChar(bad: String): String =
        "The username may only use English letters, digits and underscores; \"" + bad + "\" is not allowed."

    override val relocateStagePlan: String = "Checking whether it can be moved"

    override val relocateStageCopy: String = "Moving the data folder"

    override val relocateStageVerify: String = "Verifying the result"

    override val spaceLooseFiles: String = "(loose files)"

    override val spaceLauncherData: String = "Launcher data"
}

/** 语言 → 该用哪一份文案。加第三种语言时只改这里的 `when`。 */
object UiTexts {
    fun of(language: LauncherLanguage): UiStrings = when (language) {
        LauncherLanguage.ZH_CN -> UiStringsZhCn
        LauncherLanguage.EN_US -> UiStringsEnUs
    }
}

/**
 * 下载量的单位换算：去掉多余的小数零（2.5 亿、1 亿，而不是 2.50 亿）。
 *
 * 只给 [UiStringsZhCn]/[UiStringsEnUs] 的 downloadCountLabel 用；数字怎么排是这一层的事，
 * 调用方只把原始数值传进来。
 */
private fun trimCount(value: Double): String {
    val rounded = (value * 10).toLong() / 10.0
    return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString()
}
