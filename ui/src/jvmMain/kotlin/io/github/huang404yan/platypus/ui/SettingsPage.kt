package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import io.github.huang404yan.platypus.core.engine.launch.GameLanguage
import io.github.huang404yan.platypus.core.engine.launch.GameOptions
import io.github.huang404yan.platypus.core.engine.saves.AutoBackupPolicy
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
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
import io.github.huang404yan.platypus.core.engine.settings.normalizeOfflineUsername
import io.github.huang404yan.platypus.core.engine.settings.usernameProblem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 「启动」二级项的 id，与 Navigation.kt 里 PAGE_SUB_TABS 的定义对应。 */
const val SETTINGS_TAB_LAUNCH = "launch"

/** 「界面」二级项的 id。 */
const val SETTINGS_TAB_UI = "ui"

/** 「账号」二级项的 id。 */
const val SETTINGS_TAB_ACCOUNT = "account"

/**
 * 「Java」的 id。
 *
 * 2026-11-15 起它不再是一个二级项（JavaTab 直接跟在「启动」卡片后面），但常量留着：帮助页与旧深链还得能指到它，且它作为「启动」页里那一块的锚点。
 */
const val SETTINGS_TAB_JAVA = "java"

/** 下载连接数的几个常停档位：8 条是保守值，16 条是代码里的默认，64 条是上限。 */
private val CONNECTION_PRESETS = listOf(8, DownloadPreference.DEFAULT_CONNECTIONS, 32, DownloadPreference.MAX_CONNECTIONS)

/** 「下载」二级项的 id：下载源偏好。 */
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
 * 二级导航把这一页按「改了会影响什么」拆开：启动（目录与内存）、界面（现在只有只读信息）、
 * 其他（文件位置、上次保存、填回默认值）。以前三个卡片一屏到底，用户分不清
 * 「默认内存」和「实例内存」不是一回事 —— 拆开后在「启动」里挨着目录放，
 * 说明文字就能贴着控件讲清楚。
 *
 * 保存按钮不在 tab 里，而在这三层外面：三个 tab 改的是同一份 JSON，
 * 分成三个保存按钮反而会出现「这个 tab 存了、那个没存」。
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
    /**
     * 这一页把「这一局用谁」改掉了。
     *
     * 与 [onUiModeChange] 同一套：改的选择由这一页写盘，但顶栏那粒身份由上层持有，
     * 它看不见这里 —— 喊一声让它重读。触发点只有 [useAccount]（换号、改回离线，
     * 以及「移除的正好是当前那条」时那次自动退回离线）。
     */
    onIdentityChanged: () -> Unit = {},
) {
    val strings = LocalUiStrings.current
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
    /** 同时下几个文件；0 = 自适应（交给 [DownloadPreference.effectiveConnections] 换算）。 */
    var downloadConnections by remember { mutableStateOf(0) }
    /** 同时跑几个长任务（一键安装 / 整合包导入 / 服务端安装共用这一个上限）。 */
    var parallelTasks by remember { mutableStateOf(LauncherSettings.DEFAULT_PARALLEL_TASKS) }
    /**
     * 这一页读过的那份设置，**原样留着**，保存时在它上面 copy。
     *
     * 原来六处落盘全是 `LauncherSettings(...)` 新建，新建会把这一页不认识的字段一并
     * 写成默认值 —— firstRunAt 与 lastInstanceKey 就是这么被冲掉的：用户在设置页点一次
     * 「保存」，欢迎窗下次启动又弹一遍，上次玩的版本也忘了 —— 在设置页改一次配色就能
     * 复现这两件事。
     * 改成 copy 之后，以后再加字段不用回来挨个补。
     */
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
        downloadConnections = DownloadPreference.normalizeConnections(settings.downloadConnections)
        parallelTasks = LauncherSettings.normalizeParallelTasks(settings.parallelTasks)
    }
    LaunchedEffect(Unit) {
        val settings = withContext(Dispatchers.IO) {
            runCatching { repository.load() }.getOrDefault(LauncherSettings())
        }
        fillInputs(settings)
        base = settings
        loaded = true
        loadedFrom = (repository as? JsonSettingsRepository)?.path.orEmpty()
    }

    /**
     * 这一下写盘允不允许把用户手填的凭据三格抹成空。
     *
     * 应用 ID、服务地址、CurseForge Key 只能由用户填出来，程序变不出新值，
     * 所以 [io.github.huang404yan.platypus.core.engine.settings.JsonSettingsRepository]
     * 默认护住盘上已有的值。只有「用户亲手改过」才放行空值 —— 判断基准是 [base]，
     * 也就是打开这一页时从盘上读到的那一份。
     */
    fun canClearCredentials(id: String, server: String, key: String): Boolean =
        id != base.microsoftClientId || server != base.serverBase || key != base.curseForgeApiKey

    /** 立刻要落盘的那几处（换账号、存 Client ID、换配色、换下载源）用它带上备份三格。 */
    fun backupPolicyNow(): AutoBackupPolicy =
        AutoBackupPolicy.parse(autoBackupEnabled, autoBackupHours, autoBackupKeep)

    fun save() {
        val parsedMemory = memoryText.trim().toIntOrNull()
        if (parsedMemory == null) {
            notice = strings[UiText.SETTINGS_INT_MEMORY]
            noticeIsError = true
            return
        }
        val parsedHours = autoBackupHours.trim().toIntOrNull()
        if (parsedHours == null) {
            notice = strings[UiText.SETTINGS_INT_HOURS]
            noticeIsError = true
            return
        }
        val parsedKeep = autoBackupKeep.trim().toIntOrNull()
        if (parsedKeep == null) {
            notice = strings[UiText.SETTINGS_INT_KEEP]
            noticeIsError = true
            return
        }
        val clampedHours = parsedHours.coerceIn(AutoBackupPolicy.INTERVAL_RANGE.first, AutoBackupPolicy.INTERVAL_RANGE.last)
        val clampedKeep = parsedKeep.coerceIn(AutoBackupPolicy.KEEP_RANGE.first, AutoBackupPolicy.KEEP_RANGE.last)
        val clamped = Instance.clampMemoryMb(parsedMemory)
        val cleanedName = normalizeOfflineUsername(username)
        scope.launch {
            val result = runCatching {
                repository.edit(
                    keepUserFilled = !canClearCredentials(microsoftClientId, serverBase, curseForgeKey),
                ) { current ->
                    current.copy(
                        offlineUsername = cleanedName,
                        defaultGameRoot = gameRoot.trim(),
                        // 自动时把算出来的值也写进字段：instances.json 是给人看的，
                        // 留着一个和实际生效值不一样的老数会让人以为设置没生效。
                        defaultMemoryMb = if (memoryAuto) autoMemoryMb else clamped,
                        defaultMemoryAuto = memoryAuto,
                        defaultIsolation = defaultIsolation,
                        gameLanguage = gameLanguage,
                        trayEnabled = trayText,
                uiScalePercent = scaleText,
                        activeAccountUuid = activeAccountUuid,
                        microsoftClientId = microsoftClientId,
                        theme = theme.id,
                        // uiModeText 是本页刚写进去的那份（换模式成功会回写），
                        // 显式带上是为了「刚点完模式、没等回调就点保存」这一瞬间也不被冲回去。
                        uiMode = uiModeText,
                        launcherLanguage = languageText,
                        downloadSource = downloadSource,
                        autoBackupEnabled = autoBackupEnabled,
                        autoBackupHours = clampedHours,
                        autoBackupKeep = clampedKeep,
                        curseForgeApiKey = curseForgeKey,
                        serverBase = serverBase,
                    )
                }
            }
            result.onSuccess { stored ->
                username = stored.offlineUsername
                gameRoot = stored.defaultGameRoot
                memoryText = MemoryDefaults.resolve(
                    stored.defaultMemoryMb,
                    stored.defaultMemoryAuto,
                    SystemMemory.totalMb,
                ).toString()
                autoBackupHours = stored.autoBackupHours.toString()
                autoBackupKeep = stored.autoBackupKeep.toString()
                defaultIsolation = stored.defaultIsolation
                gameLanguage = stored.gameLanguage
                // 进程级那份也要跟着变：否则回到列表页点启动，用的还是开程序时的老默认。
                InstanceLayouts.defaultIsolated = stored.defaultIsolation
                savedAt = stored.updatedAt
                noticeIsError = false
                notice = strings.savedNote(
                    memoryClamped = if (clamped != parsedMemory) {
                        Triple(Instance.MIN_MEMORY_MB, Instance.MAX_MEMORY_MB, clamped)
                    } else {
                        null
                    },
                    hoursClamped = if (clampedHours != parsedHours) {
                        Triple(
                            AutoBackupPolicy.INTERVAL_RANGE.first,
                            AutoBackupPolicy.INTERVAL_RANGE.last,
                            clampedHours,
                        )
                    } else {
                        null
                    },
                    keepClamped = if (clampedKeep != parsedKeep) {
                        Triple(AutoBackupPolicy.KEEP_RANGE.first, AutoBackupPolicy.KEEP_RANGE.last, clampedKeep)
                    } else {
                        null
                    },
                    problem = usernameProblem(stored.offlineUsername, strings),
                )
            }.onFailure {
                noticeIsError = true
                notice = strings.failureLine(strings[UiText.SETTINGS_SAVE_FAILED], (it.message ?: it.javaClass.simpleName))
            }
        }
    }

    /**
     * 立刻把「用哪个账号」写进设置。
     *
     * 不跟「保存」按钮走：账号页那两个按钮点下去就是要马上生效的，用户不会想到
     * 还得再滚回去点一次保存。其余字段从内存里的当前值带上，避免把没保存的改动冲掉。
     */
    fun useAccount(uuid: String) {
        activeAccountUuid = uuid
        val parsedMemory = memoryText.trim().toIntOrNull() ?: Instance.DEFAULT_MEMORY_MB
        scope.launch {
            val result = runCatching {
                repository.edit { current ->
                    current.copy(
                        offlineUsername = normalizeOfflineUsername(username),
                        defaultGameRoot = gameRoot.trim(),
                        defaultMemoryMb = Instance.clampMemoryMb(parsedMemory),
                        activeAccountUuid = uuid,
                        microsoftClientId = microsoftClientId,
                        theme = theme.id,
                        downloadSource = downloadSource,
                        autoBackupEnabled = autoBackupEnabled,
                        autoBackupHours = backupPolicyNow().intervalHours,
                        autoBackupKeep = backupPolicyNow().keep,
                        curseForgeApiKey = curseForgeKey,
                        serverBase = serverBase,
                        defaultIsolation = defaultIsolation,
                        gameLanguage = gameLanguage,
                        trayEnabled = trayText,
                uiScalePercent = scaleText,
                    )
                }
            }
            result.onSuccess { stored ->
                savedAt = stored.updatedAt
                noticeIsError = false
                // 顶栏那粒身份要跟着变。喊在写盘成功之后：失败时设置没改，
                // 顶栏不该先变过去再变回来。
                onIdentityChanged()
                notice = if (stored.activeAccountUuid.isBlank()) {
                    strings[UiText.SETTINGS_OFFLINE_SWITCHED]
                } else {
                    // 不能写「正版账号」：这里也可能是外置登录（Yggdrasil）挑的，
                    // 两个在这台机器上的用法完全不同，说错会让人去查为什么进不去正版服。
                    strings[UiText.SETTINGS_ACCOUNT_ACTIVE]
                }
            }.onFailure {
                noticeIsError = true
                notice = strings.failureLine(strings[UiText.SETTINGS_FAIL_ACCOUNT], (it.message ?: it.javaClass.simpleName))
            }
        }
    }

    /**
     * 立刻把 Client ID 写进设置。
     *
     * 和「用哪个账号」一样不跟底部「保存」按钮走：用户在账号页填完 ID 就会顺手点登录，
     * 如果那时还没落盘，登录读到的还是空串，会报「还没有填 Client ID」——
     * 一个刚刚明明填过的东西说他没填，比报错更让人火大。
     */
    fun saveClientId(raw: String) {
        val cleaned = raw.trim().trim('"').trim()
        microsoftClientId = cleaned
        val parsedMemory = memoryText.trim().toIntOrNull() ?: Instance.DEFAULT_MEMORY_MB
        scope.launch {
            val result = runCatching {
                repository.edit(
                    keepUserFilled = !canClearCredentials(cleaned, serverBase, curseForgeKey),
                ) { current ->
                    current.copy(
                        offlineUsername = normalizeOfflineUsername(username),
                        defaultGameRoot = gameRoot.trim(),
                        defaultMemoryMb = Instance.clampMemoryMb(parsedMemory),
                        activeAccountUuid = activeAccountUuid,
                        microsoftClientId = cleaned,
                        theme = theme.id,
                        downloadSource = downloadSource,
                        autoBackupEnabled = autoBackupEnabled,
                        autoBackupHours = backupPolicyNow().intervalHours,
                        autoBackupKeep = backupPolicyNow().keep,
                        curseForgeApiKey = curseForgeKey,
                        serverBase = serverBase,
                        defaultIsolation = defaultIsolation,
                        gameLanguage = gameLanguage,
                        trayEnabled = trayText,
                uiScalePercent = scaleText,
                    )
                }
            }
            result.onSuccess { stored ->
                microsoftClientId = stored.microsoftClientId
                savedAt = stored.updatedAt
                // 成功不在这里说话：账号页点完「保存 ID」自己会提示，两处都说会重复。
            }.onFailure {
                noticeIsError = true
                notice = strings.failureLine(strings[UiText.SETTINGS_FAIL_CLIENT_ID], (it.message ?: it.javaClass.simpleName))
            }
        }
    }

    /**
     * 立刻把配色写进设置并让上层换皮。
     *
     * 与账号、Client ID 一样不跟底部「保存」按钮走：换配色是即时反馈的事。
     * 其余字段从内存当前值带上 —— 用户可能改了目录还没保存，不能把它冲掉。
     */
    fun persistTheme(picked: LauncherTheme) {
        val parsedMemory = memoryText.trim().toIntOrNull() ?: Instance.DEFAULT_MEMORY_MB
        scope.launch {
            runCatching {
                repository.edit { current ->
                    current.copy(
                        offlineUsername = normalizeOfflineUsername(username),
                        defaultGameRoot = gameRoot.trim(),
                        defaultMemoryMb = Instance.clampMemoryMb(parsedMemory),
                        activeAccountUuid = activeAccountUuid,
                        microsoftClientId = microsoftClientId,
                        theme = picked.id,
                        uiMode = uiModeText,
                        launcherLanguage = languageText,
                        downloadSource = downloadSource,
                        autoBackupEnabled = autoBackupEnabled,
                        autoBackupHours = backupPolicyNow().intervalHours,
                        autoBackupKeep = backupPolicyNow().keep,
                        curseForgeApiKey = curseForgeKey,
                        serverBase = serverBase,
                        defaultIsolation = defaultIsolation,
                        gameLanguage = gameLanguage,
                        trayEnabled = trayText,
                uiScalePercent = scaleText,
                    )
                }
            }.onSuccess { stored ->
                savedAt = stored.updatedAt
                noticeIsError = false
                // 成功不在这里说话：选中的那一行自己会打勾，界面也已经变过来了。
            }.onFailure {
                noticeIsError = true
                notice = strings.failureLine(strings[UiText.SETTINGS_FAIL_THEME], (it.message ?: it.javaClass.simpleName))
            }
        }
    }

    /**
     * 立刻把界面模式写进设置并让上层重画。
     *
     * 与换配色同一套：这是即时反馈的事，不该等一个「保存」按钮。
     * 其余字段从内存当前值带上，用户改了目录还没保存也不能被这一下冲掉。
     */
    fun persistUiMode(picked: UiMode, previous: UiMode) {
        uiModeText = picked.id
        onUiModeChange(picked)
        val parsedMemory = memoryText.trim().toIntOrNull() ?: Instance.DEFAULT_MEMORY_MB
        scope.launch {
            runCatching {
                repository.edit { current ->
                    current.copy(
                        offlineUsername = normalizeOfflineUsername(username),
                        defaultGameRoot = gameRoot.trim(),
                        defaultMemoryMb = Instance.clampMemoryMb(parsedMemory),
                        activeAccountUuid = activeAccountUuid,
                        microsoftClientId = microsoftClientId,
                        theme = theme.id,
                        uiMode = picked.id,
                        launcherLanguage = languageText,
                        downloadSource = downloadSource,
                        autoBackupEnabled = autoBackupEnabled,
                        autoBackupHours = backupPolicyNow().intervalHours,
                        autoBackupKeep = backupPolicyNow().keep,
                        curseForgeApiKey = curseForgeKey,
                        serverBase = serverBase,
                        defaultIsolation = defaultIsolation,
                        gameLanguage = gameLanguage,
                        trayEnabled = trayText,
                uiScalePercent = scaleText,
                    )
                }
            }.onSuccess { stored ->
                base = stored
                savedAt = stored.updatedAt
                noticeIsError = false
            }.onFailure {
                // 写盘失败要把界面退回去：否则用户看到的是「简洁」，重启又变回完整，
                // 而中间没有任何提示 —— 这种不一致比不给切换更难受。
                uiModeText = previous.id
                onUiModeChange(previous)
                noticeIsError = true
                notice = strings.failureLine(strings[UiText.SETTINGS_FAIL_UI_MODE], (it.message ?: it.javaClass.simpleName))
            }
        }
    }

    /**
     * 立刻换界面语言并落盘。
     *
     * 与换模式同一套：点一下整棵树就按新语言重画，同时写进设置 —— 下次开程序还是这套话。
     * [picked] 为 null 表示「跟随系统」：存空串，读取方按系统语言换算。
     *
     * 失败要把界面退回去：不然用户看到的是英文，重启又变回中文，中间一句提示都没有。
     * 退回的是 [base] 里那份盘上原值（可能是空串 = 跟随系统），不是「刚才那种语言」——
     * 从「跟随系统」切到英文再失败，退回英文就与文件对不上了。
     */
    fun persistLanguage(picked: LauncherLanguage?) {
        val stored = picked?.id.orEmpty()
        languageText = stored
        onLauncherLanguageChange(picked ?: launcherLanguageOf(""))
        val parsedMemory = memoryText.trim().toIntOrNull() ?: Instance.DEFAULT_MEMORY_MB
        scope.launch {
            runCatching {
                repository.edit { current ->
                    current.copy(
                        offlineUsername = normalizeOfflineUsername(username),
                        defaultGameRoot = gameRoot.trim(),
                        defaultMemoryMb = Instance.clampMemoryMb(parsedMemory),
                        activeAccountUuid = activeAccountUuid,
                        microsoftClientId = microsoftClientId,
                        theme = theme.id,
                        uiMode = uiModeText,
                        launcherLanguage = stored,
                        downloadSource = downloadSource,
                        autoBackupEnabled = autoBackupEnabled,
                        autoBackupHours = backupPolicyNow().intervalHours,
                        autoBackupKeep = backupPolicyNow().keep,
                        curseForgeApiKey = curseForgeKey,
                        serverBase = serverBase,
                        defaultIsolation = defaultIsolation,
                        gameLanguage = gameLanguage,
                        trayEnabled = trayText,
                uiScalePercent = scaleText,
                    )
                }
            }.onSuccess { saved ->
                base = saved
                savedAt = saved.updatedAt
                noticeIsError = false
            }.onFailure {
                languageText = base.launcherLanguage
                onLauncherLanguageChange(launcherLanguageOf(base.launcherLanguage))
                noticeIsError = true
                notice = strings.failureLine(strings[UiText.SETTINGS_FAIL_LANGUAGE], (it.message ?: it.javaClass.simpleName))
            }
        }
    }

    /**
     * 立刻把界面缩放写进设置并让上层重画。
     *
     * 与换模式、换语言同一套：拖一下滑条整棵树就换大小，不跟底部「保存」按钮走 ——
     * 缩放这种事必须当场看见效果才能判断「够不够大」。
     *
     * 写盘失败要把滑条退回去：不然用户看到的是 130%，重启又变回 100%，
     * 中间一句提示都没有。退回的是 [base] 里那份盘上原值。
     */
    fun persistUiScale(picked: Int, previous: Int) {
        val cleaned = UiScale.normalize(picked)
        scaleText = cleaned
        onUiScaleChange(cleaned)
        val parsedMemory = memoryText.trim().toIntOrNull() ?: Instance.DEFAULT_MEMORY_MB
        scope.launch {
            runCatching {
                repository.edit { current ->
                    current.copy(
                        offlineUsername = normalizeOfflineUsername(username),
                        defaultGameRoot = gameRoot.trim(),
                        defaultMemoryMb = Instance.clampMemoryMb(parsedMemory),
                        activeAccountUuid = activeAccountUuid,
                        microsoftClientId = microsoftClientId,
                        theme = theme.id,
                        uiMode = uiModeText,
                        launcherLanguage = languageText,
                        downloadSource = downloadSource,
                        autoBackupEnabled = autoBackupEnabled,
                        autoBackupHours = backupPolicyNow().intervalHours,
                        autoBackupKeep = backupPolicyNow().keep,
                        curseForgeApiKey = curseForgeKey,
                        serverBase = serverBase,
                        defaultIsolation = defaultIsolation,
                        gameLanguage = gameLanguage,
                        trayEnabled = trayText,
                        uiScalePercent = cleaned,
                    )
                }
            }.onSuccess { stored ->
                base = stored
                savedAt = stored.updatedAt
                noticeIsError = false
                notice = ""
            }.onFailure {
                scaleText = UiScale.normalize(previous)
                onUiScaleChange(UiScale.normalize(previous))
                noticeIsError = true
                notice = strings.failureLine(strings[UiText.SETTINGS_FAIL_UI_SCALE], (it.message ?: it.javaClass.simpleName))
            }
        }
    }
    /**
     * 立刻把「同时下几个文件」写进设置。
     *
     * 与换下载源同一套：这是立刻要生效的东西（下一次下载就按新数开连接），
     * 让它等「保存」按钮的话，用户拖完滑条还得记得再按一下才真的动。
     * 写盘失败退回原值并把提示打到顶部 —— 与 [persistUiMode] 同理，
     * 停在新值但重启又变回去比不给调更难受。
     */
    fun persistConnections(picked: Int, previous: Int) {
        val cleaned = DownloadPreference.normalizeConnections(picked)
        downloadConnections = cleaned
        DownloadPreference.connections = cleaned
        val parsedMemory = memoryText.trim().toIntOrNull() ?: Instance.DEFAULT_MEMORY_MB
        scope.launch {
            runCatching {
                repository.edit { current ->
                    current.copy(
                        offlineUsername = normalizeOfflineUsername(username),
                        defaultGameRoot = gameRoot.trim(),
                        defaultMemoryMb = Instance.clampMemoryMb(parsedMemory),
                        activeAccountUuid = activeAccountUuid,
                        microsoftClientId = microsoftClientId,
                        theme = theme.id,
                        uiMode = uiModeText,
                        launcherLanguage = languageText,
                        downloadSource = downloadSource,
                        downloadConnections = cleaned,
                        autoBackupEnabled = autoBackupEnabled,
                        autoBackupHours = backupPolicyNow().intervalHours,
                        autoBackupKeep = backupPolicyNow().keep,
                        curseForgeApiKey = curseForgeKey,
                        serverBase = serverBase,
                        defaultIsolation = defaultIsolation,
                        gameLanguage = gameLanguage,
                        trayEnabled = trayText,
                uiScalePercent = scaleText,
                    )
                }
            }.onSuccess { stored ->
                base = stored
                savedAt = stored.updatedAt
                noticeIsError = false
                notice = ""
            }.onFailure {
                downloadConnections = previous
                DownloadPreference.connections = previous
                noticeIsError = true
                notice = strings.failureLine(strings[UiText.SETTINGS_FAIL_CONNECTIONS], (it.message ?: it.javaClass.simpleName))
            }
        }
    }

    /**
     * 立刻把「同时跑几个任务」写进设置，并就地更新 TaskCenter 的上限。
     *
     * 这里**只改这一格**（`it.copy(parallelTasks = …)`），不像上面那几个函数把整份设置的手抄一遍 ——
     * 抄写是「加一个字段要回来补一处」的根源，这一步不扩散那个毛病。
     *
     * 为什么立刻生效：用户调大这个数就是想马上再开一个任务，
     * 要是等「保存」按钮，他按下去之后还是被拒，会以为这一格没用。
     */
    fun persistParallelTasks(picked: Int, previous: Int) {
        val cleaned = LauncherSettings.normalizeParallelTasks(picked)
        parallelTasks = cleaned
        TaskCenter.parallelLimit = cleaned
        scope.launch {
            runCatching {
                repository.edit { current -> current.copy(parallelTasks = cleaned) }
            }.onSuccess { stored ->
                base = stored
                savedAt = stored.updatedAt
                noticeIsError = false
                notice = ""
            }.onFailure {
                parallelTasks = previous
                TaskCenter.parallelLimit = LauncherSettings.normalizeParallelTasks(previous)
                noticeIsError = true
                notice = strings.failureLine(strings[UiText.SETTINGS_FAIL_PARALLEL], (it.message ?: it.javaClass.simpleName))
            }
        }
    }

    /**
     * 立刻把「收进通知区」写进设置，并让宿主装上或卸掉托盘图标。
     *
     * 与动效、界面模式同一套。这里比别处多一层含义：它不只是记一个偏好，还决定了
     * 「点右上角的 × 之后进程还在不在」。所以写盘失败一定要把开关退回原样 ——
     * 界面上写着「已关」而实际还留着一个托盘图标，用户下次关窗口又会被收起来，
     * 那正是这个开关要消灭的困惑。
     */
    fun persistTray(picked: Boolean, previous: Boolean) {
        trayText = picked
        onTrayEnabledChange(picked)
        val parsedMemory = memoryText.trim().toIntOrNull() ?: Instance.DEFAULT_MEMORY_MB
        scope.launch {
            runCatching {
                repository.edit { current ->
                    current.copy(
                        offlineUsername = normalizeOfflineUsername(username),
                        defaultGameRoot = gameRoot.trim(),
                        defaultMemoryMb = Instance.clampMemoryMb(parsedMemory),
                        activeAccountUuid = activeAccountUuid,
                        microsoftClientId = microsoftClientId,
                        theme = theme.id,
                        uiMode = uiModeText,
                        launcherLanguage = languageText,
                        trayEnabled = picked,
                        downloadSource = downloadSource,
                        autoBackupEnabled = autoBackupEnabled,
                        autoBackupHours = backupPolicyNow().intervalHours,
                        autoBackupKeep = backupPolicyNow().keep,
                        curseForgeApiKey = curseForgeKey,
                        serverBase = serverBase,
                        defaultIsolation = defaultIsolation,
                        gameLanguage = gameLanguage,
                    )
                }
            }.onSuccess { stored ->
                base = stored
                savedAt = stored.updatedAt
                noticeIsError = false
                notice = if (picked) {
                    strings[UiText.SETTINGS_TRAY_ON_NOTICE]
                } else {
                    strings[UiText.SETTINGS_TRAY_OFF_NOTICE]
                }
            }.onFailure {
                trayText = previous
                onTrayEnabledChange(previous)
                noticeIsError = true
                notice = strings.failureLine(strings[UiText.SETTINGS_FAIL_TRAY], (it.message ?: it.javaClass.simpleName))
            }
        }
    }

    fun resetDefaults() {
        username = LauncherSettings.DEFAULT_OFFLINE_USERNAME
        gameRoot = ""
        memoryAuto = true
        memoryText = autoMemoryMb.toString()
        defaultIsolation = true
        gameLanguage = ""
        activeAccountUuid = ""
        // Client ID 刻意不跟着填回默认值：默认值是空串，而用户是从 Azure 门户抄来的，
        // 手边没有备份就找不回来了（那个 ID 在门户里还能看到，但他得再走一遍）。
        // 「填回默认值」的语义是「把可重建的设置恢复」，这一项不属于。
        autoBackupEnabled = AutoBackupPolicy.DEFAULT.enabled
        autoBackupHours = AutoBackupPolicy.DEFAULT.intervalHours.toString()
        autoBackupKeep = AutoBackupPolicy.DEFAULT.keep.toString()
        noticeIsError = false
        notice = strings[UiText.SETTINGS_RESET_FILLED]
    }

    /**
     * 把设置导到用户挑的位置。
     *
     * 导的是**盘上那份**，不是这一页输入框里的草稿：用户可能刚改了几格还没点保存，
     * 导出一份「半改不改」的设置去另一台机器，比导出旧版更容易让人困惑。
     * 想让草稿生效就先点保存，这条写在按钮旁边那行说明里。
     */
    fun exportSettings() {
        val chosen = pickSaveFile(
            pickers = backend.filePickers,
            title = strings[UiText.SETTINGS_EXPORT_TITLE],
            suggestedName = "platypus-settings.json",
            extension = "json",
            startDir = desktopStartDir(),
            strings = strings,
        ) { notice = it; noticeIsError = true } ?: return
        // 用户可以在对话框里把后缀改掉，这里按他的选择补齐 —— 与导出整合包同一套处理。
        val suffix = ".json"
        val target = if (chosen.text.endsWith(suffix, ignoreCase = true)) chosen else parsePath(chosen.text + suffix)
        transferBusy = true
        scope.launch {
            val snapshot = withContext(Dispatchers.IO) {
                runCatching { repository.load() }.getOrElse { base }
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

    /**
     * 从用户挑的那份文件导入设置。
     *
     * 导入完直接落盘、并且把界面立刻改成新值 —— 不要求再点一次「保存」。
     * 理由：用户刚说完「把设置搬过来」，最自然的期待就是搬完立刻生效；
     * 要是还留一步，他很可能切去别的页、再回来发现没变，以为导入失败了。
     *
     * 文件里没写的字段保持原样（见 [SettingsTransfer.import] 的 base 语义），
     * 所以「只导一项」的文件不会把别的设置冲回出厂值。
     */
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
                runCatching { repository.load() }.getOrElse { base }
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
                        runCatching { repository.save(result.settings) }
                    }
                    transferBusy = false
                    saved.onSuccess { stored ->
                        fillInputs(stored)
                        base = stored
                        savedAt = stored.updatedAt
                        // 进程级那份也要跟着变：否则回列表页点启动，用的还是老默认。
                        InstanceLayouts.defaultIsolated = stored.defaultIsolation
                        // 配色 / 界面模式 / 语言 / 托盘由上层持有，这里只喊一声让它重画。
                        // 判一下「真的变了」再喊：这四项的持有方都会去动宿主（换皮、装托盘图标），
                        // 没变也喊一遍等于每次导入都白折腾一次。
                        if (stored.theme != theme.id) onThemeChange(launcherThemeOf(stored.theme))
                        val mode = UiMode.of(stored.uiMode)
                        if (mode != uiMode) onUiModeChange(mode)
                        val language = launcherLanguageOf(stored.launcherLanguage)
                        if (language != launcherLanguage) onLauncherLanguageChange(language)
                        if (stored.trayEnabled != trayEnabled) onTrayEnabledChange(stored.trayEnabled)
                        noticeIsError = false
                        notice = settingsImportText(result, strings)
                    }.onFailure {
                        // 解析成功、写盘失败：要把这件事和「文件不对」分开说，
                        // 否则用户会拿着一个其实没问题的文件反复重导。
                        noticeIsError = true
                        notice = strings.importSaveFailed(it.message ?: it.javaClass.simpleName)
                    }
                }
            }
        }
    }

    /**
     * 立刻把下载源偏好写进设置，并就地更新进程级的那份。
     *
     * 与配色一样不跟底部「保存」按钮走：用户改完就想马上重试一次下载，
     * 如果那时还没落盘、也没同步到 [DownloadPreference]，点了下载还是老顺序。
     */
    /**
     * 存 CurseForge 的 API Key。与下载源一样是「点完立刻落盘」，不走底部保存按钮 ——
     * 下载页本来就没有那个按钮（底部保存被 SETTINGS_TAB_DOWNLOAD 排除了）。
     */
    fun saveCurseKey(raw: String) {
        val cleaned = raw.trim().trim('"').trim()
        curseForgeKey = cleaned
        val parsedMemory = memoryText.trim().toIntOrNull() ?: Instance.DEFAULT_MEMORY_MB
        scope.launch {
            runCatching {
                repository.edit(
                    keepUserFilled = !canClearCredentials(microsoftClientId, serverBase, cleaned),
                ) { current ->
                    current.copy(
                        offlineUsername = normalizeOfflineUsername(username),
                        defaultGameRoot = gameRoot.trim(),
                        defaultMemoryMb = Instance.clampMemoryMb(parsedMemory),
                        activeAccountUuid = activeAccountUuid,
                        microsoftClientId = microsoftClientId,
                        theme = theme.id,
                        downloadSource = downloadSource,
                        autoBackupEnabled = autoBackupEnabled,
                        autoBackupHours = backupPolicyNow().intervalHours,
                        autoBackupKeep = backupPolicyNow().keep,
                        curseForgeApiKey = cleaned,
                        serverBase = serverBase,
                        defaultIsolation = defaultIsolation,
                        gameLanguage = gameLanguage,
                        trayEnabled = trayText,
                uiScalePercent = scaleText,
                    )
                }
            }.onSuccess {
                savedAt = it.updatedAt
                noticeIsError = false
                notice = if (cleaned.isBlank()) {
                    strings[UiText.SETTINGS_CURSE_CLEARED]
                } else {
                    strings.curseKeySaved(cleaned.take(4))
                }
            }.onFailure {
                noticeIsError = true
                notice = strings.failureLine(strings[UiText.SETTINGS_SAVE_FAILED], (it.message ?: it::class.simpleName ?: it::class.toString()))
            }
        }
    }

    /**
     * 存空壳包的镜像根。跟下载源、CurseForge Key 一样是「点完立刻落盘」，不走底部保存按钮。
     *
     * 存完还要就地更新 [Endpoints.serverBase]：进程里所有地址都从它拼，等到下次开程序
     * 才生效的话，用户点完「保存」回去点下载还是空壳状态，会当成没存上。
     */
    fun saveServerBase(raw: String) {
        val cleaned = Endpoints.normalizeBase(raw)
        if (raw.isNotBlank() && cleaned.isEmpty()) {
            noticeIsError = true
            notice = strings[UiText.SETTINGS_SERVER_BAD]
            return
        }
        serverBase = cleaned
        Endpoints.setServerBase(cleaned)
        val parsedMemory = memoryText.trim().toIntOrNull() ?: Instance.DEFAULT_MEMORY_MB
        scope.launch {
            runCatching {
                repository.edit(
                    keepUserFilled = !canClearCredentials(microsoftClientId, cleaned, curseForgeKey),
                ) { current ->
                    current.copy(
                        offlineUsername = normalizeOfflineUsername(username),
                        defaultGameRoot = gameRoot.trim(),
                        defaultMemoryMb = Instance.clampMemoryMb(parsedMemory),
                        activeAccountUuid = activeAccountUuid,
                        microsoftClientId = microsoftClientId,
                        theme = theme.id,
                        downloadSource = downloadSource,
                        serverBase = cleaned,
                        autoBackupEnabled = autoBackupEnabled,
                        autoBackupHours = backupPolicyNow().intervalHours,
                        autoBackupKeep = backupPolicyNow().keep,
                        curseForgeApiKey = curseForgeKey,
                        defaultIsolation = defaultIsolation,
                        gameLanguage = gameLanguage,
                        trayEnabled = trayText,
                uiScalePercent = scaleText,
                    )
                }
            }.onSuccess {
                savedAt = it.updatedAt
                noticeIsError = false
                notice = if (cleaned.isEmpty()) {
                    strings[UiText.SETTINGS_SERVER_CLEARED]
                } else {
                    strings.serverBaseSaved(cleaned)
                }
            }.onFailure {
                noticeIsError = true
                notice = strings.failureLine(strings[UiText.SETTINGS_FAIL_SERVER], (it.message ?: it::class.simpleName ?: it::class.toString()))
            }
        }
    }

    fun pickDownloadSource(picked: DownloadSource) {
        downloadSource = picked.id
        DownloadPreference.source = picked
        val parsedMemory = memoryText.trim().toIntOrNull() ?: Instance.DEFAULT_MEMORY_MB
        scope.launch {
            runCatching {
                repository.edit { current ->
                    current.copy(
                        offlineUsername = normalizeOfflineUsername(username),
                        defaultGameRoot = gameRoot.trim(),
                        defaultMemoryMb = Instance.clampMemoryMb(parsedMemory),
                        activeAccountUuid = activeAccountUuid,
                        microsoftClientId = microsoftClientId,
                        theme = theme.id,
                        downloadSource = picked.id,
                        autoBackupEnabled = autoBackupEnabled,
                        autoBackupHours = backupPolicyNow().intervalHours,
                        autoBackupKeep = backupPolicyNow().keep,
                        curseForgeApiKey = curseForgeKey,
                        serverBase = serverBase,
                        defaultIsolation = defaultIsolation,
                        gameLanguage = gameLanguage,
                        trayEnabled = trayText,
                uiScalePercent = scaleText,
                    )
                }
            }.onSuccess {
                savedAt = it.updatedAt
                noticeIsError = false
                // 成功不在这里说话：选中的那一行自己会打勾。
            }.onFailure {
                noticeIsError = true
                notice = strings.failureLine(strings[UiText.SETTINGS_FAIL_SOURCE], (it.message ?: it.javaClass.simpleName))
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Text(strings[UiText.SETTINGS_TITLE], style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(
            strings[UiText.SETTINGS_INTRO],
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        when (subTab) {
            // Java 页不读写设置文件，所以下面那排「保存 / 填回默认值」对它不显示。
            // 账号页自己落盘（点「用这个」立刻生效），不走下面那排保存。
            SETTINGS_TAB_ACCOUNT -> AccountTab(
                backend = backend,
                activeUuid = activeAccountUuid,
                clientId = microsoftClientId,
                // 离线身份的名字取这一页手上那份（用户可能刚在「启动」二级项里改过，
                // 还没点保存 —— 那一格与真正落盘的值在保存前必然不同，这里只是说明文字）。
                offlineName = username,
                onUseAccount = { useAccount(it) },
                onUseOffline = { useAccount("") },
                onSaveClientId = { saveClientId(it) },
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
                onPickConnections = { picked -> persistConnections(picked, base.downloadConnections) },
                parallelTasks = parallelTasks,
                onPickParallelTasks = { picked -> persistParallelTasks(picked, base.parallelTasks) },
            )
            SETTINGS_TAB_SAVES -> SavesTab(
                enabled = autoBackupEnabled,
                onEnabledChange = { autoBackupEnabled = it },
                hoursText = autoBackupHours,
                onHoursChange = { autoBackupHours = it },
                keepText = autoBackupKeep,
                onKeepChange = { autoBackupKeep = it },
            )
            SETTINGS_TAB_UI -> InterfaceTab(
                theme = theme,
                onPick = { picked ->
                    onThemeChange(picked)
                    persistTheme(picked)
                },
                uiMode = UiMode.of(uiModeText),
                // 换模式不跟「保存」按钮走：与换配色一样是即时反馈的事。
                onPickUiMode = { picked -> persistUiMode(picked, UiMode.of(base.uiMode)) },

                // 语言那格同样即时生效：用的是上层传下来的那份（正在生效的），
                // 而不是本页语言状态换算出来的 —— 两者正常一致，选中的打勾才对得上画面。
                launcherLanguage = launcherLanguage,
                languageSetting = languageText,
                onPickLanguage = { picked -> persistLanguage(picked) },

                trayEnabled = trayText,
                uiScalePercent = scaleText,
                onPickUiScale = { picked -> persistUiScale(picked, base.uiScalePercent) },
                onPickTrayEnabled = { picked -> persistTray(picked, base.trayEnabled) },
            )
            SETTINGS_TAB_OTHER -> OtherTab(
                loadedFrom = loadedFrom,
                savedAt = savedAt,
                loaded = loaded,
                portableDataDir = backend.portableDataDir,
                launcherDir = backend.launcherDir,
                onResetDefaults = { resetDefaults() },
                transferBusy = transferBusy,
                onExport = { exportSettings() },
                onImport = { importSettings() },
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
                    onMemoryAutoChange = { memoryAuto = it },
                    defaultIsolation = defaultIsolation,
                    onDefaultIsolationChange = { defaultIsolation = it },
                    gameLanguage = gameLanguage,
                    onGameLanguageChange = { gameLanguage = it },
                    loaded = loaded,
                )
                // Java 运行时就跟着启动项放：“这个版本要用哪个 Java”与
                // “本机装了哪些 Java”是同一件事，拆到两个二级项里反而要来回切。
                JavaTab(backend, gameRoot, refreshTick)
            }
        }

        // 「界面」只改配色，点一下就已经落盘了，底部那排「保存 / 填回默认值」
        // 对它没有意义 —— 留着反而让人以为不点保存不生效。
        if (subTab != SETTINGS_TAB_ACCOUNT && subTab != SETTINGS_TAB_UI &&
            subTab != SETTINGS_TAB_DOWNLOAD
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                Button(onClick = { save() }, enabled = loaded) { Text(strings[UiText.SETTINGS_SAVE]) }
                OutlinedButton(onClick = { resetDefaults() }, enabled = loaded) { Text(strings[UiText.SETTINGS_RESET]) }
            }
        }

        NoticeFade(notice) { shown ->
            Text(
                shown,
                style = MaterialTheme.typography.bodySmall,
                color = if (noticeIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/**
 * 「启动」：进游戏前要定下来的那几件事 —— 目录、内存、Java。
 *
 * 离线用户名那张卡删掉了（2026-11-15）：名字是**每一次启动**才确定的东西，
 * 跟「这一局用谁的身份」是同一件事，所以挪到启动页左栏那三格底下填。
 * 留在设置页只会让人以为得先去注册一个名字才能玩。
 *
 * 内存这一块是一条滑条、一排常用档位，外加一个「自动」开关（2026-11-16 两次改动叠出来的）。
 *
 * 先是把假的「自动分配」删了：那个开关在 core 里没有任何读取方，勾上也不会改变 -Xmx，
 * 留着只会让人以为它在起作用。后来发现「自动」这个需求本身是真的 —— 启动器发给别人用，
 * 写死 2048 MB 在 8 GB 机器上会爆、在 64 GB 机器上浪费 —— 于是换成一个**真算**的自动：
 * 取物理内存的四成，见 [io.github.huang404yan.platypus.core.engine.instance.MemoryDefaults]。
 * 差别在于这个自动值真的会写进 defaultMemoryMb 并在启动时落到实例上，而不是一个死开关。
 *
 * 「内存优化」那个勾选框删了（同一天）：它在 core 里同样没有任何读取方，勾上不会往
 * JVM 参数里加哪怕一条 —— 一个勾了没反应的勾比没有更糟。真要做优化参数，得先让启动链
 * 认它，再回来加界面。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LaunchTab(
    backend: LauncherBackend?,
    /** 这一页的临时提示：把文字与「是不是错误」一起写回上层那行 notice。 */
    onNotice: (text: String, isError: Boolean) -> Unit,
    gameRoot: String,
    onGameRootChange: (String) -> Unit,
    memoryText: String,
    onMemoryChange: (String) -> Unit,
    memoryAuto: Boolean,
    autoMemoryMb: Int,
    onMemoryAutoChange: (Boolean) -> Unit,
    defaultIsolation: Boolean,
    onDefaultIsolationChange: (Boolean) -> Unit,
    gameLanguage: String,
    onGameLanguageChange: (String) -> Unit,
    loaded: Boolean,
) {
    val strings = LocalUiStrings.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.MD)) {
        SettingCard(
            strings[UiText.SETTINGS_LAUNCH_ROOT_TITLE],
            strings[UiText.SETTINGS_LAUNCH_ROOT_HINT],
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                OutlinedTextField(
                    value = gameRoot,
                    onValueChange = onGameRootChange,
                    modifier = Modifier.weight(1f),
                    label = { Text(strings[UiText.SETTINGS_LAUNCH_ROOT_LABEL]) },
                    singleLine = true,
                    enabled = loaded,
                    placeholder = { Text(strings[UiText.SETTINGS_LAUNCH_ROOT_PLACEHOLDER]) },
                )
                OutlinedButton(
                    onClick = {
                        pickDirectory(backend?.filePickers, strings[UiText.SETTINGS_LAUNCH_ROOT_PICK_TITLE], gameRoot, onFailure = { onNotice(it, true) })
                            ?.let { onGameRootChange(it.text) }
                    },
                    enabled = loaded,
                ) { Text(strings[UiText.SETTINGS_LAUNCH_PICK]) }
            }
        }

        // 换盘单独一张卡：它不是「改个默认值」，而是一次几十 G 的文件搬运，
        // 放在同一个卡里会让人以为填完路径再点保存就搬完了。
        GameRootRelocationCard(
            backend = backend,
            currentRoot = gameRoot,
            onRelocated = { newRoot ->
                // 搬迁自己已经把设置写过了（见 rewriteAfterRelocation），这里只更新界面上的那一格。
                onGameRootChange(newRoot)
            },
            onNotice = onNotice,
            enabled = loaded,
        )

        SettingCard(
            strings[UiText.SETTINGS_LAUNCH_MEMORY_TITLE],
            strings[UiText.SETTINGS_LAUNCH_MEMORY_HINT],
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(strings[UiText.SETTINGS_LAUNCH_MEMORY_AUTO], style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (SystemMemory.totalMb > 0) {
                            strings.memoryAutoLine(
                                SystemMemory.totalMb / 1024,
                                autoMemoryMb,
                                memoryPresetLabel(autoMemoryMb),
                                MemoryDefaults.AUTO_PERCENT,
                            )
                        } else {
                            strings.memoryNoTotalLine(autoMemoryMb)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = memoryAuto, onCheckedChange = onMemoryAutoChange, enabled = loaded)
            }
            MemorySlider(
                valueMb = memoryText.trim().toIntOrNull() ?: autoMemoryMb,
                onChange = { onMemoryChange(it.toString()) },
                // 自动模式下这条滑条只是把算出来的数画出来，不让拖 —— 拖了就该切成手动，
                // 而「拖一下就悄悄改掉另一个开关」比灰着更难理解。
                enabled = loaded && !memoryAuto,
                showPresets = !memoryAuto,
            )
            Text(
                if (memoryAuto) {
                    strings[UiText.SETTINGS_LAUNCH_MEMORY_AUTO_HINT]
                } else {
                    strings.memoryManualHint(Instance.MIN_MEMORY_MB, Instance.MAX_MEMORY_MB)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SettingCard(
            strings[UiText.SETTINGS_LAUNCH_ISOLATION_TITLE],
            strings[UiText.SETTINGS_LAUNCH_ISOLATION_HINT],
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(strings[UiText.SETTINGS_LAUNCH_ISOLATION_ON], style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (defaultIsolation) {
                            strings[UiText.SETTINGS_LAUNCH_ISOLATION_ON_NOTE]
                        } else {
                            strings[UiText.SETTINGS_LAUNCH_ISOLATION_OFF_NOTE]
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = defaultIsolation,
                    onCheckedChange = onDefaultIsolationChange,
                    enabled = loaded,
                )
            }
        }

        SettingCard(
            strings[UiText.SETTINGS_LAUNCH_LANGUAGE_TITLE],
            strings[UiText.SETTINGS_LAUNCH_LANGUAGE_HINT],
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(
                    // 启动器自己只有中文界面，没有「跟随启动器语言」这回事 —— 这一格能跟随的
                    // 只有操作系统的语言，所以文案得说清楚，否则用户会以为跟着界面走。
                    if (gameLanguage.isBlank()) {
                        strings.gameLanguageFollowLine(
                            GameLanguage.systemDefault(),
                            GameLanguage.labelOf(GameLanguage.systemDefault()),
                        )
                    } else {
                        strings.gameLanguageFixedLine(gameLanguage, GameLanguage.labelOf(gameLanguage))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    verticalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    val options = listOf(GameLanguage.Choice("", strings[UiText.SETTINGS_LAUNCH_LANGUAGE_FOLLOW])) + GameLanguage.CHOICES
                    options.forEach { choice ->
                        val picked = choice.id == gameLanguage
                        if (picked) {
                            Button(onClick = { onGameLanguageChange(choice.id) }, enabled = loaded) {
                                Text(choice.label)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onGameLanguageChange(choice.id) },
                                enabled = loaded,
                            ) { Text(choice.label) }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 「下载」：同一个文件先走哪条路。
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
                if (!serviceReady) {
                    Text(
                        strings[UiText.SETTINGS_DL_SERVER_MISSING],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        SettingCard(
            strings[UiText.SETTINGS_DL_SOURCE_TITLE],
            strings[UiText.SETTINGS_DL_SOURCE_HINT],
        ) {
            DownloadSource.entries.forEach { option ->
                DownloadSourceRow(
                    option = option,
                    selected = option == current,
                    onSelect = { onPick(option) },
                )
            }
        }
        SettingCard(
            strings[UiText.SETTINGS_DL_PROBE_TITLE],
            strings[UiText.SETTINGS_DL_PROBE_HINT],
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
        SettingCard(
            strings[UiText.SETTINGS_DL_CONN_TITLE],
            strings.connectionsHint(DownloadPreference.MAX_CONNECTIONS),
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
        SettingCard(
            strings[UiText.SETTINGS_DL_PAR_TITLE],
            strings.parallelHint(LauncherSettings.DEFAULT_PARALLEL_TASKS),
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
        SettingCard(
            strings[UiText.SETTINGS_DL_MIRROR_TITLE],
            strings[UiText.SETTINGS_DL_MIRROR_HINT],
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
        SettingCard(
            strings[UiText.SETTINGS_DL_CURSE_TITLE],
            strings[UiText.SETTINGS_DL_CURSE_HINT],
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
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                option.noteOf(strings),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (selected) {
            Text(
                "✓",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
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
 * 与「下载」「界面」不同，这一页的三个值要在底部点「保存」才生效 ——
 * 间隔和份数是输入框，边敲边存会把「2」当成最终值写下去（用户想敲的是 24）。
 */
@Composable
private fun SavesTab(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    hoursText: String,
    onHoursChange: (String) -> Unit,
    keepText: String,
    onKeepChange: (String) -> Unit,
) {
    val strings = LocalUiStrings.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.MD)) {
        SettingCard(
            strings[UiText.SETTINGS_SAVES_TITLE],
            strings[UiText.SETTINGS_SAVES_HINT],
        ) {
            Row(
                Modifier.fillMaxWidth().clickable { onEnabledChange(!enabled) }.padding(vertical = Space.XS),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                Checkbox(checked = enabled, onCheckedChange = onEnabledChange)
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
                    enabled = enabled,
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
                    enabled = enabled,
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
        SettingCard(strings[UiText.SETTINGS_SAVES_WHEN_TITLE], strings[UiText.SETTINGS_SAVES_WHEN_HINT]) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                InfoLine(strings[UiText.SETTINGS_SAVES_WHEN_TIME], strings[UiText.SETTINGS_SAVES_WHEN_TIME_NOTE])
                InfoLine(strings[UiText.SETTINGS_SAVES_WHEN_RULE], strings[UiText.SETTINGS_SAVES_WHEN_RULE_NOTE])
                InfoLine(strings[UiText.SETTINGS_SAVES_WHEN_SKIP], strings[UiText.SETTINGS_SAVES_WHEN_SKIP_NOTE])
                InfoLine(strings[UiText.SETTINGS_SAVES_WHEN_FAIL], strings[UiText.SETTINGS_SAVES_WHEN_FAIL_NOTE])
                InfoLine(strings[UiText.SETTINGS_SAVES_WHEN_RESTORE], strings[UiText.SETTINGS_SAVES_WHEN_RESTORE_NOTE])
            }
        }
        SettingCard(strings[UiText.SETTINGS_SAVES_TODO_TITLE], strings[UiText.SETTINGS_SAVES_TODO_HINT]) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                InfoLine(strings[UiText.SETTINGS_SAVES_TODO_TIMER], strings[UiText.SETTINGS_SAVES_TODO_TIMER_NOTE])
                InfoLine(strings[UiText.SETTINGS_SAVES_TODO_CLOUD], strings[UiText.SETTINGS_SAVES_TODO_CLOUD_NOTE])
                InfoLine(strings[UiText.SETTINGS_SAVES_TODO_WHOLE], strings[UiText.SETTINGS_SAVES_TODO_WHOLE_NOTE])
            }
        }
    }
}

/** 「界面」：选配色。
 *
 * 四套可选，外加一个「跟随系统」。这不是设置项没做完 —— 配色多到能调的时候，
 * 用户会先花十分钟纠结，然后所有页面的验收都要乘以主题数量。深浅各两套够让
 * 白天用的人挑一个亮的、晚上用的人挑一个不刺眼的，想要自动化就交给「跟随系统」。
 *
 * 点一下立刻生效并落盘，不跟底部「保存」按钮走：换配色是即时反馈的事，
 * 点完还要再点一次保存，中间那一眼看到的新颜色就像没生效。
 */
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
    /** 正在生效的界面缩放百分比：滑条停在哪看它。 */
    uiScalePercent: Int,
    onPickUiScale: (Int) -> Unit,
    onPickTrayEnabled: (Boolean) -> Unit,
) {
    val strings = LocalUiStrings.current
    // 系统当前深浅色：只用来给「跟随系统」那一行显示它现在落在哪一套。
    val systemDark = isSystemInDarkTheme()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.MD)) {
        SettingCard(
            strings[UiText.SETTINGS_UI_THEME_TITLE],
            strings[UiText.SETTINGS_UI_THEME_HINT],
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                LauncherTheme.entries.forEach { option ->
                    ThemeRow(
                        option = option,
                        // 「跟随系统」要显示它现在实际落在哪一套，否则用户看不出自己看到的是哪个。
                        effective = option.resolve(systemDark),
                        selected = option == theme,
                        onClick = { onPick(option) },
                    )
                }
                // 标题栏在窗口那一层画，不归 Compose 管，所以单独说明它会跟着走：
                // 用户切到深色后发现顶部也变深，才知道这是设计好的，而不是碰巧。
                // 用 tertiary 色让它和普通说明文字区分开，不至于被当成又一段描述扫过去。
                Text(
                    strings[UiText.SETTINGS_UI_THEME_TITLEBAR],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
        SettingCard(
            strings[UiText.SETTINGS_UI_MODE_TITLE],
            strings[UiText.SETTINGS_UI_MODE_HINT],
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                UiMode.entries.forEach { option ->
                    UiModeRow(
                        option = option,
                        selected = option == uiMode,
                        onClick = { onPickUiMode(option) },
                    )
                }
            }
        }
        // 这一张卡自己也得跟着语言变：只读英文的人在满页中文里得先找得到它，
        // 才谈得上把界面切过去。所以卡名与说明取自同一份文案表（见 UiText.LANGUAGE_TITLE）。
        val effective = LocalUiStrings.current
        val system = LauncherLanguage.systemDefault()
        SettingCard(effective[UiText.LANGUAGE_TITLE], effective[UiText.LANGUAGE_NOTE]) {
            // 每一项都画成「语言自己的写法 + 它对应的 id」：只能读英文的人在
            // 一列汉字里找不到自己那一项，所以 "English" 永远写成 English。
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                LanguageRow(
                    title = effective[UiText.LANGUAGE_FOLLOW_SYSTEM],
                    // 「跟随系统」那一格要显示它现在实际落在哪种语言上，否则用户看不出
                    // 自己眼前这段英文是选的还是跟着系统来的。这里只写语言名本身，
                    // 不写「现在：」—— 那三个字也得翻译，而语言名已经说明白了。
                    note = system.label,
                    selected = languageSetting.isBlank(),
                    onClick = { onPickLanguage(null) },
                )
                LauncherLanguage.entries.forEach { option ->
                    LanguageRow(
                        title = option.label,
                        // 小字写的是存进设置的那个值：用户手改文件时能对上号。
                        note = option.id,
                        selected = languageSetting.isNotBlank() && option == launcherLanguage,
                        onClick = { onPickLanguage(option) },
                    )
                }
            }
        }
        // 界面缩放：整棵树按同一个比例缩，不是只放大字号。
        //
        // 为什么不提供「跟随系统」：系统 DPI 本来就一直在起作用，这一格是叠在它
        // 上面的额外倍数，100% 就等于完全听系统的 —— 再给一格「跟随系统」等于把
        // 「100%」换个说法，反而让人以为选 100% 会关掉系统缩放。
        SettingCard(
            strings[UiText.SETTINGS_UI_SCALE_TITLE],
            strings[UiText.SETTINGS_UI_SCALE_HINT],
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
                // 滑条按「档位下标」走而不是按百分比：STOPS 是等距的，下标与百分比
                // 一一对应，用下标能保证拖出来的值一定落在刻度上，不会出现 123%。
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
        // 动效那格勾选框 2026-11-22 删掉了（用户口径 m07326：开着和关着几乎没差别，
        // 「减少一些动画选项」）。现在动效只由上面那格界面模式决定：简洁档不留过渡、
        // 完整档留。留一段只读的说明，是为了让找这个开关的人知道它去哪了。
        SettingCard(
            strings[UiText.SETTINGS_UI_MOTION_TITLE],
            strings[UiText.SETTINGS_UI_MOTION_HINT],
        ) {
            Text(
                if (uiMode == UiMode.SIMPLE) {
                    strings[UiText.SETTINGS_UI_MOTION_SIMPLE]
                } else {
                    strings[UiText.SETTINGS_UI_MOTION_FULL]
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SettingCard(
            strings[UiText.SETTINGS_UI_TRAY_TITLE],
            strings[UiText.SETTINGS_UI_TRAY_HINT],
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
        SettingCard(
            strings[UiText.SETTINGS_UI_KEYS_TITLE],
            strings[UiText.SETTINGS_UI_KEYS_HINT],
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                // 这张表要按当前界面语言生成，所以取的是函数结果而不是一个常量。
                shortcutHints(LocalUiStrings.current).forEach { hint -> InfoLine(hint.combo, hint.what) }
            }
        }
        SettingCard(strings[UiText.SETTINGS_UI_TODO_TITLE], strings[UiText.SETTINGS_UI_TODO_HINT]) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                InfoLine(strings[UiText.SETTINGS_UI_TODO_FONT], strings[UiText.SETTINGS_UI_TODO_FONT_NOTE])
                InfoLine(strings[UiText.SETTINGS_UI_TODO_NAV], strings[UiText.SETTINGS_UI_TODO_NAV_NOTE])
                InfoLine(strings[UiText.SETTINGS_UI_TODO_I18N], strings[UiText.SETTINGS_UI_TODO_I18N_NOTE])
            }
        }
    }
}

/**
 * 一行语言选项。
 *
 * 与 [UiModeRow] 同一个造型（整行可点、选中打勾），左边不放示意图 ——
 * 语言之间的差别不在画面上，给个色块或小条只会占地方。
 * 名字用这种语言自己的写法（"English" 就写 English），小字写存进设置的那个值，
 * 用户想去文件里手改时能对上号。
 */
@Composable
private fun LanguageRow(title: String, note: String, selected: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(Space.MD),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
                Text(
                    note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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
 * 一行界面模式选项。
 *
 * 与 [ThemeRow] 同一个造型（整行可点、选中打勾），但左边不放色块 ——
 * 两档的差别不是颜色，给了色块反而像在说「简洁模式是另一套皮肤」。
 * 改成两块「次要项显示 / 收起」的小示意：上面一行实心、下面一行只有轮廓，
 * 一眼能看出「收起」指的是列表长度而不是功能多少。
 */
@Composable
private fun UiModeRow(option: UiMode, selected: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(Space.MD),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
        ) {
            Column(Modifier.width(52.dp), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                val shown = if (option == UiMode.FULL) 4 else 2
                repeat(4) { index ->
                    val on = index < shown
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .background(
                                if (on) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                                },
                                RoundedCornerShape(4.dp),
                            ),
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                Text(
                    LocalUiStrings.current.modeName(option),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
                Text(
                    uiModeNoteOf(option, LocalUiStrings.current),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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

/** 每档模式底下那行小字。设置页与首次选择卡共用一份，免得两处写得不一样。 */
internal fun uiModeNoteOf(option: UiMode, strings: UiStrings = UiStringsZhCn): String = when (option) {
    UiMode.FULL -> strings[UiText.SETTINGS_UI_MODE_FULL_NOTE]
    UiMode.SIMPLE -> strings[UiText.SETTINGS_UI_MODE_SIMPLE_NOTE]
}

/**
 * 一行配色选项：左边一块双色小样，中间名字与说明，右边选中标记。
 *
 * 小样用两格而不是一整块色：用户要判断的是「底是深的还是浅的、强调色跳不跳」，
 * 两个方块并排放比一整块纯色更有信息量。
 */
@Composable
private fun ThemeRow(option: LauncherTheme, effective: LauncherTheme, selected: Boolean, onClick: () -> Unit) {
    val strings = LocalUiStrings.current
    val palette = paletteOf(effective)
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(Space.MD),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
        ) {
            Row(Modifier.width(52.dp).height(30.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight().background(Color(palette.background)))
                Box(Modifier.weight(1f).fillMaxHeight().background(Color(palette.primary)))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                Text(
                    option.labelOf(strings),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
                Text(
                    themeNoteOf(option, effective, strings),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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
 * 每个选项底下那行小字。
 *
 * 文案本身在 core 的 [LauncherTheme.noteOf]：安卓设置页有一张同样的配色卡，
 * 两边各写一遍时早就漂了（桌面多一句「夜里不刺眼」）。
 */
private fun themeNoteOf(option: LauncherTheme, effective: LauncherTheme, strings: UiStrings): String =
    option.noteOf(effective, strings)

/** 「其他」：文件在哪、上次什么时候存的、怎么恢复默认。 */
@Composable
private fun OtherTab(
    loadedFrom: String,
    savedAt: Long,
    loaded: Boolean,
    portableDataDir: FsPath?,
    launcherDir: FsPath?,
    onResetDefaults: () -> Unit,
    transferBusy: Boolean,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    val strings = LocalUiStrings.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.MD)) {
        PortableCard(portableDataDir = portableDataDir, launcherDir = launcherDir)
        SettingCard(strings[UiText.SETTINGS_OTHER_FILE_TITLE], strings[UiText.SETTINGS_OTHER_FILE_HINT]) {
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
        SettingCard(
            strings[UiText.SETTINGS_OTHER_MOVE_TITLE],
            strings[UiText.SETTINGS_OTHER_MOVE_HINT],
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
        SettingCard(strings[UiText.SETTINGS_OTHER_RESET_TITLE], strings[UiText.SETTINGS_OTHER_RESET_HINT]) {
            OutlinedButton(onClick = onResetDefaults, enabled = loaded) { Text(strings[UiText.SETTINGS_RESET]) }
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
private fun PortableCard(portableDataDir: FsPath?, launcherDir: FsPath?) {
    val strings = LocalUiStrings.current
    if (portableDataDir != null) {
        SettingCard(
            strings[UiText.SETTINGS_PORTABLE_TITLE],
            strings[UiText.SETTINGS_PORTABLE_ON_HINT],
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
internal fun SettingCard(title: String, hint: String, content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(Space.LG), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            content()
        }
    }
}
