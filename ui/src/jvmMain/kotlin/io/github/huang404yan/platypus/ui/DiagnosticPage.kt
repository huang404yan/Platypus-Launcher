package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.engine.task.TaskCenter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.engine.auth.StoredAccount
import io.github.huang404yan.platypus.core.engine.launch.CrashReport
import io.github.huang404yan.platypus.core.engine.launch.CrashReports
import io.github.huang404yan.platypus.core.engine.launch.DiagnosticBundle
import io.github.huang404yan.platypus.core.engine.launch.DiagnosticFacts
import io.github.huang404yan.platypus.core.engine.launch.LaunchRecord
import io.github.huang404yan.platypus.core.engine.diagnosis.NetworkDiagnosis
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.task.TaskFailure
import io.github.huang404yan.platypus.core.contract.net.HostResolution
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import io.github.huang404yan.platypus.core.engine.task.labelOf
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class DiagnosticSnapshot(
    val crash: CrashReport?,
    val settingsPath: String,
    val instanceCount: Int,
    val accounts: List<StoredAccount>,
    val failures: List<TaskFailure> = emptyList(),
)

private suspend fun <T> diagnosticOr(fallback: T, read: suspend () -> T): T =
    try {
        read()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        fallback
    }

internal suspend fun loadDiagnosticSnapshot(
    readCrash: suspend () -> CrashReport?,
    readSettingsRoot: suspend () -> String?,
    countInstances: suspend () -> Int,
    listAccounts: suspend () -> List<StoredAccount>,
    readFailures: suspend () -> List<TaskFailure> = { emptyList() },
): DiagnosticSnapshot = withContext(Dispatchers.IO) {
    DiagnosticSnapshot(
        crash = diagnosticOr<CrashReport?>(null, readCrash),
        settingsPath = diagnosticOr<String?>("", readSettingsRoot).orEmpty(),
        instanceCount = diagnosticOr(0, countInstances),
        accounts = diagnosticOr(emptyList(), listAccounts),
        failures = diagnosticOr(emptyList(), readFailures),
    )
}

/**
 * 诊断页（顶栏「更多 → 诊断」）。
 *
 * 存在的理由只有一个：用户来报「进不去游戏」的时候，能一次性把该问的东西
 * 抄成一段文字贴出来。所以在场的东西必须恰好是排查时要问的 ——
 * 系统与 Java 是什么、游戏目录与设置文件在哪、装了几个版本、登的是谁、
 * 最近一次崩在哪儿。**不在这里做「修复」按钮**：这一页只负责把事实摆出来，
 * 动手改东西的地方各有各的页面，混在一起会让人不敢点。
 */
@Composable
fun DiagnosticPage(
    backend: LauncherBackend? = null,
    initialGameRoot: String? = null,
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层加分隔线。默认完整档：未传即保持旧渲染。 */
    uiMode: UiMode = UiMode.FULL,
) {
    val strings = LocalUiStrings.current
    var gameRoot by remember { mutableStateOf(initialGameRoot ?: defaultGameRoot()) }
    var runtimes by remember { mutableStateOf<List<JavaRuntime>>(emptyList()) }
    var detecting by remember { mutableStateOf(false) }
    var accounts by remember { mutableStateOf<List<StoredAccount>>(emptyList()) }
    var instances by remember { mutableStateOf(0) }
    var crash by remember { mutableStateOf<CrashReport?>(null) }
    var launchHistory by remember { mutableStateOf<List<LaunchRecord>>(emptyList()) }
    val failures by TaskCenter.recentFailures.collectAsState()
    var settingsPath by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var bundling by remember { mutableStateOf(false) }
    var netReport by remember { mutableStateOf(NetworkDiagnosis.Report(emptyList())) }
    var netBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun collect() {
        val root = parsePath(gameRoot)
        val snapshot = loadDiagnosticSnapshot(
            readCrash = { CrashReports.read(root, strings = strings) },
            readSettingsRoot = { backend?.settings?.load()?.defaultGameRoot },
            countInstances = { backend?.instances?.list()?.size ?: 0 },
            listAccounts = { backend?.accounts?.list().orEmpty() },
        )
        crash = snapshot.crash
        settingsPath = snapshot.settingsPath
        instances = snapshot.instanceCount
        accounts = snapshot.accounts
        launchHistory = withContext(Dispatchers.IO) {
            runCancellableCatching { backend?.launchHistory?.load().orEmpty() }.getOrDefault(emptyList())
        }
    }

    fun detectJava() {
        val service = backend?.javaRuntimes ?: return
        if (detecting) return
        detecting = true
        scope.launch {
            runtimes = try {
                // 诊断页是「现在到底有什么」的地方，一律现探。
                service.detect(useCache = false)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                notice = strings.diagDetectFailed(t.message ?: t.javaClass.simpleName)
                emptyList()
            }
            detecting = false
        }
    }


    /**
     * 挨个解析下载会用到的几个域名，再把本机代理设置一起判一遍。
     *
     * 与「测速」分工不同：测速回答「哪条源此刻快」，这里回答「为什么一条都下不动」。
     * 解析本身会发 DNS 查询，所以要挪到 IO 线程；代理只读本机设置，不联网。
     */
    fun runNetworkDiagnosis() {
        val probe = backend?.networkProbe
        if (probe == null) {
            notice = strings[UiText.DIAG_NO_PROBE]
            return
        }
        if (netBusy) return
        netBusy = true
        scope.launch {
            val hosts = NetworkDiagnosis.DEFAULT_HOSTS
            val results = mutableListOf<HostResolution>()
            val failures = mutableListOf<String>()
            for (host in hosts) {
                when (val done = probe.resolve(host)) {
                    is Outcome.Ok -> results += done.value
                    is Outcome.Failed -> {
                        // 失败也要留一条记录，不然「一个都没解析出来」会被当成「还没测」。
                        results += HostResolution(host, emptyList(), 0L)
                        failures += done.reason.message
                    }
                    Outcome.Cancelled -> {
                        netBusy = false
                        notice = strings[UiText.DIAG_CANCELED]
                        return@launch
                    }
                }
            }
            val proxy = withContext(Dispatchers.IO) { probe.proxyInfo() }
            netReport = NetworkDiagnosis.inspect(results, proxy, hosts)
            netBusy = false
            // 原始报错只在这里露一次：判据给的是「哪种坏法」，具体是哪个域名报了什么
            // 由 probe 的失败理由带着，贴到通知里比塞进结论更好找。
            notice = if (failures.isEmpty()) strings[UiText.DIAG_NET_DONE] else failures.first()
        }
    }

    /**
     * 把排查要看的文件打成一个 zip。
     *
     * 与「复制诊断信息」是两条路：那段文字给「问一句就能答」的场合，zip 给「得看日志和崩溃报告」
     * 的场合。后者才是绝大多数进不去游戏的情况，而让用户自己在三个目录里翻文件，
     * 通常翻到第二个就放弃了。
     */
    fun exportBundle() {
        if (bundling) return
        val root = parsePath(gameRoot)
        val target = pickSaveFile(
            pickers = backend?.filePickers,
            title = strings[UiText.DIAG_SAVE_TITLE],
            suggestedName = DiagnosticBundle.suggestedName(),
            extension = "zip",
            startDir = root.takeIf { root.text.isNotBlank() },
            strings = strings,
        ) { notice = it } ?: return
        bundling = true
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCancellableCatching {
                    val stored = runCancellableCatching { backend?.settings?.load() }.getOrNull()
                    val listed = runCancellableCatching { backend?.instances?.list() }.getOrNull().orEmpty()
                    // 多个实例时挑最近玩过的那个：来报问题的几乎都是刚崩的那一个，
                    // 而诊断页这一层不知道用户刚才玩的是哪个。
                    val picked = listed.maxByOrNull { it.lastPlayedAt } ?: listed.firstOrNull()
                    DiagnosticBundle.write(
                        target,
                        DiagnosticFacts(
                            gameRoot = root,
                            settings = stored ?: LauncherSettings(),
                            instance = picked,
                            javaRuntimes = runtimes,
                            accountLines = accounts.map { strings.diagAccountName(it.name, it.kind) },
                            diagnosis = diagnosticLines(gameRoot, runtimes, accounts, instances, crash, settingsPath, strings, failures = TaskCenter.recentFailures.value, launchRecords = launchHistory),
                        ),
                        strings,
                    )
                }
            }
            bundling = false
            outcome.fold(
                onSuccess = { result -> notice = strings.diagExportDone(result.entries, result.file.text) },
                onFailure = { notice = strings.diagExportFailed(it.message ?: it.javaClass.simpleName) },
            )
        }
    }

    LaunchedEffect(gameRoot) {
        collect()
        detectJava()
    }

    val lines = diagnosticLines(gameRoot, runtimes, accounts, instances, crash, settingsPath, strings, failures = failures, launchRecords = launchHistory) +
        networkDiagnosisLines(netReport, strings)

    fun copyAll() {
        notice = shellNotice(
            copyText(backend?.systemShell, lines.joinToString("\n"), strings),
            strings[UiText.DIAG_COPY_DONE],
            strings,
        )
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Text(strings[UiText.DIAG_TITLE], style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(
            strings[UiText.DIAG_INTRO],
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
            Button(onClick = { copyAll() }) { Text(strings[UiText.DIAG_COPY]) }
            OutlinedButton(
                onClick = { scope.launch { collect(); detectJava() } },
                enabled = !detecting,
            ) { Text(if (detecting) strings[UiText.DIAG_COLLECTING] else strings[UiText.DIAG_RECOLLECT]) }
            OutlinedButton(
                onClick = { exportBundle() },
                enabled = !bundling,
            ) { Text(if (bundling) strings[UiText.DIAG_PACKING] else strings[UiText.DIAG_EXPORT]) }
        }
        NoticeFade(notice) { shown ->
            Text(
                shown,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        DiagCard(strings[UiText.DIAG_SECTION_SYSTEM], uiMode = uiMode) {
            DiagLine(strings[UiText.DIAG_LABEL_LAUNCHER], (if (Brand.isPreview) Brand.PREVIEW_NAME_ZH else Brand.NAME_ZH) + " " + Brand.version)
            DiagLine(strings[UiText.DIAG_SECTION_SYSTEM], System.getProperty("os.name") + " " + System.getProperty("os.arch"))
            DiagLine(strings[UiText.DIAG_LABEL_JAVA_SELF], System.getProperty("java.version") + " · " + System.getProperty("java.vendor"))
            DiagLine(strings[UiText.DIAG_LABEL_USER_HOME], System.getProperty("user.home").orEmpty())
        }

        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        DiagCard(strings[UiText.DIAG_SECTION_GAME_ROOT], uiMode = uiMode) {
            DiagLine(strings[UiText.DIAG_LABEL_ROOT], gameRoot)
            DiagLine(
                strings[UiText.DIAG_LABEL_IS_GAME_DIR],
                if (File(gameRoot.trim()).isDirectory) strings[UiText.DIAG_YES] else strings[UiText.DIAG_MISSING],
            )
            DiagLine(strings[UiText.DIAG_LABEL_INSTANCES], strings.diagCountValue(instances))
            if (settingsPath.isNotBlank()) DiagLine(strings[UiText.DIAG_LABEL_SETTINGS_ROOT], settingsPath)
        }

        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        DiagCard(strings[UiText.DIAG_SECTION_JAVA], uiMode = uiMode) {
            if (runtimes.isEmpty()) {
                DiagLine(
                    strings[UiText.DIAG_LABEL_RESULT],
                    if (detecting) strings[UiText.DIAG_DETECTING] else strings[UiText.DIAG_NONE_FOUND],
                )
            } else {
                runtimes.forEach { runtime ->
                    DiagLine(
                        "Java " + runtime.majorVersion,
                        strings.diagJavaValue(runtime.path, runtime.vendor.orEmpty(), runtime.managed),
                    )
                }
            }
        }

        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        DiagCard(strings[UiText.DIAG_SECTION_NET], uiMode = uiMode) {
            DiagLine(strings[UiText.DIAG_LABEL_HEADLINE], netReport.headline(strings))
            if (netReport.findings.isNotEmpty()) DiagLine(strings[UiText.DIAG_LABEL_COUNTS], networkDiagnosisCounts(netReport, strings))
            netReport.findings.forEach { finding ->
                val tint = when (finding.level) {
                    NetworkDiagnosis.Level.PROBLEM -> MaterialTheme.colorScheme.error
                    NetworkDiagnosis.Level.WARN -> MaterialTheme.colorScheme.tertiary
                    NetworkDiagnosis.Level.OK -> MaterialTheme.colorScheme.primary
                }
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(
                        levelText(finding.level, strings) + " · " + finding.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = tint,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        finding.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedButton(
                onClick = { runNetworkDiagnosis() },
                enabled = !netBusy && backend?.networkProbe != null,
            ) { Text(if (netBusy) strings[UiText.DIAG_NET_BUSY] else strings[UiText.DIAG_NET_START]) }
            if (backend?.networkProbe == null) {
                Text(
                    strings[UiText.DIAG_NET_UNAVAILABLE],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        DiagCard(strings[UiText.DIAG_SECTION_ACCOUNT], uiMode = uiMode) {
            if (accounts.isEmpty()) {
                DiagLine(strings[UiText.DIAG_LABEL_RESULT], strings[UiText.DIAG_ACCOUNT_NONE])
            } else {
                accounts.forEach { account ->
                    DiagLine(
                        strings.diagAccountName(account.name, account.kind),
                        if (account.isYggdrasil) account.serverUrl else account.uuid,
                    )
                }
            }
        }

        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        DiagCard(strings[UiText.DIAG_SECTION_CRASH], uiMode = uiMode) {
            val found = crash
            if (found == null) {
                DiagLine(strings[UiText.DIAG_LABEL_RESULT], strings[UiText.DIAG_CRASH_NONE])
            } else {
                DiagLine(strings[UiText.DIAG_LABEL_FILE], found.fileName)
                DiagLine(strings[UiText.DIAG_LABEL_SIZE], formatBytes(found.bytes))
                if (found.description.isNotBlank()) DiagLine(strings[UiText.DIAG_LABEL_DESCRIPTION], found.description)
                if (found.exception.isNotBlank()) DiagLine(strings[UiText.DIAG_LABEL_FIRST_EXCEPTION], found.exception)
                if (found.advice.isNotBlank()) DiagLine(strings[UiText.DIAG_LABEL_HEADLINE], found.advice)
            }
        }

        Text(strings[UiText.DIAG_PASTE_TITLE], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            SelectionContainer {
                Text(
                    lines.joinToString("\n"),
                    Modifier.fillMaxWidth().padding(Space.MD),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
        Spacer(Modifier.height(Space.SM))
    }
}

/**
 * 拼成一段能直接贴出去的纯文本。
 *
 * 单独抽成函数是为了它能被单测覆盖：这一段是用户唯一会复制走的东西，
 * 少了哪一行（比如忘了写 Java 主版本）就等于白问一轮。
 */
fun diagnosticLines(
    gameRoot: String,
    runtimes: List<JavaRuntime>,
    accounts: List<StoredAccount>,
    instances: Int,
    crash: CrashReport?,
    settingsPath: String,
    strings: UiStrings = UiStringsZhCn,
    failures: List<TaskFailure> = emptyList(),
    launchRecords: List<LaunchRecord> = emptyList(),
): List<String> {
    val out = mutableListOf<String>()
    val launcherName = if (Brand.isPreview) Brand.PREVIEW_NAME_ZH else Brand.NAME_ZH
    out += strings.diagLauncherLine(launcherName + " " + Brand.version)
    out += strings.diagSystemLine(System.getProperty("os.name") + " " + System.getProperty("os.arch"))
    out += strings.diagJavaSelfLine(
        System.getProperty("java.version"),
        System.getProperty("java.vendor"),
    )
    out += strings.diagGameRootLine(gameRoot, File(gameRoot.trim()).isDirectory)
    if (settingsPath.isNotBlank()) out += strings.diagSettingsRootLine(settingsPath)
    out += strings.diagInstancesLine(instances)
    if (runtimes.isEmpty()) {
        out += strings.diagJavaNoneLine()
    } else {
        runtimes.forEach { runtime ->
            out += strings.diagJavaLine(
                runtime.majorVersion.toString(),
                strings.diagJavaValue(runtime.path, runtime.vendor.orEmpty(), runtime.managed),
            )
        }
    }
    if (accounts.isEmpty()) {
        out += strings.diagAccountNoneLine()
    } else {
        accounts.forEach { account ->
            out += strings.diagAccountLine(account.name, account.kind)
        }
    }
    if (crash == null) {
        out += strings.diagCrashNoneLine()
    } else {
        out += strings.diagCrashLine(crash.fileName, crash.description, crash.exception)
        // 结论也要贴进去：别人看这段文字，最先想知道的不是异常类名，是「这人试过什么」。
        if (crash.advice.isNotBlank()) out += strings.diagCrashAdviceLine(crash.advice)
    }
    if (failures.isEmpty()) {
        out += strings.diagTaskFailuresNoneLine()
    } else {
        failures.asReversed().forEach { failure ->
            out += strings.diagTaskFailureLine(
                time = formatFailureTime(failure.atMillis),
                kind = failure.kind.labelOf(strings),
                title = failure.title,
                stage = failure.stage,
                message = failure.message,
                detail = listOfNotNull(
                    failure.cause?.takeIf { it.isNotBlank() },
                    failure.hint?.takeIf { it.isNotBlank() },
                ).joinToString(" · "),
            )
        }
    }
    launchRecords.takeLast(3).forEach { record ->
        out += strings.diagLaunchRecordLine(
            formatFailureTime(record.startedAtMillis),
            launchRecordSummary(record),
        )
    }
    return out
}

private fun formatLaunchSeconds(ms: Long): String =
    String.format(java.util.Locale.ROOT, "%.1fs", ms / 1000.0)

private fun launchRecordSummary(record: LaunchRecord): String {
    val loader = listOfNotNull(
        record.loader.takeIf { it.isNotBlank() },
        record.loaderVersion?.takeIf { it.isNotBlank() },
    ).joinToString(" ")
    return listOfNotNull(
        record.instanceName.ifBlank { record.instanceKey },
        record.gameVersion.ifBlank { "?" },
        loader.ifBlank { null },
        "Java " + record.javaMajor,
        record.memoryMb.toString() + " MB",
        "mods " + record.modCount,
        record.prepareMs?.let { "prepare " + formatLaunchSeconds(it) },
        if (record.reachedMenu) record.menuMs?.let { "menu " + formatLaunchSeconds(it) } ?: "menu" else "no menu",
        record.totalMs?.let { "total " + formatLaunchSeconds(it) } ?: "running",
        "exit " + (record.exitCode?.toString() ?: "-"),
    ).joinToString(" · ")
}

private fun formatFailureTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
}

@Composable
private fun DiagCard(title: String, uiMode: UiMode = UiMode.FULL, content: @Composable () -> Unit) {
    if (uiMode == UiMode.SIMPLE) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    } else {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                content()
            }
        }
    }
}

/** 简洁档的分区界线：完整档靠卡片底色分界，不画线（与 SettingsPage 同款，跨文件不可见只好各复制一份）。 */
@Composable
private fun SimpleSectionDivider() {
    Box(
        Modifier.fillMaxWidth().height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    )
}

@Composable
private fun DiagLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
        Text(
            label,
            Modifier.weight(0.36f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SelectionContainer {
            Text(value.ifBlank { "—" }, Modifier.weight(0.64f), style = MaterialTheme.typography.bodySmall)
        }
    }
}
