package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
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
        // 进程级镜像：起 JVM 前手机这边也是先读设置再灌进去，这里顺手对齐一次。
        InstanceLayouts.defaultIsolated = settings.defaultIsolation
        DownloadPreference.connections = connections
        loaded = true
    }

    suspend fun save() {
        val store = repo ?: return
        // 自动模式下输入框是灰的、值就是算出来的那个，不用再解析它。
        val memory = if (memoryAuto) autoMemoryMb else memoryMb.trim().toIntOrNull()
        if (memory == null) {
            status = "内存要填数字（MB），比如 2048。"
            return
        }
        val problem = usernameProblem(username)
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
                        theme = theme.id,
                    )
                }
            }
            username = saved.offlineUsername
            defaultIsolation = saved.defaultIsolation
            gameLanguage = saved.gameLanguage
            connections = DownloadPreference.normalizeConnections(saved.downloadConnections)
            InstanceLayouts.defaultIsolated = saved.defaultIsolation
            DownloadPreference.connections = connections
            memoryAuto = saved.defaultMemoryAuto
            memoryMb = MemoryDefaults.resolve(saved.defaultMemoryMb, saved.defaultMemoryAuto, deviceTotalMemoryMb(context))
                .toString()
            status = "已保存到 " + repoPath +
                if (problem != null) "（注意：$problem）" else ""
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            status = "保存失败：" + (e.message ?: e.toString())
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
            runCatching {
                withContext(Dispatchers.IO) { store.edit { it.copy(theme = picked.id) } }
            }.onSuccess { stored ->
                base = stored
                status = "配色已改成「" + picked.label + "」。"
            }.onFailure {
                status = "配色没能存下来：" + (it.message ?: it.javaClass.simpleName)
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
            runCatching {
                withContext(Dispatchers.IO) { store.edit { it.copy(reduceMotion = want) } }
            }.onSuccess {
                base = it
                status = if (want) "界面上那些过渡都收起来了。" else "过渡动画回来了。"
            }.onFailure {
                status = "这个开关没能存下来：" + (it.message ?: it.javaClass.simpleName)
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
            runCatching {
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

    LaunchedEffect(Unit) { load() }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("设置", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(
            "存在游戏目录下的 platypus/settings.json，与桌面端同一个文件。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SettingCard(
            "配色",
            "「跟随系统」按你系统的深浅色挑：系统是深色走护眼的深色，系统是浅色走亮一点的蓝橙。"
                + "手动选过就记住，不再看系统。"
                + "点一下立刻生效，不用再点下面的「保存」。",
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            "动效",
            "勾上之后，换页、选中这些过渡都瞬间到位，只保留颜色变化，省电也更稳。"
                + "老机型、开着省电模式、或者单纯看着晃眼，都可以关掉。点一下立刻生效。",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("少动一点", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (reduceMotion) "过渡已经收起来了。" else "现在是正常动效。",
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
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

        SettingCard("离线用户名", "离线模式进游戏用的名字；3–16 位，字母数字下划线。") {
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            val problem = usernameProblem(username)
            if (problem != null) {
                Text(problem, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
        }

        SettingCard("游戏目录", "扫描实例、下载、装模组都指向这里。存档就在这个目录里，卸载启动器不会删它。") {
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
                (if (exists) "目录存在" else "目录不存在（第一次下载时会建）") + " · " + source.label,
                style = MaterialTheme.typography.labelSmall,
                color = if (exists) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
            )
            if (source != GameRoots.AndroidSource.OUR_HOME) {
                val target = GameRoots.androidDefaultGame(AndroidServices.storageRoot())
                Text(
                    "新版默认放在 " + target.text + "：一层看得见的目录，卸载启动器也不动它。" +
                        "现在这个位置换成新版会「多一个文件夹」，旧的不动，想合并可以复制过去。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val from = parsePath(gameRoot)
                            moving = true
                            note = ""
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    GameRootCopier.copy(from, target) { done, bytes ->
                                        note = "已复制 " + done + " 个文件 · " + fmtBytes(bytes)
                                    }
                                }
                                moving = false
                                note = if (result.ok) {
                                    // 只填进输入框、不自动保存：写盘是用户点「保存」那一刻的事，
                                    // 复制成功不等于他想换，把决定权留在最后一下。
                                    gameRoot = target.text
                                    "复制完成：" + result.files + " 个文件 · " + fmtBytes(result.bytes) +
                                        if (result.skipped > 0) "，跳过 " + result.skipped + " 个同名文件" else ""
                                } else {
                                    val head = result.failures.take(3).joinToString("；")
                                    "复制没全成：" + result.failures.size + " 个文件失败（" + head + "）"
                                }
                            }
                        },
                        enabled = !moving && exists,
                    ) { Text(if (moving) "复制中…" else "复制到 " + target.name) }
                    Text(
                        "只复制不删原件，确认新的能进游戏再去删旧的。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (note.isNotBlank()) {
                    Text(note, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        SettingCard("新实例拿多少内存", "之后可以在实例页单独改。") {
            // 「自动」按这台手机的物理内存算（四成、按 128 MB 取整、上限留 1 GB 给系统），
            // 与桌面端共用 MemoryDefaults，所以同一份 settings.json 两边读出来的数一致。
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("自动（按物理内存算）", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "本机物理内存约 " + formatGbShort(deviceTotalMemoryMb(context)) +
                            "，自动值 " + autoMemoryMb + " MB（" + MemoryDefaults.AUTO_PERCENT + "%）。",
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
                label = { Text(if (memoryAuto) "自动算出来的值" else "MB") },
            )
            Text(
                if (memoryAuto) {
                    "关掉上面那个开关才能手填。允许范围 " + Instance.MIN_MEMORY_MB + "–" +
                        Instance.MAX_MEMORY_MB + " MB。"
                } else {
                    "允许范围 " + Instance.MIN_MEMORY_MB + "–" + Instance.MAX_MEMORY_MB + " MB。"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SettingCard(
            "新建实例默认隔离",
            "刚装好的版本按这个来：开着是各自一个目录（存档、模组都各管各的），关掉是共用游戏根目录。"
                + "已经单独设过的版本不受影响 —— 去它的「版本设置 → 高级 → 版本隔离」把「跟随设置里的默认」关掉再改。",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("默认开隔离", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (defaultIsolation) "新装的版本各用各的目录。" else "新装的版本共用游戏根目录。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = defaultIsolation, onCheckedChange = { defaultIsolation = it }, enabled = loaded)
            }
        }

        SettingCard(
            "游戏语言",
            "每次进游戏前都写一次 options.txt 的 lang: 那一行。只改这一行，别的键不动。",
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    // 启动器界面只有中文，能跟随的只有系统语言；这么写是为了别让人以为
                    // 「跟随」跟的是启动器界面。
                    if (gameLanguage.isBlank()) {
                        "现在跟随系统语言：这台手机映射成「" + GameLanguage.labelOf(GameLanguage.systemDefault()) +
                            "」（" + GameLanguage.systemDefault() + "）。"
                    } else {
                        "现在固定用「" + GameLanguage.labelOf(gameLanguage) + "」（" + gameLanguage + "）。"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // 「跟随系统语言」排第一项，后面是固定语言。手机上竖排一行一个，比挤在 FlowRow 里好点。
                (listOf(GameLanguage.Choice("", "跟随系统语言")) + GameLanguage.CHOICES).forEach { option ->
                    val selected = option.id == gameLanguage
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { gameLanguage = option.id },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                        ),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                option.label,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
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
            "同时下几个文件",
            "一次装多少个文件并发下。手机上的网络本来就比电脑差，开太多反而会被镜像当成抓取，"
                + "比默认还慢，所以上限只到 " + DownloadPreference.MAX_CONNECTIONS + "。",
        ) {
            val auto = connections <= 0
            val effective = if (auto) DownloadPreference.DEFAULT_CONNECTIONS else connections
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("自动（" + DownloadPreference.DEFAULT_CONNECTIONS + " 条）", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "跟着代码里那套默认走。单独调过之后想退回，把右边开关打开就行。",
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
                if (auto) "现在是自动：" + DownloadPreference.DEFAULT_CONNECTIONS + " 条。"
                else "现在是 " + connections + " 条。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CONNECTION_PRESETS.forEach { preset ->
                    if (preset == connections && !auto) {
                        Button(onClick = { connections = preset }, enabled = false) { Text(preset.toString()) }
                    } else {
                        OutlinedButton(onClick = { connections = preset }, enabled = loaded) { Text(preset.toString()) }
                    }
                }
            }
            Text(
                "这一项只管「同时下几个文件」。单个文件内部的分段不开放调整："
                    + "实测国内镜像对多段并发很敏感，段数开大反而慢，那个数写在下载器里不让人改。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { scope.launch { save() } }, enabled = loaded) { Text("保存") }
            OutlinedButton(
                onClick = {
                    username = LauncherSettings.DEFAULT_OFFLINE_USERNAME
                    gameRoot = AndroidServices.gameRoot().text
                    memoryAuto = true
                    memoryMb = autoMemoryMb.toString()
                    defaultIsolation = true
                    gameLanguage = ""
                    connections = 0
                },
                enabled = loaded,
            ) { Text("填回默认值") }
        }

        if (status.isNotBlank()) {
            Text(status, style = MaterialTheme.typography.bodySmall)
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("这个设置文件在哪", fontWeight = FontWeight.SemiBold)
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
            Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.width(44.dp).height(26.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight().background(Color(palette.background)))
                Box(Modifier.weight(1f).fillMaxHeight().background(Color(palette.primary)))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    option.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
                Text(
                    // 文案在 core 的 LauncherTheme.noteOf 里，桌面与安卓共用一份；以前两边各写一遍，早就漂了。
                    option.noteOf(effective),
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
            Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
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
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

/** 把 MB 写成「16 GB」「7.5 GB」这样的短标签，只在这一页用。 */
private fun formatGbShort(totalMb: Int): String {
    if (totalMb <= 0) return "未知"
    val gb = totalMb / 1024.0
    val rounded = Math.round(gb * 10) / 10.0
    return if (rounded == rounded.toLong().toDouble()) {
        rounded.toLong().toString() + " GB"
    } else {
        String.format(java.util.Locale.US, "%.1f GB", rounded)
    }
}
