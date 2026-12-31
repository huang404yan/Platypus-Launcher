package io.github.huang404yan.platypus.launcher.preview

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.mod.ModInstallProgress
import io.github.huang404yan.platypus.core.contract.mod.ModQuery
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.instance.InstanceScanner
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.instance.instanceKey
import io.github.huang404yan.platypus.core.engine.instance.loadRegisteredInstances
import io.github.huang404yan.platypus.core.engine.instance.mergeInstances
import io.github.huang404yan.platypus.core.engine.instance.pruneMissing
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.mods.InstanceMods
import io.github.huang404yan.platypus.core.engine.mods.InstanceModsSnapshot
import io.github.huang404yan.platypus.core.engine.mods.BlockingDependency
import io.github.huang404yan.platypus.core.engine.mods.DependencyPlan
import io.github.huang404yan.platypus.core.engine.mods.EmbeddedDependency
import io.github.huang404yan.platypus.core.engine.mods.LocalInstaller
import io.github.huang404yan.platypus.core.engine.mods.LocalKind
import io.github.huang404yan.platypus.core.engine.mods.OptionalDependency
import io.github.huang404yan.platypus.core.engine.mods.PlannedMod
import io.github.huang404yan.platypus.core.engine.mods.SkippedDependency
import io.github.huang404yan.platypus.core.engine.mods.ModConflict
import io.github.huang404yan.platypus.core.engine.mods.ModConflictDisableOption
import io.github.huang404yan.platypus.core.engine.mods.ModCompatibility
import io.github.huang404yan.platypus.core.engine.mods.ModCompatibilityIssue
import io.github.huang404yan.platypus.core.engine.mods.ModCompatibilityIssueKind
import io.github.huang404yan.platypus.core.engine.mods.ModConflictChecker
import io.github.huang404yan.platypus.core.engine.mods.ModConflictReport
import io.github.huang404yan.platypus.core.engine.mods.ModEntry
import io.github.huang404yan.platypus.core.engine.mods.ModFileOps
import io.github.huang404yan.platypus.core.engine.mods.ModQuickFix
import io.github.huang404yan.platypus.core.engine.mods.ModProject
import io.github.huang404yan.platypus.core.engine.mods.ModInstallFlow
import io.github.huang404yan.platypus.core.engine.mods.ModScanner
import io.github.huang404yan.platypus.core.engine.mods.ModrinthSource
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateChecker
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateHistory
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateRecord
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateTransaction
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateResult
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateStatus
import io.github.huang404yan.platypus.core.engine.mods.labelOf
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import io.github.huang404yan.platypus.core.platform.fs.toFile

/**
 * 模组页（手机）。
 *
 * 手机上放不下桌面的左右双栏，改成一条竖着滚的流：游戏目录 → 选实例 → 本地已装 → 搜索 → 结果。
 * 逻辑与桌面端共用 [io.github.huang404yan.platypus.core.contract.mod.ModSource] /
 * [io.github.huang404yan.platypus.core.engine.mods.ModInstallFlow] / [InstanceMods]，一行都没重写。
 *
 * P1 之后每个实例有自己的 mods 目录（`<游戏目录>/versions/<id>/mods`），所以这页要先选实例：
 * 以前这里直接把游戏根目录当 mods 的父目录，隔离后那么写会显示旧目录、装进新目录，
 * 两边对不上。
 *
 * 游戏版本是**必填**的：留空会让 Modrinth 的 versions facet 被省略，pickBest 取到最新版
 * （实测桌面端曾把 mc26.3 的 Sodium 装进 1.20.1 的目录）。这里除了拦，还会从选中的
 * 实例里把版本号带出来给用户点。
 */
@Composable
internal fun ModsPage() {
    val context = LocalContext.current
    val strings = LocalUiStrings.current
    val scope = rememberCoroutineScope()
    val source = remember(strings) { ModrinthSource(strings) }
    val flow = remember { ModInstallFlow(AndroidServices.downloadPreferences) }

    var granted by rememberFileAccessState(context)
    var root by remember { mutableStateOf(AndroidServices.gameRoot().text) }
    var instances by remember { mutableStateOf<List<Instance>>(emptyList()) }
    var selectedKey by remember { mutableStateOf("") }
    var gameVersion by remember { mutableStateOf("") }
    var loader by remember { mutableStateOf<LoaderKind?>(LoaderKind.FABRIC) }
    var query by remember { mutableStateOf("") }

    var snapshot by remember { mutableStateOf<InstanceModsSnapshot?>(null) }
    var scanning by remember { mutableStateOf(false) }

    var results by remember { mutableStateOf<List<ModProject>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }

    // 安装跑在进程级的 ModInstallRunner 里：切页、切 tab 都不会打断。
    val installState = ModInstallRunner.state.collectAsState().value

    // P2 的四件事，与桌面端一一对应：检查更新、更新单条、启用停用、删除
    var updates by remember { mutableStateOf<List<ModUpdateResult>>(emptyList()) }
    var checkingUpdates by remember { mutableStateOf(false) }

    // 冲突检测：与桌面端同一份核心逻辑（ModConflictChecker），null = 还没查过、不显示卡片
    var conflictReport by remember { mutableStateOf<ModConflictReport?>(null) }
    var checkingConflicts by remember { mutableStateOf(false) }
    var conflictProgress by remember { mutableStateOf("") }
    var conflictError by remember { mutableStateOf("") }
    var fixingConflict by remember { mutableStateOf(false) }
    var updatingFile by remember { mutableStateOf("") }
    var history by remember { mutableStateOf<List<ModUpdateRecord>>(emptyList()) }
    var predictingUpdate by remember { mutableStateOf(false) }
    var rollingBackId by remember { mutableStateOf("") }
    var pendingUpdate by remember { mutableStateOf<ModUpdateResult?>(null) }
    var pendingUpdateDir by remember { mutableStateOf<String?>(null) }
    var pendingUpdateIssues by remember { mutableStateOf<List<ModCompatibilityIssue>>(emptyList()) }
    var historyGeneration by remember { mutableStateOf(0) }
    var opError by remember { mutableStateOf("") }
    var opNotice by remember { mutableStateOf("") }

    /**
     * 本地文件复制进度。
     *
     * 和上面那个 installState 分开：那条路是联网装，下载器会报字节数；这条路只是把用户挑中的
     * 那个 jar 从 cache 复制进实例目录，没有可报的进度，只有「正在复制哪个文件」。
     */
    var localBusy by remember { mutableStateOf(false) }
    var localCopying by remember { mutableStateOf("") }

    /**
     * 加载器跟着实例走：换了实例就把选择对齐到那个实例的加载器。
     *
     * 记 [loaderInstanceKey] 而不是每次 rescan 都覆盖，是因为用户手动轮换过加载器时，
     * 刷一下列表不该把选择改回去。原版实例没有加载器，[loaderOf] 返回 null 时不动当前选择。
     */
    var loaderInstanceKey by remember { mutableStateOf("") }

    val current = instances.firstOrNull { instanceKey(it) == selectedKey }

    /** 扫游戏目录里的实例，尽量保住当前选择。 */
    suspend fun rescanInstances() {
        val path = root.trim()
        if (path.isEmpty() || !granted) return
        val scanned = withContext(Dispatchers.IO) {
            a1AttemptOrNull { InstanceScanner.scan(parsePath(path), strings) }
        }
        // 模组页先前只列扫描结果、完全没读登记表，于是「已登记但目录里没有 json」的实例
        // 在这里看不到。合并的口径要跟实例页一致，否则同一个目录在两边是不同的两套列表。
        val registered = withContext(Dispatchers.IO) {
            loadRegisteredInstances { AndroidServices.instances(parsePath(path)).list() }
        }
        // 登记的实例可能早就在资源管理器里被删了，只摘展示、不写盘（理由见 pruneMissing）。
        val live = pruneMissing(registered, scanned?.versionNames, scanned?.root)
        val found = mergeInstances(live.kept, scanned?.instances.orEmpty(), scanned?.libraryVersions.orEmpty())
        instances = found
        if (found.none { instanceKey(it) == selectedKey }) {
            // 原版实例排后面：它们装不了模组
            selectedKey = found.sortedBy { it.loader == LoaderKind.VANILLA }
                .firstOrNull()
                ?.let { instanceKey(it) }
                .orEmpty()
        }
        error = when {
            scanned == null -> strings.modsScanUnreadable(path)
            !scanned.isGameDirectory -> strings[UiText.MODS_NOT_GAME_DIR]
            else -> ""
        }
    }

    /** 扫选中实例的 mods/，并把实例记着的游戏版本带进搜索条件。 */
    suspend fun rescanMods() {
        val target = instances.firstOrNull { instanceKey(it) == selectedKey }
        if (target == null) {
            snapshot = null
            return
        }
        // 加载器跟着实例对齐，规则同桌面端：只在这个实例还没对齐过时动，别覆盖用户手选的
        val key = instanceKey(target)
        if (loaderInstanceKey != key) {
            loaderInstanceKey = key
            loaderOf(target.loader)?.let { loader = it }
        }
        scanning = true
        try {
            snapshot = withContext(Dispatchers.IO) { a1SuspendAttemptOrNull { InstanceMods.scan(target, strings) } }
            if (gameVersion.isBlank() && target.gameVersion.isNotBlank()) gameVersion = target.gameVersion
        } finally {
            scanning = false
        }
        // 文件集合变了，上一轮的冲突结论就过期了 —— 留着比没有更误导（与桌面端同一条规则）
        conflictReport = null
        conflictProgress = ""
    }

    suspend fun rescan() {
        rescanInstances()
        rescanMods()
    }

    /**
     * 把用户自己下载好的 jar 收进选中实例的 mods/。
     *
     * 与 [install] 的差别只有文件从哪来：那个从 Modrinth 下，这个从手机的存储里挑。
     * 落到同一个目录、同一套重名规则，所以复用 core 的 [LocalInstaller] 而不是重写一遍。
     *
     * 装完不查依赖也查不出 —— 本地 jar 里没有 Modrinth 的 project_id，无从知道前置是谁。
     * 所以这条路的提示不说「依赖已装好」，只提示去冲突检测里看缺什么。
     *
     * 拿到的 content:// URI 没有可用路径，先复制到 cache 再交给 core（原因见 [UriFiles]）。
     */
    suspend fun installLocal(uri: android.net.Uri, target: Instance) {
        val picked = UriFiles.displayNameOf(context, uri)
        notice = ""
        opError = ""
        opNotice = ""
        localBusy = true
        try {
            val (temp, copyError) = withContext(Dispatchers.IO) {
                UriFiles.copyToCache(context, uri, "mod-import", strings)
            }
            if (temp == null) {
                opError = strings.androidModsPickFailed(picked, copyError)
                return
            }
            localCopying = picked
            try {
                val dir = InstanceLayouts.of(target).gameDir
                when (val done = withContext(Dispatchers.IO) {
                    LocalInstaller.install(dir, listOf(temp.toFsPath()), kind = LocalKind.MOD, strings = strings)
                }) {
                    is Outcome.Ok -> {
                        val report = done.value
                        if (report.rejected.isEmpty()) {
                            opNotice = report.summary(strings) + strings.androidModsLocalNoDepsHint
                        } else {
                            opError = report.summary(strings)
                        }
                        rescanMods()
                    }
                    is Outcome.Failed -> opError = strings.modsInstallFailed(picked, done.reason.message)
                    Outcome.Cancelled -> opError = strings[UiText.MODS_LOCAL_CANCELLED]
                }
            } finally {
                withContext(Dispatchers.IO) { UriFiles.drop(temp) }
            }
        } finally {
            localBusy = false
            localCopying = ""
        }
    }

    // 选文件那个回调是 remember 的，捕获的是首次组合的变量值，得用最新的这份。
    val latestTarget by rememberUpdatedState(current)
    val pickLocalMod = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val target = latestTarget
        if (target == null) {
            notice = strings[UiText.MODS_LOCAL_NEED_INSTANCE]
            return@rememberLauncherForActivityResult
        }
        scope.launch { installLocal(uri, target) }
    }

    suspend fun adoptLegacy() {
        val target = current ?: return
        notice = ""
        val result = withContext(Dispatchers.IO) {
            a1AttemptOrElse({ InstanceMods.adoptLegacy(target, strings = strings) }) { e ->
                notice = strings[UiText.MOD_ADOPT_FAILED] + (e.message ?: e.toString())
                null
            }
        }
        if (result != null) {
            notice = strings.modAdoptSummary(result.copied.size, result.skipped.size, result.failed.size)
            rescanMods()
        }
    }

    suspend fun search() {
        val text = query.trim()
        error = ""
        notice = ""
        if (text.isBlank()) {
            error = strings[UiText.MODS_SEARCH_NEED_QUERY]
            return
        }
        if (gameVersion.isBlank()) {
            error = strings[UiText.MODS_SEARCH_NEED_VERSION]
            return
        }
        searching = true
        try {
            val found = withContext(Dispatchers.IO) {
                source.search(
                    ModQuery(
                        text = text,
                        gameVersion = gameVersion.trim(),
                        loader = loader ?: LoaderKind.VANILLA,
                    ),
                )
            }
            when (found) {
                is Outcome.Ok -> results = found.value
                is Outcome.Failed -> {
                    results = emptyList()
                    error = found.reason.message
                }
                Outcome.Cancelled -> results = emptyList()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            results = emptyList()
            error = e.message ?: e.toString()
        } finally {
            searched = true
            searching = false
        }
    }

    suspend fun install(project: ModProject) {
        val target = current
        if (target == null) {
            notice = strings[UiText.MODS_INSTALL_NEED_INSTANCE]
            return
        }
        if (gameVersion.isBlank()) {
            notice = strings[UiText.MODS_INSTALL_NEED_VERSION]
            return
        }
        notice = ""
        // 跑在进程级作用域里：切页不会打断，回来还能看到进度和结果。
        ModInstallRunner.start(
            instanceDir = InstanceLayouts.of(target).gameDir.toFile(),
            instanceName = target.name,
            slug = project.slug,
            title = project.title,
            gameVersion = gameVersion.trim(),
            loader = loader ?: LoaderKind.FABRIC,
            strings = strings,
        )
    }

    /** 启用 / 停用：只改文件名，.jar ↔ .jar.disabled。改错了再点一次。 */
    suspend fun toggleEnabled(entry: ModEntry, enabled: Boolean) {
        val target = current ?: run {
            opError = strings.androidModsPickInstanceFirst
            return
        }
        opNotice = ""
        opError = ""
        when (val done = withContext(Dispatchers.IO) {
            ModFileOps.setEnabled(ModScanner.modsDir(InstanceLayouts.of(target).gameDir), entry.fileName, enabled, strings)
        }) {
            is Outcome.Ok -> {
                opNotice = strings.androidModsToggled(done.value.name, enabled)
                // 改名之后旧的选择与更新记录都对不上，重扫最省事
                rescanMods()
            }
            is Outcome.Failed -> opError = done.reason.message
            Outcome.Cancelled -> Unit
        }
    }

    /** 冲突卡上的「停用其中一侧」：与清单启停同一条改名规则，成功后重扫让旧结论失效。 */
    suspend fun disableConflictMod(option: ModConflictDisableOption) {
        if (fixingConflict) return
        val target = current ?: run {
            opError = strings.androidModsPickInstanceFirst
            return
        }
        fixingConflict = true
        opNotice = ""
        opError = ""
        try {
            when (val done = withContext(Dispatchers.IO) {
                ModQuickFix.disableConflict(ModScanner.modsDir(InstanceLayouts.of(target).gameDir), option, strings)
            }) {
                is Outcome.Ok -> {
                    opNotice = strings.androidModsToggled(done.value.name, false)
                    rescanMods()
                }
                is Outcome.Failed -> opError = strings.modConflictDisableFailed(option.title, done.reason.message)
                Outcome.Cancelled -> Unit
            }
        } finally {
            fixingConflict = false
        }
    }

    /** 删一个模组。**不进回收站**，所以界面必须二次确认。 */
    suspend fun deleteMod(entry: ModEntry) {
        val target = current ?: run {
            opError = strings.androidModsPickInstanceFirst
            return
        }
        opNotice = ""
        opError = ""
        when (val done = withContext(Dispatchers.IO) {
            ModFileOps.delete(ModScanner.modsDir(InstanceLayouts.of(target).gameDir), entry.fileName, strings)
        }) {
            is Outcome.Ok -> {
                opNotice = if (done.value) {
                    strings.androidModsDeleted(entry.fileName)
                } else {
                    strings.androidModsFileGone(entry.fileName)
                }
                updates = updates.filterNot { it.fileName == entry.fileName }
                rescanMods()
            }
            is Outcome.Failed -> opError = done.reason.message
            Outcome.Cancelled -> Unit
        }
    }

    /** 检查更新：本地 jar 的 sha1 一批问 Modrinth，按四类结论回填。 */
    suspend fun checkUpdates() {
        val target = current ?: run {
            opError = strings.androidModsPickInstanceFirst
            return
        }
        if (gameVersion.isBlank()) {
            opError = strings.androidModsUpdateNeedVersion
            return
        }
        checkingUpdates = true
        opNotice = ""
        opError = ""
        try {
            val done = withContext(Dispatchers.IO) {
                ModUpdateChecker.check(
                    modsDir = ModScanner.modsDir(InstanceLayouts.of(target).gameDir),
                    gameVersion = gameVersion.trim().ifBlank { null },
                    loader = loader ?: LoaderKind.FABRIC,
                    strings = strings,
                ) { opNotice = it }
            }
            when (done) {
                is Outcome.Ok -> {
                    val found = done.value
                    updates = found
                    val outdated = found.count { it.status == ModUpdateStatus.OUTDATED }
                    opNotice = if (found.isEmpty()) {
                        strings[UiText.MOD_NOTHING_TO_CHECK]
                    } else {
                        strings.modUpdateCountDone(found.size, outdated)
                    }
                }
                is Outcome.Failed -> {
                    updates = emptyList()
                    opNotice = ""
                    opError = done.reason.message
                }
                Outcome.Cancelled -> Unit
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            updates = emptyList()
            opError = e.message ?: e.toString()
        } finally {
            checkingUpdates = false
        }
    }

    /**
     * 查冲突：读每个 jar 的作者声明（Modrinth 的 dependency_type = "incompatible"）。
     *
     * 与桌面端共用 [ModConflictChecker]，措辞也一样：只报「作者声明不兼容」，不下「你必崩」的结论。
     */
    suspend fun checkConflicts() {
        val target = current ?: run {
            conflictError = strings.androidModsPickInstanceFirst
            return
        }
        checkingConflicts = true
        conflictError = ""
        conflictProgress = ""
        try {
            val report = withContext(Dispatchers.IO) {
                ModConflictChecker.check(ModScanner.modsDir(InstanceLayouts.of(target).gameDir), strings) { conflictProgress = it }
            }
            conflictReport = report
            conflictProgress = when {
                report.scanned == 0 -> strings.androidModsNoJarsToCheck
                report.presentConflicts.isNotEmpty() ->
                    strings.modConflictFound(report.presentConflicts.size)
                report.conflicts.isNotEmpty() -> strings[UiText.MOD_CONFLICT_POTENTIAL_ONLY]
                else -> strings.androidModsNoConflicts
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            conflictReport = null
            conflictError = e.message ?: e.toString()
        } finally {
            checkingConflicts = false
        }
    }

    fun updateHistoryFile(): FsPath? {
        val path = root.trim()
        if (path.isEmpty()) return null
        return AndroidServices.configFiles(parsePath(path)).modUpdates
    }

    suspend fun loadUpdateHistory() {
        val generation = ++historyGeneration
        val target = current
        val file = updateHistoryFile()
        if (target == null || file == null) {
            history = emptyList()
            return
        }
        val loaded = withContext(Dispatchers.IO) {
            ModUpdateHistory.loadOutcome(file, target.directory)
        }
        if (generation != historyGeneration || current?.directory != target.directory) return
        when (loaded) {
            is Outcome.Ok -> history = loaded.value
            is Outcome.Failed -> {
                history = emptyList()
                opError = strings.modHistoryLoadFailed(loaded.reason.message)
            }
            Outcome.Cancelled -> history = emptyList()
        }
    }

    /** 把一条 OUTDATED 换成新版本。旧文件停用并记入历史，失败时事务会把盘面退回去。 */
    suspend fun commitUpdate(result: ModUpdateResult, expectedDir: String? = null) {
        val target = current ?: run {
            opError = strings.androidModsPickInstanceFirst
            return
        }
        if (expectedDir != null && target.directory != expectedDir) return
        if (updatingFile.isNotBlank() || predictingUpdate || rollingBackId.isNotBlank() || checkingUpdates) return
        val latest = result.latest ?: return
        updatingFile = result.fileName
        opNotice = ""
        opError = ""
        try {
            val gameDir = InstanceLayouts.of(target).gameDir
            val outcome = withContext(Dispatchers.IO) {
                ModUpdateTransaction.installUpdate(
                    flow = flow,
                    gameDir = gameDir,
                    old = result,
                    latest = latest,
                    title = result.project?.title ?: result.title,
                    instanceDir = target.directory,
                    historyFile = updateHistoryFile(),
                    strings = strings,
                )
            }
            when (outcome) {
                is Outcome.Ok -> {
                    val record = outcome.value
                    val disableNote = record.oldDisabledFile?.let { strings.modOldDisabled(it) }.orEmpty()
                    opNotice = strings.modUpdated(record.toVersion, record.toFile, disableNote)
                    rescanMods()
                    loadUpdateHistory()
                    checkUpdates()
                }
                is Outcome.Failed -> {
                    opError = strings.androidModsUpdateFailed(outcome.reason.message)
                    rescanMods()
                    loadUpdateHistory()
                }
                Outcome.Cancelled -> {
                    rescanMods()
                    loadUpdateHistory()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            opError = strings.androidModsUpdateFailed(e.message ?: e.toString())
            rescanMods()
            loadUpdateHistory()
        } finally {
            updatingFile = ""
        }
    }

    suspend fun requestUpdate(result: ModUpdateResult) {
        val target = current ?: run {
            opError = strings.androidModsPickInstanceFirst
            return
        }
        val latest = result.latest ?: return
        if (predictingUpdate || updatingFile.isNotBlank() || rollingBackId.isNotBlank()) return
        predictingUpdate = true
        try {
            val issues = withContext(Dispatchers.IO) {
                a1AttemptOrNull {
                    ModCompatibility.predictUpdate(
                        modsDir = ModScanner.modsDir(InstanceLayouts.of(target).gameDir),
                        targetFileName = result.fileName,
                        newVersion = latest.versionNumber,
                    ).issues
                } ?: emptyList()
            }
            if (issues.isEmpty()) {
                predictingUpdate = false
                commitUpdate(result, target.directory)
            } else {
                pendingUpdate = result
                pendingUpdateDir = target.directory
                pendingUpdateIssues = issues
            }
        } finally {
            predictingUpdate = false
        }
    }

    suspend fun rollbackUpdate(record: ModUpdateRecord) {
        val target = current ?: run {
            opError = strings.androidModsPickInstanceFirst
            return
        }
        if (!ModUpdateHistory.sameInstance(record.instanceDir, target.directory)) return
        if (updatingFile.isNotBlank() || predictingUpdate || rollingBackId.isNotBlank() || checkingUpdates) return
        val file = updateHistoryFile() ?: return
        rollingBackId = record.id
        opNotice = ""
        opError = ""
        try {
            val modsDir = ModScanner.modsDir(InstanceLayouts.of(target).gameDir)
            when (val outcome = withContext(Dispatchers.IO) {
                ModUpdateTransaction.rollback(modsDir, record, file, strings, instanceDir = target.directory)
            }) {
                is Outcome.Ok -> {
                    opNotice = strings.modRollbackDone(outcome.value.modName, outcome.value.fromVersion)
                    rescanMods()
                    loadUpdateHistory()
                    checkUpdates()
                }
                is Outcome.Failed -> {
                    opError = strings.modRollbackFailed(outcome.reason.message)
                    rescanMods()
                    loadUpdateHistory()
                }
                Outcome.Cancelled -> {
                    rescanMods()
                    loadUpdateHistory()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            opError = strings.modRollbackFailed(e.message ?: e.toString())
            rescanMods()
            loadUpdateHistory()
        } finally {
            rollingBackId = ""
        }
    }

    LaunchedEffect(Unit) {
        granted = hasFileAccess(context)
        if (granted) rescan()
    }

    /*
     * 装完之后重扫一次 mods/。
     *
     * runner 不知道自己装机时页面在不在，所以只发布一个 doneAt 时间戳，页面回来看到变了就自己重扫；
     * 直接在页面里等安装结果的话，切页回来那次已经拿不到了。
     * 首屏那次 doneAt 还是 0，不会白扫一遍。
     */
    LaunchedEffect(installState.doneAt) {
        if (installState.doneAt > 0L) rescanMods()
    }

    LaunchedEffect(current?.directory, root) {
        history = emptyList()
        pendingUpdate = null
        pendingUpdateDir = null
        pendingUpdateIssues = emptyList()
        loadUpdateHistory()
    }

    val updateBusy = updatingFile.isNotBlank() || checkingUpdates || predictingUpdate || rollingBackId.isNotBlank()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(
                    strings[UiText.MODS_TITLE],
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    strings.androidModsPageHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (!granted) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                        Text(strings.androidModsNoPermissionTitle, fontWeight = FontWeight.SemiBold)
                        Text(
                            strings.androidModsNoPermissionBody,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(onClick = { openAllFilesSettings(context) }) { Text(strings.androidModsGrant) }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                OutlinedTextField(
                    value = root,
                    onValueChange = { root = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(strings.androidModsGameDirLabel) },
                    singleLine = true,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                    Button(
                        onClick = {
                            granted = hasFileAccess(context)
                            scope.launch { rescan() }
                        },
                        enabled = !scanning && root.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = Space.SM),
                    ) { Text(if (scanning) strings.androidModsScanning else strings[UiText.NEWS_REFRESH]) }
                    OutlinedButton(
                        onClick = { pickLocalMod.launch(arrayOf("application/java-archive", "application/octet-stream", "*/*")) },
                        enabled = !localBusy && current != null,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = Space.SM),
                    ) { Text(if (localBusy) strings.androidModsCopying else strings.androidModsLocalInstall) }
                }
                if (localBusy) {
                    Text(
                        if (localCopying.isBlank()) {
                            strings[UiText.MODS_COPYING_PLAIN]
                        } else {
                            strings.modsCopying(localCopying)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                Text(
                    if (instances.isEmpty()) {
                        if (scanning) {
                            strings[UiText.MODS_FINDING_INSTANCES]
                        } else {
                            strings.androidModsNoInstances
                        }
                    } else {
                        strings.modsPickInstanceTitle(instances.size)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (instances.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                        items(instances.sortedBy { it.loader == LoaderKind.VANILLA }, key = { instanceKey(it) }) { instance ->
                            val key = instanceKey(instance)
                            val active = key == selectedKey
                            OutlinedButton(
                                onClick = {
                                    selectedKey = key
                                    // 换实例等于换游戏版本，之前带出来的版本要跟着换
                                    gameVersion = ""
                                    loaderInstanceKey = ""
                                    results = emptyList()
                                    searched = false
                                    notice = ""
                                    updates = emptyList()
                                    pendingUpdate = null
                                    pendingUpdateDir = null
                                    pendingUpdateIssues = emptyList()
                                    history = emptyList()
                                    historyGeneration++
                                    opNotice = ""
                                    opError = ""
                                    scope.launch { rescanMods() }
                                },
                                contentPadding = PaddingValues(horizontal = Space.MD, vertical = Space.XS),
                            ) {
                                Text(
                                    instance.name + "  ·  " + instance.gameVersion +
                                        (if (instance.loader == LoaderKind.VANILLA) {
                                            "  " + strings[UiText.INSTANCE_LOADER_VANILLA]
                                        } else {
                                            "  " + loaderLabel(instance.loader, strings)
                                        }),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(strings.androidModsSearchLabel) },
                    singleLine = true,
                )
                OutlinedButton(
                    onClick = {
                        loader = when (loader) {
                            LoaderKind.FABRIC -> LoaderKind.FORGE
                            LoaderKind.FORGE -> LoaderKind.QUILT
                            LoaderKind.QUILT -> LoaderKind.NEOFORGE
                            else -> LoaderKind.FABRIC
                        }
                    },
                ) { Text(if (loader == null) strings[UiText.MODS_LOADER_ANY] else loaderLabel(loader!!, strings)) }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                OutlinedTextField(
                    value = gameVersion,
                    onValueChange = { gameVersion = it },
                    modifier = Modifier.weight(1f),
                    label = { Text(strings.androidModsGameVersionLabel) },
                    singleLine = true,
                )
                Button(
                    onClick = { scope.launch { search() } },
                    enabled = !searching,
                ) { Text(if (searching) strings[UiText.MODS_SEARCHING] else strings[UiText.MODS_SEARCH]) }
            }
        }

        val snap = snapshot
        if (snap != null && snap.hasLegacy) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                        Text(
                            strings.modLegacyCount(snap.legacyCount),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            strings.androidModsLegacyNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Space.SM),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(" ", modifier = Modifier.weight(1f))
                            OutlinedButton(onClick = { scope.launch { adoptLegacy() } }, enabled = !scanning) {
                                Text(strings[UiText.MOD_ADOPT])
                            }
                        }
                    }
                }
            }
        }

        if (error.isNotBlank()) {
            item { Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
        if (notice.isNotBlank()) {
            item { Text(notice, style = MaterialTheme.typography.bodySmall) }
        }
        if (installState.busy) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        strings.modsInstalling(
                            installState.title.ifBlank { installState.busySlug },
                            progressDetail(installState.progress, strings),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { ModInstallRunner.cancel() }) { Text(strings[UiText.GROUP_CANCEL]) }
                }
            }
        }
        if (!installState.busy && installState.message.isNotBlank()) {
            item {
                Text(
                    installState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (installState.failed) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }

        // 依赖卡紧跟在刚装完的那条提示后面：用户的视线还停在上面，往下一眼就是它。
        // 关掉卡片只清提示，已经查好的依赖树不重跑 —— 再查一遍要跑三次网。
        val deps = installState.deps
        if (deps != null) {
            item {
                DependencyCard(
                    plan = deps,
                    busy = installState.busy,
                    onInstall = {
                        val target = current ?: return@DependencyCard
                        ModInstallRunner.startDeps(
                            instanceDir = InstanceLayouts.of(target).gameDir.toFile(),
                            instanceName = target.name,
                            plan = deps,
                            strings = strings,
                        )
                    },
                    onDismiss = { ModInstallRunner.dismissDeps() },
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(
                    when {
                        snap == null -> strings.androidModsPickInstanceFirst
                        snap.scan.exists -> strings.androidModsInstalledCount(
                            snap.scan.totalCount,
                            snap.scan.mods.size,
                            snap.scan.disabled.size,
                        )
                        else -> strings.androidModsNoModsDir
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (snap != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                        OutlinedButton(
                            onClick = { scope.launch { checkUpdates() } },
                            enabled = !checkingUpdates && !scanning,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = Space.MD, vertical = Space.XS),
                        ) {
                            Text(
                                if (checkingUpdates) strings[UiText.MOD_UPDATE_CHECKING] else strings[UiText.MOD_CHECK_UPDATES],
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        OutlinedButton(
                            onClick = { scope.launch { checkConflicts() } },
                            enabled = !checkingConflicts && !scanning,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = Space.MD, vertical = Space.XS),
                        ) {
                            Text(
                                if (checkingConflicts) {
                                    strings[UiText.MOD_CONFLICT_CHECKING]
                                } else {
                                    strings[UiText.MOD_CHECK_CONFLICTS]
                                },
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }
        }
        if (snap != null) {
            item {
                Text(
                    snap.modsDir.text,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (opError.isNotBlank()) {
            item { Text(opError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
        if (opNotice.isNotBlank()) {
            item { Text(opNotice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }

        if (conflictError.isNotBlank()) {
            item {
                Text(
                    strings[UiText.MOD_CONFLICT_FAILED] + conflictError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        } else if (conflictProgress.isNotBlank()) {
            item { Text(conflictProgress, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        val report = conflictReport
        if (report != null) {
            item {
                ConflictCard(
                    report = report,
                    busy = fixingConflict,
                    onDisable = { option -> scope.launch { disableConflictMod(option) } },
                    onDismiss = {
                        conflictReport = null
                        conflictProgress = ""
                    },
                )
            }
        }

        if (history.isNotEmpty()) {
            item {
                AndroidModHistoryCard(
                    history = history,
                    busy = updateBusy,
                    rollingBackId = rollingBackId,
                    onRollback = { record -> scope.launch { rollbackUpdate(record) } },
                )
            }
        }

        val installed = ModUpdateHistory.prioritizeUpdatable(snap?.let { it.scan.mods + it.scan.disabled }.orEmpty(), updates)
        val conflictFiles = conflictReport?.let(ModConflictChecker::involvedFiles).orEmpty()
        items(installed, key = { it.path }) { entry ->
            val update = updates.firstOrNull { it.fileName == entry.fileName }
            InstalledModRow(
                entry = entry,
                highlighted = entry.fileName in conflictFiles,
                update = update,
                busy = updateBusy,
                updating = updatingFile == entry.fileName,
                onToggleEnabled = { enabled -> scope.launch { toggleEnabled(entry, enabled) } },
                onDelete = { scope.launch { deleteMod(entry) } },
                onUpdate = { result -> scope.launch { requestUpdate(result) } },
            )
        }

        if (searched) {
            item {
                Text(
                    if (results.isEmpty()) {
                        strings[UiText.MODS_NO_RESULTS]
                    } else {
                        strings.androidModsSearchResultsTitle
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            items(results, key = { it.projectId }) { project ->
                SearchResultRow(
                    project = project,
                    busy = installState.busy,
                    onInstall = { scope.launch { install(project) } },
                )
            }
        }
    }

    val candidate = pendingUpdate
    if (candidate != null && pendingUpdateIssues.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = {
                pendingUpdate = null
                pendingUpdateDir = null
                pendingUpdateIssues = emptyList()
            },
            title = { Text(strings.modUpdateCompatibilityTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(strings.modUpdateCompatibilityBody)
                    pendingUpdateIssues.forEach { issue ->
                        Text(androidModCompatibilityIssueText(strings, issue))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val expectedDir = pendingUpdateDir
                    pendingUpdate = null
                    pendingUpdateDir = null
                    pendingUpdateIssues = emptyList()
                    scope.launch { commitUpdate(candidate, expectedDir) }
                }) { Text(strings.modUpdateAnyway) }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingUpdate = null
                    pendingUpdateDir = null
                    pendingUpdateIssues = emptyList()
                }) { Text(strings[UiText.INSTANCE_CANCEL]) }
            },
        )
    }
}

private fun loaderLabel(kind: LoaderKind, strings: UiStrings = UiStringsZhCn): String = when (kind) {
    LoaderKind.FABRIC -> "Fabric"
    LoaderKind.FORGE -> "Forge"
    LoaderKind.QUILT -> "Quilt"
    LoaderKind.NEOFORGE -> "NeoForge"
    LoaderKind.LEGACY_FABRIC -> "Legacy Fabric"
    LoaderKind.LITELOADER -> "LiteLoader"
    else -> strings[UiText.MODS_LOADER_ANY]
}

/** 实例记着的加载器 → 搜索用的加载器。原版实例没有加载器，返回 null 表示不动当前选择。 */
private fun loaderOf(kind: LoaderKind): LoaderKind? = when (kind) {
    LoaderKind.VANILLA, LoaderKind.OTHER -> null
    else -> kind
}

/**
 * 一条已装模组。
 *
 * 勾选框就是启用/停用（.jar ↔ .jar.disabled），删除要二次确认——模组文件不进回收站，
 * 点一下真没了。这两件事以前在手机上只能靠用户自己开文件管理器做。
 */
@Composable
private fun InstalledModRow(
    entry: ModEntry,
    update: ModUpdateResult?,
    highlighted: Boolean = false,
    busy: Boolean,
    updating: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onUpdate: (ModUpdateResult) -> Unit,
) {
    val strings = LocalUiStrings.current
    var confirmDelete by remember { mutableStateOf(false) }
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant,
        ),
        border = if (highlighted) BorderStroke(1.5.dp, MaterialTheme.colorScheme.error) else null,
    ) {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                Checkbox(checked = entry.enabled, onCheckedChange = { onToggleEnabled(it) })
                Text(
                    entry.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (highlighted) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (highlighted) {
                    Text(
                        strings[UiText.MOD_CONFLICT_FLAG],
                        modifier = Modifier.background(MaterialTheme.colorScheme.error, RoundedCornerShape(4.dp)).padding(horizontal = Space.XS),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onError,
                    )
                }
                if (update != null && update.status == ModUpdateStatus.OUTDATED) {
                    Text(
                        strings.modHasNew(update.latestVersion.orEmpty()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    if (entry.enabled) fmtBytes(entry.sizeBytes) else strings.androidModsDisabledBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                buildString {
                    append(entry.fileName)
                    entry.loader?.let { append(" · ").append(loaderLabel(it, strings)) }
                    if (!entry.enabled) append(strings.androidModsDisabledNote)
                    update?.let {
                        if (it.status == ModUpdateStatus.UP_TO_DATE) {
                            append(" · ").append(strings.modUpToDate(it.currentVersion))
                        }
                        if (it.status == ModUpdateStatus.NOT_ON_MODRINTH) {
                            append(" · ").append(strings[UiText.MOD_UNKNOWN_ON_MODRINTH])
                        }
                        if (it.status == ModUpdateStatus.NO_COMPATIBLE_VERSION) {
                            append(" · ").append(strings[UiText.MOD_NO_COMPATIBLE])
                        }
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            entry.problem?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text("", modifier = Modifier.weight(1f))
                if (update != null && update.status == ModUpdateStatus.OUTDATED) {
                    OutlinedButton(onClick = { onUpdate(update) }, enabled = !busy) {
                        Text(
                            if (updating) {
                                strings[UiText.MOD_UPDATING]
                            } else {
                                strings.modUpdateTo(update.latestVersion ?: strings[UiText.MOD_NEW_VERSION])
                            },
                        )
                    }
                }
                TextButton(onClick = { confirmDelete = true }, enabled = !confirmDelete) {
                    Text(strings[UiText.COMP_DELETE])
                }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(strings.androidModsDeleteTitle) },
            text = {
                Text(strings.androidModsDeleteBody(entry.fileName))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) { Text(strings[UiText.COMP_DELETE_FILE]) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(strings[UiText.GROUP_CANCEL]) }
            },
        )
    }
}

/**
 * 依赖卡片（手机）。
 *
 * 五段并列：必须先装的、建议一起装的、不能一起用的、别人 jar 里已经带了的、查不到的。
 * 桌面端是同一套分段与措辞，两端只差排版 —— 用户在手机和电脑上看到的应该是同一件事。
 */
@Composable
private fun DependencyCard(
    plan: DependencyPlan,
    busy: Boolean,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalUiStrings.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
            Text(
                strings.androidModsDepsTitle,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                strings.androidModsDepsIntro,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // 与桌面同一套：整棵计划按层列出，depth 0 是用户自己点的那一个
            if (plan.mods.isNotEmpty()) {
                Text(
                    strings.androidModsDepsRequiredTitle(plan.mods.size),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                plan.mods.forEach { mod: PlannedMod ->
                    Text(
                        "　".repeat(mod.depth.coerceAtMost(4)) +
                            (if (mod.depth > 0) "└ " else "") +
                            mod.title + " " + mod.file.versionNumber,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    if (mod.requiredBy.isNotEmpty()) {
                        Text(
                            "　".repeat(mod.depth.coerceAtMost(4) + 1) +
                                strings.modsDepRequiredBy(strings.modsNameList(mod.requiredBy)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (plan.optional.isNotEmpty()) {
                Text(
                    strings.androidModsOptionalTitle(plan.optional.size),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                plan.optional.forEach { dep: OptionalDependency ->
                    Text(
                        "· " + dep.title +
                            if (dep.suggestedBy.isNotBlank()) strings.androidModsDepSuggestedBy(dep.suggestedBy) else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (plan.blocking.isNotEmpty()) {
                Text(
                    strings.modsBlockingTitle(plan.blocking.size),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error,
                )
                plan.blocking.forEach { dep: BlockingDependency ->
                    val why = when {
                        dep.present -> strings[UiText.MODS_CONFLICT_PRESENT]
                        dep.planned -> strings[UiText.MODS_CONFLICT_PLANNED]
                        else -> strings[UiText.MODS_CONFLICT_OTHER]
                    }
                    val owner = if (dep.declaredBy.isNotEmpty()) {
                        strings.modsDepDeclaredBy(strings.modsNameList(dep.declaredBy))
                    } else {
                        ""
                    }
                    Text(
                        "· " + dep.title + " —— " + why + owner,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            if (plan.embedded.isNotEmpty()) {
                Text(
                    strings.modsEmbeddedTitle(plan.embedded.size),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                plan.embedded.forEach { dep: EmbeddedDependency ->
                    val duplicate = if (dep.present) strings[UiText.MODS_EMBEDDED_DUP] else ""
                    val owner = if (dep.bundledBy.isNotEmpty()) {
                        strings.modsDepBundledBy(strings.modsNameList(dep.bundledBy))
                    } else {
                        ""
                    }
                    Text(
                        "· " + dep.title + " " + strings[UiText.MODS_EMBEDDED_MARK] + duplicate + owner,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (dep.present) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            if (plan.skipped.isNotEmpty()) {
                Text(
                    strings.modsSkippedTitle(plan.skipped.size),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                plan.skipped.forEach { dep: SkippedDependency ->
                    Text(
                        "· " + dep.title + " —— " + dep.reason +
                            if (dep.requiredBy.isNotBlank()) {
                                strings.modsDepRequiredByShort(dep.requiredBy)
                            } else {
                                ""
                            },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            plan.warnings.forEach { warning: String ->
                Text("· " + warning, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
            Text(
                strings[UiText.MODS_DEPS_FOOTNOTE],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text("", modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss, enabled = !busy) { Text(strings[UiText.MODS_DISMISS]) }
                // 只有可选依赖时没有「装齐」这回事：留一个灰着的按钮比不留更让人疑惑
                if (plan.mods.isNotEmpty()) {
                    OutlinedButton(onClick = onInstall, enabled = !busy) {
                        Text(if (busy) strings[UiText.MODS_INSTALLING_BUTTON] else strings[UiText.MODS_INSTALL_ALL])
                    }
                }
            }
        }
    }
}

/**
 * 冲突卡片（手机）。
 *
 * 与桌面端同一套结构与措辞：先「现在就装着」的组合，再「作者提到但没装」的预防性提醒。
 * 手机屏窄，条目一律单行，长文件名靠换行；不放「展开全部」—— 手机滚动本来就便宜，
 * 有条就全列出来，少一个「点开才知道」的隐藏状态。
 */
@Composable
private fun ConflictCard(
    report: ModConflictReport,
    busy: Boolean,
    onDisable: (ModConflictDisableOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalUiStrings.current
    val present = report.presentConflicts
    val potential = report.potentialConflicts

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (present.isEmpty()) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
        ),
        border = if (present.isEmpty()) null else BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
    ) {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
            Text(
                if (present.isEmpty()) {
                    strings[UiText.MOD_CONFLICT_NONE_TITLE]
                } else {
                    strings.modConflictTitle(present.size)
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = if (present.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
            )
            Text(
                strings[UiText.MOD_CONFLICT_SOURCE],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            present.forEach { conflict: ModConflict ->
                Text(
                    strings.modConflictPresentLine(
                        conflict.sourceTitle,
                        conflict.otherLabel,
                        conflict.mutual,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                )
                Text(
                    strings.modConflictFilesLine(conflict.sourceFile, conflict.otherFile),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val disableOptions = ModQuickFix.disableOptions(conflict)
                if (disableOptions.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                        disableOptions.forEach { option ->
                            TextButton(
                                onClick = { onDisable(option) },
                                enabled = !busy,
                            ) {
                                Text(strings.modConflictDisable(option.title))
                            }
                        }
                    }
                }
            }

            if (potential.isNotEmpty()) {
                Text(
                    strings.modConflictPotentialHeader(potential.size),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                potential.forEach { conflict: ModConflict ->
                    Text(
                        strings.modConflictPotentialLine(conflict.sourceTitle, conflict.otherLabel),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (report.failures.isNotEmpty()) {
                Text(
                    strings.modConflictUnreadable(
                        report.failures.size,
                        report.failures.take(3).joinToString(strings.listSeparator()),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (report.recognized < report.scanned) {
                Text(
                    strings.modConflictUnrecognized(report.scanned - report.recognized),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text("", modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(strings[UiText.MOD_KNOW]) }
            }
        }
    }
}

@Composable
private fun SearchResultRow(project: ModProject, busy: Boolean, onInstall: () -> Unit) {
    val strings = LocalUiStrings.current
    var descExpanded by remember { mutableStateOf(false) }
    Card {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(project.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(
                    strings.androidModsDownloadCount(strings.downloadCountLabel(project.downloads)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // 点简介展开/收起，长简介不再只能看前两行。
            Text(
                project.description,
                modifier = Modifier.touchTargetClickable { descExpanded = !descExpanded },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (descExpanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(
                    project.slug,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = onInstall, enabled = !busy) { Text(strings[UiText.MODS_INSTALL_TO_MODS]) }
            }
        }
    }
}

private fun progressDetail(progress: ModInstallProgress?, strings: UiStrings = UiStringsZhCn): String {
    if (progress == null) return ""
    val percent = if (progress.known) (progress.fraction * 100).toInt() else null
    return strings.modsProgressDetail(progress.stage.labelOf(strings), percent)
}

@Composable
private fun AndroidModHistoryCard(
    history: List<ModUpdateRecord>,
    busy: Boolean,
    rollingBackId: String,
    onRollback: (ModUpdateRecord) -> Unit,
) {
    val strings = LocalUiStrings.current
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(
            Modifier.fillMaxWidth().padding(Space.MD),
            verticalArrangement = Arrangement.spacedBy(Space.XS),
        ) {
            Text(
                strings.modHistoryTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            history.forEach { record ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val at = SimpleDateFormat("yyyy-MM-dd HH:mm").format(Date(record.updatedAtMillis))
                    Text(
                        strings.modHistoryEntry(record.modName, record.fromVersion, record.toVersion, at),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f),
                    )
                    if (record.rolledBack) {
                        Text(
                            strings.modHistoryRolledBack,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (ModUpdateHistory.hasNewerUpdateToRollback(history, record)) {
                        Text(
                            strings.modRollbackNewerUpdate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        OutlinedButton(
                            onClick = { onRollback(record) },
                            enabled = !busy,
                            contentPadding = PaddingValues(horizontal = Space.SM, vertical = Space.XS),
                        ) {
                            Text(
                                if (rollingBackId == record.id) strings.modRollingBack else strings.modRollbackButton,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun androidModCompatibilityIssueText(strings: UiStrings, issue: ModCompatibilityIssue): String =
    when (issue.kind) {
        ModCompatibilityIssueKind.MISSING_DEPENDENCY ->
            strings.modCompatibilityMissing(issue.requiredByTitle, issue.dependencyId)
        ModCompatibilityIssueKind.VERSION_MISMATCH ->
            strings.modCompatibilityCandidate(
                issue.requiredByTitle,
                issue.dependencyId,
                issue.requiredRange,
                issue.installedVersion.orEmpty(),
            )
    }
