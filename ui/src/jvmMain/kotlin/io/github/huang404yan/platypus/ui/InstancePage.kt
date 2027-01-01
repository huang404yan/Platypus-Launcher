package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.download.DownloadReport
import io.github.huang404yan.platypus.core.engine.guide.EmptyGuide
import io.github.huang404yan.platypus.core.engine.instance.DeletionPlan
import io.github.huang404yan.platypus.core.engine.instance.AxolotlImport
import io.github.huang404yan.platypus.core.engine.instance.ForeignGameRoots
import io.github.huang404yan.platypus.core.engine.instance.assignGroup
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceArchive
import io.github.huang404yan.platypus.core.engine.instance.InstanceBatchOps
import io.github.huang404yan.platypus.core.engine.instance.BatchReport
import io.github.huang404yan.platypus.core.engine.instance.InstanceCatalog
import io.github.huang404yan.platypus.core.engine.instance.InstanceCopier
import io.github.huang404yan.platypus.core.engine.instance.InstanceCopyScope
import io.github.huang404yan.platypus.core.engine.instance.InstanceDeleter
import io.github.huang404yan.platypus.core.engine.instance.InstanceSection
import io.github.huang404yan.platypus.core.engine.instance.InstanceScanner
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.platform.fs.toFile
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.engine.instance.LocalInstance
import io.github.huang404yan.platypus.core.engine.instance.MemoryDefaults
import io.github.huang404yan.platypus.core.engine.instance.PruneResult
import io.github.huang404yan.platypus.core.engine.instance.ScanResult
import io.github.huang404yan.platypus.core.engine.instance.formatBytes
import io.github.huang404yan.platypus.core.engine.instance.groupNames
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.instance.instanceKey
import io.github.huang404yan.platypus.core.engine.instance.instanceDirectoryKey
import io.github.huang404yan.platypus.core.engine.instance.loadRegisteredInstances
import io.github.huang404yan.platypus.core.engine.instance.mergeInstances
import io.github.huang404yan.platypus.core.engine.instance.missingNotice
import io.github.huang404yan.platypus.core.engine.instance.normalizeGroupName
import io.github.huang404yan.platypus.core.engine.instance.notePreview
import io.github.huang404yan.platypus.core.engine.instance.pruneMissing
import io.github.huang404yan.platypus.core.engine.instance.renameGroup
import io.github.huang404yan.platypus.core.engine.instance.sectionize
import io.github.huang404yan.platypus.core.engine.instance.withGroup
import io.github.huang404yan.platypus.core.engine.instance.withNote
import io.github.huang404yan.platypus.core.engine.mods.ModInstallFlow
import io.github.huang404yan.platypus.core.engine.version.ManifestVersion
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import io.github.huang404yan.platypus.core.engine.version.VersionScope
import io.github.huang404yan.platypus.core.engine.version.VersionType
import io.github.huang404yan.platypus.core.engine.runtime.GameJavaRules
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.runtime.findPreferredJava
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.install.InstallOutcome
import io.github.huang404yan.platypus.core.engine.install.InstallStep
import io.github.huang404yan.platypus.core.engine.install.OneClickInstaller
import io.github.huang404yan.platypus.core.engine.install.StepProgress
import io.github.huang404yan.platypus.core.engine.install.VanillaInstaller
import io.github.huang404yan.platypus.core.engine.install.VersionManifestCache
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 新建实例的整体阶段。
 *
 * 只在界面层用，不进 core：它描述的是「界面怎么表现一次安装」，不是业务模型。
 */
private sealed interface NewPhase {
    data object Idle : NewPhase

    data class Running(
        val step: InstallStep,
        val detail: String,
        val done: Long,
        val total: Long,
    ) : NewPhase

    data class Failed(val step: InstallStep, val message: String) : NewPhase

    /** [outcome] 里的 javaInstalled 为 true 表示这次真的从 Mojang 下了一个运行时。 */
    data class Done(val outcome: InstallOutcome) : NewPhase
}

/**
 * 实例页：扫描游戏目录、登记实例、新建实例、改内存。
 *
 * 三种来源在心智上要分开：
 * - **已登记**：本启动器建过或用户点过「登记」，存在 `<游戏目录>/platypus/instances.json`，能改内存；
 * - **仅扫描到**：目录里有 `versions/<id>/<id>.json`，但本启动器没记过，只读；
 * - **新建**：选一个版本走「下载 → 补 Java → 登记」，与下载页「一键安装」是同一条实现。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InstancePage(
    backend: LauncherBackend?,
    initialGameRoot: String?,
    onBack: () -> Unit = {},
    onLaunch: (Instance, String) -> Unit = { _, _ -> },
    onOpenSetup: (Instance) -> Unit = {},
    onOpenDownload: () -> Unit = {},
) {
    var rootText by remember { mutableStateOf(initialGameRoot ?: defaultGameRoot()) }
    // 「设置 → 启动设置 → 默认内存」的那个数。新建表单的滑条从它起步 ——
    // 以前表单写死 Instance.DEFAULT_MEMORY_MB，设置里改了默认值对新实例根本不生效。
    var defaultMemoryMb by remember { mutableStateOf(Instance.DEFAULT_MEMORY_MB) }
    var result by remember { mutableStateOf<ScanResult?>(null) }
    var registered by remember { mutableStateOf<List<Instance>>(emptyList()) }
    var message by remember { mutableStateOf("") }

    var showForm by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf<NewPhase>(NewPhase.Idle) }

    var editNotice by remember { mutableStateOf("") }

    /** 卡片内存松手后的乐观值：instanceKey → MB，提交完成或失败后撤掉。 */
    var pendingMemory by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    /** 内存提交与列表快照共用一把锁：写盘串行，列表快照不能越过已提交的内存值。 */
    val memoryLock = remember { Mutex() }

    /** 正在确认删除的实例（null = 没有弹窗）。 */
    var deleteTarget by remember { mutableStateOf<Instance?>(null) }
    /** 弹窗里算出来的删除计划：路径、文件数、字节数、能不能删。 */
    var deletePlan by remember { mutableStateOf<DeletionPlan?>(null) }
    /** 「连存档一起删」勾选框；默认不勾，存档是唯一重新下载不回来的东西。 */
    var deleteSavesToo by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    /** 实例列表的过滤词；空串 = 不筛。 */
var query by rememberSaveable { mutableStateOf("") }
    /** 「登记的实例目录已经不在了」那一行提示；没有摘掉任何东西就是空串。 */
    var prunedNotice by remember { mutableStateOf("") }
    /** 正在改分组的实例（null = 没开对话框）。 */
    var groupTarget by remember { mutableStateOf<Instance?>(null) }
    /**
     * 是否按分组分段摆卡片。
     *
     * 默认关：老用户进来时看到的应该还是原来那一整片，突然被切成几段会以为列表错乱。
     * 只要有一条实例有组名，按钮旁边就会写「N 个已分组」，提示这个开关有用。
     */
    var groupBySection by remember { mutableStateOf(false) }

    /** 「从别的启动器导入」对话框开着没有。 */
    var importOpen by remember { mutableStateOf(false) }

    /** 扫到的几处别的启动器目录。 */
    var importFound by remember { mutableStateOf<List<ForeignGameRoots.Found>>(emptyList()) }

    /**
     * 是否正在扫。
     *
     * 扫目录要走一次盘（Prism 那种每条实例还得展开一层），所以点按钮先把对话框打开
     * 显示「正在找」，扫完再填进来 —— 而不是点下去先卡几秒、画面什么都不动。
     */
    var importScanning by remember { mutableStateOf(false) }
    var importAxolotlFound by remember { mutableStateOf<List<FsPath>>(emptyList()) }
    var importAxolotlScanning by remember { mutableStateOf(false) }
    var importAxolotlConverting by remember { mutableStateOf(false) }
    var importAxolotlMessage by remember { mutableStateOf("") }

    /** 「批量分组」对话框开着没有。 */
    var batchGroupOpen by remember { mutableStateOf(false) }

    /** 批量多选态：true 时卡片带勾选框，列表下方出批量操作栏（docs/73 B13）。 */
    var batchSelecting by rememberSaveable { mutableStateOf(false) }

    /** 批量勾选的实例 key（instanceKey）。存 key 不存对象：重扫后列表重建仍对得上。 */
    var batchPicked by rememberSaveable { mutableStateOf(listOf<String>()) }

    /** 正在跑一轮批量操作；期间批量按钮全部按不动。 */
    var batchRunning by remember { mutableStateOf(false) }

    /** 「批量改内存与 Java」对话框开着没有。 */
    var batchEditOpen by remember { mutableStateOf(false) }

    /** 正在整组改名的那个组名（null = 没开对话框）。 */
    var renameGroupTarget by remember { mutableStateOf<String?>(null) }

    /**
     * 哪一张卡的「移除登记」点过一下、正在等第二下（存的是 instanceKey，null = 没有）。
     *
     * 状态放在页面而不是卡片里：卡片被 key(instanceKey(...)) 包着，但一页十几张卡共用
     * 「同一时刻只有一行在等确认」这条规矩 —— 点 A 再点 B，A 要自己变回「移除登记」。
     * 判断逻辑在 core 的 ConfirmArm，这里只存一个 key。
     */
    var armedRemoveKey by remember { mutableStateOf<String?>(null) }

    /** 正在确认复制的实例（null = 没开对话框）。 */
    var copyTarget by remember { mutableStateOf<Instance?>(null) }

    /** 复制进度；null = 没在复制。 */
    var copyProgress by remember { mutableStateOf<CopyProgress?>(null) }

    /** 还原进行中：一次只允许一个 —— 还原要往 versions/ 里建目录，同时点两下会出来两份。 */
    var restoring by remember { mutableStateOf(false) }

    /** 正在写备注的实例（null = 没开对话框）。 */
    var noteTarget by remember { mutableStateOf<Instance?>(null) }

    val strings = LocalUiStrings.current
    val downloadPrefs = LocalDownloadPreferences.current
    val scope = rememberCoroutineScope()
    // 后台修复任务：卡片按钮据此在修复进行中禁用。
    val repairJobs by RepairRunner.jobs.collectAsState()

    /**
     * 登记的实例里，磁盘上还在的那些。
     *
     * 扫描结果自带 `versions/` 名单，直接拿来当判据，不用逐条 File.exists()（那会是几十次系统调用）。
     * 没扫到目录（`scan == null` 或它没带上名单）时名单是 null，pruneMissing 原样放过 ——
     * 目录暂时读不到不该表现成「登记的版本全没了」。
     *
     * 纯内存过滤，不需要再切一次 IO 线程。
     */
    fun liveRegistered(scan: ScanResult?, saved: List<Instance>): PruneResult =
        pruneMissing(saved, scan?.versionNames, scan?.root)

    suspend fun rescan() {
        val text = rootText.trim()
        val scan = withContext(Dispatchers.IO) {
            if (text.isEmpty()) null else InstanceScanner.scan(parsePath(text), strings)
        }
        // 扫盘不占锁；读登记表与应用结果在锁内完成，避免把内存提交前的旧快照盖回去。
        memoryLock.withLock {
            val saved = withContext(Dispatchers.IO) {
                if (backend == null) {
                    emptyList()
                } else {
                    loadRegisteredInstances { backend.instances.list() }
                }
            }
            result = scan
            // 登记的实例可能早就在资源管理器里被删掉了，这里只摘展示、不写盘（理由见 pruneMissing）。
            val live = liveRegistered(scan, saved)
            registered = live.kept
            prunedNotice = missingNotice(live.missing, strings).orEmpty()
        }
    }

    /**
     * 把用户在这里选定的游戏目录写成「上次用的那个」（settings.defaultGameRoot）。
     *
     * 只认「扫描」「选目录」「导入后切换」这类用户明说换目录的动作。「直接调用」不在这条路上：
     * 它把这里扫到的根目录（rootText）一并交给 App 带给启动页，启动页只临时切过去，全局目录不动
     * （见 LaunchPage 的 directLaunchRoot）。
     */
    fun rememberRoot(root: String) {
        val cleaned = root.trim()
        if (cleaned.isEmpty() || backend == null) return
        val repository = backend.settings ?: return
        scope.launch {
            runCancellableCatching {
                withContext(Dispatchers.IO) { repository.edit { it.copy(defaultGameRoot = cleaned) } }
            }
        }
    }

    /**
     * 找本机其它启动器的游戏目录。
     *
     * 先把对话框开起来显示「正在找」，再走盘 —— Prism 那种每个实例目录还得展开一层，
     * 点下去卡两三秒而画面不动，用户会以为按钮坏了。
     */
    fun pickImportDirectory() {
        val picked = pickDirectory(
            backend?.filePickers,
            strings[UiText.IMPORT_DIRECTORY_TITLE],
            rootText,
            strings = strings,
            onFailure = { editNotice = it },
        ) ?: return
        importOpen = true
        importFound = emptyList()
        importAxolotlFound = emptyList()
        importAxolotlMessage = ""
        importAxolotlConverting = false
        importScanning = true
        importAxolotlScanning = true
        scope.launch {
            val standard = withContext(Dispatchers.IO) { runCancellableCatching { ForeignGameRoots.discoverAt(picked) } }
            val axolotl = withContext(Dispatchers.IO) { runCancellableCatching { AxolotlImport.discoverAt(picked) } }
            importFound = standard.getOrDefault(emptyList())
            importAxolotlFound = axolotl.getOrDefault(emptyList()).map { it.root }
            importAxolotlMessage = (standard.exceptionOrNull() ?: axolotl.exceptionOrNull())?.let { describe(it, strings) }.orEmpty()
            importScanning = false
            importAxolotlScanning = false
        }
    }

    /**
     * 把游戏目录切到别处那一份，然后重扫。
     *
     * 只换目录、不复制文件：几个 G 的东西没有进度条就是在假装卡死，复制到一半断电
     * 还会留下半个目录；而且存档留在原地，用户回原来的启动器还能接着玩。
     */
    fun useRoot(path: FsPath) {
        importOpen = false
        importAxolotlConverting = false
        rootText = path.text
        rememberRoot(path.text)
        editNotice = strings.switchedRoot(path.text)
        scope.launch { rescan() }
    }

    fun convertAxolotlRoot(root: FsPath) {
        if (importAxolotlConverting) return
        importAxolotlConverting = true
        importAxolotlMessage = ""
        scope.launch {
            var errorText = ""
            val result = withContext(Dispatchers.IO) {
                runCancellableCatching { AxolotlImport.convert(root) }
                    .onFailure { errorText = describe(it, strings) }
                    .getOrNull()
            }
            importAxolotlConverting = false
            if (result == null) {
                importAxolotlMessage = strings.axolotlFailed(errorText)
                return@launch
            }
            when (result) {
                is Outcome.Ok -> {
                    val converted = result.value
                    val summary = strings.axolotlImported(converted.importedCount, converted.skippedCount, converted.linksCreated)
                    val warnings = converted.allWarnings
                    val warningText = if (warnings.isEmpty()) "" else strings.axolotlWarnings(warnings.size, warnings.take(3).joinToString("; "))
                    if (converted.importedCount > 0 || converted.skippedCount > 0) {
                        useRoot(converted.root)
                        if (warningText.isNotBlank()) editNotice = editNotice + " " + warningText
                    } else {
                        importAxolotlMessage = listOf(summary, warningText).filter { it.isNotBlank() }.joinToString(" ")
                    }
                }
                is Outcome.Failed -> importAxolotlMessage = strings.axolotlFailed(result.reason.message)
                Outcome.Cancelled -> importAxolotlMessage = strings.axolotlFailed(strings[UiText.INSTANCE_UNKNOWN_ERROR])
            }
        }
    }

    /** 把「仅扫描到」的实例登记下来：内存用默认值，Java 找主版本精确匹配的那个。 */
    fun register(instance: Instance) {
        if (backend == null) {
            message = strings[UiText.INSTANCE_ERR_NO_REGISTRY]
            return
        }
        // 登记只依赖登记表目录，不能等 Java 扫描：扫描会读注册表并试跑候选进程，
        // 耗时甚至抛错都不该让用户点了保存却既没落盘也没有回话。
        val immediate = instance.copy(
            name = instance.name.ifBlank { instance.id },
            memoryMb = Instance.clampMemoryMb(instance.memoryMb),
            registered = true,
        )
        scope.launch {
            message = strings[UiText.SLIST_SAVING]
            val error = withContext(Dispatchers.IO) {
                runCancellableCatching { backend.instances.save(immediate) }.exceptionOrNull()
            }
            if (error != null) {
                message = strings.failureLine(strings[UiText.INSTANCE_FAIL_REGISTER], describe(error, strings))
                return@launch
            }
            message = strings.registeredOne(immediate.name)
            rescan()
            // Java 探测结果只用来补全已落盘的登记；失败不推翻已经保存成功这件事。
            val javaPath = runCancellableCatching { detectJavaPathFor(backend, instance.gameVersion) }.getOrNull()
            if (javaPath != null && javaPath != immediate.javaPath) {
                val enriched = immediate.copy(javaPath = javaPath)
                val enrichError = withContext(Dispatchers.IO) {
                    runCancellableCatching { backend.instances.save(enriched) }.exceptionOrNull()
                }
                if (enrichError == null) {
                    message = strings.registeredOne(enriched.name)
                    rescan()
                } else {
                    message = strings.failureLine(strings[UiText.INSTANCE_FAIL_REGISTER], describe(enrichError, strings))
                }
            } else if (javaPath == null) {
                editNotice = strings.registeredOneNeedsJava(instance.name, GameJavaRules.requiredMajor(instance.gameVersion).toString())
            }
        }
    }

    /**
     * 把「仅扫描到」的那些一次性登记下来。
     *
     * 为什么要有这个按钮：扫一份装了几十个版本的 .minecraft，卡片上每条都挂着「登记成实例」，
     * 想全部收进来就得点几十次（2026-11-22 用户口径：「建议登记实例应有的操作导入到鸭嘴兽」）。
     * 已经登记过的与列表里正被搜索词筛掉的都不动 —— 这个按钮只做「把眼前这批收进来」。
     *
     * 挑 Java 只探测一次再按主版本匹配，不是每条都跑一遍 detect()：那个要读盘列目录，
     * 几十条叠起来会让点一下卡好几秒。
     */
    fun registerAll(candidates: List<Instance>) {
        if (backend == null) {
            message = strings[UiText.INSTANCE_ERR_NO_REGISTRY]
            return
        }
        val pending = candidates.filter { !it.registered }
        if (pending.isEmpty()) return
        scope.launch {
            val runtimes = withContext(Dispatchers.IO) {
                runCancellableCatching { backend.javaRuntimes.detect() }.getOrDefault(emptyList())
            }
            var ok = 0
            var failed = 0
            var firstError = ""
            pending.forEach { instance ->
                val javaPath = runtimes.findPreferredJava(GameJavaRules.requiredMajor(instance.gameVersion))?.path
                val toSave = instance.copy(
                    name = instance.name.ifBlank { instance.id },
                    javaPath = javaPath,
                    memoryMb = Instance.clampMemoryMb(instance.memoryMb),
                    registered = true,
                )
                val error = withContext(Dispatchers.IO) {
                    runCancellableCatching { backend.instances.save(toSave) }.exceptionOrNull()
                }
                if (error == null) {
                    ok++
                } else {
                    failed++
                    if (firstError.isEmpty()) firstError = describe(error, strings)
                }
            }
            message = if (failed == 0) {
                strings.registeredCount(ok)
            } else {
                strings.registeredPartial(ok, failed, firstError)
            }
            rescan()
        }
    }

    /**
     * 把卡片上滑条选的内存写进实例。滑条只会给出档位里的整数，越界由 clampMemoryMb 兜底。
     *
     * 拖动中只改 [MemorySlider] 自己的显示，松手或点档位才进这里：先记下乐观值，再按松手顺序串行落盘。
     * 每次提交都以仓库当前记录为底，只改内存字段，不能用拖动开始时的旧记录覆盖别处刚保存的改动。
     */
    fun saveMemoryMb(instance: Instance, memoryMb: Int) {
        if (backend == null) {
            editNotice = strings[UiText.INSTANCE_ERR_NO_REGISTRY]
            return
        }
        val key = instanceKey(instance)
        val clamped = Instance.clampMemoryMb(memoryMb)
        val defaultMb = defaultMemoryMb
        // 先显示新值；提交完成后才撤掉这层，期间重扫带回的旧值不会让滑条跳回去。
        pendingMemory = pendingMemory + (key to clamped)
        scope.launch {
            memoryLock.withLock {
                val outcome = withContext(Dispatchers.IO) {
                    runCancellableCatching {
                        // 未登记的实例不在仓库里，第一次落盘以卡片这条扫描记录为底（save 会顺带登记）。
                        val current = backend.instances.list().firstOrNull { instanceKey(it) == key }
                            ?: instance
                        val updated = withMemoryMb(current, clamped, defaultMb)
                        backend.instances.save(updated)
                        updated
                    }
                }
                val error = outcome.exceptionOrNull()
                if (error is CancellationException) throw error
                if (error != null) {
                    if (pendingMemory[key] == clamped) pendingMemory = pendingMemory - key
                    editNotice = strings.failureLine(strings[UiText.INSTANCE_FAIL_SAVE], describe(error, strings))
                    return@withLock
                }
                val updated = outcome.getOrThrow()
                val replaced = registered.map { if (instanceKey(it) == key) updated else it }
                registered = if (replaced.any { instanceKey(it) == key }) replaced else replaced + updated
                // 后面还排着更新的松手值时保留那一层，不能让较早完成的这次把它撤掉。
                if (pendingMemory[key] == clamped) pendingMemory = pendingMemory - key
                editNotice = if (updated.memoryFollowsDefault) {
                    strings.memorySavedFollowing(clamped)
                } else {
                    strings.memorySaved(clamped)
                }
            }
        }
    }

    /**
     * 切换收藏（置顶）。
     *
     * 落在 instances.json 的 pinned 字段里，不往版本目录写文件 —— 那种目录常常是
     * 别的启动器（甚至压缩包）带来的，往里塞我们自己的 ini 属于污染别人的目录。
     * 顺带 registered = true：用户既然主动钉了它，这条就该被我们记住，
     * 哪怕它当初只是扫出来的。
     */
    fun togglePin(instance: Instance) {
        if (backend == null) {
            editNotice = strings[UiText.INSTANCE_ERR_NO_PIN]
            return
        }
        val updated = instance.copy(pinned = !instance.pinned, registered = true)
        scope.launch {
            val error = withContext(Dispatchers.IO) {
                runCancellableCatching { backend.instances.save(updated) }.exceptionOrNull()
            }
            if (error != null) {
                editNotice = strings.failureLine(strings[UiText.INSTANCE_FAIL_PIN], describe(error, strings))
                return@launch
            }
            editNotice = if (updated.pinned) {
                strings.pinned(updated.name)
            } else {
                strings.unpinned(updated.name)
            }
            rescan()
        }
    }

    /**
     * 锁上 / 解锁。
     *
     * 和收藏同一个形状：改一个字段、存一次、重扫。锁只管删除与改设置，
     * 所以这里不需要弹确认框 —— 锁上本身不会动磁盘，解锁也不会。
     */
    fun toggleLock(instance: Instance) {
        if (backend == null) {
            editNotice = strings[UiText.INSTANCE_ERR_NO_LOCK]
            return
        }
        val updated = instance.copy(locked = !instance.locked, registered = true)
        scope.launch {
            val error = withContext(Dispatchers.IO) {
                runCancellableCatching { backend.instances.save(updated) }.exceptionOrNull()
            }
            if (error != null) {
                editNotice = strings.failureLine(strings[UiText.INSTANCE_FAIL_LOCK], describe(error, strings))
                return@launch
            }
            editNotice = if (updated.locked) {
                strings.locked(updated.name)
            } else {
                strings.unlocked(updated.name)
            }
            rescan()
        }
    }

    /**
     * 写一条实例的备注。
     *
     * 与 saveGroup 同一套做法（改一个字段、存一次、重扫），因为两者都只动 instances.json
     * 里的一条记录、不碰磁盘上的任何文件。区别只在提示语：备注改了要给用户看到原文，
     * 否则他会怀疑没存上（备注框关掉以后就没有别的地方能确认了）。
     *
     * 内容没变就不写盘：写一次会把这条实例的修改时间刷一遍，而备注是最容易反复点开看看的字段。
     */
    fun saveNote(instance: Instance, note: String) {
        if (backend == null) {
            editNotice = strings[UiText.INSTANCE_ERR_NO_NOTE]
            return
        }
        val updated = withNote(instance, note)
        noteTarget = null
        if (updated.note == instance.note) return
        scope.launch {
            val error = withContext(Dispatchers.IO) {
                runCancellableCatching { backend.instances.save(updated) }.exceptionOrNull()
            }
            if (error != null) {
                editNotice = strings.failureLine(strings[UiText.INSTANCE_FAIL_NOTE], describe(error, strings))
                return@launch
            }
            editNotice = if (updated.note.isEmpty()) {
                strings.noteCleared(updated.name)
            } else {
                strings.noteSaved(updated.note)
            }
            rescan()
        }
    }

    /**
     * 把实例改到某个组（空串 = 移出分组）。
     *
     * 与收藏一样只写 instances.json，不动版本目录。落盘用 [withGroup] —— 它顺手把
     * 只扫描到的外部实例登记进来，否则下次启动这条分组就丢了（扫描结果里没有组名）。
     */
    fun saveGroup(instance: Instance, group: String) {
        if (backend == null) {
            editNotice = strings[UiText.INSTANCE_ERR_NO_GROUP]
            return
        }
        val updated = withGroup(instance, group)
        if (updated.group == instance.group) {
            groupTarget = null
            return
        }
        scope.launch {
            val error = withContext(Dispatchers.IO) {
                runCancellableCatching { backend.instances.save(updated) }.exceptionOrNull()
            }
            groupTarget = null
            if (error != null) {
                editNotice = strings.failureLine(strings[UiText.INSTANCE_FAIL_GROUP], describe(error, strings))
                return@launch
            }
            // 分了组就把分段摆打开：用户刚给一条实例归了类，接着想看的是「几组都在哪儿」，
            // 而不是「我分完了但列表还是原来那一整片」。
            groupBySection = updated.group.isNotEmpty() || groupBySection
            editNotice = if (updated.group.isEmpty()) {
                strings.movedOutOfGroup(updated.name)
            } else {
                strings.putInGroup(updated.name, updated.group)
            }
            rescan()
        }
    }

    /**
     * 一次把勾选的几条实例归到同一个组（组名为空 = 移出分组）。
     *
     * 写盘逐条 save：仓库的 save 每次都是整份读-改-写，一条失败不该让其余几条白写。
     * 所以这里数失败条数，最后说清「几条成了、几条没成」，而不是第一条失败就整个放弃。
     */
    fun saveBatchGroup(ids: Set<String>, group: String) {
        if (backend == null) {
            editNotice = strings[UiText.INSTANCE_ERR_NO_GROUP]
            return
        }
        val all = mergeInstances(registered, result?.instances.orEmpty(), result?.libraryVersions.orEmpty())
        val targets = assignGroup(all.filter { instanceKey(it) in ids }, group)
        batchGroupOpen = false
        if (targets.isEmpty()) {
            // 勾的那几条本来就在这个组里。什么都不写，省得把修改时间刷一遍。
            editNotice = strings[UiText.INSTANCE_GROUP_NO_CHANGE]
            return
        }
        scope.launch {
            var failed = 0
            var firstError = ""
            withContext(Dispatchers.IO) {
                targets.forEach { instance ->
                    val error = runCancellableCatching { backend.instances.save(instance) }.exceptionOrNull()
                    if (error != null) {
                        failed++
                        if (firstError.isEmpty()) firstError = describe(error, strings)
                    }
                }
            }
            if (group.isNotEmpty()) groupBySection = true
            editNotice = if (failed == 0) {
                if (group.isEmpty()) {
                    strings.batchMovedOut(targets.size)
                } else {
                    strings.batchPutIn(targets.size, group)
                }
            } else {
                strings.batchPartial(failed, firstError, targets.size - failed)
            }
            rescan()
        }
    }

    /** 整组改名；新名字留空 = 整组解散。改成一个已有的组名就是合并，两条走同一条路。 */
    fun saveGroupRename(from: String, to: String) {
        if (backend == null) {
            editNotice = strings[UiText.INSTANCE_ERR_NO_GROUP]
            return
        }
        val all = mergeInstances(registered, result?.instances.orEmpty(), result?.libraryVersions.orEmpty())
        val targets = renameGroup(all, from, to)
        renameGroupTarget = null
        if (targets.isEmpty()) {
            editNotice = strings.groupHasNothing(from)
            return
        }
        scope.launch {
            var failed = 0
            var firstError = ""
            withContext(Dispatchers.IO) {
                targets.forEach { instance ->
                    val error = runCancellableCatching { backend.instances.save(instance) }.exceptionOrNull()
                    if (error != null) {
                        failed++
                        if (firstError.isEmpty()) firstError = describe(error, strings)
                    }
                }
            }
            if (to.isNotEmpty()) groupBySection = true
            editNotice = when {
                failed > 0 -> strings.batchPartial(failed, firstError, targets.size - failed)
                to.isEmpty() -> strings.groupDissolved(from, targets.size)
                else -> strings.groupRenamed(from, to, targets.size)
            }
            rescan()
        }
    }

    fun removeRegistration(instance: Instance) {
        if (backend == null) {
            message = strings[UiText.INSTANCE_ERR_NO_REMOVE]
            return
        }
        scope.launch {
            val error = withContext(Dispatchers.IO) {
                runCancellableCatching { backend.instances.remove(instance.id, instance.directory) }.exceptionOrNull()
            }
            if (error != null) {
                message = strings.failureLine(strings[UiText.INSTANCE_FAIL_REMOVE], describe(error, strings))
                return@launch
            }
            message = strings.registrationRemoved(instance.name)
            rescan()
        }
    }

    /**
     * 从一份实例备份还原出一个新实例。
     *
     * 还原出来的是**未登记**的实例：文件躺进 versions/ 了，但内存、Java、隔离都还没记。
     * 这里顺手把它登记上（与复制那条路径一致），用户不用再点一次「登记」才看得到「去启动」。
     * 登记失败与还原失败分开说 —— 文件确实已经解出来了，不能因为索引写不进去就让用户以为白解了一遍。
     */
    fun restoreInstance() {
        val backendRef = backend
        if (backendRef == null) {
            message = strings[UiText.INSTANCE_ERR_NO_RESTORE]
            return
        }
        val root = parsePath(rootText.trim())
        val chosen = pickOpenFile(
            pickers = backend.filePickers,
            title = strings[UiText.INSTANCE_PICK_BACKUP],
            extensions = listOf("zip"),
            startDir = desktopStartDir(),
            strings = strings,
        ) { editNotice = it } ?: return
        restoring = true
        scope.launch {
            val done = withContext(Dispatchers.IO) { InstanceArchive.restore(chosen, root, strings = strings) }
            when (done) {
                is Outcome.Ok -> {
                    val made = done.value
                    val error = withContext(Dispatchers.IO) {
                        runCancellableCatching { backendRef.instances.save(made.instance) }.exceptionOrNull()
                    }
                    message = restoreResultText(made, strings) +
                        if (error == null) "" else strings.filesKeptNotRegistered(describe(error, strings))
                    rescan()
                }
                is Outcome.Failed -> message =
                    strings.failureLine(
                        strings[UiText.INSTANCE_FAIL_RESTORE],
                        describeFailure(done.reason.message, done.reason.hint),
                    )
                Outcome.Cancelled -> message = strings[UiText.INSTANCE_RESTORE_CANCELLED]
            }
            restoring = false
        }
    }
    /**
     * 复制一个实例。
     *
     * 复制是纯本地动作（不联网、不重新装），但它会真拷盘上的文件，所以走 IO 线程并报进度。
     * core 那边只负责把文件拷好、返回一个「未登记」的实例，登记是界面这一步做的 ——
     * 这样将来安卓要是想「先拷出来、用户点了才登记」，不用回头改 core。
     * 登记失败与复制失败要分开说：文件确实已经拷好了，不能因为索引写不进去就让用户以为白拷了一遍。
     */
    fun copyInstance(source: Instance, newId: String, copyScope: InstanceCopyScope) {
        val backendRef = backend
        copyProgress = CopyProgress(0, 0L)
        scope.launch {
            val done = withContext(Dispatchers.IO) {
                InstanceCopier.copy(
                    instance = source,
                    scope = copyScope,
                    newId = newId,
                    strings = strings,
                    onProgress = { files, bytes ->
                        // 进度回调在 IO 线程上，写的是 Compose 状态；同线程串行赋值，
                        // 这里只要保证不在回调里做别的事。
                        copyProgress = CopyProgress(files, bytes)
                    },
                )
            }
            copyProgress = null
            copyTarget = null
            when (done) {
                is Outcome.Ok -> {
                    val made = done.value
                    val registered = backendRef?.let { repo ->
                        val error = withContext(Dispatchers.IO) {
                            runCancellableCatching { repo.instances.save(made.instance) }.exceptionOrNull()
                        }
                        if (error == null) "" else strings.filesKeptNotRegistered(describe(error, strings))
                    }.orEmpty()
                    message = copyResultText(made, strings) + registered
                    // 复制出来的目录名带 _2 这类后缀，扫一次列表才看得见它。
                    rescan()
                }
                is Outcome.Failed -> message =
                    strings.failureLine(
                        strings[UiText.INSTANCE_FAIL_COPY],
                        describeFailure(done.reason.message, done.reason.hint),
                    )
                Outcome.Cancelled -> message = strings[UiText.INSTANCE_COPY_CANCELLED]
            }
        }
    }

    /** 点「删除文件…」：只算计划、弹确认框，不动磁盘。 */
    fun prepareDelete(instance: Instance) {
        val dirText = rootText.trim()
        if (dirText.isEmpty()) {
            message = strings[UiText.INSTANCE_NEED_ROOT_FOR_DELETE]
            return
        }
        val gameRoot = parsePath(dirText)
        val known = registered
        // 统计文件数要遍历目录，放 IO 线程；算完才弹窗，弹窗里显示的数字就是真实数字。
        scope.launch {
            val plan = withContext(Dispatchers.IO) {
                InstanceDeleter.inspect(
                    gameRoot = gameRoot,
                    instanceId = instance.id,
                    knownInstances = known,
                    strings = strings,
                )
            }
            deleteTarget = instance
            deletePlan = plan
            deleteSavesToo = false
        }
    }

    fun dismissDelete() {
        deleteTarget = null
        deletePlan = null
        deleteSavesToo = false
    }

    /** 确认框里点「删除」。删完把 instances.json 里的那条登记一并移除。 */
    fun confirmDelete() {
        val plan = deletePlan ?: return
        val instance = deleteTarget ?: return
        if (!plan.deletable) {
            message = plan.refusalReason
            dismissDelete()
            return
        }
        deleting = true
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                InstanceDeleter.delete(plan, includeSaves = deleteSavesToo, strings = strings)
            }
            deleting = false
            if (!outcome.ok) {
                // 失败时保留弹窗里的关键信息，但先关掉弹窗把原因写进页面提示。
                message = outcome.summary(strings)
                dismissDelete()
                return@launch
            }
            // 文件没了，登记也必须跟着没：否则下次扫描会把「已登记却指向不存在的目录」留在列表里。
            val backendRef = backend
            if (backendRef != null) {
                val error = withContext(Dispatchers.IO) {
                    runCancellableCatching { backendRef.instances.remove(instance.id, instance.directory) }.exceptionOrNull()
                }
                if (error != null) {
                    message = strings.deleteRegistryFailed(outcome.summary(strings), describe(error, strings))
                    dismissDelete()
                    rescan()
                    return@launch
                }
            }
            message = outcome.summary(strings) +
                if (outcome.savesKept && outcome.savesMovedTo != null) {
                    strings.savesKeptAt(outcome.savesMovedTo!!.text)
                } else {
                    ""
                }
            dismissDelete()
            rescan()
        }
    }

    fun createInstance(versionId: String, name: String, memoryMbInput: Int) {
        if (backend == null) {
            message = strings[UiText.INSTANCE_ERR_NO_CREATE]
            return
        }
        val dirText = rootText.trim()
        if (dirText.isEmpty()) {
            message = strings[UiText.INSTANCE_NEED_ROOT_FOR_CREATE]
            return
        }
        val id = versionId.trim()
        if (id.isEmpty()) {
            message = strings[UiText.INSTANCE_NEED_VERSION]
            return
        }
        val memoryMb = Instance.clampMemoryMb(memoryMbInput)
        val dir = parsePath(dirText)
        val displayName = name.trim().ifBlank { id }

        phase = NewPhase.Running(InstallStep.PLANNING, strings[UiText.INSTANCE_STEP_PREPARING], 0L, 0L)
        message = ""

        scope.launch {
            try {
                // 版本已经在本地、client jar 也齐了：不联网重下一遍，直接登记。
                // 这条路径让「我别的启动器已经下好了，只是想让鸭嘴兽管起来」不用再等几分钟。
                // 判断本身在 core 的 LocalInstance 里，有单测盯着「缺 jar / 空 jar 不许认」。
                val javaPath = detectJavaPathFor(backend, id)
                val adopted = withContext(Dispatchers.IO) {
                    LocalInstance.adopt(
                        gameRoot = dir,
                        versionId = id,
                        name = displayName,
                        memoryMb = memoryMb,
                        javaPath = javaPath,
                        strings = strings,
                    )
                }
                if (adopted != null) {
                    withContext(Dispatchers.IO) { backend.instances.save(adopted) }
                    phase = NewPhase.Done(
                        InstallOutcome(
                            instance = adopted,
                            versionId = adopted.id,
                            java = JavaRuntime(
                                path = adopted.javaPath.orEmpty(),
                                majorVersion = GameJavaRules.requiredMajor(adopted.gameVersion),
                                managed = false,
                            ),
                            javaInstalled = false,
                            downloadReport = DownloadReport(0, emptyList()),
                            elapsedMs = 0L,
                        ),
                    )
                    message = strings.adoptedLocal(adopted.id)
                    showForm = false
                    rescan()
                    return@launch
                }

                val manifest = withContext(Dispatchers.IO) {
                    runCancellableCatching { VanillaInstaller.loadManifest(downloadPrefs) }.getOrNull()
                }
                when (
                    val done = OneClickInstaller.install(
                        gameDir = dir,
                        versionId = id,
                        javaRuntimes = backend.javaRuntimes,
                        instances = backend.instances,
                        manifest = manifest,
                        memoryMb = memoryMb,
                        instanceName = displayName,
                        strings = strings,
                        preferences = downloadPrefs,
                    ) { step: StepProgress ->
                        phase = NewPhase.Running(step.step, step.detail, step.done, step.total)
                    }
                ) {
                    is Outcome.Ok -> {
                        val outcome = done.value
                        phase = NewPhase.Done(outcome)
                        showForm = false
                        message = strings.createdInstance(outcome.instance.name, outcome.elapsedMs / 1000L)
                        rescan()
                    }

                    is Outcome.Failed -> {
                        // stage 存的就是 InstallStep.name，反查回那一格才能在界面上标红；
                        // 认不出来（外层更早的失败）就退回当前跑的这一步。
                        val step = InstallStep.fromName(done.reason.stage)
                            ?: (phase as? NewPhase.Running)?.step
                            ?: InstallStep.PLANNING
                        phase = NewPhase.Failed(step, describeFailure(done.reason.message, done.reason.hint))
                        message = ""
                    }

                    // 取消不是失败：表单留着，用户可以再点一次。
                    Outcome.Cancelled -> {
                        phase = NewPhase.Idle
                        message = strings[UiText.INSTANCE_CREATE_CANCELLED]
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val step = (phase as? NewPhase.Running)?.step ?: InstallStep.PLANNING
                phase = NewPhase.Failed(step, describe(e, strings))
            }
        }
    }

    LaunchedEffect(Unit) {
        val repository = backend?.settings
        if (repository != null) {
            val stored = withContext(Dispatchers.IO) {
                runCancellableCatching { repository.load() }.getOrNull()
            }
            // 「上次用的游戏目录」（settings.defaultGameRoot）优先于启动时的 initialGameRoot：
            // 用户切过目录之后，再打开这一页该看到的是上次那个，不是被重置回默认。
            if (stored != null && stored.defaultGameRoot.isNotBlank()) {
                rootText = stored.defaultGameRoot
            }
            if (stored != null) {
                defaultMemoryMb = MemoryDefaults.resolve(stored.defaultMemoryMb, stored.defaultMemoryAuto, SystemMemory.totalMb)
            }
        }
        if (rootText.isNotBlank()) rescan()
    }

    val busy = phase is NewPhase.Running
    val allInstances = mergeInstances(registered, result?.instances.orEmpty(), result?.libraryVersions.orEmpty())
    val merged = InstanceCatalog.search(allInstances, query)
    val scannedOnly = merged.count { !it.registered }
    val ownedEmptyRoot = initialGameRoot != null && result?.isGameDirectory == false &&
        allInstances.isEmpty() &&
        instanceDirectoryKey(rootText) == instanceDirectoryKey(initialGameRoot)
    // 分段只在「按组摆」打开时算，且切的是过滤后的 merged —— 搜索词照样生效，
    // 搜「forge」时每组里只剩 forge 那几条，被筛空的组不会冒出一个空标题。
    val sections = if (groupBySection) sectionize(merged) else emptyList()
    // 组名候选取自全量而不是过滤后的：把一条实例从「Mod」挪到「联机」时，
    // 「Mod」可能正好被当前搜索词筛掉了，但它仍然是个存在的组。
    val knownGroups = groupNames(allInstances)
    val groupedCount = allInstances.count { it.group.isNotBlank() }

    // 批量操作（docs/73 B13）共用一个跑法：core 的 InstanceBatchOps 逐实例执行、
    // 一条失败不中断也不回滚已成功的，跑完把汇总句写进 message。四个动作只换
    // 里面那一步「单个实例要干什么」。
    fun runBatch(targets: List<Instance>, block: suspend (onProgress: (Int, Int, String) -> Unit) -> BatchReport) {
        if (batchRunning) return
        if (targets.isEmpty()) {
            editNotice = strings[UiText.INSTANCE_BATCH_NO_PICKED]
            return
        }
        batchRunning = true
        scope.launch {
            try {
                val report = block { done, total, _ -> message = strings.batchProgressLine(done, total) }
                message = report.summarize(strings)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = strings.failureLine(strings[UiText.INSTANCE_BATCH_FAILED_LABEL], describe(e, strings))
            } finally {
                batchRunning = false
            }
        }
    }

    fun batchCheckUpdates(targets: List<Instance>) {
        runBatch(targets) { onProgress ->
            withContext(Dispatchers.IO) {
                InstanceBatchOps.checkUpdates(targets, strings, onProgress = onProgress)
            }
        }
    }

    fun batchUpdateMods(targets: List<Instance>) {
        if (backend == null) {
            editNotice = strings[UiText.INSTANCE_ERR_NO_REGISTRY]
            return
        }
        val flow = ModInstallFlow(downloadPrefs)
        val historyFile = backend.configFiles?.modUpdates
        runBatch(targets) { onProgress ->
            withContext(Dispatchers.IO) {
                InstanceBatchOps.updateMods(targets, flow, historyFile, strings, onProgress = onProgress)
            }
        }
    }

    fun batchApplyEdits(targets: List<Instance>, memoryText: String, jvmArgsText: String, javaPath: String) {
        if (backend == null) {
            editNotice = strings[UiText.INSTANCE_ERR_NO_REGISTRY]
            return
        }
        runBatch(targets) { onProgress ->
            withContext(Dispatchers.IO) {
                InstanceBatchOps.applyEdits(targets, memoryText, jvmArgsText, javaPath, strings, onProgress = onProgress) { instance ->
                    val error = runCancellableCatching { backend.instances.save(instance) }.exceptionOrNull()
                    if (error is CancellationException) throw error
                    if (error != null) {
                        Outcome.Failed(FailureReason("instance-batch-edit", describe(error, strings), cause = error))
                    } else {
                        Outcome.Ok(Unit)
                    }
                }
            }
        }
    }

    fun batchExportBackups(targets: List<Instance>) {
        val dir = pickDirectory(backend?.filePickers, strings[UiText.INSTANCE_BATCH_EXPORT_TITLE], strings = strings) { editNotice = it }
            ?: return
        runBatch(targets) { onProgress ->
            withContext(Dispatchers.IO) {
                InstanceBatchOps.exportBackups(targets, dir, strings, onProgress = onProgress)
            }
        }
    }

    fun toggleBatchPick(instance: Instance) {
        val k = instanceKey(instance)
        batchPicked = if (batchPicked.contains(k)) batchPicked - k else batchPicked + k
    }

    // 整页滚动：默认窗口里卡片一多，下面几张就被切在窗口外，用户得先最大化才看得全。
    // 这里不用「固定头 + weight(1f) 列表」是因为顶部那几行（目录、新建卡片、提示）
    // 在窄窗口下自己就会占掉大半屏，权重分完列表只剩几十像素，滚轮落在列表外就没反应。
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        // 这个页面现在是启动页压上来的副页面（PCL 的「版本选择」），
        // 所以第一行是返回而不是标题 —— 用户是从哪儿进来的要能原路回去。
        PageTitleBlock(
            title = strings[UiText.INSTANCE_TITLE],
            description = strings[UiText.INSTANCE_INTRO],
            strings = strings,
            leading = {
                OutlinedButton(onClick = onBack, enabled = !busy) { Text(strings[UiText.INSTANCE_BACK]) }
            },
        )

        OutlinedTextField(
            value = rootText,
            onValueChange = { rootText = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(strings[UiText.INSTANCE_ROOT_LABEL]) },
            singleLine = true,
            enabled = !busy,
        )
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            OutlinedButton(
                onClick = {
                    pickDirectory(backend?.filePickers, strings[UiText.INSTANCE_PICK_ROOT_TITLE], rootText, strings = strings) { editNotice = it }
                        ?.let {
                            rootText = it.text
                            rememberRoot(it.text)
                            scope.launch { rescan() }
                        }
                },
                enabled = !busy,
            ) { Text(strings[UiText.INSTANCE_PICK]) }
            Button(onClick = { rememberRoot(rootText); scope.launch { rescan() } }, enabled = !busy) { Text(strings[UiText.INSTANCE_SCAN]) }
            OutlinedButton(onClick = onOpenDownload, enabled = !busy && backend != null) {
                Text(strings[UiText.INSTANCE_GO_DOWNLOAD])
            }
            // 从 HMCL、Prism 换过来的人最卡的就是这一步：游戏文件明明在盘上，
            // 却得自己去文件管理器翻出 .minecraft 再手打一遍路径。
            OutlinedButton(onClick = { pickImportDirectory() }, enabled = !busy && !importScanning) {
                Text(strings[UiText.INSTANCE_IMPORT_DIRECTORY])
            }
            // 还原是「把一个 zip 变回一个实例」：入口必须在列表页，因为还原之前列表里
            // 还没有这条实例，用户没有别的地方可点。
            OutlinedButton(onClick = { restoreInstance() }, enabled = !busy && !restoring && backend != null) {
                Text(if (restoring) strings[UiText.INSTANCE_RESTORING] else strings[UiText.INSTANCE_RESTORE_IMPORT])
            }
        }

        if (showForm) {
            NewInstanceCard(
                gameDir = rootText.trim(),
                manifestCache = backend?.configFiles?.manifestCache,
                defaultMemoryMb = defaultMemoryMb,
                busy = busy,
                phase = phase,
                onCancel = {
                    showForm = false
                    phase = NewPhase.Idle
                },
                onSubmit = { versionId, name, memory -> createInstance(versionId, name, memory) },
            )
        } else if (phase is NewPhase.Done) {
            val done = phase as NewPhase.Done
            Hint(strings.builtHint(done.outcome.instance.name, done.outcome.instance.memoryMb))
        }

        if (message.isNotBlank()) Hint(message)

        val current = result
        // 有实例才给搜索框：一条都没有时它是块占地方的空白，
        // 首屏应该留给「新建实例」那一步。
        if (allInstances.isNotEmpty()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings[UiText.INSTANCE_SEARCH_LABEL]) },
                singleLine = true,
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        TextButton(onClick = { query = "" }) { Text(strings[UiText.INSTANCE_SEARCH_CLEAR]) }
                    }
                },
            )
        }
        // 分组开关：默认关着（老用户进来还是原来那一整片）。只要有人分过组，
        // 旁边就把「已分组几条、共几组」写出来，否则这个按钮看起来像个没用的小开关。
        if (allInstances.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                TextButton(onClick = { groupBySection = !groupBySection }) {
                    Text(if (groupBySection) strings[UiText.INSTANCE_GROUP_FLAT] else strings[UiText.INSTANCE_GROUP_SECTIONED])
                }
                TextButton(
                    onClick = {
                        batchSelecting = !batchSelecting
                        if (!batchSelecting) batchPicked = emptyList()
                    },
                    enabled = !batchRunning,
                ) {
                    Text(if (batchSelecting) strings[UiText.INSTANCE_BATCH_EXIT] else strings[UiText.INSTANCE_BATCH_SELECT])
                }
                Text(
                    if (groupedCount == 0) {
                        strings[UiText.INSTANCE_GROUP_EMPTY_HINT]
                    } else {
                        strings.groupSummary(groupedCount, knownGroups.size, knownGroups.joinToString("、"))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (batchSelecting) {
                    Text(
                        strings.batchPickedCount(batchPicked.size),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(
                        onClick = { batchPicked = merged.map { instanceKey(it) } },
                        enabled = !busy && !batchRunning && merged.isNotEmpty(),
                    ) {
                        Text(strings[UiText.INSTANCE_BATCH_SELECT_ALL])
                    }
                    TextButton(
                        onClick = { batchPicked = emptyList() },
                        enabled = !busy && !batchRunning,
                    ) {
                        Text(strings[UiText.INSTANCE_BATCH_SELECT_NONE])
                    }
                }
                // 一条一条点开的时代，从别的启动器导进十几条之后想收进一个组得点十几次。
                OutlinedButton(
                    onClick = { batchGroupOpen = true },
                    enabled = !busy && !deleting && allInstances.isNotEmpty(),
                ) {
                    Text(strings[UiText.INSTANCE_GROUP_BATCH])
                }
            }
        }
        // 批量操作栏：只在多选态出现。没勾实例时动作按钮是灰的，
        // 让「为什么点了没反应」不会发生（docs/94 R3）。
        if (batchSelecting && allInstances.isNotEmpty()) {
            val batchTargets = allInstances.filter { instanceKey(it) in batchPicked }
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
                verticalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                OutlinedButton(
                    onClick = { batchCheckUpdates(batchTargets) },
                    enabled = !busy && !batchRunning && batchTargets.isNotEmpty(),
                ) { Text(strings[UiText.INSTANCE_BATCH_CHECK_UPDATES]) }
                OutlinedButton(
                    onClick = { batchUpdateMods(batchTargets) },
                    enabled = !busy && !batchRunning && batchTargets.isNotEmpty(),
                ) { Text(strings[UiText.INSTANCE_BATCH_UPDATE_MODS]) }
                OutlinedButton(
                    onClick = { batchEditOpen = true },
                    enabled = !busy && !batchRunning && batchTargets.isNotEmpty(),
                ) { Text(strings[UiText.INSTANCE_BATCH_EDIT]) }
                OutlinedButton(
                    onClick = { batchExportBackups(batchTargets) },
                    enabled = !busy && !batchRunning && batchTargets.isNotEmpty(),
                ) { Text(strings[UiText.INSTANCE_BATCH_EXPORT]) }
            }
        }
        Box(Modifier.fillMaxWidth()) {
            when {
                // 空状态给一张带按钮的引导卡：灰字只说「现在是什么样」，
                // 没告诉人下一步点哪儿，第一次打开时最容易卡在这一屏。
                merged.isEmpty() -> {
                    val guide = EmptyGuide.forInstance(
                        scanned = current != null,
                        isGameDirectory = current?.isGameDirectory == true,
                        total = allInstances.size,
                        shown = merged.size,
                        query = query,
                        strings = strings,
                        ownedEmptyRoot = ownedEmptyRoot,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                        if (guide != null) {
                            EmptyGuideCard(card = guide) { action ->
                                when (action) {
                                    EmptyGuide.Action.SCAN -> scope.launch { rescan() }
                                    EmptyGuide.Action.PICK_DIR -> {
                                        pickDirectory(backend?.filePickers, strings[UiText.INSTANCE_PICK_ROOT_TITLE], rootText, strings = strings) { editNotice = it }
                                            ?.let {
                                                rootText = it.text
                                                scope.launch { rescan() }
                                            }
                                    }
                                    EmptyGuide.Action.CREATE -> {
                                        showForm = true
                                        phase = NewPhase.Idle
                                    }
                                    EmptyGuide.Action.CLEAR_FILTER -> query = ""
                                    EmptyGuide.Action.DOWNLOAD -> onOpenDownload()
                                    // 下载页那两种不会从实例页出，列全是为了加枚举成员时立刻编译失败。
                                    EmptyGuide.Action.RETRY, EmptyGuide.Action.NONE -> Unit
                                }
                            }
                        }
                        if (!ownedEmptyRoot) current?.warnings.orEmpty().forEach { WarningLine(it) }
                    }
                }

                else -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                    val warningCount = current?.warnings.orEmpty().size
                    Text(
                        strings.instanceCountLine(
                            filtered = query.isNotBlank(),
                            shown = merged.size,
                            total = allInstances.size,
                            registered = registered.size,
                            scannedOnly = scannedOnly,
                            warnings = warningCount,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    current?.warnings.orEmpty().forEach { WarningLine(it) }
                    if (scannedOnly > 0) {
                        // 一次扫出一整份 .minecraft 时，把「仅扫描到」的挨个点一遍很折磨人
                        // （2026-11-22 用户口径：「建议登记实例应有的操作导入到鸭嘴兽」）。
                        // 只收眼前这批（搜索词生效），已经登记的不动。
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Space.MD),
                        ) {
                            OutlinedButton(onClick = { registerAll(merged) }, enabled = !busy && backend != null) {
                                Text(strings.registerAllButton(query.isNotBlank(), scannedOnly))
                            }
                            Text(
                                strings[UiText.INSTANCE_REGISTER_ALL_HINT],
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Hint(strings[UiText.INSTANCE_DIRECT_LAUNCH_NOTE])
                    }
                    if (prunedNotice.isNotBlank()) Hint(prunedNotice)
                    if (editNotice.isNotBlank()) Hint(editNotice)
                    // 实例是个位数到十几的量级：整段铺开、交给外层滚动，
                    // 比 LazyColumn 再套一层滚动更可预期（滚轮只作用在一个方向上）。
                    // 卡片网格：版本是“我盘上有几个”的东西，一屏看得到比一条条往下读快。
                    // 用 FlowRow 而不是 LazyVerticalGrid：外层已经是整页滚动，
                    // 嵌一个自带滚动的网格会出现两层滚轮。
                    // 卡片只写一遍：分段与不分段共用同一段构建代码，
                    // 否则以后给卡片加一个回调就得改两个地方，总有一处会漏。
                    val card: @Composable (Instance) -> Unit = { instance ->
                        key(instanceKey(instance)) {
                            InstanceCard(
                                instance = instance,
                                // 跟随默认内存的实例，卡片上显示与滑条都用生效值（见 Instance.effectiveMemoryMb）。
                                effectiveMemoryMb = Instance.effectiveMemoryMb(instance, defaultMemoryMb),
                                onMemoryChange = { picked -> saveMemoryMb(instance, picked) },
                                onTogglePin = { togglePin(instance) },
                                onToggleLock = { toggleLock(instance) },
                                onGroup = { groupTarget = instance },
                                onRegister = { register(instance) },
                                onLaunch = { onLaunch(instance, rootText.trim()) },
                                onRemove = { removeRegistration(instance) },
                                armedRemoveKey = armedRemoveKey,
                                onArmedRemoveChange = { armedRemoveKey = it },
                                onDelete = { prepareDelete(instance) },
                                onCopy = { copyTarget = instance },
                                onNote = { noteTarget = instance },
                                onDetails = { onOpenSetup(instance) },
                                onRepair = {
                                    RepairRunner.startInstance(
                                        instance = instance,
                                        gameDir = InstanceLayouts.of(instance).gameRoot,
                                        strings = strings,
                                        manifestCacheFile = backend?.configFiles?.manifestCache,
                                        javaPath = instance.javaPath,
                                    )
                                },
                                repairing = repairJobs.any { !it.finished && it.matchesInstance(instance) },
                                selectMode = batchSelecting,
                                selected = instanceKey(instance) in batchPicked,
                                onToggleSelect = { toggleBatchPick(instance) },
                                onOpenDir = {
                                    val done = openFolder(backend?.systemShell, parsePath(instance.directory), strings)
                                    if (done !is Outcome.Ok) {
                                        // 失败原因由实现给（目录不在了 / 这台机器没文件管理器），
                                        // 这里只补一句路径，让用户还能自己找过去。
                                        editNotice = shellFailure(done, strings).orEmpty() +
                                            strings.dirMissingLine(instance.directory)
                                    }
                                },
                                enabled = !busy && !deleting,
                            )
                        }
                    }
                    if (!groupBySection) {
                        FlowRow(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Space.MD),
                            verticalArrangement = Arrangement.spacedBy(Space.MD),
                        ) {
                            merged.forEach { card(it) }
                        }
                    } else {
                        // 一段一组，段头写组名与条数。未分组那一段排在最后、用灰一点的标题，
                        // 因为它是「剩下没归类的」，不是用户建的组。
                        sections.forEach { section ->
                            key("section:" + section.name) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                                ) {
                                    Text(
                                        if (section.ungrouped) strings[UiText.INSTANCE_SECTION_UNGROUPED] else section.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (section.ungrouped) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                    Text(
                                        strings.sectionCount(section.instances.size),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    // 段头给一个「改名」：整组改名是最常见的整理动作
                                    // （「Mod」写成「模组」），而卡片上的「改组」只能改一条。
                                    // 未分组那一段不给 —— 它不是用户建的组，没有名字可改。
                                    if (!section.ungrouped) {
                                        TextButton(onClick = { renameGroupTarget = section.name }) {
                                            Text(strings[UiText.INSTANCE_RENAME])
                                        }
                                    }
                                }
                                FlowRow(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(Space.MD),
                                    verticalArrangement = Arrangement.spacedBy(Space.MD),
                                ) {
                                    section.instances.forEach { card(it) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 备注对话框与分组对话框同一个理由：按实例 key 重建，输入框只在打开那一下取初值。
    val pendingNote = noteTarget
    if (pendingNote != null) {
        key(instanceKey(pendingNote)) {
            NoteDialog(
                instanceName = pendingNote.name,
                current = pendingNote.note,
                onDismiss = { noteTarget = null },
                onConfirm = { picked -> saveNote(pendingNote, picked) },
            )
        }
    }

    // 按实例 key 包一层：对话框里的输入框只在打开那一下取初值（见 GroupDialog），
    // 换一个实例改分组时若复用同一份组合，框里会留着上一条的组名。
    val pendingGroup = groupTarget
    if (pendingGroup != null) {
        key(instanceKey(pendingGroup)) {
            GroupDialog(
                instanceName = pendingGroup.name,
                current = pendingGroup.group,
                knownGroups = knownGroups,
                onDismiss = { groupTarget = null },
                onConfirm = { picked -> saveGroup(pendingGroup, picked) },
            )
        }
    }

    if (batchGroupOpen) {
        BatchGroupDialog(
            instances = merged,
            knownGroups = knownGroups,
            onDismiss = { batchGroupOpen = false },
            onConfirm = { ids, group -> saveBatchGroup(ids, group) },
        )
    }

    if (batchEditOpen) {
        val firstPicked = allInstances.firstOrNull { instanceKey(it) in batchPicked }
        BatchEditDialog(
            initial = firstPicked,
            onDismiss = { batchEditOpen = false },
            onConfirm = { memoryText, jvmArgsText, javaPath ->
                batchEditOpen = false
                batchApplyEdits(
                    allInstances.filter { instanceKey(it) in batchPicked },
                    memoryText,
                    jvmArgsText,
                    javaPath,
                )
            },
        )
    }

    // 按组名包一层：对话框里的输入框只在打开那一下取初值，换个组改名时若复用同一份
    // 组合，框里会留着上一个组的名字。
    val pendingRename = renameGroupTarget
    if (pendingRename != null) {
        key("rename:" + pendingRename) {
            GroupRenameDialog(
                group = pendingRename,
                count = allInstances.count { normalizeGroupName(it.group) == pendingRename },
                knownGroups = knownGroups,
                onDismiss = { renameGroupTarget = null },
                onConfirm = { to -> saveGroupRename(pendingRename, to) },
            )
        }
    }

    if (importOpen) {
        ImportFromDialog(
            found = importFound,
            scanning = importScanning,
            axolotlFound = importAxolotlFound,
            axolotlScanning = importAxolotlScanning,
            axolotlConverting = importAxolotlConverting,
            axolotlMessage = importAxolotlMessage,
            onDismiss = { if (!importAxolotlConverting) importOpen = false },
            onPick = { path -> useRoot(path) },
            onPickAxolotl = { root -> convertAxolotlRoot(root) },
        )
    }

    // 按实例 key 包一层：对话框里的输入框只在打开那一下取初值，
    // 换一条实例复制时若复用同一份组合，框里会留着上一条的名字。
    val pendingCopy = copyTarget
    if (pendingCopy != null) {
        key("copy:" + instanceKey(pendingCopy)) {
            CopyInstanceDialog(
                instance = pendingCopy,
                progress = copyProgress,
                onDismiss = { if (copyProgress == null) copyTarget = null },
                onConfirm = { newId, picked -> copyInstance(pendingCopy, newId, picked) },
            )
        }
    }

    val pendingDelete = deletePlan
    val pendingTarget = deleteTarget
    if (pendingDelete != null && pendingTarget != null) {
        DeleteConfirmDialog(
            instance = pendingTarget,
            plan = pendingDelete,
            savesToo = deleteSavesToo,
            onSavesTooChange = { deleteSavesToo = it },
            deleting = deleting,
            onDismiss = { if (!deleting) dismissDelete() },
            onConfirm = { confirmDelete() },
        )
    }
}

/**
 * 删除确认框。
 *
 * 三条信息必须在动手之前摆出来：删的是哪个**绝对路径**、多少文件多大、
 * 存档留不留。前两条让用户确认「没删错地方」，第三条是因为存档是唯一
 * 重新下载不回来的东西，默认不删。
 */
@Composable
private fun DeleteConfirmDialog(
    instance: Instance,
    plan: DeletionPlan,
    savesToo: Boolean,
    onSavesTooChange: (Boolean) -> Unit,
    deleting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val strings = LocalUiStrings.current
    var confirmingAgain by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!deleting) onDismiss() },
        title = { Text(strings[UiText.INSTANCE_DELETE_TITLE]) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(instance.name.ifBlank { instance.id }, fontWeight = FontWeight.SemiBold)
                Text(
                    plan.versionDir.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!plan.deletable) {
                    // 拒绝理由直接照抄 core 的文案：这里是「为什么不能删」的唯一出口，不再改写一遍。
                    Text(plan.refusalReason, color = MaterialTheme.colorScheme.error)
                } else {
                    Text(strings.deleteFileLine(plan.fileCount, formatBytes(plan.totalBytes)))
                    if (plan.hasSaves) {
                        Text(
                            strings.deleteSavesLine(
                                plan.savesFileCount,
                                formatBytes(plan.savesBytes),
                                savesToo,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = savesToo,
                                onCheckedChange = { onSavesTooChange(it) },
                                enabled = !deleting,
                            )
                            Text(strings[UiText.INSTANCE_DELETE_SAVES_TOO])
                        }
                    }
                    if (plan.hasMods) {
                        Text(strings[UiText.INSTANCE_DELETE_MODS], style = MaterialTheme.typography.bodySmall)
                    }
                    if (plan.loaderArtifactDirs.isNotEmpty()) {
                        Text(
                            strings.deleteLoaderArtifactsLine(
                                plan.loaderArtifactDirs.size,
                                plan.loaderArtifactDirs.joinToString(strings.listSeparator()) { it.name },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Text(
                        strings.deleteRenameNote(plan.versionDir.name),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { confirmingAgain = true }, enabled = plan.deletable && !deleting) {
                Text(if (deleting) strings[UiText.INSTANCE_DELETE_DELETING] else strings[UiText.INSTANCE_DELETE_CONFIRM])
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !deleting) { Text(strings[UiText.INSTANCE_CANCEL]) }
        },
    )
    if (confirmingAgain) {
        AlertDialog(
            onDismissRequest = { if (!deleting) confirmingAgain = false },
            title = { Text(strings[UiText.INSTANCE_DELETE_AGAIN_TITLE]) },
            text = { Text(strings[UiText.INSTANCE_DELETE_ALL]) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingAgain = false
                    onConfirm()
                }, enabled = !deleting) {
                    Text(if (deleting) strings[UiText.INSTANCE_DELETE_DELETING] else strings[UiText.INSTANCE_DELETE_CONFIRM])
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingAgain = false }, enabled = !deleting) {
                    Text(strings[UiText.INSTANCE_CANCEL])
                }
            },
        )
    }
}

/** 新建实例的内联表单：版本号 + 实例名 + 内存，都在这一页完成。 */
@Composable
private fun NewInstanceCard(
    gameDir: String,
    /** 版本清单缓存文件；为 null（假后端）时只有网络一条路。 */
    manifestCache: FsPath?,
    /** 表单初值：设置页的「默认内存」。 */
    defaultMemoryMb: Int,
    busy: Boolean,
    phase: NewPhase,
    onCancel: () -> Unit,
    onSubmit: (versionId: String, name: String, memoryMb: Int) -> Unit,
) {
    val strings = LocalUiStrings.current
    val downloadPrefs = LocalDownloadPreferences.current
    var versionText by remember { mutableStateOf("") }
    var nameText by remember { mutableStateOf("") }
    var memoryMb by remember(defaultMemoryMb) { mutableStateOf(Instance.clampMemoryMb(defaultMemoryMb)) }

    val scope = rememberCoroutineScope()
    var manifest by remember { mutableStateOf<VersionManifest?>(null) }
    var loadingManifest by remember { mutableStateOf(false) }
    var manifestError by remember { mutableStateOf("") }
    // 用缓存时的一句说明；不是错误，列表照样能挑能装。
    var manifestNotice by remember { mutableStateOf("") }

    // 清单只在打开这张卡片时拉一次：官方源拉不到会自己退 BMCLAPI，再不行用上次存的副本，
    // 全都拿不到才报错。拉不到不影响手填 —— 这条路径必须留在，镜像整段挂掉时
    // 用户还能自己写版本号。
    fun loadManifest() {
        if (loadingManifest) return
        loadingManifest = true
        manifestError = ""
        manifestNotice = ""
        scope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) { VanillaInstaller.loadManifestDetailed(manifestCache, preferences = downloadPrefs) }
                manifest = loaded.manifest
                if (loaded.fromCache) {
                    manifestNotice = VersionManifestCache.cachedManifestHint(loaded.savedAtMillis, strings)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                manifestError = describe(e, strings)
            } finally {
                loadingManifest = false
            }
        }
    }

    LaunchedEffect(Unit) { if (manifest == null) loadManifest() }

    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.fillMaxWidth().padding(Space.LG), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(strings[UiText.INSTANCE_NEW_TITLE], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                strings.newCardTarget(gameDir),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // 版本先挑再填：多数人要的是「装个最新正式版」，让他手敲版本号纯属添堵
            // （2026-11-22 用户口径：「新建实例应是直接下载，当前是填版本名还有版本号不是很好用」）。
            // 手填那一格留着 —— 加载器版本、快照、更老的版本还是得自己写。
            if (manifestNotice.isNotBlank()) {
                Text(
                    manifestNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            VersionPicker(
                manifest = manifest,
                loading = loadingManifest,
                loadError = manifestError,
                selected = versionText,
                enabled = !busy,
                onReload = { loadManifest() },
                onPick = { versionText = it },
            )
            OutlinedTextField(
                value = nameText,
                onValueChange = { nameText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings[UiText.INSTANCE_NEW_NAME_LABEL]) },
                singleLine = true,
                enabled = !busy,
            )
            // 内存也走滑条：三个输入框并排时那一格只有 100dp 宽，写「32768」会被截断。
            MemorySlider(
                valueMb = memoryMb,
                onChange = { memoryMb = it },
                enabled = !busy,
                showHint = false,
            )
            Text(
                strings[UiText.INSTANCE_NEW_HINT],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            when (phase) {
                is NewPhase.Running -> {
                    val fraction = if (phase.total <= 0L) 0f else (phase.done.toDouble() / phase.total).toFloat()
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                        ProgressBar(fraction)
                        Text(
                            phase.step.labelOf(strings) +
                                (if (phase.detail.isBlank()) "" else " · " + phase.detail) +
                                (if (phase.total <= 0L) "" else " · " + (fraction * 100f).toInt() + "%"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                is NewPhase.Failed -> Text(
                    strings.installStuckLine(phase.step.labelOf(strings), phase.message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )

                is NewPhase.Done -> Text(
                    strings.installDoneLine(
                        phase.outcome.instance.name,
                        phase.outcome.java.majorVersion,
                        phase.outcome.javaInstalled,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )

                NewPhase.Idle -> Unit
            }

            Row(horizontalArrangement = Arrangement.spacedBy(Space.MD), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { onSubmit(versionText, nameText, memoryMb) },
                    enabled = !busy && gameDir.isNotBlank() && versionText.isNotBlank(),
                ) {
                    Text(if (busy) strings[UiText.INSTANCE_NEW_BUSY] else strings[UiText.INSTANCE_NEW_CREATE])
                }
                if (busy) {
                    OutlinedButton(onClick = onCancel) { Text(strings[UiText.INSTANCE_NEW_FOLD]) }
                }
            }
        }
    }
}

/**
 * 版本选择器：把 Mojang 的正式版清单铺成一行可点的按钮，外加一格手填。
 *
 * 为什么不做成下拉框：正式版有 90 多个，下拉里翻页比横着划更难受；
 * 而绝大多数人要的就是最前面那几个，「点一下」比「打开列表再找」少一步。
 *
 * 手填那一格必须留着：加载器版本、快照、更老的版本清单里不一定有，
 * 镜像整段挂掉时更是唯一的路（2026-11-22 用户口径：「新建实例应是直接下载，
 * 当前是填版本名还有版本号不是很好用」）。
 */
@Composable
private fun VersionPicker(
    manifest: VersionManifest?,
    loading: Boolean,
    loadError: String,
    selected: String,
    enabled: Boolean,
    onReload: () -> Unit,
    onPick: (String) -> Unit,
) {
    val strings = LocalUiStrings.current
    // 默认只看正式版；想装快照或远古版就把开关勾上。
    var scope by remember { mutableStateOf(VersionScope()) }
    val versions: List<ManifestVersion> = manifest?.scope(scope).orEmpty()
    val picked = selected.trim()
    // 选中的号不在清单里（手填的、或者清单里没有的快照）时也要说一句，
    // 不然用户敲完发现屏幕上没有任何一处认得他敲的字。
    val known = versions.isEmpty() || versions.any { it.id == picked }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
        ) {
            OutlinedTextField(
                value = selected,
                onValueChange = onPick,
                modifier = Modifier.weight(1f),
                label = { Text(strings[UiText.INSTANCE_VERSION_LABEL]) },
                singleLine = true,
                enabled = enabled,
            )
            OutlinedButton(onClick = onReload, enabled = enabled && !loading) {
                Text(if (loading) strings[UiText.INSTANCE_VERSION_LOADING] else strings[UiText.INSTANCE_VERSION_RELOAD])
            }
        }

        when {
            loading && versions.isEmpty() -> Text(
                strings[UiText.INSTANCE_VERSION_READING],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            versions.isEmpty() && loadError.isNotBlank() -> Text(
                strings.manifestFailedLine(loadError),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )

            versions.isEmpty() -> Text(
                strings[UiText.INSTANCE_VERSION_EMPTY],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            else -> {
                Text(
                    strings.manifestCountLine(versions.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    versions.take(MAX_VERSION_CHIPS).forEach { ver ->
                        FilterChip(
                            selected = ver.id == picked,
                            onClick = { onPick(ver.id) },
                            enabled = enabled,
                            label = {
                                // 勾了范围开关之后这排里就混着快照了，
                                // 只写版本号看不出它能不能日常玩。
                                val typeLabel = versionTypeLabel(ver.type, strings)
                                Text(if (typeLabel == null) ver.id else ver.id + " · " + typeLabel)
                            },
                        )
                    }
                }
            }
        }

        VersionScopeRow(
            scope = scope,
            onChange = { scope = it },
            hasSnapshots = manifest?.hasType(VersionType.SNAPSHOT) == true,
            hasAncient = manifest?.hasType(*VersionType.ancients) == true,
            enabled = enabled,
        )

        if (!known && picked.isNotBlank()) {
            Text(
                strings.manifestUnknownLine(picked),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 版本按钮最多铺这么多个：再往后就是几年前的版本，横着划三段也划不到。 */
private const val MAX_VERSION_CHIPS = 24

/**
 * 单个实例卡片：上面是信息，下面是动作，最底下一条内存滑条。
 *
 * 尺寸（2026-11-16 定）：宽 336dp、高 340dp 固定。宽度本来各卡就一样，出现「大小不一致」
 * 的是高度 —— 实例名长短、目录深浅、有没有 Java 那一行都会改内容高度，FlowRow 于是排成
 * 参差不齐的瀑布。这里把高度写死，信息区吃 weight(1f)（多出来的部分截断），
 * 动作行与内存滑条贴着底部，于是同一行的卡片必然同高同宽。
 */
@Composable
private fun InstanceCard(
    modifier: Modifier = Modifier,
    instance: Instance,
    /** 这一版实际给多少内存：跟随默认时是设置页那个数，否则等于 instance.memoryMb。 */
    effectiveMemoryMb: Int,
    onMemoryChange: (Int) -> Unit,
    /** 「详情」= 版本设置：内存、JVM 参数、Mod / 资源包 / 光影、隔离、导出都在那里。 */
    onDetails: () -> Unit,
    /** 「修复」：后台补齐缺失的版本文件；进度与结果画在 App 顶部的进度条区。 */
    onRepair: () -> Unit,
    /** 这个实例已有修复任务在跑：修复按钮暂时禁用，避免重复点。 */
    repairing: Boolean,
    onRegister: () -> Unit,
    onLaunch: () -> Unit,
    onRemove: () -> Unit,
    /**
     * 正在等第二下确认的那个 key（全页一份）。卡片自己不存，见 InstancePage 的 armedRemoveKey。
     */
    armedRemoveKey: String?,
    onArmedRemoveChange: (String?) -> Unit,
    onDelete: () -> Unit,
    /** 「复制」：照着这一份再建一份，要不要带存档与模组在对话框里选。 */
    onCopy: () -> Unit,
    /** 点备注那一行：弹对话框写 / 改备注（没写过时那行显示「加备注」）。 */
    onNote: () -> Unit,
    /** 「打开所在文件夹」：在资源管理器里定位到这一版。 */
    onOpenDir: () -> Unit,
    /** 点那颗星：收藏 / 取消收藏，收藏后排在列表最前面。 */
    onTogglePin: () -> Unit,
    /** 点那把锁：锁上 / 解锁。锁着时删除与改设置都会被拦下。 */
    onToggleLock: () -> Unit,
    /** 「分组」：弹对话框改组名（空串 = 不分组）。 */
    onGroup: () -> Unit,
    /** 批量多选态：true 时名字前出勾选框（docs/73 B13）。 */
    selectMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    enabled: Boolean,
) {
    val strings = LocalUiStrings.current
    Card(
        modifier.width(336.dp).height(340.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight().padding(Space.LG), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Row(
                Modifier.fillMaxWidth().weight(1f),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                if (selectMode) {
                    Checkbox(checked = selected, onCheckedChange = { onToggleSelect() })
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(
                        instance.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        strings.cardVersionLine(instance.gameVersion, instance.loaderVersion),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    // 点目录这一行 = 打开所在文件夹。原先想删掉目录文本换成按钮，
                    // 但目录本身是有用的信息（同名版本靠它区分），所以让这一行直接可点：
                    // 比在卡片上再加第五个按钮省地方，也不用把动作行挤成两排。
                    Text(
                        instance.directory,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = enabled, onClick = onOpenDir),
                    )
                    Text(
                        strings.cardMemoryLine(
                            effectiveMemoryMb,
                            instance.memoryFollowsDefault,
                            instance.registered,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // 组名单独一行、带「组」字前缀：光秃秃一个词会和版本名混在一起，
                    // 用户会以为这是另一个版本。没分组就不写这行，和「上次玩」同一个取舍。
                    if (instance.group.isNotBlank()) {
                        Text(
                            strings.cardGroupLine(instance.group),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    // 备注单独一行、常驻显示：没写过时写「加备注」，写过就显示压平后的一句。
                    // 不加成第七个按钮 —— 卡片宽 336dp，动作行已经要折三行，再加一颗会把正文挤没。
                    // 点这一行直接改，和上面目录那行「点一下开文件夹」是同一套省地方的手法。
                    Text(
                        if (instance.note.isBlank()) {
                            strings[UiText.INSTANCE_CARD_ADD_NOTE]
                        } else {
                            strings.cardNoteLine(notePreview(instance.note))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (instance.note.isBlank()) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = enabled, onClick = onNote),
                    )
                    val java = instance.javaPath
                    if (!java.isNullOrBlank()) {
                        Text(
                            strings.cardJavaLine(java),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    // 「上次玩」只在真玩过的时候占一行：这一格是固定高度的，
                    // 从没启动过的实例也挂一句「还没启动过」只是白白挤掉别的信息。
                    if (instance.lastPlayedAt > 0L) {
                        Text(
                            strings.cardLastPlayedLine(lastPlayedText(instance.lastPlayedAt, strings = strings)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                // 右上角一列：星在最上（收藏是「我要一直看到它」的态度，放最显眼处），
                // 加载器徽标在下（那是这台机器的事实，不是用户的选择）。
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                    PinMark(pinned = instance.pinned, enabled = enabled, onClick = onTogglePin)
                    // 锁排在星下面：星是「我想一直看到它」，锁是「别弄坏它」，
                    // 两个都是态度而不是事实，但与星相比锁更常用「先看一眼」—— 这两格固定高度，
                    // 上下顺序只影响扫视，不影响功能。
                    LockMark(locked = instance.locked, enabled = enabled, onClick = onToggleLock)
                    LoaderBadge(instance.loader)
                }
            }

            // 动作按钮用 FlowRow 折行：卡片宽度固定而按钮文字随「已登记 / 仅扫描到」变化，
            // 用 Row 会在窄卡上把最后一个按钮挤出边界。
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
                verticalArrangement = Arrangement.spacedBy(Space.XS),
            ) {
                Button(onClick = onLaunch, enabled = enabled) {
                    Text(strings[if (instance.registered) UiText.INSTANCE_CARD_LAUNCH else UiText.INSTANCE_CARD_DIRECT_LAUNCH])
                }
                OutlinedButton(onClick = onDetails, enabled = enabled) { Text(strings[UiText.INSTANCE_CARD_DETAILS]) }
                OutlinedButton(onClick = onRepair, enabled = enabled && !repairing) { Text(strings[UiText.INSTANCE_CARD_REPAIR]) }
                // 复制对「已登记」和「仅扫描到」都开放：照着磁盘上那个版本目录复制，
                // 与这条登记在不在无关（复制完新的一份会自动登记进来）。
                OutlinedButton(onClick = onCopy, enabled = enabled) { Text(strings[UiText.INSTANCE_CARD_COPY]) }
                // 删除文件对「已登记」和「仅扫描到」都开放：用户清理磁盘时不关心当初是谁登记的。
                OutlinedButton(onClick = onDelete, enabled = enabled) { Text(strings[UiText.INSTANCE_CARD_DELETE]) }
                // 「分组」对「已登记」和「仅扫描到」都开放：给扫描到的实例分组时
                // 顺手把它登记下来（见 core 的 withGroup），所以不需要先登记。
                OutlinedButton(onClick = onGroup, enabled = enabled) {
                    Text(if (instance.group.isBlank()) strings[UiText.INSTANCE_CARD_GROUP] else strings[UiText.INSTANCE_CARD_REGROUP])
                }
                if (instance.registered) {
                    // 「移除登记」只删 instances.json 里那条，文件全在；但点错了当场看不出来
                    // （列表里那一行没了，用户常以为文件也被删）。所以改成点一下变
                    // 「确认移除？」、再点才移除，见 ConfirmArm。
                    ArmedOutlinedRemoveButton(
                        targetKey = instanceKey(instance),
                        armedKey = armedRemoveKey,
                        onArmedChange = onArmedRemoveChange,
                        plainLabel = strings[UiText.INSTANCE_CARD_REMOVE],
                        enabled = enabled,
                        onClick = onRemove,
                    )
                } else {
                    OutlinedButton(onClick = onRegister, enabled = enabled) { Text(strings[UiText.INSTANCE_CARD_SAVE_LOCAL]) }
                }
            }

            // 内存滑条常驻在卡片底部：以前要先点「改内存」进编辑态才能填数，
            // 现在直接拖或点档位就落盘（见调用方的 saveMemoryMb）。
            MemorySlider(
                valueMb = effectiveMemoryMb,
                onChange = onMemoryChange,
                enabled = enabled,
                // 卡片里只留滑条与数值：十个档位按钮在这儿要折三四行，
                // 卡片就得跟着长高，一屏里的卡片大小就不齐了。要跳档去「详情」里点。
                showPresets = false,
                showHint = false,
            )
        }
    }
}

/** 探测一次本机 Java，挑主版本精确匹配的那个（本地优先）；没有就返回 null，由界面提示去补。 */
private suspend fun detectJavaPathFor(backend: LauncherBackend, gameVersion: String): String? =
    withContext(Dispatchers.IO) {
        val required = GameJavaRules.requiredMajor(gameVersion)
        val runtimes = loadDetectedRuntimes { backend.javaRuntimes.detect() }
        runtimes.findPreferredJava(required)?.path
    }

private fun describe(error: Throwable, strings: UiStrings = UiStringsZhCn): String =
    error.message?.takeIf { it.isNotBlank() } ?: (error::class.simpleName ?: strings[UiText.INSTANCE_UNKNOWN_ERROR])

@Composable
private fun ProgressBar(fraction: Float) {
    val value = fraction.coerceIn(0f, 1f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(8.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small),
    ) {
        if (value > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(value)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small),
            )
        }
    }
}

@Composable
private fun LoaderBadge(loader: LoaderKind) {
    val strings = LocalUiStrings.current
    val (label, color) = when (loader) {
        LoaderKind.VANILLA -> strings[UiText.INSTANCE_LOADER_VANILLA] to MaterialTheme.colorScheme.secondaryContainer
        LoaderKind.FORGE -> "Forge" to MaterialTheme.colorScheme.tertiaryContainer
        LoaderKind.NEOFORGE -> "NeoForge" to MaterialTheme.colorScheme.tertiaryContainer
        LoaderKind.FABRIC -> "Fabric" to MaterialTheme.colorScheme.primaryContainer
        LoaderKind.QUILT -> "Quilt" to MaterialTheme.colorScheme.primaryContainer
        LoaderKind.LEGACY_FABRIC -> "Legacy Fabric" to MaterialTheme.colorScheme.primaryContainer
        LoaderKind.LITELOADER -> "LiteLoader" to MaterialTheme.colorScheme.secondaryContainer
        LoaderKind.OPTIFINE -> "OptiFine" to MaterialTheme.colorScheme.secondaryContainer
        LoaderKind.OTHER -> strings[UiText.INSTANCE_LOADER_OTHER] to MaterialTheme.colorScheme.surfaceVariant
    }
    Surface(color = color, shape = RoundedCornerShape(4.dp)) {
        Text(
            label,
            Modifier.padding(horizontal = Space.MD, vertical = Space.XS),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun WarningLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}
