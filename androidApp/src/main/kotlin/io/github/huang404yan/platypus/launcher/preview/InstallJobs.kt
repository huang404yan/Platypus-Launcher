package io.github.huang404yan.platypus.launcher.preview

import io.github.huang404yan.platypus.core.contract.GameDir
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.mod.ModInstallProgress
import io.github.huang404yan.platypus.core.contract.task.TaskJob
import io.github.huang404yan.platypus.core.engine.install.ServerInstallProgress
import io.github.huang404yan.platypus.core.engine.install.ServerInstaller
import io.github.huang404yan.platypus.core.engine.install.ServerLoader
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.mods.ModInstallFlow
import io.github.huang404yan.platypus.core.engine.packs.PackInstallProgress
import io.github.huang404yan.platypus.core.engine.packs.PackInstaller
import io.github.huang404yan.platypus.core.engine.packs.PackKind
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
    private val flow = ModInstallFlow()

    fun start(
        instanceDir: File,
        instanceName: String,
        slug: String,
        title: String,
        gameVersion: String,
        loader: LoaderKind,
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
                    ) { p: ModInstallProgress -> _state.update { it.copy(progress = p) } }
                }
                if (done !is Outcome.Ok) {
                    val why = if (done is Outcome.Failed) done.reason.message else "已取消"
                    _state.update {
                        it.copy(
                            busySlug = "",
                            progress = null,
                            message = "装 " + title + " 失败：" + why,
                            failed = done is Outcome.Failed,
                            doneAt = System.currentTimeMillis(),
                        )
                    }
                    return@launch
                }
                val outcome = done.value
                val bytes = outcome.installed?.bytes ?: 0L
                val extra = if (outcome.requiredDependencies.isEmpty()) {
                    "。"
                } else {
                    "。还差 " + outcome.requiredDependencies.size + " 个前置模组，需要自己再装。"
                }
                // 切到别的页去了的人不会回来看这条 message，所以再浮一张卡。
                // 点卡去「下载 → 模组」，正好是他刚才点安装的那一栏。
                Notices.push(
                    title = "装好了：" + title,
                    body = "已放进 " + instanceName + "，" + fmtBytes(bytes) + extra,
                    goto = "DOWNLOAD|mods",
                )
                _state.update {
                    it.copy(
                        busySlug = "",
                        progress = null,
                        message = "已装进 " + instanceName + "：" + title + " " +
                            outcome.chosen.versionNumber + "（" + fmtBytes(bytes) + "）" + extra,
                        failed = false,
                        doneAt = System.currentTimeMillis(),
                    )
                }
            } catch (e: CancellationException) {
                // 取消是用户点的，不是故障：如实说出来，别留在「正在装」。
                _state.update {
                    it.copy(
                        busySlug = "",
                        progress = null,
                        message = "已取消安装 " + title + "。已经下完的文件留在盘上，再点一次会跳过校验通过的部分。",
                        failed = false,
                        doneAt = System.currentTimeMillis(),
                    )
                }
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        busySlug = "",
                        progress = null,
                        message = "装 " + title + " 失败：" + (e.message ?: e.toString()),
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
    ) {
        if (_state.value.busy) return
        _state.value = PackInstallState(busySlug = slug, title = title)
        job = AndroidTasks.launch {
            try {
                when (val done = withContext(Dispatchers.IO) {
                    PackInstaller.install(instanceDir.toFsPath(), slug, gameVersion, kind) { p: PackInstallProgress ->
                        _state.update { it.copy(progress = p) }
                    }
                }) {
                    is Outcome.Ok -> {
                        val result = done.value
                        Notices.push(
                            title = "装好了：" + result.entry.fileName,
                            body = "已放进 " + instanceName + "，" + fmtBytes(result.downloadedBytes) + "。",
                            goto = "DOWNLOAD|packs",
                        )
                        _state.update {
                            it.copy(
                                busySlug = "",
                                progress = null,
                                message = "已装进 " + instanceName + "：" + result.entry.fileName + "（" +
                                    result.version + "，" + fmtBytes(result.downloadedBytes) + "）",
                                failed = false,
                                doneAt = System.currentTimeMillis(),
                            )
                        }
                    }
                    is Outcome.Failed -> _state.update {
                        it.copy(
                            busySlug = "",
                            progress = null,
                            message = "装 " + title + " 失败：" + done.reason.message,
                            failed = true,
                            doneAt = System.currentTimeMillis(),
                        )
                    }
                    Outcome.Cancelled -> _state.update {
                        it.copy(
                            busySlug = "",
                            progress = null,
                            message = "已取消安装 " + title + "。已经下完的文件留在盘上，再点一次会跳过校验通过的部分。",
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
                        message = "已取消安装 " + title + "。已经下完的文件留在盘上，再点一次会跳过校验通过的部分。",
                        failed = false,
                        doneAt = System.currentTimeMillis(),
                    )
                }
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        busySlug = "",
                        progress = null,
                        message = "装 " + title + " 失败：" + (e.message ?: e.toString()),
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
    ) {
        if (_state.value.busy) return
        _state.value = ServerInstallState(
            busy = true,
            message = "正在准备 " + loader.kind.label + " 服务端（" + versionId + "）…",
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
                        ) { p: ServerInstallProgress ->
                            _state.update { it.copy(progress = p, message = p.detail.ifBlank { it.message }) }
                        }
                    }
                ) {
                    is Outcome.Ok -> {
                        val result = done.value
                        Notices.push(
                            title = "服务端装好了",
                            body = result.summary,
                            goto = "DOWNLOAD|server",
                        )
                        _state.update {
                            it.copy(
                                busy = false,
                                progress = null,
                                message = result.summary,
                                failed = false,
                                doneAt = System.currentTimeMillis(),
                                result = result,
                            )
                        }
                    }

                    is Outcome.Failed -> _state.update {
                        val hint = done.reason.hint?.trim().orEmpty()
                        it.copy(
                            busy = false,
                            progress = null,
                            message = "装服务端失败：" + if (hint.isEmpty()) {
                                done.reason.message
                            } else {
                                done.reason.message + " " + hint
                            },
                            failed = true,
                            doneAt = System.currentTimeMillis(),
                        )
                    }

                    // 实际 install 遇到取消是直接抛，这个分支只为穷尽三态。
                    Outcome.Cancelled -> _state.update {
                        it.copy(
                            busy = false,
                            progress = null,
                            message = "已取消。下了一半的文件留在盘上，再点一次会接着下。",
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
                        message = "已取消。下了一半的文件留在盘上，再点一次会接着下。",
                        failed = false,
                        doneAt = System.currentTimeMillis(),
                    )
                }
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        busy = false,
                        progress = null,
                        message = "装服务端失败：" + (e.message ?: e.toString()),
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
