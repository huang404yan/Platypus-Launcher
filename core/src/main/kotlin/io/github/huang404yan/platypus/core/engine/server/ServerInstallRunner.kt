package io.github.huang404yan.platypus.core.engine.server

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.install.ServerEntry
import io.github.huang404yan.platypus.core.engine.install.ServerInstallProgress
import io.github.huang404yan.platypus.core.engine.install.ServerInstaller
import io.github.huang404yan.platypus.core.engine.install.ServerInstaller.ServerInstallResult
import io.github.huang404yan.platypus.core.engine.install.ServerLoader
import io.github.huang404yan.platypus.core.engine.install.ServerRepository
import io.github.huang404yan.platypus.core.engine.install.serverEntryOf
import io.github.huang404yan.platypus.core.engine.task.TaskCenter
import io.github.huang404yan.platypus.core.engine.task.labelOf
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * 服务端下载/安装这条链的窄入口。
 *
 * 页面只认这份状态与动作；真实实现由 core 提供，测试可以注入假实现。
 */
interface ServerInstallRunner {
    val state: StateFlow<ServerState>

    fun start(
        targetDir: FsPath,
        versionId: String,
        loader: ServerLoader,
        memoryMb: Int,
        manifest: VersionManifest?,
        javaPath: String? = null,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        /**
         * 装完后自动登记的仓库。给了就在下载任务里落盘（用户已经切走也照落）；
         * 2026-12-26 BF-09：以前靠 ServerPage 的组合效应登记，人不在那页就登记不上。
         */
        registry: ServerRepository? = null,
    )

    fun cancel()

    /** 输入校验没过时只改一句话，不动阶段。 */
    fun hint(text: String)
}

/** 桌面默认实现：仍是进程级的 [ServerRunner]；测试应从组合根或页面参数注入假实现。 */
fun defaultServerInstallRunner(): ServerInstallRunner = ServerRunner


/**
 * 服务端下载的三个阶段。
 *
 * [Finished] 与 [Failed] 分开而不是靠一句 message：下载成功之后要给出可点的东西
 * （打开目录、看开服脚本），失败时则要留住「卡在哪一步」。
 */
sealed interface ServerPhase {
    data object Idle : ServerPhase
    data object Running : ServerPhase
    data class Finished(val result: ServerInstallResult) : ServerPhase
    data class Failed(val message: String) : ServerPhase
}

/** 服务端页在界面上的全部可读状态。 */
data class ServerState(
    val phase: ServerPhase = ServerPhase.Idle,
    val progress: ServerInstallProgress? = null,
    val message: String = "",
)

/**
 * 进程级的服务端下载任务。
 *
 * 和 [OneClickRunner] 同一个理由：页面里的 rememberCoroutineScope 会随页面离开组合树
 * 被取消。服务端 jar 有几十 MB，装到一半切去看实例就得从头再来一次。
 */
object ServerRunner : ServerInstallRunner {

    // 槽位被占时那句人话走 UiText.SERVER_BUSY，与一键安装那边保持同一种说法。

    private val _state = MutableStateFlow(ServerState())
    override val state: StateFlow<ServerState> = _state.asStateFlow()

    // 作用域与槽位都交给 TaskCenter：原来这里自己建过一个后台作用域，
    // 与一键安装、整合包导入那两份一字不差，并发上限也就各自写死了一遍。
    /** 同一时间只跑一个；正在跑时再点按钮说一句人话。 */
    override fun start(
        targetDir: FsPath,
        versionId: String,
        loader: ServerLoader,
        memoryMb: Int,
        manifest: VersionManifest?,
        javaPath: String?,
        // ServerRunner 是 object，拿不到 CompositionLocal，所以语言从调用方传进来。
        strings: UiStrings,
        preferences: DownloadPreferences,
        registry: ServerRepository?,
    ) {
        if (_state.value.phase is ServerPhase.Running) {
            hint(strings[UiText.SERVER_BUSY])
            return
        }
        _state.value = ServerState(
            phase = ServerPhase.Running,
            message = strings.serverPreparingLine(loader.kind.labelOf(strings), versionId),
        )
        // 服务端安装占 SERVER 这一个槽位，与一键安装、整合包导入共用同一份并发上限。
        val opened = TaskCenter.open(
            TaskCenter.SERVER,
            title = strings.serverTaskTitle(loader.kind.labelOf(strings), versionId),
            strings = strings,
        ) {
            try {
                when (
                    val done = ServerInstaller.install(
                        targetDir = targetDir,
                        versionId = versionId,
                        loader = loader,
                        manifest = manifest,
                        memoryMb = memoryMb,
                        javaPath = javaPath,
                        onProgress = { step ->
                            _state.update { current ->
                                current.copy(
                                    progress = step,
                                    message = if (step.detail.isNotBlank()) step.detail else current.message,
                                )
                            }
                        },
                        strings = strings,
                        preferences = preferences,
                    )
                ) {
                    is Outcome.Ok -> {
                        val result = done.value
                        // 2026-12-26 BF-09：登记在下载任务里做，不依赖 ServerPage 还在不在组合里 ——
                        // 装完之后用户可能已经切到「联机 → 服务器」，那边以前检测不到新装的服务端、
                        // 还提示「去下载 → 服务端」。先落盘再置 Finished：页面看到 Finished 时列表已经能读到。
                        if (registry != null) {
                            when (val saved = persistServerRegistry(registry, serverEntryOf(result, memoryMb = memoryMb, javaPath = javaPath))) {
                                is Outcome.Ok -> Unit
                                is Outcome.Failed -> _state.update {
                                    it.copy(message = strings.serverRegistrySaveFailed(saved.reason.message))
                                }
                                Outcome.Cancelled -> Unit
                            }
                        }
                        _state.update {
                            it.copy(
                                phase = ServerPhase.Finished(result),
                                progress = null,
                                message = result.summary(strings),
                            )
                        }
                    }

                    is Outcome.Failed -> _state.update {
                        it.copy(
                            phase = ServerPhase.Failed(describeFailure(done.reason.message, done.reason.hint)),
                            progress = null,
                        )
                    }

                    // 取消不是失败：界面回到空闲，进度条停掉，别画红叉。
                    // 实际上 [ServerInstaller.install] 遇到取消是直接抛，这个分支只为穷尽三态。
                    Outcome.Cancelled -> _state.update {
                        it.copy(
                            phase = ServerPhase.Idle,
                            progress = null,
                            message = strings[UiText.SERVER_CANCELLED],
                        )
                    }
                }
            } catch (e: CancellationException) {
                // 取消也要说出来：留在 Running 会一直转进度条，看着像卡死
                _state.update {
                    it.copy(
                        phase = ServerPhase.Idle,
                        progress = null,
                        message = strings[UiText.SERVER_CANCELLED],
                    )
                }
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        phase = ServerPhase.Failed(e.message ?: e.toString()),
                        progress = null,
                    )
                }
            }
        }
        // 拿不到槽位：撤回刚摆出的 Running，否则界面会一直转进度条、取消按钮也停不下来。
        if (!opened) {
            _state.update {
                it.copy(phase = ServerPhase.Idle, progress = null, message = strings[UiText.SERVER_BUSY])
            }
        }
    }

    override fun cancel() {
        if (_state.value.phase !is ServerPhase.Running) return
        TaskCenter.cancel(TaskCenter.SERVER)
    }

    /** 输入校验没过时只改一句话，不动阶段。 */
    override fun hint(text: String) {
        _state.update { it.copy(message = text) }
    }
}

private const val SERVER_REGISTRY_STAGE = "server-registry"

private const val SERVER_MEMORY_STAGE = "server-memory"

/** 目录串归一：登记里存的与界面上拿到的可能差在斜杠方向、尾斜杠与大小写。 */
private fun normalizedServerDir(text: String): String =
    text.replace('\\', '/').trimEnd('/').lowercase()

/** 已装服务端当前登记的内存；没登记（接管来的目录）返回 null。 */
suspend fun registeredServerMemory(repo: ServerRepository, dir: FsPath): Int? =
    (loadServerRegistry(repo) as? Outcome.Ok)?.value
        ?.firstOrNull { normalizedServerDir(it.directory) == normalizedServerDir(dir.text) }
        ?.memoryMb

/**
 * 改一个已装服务端的内存：启动脚本（或 Forge / NeoForge 的 user_jvm_args.txt）里的
 * -Xmx 连登记一起换掉。失败走 [Outcome.Failed]，不抛异常。
 *
 * 服务端正在跑时不要调（配置面板的规矩①）：盘上的文件运行中的进程不读，
 * 改了也只会让人以为「没生效」。
 */
suspend fun changeServerMemory(
    repo: ServerRepository,
    dir: FsPath,
    memoryMb: Int,
    strings: UiStrings = UiStringsZhCn,
): Outcome<Int> = withContext(Dispatchers.IO) {
    val memory = memoryMb.coerceIn(512, 32768)
    val script = listOf("start.bat", "start.sh")
        .map { dir.child(it) }
        .firstOrNull { LocalFiles.isFile(it) }
    val userJvm = dir.child("user_jvm_args.txt")
    val rewritten = when {
        script != null -> rewriteScriptMemory(script, memory)
        LocalFiles.isFile(userJvm) -> rewriteUserJvmMemory(userJvm, memory)
        else -> null
    }
    if (rewritten != true) {
        return@withContext Outcome.Failed(
            FailureReason(
                stage = SERVER_MEMORY_STAGE,
                message = strings[if (rewritten == false) UiText.SERVERCFG_MEMORY_NO_XMX else UiText.SERVERCFG_MEMORY_NO_SCRIPT],
            ),
        )
    }
    val entry = (loadServerRegistry(repo) as? Outcome.Ok)?.value
        ?.firstOrNull { normalizedServerDir(it.directory) == normalizedServerDir(dir.text) }
    if (entry != null && entry.memoryMb != memory) {
        repo.save(entry.copy(memoryMb = memory))
    }
    Outcome.Ok(memory)
}

/** 把启动脚本里的 -Xms / -Xmx 换成新值；脚本里没有 -Xmx 时返回 false。 */
private fun rewriteScriptMemory(script: FsPath, memory: Int): Boolean {
    val text = (LocalFiles.readText(script) as? Outcome.Ok)?.value ?: return false
    if (!text.contains(Regex("-Xmx\\d+[KMGmgM]?"))) return false
    val minMemory = (memory / 2).coerceAtLeast(512)
    val updated = text
        .replace(Regex("-Xms\\d+[KMGmgM]?"), "-Xms" + minMemory + "M")
        .replace(Regex("-Xmx\\d+[KMGmgM]?"), "-Xmx" + memory + "M")
    return updated == text || LocalFiles.writeText(script, updated) is Outcome.Ok
}

/** user_jvm_args.txt：替换第一条未注释的 -Xmx 行，没有就在文件尾补一行。 */
private fun rewriteUserJvmMemory(file: FsPath, memory: Int): Boolean {
    val text = (LocalFiles.readText(file) as? Outcome.Ok)?.value ?: return false
    val lines = text.split("\n").toMutableList()
    val idx = lines.indexOfFirst { it.trimStart().startsWith("-Xmx") }
    if (idx >= 0) lines[idx] = "-Xmx" + memory + "M" else lines.add("-Xmx" + memory + "M")
    val joined = lines.joinToString("\n")
    return joined == text || LocalFiles.writeText(file, joined) is Outcome.Ok
}

suspend fun loadServerRegistry(repo: ServerRepository): Outcome<List<ServerEntry>> =
    try {
        Outcome.Ok(withContext(Dispatchers.IO) { repo.list() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Outcome.Failed(
            FailureReason(
                stage = SERVER_REGISTRY_STAGE,
                message = e.message ?: e.javaClass.simpleName,
            ),
        )
    }

suspend fun persistServerRegistry(repo: ServerRepository, entry: ServerEntry): Outcome<Unit> =
    try {
        withContext(Dispatchers.IO) { repo.save(entry) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Outcome.Failed(
            FailureReason(
                stage = SERVER_REGISTRY_STAGE,
                message = e.message ?: e.javaClass.simpleName,
            ),
        )
    }

private fun describeFailure(message: String, hint: String?): String =
    if (hint.isNullOrBlank()) message else message + " " + hint
