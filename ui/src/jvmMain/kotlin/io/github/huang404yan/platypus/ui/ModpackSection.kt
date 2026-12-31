package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.instance.MemoryDefaults
import io.github.huang404yan.platypus.core.engine.install.ModpackImportOutcome
import io.github.huang404yan.platypus.core.engine.install.ModpackImporter
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.engine.install.ModpackPreview
import io.github.huang404yan.platypus.core.engine.install.ModpackProgress
import io.github.huang404yan.platypus.core.engine.install.ModpackRepair
import io.github.huang404yan.platypus.core.engine.install.ModpackVerifier
import io.github.huang404yan.platypus.core.engine.mods.ModProject
import io.github.huang404yan.platypus.core.engine.mods.ModrinthMeta
import io.github.huang404yan.platypus.core.engine.modpack.FtbModpacks
import io.github.huang404yan.platypus.core.engine.modpack.ModpackBrowser
import io.github.huang404yan.platypus.core.engine.modpack.ModpackDownloadProgress
import io.github.huang404yan.platypus.core.engine.modpack.ModpackKind
import io.github.huang404yan.platypus.core.engine.modpack.ModpackManifest
import io.github.huang404yan.platypus.core.engine.modpack.TechnicModpacks
import io.github.huang404yan.platypus.core.engine.search.SearchTerm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parent

/**
 * 整合包页：一个 .mrpack / MCBBS v2 包，装成能启动的实例。
 *
 * 内容本体还是 [ModpackSection]（本地文件 / 从 Modrinth 搜两条入口共用一条导入流水线），
 * 这里补上它从下载页独立出来之后必须自己有的东西：标题、目标目录（含「选择…」）、
 * 设置里读出来的默认内存。
 *
 * 为什么从下载页拆出来：PCL 把「安装整合包」和「安装原版」并排放在下载页的左侧栏
 * （`PageDownloadLeft.xaml` 的 ItemInstall / ItemPack）。挤在原版那一页底部时，
 * 用户要先滚过版本列表和一键安装的进度条才看得见它 —— 这正是「藏得深」。
 * 拆成平级项之后，左边一眼就是「我想装什么」。
 */
@Composable
internal fun ModpackPage(
    initialGameRoot: String? = null,
    backend: LauncherBackend? = null,
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层加分隔线。 */
    uiMode: UiMode = UiMode.DEFAULT,
    onImported: (Instance) -> Unit = {},
) {
    val strings = LocalUiStrings.current
    var gameDirText by remember { mutableStateOf(initialGameRoot ?: defaultGameRoot()) }
    // 与下载页同一个来源：设置里指定的默认内存，导入后登记实例时用
    var defaultMemoryMb by remember { mutableStateOf(Instance.DEFAULT_MEMORY_MB) }
    // 远程搜索的游戏版本种子留空：整合包页面前面不再有「版本号输入框」，
    // 猜一个版本反而会把能搜到的包过滤掉。搜完发现不对，用户可以在搜索行里改。
    val versionSeed = ""

    LaunchedEffect(Unit) {
        val repository = backend?.settings
        if (repository != null) {
            val stored = withContext(Dispatchers.IO) { runCancellableCatching { repository.load() }.getOrNull() }
            if (stored != null) {
                if (initialGameRoot.isNullOrBlank() && stored.defaultGameRoot.isNotBlank()) {
                    gameDirText = stored.defaultGameRoot
                }
                defaultMemoryMb = MemoryDefaults.resolve(stored.defaultMemoryMb, stored.defaultMemoryAuto, SystemMemory.totalMb)
            }
        }
    }

    val running = ModpackRunner.state.collectAsState().value.phase is ImportPhase.Running

    /** 正有文件悬在这一页上方（拖拽中）。 */
    var dragging by remember { mutableStateOf(false) }

    // 整页都能接：包拖到标题上也算数。这里只到「只读解析」为止 —— 装不装由下面的
    // 预览卡决定，所以不需要先填目标目录（那是导入时才用的）。
    val canDrop = !running && backend != null

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .dropZone(
                enabled = canDrop,
                onDragChange = { dragging = it },
                onFiles = { paths ->
                    val packs = matchingSuffixes(paths, ModpackImporter.SUPPORTED_EXTENSIONS)
                    when {
                        packs.isEmpty() ->
                            ModpackRunner.hint(strings[UiText.MODPACK_DROP_NOT_PACK])
                        else -> {
                            // 一次只能装一个实例：多拖的说清只看第一个，别让用户以为都会装上。
                            if (packs.size > 1) {
                                ModpackRunner.hint(strings.modpackDropOneOnly(packs.first().name))
                            }
                            ModpackRunner.inspect(packs.first(), strings)
                        }
                    }
                },
            ),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        if (dragging) {
            DropHint(strings[UiText.MODPACK_DROP_HINT])
        }
        Text(
            strings[UiText.MODPACK_TITLE],
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            strings[UiText.MODPACK_PAGE_HINT],
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // 3b 铺开（docs/76 批 3b + docs/94 R6）：目录行单独成区，完整档卡片承载、
        // 简洁档单层加分隔线。
        SectionBlock(uiMode) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                OutlinedTextField(
                    value = gameDirText,
                    onValueChange = { gameDirText = it },
                    modifier = Modifier.weight(1f),
                    label = { Text(strings[UiText.MODPACK_GAME_DIR_LABEL]) },
                    singleLine = true,
                )
                OutlinedButton(
                    onClick = {
                        pickDirectory(
                            pickers = backend?.filePickers,
                            title = strings[UiText.MODPACK_PICK_GAME_DIR],
                            initial = gameDirText,
                            strings = strings,
                        ) { ModpackRunner.hint(it) }
                            ?.let { gameDirText = it.text }
                    },
                    enabled = !running,
                ) { Text(strings[UiText.MODPACK_PICK_ELLIPSIS]) }
            }
        }
        if (uiMode == UiMode.SIMPLE) {
            // 简洁档的分区界线：完整档靠卡片底色分界，不画线（与启动页侧栏同口径）。
            Box(
                Modifier.fillMaxWidth().height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            )
        }


        // 导入区自带整块容器卡，不再包一层分区卡（R6「卡片里不再放卡片」）。
            ModpackSection(
                enabled = !running,
                gameDir = gameDirText,
                defaultMemoryMb = defaultMemoryMb,
                backend = backend,
                onImported = onImported,
                initialGameVersion = versionSeed,
            )

    }
}

/**
 * 整合包导入区：选一个 .mrpack / MCBBS v2 包，一次装成能启动的实例。
 *
 * 两个入口共用后面整条导入流水线：
 * - **本地文件**：用户自己下好的 .mrpack / .zip，选完先只读预览。
 * - **从 Modrinth 搜**：搜到整合包 → 挑一个能装的 .mrpack → 下到系统临时目录 → 同样走预览与导入。
 *   远程这条只多出「把 .mrpack 弄到本地」这一步，装的部分一行都没有复制
 *   （见 [ModpackBrowser] 的注释：两条路只有一份进度与错误处理）。
 *
 * 为什么放在下载页而不是新开一个一级导航：导入整合包的用户做的事和「装一个版本」
 * 是同一件事（都会下载游戏本体、都要装加载器），只是入口多了一个 .zip 文件。
 * 单独开一页会让下载页与导入页各自维护一套进度与错误显示。
 */
@Composable
internal fun ModpackSection(
    enabled: Boolean,
    gameDir: String,
    defaultMemoryMb: Int,
    backend: LauncherBackend?,
    onImported: (Instance) -> Unit,
    initialGameVersion: String = "",
) {
    val strings = LocalUiStrings.current
    val downloadPrefs = LocalDownloadPreferences.current
    var source by remember { mutableStateOf(ModpackSource.LOCAL) }
    var allowOverwrite by remember { mutableStateOf(false) }

    // 导入状态住在进程级的 ModpackRunner 里：切页 / 切 tab 都不会打断，
    // 回来还能看到「下到第几个文件」，只有点「取消」才停。
    val importState = ModpackRunner.state.collectAsState().value
    val archivePath = importState.archivePath
    val preview = importState.preview
    val remoteManifest = importState.remoteManifest
    val remotePackTitle = importState.remotePackTitle
    val previewError = importState.previewError
    val loadingPreview = importState.loadingPreview
    val phase = importState.phase
    val progress = importState.progress
    val message = importState.message

    // 远程搜索那一段的状态。与导入阶段分开：搜索失败不该把「已装好」的结果清掉。
var query by rememberSaveable { mutableStateOf("") }
    var remoteVersion by remember { mutableStateOf(initialGameVersion.trim()) }
    var remoteLoader by remember { mutableStateOf(LoaderKind.FABRIC) }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<ModProject>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }
    val preparingSlug = importState.preparingSlug
    val preparingDetail = importState.preparingDetail
    val downloadProgress = importState.downloadProgress
    val remoteNotice = importState.remoteNotice
    val remoteNoticeIsGood = importState.remoteNoticeIsGood
    var searchJob by remember { mutableStateOf<Job?>(null) }

    val scope = rememberCoroutineScope()
    val running = phase is ImportPhase.Running
    val busy = running || searching || preparingSlug.isNotBlank()

    // 「补齐」只在导入结果出来之后才有的动作：那一刻才知道是哪几个文件、该从哪下。
    // 状态留在页面里而不是 ModpackRunner 里 —— 它只对当前这一次结果有效，
    // 换一个包（inspect 或重新导入）就该清掉，见下面的 LaunchedEffect。
    var repairing by remember { mutableStateOf(false) }
    var repairNotice by remember { mutableStateOf("") }
    var repairError by remember { mutableStateOf("") }
    var repairedNow by remember { mutableStateOf(false) }

    fun inspectArchive(file: FsPath) {
        ModpackRunner.inspect(file, strings)
    }

    fun startImport(archive: FsPath) {
        val dirText = gameDir.trim()
        if (dirText.isEmpty()) {
            ModpackRunner.hint(strings[UiText.MODPACK_TARGET_DIR_FIRST])
            return
        }
        if (backend == null) {
            ModpackRunner.hint(strings[UiText.MODPACK_NEED_BACKEND])
            return
        }
        // 跑在进程级作用域里：切页不会打断，回来进度还在。
        ModpackRunner.startImport(
            archive = archive,
            gameDir = File(dirText).toFsPath(),
            memoryMb = defaultMemoryMb,
            allowOverwrite = allowOverwrite,
            javaRuntimes = backend.javaRuntimes,
            instances = backend.instances,
            strings = strings,
            preferences = downloadPrefs,
        )
    }

    /** 按平台下发的清单开装（FTB / Technic）。与 [startImport] 的区别只在入口，没有压缩包。 */
    fun startManifestImport(manifest: ModpackManifest) {
        val dirText = gameDir.trim()
        if (dirText.isEmpty()) {
            ModpackRunner.hint(strings[UiText.MODPACK_TARGET_DIR_FIRST])
            return
        }
        if (backend == null) {
            ModpackRunner.hint(strings[UiText.MODPACK_NEED_BACKEND])
            return
        }
        ModpackRunner.startManifestImport(
            manifest = manifest,
            gameDir = File(dirText).toFsPath(),
            memoryMb = defaultMemoryMb,
            javaRuntimes = backend.javaRuntimes,
            instances = backend.instances,
            strings = strings,
            preferences = downloadPrefs,
        )
    }

    /**
     * 只补没落好的那几个文件。
     *
     * 与「开始导入」的区别：那条路整包重跑一遍，而且会因为「这个版本已经装过」另存一个
     * 新实例目录 —— 用户点了两次就会得到两个半成品。这条路按货真价实的清单补，
     * 已经下好的文件由 HttpDownloader 自己跳过（比 sha1，或清单没给 sha1 时比大小）。
     */
    fun repairMissing(outcome: ModpackImportOutcome) {
        if (repairing) return
        scope.launch {
            repairing = true
            repairError = ""
            repairNotice = strings[UiText.MODPACK_REPAIR_RUNNING]
            try {
                val done = ModpackRepair.repair(outcome.instanceDir, outcome.fileIssues, preferences = downloadPrefs) { snapshot ->
                    repairNotice = strings.modpackRepairProgress(
                        done = snapshot.completedFiles,
                        total = snapshot.totalFiles,
                        doneSize = formatSize(snapshot.completedBytes, strings),
                        totalSize = formatSize(snapshot.totalBytes, strings),
                    )
                }
                when (done) {
                    is Outcome.Ok -> {
                        val result = done.value
                        if (result.ok) {
                            repairedNow = true
                            repairNotice = strings.modpackRepairDone(result.planned)
                        } else {
                            repairNotice = ""
                            repairError = ModpackRepair.describe(result, strings)
                        }
                    }
                    is Outcome.Failed -> {
                        repairNotice = ""
                        repairError = describeFailure(done.reason.message, done.reason.hint)
                    }
                    Outcome.Cancelled -> repairNotice = strings[UiText.MODPACK_REPAIR_CANCELLED]
                }
            } finally {
                repairing = false
            }
        }
    }

    // 换了一个包（重新 inspect、或者换了要导入的 archive）就把上一次的补齐结果清掉，
    // 否则新包的「导入没装齐」会顶着旧包已经修好的绿字。
    LaunchedEffect(archivePath) {
        repairing = false
        repairNotice = ""
        repairError = ""
        repairedNow = false
    }

    fun runSearch() {
        searchJob?.cancel()
        searchError = ""
        searching = true
        searchJob = scope.launch {
            try {
                val found = when (
                    val searchedResult = searchSourceOf(
                        source = source,
                        query = query,
                        gameVersion = remoteVersion.trim().ifBlank { null },
                        loader = remoteLoader,
                        strings = strings,
                    )
                ) {
                    is Outcome.Ok -> searchedResult.value
                    is Outcome.Failed -> {
                        searchError = describeFailure(searchedResult.reason.message, searchedResult.reason.hint)
                        searched = true
                        return@launch
                    }
                    // 取消不是失败：界面回到「没在搜」的样子，不留红字。
                    Outcome.Cancelled -> return@launch
                }
                results = found
                searched = true
                if (found.isEmpty()) {
                    searchError = if (source == ModpackSource.TECHNIC) {
                        // Technic 只有 9 个包，且平台不提供搜索 —— 说清楚，别让人以为关键词写错了。
                        strings[UiText.MODPACK_SEARCH_EMPTY_TECHNIC]
                    } else {
                        strings[UiText.MODPACK_SEARCH_EMPTY_NARROW]
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                searchError = describeImportError(e, strings)
            } finally {
                searching = false
            }
        }
    }

    fun installRemote(project: ModProject) {
        if (backend == null) {
            ModpackRunner.hint(strings[UiText.MODPACK_NEED_BACKEND])
            return
        }
        when (source) {
            ModpackSource.MODRINTH -> ModpackRunner.downloadRemote(
                project = project,
                gameVersion = remoteVersion.trim().ifBlank { null },
                loader = remoteLoader,
                strings = strings,
                preferences = downloadPrefs,
            )
            // 这两个平台的文件清单由接口直接下发，没有「先下一个包」这一步。
            ModpackSource.FTB, ModpackSource.TECHNIC -> ModpackRunner.prepareFromPlatform(source, project, strings = strings)
            ModpackSource.LOCAL -> Unit
        }
    }

    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(Space.MD),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                Text(
                    strings[UiText.MODPACK_CARD_TITLE],
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                listOf(
                    ModpackSource.LOCAL to strings[UiText.MODPACK_SOURCE_LOCAL],
                    ModpackSource.MODRINTH to "Modrinth",
                    ModpackSource.FTB to "FTB",
                    ModpackSource.TECHNIC to "Technic",
                ).forEach { (value, label) ->
                    TextButton(
                        onClick = { source = value },
                        enabled = !busy,
                    ) {
                        Text(
                            label,
                        )
                    }
                }
            }

            if (source == ModpackSource.LOCAL) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.MD),
                ) {
                    OutlinedButton(
                        onClick = {
                            val picked = pickOpenFile(
                                pickers = backend?.filePickers,
                                title = strings[UiText.MODPACK_PICK_ARCHIVE],
                                extensions = ModpackImporter.SUPPORTED_EXTENSIONS,
                                strings = strings,
                            ) { error -> ModpackRunner.hint(error) }
                            if (picked != null) inspectArchive(picked)
                        },
                        enabled = enabled && !busy && !loadingPreview,
                    ) { Text(strings[UiText.MODPACK_PICK_FILE_ELLIPSIS]) }
                }
                if (archivePath.isBlank()) {
                    Text(
                        strings[UiText.MODPACK_LOCAL_HINT],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                RemoteSearchRow(
                    query = query,
                    onQueryChange = { query = it },
                    gameVersion = remoteVersion,
                    onGameVersionChange = { remoteVersion = it },
                    loader = remoteLoader,
                    onCycleLoader = { remoteLoader = nextRemoteLoader(remoteLoader) },
                    // Technic 的接口不接受游戏版本 / 加载器筛选，把这两栏藏掉，
                    // 免得人填了之后发现筛不动还以为是搜索坏了。
                    filterable = source != ModpackSource.TECHNIC,
                    searching = searching,
                    onSearch = { runSearch() },
                    enabled = enabled && !running && preparingSlug.isBlank(),
                    strings = strings,
                )
                Text(
                    when (source) {
                        ModpackSource.FTB ->
                            strings[UiText.MODPACK_NOTE_FTB]
                        ModpackSource.TECHNIC ->
                            strings[UiText.MODPACK_NOTE_TECHNIC]
                        else ->
                            strings[UiText.MODPACK_NOTE_MODRINTH]
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // 只有 Modrinth 那条路会在发请求前把中文换成英文（ModpackBrowser 里做的），
                // FTB / Technic 是本地按包名过滤，中文能不能命中取决于它们自己的包名，
                // 换词帮不上忙 —— 所以搜空时的提示只给 Modrinth 看。
                ChineseSearchHint(
                    query = query,
                    kind = SearchTerm.Kind.MODPACK,
                    // 这里不能只判 searchError.isBlank()：runSearch 把「一个都没搜到」也写进了
                    // searchError（那句「没搜到整合包…」），盲判会让提示永远不出现。
                    // 那种情况是空结果而不是失败，得当作 noResults 处理。
                    noResults = source == ModpackSource.MODRINTH &&
                        searched &&
                        results.isEmpty() &&
                        (searchError.isBlank() || searchError == strings[UiText.MODPACK_SEARCH_EMPTY_NARROW]),
                    onPick = { query = it },
                    onFeedback = { openSearchFeedback(shell = backend?.systemShell, strings = strings, onNotice = { ModpackRunner.hint(it) }) },
                )
                if (searchError.isNotBlank()) {
                    Text(searchError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (remoteNotice.isNotBlank()) {
                    Text(
                        remoteNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (remoteNoticeIsGood) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                }
                if (preparingSlug.isNotBlank()) {
                    Text(preparingDetail, style = MaterialTheme.typography.bodySmall)
                    val dp = downloadProgress
                    if (dp != null) ImportProgressBar(dp.fraction)
                }
                if (searched && results.isNotEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(Space.SM),
                    ) {
                        results.forEach { project ->
                            RemotePackRow(
                                project = project,
                                busySlug = preparingSlug,
                                enabled = enabled && !running && preparingSlug.isBlank(),
                                onInstall = { installRemote(project) },
                                strings = strings,
                            )
                        }
                    }
                }
            }

            if (archivePath.isNotBlank()) {
                Text(
                    archivePath,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (loadingPreview) {
                Text(strings[UiText.MODPACK_READING_ARCHIVE], style = MaterialTheme.typography.bodySmall)
            }

            previewError?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            preview?.let { p ->
                Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(p.manifest.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        strings.modpackFormatLine(p.layout.kind.labelOf(strings), p.manifest.summary),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        if (p.fileCount == 0) {
                            // MCBBS 包的模组实体全在 overrides/ 里，清单里没有可下载的文件。
                            // 这里不能只说「只有 overrides」——用户看不出里面到底有没有模组。
                            strings[UiText.MODPACK_PREVIEW_NO_DOWNLOAD]
                        } else {
                            strings.modpackFileCountSize(
                                files = p.fileCount,
                                sizeText = if (p.totalDownloadBytes < 0L) {
                                    strings[UiText.MODPACK_SIZE_UNKNOWN]
                                } else {
                                    formatSize(p.totalDownloadBytes, strings)
                                },
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (p.content.isEmpty) {
                        Text(
                            strings[UiText.MODPACK_CONTENT_EMPTY],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        Text(
                            strings.modpackContentFiles(p.content.totalFiles, p.content.describe(strings = strings)),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (p.content.modJars == 0 && p.manifest.kind == ModpackKind.MCBBS_V2) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    if (p.manifest.overrideDirs.isNotEmpty()) {
                        Text(
                            strings.modpackOverrideDirs(p.manifest.overrideDirs.joinToString(" → ")),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    p.manifest.warnings.forEach {
                        Text(
                            "· " + it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = allowOverwrite,
                            onCheckedChange = { allowOverwrite = it },
                            enabled = !running,
                        )
                        Text(
                            strings[UiText.MODPACK_ALLOW_OVERWRITE],
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            remoteManifest?.let { m ->
                Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(
                        m.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        strings.modpackSourceLine(m.kind.labelOf(strings), m.summary),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        strings.modpackRemoteFileCount(
                            files = m.files.size,
                            title = if (remotePackTitle.isNotBlank() && remotePackTitle != m.name) {
                                remotePackTitle
                            } else {
                                ""
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // 远程来源没有压缩包，所以「覆盖层」与「配置层」两栏本来就不存在。
                    // 与其显示两个 0 让人以为是坏了，不如明说这一段没有。
                    Text(
                        strings[UiText.MODPACK_REMOTE_NO_ARCHIVE],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    m.warnings.forEach {
                        Text(
                            "· " + it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    // 这里没有「允许覆盖已有存档」的勾选：那个开关管的是解压覆盖层时是否盖掉同名文件，
                    // 而这类平台根本不发压缩包。摆一个不起作用的勾选，比不摆更容易让人误会。
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                Button(
                    onClick = {
                        val fromPlatform = remoteManifest
                        if (fromPlatform != null) startManifestImport(fromPlatform) else preview?.let { startImport(it.archive) }
                    },
                    enabled = enabled && !running && (preview != null || remoteManifest != null) &&
                        preparingSlug.isBlank(),
                ) { Text(strings[UiText.MODPACK_START_IMPORT]) }
                if (running) {
                    OutlinedButton(onClick = { ModpackRunner.cancelImport() }) {
                        Text(strings[UiText.MODPACK_CANCEL])
                    }
                }
            }

            if (message.isNotBlank()) {
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (phase is ImportPhase.Failed || phase is ImportPhase.Canceled) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            val canceled = phase as? ImportPhase.Canceled
            if (canceled != null) {
                // 以前这里写「再点一次会续上没下完的」—— 与实现不符：再导入是整包重跑，
                // 而且「这个版本已经装过」还会另存一个实例目录。现在照实说，并把
                // 「只补缺的那几个」交给下面的补齐按钮（那才是真会续传的那条路）。
                Text(
                    strings.modpackCanceledAt(canceled.step.labelOf(strings)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            val snapshot = progress
            if (snapshot != null) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(
                        strings.stepDetailLine(snapshot.step.labelOf(strings), snapshot.detail),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (snapshot.total > 0L && snapshot.totalReliable) {
                        ImportProgressBar(snapshot.fraction)
                    }
                }
            }

            val finished = phase as? ImportPhase.Finished
            if (finished != null) {
                // 「导入完成」只在核对通过时才敢说。清单里有一个文件没落好，就说明这个实例
                // 是半成品 —— 用户拿它进游戏会看到缺模组的报错，比在这里承认没装齐糟得多。
                // 点过「补齐」并且补成功（repairedNow）之后，同一份结果也该亮绿灯。
                val incomplete = !finished.outcome.complete && !repairedNow
                Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(
                        strings.modpackFinishedTitle(finished.outcome.instance.name, incomplete),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (incomplete) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        strings.modpackFinishedDetail(
                            downloadedFiles = finished.outcome.downloadedFiles,
                            downloadedBytes = formatSize(finished.outcome.downloadedBytes, strings),
                            overrideFiles = finished.outcome.overrideFiles,
                            contentFiles = finished.outcome.content.totalFiles,
                            modJars = finished.outcome.content.modJars,
                            duration = formatDurationMs(finished.outcome.elapsedMs, strings),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (incomplete) {
                        Text(
                            ModpackVerifier.summarize(finished.outcome.fileIssues, strings),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Space.MD),
                        ) {
                            OutlinedButton(
                                onClick = { repairMissing(finished.outcome) },
                                enabled = enabled && !repairing && !running,
                            ) {
                                Text(
                                    if (repairing) {
                                        strings[UiText.MODPACK_REPAIRING]
                                    } else {
                                        strings[UiText.MODPACK_REPAIR_BUTTON]
                                    },
                                )
                            }
                            Text(
                                strings[UiText.MODPACK_REPAIR_HINT],
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (repairNotice.isNotBlank()) {
                        Text(
                            repairNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (repairError.isNotBlank()) {
                        Text(
                            repairError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    finished.outcome.warnings.forEach {
                        Text(
                            "· " + it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(onClick = { onImported(finished.outcome.instance) }) {
                        Text(strings[UiText.MODPACK_GO_LAUNCH])
                    }
                }
            }
        }
    }
}

/** 搜索行：关键词 + 游戏版本 + 加载器 + 搜索按钮。 */
@Composable
private fun RemoteSearchRow(
    query: String,
    onQueryChange: (String) -> Unit,
    gameVersion: String,
    onGameVersionChange: (String) -> Unit,
    loader: LoaderKind,
    onCycleLoader: () -> Unit,
    filterable: Boolean,
    searching: Boolean,
    onSearch: () -> Unit,
    enabled: Boolean,
    strings: UiStrings = UiStringsZhCn,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.SM),
    ) {
        androidx.compose.material3.OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(2f),
            singleLine = true,
            label = { Text(strings[UiText.MODPACK_SEARCH_LABEL]) },
            enabled = enabled,
        )
        if (filterable) {
            androidx.compose.material3.OutlinedTextField(
                value = gameVersion,
                onValueChange = onGameVersionChange,
                modifier = Modifier.weight(0.7f),
                singleLine = true,
                label = { Text(strings[UiText.MODPACK_GAME_VERSION_LABEL]) },
                enabled = enabled,
            )
            OutlinedButton(onClick = onCycleLoader, enabled = enabled) {
                Text(
                    if (loader == LoaderKind.VANILLA) {
                        strings[UiText.MODPACK_LOADER_ANY]
                    } else {
                        loaderNameOf(loader, strings)
                    },
                )
            }
        }
        Button(onClick = onSearch, enabled = enabled && !searching) {
            Text(
                if (searching) {
                    strings[UiText.MODPACK_SEARCHING]
                } else {
                    strings[UiText.MODPACK_SEARCH]
                },
            )
        }
    }
}

/**
 * 按来源去搜。三个平台的取数口径差得远，分派收在一处。
 *
 * 放在文件级而不是页面内部：Kotlin 的局部函数只能在自己的声明点之后调用，
 * 而它要用到的关键词、游戏版本、加载器本来就是页面里的普通变量，显式传进来更好读。
 */
private suspend fun searchSourceOf(
    source: ModpackSource,
    query: String,
    gameVersion: String?,
    loader: LoaderKind,
    strings: UiStrings = UiStringsZhCn,
): Outcome<List<ModProject>> = when (source) {
    ModpackSource.MODRINTH -> ModpackBrowser.search(query, gameVersion, loader, limit = 12, strings = strings)
    ModpackSource.FTB -> FtbModpacks.search(query, gameVersion, loader, limit = 12, strings = strings)
    // Technic 只有固定的几个包，不支持按游戏版本 / 加载器筛，也搜不了关键词以外的东西。
    ModpackSource.TECHNIC -> TechnicModpacks.search(query = query, limit = 12, strings = strings)
    ModpackSource.LOCAL -> Outcome.Ok(emptyList())
}

/** 一条搜索结果。正在准备的包显示进度文案，其余按钮禁用避免并发下载。 */
@Composable
private fun RemotePackRow(
    project: ModProject,
    busySlug: String,
    enabled: Boolean,
    onInstall: () -> Unit,
    strings: UiStrings = UiStringsZhCn,
) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(Space.MD),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                Text(project.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                val author = project.author?.takeIf { it.isNotBlank() }
                Text(
                    strings.modpackDownloadsLine(author ?: "", strings.downloadCountLabel(project.downloads)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (project.description.isNotBlank()) {
                    Text(
                        project.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (busySlug == project.slug) {
                Text(strings[UiText.INSTANCE_STEP_PREPARING], style = MaterialTheme.typography.bodySmall)
            } else {
                OutlinedButton(onClick = onInstall, enabled = enabled) {
                    Text(strings[UiText.MODPACK_INSTALL_THIS])
                }
            }
        }
    }
}

/** 整合包只会是原版之上的一层，所以加载器里没有 VANILLA：搜索留空反而更宽。 */
private fun nextRemoteLoader(current: LoaderKind): LoaderKind = when (current) {
    LoaderKind.FABRIC -> LoaderKind.FORGE
    LoaderKind.FORGE -> LoaderKind.NEOFORGE
    LoaderKind.NEOFORGE -> LoaderKind.QUILT
    else -> LoaderKind.FABRIC
}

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

private fun describeImportError(error: Throwable, strings: UiStrings = UiStringsZhCn): String =
    error.message?.takeIf { it.isNotBlank() }
        ?: (error::class.simpleName ?: strings[UiText.INSTANCE_UNKNOWN_ERROR])

@Composable
private fun ImportProgressBar(fraction: Float) {
    Column(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.small),
    ) {
        Column(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(6.dp)
                .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small),
        ) {}
    }
}

private fun formatSize(bytes: Long, strings: UiStrings = UiStringsZhCn): String {
    if (bytes < 0L) return strings[UiText.MODPACK_SIZE_UNKNOWN_SHORT]
    if (bytes < 1024L) return bytes.toString() + " B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble() / 1024.0
    var index = 0
    while (value >= 1024.0 && index < units.size - 1) {
        value /= 1024.0
        index++
    }
    return String.format(Locale.ROOT, "%.1f %s", value, units[index])
}

private fun formatDurationMs(millis: Long, strings: UiStrings = UiStringsZhCn): String {
    val seconds = millis / 1000L
    return when {
        seconds < 60L -> strings.modpackDurationSeconds(seconds)
        seconds < 3600L -> strings.modpackDurationMinutes(seconds / 60L, seconds % 60L)
        else -> strings.modpackDurationHours(seconds / 3600L, (seconds % 3600L) / 60L)
    }
}
