package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.engine.server.defaultServerInstallRunner
import io.github.huang404yan.platypus.core.engine.server.ServerInstallRunner
import io.github.huang404yan.platypus.core.engine.task.TaskCenter
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.engine.auth.AccountBootstrap
import io.github.huang404yan.platypus.core.engine.auth.IdentityLabel
import io.github.huang404yan.platypus.core.engine.auth.StoredAccount
import io.github.huang404yan.platypus.core.engine.download.DownloadPreference
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.DownloadSource
import io.github.huang404yan.platypus.core.engine.i18n.LocalizedPlatformTexts
import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.i18n.UiTexts
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.instance.InstanceScanner
import io.github.huang404yan.platypus.core.engine.instance.mergeInstances
import io.github.huang404yan.platypus.core.engine.instance.instanceKey
import io.github.huang404yan.platypus.core.engine.launch.RunningGames
import io.github.huang404yan.platypus.core.engine.mods.ModEntry
import io.github.huang404yan.platypus.core.engine.news.HttpTranslateService
import io.github.huang404yan.platypus.core.engine.news.NewsTranslateTargets
import io.github.huang404yan.platypus.core.engine.news.NewsTranslator
import io.github.huang404yan.platypus.core.engine.search.ModIndex
import io.github.huang404yan.platypus.core.engine.packs.PackKind
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import io.github.huang404yan.platypus.core.engine.settings.UiFont
import io.github.huang404yan.platypus.core.engine.settings.UiScale
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.engine.theme.LauncherTheme
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames
import io.github.huang404yan.platypus.core.engine.theme.launcherThemeOf
import java.io.File

/** 桌面默认的 .minecraft 位置：优先用 %APPDATA%\\.minecraft。 */
fun defaultGameRoot(): String {
    val appData = System.getenv("APPDATA") ?: return ""
    val candidate = File(appData, ".minecraft")
    return if (candidate.isDirectory) candidate.absolutePath else ""
}

@Composable
fun App(
    initialGameRoot: String? = null,
    backend: LauncherBackend? = null,
    // 主题在 Run 时才定下来（要先读设置），而标题栏是宿主窗口画的、这里碰不到，
    // 所以把「最终选了哪套」回调出去，由 app-desktop 去改标题栏。
    onThemeChanged: (LauncherTheme) -> Unit = {},
    /**
     * 宿主每收到一次「关闭窗口」就把它加一。
     *
     * 为什么不让宿主自己判断能不能关：有没有游戏在跑，只有这一层知道（见 [RunningGames]）。
     * 宿主只管把请求递进来，关不关由这里决定 —— 有游戏在跑就先问一句。
     * 这个形状对安卓端也成立：安卓有返回键，同样要把「按了返回但游戏还在跑」这件事问清楚。
     */
    closeSignal: Int = 0,
    /** 确认可以关的时候回调宿主，由它去真正结束进程。 */
    onCloseConfirmed: () -> Unit = {},
    /**
     * 把窗口收起来（不结束进程）的办法，宿主能提供时才给。
     *
     * 传 null 表示这台机器没有托盘：关窗口只能是真的退出，对话框里也就不该出现
     * 「收进托盘」这种点了没用的选项。参数是当时还在跑的游戏数，宿主用它决定气泡里说什么。
     */
    onHideToTray: ((runningGameCount: Int) -> Unit)? = null,
    /**
     * 把一条完成提示也送到系统通知区，宿主能提供时才给。
     *
     * 为什么由宿主来做：窗口藏进托盘之后界面上那张小卡没人看得见，而界面上那张卡又
     * 必须留着（窗口还开着的时候看这里最快）。两边各说一遍，由这一层决定什么时候说。
     * 传 null 表示没有托盘，界面上那张卡是唯一的出口。
     */
    onSystemNotice: ((title: String, body: String) -> Unit)? = null,
    /**
     * 用户改了「收进通知区」这个开关。
     *
     * 托盘归宿主装（只有 app-desktop 碰得到 AWT），但开关住在设置页，所以这里只负责
     * 把「现在要不要托盘」喊出去：宿主据此装上或卸掉图标。关掉之后宿主的 onHideToTray
     * 与 onSystemNotice 都会变回 null，于是这里的「×」又成了真退出 —— 也就是用户说的
     * 「关了就是彻底关闭」，不需要第二个开关去表达这件事。
     */
    onTrayEnabledChanged: (Boolean) -> Unit = {},
    /** 界面语言变了，宿主据此换窗口标题与托盘文案（托盘不归 UI 层碰）。 */
    onLauncherLanguageChanged: (LauncherLanguage) -> Unit = {},
    /** 界面缩放变了：宿主按系统 DPI × 界面缩放同步最小窗口尺寸。 */
    onUiScaleChanged: (Int) -> Unit = {},
    /** 服务端下载链；桌面宿主从组合根传入，测试可注入假实现。 */
    serverInstallRunner: ServerInstallRunner = defaultServerInstallRunner(),
) {
    // 配色提到 MaterialTheme 外面：整套 ColorScheme 由它决定，改它等于换一层皮，
    // 页面代码一行都不用知道 —— 全仓库的颜色都走 MaterialTheme.colorScheme。
    var theme by remember { mutableStateOf(LauncherTheme.AUTO) }

    // 「收进通知区」。默认关：托盘是「以为关了其实没关」的来源，征得同意才装。
    // 这一格同样在最外层持有，因为宿主要靠它决定装不装托盘图标。
    var trayEnabled by remember { mutableStateOf(false) }
    // 主页新闻卡片（H20）与新闻翻译（H15）的开关、收起状态与端点。
    // 默认显示、展开、不翻译；设置读回来之前先不拉新闻，免得关掉显示的用户被先拉一次。
    var showNews by remember { mutableStateOf(true) }
    var newsCollapsed by remember { mutableStateOf(false) }
    var translateNews by remember { mutableStateOf(false) }
    var translateEndpoint by remember { mutableStateOf("") }
    var newsSettingsReady by remember { mutableStateOf(false) }
    var topBarBrandOpen by remember { mutableStateOf(true) }
    var topBarVersionOpen by remember { mutableStateOf(true) }
    var topBarShowLabels by remember { mutableStateOf(true) }

    // 界面缩放（百分比）。初值 100 = 完全听系统的，与「还没读到设置」时的样子一致。
    //
    // 与上面几项同一个理由放在最外层：它要灌进 LocalDensity，整棵树按同一个比例缩，
    // 不是某一页自己放大字号。改它等于换一整套 dp 换算，所有页面一起重画。
    var uiScale by remember { mutableStateOf(UiScale.DEFAULT_PERCENT) }
    LaunchedEffect(uiScale) { onUiScaleChanged(uiScale) }

    // 界面语言。初值按系统语言猜：设置还没读回来之前，界面已经要画出来了，
    // 这时候按系统语言画比先铺一层中文再换掉更不闪 —— 对中文用户来说两者一样，
    // 对非中文用户来说则少一次整屏文字跳变。
    var launcherLanguage by remember { mutableStateOf(LauncherLanguage.systemDefault()) }

    // 界面字体：空串/旧配置 = 跟随系统；内置思源黑体由 UiFonts 给 FontFamily。
    var uiFont by remember { mutableStateOf(UiFont.SYSTEM) }

    // 下载偏好（源排序 + 并发数）由装配根经 LauncherBackend 注入；后端为空（预览）时本次组合自建一份。
    val downloadPrefs = remember(backend) { backend?.downloadPreferences ?: DownloadPreferences() }

    // 只在最外层读一次设置。放这里而不是每页各读一次：切页会重建页面，
    // 每页各读会让主题在切换瞬间闪一下，而且同一份文件被反复解析。
    LaunchedEffect(backend) {
        val repository = backend?.settings
        if (repository == null) {
            newsSettingsReady = true
            return@LaunchedEffect
        }
        val settings = settingsLoadOrNull { repository.load() }
        if (settings == null) {
            newsSettingsReady = true
            return@LaunchedEffect
        }
        theme = runCancellableCatching { launcherThemeOf(settings.theme) }.getOrDefault(LauncherTheme.AUTO)
        // 界面语言同理：空串 = 跟随系统，认不出的值也退跟随系统（见 LauncherLanguage.resolve）。
        launcherLanguage = launcherLanguageOf(settings.launcherLanguage)
        // 界面缩放：认不出的值（手改坏了、老版本没有这一项）一律退回 100%。
        uiScale = UiScale.normalize(settings.uiScalePercent)
        uiFont = UiFont.normalize(settings.uiFont)
        // 托盘开关要顺手告诉宿主：它得在窗口出来之后才知道该不该装图标。
        trayEnabled = settings.trayEnabled
        showNews = settings.showNews
        newsCollapsed = settings.newsCollapsed
        translateNews = settings.translateNews
        translateEndpoint = settings.translateEndpoint
        newsSettingsReady = true
        topBarBrandOpen = settings.topBarBrandOpen
        topBarVersionOpen = settings.topBarVersionOpen
        topBarShowLabels = settings.topBarShowLabels
        onTrayEnabledChanged(settings.trayEnabled)
        // 下载偏好由装配根创建一份（经 LauncherBackend 注入）、整棵树经 CompositionLocal 共享：
        // 这里灌一次，之后所有下载入口都显式拿它。设置页改的时候会就地覆写同一份实例。
        downloadPrefs.source = DownloadSource.of(settings.downloadSource)
        downloadPrefs.connections = DownloadPreference.normalizeConnections(settings.downloadConnections)
        // 空壳包的镜像根同理：所有地址都从 Endpoints.serverBase 拼，开程序时灌一次，
        // 设置页改完就地覆写。完整版这个字段恒为空串，setServerBase 也只会存空。
        Endpoints.setServerBase(settings.serverBase)
        // 隔离的默认值也是进程级全局量（见 InstanceLayouts.effectiveIsolated 的说明）：
        // 三十多个地方要用它，判断收在 core 的那一个函数里，这里只负责在开程序时灌一次。
        // 设置页改完会就地覆写，不用等下次开程序。
        InstanceLayouts.defaultIsolated = settings.defaultIsolation
        // 长任务并发同理：进程级全局量，开程序灌一次，设置页改完就地覆写。
        // 灌的是 TaskCenter 的上限 —— 一键安装、整合包导入、服务端安装三处共用这一个数。
        TaskCenter.parallelLimit = LauncherSettings.normalizeParallelTasks(settings.parallelTasks)
    }
    // 端点变了就换一个翻译器（缓存跟着丢弃，译文只在本机内存里）。
    val newsTranslator = remember(translateEndpoint) { NewsTranslator(HttpTranslateService(endpoint = translateEndpoint)) }

    // 最近任务失败落盘：有存储的后端（桌面正式装配）启动恢复，之后每次变化写回；预览/假后端保持进程内。
    LaunchedEffect(backend) {
        val store = backend?.taskFailures ?: return@LaunchedEffect
        TaskCenter.syncRecentFailures(store)
    }

    // 这一局用谁。顶栏每一页都要显示它 —— 用户在下载页装模组、在实例页改设置时
    // 完全看不到自己此刻挂在哪个账号下，要换个号得先回启动页或进设置翻二级项。
    //
    // 由最外层持有而不是顶栏自己读：顶栏每帧都可能重组，读盘要放在这里。
    // 改它的只有两处（启动页的身份选择器、账号页的「用这个 / 移除」），
    // 那两处改完各喊一声 [identityTick]，这里重读一次。
    var activeIdentity by remember { mutableStateOf<StoredAccount?>(null) }
    var identityOfflineName by remember { mutableStateOf(LauncherSettings.DEFAULT_OFFLINE_USERNAME) }
    var identityTick by remember { mutableStateOf(0) }
    val externalLogin = remember { ExternalLoginState() }
    val pageDraftHolder = rememberSaveableStateHolder()
    LaunchedEffect(backend, identityTick) {
        val settingsRepository = backend?.settings ?: return@LaunchedEffect
        val stored = settingsLoadOrNull { settingsRepository.load() } ?: return@LaunchedEffect
        identityOfflineName = stored.offlineUsername
        val wanted = stored.activeAccountUuid
        // 没有账号存储的后端（安装器只装配了一半）就按离线显示，不额外报错：
        // 顶栏是常驻的，它不该因为一个可选依赖缺失而变成一块红字。
        val all = backend.accounts?.let { settingsLoadOrNull { it.list() } }.orEmpty()
        activeIdentity = if (wanted.isBlank()) null else all.firstOrNull { AccountBootstrap.matches(it, wanted) }
    }

    LaunchedEffect(theme) { onThemeChanged(theme) }
    LaunchedEffect(launcherLanguage) { onLauncherLanguageChanged(launcherLanguage) }

    PlatypusTheme(theme, uiFontFamily(uiFont)) {
        // 各处动画统一走 Motion.kt 里的助手（motionColorAsState /
        // motionFloatAsState / motionDpAsState / MotionFade / MotionCrossfade）。
        //
        // 界面语言同样在最外层灌一次（与上面那些进程级全局量同一个理由）：页面切页会被
        // 重建，每页各读一次设置既慢又会在切换瞬间闪一下语言。换语言时换掉这里的值，
        // 整棵树按新语言重组一遍 —— 不用重启，也不用走「保存」按钮。
        // 界面缩放的落点：把系统给的 density 乘上这一档的倍数。
        //
        // 为什么乘而不是直接给 scaleOf：系统 DPI 与用户在这一格里选的倍数是两件事，
        // 直接给就等于把系统缩放关掉 —— 4K 屏上选 100% 会突然变成绿豆大的字。
        // fontScale 原样透传，字号跟随系统那套照旧。
        val baseDensity = LocalDensity.current
        // 平台层的失败文案拿不到 CompositionLocal（它们在 core/platform 里，调它们的是后台线程），
        // 所以按当前语言装一次，换语言时跟着重装。
        SideEffect { LocalizedPlatformTexts.install(launcherLanguage) }
        CompositionLocalProvider(
            LocalUiStrings provides UiTexts.of(launcherLanguage),
            LocalDownloadPreferences provides downloadPrefs,
            LocalDensity provides Density(
                density = baseDensity.density * UiScale.scaleOf(uiScale),
                fontScale = baseDensity.fontScale,
            ),
        ) {
        val strings = LocalUiStrings.current

        // 默认落在「启动」：开启动器的第一件事是「今天玩哪个版本、用谁的身份」。
        var page by remember { mutableStateOf(Page.LAUNCH) }

        // 启动页点「版本选择 / 版本设置」时，只交一个 key，不把整个对象长期挂在这里。
        var focusKey by remember { mutableStateOf<String?>(null) }
        var launchRequestKey by remember { mutableStateOf<String?>(null) }
        // 一键安装完成的提示队列：每个刚装完的实例各弹一次「安装完成」，不自动跳页；
        // 点弹窗里的「去启动」才跳（多个几乎同时完成时按完成顺序逐个弹，不叠着盖住）。
        var installDoneQueue by remember { mutableStateOf<List<Instance>>(emptyList()) }
        var directLaunchRoot by remember { mutableStateOf<String?>(null) }

        // 联机页点「直接进」时把地址交给启动页。存在这一层而不是启动页里：
        // 切页会把启动页整个销毁，地址跟着丢，回去就变成停在主菜单。
        var quickPlay by remember { mutableStateOf("") }

        // 存档页点「进这个世界」时把目录名交给启动页。理由同 quickPlay：
        // 切页会销毁启动页，选择留不住，回去就变成停在主菜单。
        var quickPlayWorld by remember { mutableStateOf("") }
        var quickTargetInput by remember { mutableStateOf("") }
        var quickWorldInput by remember { mutableStateOf("") }

        // 每页选中了哪个二级项。存在这里而不是页面里：页面切走就被销毁了，
        // 记在页面里的话，去下载页看一眼再回来，设置页会跳回第一个 tab。
        val subSelection = remember { mutableStateMapOf<String, String>() }
        fun subTabOf(target: Page): String =
            subSelection[target.name] ?: defaultSubTab(target)

        // 左列「刷新」按钮的信号：每次点加一，页面拿它当 LaunchedEffect 的 key。
        // 只传一个计数而不是传回调进左列，是因为刷新要做的事在页面里
        // （要读哪些状态、是重扫磁盘还是重拉网络列表），左列既看不见也不该知道。
        var refreshTick by remember { mutableStateOf(0) }

        // 副页面（压在主界面上的，带返回键）。存对象引用而不是只存 key：
        // 版本设置要的就是「当时点的那个实例」，重扫一次磁盘反而可能把它扫没了。
        var overlay by remember { mutableStateOf<Overlay?>(null) }
        var overlayInstance by remember { mutableStateOf<Instance?>(null) }

        // 副页面关掉之后，底下那一页要重扫一次。版本选择页里新登记或刚下载的实例只写进
        // instances.json，启动页手里那份 registered 还停在打开副页面之前 —— 不通知它，
        // 就会出现「明明登记成功了，主页的版本卡片里没有」。
        var overlayTick by remember { mutableStateOf(0) }

        // 全局搜索（Ctrl+F）。浮层开着的这一小段时间里要一份「实例 + 模组」快照：
        // 不借用启动页手里那份，是因为启动页可能压根没被创建过（用户一上来就按 Ctrl+F），
        // 而它自己那份还会随游戏目录输入框变。这里按「盘上现在有什么」现读一次。
        var searchOpen by remember { mutableStateOf(false) }
        var searchInstances by remember { mutableStateOf<List<Instance>>(emptyList()) }
        var searchMods by remember { mutableStateOf<Map<String, List<ModEntry>>>(emptyMap()) }
        var searchLoading by remember { mutableStateOf(false) }
        LaunchedEffect(searchOpen) {
            if (!searchOpen) return@LaunchedEffect
            searchLoading = true
            val loaded = withContext(Dispatchers.IO) {
                val stored = backend?.settings?.let { runCancellableCatching { it.load() }.getOrNull() }
                val registered = runCancellableCatching { backend?.instances?.list() }.getOrNull().orEmpty()
                val rootText = stored?.defaultGameRoot?.takeIf { it.isNotBlank() }
                    ?: initialGameRoot?.takeIf { it.isNotBlank() }
                    ?: defaultGameRoot()
                val scanned = if (rootText.isBlank()) {
                    null
                } else {
                    runCancellableCatching { InstanceScanner.scan(parsePath(rootText), strings) }.getOrNull()
                }
                val merged = mergeInstances(
                    registered,
                    scanned?.instances.orEmpty(),
                    scanned?.libraryVersions.orEmpty(),
                )
                merged to ModIndex.snapshot(merged)
            }
            searchInstances = loaded.first
            searchMods = loaded.second
            searchLoading = false
        }

        // 「哪个版本在跑」是进程的事实，不能记在启动页里：切一次页，页面整个被销毁重建，
        // 再回到启动页就会以为什么都没在跑。表放在这一层，页面只负责往里登记与读。
        // tick 是因为 RunningGames 故意不是 Compose 快照状态（core 模块不认识 Compose），
        // 它变了只会调用我们给的 onChange，这里把 tick 加一，界面才会重画。
        var runningTick by remember { mutableStateOf(0) }
        val runningGames = remember { RunningGames { runningTick++ } }

        // 首次运行那扇门走完时加一。模式选择排在它后面：正式版那扇门没正版账号是关不掉的，
        // 摆在它前面等于给「点两下绕过登录」开了条路。
        var firstRunTick by remember { mutableStateOf(0) }
        fun closeOverlay() {
            overlay = null
            overlayTick++
        }

        fun openSetup(instance: Instance) {
            overlayInstance = instance
            overlay = Overlay.InstanceSetup(instanceKey(instance))
        }

        LaunchedEffect(Unit) { println("[ui] initial page=" + page) }

        // 顶栏那颗胶囊读的是数量，跟着 tick 重算：RunningGames 不是快照状态。
        val runningCount = remember(runningTick) { runningGames.size }
        // 长任务（一键装、整合包导入、服务端安装）不是「游戏在跑」，数字上不能并进胶囊 ——
        // 但用户想知道「还有哪些事在后台动着」，所以点开胶囊时一起列出来。
        val taskSnapshots by TaskCenter.tasks.collectAsState()
        val runningTasks = taskSnapshots.filter { it.running }
        // 后台修复任务（存档/实例）：进程级 runner 持有，进度卡就画在内容区上方，切页不丢。
        val repairJobs by RepairRunner.jobs.collectAsState()
        // 一键安装刚完成的实例进入提示队列（由 OneClickRunner.jobs 的终态驱动）。
        val oneClickJobs = OneClickRunner.jobs.collectAsState().value
        var announcedFinishedJobs by remember { mutableStateOf(setOf<Long>()) }
        LaunchedEffect(oneClickJobs) {
            val announced = oneClickJobs.filter {
                it.state.phase is InstallPhase.Finished && it.id !in announcedFinishedJobs
            }
            if (announced.isNotEmpty()) {
                installDoneQueue = installDoneQueue + announced.mapNotNull {
                    (it.state.phase as? InstallPhase.Finished)?.outcome?.instance
                }
            }
            val liveIds = oneClickJobs.map { it.id }.toSet()
            announcedFinishedJobs = (announcedFinishedJobs + announced.map { it.id }).intersect(liveIds)
        }

        // 装完 / 导入完的提示。任务活在页面之外（切页不打断），
        // 完成那一刻用户多半不在那一页，所以提示必须画在这一层。
        val notices = Notices.items.collectAsState().value

        // 新提示出现时也往系统通知区送一份。要不要真的弹，由宿主按「窗口现在看不看得见」
        // 决定 —— 可见性只有宿主知道，这一层不假装知道。窗口在面前时界面上那张卡
        // 已经说完了，宿主那边会跳过，不会双重打扰。
        // key 用最后一条的 id 而不是 size：一条消失的同时进来一条，size 没变但内容变了。
        val latestNoticeId = notices.lastOrNull()?.id ?: 0L
        LaunchedEffect(latestNoticeId) {
            val mirror = onSystemNotice ?: return@LaunchedEffect
            val latest = notices.lastOrNull() ?: return@LaunchedEffect
            mirror(latest.title, latest.body)
        }

        val closeScope = rememberCoroutineScope()

        // 「去某个页面」只有一份写法：顶栏胶囊、通知卡都走它。
        // 两处各自抄一遍的后果是将来加页面时只改到一处，点下去看着有反应但不跳。
        // 这里刻意不套 remember：lambda 读的是 page，套了 remember 就会永远读到第一次
        // 组合时那个值（stale capture），表现为「点通知没反应」。重建 lambda 的代价可以忽略。
        val goToPage: (Page) -> Unit = { target ->
            page = target
            closeOverlay()
        }

        // 带着二级项跳。通知卡用这一条：整合包没装齐时说的是「去整合包页点补齐」，
        // 而「下载」页的默认二级项是「原版游戏」—— 只给 page 会把人送错地方。
        // 指定了 sub 就直接把选中项写进去；没指定时沿用该页上次的二级项。
        val goToPageAndSub: (Page, String) -> Unit = { target, sub ->
            subSelection[target.name] = sub
            page = target
            closeOverlay()
        }

        // 键盘入口：Ctrl+1..5 去五个一级页，Esc 退出副页面。
        // 副页面盖着时只是不收数字键（判断在 intentFor 里），整条分发器不能停——
        // 一停连 Esc 都进不来，副页面就彻底关不掉了（2026-11-22 走查 a6 / e5）。
        KeyboardShortcutHook(overlayOpen = overlay != null) { intent ->
            when (intent) {
                is LauncherIntent.GoPage -> goToPage(intent.page)
                LauncherIntent.CloseTop -> closeOverlay()
                LauncherIntent.OpenSearch -> searchOpen = true
            }
        }

        // 宿主说要关窗，但还有版本在跑：先让用户看见有哪几个，并给两条出路。
        // 不直接杀进程 —— 用户点右上角那个 × 的意图可能只是「先把启动器收起来」，
        // 拿它当「结束游戏」会使存档停在半截。
        var closeAsk by remember { mutableStateOf(false) }
        // 2026-12-26 回执 BF-08：没有托盘、退出会中断下载/安装任务时也先问一句。
        var closeTasksAsk by remember { mutableStateOf(false) }

        // 点顶栏胶囊展开的那张卡：胶囊上只有一个数字，用户看不出是哪几个（docs/64 走查 g2）。
        var runningAsk by remember { mutableStateOf(false) }
        LaunchedEffect(closeSignal) {
            if (closeSignal == 0) return@LaunchedEffect
            when {
                // 有版本在跑：先问一句，别让存档停在半截。
                runningGames.size > 0 -> closeAsk = true
                // 没游戏在跑但有托盘：点 × 就是收起来，不是退出。
                // 这是托盘程序的通行做法（PCL / HMCL / 绝大多数常驻程序都这样）：
                // 通知区还有图标，用户随时能叫回来；真要走托盘右键的「退出」。
                // 反过来做（点 × 直接杀进程、托盘图标跟着消失）会让「最小化到托盘」
                // 这个能力实际上永远用不上 —— 用户根本没有别的办法把窗口收起来。
                onHideToTray != null -> {
                    onHideToTray(0)
                    // 2026-12-26 回执 BF-08：收进托盘后下载还在后台继续 —— 有任务时补一句说明，
                    // 别让人以为点了 × 就把没下完的东西掐了。
                    if (runningTasks.isNotEmpty()) {
                        onSystemNotice?.invoke(
                            strings.appCloseTasksTitle(runningTasks.size),
                            strings.appCloseTasksContinue(runningTasks.size),
                        )
                    }
                }
                // 没有托盘可藏：退出会中断正在跑的下载/安装，先问一句。
                runningTasks.isNotEmpty() -> closeTasksAsk = true
                else -> onCloseConfirmed()
            }
        }

        Column(Modifier.fillMaxSize()) {
            TopBar(
                current = page,
                // 顶栏右侧那粒身份：每一页都在，点一下去「设置 → 账号」。
                // 切换本身仍在启动页那一处（那边有完整的三格选择器），
                // 这里只负责「随时看得见」和「一键到达」，不重复造第二个选择器。
                identityText = IdentityLabel.short(activeIdentity, identityOfflineName, LocalUiStrings.current),
                identityDetail = IdentityLabel.detail(activeIdentity, identityOfflineName, LocalUiStrings.current),
                onOpenIdentity = {
                    subSelection[Page.SETTINGS.name] = SETTINGS_TAB_ACCOUNT
                    page = Page.SETTINGS
                },
                brandOpen = topBarBrandOpen,
                versionOpen = topBarVersionOpen,
                showLabels = topBarShowLabels,
                onBrandOpenChange = { next ->
                    topBarBrandOpen = next
                    backend?.settings?.let { settingsRepository ->
                        closeScope.launch {
                            settingsEditOrIgnore { withContext(Dispatchers.IO) { settingsRepository.edit { it.copy(topBarBrandOpen = next) } } }
                        }
                    }
                },
                onVersionOpenChange = { next ->
                    topBarVersionOpen = next
                    backend?.settings?.let { settingsRepository ->
                        closeScope.launch {
                            settingsEditOrIgnore { withContext(Dispatchers.IO) { settingsRepository.edit { it.copy(topBarVersionOpen = next) } } }
                        }
                    }
                },
                onShowLabelsChange = { next ->
                    topBarShowLabels = next
                    backend?.settings?.let { settingsRepository ->
                        closeScope.launch {
                            settingsEditOrIgnore { withContext(Dispatchers.IO) { settingsRepository.edit { it.copy(topBarShowLabels = next) } } }
                        }
                    }
                },
                // 放大镜：与 Ctrl+F 是同一件事，两个入口都在，谁顺手用谁。
                onOpenSearch = { searchOpen = true },
                onSelect = { target ->
                    // 每个一级页各自保留上次的二级项，来回切换不重置。
                    page = target
                    closeOverlay()
                },
            )
            RepairJobsPanel(repairJobs, strings)

            Row(Modifier.weight(1f).fillMaxWidth()) {
                // 左列二级：只有「下载 / 设置 / 更多」有，启动与联机没有 —— 那两页的东西全在一屏里。
                val subTabs = PAGE_SUB_TABS[page].orEmpty()
                if (subTabs.isNotEmpty()) {
                    SubColumn(
                        tabs = subTabs,
                        currentSub = subTabOf(page),
                        onSelectSub = { sub -> subSelection[page.name] = sub },
                        onRefreshSub = { sub -> if (sub == subTabOf(page)) refreshTick++ },
                    )
                }
                // 留白与小窗口有关：1280 宽时 24dp 只是呼吸感，1024 宽时它和左列一起
                // 把表单挤得只剩一半。窄窗口收到 16dp，给内容让出位置。
                val compact = rememberCompactWindow()
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .padding(if (compact) Space.LG else Space.XL),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    // 整页内容包一列：最上方是「任务汇总」，其余高度给页面本身。
                    // 汇总放进内容 Box（同一套 padding 与 PAGE_MAX_WIDTH），右缘与页面卡片对齐，不再飘到窗口边上。
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (runningCount > 0 || runningTasks.isNotEmpty()) {
                            Row(
                                Modifier.widthIn(max = PAGE_MAX_WIDTH).fillMaxWidth().padding(bottom = Space.XS),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                RunningPill(
                                    runningGames = runningCount,
                                    runningTasks = runningTasks.size,
                                    compact = true,
                                    onClick = { runningAsk = true },
                                    strings = LocalUiStrings.current,
                                )
                            }
                        }
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    // 换一级页时淡入 + 一点点横向位移，代替原来的硬切。
                    //
                    // 两个细节：
                    //  1. 内容按 targetState（shown）渲染，不读外层 page —— 读外层的话，
                    //     过渡期间两帧都在画「新页」，看起来就是闪了一下而不是换过去。
                    //  2. 位移只有宽度的 1/24（1280 宽时约 53px ≈ 40dp 里再靠内），
                    //     方向按一级项顺序。取太大就成了「滑屏」，用户会等它滑完。
                    // 启动页常驻组合树：切页只隐藏，不取消它的启动协程、不丢日志与退出卡。
                    Box(
                        Modifier.widthIn(max = PAGE_MAX_WIDTH).then(
                            if (page == Page.LAUNCH) Modifier.fillMaxSize() else Modifier.size(0.dp).clipToBounds(),
                        ),
                    ) {
                        LaunchPage(
                            backend = backend,
                            initialGameRoot = initialGameRoot,
                            focusKey = focusKey,
                            onFocusConsumed = { focusKey = null },
                            launchRequestKey = launchRequestKey,
                            onLaunchRequestHandled = { launchRequestKey = null },
                            directLaunchRoot = directLaunchRoot,
                            onDirectRootConsumed = { directLaunchRoot = null },
                            onInstanceSelected = { focusKey = null; quickTargetInput = ""; quickWorldInput = "" },
                            quickPlayServer = quickPlay,
                            quickPlayWorld = quickPlayWorld,
                            onQuickPlayConsumed = { quickPlay = "" },
                            onQuickPlayWorldConsumed = { quickPlayWorld = "" },
                            quickTargetInput = quickTargetInput,
                            onQuickTargetInputChange = { quickTargetInput = it },
                            quickWorldInput = quickWorldInput,
                            onQuickWorldInputChange = { quickWorldInput = it },
                            onOpenSelect = { overlay = Overlay.InstanceSelect },
                            onOpenSetup = { instance -> openSetup(instance) },
                            onOpenAccountPage = {
                                subSelection[Page.SETTINGS.name] = SETTINGS_TAB_ACCOUNT
                                page = Page.SETTINGS
                            },
                            refreshTick = overlayTick,
                            identityTick = identityTick,
                            externalLogin = externalLogin,
                            runningGames = runningGames,
                            runningTick = runningTick,
                            onIdentityChanged = { identityTick++ },
                            showNews = newsSettingsReady && showNews,
                            newsCollapsed = newsCollapsed,
                            onNewsCollapsedChange = { collapsed ->
                                newsCollapsed = collapsed
                                backend?.settings?.let { settingsRepository ->
                                    closeScope.launch {
                                        settingsEditOrIgnore {
                                            withContext(Dispatchers.IO) {
                                                settingsRepository.edit { it.copy(newsCollapsed = collapsed) }
                                            }
                                        }
                                    }
                                }
                            },
                            translateNews = translateNews,
                            translateTargetLanguage = if (translateNews) {
                                NewsTranslateTargets.of(launcherLanguage)
                            } else {
                                null
                            },
                            newsTranslator = newsTranslator,
                        )
                    }
                    val pageMillis = Motion.BASE
                    val pageShiftIn = with(LocalDensity.current) { Motion.SHIFT_IN.roundToPx() }
                    val pageShiftOut = with(LocalDensity.current) { Motion.SHIFT_OUT.roundToPx() }
                    if (page != Page.LAUNCH) AnimatedContent(
                        targetState = page,
                        modifier = Modifier.widthIn(max = PAGE_MAX_WIDTH).fillMaxSize(),
                        transitionSpec = {
                            val forward = targetState.ordinal >= initialState.ordinal
                            val shift = if (forward) 1 else -1
                            (
                                fadeIn(animationSpec = tween(pageMillis)) +
                                    slideInHorizontally(animationSpec = tween(pageMillis)) {
                                        shift * pageShiftIn
                                    }
                                ).togetherWith(
                                fadeOut(animationSpec = tween(pageMillis)) +
                                    slideOutHorizontally(animationSpec = tween(pageMillis)) {
                                        -shift * pageShiftOut
                                    },
                            )
                        },
                        label = "page",
                    ) { shown ->
                    pageDraftHolder.SaveableStateProvider(shown.name) {
                    val sub = subTabOf(shown)
                    // tick 只在「下载」「设置」「更多」三页有意义：前两页要重读本机清单，
                    // 新闻自「更多」迁到启动页后，「更多」不再有远端清单；别的页面忽略它，免得切页时误触发。
                    val tick = if (shown == Page.DOWNLOAD || shown == Page.SETTINGS) {
                        refreshTick
                    } else {
                        0
                    }
                    // 启动页另有一路信号：副页面关掉（overlayTick）时重扫登记表。
                    // 只在那时加一，不跟左列「刷新」按钮混用 —— 那个是给下载页重拉网络列表的。
                    when (shown) {
                        // 启动页常驻在上面的 Box 里；这里再组合一份会重复启动协程。
                        Page.LAUNCH -> Unit
                        Page.DOWNLOAD -> SubContent(sub) { shownSub -> when (shownSub) {
                            DOWNLOAD_TAB_MODS -> ModsPage(
                                initialGameRoot = initialGameRoot,
                                backend = backend,
                                refreshTick = tick,
                                // 「装的是什么」和「这个版本装了什么」是同一件事的两头：
                                // 从详情页跳过来时带上那个实例，用户不用再选一遍。
                                focusInstanceKey = focusKey.orEmpty(),
                            )
                            // 整合包页没有可刷新的清单（见 Navigation.kt 里那一项的说明），不传 tick
                            DOWNLOAD_TAB_MODPACK -> ModpackPage(initialGameRoot, backend) { instance ->
                                focusKey = instanceKey(instance)
                                launchRequestKey = null
                                page = Page.LAUNCH
                            }
                            DOWNLOAD_TAB_DATAPACKS -> PacksPage(
                                initialGameRoot = initialGameRoot,
                                backend = backend,
                                kind = PackKind.DATAPACK,
                                refreshTick = tick,
                                focusInstanceKey = focusKey.orEmpty(),
                            )
                            DOWNLOAD_TAB_RESOURCEPACKS -> PacksPage(
                                initialGameRoot = initialGameRoot,
                                backend = backend,
                                kind = PackKind.RESOURCE_PACK,
                                refreshTick = tick,
                                focusInstanceKey = focusKey.orEmpty(),
                            )
                            DOWNLOAD_TAB_SHADERS -> PacksPage(
                                initialGameRoot = initialGameRoot,
                                backend = backend,
                                kind = PackKind.SHADER,
                                refreshTick = tick,
                                // 详情页「去下载光影」跳过来时带上那个实例
                                focusInstanceKey = focusKey.orEmpty(),
                            )
                            // 服务端不登记实例，所以没有「装完去启动」的回调
                            DOWNLOAD_TAB_SERVER -> ServerPage(initialGameRoot, backend, serverInstallRunner)
                            else -> DownloadsPage(initialGameRoot, backend, tick) { instance ->
                    focusKey = instanceKey(instance)
                    launchRequestKey = null
                    page = Page.LAUNCH
                }
                        } }
                        Page.LINK -> LinkPage(initialGameRoot = initialGameRoot, backend = backend, serverInstallRunner = serverInstallRunner) { address ->
                            quickPlay = address
                            page = Page.LAUNCH
                        }
                        // 设置页的「启动设置」二级项要刷新信号（重读本机 Java 清单），其它二级项不用
                        Page.SETTINGS -> SubContent(sub) { shownSub -> SettingsPage(
                            backend = backend,
                            subTab = shownSub,
                            refreshTick = tick,
                            theme = theme,
                            launcherLanguage = launcherLanguage,
                            // 换语言同理：立刻重画，同时由设置页把选择写进设置文件。
                            onLauncherLanguageChange = { launcherLanguage = it },

                            trayEnabled = trayEnabled,
                            // 缩放同理：设置页拖一下滑条，这里立刻换 LocalDensity 重画，
                            // 写盘由设置页自己负责。
                            uiScalePercent = uiScale,
                            onUiScaleChange = { uiScale = it },
                            uiFont = uiFont,
                            onUiFontChange = { uiFont = it },
                            // 点了就立刻通知宿主：装上或卸掉托盘图标，比等下次开程序直接。
                            onTrayEnabledChange = {
                                trayEnabled = it
                                onTrayEnabledChanged(it)
                            },
                            // 只改这一层的皮。标题栏由 LaunchedEffect(theme) 回调出去，
                            // 那边会等内容帧提交之后再重画（见 Main.kt 的两个 withFrameNanos），
                            // 所以这里不能提前同步调用，否则标题栏又会抢在内容前面变。
                            onThemeChange = { theme = it },
                            // 账号页换了身份（用这个 / 移除当前那条会自动退回离线）：顶栏跟着变。
                            onIdentityChanged = { identityTick++ },
                            externalLogin = externalLogin,
                            showNews = showNews,
                            onShowNewsChange = { showNews = it },
                            translateNews = translateNews,
                            onTranslateNewsChange = { translateNews = it },
                            translateEndpoint = translateEndpoint,
                            onTranslateEndpointChange = { translateEndpoint = it },
                        ) }
                        Page.MORE -> SubContent(sub) { shownSub -> when (shownSub) {
                            MORE_TAB_ABOUT -> AboutPage(backend = backend)
                            MORE_TAB_DIAG -> DiagnosticPage(backend = backend, initialGameRoot = initialGameRoot)
                            MORE_TAB_TOOLBOX -> ToolboxPage(backend = backend, initialGameRoot = initialGameRoot)
                            else -> HelpPage { target ->
                                // 「去这里」要既切页又选中那一页的二级项：只切页的话，
                                // 用户会落在默认的二级项上，还是找不到说明里说的那个入口。
                                when (target) {
                                    is NavTarget.Tab -> {
                                        if (target.sub != null) {
                                            subSelection[target.page.name] = target.sub
                                        }
                                        page = target.page
                                    }
                                    NavTarget.InstanceSelect -> {
                                        page = Page.LAUNCH
                                        overlay = Overlay.InstanceSelect
                                    }
                                }
                            }
                        } }
                    }
                    }
                    }
                        }
                    }
                }
            }
        }

        // 副页面盖在最上面。不放 when(page) 里：副页面是「从某个页面出发的」，
        // 它自己的返回键负责把它摘掉，底下那一页还留着，回来时状态都在。
        //
        // 必须自己铺一层不透明的底：Compose 的 Box / Surface 会把子项**叠**在一起，
        // 不铺底的话底下那一页的字会从副页面后面透出来 —— preview.17 实测就是这样，
        // 「版本选择」四个字和顶栏的品牌名糊成了一团。
        val currentOverlay = overlay
        // 退出动画那几帧里 overlay 已经被置空，直接读它会让内容先消失、只剩一层空底色
        // 往右滑出去。记住最近一次非空的那个，动画期间继续画它。用 LaunchedEffect 而不是
        // 直接在组合里赋值：组合期写 state 会触发额外一轮重组。
        var lastOverlay by remember { mutableStateOf<Overlay?>(null) }
        LaunchedEffect(currentOverlay) {
            if (currentOverlay != null) lastOverlay = currentOverlay
        }
        val shownOverlay = currentOverlay ?: lastOverlay
        // 副页面是整屏换的，进 12dp、出 8dp；绝对距离不随窗口变宽，也不会滑成整屏。
        // 时长用 SLOW：它比换页「重」一点，慢一点才像被推进来的。
        val overlayMillis = Motion.SLOW
        val overlayShiftIn = with(LocalDensity.current) { Motion.SHIFT_IN.roundToPx() }
        val overlayShiftOut = with(LocalDensity.current) { Motion.SHIFT_OUT.roundToPx() }
        MotionFade(
            visible = currentOverlay != null,
            enter = fadeIn(tween(overlayMillis)) +
                slideInHorizontally(tween(overlayMillis)) { overlayShiftIn },
            exit = fadeOut(tween(overlayMillis)) +
                slideOutHorizontally(tween(overlayMillis)) { overlayShiftOut },
        ) {
            Surface(
                Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                Column(Modifier.fillMaxSize()) {
                    // 副页面盖住主体时，进度卡仍要看得见（实例页、存档页都在副页面里）。
                    RepairJobsPanel(repairJobs, strings)
                    // 副页面以前是「铺满整块、文字从窗口左边缘起」，和主内容区那 24dp 留白
                    // 完全不是一个观感 —— 用户的原话是「离左侧有些近」。这里补上同一档留白，
                    // 窄窗口同样收到 16dp，免得表单被挤成一条。
                    val compactOverlay = rememberCompactWindow()
                    Box(
                        Modifier.fillMaxWidth().weight(1f)
                            .padding(if (compactOverlay) Space.LG else Space.XL),
                    ) {
                    when (shownOverlay) {
                        null -> Unit
                        Overlay.InstanceSelect -> InstancePage(
                            backend = backend,
                            initialGameRoot = initialGameRoot,
                            onBack = { closeOverlay() },
                            onLaunch = { instance, root ->
                                val key = instanceKey(instance)
                                focusKey = key
                                quickTargetInput = ""
                                quickWorldInput = ""
                                // 「直接调用」是扫描到的未登记实例：只把它带到主页并选中，不自动启动。
                                // 「去启动」是已登记实例，照旧一点就启动。
                                // 直调把实例页此刻扫到的游戏根一并带出：启动页只临时切过去，不写全局目录。
                                directLaunchRoot = root
                                launchRequestKey = if (instance.registered) key else null
                                page = Page.LAUNCH
                                closeOverlay()
                            },
                            onOpenSetup = { instance -> openSetup(instance) },
                            onOpenDownload = {
                                subSelection[Page.DOWNLOAD.name] = DOWNLOAD_TAB_VANILLA
                                page = Page.DOWNLOAD
                                closeOverlay()
                            },
                        )
                        is Overlay.InstanceSetup -> {
                            val instance = overlayInstance
                            if (instance == null) {
                                closeOverlay()
                            } else {
                                InstanceDetailPanel(
                                    instance = instance,
                                    backend = backend,
                                    onBack = { closeOverlay() },
                                    onNotice = { println("[setup] " + it) },
                                    // 跳下载页：先记下二级项再切一级页，同时把覆盖层关掉；
                                    // 不关的话覆盖层还盖在上面，用户会以为按钮没反应。
                                    onOpenDownload = { sub ->
                                        // 顺手把这个实例记成启动页的焦点：下载页据此
                                        // 自动挑中「刚才在详情里看的那个」，而不是列表第一个。
                                        overlayInstance?.let { focusKey = instanceKey(it) }
                                        subSelection[Page.DOWNLOAD.name] = sub
                                        page = Page.DOWNLOAD
                                        closeOverlay()
                                    },
                                    // 删完实例：关掉覆盖层并让底下那页重扫（closeOverlay 里会 overlayTick++），
                                    // 否则列表上还留着一条指向已经不存在的目录。
                                    onDeleted = {
                                        println("[setup] instance deleted")
                                        closeOverlay()
                                    },
                                    // 存档页点「进这个世界」：与联机页「直接进」同一个入口，
                                    // 记下目录名、切到启动页、关掉覆盖层。
                                    onLaunchWorld = { world ->
                                        quickPlayWorld = world
                                        // 进世界与直连服务器是两条互斥的路，别把上一个选择留着 ——
                                        // 留着的话 core 会按「存档优先」只进存档，用户会以为直连失效了。
                                        quickPlay = ""
                                        overlayInstance?.let { focusKey = instanceKey(it) }
                                        page = Page.LAUNCH
                                        closeOverlay()
                                    },
                                )
                            }
                        }
                    }
                    }
                }
            }
        }

        // 首次启动挡在最前面。放在主体之后而不是之前：它是覆盖式的弹窗，
        // 底下的页面照常创建，用户在弹窗里犹豫时背景不是一片空白。
        // 「去登录」只切一级页不够 —— 不选二级项的话用户会落在「设置 → 启动设置」上，
        // 找不到填应用 ID 的那张卡（这个问题在帮助页那儿已经踩过一次）。
        FirstRunGate(
            backend = backend,
            onGoAccount = {
                subSelection[Page.SETTINGS.name] = SETTINGS_TAB_ACCOUNT
                page = Page.SETTINGS
            },
            onFinished = { firstRunTick++ },
        )

        // 全局搜索浮层。点一条结果之后：
        //  - 页面类 → 切到那一页（二级项一起带上），浮层关掉；
        //  - 实例 / 模组类 → 直接打开那个实例的设置页，比「先回启动页再找它」少两步。
        // 找不到对应实例（比如刚被删了）就只关浮层，不装作跳过去了。
        if (searchOpen) {
            GlobalSearchDialog(
                instances = searchInstances,
                mods = searchMods,
                loading = searchLoading,
                onPick = { target ->
                    searchOpen = false
                    when (target) {
                        is SearchTarget.Place -> {
                            val sub = target.sub
                            if (sub.isNullOrBlank()) goToPage(target.page) else goToPageAndSub(target.page, sub)
                        }
                        is SearchTarget.Instance -> {
                            val instance = searchInstances.firstOrNull { instanceKey(it) == target.key }
                            if (instance != null) openSetup(instance)
                        }
                    }
                },
                onDismiss = { searchOpen = false },
            )
        }

                // 安装完成：不自动跳页，只弹「安装完成」弹窗；点「去启动」才去启动页。
        installDoneQueue.firstOrNull()?.let { done ->
            AlertDialog(
                onDismissRequest = { installDoneQueue = installDoneQueue.drop(1) },
                title = { Text(strings[UiText.DOWNLOADS_DONE_TITLE]) },
                text = { Text(strings.downloadsFinishedLine(done.name.ifBlank { done.id })) },
                confirmButton = {
                    TextButton(onClick = {
                        installDoneQueue = installDoneQueue.drop(1)
                        focusKey = instanceKey(done)
                        launchRequestKey = null
                        page = Page.LAUNCH
                    }) { Text(strings[UiText.DOWNLOADS_DONE_GO]) }
                },
                dismissButton = {
                    TextButton(onClick = { installDoneQueue = installDoneQueue.drop(1) }) {
                        Text(strings.firstRunPrimaryOk)
                    }
                },
            )
        }

        // 还有版本在跑时的关窗询问。三条路各说各的后果，不替用户选：
        // 「收进托盘」是把窗口藏起来、进程与游戏都留着（托盘里能再叫回来）；
        // 「结束游戏并退出」走的是游戏自己的 stop（会先发退出命令，给存档一点时间）。
        // 没有托盘（onHideToTray 为 null）时退回老的「只关启动器 + 说清后果」。
        if (closeAsk) {
            val busyEntries = remember(runningTick, closeAsk) { runningGames.all() }
            AlertDialog(
                onDismissRequest = { closeAsk = false },
                title = { Text(strings.appCloseTitle(busyEntries.size)) },
                text = {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                        busyEntries.forEach { entry ->
                            Text(
                                entry.name.ifBlank { entry.gameVersion },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            if (onHideToTray != null) {
                                strings[UiText.APP_CLOSE_HIDE_TO_BODY]
                            } else {
                                strings[UiText.APP_CLOSE_NO_TRAY_BODY]
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { closeAsk = false }) { Text(strings[UiText.APP_CLOSE_KEEP_OPEN]) }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.XS)) {
                        val hide = onHideToTray
                        TextButton(onClick = {
                            closeAsk = false
                            // 有托盘就收起来（进程留着，游戏继续），没有就只能是退出。
                            if (hide != null) hide(busyEntries.size) else onCloseConfirmed()
                        }) { Text(if (hide != null) strings[UiText.APP_CLOSE_HIDE_TO_TRAY] else strings[UiText.APP_CLOSE_QUIT_ONLY]) }
                        TextButton(
                            onClick = {
                                closeAsk = false
                                closeScope.launch {
                                    busyEntries.forEach { entry ->
                                        runCancellableCatching { entry.handle.stop() }
                                        runningGames.remove(entry.key)
                                    }
                                    onCloseConfirmed()
                                }
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) { Text(strings[UiText.APP_CLOSE_STOP_GAMES]) }
                    }
                },
            )
        }

        if (closeTasksAsk) {
            AlertDialog(
                onDismissRequest = { closeTasksAsk = false },
                title = { Text(strings.appCloseTasksTitle(runningTasks.size)) },
                text = {
                    Text(
                        strings.appCloseTasksNoTrayBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                confirmButton = {
                    TextButton(onClick = { closeTasksAsk = false }) { Text(strings[UiText.APP_CLOSE_KEEP_OPEN]) }
                },
                dismissButton = {
                    TextButton(onClick = {
                        closeTasksAsk = false
                        onCloseConfirmed()
                    }) { Text(strings[UiText.APP_CLOSE_QUIT_ONLY]) }
                },
            )
        }

        // 点胶囊展开的那张卡：把「哪几个在跑」写出来。
        //
        // 之前这里直接跳到启动页 —— 但启动页只列游戏，长任务（装模组、导整合包、
        // 服务端安装）根本不在那一页，跳过去反而找不到。所以先在这里列清楚，
        // 想去启动页结束游戏再点下面那颗按钮。
        if (runningAsk) {
            val gameEntries = remember(runningTick, runningAsk) { runningGames.all() }
            AlertDialog(
                onDismissRequest = { runningAsk = false },
                title = {
                    Text(strings.appRunningTitle(gameEntries.size, runningTasks.size))
                },
                text = {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                        gameEntries.forEach { entry ->
                            Column {
                                Text(
                                    entry.name.ifBlank { entry.gameVersion },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    entry.directory,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                        // 长任务单独一段：它们没有进程号，也不是「游戏」，混在游戏列表里会让人
                        // 以为那也是能「结束」的游戏；这里的出路是去对应的页面点取消。
                        if (runningTasks.isNotEmpty()) {
                            if (gameEntries.isNotEmpty()) {
                                Spacer(Modifier.height(Space.XS))
                            }
                            Text(
                                strings[UiText.APP_RUNNING_TASKS_HEADER],
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            runningTasks.forEach { task ->
                                val progress = task.progress
                                // 取消不可回头：先展开二级菜单（确认取消 / 取消并删除 / 返回），防手滑。
                                var askCancel by remember(task.id) { mutableStateOf(false) }
                                val taskLabel = if (progress != null && progress.known) {
                                    strings.appTaskProgress(task.title, (progress.fraction * 100).toInt())
                                } else {
                                    task.title
                                }
                                if (askCancel) {
                                    Column(Modifier.fillMaxWidth()) {
                                        Text(taskLabel, style = MaterialTheme.typography.bodyMedium)
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(Space.SM),
                                        ) {
                                            TextButton(onClick = {
                                                TaskCenter.cancelTask(task.id)
                                                askCancel = false
                                            }) { Text(strings[UiText.APP_RUNNING_TASK_CANCEL_CONFIRM]) }
                                            TextButton(onClick = {
                                                TaskCenter.cancelAndDismiss(task.id)
                                                askCancel = false
                                            }) { Text(strings[UiText.APP_RUNNING_TASK_CANCEL_AND_DELETE]) }
                                            TextButton(onClick = { askCancel = false }) {
                                                Text(strings[UiText.APP_RUNNING_TASK_CANCEL_BACK])
                                            }
                                        }
                                    }
                                } else {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(Space.SM),
                                    ) {
                                        Text(
                                            taskLabel,
                                            Modifier.weight(1f),
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        TextButton(onClick = { askCancel = true }) {
                                            Text(strings[UiText.APP_RUNNING_TASK_CANCEL])
                                        }
                                        TextButton(onClick = {
                                            runningAsk = false
                                            when (task.kind) {
                                                TaskKind.MODPACK -> goToPageAndSub(Page.DOWNLOAD, DOWNLOAD_TAB_MODPACK)
                                                TaskKind.SERVER -> goToPageAndSub(Page.DOWNLOAD, DOWNLOAD_TAB_SERVER)
                                                else -> goToPage(Page.DOWNLOAD)
                                            }
                                        }) { Text(strings[UiText.APP_RUNNING_TASK_OPEN]) }
                                    }
                                }
                            }
                            Text(
                                strings[UiText.APP_RUNNING_CANCEL_HINT],
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                confirmButton = {
                    if (gameEntries.isNotEmpty()) {
                        TextButton(onClick = {
                            runningAsk = false
                            goToPage(Page.LAUNCH)
                        }) { Text(strings[UiText.APP_RUNNING_GO_LAUNCH]) }
                    } else {
                        TextButton(onClick = { runningAsk = false }) { Text(strings[UiText.APP_RUNNING_OK]) }
                    }
                },
                dismissButton = {
                    if (gameEntries.isNotEmpty()) {
                        TextButton(onClick = { runningAsk = false }) { Text(strings[UiText.APP_RUNNING_LATER]) }
                    }
                },
            )
        }

        // 完成提示画在最上层：页面的覆盖层与弹窗都可能盖住内容区，但谁都盖不住这里。
        // 没提示时整块不组合，不占位置也不吃点击。
        if (notices.isNotEmpty()) {
            Box(Modifier.fillMaxSize()) {
                NoticeStack(notices, strings) { notice ->
                    Notices.dismiss(notice.id)
                    val sub = notice.gotoSub
                    if (sub != null) {
                        notice.goto?.let { goToPageAndSub(it, sub) }
                    } else {
                        notice.goto?.let(goToPage)
                    }
                }
            }
        }
        }
    }
}

/**
 * 顶部一排五个一级项（照 PCL 的 FormMain.xaml:123-131 那一排 MyRadioButton）。
 *
 * 两处按用户口径改过（preview.19）：
 *  1. 五项**放大并均分**整条宽度。原来是靠左挤着排的一串小字，五个项加起来还没顶栏一半宽，
 *     右边一大片空着 —— 均分之后每一项都是一个大按钮，手指（触屏）与鼠标都好点。
 *  2. 左右两端**可折叠**，收起后各留一个代表标志。品牌名与版本号回答的是
 *     「这是哪个启动器」，看一次就够了；折起来把宽度让给中间那排五分。
 *
 * 为什么顶栏而不是侧栏：横排五项在 16:9 的窗口里只占一行，横着排一眼全看见；
 * 竖排侧栏要吃掉 180~220dp 的宽度，还把「同一件事的入口」摊成好几个一级项。
 */
@Composable
private fun TopBar(
    current: Page,
    onSelect: (Page) -> Unit,
    /**
     * 这一局用谁，写成一行短标签（「正版 · Steve」）。空串表示还不知道，不画这一粒。
     *
     * 摆在顶栏而不是只留在启动页：游戏跑起来之后用户会切去下载页、设置页，
     * 那时候启动页上的身份一个都看不见 —— 与右边那粒「运行中」是同一个理由。
     */
    identityText: String = "",
    /** 悬停补充说明（外置登录挂在哪个服、正版 UUID）。空串不画提示。 */
    identityDetail: String = "",
    /** 点身份那粒：送到「设置 → 账号」。 */
    onOpenIdentity: () -> Unit = {},
    /** 点放大镜（或按 Ctrl+F）：打开全局搜索。 */
    onOpenSearch: () -> Unit = {},
    brandOpen: Boolean = true,
    versionOpen: Boolean = true,
    showLabels: Boolean = true,
    onBrandOpenChange: (Boolean) -> Unit = {},
    onVersionOpenChange: (Boolean) -> Unit = {},
    onShowLabelsChange: (Boolean) -> Unit = {},
) {
    val compact = rememberCompactWindow()
    val tight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() < 720.dp }
    val labelsVisible = showLabels && !tight
    val strings = LocalUiStrings.current
    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(if (compact) 54.dp else 60.dp)
                .padding(horizontal = if (compact) Space.SM else Space.MD, vertical = Space.SM),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 左端：标志 + 名字。点一下收起名字，只剩标志。
            if (tight) {
                Box(Modifier.padding(horizontal = Space.SM, vertical = Space.XS), contentAlignment = Alignment.Center) {
                    BrandMark(24.dp)
                }
            } else HoverTip(text = AccessibleNames.brandToggle(brandOpen, strings)) {
            Row(
                Modifier
                    .clickable { onBrandOpenChange(!brandOpen) }
                    .semantics { contentDescription = AccessibleNames.brandToggle(brandOpen, strings) }
                    .padding(horizontal = Space.SM, vertical = Space.XS),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandMark(if (compact) 24.dp else 28.dp)
                if (brandOpen && !tight) {
                    Spacer(Modifier.width(Space.SM))
                    Column {
                        Text(
                            if (Brand.isPreview) Brand.PREVIEW_NAME_ZH else Brand.NAME_ZH,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        if (!compact) {
                            Text(
                                if (Brand.isPreview) Brand.PREVIEW_NAME_EN else Brand.NAME_EN,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            }
            Spacer(Modifier.width(if (compact) Space.XS else Space.SM))
            // 中间：五项权重均分，把剩下的宽度全吃掉。
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                val glyph = if (compact) 18.dp else 22.dp
                val measurer = rememberTextMeasurer()
                val labelWidths = Page.entries.map { item ->
                    with(LocalDensity.current) {
                        measurer.measure(
                            AnnotatedString(strings.pageName(item)),
                            MaterialTheme.typography.titleMedium,
                        ).size.width.toDp()
                    }
                }
                // 顶栏文字↔图标翻转也加滞回（2026-12-31 抖动反馈）：拖拽经过
                // 临界宽度时普通布尔判定会来回翻。现在放不下立即藏；要恢复文字
                // 得富余出 24dp 仍放得下才行，中间保持原状态。
                var labelsFit by remember { mutableStateOf(true) }
                val fitsNow = topBarLabelsFit(maxWidth, labelWidths, glyph)
                val fitsWithSlack = topBarLabelsFit(maxWidth + 24.dp, labelWidths, glyph)
                if (!labelsFit && fitsWithSlack) labelsFit = true
                if (labelsFit && !fitsNow) labelsFit = false
                val tabLabelsVisible = labelsVisible && labelsFit
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Page.entries.forEach { item ->
                    // 悬停给一句「这项叫什么 + 快捷键」：文字藏起来时只看图标认不全，
                    // 而快捷键不写出来，没人会知道它存在。
                    HoverTip(
                        text = strings.pageName(item) + "  ·  " + pageShortcut(item),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    ) {
                        TopTab(
                            page = item,
                            selected = item == current,
                            showLabel = tabLabelsVisible,
                            glyphSize = glyph,
                            modifier = Modifier.fillMaxSize(),
                        ) { onSelect(item) }
                    }
                    }
                }
            }
            // 右端：在跑的版本数 + 文字开关 + 版本号。
            //
            // 为什么摆在顶栏而不是只留在启动页：游戏跑起来之后，用户会切去下载页装模组、
            // 去设置里改内存，这时启动页上那些「运行中」标记全看不见了。顶栏是每一页都在的，
            // 一个数字就够说明「还开着」，点一下回到启动页去结束。
            // 两类分开数：胶囊上的数字是「几个游戏在跑」，只有游戏一个都没有、但后台还有长任务时，
            // 才改显示任务数 —— 否则「1」到底是游戏还是装模组，用户看不出来。
            // 点开的那张卡里两类分开列，各自说得清。
            if (identityText.isNotBlank()) {
                Spacer(Modifier.width(if (compact) Space.XS else Space.SM))
                IdentityPill(
                    text = identityText,
                    detail = identityDetail,
                    compact = compact,
                    onClick = onOpenIdentity,
                    strings = strings,
                )
            }
            // 放大镜摆在文字开关左边：它和「这一排怎么显示」不是一类事，
            // 但又在同一端 —— 五个一级项占满中间，右边这一串是「随时能用的小工具」。
            // 悬停说明里写上 Ctrl+F：不写出来没人知道有这个键。
            Spacer(Modifier.width(if (compact) Space.XS else Space.SM))
            HoverTip(text = strings[UiText.APP_SEARCH_TOOLTIP]) {
                Box(
                    Modifier
                        .clickable(onClick = onOpenSearch)
                        .semantics { contentDescription = AccessibleNames.search(strings) }
                        .padding(horizontal = Space.SM, vertical = Space.SM),
                    contentAlignment = Alignment.Center,
                ) {
                    SearchGlyph(
                        size = if (compact) 18.dp else 20.dp,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            // 文字开关放在这里而不是某个一级项里：它改的是「这一排怎么显示」，
            // 不是某一页的内容，塞进任何一项下面都属于找错地方。
            if (!tight) {
            Spacer(Modifier.width(if (compact) Space.XS else Space.SM))
            HoverTip(text = AccessibleNames.labelToggle(showLabels, strings)) {
                Box(
                    Modifier
                        .clickable { onShowLabelsChange(!showLabels) }
                        .semantics { contentDescription = AccessibleNames.labelToggle(showLabels, strings) }
                        .padding(horizontal = Space.SM, vertical = Space.SM),
                    contentAlignment = Alignment.Center,
                ) {
                    LabelToggle(
                        size = if (compact) 18.dp else 20.dp,
                        expanded = showLabels,
                        tint = if (showLabels) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
            }
            if (tight) {
                Box(Modifier.padding(horizontal = Space.SM, vertical = Space.XS), contentAlignment = Alignment.Center) {
                    VersionDot(18.dp)
                }
            } else HoverTip(text = AccessibleNames.versionToggle(versionOpen, strings)) {
                Box(
                    Modifier
                        .clickable { onVersionOpenChange(!versionOpen) }
                        .semantics { contentDescription = AccessibleNames.versionToggle(versionOpen, strings) }
                        .padding(horizontal = Space.SM, vertical = Space.XS),
                    contentAlignment = Alignment.Center,
                ) {
                    if (versionOpen && !tight) {
                        Text(
                            "v" + Brand.version,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    } else {
                        VersionDot(18.dp)
                    }
                }
            }
        }
    }
}

/**
 * 一个一级项：均分宽度、居中、选中时底色加底部一条高亮。
 *
 * 图标在左、文字在右，照 PCL 的顶栏（FormMain.xaml:123-131 那排 MyRadioButton 每个都带图标）。
 * 文字可以藏起来（showLabel），藏起来之后项还是那个项、位置不变 —— 所以只靠图标也认得出。
 *
 * 底部那条高亮是给「选中」加第二层信号的 —— 只有底色的话，在深色主题里
 * primary 的 12% 透明度和 surfaceVariant 差别很小，一眼看不出来点在哪一项上。
 */
/**
 * 顶栏五个一级项均分后放不放得下「图标 + 间距 + 页名 + 两侧内边距」。
 * 只要有一条放不下就整排只留图标（悬停提示与读屏名已有），避免半排有字半排没字。
 */
internal fun topBarLabelsFit(availableWidth: Dp, labelWidths: List<Dp>, glyphSize: Dp): Boolean {
    if (labelWidths.isEmpty()) return false
    val perTab = availableWidth / labelWidths.size.toFloat()
    val need = glyphSize + Space.SM + Space.XS * 2
    return labelWidths.all { need + it <= perTab }
}

@Composable
private fun TopTab(
    page: Page,
    selected: Boolean,
    showLabel: Boolean,
    glyphSize: Dp,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val strings = LocalUiStrings.current
    // 选中态的颜色跟着走一小段，而不是「啪」地换色：顶栏是鼠标最常经过的地方，
    // 硬切会让人误以为点错了地方又点回来。
    // 用 motionColorAsState 而不是 animateColorAsState：勾了「少动一点」时它直接给目标色，
    // 不建动画。顶栏是鼠标最常经过的地方，这条过渡开着的时候每帧都在重组。
    val tint by motionColorAsState(
        targetValue = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "tabTint",
    )
    val tabBackground by motionColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.12f) else Color.Transparent,
        label = "tabBg",
    )
    Box(
        modifier
            .padding(horizontal = Space.XS)
            .background(tabBackground, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            // 文字藏起来之后这一项只剩一个自绘图形，屏幕阅读器拿到的是一片空白 ——
            // 念页名，与界面上写的那两个字一致。
            .semantics { contentDescription = AccessibleNames.pageTab(strings.pageName(page)) },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (showLabel) Space.SM else 0.dp),
        ) {
            TabGlyph(page = page, size = glyphSize, tint = tint)
            if (showLabel) {
                Text(
                    text = strings.pageName(page),
                    style = MaterialTheme.typography.titleMedium,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(if (showLabel) 0.46f else 0.34f)
                    .height(2.5.dp)
                    .background(accent, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)),
            )
        }
    }
}

/**
 * 顶栏右端那颗「N 个在跑」的胶囊。
 *
 * 用主色底 + 主色字，旁边配一个小三角（游戏的形状）而不是文字标签：
 * 顶栏这一排都是中性灰的字，唯一带色的一块自然就是「正在发生的事」。
 * 数量只有 1 时也写「1」，不省成「运行中」—— 多开是这一版的关键能力，
 * 数字要一直在，用户才会意识到「原来还能再开一个」。
 */
@Composable
private fun IdentityPill(
    text: String,
    detail: String,
    compact: Boolean,
    onClick: () -> Unit,
    strings: UiStrings = UiStringsZhCn,
) {
    val accent = MaterialTheme.colorScheme.onSurfaceVariant
    // 与「运行中」那粒同一个形状（圆角底 + 一行字），但配色不同：
    // 那一粒是 primary（提醒「有东西在跑」），这一粒是次要色（常驻信息，不需要抢眼）。
    val background by motionColorAsState(
        targetValue = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
        label = "identityPillBg",
    )
    val content: @Composable () -> Unit = {
        Row(
            Modifier
                .background(background, CircleShape)
                .clickable(onClick = onClick)
                // 悬停里那句补充说明（外置登录挂在哪个服）读屏拿不到，并进标签里。
                .semantics { contentDescription = AccessibleNames.identityPill(text, detail, strings) }
                .padding(horizontal = if (compact) Space.SM else Space.SM, vertical = Space.XS),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.XS),
        ) {
            // 一个小头像位：用一个圆点而不是图标 —— 顶栏已经有五个自绘图标了，
            // 再加一个「人」的形状会跟「设置」那个六边形在 20dp 下分不清。
            Box(
                Modifier
                    .size(if (compact) 6.dp else 7.dp)
                    .background(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                        CircleShape,
                    ),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                maxLines = 1,
                // 名字可能很长（外置登录、玩家的中文名 + 服务器名）：截断而不是撑开顶栏。
                // 被截断的部分去悬停提示里看全。
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = if (compact) 92.dp else 150.dp),
            )
        }
    }
    // 名字被省略号截断时，悬停要看得到完整名字；详情（服务器/UUID）有就一起显示。
    val tip = if (detail.isBlank()) text else text + "\n" + detail
    HoverTip(tip) { content() }
}

/**
 * 后台修复进度区：非模态，切页与副页面都看得见。占的是布局位置，不盖内容也不挡点击。
 */
@Composable
private fun RepairJobsPanel(jobs: List<RepairJob>, strings: UiStrings) {
    if (jobs.isEmpty()) return
    val compact = rememberCompactWindow()
    Column(
        Modifier.fillMaxWidth().padding(
            horizontal = if (compact) Space.LG else Space.XL,
            vertical = Space.XS,
        ),
        verticalArrangement = Arrangement.spacedBy(Space.XS),
    ) {
        jobs.forEach { job -> RepairJobCard(job, strings) }
    }
}

@Composable
private fun RepairJobCard(job: RepairJob, strings: UiStrings) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Space.MD, vertical = Space.SM),
            verticalArrangement = Arrangement.spacedBy(Space.XS),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    job.title,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (job.finished) {
                    TextButton(onClick = { RepairRunner.dismiss(job.id) }) {
                        Text(strings[UiText.SAVES_REPAIR_CLOSE])
                    }
                }
            }
            if (job.finished) {
                if (job.notice.isNotBlank()) {
                    Text(
                        job.notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (job.noticeIsError) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                    )
                }
            } else {
                val stageText = job.stage?.let { strings.repairStageText(it) }.orEmpty()
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    Text(
                        stageText,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    job.fraction?.let { fraction ->
                        Text(
                            strings.repairPercent(fraction),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val progressName = job.title + " " + stageText
                val fraction = job.fraction
                if (fraction != null) {
                    LinearProgressIndicator(
                        progress = { fraction.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = AccessibleNames.progress(progressName, strings) },
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = AccessibleNames.progress(progressName, strings) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RunningPill(
    runningGames: Int,
    runningTasks: Int,
    compact: Boolean,
    onClick: () -> Unit,
    strings: UiStrings = UiStringsZhCn,
) {
    val accent = MaterialTheme.colorScheme.primary
    val background by motionColorAsState(
        targetValue = accent.copy(alpha = 0.14f),
        label = "runningPillBg",
    )
    // 界面上只有一个数字，旁边一个三角表示「游戏」。看得见的人能推断出这个数说的是什么，
    // 读屏听到「1」等于没听 —— 所以屏幕上那个数照旧，标签里把主语补全，口径也在这里分开：
    // 有游戏说游戏，只有任务才说任务。胶囊本来只在有东西跑的时候才画（调用点判过），
    // 但暂停 / 结束的瞬间两类都可能同时归零，那时屏幕上不写数，标签也跟着空着。
    val count = if (runningGames > 0) runningGames else runningTasks
    val spoken = AccessibleNames.runningPill(runningGames, runningTasks, strings)
    Row(
        Modifier
            .background(background, CircleShape)
            .clickable(onClick = onClick)
            .semantics { if (spoken.isNotBlank()) contentDescription = spoken }
            .padding(horizontal = if (compact) Space.SM else Space.SM, vertical = Space.XS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.XS),
    ) {
        Canvas(Modifier.size(if (compact) 11.dp else 12.dp)) {
            val w = this.size.width
            val tri = Path().apply {
                moveTo(w * 0.16f, w * 0.06f)
                lineTo(w * 0.94f, w * 0.5f)
                lineTo(w * 0.16f, w * 0.94f)
                close()
            }
            drawPath(tri, accent)
        }
        if (count > 0) {
            Text(
                count.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
            )
        }
    }
}

/**
 * 五个一级项的图标，照 PCL 顶栏那一排：启动是播放三角、下载是落进托盘的下箭头、
 * 联机是 wifi 弧、设置是六边形里一个圆、更多是四宫格。
 *
 * 全部 Canvas 自绘：ui 模块没有图标库依赖，为五个 20dp 的图形拉一整个 material-icons
 * 不划算，而且图标库里的形状和 PCL 那套对不上。
 */
@Composable
private fun TabGlyph(page: Page, size: Dp, tint: Color) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val line = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (page) {
            Page.LAUNCH -> {
                // 播放三角：这一项的动作就是「开游戏」
                val tri = Path().apply {
                    moveTo(w * 0.30f, h * 0.18f)
                    lineTo(w * 0.82f, h * 0.5f)
                    lineTo(w * 0.30f, h * 0.82f)
                    close()
                }
                drawPath(tri, tint)
            }
            Page.DOWNLOAD -> {
                // 下箭头落进托盘
                drawLine(tint, Offset(w * 0.5f, h * 0.12f), Offset(w * 0.5f, h * 0.6f), w * 0.11f, StrokeCap.Round)
                val head = Path().apply {
                    moveTo(w * 0.28f, h * 0.4f)
                    lineTo(w * 0.5f, h * 0.64f)
                    lineTo(w * 0.72f, h * 0.4f)
                }
                drawPath(head, tint, style = line)
                val tray = Path().apply {
                    moveTo(w * 0.16f, h * 0.7f)
                    lineTo(w * 0.16f, h * 0.88f)
                    lineTo(w * 0.84f, h * 0.88f)
                    lineTo(w * 0.84f, h * 0.7f)
                }
                drawPath(tray, tint, style = line)
            }
            Page.LINK -> {
                // wifi：三段同心弧 + 底部一个点，弧口朝下
                val cx = w * 0.5f
                val cy = h * 0.82f
                listOf(0.46f, 0.30f, 0.15f).forEach { frac ->
                    val radius = w * frac
                    drawArc(
                        color = tint,
                        startAngle = 200f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(cx - radius, cy - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = w * 0.1f, cap = StrokeCap.Round),
                    )
                }
                drawCircle(tint, radius = w * 0.075f, center = Offset(cx, cy))
            }
            Page.SETTINGS -> {
                // 六边形外框 + 中心一个圆（PCL 的设置图标就是这个结构）
                val hex = Path()
                val radius = w * 0.44f
                for (i in 0 until 6) {
                    val angle = Math.toRadians((60.0 * i - 90.0))
                    val x = w * 0.5f + (radius * Math.cos(angle)).toFloat()
                    val y = h * 0.5f + (radius * Math.sin(angle)).toFloat()
                    if (i == 0) hex.moveTo(x, y) else hex.lineTo(x, y)
                }
                hex.close()
                drawPath(hex, tint, style = line)
                drawCircle(tint, radius = w * 0.14f, center = Offset(w * 0.5f, h * 0.5f))
            }
            Page.MORE -> {
                // 四宫格：三个圆角方块 + 一个方框，读起来是「还有别的」
                val cell = w * 0.34f
                val gap = w * 0.12f
                val origin = (w - cell * 2f - gap) / 2f
                for (row in 0 until 2) {
                    for (col in 0 until 2) {
                        drawRoundRect(
                            color = tint,
                            topLeft = Offset(origin + col * (cell + gap), origin + row * (cell + gap)),
                            size = Size(cell, cell),
                            cornerRadius = CornerRadius(w * 0.07f),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 顶栏右端那个「显示文字 / 只留图标」的开关：三条横线，展开时右边多一道竖线收口。
 * 收起后图标变淡，一眼能看出当前是哪种状态。
 */
@Composable
private fun LabelToggle(size: Dp, expanded: Boolean, tint: Color) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.11f
        val ys = listOf(0.24f, 0.5f, 0.76f)
        ys.forEachIndexed { i, frac ->
            val endX = if (expanded) w * 0.86f else w * 0.62f + i * w * 0.08f
            drawLine(
                color = tint,
                start = Offset(w * 0.14f, h * frac),
                end = Offset(endX, h * frac),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
        if (expanded) {
            // 展开状态再加一道竖线，像「文字就在这几行里」
            drawLine(
                color = tint,
                start = Offset(w * 0.9f, h * 0.24f),
                end = Offset(w * 0.9f, h * 0.76f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}
/**
 * 放大镜。
 *
 * 和 [LabelToggle] 一样自己用 Canvas 画：ui 模块没有图标库依赖，
 * 为一个 20dp 的图标拉一整套不划算，而这个形状本身就是「一个圆 + 一根斜线」。
 */
@Composable
private fun SearchGlyph(size: Dp, tint: Color) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.11f
        val radius = w * 0.30f
        drawCircle(
            color = tint,
            radius = radius,
            center = Offset(w * 0.42f, h * 0.42f),
            style = Stroke(width = stroke),
        )
        // 手柄从圆圈右下沿伸出去，角度 45°，长度到画布边缘为止。
        drawLine(
            color = tint,
            start = Offset(w * 0.63f, h * 0.63f),
            end = Offset(w * 0.88f, h * 0.88f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * 品牌标志：一颗蛋（鸭嘴兽是从蛋里孵出来的，「孵化版」也接着这层意思）。
 *
 * 自己用 Canvas 画而不是引图标库：ui 模块没有 material-icons 依赖，
 * 为一个 24dp 的标志拉一整个图标库不划算。
 */
@Composable
private fun BrandMark(size: Dp) {
    val accent = MaterialTheme.colorScheme.primary
    val crack = MaterialTheme.colorScheme.surfaceVariant
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val egg = Path().apply {
            moveTo(w * 0.5f, h * 0.06f)
            cubicTo(w * 0.86f, h * 0.15f, w * 0.93f, h * 0.62f, w * 0.5f, h * 0.96f)
            cubicTo(w * 0.07f, h * 0.62f, w * 0.14f, h * 0.15f, w * 0.5f, h * 0.06f)
            close()
        }
        drawPath(egg, accent)
        // 一道裂纹：两点之间折一下，暗示「刚孵出来」。
        val zig = Path().apply {
            moveTo(w * 0.18f, h * 0.56f)
            lineTo(w * 0.34f, h * 0.44f)
            lineTo(w * 0.5f, h * 0.58f)
            lineTo(w * 0.66f, h * 0.46f)
            lineTo(w * 0.84f, h * 0.58f)
        }
        drawPath(
            zig,
            crack,
            style = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/** 版本号收起后的那个小标：一个空心圆加中心点，意思是「关于 / 版本」。 */
@Composable
private fun VersionDot(size: Dp) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        drawCircle(
            color,
            radius = w * 0.42f,
            center = Offset(w * 0.5f, h * 0.5f),
            style = Stroke(width = w * 0.11f),
        )
        drawCircle(color, radius = w * 0.13f, center = Offset(w * 0.5f, h * 0.5f))
    }
}

/**
 * 同一页里换二级项时的过渡：只淡入淡出，不带位移。
 *
 * 为什么不做左右滑：左列是竖排的，二级项之间的关系是「上下换一栏」，横向位移会暗示
 * 「翻到旁边去了」，跟左列的方向对不上。换一级页才带一点点横向位移（见上面 AnimatedContent）。
 *
 * 只有下载、设置、更多三页有二级项，所以只有它们用到这一层。
 */
@Composable
private fun SubContent(current: String, content: @Composable (String) -> Unit) {
    // MotionCrossfade 在勾了「少动一点」时直接画新一栏，不建 Crossfade。
    MotionCrossfade(target = current, label = "subTab") { shown ->
        content(shown)
    }
}

/**
 * 左列二级项（PCL 的 PageDownloadLeft / PageSetupLeft 那种）。
 *
 * 只有当前一级项配了二级表才画这一列：启动页和联机页没有，内容区就自己铺满
 * —— 少一列空槽比留一条留白条纹好。
 *
 * 二级项右侧的刷新按钮照 PCL 的 MyListItem.Buttons 做：刷新是这一项的属性，
 * 不是内容区顶部的一个控件。
 */
@Composable
private fun SubColumn(
    tabs: List<SubTab>,
    currentSub: String,
    onSelectSub: (String) -> Unit,
    onRefreshSub: (String) -> Unit,
) {
    val strings = LocalUiStrings.current
    // 窄窗口收到 150dp：这一列只放短标签，不需要更宽。
    // 英文的 Download settings / Launch settings 在窄窗口里放不下时会折成两行；
    // 行高跟着文字长，不会把布局顶破。
    val compact = rememberCompactWindow()
    Surface(
        modifier = Modifier.width(
            if (compact) 150.dp else 176.dp,
        ).fillMaxHeight(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    ) {
        Column(Modifier.fillMaxHeight()) {
            // 项多或界面放大到 150% 时一列放不下：标签区自己可滚，页脚钉在底部，
            // 否则「光影包／服务端」「其他」会被高度裁掉且滚不到。
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (compact) Space.SM else Space.MD, vertical = Space.MD),
            ) {
            tabs.forEach { sub ->
                    val active = sub.id == currentSub
                    // 选中底色淡进去而不是跳过去：二级项切换本身是 Crossfade，
                    // 左边这一列如果硬切，两边节奏就对不上了。
                    val rowBackground by motionColorAsState(
                        targetValue = if (active) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        } else {
                            Color.Transparent
                        },
                        label = "subBg",
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = Space.XS)
                            .background(rowBackground, MaterialTheme.shapes.small)
                            .clickable { onSelectSub(sub.id) }
                            .padding(start = Space.MD, end = Space.XS, top = Space.SM, bottom = Space.SM),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            strings.subName(sub),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (active) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        if (sub.refreshable) {
                            // 用「↻」字符而不是 material-icons：ui 模块没有 icons 依赖，
                            // 为一个按钮引一整个图标库不划算。
                            // 左列十几行，每行右边都是一模一样的「↻」：标签必须带上是哪一项，
                            // 否则屏幕上十个刷新按钮，屏幕阅读器里就是十个「刷新」。
                            IconButton(
                                onClick = { onRefreshSub(sub.id) },
                                modifier = Modifier
                                    .size(24.dp)
                                    .semantics { contentDescription = AccessibleNames.refreshSub(strings.subName(sub), strings) },
                            ) {
                                Text(
                                    "↻",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
            }
            }
            Text(
                if (strings === UiStringsEnUs) Brand.DISCLAIMER_SHORT_EN else Brand.DISCLAIMER_SHORT,
                Modifier.padding(horizontal = if (compact) Space.SM else Space.MD, vertical = Space.MD),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
