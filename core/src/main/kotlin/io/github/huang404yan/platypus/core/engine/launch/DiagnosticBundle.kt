package io.github.huang404yan.platypus.core.engine.launch

import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.JsonInstanceRepository
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.serialization.json.Json

/**
 * 打一个「诊断包」：把排查时要看的文件收进一个 zip，用户直接发过来就行。
 *
 * 为什么不是让用户自己找文件：崩溃报告在 `crash-reports/`、日志在 `logs/`、设置在同级的
 * `platypus/` 里，三处分散；而「哪个版本的目录」这件事只有启动器自己知道。让用户按说明
 * 一个个找过去，一半人找到第三个就放弃了。
 *
 * **包里不放令牌。** [LauncherSettings] 里有微软应用 ID 与 CurseForge key、`accounts.json`
 * 里有 refresh_token，这些一个都不能出去 —— 报告贴到公开 issue 上就等于泄露。
 * 所以设置是重新序列化的脱敏副本，账号只写「名字 + 类型」，原始 accounts.json 根本不读。
 *
 * 路径里的用户名也换掉（`<home>`）：路径泄漏的最常见后果是被认出是谁，
 * 而排查问题时这一层信息完全没用。
 */
object DiagnosticBundle {

    /** zip 里最多放这么多份日志，按修改时间从新到旧取。 */
    private const val MAX_LOG_FILES = 4

    /** 单个文本文件最多读这么多字节（从末尾读，日志与崩溃报告的重点都在尾部）。 */
    private const val MAX_TEXT_BYTES = 512L * 1024L

    /**
     * JWT 形状：三段 base64url 用点连起来，第三段可有可无（有的网关只回两段）。
     * 限定每段长度，免得把普通英文句子误判成令牌。
     */
    private val JWT = Regex("""eyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}(?:\.[A-Za-z0-9_-]{8,})?""")

    /** `Authorization: Bearer xxx` 里的那一段。 */
    private val BEARER = Regex("""(?i)(bearer\s+)("[^"]*"|'[^']*'|[A-Za-z0-9._~+/=-]{8,})""")

    /** 账号文件里加密后的那一格。 */
    private val SEALED = Regex("""sealed:[A-Za-z0-9+/=]{16,}""")

    /**
     * 带字段名的令牌：`"refreshToken":"..."`、`access_token=...`、`clientToken: "..."`。
     * 只认这几种名字 —— 泛化成「任何 key＝value」会把日志里的普通设置也抹掉。
     */
    private val NAMED_TOKEN = Regex(
        """(?i)("?(?:refresh_?token|access_?token|client_?token|session_?token|authorization)"?\s*[:=]\s*)("[^"]*"|'[^']*'|[^\s,;&)]+)""",
    )

    /** 打出来文件名里的时间戳格式，与日志导出一致。 */
    private val STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    /** 建议的文件名：`platypus-diag-20261121-143000.zip`。 */
    fun suggestedName(now: Long = System.currentTimeMillis()): String {
        val time = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(now), java.time.ZoneId.systemDefault())
        return "platypus-diag-" + time.format(STAMP) + ".zip"
    }

    /**
     * 打包。目标文件已存在就覆盖。
     *
     * @param target 写到哪
     * @param facts 要收进来的东西，见 [DiagnosticFacts]
     * @return 实际写了多少个条目、多少字节
     * @throws java.io.IOException 写不了（目录不存在、没权限）时抛给调用方去提示
     */
    fun write(
        target: FsPath,
        facts: DiagnosticFacts,
        strings: UiStrings = UiStringsZhCn,
    ): DiagnosticBundleResult {
        LocalFiles.makeDirs(LocalFiles.parsePath(target.text).parent ?: target)
        var entries = 0
        val out = LocalFiles.openOutput(target)
            ?: throw java.io.IOException(strings.diagBundleWriteFailed(target.text))
        ZipOutputStream(out.buffered()).use { zip ->
            fun putText(name: String, text: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(redact(text, facts.home).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                entries++
            }

            fun putFile(name: String, file: FsPath) {
                val text = readTail(file, strings) ?: return
                zip.putNextEntry(ZipEntry(name))
                zip.write(redact(text, facts.home).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                entries++
            }

            putText("README.txt", readme(strings))
            putText("system.txt", systemText(facts, strings))
            putText("diagnosis.txt", facts.diagnosis.joinToString(System.lineSeparator()))
            putText("settings-redacted.json", json.encodeToString(LauncherSettings.serializer(), facts.settings.redacted()))
            if (facts.accountLines.isNotEmpty()) {
                putText("accounts.txt", facts.accountLines.joinToString(System.lineSeparator()))
            }

            // 实例索引原样收：里面只有目录与名称，没有令牌，收原件才能看出用户手改过什么。
            val index = JsonInstanceRepository.defaultIndexFile(facts.gameRoot)
            if (LocalFiles.isFile(index)) putFile("instances.json", index)

            // 内存里那一份当前会话日志（界面持有着），比磁盘上的更新，先放进来。
            if (facts.sessionLogs.isNotEmpty()) {
                putText("logs/in-session.log", facts.sessionLogs.joinToString(System.lineSeparator()))
            }

            val instance = facts.instance
            if (instance != null) {
                val dir = LocalFiles.parsePath(instance.directory)
                // 版本 json：实例目录里以目录名命名的那一份，启动参数、库列表全在里面。
                val versionJson = dir.child(dir.name + ".json")
                if (LocalFiles.isFile(versionJson)) putFile("instance/" + versionJson.name, versionJson)

                val logs = LocalFiles.childrenOrEmpty(dir.child("logs"))
                    .filter { LocalFiles.isFile(it) && it.name.endsWith(".log", ignoreCase = true) }
                    .sortedByDescending { LocalFiles.lastModifiedOrZero(it) }
                    .take(MAX_LOG_FILES)
                logs.forEachIndexed { i, file -> putFile("logs/" + i + "-" + file.name, file) }

                val crash = CrashReports.latest(dir)
                if (crash != null) putFile("crash-reports/" + crash.name, crash)
            }
        }
        return DiagnosticBundleResult(target, entries, LocalFiles.sizeOrZero(target))
    }

    private fun readme(strings: UiStrings): String = buildString {
        appendLine(strings.diagBundleTitle)
        appendLine(strings.diagBundleGeneratedAt(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))))
        appendLine(strings.diagBundleVersion(Brand.version))
        appendLine()
        appendLine(strings.diagBundleContents)
        appendLine(strings.diagBundleEntryDiagnosis)
        appendLine(strings.diagBundleEntrySystem)
        appendLine(strings.diagBundleEntrySettings)
        appendLine(strings.diagBundleEntryInstances)
        appendLine(strings.diagBundleEntryLogs)
        appendLine(strings.diagBundleEntryCrashes)
        appendLine(strings.diagBundleEntryInstance)
        appendLine()
        appendLine(strings.diagBundleDeleted)
        appendLine(strings.diagBundleScanFirst)
    }

    private fun systemText(facts: DiagnosticFacts, strings: UiStrings): String = buildString {
        appendLine(strings.diagSysLauncher(Brand.version + (if (Brand.isPreview) strings.diagSysPreview else "")))
        appendLine(strings.diagSysSystem(System.getProperty("os.name") + " " + System.getProperty("os.arch")))
        appendLine(strings.diagSysOsVersion(System.getProperty("os.version")))
        appendLine(strings.diagSysBundledJava(System.getProperty("java.version") + " · " + System.getProperty("java.vendor")))
        appendLine(strings.diagSysCores(Runtime.getRuntime().availableProcessors()))
        appendLine(strings.diagSysMemory(Runtime.getRuntime().maxMemory() / 1024L / 1024L))
        appendLine(strings.diagSysGameRoot(facts.gameRoot.text))
        appendLine(strings.diagSysInstance(facts.instance?.let { it.name + " · " + it.directory } ?: strings.diagSysNoInstance))
        appendLine()
        appendLine(strings.diagSysJavaFound)
        if (facts.javaRuntimes.isEmpty()) {
            appendLine(strings.diagSysJavaNone)
        } else {
            facts.javaRuntimes.forEach { runtime ->
                appendLine(strings.diagSysJavaRow(runtime.majorVersion, runtime.path, runtime.vendor, runtime.managed))
            }
        }
    }

    /** 从末尾读一段，够排查用；整份几十 MB 的日志塞进包里没有意义。读不出来返回 null。 */
    private fun readTail(file: FsPath, strings: UiStrings = UiStringsZhCn): String? = runCatching {
        val length = LocalFiles.sizeOrZero(file)
        if (length <= MAX_TEXT_BYTES) {
            (LocalFiles.readText(file) as? Outcome.Ok)?.value ?: return@runCatching null
        } else {
            val start = length - MAX_TEXT_BYTES
            val text = java.io.RandomAccessFile(file.text, "r").use { raf ->
                raf.seek(start)
                val buffer = ByteArray(MAX_TEXT_BYTES.toInt())
                raf.readFully(buffer)
                String(buffer, Charsets.UTF_8)
            }
            strings.diagTailOmitted(start / 1024) + System.lineSeparator() + text
        }
    }.getOrNull()

    /** 把本机用户目录换成 `<home>`，别让路径说出这是谁。两种分隔符都换一遍。 */
    /**
     * 把「不该发出去的东西」从一段文本里抹掉。
     *
     * 这里做两件事：
     * 1. 路径里的用户名换成 `<home>`；
     * 2. 抹掉长得像令牌的串 —— 日志正文有时候会把请求头、响应体、异常信息整段打出来，
     *    账号令牌就这么跟着进了包。**这一条是兜底，不是主要防线**：真令牌本来就不该被
     *    打到日志里，这里只是保证「万一打出来了」也不会随包发出去。
     *
     * 顺序有讲究：先抹令牌再换 home。反过来也没错，只是令牌正则里有 `Bearer\s+`，
     * 路径不会被它吃掉，先抹令牌能少扫一遍长路径。
     */
    private fun redact(text: String, home: String): String {
        val scrubbed = text
            // JWT：三段 base64url，用点连起来。微软的 access_token 与很多网关的令牌都是这个形状。
            .replace(JWT, "<token>")
            // Bearer 后面的串（可能带引号），保留前面那个词，读起来还知道这里原本是认证头。
            .replace(BEARER) { it.groupValues[1] + "<token>" }
            // 自家账号文件里那一格密文；包发出去也不该带着它。
            .replace(SEALED, "<token>")
            // JSON / 查询串里的字段名 ＋ 值：只换值，字段名留着，看日志的人还知道漏了什么。
            .replace(NAMED_TOKEN) { it.groupValues[1] + "<token>" }
        if (home.isBlank()) return scrubbed
        return scrubbed
            .replace(home.replace('\\', '/'), "<home>")
            .replace(home, "<home>")
    }
}

/**
 * 打一个诊断包要用到的事实。
 *
 * 全部由界面侧收集后传进来，不让这个包自己去读设置 / 探测 Java：
 * 界面已经把那些东西读好了，这里再读一遍只会在两边不一致时更难查。
 */
data class DiagnosticFacts(
    val gameRoot: FsPath,
    val settings: LauncherSettings,
    val instance: Instance? = null,
    val javaRuntimes: List<JavaRuntime> = emptyList(),
    /** 账号摘要，形如「Steve（微软）」。**只写名字与类型**，不要塞令牌。 */
    val accountLines: List<String> = emptyList(),
    /** 界面「诊断」页那段能直接贴走的文字，原样进包。 */
    val diagnosis: List<String> = emptyList(),
    /** 当前会话还没落盘的日志（界面内存里那一份），有就放进包。 */
    val sessionLogs: List<String> = emptyList(),
) {
    /** 用户目录，用来把路径里的用户名换掉。 */
    val home: String get() = System.getProperty("user.home").orEmpty()
}

/** 打包结果。[entries] 是写进去的条目数，界面用它说一句「收了 N 个文件」。 */
data class DiagnosticBundleResult(val file: FsPath, val entries: Int, val bytes: Long)

/**
 * 脱敏副本：微软应用 ID 与 CurseForge key 清空。
 *
 * 单独抽出来是为了能被单测覆盖 —— 这两个字段是「漏一个就等于把别人的应用身份
 * 发给全世界」，必须有一条断言钉住。
 */
internal fun LauncherSettings.redacted(): LauncherSettings = copy(
    microsoftClientId = "",
    curseForgeApiKey = "",
)
