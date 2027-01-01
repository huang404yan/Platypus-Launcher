package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.engine.task.TaskCenter
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.engine.download.DownloadPreference
import io.github.huang404yan.platypus.core.engine.download.DownloadSource
import io.github.huang404yan.platypus.core.engine.download.DownloadSources
import io.github.huang404yan.platypus.core.engine.download.ProbeResult
import io.github.huang404yan.platypus.core.engine.download.SourceProbe
import io.github.huang404yan.platypus.core.engine.install.VanillaInstaller
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.instance.MemoryDefaults
import io.github.huang404yan.platypus.core.engine.launch.GameOptions
import io.github.huang404yan.platypus.core.engine.saves.AutoBackupPolicy
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import io.github.huang404yan.platypus.core.engine.settings.UiFont
import io.github.huang404yan.platypus.core.engine.settings.UiScale
import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.theme.LauncherTheme
import io.github.huang404yan.platypus.core.engine.theme.paletteOf
import io.github.huang404yan.platypus.core.engine.theme.launcherThemeOf
import io.github.huang404yan.platypus.core.engine.settings.JsonSettingsRepository
import io.github.huang404yan.platypus.core.engine.settings.SettingsTransfer
import io.github.huang404yan.platypus.core.engine.settings.SettingsImport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 「启动设置」二级项的 id，与 Navigation.kt 里 PAGE_SUB_TABS 的定义对应。 */
const val SETTINGS_TAB_LAUNCH = "launch"

/** 「界面」二级项的 id。 */
const val SETTINGS_TAB_UI = "ui"

/** 「账号」二级项的 id。 */
const val SETTINGS_TAB_ACCOUNT = "account"

/** 下载连接数的几个常停档位：8 条是保守值，16 条是代码里的默认，64 条是上限。 */
private val CONNECTION_PRESETS = listOf(8, DownloadPreference.DEFAULT_CONNECTIONS, 32, DownloadPreference.MAX_CONNECTIONS)

/** 「下载设置」二级项的 id：下载源、服务地址与并发等下载偏好。 */
const val SETTINGS_TAB_DOWNLOAD = "download"

/** 「存档」二级项的 id：自动备份的开关、间隔与保留份数。 */
const val SETTINGS_TAB_SAVES = "saves"

/** 「其他」二级项的 id。 */
const val SETTINGS_TAB_OTHER = "other"

/**
 * 设置页：启动器级别的三件事——离线用户名、默认游戏目录、默认内存。
 *
 * 都直接决定「双击能不能玩起来」：名字写死改不了、目录每次重填、新实例内存给错，
 * 都会把用户堵在启动前。实例自己的内存仍在「版本设置」里改、存在 instances.json 里，
 * 这里只决定「新建实例的初值」。
 *
 * 读写都走 [io.github.huang404yan.platypus.core.engine.settings.SettingsRepository]，
 * 界面只管输入与提示，不碰文件。
 *
 * 二级导航把这一页按「改了会影响什么」拆开：启动设置（目录、内存与隔离）、下载设置、存档、
 * 界面（主题、模式、语言、缩放、托盘）、账号、其他（文件位置与导入导出）。
 *
 * 没有整页保存按钮：每个字段改完就单独落盘并立即生效，失败回滚该字段并给出提示。
 * 「恢复默认」只出现在启动设置与存档页，且只重置该页自己的字段。
 */
@Composable
fun SettingsPage(
    backend: LauncherBackend?,
    /** 五个二级项之一：见 [SETTINGS_TAB_LAUNCH] 与它下面那四个常量。 */
    subTab: String = SETTINGS_TAB_LAUNCH,
    /**
     * 侧边栏那个「↻」的计数，只有「Java」页用得上（重读一次官方运行时清单）。
     *
     * 别的二级项没有可重读的远端清单，传了也不理 —— 与下载页那几项同一个约定。
     */
    refreshTick: Int = 0,
    /**
     * 当前生效的配色。
     *
     * 由 [App] 持有而不是这一页：主题挂在最外层，改它等于换一层皮。这一页只负责
     * 「把用户选的存下来」和「告诉上层立刻换」。
     */
    theme: LauncherTheme = LauncherTheme.AUTO,
    /** 用户点了另一套配色：上层立刻换，同时这一页把它写进设置。 */
    onThemeChange: (LauncherTheme) -> Unit = {},
    /**
     * 当前界面模式。
     *
     * 与 [theme] 同一套约定：由 [App] 持有，这一页只负责「把用户选的存下来」
     * 和「告诉上层立刻重画」—— 左列怎么分组、各页露哪些块都由上层那份状态决定。
     */
    uiMode: UiMode = UiMode.DEFAULT,
    /** 用户点了另一档模式：上层立刻换，同时这一页把它写进设置。 */
    onUiModeChange: (UiMode) -> Unit = {},

    /**
     * 当前界面语言。
     *
     * 与 [theme]、[uiMode] 是同一套约定：由 [App] 持有并决定整棵树用哪份文案，
     * 这一页只负责「把用户选的存下来」和「告诉上层立刻换」。
     *
     * 默认按系统语言猜，与 [App] 里的初值同源 —— 单独测这一页时看到的是
     * 「这台机器本来会显示的那种语言」，不是一个假的默认值。
     */
    launcherLanguage: LauncherLanguage = LauncherLanguage.systemDefault(),
    /** 用户点了另一种语言：上层立刻换，同时这一页把它写进设置。 */
    onLauncherLanguageChange: (LauncherLanguage) -> Unit = {},

    /**
     * 「收进通知区」（托盘）开关。
     *
     * 同一套约定：由 [App] 持有并立刻通知宿主去装/卸图标，这一页只负责存下来。
     * 默认关 —— 关窗口就是真退出，不再出现「以为关了其实还在后台」。
     */
    trayEnabled: Boolean = false,
    /** 用户改了这个开关：上层立刻通知宿主装/卸托盘，同时写进设置。 */
    onTrayEnabledChange: (Boolean) -> Unit = {},
    /**
     * 当前界面缩放百分比（80 ~ 150，100 = 不缩放）。
     *
     * 与 [uiMode]、[launcherLanguage] 是同一套约定：由 [App] 在最外层灌进 Density，
     * 这一页只负责「把用户选的存下来」和「告诉上层立刻重画」。
     */
    uiScalePercent: Int = UiScale.DEFAULT_PERCENT,
    /** 用户拖了缩放滑条：上层立刻重画，同时这一页把它写进设置。 */
    onUiScaleChange: (Int) -> Unit = {},
    /** 当前界面字体：[UiFont.SYSTEM] 跟随系统，[UiFont.BUILTIN] 内置思源黑体。 */
    uiFont: String = UiFont.SYSTEM,
    /** 用户换了界面字体：上层立刻重画，同时这一页把它写进设置。 */
    onUiFontChange: (String) -> Unit = {},
    /** 主页新闻卡片是否显示（H20）；关闭后卡片不画、不联网拉取。 */
    showNews: Boolean = true,
    onShowNewsChange: (Boolean) -> Unit = {},
    /** 新闻是否翻译成界面语言（H15，默认关）。 */
    translateNews: Boolean = false,
    onTranslateNewsChange: (Boolean) -> Unit = {},
    /** 翻译服务端点；空串 = 内置的 MCIM 类默认端点。 */
    translateEndpoint: String = "",
    onTranslateEndpointChange: (String) -> Unit = {},
    /**
     * 这一页把「这一局用谁」改掉了。
     *
     * 与 [onUiModeChange] 同一套：改的选择由这一页写盘，但顶栏那粒身份由上层持有，
     * 它看不见这里 —— 喊一声让它重读。触发点只有 [useAccount]（换号、改回离线，
     * 以及「移除的正好是当前那条」时那次自动退回离线）。
     */
    onIdentityChanged: () -> Unit = {},
    /** 与启动页共用的外置登录草稿和任务。 */
    externalLogin: ExternalLoginState? = null,
) {
    val strings = LocalUiStrings.current
    val downloadPrefs = LocalDownloadPreferences.current
    if (backend == null) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(strings[UiText.SETTINGS_TITLE], style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(
                strings[UiText.SETTINGS_NO_BACKEND],
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        return
    }

    val repository = backend.settings
    if (repository == null) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(strings[UiText.SETTINGS_TITLE], style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(
                strings[UiText.SETTINGS_NO_STORE],
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        return
    }

    val scope = rememberCoroutineScope()

    var username by remember { mutableStateOf(LauncherSettings.DEFAULT_OFFLINE_USERNAME) }
    var gameRoot by remember { mutableStateOf("") }
    var memoryText by remember { mutableStateOf(Instance.DEFAULT_MEMORY_MB.toString()) }
    /** 内存显示单位偏好：AUTO（大值带 GB 尾巴）/ MB / GB，写进设置。 */
    var memoryUnitText by remember { mutableStateOf("AUTO") }
    /**
     * 默认内存用「自动（按物理内存算）」还是用手上这个数。
     *
     * 自动时 [memoryText] 仍然跟着算出来的值走 —— 它代表「下次保存会写进设置的那个数」，
     * 也是滑条画的位置。这样用户从自动切回手动时，滑条就停在刚刚看到的那个数上，
     * 不会跳回某个陌生的老值。
     */
    var memoryAuto by remember { mutableStateOf(true) }
    val autoMemoryMb = MemoryDefaults.autoMb(SystemMemory.totalMb)
    /** 新建实例默认开不开隔离；真正读它的是 [InstanceLayouts.effectiveIsolated]，这里只是编辑那一格。 */
    var defaultIsolation by remember { mutableStateOf(true) }
    /** 进游戏用哪个语言；空串 = 跟随系统。 */
    var gameLanguage by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }
    var loadedFrom by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var noticeIsError by remember { mutableStateOf(false) }
    var savedAt by remember { mutableStateOf(0L) }
    var activeAccountUuid by remember { mutableStateOf("") }
    var microsoftClientId by remember { mutableStateOf("") }
    var downloadSource by remember { mutableStateOf(DownloadSource.DEFAULT.id) }
    var autoBackupEnabled by remember { mutableStateOf(AutoBackupPolicy.DEFAULT.enabled) }
    var autoBackupHours by remember { mutableStateOf(AutoBackupPolicy.DEFAULT.intervalHours.toString()) }
    var autoBackupKeep by remember { mutableStateOf(AutoBackupPolicy.DEFAULT.keep.toString()) }
    var curseForgeKey by remember { mutableStateOf("") }
    /** 空壳包的镜像根；完整版恒为空串，界面上也不显示这一格。 */
    var serverBase by remember { mutableStateOf("") }
    /**
     * 这一页手上那份界面模式。
     *
     * 与 [theme] 不同，它同时由上层（[App]）传进来：那一份是「正在生效的」，
     * 这一份是「设置文件里记着的」。正常情况下两者一致，点一下就是先改上层再写盘。
     */
    var uiModeText by remember { mutableStateOf(UiMode.DEFAULT.id) }
    /**
     * 这一格存的是空串或某个语言的 id：空串 = 跟随系统。
     *
     * 与 [uiModeText] 不同，空串在这里是有意义的值（不是「还没读到」），
     * 所以用字符串而不是 [LauncherLanguage] 存 —— 枚举里没有「跟随系统」这一项，
     * 硬塞一个进去会让「跟随系统」变成一个能被写进文件的假语言。
     */
    var languageText by remember { mutableStateOf("") }
    /** 这一页手上那份托盘开关。与 [uiModeText] 同理：上层那份正在生效，这份是要写进文件的。 */
    var trayText by remember { mutableStateOf(false) }
    /** 这一页手上那份界面缩放百分比。与 [trayText] 同理。 */
    var scaleText by remember { mutableStateOf(UiScale.DEFAULT_PERCENT) }
    /** 这一页手上的界面字体。与 [scaleText] 同理：上层那份正在生效，这份是要写进文件的。 */
    var fontText by remember { mutableStateOf(UiFont.SYSTEM) }
    /** 这一页手上的新闻设置三格。与前几项同理：上层那份正在生效，这份是要写进文件的。 */
    var showNewsText by remember { mutableStateOf(true) }
    var translateNewsText by remember { mutableStateOf(false) }
    var translateEndpointText by remember { mutableStateOf("") }
    /** 同时下几个文件；0 = 自适应（交给 [DownloadPreference.effectiveConnections] 换算）。 */
    var downloadConnections by remember { mutableStateOf(0) }
    /** 同时跑几个长任务（一键安装 / 整合包导入 / 服务端安装共用这一个上限）。 */
    var parallelTasks by remember { mutableStateOf(LauncherSettings.DEFAULT_PARALLEL_TASKS) }
    /** 最近一次成功读写的设置快照：单字段提交在盘上最新值上 copy，失败时从这里回滚。 */
    var base by remember { mutableStateOf(LauncherSettings()) }

    /** 导出 / 导入正在读写盘：两个按钮跟着禁用，免得连点两下同时写同一个文件。 */
    var transferBusy by remember { mutableStateOf(false) }

    /**
     * 把一份设置铺回这一页的所有输入框。
     *
     * 打开这一页时读盘用它、导入设置之后也用它 —— 两处要铺的字段一模一样，
     * 分成两份写的话，以后加字段一定会漏掉一处（漏在导入那侧的表现是「导了但界面没变」，
     * 用户会以为导入失败，然后再导一遍）。
     */
    fun fillInputs(settings: LauncherSettings) {
        username = settings.offlineUsername
        gameRoot = settings.defaultGameRoot
        memoryAuto = settings.defaultMemoryAuto
        memoryUnitText = settings.memoryDisplayUnit
        defaultIsolation = settings.defaultIsolation
        gameLanguage = settings.gameLanguage
        memoryText = MemoryDefaults.resolve(
            settings.defaultMemoryMb,
            settings.defaultMemoryAuto,
            SystemMemory.totalMb,
        ).toString()
        activeAccountUuid = settings.activeAccountUuid
        microsoftClientId = settings.microsoftClientId
        downloadSource = DownloadSource.of(settings.downloadSource).id
        autoBackupEnabled = settings.autoBackupEnabled
        autoBackupHours = settings.autoBackupHours.toString()
        autoBackupKeep = settings.autoBackupKeep.toString()
        curseForgeKey = settings.curseForgeApiKey
        serverBase = settings.serverBase
        uiModeText = UiMode.of(settings.uiMode).id
        // 存原样，不在这里「认不出就洗成空串」：认不出说明这值不是这个版本写的，
        // 读取方的 LauncherLanguage.resolve 会退「跟随系统」，而用户手改的字符串
        // 不该被设置页一进来就悄悄抹掉（他与 uiMode 同一套口径）。
        languageText = settings.launcherLanguage
        trayText = settings.trayEnabled
        scaleText = UiScale.normalize(settings.uiScalePercent)
        fontText = UiFont.normalize(settings.uiFont)
        showNewsText = settings.showNews
        translateNewsText = settings.translateNews
        translateEndpointText = settings.translateEndpoint
        downloadConnections = DownloadPreference.normalizeConnections(settings.downloadConnections)
        parallelTasks = LauncherSettings.normalizeParallelTasks(settings.parallelTasks)
    }
    LaunchedEffect(Unit) {
        val settings = withContext(Dispatchers.IO) {
            runCancellableCatching { repository.load() }.getOrDefault(LauncherSettings())
        }
        fillInputs(settings)
        base = settings
        loaded = true
        loadedFrom = (repository as? JsonSettingsRepository)?.path.orEmpty()
    }

    /** 每次改动都只写自己那一格，串行落盘；不拿整页草稿去覆盖别的字段。 */
    val writeSeq = remember { mutableMapOf<String, Int>() }
    val currentStrings = rememberUpdatedState(strings)

    fun beginWrite(key: String): Int {
        val next = (writeSeq[key] ?: 0) + 1
        writeSeq[key] = next
        return next
    }

    fun isCurrentWrite(key: String, seq: Int): Boolean = writeSeq[key] == seq

    fun commit(
        key: String,
        failurePrefix: UiText,
        transform: (LauncherSettings) -> LauncherSettings,
        onSuccess: (LauncherSettings) -> Unit = {},
        onFailure: () -> Unit = {},
    ) {
        val seq = beginWrite(key)
        TaskCenter.launch {
            val result = runCancellableCatching {
                withContext(Dispatchers.IO) {
                    repository.edit(keepUserFilled = false) { current -> transform(current) }
                }
            }
            withContext(Dispatchers.Main) {
                result.onSuccess { stored ->
                    base = stored
                    savedAt = stored.updatedAt
                    if (isCurrentWrite(key, seq)) {
                        noticeIsError = false
                        notice = currentStrings.value[UiText.SETTINGS_SAVED]
                        onSuccess(stored)
                    }
                }.onFailure { error ->
                    if (isCurrentWrite(key, seq)) {
                        onFailure()
                        noticeIsError = true
                        notice = currentStrings.value.failureLine(
                            currentStrings.value[failurePrefix],
                            error.message ?: error.javaClass.simpleName,
                        )
                    }
                }
            }
        }
    }

    fun commitGameRoot(submitted: String) {
        val cleaned = submitted.trim()
        if (cleaned == base.defaultGameRoot) {
            if (gameRoot == submitted) gameRoot = cleaned
            return
        }
        commit(
            key = "gameRoot",
            failurePrefix = UiText.SETTINGS_SAVE_FAILED,
            transform = { it.copy(defaultGameRoot = cleaned) },
            onSuccess = { stored -> if (gameRoot == submitted) gameRoot = stored.defaultGameRoot },
            onFailure = { if (gameRoot == submitted) gameRoot = base.defaultGameRoot },
        )
    }

    fun commitMemory(submitted: String) {
        if (memoryAuto) return
        val parsed = submitted.trim().toIntOrNull() ?: return
        val clamped = Instance.clampMemoryMb(parsed)
        if (clamped == base.defaultMemoryMb && !base.defaultMemoryAuto) {
            if (memoryText.trim() == submitted.trim()) memoryText = clamped.toString()
            return
        }
        commit(
            key = "memory",
            failurePrefix = UiText.SETTINGS_SAVE_FAILED,
            transform = { it.copy(defaultMemoryAuto = false, defaultMemoryMb = clamped) },
            onSuccess = { stored ->
                val canonical = MemoryDefaults.resolve(
                    stored.defaultMemoryMb,
                    stored.defaultMemoryAuto,
                    SystemMemory.totalMb,
                ).toString()
                if (memoryText.trim() == submitted.trim()) memoryText = canonical
                notice = currentStrings.value.savedNote(
                    memoryClamped = if (clamped != parsed) {
                        Triple(Instance.MIN_MEMORY_MB, Instance.MAX_MEMORY_MB, clamped)
                    } else {
                        null
                    },
                    hoursClamped = null,
                    keepClamped = null,
                    problem = null,
                )
            },
            onFailure = {
                if (memoryText.trim() == submitted.trim()) {
                    memoryText = MemoryDefaults.resolve(
                        base.defaultMemoryMb,
                        base.defaultMemoryAuto,
                        SystemMemory.totalMb,
                    ).toString()
                }
            },
        )
    }

    fun commitBackupHours(submitted: String) {
        val parsed = submitted.trim().toIntOrNull() ?: return
        val min = AutoBackupPolicy.INTERVAL_RANGE.first
        val max = AutoBackupPolicy.INTERVAL_RANGE.last
        val clamped = parsed.coerceIn(min, max)
        if (clamped == base.autoBackupHours) {
            if (autoBackupHours.trim() == submitted.trim()) autoBackupHours = clamped.toString()
            if (clamped != parsed) {
                noticeIsError = false
                notice = currentStrings.value.savedNote(
                    memoryClamped = null,
                    hoursClamped = Triple(min, max, clamped),
                    keepClamped = null,
                    problem = null,
                )
            }
            return
        }
        commit(
            key = "backupHours",
            failurePrefix = UiText.SETTINGS_SAVE_FAILED,
            transform = { it.copy(autoBackupHours = clamped) },
            onSuccess = { stored ->
                if (autoBackupHours.trim() == submitted.trim()) autoBackupHours = stored.autoBackupHours.toString()
                notice = currentStrings.value.savedNote(
                    memoryClamped = null,
                    hoursClamped = if (clamped != parsed) Triple(min, max, clamped) else null,
                    keepClamped = null,
                    problem = null,
                )
            },
            onFailure = {
                if (autoBackupHours.trim() == submitted.trim()) autoBackupHours = base.autoBackupHours.toString()
            },
        )
    }

    fun commitBackupKeep(submitted: String) {
        val parsed = submitted.trim().toIntOrNull() ?: return
        val min = AutoBackupPolicy.KEEP_RANGE.first
        val max = AutoBackupPolicy.KEEP_RANGE.last
        val clamped = parsed.coerceIn(min, max)
        if (clamped == base.autoBackupKeep) {
            if (autoBackupKeep.trim() == submitted.trim()) autoBackupKeep = clamped.toString()
            if (clamped != parsed) {
                noticeIsError = false
                notice = currentStrings.value.savedNote(
                    memoryClamped = null,
                    hoursClamped = null,
                    keepClamped = Triple(min, max, clamped),
                    problem = null,
                )
            }
            return
        }
        commit(
            key = "backupKeep",
            failurePrefix = UiText.SETTINGS_SAVE_FAILED,
            transform = { it.copy(autoBackupKeep = clamped) },
            onSuccess = { stored ->
                if (autoBackupKeep.trim() == submitted.trim()) autoBackupKeep = stored.autoBackupKeep.toString()
                notice = currentStrings.value.savedNote(
                    memoryClamped = null,
                    hoursClamped = null,
                    keepClamped = if (clamped != parsed) Triple(min, max, clamped) else null,
                    problem = null,
                )
            },
            onFailure = {
                if (autoBackupKeep.trim() == submitted.trim()) autoBackupKeep = base.autoBackupKeep.toString()
            },
        )
    }

    fun persistMemoryAuto(wantAuto: Boolean) {
        if (wantAuto == memoryAuto) return
        val previousAuto = memoryAuto
        val previousText = memoryText
        if (wantAuto) {
            memoryAuto = true
            memoryText = autoMemoryMb.toString()
            commit(
                key = "memoryAuto",
                failurePrefix = UiText.SETTINGS_SAVE_FAILED,
                transform = { it.copy(defaultMemoryAuto = true, defaultMemoryMb = autoMemoryMb) },
                onFailure = {
                    if (memoryAuto == wantAuto) {
                        memoryAuto = previousAuto
                        memoryText = previousText
                    }
                },
            )
        } else {
            memoryAuto = false
            val manualMb = Instance.clampMemoryMb(memoryText.trim().toIntOrNull() ?: autoMemoryMb)
            memoryText = manualMb.toString()
            commit(
                key = "memoryAuto",
                failurePrefix = UiText.SETTINGS_SAVE_FAILED,
                transform = { it.copy(defaultMemoryAuto = false, defaultMemoryMb = manualMb) },
                onFailure = {
                    if (memoryAuto == wantAuto) {
                        memoryAuto = previousAuto
                        memoryText = previousText
                    }
                },
            )
        }
    }

    fun persistDefaultIsolation(enabled: Boolean) {
        defaultIsolation = enabled
        commit(
            key = "defaultIsolation",
            failurePrefix = UiText.SETTINGS_SAVE_FAILED,
            transform = { it.copy(defaultIsolation = enabled) },
            onSuccess = { stored -> InstanceLayouts.defaultIsolated = stored.defaultIsolation },
            onFailure = { defaultIsolation = base.defaultIsolation },
        )
    }

    fun persistGameLanguage(picked: String) {
        gameLanguage = picked
        commit(
            key = "gameLanguage",
            failurePrefix = UiText.SETTINGS_SAVE_FAILED,
            transform = { it.copy(gameLanguage = picked) },
            onFailure = { if (gameLanguage == picked) gameLanguage = base.gameLanguage },
        )
    }

    fun persistBackupEnabled(enabled: Boolean) {
        autoBackupEnabled = enabled
        commit(
            key = "backupEnabled",
            failurePrefix = UiText.SETTINGS_SAVE_FAILED,
            transform = { it.copy(autoBackupEnabled = enabled) },
            onFailure = { autoBackupEnabled = base.autoBackupEnabled },
        )
    }

    fun useAccount(uuid: String) {
        activeAccountUuid = uuid
        commit(
            key = "account",
            failurePrefix = UiText.SETTINGS_FAIL_ACCOUNT,
            transform = { it.copy(activeAccountUuid = uuid) },
            onSuccess = { stored ->
                notice = if (stored.activeAccountUuid.isBlank()) {
                    currentStrings.value[UiText.SETTINGS_OFFLINE_SWITCHED]
                } else {
                    currentStrings.value[UiText.SETTINGS_ACCOUNT_ACTIVE]
                }
                onIdentityChanged()
            },
            onFailure = { activeAccountUuid = base.activeAccountUuid },
        )
    }

    fun saveClientId(raw: String) {
        val cleaned = raw.trim().trim('"').trim()
        microsoftClientId = cleaned
        commit(
            key = "clientId",
            failurePrefix = UiText.SETTINGS_FAIL_CLIENT_ID,
            transform = { it.copy(microsoftClientId = cleaned) },
            onSuccess = { stored -> if (microsoftClientId == cleaned) microsoftClientId = stored.microsoftClientId },
            onFailure = { if (microsoftClientId == cleaned) microsoftClientId = base.microsoftClientId },
        )
    }

    fun persistTheme(picked: LauncherTheme) {
        onThemeChange(picked)
        commit(
            key = "theme",
            failurePrefix = UiText.SETTINGS_FAIL_THEME,
            transform = { it.copy(theme = picked.id) },
            onFailure = { onThemeChange(launcherThemeOf(base.theme)) },
        )
    }

    fun persistUiMode(picked: UiMode) {
        uiModeText = picked.id
        onUiModeChange(picked)
        commit(
            key = "uiMode",
            failurePrefix = UiText.SETTINGS_FAIL_UI_MODE,
            transform = { it.copy(uiMode = picked.id) },
            onFailure = {
                val stored = UiMode.of(base.uiMode)
                uiModeText = stored.id
                onUiModeChange(stored)
            },
        )
    }

    fun persistLanguage(picked: LauncherLanguage?) {
        val stored = picked?.id.orEmpty()
        languageText = stored
        onLauncherLanguageChange(picked ?: launcherLanguageOf(""))
        commit(
            key = "language",
            failurePrefix = UiText.SETTINGS_FAIL_LANGUAGE,
            transform = { it.copy(launcherLanguage = stored) },
            onFailure = {
                languageText = base.launcherLanguage
                onLauncherLanguageChange(launcherLanguageOf(base.launcherLanguage))
            },
        )
    }

    fun persistUiScale(picked: Int) {
        val cleaned = UiScale.normalize(picked)
        scaleText = cleaned
        onUiScaleChange(cleaned)
        commit(
            key = "uiScale",
            failurePrefix = UiText.SETTINGS_FAIL_UI_SCALE,
            transform = { it.copy(uiScalePercent = cleaned) },
            onFailure = {
                val previous = UiScale.normalize(base.uiScalePercent)
                scaleText = previous
                onUiScaleChange(previous)
            },
        )
    }

    fun persistUiFont(picked: String) {
        val cleaned = UiFont.normalize(picked)
        fontText = cleaned
        onUiFontChange(cleaned)
        commit(
            key = "uiFont",
            failurePrefix = UiText.SETTINGS_FAIL_UI_FONT,
            transform = { it.copy(uiFont = cleaned) },
            onFailure = {
                val previous = UiFont.normalize(base.uiFont)
                fontText = previous
                onUiFontChange(previous)
            },
        )
    }

    fun persistConnections(picked: Int) {
        val cleaned = DownloadPreference.normalizeConnections(picked)
        downloadConnections = cleaned
        downloadPrefs.connections = cleaned
        commit(
            key = "connections",
            failurePrefix = UiText.SETTINGS_FAIL_CONNECTIONS,
            transform = { it.copy(downloadConnections = cleaned) },
            onFailure = {
                val previous = DownloadPreference.normalizeConnections(base.downloadConnections)
                downloadConnections = previous
                downloadPrefs.connections = previous
            },
        )
    }

    fun persistParallelTasks(picked: Int) {
        val cleaned = LauncherSettings.normalizeParallelTasks(picked)
        parallelTasks = cleaned
        TaskCenter.parallelLimit = cleaned
        commit(
            key = "parallelTasks",
            failurePrefix = UiText.SETTINGS_FAIL_PARALLEL,
            transform = { it.copy(parallelTasks = cleaned) },
            onFailure = {
                val previous = LauncherSettings.normalizeParallelTasks(base.parallelTasks)
                parallelTasks = previous
                TaskCenter.parallelLimit = previous
            },
        )
    }

    fun persistTray(picked: Boolean) {
        trayText = picked
        onTrayEnabledChange(picked)
        commit(
            key = "tray",
            failurePrefix = UiText.SETTINGS_FAIL_TRAY,
            transform = { it.copy(trayEnabled = picked) },
            onSuccess = {
                notice = currentStrings.value[
                    if (picked) UiText.SETTINGS_TRAY_ON_NOTICE else UiText.SETTINGS_TRAY_OFF_NOTICE
                ]
            },
            onFailure = {
                trayText = base.trayEnabled
                onTrayEnabledChange(base.trayEnabled)
            },
        )
    }

    fun persistShowNews(picked: Boolean) {
        showNewsText = picked
        onShowNewsChange(picked)
        commit(
            key = "showNews",
            failurePrefix = UiText.SETTINGS_SAVE_FAILED,
            transform = { it.copy(showNews = picked) },
            onFailure = {
                showNewsText = base.showNews
                onShowNewsChange(base.showNews)
            },
        )
    }

    fun persistTranslateNews(picked: Boolean) {
        translateNewsText = picked
        onTranslateNewsChange(picked)
        commit(
            key = "translateNews",
            failurePrefix = UiText.SETTINGS_SAVE_FAILED,
            transform = { it.copy(translateNews = picked) },
            onFailure = {
                translateNewsText = base.translateNews
                onTranslateNewsChange(base.translateNews)
            },
        )
    }

    fun persistTranslateEndpoint(raw: String) {
        val cleaned = Endpoints.normalizeBase(raw)
        translateEndpointText = cleaned
        commit(
            key = "translateEndpoint",
            failurePrefix = UiText.SETTINGS_SAVE_FAILED,
            transform = { it.copy(translateEndpoint = cleaned) },
            onSuccess = { stored ->
                translateEndpointText = stored.translateEndpoint
                onTranslateEndpointChange(stored.translateEndpoint)
            },
            onFailure = {
                translateEndpointText = base.translateEndpoint
                onTranslateEndpointChange(base.translateEndpoint)
            },
        )
    }

    fun pickDownloadSource(picked: DownloadSource) {
        downloadSource = picked.id
        downloadPrefs.source = picked
        commit(
            key = "downloadSource",
            failurePrefix = UiText.SETTINGS_FAIL_SOURCE,
            transform = { it.copy(downloadSource = picked.id) },
            onFailure = {
                downloadSource = base.downloadSource
                downloadPrefs.source = DownloadSource.of(base.downloadSource)
            },
        )
    }

    fun saveCurseKey(raw: String) {
        val cleaned = raw.trim().trim('"').trim()
        curseForgeKey = cleaned
        commit(
            key = "curseForgeKey",
            failurePrefix = UiText.SETTINGS_SAVE_FAILED,
            transform = { it.copy(curseForgeApiKey = cleaned) },
            onSuccess = { stored ->
                if (curseForgeKey == cleaned) curseForgeKey = stored.curseForgeApiKey
                notice = if (cleaned.isBlank()) {
                    currentStrings.value[UiText.SETTINGS_CURSE_CLEARED]
                } else {
                    currentStrings.value.curseKeySaved(cleaned.take(4))
                }
            },
            onFailure = { if (curseForgeKey == cleaned) curseForgeKey = base.curseForgeApiKey },
        )
    }

    fun saveServerBase(raw: String) {
        val cleaned = Endpoints.normalizeBase(raw)
        if (raw.isNotBlank() && cleaned.isBlank()) {
            notice = currentStrings.value[UiText.SETTINGS_SERVER_BAD]
            noticeIsError = true
            return
        }
        serverBase = cleaned
        Endpoints.setServerBase(cleaned)
        commit(
            key = "serverBase",
            failurePrefix = UiText.SETTINGS_FAIL_SERVER,
            transform = { it.copy(serverBase = cleaned) },
            onSuccess = { stored ->
                if (serverBase == cleaned) serverBase = stored.serverBase
                notice = if (cleaned.isBlank()) {
                    currentStrings.value[UiText.SETTINGS_SERVER_CLEARED]
                } else {
                    currentStrings.value.serverBaseSaved(cleaned)
                }
            },
            onFailure = {
                if (serverBase == cleaned) serverBase = base.serverBase
                Endpoints.setServerBase(base.serverBase)
            },
        )
    }

    /** 只恢复「启动」这一页自己管的五格；账号、用户名、凭据、备份、界面一概不动。 */
    /** 单位偏好一格提交：三选一按钮点下去就写盘，与 memoryAuto 同一套回滚口径。 */
    fun persistMemoryUnit(picked: String) {
        if (memoryUnitText == picked) return
        val previous = memoryUnitText
        memoryUnitText = picked
        commit(
            key = "memoryUnit",
            failurePrefix = UiText.SETTINGS_SAVE_FAILED,
            transform = { it.copy(memoryDisplayUnit = picked) },
            onSuccess = { stored -> memoryUnitText = stored.memoryDisplayUnit },
            onFailure = { memoryUnitText = previous },
        )
    }

    fun resetLaunchDefaults() {
        gameRoot = ""
        memoryAuto = true
        memoryText = autoMemoryMb.toString()
        defaultIsolation = true
        gameLanguage = ""
        commit(
            key = "launchDefaults",
            failurePrefix = UiText.SETTINGS_SAVE_FAILED,
            transform = {
                it.copy(
                    defaultGameRoot = "",
                    defaultMemoryAuto = true,
                    defaultMemoryMb = autoMemoryMb,
                    defaultIsolation = true,
                    gameLanguage = "",
                    memoryDisplayUnit = "AUTO",
                )
            },
            onSuccess = { stored ->
                // 只填回仍是这次「恢复默认」所设值的格子，期间用户又改过的格子不覆盖。
                if (gameRoot.isBlank()) gameRoot = stored.defaultGameRoot
                if (memoryAuto) {
                    memoryAuto = stored.defaultMemoryAuto
                    memoryText = MemoryDefaults.resolve(
                        stored.defaultMemoryMb,
                        stored.defaultMemoryAuto,
                        SystemMemory.totalMb,
                    ).toString()
                }
                if (defaultIsolation) defaultIsolation = stored.defaultIsolation
                if (gameLanguage.isBlank()) gameLanguage = stored.gameLanguage
                InstanceLayouts.defaultIsolated = stored.defaultIsolation
            },
            onFailure = {
                if (gameRoot.isBlank()) gameRoot = base.defaultGameRoot
                if (memoryAuto) {
                    memoryAuto = base.defaultMemoryAuto
                    memoryText = MemoryDefaults.resolve(
                        base.defaultMemoryMb,
                        base.defaultMemoryAuto,
                        SystemMemory.totalMb,
                    ).toString()
                }
                if (defaultIsolation) defaultIsolation = base.defaultIsolation
                if (gameLanguage.isBlank()) gameLanguage = base.gameLanguage
            },
        )
    }

    /** 只恢复「存档」这一页的自动备份开关、间隔、保留份数。 */
    fun resetSavesDefaults() {
        autoBackupEnabled = AutoBackupPolicy.DEFAULT.enabled
        autoBackupHours = AutoBackupPolicy.DEFAULT_INTERVAL_HOURS.toString()
        autoBackupKeep = AutoBackupPolicy.DEFAULT_KEEP.toString()
        commit(
            key = "savesDefaults",
            failurePrefix = UiText.SETTINGS_SAVE_FAILED,
            transform = {
                it.copy(
                    autoBackupEnabled = AutoBackupPolicy.DEFAULT.enabled,
                    autoBackupHours = AutoBackupPolicy.DEFAULT_INTERVAL_HOURS,
                    autoBackupKeep = AutoBackupPolicy.DEFAULT_KEEP,
                )
            },
            onSuccess = { stored ->
                if (autoBackupEnabled) autoBackupEnabled = stored.autoBackupEnabled
                if (autoBackupHours == AutoBackupPolicy.DEFAULT_INTERVAL_HOURS.toString()) {
                    autoBackupHours = stored.autoBackupHours.toString()
                }
                if (autoBackupKeep == AutoBackupPolicy.DEFAULT_KEEP.toString()) {
                    autoBackupKeep = stored.autoBackupKeep.toString()
                }
            },
            onFailure = {
                if (autoBackupEnabled) autoBackupEnabled = base.autoBackupEnabled
                if (autoBackupHours == AutoBackupPolicy.DEFAULT_INTERVAL_HOURS.toString()) {
                    autoBackupHours = base.autoBackupHours.toString()
                }
                if (autoBackupKeep == AutoBackupPolicy.DEFAULT_KEEP.toString()) {
                    autoBackupKeep = base.autoBackupKeep.toString()
                }
            },
        )
    }

    /** 把设置导到用户挑的位置；导的是盘上那份，每次改动后都与界面一致。 */
    fun exportSettings() {
        val chosen = pickSaveFile(
            pickers = backend.filePickers,
            title = strings[UiText.SETTINGS_EXPORT_TITLE],
            suggestedName = "platypus-settings.json",
            extension = "json",
            startDir = desktopStartDir(),
            strings = strings,
        ) { notice = it; noticeIsError = true } ?: return
        val suffix = ".json"
        val target = if (chosen.text.endsWith(suffix, ignoreCase = true)) chosen else parsePath(chosen.text + suffix)
        transferBusy = true
        scope.launch {
            val snapshot = withContext(Dispatchers.IO) {
                runCancellableCatching { repository.load() }.getOrElse { base }
            }
            val done = withContext(Dispatchers.IO) { SettingsTransfer.exportTo(target, snapshot, strings = strings) }
            transferBusy = false
            when (done) {
                is Outcome.Ok -> {
                    noticeIsError = false
                    notice = settingsExportText(done.value, strings)
                }
                is Outcome.Failed -> {
                    noticeIsError = true
                    notice = strings.failureLine(strings[UiText.SETTINGS_EXPORT_FAILED], describeFailure(done.reason.message, done.reason.hint))
                }
                Outcome.Cancelled -> {
                    noticeIsError = false
                    notice = strings[UiText.SETTINGS_EXPORT_CANCELLED]
                }
            }
        }
    }

    /** 从用户挑的那份文件导入并立即落盘，界面跟着变成新值；缺的字段保持原样。 */
    fun importSettings() {
        val chosen = pickOpenFile(
            pickers = backend.filePickers,
            title = strings[UiText.SETTINGS_IMPORT_TITLE],
            extensions = listOf("json"),
            startDir = desktopStartDir(),
            strings = strings,
        ) { notice = it; noticeIsError = true } ?: return
        transferBusy = true
        scope.launch {
            val current = withContext(Dispatchers.IO) {
                runCancellableCatching { repository.load() }.getOrElse { base }
            }
            val done = withContext(Dispatchers.IO) { SettingsTransfer.importFrom(chosen, current, strings = strings) }
            when (done) {
                is Outcome.Failed -> {
                    transferBusy = false
                    noticeIsError = true
                    notice = strings.failureLine(strings[UiText.SETTINGS_IMPORT_FAILED], describeFailure(done.reason.message, done.reason.hint))
                }
                Outcome.Cancelled -> {
                    transferBusy = false
                    noticeIsError = false
                    notice = strings[UiText.SETTINGS_IMPORT_CANCELLED]
                }
                is Outcome.Ok -> {
                    val result = done.value
                    val saved = withContext(Dispatchers.IO) {
                        runCancellableCatching { repository.save(result.settings) }
                    }
                    transferBusy = false
                    saved.onSuccess { stored ->
                        fillInputs(stored)
                        base = stored
                        savedAt = stored.updatedAt
                        InstanceLayouts.defaultIsolated = stored.defaultIsolation
                        if (stored.theme != theme.id) onThemeChange(launcherThemeOf(stored.theme))
                        val mode = UiMode.of(stored.uiMode)
                        if (mode != uiMode) onUiModeChange(mode)
                        val language = launcherLanguageOf(stored.launcherLanguage)
                        if (language != launcherLanguage) onLauncherLanguageChange(language)
                        if (stored.trayEnabled != trayEnabled) onTrayEnabledChange(stored.trayEnabled)
                        noticeIsError = false
                        notice = settingsImportText(result, strings)
                    }.onFailure {
                        noticeIsError = true
                        notice = strings.importSaveFailed(it.message ?: it.javaClass.simpleName)
                    }
                }
            }
        }
    }

    /** 离开设置页时把还在防抖里的合法文本立即写掉，不把最后几下编辑弄丢。 */
    fun flushPendingTexts() {
        if (!loaded) return
        if (gameRoot.trim() != base.defaultGameRoot) commitGameRoot(gameRoot)
        if (!memoryAuto && memoryText.trim().toIntOrNull() != null) commitMemory(memoryText)
        if (autoBackupHours.trim().toIntOrNull() != null) commitBackupHours(autoBackupHours)
        if (autoBackupKeep.trim().toIntOrNull() != null) commitBackupKeep(autoBackupKeep)
    }

    val flushOnLeave = rememberUpdatedState { flushPendingTexts() }
    DisposableEffect(Unit) {
        onDispose { flushOnLeave.value() }
    }

    LaunchedEffect(gameRoot, loaded) {
        if (!loaded) return@LaunchedEffect
        val submitted = gameRoot
        delay(450)
        if (gameRoot != submitted) return@LaunchedEffect
        commitGameRoot(submitted)
    }

    LaunchedEffect(memoryText, memoryAuto, loaded) {
        if (!loaded || memoryAuto) return@LaunchedEffect
        val submitted = memoryText
        delay(450)
        if (memoryAuto || memoryText != submitted) return@LaunchedEffect
        if (submitted.trim().toIntOrNull() == null) {
            notice = strings[UiText.SETTINGS_INT_MEMORY]
            noticeIsError = true
            return@LaunchedEffect
        }
        commitMemory(submitted)
    }

    LaunchedEffect(autoBackupHours, loaded) {
        if (!loaded) return@LaunchedEffect
        val submitted = autoBackupHours
        delay(450)
        if (autoBackupHours != submitted) return@LaunchedEffect
        if (submitted.trim().toIntOrNull() == null) {
            notice = strings[UiText.SETTINGS_INT_HOURS]
            noticeIsError = true
            return@LaunchedEffect
        }
        commitBackupHours(submitted)
    }

    LaunchedEffect(autoBackupKeep, loaded) {
        if (!loaded) return@LaunchedEffect
        val submitted = autoBackupKeep
        delay(450)
        if (autoBackupKeep != submitted) return@LaunchedEffect
        if (submitted.trim().toIntOrNull() == null) {
            notice = strings[UiText.SETTINGS_INT_KEEP]
            noticeIsError = true
            return@LaunchedEffect
        }
        commitBackupKeep(submitted)
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().widthIn(max = PAGE_MAX_WIDTH).align(Alignment.CenterHorizontally).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            when (subTab) {
                SETTINGS_TAB_ACCOUNT -> AccountTab(
                    backend = backend,
                    activeUuid = activeAccountUuid,
                    clientId = microsoftClientId,
                    offlineName = username,
                    onUseAccount = { useAccount(it) },
                    onUseOffline = { useAccount("") },
                    onSaveClientId = { saveClientId(it) },
                    externalLogin = externalLogin,
                    uiMode = uiMode,
                )
                SETTINGS_TAB_DOWNLOAD -> DownloadTab(
                    current = DownloadSource.of(downloadSource),
                    onPick = { pickDownloadSource(it) },
                    curseKey = curseForgeKey,
                    onCurseKeyChange = { curseForgeKey = it },
                    onSaveCurseKey = { saveCurseKey(it) },
                    serverBase = serverBase,
                    serviceReady = Endpoints.serviceReady(),
                    onServerBaseChange = { serverBase = it },
                    onSaveServerBase = { saveServerBase(it) },
                    connections = downloadConnections,
                    onPickConnections = { persistConnections(it) },
                    parallelTasks = parallelTasks,
                    onPickParallelTasks = { persistParallelTasks(it) },
                    uiMode = uiMode,
                )
                SETTINGS_TAB_SAVES -> SavesTab(
                    enabled = autoBackupEnabled,
                    onEnabledChange = { persistBackupEnabled(it) },
                    hoursText = autoBackupHours,
                    onHoursChange = { autoBackupHours = it },
                    keepText = autoBackupKeep,
                    onKeepChange = { autoBackupKeep = it },
                    loaded = loaded,
                    onResetDefaults = { resetSavesDefaults() },
                    uiMode = uiMode,
                )
                SETTINGS_TAB_UI -> InterfaceTab(
                    theme = theme,
                    onPick = { persistTheme(it) },
                    uiMode = UiMode.of(uiModeText),
                    onPickUiMode = { persistUiMode(it) },
                    launcherLanguage = launcherLanguage,
                    languageSetting = languageText,
                    onPickLanguage = { persistLanguage(it) },
                    trayEnabled = trayText,
                    uiScalePercent = scaleText,
                    onPickUiScale = { persistUiScale(it) },
                    uiFont = fontText,
                    onPickUiFont = { persistUiFont(it) },
                    onPickTrayEnabled = { persistTray(it) },
                    showNews = showNewsText,
                    onPickShowNews = { persistShowNews(it) },
                    translateNews = translateNewsText,
                    onPickTranslateNews = { persistTranslateNews(it) },
                    translateEndpoint = translateEndpointText,
                    onTranslateEndpointChange = { translateEndpointText = it },
                    onSaveTranslateEndpoint = { persistTranslateEndpoint(translateEndpointText) },
                    mode = uiMode,
                )
                SETTINGS_TAB_OTHER -> OtherTab(
                    loadedFrom = loadedFrom,
                    savedAt = savedAt,
                    loaded = loaded,
                    portableDataDir = backend.portableDataDir,
                    launcherDir = backend.launcherDir,
                    transferBusy = transferBusy,
                    onExport = { exportSettings() },
                    onImport = { importSettings() },
                    uiMode = uiMode,
                )
                else -> {
                    LaunchTab(
                        backend = backend,
                        onNotice = { text, isError -> notice = text; noticeIsError = isError },
                        gameRoot = gameRoot,
                        onGameRootChange = { gameRoot = it },
                        memoryText = memoryText,
                        onMemoryChange = { memoryText = it },
                        memoryAuto = memoryAuto,
                        autoMemoryMb = autoMemoryMb,
                        onMemoryAutoChange = { persistMemoryAuto(it) },
                        memoryUnit = memoryUnitText,
                        onMemoryUnitChange = { persistMemoryUnit(it) },
                        defaultIsolation = defaultIsolation,
                        onDefaultIsolationChange = { persistDefaultIsolation(it) },
                        gameLanguage = gameLanguage,
                        onGameLanguageChange = { persistGameLanguage(it) },
                        loaded = loaded,
                        onResetDefaults = { resetLaunchDefaults() },
                        uiMode = uiMode,
                    )
                    JavaTab(backend, gameRoot, refreshTick, uiMode = uiMode)
                }
            }
        }

        NoticeFade(notice) { shown ->
            Text(
                shown,
                style = MaterialTheme.typography.bodySmall,
                color = if (noticeIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().padding(vertical = Space.XS),
            )
        }
    }
}

/**
 * 「下载设置」：同一个文件先走哪条路。
 *
 * 只有两个选项，且两个都不是「只走一条」—— 差别只是顺序。这条取舍写在
 * DownloadSource 的 KDoc 里，界面上也照原样说给用户：选「优先国内镜像」不代表
 * 拿不到官方原件，镜像挂了照样退回官方源；sha1 校验会兜住镜像内容坏掉的情况。
 */
@Composable
private fun DownloadTab(
    current: DownloadSource,
    onPick: (DownloadSource) -> Unit,
    curseKey: String,
    onCurseKeyChange: (String) -> Unit,
    onSaveCurseKey: (String) -> Unit,
    serverBase: String,
    serviceReady: Boolean,
    onServerBaseChange: (String) -> Unit,
    onSaveServerBase: (String) -> Unit,
    connections: Int,
    onPickConnections: (Int) -> Unit,
    parallelTasks: Int,
    onPickParallelTasks: (Int) -> Unit,
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层加分隔线。 */
    uiMode: UiMode = UiMode.FULL,
) {
    val strings = LocalUiStrings.current
    // 测速结果只活在这一页里：它是「这会儿哪条快」的现场快照，
    // 存进设置文件下次打开还挂着昨天的数字，比不显示更误导。
    var probing by remember { mutableStateOf(false) }
    var probeResults by remember { mutableStateOf<List<ProbeResult>>(emptyList()) }
    var probeError by remember { mutableStateOf("") }
    val probeScope = rememberCoroutineScope()
    // 测速器本身无状态（每次测都是现连），但拿一个实例比每次 new 干净；
    // 换传输层时只动它内部的 Http 实现，这里不用改。
    val prober = remember { SourceProbe() }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.MD)) {
        // 空壳包才显示这一格：完整版的地址在包里写死，用户没有可填的东西。
        if (Endpoints.shell) {
            SettingCard(
                strings[UiText.SETTINGS_DL_SERVER_TITLE],
                strings[UiText.SETTINGS_DL_SERVER_HINT],
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.MD),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = serverBase,
                        onValueChange = onServerBaseChange,
                        modifier = Modifier.weight(1f),
                        label = { Text(strings[UiText.SETTINGS_DL_SERVER_LABEL]) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        placeholder = { Text(strings[UiText.SETTINGS_DL_SERVER_PLACEHOLDER]) },
                    )
                    Button(onClick = { onSaveServerBase(serverBase) }) { Text(strings[UiText.SETTINGS_DL_SERVER_SAVE]) }
                    if (serverBase.isNotBlank()) {
                        OutlinedButton(onClick = { onSaveServerBase("") }) { Text(strings[UiText.SETTINGS_DL_SERVER_CLEAR]) }
                    }
                }
                Text(
                    strings[UiText.SETTINGS_DL_SERVER_CONVENTION],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // 明文 http 只提醒不拦：内网镜像走 http 是正当场景，但篡改风险要说在明面上。
                if (Endpoints.isPlaintextBase(serverBase)) {
                    Text(
                        strings[UiText.SETTINGS_DL_SERVER_PLAIN_HTTP],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (!serviceReady) {
                    Text(
                        strings[UiText.SETTINGS_DL_SERVER_MISSING],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        }
        SettingCard(
            strings[UiText.SETTINGS_DL_SOURCE_TITLE],
            strings[UiText.SETTINGS_DL_SOURCE_HINT],
            uiMode = uiMode,
        ) {
            DownloadSource.entries.forEach { option ->
                DownloadSourceRow(
                    option = option,
                    selected = option == current,
                    onSelect = { onPick(option) },
                )
            }
        }
        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        SettingCard(
            strings[UiText.SETTINGS_DL_PROBE_TITLE],
            strings[UiText.SETTINGS_DL_PROBE_HINT],
            uiMode = uiMode,
        ) {
            val candidates = remember(serverBase) {
                if (Endpoints.shell) {
                    // 空壳包里官方主机是不通的（包不带你也不填地址就什么都下不了），
                    // 拿它跟镜像比是在比「一条坏路」，结论没有参考价值。
                    emptyList()
                } else {
                    listOf(VanillaInstaller.MANIFEST_URL, VanillaInstaller.MANIFEST_MIRROR_URL)
                        .filter { it.isNotBlank() }
                        .distinct()
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = {
                        if (probing || candidates.isEmpty()) return@Button
                        probing = true
                        probeError = ""
                        probeResults = emptyList()
                        probeScope.launch {
                            try {
                                // probe 自己会把「连不上」写成一条带 error 的结果，
                                // 所以这里只剩取消一种异常要接住。
                                probeResults = prober.probe(candidates, strings = strings)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                probeError = e.message ?: e.javaClass.simpleName
                            } finally {
                                probing = false
                            }
                        }
                    },
                    enabled = !probing && candidates.isNotEmpty(),
                ) { Text(if (probing) strings[UiText.SETTINGS_DL_PROBE_RUNNING] else strings[UiText.SETTINGS_DL_PROBE_START]) }
                if (probeResults.isNotEmpty()) {
                    Text(
                        strings[UiText.SETTINGS_DL_PROBE_EPHEMERAL],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (candidates.isEmpty()) {
                Text(
                    strings[UiText.SETTINGS_DL_PROBE_NO_CANDIDATE],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (probeError.isNotBlank()) {
                Text(probeError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            val best = SourceProbe.fastest(probeResults)
            probeResults.forEach { result ->
                ProbeRow(
                    result = result,
                    isBest = best != null && best.url == result.url,
                )
            }
            if (probeResults.isNotEmpty()) {
                val suggestion = SourceProbe.suggestedSource(probeResults)
                if (suggestion == null) {
                    Text(
                        strings[UiText.SETTINGS_DL_PROBE_BOTH_FAILED],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    val alreadyPicked = suggestion == current
                    Text(
                        strings.probeSuggestion(suggestion.labelOf(strings)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    OutlinedButton(onClick = { onPick(suggestion) }, enabled = !alreadyPicked) {
                        Text(if (alreadyPicked) strings[UiText.SETTINGS_DL_PROBE_ALREADY] else strings[UiText.SETTINGS_DL_PROBE_APPLY])
                    }
                }
            }
            Text(
                strings[UiText.SETTINGS_DL_PROBE_FOOTNOTE],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        SettingCard(
            strings[UiText.SETTINGS_DL_CONN_TITLE],
            strings.connectionsHint(DownloadPreference.MAX_CONNECTIONS),
            uiMode = uiMode,
        ) {
            val auto = connections <= 0
            val effective = if (auto) DownloadPreference.DEFAULT_CONNECTIONS else connections
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(
                        strings.connectionsAutoTitle(DownloadPreference.DEFAULT_CONNECTIONS),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        strings[UiText.SETTINGS_DL_CONN_AUTO_HINT],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = auto, onCheckedChange = { want -> onPickConnections(if (want) 0 else effective) })
            }
            Slider(
                value = effective.toFloat(),
                onValueChange = { raw -> onPickConnections(raw.toInt().coerceIn(DownloadPreference.MIN_CONNECTIONS, DownloadPreference.MAX_CONNECTIONS)) },
                valueRange = DownloadPreference.MIN_CONNECTIONS.toFloat()..DownloadPreference.MAX_CONNECTIONS.toFloat(),
                steps = DownloadPreference.MAX_CONNECTIONS - DownloadPreference.MIN_CONNECTIONS - 1,
                enabled = !auto,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                strings.connectionsNowLine(auto, DownloadPreference.DEFAULT_CONNECTIONS, connections),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
                verticalArrangement = Arrangement.spacedBy(Space.XS),
            ) {
                CONNECTION_PRESETS.forEach { preset ->
                    if (preset == connections && !auto) {
                        Button(onClick = { onPickConnections(preset) }, enabled = false) { Text(preset.toString()) }
                    } else {
                        OutlinedButton(onClick = { onPickConnections(preset) }) { Text(preset.toString()) }
                    }
                }
            }
            Text(
                strings[UiText.SETTINGS_DL_CONN_SCOPE],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        SettingCard(
            strings[UiText.SETTINGS_DL_PAR_TITLE],
            strings.parallelHint(LauncherSettings.DEFAULT_PARALLEL_TASKS),
            uiMode = uiMode,
        ) {
            Text(
                strings.parallelNowLine(parallelTasks),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
                verticalArrangement = Arrangement.spacedBy(Space.XS),
            ) {
                for (n in LauncherSettings.MIN_PARALLEL_TASKS..LauncherSettings.MAX_PARALLEL_TASKS) {
                    if (n == parallelTasks) {
                        Button(onClick = { onPickParallelTasks(n) }, enabled = false) { Text(n.toString()) }
                    } else {
                        OutlinedButton(onClick = { onPickParallelTasks(n) }) { Text(n.toString()) }
                    }
                }
            }
            Text(
                strings[UiText.SETTINGS_DL_PAR_SCOPE],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        SettingCard(
            strings[UiText.SETTINGS_DL_MIRROR_TITLE],
            strings[UiText.SETTINGS_DL_MIRROR_HINT],
            uiMode = uiMode,
        ) {
            Text(
                if (Endpoints.shell) {
                    // 空壳包里不能点名任何现成镜像：那一份是别人的机器，随包发出去等于让所有
                    // 下载者共用别人的带宽与配额 —— 正是这一版要断掉的事。这里只说「填进去的那个」。
                    strings[UiText.SETTINGS_DL_MIRROR_SHELL]
                } else {
                    strings[UiText.SETTINGS_DL_MIRROR_FULL]
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        SettingCard(
            strings[UiText.SETTINGS_DL_CURSE_TITLE],
            strings[UiText.SETTINGS_DL_CURSE_HINT],
            uiMode = uiMode,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = curseKey,
                    onValueChange = onCurseKeyChange,
                    modifier = Modifier.weight(1f),
                    label = { Text(strings[UiText.SETTINGS_DL_CURSE_LABEL]) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    placeholder = { Text(strings[UiText.SETTINGS_DL_CURSE_PLACEHOLDER]) },
                )
                Button(onClick = { onSaveCurseKey(curseKey) }) { Text(strings[UiText.SETTINGS_DL_CURSE_SAVE]) }
                if (curseKey.isNotBlank()) {
                    OutlinedButton(onClick = { onSaveCurseKey("") }) { Text(strings[UiText.SETTINGS_DL_SERVER_CLEAR]) }
                }
            }
            val problem = io.github.huang404yan.platypus.core.engine.mods.CurseForgeLookup.apiKeyProblem(curseKey, strings)
            if (problem != null) {
                Text(
                    problem,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Text(
                strings[UiText.SETTINGS_DL_CURSE_WHY],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 一条测速结果：左边地址（截短显示），右边速度，最快的那条标一下。
 *
 * 不显示完整 URL 的原因：官方源与镜像的路径完全一样，只有主机不同，
 * 整串铺出来会撑爆卡片宽度，而且用户想认的只是「官方 / 镜像」。
 */
@Composable
private fun ProbeRow(result: ProbeResult, isBest: Boolean) {
    val strings = LocalUiStrings.current
    val tint = when {
        !result.ok -> MaterialTheme.colorScheme.error
        isBest -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = Space.XS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.SM),
    ) {
        Text(
            probeHostLabel(result.url, strings),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isBest) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        if (isBest) {
            Text(strings[UiText.SETTINGS_PROBE_FASTEST], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Text(SourceProbe.describe(result, strings), style = MaterialTheme.typography.bodySmall, color = tint)
    }
}

/** 把地址收敛成「国内镜像 / 官方源 / 主机名」三档之一。 */
internal fun probeHostLabel(url: String, strings: UiStrings = UiStringsZhCn): String {
    if (DownloadSources.isMirror(url)) return strings[UiText.SETTINGS_PROBE_MIRROR]
    // 解析失败（空串、没写 scheme）时不抛：这一行是给人看结果的，
    // 不该因为地址长得怪就把整张测速卡带崩。
    val host = runCatching { java.net.URI(url).host }.getOrNull().orEmpty()
    if (host.isBlank()) return strings[UiText.SETTINGS_PROBE_HOME]
    // 同样卡边界：evilmojang.com 也是以 mojang.com 结尾，但它不是 Mojang 的域名。
    return if (host == "mojang.com" || host.endsWith(".mojang.com")) strings[UiText.SETTINGS_PROBE_OFFICIAL] else host
}

@Composable
private fun DownloadSourceRow(
    option: DownloadSource,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val strings = LocalUiStrings.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onSelect).padding(vertical = Space.SM),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                option.labelOf(strings),
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                option.noteOf(strings),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // 2026-12-27 BF-11：✓ 的槽位常驻 —— 选中才出现会把左边文字挤窄、整行跟着晃
        Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) {
            if (selected) {
                Text(
                    "✓",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/**
 * 「存档」：自动备份的开关、间隔与保留份数。
 *
 * 为什么默认开：存档是玩家唯一没法重新下载的东西。模组能重下、Java 能重装、
 * 整合包能重导，只有世界里那几百小时没了就是没了 —— 而「记得手动备份」这件事，
 * 人是做不到的。代价只是备份目录里几个 zip。
 *
 * 触发时机是每次游戏正常退出之后（见 [io.github.huang404yan.platypus.ui.LaunchPage]）：
 * 那时世界文件已经全部落盘，是唯一不会备到半份数据的时刻。
 *
 * 三个值都是即时保存；间隔和份数是输入框，输入停顿后才校验并写入单个字段，失败回滚。
 */
@Composable
private fun SavesTab(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    hoursText: String,
    onHoursChange: (String) -> Unit,
    keepText: String,
    onKeepChange: (String) -> Unit,
    loaded: Boolean,
    onResetDefaults: () -> Unit,
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层加分隔线。 */
    uiMode: UiMode = UiMode.FULL,
) {
    val strings = LocalUiStrings.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
        SettingCard(
            strings[UiText.SETTINGS_SAVES_TITLE],
            strings[UiText.SETTINGS_SAVES_HINT],
            uiMode = uiMode,
        ) {
            Row(
                Modifier.fillMaxWidth().clickable(enabled = loaded) { onEnabledChange(!enabled) }.padding(vertical = Space.XS),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                Checkbox(checked = enabled, onCheckedChange = onEnabledChange, enabled = loaded)
                Column(Modifier.weight(1f)) {
                    Text(strings[UiText.SETTINGS_SAVES_ON], style = MaterialTheme.typography.titleSmall)
                    Text(
                        strings[UiText.SETTINGS_SAVES_OFF_NOTE],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                OutlinedTextField(
                    value = hoursText,
                    onValueChange = { onHoursChange(it.filter { ch -> ch.isDigit() }.take(3)) },
                    label = { Text(strings[UiText.SETTINGS_SAVES_INTERVAL_LABEL]) },
                    singleLine = true,
                    enabled = enabled && loaded,
                    modifier = Modifier.width(150.dp),
                )
                Text(
                    strings.savesIntervalHint(
                        AutoBackupPolicy.INTERVAL_RANGE.first,
                        AutoBackupPolicy.INTERVAL_RANGE.last,
                        AutoBackupPolicy.DEFAULT_INTERVAL_HOURS,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                OutlinedTextField(
                    value = keepText,
                    onValueChange = { onKeepChange(it.filter { ch -> ch.isDigit() }.take(2)) },
                    label = { Text(strings[UiText.SETTINGS_SAVES_KEEP_LABEL]) },
                    singleLine = true,
                    enabled = enabled && loaded,
                    modifier = Modifier.width(150.dp),
                )
                Text(
                    strings.savesKeepHint(AutoBackupPolicy.DEFAULT_KEEP),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        SettingCard(strings[UiText.SETTINGS_SAVES_WHEN_TITLE], strings[UiText.SETTINGS_SAVES_WHEN_HINT]) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                InfoLine(strings[UiText.SETTINGS_SAVES_WHEN_TIME], strings[UiText.SETTINGS_SAVES_WHEN_TIME_NOTE])
                InfoLine(strings[UiText.SETTINGS_SAVES_WHEN_RULE], strings[UiText.SETTINGS_SAVES_WHEN_RULE_NOTE])
                InfoLine(strings[UiText.SETTINGS_SAVES_WHEN_SKIP], strings[UiText.SETTINGS_SAVES_WHEN_SKIP_NOTE])
                InfoLine(strings[UiText.SETTINGS_SAVES_WHEN_FAIL], strings[UiText.SETTINGS_SAVES_WHEN_FAIL_NOTE])
                InfoLine(strings[UiText.SETTINGS_SAVES_WHEN_RESTORE], strings[UiText.SETTINGS_SAVES_WHEN_RESTORE_NOTE])
            }
        }
        OutlinedButton(onClick = onResetDefaults, enabled = loaded) {
            Text(strings[UiText.SETTINGS_RESET])
        }
    }
}

/** 「界面」：配色、模式、语言等显示设置即时生效并单字段落盘，失败回滚。 */
@Composable
private fun InterfaceTab(
    theme: LauncherTheme,
    onPick: (LauncherTheme) -> Unit,
    uiMode: UiMode,
    onPickUiMode: (UiMode) -> Unit,
    /** 正在生效的那种语言：选中哪一格看它。 */
    launcherLanguage: LauncherLanguage,
    /** 设置文件里存的那一格原值：空串表示「跟随系统」。 */
    languageSetting: String,
    /** 选了哪种；null = 跟随系统。 */
    onPickLanguage: (LauncherLanguage?) -> Unit,
    trayEnabled: Boolean,
    showNews: Boolean,
    onPickShowNews: (Boolean) -> Unit,
    translateNews: Boolean,
    onPickTranslateNews: (Boolean) -> Unit,
    translateEndpoint: String,
    onTranslateEndpointChange: (String) -> Unit,
    onSaveTranslateEndpoint: () -> Unit,
    /** 正在生效的界面缩放百分比：滑条停在哪看它。 */
    uiScalePercent: Int,
    onPickUiScale: (Int) -> Unit,
    /** 正在生效的界面字体：[UiFont.SYSTEM] 或 [UiFont.BUILTIN]。 */
    uiFont: String,
    onPickUiFont: (String) -> Unit,
    onPickTrayEnabled: (Boolean) -> Unit,
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层加分隔线。与上面那个 uiMode（设置项当前值）不同。 */
    mode: UiMode = UiMode.FULL,
) {
    val strings = LocalUiStrings.current
    // 系统当前深浅色：只用来给「跟随系统」那一格显示它现在落在哪一套。
    val systemDark = isSystemInDarkTheme()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
        SettingCard(
            strings[UiText.SETTINGS_UI_THEME_TITLE],
            strings[UiText.SETTINGS_UI_THEME_HINT],
            uiMode = mode,
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                LauncherTheme.entries.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                        row.forEach { option ->
                            ThemeRow(
                                option = option,
                                effective = option.resolve(systemDark),
                                selected = option == theme,
                                onClick = { onPick(option) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(2 - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
                Text(
                    strings[UiText.SETTINGS_UI_THEME_TITLEBAR],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
        if (mode == UiMode.SIMPLE) SimpleSectionDivider()
        SettingCard(
            strings[UiText.SETTINGS_UI_MODE_TITLE],
            strings[UiText.SETTINGS_UI_MODE_HINT],
            uiMode = mode,
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                    UiMode.entries.forEach { option ->
                        UiModeRow(
                            option = option,
                            selected = option == uiMode,
                            onClick = { onPickUiMode(option) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                // 动效只由界面模式决定：简洁档不留过渡、完整档留。这里只读说明它去哪了。
                Text(
                    if (uiMode == UiMode.SIMPLE) {
                        strings[UiText.SETTINGS_UI_MOTION_SIMPLE]
                    } else {
                        strings[UiText.SETTINGS_UI_MOTION_FULL]
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (mode == UiMode.SIMPLE) SimpleSectionDivider()
        // 卡名与说明取自语言文案表：只读英文的人也得先找得到这一张。
        val effective = LocalUiStrings.current
        val system = LauncherLanguage.systemDefault()
        SettingCard(effective[UiText.LANGUAGE_TITLE], effective[UiText.LANGUAGE_NOTE], uiMode = mode) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                LanguageRow(
                    title = effective[UiText.LANGUAGE_FOLLOW_SYSTEM],
                    note = system.label,
                    selected = languageSetting.isBlank(),
                    onClick = { onPickLanguage(null) },
                    modifier = Modifier.weight(1f),
                )
                LauncherLanguage.entries.forEach { option ->
                    LanguageRow(
                        title = option.label,
                        note = "",
                        selected = languageSetting.isNotBlank() && option == launcherLanguage,
                        onClick = { onPickLanguage(option) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        if (mode == UiMode.SIMPLE) SimpleSectionDivider()
        // 界面缩放：整棵树按同一个比例缩。100% 就是完全听系统 DPI，不另给「跟随系统」。
        SettingCard(
            strings[UiText.SETTINGS_UI_SCALE_TITLE],
            strings[UiText.SETTINGS_UI_SCALE_HINT],
            uiMode = mode,
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.MD),
                ) {
                    Text(
                        UiScale.label(uiScalePercent),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        uiScaleSummary(uiScalePercent, strings),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val stops = UiScale.STOPS
                val currentIndex = stops.indexOf(UiScale.nearestStop(uiScalePercent)).coerceAtLeast(0)
                Slider(
                    value = currentIndex.toFloat(),
                    onValueChange = { raw ->
                        val picked = stops[raw.toInt().coerceIn(0, stops.size - 1)]
                        if (picked != uiScalePercent) onPickUiScale(picked)
                    },
                    valueRange = 0f..(stops.size - 1).toFloat(),
                    steps = (stops.size - 2).coerceAtLeast(0),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        UiScale.label(UiScale.MIN_PERCENT),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!UiScale.isDefault(uiScalePercent)) {
                        TextButton(onClick = { onPickUiScale(UiScale.DEFAULT_PERCENT) }) {
                            Text(strings[UiText.SETTINGS_UI_SCALE_RESET])
                        }
                    }
                    Text(
                        UiScale.label(UiScale.MAX_PERCENT),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    uiScaleNote(uiScalePercent, strings) + strings[UiText.SETTINGS_UI_SCALE_SCOPE],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (mode == UiMode.SIMPLE) SimpleSectionDivider()
        SettingCard(
            strings[UiText.SETTINGS_UI_FONT_TITLE],
            strings[UiText.SETTINGS_UI_FONT_HINT],
            uiMode = mode,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                LanguageRow(
                    title = strings[UiText.SETTINGS_UI_FONT_SYSTEM],
                    note = strings[UiText.SETTINGS_UI_FONT_SYSTEM_NOTE],
                    selected = uiFont == UiFont.SYSTEM,
                    onClick = { onPickUiFont(UiFont.SYSTEM) },
                    modifier = Modifier.weight(1f),
                )
                LanguageRow(
                    title = strings[UiText.SETTINGS_UI_FONT_BUILTIN],
                    note = strings[UiText.SETTINGS_UI_FONT_BUILTIN_NOTE],
                    selected = uiFont == UiFont.BUILTIN,
                    onClick = { onPickUiFont(UiFont.BUILTIN) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (mode == UiMode.SIMPLE) SimpleSectionDivider()
        SettingCard(
            strings[UiText.SETTINGS_UI_TRAY_TITLE],
            strings[UiText.SETTINGS_UI_TRAY_HINT],
            uiMode = mode,
        ) {
            Row(
                Modifier.fillMaxWidth().clickable { onPickTrayEnabled(!trayEnabled) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = trayEnabled, onCheckedChange = { onPickTrayEnabled(it) })
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(strings[UiText.SETTINGS_UI_TRAY_ON], style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (trayEnabled) {
                            strings[UiText.SETTINGS_UI_TRAY_ON_NOTE]
                        } else {
                            strings[UiText.SETTINGS_UI_TRAY_OFF_NOTE]
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (mode == UiMode.SIMPLE) SimpleSectionDivider()
        SettingCard(
            strings[UiText.SETTINGS_NEWS_TITLE],
            strings[UiText.SETTINGS_NEWS_HINT],
            uiMode = mode,
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Row(
                    Modifier.fillMaxWidth().clickable { onPickShowNews(!showNews) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = showNews, onCheckedChange = { onPickShowNews(it) })
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                        Text(strings[UiText.SETTINGS_NEWS_SHOW], style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (showNews) strings[UiText.SETTINGS_NEWS_SHOW_ON] else strings[UiText.SETTINGS_NEWS_SHOW_OFF],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (showNews) {
                    Row(
                        Modifier.fillMaxWidth().clickable { onPickTranslateNews(!translateNews) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = translateNews, onCheckedChange = { onPickTranslateNews(it) })
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                            Text(strings[UiText.SETTINGS_NEWS_TRANSLATE], style = MaterialTheme.typography.bodyMedium)
                            Text(
                                strings[UiText.SETTINGS_NEWS_TRANSLATE_NOTE],
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (translateNews) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Space.SM),
                        ) {
                            OutlinedTextField(
                                value = translateEndpoint,
                                onValueChange = onTranslateEndpointChange,
                                modifier = Modifier.weight(1f),
                                label = { Text(strings[UiText.SETTINGS_NEWS_ENDPOINT]) },
                                singleLine = true,
                            )
                            OutlinedButton(onClick = onSaveTranslateEndpoint) {
                                Text(strings[UiText.SETTINGS_NEWS_ENDPOINT_SAVE])
                            }
                        }
                        Text(
                            strings[UiText.SETTINGS_NEWS_ENDPOINT_HINT],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (mode == UiMode.SIMPLE) SimpleSectionDivider()
        SettingCard(
            strings[UiText.SETTINGS_UI_KEYS_TITLE],
            strings[UiText.SETTINGS_UI_KEYS_HINT],
            uiMode = mode,
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                shortcutHints(LocalUiStrings.current).forEach { hint -> InfoLine(hint.combo, hint.what) }
            }
        }
    }
}

/**
 * 语言卡里的一格：名字用这种语言自己的写法，小字只在「跟随系统」时写出当前落点。
 * 中文、英文、日文并排，只读其中一种的人也能一眼找到自己那一格。
 */
@Composable
private fun LanguageRow(
    title: String,
    note: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Space.MD, vertical = Space.SM),
            verticalArrangement = Arrangement.spacedBy(Space.XS),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.XS),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                // 2026-12-27 BF-11：✓ 的槽位常驻 —— 选中才出现会把左边文字挤窄、整行跟着晃
                Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) {
                    if (selected) {
                        Text(
                            "✓",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            if (note.isNotBlank()) {
                Text(
                    note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * 界面模式的一格：两档并排，只改列表密度，不动配色或主题。
 */
@Composable
private fun UiModeRow(
    option: UiMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalUiStrings.current
    Card(
        modifier = modifier.clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Space.MD, vertical = Space.SM),
            verticalArrangement = Arrangement.spacedBy(Space.XS),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.XS),
            ) {
                Text(
                    strings.modeName(option),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                // 2026-12-27 BF-11：✓ 的槽位常驻 —— 选中才出现会把左边文字挤窄、整行跟着晃
                Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) {
                    if (selected) {
                        Text(
                            "✓",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            Text(
                uiModeNoteOf(option, strings),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 每档模式底下那行小字。设置页与首次选择卡共用一份，免得两处写得不一样。 */
internal fun uiModeNoteOf(option: UiMode, strings: UiStrings = UiStringsZhCn): String = when (option) {
    UiMode.FULL -> strings[UiText.SETTINGS_UI_MODE_FULL_NOTE]
    UiMode.SIMPLE -> strings[UiText.SETTINGS_UI_MODE_SIMPLE_NOTE]
}

/**
 * 配色卡里的一格：上面一条双色小样（底色 + 强调色），下面名字与说明，选中打勾。
 * 两列摆放，五套配色不用一人占一整行。
 */
@Composable
private fun ThemeRow(
    option: LauncherTheme,
    effective: LauncherTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalUiStrings.current
    val palette = paletteOf(effective)
    Card(
        modifier = modifier.clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(Space.SM),
            verticalArrangement = Arrangement.spacedBy(Space.XS),
        ) {
            Row(
                Modifier.fillMaxWidth().height(20.dp),
                horizontalArrangement = Arrangement.spacedBy(Space.XS),
            ) {
                Box(Modifier.weight(1f).fillMaxHeight().background(Color(palette.background), RoundedCornerShape(4.dp)))
                Box(Modifier.weight(1f).fillMaxHeight().background(Color(palette.primary), RoundedCornerShape(4.dp)))
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.XS),
            ) {
                Text(
                    option.labelOf(strings),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                // 2026-12-27 BF-11：✓ 的槽位常驻 —— 选中才出现会把左边文字挤窄、整行跟着晃
                Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) {
                    if (selected) {
                        Text(
                            "✓",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            Text(
                themeNoteOf(option, effective, strings),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 每个选项底下那行小字。
 *
 * 文案本身在 core 的 [LauncherTheme.noteOf]：安卓设置页有一张同样的配色卡，
 * 两边各写一遍时早就漂了（桌面多一句「夜里不刺眼」）。
 */
private fun themeNoteOf(option: LauncherTheme, effective: LauncherTheme, strings: UiStrings): String =
    option.noteOf(effective, strings)

/** 「其他」：文件在哪、上次什么时候存的、怎么导入导出。恢复默认只在各设置所属分页里。 */
@Composable
private fun OtherTab(
    loadedFrom: String,
    savedAt: Long,
    loaded: Boolean,
    portableDataDir: FsPath?,
    launcherDir: FsPath?,
    transferBusy: Boolean,
    onExport: () -> Unit,
    onImport: () -> Unit,
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层加分隔线。 */
    uiMode: UiMode = UiMode.FULL,
) {
    val strings = LocalUiStrings.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
        PortableCard(portableDataDir = portableDataDir, launcherDir = launcherDir, uiMode = uiMode)
        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        SettingCard(strings[UiText.SETTINGS_OTHER_FILE_TITLE], strings[UiText.SETTINGS_OTHER_FILE_HINT], uiMode = uiMode) {
            Text(
                if (loadedFrom.isBlank()) strings[UiText.SETTINGS_OTHER_NO_PATH] else loadedFrom,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                if (savedAt > 0L) {
                    strings.lastSavedAt(
                        java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
                            .format(java.util.Date(savedAt)),
                    )
                } else {
                    strings[UiText.SETTINGS_OTHER_NEVER_SAVED]
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        SettingCard(
            strings[UiText.SETTINGS_OTHER_MOVE_TITLE],
            strings[UiText.SETTINGS_OTHER_MOVE_HINT],
            uiMode = uiMode,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                OutlinedButton(onClick = onExport, enabled = loaded && !transferBusy) { Text(strings[UiText.SETTINGS_OTHER_EXPORT]) }
                OutlinedButton(onClick = onImport, enabled = loaded && !transferBusy) { Text(strings[UiText.SETTINGS_OTHER_IMPORT]) }
            }
            if (transferBusy) {
                Text(
                    strings[UiText.SETTINGS_OTHER_BUSY],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * 便携模式那张卡：开着就说明数据在哪儿，没开就说怎么开。
 *
 * 为什么要有这张卡：便携模式下数据不在 %APPDATA%，用户去常见位置找设置文件会找不到，
 * 继而以为「设置丢了」。这里把真实路径摆出来，附带切换办法。
 */
@Composable
private fun PortableCard(portableDataDir: FsPath?, launcherDir: FsPath?, uiMode: UiMode = UiMode.FULL) {
    val strings = LocalUiStrings.current
    if (portableDataDir != null) {
        SettingCard(
            strings[UiText.SETTINGS_PORTABLE_TITLE],
            strings[UiText.SETTINGS_PORTABLE_ON_HINT],
            uiMode = uiMode,
        ) {
            InfoLine(strings[UiText.SETTINGS_PORTABLE_DATA_DIR], portableDataDir.text)
            Text(
                strings[UiText.SETTINGS_PORTABLE_ON_HOWTO],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    SettingCard(
        strings[UiText.SETTINGS_PORTABLE_TITLE],
        strings[UiText.SETTINGS_PORTABLE_OFF_HINT],
        uiMode = uiMode,
    ) {
        Text(
            strings[UiText.SETTINGS_PORTABLE_OFF_NOW],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            strings.portableOffHowto(launcherDir?.text.orEmpty()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(end = Space.XS),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 设置页各二级项共用的一张卡片；「Java」页在别的文件里也要用，所以是 internal。 */
@Composable
internal fun SettingCard(
    title: String,
    hint: String,
    /** 两档渲染差异（docs/94 R6）：完整档卡片承载、简洁档单层（分区界线由调用方画）。默认完整档：账号/启动/Java 等别页调用点还没接两档化，不传即保持卡片承载。 */
    uiMode: UiMode = UiMode.FULL,
    content: @Composable () -> Unit,
) {
    if (uiMode == UiMode.SIMPLE) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (hint.isNotBlank()) {
                Text(
                    hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            content()
        }
    } else {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Space.MD, vertical = Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (hint.isNotBlank()) {
                    Text(
                        hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                content()
            }
        }
    }
}

/** 简洁档的分区界线：完整档靠卡片底色分界，不画线（与 LinkPage 同款）。 */
@Composable
private fun SimpleSectionDivider() {
    Box(
        Modifier.fillMaxWidth().height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    )
}
