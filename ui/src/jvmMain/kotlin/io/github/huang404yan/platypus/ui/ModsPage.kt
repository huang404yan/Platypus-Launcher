package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import io.github.huang404yan.platypus.core.contract.GameDir
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.mod.ModInstallProgress
import io.github.huang404yan.platypus.core.contract.mod.ModQuery
import io.github.huang404yan.platypus.core.contract.mod.ModVersionFile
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
import io.github.huang404yan.platypus.core.engine.mods.DependencyInstallOutcome
import io.github.huang404yan.platypus.core.engine.mods.DependencyPlan
import io.github.huang404yan.platypus.core.engine.mods.LocalInstaller
import io.github.huang404yan.platypus.core.engine.mods.LocalKind
import io.github.huang404yan.platypus.core.engine.mods.ModDependencyResolver
import io.github.huang404yan.platypus.core.engine.mods.ModInstallFlow
import io.github.huang404yan.platypus.core.engine.mods.ModProject
import io.github.huang404yan.platypus.core.engine.mods.ModScanner
import io.github.huang404yan.platypus.core.engine.mods.ModrinthDependencySource
import io.github.huang404yan.platypus.core.engine.mods.ModrinthSource
import io.github.huang404yan.platypus.core.engine.mods.labelOf
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.engine.search.SearchTerm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 模组页：页内切换搜索安装与当前实例的已装维护。
 *
 * 「已装」复用版本设置里的同一块 [InstalledModsSection]，装完不用离开本页就能启停、删除、
 * 检查更新、查冲突或搬运隔离前的旧模组；选中实例仍是两栏共用的那一份。
 *
 * 装完一个模组会顺手把它的前置依赖树递归展开（A→B→C 三层也展开），列在结果列表上面让用户
 * 点一下「一次装齐」。查不到、没适配版本、实例里已经装过的逐条说明原因 —— 不能只说「装好啦」
 * 然后进游戏崩在加载器里。
 */
@Composable
fun ModsPage(
    initialGameRoot: String? = null,
    backend: LauncherBackend? = null,
    /** 左栏「刷新」按钮的信号：每点一次加一，页面拿它当 LaunchedEffect 的 key。 */
    refreshTick: Int = 0,
    /**
     * 进来时优先选中的实例（instanceKey 或目录都认）。
     *
     * 来自详情页的「去下载 Mod」：用户是从某个具体版本点过来的，落在这页还得自己再挑一遍
     * 就白点了。找不到就按原来的规则退到第一个，不影响从侧栏直接进来的人。
     */
    focusInstanceKey: String = "",
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层加分隔线。 */
    uiMode: UiMode = UiMode.DEFAULT,
) {
    val strings = LocalUiStrings.current
    val scope = rememberCoroutineScope()

    // 搜索与安装各一个实例：它们只拼地址、发请求，不持有页面状态，
    // 每次重组新建也不花什么；建一次留着反而会在换来源时拿到旧对象。
    val source = remember(strings) { ModrinthSource(strings) }
    val downloadPrefs = LocalDownloadPreferences.current
    val flow = remember(downloadPrefs) { ModInstallFlow(downloadPrefs) }

    var rootText by remember { mutableStateOf(initialGameRoot ?: defaultGameRoot()) }
    var instances by remember { mutableStateOf<List<Instance>>(emptyList()) }
    var scanError by remember { mutableStateOf("") }
    /** 选中的实例，用 instanceKey 记：切换目录后重新扫描，靠它把选择找回来。 */
var selectedKey by rememberSaveable { mutableStateOf("") }

var gameVersion by rememberSaveable { mutableStateOf("") }
var loader by rememberSaveable { mutableStateOf<LoaderKind?>(LoaderKind.FABRIC) }

    /**
     * 加载器是跟着哪个实例对齐的（instanceKey）。
     *
     * 用它而不是每次刷新都覆盖：用户手动轮换过加载器（比如拿 Fabric 实例去搜一个 Forge 包）
     * 的时候，刷一下列表不该把人家刚选的改回去；换了实例才重新对齐。
     */
    var loaderInstanceKey by remember { mutableStateOf("") }
var query by rememberSaveable { mutableStateOf("") }

    var results by remember { mutableStateOf<List<ModProject>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf("") }
    var searched by remember { mutableStateOf(false) }

    var installingSlug by remember { mutableStateOf("") }
    var progress by remember { mutableStateOf<ModInstallProgress?>(null) }
    /** 安装结果提示。 */
    var notice by remember { mutableStateOf("") }
    var showInstalled by remember { mutableStateOf(false) }

    /**
     * 装完模组后展开的前置依赖树。
     *
     * 以前这里只存一串 project_id（缺什么），界面上是「还差 N 个前置」加一个按钮，按下去才
     * 逐个装 —— 前置自己的前置没人管，装完照样崩。现在是先递归查出整棵树，连「前置的前置」
     * 「查不到 / 没适配版本 / 已装过」都摆出来，再一次性装。
     */
    var depPlan by remember { mutableStateOf<DependencyPlan?>(null) }
    /** 求解依赖树的过程中正在做什么（查询 N 个、解析 M 个），空串表示没在忙。 */
    var depStep by remember { mutableStateOf("") }
    var depsInstalling by remember { mutableStateOf(false) }

    /**
     * 正在把本地 .jar 复制进实例。
     *
     * 与联网安装的 [progress] 分开：这条路是 LocalFiles.copy 一整块，中间拿不到已复制字节数，
     * 只能说「正在复制哪个文件」。
     */
    var localBusy by remember { mutableStateOf(false) }
    var localCopying by remember { mutableStateOf("") }

    /** 正有文件悬在这一页上方（拖拽中）。松开或移出去就复位。 */
    var dragging by remember { mutableStateOf(false) }

    /** 扫游戏目录里的实例清单，尽量保住当前选择。 */
    suspend fun rescanInstances(): List<Instance> {
        if (rootText.isBlank()) {
            instances = emptyList()
            return emptyList()
        }
        val root = parsePath(rootText)
        val scanned = withContext(Dispatchers.IO) { a2SuspendAttemptOrNull { InstanceScanner.scan(root, strings) } }
        val registered = withContext(Dispatchers.IO) {
            loadRegisteredInstances { backend?.instances?.list().orEmpty() }
        }
        scanError = when {
            scanned == null -> strings.modsScanUnreadable(root.text)
            !scanned.isGameDirectory -> strings[UiText.MODS_NOT_GAME_DIR]
            else -> ""
        }
        // 登记的实例可能早就在资源管理器里被删了，只摘展示、不写盘（理由见 pruneMissing）。
        val live = pruneMissing(registered, scanned?.versionNames, scanned?.root)
        val merged = mergeInstances(live.kept, scanned?.instances.orEmpty(), scanned?.libraryVersions.orEmpty())
        instances = merged
        // 从详情页点过来时把那个实例选上。只在当前选择落空时才用 focus ——
        // 否则用户自己挑过之后每刷一次列表就被拽回去。
        if (selectedKey.isBlank() && focusInstanceKey.isNotBlank()) {
            val hit = merged.firstOrNull {
                instanceKey(it) == focusInstanceKey ||
                    it.directory.equals(focusInstanceKey, ignoreCase = true)
            }
            if (hit != null) selectedKey = instanceKey(hit)
        }
        if (merged.none { instanceKey(it) == selectedKey }) {
            // 选择失效就退到第一个：先按名字排，原版实例排后面（原版装不了模组）
            selectedKey = merged
                .sortedBy { it.loader == LoaderKind.VANILLA }
                .firstOrNull()
                ?.let { instanceKey(it) }
                .orEmpty()
        }
        return merged
    }

    /**
     * 把选中实例的游戏版本与加载器带进搜索条件。
     *
     * 加载器必须跟着实例走：默认是 Fabric，切到一个 NeoForge 实例还不改加载器的话，Modrinth
     * 会把 fabric 版的包当成「最新版」—— 装下去这个实例直接起不来。只在换了实例时对齐一次，
     * 用户手动轮换过的选择不覆盖。
     */
    fun syncSearchContext() {
        val target = instances.firstOrNull { instanceKey(it) == selectedKey } ?: return
        if (loaderInstanceKey != instanceKey(target)) {
            loaderInstanceKey = instanceKey(target)
            loaderOf(target.loader)?.let { loader = it }
        }
        // 实例自己记着 gameVersion，比让用户手打靠谱得多；用户改过的值不覆盖。
        if (gameVersion.isBlank() && target.gameVersion.isNotBlank()) {
            gameVersion = target.gameVersion
        }
    }

    suspend fun search() {
        val text = query.trim()
        if (text.isBlank()) {
            searchError = strings[UiText.MODS_SEARCH_NEED_QUERY]
            return
        }
        if (gameVersion.isBlank()) {
            // 留空会让 Modrinth 的 versions facet 被省略，pickBest 取到最新版模组（例如 mc26.3
            // 的 Sodium）—— 装进去要等启动崩溃才发现。宁可拦住。
            searchError = if (instances.isEmpty()) {
                strings[UiText.MODS_SEARCH_NEED_INSTANCE]
            } else {
                strings[UiText.MODS_SEARCH_NEED_VERSION]
            }
            return
        }
        searching = true
        searchError = ""
        try {
            when (val found = source.search(
                ModQuery(
                    text = text,
                    gameVersion = gameVersion.trim().ifBlank { null },
                    loader = loader ?: LoaderKind.VANILLA,
                ),
            )) {
                is Outcome.Ok -> results = found.value
                is Outcome.Failed -> {
                    results = emptyList()
                    searchError = found.reason.message
                }
                // 取消是用户离开页面，不该在界面上留一条红字
                Outcome.Cancelled -> results = emptyList()
            }
            searched = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            results = emptyList()
            searched = true
            searchError = e.message ?: e.toString()
        } finally {
            searching = false
        }
    }

    /**
     * 展开「装完这个模组还差什么」的依赖树。
     *
     * 只查询、不下载，所以结果可以先摆在界面上让用户看一眼再决定。递归展开是必须的：Sodium
     * 要 Fabric API，而 Fabric API 自己不缺东西；但很多模组是 A→B→C 三层，只装直接前置的话
     * 进游戏照样崩。
     */
    suspend fun solveDependencies(
        rootTitle: String,
        root: ModVersionFile,
        instanceDir: FsPath,
        kind: LoaderKind,
    ) {
        depStep = strings[UiText.MODS_DEP_RESOLVING]
        try {
            val plan = withContext(Dispatchers.IO) {
                val source = ModrinthDependencySource(gameVersion.trim().ifBlank { null }, kind)
                // 已经装过的（含刚装进去的那个根）不再下一遍：mods/ 里躺两份同名库，
                // Forge 会直接起不来
                val installedIds = ModDependencyResolver.installedProjectIds(ModScanner.modsDir(instanceDir), strings)
                // 走哪条路、四类怎么归堆都由核心层决定，这里只画
                ModDependencyResolver.planFor(
                    root = root,
                    title = rootTitle,
                    source = source,
                    installedProjectIds = installedIds,
                    onStep = { depStep = it },
                    strings = strings,
                )
            }
            // 一样都没查出来就别弹一张空卡片占位置
            depPlan = plan.takeIf { it.worthShowing }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 查不出依赖不该把「装好啦」这条提示也吞掉，单独说一句
            notice = (notice + " ").trim() + strings.modsDepLookupFailed(rootTitle, e.message ?: e.toString())
        } finally {
            depStep = ""
        }
    }

    suspend fun install(project: ModProject) {
        val target = instances.firstOrNull { instanceKey(it) == selectedKey }
        if (target == null) {
            notice = strings[UiText.MODS_INSTALL_NEED_INSTANCE]
            return
        }
        if (gameVersion.isBlank()) {
            notice = strings[UiText.MODS_INSTALL_NEED_VERSION]
            return
        }
        val kind = loader ?: LoaderKind.FABRIC
        val instanceDir = InstanceLayouts.of(target).gameDir
        installingSlug = project.slug
        progress = null
        notice = ""
        try {
            val done = withContext(Dispatchers.IO) {
                flow.installBest(
                    instanceDir = GameDir(instanceDir.text),
                    slug = project.slug,
                    gameVersion = gameVersion.trim().ifBlank { null },
                    loader = kind,
                    strings = strings,
                ) { p: ModInstallProgress -> progress = p }
            }
            when (done) {
                is Outcome.Failed -> notice = strings.modsInstallFailed(project.title, done.reason.message)
                Outcome.Cancelled -> notice = strings.modsInstallCancelled(project.title)
                is Outcome.Ok -> {
                    val outcome = done.value
                    val bytes = outcome.installed?.bytes ?: 0L
                    notice = strings.modsInstalledInto(
                        target.name,
                        project.title,
                        outcome.chosen.versionNumber,
                        formatSizeShort(bytes),
                    ) + when {
                        outcome.requiredDependencies.isNotEmpty() ->
                            strings.modsTailRequired(outcome.requiredDependencies.size)
                        outcome.optionalDependencies.isNotEmpty() ->
                            strings.modsTailOptional(outcome.optionalDependencies.size)
                        outcome.chosen.incompatibleDependencies.isNotEmpty() ->
                            strings.modsTailIncompatible(outcome.chosen.incompatibleDependencies.size)
                        outcome.chosen.embeddedDependencies.isNotEmpty() ->
                            strings.modsTailEmbedded(outcome.chosen.embeddedDependencies.size)
                        else -> strings[UiText.MODS_TAIL_DONE]
                    }
                    // 把整棵前置依赖树展开，卡片就摆在这个页面，用户当场就能装齐。
                    // 只展开直接前置是不够的：前置自己还可能有前置，漏一层进游戏照样崩。
                    solveDependencies(
                        rootTitle = project.title,
                        root = outcome.chosen,
                        instanceDir = instanceDir,
                        kind = kind,
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            notice = strings.modsInstallFailed(project.title, e.message ?: e.toString())
        } finally {
            installingSlug = ""
            progress = null
        }
    }

    /**
     * 把已经展开好的依赖树一次装齐。
     *
     * 装之前这棵树是 [ModDependencyResolver.solve] 查出来的（见 [install]），所以这里不再重复
     * 查版本，只下载。单个失败不中断整棵树：一个前置的版本被作者撤了，不该让其余九个白装；
     * 失败项留在 [DependencyInstallOutcome.failed] 里如实显示。
     */
    suspend fun installDependencies() {
        val plan = depPlan ?: return
        val target = instances.firstOrNull { instanceKey(it) == selectedKey } ?: return
        val dir = InstanceLayouts.of(target).gameDir
        depsInstalling = true
        depStep = ""
        notice = ""
        var outcome: DependencyInstallOutcome? = null
        try {
            outcome = withContext(Dispatchers.IO) {
                ModDependencyResolver.install(
                    gameDir = dir,
                    plan = plan,
                    onStep = { depStep = it },
                    onProgress = { progress = it },
                    strings = strings,
                    preferences = downloadPrefs,
                )
            }
            val done = outcome.installed
            val failed = outcome.failed
            notice = buildString {
                if (done.isNotEmpty()) {
                    append(
                        strings.modsDepsInstalled(
                            done.size,
                            done.joinToString(strings.listSeparator()) { it.title },
                        ),
                    )
                }
                if (failed.isNotEmpty()) {
                    if (isNotEmpty()) append(" ")
                    append(
                        strings.modsDepsMissing(
                            failed.size,
                            failed.joinToString(strings.listSeparator()) {
                                it.mod.title + strings.modsFailReason(it.mod.title, it.reason)
                            },
                        ),
                    )
                }
                if (failed.isEmpty() && plan.skipped.isEmpty()) append(strings[UiText.MODS_DEPS_ALL_DONE])
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            notice = strings.modsDepsInstallFailed(e.message ?: e.toString())
        } finally {
            depsInstalling = false
            depStep = ""
            progress = null
            // 装成功的那批不再需要提示；有失败就把它们留在计划里，让用户能再点一次
            val failed = outcome?.failed.orEmpty()
            depPlan = if (failed.isEmpty()) null else plan.copy(
                mods = failed.map { it.mod },
                skipped = emptyList(),
            )
        }
    }

    LaunchedEffect(Unit) {
        val repository = backend?.settings
        if (repository != null) {
            val stored = withContext(Dispatchers.IO) { a2SuspendAttemptOrNull { repository.load() } }
            if (stored != null && initialGameRoot.isNullOrBlank() && stored.defaultGameRoot.isNotBlank()) {
                rootText = stored.defaultGameRoot
            }
        }
        if (rootText.isNotBlank()) {
            rescanInstances()
            syncSearchContext()
        }
    }

    /**
     * 把用户自己下载好的 .jar 收进选中实例。
     *
     * 与 [install] 的差别只有文件从哪来：那个从 Modrinth 下，这个从用户磁盘复制。
     * 落到同一个 mods/、同一套重名规则，所以复用 core 的 [LocalInstaller] 而不是重写。
     *
     * 装完不展开依赖树 —— 本地 jar 里没有 Modrinth 的 project_id，查不出前置是谁，
     * 硬查只会得到一串「查不到」。提示里直接说清这件事，别让人以为漏了步骤。
     *
     * 收一批而不是一个：拖拽可以一次拖好几个文件进来，逐个调 [LocalInstaller.install]
     * 会得到一串各说各的提示，还会每装一个就重扫一遍。判断与复制本来就该整批做一遍
     * （core 那边一次 [LocalInstaller.install] 就有整批的 [LocalInstallResult.summary]）。
     */
    suspend fun installLocal(paths: List<FsPath>, skippedNote: String = "") {
        if (paths.isEmpty()) return
        val target = instances.firstOrNull { instanceKey(it) == selectedKey } ?: run {
            notice = strings[UiText.MODS_LOCAL_NEED_INSTANCE]
            return
        }
        val dir = InstanceLayouts.of(target).gameDir
        notice = ""
        localBusy = true
        try {
            // 只报「正在复制哪个文件」：LocalFiles.copy 是一整块，中间拿不到字节数。
            // 一批里报第一个就够，用户看到的是「正在复制 xxx.jar」，不会以为卡住了。
            val head = paths.first().name
            localCopying = head
            when (val done = LocalInstaller.install(dir, paths, kind = LocalKind.MOD, strings = strings)) {
                is Outcome.Ok -> {
                    val report = done.value
                    val text = report.summary(strings)
                    notice = if (report.rejected.isEmpty()) {
                        text + strings[UiText.MODS_LOCAL_NO_DEPS_HINT]
                    } else {
                        text
                    } + skippedNote
                    if (report.rejected.isEmpty()) depPlan = null
                }
                is Outcome.Failed -> notice = strings.modsInstallFailed(head, done.reason.message)
                Outcome.Cancelled -> notice = strings[UiText.MODS_LOCAL_CANCELLED]
            }
        } finally {
            localBusy = false
            localCopying = ""
        }
    }

    // 左栏那个「↻」：重扫目录里的实例。tick 为 0 是首次组合，不用重复扫。
    LaunchedEffect(refreshTick) {
        if (refreshTick > 0 && rootText.isNotBlank()) {
            rescanInstances()
            syncSearchContext()
        }
    }

    // 拖拽只在「选好了实例、手上没活」时认：没实例时拖进来也无处可放，
    // 与其收下再弹一句「先选实例」，不如一开始就不高亮。
    val canDrop = !localBusy && instances.isNotEmpty()
    val selectedInstance = instances.firstOrNull { instanceKey(it) == selectedKey }

    Column(
        Modifier
            .fillMaxSize()
            .dropZone(
                enabled = canDrop,
                onDragChange = { dragging = it },
                onFiles = { paths ->
                    val jars = matchingSuffixes(paths, LocalKind.MOD.suffixes)
                    if (jars.isEmpty()) {
                        notice = strings[UiText.MODS_DROP_NOT_JAR]
                    } else {
                        // 拖了一批、其中几个不是 .jar：说清另外几个没被收，别让用户以为全装上了。
                        val skipped = paths.size - jars.size
                        scope.launch {
                            installLocal(
                                jars,
                                if (skipped > 0) strings.modsDroppedNonJar(skipped) else "",
                            )
                        }
                    }
                },
            ),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Text(
            strings[UiText.MODS_TITLE],
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        if (dragging) {
            DropHint(strings[UiText.MODS_DROP_HINT])
        }
        // 3b 铺开（docs/76 批 3b + docs/94 R6）：按职责分三个分区，完整档卡片承载、
        // 简洁档单层加分隔线。
        SectionBlock(uiMode) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                OutlinedTextField(
                    value = rootText,
                    onValueChange = { rootText = it },
                    modifier = Modifier.weight(1f),
                    label = { Text(strings[UiText.MODS_GAME_DIR_LABEL]) },
                    singleLine = true,
                )
                OutlinedButton(
                    onClick = {
                        pickDirectory(backend?.filePickers, strings[UiText.MODS_PICK_GAME_DIR], rootText, strings = strings) { notice = it }
                            ?.let {
                                rootText = it.text
                                scope.launch { rescanInstances(); syncSearchContext() }
                            }
                    },
                ) { Text(strings[UiText.MODS_PICK_ELLIPSIS]) }
                OutlinedButton(
                    onClick = {
                        val picked = pickOpenFile(
                            pickers = backend?.filePickers,
                            title = strings[UiText.MODS_PICK_JAR],
                            extensions = listOf("jar"),
                            strings = strings,
                        ) { notice = it }
                        if (picked != null) scope.launch { installLocal(listOf(picked)) }
                    },
                    enabled = !localBusy && instances.isNotEmpty(),
                ) { Text(strings[UiText.MODS_INSTALL_FROM_FILE]) }
            }
            if (localBusy) {
                ModHint(
                    if (localCopying.isBlank()) {
                        strings[UiText.MODS_COPYING_PLAIN]
                    } else {
                        strings.modsCopying(localCopying)
                    },
                )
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
            InstancePicker(
                instances = instances,
                selectedKey = selectedKey,
                loading = instances.isEmpty() && scanError.isBlank(),
                onSelect = {
                    selectedKey = it
                    // 换实例等于换游戏版本，之前自动带出的版本要跟着换；
                    // 用户手填过的内容在这里没法分辨，直接按新实例重置更可预期。
                    gameVersion = ""
                    // 换实例要重新对齐加载器，见 syncSearchContext 的说明
                    loaderInstanceKey = ""
                    results = emptyList()
                    searched = false
                    notice = ""
                    depPlan = null
                    syncSearchContext()
                },
            )
            if (scanError.isNotBlank()) ModHint(scanError, error = true)
        }
        if (uiMode == UiMode.SIMPLE) {
            // 简洁档的分区界线：完整档靠卡片底色分界，不画线（与启动页侧栏同口径）。
            Box(
                Modifier.fillMaxWidth().height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            )
        }

        SectionBlock(uiMode) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                if (showInstalled) {
                    OutlinedButton(onClick = { showInstalled = false }) { Text(strings[UiText.MODS_SEARCH]) }
                    Button(onClick = { showInstalled = true }) { Text(strings[UiText.PACKS_INSTALLED_TITLE]) }
                } else {
                    Button(onClick = { showInstalled = false }) { Text(strings[UiText.MODS_SEARCH]) }
                    OutlinedButton(onClick = { showInstalled = true }) { Text(strings[UiText.PACKS_INSTALLED_TITLE]) }
                }
            }

            if (showInstalled) {
                if (selectedInstance == null) {
                    ModHint(strings[UiText.PACKS_PICK_INSTANCE_FIRST])
                } else {
                    InstalledModsSection(
                        instance = selectedInstance,
                        onOpenDownload = { showInstalled = false },
                        historyFile = backend?.configFiles?.modUpdates,
                        modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                    )
                }
            } else BrowseTab(
                modifier = Modifier.fillMaxWidth().weight(1f),
                query = query,
                onQueryChange = { query = it },
                onFeedback = { openSearchFeedback(shell = backend?.systemShell, strings = strings, onNotice = { notice = it }) },
                gameVersion = gameVersion,
                onGameVersionChange = { gameVersion = it },
                loader = loader,
                onCycleLoader = { loader = nextLoader(loader) },
                searching = searching,
                onSearch = { scope.launch { search() } },
                searchError = searchError,
                notice = notice,
                installingSlug = installingSlug,
                progress = progress,
                results = results,
                searched = searched,
                onInstall = { project -> scope.launch { install(project) } },
                depPlan = depPlan,
                depStep = depStep,
                depsInstalling = depsInstalling,
                onInstallDeps = { scope.launch { installDependencies() } },
                onDismissDeps = { depPlan = null },
            )
        }
    }
}

/** 搜索与安装：Modrinth 搜索 + 装进当前实例。结果列表占满整屏。 */
@Composable
private fun BrowseTab(
    modifier: Modifier,
    query: String,
    onQueryChange: (String) -> Unit,
    onFeedback: () -> Unit,
    gameVersion: String,
    onGameVersionChange: (String) -> Unit,
    loader: LoaderKind?,
    onCycleLoader: () -> Unit,
    searching: Boolean,
    onSearch: () -> Unit,
    searchError: String,
    notice: String,
    installingSlug: String,
    progress: ModInstallProgress?,
    results: List<ModProject>,
    searched: Boolean,
    onInstall: (ModProject) -> Unit,
    depPlan: DependencyPlan?,
    depStep: String,
    depsInstalling: Boolean,
    onInstallDeps: () -> Unit,
    onDismissDeps: () -> Unit,
) {
    val strings = LocalUiStrings.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.SM)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth < 560.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(strings[UiText.MODS_SEARCH_LABEL]) },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = gameVersion,
                        onValueChange = onGameVersionChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(strings[UiText.MODS_GAME_VERSION_LABEL]) },
                        singleLine = true,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                        OutlinedButton(onClick = onCycleLoader) {
                            Text(strings.modsLoaderLine(loaderLabel(loader, strings)))
                        }
                        Button(onClick = onSearch, enabled = !searching) {
                            Text(if (searching) strings[UiText.MODS_SEARCHING] else strings[UiText.MODS_SEARCH])
                        }
                    }
                }
            } else Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.weight(1f),
                    label = { Text(strings[UiText.MODS_SEARCH_LABEL]) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = gameVersion,
                    onValueChange = onGameVersionChange,
                    modifier = Modifier.width(180.dp),
                    label = { Text(strings[UiText.MODS_GAME_VERSION_LABEL]) },
                    singleLine = true,
                )
                OutlinedButton(onClick = onCycleLoader) {
                    Text(strings.modsLoaderLine(loaderLabel(loader, strings)))
                }
                Button(onClick = onSearch, enabled = !searching) {
                    Text(if (searching) strings[UiText.MODS_SEARCHING] else strings[UiText.MODS_SEARCH])
                }
            }
        }

        // 中文查询在这里不用做任何事：ModrinthSource 发请求前已经换成了英文词，
        // 用户敲「钠」点搜索就直接拿到结果。这里只在搜空时说明下一步，
        // 以及搜索框还空着时给几个常用词。
        ChineseSearchHint(
            query = query,
            kind = SearchTerm.Kind.MOD,
            noResults = searched && results.isEmpty() && searchError.isBlank(),
            onPick = onQueryChange,
            onFeedback = onFeedback,
        )

        NoticeFade(notice) { shown -> ModHint(shown) }
        if (searchError.isNotBlank()) ModHint("Modrinth：" + searchError, error = true)
        if (installingSlug.isNotBlank()) {
            ModHint(strings.modsInstalling(installingSlug, progressDetail(progress, strings)))
        }

        if (depPlan != null) {
            DependencyPlanCard(
                plan = depPlan,
                step = depStep,
                busy = depsInstalling,
                onInstall = onInstallDeps,
                onDismiss = onDismissDeps,
            )
        }

        Card(Modifier.fillMaxWidth().weight(1f)) {
            Column(Modifier.fillMaxSize().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                if (results.isEmpty()) {
                    ModHint(
                        if (searched) {
                            strings[UiText.MODS_NO_RESULTS]
                        } else {
                            strings[UiText.MODS_SEARCH_IDLE]
                        },
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(Space.MD)) {
                        items(results, key = { it.projectId }) { project ->
                            SearchResultRow(
                                project = project,
                                busy = installingSlug.isNotBlank(),
                                onInstall = { onInstall(project) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 实例选择条。
 *
 * 横向滚动而不是下拉：实例通常三五个，一眼能看全，也省了展开/收起的状态。
 * 原版实例排后面 —— 它们装不了模组，排在前面只会让人点了再发现不行。
 */
@Composable
private fun InstancePicker(
    instances: List<Instance>,
    selectedKey: String,
    loading: Boolean,
    onSelect: (String) -> Unit,
) {
    val strings = LocalUiStrings.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
        Text(
            if (instances.isEmpty()) {
                if (loading) {
                    strings[UiText.MODS_FINDING_INSTANCES]
                } else {
                    strings[UiText.MODS_NO_INSTANCES]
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
                        onClick = { onSelect(key) },
                        contentPadding = PaddingValues(horizontal = Space.MD, vertical = Space.XS),
                    ) {
                        Text(
                            strings.modsInstanceChip(
                                instance.name,
                                instance.gameVersion,
                                if (instance.loader == LoaderKind.VANILLA) {
                                    strings[UiText.INSTANCE_LOADER_VANILLA]
                                } else {
                                    loaderLabel(instance.loader, strings)
                                },
                            ),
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

internal fun nextLoader(current: LoaderKind?): LoaderKind? = when (current) {
    LoaderKind.FABRIC -> LoaderKind.FORGE
    LoaderKind.FORGE -> LoaderKind.QUILT
    LoaderKind.QUILT -> LoaderKind.NEOFORGE
    else -> LoaderKind.FABRIC
}

/** 实例记着的加载器 → 搜索用的加载器。原版实例没有加载器，返回 null 表示不动当前选择。 */
internal fun loaderOf(kind: LoaderKind): LoaderKind? = when (kind) {
    LoaderKind.VANILLA, LoaderKind.OTHER -> null
    else -> kind
}

internal fun loaderLabel(kind: LoaderKind?, strings: UiStrings = UiStringsZhCn): String = when (kind) {
    LoaderKind.FABRIC -> "Fabric"
    LoaderKind.FORGE -> "Forge"
    LoaderKind.QUILT -> "Quilt"
    LoaderKind.NEOFORGE -> "NeoForge"
    LoaderKind.LEGACY_FABRIC -> "Legacy Fabric"
    // LiteLoader 的模组不走 Modrinth 的加载器筛选（那边没有这个 facet），
    // 但实例标签上还得说清它是哪种加载器，所以只补名字、不补搜索条件。
    LoaderKind.LITELOADER -> "LiteLoader"
    else -> strings[UiText.MODS_LOADER_ANY]
}

@Composable
private fun SearchResultRow(project: ModProject, busy: Boolean, onInstall: () -> Unit) {
    val strings = LocalUiStrings.current
    // 照 Modrinth 网页那种列表：左边一张方图标，右边标题 + 下载量 + 简介 + 装。
    // 有图的条目一眼就能认出是哪个模组，纯文字列表必须逐个读完标题才知道。
    Card {
        Row(
            Modifier.fillMaxWidth().padding(Space.MD),
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModIcon(project, size = 44.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                    Text(project.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(
                        strings.modsDownloadCount(strings.downloadCountLabel(project.downloads)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                project.author?.let {
                    Text(strings.modsAuthor(it), style = MaterialTheme.typography.labelSmall)
                }
                Text(
                    project.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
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
}
@Composable
internal fun ModHint(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun progressDetail(progress: ModInstallProgress?, strings: UiStrings = UiStringsZhCn): String {
    if (progress == null) return ""
    val percent = if (progress.known) (progress.fraction * 100).toInt() else null
    return strings.modsProgressDetail(progress.stage.labelOf(strings), percent)
}

internal fun formatSizeShort(bytes: Long): String = when {
    bytes <= 0L -> "-"
    bytes < 1024L -> bytes.toString() + " B"
    bytes < 1024L * 1024L -> (bytes / 1024L).toString() + " KB"
    else -> String.format(java.util.Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0)
}

/**
 * 展开好的前置依赖树：按层缩进列出要装什么，被跳过的说清为什么，再给一个「一次装齐」。
 *
 * 为什么要按层列而不是只说「还差 3 个」：前置还可能有前置，用户看着一串扁平的包名
 * 分不清哪个是自己要的、哪个是被捎带的；装失败时也需要知道是哪一层断了。
 * 跳过的项（已装过 / 没有适配版本 / 查不到）单独一段，否则用户会以为「点了装齐」就一定齐。
 */
@Composable
private fun DependencyPlanCard(
    plan: DependencyPlan,
    step: String,
    busy: Boolean,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalUiStrings.current
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
            // 只有可选依赖时不存在「保持顺序」，标题得换，否则会写成「前置依赖 · 0 个」
            if (plan.mods.isNotEmpty()) {
                Text(
                    strings.modsDepsRequiredTitle(plan.mods.size),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            plan.mods.forEach { mod ->
                Text(
                    // 每层缩进两个全角空格，depth 0 就是用户自己点的那个
                    "　".repeat(mod.depth.coerceAtLeast(0)) +
                        (if (mod.depth > 0) "└ " else "") +
                        mod.title + " " + mod.file.versionNumber,
                    style = MaterialTheme.typography.labelSmall,
                )
                if (mod.requiredBy.isNotEmpty()) {
                    Text(
                        "　".repeat(mod.depth + 1) +
                            strings.modsDepRequiredBy(strings.modsNameList(mod.requiredBy)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (plan.optional.isNotEmpty()) {
                Text(
                    strings.modsOptionalTitle(plan.optional.size),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                plan.optional.forEach { dep ->
                    Text(
                        "· " + dep.title + " " + dep.file.versionNumber +
                            if (dep.suggestedBy.isNotBlank()) strings.modsDepSuggestedBy(dep.suggestedBy) else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            // 不兼容与已内置这两类以前根本没显示：用户装完看到「把它自己就能跑」就走了，
            // 进游戏才发现跟另一个模组一起用会崩，或者自己手动补装的那份库跟 jar 里那份打架。
            if (plan.blocking.isNotEmpty()) {
                Text(
                    strings.modsBlockingTitle(plan.blocking.size),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error,
                )
                plan.blocking.forEach { dep ->
                    val why = when {
                        dep.present -> strings[UiText.MODS_CONFLICT_PRESENT]
                        dep.planned -> strings[UiText.MODS_CONFLICT_PLANNED]
                        else -> strings[UiText.MODS_CONFLICT_OTHER]
                    }
                    val owner =
                        if (dep.declaredBy.isNotEmpty()) {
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
                plan.embedded.forEach { dep ->
                    // 拼接里凡是接 if 表达式都加括号：Kotlin 的 + 与 if 一起写时
                    // "a" + if (c) "x" else "y" + "z" 会被解析成 "a" + if (c) "x" else ("y" + "z")
                    val duplicate = if (dep.present) strings[UiText.MODS_EMBEDDED_DUP] else ""
                    val owner =
                        if (dep.bundledBy.isNotEmpty()) {
                            strings.modsDepBundledBy(strings.modsNameList(dep.bundledBy))
                        } else {
                            ""
                        }
                    Text(
                        "· " + dep.title + " " + strings[UiText.MODS_EMBEDDED_MARK] + duplicate + owner,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (dep.present) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (plan.skipped.isNotEmpty()) {
                Text(
                    strings.modsSkippedTitle(plan.skipped.size),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                plan.skipped.forEach { dep ->
                    Text(
                        "· " + dep.title + " —— " + dep.reason +
                            if (dep.requiredBy.isNotBlank()) strings.modsDepRequiredByShort(dep.requiredBy) else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            plan.warnings.forEach { warning ->
                Text("· " + warning, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
            Text(
                strings[UiText.MODS_DEPS_FOOTNOTE],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (step.isNotBlank()) {
                Text(step, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text("", modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss, enabled = !busy) { Text(strings[UiText.MODS_DISMISS]) }
                // 只有可选依赖时没有「装齐」这回事：留一个灰着的按钮比不留更让人疑惑
                if (plan.mods.isNotEmpty()) {
                    OutlinedButton(onClick = onInstall, enabled = !busy) {
                        Text(
                            if (busy) {
                                strings[UiText.MODS_INSTALLING_BUTTON]
                            } else {
                                strings[UiText.MODS_INSTALL_ALL]
                            },
                        )
                    }
                }
            }
        }
    }
}
