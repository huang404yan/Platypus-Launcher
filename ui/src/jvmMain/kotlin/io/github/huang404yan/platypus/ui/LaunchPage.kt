package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.contract.system.SystemShell
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.auth.AccountBootstrap
import io.github.huang404yan.platypus.core.engine.auth.AccountFailure
import io.github.huang404yan.platypus.core.engine.auth.OfflineProfile
import io.github.huang404yan.platypus.core.engine.auth.StoredAccount
import io.github.huang404yan.platypus.core.engine.auth.YggdrasilClient
import io.github.huang404yan.platypus.core.engine.install.InstanceRepair
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.instance.MemoryDefaults
import io.github.huang404yan.platypus.core.engine.instance.InstanceScanner
import io.github.huang404yan.platypus.core.engine.instance.ScanResult
import io.github.huang404yan.platypus.core.engine.instance.instanceDirectoryKey
import io.github.huang404yan.platypus.core.engine.instance.instanceKey
import io.github.huang404yan.platypus.core.engine.instance.loadRegisteredInstances
import io.github.huang404yan.platypus.core.engine.instance.mergeInstances
import io.github.huang404yan.platypus.core.engine.instance.pruneMissing
import io.github.huang404yan.platypus.core.engine.launch.CrashReport
import io.github.huang404yan.platypus.core.engine.launch.CrashReports
import io.github.huang404yan.platypus.core.engine.launch.GameHandle
import io.github.huang404yan.platypus.core.engine.launch.LaunchArguments
import io.github.huang404yan.platypus.core.engine.launch.LaunchDiagnosis
import io.github.huang404yan.platypus.core.engine.launch.LaunchRecord
import io.github.huang404yan.platypus.core.engine.launch.evaluateLaunchBaseline
import io.github.huang404yan.platypus.core.engine.launch.LogFilter
import io.github.huang404yan.platypus.core.engine.launch.LaunchEvent
import io.github.huang404yan.platypus.core.engine.launch.LaunchRequest
import io.github.huang404yan.platypus.core.engine.news.NewsTranslator
import io.github.huang404yan.platypus.core.engine.launch.RunningGames
import io.github.huang404yan.platypus.core.engine.loader.LoaderSupport
import io.github.huang404yan.platypus.core.engine.mods.ModCompatibility
import io.github.huang404yan.platypus.core.engine.mods.ModCompatibilityIssue
import io.github.huang404yan.platypus.core.engine.mods.ModCompatibilityIssueKind
import io.github.huang404yan.platypus.core.engine.mods.ModDependencyEnable
import io.github.huang404yan.platypus.core.engine.mods.ModFileOps
import io.github.huang404yan.platypus.core.engine.mods.ModQuickFix
import io.github.huang404yan.platypus.core.engine.mods.ModScanner
import io.github.huang404yan.platypus.core.engine.mods.DependencyUpgradeOffer
import io.github.huang404yan.platypus.core.engine.mods.DependencyUpgradeResult
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.auth.DeviceCodeGrant
import io.github.huang404yan.platypus.core.engine.auth.MicrosoftAccountAuth
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import kotlinx.coroutines.Job
import io.github.huang404yan.platypus.core.engine.runtime.GameJavaRules
import io.github.huang404yan.platypus.core.engine.runtime.JavaRecommender
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.runtime.findExactMajor
import io.github.huang404yan.platypus.core.engine.saves.AutoBackupPolicy
import io.github.huang404yan.platypus.core.engine.saves.SavesAutoBackup
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import io.github.huang404yan.platypus.core.engine.settings.normalizeOfflineUsername
import io.github.huang404yan.platypus.core.engine.version.parseVersionJson
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.engine.i18n.UiText

/**
 * 启动页：选实例 → 选 Java → 起进程 → 看日志。内存不在这里调（在「设置 → 启动设置」里定默认值），
 * 这一页只在启动前把生效值对齐到实例上，具体见 [resolveLaunchInstance]。
 *
 * 实例来自两处：本地登记（[io.github.huang404yan.platypus.core.engine.instance.InstanceRepository]）
 * 与目录扫描（[InstanceScanner]），前者优先、后者补充，互不覆盖。
 *
 * 线程模型：GameRuntime 的 onEvent 来自 IO 线程，这里直接写 Compose 快照状态
 * （快照状态本身线程安全），读日志的循环留在后端，界面不做轮询。
 */
internal const val IDENTITY_MS = "ms"
internal const val IDENTITY_OFFLINE = "offline"
internal const val IDENTITY_AUTH = "auth"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LaunchPage(
    backend: LauncherBackend?,
    initialGameRoot: String?,
    /** 从实例页点「去启动」时带过来的实例键；只有它能对上时才会改变默认选中项。 */
    focusKey: String? = null,
    onFocusConsumed: () -> Unit = {},
    /** 从实例页点了启动的一次性请求：定位并启动后立即消费，不能粘住覆盖用户后来的选择。 */
    launchRequestKey: String? = null,
    onLaunchRequestHandled: () -> Unit = {},
    /** 「直接调用」带来的游戏根目录：一次性切过去，不写全局设置；用后立即消费清空。 */
    directLaunchRoot: String? = null,
    onDirectRootConsumed: () -> Unit = {},
    onInstanceSelected: (String) -> Unit = {},
    /** 从联机页点「直接进」时带过来的服务器地址；非空就启动后直达那个世界。 */
    quickPlayServer: String = "",
    /**
     * 从存档页点「启动进这个世界」带过来的存档目录名。
     *
     * 与 [quickPlayServer] 同时有值时以这一项为准（见 [LaunchPlanner.plan]）：
     * 用户是看着某个世界点的启动，那才是他要的东西。
     */
    quickPlayWorld: String = "",
    onQuickPlayConsumed: () -> Unit = {},
    onQuickPlayWorldConsumed: () -> Unit = {},
    quickTargetInput: String = "",
    onQuickTargetInputChange: (String) -> Unit = {},
    quickWorldInput: String = "",
    onQuickWorldInputChange: (String) -> Unit = {},
    /**
     * 打开「版本选择」副页面（照 PCL 的 PageLaunchLeft 里那个「版本选择」按钮）。
     *
     * 实例列表已经不在这一页上了 —— 它挪去了 App 层的副页面，因为「这一版怎么启动」
     * 和「我盘上有哪些版本」是两件事，挤在同一栏里谁都不够用。
     */
    onOpenSelect: () -> Unit = {},
    /** 打开「版本设置」副页面：对当前选中的实例做精细设置。 */
    onOpenSetup: (Instance) -> Unit = {},
    /** 身份三格底下的「管理账号 →」，直接落到「设置 → 账号」。 */
    onOpenAccountPage: () -> Unit = {},
    /**
     * 副页面（版本选择 / 版本设置）关掉后加一，这一页据此重扫。
     *
     * 为什么需要：版本选择页里「登记」或「新建」只写进 instances.json，启动页手里那份
     * registered 是打开副页面之前的快照。没有这个信号，登记完回到主页看不到新版本 ——
     * 用户 2026-11-16 报的那条 bug 就是这个。
     */
    refreshTick: Int = 0,
    /** 设置账号页写身份后加一，让常驻的启动页重读账号名单。 */
    identityTick: Int = 0,
    /** App 层持有的外置登录草稿；与设置账号页共用同一份输入和进度。 */
    externalLogin: ExternalLoginState? = null,
    /**
     * 「这轮运行里哪些版本还在跑」。
     *
     * 由 App 层持有并传进来，不在这一页里 new：切页会把这一页整个销毁，
     * 记在这儿的话，用户去下载页装个模组再回来，游戏还在跑、界面却说没在跑，
     * 于是又点一次启动 —— 盘上多一个 java 进程，两份进程抢同一份存档。
     */
    runningGames: RunningGames = remember { RunningGames() },
    /**
     * [runningGames] 每次增减都会加一，用来触发重组。
     *
     * 那张表是普通对象不是 Compose 快照状态：它要能在非 Compose 的回调（进程退出）
     * 里安全地改，同时又不该让 ui 模块去依赖 state 之外的线程模型。用一个计数器当信号源
     * 是这类「外部可变的共享事实」最省事也最不容易错的做法。
     */
    runningTick: Int = 0,
    /**
     * 这一页把身份换掉了。
     *
     * 顶栏那粒「当前用谁」由 App 层持有，它看不见这一页里的 [pickIdentity]；
     * 换完喊一声，App 那边重读一次设置与账号名单。切换本身仍只在这一处发生。
     */
    onIdentityChanged: () -> Unit = {},
    /** 主页新闻卡片：是否显示、是否收起（H20）、是否翻译（H15）。 */
    showNews: Boolean = true,
    newsCollapsed: Boolean = false,
    onNewsCollapsedChange: (Boolean) -> Unit = {},
    translateNews: Boolean = false,
    translateTargetLanguage: String? = null,
    newsTranslator: NewsTranslator? = null,
) {
    val strings = LocalUiStrings.current
    if (backend == null) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(
                strings[UiText.PAGE_LAUNCH],
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                strings[UiText.LAUNCH_ERR_NO_BACKEND],
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        return
    }

    val scope = rememberCoroutineScope()
    val ext = externalLogin ?: remember { ExternalLoginState() }
    val downloadPrefs = LocalDownloadPreferences.current

    var rootText by remember { mutableStateOf(initialGameRoot ?: defaultGameRoot()) }
    // 最近一次从设置里读到的全局目录：直调临时切了目录时，提示行拿它比对（见 LAUNCH_DIRECT_ROOT_NOTE）。
    var settingsRoot by remember { mutableStateOf("") }
    var scanned by remember { mutableStateOf<ScanResult?>(null) }
    var registered by remember { mutableStateOf<List<Instance>>(emptyList()) }
    var selected by remember { mutableStateOf<Instance?>(null) }

    var javaPhase by remember { mutableStateOf<JavaPhase>(JavaPhase.Idle) }
    var selectedJava by remember { mutableStateOf<JavaRuntime?>(null) }

    // 启动页不设内存了（2026-11-16 用户定）：给多少内存在「设置 → 启动设置 → 默认内存」里一次定好，
    // 实例跟着那个默认值走（见 Instance.effectiveMemoryMb）；要给某一版单独设，就在卡片底部的
    // 「版本设置」里改 —— 那里和设置页写的是同一份数据，不会出现两处数不一样。
    //
    // 但启动这一下仍要把生效值写回实例：-Xmx 只认实例上的 memoryMb（LaunchArguments 就是这么拼的）。
    // 少了这一步，「上次把这版设成 8192、后来在设置里把默认值改成 4096」会继续给 8192。
    // 所以下面 resolveLaunchInstance() 在点启动时对齐一次，其余时候启动页不碰内存。
    var defaultMemoryMb by remember { mutableStateOf(Instance.DEFAULT_MEMORY_MB) }

    // 上次启动过的实例（设置里的 lastInstanceKey）。扫完目录后用它兜底选中 ——
    // 不记这个的话，每次开程序都停在按名字排第一的那个版本上。
    var lastInstanceKey by remember { mutableStateOf("") }

    // 进游戏用哪个语言（设置 → 启动设置 → 游戏语言）。空串 = 不插手 options.txt。
    var gameLanguage by remember { mutableStateOf("") }

    var username by remember { mutableStateOf("Dev") }
    // 上次从设置文件里读到的名字；启动时只有在用户改过名的情况下才回写，避免每次启动都写盘
    var savedUsername by remember { mutableStateOf("") }
    var offlineUuid by remember { mutableStateOf("") }
    var savedOfflineUuid by remember { mutableStateOf("") }
    var offlineUuidCustom by remember { mutableStateOf(false) }
    // 设置里选中的账号；null = 离线模式。令牌不在这里，只有 UUID 与名字。
    var activeAccount by remember { mutableStateOf<StoredAccount?>(null) }
    // 账号文件里的全部身份。启动页要能换身份，就得人手一份名单 ——
    // 只有一个 activeAccount 的话，用户还得跑去「设置 → 账号」才知道自己有几个号。
    var accountList by remember { mutableStateOf<List<StoredAccount>>(emptyList()) }
    // 身份三格当前在哪一格（正版 / 离线 / 第三方）。与 activeAccount 分开：
    // 切格子是「我要看这一类身份」，选行是「就用这个号」，两件事。
    // 初始格在读完设置后按当前身份定（见 LaunchedEffect(Unit)）。
    var identityTab by remember { mutableStateOf(IDENTITY_MS) }
    // 主区的「游戏目录与 Java」默认收起。
    var showAdvanced by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf<LaunchPhase>(LaunchPhase.Idle) }
    var repairPrompt by remember { mutableStateOf(false) }
    var repairingInstance by remember { mutableStateOf(false) }
    var repairNotice by remember { mutableStateOf("") }
    var repairNoticeError by remember { mutableStateOf(false) }
    LaunchedEffect(phase) {
        if (phase is LaunchPhase.Failed) {
            repairNotice = ""
            repairNoticeError = false
            repairPrompt = true
        }
    }
    /** 实例卡上点了启动：等 Java 推荐结果就绪后再真正拉起，不能拿空 Java 直接失败。 */
    var pendingAutoLaunchKey by remember { mutableStateOf<String?>(null) }
    var stageText by remember { mutableStateOf("") }
    // 启动阶段的假进度（准备版本文件 0.05 → 解压原生库 0.15 → 起进程 0.2）。
    // 浮层上的进度条就吃这个数：它不是真实百分比，但能让「点了之后有没有动静」有个可见的回答。
    var stageFraction by remember { mutableStateOf(0f) }
    // 浮层上点了「取消启动」。这里只记一个意愿，不直接砍协程：
    // DesktopGameRuntime.launch 在 withContext 里同步起进程，中途取消会让 withContext 抛异常、
    // 已经起来的 java 进程再也拿不到句柄，只能等用户自己去任务管理器结束它。
    // 所以改成「先记下来，等 launch 返回句柄时立刻 stop()」。
    var launchCancelRequested by remember { mutableStateOf(false) }
    var checkingModsBeforeLaunch by remember { mutableStateOf(false) }
    var pendingLaunchInstance by remember { mutableStateOf<Instance?>(null) }
    var pendingLaunchJava by remember { mutableStateOf<JavaRuntime?>(null) }
    var pendingLaunchIssues by remember { mutableStateOf<List<ModCompatibilityIssue>>(emptyList()) }
    var fixingMissingDeps by remember { mutableStateOf(false) }
    // 结束游戏要二次确认（用户 2027-01-01 走查批注）；记下要停哪个实例的 key。
    var stopAsk by remember { mutableStateOf(false) }
    var stopAskKey by remember { mutableStateOf<String?>(null) }
    var missingFixStatus by remember { mutableStateOf("") }
    var missingFixFailed by remember { mutableStateOf(false) }
    // 升级前置没有范围内版本时拿到的可用清单与版本页；与 [missingFixStatus] 一起清空。
    var missingUpgradeOffer by remember { mutableStateOf<DependencyUpgradeOffer?>(null) }
    var missingUpgradeNotice by remember { mutableStateOf("") }
    // 缺前置那条里「其实装着只是被停用了」的项（dependencyId → 启用哪个文件）。
    // 算它要扫 mods 目录，放 IO 线程；弹窗里按它决定那颗按钮是「启用它」还是「补装前置」。
    var missingEnableOptions by remember { mutableStateOf<Map<String, ModDependencyEnable>>(emptyMap()) }

    val logs = remember { mutableStateListOf<String>() }
    val buffer = remember { LogBuffer() }
    var handle by remember { mutableStateOf<GameHandle?>(null) }
    /**
     * 这一页的日志 / 阶段条现在归属哪一个实例。
     *
     * 同一页先后可以起好几个实例（见 RunningGames），但界面只有一份日志区：
     * 不区分归属的话，A 的日志和 B 的日志会混在同一列里，读起来是一份谁都不是的东西。
     * 所以只有「当前归属」那一个的事件才写界面状态，其余的只更新 RunningGames。
     */
    var logOwnerKey by remember { mutableStateOf("") }
    var menuReached by remember { mutableStateOf(false) }
    // 日志区按钮的一次性反馈（复制/导出成功或失败），不做气泡通知，一行字够了
    var notice by remember { mutableStateOf("") }
    // 日志的过滤条件。跟着这一页走、不落盘：它是「这次我要看什么」，不是一项偏好。
    var logQuery by remember { mutableStateOf(LogFilter.Query()) }
    // 本次启动的开始时刻：退出后只认比它新的 crash-report，
    // 否则实例上一次崩过的话，这次正常退出也会把旧报告当成新的挂出来。
    var startedAt by remember { mutableStateOf(0L) }
    // 退出后自动备份的结果，一行字贴在状态行下面；没有备份（关着 / 没到间隔 / 没事可做）就留空
    var autoBackupNotice by remember { mutableStateOf("") }
    LaunchedEffect(quickPlayServer) {
        val address = quickPlayServer.trim()
        if (address.isNotEmpty()) {
            onQuickTargetInputChange(address)
            onQuickWorldInputChange("")
            onQuickPlayConsumed()
        }
    }
    LaunchedEffect(quickPlayWorld) {
        val world = quickPlayWorld.trim()
        if (world.isNotEmpty()) {
            onQuickWorldInputChange(world)
            onQuickTargetInputChange("")
            onQuickPlayWorldConsumed()
        }
    }
    // 这个版本的版本文件认不认 --quickPlayMultiplayer（1.20 起才有）。
    // 先问清楚再给按钮，比让用户点完发现停在主菜单强。
    var quickSupported by remember { mutableStateOf(true) }
    // 同理：这个版本的版本文件认不认 --quickPlaySingleplayer。
    var worldSupported by remember { mutableStateOf(true) }
    LaunchedEffect(selected?.directory) {
        val instance = selected ?: return@LaunchedEffect
        // 读版本 json 要碰磁盘（几百 KB 的 json 在机械盘上不是瞬时的），
        // 放在组合线程里会让「切实例」这一下卡一帧。
        // 两个开关读的是同一个文件，合并成一次读取：分成两个 LaunchedEffect 会各读一遍。
        val version = withContext(Dispatchers.IO) {
            runCancellableCatching {
                val json = File(File(instance.directory), File(instance.directory).name + ".json")
                if (!json.isFile) null else parseVersionJson(json.readText())
            }.getOrNull()
        }
        quickSupported = version == null || runCancellableCatching { LaunchArguments.supportsQuickPlay(version) }.getOrDefault(true)
        worldSupported = version == null || runCancellableCatching { LaunchArguments.supportsQuickPlaySingleplayer(version) }.getOrDefault(true)
    }

    // 直调带来的目录：一次性切过去，不写全局设置。必须先于下面两处启动效果声明——
    // 它们读设置、决定要不要跟全局目录走时，这里已把 rootText 就位；App 层收货即清空，
    // 之后的刷新与改目录都回到全局为准（见 directLaunchRoot）。
    LaunchedEffect(directLaunchRoot) {
        val direct = directLaunchRoot?.trim()?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (instanceDirectoryKey(direct) != instanceDirectoryKey(rootText.trim())) rootText = direct
        onDirectRootConsumed()
    }

    /** 扫描目录 + 读登记，登记的排在前面。 */
    suspend fun rescan(preferredKey: String? = focusKey) = coroutineScope {
        // 每次重扫顺手对一次「还在跑」的账：进程退出事件会丢（外面杀了、启动器崩过），
        // 丢一次界面就把那一版永远画成运行中，按钮也永远停在「结束这个」上。
        // 放在这里而不是定时轮询：重扫是「用户正在看这份列表」的信号，够频、也够省。
        runningGames.pruneDead()
        val text = rootText.trim()
        // 扫目录与读登记表互不依赖，并行发起：扫目录要遍历 versions/ 下几十个 json，
        // 读登记表只是一次小文件读取。串着做的话打开启动器时那段等待是两份相加。
        val result = async(Dispatchers.IO) {
            if (text.isEmpty()) null else InstanceScanner.scan(parsePath(text), strings)
        }
        val saved = async(Dispatchers.IO) {
            loadRegisteredInstances { backend.instances.list() }
        }
        val scannedResult = result.await()
        val savedList = saved.await()
        scanned = scannedResult
        // 登记的实例可能早就在资源管理器里被删了：只摘展示、不写盘（理由见 pruneMissing）。
        val live = pruneMissing(savedList, scannedResult?.versionNames, scannedResult?.root)
        registered = live.kept
        val merged = mergeInstances(
            live.kept,
            scannedResult?.instances.orEmpty(),
            scannedResult?.libraryVersions.orEmpty(),
        )
        val focused = preferredKey?.takeIf { it.isNotBlank() }?.let { key ->
            merged.firstOrNull { instanceKey(it) == key }
        }
        val previous = selected?.let { current ->
            merged.firstOrNull { instanceKey(it) == instanceKey(current) }
        }
        // 选中优先级（照 PCL 的「记住上次玩的版本」）：实例页点名要启动的那个
        // > 用户当前手选的 > 上次启动过的那个 > 列表第一个。
        val last = lastInstanceKey.takeIf { it.isNotBlank() }?.let { key ->
            merged.firstOrNull { instanceKey(it) == key }
        }
        selected = focused ?: previous ?: last ?: merged.firstOrNull()
        if (!preferredKey.isNullOrBlank()) onFocusConsumed()
    }

    /** 版本 json 里声明的 javaVersion.component；读不到就返回 null，由后端按主版本推。 */
    suspend fun javaComponentOf(instance: Instance): String? = withContext(Dispatchers.IO) {
        runCatching {
            val json = File(File(instance.directory), File(instance.directory).name + ".json")
            if (!json.isFile) return@withContext null
            parseVersionJson(json.readText()).javaVersion?.component?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    /**
     * 静默装一份托管 Java：进度照常打在 [javaPhase] 上，失败不弹窗、不留错误页。
     *
     * 「探测不到任何 Java」本来就是个空列表，界面上那句话还在（「没有找到任何 Java」），
     * 用户看到的是它在自己下载 —— 这正是要的效果。装失败也只是回到空列表 + 原来那句提示，
     * 他仍可以点「自动补 Java N」重试（那里会把失败原文显示出来）。
     */
    fun installJavaSilently(major: Int) {
        if (javaPhase is JavaPhase.Installing) return
        javaPhase = JavaPhase.Installing(0f, strings.javaPrepareLine(major))
        scope.launch {
            // 静默装：结果不接。这条路径的语义是「装成了就当没发生，没装成也回到原样」，
            // 两种终态要做的动作一样（重新探一遍），区别只体现在列表里有没有那一份。
            // 失败也不置错误态 —— 界面上「没有找到任何 Java」那句话还在，
            // 用户还能点「自动补 Java N」看原始说法。
            backend.javaRuntimes.ensureRuntime(major, null, strings) { fraction ->
                javaPhase = JavaPhase.Installing(fraction, strings.javaDownloadLine(major))
            }
            val refreshed = loadDetectedRuntimes { backend.javaRuntimes.detect(useCache = false) }
            javaPhase = JavaPhase.Done(refreshed)
        }
    }

    /**
     * 探测本机 Java；一个都没有就顺手补一份 Java [DEFAULT_JAVA_MAJOR]。
     *
     * 自动补只在「一份 Java 都探测不到」时触发，不是「缺这个版本要的那个」：用户机器上已经有
     * Java 21 而要玩 1.20.1（要 17）时，悄悄下 150 MB 太越界 —— 那种情况留在界面上让他点「自动补」。
     */
    fun detectJava() {
        if (javaPhase is JavaPhase.Detecting) return
        javaPhase = JavaPhase.Detecting
        scope.launch {
            val found = try {
                // 这是「探一次」的显式动作（打开启动器 / 点重新探测），绕开缓存：
                // 用户在这个页面上最常问的就是「我刚装的 Java 怎么没出来」。
                backend.javaRuntimes.detect(useCache = false)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                // 探测失败不能当成「没有 Java」，原文要原样带到界面上
                javaPhase = JavaPhase.Failed(t.message ?: t.javaClass.simpleName, duringInstall = false)
                return@launch
            }
            javaPhase = JavaPhase.Done(found)
            if (found.isEmpty()) installJavaSilently(DEFAULT_JAVA_MAJOR)
        }
    }

    fun installJava() {
        val instance = selected ?: return
        val major = GameJavaRules.requiredMajor(instance.gameVersion)
        if (javaPhase is JavaPhase.Installing) return
        javaPhase = JavaPhase.Installing(0f, strings.javaDownloadPrepareLine(major))
        scope.launch {
            when (val result = backend.javaRuntimes.ensureRuntime(major, javaComponentOf(instance), strings) { fraction ->
                javaPhase = JavaPhase.Installing(fraction, strings.javaDownloadLine(major))
            }) {
                is Outcome.Ok -> {
                    // 刚下完，必须看盘上新状态，不能拿缓存里的旧列表把这一份盖掉。
                    val refreshed = loadDetectedRuntimes { backend.javaRuntimes.detect(useCache = false) }
                    javaPhase = JavaPhase.Done(refreshed)
                    selectedJava = result.value
                }
                is Outcome.Failed -> {
                    // 下载失败的原文（清单里哪几个文件、什么原因）必须留在界面上
                    javaPhase = JavaPhase.Failed(
                        describeFailure(result.reason.message, result.reason.hint),
                        duringInstall = true,
                    )
                }
                Outcome.Cancelled -> {
                    val fallback = loadDetectedRuntimes { backend.javaRuntimes.detect(useCache = false) }
                    javaPhase = JavaPhase.Done(fallback)
                }
            }
        }
    }

    /**
     * 在启动页直接换身份。写盘只动 activeAccountUuid 一个字段 ——
     * 用 copy 而不是 new，免得把别处刚改过的离线用户名、内存、配色冲掉。
     * 空串 = 离线。换完不用清别的东西：令牌与 jvmArgs 都是 launchGame 里现换现拼的。
     */
    fun pickIdentity(account: StoredAccount?) {
        ext.clearFeedback()
        activeAccount = account
        // 先告诉上层：写盘是后台协程，等它回来再通知的话，
        // 顶栏会在用户已经看到新身份之后再空一拍。
        onIdentityChanged()
        val value = account?.let { AccountBootstrap.settingValueOf(it) }.orEmpty()
        val repository = backend.settings
        if (repository == null) return
        scope.launch {
            runCancellableCatching {
                withContext(Dispatchers.IO) { repository.edit { it.copy(activeAccountUuid = value) } }
            }
        }
    }

    // —— 微软直登（2026-12-31 走查拍板：点启动页按钮就地跑设备码，不跳设置页）——
    var msLoggingIn by remember { mutableStateOf(false) }
    var msGrant by remember { mutableStateOf<DeviceCodeGrant?>(null) }
    var msRemaining by remember { mutableStateOf(0) }
    var msLoginJob by remember { mutableStateOf<Job?>(null) }
    val msAuth = backend?.auth as? MicrosoftAccountAuth

    fun cancelMicrosoftLogin() {
        msLoginJob?.cancel()
        msLoginJob = null
        msLoggingIn = false
        msGrant = null
    }

    fun loginMicrosoft() {
        val auth = msAuth
        if (auth == null) {
            notice = strings[UiText.ACCOUNT_NO_BACKEND_LOGIN]
            return
        }
        if (msLoggingIn) return
        notice = ""
        msLoggingIn = true
        msGrant = null
        msRemaining = 0
        msLoginJob = scope.launch {
            try {
                when (
                    val done = auth.login(
                        strings = strings,
                        onCode = { code ->
                            msGrant = code
                            // 短码一到自动复制、浏览器自动打开（口径与账号页一致）。
                            backend?.systemShell?.copyText(code.userCode)
                            code.verificationUri.takeIf { it.isNotBlank() }?.let {
                                notice = shellNotice(
                                    openUrl(backend?.systemShell, it, strings),
                                    strings[UiText.ACCOUNT_PORTAL_OPENED],
                                    strings,
                                )
                            }
                        },
                        onTick = { msRemaining = it },
                    )
                ) {
                    is Outcome.Ok -> {
                        pickIdentity(done.value)
                        notice = strings.accountLoginDone(false, done.value.name)
                    }
                    is Outcome.Failed -> {
                        notice = strings.accountLoginFailed(false, done.reason.message)
                    }
                    Outcome.Cancelled -> return@launch
                }
            } finally {
                msLoggingIn = false
                msLoginJob = null
                msGrant = null
            }
        }
    }

    fun inlineFailureText(reason: FailureReason): String {
        val message = reason.message.trim()
        val hint = reason.hint?.trim().orEmpty()
        return if (hint.isEmpty()) message else message + " " + hint
    }

    fun loginExternalInline() {
        ext.signIn(scope, backend.yggdrasil, strings, ::inlineFailureText) { stored ->
            val loaded = withContext(Dispatchers.IO) {
                runCancellableCatching { backend.accounts?.list() }.getOrNull()
            }.orEmpty()
            accountList = if (loaded.any { it.key == stored.key }) {
                loaded
            } else {
                listOf(stored) + accountList.filterNot { it.key == stored.key }
            }
            pickIdentity(stored)
        }
    }

    /**
     * 启动前对齐一次内存：把生效值（跟随默认的实例读设置里的数）落到实例上。
     *
     * 为什么不是「改内存」：启动页不再有内存控件，这里只是让 -Xmx 用上当前生效的数。
     * 跟随默认的实例原样保留 memoryFollowsDefault = true —— 落盘的只是缓存值，
     * 下次改设置它还会跟着变。未登记的实例只直接调用，不因启动或对齐内存而写入登记索引。
     *
     * 写盘放在后台协程里，返回值立刻给 launchGame 用：等磁盘不应该是点启动的延迟。
     */
    fun resolveLaunchInstance(): Instance? {
        val target = selected ?: return null
        val effective = Instance.effectiveMemoryMb(target, defaultMemoryMb)
        val updated = if (target.registered) target.copy(memoryMb = effective) else target
        selected = updated
        if (updated != target) {
            scope.launch {
                runCancellableCatching { backend.instances.save(updated) }
                val saved = runCancellableCatching { backend.instances.list() }.getOrDefault(emptyList())
                registered = saved
            }
        }
        return updated
    }

    /**
     * 在启动页给某个版本加 / 摘收藏。
     *
     * 与实例页那颗星是同一个字段（Instance.pinned），所以这里点完不必自己重排：
     * [rescan] 走 mergeInstances，排序里置顶压在最前。写盘用 copy（只改一个字段），
     * 免得把别处刚存的 lastPlayedAt 或内存冲回去。
     */
    fun togglePin(instance: Instance) {
        val updated = instance.copy(pinned = !instance.pinned, registered = true)
        // 先就地改一下列表里这一条，点下去立刻能看到星填充；磁盘失败再重扫回真实状态。
        registered = registered.map { if (it.id == updated.id) updated else it }
        selected = selected?.let { if (it.id == updated.id) updated else it }
        scope.launch {
            val error = withContext(Dispatchers.IO) {
                runCancellableCatching { backend.instances.save(updated) }.exceptionOrNull()
            }
            if (error != null) {
                notice = strings.failureLine(strings[UiText.INSTANCE_FAIL_PIN], error.message ?: error.javaClass.simpleName)
            }
            rescan()
        }
    }

    /**
     * 退出后跑一轮自动备份，返回给界面看的一句话。
     *
     * 只在这个页面里做，不放到 core 的后台服务里：启动器关掉之后不该还在背后动文件。
     * 崩溃退出（退出码非 0）不进来 —— 见调用处的理由。
     */
    fun runAutoBackup(instance: Instance, policy: AutoBackupPolicy): String {
        if (!policy.enabled) return ""
        return runCatching {
            val layout = InstanceLayouts.of(instance)
            val result = SavesAutoBackup.run(
                gameDir = layout.gameDir,
                gameRoot = layout.gameRoot,
                policy = policy,
                strings = strings,
            )
            if (result.hasWork) {
                val text = result.summary(strings)
                if (result.backedUp.isEmpty()) strings.autoBackupFailed(text) else strings.autoBackupDone(text)
            } else {
                ""
            }
        }.getOrElse { strings.autoBackupFailed(it.message ?: it.javaClass.simpleName) }
    }

    /**
     * 启动。
     *
     * 这里不设「必须先填应用 ID」的门禁：孵化版（开源版）与正式版走同一条路 ——
     * 游戏能不能进由账号决定，登不上正版就用离线身份进，不需要为「没填 ID」额外拦一道。
     * 填 ID 是为了登正版（见设置 → 账号），不是能不能启动的前提。
     */
    fun startLaunch(instance: Instance, javaOverride: JavaRuntime?) {
        val java = javaOverride ?: selectedJava ?: run {
            // 按钮正常情况下是禁用的，但内存保存失败或并发改动仍可能走到这里：
            // 不能静默什么都不做，否则用户只会觉得「点了没反应」。
            val needMajor = GameJavaRules.requiredMajor(instance.gameVersion)
            phase = LaunchPhase.Failed(strings.launchNeedsJava(needMajor))
            return
        }
        // 名字改过就顺手记住，下次打开还是这个名字；没改就不重复写盘。
        // 「上次启动的版本」也在这一次写盘里带上：两件事各写一遍 settings.json 会互相覆盖
        //（都是「读出来改一个字段再存回去」），合并成一次既少一次 IO，也不会丢字段。
        val cleanedName = normalizeOfflineUsername(username)
        username = cleanedName
        val account = activeAccount
        val offlineIdentity = account == null
        val normalizedOfflineUuid = if (offlineIdentity && offlineUuidCustom) OfflineProfile.normalizeUuid(offlineUuid).orEmpty() else ""
        if (offlineIdentity && offlineUuidCustom && normalizedOfflineUuid.isBlank()) {
            phase = LaunchPhase.Failed(strings[UiText.LAUNCH_OFFLINE_UUID_INVALID])
            return
        }
        if (offlineIdentity && offlineUuidCustom && offlineUuid != normalizedOfflineUuid) offlineUuid = normalizedOfflineUuid
        val launchedKey = instanceKey(instance)
        val renameNeeded = cleanedName != savedUsername
        val rememberKeyNeeded = launchedKey != lastInstanceKey
        val uuidNeeded = offlineIdentity && normalizedOfflineUuid != savedOfflineUuid
        if (renameNeeded || rememberKeyNeeded || uuidNeeded) {
            val repository = backend.settings
            if (repository != null) {
                if (renameNeeded) savedUsername = cleanedName
                if (rememberKeyNeeded) lastInstanceKey = launchedKey
                if (uuidNeeded) savedOfflineUuid = normalizedOfflineUuid
                scope.launch {
                    runCancellableCatching {
                        // 一个 edit 里同时改两格：读盘与写盘在同一把锁内，
                        // 中间不会有人插进来把刚写的用户名冲掉。
                        withContext(Dispatchers.IO) {
                            repository.edit { current ->
                                current.copy(
                                    offlineUsername = if (renameNeeded) cleanedName else current.offlineUsername,
                                    lastInstanceKey = if (rememberKeyNeeded) launchedKey else current.lastInstanceKey,
                                    offlineUuid = if (uuidNeeded) normalizedOfflineUuid else current.offlineUuid,
                                )
                            }
                        }
                    }.onFailure {
                        if (renameNeeded) savedUsername = ""
                        if (rememberKeyNeeded) lastInstanceKey = ""
                        if (uuidNeeded) savedOfflineUuid = ""
                    }
                }
            }
        }
        logs.clear()
        buffer.clear()
        menuReached = false
        stageText = ""
        stageFraction = 0f
        handle = null
        // 界面上那点东西（日志、阶段条、状态行）从此归这个实例。
        // 别的实例的事件不再写它们 —— 两路日志混成一列，读起来就是一份谁都不是的东西。
        logOwnerKey = launchedKey
        val launchStartedAt = System.currentTimeMillis()
        val launchStartedNanos = System.nanoTime()
        startedAt = launchStartedAt
        autoBackupNotice = ""
        phase = LaunchPhase.Starting
        val offlineSession = OfflineProfile.session(
            username.trim().ifBlank { "Dev" },
            customUuid = if (offlineIdentity) normalizedOfflineUuid else null,
        )
        scope.launch {
            // 本次启动的菜单时刻与模组数只属于这一次：多实例时界面日志只归属最后一个，
            // 但每次启动的耗时记录要完整，所以这些局部状态故意不挂在界面归属上。
            val launchTail = ArrayDeque<String>()
            var processStartedNanos: Long? = null
            var firstMenuNanos: Long? = null
            var modCount = 0
            try {
                modCount = withContext(Dispatchers.IO) {
                    runCancellableCatching {
                        ModScanner.scan(InstanceLayouts.of(instance).gameDir, strings).mods.size
                    }.getOrDefault(0)
                }
                // 备份策略在启动这一刻读一次：用户可能刚在设置里改过间隔，
                // 每次启动重读比缓存到进程里更不容易出现「改了没生效」。
                val backupPolicy = withContext(Dispatchers.IO) {
                    runCancellableCatching { backend.settings?.load() }
                        .getOrNull()
                        ?.let { LauncherSettings.policyOf(it) }
                        ?: AutoBackupPolicy.DEFAULT
                }
                // 正版账号每次启动现换一份会话：MC 令牌两小时就过期，缓存下来十个九个是废的。
                // 换不到就停在这儿说清楚 —— 静默退回离线会让人以为自己登录着，
                // 等进了服务器才发现是个离线号，那时候已经说不清了。
                // 外置登录在「验证账号」之外还多一步：往 JVM 参数里挂 authlib-injector。
                // 只拿到令牌而不挂 agent，游戏根本不去用它 —— 玩家会进游戏发现是个离线号。
                val yggdrasil = backend.yggdrasil
                val external = account != null && account.isYggdrasil
                val auth = if (external) yggdrasil ?: backend.auth else backend.auth
                val session = if (account != null && auth != null) {
                    stageText = if (external) strings[UiText.LAUNCH_STAGE_VERIFY_AUTH] else strings[UiText.LAUNCH_STAGE_VERIFY_MS]
                    stageFraction = 0f
                    try {
                        withContext(Dispatchers.IO) { auth.sessionFor(account, strings) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // 原来这里对所有失败都追加同一句「去重新登录，或者改用离线模式」。
                        // 对断网、封禁、没买过这三类都是错的建议 —— 前一类重登没用，
                        // 后两类重登一百次也一样。分类与处置文案在 core 的 [AccountFailure] 里，
                        // 这里只负责把「服务器说什么」和「所以该做什么」拼成一句。
                        val problem = AccountFailure.classify(e)
                        phase = LaunchPhase.Failed(
                            strings.authFailedLine(
                                if (external) {
                                    strings[UiText.LAUNCH_FAIL_AUTH_EXTERNAL]
                                } else {
                                    strings[UiText.LAUNCH_FAIL_AUTH_MS]
                                },
                                e.message ?: e.javaClass.simpleName,
                                AccountFailure.advise(problem, strings),
                            ),
                        )
                        stageText = ""
                        return@launch
                    }
                } else {
                    offlineSession
                }
                // 令牌拿到之后再挂 agent：反过来的话，密码过期也要先下完 jar 才告诉用户。
                val extraJvmArgs = if (account != null && external && yggdrasil != null) {
                    stageText = strings[UiText.LAUNCH_STAGE_PREPARE_AUTH]
                    try {
                        withContext(Dispatchers.IO) {
                            yggdrasil.launchArgs(account, strings) { text -> stageText = text }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        phase = LaunchPhase.Failed(
                            strings.authSetupFailedLine(
                                e.message ?: e.javaClass.simpleName,
                                strings[UiText.LAUNCH_AUTH_SETUP_RETRY],
                            ),
                        )
                        stageText = ""
                        return@launch
                    }
                } else {
                    emptyList()
                }
                val request = LaunchRequest(
                    instance = instance,
                    java = java,
                    session = session,
                    jvmArgs = extraJvmArgs,
                    quickPlayServer = quickTargetInput,
                    quickPlayWorld = quickWorldInput,
                    gameLanguage = gameLanguage,
                )
                onQuickTargetInputChange("")
                onQuickWorldInputChange("")
                // 事件回调来自 IO 线程，可能同时有别的实例在跑：只有「当前归属这一版」的事件
                // 才写界面上那点状态，其余实例的只更新运行表。判断放在这里而不是各分支里，
                // 免得将来加一种事件又漏一处。注意 Started / Exited 对每一个实例都要处理
                // （运行表靠它们），真正要分归属的只有日志行与阶段文字。
                val started = backend.gameRuntime.launch(request, strings) { event ->
                    val ownsUi = logOwnerKey == launchedKey
                    when (event) {
                        is LaunchEvent.Stage -> {
                            if (ownsUi) {
                                stageText = event.name
                                // 只前进不后退：解压原生库会边解边报 0.15，回退会让进度条来回抖。
                                if (event.fraction > stageFraction) stageFraction = event.fraction
                            }
                        }
                        is LaunchEvent.Started -> {
                            processStartedNanos = System.nanoTime()
                            if (ownsUi) {
                                stageText = strings[UiText.LAUNCH_STAGE_STARTED]
                                stageFraction = 1f
                                phase = LaunchPhase.Running(event.pid)
                            }
                            // 「上次玩什么时候」只在这一刻记：进程真的起来了才算玩过。
                            // 放在退出时记会有两个问题 —— 崩在启动阶段的那次也算一次，
                            // 而崩溃时正好不该再动磁盘。写盘失败不拦启动，也不提示：
                            // 它只影响列表排序，不影响这一局。
                            val playedAt = System.currentTimeMillis()
                            if (instance.registered) {
                                scope.launch {
                                    runCancellableCatching {
                                        withContext(Dispatchers.IO) {
                                            backend.instances.save(instance.copy(lastPlayedAt = playedAt))
                                        }
                                    }
                                }
                            }
                        }
                        is LaunchEvent.LogLine -> {
                            // 每个实例各自留一份尾部日志判断是否到主菜单：界面只归属最后一个实例，
                            // 但每次启动的耗时记录不能在多实例同时跑时漏掉菜单时刻。
                            if (firstMenuNanos == null) {
                                launchTail.addLast(event.text)
                                while (launchTail.size > 1_000) launchTail.removeFirst()
                                val marker = event.text.contains("Setting user:", ignoreCase = true) ||
                                    event.text.contains("Narrator library", ignoreCase = true)
                                if (marker && LaunchDiagnosis.reachedMenu(launchTail.toList())) {
                                    firstMenuNanos = System.nanoTime()
                                }
                            }
                            // buffer 只给归属者用：它喂的是「这次启动有没有到主菜单」与崩溃归因，
                            // 别的实例的行混进来，这份归因就不再是这一次的。
                            if (ownsUi) {
                                buffer.add(event.text)
                                logs.add(event.text)
                                if (logs.size > MAX_VISIBLE_LINES) logs.removeAt(0)
                                if (!menuReached && firstMenuNanos != null) {
                                    menuReached = true
                                }
                            }
                        }
                        is LaunchEvent.Exited -> {
                            // 先摘运行表：不管这一页现在盯着谁，这个进程都确实没了。
                            // 「结束这个」按钮、卡片上的运行中标记都靠它。
                            runningGames.remove(launchedKey)
                            // 每次启动退出都记一条耗时记录（不只当前页归属的那一版）：读历史→比基线→追加写盘；
                            // 记录失败不拦退出，也不影响界面。
                            backend.launchHistory?.let { store ->
                                val exitedNanos = System.nanoTime()
                                val startedBase = launchStartedNanos
                                val processBase = processStartedNanos ?: startedBase
                                val reachedAtExit = firstMenuNanos != null || LaunchDiagnosis.reachedMenu(launchTail.toList())
                                val record = LaunchRecord(
                                    platform = "desktop",
                                    instanceKey = launchedKey,
                                    instanceName = instance.name,
                                    gameVersion = instance.gameVersion,
                                    loader = instance.loader.name,
                                    loaderVersion = instance.loaderVersion,
                                    javaMajor = java.majorVersion,
                                    javaVendor = java.vendor,
                                    javaArch = java.arch,
                                    memoryMb = Instance.effectiveMemoryMb(instance, defaultMemoryMb),
                                    modCount = modCount,
                                    startedAtMillis = launchStartedAt,
                                    prepareMs = processStartedNanos?.let { (it - startedBase) / 1_000_000 },
                                    menuMs = firstMenuNanos?.let { (it - processBase) / 1_000_000 },
                                    menuAtMillis = firstMenuNanos?.let { launchStartedAt + (it - startedBase) / 1_000_000 },
                                    exitedAtMillis = System.currentTimeMillis(),
                                    totalMs = (exitedNanos - startedBase) / 1_000_000,
                                    reachedMenu = reachedAtExit,
                                    exitCode = event.code,
                                )
                                val prior = runCancellableCatching { store.load() }.getOrDefault(emptyList())
                                val verdict = evaluateLaunchBaseline(prior, record)
                                runCancellableCatching { store.append(record) }
                                if (ownsUi && verdict != null && verdict.slower) {
                                    notice = strings.launchSlowerThanUsual(
                                        formatDuration(verdict.sampleMs, strings),
                                        formatDuration(verdict.medianMs, strings),
                                    )
                                }
                            }
                            // 退出的不是现在盯着的那一版：界面状态（状态行、崩溃卡片、自动备份）
                            // 都不该被它改掉 —— 那会让用户以为正在玩的那个崩了。
                            if (ownsUi) {
                                stageText = ""
                                // 事件回调本来就在 IO 线程，这里同步读一次崩溃报告（最多 256 KB）即可，
                                // 不额外开协程：退出这一刻界面正等着出结论，异步读会让卡片晚一拍才出现。
                                // 两道闸：退出码为 0 说明游戏自己退干净了；报告还得比本次启动新。
                                val crash = if (event.code == 0) null else runCancellableCatching {
                                    CrashReports.read(parsePath(instance.directory), strings = strings)
                                        ?.takeIf { it.modifiedAt >= startedAt - CRASH_MTIME_SLACK_MS }
                                }.getOrNull()
                                phase = LaunchPhase.Exited(
                                    code = event.code,
                                    diagnosis = LaunchDiagnosis.diagnose(
                                        buffer.tail(1_000),
                                        event.code,
                                        strings = strings,
                                    ),
                                    reachedMenu = LaunchDiagnosis.reachedMenu(buffer.tail(1_000)),
                                    crash = crash,
                                )
                                // 自动备份：只在退出码为 0 时做。非 0 可能是崩在半路，
                                // 那时世界文件未必写完，打出来的 zip 有可能是半份 ——
                                // 备份的意义是留一个能用的还原点，不是留一个刚好坏在那儿的文件。
                                // 回调本就在 IO 线程，这里直接同步跑（与上面读崩溃报告同一个理由）。
                                if (event.code == 0) {
                                    autoBackupNotice = runAutoBackup(instance, backupPolicy)
                                }
                            }
                        }
                    }
                }
                handle = started
                // 登记到「这轮运行里哪些版本在跑」：进程起来了才算，失败的那次不进表。
                // 之后页面上所有「这一版在不在跑」的判断都读这张表，不读这一页的 phase。
                runningGames.put(
                    RunningGames.Entry(
                        key = launchedKey,
                        name = instance.name.ifBlank { instance.id },
                        gameVersion = instance.gameVersion,
                        directory = instance.directory,
                        pid = started.pid ?: -1L,
                        startedAt = launchStartedAt,
                        handle = started,
                    ),
                )
                // 用户在浮层上点了「取消启动」：进程这时才拿到句柄，立刻停它。
                if (launchCancelRequested) {
                    launchCancelRequested = false
                    runCancellableCatching { started.stop() }
                    runningGames.remove(launchedKey)
                    handle = null
                    stageText = ""
                    stageFraction = 0f
                    if (phase is LaunchPhase.Running) phase = LaunchPhase.Idle
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                // 启动失败也要摘表：进程根本没起来，留在表里会让界面一直显示「运行中」。
                runningGames.remove(launchedKey)
                backend.launchHistory?.let { store ->
                    val record = LaunchRecord(
                        platform = "desktop",
                        instanceKey = launchedKey,
                        instanceName = instance.name,
                        gameVersion = instance.gameVersion,
                        loader = instance.loader.name,
                        loaderVersion = instance.loaderVersion,
                        javaMajor = java.majorVersion,
                        javaVendor = java.vendor,
                        javaArch = java.arch,
                        memoryMb = Instance.effectiveMemoryMb(instance, defaultMemoryMb),
                        modCount = modCount,
                        startedAtMillis = launchStartedAt,
                        prepareMs = processStartedNanos?.let { (it - launchStartedNanos) / 1_000_000 },
                        exitedAtMillis = System.currentTimeMillis(),
                        totalMs = (System.nanoTime() - launchStartedNanos) / 1_000_000,
                        reachedMenu = false,
                        exitCode = null,
                    )
                    scope.launch(Dispatchers.IO) { runCancellableCatching { store.append(record) } }
                }
                if (logOwnerKey == launchedKey) {
                    phase = LaunchPhase.Failed(t.message ?: t.javaClass.simpleName)
                }
            }
        }
    }

    fun launchGame() {
        if (checkingModsBeforeLaunch || ext.externalBusy) return
        if (activeAccount == null && offlineUuidCustom && OfflineProfile.normalizeUuid(offlineUuid) == null) {
            phase = LaunchPhase.Failed(strings[UiText.LAUNCH_OFFLINE_UUID_INVALID])
            return
        }
        launchCancelRequested = false
        val instance = resolveLaunchInstance() ?: return
        val java = selectedJava
        if (java == null) {
            startLaunch(instance, null)
            return
        }
        checkingModsBeforeLaunch = true
        scope.launch {
            try {
                val checked = withContext(Dispatchers.IO) {
                    runCancellableCatching {
                        ModCompatibility.check(ModScanner.modsDir(InstanceLayouts.of(instance).gameDir))
                    }
                }
                val report = checked.getOrNull()
                when {
                    report == null -> {
                        val error = checked.exceptionOrNull()
                        phase = LaunchPhase.Failed(strings.modLaunchCheckFailed(error?.message ?: error?.toString().orEmpty()))
                    }
                    report.issues.isNotEmpty() -> {
                        pendingLaunchInstance = instance
                        pendingLaunchJava = java
                        pendingLaunchIssues = report.issues
                        missingFixStatus = ""
                        missingFixFailed = false
                        missingUpgradeOffer = null
                        missingUpgradeNotice = ""
                    }
                    else -> startLaunch(instance, java)
                }
            } finally {
                checkingModsBeforeLaunch = false
            }
        }
    }

    /**
     * 启动前兼容性弹窗里的「补装前置」：把这一项缺的依赖当根，走依赖树的求解与安装链。
     * 装完重查兼容性：全部解决就接着启动，还剩问题就留在弹窗里如实显示。
     */
    suspend fun installMissingDependencies(dependencyIds: List<String>) {
        val target = pendingLaunchInstance ?: return
        val java = pendingLaunchJava
        if (fixingMissingDeps) return
        val ids = dependencyIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return
        fixingMissingDeps = true
        missingFixFailed = false
        missingFixStatus = strings[UiText.MODS_DEP_RESOLVING]
        missingUpgradeOffer = null
        missingUpgradeNotice = ""
        try {
            val gameDir = InstanceLayouts.of(target).gameDir
            val modsDir = ModScanner.modsDir(gameDir)
            val loader = target.loader
                .takeIf { it != LoaderKind.VANILLA && it != LoaderKind.OTHER } ?: LoaderKind.FABRIC
            val result = withContext(Dispatchers.IO) {
                ModQuickFix.installMissing(
                    gameDir = gameDir,
                    dependencyIds = ids,
                    gameVersion = target.gameVersion.trim().ifBlank { null },
                    loader = loader,
                    strings = strings,
                    preferences = downloadPrefs,
                    onStep = { step -> missingFixStatus = step },
                )
            }
            when (result) {
                is Outcome.Ok -> {
                    val fix = result.value
                    val summary = ModQuickFix.describeFix(fix, strings)
                    missingFixFailed = fix.failed.isNotEmpty()
                    val checked = withContext(Dispatchers.IO) {
                        runCancellableCatching { ModCompatibility.check(modsDir) }
                    }
                    val report = checked.getOrNull()
                    if (report == null) {
                        val error = checked.exceptionOrNull()
                        missingFixFailed = true
                        missingFixStatus = listOf(summary, strings.modLaunchCheckFailed(error?.message ?: error?.toString().orEmpty()))
                            .filter { it.isNotBlank() }
                            .joinToString(" ")
                        return
                    }
                    pendingLaunchIssues = report.issues
                    missingFixStatus = summary
                    if (report.issues.isEmpty()) {
                        pendingLaunchIssues = emptyList()
                        pendingLaunchInstance = null
                        pendingLaunchJava = null
                        missingFixStatus = ""
                        missingFixFailed = false
                        notice = summary
                        launchCancelRequested = false
                        startLaunch(target, java)
                    }
                }
                is Outcome.Failed -> {
                    missingFixFailed = true
                    missingFixStatus = strings.modsDepsInstallFailed(result.reason.message)
                }
                Outcome.Cancelled -> {
                    missingFixStatus = strings[UiText.MOD_INSTALL_CANCELLED]
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            missingFixFailed = true
            missingFixStatus = strings.modsDepsInstallFailed(e.message ?: e.toString())
        } finally {
            fixingMissingDeps = false
        }
    }

    /**
     * 启动前兼容性弹窗里的「启用它」：前置其实装在 mods 里只是被停用了，
     * 改回 .jar 再重查兼容性；全部解决就接着启动，还剩问题就留在弹窗里如实显示。
     */
    suspend fun enableDisabledDependency(fileName: String) {
        val target = pendingLaunchInstance ?: return
        val java = pendingLaunchJava
        if (fixingMissingDeps) return
        if (fileName.isBlank()) return
        fixingMissingDeps = true
        missingFixFailed = false
        missingUpgradeOffer = null
        missingUpgradeNotice = ""
        try {
            val modsDir = ModScanner.modsDir(InstanceLayouts.of(target).gameDir)
            val result = withContext(Dispatchers.IO) {
                ModQuickFix.enableDisabled(modsDir, fileName, strings)
            }
            when (result) {
                is Outcome.Ok -> {
                    val checked = withContext(Dispatchers.IO) {
                        runCancellableCatching { ModCompatibility.check(modsDir) }
                    }
                    val report = checked.getOrNull()
                    if (report == null) {
                        val error = checked.exceptionOrNull()
                        missingFixFailed = true
                        missingFixStatus = strings.modLaunchCheckFailed(error?.message ?: error?.toString().orEmpty())
                        return
                    }
                    pendingLaunchIssues = report.issues
                    missingFixStatus = ""
                    if (report.issues.isEmpty()) {
                        pendingLaunchIssues = emptyList()
                        pendingLaunchInstance = null
                        pendingLaunchJava = null
                        missingFixFailed = false
                        launchCancelRequested = false
                        startLaunch(target, java)
                    }
                }
                is Outcome.Failed -> {
                    missingFixFailed = true
                    missingFixStatus = describeFailure(result.reason.message, result.reason.hint)
                }
                Outcome.Cancelled -> {
                    missingFixStatus = strings[UiText.MOD_INSTALL_CANCELLED]
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            missingFixFailed = true
            missingFixStatus = describeFailure(e.message ?: e.toString(), null)
        } finally {
            fixingMissingDeps = false
        }
    }

    /**
     * 启动前兼容性弹窗里的「升级前置」：版本不符时把已装的旧版本换成满足范围的新版本。
     * 走更新事务（装新包、旧包停用、失败回滚），装完重查兼容性：全清就接着启动。
     */
    suspend fun upgradeMismatchedDependency(dependencyId: String, requiredRange: String) {
        val target = pendingLaunchInstance ?: return
        val java = pendingLaunchJava
        if (fixingMissingDeps) return
        val id = dependencyId.trim()
        if (id.isEmpty()) return
        fixingMissingDeps = true
        missingFixFailed = false
        missingFixStatus = strings[UiText.MODS_DEP_RESOLVING]
        missingUpgradeOffer = null
        missingUpgradeNotice = ""
        try {
            val gameDir = InstanceLayouts.of(target).gameDir
            val modsDir = ModScanner.modsDir(gameDir)
            val loader = target.loader
                .takeIf { it != LoaderKind.VANILLA && it != LoaderKind.OTHER } ?: LoaderKind.FABRIC
            val result = withContext(Dispatchers.IO) {
                ModQuickFix.upgradeDependencyDetailed(
                    gameDir = gameDir,
                    dependencyId = id,
                    requiredRange = requiredRange,
                    gameVersion = target.gameVersion.trim().ifBlank { null },
                    loader = loader,
                    instanceDir = target.directory,
                    historyFile = backend?.configFiles?.modUpdates,
                    strings = strings,
                    preferences = downloadPrefs,
                    onStep = { step -> missingFixStatus = step },
                )
            }
            when (result) {
                is Outcome.Ok -> {
                    when (val upgraded = result.value) {
                        is DependencyUpgradeResult.NoMatchingVersion -> {
                            val offer = upgraded.offer
                            missingUpgradeOffer = offer
                            missingUpgradeNotice = ""
                            missingFixFailed = true
                            missingFixStatus = ModQuickFix.describeUpgradeOffer(offer, strings)
                            return
                        }
                        is DependencyUpgradeResult.Installed -> {
                    val record = upgraded.record
                    val summary = strings.modUpdated(
                        record.toVersion,
                        record.toFile,
                        record.oldDisabledFile?.let { strings.modOldDisabled(it) }.orEmpty(),
                    )
                    val checked = withContext(Dispatchers.IO) {
                        runCancellableCatching { ModCompatibility.check(modsDir) }
                    }
                    val report = checked.getOrNull()
                    if (report == null) {
                        val error = checked.exceptionOrNull()
                        missingFixFailed = true
                        missingFixStatus = listOf(summary, strings.modLaunchCheckFailed(error?.message ?: error?.toString().orEmpty()))
                            .filter { it.isNotBlank() }
                            .joinToString(" ")
                        return
                    }
                    pendingLaunchIssues = report.issues
                    missingFixStatus = summary
                    if (report.issues.isEmpty()) {
                        pendingLaunchIssues = emptyList()
                        pendingLaunchInstance = null
                        pendingLaunchJava = null
                        missingFixStatus = ""
                        missingFixFailed = false
                        notice = summary
                        launchCancelRequested = false
                        startLaunch(target, java)
                    }
                        }
                    }
                }
                is Outcome.Failed -> {
                    missingFixFailed = true
                    missingFixStatus = describeFailure(result.reason.message, result.reason.hint)
                }
                Outcome.Cancelled -> {
                    missingFixStatus = strings[UiText.MOD_INSTALL_CANCELLED]
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            missingFixFailed = true
            missingFixStatus = describeFailure(e.message ?: e.toString(), null)
        } finally {
            fixingMissingDeps = false
        }
    }

    /**
     * 结束某个实例的游戏。
     *
     * 默认结束当前选中那一版；卡片上没给 key 时，退回「这一页最近起的那一个」（handle）。
     * 两者都读运行表而不读 phase：phase 只记得最近一次由这一页起的进程。
     */
    fun stopGame(key: String? = null) {
        val targetKey = key ?: selected?.let { instanceKey(it) } ?: return
        val entry = runningGames.get(targetKey)
        if (entry == null) {
            // 表里没有但它还在这页手里（例如登记之前就失败了）：兜底把本地句柄停掉。
            val current = handle ?: return
            scope.launch {
                runCancellableCatching { current.stop() }
                handle = null
                if (phase !is LaunchPhase.Exited) phase = LaunchPhase.Idle
            }
            return
        }
        if (logOwnerKey == targetKey) stageText = strings[UiText.LAUNCH_STAGE_STOPPING]
        scope.launch {
            runCancellableCatching { entry.handle.stop() }
            // 进程可能自己先退了（Exited 里已经摘过），这里再摘一次是无害的幂等操作。
            runningGames.remove(targetKey)
            if (logOwnerKey == targetKey) {
                handle = null
                stageText = ""
                if (phase !is LaunchPhase.Exited) phase = LaunchPhase.Idle
            }
        }
    }

    /**
     * 把这里选定/扫描的目录记成「上次用的那个」：跟实例页共用同一份 settings.defaultGameRoot，
     * 两边任何一处改了，另一边刷新时都跟过来。
     */
    fun rememberGameRoot(root: String) {
        val cleaned = root.trim()
        if (cleaned.isEmpty()) return
        val repository = backend.settings ?: return
        scope.launch {
            runCancellableCatching {
                withContext(Dispatchers.IO) { repository.edit { it.copy(defaultGameRoot = cleaned) } }
            }
        }
    }

    LaunchedEffect(launchRequestKey) {
        val wanted = launchRequestKey?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        // 直调在本次请求里带了目录：rootText 已由 directLaunchRoot 那个效果切过去，
        // 不再跟全局设置走，否则会把直调目录盖回去。
        val directRoot = directLaunchRoot?.trim()?.takeIf { it.isNotBlank() }
        if (directRoot == null) {
            // 从设置里把「上次用的游戏目录」（settings.defaultGameRoot）同步过来：实例页切了目录会写这份设置，
            // 启动页不跟着读的话，还拿旧目录去扫，点名要的实例扫不到，只会显示「还没选版本」。
            // （不能写成带 runCatching 的局部 suspend 函数：checkRunCatchingSafety 会把它算成违规。）
            backend.settings?.let { repository ->
                val stored = withContext(Dispatchers.IO) { runCancellableCatching { repository.load() }.getOrNull() }
                val saved = stored?.defaultGameRoot?.trim().orEmpty()
                settingsRoot = saved
                if (saved.isNotBlank() && saved != rootText.trim()) rootText = saved
            }
        }
        rescan(preferredKey = wanted)
        if (selected?.let { instanceKey(it) } == wanted) {
            onLaunchRequestHandled()
            if (selectedJava != null) launchGame() else pendingAutoLaunchKey = wanted
        } else {
            onLaunchRequestHandled()
            notice = strings[UiText.LAUNCH_NOT_SELECTED]
        }
    }

    LaunchedEffect(pendingAutoLaunchKey, selectedJava, javaPhase) {
        val wanted = pendingAutoLaunchKey ?: return@LaunchedEffect
        if (selected?.let { instanceKey(it) } != wanted) {
            pendingAutoLaunchKey = null
            return@LaunchedEffect
        }
        if (selectedJava != null) {
            pendingAutoLaunchKey = null
            launchGame()
        } else if (javaPhase is JavaPhase.Done || javaPhase is JavaPhase.Failed) {
            pendingAutoLaunchKey = null
            phase = LaunchPhase.Failed(strings.launchNeedsJava(GameJavaRules.requiredMajor(selected?.gameVersion.orEmpty())))
        }
    }

    LaunchedEffect(Unit) {
        // 设置先读：默认游戏目录与离线用户名都要在首次扫描、首次启动前就位。
        val repository = backend.settings
        if (repository != null) {
            val stored = withContext(Dispatchers.IO) { runCancellableCatching { repository.load() }.getOrNull() }
            if (stored != null) {
                username = stored.offlineUsername
                savedUsername = stored.offlineUsername
                offlineUuid = stored.offlineUuid
                savedOfflineUuid = stored.offlineUuid
                offlineUuidCustom = stored.offlineUuid.isNotBlank()
                val savedRoot = stored.defaultGameRoot.trim()
                settingsRoot = savedRoot
                if (savedRoot.isNotBlank() && savedRoot != rootText.trim()) {
                    rootText = savedRoot
                }
                defaultMemoryMb = MemoryDefaults.resolve(stored.defaultMemoryMb, stored.defaultMemoryAuto, SystemMemory.totalMb)
                gameLanguage = stored.gameLanguage
                // 要在下面的 rescan() 之前就位：它是「扫完后选谁」的一级兜底。
                lastInstanceKey = stored.lastInstanceKey
                val wanted = stored.activeAccountUuid
                val repositoryOfAccounts = backend.accounts
                if (repositoryOfAccounts != null) {
                    val all = withContext(Dispatchers.IO) {
                        runCancellableCatching { repositoryOfAccounts.list() }.getOrNull().orEmpty()
                    }
                    accountList = all
                    activeAccount = if (wanted.isBlank()) {
                        null
                    } else {
                        all.firstOrNull { AccountBootstrap.matches(it, wanted) }
                    }
                    // 初始格跟着当前身份走：用着外置号就落在「第三方」格，没登录就落在「离线」格。
                    // 不能死落在「正版」：一个外置账号用户打开启动页，就看不见自己正在用的那个号。
                    // 例外：正式版没登录过就落「正版」——正式版面向正版用户，默认要正版登录
                    // 才能用（2026-12-31 用户定）；孵化版仍落离线，方便直接开玩。
                    identityTab = when {
                        activeAccount == null -> if (Brand.isPreview) IDENTITY_OFFLINE else IDENTITY_MS
                        activeAccount!!.isYggdrasil -> IDENTITY_AUTH
                        else -> IDENTITY_MS
                    }
                }
            }
        }
        // 先起 Java 探测，再扫目录：两者互不依赖，探测要跑注册表查询和若干个 java 进程，
        // 串起来就是「打开启动器 → 先等实例列表、再等 Java 行出现」，两个进度条一前一后。
        // detectJava 内部本来就 scope.launch 立即返回，把顺序换过来就等于让它们并行。
        detectJava()
        if (rootText.isNotBlank()) rescan()
    }

    // 副页面关掉后重扫一次：登记 / 新建 / 删除都发生在那边，这一页的 registered 需要跟上。
    // 同时把设置重读一遍：用户很可能刚在「设置 → 账号」里填了 Client ID，不重读的话
    // 启动按钮会一直灰着，非得重启程序才认。
    LaunchedEffect(refreshTick, identityTick) {
        if (refreshTick > 0 || identityTick > 0) {
            val settingsRepository = backend.settings
            if (settingsRepository != null) {
                val stored = withContext(Dispatchers.IO) { runCancellableCatching { settingsRepository.load() }.getOrNull() }
                if (stored != null) {
                    val savedRoot = stored.defaultGameRoot.trim()
                    settingsRoot = savedRoot
                    // 直调请求在场时目录由它定（见 directLaunchRoot），不跟全局，防把临时目录盖回去。
                    if (directLaunchRoot?.trim().isNullOrBlank() && savedRoot.isNotBlank() && savedRoot != rootText.trim()) rootText = savedRoot
                    gameLanguage = stored.gameLanguage
                    defaultMemoryMb = MemoryDefaults.resolve(stored.defaultMemoryMb, stored.defaultMemoryAuto, SystemMemory.totalMb)
                    val saved = withContext(Dispatchers.IO) {
                        runCancellableCatching { backend.accounts?.list() }.getOrNull().orEmpty()
                    }
                    accountList = saved
                    val wanted = stored.activeAccountUuid
                    activeAccount = if (wanted.isBlank()) null else saved.firstOrNull { AccountBootstrap.matches(it, wanted) }
                    identityTab = when {
                        activeAccount == null -> if (Brand.isPreview) IDENTITY_OFFLINE else IDENTITY_MS
                        activeAccount!!.isYggdrasil -> IDENTITY_AUTH
                        else -> IDENTITY_MS
                    }
                    if (activeAccount == null && offlineUuid == savedOfflineUuid && offlineUuidCustom == savedOfflineUuid.isNotBlank()) {
                        offlineUuid = stored.offlineUuid
                        savedOfflineUuid = stored.offlineUuid
                        offlineUuidCustom = stored.offlineUuid.isNotBlank()
                    }
                }
            }
            // 2026-12-26 BF-12：点「直接调用」时 App 同时改 launchRequestKey 并 closeOverlay（refreshTick++），
            // 两路 LaunchedEffect 各自 rescan() 会互相覆盖选中项 —— 这一路若用旧 selected 作 previous，
            // 会把点名的那条冲掉，随后 launchRequestKey 那一路的 selected == wanted 检查失败、不启动。
            // 这里点名优先：跟 launchRequestKey / pendingAutoLaunchKey / focusKey 走。
            val wanted = launchRequestKey?.takeIf { it.isNotBlank() }
                ?: pendingAutoLaunchKey?.takeIf { it.isNotBlank() }
                ?: focusKey
            if (rootText.isNotBlank()) rescan(preferredKey = wanted)
        }
    }

    // 选中实例后按游戏版本要求挑一个主版本正好匹配的 Java；没有就不选，由界面提示缺什么。
    // 挑法统一交给 [JavaRecommender]，详情页与设置页说的是同一套话，不会这页说「缺 17」那页说「没有正好是 17 的」。
    LaunchedEffect(selected?.directory, javaPhase) {
        val instance = selected ?: return@LaunchedEffect
        val list = (javaPhase as? JavaPhase.Done)?.runtimes ?: return@LaunchedEffect
        val required = GameJavaRules.requiredMajor(instance.gameVersion)
        val pick = JavaRecommender.recommend(required, list).runtime
        // 挑不到就只在「现有这份主版本还对」时保留它，否则清空 —— 界面靠 selectedJava 为空来提示缺 Java。
        selectedJava = pick ?: selectedJava?.takeIf { it.majorVersion == required }
    }

    // busy 只表示「这一页正在拉起一个进程」。
    //
    // 这里以前把「运行中」也算进去，于是只要有一个游戏在跑，整页的按钮全灰：
    // 想趁游戏跑着再开一个别的版本，或者只是想看一眼别的版本设置，都做不到。
    // 现在运行中不锁页面 —— 要防的只是同一个实例被起两次，那一条由侧栏按钮
    // （selectedRunning 非空时变成「结束这个」）和卡片上的运行中标记来挡。
    val busy = phase is LaunchPhase.Starting
    val offlineUuidInvalid = activeAccount == null && offlineUuidCustom && OfflineProfile.normalizeUuid(offlineUuid) == null

    /** 正在跑的那批（列表用来给卡片打「运行中」标记、侧栏用来显示「共 N 个」）。 */
    val runningEntries = remember(runningTick) { runningGames.all() }
    /** 当前选中这一版的运行记录；非空时左栏按钮改成「结束这个」。 */
    val selectedRunning = remember(runningTick, selected?.directory) {
        selected?.let { runningGames.get(instanceKey(it)) }
    }

    val requiredMajor = selected?.let { GameJavaRules.requiredMajor(it.gameVersion) }
    val merged = mergeInstances(registered, scanned?.instances.orEmpty(), scanned?.libraryVersions.orEmpty())
    // 本机有没有这一版要的 Java，统一问 JavaRecommender：它把「本机已有优先、没有再看能不能下」
    // 这一套判断收在一处，界面只负责把结论转成人话。
    val recommendation = JavaRecommender.recommend(
        requiredMajor = requiredMajor,
        runtimes = (javaPhase as? JavaPhase.Done)?.runtimes.orEmpty(),
    )
    val exactJava = recommendation.runtime

    // PCL 的启动页是左栏选版本 + 大号启动按钮、右栏放设置与日志（PageLaunchLeft.xaml）。
    // 照这个分法：左栏回答「现在要启动哪一个」，右栏回答「启动过程中与之后发生了什么」。
    // 浮层要盖住整页，所以外面套一层 Box；它只在「正在启动」时出现，跑起来就撤掉。
    Box(Modifier.fillMaxSize()) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Space.LG)) {
        LaunchSidePanel(
            selected = selected,
            busy = busy,
            running = selectedRunning != null,
            /** 这一轮里一共有几个进程在跑（含别的版本）。 */
            runningCount = runningEntries.size,
            stageText = stageText,
            username = username,
            onUsernameChange = { username = it },
            offlineUuid = offlineUuid,
            onOfflineUuidChange = { offlineUuid = it },
            offlineUuidCustom = offlineUuidCustom,
            onOfflineUuidCustomChange = { checked ->
                offlineUuidCustom = checked
                if (checked && offlineUuid.isBlank()) {
                    offlineUuid = OfflineProfile.uuidFor(username.trim().ifBlank { "Dev" })
                }
            },
            inlineBusy = ext.externalBusy,
            inlineExternalContent = {
                ExternalLoginForm(
                    state = ext,
                    busy = busy,
                    title = strings[UiText.ACCOUNT_EXTERNAL_TITLE],
                    hint = strings[UiText.LAUNCH_EXTERNAL_INLINE_HINT],
                    onLogin = { loginExternalInline() },
                )
            },
            accountList = accountList,
            activeAccount = activeAccount,
            onPickIdentity = { pickIdentity(it) },
            identityTab = identityTab,
            onIdentityTab = { identityTab = it },
            shell = backend?.systemShell,
            onSideNotice = { notice = it },
            msLogin = MicrosoftLoginUiState(
                loggingIn = msLoggingIn,
                grant = msGrant,
                remaining = msRemaining,
                onLogin = { loginMicrosoft() },
                onCancel = { cancelMicrosoftLogin() },
            ),
            onOpenAccountPage = onOpenAccountPage,
            // 选中的这一版已经在跑时，主按钮不能再拉一次：同一个实例起两份会互抢存档目录。
            // 这时左栏下方那颗「结束这个版本的游戏」就是这一版唯一的主动作。
            canLaunch = selected != null && selectedJava != null && selectedRunning == null && !checkingModsBeforeLaunch && !offlineUuidInvalid && !ext.externalBusy,
            // 「按钮是灰的，为什么」——以前只在折叠块里才看得到缺 Java，用户以为是要先填 clientId。
            blockedHint = when {
                selected == null -> strings[UiText.LAUNCH_BLOCK_NO_SELECTION]
                // 已经跑起来的那一版不再重复说明缺什么：此刻按钮灰的原因是「它在跑」，
                // 再讲一遍 Java 或应用 ID 会把人引到错的方向。要结束就点下面的按钮。
                selectedRunning != null -> ""
                offlineUuidInvalid -> strings[UiText.LAUNCH_OFFLINE_UUID_INVALID]
                ext.externalBusy -> ext.externalStep.ifBlank { strings[UiText.ACCOUNT_SIGNING_IN] }
                selectedJava != null -> ""
                // 刚进页面时 Java 还在探测、自动挑选还没发生：这时说「缺 Java」是误报，先等等
                javaPhase is JavaPhase.Detecting || javaPhase is JavaPhase.Idle -> ""
                requiredMajor == null -> strings.javaMajorUnknownHint(true)
                (javaPhase as? JavaPhase.Done)?.runtimes?.isEmpty() == true ->
                    strings.javaNoRuntimeHint(true)
                // 推荐已经说「本机有」，但挑选那一步还没跑（换实例后的同一帧）：
                // 这时说「缺 Java」是误报，等一下就好。
                recommendation.ready -> strings.javaPreparingLine(requiredMajor)
                // 说法统一由 JavaRecommender 给：它知道本机到底是没有、还是官方清单也没有这一版。
                else -> strings.javaAdviceHint(JavaRecommender.describe(recommendation, strings), true)
            },
            onLaunch = { launchGame() },
            onStop = { stopAskKey = null; stopAsk = true },
        )
        // 右列各区块之间用 LG（24dp）：标题/版本区/折叠块/直连/日志是不同职责的块，
        // 12dp 挤在一起分不出区（2026-12-31 真窗口走查反馈「有间隙会好一些」）。
        // 右列容器套一张与左栏对称的 surfaceVariant 卡。
        val rightBody: @Composable (Modifier) -> Unit = { mod ->
            Column(
                mod.fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Space.LG),
            ) {
            PageTitleBlock(
                title = strings[UiText.PAGE_LAUNCH],
                description = strings[UiText.LAUNCH_INTRO],
                strings = strings,
            )

            // 实例卡片网格。
            // 以前主区是一路往下的表单：目录、Java、直连、日志，用户点「启动」之前要先往下滚。
            // 现在主区回答「盘上有哪些版本、今天玩哪一个」，点一张卡就选定它。
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (merged.isEmpty()) strings[UiText.LAUNCH_TITLE_VERSION] else strings.versionCountLine(merged.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = onOpenSelect, enabled = !busy) { Text(strings[UiText.LAUNCH_MANAGE]) }
            }
            if (merged.isEmpty()) {
                SectionHint(strings.emptyRootHintLine(true))
            } else {
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.MD),
                    verticalArrangement = Arrangement.spacedBy(Space.MD),
                ) {
                    merged.forEach { instance ->
                        val selectedKey = selected?.let { instanceKey(it) }
                        InstanceTile(
                            instance = instance,
                            // 卡片上要写「这一版实际会用多少」：跟随默认的实例，自己存的数不生效，
                            // 直接写 instance.memoryMb 会和设置页里的默认值对不上。
                            effectiveMemoryMb = Instance.effectiveMemoryMb(instance, defaultMemoryMb),
                            selected = selectedKey != null && instanceKey(instance) == selectedKey,
                            // 「这个版本正在跑」跟页面无关，是进程的事实：从这张表读，
                            // 不从这一页的 phase 读 —— 后者只记得「最近一次由这一页起的那个」。
                            running = runningGames.isRunning(instanceKey(instance)),
                            enabled = !busy,
                            onClick = {
                                val key = instanceKey(instance)
                                if (selectedKey != key) {
                                    onQuickTargetInputChange("")
                                    onQuickWorldInputChange("")
                                }
                                selected = instance
                                onInstanceSelected(key)
                            },
                            onOpenSetup = { onOpenSetup(instance) },
                            onStop = { stopAskKey = instanceKey(instance); stopAsk = true },
                            onTogglePin = { togglePin(instance) },
                        )
                    }
                }
            }
            // 游戏目录与 Java 收成一个可折叠的块：HTML 预览里启动页主区就是「版本卡片 + 直连 + 日志」，
            // 这两项属于「一次配好就不再动」的设置，铺在卡片下面会把卡片挤下去。
            // 折叠不是删除 —— 换目录、补 Java 仍然在这一页，只是要点一下才展开。
            TextButton(onClick = { showAdvanced = !showAdvanced }, enabled = !busy) {
                Text(
                    if (showAdvanced) {
                        strings[UiText.LAUNCH_ADV_COLLAPSE]
                    } else {
                        strings[UiText.LAUNCH_ADV_EXPAND]
                    },
                )
            }

            // 直调把目录临时切到了被调实例所在的游戏根：说清楚这是本次的事，全局没动；
            // 目录与全局一致（用户切回来/刷新拉回）时这行就不出现。
            if (settingsRoot.isNotBlank() && instanceDirectoryKey(rootText.trim()) != instanceDirectoryKey(settingsRoot)) {
                Text(
                    strings[UiText.LAUNCH_DIRECT_ROOT_NOTE],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (showAdvanced) {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(Space.MD),
                ) {
                // 目录：一处目录决定左栏能选到哪些实例，所以留在内容区顶部而不是左栏。
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.MD),
                ) {
                    OutlinedTextField(
                        value = rootText,
                        onValueChange = { rootText = it },
                        modifier = Modifier.weight(1f),
                        label = { Text(strings[UiText.INSTANCE_ROOT_LABEL]) },
                        singleLine = true,
                        enabled = !busy,
                    )
                    OutlinedButton(
                        onClick = {
                            pickDirectory(backend.filePickers, strings[UiText.INSTANCE_PICK_ROOT_TITLE], rootText, strings = strings) { notice = it }
                                ?.let {
                                    rootText = it.text
                                    rememberGameRoot(it.text)
                                    scope.launch { rescan() }
                                }
                        },
                        enabled = !busy,
                    ) { Text(strings[UiText.INSTANCE_PICK]) }
                    Button(onClick = { rememberGameRoot(rootText); scope.launch { rescan() } }, enabled = !busy) {
                        Text(strings[UiText.INSTANCE_SCAN])
                    }
                }
                // Java 运行时
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.MD),
                ) {
                    Text(
                        strings[UiText.LAUNCH_JAVA_TITLE],
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.weight(1f))
                    if (requiredMajor != null) {
                        Text(
                            strings.javaRequiredLine(requiredMajor),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val installing = javaPhase as? JavaPhase.Installing
                    if (requiredMajor != null && exactJava == null && javaPhase is JavaPhase.Done && !busy) {
                        Button(onClick = { installJava() }, enabled = installing == null) {
                            Text(
                                if (installing != null) {
                                    strings[UiText.LAUNCH_JAVA_INSTALLING]
                                } else {
                                    strings.javaInstallButton(requiredMajor)
                                },
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { detectJava() },
                        enabled = javaPhase !is JavaPhase.Detecting && installing == null && !busy,
                    ) {
                        Text(
                            if (javaPhase is JavaPhase.Detecting) {
                                strings[UiText.LAUNCH_JAVA_DETECTING]
                            } else {
                                strings[UiText.LAUNCH_JAVA_REDETECT]
                            },
                        )
                    }
                }

                when (val current = javaPhase) {
                    is JavaPhase.Idle -> SectionHint(strings[UiText.LAUNCH_JAVA_NOT_DETECTED])
                    is JavaPhase.Detecting -> SectionHint(strings[UiText.LAUNCH_JAVA_DETECTING_HINT])
                    is JavaPhase.Installing -> SectionHint(
                        strings.javaProgressLine(current.detail, (current.fraction * 100f).toInt()),
                    )
                    is JavaPhase.Failed -> SectionHint(
                        strings.failureLine(
                            strings[
                                if (current.duringInstall) {
                                    UiText.LAUNCH_FAIL_JAVA_INSTALL
                                } else {
                                    UiText.LAUNCH_FAIL_JAVA_DETECT
                                }
                            ],
                            current.message,
                        ),
                        error = true,
                    )
                    is JavaPhase.Done -> {
                        if (current.runtimes.isEmpty()) {
                            SectionHint(strings[UiText.LAUNCH_JAVA_NONE], error = true)
                        } else {
                            if (requiredMajor != null && current.runtimes.findExactMajor(requiredMajor) == null) {
                                SectionHint(strings.javaMissingExactLine(requiredMajor), error = true)
                            }
                            LazyColumn(
                                Modifier.fillMaxWidth().heightIn(max = 110.dp),
                                verticalArrangement = Arrangement.spacedBy(Space.SM),
                            ) {
                                items(current.runtimes, key = { it.path }) { runtime ->
                                    JavaRow(
                                        runtime = runtime,
                                        selected = runtime.path == selectedJava?.path,
                                        recommended = runtime.majorVersion == requiredMajor,
                                        enabled = !busy,
                                        onClick = { selectedJava = runtime },
                                    )
                                }
                            }
                        }
                    }
                }

                }
            }
            // 新闻卡片（H20）：自「更多 → 新闻」迁到主页信息区；关闭/收起时不联网。
            NewsCard(
                backend = backend,
                showNews = showNews,
                collapsed = newsCollapsed,
                onCollapsedChange = onNewsCollapsedChange,
                translateEnabled = translateNews,
                translateTargetLanguage = translateTargetLanguage,
                translator = newsTranslator,
            )
            // 直连：联机页点「直接进」会填到这里，也可以手填
            Row(
                Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                OutlinedTextField(
                    value = quickTargetInput,
                    onValueChange = { onQuickTargetInputChange(it.trim()) },
                    modifier = Modifier.weight(1f),
                    label = { Text(strings[UiText.LAUNCH_QUICK_SERVER_LABEL]) },
                    singleLine = true,
                    enabled = !busy,
                    supportingText = {
                        Text(
                            if (quickTargetInput.isBlank()) {
                                strings[UiText.LAUNCH_QUICK_SERVER_HINT]
                            } else {
                                strings[UiText.LAUNCH_QUICK_SERVER_SET]
                            },
                        )
                    },
                )
                if (quickTargetInput.isNotBlank()) {
                    OutlinedButton(onClick = { onQuickTargetInputChange("") }, enabled = !busy) {
                        Text(strings[UiText.INSTANCE_SEARCH_CLEAR])
                    }
                }
            }
            if (quickTargetInput.isNotBlank() && !quickSupported) {
                SectionHint(strings[UiText.LAUNCH_QUICK_SERVER_FALLBACK])
            }

            // 存档页点「启动进这个世界」带过来的选择。只在这一行说明它现在生效，
            // 给一个清空的口子 —— 否则下次点启动还会闷头进那个世界。
            if (quickWorldInput.isNotBlank()) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.MD),
                ) {
                    Text(
                        strings.quickWorldLine(quickWorldInput),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedButton(onClick = { onQuickWorldInputChange("") }, enabled = !busy) {
                        Text(strings[UiText.LAUNCH_QUICK_WORLD_CLEAR])
                    }
                }
                if (!worldSupported) {
                    SectionHint(strings[UiText.LAUNCH_QUICK_WORLD_UNSUPPORTED])
                }
                if (quickTargetInput.isNotBlank()) {
                    // 两个都给的时候 core 按「存档优先」只进存档（见 LaunchPlanner.plan）。
                    // 界面上说清楚，否则用户会以为直连那栏坏了。
                    SectionHint(strings[UiText.LAUNCH_QUICK_WORLD_WINS])
                }
            }

            StatusLine(phase = phase, stageText = stageText, menuReached = menuReached)

            // 自动备份的结果：只占一行。失败用 error 色（这时通常是备份目录被占住、
            // 或者磁盘满了），成功用 onSurfaceVariant 而不是主色 —— 它不是需要被注意的消息。
            if (autoBackupNotice.isNotBlank()) {
                Text(
                    autoBackupNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (autoBackupNotice.startsWith(strings[UiText.LAUNCH_BACKUP_FAILED])) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            // 崩溃报告：退出后才有，读不到就不占位置
            (phase as? LaunchPhase.Exited)?.crash?.let { crash ->
                CrashCard(
                    crash = crash,
                    instanceDir = selected?.let { parsePath(it.directory) },
                    shell = backend.systemShell,
                    onNotice = { notice = it },
                )
            }

            // 日志
            //
            // 过滤只影响「露不露面」，不动原文：复制出去、导出出去的都是游戏自己写的那几行。
            // 三个集合都按 logs.size 重算 —— logs 是 SnapshotStateList，只追加，size 变了内容才可能变。
            val visibleLogs = remember(logs.size, logQuery) { LogFilter.filter(logs, logQuery) }
            val logTally = remember(logs.size) { LogFilter.tally(logs) }
            val logSources = remember(logs.size) { LogFilter.sources(logs) }
            var logsExpanded by remember { mutableStateOf(false) }
            LaunchedEffect(logs.isNotEmpty()) { if (logs.isNotEmpty()) logsExpanded = true }
            if (!logsExpanded) {
                Surface(
                    Modifier.fillMaxWidth().clickable { logsExpanded = true },
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        logHeaderText(logQuery, visibleLogs.size, logs.size, strings) + "  ▸",
                        Modifier.padding(horizontal = Space.MD, vertical = Space.SM),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.XS),
            ) {
                Text(
                    logHeaderText(logQuery, visibleLogs.size, logs.size, strings) + "  ▾",
                    Modifier.clickable { logsExpanded = false },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = {
                        // 筛过之后复制的是筛出来的那些行，label 得跟着变 ——
                        // 只说「日志」会让人以为拿到的是全量。
                        val label = strings[
                            if (logQuery.isActive) UiText.LAUNCH_LOG_FILTERED else UiText.LAUNCH_LOG_ALL
                        ]
                        notice = copyToClipboard(
                            backend.systemShell,
                            visibleLogs.joinToString("\n"),
                            label,
                            strings,
                        )
                    },
                    enabled = visibleLogs.isNotEmpty(),
                ) { Text(strings[UiText.LAUNCH_COPY]) }
                TextButton(
                    onClick = {
                        notice = exportLogs(selected?.let { File(it.directory) }, visibleLogs, logQuery, strings)
                    },
                    enabled = visibleLogs.isNotEmpty() && selected != null,
                ) { Text(strings[UiText.LAUNCH_EXPORT]) }
                TextButton(
                    onClick = {
                        // 只清这一页显示的日志；磁盘上的日志文件要清走 → 工具箱「清理游戏垃圾」。
                        logs.clear()
                        logQuery = LogFilter.Query()
                        notice = strings[UiText.LAUNCH_LOG_CLEARED]
                    },
                    enabled = logs.isNotEmpty(),
                ) { Text(strings[UiText.LAUNCH_LOG_CLEAR]) }
                TextButton(
                    onClick = { notice = openCrashDir(backend.systemShell, selected?.let { parsePath(it.directory) }, strings) },
                    enabled = selected != null,
                ) { Text(strings[UiText.LAUNCH_OPEN_CRASH_DIR]) }
            }
            NoticeFade(notice) { shown ->
                Text(
                    shown,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (logs.isNotEmpty()) {
                LogFilterBar(
                    query = logQuery,
                    sources = logSources,
                    tally = logTally,
                    onChange = { logQuery = it },
                )
            }

            // 固定高度而不是 weight(1f)：外层已经是可滚动 Column，weight 在滚动容器里拿不到
            // 有界高度；日志列表本身用 LazyColumn，也必须有个确定的上界才能滚动。
            Surface(
                Modifier.fillMaxWidth().height(240.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
            ) {
                if (visibleLogs.isEmpty()) {
                    Column(Modifier.fillMaxSize().padding(Space.MD)) {
                        Text(
                            logEmptyAfterFilterText(logQuery, strings),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    AutoScrollLogList(
                        itemCount = visibleLogs.size,
                        modifier = Modifier.fillMaxSize().padding(Space.MD),
                    ) {
                        items(visibleLogs) { line ->
                            // 2026-12-26 回执 BF-14：日志长短不一，折行一变整块就在左右晃；
                            // 一行一条、放不下省略号，不再重排。
                            Text(
                                line,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
            }
        }
        }
        Surface(
            Modifier.weight(1f).fillMaxHeight(),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
        ) {
            rightBody(Modifier.fillMaxHeight().padding(Space.MD))
        }
    }
        // 弹窗里每条缺前置先问一遍禁用清单：前置只是被停用时按钮换成「启用它」。
        // 扫 mods 目录是 IO，放协程里算；问题列表一变（装完/启用完）就重算，按钮跟着换。
        LaunchedEffect(pendingLaunchIssues) {
            val target = pendingLaunchInstance
            missingEnableOptions = if (target == null || pendingLaunchIssues.isEmpty()) {
                emptyMap()
            } else {
                withContext(Dispatchers.IO) {
                    val modsDir = ModScanner.modsDir(InstanceLayouts.of(target).gameDir)
                    pendingLaunchIssues.mapNotNull { issue ->
                        ModQuickFix.enableOptionFor(modsDir, issue)?.let { issue.dependencyId.lowercase() to it }
                    }.toMap()
                }
            }
        }
        if (repairPrompt) {
        val failing = selected
        val failedPhase = phase as? LaunchPhase.Failed
        AlertDialog(
            onDismissRequest = { if (!repairingInstance) repairPrompt = false },
            title = { Text(strings[UiText.LAUNCH_REPAIR_TITLE]) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    failedPhase?.let {
                        Text(strings.failureLine(strings[UiText.LAUNCH_FAIL_LAUNCH], it.message), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(strings[UiText.LAUNCH_REPAIR_HINT], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (repairNotice.isNotBlank()) {
                        Text(
                            repairNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (repairNoticeError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (failing == null || repairingInstance) return@TextButton
                        repairingInstance = true
                        repairNotice = ""
                        repairNoticeError = false
                        scope.launch {
                            try {
                                val layout = InstanceLayouts.of(failing)
                                val diag = withContext(Dispatchers.IO) {
                                    InstanceRepair.diagnose(layout.gameDir, failing, strings, failing.javaPath)
                                }
                                if (diag.issues.isEmpty()) {
                                    repairNotice = strings[UiText.LAUNCH_REPAIR_NO_ISSUES]
                                    repairNoticeError = true
                                } else {
                                    val done = InstanceRepair.repair(
                                        gameDir = layout.gameDir,
                                        instance = failing,
                                        strings = strings,
                                        manifestCacheFile = backend?.configFiles?.manifestCache,
                                        javaPath = failing.javaPath,
                                    )
                                    when (done) {
                                        is Outcome.Ok -> {
                                            val report = done.value
                                            val remaining = report.remaining.size
                                            repairNotice = if (report.ok) {
                                                strings[UiText.LAUNCH_REPAIR_DONE]
                                            } else {
                                                strings.launchRepairPartial(remaining)
                                            }
                                            repairNoticeError = !report.ok
                                        }
                                        is Outcome.Failed -> {
                                            repairNotice = strings.failureLine(strings[UiText.LAUNCH_REPAIR_TITLE], done.reason.message)
                                            repairNoticeError = true
                                        }
                                        Outcome.Cancelled -> Unit
                                    }
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                repairNotice = strings.failureLine(strings[UiText.LAUNCH_REPAIR_TITLE], e.message ?: e.javaClass.simpleName)
                                repairNoticeError = true
                            } finally {
                                repairingInstance = false
                            }
                        }
                    },
                    enabled = failing != null && !repairingInstance,
                ) {
                    Text(if (repairingInstance) strings[UiText.LAUNCH_REPAIR_BUSY] else strings[UiText.LAUNCH_REPAIR_BTN])
                }
            },
            dismissButton = {
                TextButton(onClick = { repairPrompt = false }, enabled = !repairingInstance) {
                    Text(strings[UiText.LAUNCH_REPAIR_IGNORE])
                }
            },
        )
    }

    if (stopAsk) {
        AlertDialog(
            onDismissRequest = { stopAsk = false },
            title = { Text(strings[UiText.LAUNCH_STOP_CONFIRM_TITLE]) },
            text = { Text(strings[UiText.LAUNCH_STOP_CONFIRM_BODY]) },
            confirmButton = {
                TextButton(onClick = {
                    stopAsk = false
                    stopGame(stopAskKey)
                }) { Text(strings[UiText.LAUNCH_STOP_GAME]) }
            },
            dismissButton = {
                TextButton(onClick = { stopAsk = false }) { Text(strings[UiText.APP_RUNNING_LATER]) }
            },
        )
    }

    if (pendingLaunchIssues.isNotEmpty()) {
            AlertDialog(
                onDismissRequest = {
                    if (fixingMissingDeps) return@AlertDialog
                    pendingLaunchIssues = emptyList()
                    pendingLaunchInstance = null
                    pendingLaunchJava = null
                    missingFixStatus = ""
                    missingFixFailed = false
                    missingUpgradeOffer = null
                    missingUpgradeNotice = ""
                },
                title = { Text(strings.modLaunchCompatibilityTitle) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                        Text(strings.modLaunchCompatibilityBody)
                        pendingLaunchIssues.forEach { issue ->
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Space.SM),
                            ) {
                                Text(
                                    modCompatibilityIssueText(strings, issue),
                                    modifier = Modifier.weight(1f),
                                )
                                if (issue.kind == ModCompatibilityIssueKind.MISSING_DEPENDENCY ||
                                    issue.kind == ModCompatibilityIssueKind.VERSION_MISMATCH
                                ) {
                                    val enable = if (issue.kind == ModCompatibilityIssueKind.MISSING_DEPENDENCY) {
                                        missingEnableOptions[issue.dependencyId.lowercase()]
                                    } else {
                                        null
                                    }
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                when {
                                                    enable != null -> enableDisabledDependency(enable.fileName)
                                                    issue.kind == ModCompatibilityIssueKind.VERSION_MISMATCH ->
                                                        upgradeMismatchedDependency(issue.dependencyId, issue.requiredRange)
                                                    else -> installMissingDependencies(listOf(issue.dependencyId))
                                                }
                                            }
                                        },
                                        enabled = !fixingMissingDeps,
                                    ) {
                                        Text(
                                            strings[
                                                when {
                                                    enable != null -> UiText.MOD_LAUNCH_ENABLE_MISSING
                                                    issue.kind == ModCompatibilityIssueKind.VERSION_MISMATCH ->
                                                        UiText.MOD_LAUNCH_UPGRADE_MISSING
                                                    else -> UiText.MOD_LAUNCH_INSTALL_MISSING
                                                }
                                            ],
                                        )
                                    }
                                }
                            }
                        }
                        if (missingFixStatus.isNotBlank()) {
                            Text(
                                missingFixStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (missingFixFailed) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        val offer = missingUpgradeOffer
                        if (offer != null) {
                            offer.availableVersions.forEach { version ->
                                Text(
                                    strings.modDepUpgradeVersionLine(
                                        version.versionNumber,
                                        version.releaseType,
                                        version.fileName,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                                TextButton(
                                    enabled = !fixingMissingDeps,
                                    onClick = {
                                        missingUpgradeNotice = shellNotice(
                                            openUrl(backend?.systemShell, offer.versionsUrl, strings),
                                            strings.modsDepUpgradeLinkOpened(offer.versionsUrl),
                                            strings,
                                        )
                                    },
                                ) { Text(strings[UiText.MOD_LAUNCH_OPEN_DEP_VERSIONS]) }
                                TextButton(
                                    enabled = !fixingMissingDeps,
                                    onClick = {
                                        missingUpgradeNotice = shellNotice(
                                            copyText(backend?.systemShell, offer.versionsUrl, strings),
                                            strings.modsDepUpgradeLinkCopied(offer.versionsUrl),
                                            strings,
                                        )
                                    },
                                ) { Text(strings[UiText.MOD_LAUNCH_COPY_DEP_VERSIONS]) }
                            }
                            if (missingUpgradeNotice.isNotBlank()) {
                                Text(
                                    missingUpgradeNotice,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.XS)) {
                        TextButton(enabled = !fixingMissingDeps, onClick = {
                            val target = pendingLaunchInstance
                            val java = pendingLaunchJava
                            pendingLaunchIssues = emptyList()
                            pendingLaunchInstance = null
                            pendingLaunchJava = null
                            missingFixStatus = ""
                            missingFixFailed = false
                            missingUpgradeOffer = null
                            missingUpgradeNotice = ""
                            if (target != null) {
                                launchCancelRequested = false
                                startLaunch(target, java)
                            }
                        }) { Text(strings.modLaunchAnyway) }
                    }
                },
                dismissButton = {
                    TextButton(enabled = !fixingMissingDeps, onClick = {
                        pendingLaunchIssues = emptyList()
                        pendingLaunchInstance = null
                        pendingLaunchJava = null
                        missingFixStatus = ""
                        missingFixFailed = false
                        missingUpgradeOffer = null
                        missingUpgradeNotice = ""
                    }) { Text(strings[UiText.INSTANCE_CANCEL]) }
                },
            )
        }
        if (phase is LaunchPhase.Starting) {
            LaunchOverlay(
                instanceName = selected?.name.orEmpty(),
                stageText = stageText,
                fraction = stageFraction,
                cancelPending = launchCancelRequested,
                onCancel = {
                    launchCancelRequested = true
                },
            )
        }
    }
}

private const val MAX_VISIBLE_LINES = 500

/** 「一个 Java 都没有」时默认装哪个主版本。17 是 1.18–1.20.4 的要求，也是整合包最常用基线；25 只对 1.21.9+ 有用。 */
private const val DEFAULT_JAVA_MAJOR = 17

/**
 * 允许报告比启动时刻早一点：文件系统时间戳精度、以及崩溃写盘到进程真正退出之间的几十毫秒。
 * 取 5 秒 —— 比它早的报告一定来自更早的一次启动。
 */
private const val CRASH_MTIME_SLACK_MS = 5_000L

/** 复制到剪贴板；失败不抛，返回一行提示。空串就地说明，不去打扰系统剪贴板。 */
private fun copyToClipboard(
    shell: SystemShell?,
    text: String,
    label: String,
    strings: UiStrings = UiStringsZhCn,
): String {
    if (text.isBlank()) return strings.copyEmptyLine(label)
    return shellNotice(copyText(shell, text, strings), strings.copiedLine(label, text.length), strings)
}

/**
 * 导出日志到实例目录下 logs/platypus-时间.log，返回一行提示。
 *
 * [query] 只用来在提示里说清「导出的是筛出来的那部分」——筛过之后导出的**不是全量**，
 * 不说清楚的话，用户拿这份日志去问人，对方看到的东西比现场少一截。
 */
private fun exportLogs(
    instanceDir: File?,
    logs: List<String>,
    query: LogFilter.Query = LogFilter.Query(),
    strings: UiStrings = UiStringsZhCn,
): String {
    if (instanceDir == null) return strings[UiText.LAUNCH_EXPORT_NO_INSTANCE]
    if (logs.isEmpty()) return strings[UiText.LAUNCH_EXPORT_EMPTY]
    val dir = File(instanceDir, "logs")
    if (!dir.exists() && !dir.mkdirs()) {
        return strings.failureLine(strings[UiText.LAUNCH_FAIL_MKDIR], dir.absolutePath)
    }
    val name = "platypus-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".log"
    val target = File(dir, name)
    return runCatching {
        target.writeText(logs.joinToString("\n"), Charsets.UTF_8)
        logExportNote(query, logs.size, target.absolutePath, strings)
    }.getOrElse { strings.failureLine(strings[UiText.LAUNCH_FAIL_EXPORT], it.message ?: it.javaClass.simpleName) }
}

/** 打开实例目录下的 crash-reports/；目录不存在时先不创建，直接提示。 */
private fun openCrashDir(
    shell: SystemShell?,
    instanceDir: FsPath?,
    strings: UiStrings = UiStringsZhCn,
): String {
    if (instanceDir == null) return strings[UiText.LAUNCH_CRASH_NO_INSTANCE]
    // 不先探目录在不在：探存在性要平台层，界面没有那个能力；而 openFolder 失败时
    // 本来就会带一句原因回来，比在这里猜更准（没崩过就是这个原因）。
    val dir = CrashReports.dirOf(instanceDir)
    return shellNotice(openFolder(shell, dir, strings), strings.openedLine(dir.text), strings)
}

private fun formatStamp(millis: Long): String =
    LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis), java.time.ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("MM-dd HH:mm:ss"))

private fun humanBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> String.format("%.1f KB", bytes / 1024.0)
    else -> bytes.toString() + " B"
}

/** Java 探测的四种状态；探测失败不能当成「没有 Java」。 */
private sealed interface JavaPhase {
    data object Idle : JavaPhase
    data object Detecting : JavaPhase
    data class Done(val runtimes: List<JavaRuntime>) : JavaPhase
    data class Installing(val fraction: Float, val detail: String) : JavaPhase

    /** [duringInstall] 区分「探测本机 Java 失败」与「补 Java 下载失败」——两者诱因完全不同。 */
    data class Failed(val message: String, val duringInstall: Boolean) : JavaPhase
}

/** 一次启动的生命周期。 */
private sealed interface LaunchPhase {
    data object Idle : LaunchPhase
    data object Starting : LaunchPhase
    data class Running(val pid: Long) : LaunchPhase
    /**
     * [crash] 是退出后从实例目录 crash-reports/ 里读到的最新一份报告。
     * 读不到（没装模组、Java 崩在写报告之前、目录被清理过）时保持 null，界面不显示崩溃卡片。
     */
    data class Exited(
        val code: Int,
        val diagnosis: String?,
        val reachedMenu: Boolean,
        val crash: CrashReport? = null,
    ) : LaunchPhase
    data class Failed(val message: String) : LaunchPhase
}

/** 归因用的日志尾部；界面只显示最近若干行，判定「是否进过主菜单」要更长的历史。 */
private class LogBuffer {
    private val lines = ArrayDeque<String>()

    @Synchronized
    fun add(line: String) {
        if (lines.size >= CAPACITY) lines.removeFirst()
        lines.addLast(line)
    }

    @Synchronized
    fun tail(count: Int): List<String> = lines.toList().takeLast(count)

    @Synchronized
    fun clear() = lines.clear()

    private companion object {
        const val CAPACITY = 5_000
    }
}

/**
 * 崩溃报告卡片：只显示摘要（文件、时间、Description、第一个异常），
 * 整份报告留给「打开目录」去看 —— 界面上摊开 256 KB 栈对用户没有意义。
 */
@Composable
private fun CrashCard(
    crash: CrashReport,
    instanceDir: FsPath?,
    shell: SystemShell?,
    onNotice: (String) -> Unit,
) {
    val strings = LocalUiStrings.current
    var expanded by remember(crash.file.text) { mutableStateOf(false) }
    // 报告全文只读一次：展开时读盘，之后重组、滚动都用这份缓存。
    // 原来写在 items(...) 的参数里，每重组一次就重新读一遍 256 KB。
    val reportLines = remember(crash.file.text, expanded) {
        if (expanded) CrashReports.readText(crash.file).lines() else emptyList()
    }
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(Space.MD),
            verticalArrangement = Arrangement.spacedBy(Space.XS),
        ) {
            Text(
                strings.crashTitle(crash.fileName),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                formatStamp(crash.modifiedAt) + " · " + humanBytes(crash.bytes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            if (crash.description.isNotBlank()) {
                Text(
                    "Description: " + crash.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            // 结论单独垫一层底色：报告名、时间、Description、异常名都是「证据」，
            // 只有这一句是「你该做什么」，混在灰字里玩家会直接跳过。
            if (crash.advice.isNotBlank()) {
                Surface(
                    Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        strings.crashAdviceLine(crash.advice),
                        Modifier.padding(Space.SM),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (crash.exception.isNotBlank()) {
                Text(
                    crash.exception,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.XS)) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(
                        if (expanded) {
                            strings[UiText.LAUNCH_CRASH_COLLAPSE]
                        } else {
                            strings[UiText.LAUNCH_CRASH_EXPAND]
                        },
                    )
                }
                TextButton(
                    onClick = {
                        onNotice(
                            copyToClipboard(
                                shell,
                                CrashReports.readText(crash.file),
                                strings[UiText.LAUNCH_CRASH_REPORT_FULL],
                                strings,
                            ),
                        )
                    },
                ) {
                    Text(strings[UiText.LAUNCH_CRASH_COPY_ALL])
                }
                TextButton(
                    enabled = instanceDir != null,
                    onClick = { onNotice(openCrashDir(shell, instanceDir, strings)) },
                ) { Text(strings[UiText.LAUNCH_OPEN_DIR]) }
            }
            if (expanded) {
                Surface(
                    Modifier.fillMaxWidth().heightIn(max = 220.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    LazyColumn(Modifier.fillMaxSize().padding(Space.SM)) {
                        items(reportLines.size) { index ->
                            Text(
                                reportLines[index],
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 启动中浮层，照 PCL 的 `PanLaunching` 做（`PageLaunchLeft.xaml:76-158`）。
 *
 * 为什么需要它：点「启动」之后，准备版本文件、整理 classpath、解压原生库这些步骤
 * 都要几秒到十几秒，期间界面除了按钮变灰没有任何反馈 —— 用户会以为没点着，然后连点。
 * 浮层把「现在到哪一步了」顶到屏幕中央，并顺手给一个取消入口。
 *
 * 与 PCL 的差别：那边的进度条是两列 Grid 按列宽比例画、信息区固定四行（步骤/登录方式/进度/速度），
 * 我方没有正版登录也没有下载阶段，所以只留「当前步骤」一行；进度用 LinearProgressIndicator，
 * fraction 来自 LaunchEvent.Stage 的阶段值（0.05 → 0.2 → 1.0），不是真实百分比。
 */
@Composable
private fun LaunchOverlay(
    instanceName: String,
    stageText: String,
    fraction: Float,
    cancelPending: Boolean,
    onCancel: () -> Unit,
) {
    val strings = LocalUiStrings.current
    // 遮罩挡住下面的按钮：这期间再点一次「启动」没有意义，PCL 也是把 IsHitTestVisible 关掉的。
    Box(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            Modifier.width(320.dp),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            shadowElevation = 8.dp,
        ) {
            Column(
                Modifier.fillMaxWidth().padding(Space.XL),
                verticalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                Text(
                    strings[UiText.LAUNCH_STARTING_GAME],
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (instanceName.isNotBlank()) {
                    Text(
                        instanceName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LinearProgressIndicator(
                    progress = { fraction.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics {
                            contentDescription = AccessibleNames.progress(strings[UiText.LAUNCH_STARTING_GAME], strings)
                        },
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        strings[UiText.LAUNCH_CURRENT_STEP],
                        Modifier.width(72.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stageText.ifBlank { strings[UiText.INSTANCE_STEP_IDLE] },
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        strings[UiText.LAUNCH_PROGRESS],
                        Modifier.width(72.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        (fraction.coerceIn(0f, 1f) * 100).toInt().toString() + " %",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth(), enabled = !cancelPending) {
                    Text(strings[if (cancelPending) UiText.LAUNCH_CANCEL_PENDING else UiText.LAUNCH_CANCEL])
                }
            }
        }
    }
}

@Composable
private fun StatusLine(phase: LaunchPhase, stageText: String, menuReached: Boolean) {
    val strings = LocalUiStrings.current
    val (text, color) = when (phase) {
        is LaunchPhase.Idle ->
            strings[UiText.LAUNCH_STATUS_IDLE] to MaterialTheme.colorScheme.onSurfaceVariant
        is LaunchPhase.Starting ->
            strings.statusStartingLine(stageText) to MaterialTheme.colorScheme.onSurfaceVariant
        is LaunchPhase.Running ->
            strings.statusRunningLine(phase.pid) to MaterialTheme.colorScheme.primary
        is LaunchPhase.Exited -> strings.statusExitedLine(
            phase.code,
            phase.reachedMenu || menuReached,
            phase.diagnosis,
        ) to if (phase.code == 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
        is LaunchPhase.Failed ->
            strings.failureLine(strings[UiText.LAUNCH_FAIL_LAUNCH], phase.message) to
                MaterialTheme.colorScheme.error
    }
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
}

/**
 * 启动页左栏：实例列表 + 用户名 + 内存 + 大号启动按钮。
 *
 * 为什么搬到这里：PCL 的 `PageLaunchLeft.xaml` 就是这样分的 —— 左栏回答「现在要启动哪一个」，
 * 右栏放设置与日志。我方原来是「一列往下滚的表单」，实例列表、内存、用户名、启动按钮
 * 依次排在页面中间，点启动要先往下滚一段，日志又被顶到更下面。
 *
 * 实例列表用 weight(1f) 吃掉剩余高度：实例多的时候这一栏自己滚，不会把启动按钮挤出屏幕 ——
 * 按钮必须永远在看得见的地方。
 */
/**
 * 左栏中段的滚动指示条：视口比内容矮时画在右缘（无交互，仅提示能滚），
 * 长度与位置按滚动进度；内容没超出视口时不画。桌面没有默认滚动条，
 * 窗口矮时「自定义 UUID」这类折叠入口被裁掉，用户会当成功能失效
 * （2026-12-31 真窗口走查反馈）。
 */
@Composable
private fun SideScrollIndicator(scrollState: ScrollState, modifier: Modifier = Modifier) {
    if (scrollState.maxValue <= 0) return
    BoxWithConstraints(modifier.fillMaxHeight().width(3.dp)) {
        val range = scrollState.maxValue.coerceAtLeast(1)
        val thumbFraction = scrollState.viewportSize.toFloat() / (scrollState.viewportSize + range)
        val offsetFraction = scrollState.value.toFloat() / range
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .offset(y = maxHeight * offsetFraction * (1f - thumbFraction))
                .height(maxHeight * thumbFraction)
                .background(MaterialTheme.colorScheme.outlineVariant, CircleShape),
        )
    }
}

/** 启动页微软直登的运行状态与动作；null（预览渲染）时登录按钮退回跳账号页。 */
internal class MicrosoftLoginUiState(
    val loggingIn: Boolean,
    val grant: DeviceCodeGrant?,
    val remaining: Int,
    val onLogin: () -> Unit,
    val onCancel: () -> Unit,
)

@Composable
private fun LaunchSidePanel(
    /** 当前选中的实例；null = 还没选（这一栏只剩「版本选择」可用）。 */
    selected: Instance?,
    busy: Boolean,
    running: Boolean,
    /** 这一轮里一共几个版本在跑；> 1 时左栏会多一行说明有多份进程。 */
    runningCount: Int = 0,
    stageText: String,
    username: String,
    onUsernameChange: (String) -> Unit,
    offlineUuid: String,
    onOfflineUuidChange: (String) -> Unit,
    offlineUuidCustom: Boolean,
    onOfflineUuidCustomChange: (Boolean) -> Unit,
    inlineBusy: Boolean,
    inlineExternalContent: @Composable () -> Unit,
    /** 账号文件里的全部身份；空表示一个都没登录过，只剩离线。 */
    accountList: List<StoredAccount>,
    /** 当前选中的那个；null = 离线模式。正版进游戏时用户名由会话决定，输入框就没意义了。 */
    activeAccount: StoredAccount?,
    /** 换身份：传 null 表示改回离线。写盘在调用方那边做，这里只负责画。 */
    onPickIdentity: (StoredAccount?) -> Unit,
    /** 身份三格在哪一格（IDENTITY_MS / IDENTITY_OFFLINE / IDENTITY_AUTH）。 */
    identityTab: String,
    onIdentityTab: (String) -> Unit,
    /** 「管理账号 →」要去哪里。 */
    onOpenAccountPage: () -> Unit,
    canLaunch: Boolean,
    /** 不能启动时的一句话原因（空串 = 能启动）。只用来解释按钮为什么是灰的。 */
    blockedHint: String,
    onLaunch: () -> Unit,
    onStop: () -> Unit,
    /** 复制 UUID 走系统剪贴板；预览渲染为 null 时按钮不出。 */
    shell: SystemShell? = null,
    /** 启动页提示条：复制结果的一行反馈走这里。 */
    onSideNotice: (String) -> Unit = {},
    /** 微软直登状态；null 时「登录微软账号」按钮退回跳账号页。 */
    msLogin: MicrosoftLoginUiState? = null,
) {
    val strings = LocalUiStrings.current
    val compact = rememberCompactWindow()
    Surface(
        Modifier.width(if (compact) 248.dp else 300.dp).fillMaxHeight(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
    ) {
        // 这一栏分两层：上面是可变高的内容（版本名 / 身份三格 / 图示 / 启动参数），
        // 下面是钉死的「启动游戏」。以前整栏一个 Column 从头排到底，实例少的时候
        // 按钮下面空了小半屏，点启动前手指还得往下找 —— PCL 的启动按钮永远在栏底。
        Column(
            Modifier.fillMaxHeight().padding(Space.MD),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            IdentityPicker(
                accountList = accountList,
                active = activeAccount,
                enabled = !busy && !inlineBusy,
                tab = identityTab,
                onTab = onIdentityTab,
                onPick = onPickIdentity,
                onOpenAccountPage = onOpenAccountPage,
                shell = shell,
                notice = onSideNotice,
                msLogin = msLogin,
            )
            IdentityBadge(
                tab = when {
                    activeAccount == null -> IDENTITY_OFFLINE
                    activeAccount.isYggdrasil -> IDENTITY_AUTH
                    else -> IDENTITY_MS
                },
            )
            if (!canLaunch && blockedHint.isNotBlank() && !busy) {
                SectionHint(blockedHint, error = true)
            }
            // 中段可滚动，内容顶部对齐：块与块之间固定 MD 间隙，剩余空白全部
            // 沉到账号块与底部启动按钮之间。之前试过 SpaceEvenly 把留白摊进
            // 块间（含第一块上方），内容少的空状态里「还没选版本」上方反而
            // 出现一大段空白，比集中沉底更难看（2026-12-31 真窗口走查反馈）。
            // 右缘加滚动指示条：桌面无默认滚动条，窗口矮时账号卡被裁掉一截，
            // 「自定义 UUID」这类折叠入口看不见会被当成功能失效（同日反馈）。
            val sideScroll = rememberScrollState()
            Box(Modifier.weight(1f)) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(sideScroll),
                    verticalArrangement = Arrangement.spacedBy(Space.MD),
                ) {
                    // 中段按 R6 分成两个分区：版本信息、账号（离线字段 / 第三方表单）。
                    // SpaceEvenly 的均匀留白摊在分区之间，分区内部靠 SideSection 的
                    // spacedBy(SM) 固定间隔，内容比视口高时照旧滚动。
                    SectionBlock {
                        // 当前玩的是哪一版：这一栏不再列全部实例（那是「版本选择」副页面的事），
                        // 只显示手上这一个，点「版本选择」才展开整张清单。
                        Text(
                            if (selected == null) strings[UiText.LAUNCH_NOT_SELECTED] else selected.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Text(
                            if (selected == null) {
                                strings[UiText.LAUNCH_NOT_SELECTED_HINT]
                            } else {
                                strings.leftVersionLine(
                                    selected.gameVersion,
                                    selected.loader.name,
                                    selected.loaderVersion?.takeIf { it.isNotBlank() },
                                )
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        // 认出来却装不了的加载器（现在只有 LiteLoader），在版本号下面补一句。
                        // 不补的话，用户会照着「游戏 1.12.2 · LITELOADER」去下载页找安装入口，
                        // 而下载页里根本没有 —— 找不到按钮时他默认是自己没看见，不会想到是没做。
                        // 文案在 core 的 LoaderSupport 里，与详情页那张卡同源，两处不会说岔。
                        selected?.loader?.let { LoaderSupport.sideHintOf(it, strings) }?.let { SectionHint(it) }
                    }
                    SectionBlock {
                        // 正版格未登录：登录入口放在中段账号区（2026-12-31 走查拍板
                        // 「移到这」），不在顶部身份选择器里；登录是设备码流程，
                        // 跳账号页发起，账号的增删改名仍在设置 → 账号。
                        if (activeAccount == null && identityTab == IDENTITY_MS) {
                            Button(
                                onClick = msLogin?.onLogin ?: onOpenAccountPage,
                                enabled = (!busy && !inlineBusy) && msLogin?.loggingIn != true,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(strings[UiText.LAUNCH_ID_MS_LOGIN], style = MaterialTheme.typography.bodyMedium)
                            }
                            // 直登的短码卡就地显示（2026-12-31 走查拍板「可直接登录」）：
                            // 点按钮不出页，短码、复制、重开浏览器、倒计时全在这块。
                            val grant = msLogin?.grant
                            if (msLogin?.loggingIn == true) {
                                if (grant == null) {
                                    SectionHint(strings[UiText.ACCOUNT_REQUESTING_CODE])
                                } else {
                                    Text(
                                        strings[UiText.ACCOUNT_ENTER_CODE],
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        grant.userCode,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                                        TextButton(onClick = {
                                            shell?.copyText(grant.userCode)
                                            onSideNotice(shellNotice(Outcome.Ok(Unit), strings[UiText.ACCOUNT_COPY_CODE], strings))
                                        }) { Text(strings[UiText.ACCOUNT_COPY_CODE]) }
                                        TextButton(onClick = {
                                            onSideNotice(
                                                shellNotice(
                                                    openUrl(
                                                        shell,
                                                        grant.verificationUri.ifBlank { "https://www.microsoft.com/link" },
                                                        strings,
                                                    ),
                                                    strings[UiText.ACCOUNT_PORTAL_OPENED],
                                                    strings,
                                                ),
                                            )
                                        }) { Text(strings[UiText.ACCOUNT_REOPEN_BROWSER]) }
                                    }
                                    Text(
                                        strings.accountCodeRemaining(msLogin.remaining),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    TextButton(onClick = msLogin.onCancel) {
                                        Text(strings[UiText.ACCOUNT_CANCEL_LOGIN])
                                    }
                                }
                            }
                        }
                        // 身份三格照 PCL 的 PageLaunchLeft.xaml:43-60（正版 / 离线 / 第三方 三个 MyRadioButton）。
                        // 格子上只留三个词，解释放到下面账号行里 —— 三格回答「用哪一类身份」，
                        // 具体用哪个号在下面选，不让用户在格子上先读一遍说明书。
                        // 离线字段只在「离线」格显示：正版与第三方身份的 UUID 分别
                        // 由微软 / 第三方服发放，用户无权改，摆出来只会误导
                        // （2026-12-31 真窗口走查用户拍板）。
                        OfflineIdentityFields(
                            visible = activeAccount == null && identityTab == IDENTITY_OFFLINE,
                            busy = busy,
                            username = username,
                            onUsernameChange = onUsernameChange,
                            offlineUuid = offlineUuid,
                            onOfflineUuidChange = onOfflineUuidChange,
                            offlineUuidCustom = offlineUuidCustom,
                            onOfflineUuidCustomChange = onOfflineUuidCustomChange,
                        )
                        if (identityTab == IDENTITY_AUTH) {
                            // 第三方登录表单与离线字段是两类东西，中间一条线分开；
                            Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                            inlineExternalContent()
                        }
                    }
                }
                SideScrollIndicator(sideScroll, Modifier.align(Alignment.CenterEnd))
            }
            // 大号按钮照 PCL 的 54 高：它是这一页唯一的主要动作，不该和旁边的次要按钮一样大。
            Button(
                onClick = onLaunch,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                enabled = !busy && canLaunch,
            ) {
                // 这一版在跑时按钮是灰的，文案必须跟着变：还写「启动游戏」的灰按钮，
                // 用户会以为是自己没满足什么条件，而真正的原因恰恰相反。
                Text(
                    when {
                        running -> strings[UiText.LAUNCH_BTN_RUNNING]
                        busy -> strings[UiText.LAUNCH_BTN_STARTING]
                        else -> strings[UiText.LAUNCH_BTN_LAUNCH]
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            // 运行中不再把启动按钮变灰（见调用方的 busy 说明），所以这里必须给一条
            // 明确出口：否则用户看着「启动游戏」亮着，点了会被挡回来，却不知道为什么。
            if (running) {
                OutlinedButton(onClick = onStop, modifier = Modifier.fillMaxWidth()) {
                    Text(strings[UiText.LAUNCH_BTN_STOP])
                }
                if (runningCount > 1) {
                    SectionHint(strings.runningTotalHint(runningCount))
                }
            } else if (busy) {
                OutlinedButton(onClick = onStop, modifier = Modifier.fillMaxWidth(), enabled = false) {
                    Text(strings[UiText.LAUNCH_BTN_STARTING_WAIT])
                }
                // 正在起新版、旧版还在跑：这时候最容易被忽略的就是那几份进程，
                // 一句提示比让用户自己去找卡片上的标记省事。
                if (runningCount > 0) {
                    SectionHint(strings.alsoRunningHint(runningCount))
                }
            } else if (stageText.isNotBlank()) {
                SectionHint(stageText)
            }
        }
    }
}

/**
 * 启动栏里的身份选择：
 * 上面三个横排格子「正版 / 离线 / 第三方」，点哪一格就在下面显示那一类身份的行。
 *
 * 为什么不是「一列全摆出来」：账号多了之后这一列会长到把启动按钮挤出屏幕，
 * 而九成时候只用一个号；三格的顺序是固定的，第二格永远是离线 —— 肌肉记忆比搜索快。
 *
 * 三格只切面板，不直接改身份（离线那格除外）。切到「正版」时若无脑挑第一个号，
 * 用户在只是「看看自己有哪些号」的时候就被换掉了身份，下次启动才发现登录的是别人。
 */
/**
 * 实例卡片，照 HTML 预览的 .icard：版本号 + 加载器徽标 + 一行说明 + 「版本设置」。
 *
 * 为什么不用 InstancePage 里的那张 InstanceCard：那张是「管理列表」里的条目，带删文件、
 * 移除登记这些动作；启动页这张只回答「点它就用这个版本」。
 *
 * 启动页卡片内容少，用 300dp 宽、常规 170dp / 运行中 198dp 高；同一状态的卡片对齐。
 */
@Composable
private fun InstanceTile(
    instance: Instance,
    /** 这一版实际会用多少 MB（跟随默认时是设置里的值，见 [Instance.effectiveMemoryMb]）。 */
    effectiveMemoryMb: Int,
    selected: Boolean,
    /** 这一版的进程现在还活着（见 RunningGames）。与 [selected] 是两件事：选中的不一定在跑。 */
    running: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onOpenSetup: () -> Unit,
    /** 结束这一版的进程。只在 [running] 时才会画出来。 */
    onStop: () -> Unit = {},
    /** 点卡片头部那颗星：收藏 / 取消收藏。收藏后本页也会把它排到最前（见 instanceOrder）。 */
    onTogglePin: () -> Unit = {},
) {
    val strings = LocalUiStrings.current
    val tileHeight = if (running) 198.dp else 170.dp
    Surface(
        Modifier
            .width(300.dp)
            .height(tileHeight)
            .clickable(enabled = enabled, onClick = onClick),
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            Modifier.fillMaxHeight().padding(horizontal = Space.LG, vertical = Space.MD),
            verticalArrangement = Arrangement.spacedBy(Space.XS),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        instance.gameVersion,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(Space.SM))
                    LoaderTag(instance.loader)
                    Spacer(Modifier.weight(1f))
                    // 「运行中」排在「当前」前面：已经跑起来的那一版最该被一眼看到，
                    // 用户切回来第一件事往往是「我的游戏还在不在」。
                    if (running) {
                        Text(
                            strings[UiText.LAUNCH_TAG_RUNNING],
                            Modifier
                                .background(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    RoundedCornerShape(4.dp),
                                )
                                .padding(horizontal = Space.SM, vertical = Space.XS),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(Space.SM))
                    }
                    if (selected) {
                        Text(
                            strings[UiText.LAUNCH_TAG_CURRENT],
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    // 星贴在行尾：它是「我对这一版的态度」，而旁边那排徽标
                    //（运行中 / 当前）都是机器事实 —— 靠边站才不会和它们看混。
                    Spacer(Modifier.width(Space.SM))
                    PinMark(pinned = instance.pinned, enabled = enabled, onClick = onTogglePin)
                }
                Text(
                    strings.cardLoaderLine(
                        instance.loaderLabel(strings),
                        effectiveMemoryMb,
                        instance.memoryFollowsDefault,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    instance.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // 「上次玩」只在真玩过的时候占一行：新装的实例还没启动过，
                // 每张卡都挂一句「还没启动过」只是噪声，用户需要知道的是哪些是最近玩的。
                if (instance.lastPlayedAt > 0L) {
                    Text(
                        strings.cardLastPlayedLine(lastPlayedText(instance.lastPlayedAt, strings = strings)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            // 「版本设置」= 这个版本的详情：内存、JVM 参数、Mod / 资源包 / 光影都在那个面板里，
            // 所以启动页这边不再单开「版本选择」副页面入口（主区的「管理版本…」已经管这件事）。
            // 版本在跑时，「版本设置」旁边再多一个「结束」：用户在图上看得出哪一版在跑，
            // 就必然想就地把它关掉，否则得先去左栏选中它、再点左栏那颗按钮 —— 绕了一圈。
            // 在跑的时候先说一句「点什么能停」。走查 g2 的原话是「结束按钮有些不显眼，
            // 建议加入新手引导或做得更显眼」—— 一颗灰描边按钮和「版本设置」长得一模一样，
            // 用户在图上看见「运行中」之后找不到出口。这里给三件事：
            // 一行提示、换实心红按钮、把文字从「结束」写成「结束游戏」。
            if (running) {
                Text(
                    strings[UiText.LAUNCH_TILE_RUNNING_HINT],
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                if (running) {
                    Button(
                        onClick = onStop,
                        modifier = Modifier.weight(1.4f),
                        enabled = enabled,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                    ) {
                        Text(strings[UiText.LAUNCH_STOP_GAME], style = MaterialTheme.typography.labelMedium)
                    }
                }
                OutlinedButton(
                    onClick = onOpenSetup,
                    modifier = Modifier.weight(1f),
                    enabled = enabled,
                ) {
                    Text(strings[UiText.LAUNCH_VERSION_SETTINGS], style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

/** 加载器徽标（原版 / Fabric / Forge / NeoForge / Quilt / OptiFine）。 */
@Composable
private fun LoaderTag(loader: io.github.huang404yan.platypus.core.engine.instance.LoaderKind) {
    val strings = LocalUiStrings.current
    val label = when (loader) {
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.VANILLA ->
            strings[UiText.INSTANCE_LOADER_VANILLA]
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.FABRIC -> "Fabric"
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.FORGE -> "Forge"
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.NEOFORGE -> "NeoForge"
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.QUILT -> "Quilt"
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.LEGACY_FABRIC -> "Legacy Fabric"
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.LITELOADER -> "LiteLoader"
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.OPTIFINE -> "OptiFine"
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.OTHER ->
            strings[UiText.INSTANCE_LOADER_OTHER]
    }
    Text(
        label,
        Modifier
            .background(
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f),
                RoundedCornerShape(4.dp),
            )
            .padding(horizontal = Space.SM, vertical = Space.XS),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.secondary,
    )
}

/** 「Fabric 0.20.1」这种一行说明；原版就只有「原版」。 */
private fun Instance.loaderLabel(strings: UiStrings = UiStringsZhCn): String {
    val tag = when (loader) {
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.VANILLA ->
            strings[UiText.INSTANCE_LOADER_VANILLA]
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.FABRIC -> "Fabric"
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.FORGE -> "Forge"
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.NEOFORGE -> "NeoForge"
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.QUILT -> "Quilt"
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.LEGACY_FABRIC -> "Legacy Fabric"
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.LITELOADER -> "LiteLoader"
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.OPTIFINE -> "OptiFine"
        io.github.huang404yan.platypus.core.engine.instance.LoaderKind.OTHER ->
            strings[UiText.INSTANCE_LOADER_OTHER]
    }
    val version = loaderVersion?.takeIf { it.isNotBlank() }
    return if (version == null || tag == strings[UiText.INSTANCE_LOADER_VANILLA]) tag else tag + " " + version
}

/**
 * 身份标志：三格下面那一块，回答「这格是干什么的」。
 *
 * 为什么自己用 Canvas 画而不是引图标库：ui 模块没有 material-icons 依赖，
 * 为一个侧栏图示拉一整个图标库不划算；三个图形都是几笔直线曲线，几十行就够。
 * 图形跟着三格切换 —— 正版是盾牌加勾，外置是机架（皮肤站/认证服务器），
 * 离线是一个没有连线的人形。
 */
@Composable
private fun IdentityBadge(tab: String) {
    val strings = LocalUiStrings.current
    val accent = MaterialTheme.colorScheme.primary
    val title: String
    val detail: String
    when (tab) {
        IDENTITY_MS -> {
            title = strings[UiText.LAUNCH_ID_MS_TITLE]
            detail = strings[UiText.LAUNCH_ID_MS_DETAIL]
        }
        IDENTITY_AUTH -> {
            title = strings[UiText.LAUNCH_ID_AUTH_TITLE]
            detail = strings[UiText.LAUNCH_ID_AUTH_DETAIL]
        }
        else -> {
            title = strings[UiText.LAUNCH_ID_OFFLINE_TITLE]
            detail = strings[UiText.LAUNCH_ID_OFFLINE_DETAIL]
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                RoundedCornerShape(8.dp),
            )
            .padding(horizontal = Space.SM, vertical = Space.SM),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.XS),
    ) {
        Canvas(Modifier.size(30.dp)) {
            val w = size.width
            val h = size.height
            val line = Stroke(width = w * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (tab) {
                IDENTITY_MS -> {
                    // 盾牌：正版的身份是被微软「担保」过的
                    val shield = Path().apply {
                        moveTo(w * 0.5f, h * 0.07f)
                        lineTo(w * 0.87f, h * 0.23f)
                        lineTo(w * 0.87f, h * 0.53f)
                        cubicTo(w * 0.87f, h * 0.78f, w * 0.68f, h * 0.9f, w * 0.5f, h * 0.95f)
                        cubicTo(w * 0.32f, h * 0.9f, w * 0.13f, h * 0.78f, w * 0.13f, h * 0.53f)
                        lineTo(w * 0.13f, h * 0.23f)
                        close()
                    }
                    drawPath(shield, accent.copy(alpha = 0.16f))
                    drawPath(shield, accent, style = line)
                    val tick = Path().apply {
                        moveTo(w * 0.31f, h * 0.5f)
                        lineTo(w * 0.45f, h * 0.64f)
                        lineTo(w * 0.71f, h * 0.35f)
                    }
                    drawPath(tick, accent, style = line)
                }
                IDENTITY_AUTH -> {
                    // 机架：外置登录背后是一台认证服务器
                    drawRoundRect(
                        accent.copy(alpha = 0.16f),
                        topLeft = Offset(w * 0.16f, h * 0.15f),
                        size = Size(w * 0.68f, h * 0.7f),
                        cornerRadius = CornerRadius(w * 0.1f),
                    )
                    drawRoundRect(
                        accent,
                        topLeft = Offset(w * 0.16f, h * 0.15f),
                        size = Size(w * 0.68f, h * 0.7f),
                        cornerRadius = CornerRadius(w * 0.1f),
                        style = line,
                    )
                    // 中间两道隔板 + 每格左侧一个指示点，读起来像「一台服务器上的几层」
                    drawLine(
                        accent,
                        Offset(w * 0.16f, h * 0.38f),
                        Offset(w * 0.84f, h * 0.38f),
                        strokeWidth = w * 0.04f,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        accent,
                        Offset(w * 0.16f, h * 0.62f),
                        Offset(w * 0.84f, h * 0.62f),
                        strokeWidth = w * 0.04f,
                        cap = StrokeCap.Round,
                    )
                    listOf(0.265f, 0.5f, 0.735f).forEach { y ->
                        drawCircle(accent, radius = w * 0.035f, center = Offset(w * 0.28f, h * y))
                    }
                }
                else -> {
                    // 人形：没有账号，只有你自己起的一个名字
                    drawCircle(accent.copy(alpha = 0.16f), radius = w * 0.17f, center = Offset(w * 0.5f, h * 0.31f))
                    drawCircle(accent, radius = w * 0.17f, center = Offset(w * 0.5f, h * 0.31f), style = line)
                    drawArc(
                        accent.copy(alpha = 0.16f),
                        195f,
                        150f,
                        useCenter = false,
                        topLeft = Offset(w * 0.17f, h * 0.55f),
                        size = Size(w * 0.66f, h * 0.66f),
                        style = Stroke(width = w * 0.28f, cap = StrokeCap.Round),
                    )
                    drawArc(
                        accent,
                        195f,
                        150f,
                        useCenter = false,
                        topLeft = Offset(w * 0.17f, h * 0.55f),
                        size = Size(w * 0.66f, h * 0.66f),
                        style = line,
                    )
                }
            }
        }
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = accent,
        )
        Text(
            detail,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun OfflineIdentityFields(
    visible: Boolean,
    busy: Boolean,
    username: String,
    onUsernameChange: (String) -> Unit,
    offlineUuid: String,
    onOfflineUuidChange: (String) -> Unit,
    offlineUuidCustom: Boolean,
    onOfflineUuidCustomChange: (Boolean) -> Unit,
) {
    if (!visible) return
    val strings = LocalUiStrings.current
        run {
            OutlinedTextField(
                value = username,
                onValueChange = onUsernameChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings[UiText.LAUNCH_OFFLINE_NAME]) },
                singleLine = true,
                enabled = !busy,
                supportingText = { Text(strings[UiText.LAUNCH_OFFLINE_NAME_HINT]) },
            )
            // 勾选即展开（2026-12-31 走查拍板）：去掉「自定义 UUID ▸」折叠入口，
            // 勾上勾选框直接出现自定义输入与复制；不勾就不显示这些内容。
            Row(
                Modifier.fillMaxWidth().clickable(enabled = !busy) { onOfflineUuidCustomChange(!offlineUuidCustom) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                // 勾选框绘制缩到 20dp：M3 默认触控目标会把行撑到 48dp 高，
                // 用户要求 UUID 区整体缩小一半（2026-12-31 走查反馈）。
                Checkbox(
                    checked = offlineUuidCustom,
                    onCheckedChange = onOfflineUuidCustomChange,
                    enabled = !busy,
                    modifier = Modifier.size(20.dp),
                )
                Text(strings[UiText.LAUNCH_OFFLINE_UUID_CUSTOM], style = MaterialTheme.typography.bodyMedium)
            }
            if (offlineUuidCustom) {
                val uuidInvalid = OfflineProfile.normalizeUuid(offlineUuid) == null
                OutlinedTextField(
                    value = offlineUuid,
                    onValueChange = onOfflineUuidChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(strings[UiText.LAUNCH_OFFLINE_UUID_LABEL]) },
                    singleLine = true,
                    enabled = !busy,
                    isError = uuidInvalid,
                    supportingText = {
                        Text(strings[if (uuidInvalid) UiText.LAUNCH_OFFLINE_UUID_INVALID else UiText.LAUNCH_OFFLINE_UUID_HINT])
                    },
                )
            val effectiveUuid = if (offlineUuidCustom) {
                OfflineProfile.normalizeUuid(offlineUuid).orEmpty()
            } else {
                OfflineProfile.uuidFor(username.trim().ifBlank { "Dev" })
            }
            val clipboard = LocalClipboardManager.current
            var uuidCopied by remember { mutableStateOf(false) }
            LaunchedEffect(uuidCopied, effectiveUuid) {
                if (uuidCopied) {
                    delay(1500)
                    uuidCopied = false
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        strings[UiText.LAUNCH_OFFLINE_UUID_VALUE],
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        effectiveUuid.ifBlank { "—" },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(effectiveUuid))
                        uuidCopied = true
                    },
                    enabled = !busy && effectiveUuid.isNotBlank(),
                    modifier = Modifier.height(24.dp),
                    contentPadding = PaddingValues(horizontal = Space.SM, vertical = Space.XS),
                ) {
                    Text(
                        strings[if (uuidCopied) UiText.LAUNCH_OFFLINE_UUID_COPIED else UiText.LAUNCH_OFFLINE_UUID_COPY],
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            }
        }
}

@Composable
private fun IdentityPicker(
    accountList: List<StoredAccount>,
    active: StoredAccount?,
    enabled: Boolean,
    tab: String,
    onTab: (String) -> Unit,
    onPick: (StoredAccount?) -> Unit,
    onOpenAccountPage: () -> Unit,
    /** 复制走系统剪贴板用；预览渲染时为 null，复制按钮不出。 */
    shell: SystemShell? = null,
    /** 复制结果的一行反馈写进启动页的提示条。 */
    notice: (String) -> Unit = {},
    msLogin: MicrosoftLoginUiState? = null,
) {
    val strings = LocalUiStrings.current
    val microsoft = accountList.filter { !it.isYggdrasil }
    val external = accountList.filter { it.isYggdrasil }
    val shown = if (tab == IDENTITY_AUTH) external else microsoft
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
        // 英文 Third-party 在窄列里折两行时，三格高度按最高那格拉齐，不再一格高一格矮。
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(Space.SM),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IdentityTypeCell(strings[UiText.LAUNCH_ID_TAB_MS], tab == IDENTITY_MS, enabled) { onTab(IDENTITY_MS) }
            IdentityTypeCell(strings[UiText.LAUNCH_ID_TAB_OFFLINE], tab == IDENTITY_OFFLINE, enabled) { onTab(IDENTITY_OFFLINE) }
            IdentityTypeCell(strings[UiText.LAUNCH_ID_TAB_AUTH], tab == IDENTITY_AUTH, enabled) { onTab(IDENTITY_AUTH) }
        }
        when {
            tab == IDENTITY_OFFLINE -> IdentityRow(
                title = strings[UiText.LAUNCH_ID_OFFLINE_TITLE],
                detail = strings[UiText.LAUNCH_ID_OFFLINE_DETAIL],
                selected = active == null,
                enabled = enabled,
                onClick = { onPick(null) },
            )
            shown.isEmpty() && tab != IDENTITY_AUTH -> SectionHint(strings[UiText.LAUNCH_ID_EMPTY_MS])
            else -> shown.forEach { account ->
                IdentityRow(
                    title = account.name,
                    detail = strings[
                        if (account.isYggdrasil) UiText.LAUNCH_ID_KIND_AUTH else UiText.LAUNCH_ID_KIND_MS
                    ],
                    selected = active != null && active.key == account.key,
                    enabled = enabled,
                    onClick = { onPick(account) },
                )
            }
        }
        // 正版账号亮出 UUID 并给复制（2026-12-31 走查反馈：开白名单的正版服进不去，
        // 服主按 UUID 加人才有效 —— 名字查不到的时候 UUID 是唯一凭证）。
        if (active != null && !active.isYggdrasil) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                Text(
                    active.uuid,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    strings[UiText.LAUNCH_ID_UUID_COPY],
                    Modifier
                        .clickable(enabled = enabled && shell != null) {
                            notice(copyToClipboard(shell, active.uuid, strings[UiText.LAUNCH_ID_UUID_COPY], strings = strings))
                        },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (tab != IDENTITY_AUTH) {
            Text(
                strings[UiText.LAUNCH_ID_MANAGE],
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = enabled, onClick = onOpenAccountPage)
                    .padding(vertical = Space.XS),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.IdentityTypeCell(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
                MaterialTheme.shapes.small,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = Space.SM),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun IdentityRow(
    title: String,
    detail: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val strings = LocalUiStrings.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = Space.XS),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            if (detail.isNotBlank()) {
                Text(
                    detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // 2026-12-26 BF-11：回执「选择按钮会跟着动」——「选这个」和「已选」字数不同，右边那格
        // 一选中就变窄、左缘跟着缩。给它一个固定宽度的槽位并右对齐，选中时按钮不再位移。
        Box(Modifier.width(48.dp), contentAlignment = Alignment.CenterEnd) {
            Text(
                if (selected) strings[UiText.LAUNCH_ID_PICKED] else strings[UiText.LAUNCH_ID_PICK],
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}


@Composable
private fun JavaRow(runtime: JavaRuntime, selected: Boolean, recommended: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val strings = LocalUiStrings.current
    Card(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
        ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(Space.MD),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    strings.javaRowTitle(runtime.majorVersion, runtime.vendor, runtime.managed),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    runtime.path,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (recommended) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(4.dp),
                ) {
                    Text(
                        strings[UiText.DETAIL_JAVA_RECOMMENDED],
                        Modifier.padding(horizontal = Space.SM, vertical = Space.XS),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHint(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
