package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.download.DownloadFailureText
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.HttpDownloader
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.modpack.ModpackContent
import io.github.huang404yan.platypus.core.engine.modpack.ModpackContents
import io.github.huang404yan.platypus.core.engine.modpack.ModpackFile
import io.github.huang404yan.platypus.core.engine.modpack.ModpackKind
import io.github.huang404yan.platypus.core.engine.modpack.ModpackLayout
import io.github.huang404yan.platypus.core.engine.modpack.ModpackManifest
import io.github.huang404yan.platypus.core.engine.modpack.ModpackMeta
import io.github.huang404yan.platypus.core.engine.modpack.ModpackOverrides
import io.github.huang404yan.platypus.core.engine.modpack.ModpackParse
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeService
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.PathCompare
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.ZipFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 整合包导入在界面上要走的步骤。
 *
 * 与 [InstallStep] 分开而不是往那个枚举里塞：装游戏本体那一段是复用
 * [OneClickInstaller] 的（它自己的步骤表已经在下载页用着），而导入还多出
 * 「解析包」「下包内文件」「解 overrides」三段，混进同一个枚举会让下载页的
 * 步骤列表凭空多出三格永远不会亮的灯。
 */
enum class ModpackStep {
    PARSING,
    INSTALLING_GAME,
    DOWNLOADING_FILES,
    VERIFYING,
    EXTRACTING,
    FINISHING,
    DONE,
    ;

    /** 界面上的步骤名；枚举值要进 [FailureReason.stage]，不跟语言走。 */
    fun labelOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
        PARSING -> strings[UiText.STEP_MODPACK_PARSING]
        INSTALLING_GAME -> strings[UiText.STEP_MODPACK_INSTALLING_GAME]
        DOWNLOADING_FILES -> strings[UiText.STEP_MODPACK_DOWNLOADING_FILES]
        VERIFYING -> strings[UiText.STEP_MODPACK_VERIFYING]
        EXTRACTING -> strings[UiText.STEP_MODPACK_EXTRACTING]
        FINISHING -> strings[UiText.STEP_MODPACK_FINISHING]
        DONE -> strings[UiText.INSTANCE_STEP_DONE]
    }

    companion object {
        /**
         * 按 [name] 反查。
         *
         * FailureReason.stage 存的就是 [name]：界面画完失败原因，还要知道在哪一格打红勾。
         * 认不出来返回 null —— 那说明失败发生在更早的一步（比如还没开始解析）。
         */
        fun fromName(name: String): ModpackStep? = entries.firstOrNull { it.name == name }
    }
}

/** 一次步骤回调。字段语义与 [StepProgress] 一致，只是换了一套 step 枚举。 */
data class ModpackProgress(
    val step: ModpackStep,
    val detail: String = "",
    val done: Long = 0L,
    val total: Long = 0L,
    /** [total] 是否覆盖了这一步的全部工作（有体积未知的文件时为 false，界面应改显示文件数）。 */
    val totalReliable: Boolean = true,
) {
    val fraction: Float
        get() = if (total <= 0L) 0f else (done.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
}

/**
 * 只解析、不落盘、不联网的预览结果。
 *
 * 界面上「选完文件先给用户看一眼」用这个：包是什么格式、要装哪个游戏版本、
 * 带哪些加载器、有几个文件要下 —— 用户确认了再点导入。
 */
data class ModpackPreview(
    val archive: FsPath,
    /**
     * 压缩包本身多大（字节）。
     *
     * 界面要显示「已下载《某某》1.2 版（83.4 MB）」，这个数只能从盘上读一次。
     * 为什么由这里带出来而不是让界面自己去问一句：端上问「这个文件多大」就得
     * import 平台层的 [io.github.huang404yan.platypus.core.platform.fs.LocalFiles]，
     * 而解析包这一层本来就要读它一次（空文件要在下面挡掉），顺手记下来是零成本的。
     */
    val archiveBytes: Long,
    val layout: ModpackLayout,
    val manifest: ModpackManifest,
    /** 建议的实例名（取包名，太长的截断）。 */
    val suggestedName: String,
    /** 包内文件里需要下载的总字节数；有体积未知的文件时为 -1。 */
    val totalDownloadBytes: Long,
    /**
     * 配置层（overrides 等）里实际铺了多少文件、其中多少是模组 jar。
     *
     * MCBBS 包的 [ModpackManifest.files] 恒为空，光看 fileCount 分不出「包没带模组」和
     * 「启动器把模组丢了」—— 用户报过这个（导入后 mods 是空的）。这个字段就是那面镜子。
     */
    val content: ModpackContent = ModpackContent(0, 0, emptyList()),
) {
    val fileCount: Int get() = manifest.files.size
}

/** 导入完成后的产物。 */
data class ModpackImportOutcome(
    val manifest: ModpackManifest,
    /** 复用的一键装结果（游戏本体 + 加载器 + Java）。 */
    val install: InstallOutcome,
    /** 最终登记下来的实例（可能已经带上额外 JVM 参数）。 */
    val instance: Instance,
    /** 实例目录（`<gameRoot>/versions/<id>`），overrides 就解在这里。 */
    val instanceDir: FsPath,
    val downloadedFiles: Int,
    val downloadedBytes: Long,
    val overrideFiles: Int,
    /** 包内配置层里明明有多少东西（与 [overrideFiles] 不同：那个是这次真写下去的）。 */
    val content: ModpackContent = ModpackContent(0, 0, emptyList()),
    val elapsedMs: Long,
    /** 汇总后的提示（包自身的警告 + 导入过程中发现的问题）。 */
    val warnings: List<String>,
    /**
     * 导入结束前按清单核对磁盘，发现没落好的文件。
     *
     * 非空就说明这个实例是「半成品」：界面必须说「没装齐」，不能报「导入完成」。
     * 空列表才是真的装齐了。
     */
    val fileIssues: List<ModpackFileIssue> = emptyList(),
) {
    /** 包内文件是否真的全在磁盘上。 */
    val complete: Boolean get() = fileIssues.isEmpty()
}

/**
 * 整合包导入：`.mrpack` / MCBBS v2 包 → 一个能启动的实例。
 *
 * 顺序是：解析包 → 装原版 + 加载器（复用 [OneClickInstaller]）→ 下包内文件 →
 * 按层解 overrides → 把包声明的 JVM 参数写进实例。
 *
 * 为什么先装游戏再下包内文件：包内文件落在实例目录（`versions/<id>/mods/...`），
 * 而实例目录是 [OneClickInstaller] 在注册那一步才由版本号定下来的；先装能一次拿到
 * 确定的路径，也顺带把 Java 补上 —— 加载器安装（Forge/NeoForge 的官方 installer）
 * 本来就要一个能跑的 java 进程。
 *
 * 所有磁盘与网络操作都在 [Dispatchers.IO] 上跑，本类不碰 Compose 状态。
 */
object ModpackImporter {

    /** 元数据文件（index / packmeta / manifest）的体积上限：正常只有几十 KB，超过就是畸形包。 */
    const val MAX_META_BYTES: Long = 8L * 1024 * 1024

    /** 建议实例名的最大长度：列表里放不下太长的名字，超了截断并加省略号。 */
    private const val MAX_NAME_LENGTH = 48

    /** 支持的扩展名，给文件选择器做过滤（zip 其实是 MRPACK 的常见后缀，一并接受）。 */
    val SUPPORTED_EXTENSIONS: List<String> = listOf("mrpack", "zip")

    /**
     * 把「卡在哪一步 + 为什么」折成 [Outcome.Failed]。
     *
     * stage 直接用 [ModpackStep.label]：它本来就是给界面看的人话，
     * 界面不必再造一张「英文名 → 中文」对照表，步骤名只有一处定义。
     */
    private fun failed(
        step: ModpackStep,
        message: String,
        cause: Throwable? = null,
        hint: String? = null,
    ): Outcome.Failed = Outcome.Failed(
        FailureReason(stage = step.name, message = message, cause = cause, hint = hint),
    )

    /**
     * [readPreview] 内部的中转。
     *
     * 解析要在 ZipFile.use 的 lambda 里做，而 lambda 没法直接 return 一个 Outcome ——
     * 先把失败扔出来，出了 zip 块再统一折成 Outcome.Failed。只在这一处用，不对外。
     */
    private class PreviewFailure(val reason: FailureReason) : Exception(reason.message, reason.cause)

    private fun parseFailed(message: String, cause: Throwable? = null): PreviewFailure =
        PreviewFailure(FailureReason(stage = ModpackStep.PARSING.name, message = message, cause = cause))

    /**
     * 只读解析：认出格式、读出清单，不做任何写入。
     *
     * 认不出格式或关键字段缺失时返回 [Outcome.Failed]：stage 是「解析整合包」，
     * message 是给人看的一句话。
     */
    suspend fun inspect(
        archive: FsPath,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<ModpackPreview> = withContext(Dispatchers.IO) {
        readPreview(archive, strings)
    }

    /**
     * 把整合包导入成实例。
     *
     * @param archive 整合包文件（.mrpack / .zip）
     * @param gameDir 游戏根目录（含 versions/、libraries/、assets/），与一键装用的是同一个
     * @param memoryMb 新实例的内存；加载器包默认给得比原版高一点更稳（由调用方决定）
     * @param allowOverwriteUserData 是否允许 overrides 覆盖已存在的存档/截图/日志。
     *   默认 false：导入到的是一个全新的实例目录，本来就没有这些文件；万一撞上（版本目录里
     *   已经放着上一份存档），宁可跳过并记警告，也不能悄悄盖掉。
     *
     * 同一个（游戏版本, 加载器）再导入一次时不会覆盖已有实例：一键装那一步会复制出一个带
     * 后缀的新版本目录（见 [OneClickInstaller] 的 duplicateIfExists），登记成另一条实例。
     */
    suspend fun import(
        archive: FsPath,
        gameDir: FsPath,
        javaRuntimes: JavaRuntimeService,
        instances: InstanceRepository,
        memoryMb: Int = Instance.DEFAULT_MEMORY_MB,
        allowOverwriteUserData: Boolean = false,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        /** 离线夹具/镜像清单：给了就透传给 OneClickInstaller，空则保持原行为（联网拉清单）。 */
        versionManifest: VersionManifest? = null,
        onProgress: (ModpackProgress) -> Unit = {},
    ): Outcome<ModpackImportOutcome> = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        val warnings = mutableListOf<String>()

        // ① 解析包
        onProgress(ModpackProgress(ModpackStep.PARSING, strings.modpackReadingArchive(archive.name)))
        val preview = when (val done = readPreview(archive, strings)) {
            is Outcome.Ok -> done.value
            is Outcome.Failed -> return@withContext done
            Outcome.Cancelled -> return@withContext Outcome.Cancelled
        }
        return@withContext importManifest(
            manifest = preview.manifest,
            content = preview.content,
            // 本地包才有压缩包：overrides 那一段要从它里面解。
            archive = archive,
            basePrefix = preview.layout.basePrefix,
            gameDir = gameDir,
            javaRuntimes = javaRuntimes,
            instances = instances,
            memoryMb = memoryMb,
            allowOverwriteUserData = allowOverwriteUserData,
            startedAt = startedAt,
            warnings = warnings,
            strings = strings,
            preferences = preferences,
            onProgress = onProgress,
            versionManifest = versionManifest,
        )
    }

    /**
     * 手上已经有一份清单时直接装（远程来源走这里）。
     *
     * 与 [import] 的差别只有一处：**没有压缩包**。FTB 与 Technic 的文件清单是平台接口直接给的，
     * 不存在「从包里解 overrides」这一步 —— 它们的所有文件（含 config、kubejs）都在清单里，
     * 走的是正常的下载流程。所以这里把 [archive] 固定成 null，其余步骤与本地包一模一样。
     *
     * 为什么不复制一份安装流程出来：复制出来的那份迟早会缺一段（比如漏了落盘核对），
     * 而用户看到的差别只是「远程装的包偶尔少几个文件」。
     */
    suspend fun importFromManifest(
        manifest: ModpackManifest,
        gameDir: FsPath,
        javaRuntimes: JavaRuntimeService,
        instances: InstanceRepository,
        memoryMb: Int = Instance.DEFAULT_MEMORY_MB,
        content: ModpackContent = ModpackContent(0, 0, emptyList()),
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        /** 离线夹具/镜像清单：给了就透传给 OneClickInstaller，空则保持原行为（联网拉清单）。 */
        versionManifest: VersionManifest? = null,
        onProgress: (ModpackProgress) -> Unit = {},
    ): Outcome<ModpackImportOutcome> = withContext(Dispatchers.IO) {
        importManifest(
            manifest = manifest,
            content = content,
            archive = null,
            basePrefix = "",
            gameDir = gameDir,
            javaRuntimes = javaRuntimes,
            instances = instances,
            memoryMb = memoryMb,
            allowOverwriteUserData = false,
            startedAt = System.currentTimeMillis(),
            warnings = mutableListOf(),
            strings = strings,
            preferences = preferences,
            onProgress = onProgress,
            versionManifest = versionManifest,
        )
    }

    /**
     * 清单到手之后的安装流程。
     *
     * @param archive 本地整合包；远程来源为 null，此时 overrides 段整段跳过
     * @param basePrefix 压缩包里那层顶层目录前缀，远程来源传空串
     * @param warnings 由调用方传进来累积：取消/失败时上层也要能读到已经记下的那几条
     */
    private suspend fun importManifest(
        manifest: ModpackManifest,
        content: ModpackContent,
        archive: FsPath?,
        basePrefix: String,
        gameDir: FsPath,
        javaRuntimes: JavaRuntimeService,
        instances: InstanceRepository,
        memoryMb: Int,
        allowOverwriteUserData: Boolean,
        startedAt: Long,
        warnings: MutableList<String>,
        strings: UiStrings,
        preferences: DownloadPreferences,
        versionManifest: VersionManifest? = null,
        onProgress: (ModpackProgress) -> Unit,
    ): Outcome<ModpackImportOutcome> {
        warnings += manifest.warnings

        // ② 装游戏本体 + 加载器（复用一键装，进度原样透传）
        val choice = when (manifest.loader) {
            LoaderKind.FABRIC -> LoaderChoice.Fabric(manifest.loaderVersion)
            LoaderKind.FORGE -> LoaderChoice.Forge(manifest.loaderVersion)
            LoaderKind.NEOFORGE -> LoaderChoice.NeoForge(manifest.loaderVersion)
            LoaderKind.QUILT -> LoaderChoice.Quilt(manifest.loaderVersion)
            LoaderKind.LEGACY_FABRIC -> LoaderChoice.LegacyFabric(manifest.loaderVersion)
            // OTHER / OPTIFINE / LITELOADER 只能装原版：OptiFine 与 LiteLoader 都不走
            // 「原版之上叠一层 json」那条路，本启动器没有它们的安装链路，
            // 包里的模组大概率跑不起来，这种情况在解析的 warnings 里已经写过一句。
            else -> LoaderChoice.Vanilla
        }
        onProgress(ModpackProgress(ModpackStep.INSTALLING_GAME, strings.modpackPreparingInstall(manifest.summary)))
        val install = when (
            val done = OneClickInstaller.install(
                gameDir = gameDir,
                versionId = manifest.gameVersion,
                javaRuntimes = javaRuntimes,
                instances = instances,
                manifest = versionManifest,
                memoryMb = memoryMb,
                instanceName = manifest.name,
                loader = choice,
                // 同一个（游戏版本, 加载器）已经装过时，另存成一条新实例：
                // 直接装进老目录会让两个包的 mods/ 与 saves/ 挤在一起（表现为覆盖或「导入完只剩一条」）。
                duplicateIfExists = true,
                strings = strings,
                preferences = preferences,
            ) { step ->
                if (step.step == InstallStep.IDLE || step.step == InstallStep.DONE) return@install
                val detail = strings.stepDetailLine(step.step.labelOf(strings), step.detail)
                onProgress(
                    ModpackProgress(
                        ModpackStep.INSTALLING_GAME,
                        detail,
                        done = step.done,
                        total = step.total,
                        totalReliable = step.totalReliable,
                    ),
                )
            }
        ) {
            is Outcome.Ok -> done.value
            is Outcome.Failed -> return failed(
                ModpackStep.INSTALLING_GAME,
                strings.gameInstallFailedLine(
                    InstallStep.fromName(done.reason.stage)?.labelOf(strings) ?: done.reason.stage,
                    done.reason.message,
                ),
                done.reason.cause,
                done.reason.hint,
            )

            // 取消不是导入失败，交给上层按取消处理（原来也是这么走的）。
            Outcome.Cancelled -> throw CancellationException(strings.modpackCanceledInstallingGame)
        }

        val instanceDir = LocalFiles.parsePath(install.instance.directory)
        if (!LocalFiles.isDirectory(instanceDir) && LocalFiles.makeDirs(instanceDir) !is Outcome.Ok) {
            return failed(
                ModpackStep.INSTALLING_GAME,
                strings.modpackInstanceDirFailed(instanceDir.text),
                hint = strings.modpackInstanceDirFailedHint,
            )
        }
        // 顺手把实例该有的子目录建出来，用户打开目录就能看到 mods/、config/ 在哪。
        InstanceLayouts.perInstanceDirs(instanceDir).forEach { LocalFiles.makeDirs(it) }

        // ③ 下包内文件（MCBBS 包没有这一段）
        var downloadedFiles = 0
        var downloadedBytes = 0L
        // 核对结果要在 if 外面可见：MCBBS 包没有文件段，天然就是空（没有什么可核的）。
        var fileIssues: List<ModpackFileIssue> = emptyList()
        if (manifest.files.isNotEmpty()) {
            // 清单 → 下载项收在 [ModpackDownloadItems] 里：「补没下齐的那几个」必须落到
            // 同一组目标路径，两处各拼一遍迟早有一处写歪。
            val items = ModpackDownloadItems.of(instanceDir, manifest.files)
            ModpackDownloadItems.prepareDirs(items)
            val knownTotal = manifest.files.filter { it.size > 0 }.sumOf { it.size }
            val allSized = manifest.files.all { it.size > 0 }
            onProgress(
                ModpackProgress(
                    ModpackStep.DOWNLOADING_FILES,
                    strings.modpackFileCount(items.size),
                    done = 0L,
                    total = knownTotal,
                    totalReliable = allSized,
                ),
            )
            val report = try {
                HttpDownloader(preferences = preferences, strings = strings).download(items) { snapshot ->
                    downloadedBytes = snapshot.completedBytes
                    onProgress(
                        ModpackProgress(
                            ModpackStep.DOWNLOADING_FILES,
                            strings.modpackDownloadedProgress(snapshot.completedFiles, snapshot.totalFiles),
                            done = snapshot.completedBytes,
                            total = snapshot.totalBytes,
                            totalReliable = snapshot.fractionReliable,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                // 取消不是「下载中断」，交给上层按取消处理。
                throw e
            } catch (e: Exception) {
                return failed(
                    ModpackStep.DOWNLOADING_FILES,
                    strings.modpackDownloadInterrupted(describe(e, strings)),
                    e,
                    strings.modpackDownloadInterruptedHint,
                )
            }
            if (!report.ok) {
                // 一个都没下来就是整包失败，继续解 overrides 只会做出一个必然跑不起来的实例。
                if (report.succeeded == 0) {
                    return failed(
                        ModpackStep.DOWNLOADING_FILES,
                        strings.modpackDownloadFailed(
                            report.failures.size,
                            DownloadFailureText.describe(
                                report.failures,
                                DownloadFailureText.INSTALL_MAX_LISTED,
                                strings,
                            ),
                        ),
                        // hint 也跟着失败性质走：内容坏了再去换下载源是白费力气
                        hint = DownloadFailureText.hintFor(report.failures, strings),
                    )
                }
                // 只坏了一部分：不能整次判失败。实例已经登记好了，把流程走完、
                // 如实记下哪几个没下来，用户点一下「补齐」就能收尾 ——
                // 这比丢掉整个实例、让他重新导一遍（还会另存一个新目录）好得多。
                // 只说清「为什么没下来」（按失败性质分句）；「是哪几个」由下面③.5 的
                // 落盘核对逐条列，那里给出的文件名与用户要补的东西是同一份。
                warnings += DownloadFailureText.headline(report.failures, strings) + " " + DownloadFailureText.hintFor(report.failures, strings)
            }
            downloadedFiles = report.succeeded
            if (downloadedBytes <= 0L) downloadedBytes = knownTotal

            // ③.5 落盘核对：下载器只保证「下完那一刻」是对的，而这一整段可能跨好几分钟、
            // 上百个文件，中途被取消/被杀/被别的程序改动都会让磁盘和清单对不上。
            // 不在这里核一遍，界面就只能凭「下载器没报错」宣布导入完成 —— 那正是
            // 「77 个文件少 1 个还显示导入完成」的来源。核对结果不抛异常，带回给界面：
            // 实例已经注册好了，抛异常会让用户看到一个「失败」的实例却不知道它少了什么。
            fileIssues = verifyPackedFiles(instanceDir, manifest.files, strings, onProgress)
        }

        // ④ 解 overrides：按层顺序覆盖，后面的盖前面的。
        // 远程来源没有压缩包，这一段整段跳过 —— 它们的 config / kubejs 都在清单里，
        // 已经跟着上面③下载过了，再走一遍解压只会重复。
        var overrideFiles = 0
        if (archive != null && manifest.overrideDirs.isNotEmpty()) {
            onProgress(ModpackProgress(ModpackStep.EXTRACTING, strings.modpackExtracting(manifest.overrideDirs)))
            overrideFiles = extractOverrides(
                archive = archive,
                basePrefix = basePrefix,
                manifest = manifest,
                instanceDir = instanceDir,
                allowOverwriteUserData = allowOverwriteUserData,
                strings = strings,
            ) { skipped -> warnings += skipped }
        }

        // ⑤ 把包声明的启动参数写进实例
        onProgress(ModpackProgress(ModpackStep.FINISHING, strings.modpackWritingSettings))
        var instance = install.instance
        val extraJvm = manifest.extraJvmArgs.map { it.trim() }.filter { it.isNotEmpty() }
        val extraGame = manifest.extraGameArgs.map { it.trim() }.filter { it.isNotEmpty() }
        if (extraJvm.isNotEmpty() || extraGame.isNotEmpty()) {
            // distinct 而不是直接加：同一个包重复导入时不该把参数叠成两份
            instance = instance.copy(
                extraJvmArgs = (instance.extraJvmArgs + extraJvm).distinct(),
                extraGameArgs = (instance.extraGameArgs + extraGame).distinct(),
            )
            try {
                instances.save(instance)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                warnings += strings.modpackWriteArgsFailed(describe(e, strings))
            }
        }

        onProgress(ModpackProgress(ModpackStep.DONE, strings.modpackReadyToLaunch, done = 1L, total = 1L))
        val result = ModpackImportOutcome(
            manifest = manifest,
            install = install,
            instance = instance,
            instanceDir = instanceDir,
            downloadedFiles = downloadedFiles,
            downloadedBytes = downloadedBytes,
            overrideFiles = overrideFiles,
            content = content,
            elapsedMs = System.currentTimeMillis() - startedAt,
            warnings = warnings.distinct(),
            fileIssues = fileIssues,
        )
        return Outcome.Ok(result)
    }

    /**
     * 按清单核对刚下完的文件，返回对不上的那些。
     *
     * 进度用「已核对 X / Y 个文件」上报：文件多的时候这一步本身也要几秒（大小未知的要算 sha1），
     * 界面不能停在「下载 77 / 77」上不动 —— 那看起来像卡住了。
     */
    private suspend fun verifyPackedFiles(
        instanceDir: FsPath,
        files: List<ModpackFile>,
        strings: UiStrings,
        onProgress: (ModpackProgress) -> Unit,
    ): List<ModpackFileIssue> {
        if (files.isEmpty()) return emptyList()
        onProgress(ModpackProgress(ModpackStep.VERIFYING, strings.modpackVerifying(files.size), done = 0L, total = files.size.toLong()))
        val issues = ModpackVerifier.verify(instanceDir, files, strings = strings, onProgress = { done, total ->
            onProgress(
                ModpackProgress(
                    ModpackStep.VERIFYING,
                    strings.modpackVerifiedProgress(done, total),
                    done = done.toLong(),
                    total = total.toLong(),
                ),
            )
        })
        return issues
    }

    /**
     * 把 `overrides/<layer>` 下的文件写到实例目录。
     *
     * 两层防护缺一不可：
     * 1. [ModpackOverrides.relativePath] 已经过了一遍 `safeRelativePath`（拦 `..`、盘符、绝对路径）；
     * 2. 写盘前再用 [PathCompare.isInside] 比一次（解析后），防的是 `..` 藏在基础前缀和层名之间那类绕过。
     */
    private fun extractOverrides(
        archive: FsPath,
        basePrefix: String,
        manifest: ModpackManifest,
        instanceDir: FsPath,
        allowOverwriteUserData: Boolean,
        strings: UiStrings,
        onWarning: (String) -> Unit,
    ): Int {
        var written = 0
        var skippedUserData = 0
        var skippedEscape = 0
        ZipFile(archive.text).use { zip ->
            // 外层循环是「层」，内层是 entry：层与层之间的覆盖顺序就是这么保证的
            // （后面层的同名文件后写，自然盖掉前面层）。
            for (layer in manifest.overrideDirs) {
                for (entry in zip.entries().asSequence()) {
                    if (entry.isDirectory) continue
                    val relative = ModpackOverrides.relativePath(
                        entryName = entry.name,
                        basePrefix = basePrefix,
                        prefixes = listOf(layer),
                    ) ?: continue
                    val target = instanceDir.child(relative)
                    if (!PathCompare.isInside(target, instanceDir)) {
                        skippedEscape++
                        continue
                    }
                    if (ModpackOverrides.touchesUserData(relative) &&
                        LocalFiles.isFile(target) &&
                        !allowOverwriteUserData
                    ) {
                        skippedUserData++
                        continue
                    }
                    try {
                        val out = LocalFiles.openOutput(target)
                            ?: throw IOException(strings.modpackWriteFileFailed(target.text))
                        zip.getInputStream(entry).use { input ->
                            out.use { output -> input.copyTo(output) }
                        }
                        written++
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        onWarning(strings.modpackExtractFileFailed(relative, describe(e, strings)))
                    }
                }
            }
        }
        if (skippedUserData > 0) onWarning(strings.modpackOverridesSkippedUserData(skippedUserData))
        if (skippedEscape > 0) onWarning(strings.modpackOverridesSkippedEscape(skippedEscape))
        return written
    }

    /**
     * MCBBS 包的模组实体全在 `overrides/mods/` 里，清单不写一个字。
     *
     * 于是「导出时没勾模组」和「启动器把模组弄丢了」在界面上长得一模一样。
     * 用户报过「导入后 mod 没进去」—— 打开他那份包一看，`overrides/mods/` 里零个 jar，
     * 是导出那一步就没带。这里在预览阶段就把话说清楚，比等用户进游戏发现没模组好得多。
     */
    private fun warnIfNoMods(
        manifest: ModpackManifest,
        content: ModpackContent,
        strings: UiStrings,
    ): ModpackManifest {
        val extra = when {
            content.isEmpty -> listOf(strings.modpackOverridesEmpty(manifest.overrideDirs))
            content.modJars == 0 -> listOf(strings.modpackModsEmpty)
            else -> emptyList()
        }
        if (extra.isEmpty()) return manifest
        return manifest.copy(warnings = manifest.warnings + extra)
    }
    /** 开 zip、认格式、读标记文件、解析成清单。不写盘。 */
    private fun readPreview(archive: FsPath, strings: UiStrings): Outcome<ModpackPreview> {
        if (!LocalFiles.isFile(archive)) {
            return failed(ModpackStep.PARSING, strings.modpackArchiveMissing(archive.text))
        }
        // 这一次读既用来挡空包，也随预览结果交出去（界面要显示包多大）。
        val archiveBytes = LocalFiles.sizeOrZero(archive)
        if (archiveBytes <= 0L) {
            return failed(ModpackStep.PARSING, strings.modpackArchiveEmpty(archive.name))
        }
        val entryNames: List<String>
        val layout: ModpackLayout
        val manifest: ModpackManifest
        try {
            ZipFile(archive.text).use { zip ->
                entryNames = zip.entries().asSequence().map { it.name }.toList()
                if (entryNames.isEmpty()) {
                    throw parseFailed(strings.modpackZipNoEntries(archive.name))
                }
                layout = ModpackMeta.detect(entryNames)
                manifest = when (layout.kind) {
                    ModpackKind.MRPACK -> {
                        val text = readEntry(zip, layout.entry(ModpackMeta.MRPACK_INDEX))
                            ?: throw parseFailed(strings.modpackMetaFileMissing(ModpackMeta.MRPACK_INDEX))
                        when (
                            val parsed = ModpackMeta.parseMrpack(
                                text,
                                archive.name.substringBeforeLast('.', archive.name),
                                strings,
                            )
                        ) {
                            is ModpackParse.Ok -> parsed.value
                            is ModpackParse.Failure -> throw parseFailed(parsed.reason)
                        }
                    }
                    ModpackKind.MCBBS_V2 -> {
                        val packmeta = readEntry(zip, layout.entry(ModpackMeta.MCBBS_META))
                        val cfManifest = readEntry(zip, layout.entry(ModpackMeta.MCBBS_MANIFEST))
                        when (
                            val parsed = ModpackMeta.parseMcbbs(
                                packmeta,
                                cfManifest,
                                archive.name.substringBeforeLast('.', archive.name),
                                strings,
                            )
                        ) {
                            is ModpackParse.Ok -> parsed.value
                            is ModpackParse.Failure -> throw parseFailed(parsed.reason)
                        }
                    }
                    // FTB / TECHNIC 是网上直接拿清单的来源，不会从 zip 里认出来；
                    // 真走到这里说明 detect 认错了，按「认不出」处理。
                    else -> throw parseFailed(
                        strings.modpackUnknownFormat(ModpackMeta.MRPACK_INDEX, ModpackMeta.MCBBS_META),
                    )
                }
            }
        } catch (e: PreviewFailure) {
            return Outcome.Failed(e.reason)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return failed(
                ModpackStep.PARSING,
                strings.modpackZipOpenFailed(describe(e, strings)),
                e,
                strings.modpackZipOpenFailedHint,
            )
        }

        val sized = manifest.files.filter { it.size > 0 }.sumOf { it.size }
        val allSized = manifest.files.all { it.size > 0 }
        val content = ModpackContents.scan(entryNames, layout.basePrefix, manifest.overrideDirs)
        val reported = if (manifest.kind == ModpackKind.MCBBS_V2) {
            warnIfNoMods(manifest, content, strings)
        } else {
            manifest
        }
        return Outcome.Ok(
            ModpackPreview(
                archive = archive,
                archiveBytes = archiveBytes,
                layout = layout,
                manifest = reported,
                suggestedName = suggestName(manifest.name, archive.name.substringBeforeLast('.', archive.name), strings),
                totalDownloadBytes = if (manifest.files.isEmpty() || allSized) sized else -1L,
                content = content,
            ),
        )
    }

    /** 读一个 zip entry 的文本；不存在或过大返回 null。带 UTF-8 BOM 的先剥掉。 */
    private fun readEntry(zip: ZipFile, name: String, limit: Long = MAX_META_BYTES): String? {
        val entry = zip.getEntry(name) ?: return null
        if (entry.isDirectory) return null
        if (entry.size > limit) return null
        val bytes = zip.getInputStream(entry).use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > limit) return null
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }
        return String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
    }

    /** 实例名：优先包名，空白就退回文件名，过长截断（列表里放不下）。 */
    private fun suggestName(packName: String, fallback: String, strings: UiStrings): String {
        val raw = packName.trim().ifEmpty { fallback.trim() }
        val name = raw.ifEmpty { strings.modpackUnnamed }
        return if (name.length <= MAX_NAME_LENGTH) name else name.take(MAX_NAME_LENGTH - 1) + "…"
    }

    private fun describe(error: Throwable, strings: UiStrings): String =
        error.message?.takeIf { it.isNotBlank() } ?: (error::class.simpleName ?: strings.modpackUnknownError)
}
