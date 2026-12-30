package io.github.huang404yan.platypus.launcher.preview

import io.github.huang404yan.platypus.core.contract.GameDir
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.mod.ModInstallProgress
import io.github.huang404yan.platypus.core.contract.task.TaskJob
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.install.ServerInstallProgress
import io.github.huang404yan.platypus.core.engine.install.ServerInstaller
import io.github.huang404yan.platypus.core.engine.install.ServerLoader
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.mods.DependencyPlan
import io.github.huang404yan.platypus.core.engine.mods.ModDependencyResolver
import io.github.huang404yan.platypus.core.engine.mods.ModInstallFlow
import io.github.huang404yan.platypus.core.engine.mods.ModScanner
import io.github.huang404yan.platypus.core.engine.mods.ModrinthDependencySource
import io.github.huang404yan.platypus.core.engine.packs.PackInstallProgress
import io.github.huang404yan.platypus.core.engine.packs.PackInstaller
import io.github.huang404yan.platypus.core.engine.packs.PackKind
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import io.github.huang404yan.platypus.core.contract.fs.FsPath

/**
 * 模组安装的进度状态。
 *
 * [doneAt] 是「这一次装完了」的时间戳，页面拿它当重扫的触发键：
 * 页面的 mods/ 清单是页面自己的状态，runner 发布完了也不知道界面还在不在，
 * 所以只报一个时间戳，页面回来了自己决定要不要重扫。
 */
internal data class ModInstallState(
    val busySlug: String = "",
    val title: String = "",
    val progress: ModInstallProgress? = null,
    val message: String = "",
    val failed: Boolean = false,
    val doneAt: Long = 0L,
    /**
     * 装完之后查出来的依赖提示（必需 / 可选 / 冲突 / 已内置四类）。
     *
     * 放在这里而不是让页面自己去查：装完那一刻页面可能已经被销毁了，回来再查一次等于重复跑
     * 三次网络。没有值得说的事就是 null，页面据此决定画不画卡片。
     */
    val deps: DependencyPlan? = null,
) {
    val busy: Boolean get() = busySlug.isNotBlank()
}

/**
 * 进程级的模组安装任务：切页、切 tab、回到桌面都不会打断它，只有杀进程才停。
 *
 * 与桌面的 [io.github.huang404yan.platypus.ui.OneClickRunner] 同一个理由：
 * 页面里 rememberCoroutineScope() 起的协程会随页面离开组合树被取消，
 * 装到一半切去「实例」页，下载就断在原地，回来只剩一句半截进度。
 *
 * 同一时间只跑一个：正在装时再点别的安装按钮直接忽略，不去抢盘。
 */
internal object ModInstallRunner {

    private val _state = MutableStateFlow(ModInstallState())
    val state: StateFlow<ModInstallState> = _state.asStateFlow()

    private var job: TaskJob? = null
    private val flow = ModInstallFlow(AndroidServices.downloadPreferences)

    fun start(
        instanceDir: File,
        instanceName: String,
        slug: String,
        title: String,
        gameVersion: String,
        loader: LoaderKind,
        strings: UiStrings = UiStringsZhCn,
    ) {
        if (_state.value.busy) return
        _state.value = ModInstallState(busySlug = slug, title = title)
        job = AndroidTasks.launch {
            try {
                val done = withContext(Dispatchers.IO) {
                    flow.installBest(
                        instanceDir = GameDir(instanceDir.path),
                        slug = slug,
                        gameVersion = gameVersion.trim(),
                        loader = loader,
                        strings = strings,
                    ) { p: ModInstallProgress -> _state.update { it.copy(progress = p) } }
                }
                if (done !is Outcome.Ok) {
                    if (done is Outcome.Failed) {
                        AndroidTasks.recordFailure(
                            kind = TaskKind.OTHER,
                            title = title,
                            stage = done.reason.stage,
                            message = done.reason.message,
                            cause = done.reason.cause,
                            hint = done.reason.hint,
                        )
                    }
                    val why = if (done is Outcome.Failed) done.reason.message else strings.androidInstallCancelledWord
                    _state.update {
                        it.copy(
                            busySlug = "",
                            progress = null,
                            message = strings.androidInstallFailed(title, why),
                            failed = done is Outcome.Failed,
                            doneAt = System.currentTimeMillis(),
                        )
                    }
                    return@launch
                }
                val outcome = done.value
                val bytes = outcome.installed?.bytes ?: 0L
                // 装完顺手把四类依赖查齐：装之前不知道用户会装哪个版本，装完才有这份文件，
                // 而这张表就挂在 outcome.chosen 上。查不到不算安装失败，只是没提示。
                val deps = withContext(Dispatchers.IO) {
                    runCancellableCatching {
                        ModDependencyResolver.planFor(
                            root = outcome.chosen,
                            title = title,
                            source = ModrinthDependencySource(gameVersion.trim().ifBlank { null }, loader),
                            installedProjectIds = ModDependencyResolver.installedProjectIds(
                                ModScanner.modsDir(instanceDir.toFsPath()),
                                strings,
                            ),
                            strings = strings,
                        )
                    }.getOrNull()?.takeIf { it.worthShowing }
                }
                // 提示里只挑最该说的一句：前置最多（要用户动手），其次冲突（会直接崩），
                // 再往下才是可选与已内置 —— 它们在卡片里，不占这次的通知
                val extra = when {
                    deps == null -> if (outcome.requiredDependencies.isEmpty()) {
                        strings.androidInstallNothingExtra
                    } else {
                        strings.androidInstallNeedRequired(outcome.requiredDependencies.size)
                    }
                    deps.mods.isNotEmpty() ->
                        strings.androidInstallNeedDeps(deps.mods.count { it.depth > 0 })
                    deps.blocking.isNotEmpty() -> strings.androidInstallBlocking(deps.blocking.size)
                    deps.optional.isNotEmpty() -> strings.androidInstallOptional(deps.optional.size)
                    deps.embedded.isNotEmpty() -> strings.androidInstallEmbedded(deps.embedded.size)
                    else -> strings.androidInstallNothingExtra
                }
                // 切到别的页去了的人不会回来看这条 message，所以再浮一张卡。
                // 点卡去「下载 → 模组」，正好是他刚才点安装的那一栏。
                Notices.push(
                    title = strings.androidInstallDoneTitle(title),
                    body = strings.androidInstallDoneBody(instanceName, fmtBytes(bytes), extra),
                    goto = "DOWNLOAD|mods",
                )
                _state.update {
                    it.copy(
                        busySlug = "",
                        progress = null,
                        message = strings.androidInstallDoneMessage(
                            instance = instanceName,
                            title = title,
                            version = outcome.chosen.versionNumber,
                            size = fmtBytes(bytes),
                            extra = extra,
                        ),
                        failed = false,
                        doneAt = System.currentTimeMillis(),
                        deps = deps,
                    )
                }
            } catch (e: CancellationException) {
                // 取消是用户点的，不是故障：如实说出来，别留在「正在装」。
                _state.update {
                    it.copy(
                        busySlug = "",
                        progress = null,
                        message = strings.androidInstallCancelNote(title),
                        failed = false,
                        doneAt = System.currentTimeMillis(),
                    )
                }
                throw e
            } catch (e: Exception) {
                AndroidTasks.recordFailure(
                    kind = TaskKind.OTHER,
                    title = title,
                    stage = strings.androidTaskStageInstall,
                    message = e.message ?: e.toString(),
                    cause = e,
                )
                _state.update {
                    it.copy(
                        busySlug = "",
                        progress = null,
                        message = strings.androidInstallFailed(title, e.message ?: e.toString()),
                        failed = true,
                        doneAt = System.currentTimeMillis(),
                    )
                }
            }
        }
    }

    /**
     * 把已经查好的依赖树一次装齐。
     *
     * 和 [start] 共用同一个 busy 位：两条路都在往 mods/ 写盘，允许并行只会互相覆盖。
     * 单个失败不中断整棵树 —— 一个前置的版本被作者撤了，不该让其余九个白装。
     */
    fun startDeps(
        instanceDir: File,
        instanceName: String,
        plan: DependencyPlan,
        strings: UiStrings = UiStringsZhCn,
    ) {
        if (_state.value.busy) return
        if (plan.mods.isEmpty()) return
        _state.value = _state.value.copy(busySlug = "deps", title = strings.androidInstallDepsTitle)
        job = AndroidTasks.launch {
            try {
                val outcome = withContext(Dispatchers.IO) {
                    ModDependencyResolver.install(
                        gameDir = instanceDir.toFsPath(),
                        plan = plan,
                        onStep = { step -> _state.update { it.copy(message = step) } },
                        onProgress = { p: ModInstallProgress -> _state.update { it.copy(progress = p) } },
                        strings = strings,
                        preferences = AndroidServices.downloadPreferences,
                    )
                }
                val done = outcome.installed
                val failed = outcome.failed
                if (failed.isNotEmpty()) {
                    AndroidTasks.recordFailure(
                        kind = TaskKind.OTHER,
                        title = strings.androidInstallDepsTitle,
                        stage = strings.androidInstallDepsTitle,
                        message = failed.joinToString(" · ") { it.mod.title + ": " + it.reason },
                    )
                }
                val text = buildString {
                    if (done.isNotEmpty()) {
                        append(strings.androidInstallDepsInstalled(done.map { it.title }))
                    }
                    val failedText = strings.androidInstallDepsFailedList(
                        failed.map { it.mod.title to it.reason },
                    )
                    if (failedText.isNotEmpty()) {
                        if (isNotEmpty()) append(" ")
                        append(failedText)
                    }
                    if (failed.isEmpty()) append(strings.androidInstallDepsAllDone)
                }
                Notices.push(
                    title = if (failed.isEmpty()) {
                        strings.androidInstallDepsDoneTitle
                    } else {
                        strings.androidInstallDepsPartialTitle
                    },
                    body = text,
                    goto = "DOWNLOAD|mods",
                )
                _state.update {
                    it.copy(
                        busySlug = "",
                        progress = null,
                        message = strings.androidInstallDepsMessage(instanceName, text),
                        failed = failed.isNotEmpty(),
                        doneAt = System.currentTimeMillis(),
                        // 装完的那批不再需要提示；有失败的把它们留在卡片里，用户能再点一次
                        deps = if (failed.isEmpty()) null else plan.copy(
                            mods = failed.map { it.mod },
                            skipped = emptyList(),
                            optional = emptyList(),
                            blocking = emptyList(),
                            embedded = emptyList(),
                        ),
                    )
                }
            } catch (e: CancellationException) {
                _state.update {
                    it.copy(
                        busySlug = "",
                        progress = null,
                        message = strings.androidInstallDepsCancelled,
                        failed = false,
                        doneAt = System.currentTimeMillis(),
                    )
                }
                throw e
            } catch (e: Exception) {
                AndroidTasks.recordFailure(
                    kind = TaskKind.OTHER,
                    title = strings.androidInstallDepsTitle,
                    stage = strings.androidTaskStageInstall,
                    message = e.message ?: e.toString(),
                    cause = e,
                )
                _state.update {
                    it.copy(
                        busySlug = "",
                        progress = null,
                        message = strings.androidInstallDepsFailed(e.message ?: e.toString()),
                        failed = true,
                        doneAt = System.currentTimeMillis(),
                    )
                }
            }
        }
    }

    fun cancel() {
        if (!_state.value.busy) return
        job?.cancel()
        job = null
    }

    /** 校验没过时把话说清楚；不动正在跑的任务。 */
    fun hint(text: String) {
        if (_state.value.busy) return
        _state.value = _state.value.copy(message = text, failed = true)
    }

    /** 用户把卡片关掉：只清提示，不动正在跑的任务。 */
    fun dismissDeps() {
        _state.value = _state.value.copy(deps = null)
    }
}

/** 光影 / 资源包安装的进度状态，字段含义同 [ModInstallState]。 */
internal data class PackInstallState(
    val busySlug: String = "",
    val title: String = "",
    val progress: PackInstallProgress? = null,
    val message: String = "",
    val failed: Boolean = false,
    val doneAt: Long = 0L,
) {
    val busy: Boolean get() = busySlug.isNotBlank()
}

/** 进程级的光影 / 资源包安装任务，理由同 [ModInstallRunner]。 */
internal object PackInstallRunner {

    private val _state = MutableStateFlow(PackInstallState())
    val state: StateFlow<PackInstallState> = _state.asStateFlow()

    private var job: TaskJob? = null

    fun start(
        instanceDir: File,
        instanceName: String,
        slug: String,
        title: String,
        gameVersion: String?,
        kind: PackKind,
        strings: UiStrings = UiStringsZhCn,
    ) {
        if (_state.value.busy) return
        _state.value = PackInstallState(busySlug = slug, title = title)
        job = AndroidTasks.launch {
            try {
                when (val done = withContext(Dispatchers.IO) {
                    PackInstaller.install(
                        instanceDir.toFsPath(),
                        slug,
                        gameVersion,
                        kind,
                        strings = strings,
                        preferences = AndroidServices.downloadPreferences,
                    ) { p: PackInstallProgress ->
                        _state.update { it.copy(progress = p) }
                    }
                }) {
                    is Outcome.Ok -> {
                        val result = done.value
                        Notices.push(
                            title = strings.androidInstallDoneTitle(result.entry.fileName),
                            body = strings.androidPackInstallDoneBody(
                                instanceName,
                                fmtBytes(result.downloadedBytes),
                            ),
                            goto = "DOWNLOAD|packs",
                        )
                        _state.update {
                            it.copy(
                                busySlug = "",
                                progress = null,
                                message = strings.androidPackInstallDoneMessage(
                                    instance = instanceName,
                                    file = result.entry.fileName,
                                    version = result.version,
                                    size = fmtBytes(result.downloadedBytes),
                                ),
                                failed = false,
                                doneAt = System.currentTimeMillis(),
                            )
                        }
                    }
                    is Outcome.Failed -> {
                        AndroidTasks.recordFailure(
                            kind = TaskKind.MODPACK,
                            title = title,
                            stage = done.reason.stage,
                            message = done.reason.message,
                            cause = done.reason.cause,
                            hint = done.reason.hint,
                        )
                        _state.update {
                            it.copy(
                                busySlug = "",
                                progress = null,
                                message = strings.androidInstallFailed(title, done.reason.message),
                                failed = true,
                                doneAt = System.currentTimeMillis(),
                            )
                        }
                    }
                    Outcome.Cancelled -> _state.update {
                        it.copy(
                            busySlug = "",
                            progress = null,
                            message = strings.androidInstallCancelNote(title),
                            failed = false,
                            doneAt = System.currentTimeMillis(),
                        )
                    }
                }
            } catch (e: CancellationException) {
                _state.update {
                    it.copy(
                        busySlug = "",
                        progress = null,
                        message = strings.androidInstallCancelNote(title),
                        failed = false,
                        doneAt = System.currentTimeMillis(),
                    )
                }
                throw e
            } catch (e: Exception) {
                AndroidTasks.recordFailure(
                    kind = TaskKind.MODPACK,
                    title = title,
                    stage = strings.androidTaskStageInstall,
                    message = e.message ?: e.toString(),
                    cause = e,
                )
                _state.update {
                    it.copy(
                        busySlug = "",
                        progress = null,
                        message = strings.androidInstallFailed(title, e.message ?: e.toString()),
                        failed = true,
                        doneAt = System.currentTimeMillis(),
                    )
                }
            }
        }
    }

    fun cancel() {
        if (!_state.value.busy) return
        job?.cancel()
        job = null
    }

    fun hint(text: String) {
        if (_state.value.busy) return
        _state.value = _state.value.copy(message = text, failed = true)
    }
}

/** 服务端下载与安装的进度状态，字段含义同 [ModInstallState]。 */
internal data class ServerInstallState(
    val busy: Boolean = false,
    val progress: ServerInstallProgress? = null,
    val message: String = "",
    val failed: Boolean = false,
    val doneAt: Long = 0L,
    /** 这一次装完的结果；页面拿它去登记，也拿目录去重。 */
    val result: ServerInstaller.ServerInstallResult? = null,
) {
    /** 装好的那个服务端目录（绝对路径）；没装成为空串。 */
    val doneDir: String get() = result?.dir?.text.orEmpty()
}

/**
 * 进程级的服务端下载任务，理由同 [ModInstallRunner]。
 *
 * 安卓上只走原版 / Paper / Fabric 三条路：Forge 与 NeoForge 要起一个 java 子进程跑安装器，
 * 手机上既没有现成的 java 也没有起子进程的余地，那两种加载器在安卓界面上不出现。
 */
internal object ServerInstallRunner {

    private val _state = MutableStateFlow(ServerInstallState())
    val state: StateFlow<ServerInstallState> = _state.asStateFlow()

    private var job: TaskJob? = null

    fun start(
        targetDir: FsPath,
        versionId: String,
        loader: ServerLoader,
        memoryMb: Int,
        strings: UiStrings = UiStringsZhCn,
    ) {
        if (_state.value.busy) return
        _state.value = ServerInstallState(
            busy = true,
            message = strings.androidServerInstallPreparing(loader.kind.labelOf(strings), versionId),
        )
        job = AndroidTasks.launch {
            try {
                when (
                    val done = withContext(Dispatchers.IO) {
                        ServerInstaller.install(
                            targetDir = targetDir,
                            versionId = versionId,
                            loader = loader,
                            memoryMb = memoryMb,
                            onProgress = { p: ServerInstallProgress ->
                                _state.update { it.copy(progress = p, message = p.detail.ifBlank { it.message }) }
                            },
                            preferences = AndroidServices.downloadPreferences,
                        )
                    }
                ) {
                    is Outcome.Ok -> {
                        val result = done.value
                        Notices.push(
                            title = strings.androidServerInstallDoneTitle,
                            body = result.summary(strings),
                            goto = "DOWNLOAD|server",
                        )
                        _state.update {
                            it.copy(
                                busy = false,
                                progress = null,
                                message = result.summary(strings),
                                failed = false,
                                doneAt = System.currentTimeMillis(),
                                result = result,
                            )
                        }
                    }

                    is Outcome.Failed -> {
                        AndroidTasks.recordFailure(
                            kind = TaskKind.SERVER,
                            title = versionId,
                            stage = done.reason.stage,
                            message = done.reason.message,
                            cause = done.reason.cause,
                            hint = done.reason.hint,
                        )
                        _state.update {
                            val hint = done.reason.hint?.trim().orEmpty()
                            it.copy(
                                busy = false,
                                progress = null,
                                message = strings.androidServerInstallFailed(
                                    if (hint.isEmpty()) {
                                        done.reason.message
                                    } else {
                                        done.reason.message + " " + hint
                                    },
                                ),
                                failed = true,
                                doneAt = System.currentTimeMillis(),
                            )
                        }
                    }

                    // 实际 install 遇到取消是直接抛，这个分支只为穷尽三态。
                    Outcome.Cancelled -> _state.update {
                        it.copy(
                            busy = false,
                            progress = null,
                            message = strings.androidServerInstallCancelled,
                            failed = false,
                            doneAt = System.currentTimeMillis(),
                        )
                    }
                }
            } catch (e: CancellationException) {
                _state.update {
                    it.copy(
                        busy = false,
                        progress = null,
                        message = strings.androidServerInstallCancelled,
                        failed = false,
                        doneAt = System.currentTimeMillis(),
                    )
                }
                throw e
            } catch (e: Exception) {
                AndroidTasks.recordFailure(
                    kind = TaskKind.SERVER,
                    title = versionId,
                    stage = strings.androidTaskStageInstall,
                    message = e.message ?: e.toString(),
                    cause = e,
                )
                _state.update {
                    it.copy(
                        busy = false,
                        progress = null,
                        message = strings.androidServerInstallFailed(e.message ?: e.toString()),
                        failed = true,
                        doneAt = System.currentTimeMillis(),
                    )
                }
            }
        }
    }

    fun cancel() {
        if (!_state.value.busy) return
        job?.cancel()
        job = null
    }

    fun hint(text: String) {
        if (_state.value.busy) return
        _state.value = _state.value.copy(message = text, failed = true)
    }
}
