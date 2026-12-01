package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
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
import io.github.huang404yan.platypus.core.engine.diagnosis.NetworkDiagnosis
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.net.HostResolution
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
fun DiagnosticPage(backend: LauncherBackend? = null, initialGameRoot: String? = null) {
    var gameRoot by remember { mutableStateOf(initialGameRoot ?: defaultGameRoot()) }
    var runtimes by remember { mutableStateOf<List<JavaRuntime>>(emptyList()) }
    var detecting by remember { mutableStateOf(false) }
    var accounts by remember { mutableStateOf<List<StoredAccount>>(emptyList()) }
    var instances by remember { mutableStateOf(0) }
    var crash by remember { mutableStateOf<CrashReport?>(null) }
    var settingsPath by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var bundling by remember { mutableStateOf(false) }
    var netReport by remember { mutableStateOf(NetworkDiagnosis.Report(emptyList())) }
    var netBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun collect() {
        val root = parsePath(gameRoot)
        crash = withContext(Dispatchers.IO) { runCatching { CrashReports.read(root) }.getOrNull() }
        settingsPath = withContext(Dispatchers.IO) {
            runCatching { backend?.settings?.load()?.defaultGameRoot }.getOrNull().orEmpty()
        }
        instances = withContext(Dispatchers.IO) {
            runCatching { backend?.instances?.list()?.size ?: 0 }.getOrDefault(0)
        }
        accounts = withContext(Dispatchers.IO) {
            runCatching { backend?.accounts?.list() }.getOrNull().orEmpty()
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
            } catch (t: Throwable) {
                notice = "探测 Java 失败：" + (t.message ?: t.javaClass.simpleName)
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
            notice = "这个界面拿不到网络探测的实现，没法诊断。"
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
                        notice = "诊断被取消了。"
                        return@launch
                    }
                }
            }
            val proxy = withContext(Dispatchers.IO) { probe.proxyInfo() }
            netReport = NetworkDiagnosis.inspect(results, proxy, hosts)
            netBusy = false
            // 原始报错只在这里露一次：判据给的是「哪种坏法」，具体是哪个域名报了什么
            // 由 probe 的失败理由带着，贴到通知里比塞进结论更好找。
            notice = if (failures.isEmpty()) "网络诊断完成。" else failures.first()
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
            title = "把诊断包存到哪",
            suggestedName = DiagnosticBundle.suggestedName(),
            extension = "zip",
            startDir = root.takeIf { root.text.isNotBlank() },
        ) { notice = it } ?: return
        bundling = true
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val stored = runCatching { backend?.settings?.load() }.getOrNull()
                    val listed = runCatching { backend?.instances?.list() }.getOrNull().orEmpty()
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
                            accountLines = accounts.map { it.name + "（" + it.kind + "）" },
                            diagnosis = diagnosticLines(gameRoot, runtimes, accounts, instances, crash, settingsPath),
                        ),
                    )
                }
            }
            bundling = false
            outcome.fold(
                onSuccess = { result -> notice = "已导出 " + result.entries + " 个文件到 " + result.file.text },
                onFailure = { notice = "导出失败：" + (it.message ?: it.javaClass.simpleName) },
            )
        }
    }

    LaunchedEffect(gameRoot) {
        collect()
        detectJava()
    }

    val lines = diagnosticLines(gameRoot, runtimes, accounts, instances, crash, settingsPath) +
        networkDiagnosisLines(netReport)

    fun copyAll() {
        notice = shellNotice(
            copyText(backend?.systemShell, lines.joinToString("\n")),
            "已复制：粘到哪儿都行，聊天窗口、issue 都认这段文字。",
        )
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("诊断", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(
            "这一页只把排查要问的东西摆出来，不改任何东西。要报问题就把下面这段整个复制走。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { copyAll() }) { Text("复制诊断信息") }
            OutlinedButton(
                onClick = { scope.launch { collect(); detectJava() } },
                enabled = !detecting,
            ) { Text(if (detecting) "探测中…" else "重新收集") }
            OutlinedButton(
                onClick = { exportBundle() },
                enabled = !bundling,
            ) { Text(if (bundling) "打包中…" else "导出诊断包") }
        }
        NoticeFade(notice) { shown ->
            Text(
                shown,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        DiagCard("系统") {
            DiagLine("启动器", (if (Brand.isPreview) Brand.PREVIEW_NAME_ZH else Brand.NAME_ZH) + " " + Brand.version)
            DiagLine("系统", System.getProperty("os.name") + " " + System.getProperty("os.arch"))
            DiagLine("Java（启动器自己跑在）", System.getProperty("java.version") + " · " + System.getProperty("java.vendor"))
            DiagLine("用户目录", System.getProperty("user.home").orEmpty())
        }

        DiagCard("游戏目录") {
            DiagLine("根目录", gameRoot)
            DiagLine("这个目录是游戏目录吗", if (File(gameRoot.trim()).isDirectory) "是" else "不存在")
            DiagLine("已登记的版本", instances.toString() + " 个")
            if (settingsPath.isNotBlank()) DiagLine("设置里的默认目录", settingsPath)
        }

        DiagCard("Java 运行时") {
            if (runtimes.isEmpty()) {
                DiagLine("结果", if (detecting) "还在探测…" else "一个都没找到")
            } else {
                runtimes.forEach { runtime ->
                    DiagLine(
                        "Java " + runtime.majorVersion,
                        runtime.path + (runtime.vendor?.let { " · " + it } ?: "") +
                            (if (runtime.managed) " · 启动器托管" else ""),
                    )
                }
            }
        }

        DiagCard("网络") {
            DiagLine("结论", netReport.headline)
            if (netReport.findings.isNotEmpty()) DiagLine("计数", networkDiagnosisCounts(netReport))
            netReport.findings.forEach { finding ->
                val tint = when (finding.level) {
                    NetworkDiagnosis.Level.PROBLEM -> MaterialTheme.colorScheme.error
                    NetworkDiagnosis.Level.WARN -> MaterialTheme.colorScheme.tertiary
                    NetworkDiagnosis.Level.OK -> MaterialTheme.colorScheme.primary
                }
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        levelText(finding.level) + " · " + finding.title,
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
            ) { Text(if (netBusy) "诊断中…" else "开始诊断") }
            if (backend?.networkProbe == null) {
                Text(
                    "这个界面拿不到网络探测的实现，按钮先置灰。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        DiagCard("登录的账号") {
            if (accounts.isEmpty()) {
                DiagLine("结果", "没有登录过账号，启动时用离线身份")
            } else {
                accounts.forEach { account ->
                    DiagLine(
                        account.name + ("（" + account.kind + "）"),
                        if (account.isYggdrasil) account.serverUrl else account.uuid,
                    )
                }
            }
        }

        DiagCard("最近一次崩溃") {
            val found = crash
            if (found == null) {
                DiagLine("结果", "这个版本目录下没有 crash-reports")
            } else {
                DiagLine("文件", found.fileName)
                DiagLine("大小", formatBytes(found.bytes))
                if (found.description.isNotBlank()) DiagLine("Description", found.description)
                if (found.exception.isNotBlank()) DiagLine("第一个异常", found.exception)
                if (found.advice.isNotBlank()) DiagLine("结论", found.advice)
            }
        }

        Text("可以粘贴出去的版本", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            SelectionContainer {
                Text(
                    lines.joinToString("\n"),
                    Modifier.fillMaxWidth().padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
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
): List<String> {
    val out = mutableListOf<String>()
    out += "启动器：" + (if (Brand.isPreview) Brand.PREVIEW_NAME_ZH else Brand.NAME_ZH) + " " + Brand.version
    out += "系统：" + System.getProperty("os.name") + " " + System.getProperty("os.arch")
    out += "自带的 Java：" + System.getProperty("java.version") + "（" + System.getProperty("java.vendor") + "）"
    out += "游戏目录：" + gameRoot + if (File(gameRoot.trim()).isDirectory) "（存在）" else "（不存在）"
    if (settingsPath.isNotBlank()) out += "设置里的默认目录：" + settingsPath
    out += "已登记的版本：" + instances + " 个"
    if (runtimes.isEmpty()) {
        out += "找到的 Java：一个都没有"
    } else {
        runtimes.forEach { runtime ->
            out += "找到的 Java：" + runtime.majorVersion + " · " + runtime.path +
                (runtime.vendor?.let { " · " + it } ?: "") +
                (if (runtime.managed) " · 启动器托管" else "")
        }
    }
    if (accounts.isEmpty()) {
        out += "登录的账号：没有（用的是离线身份）"
    } else {
        accounts.forEach { account ->
            out += "登录的账号：" + account.name + "（" + account.kind + "）"
        }
    }
    if (crash == null) {
        out += "最近崩溃：没有 crash-reports"
    } else {
        out += "最近崩溃：" + crash.fileName +
            (crash.description.takeIf { it.isNotBlank() }?.let { " · " + it } ?: "") +
            (crash.exception.takeIf { it.isNotBlank() }?.let { " · " + it } ?: "")
        // 结论也要贴进去：别人看这段文字，最先想知道的不是异常类名，是「这人试过什么」。
        if (crash.advice.isNotBlank()) out += "崩溃结论：" + crash.advice
    }
    return out
}

@Composable
private fun DiagCard(title: String, content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun DiagLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
