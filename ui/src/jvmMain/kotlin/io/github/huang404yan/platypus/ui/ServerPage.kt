package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.install.ServerRepository
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.install.ServerInstallProgress
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.platform.fs.toFile
import io.github.huang404yan.platypus.core.engine.install.ServerInstaller
import io.github.huang404yan.platypus.core.engine.install.ServerInstaller.ServerInstallResult
import io.github.huang404yan.platypus.core.engine.install.ServerEntry
import io.github.huang404yan.platypus.core.engine.install.ServerKind
import io.github.huang404yan.platypus.core.engine.install.ServerLoader
import io.github.huang404yan.platypus.core.engine.install.serverEntryOf
import io.github.huang404yan.platypus.core.engine.install.VanillaInstaller
import io.github.huang404yan.platypus.core.engine.install.VersionManifestCache
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.version.ManifestVersion
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import io.github.huang404yan.platypus.core.engine.version.VersionScope
import io.github.huang404yan.platypus.core.engine.version.VersionType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.contract.system.SystemShell
import io.github.huang404yan.platypus.core.engine.server.ServerConsoleState
import io.github.huang404yan.platypus.core.engine.server.ServerBackup
import io.github.huang404yan.platypus.core.engine.server.ServerRuntime
import io.github.huang404yan.platypus.core.engine.server.ServerSchedule
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames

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
internal object ServerRunner : ServerInstallRunner {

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

internal suspend fun loadServerRegistry(repo: ServerRepository): Outcome<List<ServerEntry>> =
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

internal suspend fun persistServerRegistry(repo: ServerRepository, entry: ServerEntry): Outcome<Unit> =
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

/**
 * 「下载 / 服务端」页：下一个能直接开的服务端，并把它变成双击能开的样子。
 *
 * 五种加载器各有各的路子（原版拿 Mojang 的 server.jar、Paper 拿 fill.papermc.io 的构建、
 * Fabric 用 meta 现成的 server jar、Forge 与 NeoForge 跑各自的 installer），差异都收在
 * [ServerInstaller] 里，这一页只负责选参数与显示进度。
 *
 * 装完自动写进服务端登记（[ServerEntry]），下次进来在列表里还看得见 —— 但刻意不给
 * 「启动」按钮：开服是长驻进程，要接控制台输入输出，属于另一件事。
 *
 * 为什么不复用 [DownloadsPage]：那边一整套是「装进游戏目录并登记成实例」，
 * 服务端不登记实例、不装 Java、也不共享 versions/ 布局，共用只会两边都变成 if。
 */
@Composable
fun ServerPage(
    initialGameRoot: String? = null,
    backend: LauncherBackend? = null,
    serverInstallRunner: ServerInstallRunner = defaultServerInstallRunner(),
) {
    ServerPageContent(initialGameRoot, backend, serverInstallRunner, initialManifest = null)
}

@Composable
internal fun ServerPageContent(
    initialGameRoot: String? = null,
    backend: LauncherBackend? = null,
    serverInstallRunner: ServerInstallRunner = defaultServerInstallRunner(),
    initialManifest: VersionManifest? = null,
) {
    val strings = LocalUiStrings.current
    val downloadPrefs = LocalDownloadPreferences.current
    // 运行时由装配根经 LauncherBackend 注入；backend 为空（预览/无后端渲染）时本次组合自建一份。
    val runtime = remember(backend) { backend?.serverRuntime ?: ServerRuntime() }
    val state = serverInstallRunner.state.collectAsState().value
    val running = state.phase is ServerPhase.Running
    // 服务端的运行态是另一条流：下载安装是一次性任务，开服是长驻进程，
    // 两者的生命周期与「能不能重复点」完全不同。
    val console = runtime.state.collectAsState().value

    // 默认落在游戏目录旁边的 server/，不和 .minecraft 混在一起
    var dirText by remember { mutableStateOf(defaultServerDir(initialGameRoot)) }
    var versionText by remember { mutableStateOf("") }
    var memoryText by remember { mutableStateOf(ServerInstaller.DEFAULT_MEMORY_MB.toString()) }
var filterText by rememberSaveable { mutableStateOf("") }
var versionScope by rememberSaveable(stateSaver = VersionScopeSaver) { mutableStateOf(VersionScope()) }
    var manifest by remember { mutableStateOf(initialManifest) }
    var manifestError by remember { mutableStateOf<String?>(null) }
    // 用缓存时的一句说明；不是错误，列表照样能挑能装。
    var manifestNotice by remember { mutableStateOf("") }
    // 选目录失败时的提示（弹不出选择窗口这类）。取消与成功都不写。
    var dirError by remember { mutableStateOf("") }
    var loadingManifest by remember { mutableStateOf(false) }

    // 加载器：默认原版。Forge / NeoForge 要跑安装器，得先有一个 Java。
    var kind by remember { mutableStateOf(ServerKind.VANILLA) }
    var loaderVersion by remember { mutableStateOf("") }
    var javaList by remember { mutableStateOf<List<JavaRuntime>>(emptyList()) }
    var javaPath by remember { mutableStateOf<String?>(null) }
    var javaError by remember { mutableStateOf("") }
    var loadingJava by remember { mutableStateOf(false) }

    LaunchedEffect(kind) {
        // 换加载器时输入框里的旧值就没意义了（"196" 对 Fabric 是错的）
        loaderVersion = ""
    }

    suspend fun detectJava() {
        val service = backend?.javaRuntimes
        if (service == null) {
            javaError = strings[UiText.SERVER_NO_BACKEND_JAVA]
            return
        }
        if (loadingJava) return
        loadingJava = true
        javaError = ""
        try {
            val found = withContext(Dispatchers.IO) { service.detect() }
            javaList = found
            // 挑一个能用的：优先 17 及以上（1.17 之后的服务端安装器要 16+），
            // 没有再取主版本最大的那个 —— 老版本 Forge 反而要 Java 8，让用户自己改。
            javaPath = javaPath?.takeIf { picked -> found.any { it.path == picked } }
                ?: found.filter { it.majorVersion >= 17 }.maxByOrNull { it.majorVersion }?.path
                ?: found.maxByOrNull { it.majorVersion }?.path
        } catch (t: CancellationException) {
            throw t
        } catch (t: Throwable) {
            javaError = t.message ?: t::class.simpleName ?: strings[UiText.SERVER_DETECT_JAVA_FAILED]
        } finally {
            loadingJava = false
        }
    }

    val javaScope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (javaList.isEmpty()) detectJava()
    }

    // 装过的服务端登记：进页面先读一次，装完再刷新
    var entries by remember { mutableStateOf<List<ServerEntry>>(emptyList()) }
    // 本次启动用的内存。登记时写它而不是读输入框：用户装完之后可能已经改了输入框，
    // 而已经装好的那个服务端用的还是当时那个值。
    var lastMemoryMb by remember { mutableStateOf(ServerInstaller.DEFAULT_MEMORY_MB) }
    var registryNotice by remember { mutableStateOf("") }
    var registryError by remember { mutableStateOf("") }

    // —— 备份与定时（2026-12-03 加）——
    /** 当前编辑的那份策略。进页面时从登记里读，换服务端时跟着换。 */
    var schedulePolicy by remember { mutableStateOf(ServerSchedule.Policy()) }
    /** 备份目录里已有几份；只用于显示。 */
    var existingBackups by remember { mutableStateOf(0) }
    /** 正在备份：按钮置灰，避免同一条连点两次打出两份。 */
    var backingUp by remember { mutableStateOf(false) }
    /** 备份结果那一行说明；成功与失败共用，靠 [backupNoticeIsError] 分颜色。 */
    var backupNotice by remember { mutableStateOf("") }
    var backupNoticeIsError by remember { mutableStateOf(false) }
    /** 每台服务端各自的保留份数。暂时跟登记里的策略无关，只影响这一台。 */
    val scheduleKeep = ServerBackup.DEFAULT_KEEP
    /** 备份与定时的目标目录；空 = 还没明确选中，多台且无运行会话时不替用户猜第一台。 */
    var scheduleDir by remember { mutableStateOf("") }

    suspend fun reloadEntries() {
        val repo = backend?.servers
        if (repo == null) {
            registryError = strings[UiText.SERVER_NO_BACKEND_REGISTRY]
            return
        }
        when (val loaded = loadServerRegistry(repo)) {
            is Outcome.Ok -> {
                entries = loaded.value
                registryError = ""
            }
            is Outcome.Failed -> {
                entries = emptyList()
                registryError = strings.serverRegistryReadFailed(loaded.reason.message)
            }
            Outcome.Cancelled -> return
        }
    }

    LaunchedEffect(Unit) { reloadEntries() }

    // 策略与备份份数只跟着明确的目标走：显式选过的 > 正在跑的 > 唯一一台。
    // 多台且都没选、也没有运行中的会话时留空，不再偷偷拿 entries.firstOrNull()。
    val scheduleEntry = entries.firstOrNull { it.directory == scheduleDir }
        ?: entries.firstOrNull { it.directory == console.dir }
        ?: if (console.dir.isBlank()) entries.singleOrNull() else null
    val scheduleDirKey = scheduleEntry?.directory ?: console.dir
    LaunchedEffect(scheduleDirKey, entries) {
        if (scheduleDirKey.isBlank()) {
            schedulePolicy = ServerSchedule.Policy()
            existingBackups = 0
            runtime.applyPolicy(schedulePolicy)
            return@LaunchedEffect
        }
        val entry = entries.firstOrNull { it.directory == scheduleDirKey }
        // 登记里没有这一台（比如被人手工删了登记）时退回全关，而不是留着上一台的策略。
        schedulePolicy = entry?.schedule ?: ServerSchedule.Policy()
        existingBackups = withContext(Dispatchers.IO) {
            ServerBackup.backupsOf(parsePath(scheduleDirKey)).size
        }
        // 正在跑的那台要把策略推给 Runtime，调度循环读的是它手上那份。
        runtime.applyPolicy(schedulePolicy)
    }

    // 装完自动登记一次。用目录去重而不是用 id：页面切走再回来还会看到同一个 Finished，
    // 那时结果对象还是原来那个，重复登记只会把同一条覆盖成一样的内容。
    // 2026-12-26 BF-09：自动登记已搬进 ServerRunner.start 的下载任务里（页面不在也会落盘）；
    // 这里只在看到 Finished 时把登记列表读回来刷新页面。
    LaunchedEffect(state.phase) {
        if (state.phase is ServerPhase.Finished) reloadEntries()
    }

    suspend fun refreshManifest() {
        loadingManifest = true
        manifestError = null
        manifestNotice = ""
        withContext(Dispatchers.IO) {
            try {
                val loaded = VanillaInstaller.loadManifestDetailed(backend?.configFiles?.manifestCache, preferences = downloadPrefs)
                manifest = loaded.manifest
                if (loaded.fromCache) {
                    manifestNotice = VersionManifestCache.cachedManifestHint(loaded.savedAtMillis, strings)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                manifestError = e.message ?: e::class.simpleName ?: strings[UiText.SERVER_MANIFEST_FAILED]
            }
        }
        loadingManifest = false
    }

    fun startDownload() {
        val dir = dirText.trim()
        if (dir.isEmpty()) {
            serverInstallRunner.hint(strings[UiText.SERVER_HINT_NO_DIR])
            return
        }
        val id = versionText.trim()
        if (id.isEmpty()) {
            serverInstallRunner.hint(strings[UiText.SERVER_HINT_NO_VERSION])
            return
        }
        val memory = memoryText.trim().toIntOrNull()?.takeIf { it in 512..32768 }
        if (memory == null) {
            serverInstallRunner.hint(strings[UiText.SERVER_HINT_BAD_MEMORY])
            return
        }
        if (kind.needsInstaller && javaPath.isNullOrBlank()) {
            serverInstallRunner.hint(strings.serverNeedsJavaHint(kind.labelOf(strings)))
            return
        }
        lastMemoryMb = memory
        serverInstallRunner.start(
            targetDir = parsePath(dir),
            versionId = id,
            loader = ServerLoader(kind = kind, loaderVersion = loaderVersion.trim().ifBlank { null }),
            memoryMb = memory,
            manifest = manifest,
            javaPath = javaPath,
            strings = strings,
            preferences = downloadPrefs,
            registry = backend?.servers,
        )
    }

    LaunchedEffect(Unit) {
        if (manifest == null) refreshManifest()
    }

    // 服务端同样能装快照：官方快照服的模组生态另说，但「装来试」是常见需求。
    val versions = manifest?.scope(versionScope).orEmpty()
    val visible = if (filterText.isBlank()) versions else versions.filter {
        it.id.contains(filterText.trim(), ignoreCase = true)
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) { Column(
        Modifier.widthIn(max = PAGE_MAX_WIDTH).fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
        ) {
            Text(
                strings[UiText.SERVER_TITLE],
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                strings[UiText.SERVER_SUBTITLE],
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        ServerStatusBanner(state.phase, state.progress, state.message)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
            OutlinedTextField(
                value = dirText,
                onValueChange = { dirText = it },
                modifier = Modifier.weight(1f),
                label = { Text(strings[UiText.SERVER_DIR_LABEL]) },
                singleLine = true,
                enabled = !running,
            )
            OutlinedButton(
                onClick = {
                    pickDirectory(backend?.filePickers, strings[UiText.SERVER_DIR_PICK], dirText, strings = strings) { dirError = it }
                        ?.let { dirText = it.text }
                },
                enabled = !running,
            ) { Text(strings[UiText.SERVER_ELLIPSIS]) }
        }

        // 加载器：选完版本再选加载器。十一种一排放不下，用 FlowRow 折行；
        // 标题单独一行，免得折行之后第二行从「加载器」两个字下面开始，看着像没对齐。
        Text(
            strings[UiText.SERVER_LOADER_LABEL],
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.SM),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            ServerKind.entries.forEach { item ->
                LoaderChip(
                    label = item.labelOf(strings),
                    selected = item == kind,
                    enabled = !running,
                    onClick = { kind = item },
                )
            }
        }

        // 加载器版本：原版不需要，其它都要（留空就用推荐版）
        if (kind != ServerKind.VANILLA) {
            OutlinedTextField(
                value = loaderVersion,
                onValueChange = { loaderVersion = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings.serverLoaderVersionLabel(kind.labelOf(strings))) },
                singleLine = true,
                enabled = !running,
                supportingText = { Text(loaderHintOf(kind, strings)) },
            )
        }

        // Forge / NeoForge 要跑安装器，必须有一个 Java；其它加载器不需要，不占地方
        if (kind.needsInstaller) {
            JavaPickerRow(
                runtimes = javaList,
                selected = javaPath,
                loading = loadingJava,
                error = javaError,
                enabled = !running,
                onPick = { javaPath = it },
                onRedetect = { javaScope.launch { detectJava() } },
            )
        }

        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            OutlinedTextField(
                value = versionText,
                onValueChange = { versionText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings[UiText.SERVER_VERSION_LABEL]) },
                singleLine = true,
                enabled = !running,
                supportingText = { Text(versionHintOf(kind, strings)) },
            )
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
                verticalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                OutlinedTextField(
                    value = memoryText,
                    onValueChange = { memoryText = it.filter { ch -> ch.isDigit() }.take(5) },
                    modifier = Modifier.width(120.dp),
                    label = { Text(strings[UiText.SERVER_MEMORY_LABEL]) },
                    singleLine = true,
                    enabled = !running,
                )
                Button(onClick = { startDownload() }, enabled = !running) {
                    Text(if (running) strings[UiText.SERVER_DOWNLOADING] else strings[UiText.SERVER_START_DOWNLOAD])
                }
                if (running) {
                    OutlinedButton(onClick = { serverInstallRunner.cancel() }) { Text(strings[UiText.SERVER_CANCEL]) }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
        ) {
            OutlinedTextField(
                value = filterText,
                onValueChange = { filterText = it },
                modifier = Modifier.weight(1f),
                label = { Text(strings[UiText.SERVER_FILTER_LABEL]) },
                singleLine = true,
            )
            Text(
                when {
                    loadingManifest -> strings[UiText.SERVER_LIST_LOADING]
                    manifestError != null -> strings[UiText.SERVER_LIST_FAILED]
                    else -> strings.serverVersionCount(versions.size)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        VersionScopeRow(
            scope = versionScope,
            onChange = { versionScope = it },
            hasSnapshots = manifest?.hasType(VersionType.SNAPSHOT) == true,
            hasAncient = manifest?.hasType(*VersionType.ancients) == true,
            enabled = !running,
        )

        manifestError?.let {
            ServerHint(strings.serverManifestFallback(it), error = true)
        }
        if (manifestNotice.isNotBlank()) ServerHint(manifestNotice)

        if (dirError.isNotBlank()) ServerHint(dirError, error = true)

        if (kind.isProxy) {
            ServerHint(
                strings.serverProxyHint(if (kind == ServerKind.VELOCITY) "3.4.0" else "1.20"),
            )
        }

        if (visible.isEmpty() && versions.isNotEmpty() && !loadingManifest) {
            ServerHint(strings.serverFilterEmpty(filterText.trim(), versions.size))
        }

        if (visible.isNotEmpty()) {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 200.dp).padding(Space.XS)) {
                    items(visible, key = { it.id }) { entry ->
                        ServerVersionRow(
                            entry = entry,
                            selected = entry.id == versionText.trim(),
                            enabled = !running,
                            onClick = { versionText = entry.id },
                        )
                    }
                }
            }
        }

        (state.phase as? ServerPhase.Finished)?.let { ServerReadyCard(it.result, backend?.systemShell) }

        if (registryError.isNotBlank()) ServerHint(registryError, error = true)
        if (registryNotice.isNotBlank()) ServerHint(registryNotice)

        // 接管已有服务器：放在登记卡之前 —— 手上什么都没登记的人第一眼该看到的是这条路，
        // 而不是一个空列表。
        ServerAdoptionCard(
            backend = backend,
            enabled = true,
            onAdopted = {
                // reloadEntries 本身是 suspend，这里借 javaScope 起一个协程。
                javaScope.launch { reloadEntries() }
            },
            onNotice = { text, isError ->
                registryNotice = text
                registryError = if (isError) text else ""
            },
        )

        if (entries.isNotEmpty()) {
            ServerRegistryCard(entries = entries)
        }

        // 查远端服务器：和上面那张「本机装过什么」的卡不是一件事，
        // 所以是独立一张，放在登记卡与控制台之间。
        ServerStatusCard(pinger = backend?.serverPinger)

        // 只要有活动会话（正在跑，或者跑过一次刚停下）就显示控制台：
        // 排查「为什么没开起来」全靠这段输出，收起来等于让人回去双击脚本。
        if (console.dir.isNotBlank()) {
            ServerConsoleCard(
                state = console,
                onStop = { runtime.stop(strings) },
                onSend = { runtime.send(it, strings) },
            )
        }

        // 备份与定时必须有明确目标：显式选过的 > 正在跑的 > 唯一一台；多台不再静默取第一台。
        if (entries.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                val targetLabel = scheduleEntry?.let { "${it.titleOf(strings)} — ${it.directory}" }
                    ?: scheduleDirKey.ifBlank { "—" }
                Text(
                    "${strings[UiText.SCHED_CARD_TITLE]}: $targetLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    verticalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    entries.forEach { entry ->
                        LoaderChip(
                            label = entry.titleOf(strings),
                            selected = entry.directory == scheduleDirKey,
                            enabled = !backingUp,
                            onClick = {
                                scheduleDir = entry.directory
                                backupNotice = ""
                                backupNoticeIsError = false
                            },
                        )
                    }
                }
            }
        }
        if (scheduleDirKey.isNotBlank()) {
            ServerScheduleCard(
                policy = schedulePolicy,
                existingBackups = existingBackups,
                busy = backingUp,
                backupNotice = backupNotice,
                backupNoticeIsError = backupNoticeIsError,
                onBackupNow = {
                    if (!backingUp) {
                        backingUp = true
                        backupNotice = ""
                        javaScope.launch {
                            val dir = parsePath(scheduleDirKey)
                            val result = withContext(Dispatchers.IO) {
                                ServerBackup.backup(dir, keep = scheduleKeep, strings = strings)
                            }
                            when (result) {
                                is Outcome.Ok -> {
                                    backupNotice = result.value.summary(strings)
                                    backupNoticeIsError = false
                                }
                                is Outcome.Failed -> {
                                    backupNotice = describeFailure(result.reason.message, result.reason.hint)
                                    backupNoticeIsError = true
                                }
                                Outcome.Cancelled -> {
                                    backupNotice = strings[UiText.SERVER_BACKUP_CANCELLED]
                                    backupNoticeIsError = false
                                }
                            }
                            backingUp = false
                            existingBackups = withContext(Dispatchers.IO) { ServerBackup.backupsOf(dir).size }
                        }
                    }
                },
                onChange = { next ->
                    schedulePolicy = next
                    // 立刻写回登记：策略要跟着这台服务端一起活，不能只活在本次运行里。
                    val repo = backend?.servers
                    if (repo == null) {
                        backupNotice = strings[UiText.SERVER_NO_BACKEND_POLICY]
                        backupNoticeIsError = true
                    } else {
                        val entry = entries.firstOrNull { it.directory == scheduleDirKey }
                        if (entry == null) {
                            backupNotice = strings[UiText.SERVER_POLICY_UNREGISTERED]
                            backupNoticeIsError = true
                        } else {
                            javaScope.launch {
                                val saved = withContext(Dispatchers.IO) {
                                    repo.save(entry.copy(schedule = next))
                                }
                                if (saved is Outcome.Failed) {
                                    backupNotice = strings.serverPolicySaveFailed(saved.reason.message)
                                    backupNoticeIsError = true
                                } else {
                                    // 正在跑的话，调度循环读的是 Runtime 里那份，得同步过去。
                                    runtime.applyPolicy(next)
                                    reloadEntries()
                                }
                            }
                        }
                    }
                },
            )
        }
    }
    }
}

/** 加载器选择用的小按钮。选中的填主题色底，跟左栏一级项一个视觉语言。 */
@Composable
private fun LoaderChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val background = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    } else {
        Color.Transparent
    }
    Card(
        Modifier
            .clickable(enabled = enabled, onClick = onClick)
            .background(background, MaterialTheme.shapes.small),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = Space.MD, vertical = Space.SM),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

/**
 * 给 Forge / NeoForge 挑一个 Java。
 *
 * 为什么让用户挑而不是自动选死：安装器是子进程，跑的是 java -jar installer.jar，
 * 版本不对的 java（拿 Java 25 去跑给 Java 8 写的 1.12 安装器）会直接
 * UnsupportedClassVersionError，而那个报错埋在安装器日志里，界面上只看到「失败」。
 */
@Composable
private fun JavaPickerRow(
    runtimes: List<JavaRuntime>,
    selected: String?,
    loading: Boolean,
    error: String,
    enabled: Boolean,
    onPick: (String) -> Unit,
    onRedetect: () -> Unit,
) {
    val strings = LocalUiStrings.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            Text(
                if (loading) strings[UiText.SERVER_JAVA_DETECTING] else strings[UiText.SERVER_JAVA_LABEL],
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = onRedetect, enabled = enabled && !loading) {
                Text(strings[UiText.SERVER_JAVA_REDETECT])
            }
        }
        if (error.isNotBlank()) {
            ServerHint(error, error = true)
        }
        if (runtimes.isEmpty() && !loading && error.isBlank()) {
            ServerHint(strings[UiText.SERVER_JAVA_NONE])
        }
        if (runtimes.isNotEmpty()) {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 120.dp).padding(Space.XS)) {
                    items(runtimes, key = { it.path }) { runtime ->
                        val isSelected = runtime.path == selected
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    } else {
                                        Color.Transparent
                                    },
                                    MaterialTheme.shapes.small,
                                )
                                .clickable(enabled = enabled) { onPick(runtime.path) }
                                .padding(horizontal = Space.MD, vertical = Space.SM),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Java " + runtime.majorVersion,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            Text(
                                runtime.path,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 加载器版本输入框下面的说明：留空会发生什么，各加载器不一样。 */
private fun loaderHintOf(kind: ServerKind, strings: UiStrings = UiStringsZhCn): String = when (kind) {
    ServerKind.VANILLA -> ""
    ServerKind.PAPER -> strings[UiText.SERVER_HINT_PAPER]
    ServerKind.FABRIC -> strings[UiText.SERVER_HINT_FABRIC]
    ServerKind.FORGE -> strings[UiText.SERVER_HINT_FORGE]
    ServerKind.NEOFORGE -> strings[UiText.SERVER_HINT_NEOFORGE]
    ServerKind.PURPUR -> strings[UiText.SERVER_HINT_PURPUR]
    ServerKind.LEAVES -> strings[UiText.SERVER_HINT_LEAVES]
    ServerKind.FOLIA -> strings[UiText.SERVER_HINT_FOLIA]
    ServerKind.MOHIST -> strings[UiText.SERVER_HINT_MOHIST]
    ServerKind.VELOCITY -> strings[UiText.SERVER_HINT_VELOCITY]
    ServerKind.WATERFALL -> strings[UiText.SERVER_HINT_WATERFALL]
}

/**
 * 版本号输入框下面的说明。
 *
 * 代理端要单独说：它们的版本号是代理自己的（3.4.0 / 1.20），不是游戏版本，
 * 照「填 1.20.1」的提示去填会查不到任何构建。
 */
private fun versionHintOf(kind: ServerKind, strings: UiStrings = UiStringsZhCn): String = when {
    kind == ServerKind.VELOCITY -> strings[UiText.SERVER_VHINT_VELOCITY]
    kind == ServerKind.WATERFALL -> strings[UiText.SERVER_VHINT_WATERFALL]
    else -> strings[UiText.SERVER_VHINT_DEFAULT]
}

/** 顶部状态条：一屏里最靠上的地方说清「现在在干什么」，免得用户以为按钮没反应。 */
@Composable
private fun ServerStatusBanner(
    phase: ServerPhase,
    progress: ServerInstallProgress?,
    message: String,
) {
    val strings = LocalUiStrings.current
    if (phase is ServerPhase.Idle && message.isBlank()) return
    val (container, content) = when (phase) {
        is ServerPhase.Failed ->
            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        else ->
            MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = container)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Space.MD, vertical = Space.SM)) {
            Text(
                when (phase) {
                    is ServerPhase.Running -> strings[UiText.SERVER_STATUS_RUNNING]
                    is ServerPhase.Failed -> strings[UiText.SERVER_STATUS_FAILED]
                    is ServerPhase.Finished -> strings[UiText.SERVER_STATUS_DONE]
                    else -> strings[UiText.SERVER_STATUS_IDLE]
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = content,
            )
            if (message.isNotBlank()) {
                Text(message, style = MaterialTheme.typography.bodySmall, color = content)
            }
            if (phase is ServerPhase.Running && progress != null && progress.total > 0) {
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Space.SM)
                        .semantics { contentDescription = AccessibleNames.progress(strings[UiText.SERVER_PROGRESS_LABEL], strings) },
                )
            }
        }
    }
}

/** 版本列表里的一行。 */
@Composable
private fun ServerVersionRow(
    entry: ManifestVersion,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val strings = LocalUiStrings.current
    Row(
        Modifier
            .fillMaxWidth()
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent,
                MaterialTheme.shapes.small,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = Space.MD, vertical = Space.SM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            entry.id,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        versionTypeLabel(entry.type, strings)?.let { label ->
            Text(
                label,
                Modifier.padding(end = Space.SM),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
        Text(
            entry.releaseTime.take(10),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 装好之后给的东西：路径 + 那两个「接下来怎么办」。
 *
 * 这里不写「启动服务端」按钮：启动是长驻进程 + 要吞输入输出，属于另一件事；
 * 双击 start.bat 才是 Mojang 生态里所有人的习惯，也是用户能自己排查的方式。
 */
@Composable
private fun ServerReadyCard(result: ServerInstallResult, shell: SystemShell?) {
    val strings = LocalUiStrings.current
    var notice by remember { mutableStateOf("") }
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
            Text(
                result.summary(strings),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                strings.serverDirLine(result.dir.text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                strings.serverStartScriptLine(result.startScript.name),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (result.kind.needsInstaller) {
                // Forge / NeoForge 的 run 脚本是安装器生成的，内存不在脚本里而在 user_jvm_args.txt，
                // 说错地方用户会以为改了没生效。
                Text(
                    strings[UiText.SERVER_MEMORY_NOTE],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                strings[UiText.SERVER_EULA_NOTE],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
                verticalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                OutlinedButton(
                    onClick = {
                        notice = shellNotice(openFolder(shell, result.dir, strings), strings.serverOpenedPath(result.dir.text), strings)
                    },
                ) { Text(strings[UiText.SERVER_OPEN_DIR]) }
                OutlinedButton(
                    onClick = {
                        // 开服脚本是交给系统关联程序执行的，走 openFile 而不是 openDirectory ——
                        // 两者在系统上是同一个 API，交给谁执行才是用户真正会看到的区别。
                        notice = shellNotice(
                            openFile(shell, result.startScript, strings),
                            strings.serverOpenedPath(result.startScript.name),
                            strings,
                        )
                    },
                ) { Text(strings[UiText.SERVER_VIEW_START_SCRIPT]) }
            }
            NoticeFade(notice) { shown ->
                Text(
                    shown,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}


/**
 * 已登记的服务端总览（只读）。
 *
 * 启动、停止、配置、打开目录、移除都在「联机 → 服务器」一栏；本页只管安装、接管与登记，
 * 不再重复放一套管理按钮。
 */
@Composable
private fun ServerRegistryCard(entries: List<ServerEntry>) {
    val strings = LocalUiStrings.current
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(
                strings.serverRegistryTitle(entries.size),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            entries.forEach { entry ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(entry.titleOf(strings), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            entry.directory,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        strings.serverMemoryLine(entry.memoryMb),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ServerHint(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** 服务端的默认落点：游戏目录不在就退回当前工作目录下的 mc-server。 */
private fun defaultServerDir(initialGameRoot: String?): String {
    val root = initialGameRoot?.trim()?.trim('"')?.takeIf { it.isNotBlank() }?.let(::File)
        ?: File(defaultGameRoot())
    val parent = root.parentFile ?: return File("mc-server").absolutePath
    return File(parent, "mc-server").absolutePath
}
