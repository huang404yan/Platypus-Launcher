package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.server.defaultServerInstallRunner
import io.github.huang404yan.platypus.core.engine.server.ServerInstallRunner
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.engine.server.ServerBackup
import io.github.huang404yan.platypus.core.engine.server.ServerSchedule
import io.github.huang404yan.platypus.core.engine.server.loadServerRegistry
import io.github.huang404yan.platypus.core.engine.server.ServerPhase
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.process.ProcessRequest
import io.github.huang404yan.platypus.core.engine.install.ServerEntry
import io.github.huang404yan.platypus.core.engine.lan.LanDiscovery
import io.github.huang404yan.platypus.core.engine.lan.LocalAddresses
import io.github.huang404yan.platypus.core.engine.lan.LocalBinding
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import java.io.File
import java.util.Properties
import io.github.huang404yan.platypus.core.engine.install.ServerRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.contract.fs.PathStat
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.server.CommandSend
import io.github.huang404yan.platypus.core.engine.server.OnlineParse
import io.github.huang404yan.platypus.core.engine.server.OnlinePlayers
import io.github.huang404yan.platypus.core.engine.server.ServerConsoleState
import io.github.huang404yan.platypus.core.engine.server.ServerOnline
import io.github.huang404yan.platypus.core.engine.server.ServerFiles
import io.github.huang404yan.platypus.core.engine.server.ServerRuntime
import io.github.huang404yan.platypus.core.engine.server.ServerScriptConsent

/** 联机页的两栏。 */
internal const val LINK_TAB_LOCAL = "local"
internal const val LINK_TAB_SERVER = "server"

internal suspend fun forgetRegisteredServer(repo: ServerRepository, id: String): Outcome<Unit> =
    try {
        withContext(Dispatchers.IO) { repo.remove(id) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Outcome.Failed(
            FailureReason(
                stage = "link-registry",
                message = e.message ?: e.javaClass.simpleName,
            ),
        )
    }

internal suspend fun refreshAfterKick(refresh: suspend () -> Boolean): Boolean =
    try {
        refresh()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

/**
 * 联机页，两栏：**本地联机** 与 **服务器**。
 *
 * 为什么分成两栏：这两件事的读者完全不同。前者是「今天想和朋友一起玩，但不在一个网里」，
 * 后者是「我自己开的那个服现在怎么样」。PCL 把两者放在同一页的上下两段，
 * 滚到下面那一半要滑很久，所以这里直接分段，一屏只看一件事。
 *
 * 关于**同一个局域网**：这一栏不再是重点。游戏自带「对局域网开放」，
 * 同一条 Wi-Fi 里把地址念一遍就能连上，启动器插手只会多一步 ——
 * 所以内网 IPv4 地址故意不列。留着的只有公网 IPv6，那是跨网直连唯一不折腾的路子。
 *
 * @param initialGameRoot 游戏根目录；陶瓦装在它下面的 platypus 目录里。
 * @param backend 读已装服务端登记用。为 null 时「服务器」那一栏只显示一句提示。
 * @param onPlay 把地址交给启动页直连。
 */
@Composable
fun LinkPage(
    initialGameRoot: String? = null,
    backend: LauncherBackend? = null,
    serverInstallRunner: ServerInstallRunner = defaultServerInstallRunner(),
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层加分隔线。 */
    uiMode: UiMode = UiMode.DEFAULT,
    onPlay: (String) -> Unit = {},
) {
    val strings = LocalUiStrings.current
    // 运行时由装配根经 LauncherBackend 注入；backend 为空（预览/无后端渲染）时本次组合自建一份。
    val runtime = remember(backend) { backend?.serverRuntime ?: ServerRuntime() }
var tab by rememberSaveable { mutableStateOf(LINK_TAB_LOCAL) }
    var notice by remember { mutableStateOf(" ") }

    // 端口与 exe 是界面偏好，放数据目录的 UI 文件里；core 的 LauncherSettings 没有对应字段。
    val prefsFile = backend?.configFiles?.directory?.text?.let { File(it, LINK_PREFS_FILE) }
    val prefs = remember(prefsFile?.absolutePath) { loadLinkPrefs(prefsFile) }

    // 本机地址：点「重新读取」时换一个 key 触发重算，平时不用每秒扫网卡。
    var addressNonce by remember { mutableStateOf(0) }
    val addresses = remember(addressNonce) { LocalAddresses.list() }
    var portText by remember(prefsFile?.absolutePath) { mutableStateOf(prefs.port) }
    var portError by remember { mutableStateOf(" ") }

    // 本地程序联机：记住那个 exe，点一下就拉起来。
    var programPath by remember(prefsFile?.absolutePath) { mutableStateOf(prefs.program) }
    var programNotice by remember { mutableStateOf(" ") }
    LaunchedEffect(prefsFile?.absolutePath, portText, programPath) {
        val file = prefsFile ?: return@LaunchedEffect
        withContext(Dispatchers.IO) { saveLinkPrefs(file, portText.trim(), programPath.trim()) }
    }
    // 起进程走组装根那一份，与游戏启动、Java 探测共用同一个实现（见 LauncherBackend.processes）。
    // 拿不到后端时这个按钮置灰：宁可少一个功能，也不让界面自己造一个出来。
    val programHost = backend?.processes
    val scope = rememberCoroutineScope()

    fun copy(text: String, label: String) {
        notice = shellNotice(copyText(backend?.systemShell, text, strings), strings.linkCopyLine(label, text), strings)
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) { Column(
        Modifier.widthIn(max = PAGE_MAX_WIDTH).fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Space.XS),
        ) {
            Text(
                strings[UiText.PAGE_LINK],
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                strings[UiText.LINK_INTRO],
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
            LinkTabChip(strings[UiText.LINK_TAB_LOCAL], tab == LINK_TAB_LOCAL) { tab = LINK_TAB_LOCAL }
            LinkTabChip(strings[UiText.LINK_TAB_SERVER], tab == LINK_TAB_SERVER) { tab = LINK_TAB_SERVER }
        }

        NoticeFade(notice) { shown ->
            Text(shown, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }

        // 手动直连只有这一个入口，两栏共用同一份输入与复制逻辑。
        LinkCard(title = strings[UiText.LINK_MANUAL_TITLE], uiMode = uiMode) {
            Text(
                strings[UiText.LINK_MANUAL_INTRO],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ManualJoinRow(onCopy = { copy(it, strings[UiText.LINK_DIRECT_ADDR]) }, onPlay = onPlay)
        }
        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()

        if (tab == LINK_TAB_LOCAL) {
            // 陶瓦置顶：跨网络这件事只有它不需要用户自己折腾路由器。
            // 排在第一位是因为点进这一页的人，九成就是为它来的。
            TerracottaSection(gameRoot = initialGameRoot, backend = backend) { text -> notice = text }
            if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()

            LinkCard(
                title = strings[UiText.LINK_CROSS_TITLE],
                badge = strings[UiText.LINK_CROSS_BADGE],
                uiMode = uiMode,
            ) {
                Text(
                    strings[UiText.LINK_CROSS_INTRO],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = portText,
                        onValueChange = { input ->
                            portText = input.filter { it.isDigit() }.take(5)
                            portError = " "
                        },
                        label = { Text(strings[UiText.LINK_PORT_LABEL]) },
                        singleLine = true,
                        modifier = Modifier.width(150.dp),
                    )
                    Spacer(Modifier.width(Space.MD))
                    OutlinedButton(onClick = { addressNonce++ }) { Text(strings[UiText.LINK_PORT_RELOAD]) }
                    Spacer(Modifier.width(Space.MD))
                    Text(
                        strings[UiText.LINK_PORT_NOTE],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (portError.isNotBlank()) LinkHint(portError, error = true)

                val port = portText.toIntOrNull()?.takeIf { it in 1..65535 }
                val publicV6 = addresses.filter { it.kind == LocalBinding.Kind.IPV6 }
                // 公网 IPv4 与运营商级 NAT 都归在 OTHER：前者做了端口映射能用，后者基本没救，
                // 得分开说，否则用户会拿一个 100.64.x.x 去映射半天。
                val publicV4 = addresses.filter {
                    it.kind == LocalBinding.Kind.OTHER && !LocalAddresses.isCarrierNat(it.host)
                }
                val carrierNat = addresses.filter {
                    it.kind == LocalBinding.Kind.OTHER && LocalAddresses.isCarrierNat(it.host)
                }
                // 做端口映射时要填「内网地址」，直接把它摆出来，省得用户自己去 ipconfig 里翻。
                val lanAddresses = addresses.filter { it.kind == LocalBinding.Kind.LAN }
                when {
                    port == null -> LinkHint(strings[UiText.LINK_PORT_INVALID], error = true)
                    publicV6.isEmpty() && publicV4.isEmpty() -> Text(
                        strings[UiText.LINK_NO_PUBLIC_ADDR],
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else -> {
                        if (publicV6.isNotEmpty()) {
                            LinkHint(strings[UiText.LINK_IPV6_HINT])
                            for (binding in publicV6) {
                                LocalAddressRow(
                                    binding = binding,
                                    port = port,
                                    onCopy = { copy(binding.withPort(port), strings[UiText.LINK_IPV6_ADDR]) },
                                )
                            }
                        }
                        if (publicV4.isNotEmpty()) {
                            LinkHint(
                                strings.linkIpv4MappingHint(
                                    port = port,
                                    lanHost = lanAddresses.firstOrNull()?.host
                                        ?: strings[UiText.LINK_LAN_FALLBACK_HOST],
                                ),
                            )
                            for (binding in publicV4) {
                                LocalAddressRow(
                                    binding = binding,
                                    port = port,
                                    onCopy = { copy(binding.withPort(port), strings[UiText.LINK_IPV4_ADDR]) },
                                )
                            }
                        }
                        if (carrierNat.isNotEmpty()) {
                            LinkHint(strings[UiText.LINK_CARRIER_NAT], error = true)
                        }
                    }
                }
            }

            if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()

            LinkCard(title = strings[UiText.LINK_PROGRAM_TITLE], badge = strings[UiText.LINK_PROGRAM_BADGE], uiMode = uiMode) {
                Text(
                    strings[UiText.LINK_PROGRAM_INTRO],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    OutlinedTextField(
                        value = programPath,
                        onValueChange = { programPath = it; programNotice = " " },
                        modifier = Modifier.weight(1f),
                        label = { Text(strings[UiText.LINK_PROGRAM_LABEL]) },
                        singleLine = true,
                    )
                    OutlinedButton(onClick = {
                        pickOpenFile(
                            backend?.filePickers,
                            strings[UiText.LINK_PROGRAM_PICK],
                            listOf("exe"),
                            strings = strings,
                        ) { programNotice = it }?.let { programPath = it.text }
                    }) { Text(strings[UiText.INSTANCE_PICK]) }
                    OutlinedButton(onClick = { programPath = " "; programNotice = " " }) {
                        Text(strings[UiText.LINK_PROGRAM_RESET])
                    }
                }
                Button(
                    onClick = {
                        val file = File(programPath.trim())
                        val host = programHost
                        if (host == null) {
                            programNotice = strings[UiText.LINK_PROGRAM_NO_BACKEND]
                        } else if (!file.isFile) {
                            programNotice = strings[UiText.LINK_PROGRAM_NOT_FILE]
                        } else {
                            programNotice = strings[UiText.LINK_PROGRAM_STARTING]
                            scope.launch {
                                // 拉起就不管了：不读它的输出，也不需要它退出。
                                // discardOutput 是必须的 —— 接了管道又没人读，输出一多子进程就会卡在写上。
                                val started = host.start(
                                    ProcessRequest(
                                        command = listOf(file.absolutePath),
                                        workingDir = file.parentFile?.absolutePath.orEmpty(),
                                        discardOutput = true,
                                    ),
                                )
                                programNotice = when (started) {
                                    is Outcome.Ok -> strings.linkProgramStarted(file.name)
                                    is Outcome.Failed -> strings.linkProgramFailed(started.reason.message)
                                    Outcome.Cancelled -> strings[UiText.LINK_PROGRAM_CANCELLED]
                                }
                            }
                        }
                    },
                    enabled = programPath.isNotBlank() && programHost != null,
                ) { Text(strings[UiText.LINK_PROGRAM_START]) }
                if (programNotice.isNotBlank()) LinkHint(programNotice)
            }

        } else {
            ServerColumn(
                backend = backend,
                runtime = runtime,
                onNotice = { notice = it },
                serverInstallRunner = serverInstallRunner,
                uiMode = uiMode,
            )
        }
    }
    }
}

/**
 * 「服务器」那一栏：我开的服务器 + 控制台。
 *
 * 为什么开服 / 停服放在这一页而不是「下载 → 服务端」：那页是**装**，这页是**用**。
 * 装完就不该再回去翻一遍选版本、选加载器的表。
 */
@Composable
private fun ServerColumn(
    backend: LauncherBackend?,
    runtime: ServerRuntime,
    onNotice: (String) -> Unit,
    serverInstallRunner: ServerInstallRunner = defaultServerInstallRunner(),
    uiMode: UiMode = UiMode.DEFAULT,
) {
    val strings = LocalUiStrings.current
    val scope = rememberCoroutineScope()
    val console = runtime.state.collectAsState().value
    var entries by remember { mutableStateOf<List<ServerEntry>>(emptyList()) }
    var error by remember { mutableStateOf(" ") }
    var configDir by remember { mutableStateOf<String?>(null) }
    var commandText by remember { mutableStateOf(" ") }
    /** 哪一条的「从列表去掉」点过一下、正在等第二下（存的是 entry.id）。 */
    var armedRemoveKey by remember { mutableStateOf<String?>(null) }

    // —— 备份与定时（2026-12-31 从「下载 → 服务端」挪来：那页是「装」，这些是「用」）——
    var schedulePolicy by remember { mutableStateOf(ServerSchedule.Policy()) }
    var existingBackups by remember { mutableStateOf(0) }
    var backingUp by remember { mutableStateOf(false) }
    var backupNotice by remember { mutableStateOf("") }
    var backupNoticeIsError by remember { mutableStateOf(false) }
    val scheduleKeep = ServerBackup.DEFAULT_KEEP
    var scheduleDir by remember { mutableStateOf("") }
    // 策略与备份份数只跟着明确的目标走：显式选过的 > 正在跑的 > 唯一一台。
    val scheduleEntry = entries.firstOrNull { it.directory == scheduleDir }
        ?: entries.firstOrNull { it.directory == console.dir }
        ?: if (console.dir.isBlank()) entries.singleOrNull() else null
    val scheduleDirKey = scheduleEntry?.directory ?: console.dir
    LaunchedEffect(scheduleDirKey, entries) {
        if (scheduleDirKey.isBlank()) {
            schedulePolicy = ServerSchedule.Policy()
            existingBackups = 0
            runtime.applyPolicy(schedulePolicy)
            return@LaunchedEffect
        }
        val entry = entries.firstOrNull { it.directory == scheduleDirKey }
        schedulePolicy = entry?.schedule ?: ServerSchedule.Policy()
        existingBackups = withContext(Dispatchers.IO) {
            ServerBackup.backupsOf(parsePath(scheduleDirKey)).size
        }
        runtime.applyPolicy(schedulePolicy)
    }

    // 内存显示单位偏好：进栏读一次，设置页改完切回来就是新的。
    var memoryUnit by remember { mutableStateOf("AUTO") }
    LaunchedEffect(Unit) {
        val repository = backend?.settings ?: return@LaunchedEffect
        val stored = withContext(Dispatchers.IO) { runCancellableCatching { repository.load() }.getOrNull() }
        if (stored != null) memoryUnit = stored.memoryDisplayUnit
    }

    // —— 外来开服脚本首启确认（2026-12-31 安全批 P0-1）——
    // 外来整合包目录里自带的 start.bat / run.sh 会被原样执行，每个目录第一次经界面
    // 启动前先弹一次行内确认（LinkPage 的既有确认惯例与「从列表去掉」同一套：行内
    // 展开而不是另起 Dialog）。确认过的键持久化在 LauncherSettings.confirmedServerDirs。
    /** 正在等「首启确认」的那一台；null = 没有等确认的。 */
    var confirmPending by remember { mutableStateOf<ServerEntry?>(null) }
    /** 进页时从设置读一次的已确认键集合；确认成功后与盘上各加一份。 */
    var confirmedDirs by remember { mutableStateOf<List<String>>(emptyList()) }
    /** 等确认那台的脚本摘要（大小+修改时间）；后台取，取不到是 null。 */
    var confirmStat by remember { mutableStateOf<PathStat?>(null) }
    LaunchedEffect(Unit) {
        val repository = backend?.settings ?: return@LaunchedEffect
        val stored = withContext(Dispatchers.IO) { runCancellableCatching { repository.load() }.getOrNull() }
        if (stored != null) confirmedDirs = stored.confirmedServerDirs
    }

    fun requestStart(entry: ServerEntry) {
        // 没有开服脚本：不弹确认，走「没有脚本」的既有报错路径；确认过的直接放行。
        if (ServerFiles.scriptOf(parsePath(entry.directory)) == null ||
            !ServerScriptConsent.needsConfirm(entry.directory, confirmedDirs)
        ) {
            runtime.start(entry.directory, backend?.processes, strings)
            return
        }
        confirmPending = entry
        confirmStat = null
        scope.launch {
            val stat = withContext(Dispatchers.IO) {
                runCancellableCatching { ServerFiles.scriptStat(parsePath(entry.directory)) }.getOrNull()
            }
            // 用户可能已经点了取消换台机器等：只认还在等的那一条。
            if (confirmPending?.id == entry.id) confirmStat = stat
        }
    }

    fun confirmAndStart(entry: ServerEntry) {
        confirmPending = null
        confirmStat = null
        scope.launch {
            val repository = backend?.settings
            confirmedDirs = if (repository == null) {
                // 预览后端没有设置存储：只在本次会话内记住，不落盘。
                ServerScriptConsent.confirmedKeys(entry.directory, confirmedDirs)
            } else {
                withContext(Dispatchers.IO) {
                    runCancellableCatching {
                        repository.edit {
                            it.copy(confirmedServerDirs = ServerScriptConsent.confirmedKeys(entry.directory, it.confirmedServerDirs))
                        }
                    }.getOrNull()?.confirmedServerDirs ?: confirmedDirs
                }
            }
            runtime.start(entry.directory, backend?.processes, strings)
        }
    }

    suspend fun reload() {
        val repo = backend?.servers
        if (repo == null) {
            error = strings[UiText.LINK_SERVER_NO_BACKEND]
            return
        }
        error = " "
        when (val loaded = loadServerRegistry(repo)) {
            is Outcome.Ok -> entries = loaded.value
            is Outcome.Failed -> {
                error = strings.failureLine(
                    strings[UiText.LINK_SERVER_READ_FAILED],
                    loaded.reason.message,
                )
                entries = emptyList()
            }
            Outcome.Cancelled -> return
        }
    }

    LaunchedEffect(Unit) { reload() }

    // 2026-12-26 BF-09：用户可能在「联机 → 服务器」这页等安装跑完 —— 装完后登记已由
    // ServerRunner 落盘，这里跟着把列表读回来；否则一直显示「去下载 → 服务端」。
    val installPhase = serverInstallRunner.state.collectAsState().value.phase
    LaunchedEffect(installPhase) {
        if (installPhase is ServerPhase.Finished) reload()
    }

    val openConfig = configDir
    if (openConfig != null) {
        ServerConfigPanel(
            dir = parsePath(openConfig),
            running = console.running && sameDir(console.dir, openConfig),
            onBack = { configDir = null },
            uiMode = uiMode,
            repo = backend?.servers,
            memoryUnit = memoryUnit,
            // 第二道闸：命令只进当前这个目录对应的那个控制台。
            onSendCommand = { command ->
                if (console.running && sameDir(console.dir, openConfig)) {
                    runtime.send(command, strings)
                } else {
                    CommandSend.NotRunning
                }
            },
        )
        return
    }

    LinkCard(title = strings[UiText.LINK_MY_SERVERS], badge = strings.linkServerCountLine(entries.size), uiMode = uiMode) {
        Text(
            strings[UiText.LINK_MY_SERVERS_NOTE],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (error.isNotBlank()) LinkHint(error, error = true)
        if (entries.isEmpty()) {
            LinkHint(strings[UiText.LINK_SERVER_EMPTY])
        } else {
            entries.forEach { entry ->
                ServerRow(
                    entry = entry,
                    running = console.running && sameDir(console.dir, entry.directory),
                    busy = console.starting,
                    confirmPending = confirmPending?.id == entry.id,
                    confirmStat = if (confirmPending?.id == entry.id) confirmStat else null,
                    onConfirmStart = { confirmAndStart(entry) },
                    onCancelConfirm = { confirmPending = null; confirmStat = null },
                    onStart = { requestStart(entry) },
                    onStop = { runtime.stop(strings) },
                    onConfig = { configDir = entry.directory },
                    onOpenDir = {
                        onNotice(
                            shellNotice(
                                openFolder(backend?.systemShell, parsePath(entry.directory), strings),
                                strings.openedLine(entry.directory),
                                strings,
                            ),
                        )
                    },
                    armedRemoveKey = armedRemoveKey,
                    onArmedRemoveChange = { armedRemoveKey = it },
                    onForget = {
                        val repo = backend?.servers
                        if (repo == null) {
                            onNotice(strings[UiText.LINK_FORGET_NO_BACKEND])
                        } else {
                            scope.launch {
                                when (val removed = forgetRegisteredServer(repo, entry.id)) {
                                    is Outcome.Ok -> {
                                        onNotice(strings.linkForgotServer(entry.titleOf(strings)))
                                        reload()
                                    }
                                    is Outcome.Failed -> onNotice(
                                        strings.failureLine(
                                            strings[UiText.LINK_FORGET_FAILED],
                                            removed.reason.message,
                                        ),
                                    )
                                    Outcome.Cancelled -> return@launch
                                }
                            }
                        }
                    },
                )
            }
        }
        if (console.running) {
            Text(
                strings.linkRunningDir(console.dir),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (entries.isNotEmpty()) {
            OutlinedButton(onClick = { scope.launch { reload() } }) { Text(strings[UiText.LINK_REFRESH_LIST]) }
        }

        // 备份与定时必须有明确目标：显式选过的 > 正在跑的 > 唯一一台；多台不再静默取第一台。
        if (entries.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                val targetLabel = scheduleEntry?.let { "${it.titleOf(strings)} — ${it.directory}" }
                    ?: scheduleDirKey.ifBlank { "—" }
                Text(
                    "${strings[UiText.SCHED_CARD_TITLE]}: $targetLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    verticalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    entries.forEach { entry ->
                        LoaderChip(
                            label = entry.titleOf(strings),
                            selected = entry.directory == scheduleDirKey,
                            enabled = !backingUp,
                            onClick = {
                                scheduleDir = entry.directory
                                backupNotice = ""
                                backupNoticeIsError = false
                            },
                        )
                    }
                }
            }
        }
        if (scheduleDirKey.isNotBlank()) {
            ServerScheduleCard(
                policy = schedulePolicy,
                existingBackups = existingBackups,
                busy = backingUp,
                backupNotice = backupNotice,
                backupNoticeIsError = backupNoticeIsError,
                onBackupNow = {
                    if (!backingUp) {
                        backingUp = true
                        backupNotice = ""
                        scope.launch {
                            val dir = parsePath(scheduleDirKey)
                            val result = withContext(Dispatchers.IO) {
                                ServerBackup.backup(dir, keep = scheduleKeep, strings = strings)
                            }
                            when (result) {
                                is Outcome.Ok -> {
                                    backupNotice = result.value.summary(strings)
                                    backupNoticeIsError = false
                                }
                                is Outcome.Failed -> {
                                    backupNotice = describeFailure(result.reason.message, result.reason.hint)
                                    backupNoticeIsError = true
                                }
                                Outcome.Cancelled -> {
                                    backupNotice = strings[UiText.SERVER_BACKUP_CANCELLED]
                                    backupNoticeIsError = false
                                }
                            }
                            backingUp = false
                            existingBackups = withContext(Dispatchers.IO) { ServerBackup.backupsOf(dir).size }
                        }
                    }
                },
                onChange = { next ->
                    schedulePolicy = next
                    // 立刻写回登记：策略要跟着这台服务端一起活，不能只活在本次运行里。
                    val repo = backend?.servers
                    if (repo == null) {
                        backupNotice = strings[UiText.SERVER_NO_BACKEND_POLICY]
                        backupNoticeIsError = true
                    } else {
                        val entry = entries.firstOrNull { it.directory == scheduleDirKey }
                        if (entry == null) {
                            backupNotice = strings[UiText.SERVER_POLICY_UNREGISTERED]
                            backupNoticeIsError = true
                        } else {
                            scope.launch {
                                val saved = withContext(Dispatchers.IO) {
                                    repo.save(entry.copy(schedule = next))
                                }
                                if (saved is Outcome.Failed) {
                                    backupNotice = strings.serverPolicySaveFailed(saved.reason.message)
                                    backupNoticeIsError = true
                                } else {
                                    // 正在跑的话，调度循环读的是 Runtime 里那份，得同步过去。
                                    runtime.applyPolicy(next)
                                    reload()
                                }
                            }
                        }
                    }
                },
            )
        }
    }
    if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()

    // 控制台紧随「我的服务器」：正在开服时排查输出是第一件事，压在页底没人看得见
    // （2026-12-31 走查反馈）；接管与查状态是低频动作，排在它后面。
    if (console.running || console.lines.isNotEmpty()) {
        LinkCard(
            title = strings[UiText.LINK_CONSOLE],
            badge = if (console.running) strings[UiText.LINK_RUNNING] else strings[UiText.LINK_STOPPED],
            uiMode = uiMode,
        ) {
            val consoleScroll = rememberScrollState()
            LaunchedEffect(console.lines) {
                snapshotFlow { consoleScroll.maxValue }.collect { consoleScroll.scrollTo(it) }
            }
            Surface(
                Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 220.dp),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(8.dp),
            ) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(consoleScroll).padding(Space.MD),
                ) {
                    if (console.lines.isEmpty()) {
                        Text(
                            strings[UiText.LINK_CONSOLE_EMPTY],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        for (line in console.lines) {
                            Text(
                                line,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                OutlinedTextField(
                    value = commandText,
                    onValueChange = { commandText = it },
                    modifier = Modifier.weight(1f),
                    label = { Text(strings[UiText.LINK_COMMAND_LABEL]) },
                    singleLine = true,
                    enabled = console.running,
                )
                Button(
                    onClick = {
                        // send 是 suspend 的：RCON 回执最多要等 8 秒，不能在事件线程上等。
                        val sent = commandText
                        commandText = " "
                        scope.launch {
                            val result = runtime.send(sent, strings)
                            onNotice(commandNotice(sent, result, strings))
                        }
                    },
                    enabled = console.running && commandText.isNotBlank(),
                ) { Text(strings[UiText.LINK_SEND]) }
            }
        }
    }
    if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()

    // 2026-12-26 BF-17：这两张卡从「下载 → 服务端」搬来 —— 那页是「装」，这两件事是「用」。
    ServerAdoptionCard(
        backend = backend,
        enabled = true,
        onAdopted = { scope.launch { reload() } },
        onNotice = { text, _ -> onNotice(text) },
    )
    ServerStatusCard(pinger = backend?.serverPinger)

    if (console.running) {
        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        OnlineCard(console = console, runtime = runtime, uiMode = uiMode)
    }

}

@Composable
private fun ServerRow(
    entry: ServerEntry,
    running: Boolean,
    busy: Boolean,
    /** 这一条正在等「外来脚本首启确认」。 */
    confirmPending: Boolean,
    /** 等确认那台的脚本摘要；后台取，取不到是 null。 */
    confirmStat: PathStat?,
    onConfirmStart: () -> Unit,
    onCancelConfirm: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onConfig: () -> Unit,
    onOpenDir: () -> Unit,
    /** 正在等第二下确认的那一条（整栏一份），见 ConfirmArm。 */
    armedRemoveKey: String?,
    onArmedRemoveChange: (String?) -> Unit,
    onForget: () -> Unit,
) {
    val strings = LocalUiStrings.current
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(entry.titleOf(strings), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        entry.directory,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    if (running) strings[UiText.LINK_RUNNING] else strings[UiText.LINK_STOPPED],
                    style = MaterialTheme.typography.labelMedium,
                    color = if (running) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
                verticalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                if (running) {
                    Button(onClick = onStop) { Text(strings[UiText.LINK_STOP_SERVER]) }
                } else {
                    Button(onClick = onStart, enabled = !busy) { Text(strings[UiText.LINK_START_SERVER]) }
                }
                OutlinedButton(onClick = onConfig, enabled = !busy) { Text(strings[UiText.LINK_CONFIG]) }
                OutlinedButton(onClick = onOpenDir) { Text(strings[UiText.LINK_DIR]) }
                // 服务端正在跑时这条置灰（下面要拦的正是「以为把服也关了」），
                // 点一下先变「确认移除？」，再点才真从登记里去掉（ConfirmArm）。
                ArmedTextRemoveButton(
                    targetKey = entry.id,
                    armedKey = armedRemoveKey,
                    onArmedChange = onArmedRemoveChange,
                    plainLabel = strings[UiText.LINK_FROM_LIST],
                    enabled = !running,
                    onClick = onForget,
                )
            }
            if (confirmPending) {
                // 行内首启确认（与「从列表去掉」的两段确认同一套习惯）：把要执行的
                // 脚本路径与文件摘要（大小+修改时间）摆出来，用户点头才放行。
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                    Text(
                        strings[UiText.LINK_SCRIPT_CONFIRM_TITLE],
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        strings[UiText.LINK_SCRIPT_CONFIRM_BODY],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val stat = confirmStat
                    if (stat != null) {
                        Text(
                            stat.path.text,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            strings.serverScriptStatLine(
                                stat.path.name,
                                scriptBytesText(stat.bytes),
                                java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
                                    .format(java.util.Date(stat.lastModified)),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            strings[UiText.LINK_SCRIPT_CONFIRM_NO_STAT],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                        Button(onClick = onConfirmStart) { Text(strings[UiText.LINK_SCRIPT_CONFIRM_START]) }
                        OutlinedButton(onClick = onCancelConfirm) { Text(strings[UiText.LINK_SCRIPT_CONFIRM_NOT_NOW]) }
                    }
                }
            }
        }
    }
}

/**
 * 字节数给用户看：KB、MB 进位。首启确认框只用一次，到 0.1 一位小数就够。
 */
private fun scriptBytesText(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

/** 「手填地址 → 直接进」：两栏共用同一个入口。 */
@Composable
private fun ManualJoinRow(onCopy: (String) -> Unit, onPlay: (String) -> Unit) {
    val strings = LocalUiStrings.current
    var text by remember { mutableStateOf(" ") }
    var problem by remember { mutableStateOf(" ") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; problem = " " },
            label = { Text(strings[UiText.LINK_ADDR_LABEL]) },
            singleLine = true,
            modifier = Modifier.weight(1f),
            isError = problem.isNotBlank(),
        )
        Spacer(Modifier.width(Space.MD))
        OutlinedButton(onClick = {
            val parsed = LanDiscovery.parseAddress(text)
            if (parsed == null) {
                problem = strings[UiText.LINK_ADDR_INVALID]
            } else {
                onCopy(parsed.text)
            }
        }) { Text(strings[UiText.LINK_ADDR_RESOLVE]) }
        Spacer(Modifier.width(Space.SM))
        Button(onClick = {
            val parsed = LanDiscovery.parseAddress(text)
            if (parsed == null) {
                problem = strings[UiText.LINK_ADDR_INVALID]
            } else {
                problem = " "
                onPlay(parsed.text)
            }
        }) { Text(strings[UiText.LINK_ADDR_PLAY]) }
    }
    if (problem.isNotBlank()) LinkHint(problem, error = true)
}

@Composable
internal fun LinkCard(
    title: String,
    badge: String = " ",
    /** 两档渲染差异（docs/94 R6）：完整档卡片承载、简洁档单层（分区界线由调用方画）。 */
    uiMode: UiMode = UiMode.DEFAULT,
    content: @Composable () -> Unit,
) {
    if (uiMode == UiMode.SIMPLE) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            LinkCardHeader(title, badge)
            content()
        }
    } else {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.fillMaxWidth().padding(Space.LG), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                LinkCardHeader(title, badge)
                content()
            }
        }
    }
}

@Composable
private fun LinkCardHeader(title: String, badge: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        if (badge.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(4.dp),
            ) {
                Text(
                    badge,
                    Modifier.padding(horizontal = Space.SM, vertical = Space.XS),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

/** 简洁档的分区界线：完整档靠卡片底色分界，不画线（与启动页侧栏同口径）。 */
@Composable
private fun SimpleSectionDivider() {
    Box(
        Modifier.fillMaxWidth().height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    )
}

@Composable
private fun LinkTabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            label,
            Modifier.padding(horizontal = Space.LG, vertical = Space.SM),
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LocalAddressRow(binding: LocalBinding, port: Int, onCopy: () -> Unit) {
    val strings = LocalUiStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                binding.withPort(port),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                // 副行说清这条地址是干什么用的。以前这里只会写「公网 IPv6」，补了公网 IPv4
                // 之后就会把一条 IPv4 说成 IPv6，所以改成按类型分开说。
                when (binding.kind) {
                    LocalBinding.Kind.LAN -> strings.linkLanSubtitle(binding.interfaceName)
                    LocalBinding.Kind.IPV6 -> strings[UiText.LINK_IPV6_ROW]
                    else -> strings[UiText.LINK_IPV4_ROW]
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(Space.MD))
        OutlinedButton(onClick = onCopy) { Text(strings[UiText.LINK_COPY_ADDR]) }
    }
}

@Composable
internal fun LinkHint(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
    )
}

/** 两个路径是不是同一处。用 canonicalFile 是为了「D:\\a\\b」和「D:\\a\\.\\b」认成同一处。 */
internal fun sameDir(a: String, b: String): Boolean = runCatching {
    File(a).canonicalFile == File(b).canonicalFile
}.getOrDefault(a.equals(b, ignoreCase = true))

/**
 * 「在线玩家」这一卡：谁在线上、把谁踢了。
 *
 * 为什么用 `list` 命令的文本回执而不是查协议：原版服务端没有「列玩家」的网络接口，
 * RCON 也只有命令这一条路。回执格式由 [ServerOnline] 解析（能单独测、认两种版本）。
 *
 * 只对自己开的服务端成立 —— 陶瓦联机的协议里没有成员表（见 `Terracotta`），
 * 别人的服务器也不可能给你踢人的权限。这一点在卡片里直说，不让用户以为是漏做了。
 */
@Composable
private fun OnlineCard(console: ServerConsoleState, runtime: ServerRuntime, uiMode: UiMode = UiMode.DEFAULT) {
    val strings = LocalUiStrings.current
    val scope = rememberCoroutineScope()
    var players by remember(console.dir) { mutableStateOf<List<String>>(emptyList()) }
    var max by remember(console.dir) { mutableStateOf<Int?>(null) }
    // 「已经问过 service 端一次」与「结果是空的」是两件事：前者才配说「没人在线」，
    // 后者（还没点刷新）说「没人在线」就是在编。
    var asked by remember(console.dir) { mutableStateOf(false) }
    var busy by remember(console.dir) { mutableStateOf(false) }
    var note by remember(console.dir) { mutableStateOf("") }

    suspend fun refresh(): Boolean {
        busy = true
        val result = runtime.send("list", strings)
        busy = false
        return when (result) {
            is CommandSend.Rcon -> when (val parsed = ServerOnline.parseList(result.reply)) {
                is OnlineParse.Ok -> {
                    players = parsed.players.names
                    max = parsed.players.max
                    asked = true
                    note = ""
                    true
                }
                OnlineParse.Empty -> {
                    note = strings[UiText.LINK_PLAYERS_EMPTY_REPLY]
                    false
                }
                is OnlineParse.Unknown -> {
                    note = strings.linkUnknownReply(parsed.reply)
                    false
                }
            }
            CommandSend.Stdin -> {
                note = strings[UiText.LINK_PLAYERS_STDIN]
                false
            }
            CommandSend.NotRunning -> {
                note = strings[UiText.LINK_PLAYERS_NOT_RUNNING]
                false
            }
            is CommandSend.Failed -> {
                note = strings.linkAskFailed(result.reason)
                false
            }
        }
    }

    suspend fun kick(name: String) {
        val command = ServerOnline.kickCommand(name)
        if (command == null) {
            note = strings.linkBadUsername(name)
            return
        }
        busy = true
        val result = runtime.send(command, strings)
        busy = false
        // 踢完立刻重问一次：踢没踢掉、还剩谁，看回执而不是猜。
        // 顺序不能反 —— refresh() 会改写 note，先写再看，成功与否都把「踢了谁」这句留下。
        val refreshed = refreshAfterKick { refresh() }
        val notice = kickNotice(name, result, strings)
        note = if (refreshed) notice else strings.linkRosterNote(notice)
    }

    LinkCard(
        title = strings[UiText.LINK_PLAYERS],
        badge = if (asked) strings.linkPlayerCountLine(players.size) else "",
        uiMode = uiMode,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            OutlinedButton(onClick = { scope.launch { refresh() } }, enabled = !busy) {
                Text(if (asked) strings[UiText.LINK_REFRESH] else strings[UiText.LINK_CHECK_ONLINE])
            }
            if (asked) {
                val shown = OnlinePlayers(players, max)
                Text(
                    shown.capacity(strings),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (asked && players.isEmpty()) {
            LinkHint(strings[UiText.LINK_NOBODY_ONLINE])
        }
        players.forEach { name ->
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                // 两下确认在别处用的是「点两次」；这里踢人不可撤销但代价小（对方能重连），
                // 所以只给一个明确的按钮，不搞二次确认。
                TextButton(onClick = { scope.launch { kick(name) } }, enabled = !busy) {
                    Text(strings[UiText.LINK_KICK])
                }
            }
        }
        if (note.isNotBlank()) LinkHint(note, error = true)
        Text(
            strings[UiText.LINK_KICK_NOTE],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 踢一个人之后的说法。
 *
 * 与 [commandNotice] 分开写：这条的读者关心的是「他断没断」，不是「命令送到哪条通道」。
 * 走标准输入时必须说清楚「发是发出去了，但没回执，不能确定踢掉」——
 * 服务端不确认，用户以为踢了、其实没踢，下一局还会看见那个人。
 */
internal fun kickNotice(
    name: String,
    result: CommandSend,
    strings: UiStrings = UiStringsZhCn,
): String = when (result) {
    is CommandSend.Rcon -> strings.linkKicked(name)
    CommandSend.Stdin -> strings.linkKickViaStdin(name)
    CommandSend.NotRunning -> strings.linkKickNotRunning(name)
    is CommandSend.Failed -> strings.linkKickFailed(result.reason)
}

private const val LINK_PREFS_FILE = "link-prefs.properties"

private data class LocalLinkPrefs(val port: String, val program: String)

private fun loadLinkPrefs(file: File?): LocalLinkPrefs {
    if (file == null) return LocalLinkPrefs("25565", " ")
    val props = runCatching {
        if (file.isFile) file.inputStream().use { Properties().apply { load(it) } } else Properties()
    }.getOrElse { Properties() }
    val port = props.getProperty("local.port").orEmpty().trim()
        .filter { it.isDigit() }
        .take(5)
        .takeIf { value -> value.toIntOrNull()?.let { it in 1..65535 } == true }
        ?: "25565"
    val program = props.getProperty("local.program").orEmpty().trim().ifBlank { " " }
    return LocalLinkPrefs(port, program)
}

private fun saveLinkPrefs(file: File, port: String, program: String) {
    runCatching {
        file.parentFile?.mkdirs()
        val props = Properties()
        props.setProperty("local.port", port)
        props.setProperty("local.program", program)
        file.outputStream().use { props.store(it, null) }
    }
}
