package io.github.huang404yan.platypus.launcher.preview

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.packs.PackEntry
import io.github.huang404yan.platypus.core.engine.packs.PackFileOps
import io.github.huang404yan.platypus.core.engine.packs.PackInstallProgress
import io.github.huang404yan.platypus.core.engine.packs.PackInstaller
import io.github.huang404yan.platypus.core.engine.packs.PackKind
import io.github.huang404yan.platypus.core.engine.packs.PackOrder
import io.github.huang404yan.platypus.core.engine.packs.PackScanner
import io.github.huang404yan.platypus.core.engine.packs.PackScanResult
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.platform.fs.toFile

/**
 * 光影 / 资源包 / 数据包页（手机）。
 *
 * 和桌面端 PacksPage 是同一套逻辑（PackScanner / PackFileOps / PackInstaller 三个 core 类
 * 一行没重写），只是手机上放不下桌面的左右双栏，改成一条竖着滚的流：
 * 选实例 → 选是哪一类包 → 搜索装机 → 下面是已装清单。
 *
 * 桌面上「光影」「资源包」「数据包」是侧边栏的三个二级项，手机上侧边栏放不下二级，
 * 所以改成页面顶部三个按钮切换；切过去要重扫一次，否则会挂着另一种包扫出来的清单
 * （桌面端踩过：切到资源包页后，列表里躺着三个光影包）。
 *
 * 光影要先用 Iris 或 OptiFine 才能加载 —— 手机端目前还没有应用内启动游戏的能力
 * （安卓端的启动还在补，这一层先不做），
 * 所以这一页现在的用处是：在手机上把包装好，等启动能力接上后直接可用。
 */
@Composable
internal fun PacksPage() {
    val context = LocalContext.current
    val strings = LocalUiStrings.current
    val scope = rememberCoroutineScope()

    var granted by rememberFileAccessState(context)
    var root by remember { mutableStateOf(AndroidServices.gameRoot().text) }
    var instances by remember { mutableStateOf<List<Instance>>(emptyList()) }
    var selectedKey by remember { mutableStateOf("") }
    var gameVersion by remember { mutableStateOf("") }

    /** 当前看的是哪一类包。手机上由顶部三个按钮改这个值。 */
    var kind by remember { mutableStateOf(PackKind.SHADER) }

    var snapshot by remember { mutableStateOf<PackScanResult?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var opNotice by remember { mutableStateOf("") }
    var opError by remember { mutableStateOf("") }

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<ModProject>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }

    /**
     * 本地文件复制进度。
     *
     * 和上面那个 installState 分开：那条路是联网装，下载器会报字节数；这条路只是把用户挑中的
     * 那个 zip 从 cache 复制进实例目录，没有可报的进度，只有「正在复制哪个文件」。
     */
    var localBusy by remember { mutableStateOf(false) }
    var localCopying by remember { mutableStateOf("") }

    // 安装跑在进程级的 PackInstallRunner 里：切页、切光影/资源包都不会打断。
    val installState = PackInstallRunner.state.collectAsState().value

    /** 当前选中实例的游戏目录（关掉隔离时是游戏根目录）；没有就 null。 */
    fun currentInstanceDir(): FsPath? {
        val target = instances.firstOrNull { instanceKey(it) == selectedKey } ?: return null
        return InstanceLayouts.of(target).gameDir
    }

    /** 扫游戏目录里的实例，尽量保住当前选择。 */
    suspend fun rescanInstances() {
        val path = root.trim()
        if (path.isEmpty() || !granted) return
        val dir = parsePath(path)
        val scanned = withContext(Dispatchers.IO) {
            val registered = runCatching {
                AndroidServices.instances(dir).list()
            }.getOrNull().orEmpty()
            runCatching { InstanceScanner.scan(dir) }.getOrNull()?.let { scan ->
                // 登记的实例可能早就在资源管理器里被删了，只摘展示、不写盘（理由见 pruneMissing）。
                val live = pruneMissing(registered, scan.versionNames, scan.root)
                scan.copy(instances = mergeInstances(live.kept, scan.instances, scan.libraryVersions))
            }
        }
        val found = scanned?.instances.orEmpty()
        instances = found
        if (found.none { instanceKey(it) == selectedKey }) {
            selectedKey = found.firstOrNull()?.let { instanceKey(it) }.orEmpty()
        }
        // 同名状态字段有两处：这里只报「目录读不了」，搜索错误另有 searchError
        if (scanned == null) {
            searchError = "读不了这个目录：" + path
        } else if (!scanned.isGameDirectory) {
            searchError = "这个目录不是游戏目录（缺少 versions/、libraries/ 或 assets/）。"
        }
    }

    /**
     * 扫选中实例的 shaderpacks/ 或 resourcepacks/。
     *
     * 换实例时要把 gameVersion 清掉（见下面的点击回调）—— 1.20.1 的资源包放到 1.21 上
     * pack_format 就对不上，带着上一个实例的版本去搜会装错。
     */
    suspend fun rescanPacks() {
        val dir = currentInstanceDir()
        if (dir == null) {
            snapshot = null
            return
        }
        scanning = true
        try {
            val scanned = withContext(Dispatchers.IO) { runCatching { PackScanner.scan(kind, dir) }.getOrNull() }
            // 资源包的顺序由游戏 options.txt 说了算，扫描器只按文件名排；
            // 不按那份顺序重排，用户进游戏调过的优先级在启动器里就看不见（桌面端同一处逻辑）。
            snapshot = when {
                scanned == null -> null
                kind != PackKind.RESOURCE_PACK -> scanned
                else -> {
                    val keys = withContext(Dispatchers.IO) { runCatching { PackOrder.readKeys(dir) }.getOrNull() }
                    scanned.copy(packs = PackOrder.sort(scanned.packs, keys))
                }
            }
            val target = instances.firstOrNull { instanceKey(it) == selectedKey }
            if (gameVersion.isBlank() && target != null && target.gameVersion.isNotBlank()) {
                gameVersion = target.gameVersion
            }
        } finally {
            scanning = false
        }
    }

    suspend fun rescan() {
        rescanInstances()
        rescanPacks()
    }

    /**
     * 把某个资源包往上或往下挪一格。
     *
     * 只有资源包有顺序可言：光影由 Iris 按文件名挑一个生效，数据包看 enabled 标记、不读顺序。
     * 挪完立刻写回 options.txt —— 只在界面上换位置不落盘，等于骗人。
     */
    suspend fun movePack(entry: PackEntry, delta: Int) {
        val dir = currentInstanceDir() ?: return
        val current = snapshot?.packs.orEmpty()
        val index = current.indexOfFirst { it.fileName == entry.fileName }
        if (index < 0) return
        val target = index + delta
        if (target !in current.indices) return
        val reordered = PackOrder.move(current, index, target)
        opNotice = ""
        opError = ""
        when (val done = withContext(Dispatchers.IO) {
            PackOrder.write(dir, reordered.map { PackOrder.keyOf(it.fileName) })
        }) {
            is Outcome.Ok -> {
                opNotice = "已把 " + entry.title + " 挪到第 " + (target + 1) + " 位"
                rescanPacks()
            }
            is Outcome.Failed -> opError = done.reason.message
            Outcome.Cancelled -> Unit
        }
    }

    /** 启用 / 停用：改文件名，x.zip 与 x.zip.disabled 之间来回。文件夹形态的包会失败，原因显示出来。 */
    suspend fun toggleEnabled(entry: PackEntry, enabled: Boolean) {
        val dir = currentInstanceDir() ?: run {
            opError = "先选一个实例。"
            return
        }
        opNotice = ""
        opError = ""
        when (val done = withContext(Dispatchers.IO) {
            PackFileOps.setEnabled(PackScanner.dirOf(kind, dir), entry.fileName, enabled)
        }) {
            is Outcome.Ok -> {
                opNotice = (if (enabled) "已启用 " else "已停用 ") + done.value.name
                // 改名之后旧的条目、旧的选择都对不上，重扫最省事
                rescanPacks()
            }
            is Outcome.Failed -> opError = done.reason.message
            Outcome.Cancelled -> Unit
        }
    }

    /** 删一个包。**不进回收站**，所以界面必须二次确认。 */
    suspend fun deletePack(entry: PackEntry) {
        val dir = currentInstanceDir() ?: run {
            opError = "先选一个实例。"
            return
        }
        opNotice = ""
        opError = ""
        when (val done = withContext(Dispatchers.IO) {
            PackFileOps.delete(PackScanner.dirOf(kind, dir), entry.fileName)
        }) {
            is Outcome.Ok -> {
                opNotice = if (done.value) "已删除 " + entry.fileName else "文件本来就不在了：" + entry.fileName
                rescanPacks()
            }
            is Outcome.Failed -> opError = done.reason.message
            Outcome.Cancelled -> Unit
        }
    }

    suspend fun search() {
        val text = query.trim()
        searchError = ""
        notice = ""
        if (text.isBlank()) {
            searchError = "先输入关键词，比如 " + packExampleOf(kind)
            return
        }
        if (gameVersion.isBlank()) {
            searchError = "先填游戏版本（如 1.20.1）。留空会搜到最新版的包，跟你的游戏对不上。"
            return
        }
        searching = true
        try {
            when (val found = withContext(Dispatchers.IO) {
                PackInstaller.search(text, gameVersion.trim(), kind)
            }) {
                is Outcome.Ok -> results = found.value
                is Outcome.Failed -> {
                    results = emptyList()
                    searchError = found.reason.message
                }
                Outcome.Cancelled -> results = emptyList()
            }
        } finally {
            searched = true
            searching = false
        }
    }

    suspend fun install(project: ModProject) {
        val dir = currentInstanceDir() ?: run {
            notice = "先选一个实例：包要装进实例自己的 " + kind.dirName + "/，没有实例就没有目标目录。"
            return
        }
        notice = ""
        // 跑在进程级作用域里：切页不会打断，回来还能看到进度和结果。
        PackInstallRunner.start(
            instanceDir = dir.toFile(),
            instanceName = instances.firstOrNull { instanceKey(it) == selectedKey }?.name ?: "实例",
            slug = project.slug,
            title = project.title,
            gameVersion = gameVersion.trim().ifBlank { null },
            kind = kind,
            strings = strings,
        )
    }

    /**
     * 把用户自己下载好的 zip 收进选中实例。
     *
     * 与 [install] 的差别只有文件从哪来：那个从 Modrinth 下，这个从手机的存储里挑。
     * 落到同一个目录、同一套重名规则，所以复用 core 的 [LocalInstaller] 而不是重写一遍。
     *
     * 类型固定按当前页的 [kind]，不按文件名猜 —— 用户在光影页点「从本地文件安装」，
     * 拿一个其实是资源包的 zip 进来，也该放进 shaderpacks/；按内容判成资源包等于偷偷改了他的意思。
     *
     * 拿到的 content:// URI 没有可用路径，先复制到 cache 再交给 core（原因见 [UriFiles]）。
     */
    suspend fun installLocal(uri: android.net.Uri, dir: FsPath, targetKind: PackKind) {
        val picked = UriFiles.displayNameOf(context, uri)
        opNotice = ""
        opError = ""
        localBusy = true
        try {
            val (temp, copyError) = withContext(Dispatchers.IO) { UriFiles.copyToCache(context, uri, "pack-import") }
            if (temp == null) {
                opError = "选不了 " + picked + "：" + copyError
                return
            }
            localCopying = picked
            try {
                val localKind = when (targetKind) {
                    PackKind.SHADER -> LocalKind.SHADER
                    PackKind.RESOURCE_PACK -> LocalKind.RESOURCE_PACK
                    PackKind.DATAPACK -> LocalKind.DATAPACK
                }
                when (val done = withContext(Dispatchers.IO) {
                    LocalInstaller.install(dir, listOf(temp.toFsPath()), kind = localKind)
                }) {
                    is Outcome.Ok -> {
                        val report = done.value
                        if (report.rejected.isEmpty()) opNotice = report.summary() else opError = report.summary()
                        rescanPacks()
                    }
                    is Outcome.Failed -> opError = "装 " + picked + " 失败：" + done.reason.message
                    Outcome.Cancelled -> opError = "已取消。"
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
    val latestInstanceDir by rememberUpdatedState(currentInstanceDir())
    val latestKind by rememberUpdatedState(kind)
    val pickLocalPack = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val dir = latestInstanceDir
        val targetKind = latestKind
        if (dir == null) {
            opError = "先选一个实例：包要放进这个实例自己的 " + targetKind.dirName + "/。"
            return@rememberLauncherForActivityResult
        }
        scope.launch { installLocal(uri, dir, targetKind) }
    }

    /** 首屏扫完了没有。用来区分「首屏」和「切包的类别」两种重扫。 */
    var booted by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        granted = hasFileAccess(context)
        if (granted) rescan()
        booted = true
    }

    // 装完重扫一次：runner 只发布 doneAt 时间戳，页面回来看到变了就自己刷（理由同模组页）。
    LaunchedEffect(installState.doneAt) {
        if (installState.doneAt > 0L) rescanPacks()
    }

    /*
     * 切包的类别必须重扫一次，并清掉上一种包的搜索结果。
     *
     * 只靠上面那个 LaunchedEffect(Unit) 不够：它的 key 是 Unit，切按钮只会重组、不会重启它，
     * 于是资源包页会一直挂着光影扫出来的清单（桌面端就是这里踩的坑）。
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // 别拼 kind.label + "包"：「资源包」+「包」会变成「资源包包」（桌面端实测出来的）
                Text(
                    packPageTitle(kind),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    packPageIntro(kind),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PackKind.entries.forEach { option ->
                    val active = option == kind
                    OutlinedButton(
                        onClick = { if (!active) kind = option },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            packPageTitle(option),
                            style = MaterialTheme.typography.labelLarge,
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

        if (!granted) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("还没有文件访问权限", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Android 11 起要读 /storage/emulated/0，必须手动开「所有文件访问权限」。",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(onClick = { openAllFilesSettings(context) }) { Text("去授权") }
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = root,
                    onValueChange = { root = it },
                    modifier = Modifier.weight(1f),
                    label = { Text("游戏目录") },
                    singleLine = true,
                )
                Button(
                    onClick = {
                        granted = hasFileAccess(context)
                        scope.launch { rescan() }
                    },
                    enabled = !scanning && root.isNotBlank(),
                ) { Text(if (scanning) "扫描中…" else "刷新") }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (instances.isEmpty()) {
                        if (scanning) "正在找实例…" else "没有实例。先去「实例」页看看这个目录下有什么。"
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
                                onClick = {
                                    selectedKey = key
                                    // 换实例等于换游戏版本，之前带出来的版本要跟着换
                                    gameVersion = ""
                                    results = emptyList()
                                    searched = false
                                    notice = ""
                                    opNotice = ""
                                    opError = ""
                                    scope.launch { rescanPacks() }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    instance.name + "  ·  " + instance.gameVersion +
                                        (if (instance.loader == LoaderKind.VANILLA) "  原版" else "  " + packLoaderLabel(instance.loader)),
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

        if (searchError.isNotBlank() && !searched) {
            item { Text(searchError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    label = { Text("搜" + packLabelOf(kind) + "（" + packExampleOf(kind) + "）") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = gameVersion,
                    onValueChange = { gameVersion = it },
                    modifier = Modifier.width(130.dp),
                    label = { Text("游戏版本") },
                    singleLine = true,
                )
            }
        }

        item {
            Button(
                onClick = { scope.launch { search() } },
                enabled = !searching,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (searching) "搜索中…" else "在 Modrinth 搜索") }
        }

        if (notice.isNotBlank()) {
            item { Text(notice, style = MaterialTheme.typography.bodySmall) }
        }
        if (searchError.isNotBlank() && searched) {
            item {
                Text(
                    "Modrinth：" + searchError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (installState.busy) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "正在装 " + installState.title.ifBlank { installState.busySlug } + "…" +
                            packProgressDetail(installState.progress),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { PackInstallRunner.cancel() }) { Text("取消") }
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

        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (snapshot == null) "已装" else "已装 · " + snapshot!!.totalCount + " 个",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = { scope.launch { rescanPacks() } },
                    enabled = !scanning,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) { Text("重新扫描", style = MaterialTheme.typography.labelSmall) }
                OutlinedButton(
                    onClick = { pickLocalPack.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                    enabled = !localBusy && currentInstanceDir() != null,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) { Text("本地安装", style = MaterialTheme.typography.labelSmall) }
            }
        }
        snapshot?.let {
            item {
                Text(
                    it.dir.text,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (localBusy) {
            item {
                Text(
                    if (localCopying.isBlank()) "正在复制…" else "正在复制 " + localCopying,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (opError.isNotBlank()) {
            item { Text(opError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
        if (opNotice.isNotBlank()) {
            item {
                Text(
                    opNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        val snap = snapshot
        if (snap != null && !snap.exists) {
            item {
                Text(
                    "这个实例还没有 " + snap.dir.name + "/ 目录。从上面搜一个装进来，或者把 .zip 手动放进去。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else if (snap != null && snap.totalCount == 0) {
            item {
                Text(
                    "空的。从上面搜一个装进来，或者把 .zip 手动放进 " + snap.dir.name + "/。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (kind == PackKind.RESOURCE_PACK && snap != null && snap.packs.size > 1) {
            item {
                Text(
                    "上面的盖住下面的：排得越高优先级越高，最后才生效。" +
                        "这条顺序就是游戏 options.txt 里记的那份，改完下次启动就按这个走。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 已启用的单独排一遍，顺序按钮要知道自己是不是到头了；停用的跟在后面、没有顺序可言。
        val enabled = snap?.packs.orEmpty()
        itemsIndexed(enabled, key = { _, it -> it.path }) { index, entry ->
            InstalledPackRow(
                entry = entry,
                position = if (kind == PackKind.RESOURCE_PACK) index + 1 else null,
                onMove = if (kind == PackKind.RESOURCE_PACK) {
                    { delta -> scope.launch { movePack(entry, delta) } }
                } else {
                    null
                },
                canMoveUp = index > 0,
                canMoveDown = index < enabled.lastIndex,
                onToggleEnabled = { enabledNow -> scope.launch { toggleEnabled(entry, enabledNow) } },
                onDelete = { scope.launch { deletePack(entry) } },
            )
        }
        val disabled = snap?.disabled.orEmpty()
        items(disabled, key = { it.path }) { entry ->
            InstalledPackRow(
                entry = entry,
                position = null,
                onMove = null,
                canMoveUp = false,
                canMoveDown = false,
                onToggleEnabled = { enabledNow -> scope.launch { toggleEnabled(entry, enabledNow) } },
                onDelete = { scope.launch { deletePack(entry) } },
            )
        }

        snap?.warnings?.forEach { warning ->
            item {
                Text(
                    warning,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (searched) {
            item {
                Text(
                    if (results.isEmpty()) "没搜到。换个关键词，或者确认游戏版本填对了。" else "Modrinth 搜索结果",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            items(results, key = { it.projectId }) { project ->
                SearchResultRow(
                    project = project,
                    kind = kind,
                    busy = installState.busy,
                    onInstall = { scope.launch { install(project) } },
                )
            }
        }
    }
}

private fun packLabelOf(kind: PackKind): String = when (kind) {
    PackKind.SHADER -> "光影"
    PackKind.RESOURCE_PACK -> "资源包"
    PackKind.DATAPACK -> "数据包"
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
    PackKind.SHADER ->
        "每个实例有自己的 shaderpacks/。装进实例目录，互不影响。光影要先用 Iris 或 OptiFine 才能加载。"
    PackKind.RESOURCE_PACK ->
        "每个实例有自己的 resourcepacks/。装进实例目录，互不影响。"
    // 数据包还有一个坑：已经建好的世界要重新进一次才读取它
    PackKind.DATAPACK ->
        "每个实例有自己的 datapacks/，对这一版的所有存档生效。已经建好的世界要重新进一次才读取它。"
}

/** 实例标签上的加载器名。模组页那个是 private，这里留一份。 */
private fun packLoaderLabel(kind: LoaderKind): String = when (kind) {
    LoaderKind.FABRIC -> "Fabric"
    LoaderKind.FORGE -> "Forge"
    LoaderKind.QUILT -> "Quilt"
    LoaderKind.NEOFORGE -> "NeoForge"
    LoaderKind.LEGACY_FABRIC -> "Legacy Fabric"
    LoaderKind.LITELOADER -> "LiteLoader"
    LoaderKind.OPTIFINE -> "OptiFine"
    else -> "不限"
}

private fun packProgressDetail(progress: PackInstallProgress?): String {
    if (progress == null) return ""
    return if (progress.total > 0L) {
        "（" + progress.step + " " + (progress.fraction * 100).toInt() + "%）"
    } else {
        "（" + progress.step + "）"
    }
}

/**
 * 一条已装的包。
 *
 * 勾选框就是启用/停用，删除要二次确认——包文件不进回收站，点一下真没了。
 * 文件夹形态的包勾了会失败，原因由 PackFileOps 抛上来显示在下面一行。
 */
@Composable
private fun InstalledPackRow(
    entry: PackEntry,
    /** 资源包在已启用清单里的名次（从 1 起）；没有顺序概念的类别传 null。 */
    position: Int?,
    onMove: ((Int) -> Unit)?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = entry.enabled, onCheckedChange = { onToggleEnabled(it) })
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(entry.title, style = MaterialTheme.typography.bodyMedium)
                    if (position != null) {
                        Text(
                            "第 " + position + " 位" + (if (position == 1) "（优先级最低）" else ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    if (entry.enabled) fmtBytes(entry.sizeBytes) else "停用",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                buildString {
                    append(entry.fileName)
                    entry.packFormat?.let { append(" · pack_format ").append(it) }
                    if (entry.isDirectory) append(" · 文件夹")
                    if (!entry.enabled) append(" · 停用中（不会加载）")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            entry.problem?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("", modifier = Modifier.weight(1f))
                if (onMove != null) {
                    // 到头那个按钮变灰而不是消失：时有时无会让整行左右乱跳
                    TextButton(onClick = { onMove(-1) }, enabled = canMoveUp) { Text("上移") }
                    TextButton(onClick = { onMove(1) }, enabled = canMoveDown) { Text("下移") }
                }
                TextButton(onClick = { confirmDelete = true }, enabled = !confirmDelete) { Text("删除") }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删掉这个包？") },
            text = {
                Text(
                    "会直接删掉 " + entry.fileName + "，不进回收站。只是暂时不想用的话，把左边的勾去掉就行。",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) { Text("删除文件") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun SearchResultRow(
    project: ModProject,
    kind: PackKind,
    busy: Boolean,
    onInstall: () -> Unit,
) {
    Card {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(project.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(
                    project.downloadsLabel + " 次",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                project.description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    project.slug,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = onInstall, enabled = !busy) { Text("装进 " + kind.dirName + "/") }
            }
        }
    }
}
