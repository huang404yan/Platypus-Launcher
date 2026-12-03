package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.component.Component
import io.github.huang404yan.platypus.core.engine.component.ComponentInventories
import io.github.huang404yan.platypus.core.engine.component.ComponentOps
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.instance.InstanceScanner
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.instance.instanceKey
import io.github.huang404yan.platypus.core.engine.instance.mergeInstances
import io.github.huang404yan.platypus.core.engine.instance.pruneMissing
import io.github.huang404yan.platypus.core.engine.mods.LocalInstaller
import io.github.huang404yan.platypus.core.engine.mods.LocalKind
import io.github.huang404yan.platypus.core.engine.mods.ModProject
import io.github.huang404yan.platypus.core.engine.packs.PackFileOps
import io.github.huang404yan.platypus.core.engine.packs.PackInstallProgress
import io.github.huang404yan.platypus.core.engine.packs.PackInstaller
import io.github.huang404yan.platypus.core.engine.packs.PackOrder
import io.github.huang404yan.platypus.core.engine.packs.PackKind
import io.github.huang404yan.platypus.core.engine.packs.PackScanner
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.packs.PackScanResult
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.engine.search.SearchTerm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// 以前这里有 PACKS_TAB_SHADERS / PACKS_TAB_RESOURCEPACKS 两个二级项 id。
// 现在光影与资源包是「下载」下面的两个平级项，页面直接收 PackKind，不再靠字符串猜。

/**
 * 光影 / 资源包页。
 *
 * 和模组页是同一套形状（选实例 → 看已装 / 联网搜着装），差在三个地方：
 * 1. 落盘目录是 `shaderpacks/` 或 `resourcepacks/`，不是 `mods/`；
 * 2. 文件是 `.zip`，停用后缀是 `.zip.disabled`（[PackFileOps] 那套）；
 * 3. 光影没有依赖关系，不用展开依赖树 —— 装了就能用，缺前置只可能是没装 Iris 本体。
 *
 * 为什么不复用一个「模组 / 光影 / 资源包」通用页：三者的元数据读法完全不同（模组读 jar 里的
 * fabric.mod.json，资源包读 pack.mcmeta，光影只能看有没有 shaders/），硬塞进一个页面会让
 * 每一处都变成 if 判断。
 */
@Composable
fun PacksPage(
    initialGameRoot: String? = null,
    backend: LauncherBackend? = null,
    /** 光影还是资源包。由 App.kt 按侧栏点的是哪一项决定。 */
    kind: PackKind = PackKind.SHADER,
    /** 左栏「刷新」按钮的信号：每点一次加一，页面拿它当 LaunchedEffect 的 key。 */
    refreshTick: Int = 0,
    /**
     * 从版本设置的「去下载光影 / 资源包」跳过来时带的实例 key。
     *
     * 只在当前选择落空时用它 —— 用户自己挑过别的实例之后，不能每刷一次就被拽回去。
     */
    focusInstanceKey: String = "",
) {
    val scope = rememberCoroutineScope()

    var rootText by remember { mutableStateOf(initialGameRoot ?: defaultGameRoot()) }
    var instances by remember { mutableStateOf<List<Instance>>(emptyList()) }
    var scanError by remember { mutableStateOf("") }
    /** 选中的实例，用 instanceKey 记：切换目录后重新扫描，靠它把选择找回来。 */
    var selectedKey by remember { mutableStateOf("") }
    /** 搜索与安装用的游戏版本，切实例时自动带出实例自己的值。 */
    var gameVersion by remember { mutableStateOf("") }

    var snapshot by remember { mutableStateOf<PackScanResult?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var opNotice by remember { mutableStateOf("") }
    var opError by remember { mutableStateOf("") }

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<ModProject>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf("") }
    var searched by remember { mutableStateOf(false) }
    var installingSlug by remember { mutableStateOf("") }
    var progress by remember { mutableStateOf<PackInstallProgress?>(null) }
    var notice by remember { mutableStateOf("") }

    /**
     * 正在把本地文件复制进实例。
     *
     * 与联网安装的 [progress] 分开：那条路有下载器报字节数，这条路是 LocalFiles.copy 一整块，
     * 只有「正在复制哪个文件」一句话可说。分开还避免两条路互相把对方的进度清掉。
     */
    var localBusy by remember { mutableStateOf(false) }
    var localCopying by remember { mutableStateOf("") }

    /** 正有文件悬在这一页上方（拖拽中）。松开或移出去就复位。 */
    var dragging by remember { mutableStateOf(false) }

    /** 扫游戏目录里的实例清单，尽量保住当前选择。 */
    suspend fun rescanInstances(): List<Instance> {
        if (rootText.isBlank()) {
            instances = emptyList()
            snapshot = null
            return emptyList()
        }
        val root = parsePath(rootText)
        val scanned = withContext(Dispatchers.IO) { runCatching { InstanceScanner.scan(root) }.getOrNull() }
        val registered = withContext(Dispatchers.IO) {
            runCatching { backend?.instances?.list() }.getOrNull().orEmpty()
        }
        scanError = when {
            scanned == null -> "读不了这个目录：" + root.text
            !scanned.isGameDirectory -> "这里不是游戏目录（缺少 versions/、libraries/ 或 assets/）"
            else -> ""
        }
        // 登记的实例可能早就在资源管理器里被删了，只摘展示、不写盘（理由见 pruneMissing）。
        val live = pruneMissing(registered, scanned?.versionNames, scanned?.root)
        val merged = mergeInstances(live.kept, scanned?.instances.orEmpty(), scanned?.libraryVersions.orEmpty())
        instances = merged
        if (merged.none { instanceKey(it) == selectedKey }) {
            val focused = focusInstanceKey.takeIf { it.isNotBlank() }?.let { key ->
                merged.firstOrNull { instanceKey(it) == key || it.directory.equals(key, ignoreCase = true) }
            }
            selectedKey = (focused ?: merged.firstOrNull())?.let { instanceKey(it) }.orEmpty()
        }
        return merged
    }

    /** 扫选中实例的 shaderpacks/ 或 resourcepacks/。 */
    suspend fun rescanPacks() {
        val target = instances.firstOrNull { instanceKey(it) == selectedKey }
        if (target == null) {
            snapshot = null
            return
        }
        scanning = true
        try {
            val dir = InstanceLayouts.of(target).gameDir
            val scanned = withContext(Dispatchers.IO) { runCatching { PackScanner.scan(kind, dir) }.getOrNull() }
            // 资源包的顺序由游戏的 options.txt 说了算，扫描器只按文件名排。
            // 不在这里按游戏那份顺序重排，用户进游戏调过的优先级在启动器里就看不见了 ——
            // 界面显示的与游戏实际加载的对不上，比不显示顺序更糟。
            snapshot = when {
                scanned == null -> null
                kind != PackKind.RESOURCE_PACK -> scanned
                else -> {
                    val keys = withContext(Dispatchers.IO) { runCatching { PackOrder.readKeys(dir) }.getOrNull() }
                    scanned.copy(packs = PackOrder.sort(scanned.packs, keys))
                }
            }
        } finally {
            scanning = false
        }
        if (gameVersion.isBlank() && target.gameVersion.isNotBlank()) {
            gameVersion = target.gameVersion
        }
    }

    /**
     * 当前选中实例的游戏目录（光影/资源包目录从它推），没有就返回 null。
     *
     * 关掉版本隔离的实例，游戏读的是游戏根目录下的 shaderpacks/ 与 resourcepacks/，
     * 这里必须跟着走，否则界面显示「没装光影」而游戏里明明有。
     */
    fun currentInstanceDir(): FsPath? {
        val target = instances.firstOrNull { instanceKey(it) == selectedKey } ?: return null
        return InstanceLayouts.of(target).gameDir
    }

    /**
     * 启用 / 停用：改的是文件名（.zip ↔ .zip.disabled）。
     *
     * 文件夹形态的包这里会失败并把原因显示出来 —— 对目录改名游戏照样认，假装停用只会让人困惑。
     */
    suspend fun setEnabled(component: Component, enabled: Boolean) {
        opNotice = ""
        opError = ""
        when (val done = withContext(Dispatchers.IO) { ComponentOps.setEnabled(component, enabled) }) {
            is Outcome.Ok -> {
                opNotice = (if (enabled) "已启用 " else "已停用 ") + done.value.name
                rescanPacks()
            }
            is Outcome.Failed -> opError = done.reason.message
            Outcome.Cancelled -> Unit
        }
    }

    suspend fun deletePack(component: Component) {
        opNotice = ""
        opError = ""
        when (val done = withContext(Dispatchers.IO) { ComponentOps.delete(component) }) {
            is Outcome.Ok -> {
                opNotice = if (done.value) "已删除 " + component.fileName else "文件已经不在了：" + component.fileName
                rescanPacks()
            }
            is Outcome.Failed -> opError = done.reason.message
            Outcome.Cancelled -> Unit
        }
    }

    /**
     * 把某个资源包往上或往下挪一格。
     *
     * [delta] 为 -1 是往上（优先级变高）、+1 是往下。挪完立刻写回 `options.txt` ——
     * 只在界面上换位置不落盘，等于骗人：进游戏一看顺序还是老样子。
     *
     * 只有资源包有这回事：光影由 Iris 按文件名挑一个生效，数据包按 `enabled` 标记、
     * 也不读顺序，给它们加「上移/下移」是凭空的按钮。
     */
    suspend fun movePack(component: Component, delta: Int) {
        opNotice = ""
        opError = ""
        val dir = currentInstanceDir() ?: return
        val current = snapshot?.packs.orEmpty()
        val index = current.indexOfFirst { it.fileName == component.fileName }
        if (index < 0) return
        val target = index + delta
        if (target !in current.indices) return
        val reordered = PackOrder.move(current, index, target)
        when (
            val done = withContext(Dispatchers.IO) {
                PackOrder.write(dir, reordered.map { PackOrder.keyOf(it.fileName) })
            }
        ) {
            is Outcome.Ok -> {
                // 说的是「到了第几位」而不是「挪了一格」：拖动一次可能跨好几格。
                opNotice = "已把 " + component.title + " 挪到第 " + (target + 1) + " 位"
                rescanPacks()
            }
            is Outcome.Failed -> opError = done.reason.message
            Outcome.Cancelled -> Unit
        }
    }

    suspend fun search() {
        searchError = ""
        notice = ""
        val text = query.trim()
        if (text.isEmpty()) {
            searchError = "先输入关键词，比如 " + packExampleOf(kind)
            return
        }
        if (gameVersion.isBlank()) {
            // 包对版本敏感：1.20.1 的资源包放到 1.21 上 pack_format 就对不上
            searchError = "先填游戏版本（如 1.20.1）。留空会搜到最新版的包，跟你的游戏对不上。"
            return
        }
        searching = true
        try {
            when (val found = PackInstaller.search(text, gameVersion.trim(), kind)) {
                is Outcome.Ok -> results = found.value
                is Outcome.Failed -> {
                    searchError = found.reason.message
                    results = emptyList()
                }
                Outcome.Cancelled -> results = emptyList()
            }
            searched = true
        } finally {
            searching = false
        }
    }

    suspend fun install(project: ModProject) {
        val dir = currentInstanceDir() ?: run {
            notice = "先选一个实例。"
            return
        }
        notice = ""
        installingSlug = project.slug
        progress = null
        try {
            when (val done = PackInstaller.install(dir, project.slug, gameVersion.trim().ifBlank { null }, kind) {
                progress = it
            }) {
                is Outcome.Ok -> {
                    val result = done.value
                    notice = "已装 " + result.entry.fileName + "（" + result.version + "，" +
                        formatBytesShort(result.downloadedBytes) + "）"
                    // 装完立刻刷新已装清单，切过去就能看见
                    rescanPacks()
                }
                is Outcome.Failed -> notice = "装 " + project.title + " 失败：" + done.reason.message
                Outcome.Cancelled -> notice = "已取消装 " + project.title + "。"
            }
        } finally {
            installingSlug = ""
            progress = null
        }
    }

    /** 这个页面收进来的本地文件，属于哪一类包（与当前页的 [kind] 是同一件事，转换只为复用 core）。 */
    val localKind = when (kind) {
        PackKind.SHADER -> LocalKind.SHADER
        PackKind.RESOURCE_PACK -> LocalKind.RESOURCE_PACK
        PackKind.DATAPACK -> LocalKind.DATAPACK
    }

    /**
     * 把用户自己下载好的 .zip 收进选中实例。
     *
     * 与「搜着装」走的是同一个目录、同一套停用命名，只是文件来源不同 —— 所以直接复用
     * core 的 [LocalInstaller]，不在这里另写一遍复制与重名判断。
     *
     * 分类固定按当前页的 [localKind]，不按包内容猜：用户点的是「光影」页的按钮，
     * 这时候再按内容把它判成资源包，等于偷偷改掉他刚选的意思。判不出类别只影响拖拽
     * （那条路没有「当前是哪一页」可依，见 [LocalInstaller.kindOf]）。
     */
    suspend fun installLocal(paths: List<FsPath>, skippedNote: String = "") {
        if (paths.isEmpty()) return
        val dir = currentInstanceDir()
        if (dir == null) {
            opError = "先选一个实例：包要放进这个实例自己的 " + kind.dirName + "/。"
            return
        }
        opNotice = ""
        opError = ""
        localBusy = true
        try {
            // 复制几十上百 MB 时界面得有个回话：这里只报「正在复制哪个文件」，
            // 不装进度条 —— LocalFiles.copy 是一整块，中间拿不到已复制字节数。
            localCopying = paths.first().name
            when (val done = LocalInstaller.install(dir, paths, kind = localKind)) {
                is Outcome.Ok -> {
                    val report = done.value
                    val text = report.summary() + skippedNote
                    if (report.rejected.isEmpty()) opNotice = text else opError = text
                    rescanPacks()
                }
                is Outcome.Failed -> opError = done.reason.message
                Outcome.Cancelled -> opNotice = "已取消。"
            }
        } finally {
            localBusy = false
            localCopying = ""
        }
    }

    /** 首次组合走完没有。用来区分「首屏」和「切二级页」两种重扫。 */
    var booted by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val repository = backend?.settings
        if (repository != null) {
            val stored = withContext(Dispatchers.IO) { runCatching { repository.load() }.getOrNull() }
            if (stored != null && initialGameRoot.isNullOrBlank() && stored.defaultGameRoot.isNotBlank()) {
                rootText = stored.defaultGameRoot
            }
        }
        if (rootText.isNotBlank()) {
            rescanInstances()
            rescanPacks()
        }
        booted = true
    }

    /*
     * 切换「光影 / 资源包」时必须重扫一次。
     *
     * 只靠上面那个 LaunchedEffect(Unit) 不够：它的 key 是 Unit，二级页切换只会重组、不会重启它，
     * 于是资源包页会一直挂着光影页扫出来的清单（实测：切到「资源包」后，标题写「资源包包」，
     * 已装列表里躺着三个光影包、路径还是 .../shaderpacks）。
     *
     * 顺手把上一次的搜索结果清掉，否则搜「complementary」的结果会跟着跑到资源包页去。
     */
    LaunchedEffect(kind) {
        if (!booted) return@LaunchedEffect
        results = emptyList()
        searched = false
        searchError = ""
        notice = ""
        opNotice = ""
        opError = ""
        rescanPacks()
    }

    // 左栏那个「↻」：把实例和已装清单都重扫一遍。tick 为 0 是首次组合，不重复扫。
    LaunchedEffect(refreshTick) {
        if (refreshTick > 0 && rootText.isNotBlank()) {
            rescanInstances()
            rescanPacks()
        }
    }

    val current = snapshot

    // 拖拽只在「选好了实例、手上没活」时认：没实例时拖进来也无处可放。
    val canDrop = !scanning && !localBusy && currentInstanceDir() != null

    Column(
        Modifier
            .fillMaxSize()
            .dropZone(
                enabled = canDrop,
                onDragChange = { dragging = it },
                onFiles = { paths ->
                    // 光影 / 资源包 / 数据包都是 .zip：按当前页的类别收，不按包内容猜
                    // （用户点的是光影页，按内容判成资源包等于偷偷改掉他的意思）。
                    val zips = matchingSuffixes(paths, localKind.suffixes)
                    if (zips.isEmpty()) {
                        opError = "拖进来的不是 " + kind.label + "：这一页只收 .zip。"
                    } else {
                        val skipped = paths.size - zips.size
                        scope.launch {
                            installLocal(
                                zips,
                                if (skipped > 0) "另外 " + skipped + " 个不是 .zip，没动它们。" else "",
                            )
                        }
                    }
                },
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (dragging) {
            DropHint("松手就放进这个实例的 " + kind.dirName + "/ —— 同名不同内容的不覆盖，只提示。")
        }
        // 别拼 kind.label + "包"：「资源包」+「包」会变成「资源包包」（实测出来的）
        Text(
            packPageTitle(kind),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            packPageIntro(kind),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = rootText,
                onValueChange = { rootText = it },
                modifier = Modifier.weight(1f),
                label = { Text("游戏目录（.minecraft）") },
                singleLine = true,
            )
            OutlinedButton(
                onClick = {
                    pickDirectory(backend?.filePickers, "选择游戏目录", rootText) { notice = it }
                        ?.let {
                            rootText = it.text
                            scope.launch { rescanInstances(); rescanPacks() }
                        }
                },
            ) { Text("选择…") }
            OutlinedButton(
                onClick = {
                    val picked = pickOpenFile(
                        pickers = backend?.filePickers,
                        title = "选一个" + kind.label,
                        extensions = listOf("zip"),
                    ) { opError = it }
                    if (picked != null) scope.launch { installLocal(listOf(picked)) }
                },
                enabled = !scanning && !localBusy && currentInstanceDir() != null,
            ) { Text("从本地文件安装…") }
            // 重扫按钮在左栏「下载 / 光影包」或「资源包」那一项上（↻）；这里不再放第二个入口。
            if (localBusy) {
                Text(
                    if (localCopying.isBlank()) "正在复制…" else "正在复制 " + localCopying,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (scanning) {
                Text(
                    "扫描中…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        PackInstancePicker(
            instances = instances,
            selectedKey = selectedKey,
            loading = scanning,
            onSelect = {
                selectedKey = it
                gameVersion = ""
                results = emptyList()
                searched = false
                notice = ""
                searchError = ""
                scope.launch { rescanPacks() }
            },
        )
        if (scanError.isNotBlank()) PackHint(scanError, error = true)

        BrowsePacksTab(
            modifier = Modifier.fillMaxWidth().weight(1f),
            kind = kind,
            kindLabel = kind.label,
            query = query,
            onQueryChange = { query = it },
            gameVersion = gameVersion,
            onGameVersionChange = { gameVersion = it },
            searching = searching,
            onSearch = { scope.launch { search() } },
            searchError = searchError,
            notice = notice,
            installingSlug = installingSlug,
            progress = progress,
            results = results,
            searched = searched,
            onInstall = { project -> scope.launch { install(project) } },
            installedModifier = null,
            snapshot = current,
            opNotice = opNotice,
            opError = opError,
            onRefresh = { scope.launch { rescanPacks() } },
            onToggleEnabled = { component, enabled -> scope.launch { setEnabled(component, enabled) } },
            onDelete = { component -> scope.launch { deletePack(component) } },
            // 只有资源包有顺序可言；光影与数据包传 null，那一列按钮就不出现。
            onMove = if (kind == PackKind.RESOURCE_PACK) {
                { component, delta -> scope.launch { movePack(component, delta) } }
            } else {
                null
            },
            kindDirName = kind.dirName,
        )
    }
}

/**
 * 实例选择条。与 ModsPage 里那条同形，但不排「原版靠后」—— 原版实例照样能用资源包，
 * 光影还要看有没有装 Iris，这一点在选择前无法可靠判断，就不做排序暗示。
 */
@Composable
private fun PackInstancePicker(
    instances: List<Instance>,
    selectedKey: String,
    loading: Boolean,
    onSelect: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            if (instances.isEmpty()) {
                if (loading) "正在找实例…" else "没有实例。先去「实例」页新建一个，或者把游戏目录改成装过版本的那个。"
            } else {
                "装在哪个实例里（共 " + instances.size + " 个）："
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (instances.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(instances, key = { instanceKey(it) }) { instance ->
                    val key = instanceKey(instance)
                    val active = key == selectedKey
                    OutlinedButton(
                        onClick = { onSelect(key) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            instance.name + "  ·  " + instance.gameVersion +
                                if (instance.loader == LoaderKind.VANILLA) "  原版" else "  " + loaderLabelOf(instance.loader),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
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

/**
 * 一屏两栏：上面搜 / 装，下面这个实例已经装了什么。
 *
 * 与模组页不同，这里没有二级切分 —— 光影和资源包通常只有几个，一次看完比来回切省事。
 */
@Composable
private fun BrowsePacksTab(
    modifier: Modifier,
    kind: PackKind,
    kindLabel: String,
    query: String,
    onQueryChange: (String) -> Unit,
    gameVersion: String,
    onGameVersionChange: (String) -> Unit,
    searching: Boolean,
    onSearch: () -> Unit,
    searchError: String,
    notice: String,
    installingSlug: String,
    progress: PackInstallProgress?,
    results: List<ModProject>,
    searched: Boolean,
    onInstall: (ModProject) -> Unit,
    /** 预留：调用方若想单独渲染已装区可以传自己的 Modifier；当前页面总是接在下面。 */
    installedModifier: Modifier?,
    snapshot: PackScanResult?,
    opNotice: String,
    opError: String,
    onRefresh: () -> Unit,
    onToggleEnabled: (Component, Boolean) -> Unit,
    onDelete: (Component) -> Unit,
    /** 上移 / 下移一格；null 表示这一类没有顺序可言（光影、数据包）。 */
    onMove: ((Component, Int) -> Unit)?,
    kindDirName: String,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                // 例子分开算：直接写成 a + if (…) x else y + z 会被解析成 a + (if … else (y + z))
                label = { Text("在 Modrinth 搜" + kindLabel + "（如 " + packExampleOf(kind) + "）") },
                singleLine = true,
            )
            OutlinedTextField(
                value = gameVersion,
                onValueChange = onGameVersionChange,
                modifier = Modifier.width(180.dp),
                label = { Text("游戏版本（必填）") },
                singleLine = true,
            )
            Button(onClick = onSearch, enabled = !searching) {
                Text(if (searching) "搜索中…" else "搜索")
            }
        }

        // 光影/资源包/数据包的中文叫法比模组更常用（「互补」「原味素材」「泰拉瑞斯」），
        // 中文关键词一律搜不到。
        ChineseSearchHint(
            query = query,
            kind = when (kind) {
                PackKind.SHADER -> SearchTerm.Kind.SHADER
                PackKind.RESOURCE_PACK -> SearchTerm.Kind.RESOURCE_PACK
                PackKind.DATAPACK -> SearchTerm.Kind.DATAPACK
            },
            onPick = onQueryChange,
        )

        NoticeFade(notice) { shown -> PackHint(shown) }
        if (searchError.isNotBlank()) PackHint("Modrinth：" + searchError, error = true)
        if (installingSlug.isNotBlank()) {
            PackHint("正在装 " + installingSlug + "…" + packProgressDetail(progress))
        }

        if (results.isNotEmpty()) {
            Card(Modifier.fillMaxWidth().weight(0.45f)) {
                Column(Modifier.fillMaxSize().padding(10.dp)) {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(results, key = { it.projectId }) { project ->
                            PackSearchRow(
                                project = project,
                                busy = installingSlug.isNotBlank(),
                                targetDir = kindDirName,
                                onInstall = { onInstall(project) },
                            )
                        }
                    }
                }
            }
        } else if (searched) {
            PackHint("没搜到。换个关键词，或者确认游戏版本填对了。")
        }

        InstalledPacksColumn(
            modifier = installedModifier ?: Modifier.fillMaxWidth().weight(1f),
            snapshot = snapshot,
            opNotice = opNotice,
            opError = opError,
            onRefresh = onRefresh,
            onToggleEnabled = onToggleEnabled,
            onDelete = onDelete,
            onMove = onMove,
        )
    }
}

/** 已装清单：统一组件行 + 停用分组 + 二次确认删除。 */
@Composable
private fun InstalledPacksColumn(
    modifier: Modifier,
    snapshot: PackScanResult?,
    opNotice: String,
    opError: String,
    onRefresh: () -> Unit,
    onToggleEnabled: (Component, Boolean) -> Unit,
    onDelete: (Component) -> Unit,
    onMove: ((Component, Int) -> Unit)?,
) {
    // 折成统一组件壳：图标、停用分组、删除措辞由 ComponentList 那一套统一，
    // 这一页只负责「扫描结果从哪来」和「点下去改哪个文件」。
    val inventory = remember(snapshot) { snapshot?.let { ComponentInventories.ofPacks(it) } }
    Card(modifier) {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (inventory == null) "已装" else "已装 · " + inventory.totalCount + " 个",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    inventory?.let {
                        Text(
                            it.dir.text,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                OutlinedButton(onClick = onRefresh) { Text("重新扫描") }
            }
            if (opNotice.isNotBlank()) PackHint(opNotice)
            if (opError.isNotBlank()) PackHint(opError, error = true)

            val current = inventory
            when {
                current == null -> PackHint("先选一个实例。")
                !current.exists -> PackHint("这个实例还没有 " + current.dir.name + "/ 目录。从上面搜一个装进来，或者把 .zip 手动放进去。")
                current.totalCount == 0 -> PackHint("空的。从上面搜一个装进来，或者把 .zip 手动放进 " + current.dir.name + "/。")
                else -> {
                    // 列表项带增删动画：停用会把这一条从「已启用」挪到「已停用」分组，
                    // 启用反过来，删除则整条消失 —— 没有这一步，它是在原地瞬间换位置的，
                    // 用户分不清「是我点错了」还是「它自己动了」。
                    // 简洁档不留动效时 MotionItem 返回空 Modifier，不挂 animateItem。
                    if (onMove != null) {
                        PackHint(
                            "上面的盖住下面的：排得越高优先级越高，最后才生效。" +
                                "这条顺序就是游戏 options.txt 里记的那份，改完下次启动就按这个走。",
                        )
                    }
                    // 拖动排序用的是 Compose 自己的手势，不复用 [Modifier.dropZone]：
                    // 那个只认从系统拖进来的文件（DragData.FilesList），列表内部换位置它看不见。
                    // 每个已启用条目各自记下「它现在在视口的哪一段」，松手时在拉起来的那一行
                    // 身上比较各段的中心，离得最近的那一行就是落点。之所以不让每一行自己判断
                    // 「手指进没进我的框」：行高不一致，中间有 8dp 的缝，落在缝里谁都不接。
                    // 这一份只在手势回调里读，不进组合，所以用普通 Map 而不是快照状态 ——
                    // 每次布局都往快照里写一遍是白白多出来的失效通知。
                    val rowBounds = remember { HashMap<Any, Pair<Float, Float>>() }
                    var draggedKey by remember { mutableStateOf<Any?>(null) }
                    var draggedOffset by remember { mutableFloatStateOf(0f) }
                    val listState = rememberLazyListState()
                    LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (current.disabled.isNotEmpty()) {
                            item(key = "disabled-group") {
                                DisabledComponentsGroup(
                                    components = current.disabled,
                                    busy = false,
                                    onToggleEnabled = onToggleEnabled,
                                    onDelete = onDelete,
                                )
                            }
                        }
                        itemsIndexed(current.enabled, key = { _, it -> it.id }) { index, component ->
                            // 每一行把自己的位置报上去（相对这个列表，随滚动一起变），
                            // 拉起来的那一行才知道别家在哪。
                            val draggable = onMove != null
                            Box(
                                MotionItem()
                                    .onGloballyPositioned { coords ->
                                        rowBounds[component.id] = coords.positionInParent().y to coords.size.height.toFloat()
                                    }
                                    .then(
                                        if (draggable) {
                                            Modifier.pointerInput(component.id) {
                                                detectDragGestures(
                                                    onDragStart = {
                                                        draggedKey = component.id
                                                        draggedOffset = 0f
                                                    },
                                                    onDrag = { change, amount ->
                                                        change.consume()
                                                        draggedOffset += amount.y
                                                    },
                                                    onDragEnd = {
                                                        val mine = rowBounds[component.id]
                                                        if (mine != null) {
                                                            val center = draggedCenterY(mine.first.toInt(), mine.second.toInt(), draggedOffset)
                                                            val order = current.enabled.map { it.id }
                                                            val targetId = dropTargetKey(
                                                                center,
                                                                order.mapNotNull { id ->
                                                                    rowBounds[id]?.let { DragRow(id, it.first + it.second / 2f) }
                                                                },
                                                            )
                                                            val target = order.indexOf(targetId)
                                                            if (target >= 0 && target != index) onMove(component, target - index)
                                                        }
                                                        draggedKey = null
                                                        draggedOffset = 0f
                                                    },
                                                    onDragCancel = {
                                                        draggedKey = null
                                                        draggedOffset = 0f
                                                    },
                                                )
                                            }
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .then(
                                        if (draggedKey == component.id) {
                                            // 被拖的那一行抬起来、半透明，让下面的落点看得见。
                                            Modifier.graphicsLayer {
                                                translationY = draggedOffset
                                                alpha = 0.85f
                                            }
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                ComponentRow(
                                    component = component,
                                    busy = false,
                                    onToggleEnabled = { onToggleEnabled(component, it) },
                                    onDelete = { onDelete(component) },
                                    onClick = { onToggleEnabled(component, !component.enabled) },
                                    hint = if (onMove == null) {
                                        null
                                    } else {
                                        "第 " + (index + 1) + " 位 · 点条目可停用，按住可拖动换位置"
                                    },
                                    trailing = {
                                        if (onMove != null) {
                                            // 排在「停用」左边的两个小箭头。到头那个变灰而不是消失 ——
                                            // 按钮时有时无会让整行左右乱跳。
                                            TextButton(
                                                onClick = { onMove(component, -1) },
                                                enabled = index > 0,
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                            ) { Text("上移") }
                                            TextButton(
                                                onClick = { onMove(component, 1) },
                                                enabled = index < current.enabled.lastIndex,
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                            ) { Text("下移") }
                                        }
                                    },
                                )
                            }
                        }
                    }
                    current.warnings.forEach { PackHint(it) }
                }
            }
        }
    }
}



@Composable
private fun PackSearchRow(project: ModProject, busy: Boolean, targetDir: String, onInstall: () -> Unit) {
    Card {
        // 和「下载 → Mod」的 SearchResultRow 同一个形状：左边一张预览图，右边文字。
        // 光影与资源包在 Modrinth 上同样有 icon_url，以前这里只有字，看着比 Mod 页糙一截。
        Row(
            Modifier.fillMaxWidth().padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            ModIcon(project, size = 44.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(project.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(
                        project.downloadsLabel + " 次下载",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                project.author?.let {
                    Text("作者 " + it, style = MaterialTheme.typography.labelSmall)
                }
                Text(
                    project.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        project.slug,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = onInstall, enabled = !busy) { Text("装进 " + targetDir + "/") }
                }
            }
        }
    }
}

@Composable
private fun PackHint(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun packProgressDetail(progress: PackInstallProgress?): String {
    if (progress == null) return ""
    return if (progress.total > 0L) {
        "（" + progress.step + " " + (progress.fraction * 100).toInt() + "%）"
    } else {
        "（" + progress.step + "）"
    }
}

private fun formatBytesShort(bytes: Long): String = when {
    bytes <= 0L -> "-"
    bytes < 1024L -> bytes.toString() + " B"
    bytes < 1024L * 1024L -> (bytes / 1024L).toString() + " KB"
    else -> String.format(java.util.Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0)
}

/** 搜索框里的示例关键词：三类包的热门包完全不同。 */
private fun packExampleOf(kind: PackKind): String = when (kind) {
    PackKind.SHADER -> "complementary、bsl、photon"
    PackKind.RESOURCE_PACK -> "fresh、faithful、xali"
    PackKind.DATAPACK -> "terralith、veinminer、tectonic"
}

/** 页面标题。数据包不是「XX包」的形状（「数据包包」读起来是错的），单独写。 */
private fun packPageTitle(kind: PackKind): String = when (kind) {
    PackKind.SHADER -> "光影包"
    PackKind.RESOURCE_PACK -> "资源包"
    PackKind.DATAPACK -> "数据包"
}

/** 页面说明：三类包的落盘目录与生效条件都不一样，别让用户猜。 */
private fun packPageIntro(kind: PackKind): String = when (kind) {
    PackKind.SHADER -> "从 Modrinth 搜光影，装进选中实例的 shaderpacks/。要先用 Iris 或 OptiFine 才能加载。"
    PackKind.RESOURCE_PACK -> "从 Modrinth 搜资源包，装进选中实例的 resourcepacks/。"
    // 数据包有两个常见坑：只对自己新建的世界生效，且被装的存档要开「允许作弊」才能用 /reload
    PackKind.DATAPACK ->
        "从 Modrinth 搜数据包，装进选中实例的 datapacks/，对所有存档生效。" +
            "已经建好的世界要重新进一次才读取它。"
}

/** 加载器名：光影页的实例标签上要显示，模组页那个是 private，这里留一份。 */
private fun loaderLabelOf(kind: LoaderKind): String = when (kind) {
    LoaderKind.FABRIC -> "Fabric"
    LoaderKind.FORGE -> "Forge"
    LoaderKind.QUILT -> "Quilt"
    LoaderKind.NEOFORGE -> "NeoForge"
    LoaderKind.LEGACY_FABRIC -> "Legacy Fabric"
    LoaderKind.LITELOADER -> "LiteLoader"
    LoaderKind.OPTIFINE -> "OptiFine"
    else -> "不限"
}
