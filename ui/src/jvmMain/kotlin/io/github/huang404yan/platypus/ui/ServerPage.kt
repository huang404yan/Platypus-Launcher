package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.server.loadServerRegistry
import io.github.huang404yan.platypus.core.engine.server.persistServerRegistry
import io.github.huang404yan.platypus.core.engine.server.defaultServerInstallRunner
import io.github.huang404yan.platypus.core.engine.server.ServerPhase
import io.github.huang404yan.platypus.core.engine.server.ServerState
import io.github.huang404yan.platypus.core.engine.server.ServerInstallRunner
import io.github.huang404yan.platypus.core.engine.server.ServerFiles
import io.github.huang404yan.platypus.core.engine.server.ServerScriptConsent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import io.github.huang404yan.platypus.core.engine.instance.MemoryDefaults
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.engine.install.ServerRepository
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.memoryDisplayText
import io.github.huang404yan.platypus.core.engine.i18n.memoryInputToMb
import io.github.huang404yan.platypus.core.engine.i18n.memoryMbToInput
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
import io.github.huang404yan.platypus.core.engine.server.ServerRuntime
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames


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
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层加分隔线。 */
    uiMode: UiMode = UiMode.DEFAULT,
) {
    ServerPageContent(initialGameRoot, backend, serverInstallRunner, initialManifest = null, uiMode = uiMode)
}

@Composable
internal fun ServerPageContent(
    initialGameRoot: String? = null,
    backend: LauncherBackend? = null,
    serverInstallRunner: ServerInstallRunner = defaultServerInstallRunner(),
    initialManifest: VersionManifest? = null,
    uiMode: UiMode = UiMode.DEFAULT,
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
    // 服务端内存默认跟随设置页的全局内存（按本机物理内存自动算）；输入框仍可独立改，
    // 只影响本次安装（2026-12-31 走查反馈：这个框大多数人不会填）。
    var memoryText by remember { mutableStateOf(ServerInstaller.DEFAULT_MEMORY_MB.toString()) }
    var memoryUnit by remember { mutableStateOf("AUTO") }
    // 输入框里显示的值：GB 档直接按 GB 填（6.3），memoryText 里的真值始终是 MB。
    var memoryDisplay by remember { mutableStateOf(ServerInstaller.DEFAULT_MEMORY_MB.toString()) }
    LaunchedEffect(Unit) {
        val repository = backend?.settings ?: return@LaunchedEffect
        val stored = withContext(Dispatchers.IO) { runCancellableCatching { repository.load() }.getOrNull() } ?: return@LaunchedEffect
        val resolved = MemoryDefaults.resolve(stored.defaultMemoryMb, stored.defaultMemoryAuto, SystemMemory.totalMb)
        memoryUnit = stored.memoryDisplayUnit
        memoryText = resolved.toString()
        memoryDisplay = memoryMbToInput(resolved, memoryUnit)
    }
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
    val installScope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (javaList.isEmpty()) detectJava()
    }

    // —— 覆盖重装确认（2027-01-01 走查反馈）——
    // 目录里已有一套服务端时，再装就是把 server.jar 换掉：先弹一次行内确认（与
    // LinkPage 开服脚本首启确认同一套结构），点过「确认覆盖重装」的目录记进
    // LauncherSettings.confirmedServerInstallDirs，之后重装不再弹。键的规范化复用
    // ServerScriptConsent.keyOf，但集合单独一格：脚本执行确认与覆盖确认不能互相顶替。
    var overwritePending by remember { mutableStateOf(false) }
    var overwriteEvidence by remember { mutableStateOf<List<String>>(emptyList()) }
    var confirmedInstallDirs by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(Unit) {
        val repository = backend?.settings ?: return@LaunchedEffect
        val stored = withContext(Dispatchers.IO) { runCancellableCatching { repository.load() }.getOrNull() }
        if (stored != null) confirmedInstallDirs = stored.confirmedServerInstallDirs
    }
    // 换了目录，等确认的那份证据就不作数：把面板撤掉，别让用户对着新目录确认旧目录的事。
    LaunchedEffect(dirText) { overwritePending = false }

    // 装过的服务端登记：进页面先读一次，装完再刷新
    var entries by remember { mutableStateOf<List<ServerEntry>>(emptyList()) }
    // 本次启动用的内存。登记时写它而不是读输入框：用户装完之后可能已经改了输入框，
    // 而已经装好的那个服务端用的还是当时那个值。
    var lastMemoryMb by remember { mutableStateOf(ServerInstaller.DEFAULT_MEMORY_MB) }
    var registryNotice by remember { mutableStateOf("") }
    var registryError by remember { mutableStateOf("") }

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

    /** 点「开始下载」与点「确认覆盖重装」共用的校验；过了返回 (目录, 版本, 内存)，没过只改提示语。 */
    fun validatedInstall(): Triple<String, String, Int>? {
        val dir = dirText.trim()
        if (dir.isEmpty()) {
            serverInstallRunner.hint(strings[UiText.SERVER_HINT_NO_DIR])
            return null
        }
        val id = versionText.trim()
        if (id.isEmpty()) {
            serverInstallRunner.hint(strings[UiText.SERVER_HINT_NO_VERSION])
            return null
        }
        val memory = memoryText.trim().toIntOrNull()?.takeIf { it in 512..32768 }
        if (memory == null) {
            serverInstallRunner.hint(strings[UiText.SERVER_HINT_BAD_MEMORY])
            return null
        }
        if (kind.needsInstaller && javaPath.isNullOrBlank()) {
            serverInstallRunner.hint(strings.serverNeedsJavaHint(kind.labelOf(strings)))
            return null
        }
        return Triple(dir, id, memory)
    }

    fun beginInstall(dir: String, id: String, memory: Int) {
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

    fun startDownload() {
        val (dir, id, memory) = validatedInstall() ?: return
        // 目录里已有一套服务端（server.jar / libraries / 开服脚本 / eula.txt）且这个目录
        // 没确认过覆盖：先停下弹确认，不让「换个版本重装」悄悄把上一次的服务端换掉。
        val evidence = ServerFiles.existingServerEvidence(parsePath(dir))
        if (evidence.isNotEmpty() && ServerScriptConsent.needsConfirm(dir, confirmedInstallDirs)) {
            overwriteEvidence = evidence
            overwritePending = true
            return
        }
        beginInstall(dir, id, memory)
    }

    fun confirmAndInstall() {
        val (dir, id, memory) = validatedInstall() ?: return
        overwritePending = false
        installScope.launch {
            val repository = backend?.settings
            confirmedInstallDirs = if (repository == null) {
                // 预览后端没有设置存储：只在本次会话内记住，不落盘。
                ServerScriptConsent.confirmedKeys(dir, confirmedInstallDirs)
            } else {
                withContext(Dispatchers.IO) {
                    runCancellableCatching {
                        repository.edit {
                            it.copy(confirmedServerInstallDirs = ServerScriptConsent.confirmedKeys(dir, it.confirmedServerInstallDirs))
                        }
                    }.getOrNull()?.confirmedServerInstallDirs ?: confirmedInstallDirs
                }
            }
            beginInstall(dir, id, memory)
        }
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
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Space.XS),
        ) {
            Text(
                strings[UiText.SERVER_TITLE],
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                strings[UiText.SERVER_SUBTITLE],
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        ServerStatusBanner(state.phase, state.progress, state.message)

        // 3b 铺开（docs/76 批 3b + docs/94 R6）：按职责分两个分区（安装配置 / 版本列表），
        // 完整档卡片承载、简洁档单层加分隔线；横幅与装完提示自带样式，留在分区外。
        SectionBlock(uiMode) {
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
            if (dirError.isNotBlank()) ServerHint(dirError, error = true)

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
                    value = memoryDisplay,
                    onValueChange = { raw ->
                        // GB 档允许一位小数；打不进数字的东西一律不进框。
                        // 数字、小数点和单位后缀（m / g）都放行，换算交给 memoryInputToMb。
                        val cleaned = raw.filter { ch -> ch.isDigit() || ch == '.' || ch == 'm' || ch == 'M' || ch == 'g' || ch == 'G' }
                            .take(9)
                        memoryDisplay = cleaned
                        memoryInputToMb(cleaned, memoryUnit)?.let { memoryText = it.toString() }
                    },
                    modifier = Modifier.width(120.dp),
                    label = { Text(strings.serverMemoryLabel(memoryUnit)) },
                    singleLine = true,
                    enabled = !running,
                )
                // AUTO 档输入仍是 MB，旁边补 GB 换算；固定档的框本身就是那个单位，不重复。
                val parsedInput = memoryText.toIntOrNull()
                if (parsedInput != null && memoryUnit == "AUTO") {
                    Text(
                        memoryDisplayText(parsedInput, "AUTO", strings),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(onClick = { startDownload() }, enabled = !running) {
                    Text(if (running) strings[UiText.SERVER_DOWNLOADING] else strings[UiText.SERVER_START_DOWNLOAD])
                }
                if (running) {
                    OutlinedButton(onClick = { serverInstallRunner.cancel() }) { Text(strings[UiText.SERVER_CANCEL]) }
                }
            }
            if (overwritePending) {
                // 行内覆盖确认（与 LinkPage 开服脚本首启确认同一套结构）：
                // 目录里已有一套服务端，重装会覆盖，摆出证据、用户点头才放行。
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(
                        strings[UiText.SERVER_OVERWRITE_CONFIRM_TITLE],
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        strings[UiText.SERVER_OVERWRITE_CONFIRM_BODY],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        strings.serverOverwriteFiles(overwriteEvidence.take(2)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                        Button(onClick = { confirmAndInstall() }, enabled = !running) {
                            Text(strings[UiText.SERVER_OVERWRITE_CONFIRM_YES])
                        }
                        OutlinedButton(onClick = { overwritePending = false }) {
                            Text(strings[UiText.SERVER_OVERWRITE_CONFIRM_NO])
                        }
                    }
                }
            }
        }
        }
        if (uiMode == UiMode.SIMPLE) {
            // 简洁档的分区界线：完整档靠卡片底色分界，不画线（与启动页侧栏同口径）。
            Box(
                Modifier.fillMaxWidth().height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            )
        }

        SectionBlock(uiMode) {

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

        if (kind.isProxy) {
            ServerHint(
                strings.serverProxyHint(if (kind == ServerKind.VELOCITY) "3.4.0" else "1.20"),
            )
        }

        if (visible.isEmpty() && versions.isNotEmpty() && !loadingManifest) {
            ServerHint(strings.serverFilterEmpty(filterText.trim(), versions.size))
        }

        if (visible.isNotEmpty()) {
            // R6「卡片里不再放卡片」：分区已是卡片/单层，列表底只留 surfaceVariant 填充。
            Box(
                Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small),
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

        }

        (state.phase as? ServerPhase.Finished)?.let { ServerReadyCard(it.result, backend?.systemShell) }

        if (registryError.isNotBlank()) ServerHint(registryError, error = true)
        if (registryNotice.isNotBlank()) ServerHint(registryNotice)

        // 2026-12-26 BF-17：「接管已有服务器」卡搬到「联机 → 服务器」（LinkPage.ServerColumn）。

        if (entries.isNotEmpty()) {
            ServerRegistryCard(entries = entries, memoryUnit = memoryUnit)
        }

        // 2026-12-26 BF-17：「搜索服务器（查远端服务器）」卡搬到「联机 → 服务器」（LinkPage.ServerColumn）。

        // 只要有活动会话（正在跑，或者跑过一次刚停下）就显示控制台：
        // 排查「为什么没开起来」全靠这段输出，收起来等于让人回去双击脚本。
        if (console.dir.isNotBlank()) {
            ServerConsoleCard(
                state = console,
                onStop = { runtime.stop(strings) },
                onSend = { runtime.send(it, strings) },
            )
        }

        // 备份与定时已在「联机 → 服务器」（2026-12-31 挪）：这页只管安装、接管与登记。

    }
    }
}

/** 加载器选择用的小按钮。选中的填主题色底，跟左栏一级项一个视觉语言。 */
@Composable
internal fun LoaderChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val background = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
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
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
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
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent,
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
private fun ServerRegistryCard(entries: List<ServerEntry>, memoryUnit: String) {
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
                        memoryDisplayText(entry.memoryMb, memoryUnit, strings),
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
