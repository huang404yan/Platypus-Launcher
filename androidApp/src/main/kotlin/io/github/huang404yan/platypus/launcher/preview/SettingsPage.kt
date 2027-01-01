package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.download.DownloadPreference
import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.GameRootCopier
import io.github.huang404yan.platypus.core.engine.instance.GameDirs
import io.github.huang404yan.platypus.core.engine.instance.GameRoots
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.instance.MemoryDefaults
import io.github.huang404yan.platypus.core.engine.launch.GameLanguage
import io.github.huang404yan.platypus.core.engine.settings.SettingsRepository
import io.github.huang404yan.platypus.core.engine.theme.LauncherTheme
import io.github.huang404yan.platypus.core.engine.theme.paletteOf
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import io.github.huang404yan.platypus.core.engine.settings.UiFont
import io.github.huang404yan.platypus.core.engine.settings.normalizeOfflineUsername
import io.github.huang404yan.platypus.core.engine.settings.usernameProblem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import io.github.huang404yan.platypus.core.engine.settings.defaultSettingsFileOf
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.contract.fs.name

/**
 * 设置页（手机）。
 *
 * 与桌面 SettingsPage 读写同一个 [SettingsRepository]（由 [AndroidServices.settings] 现取）：游戏目录下的
 * `platypus/settings.json`，所以同一个目录在手机与桌面之间来回拷也能读。
 *
 * 只放几件真正影响「关掉再开还能用」的事：离线用户名、默认游戏目录、默认内存、
 * 新建实例默认隔离、游戏语言。
 * 实例自己的内存与隔离仍然存在 instances.json 里，这里只决定「第一次建实例按什么来」。
 */
/** 档位按钮。与桌面端同一组数字，手机上这几档就够按了。 */
private val CONNECTION_PRESETS =
    listOf(8, DownloadPreference.DEFAULT_CONNECTIONS, 32, DownloadPreference.MAX_CONNECTIONS)

@Composable
internal fun SettingsPage(
    theme: LauncherTheme = LauncherTheme.AUTO,
    onThemeChange: (LauncherTheme) -> Unit = {},
    reduceMotion: Boolean = false,
    onReduceMotionChange: (Boolean) -> Unit = {},
    language: LauncherLanguage = LauncherLanguage.systemDefault(),
    onLanguageChange: (LauncherLanguage) -> Unit = {},
    uiFont: String = UiFont.SYSTEM,
    onUiFontChange: (String) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val strings = LocalUiStrings.current

    var loaded by remember { mutableStateOf(false) }
    var repo by remember { mutableStateOf<SettingsRepository?>(null) }
    // 设置文件的实际路径。接口上没有 path，单独记一份给「这个设置文件在哪」那栏用。
    var repoPath by remember { mutableStateOf("") }
    // 读出来的整份设置。保存时在它上面改三个字段再写回去，
    // 不能凭空 new 一个 LauncherSettings(...) —— 那会把桌面端写进来的
    // activeAccountUuid、microsoftClientId、theme 一起冲成默认值。
    var base by remember { mutableStateOf(LauncherSettings()) }
    var username by remember { mutableStateOf(LauncherSettings.DEFAULT_OFFLINE_USERNAME) }
    var gameRoot by remember { mutableStateOf(AndroidServices.gameRoot().text) }
    var memoryMb by remember { mutableStateOf(Instance.DEFAULT_MEMORY_MB.toString()) }
    var memoryAuto by remember { mutableStateOf(true) }
    // 新建实例默认隔离：与桌面端同一个字段，实例里标了 isolatedFollowsDefault 的跟着它走。
    var defaultIsolation by remember { mutableStateOf(true) }
    // 游戏语言：空串 = 跟随系统（进游戏时按手机语言映射一个），其余是这个值的原样。
    var gameLanguage by remember { mutableStateOf("") }
    // 同时下几个文件；0 = 自动（交给 DownloadPreference.effectiveConnections 折算）。
    var connections by remember { mutableStateOf(0) }
    // 主页新闻卡片与翻译（H20 / H15）：跟其余字段一起点「保存」落盘。
    var showNews by remember { mutableStateOf(true) }
    var translateNews by remember { mutableStateOf(false) }
    var translateEndpoint by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    // 复制游戏目录的进度与结果，只在这一页显示。
    var moving by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    // 「自动」在安卓上按设备的物理内存算，与桌面端同一个 MemoryDefaults。
    // 拿不到（ActivityManager 异常、或旧机型不给 totalMem）就是 0，autoMb 会退回 2048。
    val context = LocalContext.current
    val autoMemoryMb = MemoryDefaults.autoMb(deviceTotalMemoryMb(context))

    suspend fun load() {
        val store = AndroidServices.settings(parsePath(gameRoot.trim().ifBlank { AndroidServices.gameRoot().text }))
        val settings = withContext(Dispatchers.IO) { store.load() }
        repo = store
        repoPath = AndroidServices.configFiles(parsePath(gameRoot.trim().ifBlank { AndroidServices.gameRoot().text })).settings.text
        base = settings
        username = settings.offlineUsername
        if (settings.defaultGameRoot.isNotBlank()) gameRoot = settings.defaultGameRoot
        memoryAuto = settings.defaultMemoryAuto
        memoryMb = MemoryDefaults.resolve(settings.defaultMemoryMb, settings.defaultMemoryAuto, deviceTotalMemoryMb(context))
            .toString()
        defaultIsolation = settings.defaultIsolation
        gameLanguage = settings.gameLanguage
        connections = DownloadPreference.normalizeConnections(settings.downloadConnections)
        showNews = settings.showNews
        translateNews = settings.translateNews
        translateEndpoint = settings.translateEndpoint
        // 进程级镜像：起 JVM 前手机这边也是先读设置再灌进去，这里顺手对齐一次。
        InstanceLayouts.defaultIsolated = settings.defaultIsolation
        AndroidServices.downloadPreferences.connections = connections
        loaded = true
    }

    suspend fun save() {
        val store = repo ?: return
        // 自动模式下输入框是灰的、值就是算出来的那个，不用再解析它。
        val memory = if (memoryAuto) autoMemoryMb else memoryMb.trim().toIntOrNull()
        if (memory == null) {
            status = strings.androidSettingsBadMemory
            return
        }
        val problem = usernameProblem(username, strings)
        try {
            val saved = withContext(Dispatchers.IO) {
                // 用 edit 而不是 save(base.copy(...))：只说自己要改的几格，
                // 其余字段由仓库在锁里现读现改，不会被这一页打开时的那份快照盖回去。
                store.edit { current ->
                    current.copy(
                        offlineUsername = normalizeOfflineUsername(username),
                        defaultGameRoot = gameRoot.trim(),
                        defaultMemoryMb = memory,
                        defaultMemoryAuto = memoryAuto,
                        defaultIsolation = defaultIsolation,
                        gameLanguage = gameLanguage,
                        downloadConnections = connections,
                        showNews = showNews,
                        translateNews = translateNews,
                        translateEndpoint = Endpoints.normalizeBase(translateEndpoint),
                        theme = theme.id,
                    )
                }
            }
            username = saved.offlineUsername
            defaultIsolation = saved.defaultIsolation
            gameLanguage = saved.gameLanguage
            connections = DownloadPreference.normalizeConnections(saved.downloadConnections)
            showNews = saved.showNews
            translateNews = saved.translateNews
            translateEndpoint = saved.translateEndpoint
            InstanceLayouts.defaultIsolated = saved.defaultIsolation
            AndroidServices.downloadPreferences.connections = connections
            memoryAuto = saved.defaultMemoryAuto
            memoryMb = MemoryDefaults.resolve(saved.defaultMemoryMb, saved.defaultMemoryAuto, deviceTotalMemoryMb(context))
                .toString()
            status = strings.androidSettingsSavedTo(repoPath, problem)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            status = strings[UiText.SETTINGS_SAVE_FAILED] + (e.message ?: e.toString())
        }
    }

    /**
     * 换配色：立刻换皮 + 立刻落盘。
     *
     * 不跟下面那个「保存」按钮走 —— 换配色是即时反馈，再点一次保存，
     * 中间那一眼看到的新颜色就像没生效。其余字段从 [base] 上带，不动用户没碰的东西。
     */
    fun pickTheme(picked: LauncherTheme) {
        onThemeChange(picked)
        val store = repo ?: return
        scope.launch {
            androidSettingsAttempt {
                withContext(Dispatchers.IO) { store.edit { it.copy(theme = picked.id) } }
            }.onSuccess { stored ->
                base = stored
                status = strings.androidSettingsThemePicked(picked.labelOf(strings))
            }.onFailure {
                status = strings[UiText.SETTINGS_FAIL_THEME] + (it.message ?: it.javaClass.simpleName)
            }
        }
    }

    /**
     * 「少动一点」：立刻生效 + 立刻落盘，理由同 [pickTheme]。
     *
     * 与换配色不同的是这次不需要重读整份设置：唯一的变化就是这个布尔值，
     * 而且 [base] 是上一次读出来的整份设置，在它上面 copy 不会冲掉别的字段。
     */
    fun pickReduceMotion(want: Boolean) {
        onReduceMotionChange(want)
        val store = repo ?: return
        scope.launch {
            androidSettingsAttempt {
                withContext(Dispatchers.IO) { store.edit { it.copy(reduceMotion = want) } }
            }.onSuccess {
                base = it
                status = if (want) strings.androidSettingsMotionOnNotice else strings.androidSettingsMotionOffNotice
            }.onFailure {
                status = strings.androidSettingsMotionSaveFailed + (it.message ?: it.javaClass.simpleName)
            }
        }
    }

    /**
     * 换界面语言：立刻生效 + 立刻落盘，理由同 [pickTheme]。
     *
     * 存的是 [LauncherLanguage.id]；「跟随系统」存空串 —— core 的 LauncherLanguage.of 把空串
     * 认成「没选过」，下次启动就重新按系统语言挑。这与桌面端存的是同一个值。
     */
    fun pickLanguage(picked: LauncherLanguage?) {
        val stored = picked?.id.orEmpty()
        onLanguageChange(picked ?: launcherLanguageOf(""))
        val store = repo ?: return
        scope.launch {
            androidSettingsAttempt {
                withContext(Dispatchers.IO) { store.edit { it.copy(launcherLanguage = stored) } }
            }.onSuccess {
                // 成功不弹提示：整页的字已经换成新语言了，那本身就是反馈。
                // 与 [pickTheme] 不同 —— 换配色只是换个色调，说一句「已改成 X」有用；
                // 换语言时再说一句，等于在英文界面里多出一行「Saved.」。
                base = it
            }.onFailure {
                status = strings[UiText.SETTINGS_FAIL_LANGUAGE] + (it.message ?: it.javaClass.simpleName)
            }
        }
    }

    /** 换界面字体：立刻生效 + 立刻落盘，理由同 [pickLanguage]。 */
    fun pickUiFont(picked: String) {
        val cleaned = UiFont.normalize(picked)
        onUiFontChange(cleaned)
        val store = repo ?: return
        scope.launch {
            androidSettingsAttempt {
                withContext(Dispatchers.IO) { store.edit { it.copy(uiFont = cleaned) } }
            }.onSuccess {
                base = it
            }.onFailure {
                onUiFontChange(UiFont.normalize(base.uiFont))
                status = strings[UiText.SETTINGS_FAIL_UI_FONT] + (it.message ?: it.javaClass.simpleName)
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Text(strings[UiText.SETTINGS_TITLE], style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(
            strings.androidSettingsIntro,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (status.isNotBlank()) {
            Text(status, style = MaterialTheme.typography.bodySmall)
        }

        SettingCard(
            strings.androidSettingsThemeTitle,
            strings.androidSettingsThemeHint,
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                LauncherTheme.entries.forEach { option ->
                    ThemeRow(
                        option = option,
                        effective = option.resolve(isSystemInDarkTheme()),
                        selected = option == theme,
                        onClick = { pickTheme(option) },
                    )
                }
            }
        }

        SettingCard(
            strings.androidSettingsMotionTitle,
            strings.androidSettingsMotionHint,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(strings.androidSettingsMotionSwitch, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (reduceMotion) strings.androidSettingsMotionOn else strings.androidSettingsMotionOff,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = reduceMotion, onCheckedChange = { pickReduceMotion(it) }, enabled = loaded)
            }
        }

        // 语言这一卡排在动效之后：它跟配色、动效一样是「一眼就看到效果」的项，
        // 放在游戏目录、内存那些「配一次就不常来」的前面。
        SettingCard(
            strings[UiText.LANGUAGE_TITLE],
            strings[UiText.LANGUAGE_NOTE],
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                // 「跟随系统」那格的小字写它现在实际落在哪种语言上，否则用户看不出
                // 眼前这段英文是选的还是跟着系统来的（桌面端同一处也是这么写的）。
                val system = LauncherLanguage.systemDefault()
                LanguageRow(
                    title = strings[UiText.LANGUAGE_FOLLOW_SYSTEM],
                    note = system.label,
                    selected = base.launcherLanguage.isBlank(),
                    onClick = { pickLanguage(null) },
                )
                LauncherLanguage.entries.forEach { option ->
                    LanguageRow(
                        title = option.label,
                        // 小字写存进设置的那个值：用户手改文件时能对上号。
                        note = option.id,
                        selected = base.launcherLanguage.isNotBlank() && option == language,
                        onClick = { pickLanguage(option) },
                    )
                }
            }
        }

        SettingCard(
            strings[UiText.SETTINGS_UI_FONT_TITLE],
            strings[UiText.SETTINGS_UI_FONT_HINT],
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                LanguageRow(
                    title = strings[UiText.SETTINGS_UI_FONT_SYSTEM],
                    note = strings[UiText.SETTINGS_UI_FONT_SYSTEM_NOTE],
                    selected = UiFont.normalize(uiFont) == UiFont.SYSTEM,
                    onClick = { pickUiFont(UiFont.SYSTEM) },
                )
                LanguageRow(
                    title = strings[UiText.SETTINGS_UI_FONT_BUILTIN],
                    note = strings[UiText.SETTINGS_UI_FONT_BUILTIN_NOTE],
                    selected = UiFont.normalize(uiFont) == UiFont.BUILTIN,
                    onClick = { pickUiFont(UiFont.BUILTIN) },
                )
            }
        }

        SettingCard(strings.androidSettingsUsernameTitle, strings.androidSettingsUsernameHint) {
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            val problem = usernameProblem(username, strings)
            if (problem != null) {
                Text(problem, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
        }

        SettingCard(strings.androidSettingsGameRootTitle, strings.androidSettingsGameRootHint) {
            OutlinedTextField(
                value = gameRoot,
                onValueChange = { gameRoot = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            val exists = GameDirs.exists(parsePath(gameRoot))
            // 这个目录是谁的、在不在，各说一句：用户改到别的启动器的目录时，
            // 得能一眼看出「现在指向的是别人那套」，而不是等进游戏发现模组不对。
            val source = GameRoots.androidSourceOf(AndroidServices.storageRoot(), parsePath(gameRoot))
            Text(
                (if (exists) strings.androidSettingsRootExists else strings.androidSettingsRootMissing) +
                    " · " + source.labelOf(strings),
                style = MaterialTheme.typography.labelSmall,
                color = if (exists) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
            )
            if (source != GameRoots.AndroidSource.OUR_HOME) {
                val target = GameRoots.androidDefaultGame(AndroidServices.storageRoot())
                Text(
                    strings.androidSettingsRootNewDefault(target.text),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                    Button(
                        onClick = {
                            val from = parsePath(gameRoot)
                            moving = true
                            note = ""
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    GameRootCopier.copy(from, target, strings) { done, bytes ->
                                        note = strings.androidSettingsCopied(done, fmtBytes(bytes))
                                    }
                                }
                                moving = false
                                note = if (result.ok) {
                                    // 只填进输入框、不自动保存：写盘是用户点「保存」那一刻的事，
                                    // 复制成功不等于他想换，把决定权留在最后一下。
                                    gameRoot = target.text
                                    strings.androidSettingsCopyDone(
                                        result.files,
                                        fmtBytes(result.bytes),
                                        result.skipped,
                                    )
                                } else {
                                    val head = result.failures.take(3)
                                        .joinToString(strings.androidSettingsListSeparator)
                                    strings.androidSettingsCopyFailed(result.failures.size, head)
                                }
                            }
                        },
                        enabled = !moving && exists,
                    ) {
                        Text(if (moving) strings.androidSettingsCopying else strings.androidSettingsCopyingTo(target.name))
                    }
                    Text(
                        strings.androidSettingsCopyKeepNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (note.isNotBlank()) {
                    Text(note, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        SettingCard(strings.androidSettingsMemoryTitle, strings.androidSettingsMemoryHint) {
            // 「自动」按这台手机的物理内存算（四成、按 128 MB 取整、上限留 1 GB 给系统），
            // 与桌面端共用 MemoryDefaults，所以同一份 settings.json 两边读出来的数一致。
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(strings[UiText.SETTINGS_LAUNCH_MEMORY_AUTO], style = MaterialTheme.typography.bodyMedium)
                    Text(
                        strings.androidSettingsMemoryAutoNote(
                            formatGbShort(deviceTotalMemoryMb(context), strings),
                            autoMemoryMb,
                            MemoryDefaults.AUTO_PERCENT,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = memoryAuto, onCheckedChange = { memoryAuto = it }, enabled = loaded)
            }
            OutlinedTextField(
                value = memoryMb,
                onValueChange = { memoryMb = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = loaded && !memoryAuto,
                label = {
                    Text(
                        if (memoryAuto) strings.androidSettingsMemoryAutoValue else strings.androidSettingsMemoryUnit,
                    )
                },
            )
            Text(
                if (memoryAuto) {
                    strings.androidSettingsMemoryRangeLocked(Instance.MIN_MEMORY_MB, Instance.MAX_MEMORY_MB)
                } else {
                    strings.androidSettingsMemoryRange(Instance.MIN_MEMORY_MB, Instance.MAX_MEMORY_MB)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SettingCard(
            strings[UiText.SETTINGS_LAUNCH_ISOLATION_TITLE],
            strings.androidSettingsIsolationHint,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(strings[UiText.SETTINGS_LAUNCH_ISOLATION_ON], style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (defaultIsolation) strings.androidSettingsIsolationOnNote else strings.androidSettingsIsolationOffNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = defaultIsolation, onCheckedChange = { defaultIsolation = it }, enabled = loaded)
            }
        }

        SettingCard(
            strings[UiText.SETTINGS_LAUNCH_LANGUAGE_TITLE],
            strings.androidSettingsLanguageHint,
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(
                    // 启动器界面只有中文，能跟随的只有系统语言；这么写是为了别让人以为
                    // 「跟随」跟的是启动器界面。
                    if (gameLanguage.isBlank()) {
                        strings.androidSettingsLanguageFollowing(
                            GameLanguage.labelOf(GameLanguage.systemDefault()),
                            GameLanguage.systemDefault(),
                        )
                    } else {
                        strings.androidSettingsLanguageFixed(GameLanguage.labelOf(gameLanguage), gameLanguage)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // 「跟随系统语言」排第一项，后面是固定语言。手机上竖排一行一个，比挤在 FlowRow 里好点。
                (listOf(GameLanguage.Choice("", strings[UiText.SETTINGS_LAUNCH_LANGUAGE_FOLLOW])) +
                    GameLanguage.CHOICES).forEach { option ->
                    val selected = option.id == gameLanguage
                    Card(
                        modifier = Modifier.fillMaxWidth().touchTargetClickable { gameLanguage = option.id },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                        ),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = Space.MD, vertical = Space.SM),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                option.label,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (selected) {
                                Text("✓", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
        SettingCard(
            strings[UiText.SETTINGS_NEWS_TITLE],
            strings[UiText.SETTINGS_NEWS_HINT],
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                        Text(strings[UiText.SETTINGS_NEWS_SHOW], style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (showNews) strings[UiText.SETTINGS_NEWS_SHOW_ON] else strings[UiText.SETTINGS_NEWS_SHOW_OFF],
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = showNews, onCheckedChange = { showNews = it }, enabled = loaded)
                }
                if (showNews) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                            Text(strings[UiText.SETTINGS_NEWS_TRANSLATE], style = MaterialTheme.typography.bodyMedium)
                            Text(
                                strings[UiText.SETTINGS_NEWS_TRANSLATE_NOTE],
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = translateNews, onCheckedChange = { translateNews = it }, enabled = loaded)
                    }
                    if (translateNews) {
                        OutlinedTextField(
                            value = translateEndpoint,
                            onValueChange = { translateEndpoint = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            enabled = loaded,
                            label = { Text(strings[UiText.SETTINGS_NEWS_ENDPOINT]) },
                        )
                        Text(
                            strings[UiText.SETTINGS_NEWS_ENDPOINT_HINT],
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        SettingCard(
            strings[UiText.SETTINGS_DL_CONN_TITLE],
            strings.androidSettingsConnHint(DownloadPreference.MAX_CONNECTIONS),
        ) {
            val auto = connections <= 0
            val effective = if (auto) DownloadPreference.DEFAULT_CONNECTIONS else connections
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(
                        strings.androidSettingsConnAutoValue(DownloadPreference.DEFAULT_CONNECTIONS),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        strings.androidSettingsConnAutoHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = auto,
                    onCheckedChange = { want -> connections = if (want) 0 else effective },
                    enabled = loaded,
                )
            }
            Slider(
                value = effective.toFloat(),
                onValueChange = { raw ->
                    connections = raw.toInt()
                        .coerceIn(DownloadPreference.MIN_CONNECTIONS, DownloadPreference.MAX_CONNECTIONS)
                },
                valueRange = DownloadPreference.MIN_CONNECTIONS.toFloat()..DownloadPreference.MAX_CONNECTIONS.toFloat(),
                steps = DownloadPreference.MAX_CONNECTIONS - DownloadPreference.MIN_CONNECTIONS - 1,
                enabled = loaded && !auto,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                if (auto) {
                    strings.androidSettingsConnNowAuto(DownloadPreference.DEFAULT_CONNECTIONS)
                } else {
                    strings.androidSettingsConnNow(connections)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                CONNECTION_PRESETS.forEach { preset ->
                    if (preset == connections && !auto) {
                        Button(
                            onClick = { connections = preset },
                            enabled = false,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = Space.SM),
                        ) { Text(preset.toString()) }
                    } else {
                        OutlinedButton(
                            onClick = { connections = preset },
                            enabled = loaded,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = Space.SM),
                        ) { Text(preset.toString()) }
                    }
                }
            }
            Text(
                strings[UiText.SETTINGS_DL_CONN_SCOPE],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
            Button(onClick = { scope.launch { save() } }, enabled = loaded) {
                Text(strings[UiText.SETTINGS_SAVE])
            }
            OutlinedButton(
                onClick = {
                    username = LauncherSettings.DEFAULT_OFFLINE_USERNAME
                    gameRoot = AndroidServices.gameRoot().text
                    memoryAuto = true
                    memoryMb = autoMemoryMb.toString()
                    defaultIsolation = true
                    gameLanguage = ""
                    connections = 0
                    showNews = true
                    translateNews = false
                    translateEndpoint = ""
                },
                enabled = loaded,
            ) { Text(strings[UiText.SETTINGS_RESET]) }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                Text(strings.androidSettingsFileWhere, fontWeight = FontWeight.SemiBold)
                Text(
                    repoPath.ifBlank { defaultSettingsFileOf(gameRoot).text },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * 一行配色选项：左边一块双色小样，中间名字与说明，右边选中标记。
 *
 * 手机上横向更挤，所以小样只有 44×26，说明那行也只留一句。
 */
@Composable
private fun ThemeRow(option: LauncherTheme, effective: LauncherTheme, selected: Boolean, onClick: () -> Unit) {
    val strings = LocalUiStrings.current
    val palette = paletteOf(effective)
    Card(
        modifier = Modifier.fillMaxWidth().touchTargetClickable { onClick() },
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
            Row(Modifier.width(44.dp).height(26.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight().background(Color(palette.background)))
                Box(Modifier.weight(1f).fillMaxHeight().background(Color(palette.primary)))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                Text(
                    option.labelOf(strings),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    // 文案在 core 的 LauncherTheme.noteOf 里，桌面与安卓共用一份；以前两边各写一遍，早就漂了。
                    option.noteOf(effective, strings),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selected) {
                Text("✓", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/**
 * 一行语言选项：左边名字（可选一行小字说明），右边选中标记。
 *
 * 与 [ThemeRow] 同一副骨架，只少了左边那块双色小样 —— 语言没有颜色可看。
 */
@Composable
private fun LanguageRow(title: String, note: String, selected: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().touchTargetClickable { onClick() },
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
                )
                if (note.isNotBlank()) {
                    Text(
                        note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (selected) {
                Text("✓", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun SettingCard(title: String, hint: String, content: @Composable () -> Unit) {
    Card {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

/** 把 MB 写成「16 GB」「7.5 GB」这样的短标签，只在这一页用。 */
private fun formatGbShort(totalMb: Int, strings: UiStrings = UiStringsZhCn): String {
    if (totalMb <= 0) return strings[UiText.MODPACK_SIZE_UNKNOWN_SHORT]
    val gb = totalMb / 1024.0
    val rounded = Math.round(gb * 10) / 10.0
    return if (rounded == rounded.toLong().toDouble()) {
        rounded.toLong().toString() + " GB"
    } else {
        String.format(java.util.Locale.US, "%.1f GB", rounded)
    }
}
