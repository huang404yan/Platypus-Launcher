package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.task.TaskCenter
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.install.InstallOutcome
import io.github.huang404yan.platypus.core.engine.install.InstallStep
import io.github.huang404yan.platypus.core.engine.install.LoaderChoice
import io.github.huang404yan.platypus.core.engine.install.ModpackImportOutcome
import io.github.huang404yan.platypus.core.engine.install.ModpackImporter
import io.github.huang404yan.platypus.core.engine.install.ModpackPreview
import io.github.huang404yan.platypus.core.engine.install.ModpackProgress
import io.github.huang404yan.platypus.core.engine.install.ModpackStep
import io.github.huang404yan.platypus.core.engine.install.OneClickInstaller
import io.github.huang404yan.platypus.core.engine.install.StepProgress
import io.github.huang404yan.platypus.core.engine.modpack.FtbModpacks
import io.github.huang404yan.platypus.core.engine.modpack.ModpackContent
import io.github.huang404yan.platypus.core.engine.modpack.ModpackManifest
import io.github.huang404yan.platypus.core.engine.modpack.ModpackRemoteVersion
import io.github.huang404yan.platypus.core.engine.modpack.TechnicModpacks
import io.github.huang404yan.platypus.core.engine.mods.ModProject
import io.github.huang404yan.platypus.core.engine.mods.ModrinthMeta
import io.github.huang404yan.platypus.core.engine.modpack.ModpackBrowser
import io.github.huang404yan.platypus.core.engine.modpack.ModpackDownloadProgress
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeService
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.contract.task.TaskJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.util.Locale

/**
 * 进程级的一键安装 / 整合包导入任务。
 *
 * 为什么单独放在页面外面：页面里的 `rememberCoroutineScope()` 会随页面离开组合树而取消
 * （App.kt 的 `when (page)` 直接调用各页面 Composable），下载到一半去实例页看一眼，
 * 回来就只剩一句「已取消」。安卓端 [DownloadJobRunner] 是同一个思路，
 * 这里把状态整体搬到 StateFlow 里，页面只负责 collect —— 切页、重组都不打断任务，
 * 只有点「取消」或退出应用才停。
 */

/** 单个安装步骤在界面上的状态。 */
internal sealed interface StepState {
    data object Pending : StepState
    data object Running : StepState
    data object Succeeded : StepState
    data class Failed(val message: String) : StepState
}

/** 一键装的整体阶段。 */
internal sealed interface InstallPhase {
    data object Idle : InstallPhase
    data object Running : InstallPhase
    data class Finished(val outcome: InstallOutcome) : InstallPhase
    /**
     * 失败。[hint] 是「下一步该怎么办」，没有可操作建议时为 null。
     *
     * core 那边已经把 hint 与 message 分开写了，界面不该只显示前半句 ——
     * 只说「下载中断」用户不知道要不要换网络。
     */
    data class Failed(val step: InstallStep, val message: String, val hint: String? = null) : InstallPhase
}

/** 界面上依次展示的步骤（不含 IDLE 与 DONE）。 */
internal val VISIBLE_STEPS = listOf(
    InstallStep.PLANNING,
    InstallStep.DOWNLOADING,
    InstallStep.JAVA_CHECK,
    InstallStep.JAVA_INSTALL,
    InstallStep.LOADER_INSTALL,
    InstallStep.REGISTERING,
)

/** 一键装在页面上的全部可读状态。 */
internal data class OneClickState(
    val phase: InstallPhase = InstallPhase.Idle,
    val currentStep: InstallStep = InstallStep.IDLE,
    val stepStates: Map<InstallStep, StepState> = emptyMap(),
    val progress: StepProgress? = null,
    val speedBytesPerSecond: Long = 0L,
    val elapsedMs: Long = 0L,
    /** 给用户看的一句话：成功摘要、失败原因、取消说明，或输入校验提示。 */
    val message: String = "",
    /** 第几次尝试。每点一次「一键安装 / 重试这一步」加一；回到 Idle 后从 1 重数。
     *
     * 为什么要有：重试如果瞬间又以同一句话失败，新状态与旧的 Failed 值相等，StateFlow
     * 按相等去重、Compose 不会重组 —— 界面看起来完全没反应。带上次数，状态一定会变。
     */
    val attempt: Int = 1,
    /**
     * 这次装完的时刻（毫秒），0 表示还没装完。
     *
     * 为什么要放在进程级状态里：下载页“装完先停 5 秒再收成一行”的那 5 秒
     * 原本记在页面的 remember 里，切到别的页再切回来，页面重新进组合树、
     * 计时就从头来一遍，满进度条反复出现（用户实测反馈）。记下时刻，
     * 剩下的秒数就只跟真实时间走，不跟页面来回。
     */
    val finishedAtMillis: Long = 0L,
)

internal object OneClickRunner {

    private val _state = MutableStateFlow(OneClickState())
    val state: StateFlow<OneClickState> = _state.asStateFlow()

    // scope 与 job 都交给 TaskCenter 管：三处 Runner 原来各写一份，规矩就抄了三遍。
    private val meter = SpeedMeter()

    /** 同一时间只跑一个安装任务；正在跑时再点按钮不重复启动，但要留一句话说明。 */
    fun start(
        gameDir: FsPath,
        versionId: String,
        memoryMb: Int,
        loader: LoaderChoice,
        manifest: VersionManifest?,
        javaRuntimes: JavaRuntimeService,
        instances: InstanceRepository,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
    ) {
        if (_state.value.phase is InstallPhase.Running) {
            // 以前这里是静默 return：按钮点下去毫无变化，用户只会以为程序死了。
            hint(strings[UiText.INSTALL_BUSY_HINT])
            return
        }
        meter.reset()
        val startedAt = System.currentTimeMillis()
        val block: suspend () -> Unit = block@{
            // 置状态的顺序与搬迁前一致：先亮成 Running，再往里走。
            val previous = _state.value
            _state.value = OneClickState(
                phase = InstallPhase.Running,
                currentStep = InstallStep.PLANNING,
                message = strings.installParsingVersion(versionId),
                attempt = if (previous.phase is InstallPhase.Failed) previous.attempt + 1 else 1,
            )
            try {
                val done = OneClickInstaller.install(
                    gameDir = gameDir,
                    versionId = versionId,
                    javaRuntimes = javaRuntimes,
                    instances = instances,
                    manifest = manifest,
                    memoryMb = memoryMb,
                    loader = loader,
                    // 同一个 (游戏版本, 加载器) 再装一次就是另建一个实例，不再落回老目录。
                    // 2026-11-22 用户口径：「下载同一个世界会覆盖不是新建一个」——
                    // 老行为把第二次安装的文件盖进 versions/<id>，前一份实例的 mods/
                    // 与存档被悄悄换掉；加载器算出的版本 id 是定死的，不复制就必然撞车。
                    duplicateIfExists = true,
                    strings = strings,
                    preferences = preferences,
                ) { step -> onStep(step, startedAt) }
                when (done) {
                    is Outcome.Ok -> {
                        val outcome = done.value
                        val elapsed = System.currentTimeMillis() - startedAt
                        // 装完的东西用户这会儿可能根本没在看这一页（切页不会打断任务），
                        // 所以在进程级挂一条提示，App 那一层负责画出来。
                        Notices.push(
                            title = strings.installDoneTitle(outcome.versionId),
                            body = strings.installDoneBody(formatDuration(elapsed, strings)),
                            goto = Page.LAUNCH,
                        )
                        _state.update {
                            it.copy(
                                phase = InstallPhase.Finished(outcome),
                                currentStep = InstallStep.DONE,
                                // 只把真跑过的步骤标成成功：只装原版时不该给「安装 Fabric 加载器」打勾。
                                stepStates = it.stepStates.mapValues { StepState.Succeeded },
                                progress = null,
                                elapsedMs = elapsed,
                                finishedAtMillis = System.currentTimeMillis(),
                                message = describeOutcome(outcome, strings),
                            )
                        }
                    }

                    is Outcome.Failed -> failAt(done.reason, strings)

                    // 取消不弹红字：界面回到「没在跑」，已经下好的文件留着下次接着用。
                    Outcome.Cancelled -> settleCancelled(strings)
                }
            } catch (e: CancellationException) {
                // 取消也可能从顶栏任务胶囊（TaskCenter.cancelTask）过来，那条路不走 OneClickRunner.cancel。
                // 不把状态收回 Idle 的话，下载页会一直显示「正在下载安装」、一键安装按钮灰着点不了。
                settleCancelled(strings)
                throw e
            } catch (e: Exception) {
                val reason = e.message ?: (e::class.simpleName ?: strings[UiText.INSTANCE_UNKNOWN_ERROR])
                _state.update { current ->
                    if (current.phase !is InstallPhase.Running) return@update current
                    val step = current.currentStep.takeIf { it != InstallStep.IDLE } ?: InstallStep.PLANNING
                    current.copy(
                        phase = InstallPhase.Failed(step, reason),
                        stepStates = current.stepStates + (step to StepState.Failed(reason)),
                        progress = null,
                        message = strings.stepStuckLine(step.labelOf(strings), reason),
                    )
                }
            }
        }
        var opened = TaskCenter.open(TaskCenter.ONE_CLICK, title = strings.installTaskTitle(versionId), strings = strings, block = block)
        if (!opened && _state.value.phase is InstallPhase.Failed) {
            // 上一趟刚写成 Failed、槽位还挂在它收尾的那一小段（毫秒级）：等它释放再开一次。
            // 不等的话 open 返回 false 只改 message，顶部「重试这一步」看不出任何变化（用户报过）。
            val deadline = System.currentTimeMillis() + 1_500L
            while (!opened && TaskCenter.isBusy(TaskCenter.ONE_CLICK) && System.currentTimeMillis() < deadline) {
                Thread.sleep(2L)
                opened = TaskCenter.open(TaskCenter.ONE_CLICK, title = strings.installTaskTitle(versionId), strings = strings, block = block)
            }
        }
        if (!opened) {
            // 其它情况（真的有别的长任务占着名额）才提示忙。
            hint(strings[UiText.INSTALL_BUSY_HINT])
        }
    }

    /**
     * 取消当前任务。已写好的文件留在盘上（下次按 sha1 跳过），只丢掉这次没下完的 .part。
     */
    fun cancel(strings: UiStrings = UiStringsZhCn) {
        if (_state.value.phase !is InstallPhase.Running) return
        TaskCenter.cancel(TaskCenter.ONE_CLICK)
        _state.update {
            it.copy(
                phase = InstallPhase.Idle,
                currentStep = InstallStep.IDLE,
                speedBytesPerSecond = 0L,
                progress = null,
                message = strings[UiText.INSTALL_CANCELED_NOTE],
            )
        }
    }

    /** 任务被从 TaskCenter 那侧取消（胶囊弹窗 / 取消并删除）时，一键装状态也要回到 Idle。 */
    internal fun settleCancelled(strings: UiStrings) {
        _state.update { current ->
            if (current.phase is InstallPhase.Running) {
                current.copy(
                    phase = InstallPhase.Idle,
                    currentStep = InstallStep.IDLE,
                    speedBytesPerSecond = 0L,
                    progress = null,
                    message = strings[UiText.INSTALL_CANCELED_NOTE],
                )
            } else {
                current
            }
        }
    }

    /** 输入校验没通过时借同一块提示区说一句话，不启动任务。 */
    fun hint(text: String) {
        _state.update { it.copy(message = text) }
    }

    /**
     * 按失败原因把界面切到「卡在哪一步」。
     *
     * 步骤是从 reason.stage（就是 [InstallStep.name]）反查回来的：界面要的是那一格的红勾，
     * 不该再拿一句中文去和八个 label 逐个比对。认不出来（外层更早的失败）就退回当前步骤。
     */
    private fun failAt(reason: FailureReason, strings: UiStrings) {
        _state.update { current ->
            // 用户已经点了取消（phase 回到 Idle）之后才到的失败不配再亮红卡。
            if (current.phase !is InstallPhase.Running) return@update current
            val step = InstallStep.fromName(reason.stage)
                ?: current.currentStep.takeIf { it != InstallStep.IDLE }
                ?: InstallStep.PLANNING
            current.copy(
                phase = InstallPhase.Failed(step, reason.message, reason.hint),
                currentStep = step,
                stepStates = current.stepStates + (step to StepState.Failed(reason.message)),
                progress = null,
                message = strings.stepStuckLine(step.labelOf(strings), describeFailure(reason.message, reason.hint)),
            )
        }
    }

    internal fun onStep(step: StepProgress, startedAt: Long) {
        // 速度采样放在 update 外面：update 的 lambda 在竞争时会重跑，重复采样会算错间隔。
        val sampled = if (step.step == InstallStep.DOWNLOADING) meter.sample(step.done) else -1L
        _state.update { current ->
            // 取消之后可能还有几拍在途的进度回调；它们会把 step/progress 写回去，
            // 于是页面底部「已完成 N / M 个文件」在取消后又冒出来。不是 Running 就不收。
            if (current.phase !is InstallPhase.Running) return@update current
            var states = current.stepStates
            var active = current.currentStep
            if (step.step != active) {
                if (active != InstallStep.IDLE && active != InstallStep.DONE) {
                    states = states + (active to StepState.Succeeded)
                }
                active = step.step
            }
            if (step.step != InstallStep.IDLE && step.step != InstallStep.DONE) {
                states = states + (step.step to StepState.Running)
            }
            current.copy(
                currentStep = active,
                stepStates = states,
                progress = step,
                message = if (step.detail.isNotBlank()) step.detail else current.message,
                elapsedMs = System.currentTimeMillis() - startedAt,
                speedBytesPerSecond = if (sampled >= 0L) sampled else current.speedBytesPerSecond,
            )
        }
    }

    private fun describeOutcome(outcome: InstallOutcome, strings: UiStrings): String = buildString {
        append(strings.installOutcomeHead(outcome.versionId))
        outcome.fabric?.let {
            append(
                strings.installLoaderLibraries(
                    loader = "Fabric",
                    loaderVersion = it.loaderVersion,
                    libraries = it.libraryFiles,
                    size = if (it.downloadedBytes > 0) formatBytes(it.downloadedBytes) else "",
                ),
            )
        }
        outcome.forge?.let {
            append(
                strings.installLoaderInstaller(
                    loader = "Forge",
                    version = it.forgeVersion,
                    exitCode = it.installerExitCode,
                    logName = it.logFile.name,
                ),
            )
        }
        outcome.neoforge?.let {
            append(
                strings.installLoaderInstaller(
                    loader = "NeoForge",
                    version = it.neoforgeVersion,
                    exitCode = it.installerExitCode,
                    logName = it.logFile.name,
                ),
            )
        }
        // Legacy Fabric 与 Fabric 同形，但库的来源多了 maven.legacyfabric.net 一处，
        // 装完把 loader 版本和库个数一起说清，对不上时一眼能看出差在哪。
        outcome.legacyFabric?.let {
            append(
                strings.installLoaderLibraries(
                    loader = "Legacy Fabric",
                    loaderVersion = it.loaderVersion,
                    libraries = it.libraryFiles,
                    size = if (it.downloadedBytes > 0) formatBytes(it.downloadedBytes) else "",
                ),
            )
        }
        append(
            strings.installOutcomeTail(
                javaMajor = outcome.java.majorVersion,
                javaInstalled = outcome.javaInstalled,
                memoryMb = outcome.instance.memoryMb,
                duration = formatDuration(outcome.elapsedMs, strings),
            ),
        )
        // 降级到只按大小核对的文件数不是零时补一句：用户得知道这批里哪些没有哈希可对。
        if (outcome.downloadReport.unverifiedHashes > 0) {
            append(strings.installUnverifiedHashes(outcome.downloadReport.unverifiedHashes))
        }
    }
}


internal fun describeFailure(message: String, hint: String?): String =
    if (hint.isNullOrBlank()) message else message + " " + hint

/** 整合包导入的整体阶段。 */
internal sealed interface ImportPhase {
    data object Idle : ImportPhase
    data object Running : ImportPhase
    data class Finished(val outcome: ModpackImportOutcome) : ImportPhase
    data class Failed(val step: ModpackStep, val message: String) : ImportPhase

    /**
     * 用户点了「取消」，或者任务被中断。
     *
     * 单独一态而不是悄悄留在 [Running]：之前取消后 phase 一直是 Running，
     * 界面就永远停在半截进度上、旁边还挂着一个「取消」按钮，看起来像卡死；
     * 更糟的是用户会以为「没报错 = 装好了」。取消必须说出来。
     */
    data class Canceled(val step: ModpackStep) : ImportPhase
}

/**
 * 整合包从哪来。
 *
 * 四种来源的取包方式完全不同：本地压缩包直接读，Modrinth 要下一个 .mrpack 再读，
 * FTB 与 Technic 没有压缩包、文件清单由接口直接下发。放成 internal 枚举
 * 是为了让 [ModpackRunner] 能在准备与导入时按来源分派 —— 页面只负责选。
 */
internal enum class ModpackSource {
    /** 本机的 .mrpack / .zip / MCBBS 包。 */
    LOCAL,
    /** Modrinth：搜到之后下 .mrpack，再走本地那条路。 */
    MODRINTH,
    /** Feed The Beast 官方平台。 */
    FTB,
    /** Technic 平台。 */
    TECHNIC,
}

/** 整合包导入在页面上的全部可读状态。 */
internal data class ImportState(
    val archivePath: String = "",
    val preview: ModpackPreview? = null,
    val previewError: String? = null,
    val loadingPreview: Boolean = false,
    val phase: ImportPhase = ImportPhase.Idle,
    val progress: ModpackProgress? = null,
    val message: String = "",
    /** 正在从远程平台准备（查版本 / 下 .mrpack / 拉文件清单）的那个包；空表示没在准备。 */
    val preparingSlug: String = "",
    val preparingDetail: String = "",
    val downloadProgress: ModpackDownloadProgress? = null,
    val remoteNotice: String = "",
    /**
     * [remoteNotice] 是不是一条好消息（包已经下好了）。
     *
     * 页面对它上色时要分好坏：好消息用次要文字色，坏消息用错误色。原来靠
     * 判断文案前缀来做，文案一走键表就失效了，所以由产生 notice 的地方直接说清楚。
     */
    val remoteNoticeIsGood: Boolean = false,
    /**
     * 从 FTB / Technic 拿到的文件清单，等用户点「开始导入」。
     *
     * 与 [preview] 二选一：那个代表「手上有个压缩包，可以看包里有什么」，这个代表
     * 「清单已经下发了，没有压缩包可看」。两条路的导入按钮共用，但调的是不同的 core 入口。
     */
    val remoteManifest: ModpackManifest? = null,
    /** 上面那个清单对应的包名，用于结果页与通知里的称呼（清单自身只有 slug）。 */
    val remotePackTitle: String = "",
)

/** 导入槽位被占（或已被别的事占满）时的统一说法。 */
// stage 只用于回查进度格（不落盘、不直接显示），所以用中性标识而不是人话。
private const val STAGE_READ_MANIFEST: String = "READ_MANIFEST"

internal object ModpackRunner {

    private val _state = MutableStateFlow(ImportState())
    val state: StateFlow<ImportState> = _state.asStateFlow()

    // 作用域不在自己手里：准备类动作（解析、下 .mrpack）走 TaskCenter.launch，
    // 真正导入走 TaskCenter.open(MODPACK) 占一个槽位。原来这里自己建过一个后台作用域，
    // 与一键安装、服务端安装那两份一字不差。
    private var inspectJob: TaskJob? = null
    private var prepareJob: TaskJob? = null

    /** 只读解析一个本地压缩包，不做任何写盘。 */
    fun inspect(file: FsPath, strings: UiStrings = UiStringsZhCn) {
        inspectJob?.cancel()
        _state.update {
            it.copy(
                archivePath = file.text,
                preview = null,
                previewError = null,
                loadingPreview = true,
                phase = ImportPhase.Idle,
                progress = null,
                message = "",
            )
        }
        inspectJob = TaskCenter.launch {
            try {
                when (val done = ModpackImporter.inspect(file, strings)) {
                    is Outcome.Ok -> _state.update { it.copy(preview = done.value) }
                    is Outcome.Failed -> _state.update {
                        it.copy(previewError = describeFailure(done.reason.message, done.reason.hint))
                    }
                    // 取消不算失败：finally 会把 loadingPreview 收掉，界面回到「选个包」那一屏。
                    Outcome.Cancelled -> Unit
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(previewError = describeImportError(e, strings)) }
            } finally {
                // 取消时也要收掉，否则界面永远停在「正在读压缩包…」
                _state.update { it.copy(loadingPreview = false) }
            }
        }
    }

    /** 开始导入；同一时间只跑一个。 */
    fun startImport(
        archive: FsPath,
        gameDir: FsPath,
        memoryMb: Int,
        allowOverwrite: Boolean,
        javaRuntimes: JavaRuntimeService,
        instances: InstanceRepository,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
    ) {
        if (_state.value.phase is ImportPhase.Running) {
            hint(strings[UiText.INSTALL_BUSY_HINT])
            return
        }
        inspectJob?.cancel()
        _state.update {
            it.copy(phase = ImportPhase.Running, progress = null, message = "", previewError = null)
        }
        // 导入占 MODPACK 这一个槽位：与一键安装、服务端安装共用同一份并发上限。
        // 拿不到槽位时说一句人话再撤回 Running —— 老代码在这里是静默 return，
        // 用户点了「开始导入」只看到界面不动。
        val opened = TaskCenter.open(TaskCenter.MODPACK, title = strings.importTaskTitle(archive.name), strings = strings) {
            try {
                when (
                    val done = ModpackImporter.import(
                        archive = archive,
                        gameDir = gameDir,
                        javaRuntimes = javaRuntimes,
                        instances = instances,
                        memoryMb = memoryMb,
                        allowOverwriteUserData = allowOverwrite,
                        strings = strings,
                        preferences = preferences,
                    ) { step ->
                        _state.update { current ->
                            current.copy(
                                progress = step,
                                message = if (step.detail.isNotBlank()) step.detail else current.message,
                            )
                        }
                    }
                ) {
                    is Outcome.Ok -> finishOk(done.value, strings)
                    is Outcome.Failed -> {
                        // stage 存的是步骤名（ModpackStep.name），反查回枚举才能知道在哪一格打红勾。
                        // 认不出来就用进度里最后停住的那一步——比硬塞 PARSING 准。
                        val step = ModpackStep.fromName(done.reason.stage)
                            ?: _state.value.progress?.step
                            ?: ModpackStep.PARSING
                        val text = describeFailure(done.reason.message, done.reason.hint)
                        _state.update {
                            it.copy(phase = ImportPhase.Failed(step, text), progress = null)
                        }
                    }
                    Outcome.Cancelled -> {
                        // 先记下来再原样抛：抛出是协程的规矩（吞掉会让外层以为跑完了），
                        // 但界面得知道「这次导入断了」——留在 Running 会一直转灰条。
                        val step = _state.value.progress?.step ?: ModpackStep.PARSING
                        _state.update { it.copy(phase = ImportPhase.Canceled(step), progress = null, message = "") }
                        throw CancellationException(strings[UiText.IMPORT_CANCELED_REASON])
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 走到这里说明有意外异常溜出来了（导入本身已经把失败折成 Outcome）。
                // 没有步骤信息可用，就落在进度最后停住的那一步，比硬塞 PARSING 准。
                val step = _state.value.progress?.step ?: ModpackStep.PARSING
                _state.update {
                    it.copy(phase = ImportPhase.Failed(step, describeImportError(e, strings)), progress = null)
                }
            }
        }
        if (!opened) {
            _state.update {
                it.copy(
                    phase = ImportPhase.Idle,
                    progress = null,
                    message = busyMessage(strings),
                )
            }
        }
    }

    /**
     * 两个「没有本地压缩包」平台的取清单入口。
     *
     * 统一成一个方法而不是在页面里分别调 FTB / Technic：页面只该知道「这是哪个来源」，
     * 不该知道每个平台的接口长什么样。清单到手后不直接开装 —— 先停下来让用户看一眼
     * 「要下多少个文件、什么游戏版本」，与本地包的预览卡是同一个位置上的确认动作。
     */
    fun prepareFromPlatform(
        source: ModpackSource,
        project: ModProject,
        versionId: String? = null,
        strings: UiStrings = UiStringsZhCn,
    ) {
        prepareJob?.cancel()
        _state.update {
            it.copy(
                preparingSlug = project.slug,
                preparingDetail = strings[UiText.IMPORT_CHECKING_VERSIONS],
                downloadProgress = null,
                remoteNotice = "",
            )
        }
        prepareJob = TaskCenter.launch {
            try {
                val versions = when (val listed = versionsOf(source, project, strings)) {
                    is Outcome.Ok -> listed.value
                    is Outcome.Failed -> {
                        _state.update {
                            it.copy(remoteNotice = describeFailure(listed.reason.message, listed.reason.hint))
                        }
                        return@launch
                    }
                    Outcome.Cancelled -> return@launch
                }
                if (versions.isEmpty()) {
                    _state.update {
                        it.copy(remoteNotice = strings.importNoVersionsOnPlatform(project.title))
                    }
                    return@launch
                }
                // 没指定版本就取第一个：两个平台都按「新的在前」返回，第一项就是推荐的那个。
                val picked = versions.firstOrNull { it.id == versionId } ?: versions.first()
                _state.update { it.copy(preparingDetail = strings.importReadingManifest(picked.name)) }
                val manifest = when (val fetched = manifestOf(source, project, picked, strings)) {
                    is Outcome.Ok -> fetched.value
                    is Outcome.Failed -> {
                        _state.update {
                            it.copy(remoteNotice = describeFailure(fetched.reason.message, fetched.reason.hint))
                        }
                        return@launch
                    }
                    Outcome.Cancelled -> return@launch
                }
                _state.update {
                    it.copy(
                        remoteManifest = manifest,
                        remotePackTitle = project.title,
                        // 换了来源就不能留着上一个本地包的预览，否则两个「开始导入」抢同一块界面。
                        preview = null,
                        archivePath = "",
                        previewError = null,
                        phase = ImportPhase.Idle,
                        message = "",
                        remoteNotice = strings.importManifestReady(manifest.name, picked.name, manifest.files.size),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(downloadProgress = null, remoteNotice = describeImportError(e, strings)) }
            } finally {
                _state.update { it.copy(preparingSlug = "", preparingDetail = "") }
            }
        }
    }

    private suspend fun versionsOf(
        source: ModpackSource,
        project: ModProject,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<List<ModpackRemoteVersion>> = when (source) {
        ModpackSource.FTB -> FtbModpacks.versionsOf(project.projectId.ifBlank { project.slug }, strings)
        ModpackSource.TECHNIC -> TechnicModpacks.versionsOf(project.slug, strings)
        // 本地与 Modrinth 不走这条路：前者手上已有压缩包，后者要下的是 .mrpack。
        ModpackSource.LOCAL, ModpackSource.MODRINTH -> Outcome.Ok(emptyList())
    }

    private suspend fun manifestOf(
        source: ModpackSource,
        project: ModProject,
        version: ModpackRemoteVersion,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<ModpackManifest> = when (source) {
        ModpackSource.FTB -> FtbModpacks.manifest(project.projectId.ifBlank { project.slug }, version.id, strings)
        ModpackSource.TECHNIC -> TechnicModpacks.manifest(project.slug, version.id, strings)
        ModpackSource.LOCAL, ModpackSource.MODRINTH -> Outcome.Failed(
            FailureReason(
                stage = STAGE_READ_MANIFEST,
                message = strings[UiText.IMPORT_NO_MANIFEST_FOR_SOURCE],
            ),
        )
    }

    /**
     * 按清单开装（FTB / Technic）。
     *
     * 与 [startImport] 走同一个槽位、同一套结果处理，只是核心入口换成
     * [ModpackImporter.importFromManifest] —— 没有压缩包，也就没有「解压 overrides」那一段。
     */
    fun startManifestImport(
        manifest: ModpackManifest,
        gameDir: FsPath,
        memoryMb: Int,
        javaRuntimes: JavaRuntimeService,
        instances: InstanceRepository,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
    ) {
        if (_state.value.phase is ImportPhase.Running) {
            hint(strings[UiText.INSTALL_BUSY_HINT])
            return
        }
        inspectJob?.cancel()
        prepareJob?.cancel()
        _state.update {
            it.copy(phase = ImportPhase.Running, progress = null, message = "", previewError = null)
        }
        val opened = TaskCenter.open(TaskCenter.MODPACK, title = strings.importTaskTitle(manifest.name), strings = strings) {
            try {
                when (
                    val done = ModpackImporter.importFromManifest(
                        manifest = manifest,
                        gameDir = gameDir,
                        javaRuntimes = javaRuntimes,
                        instances = instances,
                        memoryMb = memoryMb,
                        // 远程平台没有压缩包，所以「配置层多少个文件」这一栏本来就不存在；
                        // 按空内容传，界面显示 0 个，而不是编一个数出来。
                        content = ModpackContent(0, 0, emptyList()),
                        strings = strings,
                        preferences = preferences,
                    ) { step ->
                        _state.update { current ->
                            current.copy(
                                progress = step,
                                message = if (step.detail.isNotBlank()) step.detail else current.message,
                            )
                        }
                    }
                ) {
                    is Outcome.Ok -> finishOk(done.value, strings)
                    is Outcome.Failed -> {
                        val step = ModpackStep.fromName(done.reason.stage)
                            ?: _state.value.progress?.step
                            ?: ModpackStep.PARSING
                        val text = describeFailure(done.reason.message, done.reason.hint)
                        _state.update { it.copy(phase = ImportPhase.Failed(step, text), progress = null) }
                    }
                    Outcome.Cancelled -> {
                        val step = _state.value.progress?.step ?: ModpackStep.PARSING
                        _state.update {
                            it.copy(phase = ImportPhase.Canceled(step), progress = null, message = "")
                        }
                        throw CancellationException(strings[UiText.IMPORT_CANCELED_REASON])
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val step = _state.value.progress?.step ?: ModpackStep.PARSING
                _state.update {
                    it.copy(phase = ImportPhase.Failed(step, describeImportError(e, strings)), progress = null)
                }
            }
        }
        if (!opened) {
            _state.update {
                it.copy(phase = ImportPhase.Idle, progress = null, message = busyMessage(strings))
            }
        }
    }

    /**
     * 导入成功后的统一收尾：推一条通知 + 写结果状态。
     *
     * 两条导入入口（压缩包 / 清单）共用，免得一处说「装好了」另一处忘了检查没下齐的文件。
     */
    private fun finishOk(outcome: ModpackImportOutcome, strings: UiStrings) {
        // 通知是我们主动推给用户的一句话，不能比结果页更乐观：
        // 核下来有文件没落好时，「装好了」会把人骗进一个缺模组的游戏。
        val missing = outcome.fileIssues.size
        if (missing == 0) {
            Notices.push(
                title = strings.importDoneTitle(outcome.instance.name),
                body = strings.importDoneBody(outcome.overrideFiles, formatDuration(outcome.elapsedMs, strings)),
                goto = Page.LAUNCH,
            )
        } else {
            Notices.push(
                title = strings.importMissingTitle(missing, outcome.instance.name),
                body = strings.importMissingBody(missing),
                // 落在「下载 → 整合包」，不是「下载」页的默认二级项（原版游戏）：
                // 提示让人去点补齐，就得把整合包页直接摊在他面前。
                goto = Page.DOWNLOAD,
                gotoSub = DOWNLOAD_TAB_MODPACK,
            )
        }
        _state.update {
            it.copy(phase = ImportPhase.Finished(outcome), progress = null, message = "", remoteManifest = null)
        }
    }

    /** 从 Modrinth 下一个 .mrpack 到缓存目录，顺手解析成预览（还不动游戏目录）。 */
    fun downloadRemote(
        project: ModProject,
        gameVersion: String?,
        loader: LoaderKind,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
    ) {
        prepareJob?.cancel()
        _state.update {
            it.copy(
                preparingSlug = project.slug,
                preparingDetail = strings[UiText.IMPORT_CHECKING_VERSIONS],
                downloadProgress = null,
                remoteNotice = "",
            )
        }
        prepareJob = TaskCenter.launch {
            try {
                val versions = when (
                    val listed = ModpackBrowser.versionsOf(
                        slug = project.slug,
                        gameVersion = gameVersion,
                        loader = loader,
                        strings = strings,
                    )
                ) {
                    is Outcome.Ok -> listed.value
                    is Outcome.Failed -> {
                        _state.update {
                            it.copy(remoteNotice = describeFailure(listed.reason.message, listed.reason.hint))
                        }
                        return@launch
                    }
                    // 取消不是失败：finally 会把准备状态收掉，界面回到「挑一个整合包」那一屏。
                    Outcome.Cancelled -> return@launch
                }
                if (versions.isEmpty()) {
                    _state.update {
                        it.copy(
                            remoteNotice = strings.importNoCompatiblePack(
                                title = project.title,
                                gameVersion = gameVersion?.takeIf { it.isNotBlank() },
                                loader = loaderNameOf(loader, strings),
                            ),
                        )
                    }
                    return@launch
                }
                _state.update { it.copy(preparingDetail = strings.importVersionCount(versions.size)) }
                val picked = ModrinthMeta.pickBest(versions) ?: versions.first()
                _state.update { it.copy(preparingDetail = strings.importDownloading(picked.fileName)) }
                val local = when (
                    val fetched = ModpackBrowser.download(picked, ModpackBrowser.defaultCacheDir(), strings = strings, preferences = preferences) { p ->
                        // p.step 是 core 侧的阶段名（不跟语言变），进度这一行按包名说给用户看。
                        _state.update {
                            it.copy(
                                downloadProgress = p,
                                preparingDetail = strings.importDownloading(p.detail.ifBlank { picked.fileName }),
                            )
                        }
                    }
                ) {
                    is Outcome.Ok -> fetched.value
                    is Outcome.Failed -> {
                        _state.update {
                            it.copy(remoteNotice = describeFailure(fetched.reason.message, fetched.reason.hint))
                        }
                        return@launch
                    }
                    Outcome.Cancelled -> return@launch
                }
                _state.update { it.copy(downloadProgress = null, preparingDetail = strings[UiText.IMPORT_READING_ARCHIVE]) }
                when (val done = ModpackImporter.inspect(local, strings)) {
                    is Outcome.Ok -> {
                        val parsed = done.value
                        _state.update {
                            it.copy(
                                archivePath = local.text,
                                preview = parsed,
                                previewError = null,
                                phase = ImportPhase.Idle,
                                message = "",
                                // 包多大由解析结果带出来（ModpackPreview.archiveBytes），界面不再自己读盘。
                                remoteNotice = strings.importDownloaded(
                                    manifestName = parsed.manifest.name,
                                    versionNumber = picked.versionNumber,
                                    size = formatBytes(parsed.archiveBytes),
                                ),
                                remoteNoticeIsGood = true,
                            )
                        }
                    }
                    is Outcome.Failed -> _state.update {
                        it.copy(remoteNotice = describeFailure(done.reason.message, done.reason.hint))
                    }
                    Outcome.Cancelled -> Unit
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(downloadProgress = null, remoteNotice = describeImportError(e, strings)) }
            } finally {
                _state.update { it.copy(preparingSlug = "", preparingDetail = "") }
            }
        }
    }

    /** 输入校验没过时只写一句话提示，不动任何阶段状态。 */
    fun hint(text: String) {
        _state.update { it.copy(message = text) }
    }

    /** 取消导入。Canceled 由协程里的 catch 写，这样能带上停在哪一步。 */
    fun cancelImport() {
        if (_state.value.phase !is ImportPhase.Running) return
        TaskCenter.cancel(TaskCenter.MODPACK)
    }

    /**
     * 拿不到导入槽位时的那句话。
     *
     * 分开写而不复用 [hint]：这句要能点名「谁在占着位」，否则用户只知道「不能开」，
     * 不知道该等哪件事 —— 并发开成 3 之后，占位的完全可能是服务端安装。
     */
    private fun busyMessage(strings: UiStrings = UiStringsZhCn): String {
        val others = TaskCenter.running().filter { it.key != TaskCenter.MODPACK }
        return strings.importBusyWithOthers(others.map { it.title })
    }

    /** 取消正在准备的远程整合包（下载到一半的那个）。 */
    fun cancelRemote() {
        prepareJob?.cancel()
        prepareJob = null
    }

    /** 用户点「先不管」时清掉上一次导入的结果，回到干净的初始态。 */
    fun reset() {
        if (_state.value.phase is ImportPhase.Running) return
        val slug = _state.value.preparingSlug
        if (slug.isNotBlank()) return
        _state.value = ImportState()
    }
}

private fun describeImportError(error: Throwable, strings: UiStrings = UiStringsZhCn): String =
    error.message?.takeIf { it.isNotBlank() } ?: (error::class.simpleName ?: strings[UiText.INSTANCE_UNKNOWN_ERROR])

private fun loaderNameOf(kind: LoaderKind, strings: UiStrings = UiStringsZhCn): String = when (kind) {
    LoaderKind.FABRIC -> "Fabric"
    LoaderKind.FORGE -> "Forge"
    LoaderKind.NEOFORGE -> "NeoForge"
    LoaderKind.QUILT -> "Quilt"
    LoaderKind.LEGACY_FABRIC -> "Legacy Fabric"
    LoaderKind.LITELOADER -> "LiteLoader"
    LoaderKind.VANILLA -> strings[UiText.INSTANCE_LOADER_VANILLA]
    else -> strings[UiText.INSTANCE_LOADER_OTHER]
}

/** 用相邻采样点的字节差算瞬时速度；间隔太短就沿用上一次的值。 */
internal class SpeedMeter {
    private var lastBytes = Long.MIN_VALUE
    private var lastAt = 0L

    fun reset() {
        synchronized(this) {
            lastBytes = Long.MIN_VALUE
            lastAt = 0L
        }
    }

    /** 返回字节/秒；样本不足时返回 -1，调用方应保留原值。 */
    fun sample(totalBytes: Long): Long {
        synchronized(this) {
            val now = System.currentTimeMillis()
            if (lastBytes == Long.MIN_VALUE || lastAt == 0L) {
                lastBytes = totalBytes
                lastAt = now
                return -1L
            }
            val elapsed = now - lastAt
            if (elapsed < 300L) return -1L
            val delta = totalBytes - lastBytes
            lastBytes = totalBytes
            lastAt = now
            return if (delta <= 0L) 0L else delta * 1000L / elapsed
        }
    }
}

internal fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    if (bytes < 1024L) return bytes.toString() + " B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble() / 1024.0
    var index = 0
    while (value >= 1024.0 && index < units.size - 1) {
        value /= 1024.0
        index++
    }
    return String.format(Locale.ROOT, "%.1f ", value) + units[index]
}

internal fun formatSpeed(bytesPerSecond: Long): String =
    if (bytesPerSecond <= 0L) "—" else formatBytes(bytesPerSecond) + "/s"

internal fun formatDuration(millis: Long, strings: UiStrings = UiStringsZhCn): String {
    val totalSeconds = millis / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return if (minutes > 0L) {
        strings.modpackDurationMinutes(minutes, seconds)
    } else {
        strings.modpackDurationSeconds(seconds)
    }
}
