package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.engine.download.DownloadFailureText
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.DeletionPlan
import io.github.huang404yan.platypus.core.engine.instance.DirUsage
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceArchive
import io.github.huang404yan.platypus.core.engine.instance.InstanceDeleter
import io.github.huang404yan.platypus.core.engine.instance.InstanceDetails
import io.github.huang404yan.platypus.core.engine.instance.InstanceDetailsLoader
import io.github.huang404yan.platypus.core.engine.instance.InstanceEditResult
import io.github.huang404yan.platypus.core.engine.instance.InstanceEdits
import io.github.huang404yan.platypus.core.engine.instance.InstanceIntegrity
import io.github.huang404yan.platypus.core.engine.instance.IntegrityReport
import io.github.huang404yan.platypus.core.engine.instance.IntegrityState
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.instance.InstanceMigration
import io.github.huang404yan.platypus.core.engine.loader.LoaderSupport
import io.github.huang404yan.platypus.core.engine.instance.MAX_NOTE_LENGTH
import io.github.huang404yan.platypus.core.engine.instance.MemoryDefaults
import io.github.huang404yan.platypus.core.engine.instance.formatBytes
import io.github.huang404yan.platypus.core.engine.instance.normalizeNote
import io.github.huang404yan.platypus.core.engine.instance.withNote
import io.github.huang404yan.platypus.core.engine.packs.PackEntry
import io.github.huang404yan.platypus.core.engine.packs.PackFileOps
import io.github.huang404yan.platypus.core.engine.packs.PackKind
import io.github.huang404yan.platypus.core.engine.packs.PackScanResult
import io.github.huang404yan.platypus.core.engine.packs.PackScanner
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.engine.runtime.GameJavaRules
import io.github.huang404yan.platypus.core.engine.runtime.JavaRecommender
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.runtime.findExactMajor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 实例详情：一个实例到底是什么、装在哪、用什么 Java、多少内存。
 *
 * 之前这些信息在实例卡片上被压成四行小字，改 Java 只能改内存 ——
 * 用户想「把 Java 换成 17」「看看这个实例到底占多少地方」时没有入口。
 *
 * 这里不新建页面路由：详情是实例列表里的一次「钻进一个」，用返回按钮回去，
 * 左侧导航的高亮仍然是「实例」，不会出现「详情」这种一次性入口占一格导航。
 */
/**
 * 版本设置左栏的七个分区。
 *
 * 照 PCL 的 PageSetup（总览 / 启动 / 界面 / 其他）拆，但拆的依据是「玩家会为了改这件事而来找这个版本」：装模组、给模组分配内存、换 Java、解决存档找不到。
 */
internal const val SETUP_OVERALL = "overall"
internal const val SETUP_LAUNCH = "launch"
internal const val SETUP_MODS = "mods"
internal const val SETUP_PACKS = "packs"
internal const val SETUP_SAVES = "saves"
internal const val SETUP_ADV = "adv"
internal const val SETUP_EXPORT = "export"

/**
 * 左栏顺序即展示顺序。第二列是文案键而不是字面文字：同一份顺序要能用两种语言显示，
 * 键留在这里，翻成哪个语言由 [setupSectionsOf] 决定。
 */
internal val SETUP_SECTIONS = listOf(
    SETUP_OVERALL to UiText.DETAIL_SECTION_OVERALL,
    SETUP_LAUNCH to UiText.DETAIL_SECTION_LAUNCH,
    SETUP_MODS to UiText.DETAIL_SECTION_MODS,
    SETUP_PACKS to UiText.DETAIL_SECTION_PACKS,
    SETUP_SAVES to UiText.DETAIL_SAVES_AND_BACKUPS,
    SETUP_ADV to UiText.DETAIL_SECTION_ADV,
    SETUP_EXPORT to UiText.DETAIL_SECTION_EXPORT,
)

/** 这一页左栏最终画出来的那几节：先按界面模式过滤（见 [UiPolicy.setupSections]），再把键换成文字。 */
internal fun setupSectionsOf(mode: UiMode, strings: UiStrings = UiStringsZhCn): List<Pair<String, String>> =
    UiPolicy.setupSections(mode).map { (id, key) -> id to strings[key] }

/** 详情页里「要删的东西属于哪一类」。和 pendingDelete 一起用，只在这个文件里有意义（模组的删除已搬进 InstalledModsSection）。 */
private const val KIND_RESOURCE_PACK = "resourcepack"
private const val KIND_SHADER = "shader"

@Composable
internal fun InstanceDetailPanel(
    instance: Instance,
    backend: LauncherBackend?,
    onBack: () -> Unit,
    onNotice: (String) -> Unit,
    /**
     * 跳到「下载」页的某个子标签（传 Navigation 里的 DOWNLOAD_TAB_* 常量）。
     *
     * 这一页只负责「这个版本装了什么、要不要关掉」；找新的模组 / 光影是下载页的事，
     * 所以这里只给一个跳板，不在详情页里再搓一个搜索框 —— 那边的筛选会读这个版本的
     * 加载器与游戏版本，重复实现一遍必然两边不一致。
     */
    onOpenDownload: (String) -> Unit = {},
    /**
     * 这个实例的文件删干净之后叫一声，让调用方把详情页关掉、回列表重扫。
     *
     * 不给默认实现的话，删完详情页还停在一个已经不存在的目录上，
     * 用户点「保存」会写回一条指向空路径的登记。
     */
    onDeleted: () -> Unit = {},
    /**
     * 界面模式。简洁模式左列少「高级」与「导出整合包」两节（见 [UiPolicy.setupSections]）。
     *
     * 少了的那两节不是功能消失：高级里的隔离开关在「保存」面板同一份数据上、导出在总览底部
     * 也有一行按钮，两档都能点到，只是不占一个常驻的导航项。
     */
    uiMode: UiMode = UiMode.DEFAULT,
    /**
     * 存档页点「启动进这个世界」时叫一声，参数是 saves 目录下一层的目录名。
     *
     * 详情页自己不会启动游戏（它连 Java 与身份都不看），所以只把选择交给上层，
     * 由 App 记下来并切到启动页 —— 这条链路与联机页「直接进」共用同一个入口。
     */
    onLaunchWorld: (String) -> Unit = {},
) {
    // 这一页的文案全在这里取一次：局部函数（协程里写 notice）也要用，所以放在最前面。
    val strings = LocalUiStrings.current
    val downloadPrefs = LocalDownloadPreferences.current

    var details by remember(instance.directory) { mutableStateOf<InstanceDetails?>(null) }
    var loading by remember(instance.directory) { mutableStateOf(true) }
    var runtimes by remember(instance.directory) { mutableStateOf<List<JavaRuntime>>(emptyList()) }

    var javaPath by remember(instance.directory, instance.javaPath) { mutableStateOf(instance.javaPath.orEmpty()) }
    // 内存只留一个整数 —— 界面上是滑条选档，没有手打字符串这一步了，
    // 保留字符串会多出一条「解析失败」的分支，而滑条永远不会给出非数字。
    var memoryMb by remember(instance.directory, instance.memoryMb) { mutableStateOf(instance.memoryMb) }
    // 设置页的「默认内存」。勾了「跟随默认」的实例，滑条上显示的、真正进 -Xmx 的都是这个数
    // （规则见 Instance.effectiveMemoryMb）；它异步读到，所以下面还有一个 LaunchedEffect 回填。
    var defaultMemoryMb by remember { mutableStateOf(Instance.DEFAULT_MEMORY_MB) }
    // 2026-12-26 回执 BF-13：这个字段以前只会被读，界面上没有任何地方能把它改成 true；现在给显式开关。
    var memoryFollowsDefault by remember(instance.directory, instance.memoryFollowsDefault) {
        mutableStateOf(instance.memoryFollowsDefault)
    }
    var jvmArgsText by remember(instance.directory) { mutableStateOf(instance.extraJvmArgs.joinToString("\n")) }
    // 游戏参数与 JVM 参数分开两栏：合成一栏的话启动时分不清该给 java 还是给游戏，
    // 塞错不是「不生效」而是直接起不来（--width 给 java 会报「无法识别的选项」）。
    var gameArgsText by remember(instance.directory) { mutableStateOf(instance.extraGameArgs.joinToString("\n")) }
    // 版本隔离：关掉之后 --gameDir 指回游戏根目录，存档/模组/配置与同目录下别的版本共用。
    // 只有标准布局（versions/<id>）才给这个开关，别的目录关不关都是同一个地方。
    val canToggleIsolation = remember(instance.directory) {
        InstanceLayouts.supportsIsolation(parsePath(instance.directory))
    }
    var isolated by remember(instance.directory, instance.isolated) { mutableStateOf(instance.isolated) }
    // 「跟随设置里的默认」开着时，上面那个数不生效，真正用的是这里读到的全局默认值。
    var isolatedFollowsDefault by remember(instance.directory, instance.isolatedFollowsDefault) {
        mutableStateOf(instance.isolatedFollowsDefault)
    }
    var defaultIsolation by remember { mutableStateOf(InstanceLayouts.defaultIsolated) }

    // 备注：跟着实例目录重建，初值取实例上存的那份。
    // 与 jvmArgsText 一样是「输入框里的草稿」，点保存才落盘 —— 边打边存会让 instances.json
    // 每敲一个字就写一次。
    var noteText by remember(instance.directory) { mutableStateOf(instance.note) }
    var savingNote by remember(instance.directory) { mutableStateOf(false) }

    var notice by remember(instance.directory) { mutableStateOf("") }
    var saving by remember(instance.directory) { mutableStateOf(false) }
    // 锁定：本页自己改要立刻画出来，保存后由调用方重扫。跟着实例目录重建，
    // 初值取实例上存的那份 —— 和备注一个道理，不跟着 instance.locked 走是为了
    // 让「点了没存上」时界面还停在用户看到的样子，而不是悄悄弹回去。
    var locked by remember(instance.directory) { mutableStateOf(instance.locked) }
    var togglingLock by remember(instance.directory) { mutableStateOf(false) }

    LaunchedEffect(instance.directory) {
        val repository = backend?.settings ?: return@LaunchedEffect
        val stored = withContext(Dispatchers.IO) { runCancellableCatching { repository.load() }.getOrNull() }
        if (stored != null) {
            val fallback = MemoryDefaults.resolve(stored.defaultMemoryMb, stored.defaultMemoryAuto, SystemMemory.totalMb)
            defaultMemoryMb = fallback
            defaultIsolation = stored.defaultIsolation
            // 进程级那份也顺手对齐：这一页可能比别处先读到设置（比如从冷启动直接进版本设置）。
            InstanceLayouts.defaultIsolated = stored.defaultIsolation
            // 跟随默认的实例：滑条初值要显示生效的那个数，而不是 instances.json 里存的老数。
            if (instance.memoryFollowsDefault) memoryMb = fallback
        }
    }
    //
    // 实例目录里还留着多少东西没搬到游戏根目录。只在「开关拨到关」时才需要看 ——
    // 开着隔离时那份东西正是游戏在用的，谈不上「没搬」。
    var pendingDirs by remember(instance.directory) { mutableStateOf<List<String>>(emptyList()) }
    var merging by remember(instance.directory) { mutableStateOf(false) }

    // 导出整合包与存档管理都是详情页的「子页」：点进去、做完、返回。
    // 不做成独立导航项 —— 这两件事永远是从某个具体实例出发的，脱离实例没有意义。
    var exporting by remember(instance.directory) { mutableStateOf(false) }
    var browsingSaves by remember(instance.directory) { mutableStateOf(false) }
    // 多人列表（servers.dat）也是一整页子页：要加、要删、要改地址，塞进右栏会挤成一小条。
    var browsingServers by remember(instance.directory) { mutableStateOf(false) }
    // 截图也是一整页子页：一屏几十张缩略图，塞进右栏会把别的都挤没。
    var browsingScreenshots by remember(instance.directory) { mutableStateOf(false) }
    // 左栏当前分区。默认「总览」：用户从启动页点「版本设置」进来，先要看的是「这是个什么版本」。
    var section by remember(instance.directory) { mutableStateOf(SETUP_OVERALL) }
    // 这一页左列能出现哪些节，由界面模式决定。
    val sections = setupSectionsOf(uiMode, strings)
    // 停在简洁模式看不见的那一节上会是一片空白：换模式时若当前节被收走，退回总览。
    LaunchedEffect(uiMode) {
        if (sections.none { it.first == section }) section = SETUP_OVERALL
    }

    // 这个版本目录里真实存在的模组 / 资源包 / 光影。
    // 直接用 core 的扫描结果（不是裸文件名表）：这一页要能直接启用、停用、删掉它们，
    // 扫描结果里已经带着「文件名 → 启用与否」和包元数据，界面不用自己再拼一遍。
    var packScan by remember(instance.directory) { mutableStateOf<PackScanResult?>(null) }
    var shaderScan by remember(instance.directory) { mutableStateOf<PackScanResult?>(null) }
    // 删除前问一句。值是「哪种东西」+「哪个文件名」，两者一起才够删。
    var pendingDelete by remember(instance.directory) { mutableStateOf<Pair<String, String>?>(null) }

    // 删整个实例：先算出「删哪个目录、多少文件、存档留不留」（InstanceDeleter.inspect），
    // 用户确认后才动手。与实例列表页的删除是同一套 core 逻辑，不另写一份。
    var instancePlan by remember(instance.directory) { mutableStateOf<DeletionPlan?>(null) }
    var instanceSavesToo by remember(instance.directory) { mutableStateOf(false) }
    var deletingInstance by remember(instance.directory) { mutableStateOf(false) }
    var confirmingDeleteAgain by remember(instance.directory) { mutableStateOf(false) }

    // 完整性检查。「对照清单」是只读的本地核对（不看网络），「补齐」才会联网下那几个文件。
    // 两者分开是因为检查一次可能要算几 GB 的 sha1：让它顺便把缺的补上是两件不同的事，
    // 用户点「检查」时不该有任何写盘动作。
    var integrity by remember(instance.directory) { mutableStateOf<IntegrityReport?>(null) }
    var integrityChecking by remember(instance.directory) { mutableStateOf(false) }
    // 已查完的文件数 / 总数。从 IO 线程写，Compose 的快照系统允许，界面下一帧就能读到。
    var integrityProgress by remember(instance.directory) { mutableStateOf(0 to 0) }
    var repairing by remember(instance.directory) { mutableStateOf(false) }
    var repairText by remember(instance.directory) { mutableStateOf("") }

    val scope = rememberCoroutineScope()

    /**
     * 重扫这个版本目录里的模组、资源包、光影。
     *
     * 三种东西都走 core 的扫描器（和「下载」页同一套规则）：停用是改文件名不是删文件，
     * 所以扫出来的「启用 / 停用」就是文件名的真实状态，界面不用另存一份开关。
     */
    suspend fun rescanContent(baseDir: FsPath) {
        packScan = withContext(Dispatchers.IO) {
            a2AttemptOrNull { PackScanner.scan(PackKind.RESOURCE_PACK, baseDir, strings) }
        }
        shaderScan = withContext(Dispatchers.IO) {
            a2AttemptOrNull { PackScanner.scan(PackKind.SHADER, baseDir, strings) }
        }
    }

    LaunchedEffect(instance.directory) {
        loading = true
        try {
            details = withContext(Dispatchers.IO) { InstanceDetailsLoader.load(instance, strings) }
            runtimes = withContext(Dispatchers.IO) {
                loadDetectedRuntimes { backend?.javaRuntimes?.detect().orEmpty() }
            }
            val baseDir = details?.gameDir
            if (baseDir != null) {
                rescanContent(baseDir)
            }
        } finally {
            loading = false
        }
    }

    // 开关拨到「关」的时候算一次：实例目录里有什么是游戏马上就会看不见的。
    // 放在 LaunchedEffect 而不是渲染里算，因为要 listFiles() 走一遍盘。
    LaunchedEffect(instance.directory, isolated, isolatedFollowsDefault, defaultIsolation) {
        val effectiveIsolation = if (isolatedFollowsDefault) defaultIsolation else isolated
        pendingDirs = if (effectiveIsolation) {
            emptyList()
        } else {
            withContext(Dispatchers.IO) {
                a2AttemptOrNull {
                    InstanceMigration.pending(parsePath(instance.directory))
                } ?: emptyList()
            }
        }
    }

    /**
     * 把实例目录里的存档/模组/配置复制到游戏根目录。
     *
     * 复制而不是移动：用户可能只是关掉隔离试两天，原件留在原地才能随时开回去。
     */
    fun mergeToRoot() {
        merging = true
        notice = ""
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCancellableCatching {
                    InstanceMigration.merge(parsePath(instance.directory), strings = strings)
                }
            }
            merging = false
            val merged = result.getOrNull()
            if (merged == null) {
                notice = strings.failureLine(
                    strings[UiText.DETAIL_MERGE_FAILED],
                    result.exceptionOrNull()?.message ?: strings[UiText.DETAIL_UNKNOWN_REASON],
                )
                return@launch
            }
            // 合并完再算一次：这时列表应当空了，按钮也就该消失了。
            pendingDirs = withContext(Dispatchers.IO) {
                runCancellableCatching {
                    InstanceMigration.pending(parsePath(instance.directory))
                }.getOrDefault(emptyList())
            }
            notice = when {
                merged.total == 0 -> strings[UiText.DETAIL_MERGE_EMPTY]
                merged.failed > 0 -> strings.mergePartial(merged.copied, merged.skipped, merged.failed)
                merged.skipped > 0 -> strings.mergeDoneSkipped(merged.copied, merged.skipped)
                else -> strings.mergeDone(merged.copied, merged.toDir.text)
            }
        }
    }

    /** 资源包 / 光影启用 / 停用（.zip ↔ .zip.disabled）。 */
    fun togglePack(kind: PackKind, entry: PackEntry, enabled: Boolean) {
        val baseDir = details?.gameDir ?: return
        notice = ""
        scope.launch {
            val done = withContext(Dispatchers.IO) {
                PackFileOps.setEnabled(PackScanner.dirOf(kind, baseDir), entry.fileName, enabled, strings)
            }
            notice = when (done) {
                is Outcome.Ok -> strings.packToggled(entry.fileName, enabled)
                is Outcome.Failed -> strings.failureLine(strings[UiText.DETAIL_RENAME_FAILED], done.reason.message)
                Outcome.Cancelled -> strings[UiText.DETAIL_RENAME_CANCELLED]
            }
            rescanContent(baseDir)
        }
    }

    /**
     * 删除一个模组 / 资源包 / 光影。
     *
     * 走 core 的 delete —— 它用的是 File.delete()，**不进回收站**，所以调用前必须过确认框。
     * 想「先不用」的话用启用/停用（改文件名），那才是可逆的。
     */
    fun deleteContent(kind: String, fileName: String) {
        val baseDir = details?.gameDir ?: return
        notice = ""
        scope.launch {
            val done = withContext(Dispatchers.IO) {
                when (kind) {
                    KIND_SHADER -> PackFileOps.delete(PackScanner.dirOf(PackKind.SHADER, baseDir), fileName, strings)
                    else -> PackFileOps.delete(PackScanner.dirOf(PackKind.RESOURCE_PACK, baseDir), fileName, strings)
                }
            }
            notice = when (done) {
                is Outcome.Ok -> if (done.value) strings.deletedFile(fileName) else strings.fileAlreadyGone(fileName)
                is Outcome.Failed -> strings.failureLine(strings[UiText.DETAIL_DELETE_FAILED], done.reason.message)
                Outcome.Cancelled -> strings[UiText.DETAIL_DELETE_CANCELLED]
            }
            rescanContent(baseDir)
        }
    }

    /**
     * 删整个实例：先只算计划（要遍历目录数文件，放 IO），算完弹确认框。
     *
     * 和实例列表页的删除按钮走同一套 [InstanceDeleter]：越界、目录不存在、
     * 被别的登记共用同一个目录，这三种拒绝理由都由 core 给，界面不重写一遍。
     */
    fun prepareDeleteInstance() {
        val gameRoot = details?.gameRoot ?: return
        notice = ""
        deletingInstance = true
        scope.launch {
            val todos = runCancellableCatching { backend?.instances?.list() }.getOrNull().orEmpty()
            val plan = withContext(Dispatchers.IO) {
                InstanceDeleter.inspect(
                    gameRoot = gameRoot,
                    instanceId = instance.id,
                    knownInstances = todos,
                    strings = strings,
                )
            }
            deletingInstance = false
            instanceSavesToo = false
            instancePlan = plan
        }
    }

    /** 确认框里点「删除」：删文件 → 摘登记 → 告诉调用方回列表重扫。 */
    fun confirmDeleteInstance() {
        val plan = instancePlan ?: return
        if (backend == null) {
            notice = strings[UiText.DETAIL_NO_BACKEND_DELETE]
            instancePlan = null
            return
        }
        if (!plan.deletable) {
            notice = plan.refusalReason
            instancePlan = null
            return
        }
        deletingInstance = true
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                InstanceDeleter.delete(plan, includeSaves = instanceSavesToo, strings = strings)
            }
            if (!outcome.ok) {
                deletingInstance = false
                instancePlan = null
                notice = outcome.summary(strings)
                return@launch
            }
            // 文件没了，登记也必须跟着没，否则下次扫描会留下一条指向空路径的实例。
            val error = withContext(Dispatchers.IO) {
                runCancellableCatching { backend.instances.remove(instance.id, instance.directory) }.exceptionOrNull()
            }
            deletingInstance = false
            instancePlan = null
            if (error != null) {
                notice = strings.deleteRegistryFailed(outcome.summary(strings), error.message ?: error.toString())
                return@launch
            }
            onNotice(outcome.summary(strings))
            onDeleted()
        }
    }

    /**
     * 按版本清单对一遍这个实例的文件。
     *
     * 只在本地读：拿 version json（含 inheritsFrom 合并）算出「应该有哪些文件」，
     * 再逐个比大小与 sha1。不联网、不写盘，所以随时可以点。
     *
     * @param verifyHashes false 时只比大小，几秒钟能过几万个文件，但同样大小的坏文件发现不了。
     */
    fun checkIntegrity(verifyHashes: Boolean) {
        if (integrityChecking || repairing) return
        notice = ""
        repairText = ""
        integrityChecking = true
        integrityProgress = 0 to 0
        scope.launch {
            val report = withContext(Dispatchers.IO) {
                runCancellableCatching {
                    InstanceIntegrity.inspect(instance, verifyHashes = verifyHashes, strings = strings) { done, total ->
                        integrityProgress = done to total
                    }
                }.getOrElse { error ->
                    IntegrityReport(
                        versionId = instance.gameVersion,
                        warnings = listOf(
                            strings.failureLine(
                                strings[UiText.DETAIL_CHECK_FAILED],
                                error.message ?: error.toString(),
                            ),
                        ),
                    )
                }
            }
            integrity = report
            integrityChecking = false
        }
    }

    /**
     * 把上一步查出来的问题文件补回来。
     *
     * 交给 core 的下载器：它按 sha1 判断要不要重下，坏文件整份替换，好的一个字节都不碰。
     * 补完立刻再查一遍（用与上次相同的方式），让界面上的数字是真的变好，而不是「应该好了」。
     */
    fun repairIntegrity() {
        val report = integrity ?: return
        if (repairing || integrityChecking) return
        repairing = true
        repairText = strings.repairStarted(report.problemFiles)
        scope.launch {
            val verifyHashes = report.hashesChecked
            val outcome = withContext(Dispatchers.IO) {
                runCancellableCatching {
                    InstanceIntegrity.repair(report, strings = strings, preferences = downloadPrefs) { progress ->
                        repairText = strings.repairProgress(
                            progress.completedFiles,
                            progress.totalFiles,
                            formatBytes(progress.completedBytes),
                            formatBytes(progress.totalBytes),
                        )
                    }
                }
            }
            val failure = outcome.exceptionOrNull()
            repairing = false
            if (failure != null) {
                repairText = strings.failureLine(
                    strings[UiText.DETAIL_REPAIR_FAILED],
                    failure.message ?: failure.toString(),
                )
                return@launch
            }
            val result = outcome.getOrNull()
            repairText = if (result == null || result.ok) {
                strings[UiText.DETAIL_REPAIR_DONE_VERIFYING]
            } else {
                // 之前这里一口咬定「网络或镜像的问题」，把 sha1 不符、磁盘写不进也归到网络头上；
                // 现在按下载器标的性质说，并把每个失败文件的名字和原因逐行列出来。
                strings.repairDoneWithFailures(DownloadFailureText.describe(result.failures, strings = strings))
            }
            val again = withContext(Dispatchers.IO) {
                runCancellableCatching {
                    InstanceIntegrity.inspect(instance, verifyHashes = verifyHashes, strings = strings) { done, total ->
                        integrityProgress = done to total
                    }
                }.getOrNull()
            }
            if (again != null) integrity = again
        }
    }

    /**
     * 单独保存备注。
     *
     * 为什么不并进下面那个 save()：那个按钮只在「启动与 Java」「高级」两节底下出现，
     * 用户在总览里改完备注找不到保存的地方。这里给备注卡自己一颗按钮，
     * 走同一个 `backend.instances.save` —— 两处写的是同一个字段，不存在两套规则。
     */
    fun saveNote() {
        if (backend == null) {
            notice = strings[UiText.DETAIL_NO_BACKEND_NOTE]
            return
        }
        val updated = withNote(instance, noteText)
        if (updated.note == instance.note) {
            // 没变就不写盘：写一次会把这条实例的修改时间刷一遍。
            noteText = updated.note
            notice = strings[UiText.DETAIL_NOTE_UNCHANGED]
            return
        }
        savingNote = true
        scope.launch {
            val error = withContext(Dispatchers.IO) {
                runCancellableCatching { backend.instances.save(updated) }.exceptionOrNull()
            }
            savingNote = false
            if (error != null) {
                notice = strings.failureLine(strings[UiText.DETAIL_NOTE_SAVE_FAILED], error.message ?: error.toString())
                return@launch
            }
            // 存的是截断后的那份：用户写了 300 字只留前 200，输入框要跟着变，
            // 否则他看到的还是 300 字，下次再存又「没变化」。
            noteText = updated.note
            notice = if (updated.note.isEmpty()) strings[UiText.DETAIL_NOTE_CLEARED] else strings[UiText.DETAIL_NOTE_SAVED]
        }
    }

    /**
     * 把这个实例整个打包成一个 zip。
     *
     * 和「导出整合包」是两件事：那个给整合包作者（只留清单，模组另发），
     * 这个给用户搬机器（版本目录里有什么就装什么，连存档一起）。
     */
    fun backupInstance() {
        val chosen = pickSaveFile(
            pickers = backend?.filePickers,
            title = strings[UiText.DETAIL_BACKUP_PICK_TITLE],
            suggestedName = InstanceArchive.suggestedNameOf(instance),
            extension = "zip",
            startDir = desktopStartDir(),
            strings = strings,
        ) { notice = it } ?: return
        // 用户能在对话框里改名改后缀，这里按他的选择补齐。
        val suffix = ".zip"
        val target = if (chosen.text.endsWith(suffix, ignoreCase = true)) chosen else parsePath(chosen.text + suffix)
        notice = strings[UiText.DETAIL_BACKUP_PACKING]
        scope.launch {
            val done = withContext(Dispatchers.IO) {
                InstanceArchive.backup(
                    instance = instance,
                    target = target,
                    strings = strings,
                    onProgress = { doneFiles, total ->
                        notice = strings.backupProgress(doneFiles, total)
                    },
                )
            }
            notice = when (done) {
                is Outcome.Ok -> backupResultText(done.value, strings)
                is Outcome.Failed -> strings.failureLine(
                    strings[UiText.DETAIL_BACKUP_FAILED],
                    describeFailure(done.reason.message, done.reason.hint),
                )
                Outcome.Cancelled -> strings[UiText.DETAIL_BACKUP_CANCELLED]
            }
        }
    }

    /**
     * 锁上 / 解锁。
     *
     * 只写 instances.json 的 locked 字段，不动磁盘：锁的语义是「别弄坏它」，
     * 而不是把目录设成只读 —— 那个会让游戏自己也起不来。
     */
    fun toggleLock() {
        if (backend == null) {
            notice = strings[UiText.DETAIL_NO_BACKEND_LOCK]
            return
        }
        val target = !locked
        togglingLock = true
        scope.launch {
            val error = withContext(Dispatchers.IO) {
                runCancellableCatching { backend.instances.save(instance.copy(locked = target)) }.exceptionOrNull()
            }
            togglingLock = false
            if (error != null) {
                notice = strings.failureLine(strings[UiText.DETAIL_LOCK_SAVE_FAILED], error.message ?: error.toString())
                return@launch
            }
            locked = target
            notice = if (target) strings[UiText.DETAIL_LOCKED_ON] else strings[UiText.DETAIL_UNLOCKED]
        }
    }

    fun save() {
        if (backend == null) {
            notice = strings[UiText.DETAIL_NO_BACKEND_SAVE]
            return
        }
        // 输入合并规则在 core 的 InstanceEdits 里，安卓详情页用的是同一个函数：
        // 两端写同一份 instances.json，规则分开写迟早会对不上。
        val result = when (
            val edited = InstanceEdits.fromInput(
                instance,
                memoryMb.toString(),
                jvmArgsText,
                javaPath,
                isolated = if (canToggleIsolation) isolated else null,
                isolatedFollowsDefault = if (canToggleIsolation) isolatedFollowsDefault else null,
                gameArgsText = gameArgsText,
                note = noteText,
            )
        ) {
            is InstanceEditResult.Invalid -> {
                notice = edited.message
                return
            }
            is InstanceEditResult.Ok -> edited
        }
        // 锁着的实例 fromInput 会原样返回并置 lockedRefused：这一版不让改，
        // 但用户填的数是对的，所以不说「重填」而说「先解锁」。
        if (result.lockedRefused) {
            notice = strings.instanceLocked
            return
        }
        // 滑条上的数和「跟随默认」时的生效值一致 → 继续保持跟随；拖到别处才脱离。
        // 与启动页 saveMemory 同一条口径，两边不能各判一套。
        // 2026-12-26 BF-13：跟随与否由那个显式开关决定（不再靠「滑条值恰好等于默认值」猜）。
        // 跟随中滑条是禁用的、显示的就是默认值，落盘时把默认值抄进 memoryMb 让文件自解释。
        val following = memoryFollowsDefault
        val updated = result.instance.copy(
            memoryFollowsDefault = following,
            memoryMb = if (following) Instance.clampMemoryMb(defaultMemoryMb) else result.instance.memoryMb,
        )
        val memoryMb = updated.memoryMb
        saving = true
        scope.launch {
            val error = withContext(Dispatchers.IO) {
                runCancellableCatching { backend.instances.save(updated) }.exceptionOrNull()
            }
            saving = false
            if (error != null) {
                notice = strings.failureLine(strings[UiText.DETAIL_SAVE_FAILED], error.message ?: error.toString())
                return@launch
            }
            notice = when {
                // 说清楚「你填的数没生效，是这个范围钳制的结果」，否则用户以为填的生效了
                result.memoryWasClamped ->
                    strings.memoryClampedLine(Instance.MIN_MEMORY_MB, Instance.MAX_MEMORY_MB, memoryMb)
                // 关了隔离要明说存档挪到哪去了，否则用户回游戏发现「存档没了」
                canToggleIsolation && updated.isolated != instance.isolated && !updated.isolated ->
                    strings.isolationClosedLine(details?.gameRoot?.text.orEmpty())
                canToggleIsolation && updated.isolated != instance.isolated ->
                    strings.isolationOpenedLine(updated.directory)
                following ->
                    strings.followingDefaultLine(memoryMb)
                else -> InstanceEdits.savedMessage(result, strings)
            }
            // 保存成功后调用方会立刻把详情页关掉（InstancePage 的 onNotice 里 detailKey = null），
            // 上面那句 notice 用户根本来不及看见 —— 真机点过一次：填 99999 保存，界面直接跳回列表，
            // 只看到 32768，不知道是自己填错还是被启动器截断了。所以回列表那句必须带同样的信息。
            onNotice(
                strings.savedNotice(
                    instance.name,
                    if (result.memoryWasClamped) {
                        strings.memoryClampedAside(Instance.MIN_MEMORY_MB, Instance.MAX_MEMORY_MB, memoryMb)
                    } else {
                        null
                    },
                ),
            )
        }
    }

    if (exporting) {
        ExportPanel(instance = instance, backend = backend, onBack = { exporting = false }, uiMode = uiMode)
        return
    }

    if (browsingSaves) {
        SavesPanel(
            instance = instance,
            backend = backend,
            onBack = { browsingSaves = false },
            onLaunchWorld = onLaunchWorld,
            uiMode = uiMode,
        )
        return
    }

    if (browsingScreenshots) {
        ScreenshotsPanel(instance = instance, backend = backend, onBack = { browsingScreenshots = false }, uiMode = uiMode)
        return
    }

    if (browsingServers) {
        ServerListPanel(instance = instance, backend = backend, onBack = { browsingServers = false })
        return
    }

    // 删除确认。core 的 delete 用的是 File.delete()，删了不进回收站，
    // 所以这里不能像「停用」那样点一下就完事。
    pendingDelete?.let { (kind, fileName) ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(strings[UiText.DETAIL_DELETE_FILE_TITLE]) },
            text = { Text(strings.deleteFileBody(fileName)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    deleteContent(kind, fileName)
                }) { Text(strings[UiText.DETAIL_DELETE_CONFIRM]) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(strings[UiText.DETAIL_CANCEL]) }
            },
        )
    }

    // 删整个实例的确认框。三条要给用户看清：删哪个绝对路径、多少文件多大、
    // 存档默认留着（搬到 platypus/saves-backup/，那才是重新下载不回来的东西）。
    instancePlan?.let { plan ->
        AlertDialog(
            onDismissRequest = {
                if (!deletingInstance) {
                    instancePlan = null
                    confirmingDeleteAgain = false
                }
            },
            title = { Text(strings[UiText.DETAIL_DELETE_INSTANCE_TITLE]) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                    Text(instance.name.ifBlank { instance.id }, fontWeight = FontWeight.SemiBold)
                    Text(
                        plan.versionDir.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!plan.deletable) {
                        Text(plan.refusalReason, color = MaterialTheme.colorScheme.error)
                    } else {
                        Text(strings.fileCountLine(plan.fileCount, formatBytes(plan.totalBytes)))
                        if (plan.hasSaves) {
                            Text(
                                strings.savesInDeleteLine(
                                    plan.savesFileCount,
                                    formatBytes(plan.savesBytes),
                                    instanceSavesToo,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = instanceSavesToo,
                                    onCheckedChange = { instanceSavesToo = it },
                                    enabled = !deletingInstance,
                                )
                                Text(strings[UiText.DETAIL_SAVES_TOO])
                            }
                        }
                        if (plan.hasMods) {
                            Text(strings[UiText.DETAIL_HAS_MODS], style = MaterialTheme.typography.bodySmall)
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
                TextButton(
                    onClick = { confirmingDeleteAgain = true },
                    enabled = plan.deletable && !deletingInstance,
                ) { Text(if (deletingInstance) strings[UiText.DETAIL_DELETING] else strings[UiText.DETAIL_DELETE]) }
            },
            dismissButton = {
                TextButton(onClick = { instancePlan = null; confirmingDeleteAgain = false }, enabled = !deletingInstance) {
                    Text(strings[UiText.DETAIL_CANCEL])
                }
            },
        )
    }
    if (confirmingDeleteAgain) {
        AlertDialog(
            onDismissRequest = { if (!deletingInstance) confirmingDeleteAgain = false },
            title = { Text(strings[UiText.INSTANCE_DELETE_AGAIN_TITLE]) },
            text = { Text(strings[UiText.INSTANCE_DELETE_ALL]) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingDeleteAgain = false
                        confirmDeleteInstance()
                    },
                    enabled = !deletingInstance,
                ) { Text(if (deletingInstance) strings[UiText.DETAIL_DELETING] else strings[UiText.DETAIL_DELETE]) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDeleteAgain = false }, enabled = !deletingInstance) {
                    Text(strings[UiText.DETAIL_CANCEL])
                }
            },
        )
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
        ) {
            TextButton(onClick = onBack) { Text(strings[UiText.DETAIL_BACK_TO_LAUNCH]) }
            Column(Modifier.weight(1f)) {
                Text(
                    instance.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    strings.gameLine(instance.gameVersion, instance.loaderVersion),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // 锁就摆在标题右边：用户在这里点保存被挡下来时，视线本来就落在这附近，
            // 提示语说「点右上角的锁」才找得到东西。
            if (locked) {
                Text(
                    strings[UiText.DETAIL_LOCKED_BADGE],
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            LockMark(
                locked = locked,
                enabled = backend != null && !saving && !togglingLock,
                onClick = { toggleLock() },
            )
        }

        val d = details
        if (loading || d == null) {
            Card {
                Text(strings[UiText.DETAIL_LOADING], Modifier.padding(Space.LG), style = MaterialTheme.typography.bodyMedium)
            }
            return@Column
        }

        Row(Modifier.weight(1f).fillMaxWidth()) {
            SetupNav(current = section, enabled = !saving, sections = sections) { picked ->
                section = picked
                // 存档与导出原本就是整页子页（返回键回列表），这里保持那个形状：
                // 它们要做的事太多，塞进右栏的一列里会挤成一小条。
                if (picked == SETUP_SAVES) browsingSaves = true
                if (picked == SETUP_EXPORT) exporting = true
            }
            Column(
                Modifier.weight(1f).fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(start = Space.LG),
                verticalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                when (section) {
                    SETUP_MODS -> {
                        // 模组维护整块搬进了 InstalledModsSection：启停、删除、检查更新、多选更新、
                        // 查冲突、搬隔离前的旧模组都在那儿。这一页只提供落点（实例）和「去下载」的出口。
                        InstalledModsSection(
                            instance = instance,
                            onOpenDownload = { onOpenDownload(DOWNLOAD_TAB_MODS) },
                            historyFile = backend?.configFiles?.modUpdates,
                        )
                    }
                    SETUP_PACKS -> {
                        DetailCard(strings[UiText.DETAIL_SECTION_PACKS], uiMode = uiMode) {
                            DetailLine(strings[UiText.DETAIL_RESOURCEPACK_DIR], d.gameDir.child("resourcepacks").text)
                            DetailLine(
                                strings[UiText.DETAIL_RESOURCEPACKS_INSTALLED],
                                strings.installedCount(
                                    (packScan?.packs?.size ?: 0) + (packScan?.disabled?.size ?: 0),
                                ),
                            )
                            DetailLine(strings[UiText.DETAIL_SHADER_DIR], d.gameDir.child("shaderpacks").text)
                            DetailLine(
                                strings[UiText.DETAIL_SHADERS_INSTALLED],
                                strings.installedCount(
                                    (shaderScan?.packs?.size ?: 0) + (shaderScan?.disabled?.size ?: 0),
                                ),
                            )
                            Text(
                                strings[UiText.DETAIL_PACKS_HINT],
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                                OutlinedButton(onClick = {
                                    notice = shellNotice(
                                        openFolder(backend?.systemShell, d.gameDir.child("resourcepacks"), strings),
                                        strings[UiText.DETAIL_PACK_DIR_OPENED],
                                        strings,
                                    )
                                }) { Text(strings[UiText.DETAIL_OPEN_PACK_DIR]) }
                                OutlinedButton(onClick = {
                                    notice = shellNotice(
                                        openFolder(backend?.systemShell, d.gameDir.child("shaderpacks"), strings),
                                        strings[UiText.DETAIL_SHADER_DIR_OPENED],
                                        strings,
                                    )
                                }) { Text(strings[UiText.DETAIL_OPEN_SHADER_DIR]) }
                                OutlinedButton(onClick = { onOpenDownload(DOWNLOAD_TAB_SHADERS) }) {
                                    Text(strings[UiText.DETAIL_GO_DOWNLOAD_SHADERS])
                                }
                            }
                            PackContentSection(
                                title = strings[UiText.DETAIL_RESOURCEPACKS],
                                scan = packScan,
                                kind = PackKind.RESOURCE_PACK,
                                enabled = !saving,
                                onToggle = { entry, want -> togglePack(PackKind.RESOURCE_PACK, entry, want) },
                                onDelete = { entry -> pendingDelete = KIND_RESOURCE_PACK to entry.fileName },
                            )
                            PackContentSection(
                                title = strings[UiText.DETAIL_SHADERS],
                                scan = shaderScan,
                                kind = PackKind.SHADER,
                                enabled = !saving,
                                onToggle = { entry, want -> togglePack(PackKind.SHADER, entry, want) },
                                onDelete = { entry -> pendingDelete = KIND_SHADER to entry.fileName },
                            )
                        }
                    }
                    SETUP_LAUNCH -> {
                        DetailCard(strings[UiText.DETAIL_MEMORY_TITLE], uiMode = uiMode) {
                            // 2026-12-26 回执 BF-13：显式给「跟随默认（全局）」开关；开着时滑条只看不拖，
                            // 显示与进 -Xmx 的都是设置里的默认内存（不再只能看 2G 的老默认）。
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Space.MD),
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                                    Text(
                                        strings[UiText.DETAIL_MEMORY_FOLLOW],
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Text(
                                        strings.memorySliderLabel(defaultMemoryMb, memoryPresetLabel(defaultMemoryMb)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = memoryFollowsDefault,
                                    onCheckedChange = { follow ->
                                        memoryFollowsDefault = follow
                                        // 开：滑条立刻显示默认值；关：保留此刻的数（不弹回老值）。
                                        if (follow) memoryMb = defaultMemoryMb
                                    },
                                    enabled = !saving,
                                )
                            }
                            MemorySlider(
                                valueMb = memoryMb,
                                onChange = { memoryMb = it },
                                enabled = !saving && !memoryFollowsDefault,
                            )
                            Text(
                                strings[UiText.DETAIL_MEMORY_HINT],
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = jvmArgsText,
                                onValueChange = { jvmArgsText = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(strings[UiText.DETAIL_JVM_ARGS_LABEL]) },
                                minLines = 3,
                            )
                            Text(
                                strings[UiText.DETAIL_JVM_ARGS_HINT],
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = gameArgsText,
                                onValueChange = { gameArgsText = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(strings[UiText.DETAIL_GAME_ARGS_LABEL]) },
                                minLines = 3,
                            )
                            Text(
                                strings[UiText.DETAIL_GAME_ARGS_HINT],
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
                        JavaCard(
                            required = d.requiredJavaMajor ?: GameJavaRules.requiredMajor(instance.gameVersion),
                            javaPath = javaPath,
                            onJavaPathChange = { javaPath = it },
                            runtimes = runtimes,
                            uiMode = uiMode,
                        )
                    }
                    SETUP_ADV -> {
                        DetailCard(strings[UiText.DETAIL_ISOLATION], uiMode = uiMode) {
                            IsolationBody(
                                isolated = isolated,
                                onIsolatedChange = { isolated = it },
                                followsDefault = isolatedFollowsDefault,
                                onFollowsDefaultChange = { follow ->
                                    // 取消跟随时把此刻的生效值固化下来：否则一关，上面那个开关
                                    // 会跳到实例里存的老值上，看着像自己弹了一下。
                                    if (!follow) isolated = if (isolatedFollowsDefault) defaultIsolation else isolated
                                    isolatedFollowsDefault = follow
                                },
                                defaultIsolation = defaultIsolation,
                                canToggleIsolation = canToggleIsolation,
                                saving = saving,
                                changed = isolated != instance.isolated ||
                                    isolatedFollowsDefault != instance.isolatedFollowsDefault,
                                gameRootPath = d.gameRoot.text,
                                pendingDirs = pendingDirs,
                                merging = merging,
                                onMerge = { mergeToRoot() },
                            )
                        }
                        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
                        DetailCard(strings[UiText.DETAIL_WHERE_TITLE]) {
                            DetailLine(strings[UiText.DETAIL_VERSION_DIR], d.versionDir.text)
                            DetailLine(strings[UiText.DETAIL_GAME_ROOT], d.gameRoot.text)
                            DetailLine(
                                strings[UiText.DETAIL_SAVES_MODS_AT],
                                d.gameDir.text + strings.sharedSuffix(d.isolated),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                                OutlinedButton(onClick = {
                                    notice = shellNotice(
                                        openFolder(backend?.systemShell, d.versionDir, strings),
                                        strings[UiText.DETAIL_INSTANCE_DIR_OPENED],
                                        strings,
                                    )
                                }) { Text(strings[UiText.DETAIL_OPEN_INSTANCE_DIR]) }
                                OutlinedButton(onClick = {
                                    notice = shellNotice(
                                        openFolder(backend?.systemShell, d.gameDir, strings),
                                        strings[UiText.DETAIL_SAVES_DIR_OPENED],
                                        strings,
                                    )
                                }) { Text(strings[UiText.DETAIL_OPEN_SAVES_DIR]) }
                            }
                        }
                        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
                        // 删实例放在「高级」最下面：它和「版本隔离」一样是对整个版本目录动手，
                        // 但不可逆，所以摆到最后一块，和上面那些开关拉开距离。
                        DetailCard(strings[UiText.DETAIL_DELETE_INSTANCE], uiMode = uiMode) {
                            Text(
                                strings.deleteInstanceNote(d.versionDir.text),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = { prepareDeleteInstance() },
                                enabled = !saving && !deletingInstance,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                ),
                            ) {
                                Text(
                                    if (deletingInstance) {
                                        strings[UiText.DETAIL_COUNTING_DIR]
                                    } else {
                                        strings[UiText.DETAIL_DELETE_INSTANCE]
                                    },
                                )
                            }
                            NoticeFade(notice) { shown ->
                                Text(
                                    shown,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                    else -> {
                        DetailCard(strings[UiText.DETAIL_WHERE_TITLE], uiMode = uiMode) {
                            DetailLine(strings[UiText.DETAIL_VERSION_DIR], d.versionDir.text)
                            DetailLine(strings[UiText.DETAIL_GAME_ROOT], d.gameRoot.text)
                            DetailLine(
                                strings[UiText.DETAIL_SAVES_MODS_AT],
                                d.gameDir.text + strings.sharedSuffix(d.isolated),
                            )
                            DetailLine(
                                strings[UiText.DETAIL_SHARED_DIR],
                                strings[UiText.DETAIL_SHARED_DIR_NOTE],
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(Space.MD),
                                verticalArrangement = Arrangement.spacedBy(Space.SM),
                            ) {
                                OutlinedButton(onClick = {
                                    notice = shellNotice(
                                        openFolder(backend?.systemShell, d.versionDir, strings),
                                        strings[UiText.DETAIL_INSTANCE_DIR_OPENED],
                                        strings,
                                    )
                                }) { Text(strings[UiText.DETAIL_OPEN_INSTANCE_DIR]) }
                                OutlinedButton(onClick = {
                                    notice = shellNotice(
                                        openFolder(backend?.systemShell, d.gameDir, strings),
                                        strings[UiText.DETAIL_SAVES_DIR_OPENED],
                                        strings,
                                    )
                                }) { Text(strings[UiText.DETAIL_OPEN_SAVES_DIR]) }
                                OutlinedButton(onClick = { browsingSaves = true }) {
                                    Text(strings[UiText.DETAIL_SAVES_AND_BACKUPS])
                                }
                                // 多人列表与存档并列：两者都是「这个版本的游戏数据」，用户找它们时
                                // 想的是同一件事，不该一个在总览、一个藏在别处。
                                OutlinedButton(onClick = { browsingServers = true }) {
                                    Text(strings[UiText.DETAIL_SERVERS])
                                }
                                // 截图与存档并列：都是「这个版本的游戏数据」，用户找它们时想的是同一件事。
                                OutlinedButton(onClick = { browsingScreenshots = true }) {
                                    Text(strings[UiText.DETAIL_SCREENSHOTS])
                                }
                                // 简洁模式左列没有「导出整合包」这一节，这个按钮就是那条路 ——
                                // 两档都得留着，否则导出在简洁模式里等于消失。
                                OutlinedButton(onClick = { exporting = true }) {
                                    Text(strings[UiText.DETAIL_SECTION_EXPORT])
                                }
                                // 备份与导出并列摆：用户分不清两者时，两句按钮名至少能点开看看。
                                OutlinedButton(onClick = { backupInstance() }, enabled = !saving) {
                                    Text(strings[UiText.DETAIL_BACKUP_INSTANCE])
                                }
                                // 「删除文件…」与实例卡上是同一个动作、同一个确认框
                                // （InstanceDeleter.inspect → 确认 → delete）。简洁模式左列没有
                                // 「高级」节，那张删除卡整个看不见 —— 总览这里必须有这条入口，
                                // 否则详情页在默认界面模式下等于没有删除按钮（2027-01 走查反馈）。
                                OutlinedButton(
                                    onClick = { prepareDeleteInstance() },
                                    enabled = !saving && !deletingInstance,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error,
                                    ),
                                ) { Text(strings[UiText.INSTANCE_CARD_DELETE]) }
                            }
                        }
                        // 认出来却装不了的加载器（现在只有 LiteLoader）单独一张卡。
                        // 放在「这个实例在哪」之后、即将有的备注之前：先定位、再解释它是什么，
                        // 最后才是用户自己写的那句话。能正常安装的加载器这里什么都不画。
                        LoaderSupport.noteOf(d.instance.loader, strings)?.let { note ->
                            if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
                            DetailCard(note.title, uiMode = uiMode) {
                                Text(
                                    note.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(note.advice, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        // 备注卡放总览第一块之后：「这个实例在哪」是定位，「这个实例是什么」
                        // 是用户自己写的那句话 —— 过半年回来看，后者比路径有用得多。
                        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
                        DetailCard(strings[UiText.DETAIL_NOTE_TITLE], uiMode = uiMode) {
                            Text(
                                strings.noteHint(MAX_NOTE_LENGTH),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = noteText,
                                onValueChange = { if (it.length <= MAX_NOTE_LENGTH * 2) noteText = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(strings[UiText.DETAIL_NOTE_INPUT_LABEL]) },
                                minLines = 3,
                                enabled = !savingNote,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                                OutlinedButton(onClick = { saveNote() }, enabled = !savingNote) {
                                    Text(
                                        if (savingNote) {
                                            strings[UiText.DETAIL_SAVING]
                                        } else {
                                            strings[UiText.DETAIL_SAVE_NOTE]
                                        },
                                    )
                                }
                                // 输入框里是草稿、盘上是原文：改到一半不想改了，这里能退回去。
                                if (noteText != instance.note) {
                                    OutlinedButton(
                                        onClick = { noteText = instance.note },
                                        enabled = !savingNote,
                                    ) { Text(strings[UiText.DETAIL_REVERT]) }
                                }
                            }
                            if (normalizeNote(noteText) != noteText) {
                                Text(
                                    strings.noteTrimHint(MAX_NOTE_LENGTH),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        DetailCard(strings[UiText.DETAIL_VERSION_FILES], uiMode = uiMode) {
                            DetailLine(
                                strings[UiText.DETAIL_VERSION_JSON],
                                if (d.versionJsonExists) {
                                    strings[UiText.DETAIL_PRESENT]
                                } else {
                                    strings[UiText.DETAIL_VERSION_JSON_MISSING]
                                },
                            )
                            DetailLine(
                                "client jar",
                                if (d.clientJarExists) {
                                    strings.clientJarPresent(formatBytes(d.clientJarBytes))
                                } else {
                                    strings[UiText.DETAIL_CLIENT_JAR_MISSING]
                                },
                            )
                            if (d.mainClass.isNotBlank()) DetailLine("mainClass", d.mainClass)
                            d.inheritsFrom?.let { DetailLine(strings[UiText.DETAIL_INHERITS_FROM], it) }
                            DetailLine(strings[UiText.DETAIL_LIBRARY_COUNT], strings.libraryCount(d.libraryCount))
                            DetailLine(
                                strings[UiText.DETAIL_REQUIRED_JAVA],
                                strings.requiredJavaLine(
                                    d.requiredJavaMajor,
                                    d.javaComponent,
                                    GameJavaRules.requiredMajor(instance.gameVersion),
                                ),
                            )
                        }
                        // 「版本文件」只说有没有 json 与 client jar；真正启动不了往往是某个库或
                        // assets 里的一个文件坏了，这一块才查得出来。放在「占了多少地方」之前：
                        // 先看能不能跑，再看占多大。
                        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
                        DetailCard(strings[UiText.DETAIL_INTEGRITY_TITLE], uiMode = uiMode) {
                            Text(
                                strings[UiText.DETAIL_INTEGRITY_HINT],
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (integrity == null && !integrityChecking) {
                                Row(horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                                    OutlinedButton(
                                        onClick = { checkIntegrity(verifyHashes = true) },
                                        enabled = !repairing,
                                    ) { Text(strings[UiText.DETAIL_CHECK_SHA1]) }
                                    OutlinedButton(
                                        onClick = { checkIntegrity(verifyHashes = false) },
                                        enabled = !repairing,
                                    ) { Text(strings[UiText.DETAIL_CHECK_FAST]) }
                                }
                            }
                            if (integrityChecking) {
                                val (done, total) = integrityProgress
                                Text(
                                    strings.integrityChecking(done, total),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            integrity?.let { report ->
                                DetailLine(
                                    strings[UiText.DETAIL_MANIFEST_ENTRIES],
                                    strings.installedCount(report.totalFiles),
                                )
                                DetailLine(strings[UiText.DETAIL_VERDICT], report.summary(strings))
                                if (!report.healthy) {
                                    DetailLine(
                                        strings[UiText.DETAIL_MISSING_FILES],
                                        strings.installedCount(report.missing.size),
                                    )
                                    DetailLine(
                                        strings[UiText.DETAIL_BROKEN_FILES],
                                        strings.installedCount(report.broken.size),
                                    )
                                    if (report.missingBytes > 0L) {
                                        DetailLine(
                                            strings[UiText.DETAIL_TO_REPAIR],
                                            formatBytes(report.missingBytes),
                                        )
                                    }
                                    // 只列前几个：几百条的时候全列出来会把页面撑爆，
                                    // 而用户真正要的是「点补齐」。
                                    report.problems.take(5).forEach { file ->
                                        DetailLine(
                                            if (file.state == IntegrityState.MISSING) {
                                                strings[UiText.DETAIL_STATE_MISSING]
                                            } else {
                                                strings[UiText.DETAIL_STATE_BROKEN]
                                            },
                                            file.target.text,
                                        )
                                    }
                                    if (report.problems.size > 5) {
                                        Text(
                                            strings.moreProblems(report.problems.size - 5),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (!report.hashesChecked) {
                                    Text(
                                        strings[UiText.DETAIL_SIZE_ONLY_WARNING],
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                report.warnings.forEach {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                                    if (!report.healthy) {
                                        Button(
                                            onClick = { repairIntegrity() },
                                            enabled = !repairing && !integrityChecking,
                                        ) {
                                            Text(
                                                if (repairing) {
                                                    strings[UiText.DETAIL_REPAIRING]
                                                } else {
                                                    strings.repairButton(report.problemFiles)
                                                },
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            integrity = null
                                            repairText = ""
                                        },
                                        enabled = !repairing && !integrityChecking,
                                    ) { Text(strings[UiText.DETAIL_CLEAR_RESULT]) }
                                }
                                if (repairText.isNotBlank()) {
                                    Text(
                                        repairText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        DetailCard(strings[UiText.DETAIL_DISK_USAGE_TITLE], uiMode = uiMode) {
                            d.dirs.forEach { DirLine(it) }
                            Text(
                                strings.diskTotal(formatBytes(d.totalBytes)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (d.warnings.isNotEmpty()) {
                            if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
                            DetailCard(strings[UiText.DETAIL_ATTENTION], uiMode = uiMode) {
                                d.warnings.forEach {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                if (section == SETUP_LAUNCH || section == SETUP_ADV) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Space.MD),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(onClick = { save() }, enabled = !saving) {
                            Text(if (saving) strings[UiText.DETAIL_SAVING] else strings[UiText.DETAIL_SAVE])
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
        }
    }
}

@Composable
private fun SetupNav(
    current: String,
    enabled: Boolean,
    sections: List<Pair<String, String>>,
    onPick: (String) -> Unit,
) {
    Column(Modifier.width(176.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
        sections.forEach { (id, label) ->
            val selected = id == current
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.13f) else Color.Transparent)
                    .clickable(enabled = enabled) { onPick(id) }
                    .padding(horizontal = Space.MD, vertical = Space.SM),
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/** 一个资源包 / 光影列表。空的就明说，别留一段空白让人以为没扫。 */
@Composable
private fun PackContentSection(
    title: String,
    scan: PackScanResult?,
    kind: PackKind,
    enabled: Boolean,
    onToggle: (PackEntry, Boolean) -> Unit,
    onDelete: (PackEntry) -> Unit,
) {
    val strings = LocalUiStrings.current
    val all = scan?.let { it.packs + it.disabled }.orEmpty()
    Text(
        strings.packListHeader(title, all.size),
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = Space.XS),
    )
    if (all.isEmpty()) {
        Text(
            strings.packEmptyHint(title, kind.dirName),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
        all.forEach { entry ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = enabled) { onToggle(entry, !entry.enabled) },
                colors = CardDefaults.cardColors(
                    containerColor = if (entry.enabled) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    },
                ),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Space.MD, vertical = Space.SM),
                    horizontalArrangement = Arrangement.spacedBy(Space.MD),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val metaLine = strings.packMetaLine(formatBytes(entry.sizeBytes), entry.packFormat, entry.enabled)
                    HoverTip(
                        text = entry.title + "\n" + metaLine,
                        modifier = Modifier.weight(1f),
                    ) {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                        Text(
                            entry.title,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            metaLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        entry.problem?.let {
                            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    }
                    TextButton(onClick = { onDelete(entry) }, enabled = enabled) {
                        Text(strings[UiText.DETAIL_DELETE], style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
    scan?.warnings?.forEach {
        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun JavaCard(
    required: Int,
    javaPath: String,
    onJavaPathChange: (String) -> Unit,
    runtimes: List<JavaRuntime>,
    /** 两档渲染差异（docs/94 R6）：完整档卡片承载、简洁档单层。默认完整档，未传即保持旧渲染。 */
    uiMode: UiMode = UiMode.FULL,
) {
    // 推荐结论与启动页共用一份判断（[JavaRecommender]），否则同一台机器上两个页面会各说一套。
    val recommendation = JavaRecommender.recommend(required, runtimes)
    val strings = LocalUiStrings.current
    DetailCard("Java", uiMode = uiMode) {
        DetailLine(strings[UiText.DETAIL_JAVA_CURRENT], javaPath.ifBlank { strings[UiText.DETAIL_JAVA_AUTO] })
        DetailLine(strings[UiText.DETAIL_JAVA_RECOMMENDED], JavaRecommender.describe(recommendation, strings))
        OutlinedTextField(
            value = javaPath,
            onValueChange = onJavaPathChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(strings[UiText.DETAIL_JAVA_PATH_LABEL]) },
            singleLine = true,
        )
        if (runtimes.isEmpty()) {
            Text(
                strings[UiText.DETAIL_JAVA_NONE_FOUND],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                strings.runtimesFound(runtimes.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                runtimes.sortedBy { it.majorVersion }.forEach { runtime ->
                    val exact = runtime.majorVersion == required
                    val label = strings.javaRuntimeButton(
                        runtime.majorVersion,
                        runtime.vendor?.takeIf { it.isNotBlank() },
                        exact,
                        runtime.path,
                    )
                    HoverTip(text = label) {
                    OutlinedButton(onClick = { onJavaPathChange(runtime.path) }, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    }
                }
            }
            if (runtimes.findExactMajor(required) == null) {
                Text(
                    // 上面那条「推荐」已经说了本机有没有；这里只补一句最容易被误解的事：
                    // 为什么不拿更高的那份顶上。
                    strings.noExactJava(required),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun IsolationBody(
    isolated: Boolean,
    onIsolatedChange: (Boolean) -> Unit,
    followsDefault: Boolean,
    onFollowsDefaultChange: (Boolean) -> Unit,
    defaultIsolation: Boolean,
    canToggleIsolation: Boolean,
    saving: Boolean,
    changed: Boolean,
    gameRootPath: String,
    pendingDirs: List<String>,
    merging: Boolean,
    onMerge: () -> Unit,
) {
    // 这一页显示的是「生效值」：跟随默认时看全局那一个，否则看实例自己存的。
    val effective = if (followsDefault) defaultIsolation else isolated
    val strings = LocalUiStrings.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Column(Modifier.fillMaxWidth(0.78f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
            Text(
                strings.isolationStateLine(effective),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                if (canToggleIsolation) {
                    if (effective) {
                        strings[UiText.DETAIL_ISOLATION_ON_HINT]
                    } else {
                        strings.isolationSharedNote(gameRootPath)
                    }
                } else {
                    strings[UiText.DETAIL_ISOLATION_NO_TOGGLE]
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = effective,
            onCheckedChange = onIsolatedChange,
            enabled = canToggleIsolation && !saving && !followsDefault,
        )
    }
    // 全局默认开关（设置 → 启动设置 → 新建实例默认隔离）。这一页只给「跟随」，
    // 真正的默认值在那儿改 —— 一个开关改所有新实例，摆在这一页会让人以为只改当前这个。
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Column(Modifier.fillMaxWidth(0.78f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
            Text(strings[UiText.DETAIL_ISOLATION_FOLLOW], style = MaterialTheme.typography.bodyMedium)
            Text(
                strings.followDefaultLine(defaultIsolation),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = followsDefault,
            onCheckedChange = onFollowsDefaultChange,
            enabled = canToggleIsolation && !saving,
        )
    }
    if (changed) {
        Text(
            strings[UiText.DETAIL_AFTER_SAVE],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    if (!effective && pendingDirs.isNotEmpty()) {
        Text(
            strings.pendingDirsLine(pendingDirs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(onClick = onMerge, enabled = !merging && !saving) {
                Text(if (merging) strings[UiText.DETAIL_MERGING] else strings[UiText.DETAIL_MERGE_TO_ROOT])
            }
            Text(
                strings[UiText.DETAIL_MERGE_NOTE],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
@Composable
private fun DetailCard(title: String, uiMode: UiMode = UiMode.FULL, content: @Composable () -> Unit) {
    if (uiMode == UiMode.SIMPLE) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    } else {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.fillMaxWidth().padding(Space.LG), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                content()
            }
        }
    }
}

/** 简洁档的分区界线：完整档靠卡片底色分界，不画线（与联机页同款，本文件 private 复制）。 */
@Composable
private fun SimpleSectionDivider() {
    Box(
        Modifier.fillMaxWidth().height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(96.dp),
        )
        Text(value, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun DirLine(usage: DirUsage) {
    val strings = LocalUiStrings.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
        Text(
            usage.label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(96.dp),
        )
        Text(
            strings.dirUsageLine(usage.exists, usage.fileCount, formatBytes(usage.bytes)),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
