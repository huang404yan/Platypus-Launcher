import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.maven.MavenModule
import org.gradle.maven.MavenPomArtifact

plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.android.application) apply false
}

allprojects {
    group = "io.github.huang404yan.platypus"
    version = "0.8.0-preview.28"
}

// compose 插件在 Windows 上会注册 downloadWix（去 GitHub 下 WiX，只给 Msi 用）。
// 打 Msi 之外的产物时用 -PskipWix 跳过，避免没有外网的机器卡在这里。
if (project.hasProperty("skipWix")) {
    tasks.matching { it.name.contains("Wix") }.configureEach { enabled = false }

    // 关掉自动下载后，compose 插件打 Msi 仍会固定去 <root>/build/wix311 找 candle.exe / light.exe。
    // 这里把本机已经装好的 WiX 复制进去，让 -PskipWix 也能出 msi，且 clean 之后能自动重建：
    //   1) 显式 -PwixDir=<dir>（给 wix314 这种整包目录或它的 bin 都可以）
    //   2) 环境变量 PLATYPUS_WIX_DIR
    //   3) PATH 里能找到 candle.exe 时，跟着它找回去
    // 只复制、不安装、不联网；目标在 build/ 下（已 gitignore），WiX 本体永远不进仓库。
    val wixTarget = layout.buildDirectory.dir("wix311").get().asFile
    wixTarget.mkdirs()

    fun resolveWixSource(): File? {
        val explicit = (project.findProperty("wixDir") as String?)
            ?: System.getenv("PLATYPUS_WIX_DIR")
        if (!explicit.isNullOrBlank()) {
            val dir = file(explicit)
            // 允许直接指 wix314 整包：真正放 candle.exe 的是它下面的 bin/。
            val actual = if (File(dir, "candle.exe").isFile) dir else File(dir, "bin")
            if (File(actual, "candle.exe").isFile) return actual
            logger.warn("[wix] 指定的目录里没有 candle.exe：{}", actual)
            return null
        }
        return System.getenv("PATH").orEmpty()
            .split(File.pathSeparator)
            .map { File(it, "candle.exe") }
            .firstOrNull { it.isFile }
            ?.parentFile
    }

    val wixSource = resolveWixSource()
    val wixReady = File(wixTarget, "candle.exe").isFile && File(wixTarget, "light.exe").isFile
    when {
        // 已经手工铺好（或上一次已复制）就以现有为准，避免每次 clean 后重复复制 117M。
        wixReady -> logger.lifecycle("[wix] 复用已有 {}（candle.exe / light.exe 就位）", wixTarget.absolutePath)
        wixSource != null -> {
            logger.lifecycle("[wix] 从 {} 复制 WiX 到 {}", wixSource.absolutePath, wixTarget.absolutePath)
            wixSource.copyRecursively(wixTarget, overwrite = true)
            logger.lifecycle("[wix] 复制完成：candle.exe={}", File(wixTarget, "candle.exe").isFile)
        }
        else ->
            logger.lifecycle(
                "[wix] 未找到可用的 WiX：需要 msi 时传 -PwixDir=<dir> 或设环境变量 PLATYPUS_WIX_DIR；" +
                    "只用 createDistributable 出 app-image 时不需要 WiX",
            )
    }
}

// ---- 模块边界与长任务作用域（docs/67 §八 第 4、5 条，挂在各模块的 check 上） ----
//
// 桌面线（ui + app-desktop）与移动线（androidApp）是两条独立的线：各有各的看板、各有各的
// 界面代码，谁也不许 import 谁。一旦互相引用，任何一端改接口另一端都得跟着改，
// 「先做桌面、移动暂停」这个约定就名存实亡了。
// core 是两边共用的底盘，它更不能反过来依赖任何界面层 —— 那是分层的地基。
//
// 这些规矩靠人记必然失守（一次「先把那个函数拿来用」就破窗），所以写成任务。
// 与 :core 的 checkContractBoundaries 分工：那个管契约层自身的形状，这个管模块之间
// 的引用方向，以及「长任务的 CoroutineScope 只许一处」这条收口。
val checkLayerBoundaries = tasks.register("checkLayerBoundaries") {
    group = "verification"
    description = "桌面线与移动线不许互相 import，界面层不许被 core 反引，长任务作用域只许一处"

    val scanned = listOf("core", "ui", "app-desktop", "androidApp")
    inputs.files(scanned.map { fileTree(it) { include("src/**/*.kt") } })

    doLast {
        // 三条方向规矩：Triple(哪条线, 扫哪些模块, 禁止的 import 前缀 到 人话说明)
        val rules = listOf(
            Triple(
                "桌面线（ui / app-desktop）",
                listOf("ui", "app-desktop"),
                listOf(
                    "io.github.huang404yan.platypus.launcher." to "移动线（androidApp）的包",
                    "android." to "安卓平台",
                ),
            ),
            Triple(
                "移动线（androidApp）",
                listOf("androidApp"),
                listOf(
                    "io.github.huang404yan.platypus.ui." to "桌面线（:ui）的包",
                    "io.github.huang404yan.platypus.desktop." to "桌面端组装根",
                ),
            ),
            Triple(
                "core",
                listOf("core"),
                listOf(
                    "io.github.huang404yan.platypus.ui." to "桌面界面",
                    "io.github.huang404yan.platypus.desktop." to "桌面端组装根",
                    "io.github.huang404yan.platypus.launcher." to "移动线",
                ),
            ),
        )
        val problems = mutableListOf<String>()

        for ((who, modules, forbidden) in rules) {
            for (module in modules) {
                val srcRoot = file(module).resolve("src")
                if (!srcRoot.isDirectory) continue
                srcRoot.walkTopDown()
                    .filter { it.isFile && it.name.endsWith(".kt") && it.path.contains("${File.separator}src${File.separator}") }
                    .forEach { source ->
                        val rel = source.relativeTo(rootProject.projectDir).invariantSeparatorsPath
                        source.readLines().forEachIndexed { index, line ->
                            val trimmed = line.trim()
                            if (!trimmed.startsWith("import ")) return@forEachIndexed
                            for ((prefix, what) in forbidden) {
                                if (!trimmed.startsWith("import $prefix")) continue
                                problems += "[$who 引用了$what] $rel:${index + 1}  $trimmed"
                            }
                        }
                    }
            }
        }

        // 第四条：长任务的 CoroutineScope 只许一处，那一处是 core 的 DefaultTaskRunner。
        // 界面层的终点是 0 处：服务端控制台的 ServerRuntime 已于 2026-11-29 搬进 core/engine/server/，
        // 原先给 ui/ServerConsole.kt 的那条豁免随之作废——留着它等于给「再搬一个作用域回来」开口子。
        val scopeAllowed = emptySet<String>()
        val uiMain = file("ui/src/jvmMain/kotlin")
        if (uiMain.isDirectory) {
            uiMain.walkTopDown()
                .filter { it.isFile && it.name.endsWith(".kt") }
                .forEach { source ->
                    val rel = source.relativeTo(rootProject.projectDir).invariantSeparatorsPath
                    if (rel in scopeAllowed) return@forEach
                    source.readLines().forEachIndexed { index, line ->
                        if (!line.contains("CoroutineScope(SupervisorJob")) return@forEachIndexed
                        problems += "[长任务作用域多了一处] $rel:${index + 1}  " + line.trim()
                    }
                }
        }

        if (problems.isNotEmpty()) {
            throw GradleException(
                "模块边界被破坏（" + problems.size + " 处）：\n" + problems.joinToString("\n") +
                    "\n\n桌面线与移动线是两条独立的线，共享能力请放进 core 并写成接口；" +
                    "长任务请走 core 的 TaskRunner（桌面经 TaskCenter、安卓经 AndroidTasks），" +
                    "不要在页面里另开 CoroutineScope。详见 docs/67 §五与 §八。",
            )
        }
        logger.lifecycle("[layer] 检查通过：桌面线与移动线互不引用，界面层一处长任务作用域都没有")
    }
}

// 协程 builder 的尾随 lambda 是 suspend 上下文：非 suspend 函数里传进去的 catch / runCatching 一样能吞取消。
// 只认同一行里的 builder 调用（参数可同行），多行参数签名不在行级扫描范围内。
val coroutineLambdaStart = Regex("""\b(launch|async|withContext|coroutineScope|supervisorScope|flow|channelFlow|callbackFlow|produce|actor|runBlocking|LaunchedEffect)\b[^{};\n]*\{""")

fun coroutineLambdaRanges(lines: List<String>): List<IntRange> {
    val ranges = mutableListOf<IntRange>()
    val declarationHead = Regex("""^\s*(?:(?:private|internal|public|protected|override|open|operator|inline|tailrec|external|suspend|abstract|actual|expect)\s+)*fun\s+(?:<[^>]+>\s*)?(?:[\w.]+\.)?(?:launch|async|withContext|coroutineScope|supervisorScope|flow|channelFlow|callbackFlow|produce|actor|runBlocking|LaunchedEffect)\s*\(""")
    for (i in lines.indices) {
        // 函数名恰好叫 launch / flow 的声明头不是 lambda 调用
        if (declarationHead.containsMatchIn(lines[i])) continue
        val match = coroutineLambdaStart.find(lines[i]) ?: continue
        val open = lines[i].indexOf('{', match.range.first)
        if (open < 0) continue
        var depth = 0
        var end = -1
        var j = i
        while (j < lines.size && end < 0) {
            val segment = if (j == i) lines[j].substring(open) else lines[j]
            for (c in segment) {
                if (c == '{') depth++
                else if (c == '}') {
                    depth--
                    if (depth == 0) { end = j; break }
                }
            }
            j++
        }
        if (end >= 0) ranges += i..end
    }
    return ranges
}

// 注释与字符串字面量先抹成空格（保留换行）：扫描取消/runCatching 时不能把注释里的字形当调用。
fun sanitizeKotlinSource(text: String): String {
    val out = StringBuilder(text.length)
    var i = 0
    var state = 0 // 0 代码，1 行注释，2 块注释（可嵌套），3 原始字符串，4 字符串，5 字符
    var blockDepth = 0
    while (i < text.length) {
        val c = text[i]
        val two = if (i + 1 < text.length) text.substring(i, i + 2) else ""
        val three = if (i + 2 < text.length) text.substring(i, i + 3) else ""
        if (state == 0) {
            when {
                two == "//" -> { out.append("  "); i += 2; state = 1 }
                two == "/*" -> { out.append("  "); i += 2; state = 2; blockDepth = 1 }
                three == "\"\"\"" -> { out.append("   "); i += 3; state = 3 }
                c == '"' -> { out.append(' '); i += 1; state = 4 }
                c == '\'' -> { out.append(' '); i += 1; state = 5 }
                else -> { out.append(c); i += 1 }
            }
        } else if (state == 1) {
            if (c == '\n') state = 0
            out.append(if (c == '\n') c else ' ')
            i += 1
        } else if (state == 2) {
            when {
                two == "/*" -> { out.append("  "); i += 2; blockDepth += 1 }
                two == "*/" -> {
                    out.append("  "); i += 2; blockDepth -= 1
                    if (blockDepth == 0) state = 0
                }
                else -> { out.append(if (c == '\n') c else ' '); i += 1 }
            }
        } else if (state == 3) {
            if (three == "\"\"\"") { out.append("   "); i += 3; state = 0 }
            else { out.append(if (c == '\n') c else ' '); i += 1 }
        } else {
            val quote = if (state == 4) '"' else '\''
            if (c == '\\') {
                out.append(' ')
                if (i + 1 < text.length) {
                    out.append(if (text[i + 1] == '\n') '\n' else ' ')
                    i += 2
                } else i += 1
            } else if (c == quote) { out.append(' '); i += 1; state = 0 }
            else if (c == '\n') { out.append(c); i += 1; state = 0 }
            else { out.append(' '); i += 1 }
        }
    }
    return out.toString()
}
// ---- suspend 上下文里的取消必须放行（docs/67 §三 的机器化，2026-11-24） ----
//
// Outcome 把「取消」单独立成一态，前提是取消信号能一路冒到最上面。可 Kotlin 里
// catch (e: Exception) 会连 CancellationException 一起吞掉，于是用户点了取消，
// 界面收到的却是一句「下载中断」「装 Forge 失败」—— 这正是「点取消没反应」的老病根。
//
// 规矩只有一条：suspend 函数里的 catch (e: Exception|Throwable)，要么前面已经有
// catch (e: CancellationException) { throw e }，要么块里自己把取消重抛出去。
//
// 扫的是四个模块的主源码：core、ui（KMP，主源码在 src/jvmMain）、app-desktop、androidApp。
// 一开始只扫 core，2026-11-28 扩到端上 —— 取消被吞这件事不分层，端上吞了取消一样是
// 「用户点了取消，界面弹一个红色失败」。扩开当场就抓到 ui 里三处真漏（见 docs/67 §八）。
val checkCancellationSafety = tasks.register("checkCancellationSafety") {
    group = "verification"
    description = "suspend 上下文里的 catch (Exception) 必须先把取消放行"

    // 测试不扫 —— 测试里造异常是常态。
    val scanned = listOf("core", "ui", "app-desktop", "androidApp")
    inputs.files(scanned.map { fileTree(it) { include("src/**/*.kt") } })

    doLast {
        val catchHead = Regex("""^\s*}?\s*catch\s*\(\s*(\w+)\s*:\s*([\w.]+)\s*\)""")
        // 修饰符可以任意组合、任意顺序（override suspend fun / private inline suspend fun 都合法），
        // 所以这里必须把 suspend 也算进可重复的那一组 —— 漏了它，本任务会对九成代码判「不是 suspend」而空转。
        val funHead = Regex("""^\s*(?:(?:private|internal|public|protected|override|open|operator|inline|tailrec|external|suspend|abstract|actual|expect)\s+)*fun\s""")
        val typeHead = Regex("""^\s*(?:(?:private|internal|public|abstract|open|data|sealed|enum|annotation)\s+)*(class|object|interface)\s""")
        val separator = File.separator
        val testPath = "${separator}src${separator}test${separator}"
        val jvmTestPath = "${separator}src${separator}jvmTest${separator}"
        // 安卓的单测在 src/test，桌面与 core 也是；ui 的 KMP 测试在 src/jvmTest。
        fun isTest(p: String) = p.contains(testPath) || p.contains(jvmTestPath)
        val problems = mutableListOf<String>()

        // 从 catch 行数到它那一对花括号闭合的行号。行内字符串里的花括号极少见，够用了。
        fun blockClose(lines: List<String>, start: Int): Int {
            var depth = 0
            var opened = false
            var i = start
            while (i < lines.size) {
                var text = lines[i]
                if (i == start) {
                    val at = text.indexOf('{', text.indexOf(')'))
                    if (at >= 0) text = text.substring(at)
                }
                depth += text.count { it == '{' } - text.count { it == '}' }
                if (text.contains('{')) opened = true
                if (opened && depth <= 0) return i
                i++
            }
            return lines.size - 1
        }

        fun indentOf(lines: List<String>, line: Int): Int =
            lines[line].indexOfFirst { c -> c != ' ' }

        for (module in scanned) {
            val srcRoot = file(module).resolve("src")
            if (!srcRoot.isDirectory) continue
            srcRoot.walkTopDown()
                .filter { it.isFile && it.name.endsWith(".kt") }
                // 主源码可以是 src/main、src/jvmMain（ui 是 KMP 结构）—— 排除测试目录比枚举主源码目录稳。
                .filter { !isTest(it.path) }
                .forEach { source ->
                    val rel = source.relativeTo(rootProject.projectDir).invariantSeparatorsPath
                    val lines = sanitizeKotlinSource(source.readText()).split("\n")
                    val lambdaRanges = coroutineLambdaRanges(lines)
                    val catches = lines.mapIndexedNotNull { index, line ->
                        val hit = catchHead.find(line) ?: return@mapIndexedNotNull null
                        Triple(index, hit.groupValues[1], hit.groupValues[2].substringAfterLast('.'))
                    }
                    val closes = catches.associate { (index, _, _) -> index to blockClose(lines, index) }

                    catches.forEachIndexed { position, caught ->
                        val index = caught.first
                        val variable = caught.second
                        val type = caught.third
                        if (type != "Exception" && type != "Throwable") return@forEachIndexed

                        // 顺着同一条 catch 链往回找。
                        // 链式写法长这样：前一个 catch 的块体结束后，紧接着一行 "} catch (...)"。
                        // 所以判据是「这一行以 } 开头 + 缩进相同 + 两行之间全是更深的缩进」，
                        // 而不是拿块结束行去比 —— 块结束行本身会因为紧跟的 } 提前归零，比不准。
                        var guarded = false
                        var cursor = position - 1
                        var chainLine = index
                        while (cursor >= 0) {
                            val prevIndex = catches[cursor].first
                            if (!lines[chainLine].trim().startsWith("}")) break
                            if (prevIndex >= chainLine) break
                            val indent = indentOf(lines, chainLine)
                            if (indent < 0 || indentOf(lines, prevIndex) != indent) break
                            val inBetween = (prevIndex + 1 until chainLine).filter { lines[it].isNotBlank() }
                            // 中间不该出现同缩进或更浅的语句：那样说明这是另一个 try 的 catch，不是同一条链
                            if (inBetween.any { indentOf(lines, it) >= 0 && indentOf(lines, it) <= indent }) break
                            if (catches[cursor].third == "CancellationException") guarded = true
                            chainLine = prevIndex
                            cursor--
                        }
                        val body = lines.subList(index, closes.getValue(index) + 1).joinToString("\n")
                        if (!guarded && body.contains("throw " + variable)) guarded = true
                        if (guarded) return@forEachIndexed

                        // suspend 函数里的 catch 要放行取消；非 suspend 函数里，若它写在协程 builder 的
                        // lambda 中（launch / withContext / LaunchedEffect 等），lambda 内仍是 suspend
                        // 上下文，同样要放行。定义在 lambda 里的局部非 suspend 函数不算。
                        var suspendFun = false
                        var funIndex = -1
                        var probe = index - 1
                        while (probe >= 0) {
                            val text = lines[probe]
                            if (funHead.containsMatchIn(text) && !text.trim().startsWith("//")) {
                                funIndex = probe
                                suspendFun = text.contains("suspend")
                                break
                            }
                            if (typeHead.containsMatchIn(text)) break
                            probe--
                        }
                        val inCoroutineLambda = lambdaRanges.any { index in it && (funIndex < 0 || funIndex <= it.first) }
                        if (!suspendFun && !inCoroutineLambda) return@forEachIndexed

                        problems += rel + ":" + (index + 1) + "  这个 catch (" + variable + ": " + type + ") 会吞掉取消"
                    }
                }
        }

        if (problems.isNotEmpty()) {
            throw GradleException(
                "有 " + problems.size + " 处 catch 会吞掉取消：\n" + problems.joinToString("\n") +
                    "\n\n取消不是失败：在 catch (x: Exception) 前面补一行 " +
                    "catch (x: CancellationException) { throw x }，或者把取消原样重抛出去。理由见 docs/67 第三节。",
            )
        }
        logger.lifecycle("[cancel] 检查通过：四个模块（core / ui / app-desktop / androidApp）里 suspend 的 catch 都先把取消放行了")
    }
}

// ---- suspend 函数里的 runCatching 必须在册（2026-12-23 B3） ----
// runCatching 会把 CancellationException 当普通 Throwable 装进 Result：用户取消后，
// 调用方拿到的是 null / 空表 / 失败，下一步还会被当成普通错误展示。普通函数里的纯本地
// runCatching 碰不到协程取消，所以这里只冻结「最近一层函数声明带 suspend」的现有调用点：
// 新增未登记点直接红，修掉后要从基线删账，否则按过期条目报错。
// 2026-12-30 起也认协程 builder 的 lambda（launch / async / withContext / LaunchedEffect 等）：
// 非 suspend 函数里传进去的 lambda 仍是 suspend 上下文。定义在 lambda 里的局部非 suspend 函数不算。
// 已知边界：行级扫描、不是 AST；多行参数签名的 builder 调用看不到。
val checkRunCatchingSafety = tasks.register("checkRunCatchingSafety") {
    group = "verification"
    description = "suspend 上下文（suspend 函数或协程 lambda）里的 runCatching 会吞取消：现存点登记在基线，新增或过期条目都会失败"

    val scannedModules = listOf("core", "ui", "app-desktop", "androidApp")
    inputs.files(scannedModules.map { fileTree(it) { include("src/**/*.kt") } })
    val baseline = layout.projectDirectory.file("gradle/runCatching-baseline.txt")
    inputs.file(baseline)

    doLast {
        val baselineFile = baseline.asFile
        if (!baselineFile.isFile) {
            throw GradleException("缺少 runCatching 基线文件：" + baselineFile.absolutePath)
        }
        val keySeparator = " :: "
        fun normalized(text: String): String = text.trim().replace(Regex("""\s+"""), " ")

        val baselineLines = baselineFile.readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
        val malformed = baselineLines.filter {
            val parts = it.split(keySeparator, limit = 3)
            parts.size != 3 || parts.any { part -> part.isBlank() }
        }
        if (malformed.isNotEmpty()) {
            throw GradleException(
                "runCatching 基线格式不对（每行应为 <相对路径> :: <函数名> :: <归一化行片段>）：" + "\n" +
                    malformed.joinToString("\n"),
            )
        }
        val baselineCounts = baselineLines.groupingBy { it }.eachCount()

        fun sanitizeKotlin(text: String): String {
            val out = StringBuilder(text.length)
            var i = 0
            var state = 0 // 0 代码，1 行注释，2 块注释（Kotlin 允许嵌套），3 原始字符串，4 字符串，5 字符
            var blockDepth = 0
            while (i < text.length) {
                val c = text[i]
                val two = if (i + 1 < text.length) text.substring(i, i + 2) else ""
                val three = if (i + 2 < text.length) text.substring(i, i + 3) else ""
                if (state == 0) {
                    when {
                        two == "//" -> { out.append("  "); i += 2; state = 1 }
                        two == "/*" -> { out.append("  "); i += 2; state = 2; blockDepth = 1 }
                        three == "\"\"\"" -> { out.append("   "); i += 3; state = 3 }
                        c == '"' -> { out.append(' '); i += 1; state = 4 }
                        c == '\'' -> { out.append(' '); i += 1; state = 5 }
                        else -> { out.append(c); i += 1 }
                    }
                } else if (state == 1) {
                    if (c == '\n') state = 0
                    out.append(if (c == '\n') c else ' ')
                    i += 1
                } else if (state == 2) {
                    when {
                        two == "/*" -> { out.append("  "); i += 2; blockDepth += 1 }
                        two == "*/" -> {
                            out.append("  "); i += 2; blockDepth -= 1
                            if (blockDepth == 0) state = 0
                        }
                        else -> { out.append(if (c == '\n') c else ' '); i += 1 }
                    }
                } else if (state == 3) {
                    if (three == "\"\"\"") { out.append("   "); i += 3; state = 0 }
                    else { out.append(if (c == '\n') c else ' '); i += 1 }
                } else {
                    val quote = if (state == 4) '"' else '\''
                    if (c == '\\') {
                        out.append(' ')
                        if (i + 1 < text.length) {
                            out.append(if (text[i + 1] == '\n') '\n' else ' ')
                            i += 2
                        } else i += 1
                    } else if (c == quote) { out.append(' '); i += 1; state = 0 }
                    else if (c == '\n') { out.append(c); i += 1; state = 0 }
                    else { out.append(' '); i += 1 }
                }
            }
            return out.toString()
        }

        val funHead = Regex("""^\s*(?:(?:private|internal|public|protected|override|open|operator|inline|tailrec|external|suspend|abstract|actual|expect)\s+)*fun\s""")
        val typeHead = Regex("""^\s*(?:(?:private|internal|public|abstract|open|data|sealed|enum|annotation|value|inner)\s+)*(?:class|object|interface)\s""")
        val funName = Regex("""\bfun\s+(?:<[^>]+>\s*)?(?:\w+\.)?(\w+)\s*\(""")
        val suspendWord = Regex("""\bsuspend\b""")
        val runCatchingWord = Regex("""\brunCatching\b""")
        val separator = File.separator
        val testPath = separator + "src" + separator + "test" + separator
        val jvmTestPath = separator + "src" + separator + "jvmTest" + separator
        fun isTest(p: String) = p.contains(testPath) || p.contains(jvmTestPath)

        val current = linkedMapOf<String, MutableList<String>>()
        for (module in scannedModules) {
            val srcRoot = file(module).resolve("src")
            if (!srcRoot.isDirectory) continue
            srcRoot.walkTopDown()
                .filter { it.isFile && it.name.endsWith(".kt") }
                .filter { !isTest(it.path) }
                .forEach { source ->
                    val rel = source.relativeTo(rootProject.projectDir).invariantSeparatorsPath
                    val text = source.readText()
                    val rawLines = text.split("\n")
                    val codeLines = sanitizeKotlin(text).split("\n")
                    val lambdaRanges = coroutineLambdaRanges(codeLines)
                    for (index in codeLines.indices) {
                        if (!runCatchingWord.containsMatchIn(codeLines[index])) continue
                        var probe = index
                        var headIndex = -1
                        while (probe >= 0) {
                            if (funHead.containsMatchIn(codeLines[probe])) { headIndex = probe; break }
                            if (typeHead.containsMatchIn(codeLines[probe])) break
                            probe -= 1
                        }
                        var suspend = false
                        var name = "<lambda>"
                        if (headIndex >= 0) {
                            val head = codeLines[headIndex]
                            suspend = suspendWord.containsMatchIn(head.substringBefore("fun "))
                            name = funName.find(head)?.groupValues?.get(1) ?: "<unknown>"
                        }
                        val inCoroutineLambda = lambdaRanges.any { index in it && (headIndex < 0 || headIndex <= it.first) }
                        if (!suspend && !inCoroutineLambda) continue
                        val snippet = normalized(rawLines.getOrElse(index) { "" })
                        val key = rel + keySeparator + name + keySeparator + snippet
                        current.getOrPut(key) { mutableListOf() }.add(rel + ":" + (index + 1))
                    }
                }
        }

        val currentCounts = current.mapValues { it.value.size }
        val unregistered = currentCounts.filter { (key, count) -> count > (baselineCounts[key] ?: 0) }
        val expired = baselineCounts.filter { (key, count) -> count > (currentCounts[key] ?: 0) }
        if (unregistered.isNotEmpty() || expired.isNotEmpty()) {
            val report = StringBuilder()
            if (unregistered.isNotEmpty()) {
                report.append("有 ").append(unregistered.size).append(" 处 suspend 上下文（suspend 函数或协程 lambda）内的 runCatching 不在基线里：\n")
                for ((key, count) in unregistered) {
                    report.append("  ").append(key).append("\n")
                    report.append("      位置：").append(current.getValue(key).joinToString("、"))
                    report.append("（基线允许 ").append(baselineCounts[key] ?: 0).append(" 条，当前 ").append(count).append(" 条）\n")
                }
                report.append("取消不是失败：新代码改用 Outcome 三态，或 try/catch(CancellationException) 先把取消重抛出去；不要往基线里继续登记新条目。\n")
            }
            if (expired.isNotEmpty()) {
                report.append("runCatching 基线里有 ").append(expired.size).append(" 条已找不到（修掉或改写后请同步删账）：\n")
                for ((key, count) in expired) {
                    report.append("  ").append(key).append("（基线 ").append(count)
                    report.append(" 条，当前 ").append(currentCounts[key] ?: 0).append(" 条）\n")
                }
                report.append("必须同步清理 gradle/runCatching-baseline.txt；这份表只减不增。\n")
            }
            throw GradleException(report.toString())
        }
        logger.lifecycle("[runcatching] 检查通过：suspend 上下文（suspend 函数与协程 lambda）内的 runCatching 与基线一致（" + baselineLines.size + " 条）；新增或过期都会红")
    }
}

// 起外部程序的地方只许有一处：core/platform/process。
//
// 与 HTTP 那条同一个道理：各写一份的结果是「取消要不要杀进程」「输出按什么编码读」
// 「超时按什么算」每处都答得不一样，而这几件恰好是要么都对、要么出错就很难查的那种。
// 端上（ui / app-desktop）这一轮不扫：调用点已经迁完，但它们本来也不属于「core 的业务代码」，
// 且注释里还留着说明来历的 ProcessBuilder 字样，等真要收口再单独立一条。
//
// 2026-11-28 起扫描根按分区写，不再用「core 全量、豁免 platform/」：业务代码全部归位之后，
// 按分区写才不会把以后新增的分区悄悄漏掉（漏掉的规则等于没有）。扫三处里除 platform 之外的两处：
//   engine/    —— 业务代码；
//   contract/  —— 契约层。checkContractBoundaries 只禁 java/javax/android 的 import，
//                 ProcessBuilder 在 java.lang 里、不需要 import，所以那条例外管不住，这里补上。
val checkProcessBoundaries = tasks.register("checkProcessBoundaries") {
    group = "verification"
    description = "core/engine 与 core/contract 里不许自己起进程，起进程统一走 contract 的 ProcessHost"

    val scanned = fileTree(file("core")) {
        include("src/main/**/engine/**/*.kt")
        include("src/main/**/contract/**/*.kt")
    }
    inputs.files(scanned)

    doLast {
        val problems = mutableListOf<String>()
        scanned.forEach { source ->
            val rel = source.relativeTo(rootProject.projectDir).invariantSeparatorsPath
            source.readLines().forEachIndexed { index, line ->
                val trimmed = line.trim()
                if (trimmed.startsWith("//") || trimmed.startsWith("*")) return@forEachIndexed
                // 只认「起进程」这一件。ProcessHandle 是查进程（端口占用者、自己的 pid），
                // 不起进程，也不涉及下面那三条必须统一的细节。
                if (trimmed.contains("ProcessBuilder(")) {
                    problems += rel + ":" + (index + 1) + "  " + trimmed
                }
            }
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "core 的 engine 与 contract 里有 " + problems.size + " 处自己起进程：\n" + problems.joinToString("\n") +
                    "\n\n起进程统一走 core/contract/process/ProcessHost.kt，实现在 core/platform/process/。" +
                    "「取消要连派生进程一起杀」「stdout 是字节流不是字符串」「超时按墙钟算」" +
                    "这三件事只该有一份实现。理由见 docs/67 第一节 1.3。",
            )
        }
        logger.lifecycle("[process] 检查通过：core 里起进程的地方只有 platform/process 一处")
    }
}

// 文件读写的地方只许有一处：core/platform。
//
// 前三节（路径、原子写、越界判断）都在这一节里兑现：谁想「写个配置」「判断目标在不在目录里」「删个半成品」，
// 都该调 LocalFiles，而不是自己 new File。自己 new 的后果在 P1、P2 那两批里都验过 ——
// 12 处原子写各写各的，有两处是「删成功而改名失败，原文件跟着没了」；
// 7 份「在不在我之内」语义各异，一处拦下一处放过。
//
// 只扫业务代码，不扫测试：测试本来就要造各种刁钻的盘上状态，让它走统一出口是把被测对象和测试一起钉死。
//
// 2026-11-28 起扫描根按分区写，不再用「core 全量、豁免 platform/」。搬家之前业务代码散在 22 个
// 平铺包上，只能那么扫；engine/ 立起来之后按分区写才不会把以后新增的分区悄悄漏掉。
// 三区各自的守卫是：
//   platform/  —— 豁免，那里是唯一认识 java.io 的地方；
//   contract/  —— 与 engine/ 一起由这一条扫（它另有更严的 import 规则，但不妨碍双保险）；
//   engine/    —— 这一条。
// 剩下三个散文件（Brand/Credits/Endpoints）是常量表，实测零命中，不单独立规则。
val checkEngineBoundaries = tasks.register("checkEngineBoundaries") {
    group = "verification"
    description = "core 的 engine 与 contract 里不许自己 new File，路径与读写统一走 platform"

    val scanned = fileTree(file("core")) {
        include("src/main/**/engine/**/*.kt")
        include("src/main/**/contract/**/*.kt")
    }
    inputs.files(scanned)

    doLast {
        val problems = mutableListOf<String>()
        scanned.forEach { source ->
            val rel = source.relativeTo(rootProject.projectDir).invariantSeparatorsPath
            source.readLines().forEachIndexed { index, line ->
                val trimmed = line.trim()
                if (trimmed.startsWith("//") || trimmed.startsWith("*")) return@forEachIndexed
                // 只认「自己造路径对象」这一件：`new File(...)`、`File(...)`。
                // 不能用 contains("File(")：`isFile(`、`ModVersionFile(`、`ZipFile(` 全都含这三个字母加括号，
                // 第一版就是这么写的，一开就误报 197 处。前面那个否定式是「左边不是标识符或小数点」，
                // 所以 LocalFiles.isFile( 这种带点的成员调用与合法类名不会命中。
                val fileCall = Regex("(?<![A-Za-z0-9_.])File\\(")
                if (fileCall.containsMatchIn(trimmed)) {
                    problems += rel + ":" + (index + 1) + "  " + trimmed
                }
            }
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "core 的 engine 与 contract 里有 " + problems.size + " 处自己 new File：" + "\n" + problems.joinToString("\n") +
                "\n" + "\n" + "路径统一用 core/contract/fs/FsPath.kt，读写统一走 core/platform/fs/LocalFiles.kt。" +
                "「写文件是不是原子的」「这个目标在不在那个目录里」「删整个树按什么顺序」" +
                "这三件事只该有一份实现。理由见 docs/69。",
            )
        }
        logger.lifecycle("[engine] 检查通过：core 里自己 new File 的地方只有 platform 一处")
    }
}

// ---- engine 里不许直接碰文件流、网络、进程（docs/67 §八 第 2 条，2026-11-28） ----
//
// 前三条守的是「某一件事只许一处实现」，这条守的是「engine 只写业务逻辑」——
// 它该调的只有 contract 的接口与 platform 的实现，不该自己开 FileInputStream、自己连 Socket、
// 自己起进程。搬家（docs/70 的 B1–B6）之前这条写不了：业务代码散在 22 个平铺包上，
// 说「engine 不许」等于说「谁都不许」。engine/ 立起来之后才有意义。
//
// 三档口径，不是一刀切：
//   一、网络与进程 —— 硬禁、零豁免。这两件事的「怎么做」已经被 JvmHttp 与 JvmProcess 收口了，
//       engine 里再出现一份就是往回长。实测现在是零命中（只剩 KDoc 里提到来历的字样），
//       所以这条其实是回归护栏。
//   二、java.net —— 默认禁，URLEncoder / URLDecoder 放行。这两个是纯字符串编解码，不碰网络，
//       为它们单开一条豁免表不划算。
//   三、文件流与 java.nio.file —— 白名单 + 逐条理由。RandomAccessFile 要 seek、
//       FileOutputStream 要 fd.sync()、MulticastSocket 无可替代，这些不是「懒得改」，
//       是 platform 里确实给不出对应能力；白名单里每条都写清是哪一件。
//
// 不扫 contract/：那里由 :core 的 checkContractBoundaries 管，连 java.* 的 import 都不许，比这条严。
// 不扫测试：测试要造刁钻的盘上状态，钉死出口等于把被测对象和测试一起钉死。
val checkEngineImports = tasks.register("checkEngineImports") {
    group = "verification"
    description = "core/engine 里不许直接开文件流、自己连网络、自己起进程，只能走 contract 与 platform"

    val scanned = fileTree(file("core")) { include("src/main/**/engine/**/*.kt") }
    inputs.files(scanned)

    // 白名单按「相对 core/ 的路径」写，加一条之前先答两句：
    // 「platform 里为什么给不出这个能力」「补进 LocalFiles / JvmHttp 的代价是什么」。答不上来就别加。
    // 命中白名单的文件对第三条（文件流）与第二条（java.net）一起放行；第一条网络与进程不论谁都不放行。
    val allowLowLevel = mapOf(
        "engine/download/HttpDownloader.kt" to
            "多段下载要按字节偏移追加写、要 fd.sync() 落盘；LocalFiles.openOutput 既不给 append 也不给 FileDescriptor",
        "engine/runtime/AndroidJava.kt" to
            "tar.xz 要流式解包、要建软/硬链接、要置可执行位；这三件 LocalFiles 都没有",
        "engine/launch/DiagnosticBundle.kt" to
            "只读日志末尾那一段，需要 seek；LocalFiles 只能整个读",
        "engine/lan/TerracottaClient.kt" to
            "要轮询守护进程写的端口文件（createTempFile + deleteIfExists），还要读锁文件前两字节",
        "engine/server/Rcon.kt" to
            "RCON 就是一条 TCP 长连接，协议本身要说 Socket",
        "engine/lan/LanDiscovery.kt" to
            "局域网发现靠 UDP 组播，platform 里没有对应接口，MulticastSocket 换不掉",
        "engine/lan/LocalAddresses.kt" to
            "列本机网卡做直连提示，NetworkInterface 换不掉",
        "engine/install/ServerPorts.kt" to
            "「这个端口有没有人听」的判据就是 ServerSocket 绑一下",
    )

    doLast {
        val problems = mutableListOf<String>()
        val exempted = mutableListOf<String>()
        scanned.forEach { source ->
            val rel = source.relativeTo(rootProject.projectDir).invariantSeparatorsPath
            val key = rel.substringAfter("/core/", rel)
            val exemptReason = allowLowLevel[key]
            if (exemptReason != null) exempted += key
            source.readLines().forEachIndexed { index, line ->
                val trimmed = line.trim()
                if (trimmed.startsWith("//") || trimmed.startsWith("*") || trimmed.startsWith("/*")) return@forEachIndexed
                val where = rel + ":" + (index + 1) + "  " + trimmed
                // 一、网络与进程：谁都不许
                if (trimmed.contains("HttpURLConnection") || trimmed.contains("openConnection(")) {
                    problems += where +
                        "\n      → HTTP 走 core/contract/http/HttpHost.kt，实现在 core/platform/http/JvmHttp.kt"
                    return@forEachIndexed
                }
                if (trimmed.contains("ProcessBuilder(")) {
                    problems += where +
                        "\n      → 起进程走 core/contract/process/ProcessHost.kt，实现在 core/platform/process/"
                    return@forEachIndexed
                }
                // 二、java.net：白名单文件放行；其余只放行纯字符串编解码那两个
                if (trimmed.startsWith("import java.net.") && exemptReason == null) {
                    val symbol = trimmed.removePrefix("import java.net.")
                    if (symbol != "URLEncoder" && symbol != "URLDecoder") {
                        problems += where +
                            "\n      → engine 不直连网络。Socket / UDP / 网卡枚举要么搬进 platform，" +
                            "要么加进 checkEngineImports 的白名单并写清为什么换不掉"
                    }
                }
                // 三、文件流与 java.nio.file：白名单之外一律不许
                val streamTouch = trimmed.contains("FileInputStream") ||
                    trimmed.contains("FileOutputStream") ||
                    trimmed.contains("RandomAccessFile")
                if ((streamTouch || trimmed.startsWith("import java.nio.file.")) && exemptReason == null) {
                    problems += where +
                        "\n      → engine 不自己开文件流。读写走 core/platform/fs/LocalFiles.kt" +
                        "（readText / writeBytes / writeAtomically / copy / digest / walkTree 都有）"
                }
            }
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "core/engine 里有 " + problems.size + " 处越过了契约层与平台层：\n" + problems.joinToString("\n") +
                    "\n\nengine 只写业务逻辑：读写走 LocalFiles，HTTP 走 JvmHttp，进程走 JvmProcess。" +
                    "「某件事只该有一份实现」在这里表现为「engine 里没有第二份」。理由见 docs/67 第一节 1.6。",
            )
        }
        logger.lifecycle(
            "[imports] 检查通过：engine 不自己碰文件流、网络与进程，" +
                "白名单 " + exempted.size + " 处（每条理由写在 build.gradle.kts 的 allowLowLevel 里）",
        )
    }
}

// ---- core 里能被外部写的进程级可变状态必须在册（docs/67 §零 第 3 条，2026-11-28） ----
//
// docs/67 §零 第 3 条点名过四处全局可变状态：「任何一处写都影响全进程，且看不出谁在什么时候改的」。
// 其中 Endpoints.serverBase 带 private set，外部只能走 setServerBase，不属于「谁都能改」那一类；
// 另外三处（下载源、同时下几个、新建实例默认隔离）是真正的进程级开关 —— 它们不是某次调用的参数，
// 而是「这台机器上所有下载 / 所有新实例的默认行为」，一路透传要穿十几层，所以留在这里。
//
// 这条规则不打算把它们改成注入：那要动桌面 6 个页面与安卓 2 个文件，属于另一批。它守的是
// 「别再长第四个」—— 新加一处全局可变状态时编译器不会拦，测试多半也不会红，只有在这里红的代价最低。
//
// 白名单的 key 是「对象名.变量名」，理由必须写清三件事：它是什么、谁在写、为什么不能透传。
// 带 private set 的 var 不要求登记：外部改不了，就不属于这条规则管的风险。
// ---- 主源码里构造 kotlin.Result（Result.success/failure）必须登记（2026-12-26 自检补漏） ----
// Outcome 三态是统一口径；2026-12-26 又冒出四处 Result 型 suspend 尝试助手（都先把
// CancellationException 重抛出去，安全），但没有门禁看住 Result.success/failure 的新用法。
// 这里把现有四个文件冻结，名单外新出现就红；新增请改用 Outcome。
val checkResultUsage = tasks.register("checkResultUsage") {
    group = "verification"
    description = "主源码里 kotlin.Result 的 Result.success / Result.failure 构造点只许在冻结名单里"

    val scannedModules = listOf("core", "ui", "app-desktop", "androidApp")
    inputs.files(scannedModules.map { fileTree(it) { include("src/**/*.kt") } })

    val allowed = mapOf(
        "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/JavaTab.kt" to
            "javaTabAttempt()：suspend 尝试助手，先重抛 CancellationException 再 Result.success/failure",
        "androidApp/src/main/kotlin/io/github/huang404yan/platypus/launcher/preview/A1Attempts.kt" to
            "a1AttemptResult()：suspend 尝试助手，先重抛 CancellationException 再 Result.success/failure",
        "androidApp/src/main/kotlin/io/github/huang404yan/platypus/launcher/preview/AndroidLaunchFallback.kt" to
            "androidLaunchAttempt()：suspend 尝试助手，先重抛 CancellationException 再 Result.success/failure",
        "androidApp/src/main/kotlin/io/github/huang404yan/platypus/launcher/preview/AndroidSettingsAttempt.kt" to
            "androidSettingsAttempt()：suspend 尝试助手，先重抛 CancellationException 再 Result.success/failure",
        "core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/CancellableCatching.kt" to
            "runCancellableCatching()：内联尝试助手，先重抛 CancellationException 再 Result.success/failure",
    )

    doLast {
        val hit = Regex("\\bResult\\s*\\.\\s*(?:success|failure)\\b")
        fun sanitizeKotlin(text: String): String {
            val out = StringBuilder(text.length)
            var i = 0
            var state = 0 // 0 代码，1 行注释，2 块注释（可嵌套），3 原始字符串，4 字符串，5 字符
            var blockDepth = 0
            while (i < text.length) {
                val c = text[i]
                val two = if (i + 1 < text.length) text.substring(i, i + 2) else ""
                val three = if (i + 2 < text.length) text.substring(i, i + 3) else ""
                if (state == 0) {
                    when {
                        two == "//" -> { out.append("  "); i += 2; state = 1 }
                        two == "/*" -> { out.append("  "); i += 2; state = 2; blockDepth = 1 }
                        three == "\"\"\"" -> { out.append("   "); i += 3; state = 3 }
                        c == '"' -> { out.append(' '); i += 1; state = 4 }
                        c == '\'' -> { out.append(' '); i += 1; state = 5 }
                        else -> { out.append(c); i += 1 }
                    }
                } else if (state == 1) {
                    if (c == '\n') state = 0
                    out.append(if (c == '\n') c else ' ')
                    i += 1
                } else if (state == 2) {
                    when {
                        two == "/*" -> { out.append("  "); i += 2; blockDepth += 1 }
                        two == "*/" -> {
                            out.append("  "); i += 2; blockDepth -= 1
                            if (blockDepth == 0) state = 0
                        }
                        else -> { out.append(if (c == '\n') c else ' '); i += 1 }
                    }
                } else if (state == 3) {
                    if (three == "\"\"\"") { out.append("   "); i += 3; state = 0 }
                    else { out.append(if (c == '\n') c else ' '); i += 1 }
                } else {
                    val quote = if (state == 4) '"' else '\''
                    if (c == '\\') {
                        out.append(' ')
                        if (i + 1 < text.length) {
                            out.append(if (text[i + 1] == '\n') '\n' else ' ')
                            i += 2
                        } else i += 1
                    } else if (c == quote) { out.append(' '); i += 1; state = 0 }
                    else if (c == '\n') { out.append(c); i += 1; state = 0 }
                    else { out.append(' '); i += 1 }
                }
            }
            return out.toString()
        }
        val separator = File.separator
        val testPath = separator + "src" + separator + "test" + separator
        val jvmTestPath = separator + "src" + separator + "jvmTest" + separator
        fun isTest(p: String) = p.contains(testPath) || p.contains(jvmTestPath)
        val problems = mutableListOf<String>()
        for (module in scannedModules) {
            val srcRoot = file(module).resolve("src")
            if (!srcRoot.isDirectory) continue
            srcRoot.walkTopDown()
                .filter { it.isFile && it.name.endsWith(".kt") }
                .filter { !isTest(it.path) }
                .forEach { source ->
                    val rel = source.relativeTo(rootProject.projectDir).invariantSeparatorsPath
                    if (rel !in allowed) {
                        val rawLines = source.readLines()
                        val codeLines = sanitizeKotlin(source.readText()).split("\n")
                        for (index in codeLines.indices) {
                            if (!hit.containsMatchIn(codeLines[index])) continue
                            val raw = rawLines.getOrElse(index) { "" }.trim()
                            problems += rel + ":" + (index + 1) + "  " + raw
                        }
                    }
                }
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "主源码里有 " + problems.size + " 处 kotlin.Result 构造不在冻结名单里：\n" + problems.joinToString("\n") +
                    "\n\n统一用 Outcome 三态；真要新增 Result.success/failure，先在 build.gradle.kts 的 checkResultUsage 名单里登记并写清理由。",
            )
        }
        logger.lifecycle("[result] 检查通过：主源码里 Result.success/failure 只出现在 " + allowed.size + " 个已登记文件里")
    }
}

// ---- 桌面打包运行时必须带上物理内存探测所需模块（2026-12-28，1228a 回归） ----
// 缺 java.management / jdk.management 时 jlink 精简运行时里 ManagementFactory 不可用，
// SystemMemory.detect() 得 0，内存默认值退回 2GB（用户 2026-12-28 实测）。打包配置不会被单测覆盖，
// 所以在这里拦：app-desktop/build.gradle.kts 的 nativeDistributions { } 里 modules(...) 必须列全。
val checkRuntimeModules = tasks.register("checkRuntimeModules") {
    group = "verification"
    description = "桌面打包运行时的 modules(...) 必须包含物理内存探测所需的 java.management / jdk.management"

    val desktopBuild = file("app-desktop/build.gradle.kts")
    inputs.file(desktopBuild)

    doLast {
        val source = desktopBuild.readText()
        val header = "nativeDistributions {"
        val start = source.indexOf(header)
        if (start < 0) {
            throw GradleException("app-desktop/build.gradle.kts 里找不到 nativeDistributions 块，物理内存探测所需的模块清单无法核对")
        }
        var depth = 0
        var end = -1
        var inLineComment = false
        var inBlockComment = false
        var inString = false
        var i = start + header.length - 1
        while (i < source.length) {
            val c = source[i]
            val next = if (i + 1 < source.length) source[i + 1] else '\u0000'
            if (inLineComment) {
                if (c == '\n') inLineComment = false
            } else if (inBlockComment) {
                if (c == '*' && next == '/') {
                    inBlockComment = false
                    i++
                }
            } else if (inString) {
                if (c == '\\' && i + 1 < source.length) {
                    i++
                } else if (c == '"') {
                    inString = false
                }
            } else {
                when {
                    c == '/' && next == '/' -> {
                        inLineComment = true
                        i++
                    }
                    c == '/' && next == '*' -> {
                        inBlockComment = true
                        i++
                    }
                    c == '"' -> inString = true
                    c == '{' -> depth++
                    c == '}' -> {
                        depth--
                        if (depth == 0) {
                            end = i
                            break
                        }
                    }
                }
            }
            i++
        }
        if (end < 0) throw GradleException("app-desktop/build.gradle.kts 的 nativeDistributions 块没有正确闭合")
        val block = source.substring(start, end + 1)
        val declared = Regex("\\bmodules\\s*\\(([^)]*)\\)")
            .findAll(block)
            .flatMap { Regex("\"([^\"]+)\"").findAll(it.groupValues[1]).map { m -> m.groupValues[1] } }
            .toSet()
        val required = listOf("java.management", "jdk.management")
        val missing = required.filter { it !in declared }
        if (missing.isNotEmpty()) {
            throw GradleException(
                "nativeDistributions 的 modules(...) 缺少 " + missing.joinToString(" / ") +
                    "；缺了它打包后的精简运行时读不到物理内存，内存默认值会退回 2GB。" +
                    "声明点：app-desktop/build.gradle.kts 的 nativeDistributions { modules(...) }；当前声明：" + declared.joinToString(", "),
            )
        }
        logger.lifecycle("[runtime-modules] 检查通过：打包运行时 modules 包含 " + required.joinToString(" / "))
    }
}

// ---- 维护性基线对账：根 check 接线与解析器/未解析清单不一致即失败（2026-12-28） ----
val maintainabilityBaselinePython = providers.gradleProperty("maintainabilityPython").orElse("python")
val maintainabilityBaselineScript = layout.projectDirectory.file("tools/maintainability_baseline.py")
val maintainabilityBaselineList = layout.projectDirectory.file("gradle/unparsed-check-baseline.txt")
val maintainabilityBaselineReport = layout.buildDirectory.file("reports/maintainability-baseline.json")
val checkMaintainabilityBaseline = tasks.register<Exec>("checkMaintainabilityBaseline") {
    group = "verification"
    description = "维护性基线对账：tools/maintainability_baseline.py 与根 check 接线/未解析清单不一致即失败"
    commandLine(
        maintainabilityBaselinePython.get(),
        "-B",
        maintainabilityBaselineScript.asFile.absolutePath,
        "--out",
        maintainabilityBaselineReport.get().asFile.absolutePath,
    )
    inputs.file(maintainabilityBaselineScript)
    inputs.file(maintainabilityBaselineList)
    outputs.file(maintainabilityBaselineReport)
    outputs.upToDateWhen { false }
}

val checkGlobalState = tasks.register("checkGlobalState") {
    group = "verification"
    description = "四个模块主源码里能被外部写的进程级可变状态（var 与 val 可变容器）必须登记在册，每条写清写入点"

    // 不扫 contract：那里的 object 与 var 已经被 :core 的 checkContractBoundaries 全禁了，双保险没意义。
    // 2026-12-26 自检补漏：不只 core，四个模块主源码的进程级可变状态都在册（ui 是 jvmMain）。
    val scanned = files(
        fileTree(file("core")) {
            include("src/main/**/*.kt")
            exclude("src/main/**/contract/**")
        },
        fileTree(file("ui")) { include("src/jvmMain/**/*.kt") },
        fileTree(file("app-desktop")) { include("src/main/**/*.kt") },
        fileTree(file("androidApp")) { include("src/main/**/*.kt") },
    )
    inputs.files(scanned)

    val inRegister = mapOf(
        "PlatformTextRegistry.current" to
            "平台层七组失败/提示文案共用的那一份语言快照（文件、ping、HTTP、进程、网络诊断、加密、系统外壳）。" +
                "写入点唯一：ui/App.kt 与 androidApp/…/MainActivity.kt 各在语言生效处调 LocalizedPlatformTexts.install，一次整份替换。" +
                "默认中文；不能透传给各平台实现：调用链上没有语言信息，语言是端上的设置，" +
                "文案在 core/platform 里拼，那里不能反向 import engine。",
        "InstanceLayouts.defaultIsolated" to
            "新建实例默认开隔离。写入点：桌面 App.kt:219 启动块、InstanceDetailPanel.kt:215、SettingsPage.kt:545 / :800 / :926，" +
                "安卓 Theme.kt:111、SettingsPage.kt:135 与 :170。不能透传：真正读开关的是 InstanceLayouts.of，" +
                "它有 53 处调用（22 个文件）散在 core / 桌面 / 安卓 / 测试里，把「跟随默认」的判断留在那一处，调用点一行都不用动。",
        "ModpackRunner.inspectJob" to
            "整合包导入的解析（只看清单、不写盘）任务句柄，internal object ModpackRunner 的私有 var。" +
                "写入点：ui/…/InstallRunners.kt:439 inspectJob = TaskCenter.launch；取消 :427 / :475 / :667。" +
                "语义是「同一时刻只让一个解析任务跑」，新开先 cancel 旧的。任务活过页面、由 object 持有，透传要穿过整个导入调用链，先登记。",
        "ModpackRunner.prepareJob" to
            "整合包准备（解析远端、下载 .mrpack 之类）任务句柄，同上 object 的私有 var。" +
                "写入点：InstallRunners.kt:567 / :774 prepareJob = TaskCenter.launch；完成清空 :890；取消 :558 / :667 / :765。" +
                "和 inspectJob 一样是「进程里只准一个」，改透传要动整条调用链，先登记。",
        "Notices.seq" to
            "完成通知页的提示 id 自增计数器：ui 的 Notices.kt:77 与 androidApp 的 Notices.kt:49 各有一个同名 object/var（门禁按名字登记，一条覆盖两处）。" +
                "写入点唯一：各自 push() 里 ++seq（ui/Notices.kt:86）。纯进程内单调编号，先到先得，没有可透传的上层，也不需要。",
        "TaskCenter.parallelLimit" to
            "桌面端长任务同时可跑的上限（internal object TaskCenter，get/set 都转发给 DefaultTaskRunner 的 Volatile 字段）。" +
                "写入点：ui/App.kt:222 启动时灌设置、SettingsPage.kt:675 改设置时写（:683 失败回滚写 previous）。" +
                "设置页改一处、所有任务入口都要读到，透传要穿过全部 launch/open 调用点，先登记。",
        "TaskCenter.opened" to
            "桌面长任务槽位 key 到 TaskId 的对照（core …/task/TaskCenter.kt，object 内私有 LinkedHashMap）。" +
                "写入点：TaskCenter 的 open/cancel/launch 一族；所有桌面长任务入口共用同一份槽位映射，" +
                "与 TaskCenter 同生命周期，等 runner 进组装根后随 TaskCenter 一起删。",
        "OneClickRunner.records" to
            "一键安装多任务的任务表（ui …/InstallRunners.kt，object 内私有 LinkedHashMap<Long, Record>）。" +
                "写入点：OneClickRunner 的 start/retry/cancel/clear 与状态更新、成功 3 秒清理；每个 job 的参数快照与执行器也在这里。" +
                "任务活过页面，后台协程与 TaskCenter 回调都要按 job id 找到同一份状态，透传要穿过整个下载页与安装调用链，先登记。",
        "OneClickRunner.nextJobId" to
            "一键安装多任务的 job id 自增计数器（同上 object 内私有 var），只在 start 的 synchronized(lock) 里 +1；" +
                "用于生成每个 job 唯一的 TaskCenter key（one-click#<id>），进程内单调编号，没有可透传的上层。",
        "RepairRunner.nextJobId" to
            "后台修复任务（ui …/RepairRunner.kt，object 内私有 var）的 job id 自增计数器，只在 startWorld/startInstance 的 synchronized(lock) 里 +1。" +
                "任务活过页面与弹窗，进度卡要靠这个 id 跨页定位同一条 job；进程内单调编号，透传要穿过存档页、启动页与实例页，先登记。",
        "FtbModpacks.detailCache" to
            "FTB 整合包资料进程内缓存（core …/modpack/FtbModpacks.kt，object 内私有 HashMap）。" +
                "写入点：详情查询后 put；只加速重复搜索，进程退出即失效不落盘；透传要穿过整条 FTB 搜索/详情链，先登记。",
        "WindowTheme.lastHwnd" to
            "桌面端窗口标题栏深浅色切换的「上一次」缓存（app-desktop …/WindowTheme.kt:53，与 lastDark 一起在 :174/:175 写，:139 读来跳过重复的 DWM 调用）。" +
                "纯桌面端的操作系统句柄缓存，不是业务状态，没有可透传的上层；只为避免每帧重复调系统接口。",
        "WindowTheme.lastDark" to
            "同上的「上一次深色标记」缓存（WindowTheme.kt:54，写 :175，读 :139）。随 lastHwnd 成对使用，理由相同。",
        "DownloadJobRunner.job" to
            "安卓客户端原版下载的当前任务句柄（androidApp …/DownloadPage.kt:740，object 内私有 var）。" +
                "写入点：同文件 AndroidTasks.launch 赋值；取消处置 null。物件活过页面、一个 runner 只能有一个在跑，先登记。",
        "GraphicsInstallRunner.job" to
            "安卓图形/资源包安装的当前任务句柄（androidApp …/GraphicsJobs.kt:46 object 内私有 var）；由 AndroidTasks.launch 赋值、取消后置 null，同 object 内读写。" +
                "一次只跑一个，透传要穿过安卓各页面。",
        "ModInstallRunner.job" to
            "安卓模组安装的当前任务句柄（androidApp …/InstallJobs.kt:71 object 内私有 var）。" +
                "写入点：同文件 AndroidTasks.launch（:85 / :206 等）、取消后置 null；object 级「同时一个」，先登记。",
        "PackInstallRunner.job" to
            "安卓整合包安装的当前任务句柄（androidApp …/InstallJobs.kt:320 object 内私有 var）。" +
                "写入点：同文件 :333 AndroidTasks.launch、取消后置 null；object 级「同时一个」，先登记。",
        "ServerInstallRunner.job" to
            "安卓服务端安装的当前任务句柄（androidApp …/InstallJobs.kt:453 object 内私有 var）。" +
                "写入点：同文件 :467 AndroidTasks.launch、取消后置 null；object 级「同时一个」，先登记。",
        "JavaInstallRunner.job" to
            "安卓 Java 运行时安装的当前任务句柄（androidApp …/JavaJobs.kt:45 object 内私有 var）。" +
                "写入点：同文件 AndroidTasks.launch / 取消后置 null；object 级「同时一个」，先登记。",
        "KeyProtectorProvider.override" to
            "账号密钥第二层保护器的当前实现（core …/crypto/KeyProtectorProvider.kt:12，@Volatile internal var）。" +
                "写入点：①KeyProtectorProvider.install()（AndroidServices.kt init 里装 AndroidKeystoreProtector，进程一次）；" +
                "②core 单测 LocalSecretsProtectorTest 注入假实现测迁移回退（测完还原 null）。" +
                "读在 current（override ?: 平台默认 DPAPI）。不能透传：读它的是 LocalSecrets.readKey/loadOrCreateKey，" +
                "被 AccountStore 与各仓库在任意线程调用，把保护器穿下去要动整条存储链；" +
                "而 Windows 默认值靠 jna 惰性解析，必须留一个端上安装口。@Volatile 保证 install 后各线程立即可见。",
    )

    doLast {
        val problems = mutableListOf<String>()
        val seen = linkedSetOf<String>()
        val openBrace = "{".first()
        val closeBrace = "}".first()
        val objectNamed = Regex("""(?:^|\s)object\s+(\w+)""")
        val companion = Regex("""(?:^|\s)companion\s+object""")
        val varDecl = Regex("""(?:^|\s)(?:private\s+|internal\s+|public\s+)?var\s+(\w+)\s*[:=]""")
        val valDecl = Regex("""(?:^|\s)(?:private\s+|internal\s+|public\s+)?val\s+(\w+)\s*(?::[^=]+)?=\s*(.*)$""")
        val valMutableRhs = Regex("""^(?:mutableListOf|mutableMapOf|mutableSetOf|LinkedHashMap|ConcurrentHashMap|HashMap|ArrayDeque|mutableMap|mutableList|mutableSet)\b""")
        scanned.forEach { source ->
            val rel = source.relativeTo(rootProject.projectDir).invariantSeparatorsPath
            val lines = source.readLines()
            var depth = 0
            // 栈里存「当前所在的 object 名」与它的 body 起始深度。只认直接成员，函数体里的局部 var 不算。
            val stack = mutableListOf<Pair<String, Int>>()
            lines.forEachIndexed { index, line ->
                val trimmed = line.trim()
                val isComment = trimmed.startsWith("//") || trimmed.startsWith("*") || trimmed.startsWith("/*")
                if (!isComment) {
                    val owner = when {
                        companion.containsMatchIn(trimmed) && trimmed.contains("{") -> "companion object"
                        objectNamed.containsMatchIn(trimmed) && trimmed.contains("{") ->
                            objectNamed.find(trimmed)!!.groupValues[1]
                        else -> null
                    }
                    if (owner != null) stack.add(owner to depth + 1)
                    val mv = varDecl.find(trimmed)
                    if (mv != null && stack.isNotEmpty() && depth == stack.last().second) {
                        val name = stack.last().first + "." + mv.groupValues[1]
                        // 往后看两行：带 private set 的 var 外部改不了，不算「谁都能改」。
                        val tail = (index until minOf(index + 3, lines.size)).joinToString("\n") { lines[it] }
                        if (!tail.contains("private set")) {
                            seen += name
                            if (name !in inRegister) {
                                problems += rel + ":" + (index + 1) + "  " + trimmed +
                                    "\n      → 这个 object 的 var 是进程级的：任何一处写都影响整个进程，" +
                                    "且看不出谁在什么时候改的。" +
                                    "\n      → 要么改成参数透传 / 构造注入，要么加进 build.gradle.kts 的 checkGlobalState 登记表，" +
                                    "并写清「它是什么、谁在写、为什么不能透传」。"
                            }
                        }
                    }
                    val vv = valDecl.find(trimmed)
                    if (vv != null && stack.isNotEmpty() && depth == stack.last().second &&
                        valMutableRhs.containsMatchIn(vv.groupValues[2].trim())
                    ) {
                        val name = stack.last().first + "." + vv.groupValues[1]
                        seen += name
                        if (name !in inRegister) {
                            problems += rel + ":" + (index + 1) + "  " + trimmed +
                                "\n      → 这个 object 的 val 是可变容器：进程级状态会被任何调用悄悄改掉，" +
                                "且看不出谁在什么时候改的。" +
                                "\n      → 要么改成参数透传 / 构造注入，要么加进 build.gradle.kts 的 checkGlobalState 登记表，" +
                                "并写清「它是什么、谁在写、为什么不能透传」。"
                        }
                    }
                }
                depth += line.count { it == openBrace } - line.count { it == closeBrace }
                while (stack.isNotEmpty() && depth < stack.last().second) stack.removeAt(stack.size - 1)
            }
        }
        val gone = inRegister.keys - seen
        // 2026-12-26：过期登记不再只提示 —— 表里找不到对应变量的条目会让门禁红，逼着同步删账。
        if (gone.isNotEmpty()) {
            throw GradleException(
                "checkGlobalState 登记表里有 " + gone.size + " 条在代码里已经找不到了，请从 build.gradle.kts 的 inRegister 删掉：" +
                    gone.joinToString(" / "),
            )
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "四个模块主源码里有 " + problems.size + " 处没登记的进程级可变状态：\n" + problems.joinToString("\n") +
                    "\n\n全局可变状态的问题是「知识不在一个地方」：值在这，写入点散在六七个页面里，" +
                    "读代码的人看不出它什么时候变过。能改成透传就改；确实改不了（要穿十几层）就登记，" +
                    "让下一个读到它的人一眼看到全部写入点。理由见 docs/67 §零 第 3 条。",
            )
        }
        logger.lifecycle(
            "[globals] 检查通过：能被外部写的进程级可变状态 " + seen.size + " 处，都在册（" +
                seen.sorted().joinToString(" / ") + "）",
        )
    }
}

// ---- core 顶层只许有三个区（docs/70 §六，2026-11-28） ----
//
// 上面两条守的是「某一件事只许一处实现」，这条守的是「形状」：搬家之前业务代码散在 core/ 下 22 个
// 平铺包里，新加功能时放在 core/新包/ 与放在 core/engine/新包/ 一样能编过 —— 隔离没有物理约束，
// 写在文档里的规矩没人记得。engine/ 立起来之后再补这条，才防得住「下次图省事又在顶层建一个包」，
// 那是把 22 个平铺包重新长回来的起点。
//
// 白名单是穷举的，加区就得改这里；改这里就得先答「为什么值得新开一个区」。
val checkCoreLayout = tasks.register("checkCoreLayout") {
    group = "verification"
    description = "core 顶层只许 contract、engine、platform 三个目录与三个散常量文件"

    val corePkg = "io/github/huang404yan/platypus/core"
    val mainDir = file("core/src/main/kotlin/" + corePkg)
    val testDir = file("core/src/test/kotlin/" + corePkg)
    inputs.dir(mainDir)
    inputs.dir(testDir)

    doLast {
        // 主源码：三个区 + 三张常量表。Brand/Credits/Endpoints 是常量与文案，没有状态也没有 IO，
        // 归到哪一区都不合适，就留在顶层并在这里点名。
        val allowedDirs = setOf("contract", "engine", "platform")
        val allowedFiles = setOf("Brand.kt", "Credits.kt", "Endpoints.kt")
        val problems = mutableListOf<String>()
        mainDir.listFiles()?.sortedBy { it.name }?.forEach { entry ->
            if (entry.isDirectory) {
                if (entry.name !in allowedDirs) problems += "core/…/" + entry.name + "/  是顶层目录，业务包要放进 engine/"
            } else if (entry.name.endsWith(".kt") && entry.name !in allowedFiles) {
                problems += "core/…/" + entry.name + "  是顶层文件，业务代码要放进 engine/"
            }
        }
        // 测试源只查目录（测试文件名跟着被测对象起，不另立规矩），但同样不许再长出平铺业务包。
        testDir.listFiles()?.sortedBy { it.name }?.forEach { entry ->
            if (entry.isDirectory && entry.name !in allowedDirs) {
                problems += "core test/…/" + entry.name + "/  是顶层目录，测试要跟着 engine 的分区走"
            }
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "core 顶层多了不该有的分区：" + "\n" + problems.joinToString("\n") +
                    "\n" + "\n" + "core 只有三区：contract/（接口与跨层数据）、engine/（业务）、platform/（碰操作系统的实现）。" +
                    "理由见 docs/70 §六与 docs/67 §1.2。真要新开一个区，先改这条的白名单。",
            )
        }
        logger.lifecycle("[layout] 检查通过：core 顶层只有 contract / engine / platform 三个区")
    }
}

// ---- 端上不许绕过接口去调平台层（docs/71 §三，2026-11-25） ----
//
// core 的三区里，platform/ 是「唯一认识操作系统的地方」。业务代码不许自己 new File 有 checkEngineBoundaries 守着；
// 但端上（ui / androidApp / app-desktop）今天仍在直接调 LocalFiles、PathCompare、JvmProcess —— 114 行。
// 后果是「这一格只该有一份实现」这句话在端上是失效的：页面可以自己删树、自己先规范化路径再比、自己起进程。
//
// 这条规则把「端上只认 contract/」钉住，端上要用平台能力就等 LauncherBackend 长出对应的方法
// （见 docs/71 的 E1–E3）。豁免清单里的每一项都要写清楚为什么现在必须留着。
val checkPlatformAccess = tasks.register("checkPlatformAccess") {
    group = "verification"
    description = "端上不许直接 import core/platform，只许用 core/contract"

    // 扫生产代码、不扫测试：测试本来就要造各种刁钻的盘上状态（删只读文件、造符号链接、
    // 断言盘上结果），让它走接口是把被测对象和测试一起钉死。与 checkEngineBoundaries 的口径一致。
    val scanned = listOf("ui", "androidApp", "app-desktop")
    // ui 是 KMP 模块，界面代码在 src/jvmMain 下，只写 src/main 会把它整个漏掉
    // （2026-11-25 实测：漏掉 21 个文件里的 34 行，清单只剩安卓与 app-desktop 的 12 行）。
    // 按「除测试以外全扫」写，以后再加源码集不用回来改这一行。
    inputs.files(scanned.map { fileTree(it) { include("src/**/*.kt"); exclude("src/test/**", "src/*Test/**") } })

    doLast {
        val prefix = "import io.github.huang404yan.platypus.core.platform."
        // 豁免：加一条就要能说清楚「为什么现在改不了」。过渡期条目随 docs/71 的批次逐条消失。
        val allowed = listOf(
            // 双轨互转：FsPath 与 File 之间的桥。端上仍有 AWT / Swing 选择器吃 File。
            "fs.toFsPath",
            "fs.toFile",
            "fs.fsPathOf",
        )
        // 文件级豁免：按「模块 + 路径」列具体文件，不按目录前缀 —— 前缀会把以后新加的文件一起放过，
        // 而豁免的意思是「这几个文件现在只能这样」，新文件该走接口。每一条都要写清楚为什么留着。
        val allowedFiles = listOf(
            // 桌面线的组装根：它负责把 JvmProcess、LocalFiles 这类平台实现造出来塞进 DesktopServices，
            // 再由 LauncherBackend 交给界面。组装根如果不认识平台层，就没有任何地方认识了。
            // 这四处都只做「造实例」和「装配前探一下目录在不在」，没有业务判断。
            "app-desktop/src/main/kotlin/io/github/huang404yan/platypus/desktop/DesktopServices.kt",
            "app-desktop/src/main/kotlin/io/github/huang404yan/platypus/desktop/runtime/DesktopGameRuntime.kt",
            "app-desktop/src/main/kotlin/io/github/huang404yan/platypus/desktop/runtime/DesktopJavaRuntimeService.kt",
            "app-desktop/src/main/kotlin/io/github/huang404yan/platypus/desktop/runtime/MojangJavaRuntimeInstaller.kt",
            // SystemShell 的桌面实现。它就是「拿系统 API 干活」的那一层，跟上面几处一样是装配件，
            // 只是走的是 AWT 而不是文件系统：它 import 平台层是为了把 FsPath 变成 File 交给 java.awt.Desktop。
            "app-desktop/src/main/kotlin/io/github/huang404yan/platypus/desktop/system/DesktopSystemShell.kt",
            // 文件选择器的桌面实现：与 DesktopSystemShell 同一类 —— 拿 Swing 的对话框干活，
            // 需要把 FsPath 变成 File 交给 JFileChooser，所以它也认识平台层的双轨互转。
            "app-desktop/src/main/kotlin/io/github/huang404yan/platypus/desktop/system/DesktopFilePickers.kt",
            // 安卓这条线自己的组装根（2026-12-01 立起来，docs/68 的 M1）。它和桌面那几处同理：
            // 造 Json 仓库、算默认游戏目录、认出哪些老目录能直接拿来用，都是装配前的探路，
            // 页面已经不再认识平台层了。剩下六个页面直接读写盘是还没收编的业务动作，
            // 归 docs/68 的 M2 之后逐条删，不在 docs/71 的范围。
            "androidApp/src/main/kotlin/io/github/huang404yan/platypus/launcher/preview/AndroidServices.kt",
            // 账号密钥的安卓实现层（2027-01-01，L8 补缺 9442a9ab）。它就是「拿系统 API 干活」的那一层，
            // 与 DesktopSystemShell 同型：实现 core.platform.crypto.KeyProtector 接口、用 AndroidKeyStore
            // 的 AES-GCM 做保护/还原，只向 core 提供实现（经 AndroidServices init 装 KeyProtectorProvider），
            // 自己不含任何业务判断；业务侧读写的仍是 LocalSecrets 接口。
            "androidApp/src/main/kotlin/io/github/huang404yan/platypus/launcher/preview/AndroidKeystoreProtector.kt",
        )
        val problems = mutableListOf<String>()
        for (module in scanned) {
            val srcRoot = file(module).resolve("src")
            if (!srcRoot.isDirectory) continue
            srcRoot.walkTopDown()
                // 与 inputs 同一口径：src 下除测试以外的 .kt 都算端上代码。
                .filter {
                    it.isFile && it.name.endsWith(".kt") &&
                        !it.invariantSeparatorsPath.contains("/src/test/") &&
                        !it.invariantSeparatorsPath.contains("/src/jvmTest/")
                }
                .forEach { source ->
                    val rel = source.relativeTo(rootProject.projectDir).invariantSeparatorsPath
                    if (allowedFiles.contains(rel)) return@forEach
                    source.readLines().forEachIndexed { index, line ->
                        val trimmed = line.trim()
                        if (!trimmed.startsWith("import ")) return@forEachIndexed
                        if (!trimmed.startsWith(prefix)) return@forEachIndexed
                        val rest = trimmed.removePrefix(prefix)
                        if (allowed.any { rest.startsWith(it) }) return@forEachIndexed
                        problems += "$rel:${index + 1}  $trimmed"
                    }
                }
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "端上有 " + problems.size + " 处绕过接口直接调平台层：\n" + problems.joinToString("\n") +
                    "\n\n端上只认 core/contract：要读写文件走 LauncherBackend 注入进来的接口，" +
                    "要起进程拿 ProcessHost。现在直接调 core/platform 的这几处都是「组装根还没长出对应方法」的临时状态，" +
                    "见 docs/71-pei-zhi-ceng-jiekou.md。",
            )
        }
        logger.lifecycle(
            "[platform] 检查通过：端上只认 core/contract，直接调平台层的只剩双轨互转与 " +
                allowedFiles.size + " 个登记在案的文件",
        )
    }
}


// ---- 参考开发者打赏入口「只增不减」与仓库分发指南（docs/75，用户 2026-11-25 定） ----
//
// 规矩是：关于页里那些「被参考的开源项目作者自己开的打赏入口」可以新增，不得删除、
// 不得清成空串、不得改成不可点的纯文字。这条规矩原本只写在 docs/75 与 DISTRIBUTION.md 里，
// 而 docs/ 是被 .gitignore 忽略的 —— 也就是说把仓库 clone 下来的人根本看不到这条约束。
// 所以真正的检查落在这里：核 core/Credits.kt 里那几条仍在册、链接仍是 https，
// 且仓库根的 DISTRIBUTION.md 存在并声明了 Apache-2.0 不被改变。
val checkDonateLinks = tasks.register("checkDonateLinks") {
    group = "verification"
    description = "参考开发者打赏入口只增不减，且仓库根有 DISTRIBUTION.md 分发指南"

    val credits = file("core/src/main/kotlin/io/github/huang404yan/platypus/core/Credits.kt")
    val distribution = file("DISTRIBUTION.md")
    val aboutDesktop = file("ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/About.kt")
    val aboutAndroid = file("androidApp/src/main/kotlin/io/github/huang404yan/platypus/launcher/preview/MainActivity.kt")
    inputs.files(credits, distribution, aboutDesktop, aboutAndroid)

    doLast {
        val problems = mutableListOf<String>()

        // 在册清单。新增条目：往这里加一行；**不许删行**。
        // 为什么把清单抄在这里而不是从源码里解析出来：解析只能读到「现在有什么」，
        // 读不出「曾经有什么」——有人删掉一条源码，解析结果照样是「都合规」。
        val required = linkedMapOf(
            "PCL2（Plain Craft Launcher 2）" to "https://meloong.com/afd/a/LTCat",
            "美西螈启动器（Axolotl Launcher）" to "https://ifdian.net/a/Mystic-Stars",
            "XMCL（X Minecraft Launcher）" to "https://afdian.com/@ci010",
            "FCL（FoldCraftLauncher）" to "https://afdian.com/@tungs",
            "Prism Launcher" to "https://opencollective.com/prismlauncher",
        )

        val text = credits.readText()
        for ((name, url) in required) {
            if (!text.contains("\"" + name + "\"")) {
                problems += "致谢条目被删了：" + name + "（打赏入口只增不减，见 DISTRIBUTION.md 第三节）"
            }
            if (!text.contains("\"" + url + "\"")) {
                problems += "打赏链接被删了或被改成了别的地址：" + name + " 应为 " + url
            }
        }

        if (!distribution.isFile) {
            problems += "仓库根缺 DISTRIBUTION.md：分发有署名与保留打赏入口的要求，这份文件是它的载体"
        } else {
            val guide = distribution.readText()
            if (!guide.contains("Apache")) {
                problems += "DISTRIBUTION.md 里没有提到 Apache：它必须声明自己不改变 LICENSE 里的授权"
            }
            if (!guide.contains("不是许可证") && !guide.contains("不是许可")) {
                problems += "DISTRIBUTION.md 必须说清「这是指南，不是许可证」，否则会被当成附加限制条款"
            }
        }

        // 两个端都要真把「项目地址」和「打赏入口」画出来。只核 Credits.kt 不够：
        // 数据在册但界面忘了渲染，用户一样看不到 —— 那是最容易漏的一环。
        for ((端, f) in listOf("桌面关于页" to aboutDesktop, "安卓关于页" to aboutAndroid)) {
            if (!f.isFile) {
                problems += "找不到" + 端 + "的源码：" + f.path + "（打赏入口必须两端都有）"
                continue
            }
            val src = f.readText()
            // 核的是**调用点**，不是函数名：函数还写着但没人调用，界面照样是空的。
            // 不认字面量「仓库」而认 Brand.HOMEPAGE：那一行搬进键表之后标签由 strings 取，
            // 写死的标签反而成了「一改文案就红」的绊索；真正要守的是「项目地址是可点的链接」。
            if (!Regex("InfoRowLink\\([^)]*Brand\\.HOMEPAGE").containsMatchIn(src)) {
                problems += 端 + "没有把项目地址那行做成 InfoRowLink(Brand.HOMEPAGE)：项目地址必须能点开"
            }
            val donateUses = Regex("DonateSection").findAll(src).count()
            if (donateUses < 2) {
                problems += 端 + "里 DonateSection 只定义没调用：参考开发者的打赏入口没渲染到界面上"
            }
            if (!src.contains("Credits.items.filter")) {
                problems += 端 + "没有从 Credits 里取打赏条目：入口清单必须来自 core 的 Credits"
            }
        }

        if (problems.isNotEmpty()) {
            throw GradleException(
                "打赏入口与分发指南有 " + problems.size + " 处不合规：\n" + problems.joinToString("\n") +
                    "\n\n参考 docs/75 与 DISTRIBUTION.md：被参考的项目作者自己开的打赏入口只增不减。"
            )
        }
        logger.lifecycle("[donate] 检查通过：" + required.size + " 条打赏入口在册，仓库根有分发指南")
    }
}

// 关于页的致谢由 core/Credits.kt 驱动，NOTICE 的「设计参考」段是同一批人的书面版本。
// 两边容易走散：源码加了人、NOTICE 忘了补，读 NOTICE 的人就以为没参考过。
val checkNoticeCredits = tasks.register("checkNoticeCredits") {
    group = "verification"
    description = "NOTICE 的「设计参考」段必须列全 Credits.kt 里每一条 REFERENCE 致谢"

    val notice = file("NOTICE")
    val credits = file("core/src/main/kotlin/io/github/huang404yan/platypus/core/Credits.kt")
    inputs.files(notice, credits)

    doLast {
        val problems = mutableListOf<String>()
        var passed = 0
        if (!notice.isFile) {
            problems += "仓库根缺 NOTICE：致谢名单的书面版本就在这份文件里"
        } else if (!credits.isFile) {
            problems += "找不到 Credits.kt：" + credits.path
        } else {
            val text = notice.readText()
            val start = text.indexOf("== 设计参考")
            if (start < 0) {
                problems += "NOTICE 里找不到「== 设计参考」段：这一段是「参考了谁」的唯一书面处"
            } else {
                val next = text.indexOf("\n== ", start + 4)
                val section = if (next < 0) text.substring(start) else text.substring(start, next)
                val refs = Regex("name = \"([^\"]+)\",\\s*kind = CreditKind\\.REFERENCE")
                    .findAll(credits.readText())
                    .map { it.groupValues[1] }
                    .toList()
                if (refs.isEmpty()) {
                    problems += "从 Credits.kt 里一条 REFERENCE 都没解析出来：解析规则与源码格式对不上了"
                }
                for (name in refs) {
                    // 只比项目名主体：「PCL2（Plain Craft Launcher 2）」在 NOTICE 里简写作「PCL2」。
                    val key = name.substringBefore("（").trim()
                    if (!section.contains(key)) {
                        problems += "NOTICE 的「设计参考」段缺这条：" + name +
                            "（Credits.kt 的关于页里有它，NOTICE 里没有 —— 两份名单说的不是一回事）"
                    }
                    passed = refs.size
                }
            }
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "NOTICE 与关于页致谢有 " + problems.size + " 处不合规：\n" + problems.joinToString("\n") +
                    "\n\n修法：在 NOTICE 的「== 设计参考」段补上对应条目，写明参照了什么、代码未取。"
            )
        }
        // 通过信息放在最后：先印「通过」再抛错，读日志的人会以为只是警告。
        logger.lifecycle("[notice] 检查通过：" + passed + " 条设计参考在 NOTICE 里都有对应")
    }
}

// ---- 依赖许可清单（2026-12-05，docs/73 §I8） ----
//
// 随包发出去的每一条第三方库，许可证都得能说清楚是哪一种 —— 这是分发的前提，不是文档装饰。
// 靠人手维护的清单一定会烂：加一条依赖、升一次版本，清单不跟着动，而没人会发现。
// 所以做成两件事：
//   1. 跑一次就在 build/platypus/sbom/ 下生成机器可读的清单（纯文本 + JSON），
//      出包时复制进 app image 根目录，用户与下游分发者看得到包里的到底是哪些库；
//   2. 许可证不在 gradle/license-allowlist.txt 里就**让构建红**。
//
// 只读 runtimeClasspath：编译期才用得上、不进包的东西（注解处理器之类）不算在内。
// 许可证取自每个依赖自己的 pom（MavenModule + MavenPomArtifact），不猜、不写死一张表 ——
// 写死的表会在升级时与现实脱节，而读 pom 至少和依赖本体的声明同源。
//
// 采集任务为什么不是「一个任务读四个模块」：Gradle 9 不许一个项目的任务去解析另一个项目的
// 配置，报 "Resolution of the configuration ':core:runtimeClasspath' was attempted without an
// exclusive lock. This is unsafe and not allowed."。所以每个模块各注册一个采集任务，
// 自己解析自己那一份，根任务只读它们写出来的 tsv 做白名单判定与汇总。
val licenseAllowlistFile = file("gradle/license-allowlist.txt")
val licenseSbomDir = layout.buildDirectory.dir("platypus/sbom")

val licenseSbomModules = linkedMapOf(
    ":core" to "runtimeClasspath",
    ":ui" to "jvmRuntimeClasspath",
    ":app-desktop" to "runtimeClasspath",
    ":androidApp" to "releaseRuntimeClasspath",
)

val licenseSbomTasks = licenseSbomModules.map { (modulePath, configurationName) ->
    val moduleName = modulePath.removePrefix(":")
    project(modulePath).tasks.register("sbomForLicenseCheck") {
        group = "verification"
        description = "采集本模块随包发出的第三方依赖与许可证（只读 runtimeClasspath）"

        val outputFile = File(licenseSbomDir.get().asFile, moduleName + ".tsv")
        outputs.file(outputFile)

        doLast {
            val configuration = project.configurations.findByName(configurationName)
                ?: throw GradleException(
                    modulePath + " 下找不到配置 " + configurationName + "：依赖清单会静默漏掉这个模块"
                )
            val components = configuration.incoming.resolutionResult.allComponents
                .filter { it.id is org.gradle.api.artifacts.component.ModuleComponentIdentifier }
                .map { it.id }
            val query = project.dependencies.createArtifactResolutionQuery()
                .forComponents(components)
                .withArtifacts(MavenModule::class.java, MavenPomArtifact::class.java)
                .execute()

            val lines = mutableListOf<String>()
            for (resolved in query.resolvedComponents) {
                val id = resolved.id as org.gradle.api.artifacts.component.ModuleComponentIdentifier
                val poms = resolved.getArtifacts(MavenPomArtifact::class.java)
                    .filterIsInstance<org.gradle.api.artifacts.result.ResolvedArtifactResult>()
                if (poms.isEmpty()) {
                    // 没有 pom 的依赖由根任务统一报「无法判断」，这里留一行空许可证让它看得见。
                    lines += id.group + "\t" + id.module + "\t" + id.version + "\t\t"
                    continue
                }
                val text = poms.first().file.readText()
                val name = Regex("<license>\\s*<name>([^<]*)</name>")
                    .find(text)?.groupValues?.get(1)?.trim().orEmpty()
                val url = Regex("<license>\\s*<url>([^<]*)</url>")
                    .find(text)?.groupValues?.get(1)?.trim().orEmpty()
                lines += id.group + "\t" + id.module + "\t" + id.version + "\t" + name + "\t" + url
            }

            outputFile.parentFile.mkdirs()
            outputFile.writeText(lines.joinToString("\n"))
            logger.lifecycle("[sbom] " + modulePath + "：" + lines.size + " 条依赖")
        }
    }
}

val checkDependencyLicenses = tasks.register("checkDependencyLicenses") {
    group = "verification"
    description = "第三方依赖的许可证必须在 gradle/license-allowlist.txt 里，并给出可分发清单"

    inputs.file(licenseAllowlistFile)
    outputs.dir(licenseSbomDir)
    dependsOn(licenseSbomTasks)

    doLast {
        if (!licenseAllowlistFile.isFile) {
            throw GradleException(
                "缺 gradle/license-allowlist.txt：这张表是「哪些许可证可以随包发」的唯一书面处，" +
                    "没有它就只能一律拦住。"
            )
        }

        // 每行 "SPDX|片段1|片段2"，按 | 切开后除首项外都是匹配片段（转小写做包含判断）。
        // 另有 "@module group:module|SPDX|判定依据" 形式，用于 pom 里压根没写许可证的依赖：
        // 那类东西没法按许可证名匹配，只能按坐标人工判定，判定依据必须写在行里。
        val allLines = licenseAllowlistFile.readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
        val rules = allLines
            .filter { !it.startsWith("@module ") }
            .map { line ->
                val parts = line.split("|").map { it.trim() }.filter { it.isNotEmpty() }
                parts.first() to parts.drop(1)
            }
        val byCoordinates = allLines
            .filter { it.startsWith("@module ") }
            .associate { line ->
                val parts = line.removePrefix("@module ").split("|").map { it.trim() }
                if (parts.size < 2) {
                    throw GradleException("@module 行至少要三段（坐标|SPDX|依据），这一行只有 " + parts.size + " 段：" + line)
                }
                parts[0] to parts[1]
            }
        if (rules.isEmpty()) {
            throw GradleException("gradle/license-allowlist.txt 里一条规则都没有：空表等于一条依赖都不许有。")
        }

        fun matchLicense(pomName: String, pomUrl: String): String? {
            val hay = (pomName + " " + pomUrl).lowercase()
            return rules.firstOrNull { (_, tokens) -> tokens.any { hay.contains(it) } }?.first
        }

        // 同一个库会被多个模块带进来（xz 四个模块都有），问题按集合去重，
        // 否则同一条错会原样印四遍，读的人会以为是四个不同的问题。
        val problems = linkedSetOf<String>()
        val unlicensed = linkedSetOf<String>()
        // 同一个库可能被多个模块带进来，按 group:module 去重（版本已由 Gradle 解决冲突收敛）。
        val rows = sortedMapOf<String, List<String>>()
        var collected = 0

        for (moduleName in licenseSbomModules.keys.map { it.removePrefix(":") }) {
            val file = File(licenseSbomDir.get().asFile, moduleName + ".tsv")
            if (!file.isFile) {
                problems += "采集结果缺失：" + file.absolutePath + "（" + moduleName + " 的依赖没被列进来）"
                continue
            }
            for (raw in file.readLines()) {
                if (raw.isBlank()) continue
                val cells = raw.split("\t")
                if (cells.size < 5) {
                    problems += "采集结果这一行格式不对：" + raw
                    continue
                }
                val group = cells[0]
                val name = cells[1]
                val version = cells[2]
                val licenseName = cells[3]
                val licenseUrl = cells[4]
                collected += 1
                val key = group + ":" + name
                if (licenseName.isEmpty() && licenseUrl.isEmpty()) {
                    // pom 不给许可证时只能按坐标查人工判定表；查不到才算「无法判断」。
                    val judged = byCoordinates[key]
                    if (judged == null) {
                        unlicensed += key + ":" + version
                    } else if (!rows.containsKey(key)) {
                        rows[key] = listOf(group, name, version, judged, "(pom 无声明，见 license-allowlist.txt)")
                    }
                    continue
                }
                val spdx = matchLicense(licenseName, licenseUrl)
                if (spdx == null) {
                    problems += key + ":" + version + " 的许可证是「" +
                        licenseName.ifEmpty { licenseUrl } + "」，不在 gradle/license-allowlist.txt 里"
                }
                if (!rows.containsKey(key)) {
                    rows[key] = listOf(group, name, version, spdx ?: licenseName.ifEmpty { licenseUrl }, licenseUrl)
                }
            }
        }

        if (collected == 0) {
            throw GradleException(
                "一条依赖都没采集到：采集任务没跑，或者模块名配错了。空清单会让检查假通过，所以这里直接拦住。"
            )
        }

        // 有 pom 但 pom 里没写许可证，与「许可证不认识」是两回事，分开报，免得混成一条看不懂的错。
        if (unlicensed.isNotEmpty()) {
            problems += "这些依赖的 pom 里没有许可证声明，无法判断能不能随包发：" + unlicensed.joinToString("、")
        }

        if (problems.isNotEmpty()) {
            throw GradleException(
                "依赖许可检查有 " + problems.size + " 处问题：\n" + problems.joinToString("\n") +
                    "\n\n修法：确认这条依赖的许可证后，在 gradle/license-allowlist.txt 里加一行（含理由）；" +
                    "若是新引入的依赖，先想清楚它能不能随二进制分发，再决定加不加。"
            )
        }

        val dir = licenseSbomDir.get().asFile
        dir.mkdirs()
        val text = buildString {
            appendLine("鸭嘴兽启动器 第三方依赖清单")
            appendLine("由 gradlew checkDependencyLicenses 生成，不要手改。条目数：" + rows.size)
            appendLine()
            appendLine("许可证\t组\t版本\t依赖")
            for (row in rows.values) {
                appendLine(row[3] + "\t" + row[0] + "\t" + row[2] + "\t" + row[1])
            }
        }
        File(dir, "THIRD-PARTY.txt").writeText(text)

        fun jsonEscape(v: String): String = v.replace("\\", "\\\\").replace("\"", "\\\"")
        val json = buildString {
            appendLine("{")
            appendLine("  \"formatVersion\": 1,")
            appendLine("  \"generatedBy\": \"checkDependencyLicenses\",")
            appendLine("  \"dependencies\": [")
            val list = rows.values.toList()
            list.forEachIndexed { index, row ->
                append(
                    "    {\"group\": \"" + jsonEscape(row[0]) + "\", \"name\": \"" + jsonEscape(row[1]) +
                        "\", \"version\": \"" + jsonEscape(row[2]) + "\", \"license\": \"" +
                        jsonEscape(row[3]) + "\", \"licenseUrl\": \"" + jsonEscape(row[4]) + "\"}"
                )
                appendLine(if (index == list.lastIndex) "" else ",")
            }
            appendLine("  ]")
            appendLine("}")
        }
        File(dir, "THIRD-PARTY.json").writeText(json)

        logger.lifecycle(
            "[sbom] " + rows.size + " 条依赖的许可证都在白名单内；清单：" +
                File(dir, "THIRD-PARTY.txt").absolutePath
        )
    }
}

// ---- 端上不许自己调系统外壳（2026-11-28） ----
//
// 「打开文件夹 / 打开文件 / 打开浏览器 / 复制文字」这四件事，动手前在界面上手写了十二份：
// 八处 java.awt.Desktop（各自判一遍 isDesktopSupported、各有各的失败话术，其中两份逐字相同）、
// 四份剪贴板。共同后果不是啰嗦，是**失败时的说法有十二种**，用户看到哪一句取决于他点的是哪个按钮；
// 而且安卓端一行都复用不了 —— 那边的对应物是 Intent，不是 AWT。
//
// 现在有两份实现：app-desktop 的 DesktopSystemShell（AWT）与 androidApp 的 AndroidSystemShell（Intent /
// ClipboardManager）。界面只认 core/contract 的 SystemShell，两端页面一行不用改。
// 这条规则守住「不许再长回去」：端上出现 java.awt.Desktop / Toolkit.getDefaultToolkit 就是绕过接口。
//
// 为什么不去抓 systemClipboard 这个变量名：AccountTab 里的 systemClipboard 是 Compose 的
// LocalClipboardManager（那是本地状态，不是系统剪贴板），抓词面会误报。只认 Toolkit 那一族。
val checkSystemShellAccess = tasks.register("checkSystemShellAccess") {
    group = "verification"
    description = "端上不许自己调系统外壳（桌面 AWT / 安卓 Intent 与剪贴板），打开与复制统一走 contract 的 SystemShell"

    val scanned = listOf("ui", "app-desktop", "androidApp")
    inputs.files(scanned.map { fileTree(it) { include("src/**/*.kt") } })

    doLast {
        // 这两份实现本身就是「拿系统 API 干活」的那一层，它们当然要用 AWT / Intent。
        val allowedFiles = listOf(
            "app-desktop/src/main/kotlin/io/github/huang404yan/platypus/desktop/system/DesktopSystemShell.kt",
            "androidApp/src/main/kotlin/io/github/huang404yan/platypus/launcher/preview/AndroidSystemShell.kt",
        )
        // 只认这几件事：桌面壳（Desktop）、AWT 剪贴板（java.awt.datatransfer）、安卓的 Intent 与系统剪贴板。
        // java.awt.Desktop 与 Desktop.getDesktop 要分开列：后者常以 import 之后的简名出现，
        // 只抓全限定名会漏掉。
        //
        // 为什么**不**抓 Toolkit 整个族：app-desktop 的 Tray 与 ToastCard 拿
        // Toolkit.getDefaultToolkit().getScreenInsets() 读任务栏占位来算气泡位置 ——
        // 那是窗口几何，不是「打开东西 / 复制文字」，收进 SystemShell 既没意义也塞不进去。
        // 规则按「要统一的那件事」写，不按关键字面写（checkProcessBoundaries 第一版就栽在这）。
        // 安卓那两个也照同一件事写，不照关键字面写：
        //
        // - 抓 `Intent.ACTION_VIEW` 而不是 `startActivity`：MainActivity 的 openAllFilesSettings
        //   也调 startActivity，但它跳的是系统设置页（ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION），
        //   不是「打开东西 / 复制文字」这四件事里的任何一件，抓词面就会逼着给它开豁免。
        // - 抓 `ClipData.newPlainText` 与 `setPrimaryClip` 而不是 `ClipboardManager`：
        //   桌面端 AccountTab 里的 `ClipboardManager` 是 Compose 的 LocalClipboardManager
        //   （管密码框的复制出口），与系统剪贴板是两回事。与上面不抓 systemClipboard 同理。
        val patterns = listOf(
            Regex("java\\.awt\\.Desktop"),
            Regex("(?<![A-Za-z0-9_.])Desktop\\.getDesktop\\("),
            Regex("java\\.awt\\.datatransfer\\."),
            Regex("Toolkit\\.getDefaultToolkit\\(\\)\\.systemClipboard"),
            Regex("(?<![A-Za-z0-9_])Intent\\.ACTION_VIEW"),
            Regex("(?<![A-Za-z0-9_])ClipData\\.new[A-Za-z]+\\("),
            Regex("\\.setPrimaryClip\\("),
        )
        val problems = mutableListOf<String>()
        for (module in scanned) {
            val srcRoot = file(module).resolve("src")
            if (!srcRoot.isDirectory) continue
            srcRoot.walkTopDown()
                .filter {
                    it.isFile && it.name.endsWith(".kt") &&
                        !it.invariantSeparatorsPath.contains("/src/test/") &&
                        !it.invariantSeparatorsPath.contains("/src/jvmTest/")
                }
                .forEach { source ->
                    val rel = source.relativeTo(rootProject.projectDir).invariantSeparatorsPath
                    if (allowedFiles.contains(rel)) return@forEach
                    source.readLines().forEachIndexed { index, line ->
                        val trimmed = line.trim()
                        if (trimmed.startsWith("//") || trimmed.startsWith("*")) return@forEachIndexed
                        val hit = patterns.firstOrNull { it.containsMatchIn(trimmed) }
                        if (hit != null) problems += rel + ":" + (index + 1) + "  " + trimmed
                    }
                }
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "端上有 " + problems.size + " 处自己调系统外壳：\n" + problems.joinToString("\n") +
                    "\n\n界面只该说「打开这个 / 复制这段」，判断与话术都在 core/contract/system/SystemShell.kt 的实现里。" +
                    "桌面实现是 app-desktop 的 DesktopSystemShell，安卓是 androidApp 的 AndroidSystemShell。",
            )
        }
        logger.lifecycle("[shell] 检查通过：端上没人自己调桌面壳、AWT 剪贴板、安卓 Intent 与系统剪贴板，系统外壳只有两份实现")
    }
}

// ---- 端上不许自己弹文件选择器（2026-11-28） ----
//
// 「让用户挑一个路径」这件事，动手前在 ui 里有四份实现：DirectoryPicker 一份（选目录）、
// FileDialogs 两份（选已存在文件、选保存位置）、ModpackSection 里一份（选整合包，用的是
// AWT 的 FileDialog）。每一份都自己配一遍 JFileChooser：自己设 UIManager 外观、自己设
// fileSelectionMode、自己决定「给的起始目录还能不能用」、自己决定点取消返回什么。
//
// 后果不是啰嗦，是同一件事长出两种行为：选整合包弹的是 AWT 原生窗口（中文系统上按钮是英文），
// 选目录弹的是 Swing 的（按钮是中文）。用户不会知道那是两个组件，只会觉得这工具在某些地方
// 是半成品；而「点取消」在四处的含义也不完全一样。
//
// 现在唯一实现是 app-desktop 的 DesktopFilePickers，界面只认 core/contract 的 FilePickers。
// 这条规则守住「不许再长回去」。
//
// 为什么不去抓整个 java.awt：ui 的 Shortcuts 与 KeyboardShortcutHook 用 java.awt.event.KeyEvent
// 做快捷键，那是按键不是文件对话框，抓面会误报。规则按「要统一的那件事」写，不按关键字面写
// （checkProcessBoundaries 与 checkSystemShellAccess 第一版都栽在这一点上）。
val checkFilePickerAccess = tasks.register("checkFilePickerAccess") {
    group = "verification"
    description = "端上不许自己建文件选择窗口，挑路径统一走 contract 的 FilePickers"

    val scanned = listOf("ui", "app-desktop", "androidApp")
    inputs.files(scanned.map { fileTree(it) { include("src/**/*.kt") } })

    doLast {
        // 这条实现本身就是「拿 Swing 对话框干活」的那一层。
        val allowedFiles = listOf(
            "app-desktop/src/main/kotlin/io/github/huang404yan/platypus/desktop/system/DesktopFilePickers.kt",
        )
        val patterns = listOf(
            Regex("javax\\.swing\\.JFileChooser"),
            Regex("(?<![A-Za-z0-9_.])(JFileChooser|FileDialog)"),
            Regex("UIManager\\.setLookAndFeel"),
        )
        val problems = mutableListOf<String>()
        for (module in scanned) {
            val srcRoot = file(module).resolve("src")
            if (!srcRoot.isDirectory) continue
            srcRoot.walkTopDown()
                .filter {
                    it.isFile && it.name.endsWith(".kt") &&
                        !it.invariantSeparatorsPath.contains("/src/test/") &&
                        !it.invariantSeparatorsPath.contains("/src/jvmTest/")
                }
                .forEach { source ->
                    val rel = source.relativeTo(rootProject.projectDir).invariantSeparatorsPath
                    if (allowedFiles.contains(rel)) return@forEach
                    source.readLines().forEachIndexed { index, line ->
                        val trimmed = line.trim()
                        if (trimmed.startsWith("//") || trimmed.startsWith("*")) return@forEachIndexed
                        val hit = patterns.firstOrNull { it.containsMatchIn(trimmed) }
                        if (hit != null) problems += rel + ":" + (index + 1) + "  " + trimmed
                    }
                }
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "端上有 " + problems.size + " 处自己弹文件选择窗口：\n" + problems.joinToString("\n") +
                    "\n\n界面只该说「让用户挑一个路径」，配外观、起始目录、取消语义都在 core/contract/system/FilePickers.kt 的实现里。" +
                    "桌面实现是 app-desktop 的 DesktopFilePickers；安卓将来另写一份走 ActivityResultLauncher，界面一行不用改。",
            )
        }
        logger.lifecycle("[pick] 检查通过：端上没人自己弹文件选择窗口，挑路径只有 DesktopFilePickers 一处")
    }
}
// ---- 服务端控制台只许剩界面（docs/66 阶段 4、docs/73 G5，2026-11-29） ----
//
// 搬迁之前的形态：状态和「跑进程」写在同一个 ui 文件里——
// ServerRuntime 一个 object 里同时有 StateFlow、CoroutineScope、ProcessHost 调用、
// RCON 重试与日志截断。后果是「服务端怎么跑」这件事只能靠 Swing 起来测，
// 安卓端想复用一行都得先把它从 Compose 文件里摘出来。
//
// 搬完之后这条守的是「别搬回去」：ServerConsole*.kt 只该有 Composable。
// 口径是三档，不是一刀切：
//   一、状态与协程 —— MutableStateFlow / StateFlow / CoroutineScope 硬禁
//      （rememberCoroutineScope 放行：界面自己起个作用域响应点击，本来就是界面的事）。
//   二、进程 —— ProcessHost / ProcessRequest / RunningProcess / ProcessBuilder 硬禁。
//   三、只扫文件名以 ServerConsole 开头的界面文件，不扫整个 ui：
//      LinkPage 里那一处 ProcessRequest 是「联机页开服」的另一件事（docs/73 的 F 批），
//      拿这条去卡它会红成误报。
val checkServerConsoleSplit = tasks.register("checkServerConsoleSplit") {
    group = "verification"
    description = "服务端控制台的界面文件里不许出现状态流、协程作用域与进程调用，它们都在 core/engine/server"

    val scanned = fileTree(file("ui")) {
        include("src/**/ServerConsole*.kt")
        exclude("src/**/test/**")
        exclude("src/**/jvmTest/**")
    }
    inputs.files(scanned)

    doLast {
        val patterns = listOf(
            Regex("(?<![A-Za-z0-9_])MutableStateFlow"),
            Regex("(?<![A-Za-z0-9_])StateFlow"),
            Regex("(?<![A-Za-z0-9_])CoroutineScope"),
            Regex("(?<![A-Za-z0-9_])SupervisorJob"),
            Regex("(?<![A-Za-z0-9_.])(ProcessHost|ProcessRequest|RunningProcess|ProcessBuilder)"),
        )
        val problems = mutableListOf<String>()
        scanned.forEach { source ->
            val rel = source.relativeTo(rootProject.projectDir).invariantSeparatorsPath
            source.readLines().forEachIndexed { index, line ->
                val trimmed = line.trim()
                if (trimmed.startsWith("//") || trimmed.startsWith("*")) return@forEachIndexed
                val hit = patterns.firstOrNull { it.containsMatchIn(trimmed) }
                if (hit != null) problems += rel + ":" + (index + 1) + "  " + trimmed
            }
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "服务端控制台的界面文件里有 " + problems.size + " 处跑逻辑：" + "\n" + problems.joinToString("\n") +
                    "\n\n" + "「服务端怎么跑」只在 core/engine/server/ServerRuntime.kt 一处：状态、协程、起进程、" +
                    "RCON 重试与日志截断都在那里。界面只读 ServerConsoleState、调 ServerRuntime 的方法。" +
                    "搬之前的状态见 docs/66 阶段 4 与 docs/73 的 G5。",
            )
        }
        logger.lifecycle("[console] 检查通过：服务端控制台界面文件只剩 Composable")
    }
}
// ---- 界面文案必须走 i18n（docs/73 H3，2026-12-05）----
//
// 国际化（docs/73 H3）不是一次性把所有中文搬完，而是「一页一页搬，搬过的页不许退回去」。
// 现在的形态天然会退：写页面时顺手敲一句中文，编译通过、界面正常，只有英文用户看不见字，
// 而这种错没人会去测 —— 所以拿一条机器检查把它挡住。
//
// 三件事，各自对应一种真实的退步方式：
//   一、已搬过的文件里出现中文字符串字面量 —— 新加的句子没走键，一半英文一半中文。
//   二、已搬过的文件里找不到 LocalUiStrings.current —— 中文是被删掉了，不是被翻译了：
//      编译过、英文界面正常、中文界面空一片，比第一种更难发现。
//   三、声明了 TOOLBOX_ 前缀的键却没人引用 —— 键加进去忘了接上（或接了又改回字面量），
//      两种语言都翻好却谁也看不见。
//
// 注释里的中文一律放行：KDoc 是给维护者看的，本来就不该翻译。
//
// 新搬一页就往 migratedPages 里加一行、往 scopedKeys 里加一条前缀。
// 这是一条「只增不减」的清单：哪天想删里头的条目，先回答「那页会退回中文吗」。
val migratedUiPages = listOf(
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/ToolboxPage.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/SettingsPage.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/InstanceDetailPanel.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/InstancePage.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/LaunchPage.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/HelpPage.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/LinkPage.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/InstalledModsSection.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/SavesPanel.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/DownloadsPage.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/ServerPage.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/AccountTab.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/ModsPage.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/ModpackSection.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/ServerConfigPanel.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/PacksPage.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/SearchHints.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/DiagnosticPage.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/TerracottaSection.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/JavaTab.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/ExportPanel.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/GameRootRelocationCard.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/About.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/App.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/ServerScheduleCard.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/GroupDialog.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/BatchGroupDialog.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/UpdateSection.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/ServerAdoptionCard.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/ScreenshotsPanel.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/CopyInstanceDialog.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/ServerListPanel.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/ServerStatusCard.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/ComponentList.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/LogFilterBar.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/ServerConsole.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/NewsCard.kt",
    // 第三十六批：这几个文件原本是「对话框 / 小组件」，以前没进清单；这一批把正文换成键之后一起纳管。
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/NoteDialog.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/ImportFromDialog.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/MemorySlider.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/VersionScopeRow.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/LockMark.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/PinMark.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/AutoScrollLogList.kt",
    "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/GlobalSearchDialog.kt",
)

// 键前缀 → 这个前缀的键该在哪个模块的哪片源码里被引用。界面正文键按页面分族，一族对应一页。
val scopedKeyPrefixes = listOf(
    Triple("TOOLBOX_", "ui", "src/jvmMain/**/*.kt"),
    Triple("SETTINGS_", "ui", "src/jvmMain/**/*.kt"),
    Triple("DETAIL_", "ui", "src/jvmMain/**/*.kt"),
    Triple("INSTANCE_", "ui", "src/jvmMain/**/*.kt"),
    Triple("LAUNCH_", "ui", "src/jvmMain/**/*.kt"),
    Triple("LINK_", "ui", "src/jvmMain/**/*.kt"),
    // 陶瓦卡这一族（66 个键）在 TerracottaSection 与 core 的 Terracotta/TerracottaClient 里取用，
    // core 那两个文件不在 ui 里，所以只要求 ui 侧出现一次。
    Triple("LINK_TC_", "ui", "src/jvmMain/**/*.kt"),
    Triple("MOD_", "ui", "src/jvmMain/**/*.kt"),
    Triple("SAVES_", "ui", "src/jvmMain/**/*.kt"),
    Triple("DOWNLOADS_", "ui", "src/jvmMain/**/*.kt"),
    Triple("SERVER_", "ui", "src/jvmMain/**/*.kt"),
    Triple("ACCOUNT_", "ui", "src/jvmMain/**/*.kt"),
    Triple("MODS_", "ui", "src/jvmMain/**/*.kt"),
    Triple("MODPACK_", "ui", "src/jvmMain/**/*.kt"),
    // PROP_ 与 SERVERPLAYER_ 两族不登记：它们以 UiText 值写进 core 的字段表与 levelLabel，
    // 页面只写 strings[field.label]，从来不出现 UiText.<键>。完整由 UiStringsTest 逐字段保证。
    Triple("SERVERCFG_", "ui", "src/jvmMain/**/*.kt"),
    // PACKS_KIND_ 三条在 core 的 PackKind.labelOf(...) 里取用，见下；其余 PACKS_ 键都在页面里。
    Triple("PACKS_", "ui", "src/jvmMain/**/*.kt"),
    Triple("SEARCH_", "ui", "src/jvmMain/**/*.kt"),
    // NET_ 族不在此列：那 21 个键都在 core 的 NetworkDiagnosis 与 UiStrings 方法里取用，页面不直接写。
    Triple("DIAG_", "ui", "src/jvmMain/**/*.kt"),
    // INSTALL_ / IMPORT_ 两族在 InstallRunners.kt 里取用（它是 object，拿不到 LocalUiStrings，
    // 只能走默认参），所以这一页不进 migratedUiPages，但键仍要求在 ui 里出现。
    Triple("INSTALL_", "ui", "src/jvmMain/**/*.kt"),
    Triple("IMPORT_", "ui", "src/jvmMain/**/*.kt"),
    Triple("JAVA_", "ui", "src/jvmMain/**/*.kt"),
    Triple("EXPORT_", "ui", "src/jvmMain/**/*.kt"),
    // 关于页这一族 25 条在 About.kt 里取。CREDIT_KIND_ 四条（分组标题「使用了代码」这类）
    // 前缀不叫 ABOUT_，只在 core 的 CreditKind.labelOf 里取，不受前缀约束，由 UiStringsTest 逐键保证。
    Triple("ABOUT_", "ui", "src/jvmMain/**/*.kt"),
    Triple("APP_", "ui", "src/jvmMain/**/*.kt"),
    Triple("SCHED_", "ui", "src/jvmMain/**/*.kt"),
    Triple("GROUP_", "ui", "src/jvmMain/**/*.kt"),
    Triple("UPDATE_", "ui", "src/jvmMain/**/*.kt"),
    Triple("ADOPT_", "ui", "src/jvmMain/**/*.kt"),
    Triple("SHOTS_", "ui", "src/jvmMain/**/*.kt"),
    // COPY_SCOPE_* 三条在 core 的 InstanceCopyScope.labelOf/detailOf 里取，页面只调那两个方法。
    Triple("COPY_", "ui", "src/jvmMain/**/*.kt"),
    Triple("SLIST_", "ui", "src/jvmMain/**/*.kt"),
    Triple("SRVSTATUS_", "ui", "src/jvmMain/**/*.kt"),
    Triple("LOG_", "ui", "src/jvmMain/**/*.kt"),
    Triple("COMP_", "ui", "src/jvmMain/**/*.kt"),
    Triple("CONSOLE_", "ui", "src/jvmMain/**/*.kt"),
    Triple("NEWS_", "ui", "src/jvmMain/**/*.kt"),
    Triple("ADVICE_", "ui", "src/jvmMain/**/*.kt"),
    // 第三十六批：备份/还原收尾句、备注对话框、从别的启动器导入、换机迁移、界面缩放、
    // 系统外壳、文件选择器、内存滑条、全局搜索对话框、首次运行选模式、版本范围、锁定与收藏、日志回到底部。
    Triple("ARCHIVE_", "ui", "src/jvmMain/**/*.kt"),
    Triple("SETTINGS_XFER_", "ui", "src/jvmMain/**/*.kt"),
    Triple("UI_SCALE_", "ui", "src/jvmMain/**/*.kt"),
    Triple("SHELL_", "ui", "src/jvmMain/**/*.kt"),
    Triple("PICK_", "ui", "src/jvmMain/**/*.kt"),
    Triple("MEMORY_", "ui", "src/jvmMain/**/*.kt"),
    Triple("VERSION_SCOPE_", "ui", "src/jvmMain/**/*.kt"),
    Triple("LOCK_MARK_", "ui", "src/jvmMain/**/*.kt"),
    Triple("PIN_MARK_", "ui", "src/jvmMain/**/*.kt"),
    Triple("LOG_RETURN_", "ui", "src/jvmMain/**/*.kt"),
    // 第三十七批：手机端侧栏自己的一套导航键。安卓侧的目录结构与桌面不同（src/main 而不是
    // src/jvmMain），所以模块与 pattern 都要单独写一条，不能复用上面那些 ui 条目。
    Triple("ANDROID_", "androidApp", "src/main/**/*.kt"),
)

// 不在 ui 里直接查、但确实被取用的键：只被别的键借去拼句子，或由 core / androidApp 取用（检查只扫 ui）。
// TOOLBOX_CLEAN_NOTHING 就是这种 —— 清理结果一句话里「一个都没删」那条分支是它，
// 单独要求 ui 里出现一次等于逼人在页面上多写一句没人看的话。
val keysUsedInsideStrings = setOf(
    "TOOLBOX_CLEAN_NOTHING",
    // 服务端运行器迁入 core 后这几句只在 core 里取用，界面不直接写键。
    "SERVER_BUSY",
    "SERVER_CANCELLED",
    // 同上：服务端内存两句话术只在 ServerInstallRunner 取用；SERVER_MEMORY_LABEL 只在安卓 ServerPage。
    "SERVERCFG_MEMORY_NO_SCRIPT",
    "SERVERCFG_MEMORY_NO_XMX",
    "SERVER_MEMORY_LABEL",
    // 实例批量更新里「没有能安装的文件」只在 core 的 InstanceBatchOps 取用。
    "INSTANCE_BATCH_UPDATE_NO_TARGET",
    // 主框架这一条只在 appRunningTitle(...) 的「什么都没在跑」分支里取，页面上没有单独一行。
    "APP_RUNNING_NONE",
    // 备份与定时卡这一条只在 schedRestartSummary(...) 的「不限次数」分支里取，页面上没有单独一行。
    "SCHED_RESTART_UNLIMITED",
    // 下面三条只被分组对话框的 groupRenameTitle(...) / groupRenameHint(...) / groupEntryLabeled(...) 借去拼句子。
    "GROUP_ENTRY_LABELED",
    "GROUP_RENAME_TITLE",
    "GROUP_RENAME_HINT",
    // 导出整合包这 14 条只在 core 的 ModpackExport 里拼包内提示与进度步骤名，界面不直接写这些键。
    "EXPORT_STEP_COLLECT",
    "EXPORT_STEP_CHECK_MODRINTH",
    "EXPORT_STEP_FINGERPRINT",
    "EXPORT_STEP_CHECK_CURSEFORGE",
    "EXPORT_STEP_WRITE_ZIP",
    "EXPORT_STEP_HASH",
    "EXPORT_STEP_DONE",
    "EXPORT_NETWORK_DOWN",
    "EXPORT_OFFLINE_NOTE",
    "EXPORT_CANCELLED",
    "EXPORT_DEFAULT_AUTHOR",
    "EXPORT_FORMAT_MCBBS_LABEL",
    "EXPORT_FORMAT_CURSE_LABEL",
    "EXPORT_FORMAT_MRPACK_LABEL",
    // 「已保存。」只在 strings.savedNote(...) 的开头出现，页面上没有单独一行。
    "SETTINGS_SAVED",
    // 下面五个只被实例详情页用到的 UiStrings 方法借去拼句子，页面本身不写 UiText.<键>。
    "DETAIL_READING_MANIFEST",
    "DETAIL_NONE",
    "DETAIL_ISOLATION_OFF",
    "DETAIL_SHARED_NOTE",
    "DETAIL_DATAPACKS",
    // 这两个只被实例页的 registerAllButton(...) / newCardTarget(...) 取用，页面不直接写键。
    "INSTANCE_REGISTER_ALL",
    "INSTANCE_REGISTER_ALL_FILTERED",
    "INSTANCE_NEW_NEED_DIR",
    // 启动页这五个只被 emptyRootHintLine(...) / javaRowTitle(...) / authSetupFailedLine(...) 借去拼句子。
    "LAUNCH_EMPTY_ROOT_HEAD",
    "LAUNCH_EMPTY_ROOT_IN_PLACE",
    "LAUNCH_EMPTY_ROOT_ELSEWHERE",
    "LAUNCH_JAVA_MANAGED",
    "LAUNCH_FAIL_AUTH_SETUP",
    "LAUNCH_BACKUP_FAILED",
    "LAUNCH_BACKUP_DONE",
    // 联机页这一个只被 linkLanSubtitle(...) 借去拼「局域网地址（网卡 X）」。
    "LINK_LAN_ADDR",
    // 陶瓦卡的这六个只被 UiStrings 的 linkTerracotta* 方法借去拼句子，页面本身不写 UiText.<键>。
    "LINK_TC_VERSION_UNKNOWN",
    "LINK_TC_ROOM_CODE",
    "LINK_TC_DIRECT_ADDR",
    "LINK_TC_CANNOT_REACH",
    "LINK_TC_REQUEST_CANCELLED",
    "LINK_TC_CANCELLED",
    // 陶瓦卡剩下这 33 个键只在 core 的 Terracotta / TerracottaClient 里取用（阶段名、难度、
    // 异常类型、状态句都是 core 解析出来的），页面写 strings[UiText.…] 的只有另外那 33 个。
    "LINK_TC_STAGE_WAITING",
    "LINK_TC_STAGE_HOST_SCANNING",
    "LINK_TC_STAGE_HOST_STARTING",
    "LINK_TC_STAGE_HOST_OK",
    "LINK_TC_STAGE_GUEST_CONNECTING",
    "LINK_TC_STAGE_GUEST_STARTING",
    "LINK_TC_STAGE_GUEST_OK",
    "LINK_TC_STAGE_EXCEPTION",
    "LINK_TC_STAGE_IDLE_NOT_RUNNING",
    "LINK_TC_DIFFICULTY_EASIEST",
    "LINK_TC_DIFFICULTY_SIMPLE",
    "LINK_TC_DIFFICULTY_MEDIUM",
    "LINK_TC_DIFFICULTY_TOUGH",
    "LINK_TC_DIFFICULTY_EVALUATING",
    "LINK_TC_EXCEPTION_PEER_GONE",
    "LINK_TC_EXCEPTION_HOST_LEFT",
    "LINK_TC_EXCEPTION_LOCAL_CRASH",
    "LINK_TC_EXCEPTION_PEER_CRASH",
    "LINK_TC_EXCEPTION_HOST_GAME_CLOSED",
    "LINK_TC_EXCEPTION_CODE_MISMATCH",
    "LINK_TC_EXCEPTION_UNKNOWN",
    "LINK_TC_CODE_FORMAT",
    "LINK_TC_CODE_CHECKSUM",
    "LINK_TC_NOTE_HOST_ENDED",
    "LINK_TC_NOTE_GUEST_ENDED",
    "LINK_TC_NOT_INSTALLED_HINT",
    "LINK_TC_NOT_INSTALLED_START",
    "LINK_TC_STATUS_NOT_RUNNING",
    "LINK_TC_STATUS_IDLE",
    "LINK_TC_STATUS_HOST_SCANNING",
    "LINK_TC_STATUS_STARTED_NO_ROOM",
    "LINK_TC_STATUS_GUEST_OK",
    "LINK_TC_WAITING_FOR_LAN",
    // 模组区这一个只被 modConflictPresentLine(...) 借去拼「双方都声明了」。
    "MOD_CONFLICT_MUTUAL",
    // 存档页这两个只被 savesEditUnreadable(...) / savesSettingsSummary(...) 借去拼句子。
    "SAVES_WRITE_UNREADABLE",
    "SAVES_GAME_TYPE_UNKNOWN",
    "ACCOUNT_CODE_NO_WAIT",
    // 这个键在 core 的 ModpackKind.labelOf(...) 里取用，不在 ui 里。
    "MODPACK_KIND_UNKNOWN",
    // 这七个步骤名只在 core 的 InstallStep.labelOf(...) 里取用，页面写 step.labelOf(strings)。
    // INSTANCE_STEP_IDLE 不在此列：启动页自己还有一处直接写 UiText.INSTANCE_STEP_IDLE。
    "INSTANCE_STEP_PLANNING",
    "INSTANCE_STEP_DOWNLOADING",
    "INSTANCE_STEP_JAVA_CHECK",
    "INSTANCE_STEP_JAVA_INSTALL",
    "INSTANCE_STEP_LOADER",
    "INSTANCE_STEP_REGISTERING",
    "INSTANCE_STEP_DONE",
    // 这三个键在 core 的 PackKind.labelOf(...) 里取用，页面只写 kind.labelOf(strings)。
    "PACKS_KIND_SHADER",
    "PACKS_KIND_RESOURCE",
    "PACKS_KIND_DATAPACK",
    // 这两个只在 core 的 UiStrings.javaCounts(...) / javaDiagnosisHeadline(...) 里拼句子，
    // 页面上没有单独一行写它们。
    "JAVA_COUNTS_NONE",
    "JAVA_DIAG_CLEAN",
    // 这十个只被 core 的 ModpackExportCategory.label()/note() 的 when(this) 借去取文案，
    // 页面写 category.label(strings)，从不出现 UiText.EXPORT_CATEGORY_<分类>。
    "EXPORT_CATEGORY_MODS_LABEL",
    "EXPORT_CATEGORY_MODS_NOTE",
    "EXPORT_CATEGORY_CONFIG_LABEL",
    "EXPORT_CATEGORY_CONFIG_NOTE",
    "EXPORT_CATEGORY_RESOURCE_PACKS_LABEL",
    "EXPORT_CATEGORY_RESOURCE_PACKS_NOTE",
    "EXPORT_CATEGORY_SHADER_PACKS_LABEL",
    "EXPORT_CATEGORY_SHADER_PACKS_NOTE",
    "EXPORT_CATEGORY_SAVES_LABEL",
    "EXPORT_CATEGORY_SAVES_NOTE",
    // 这八个只在 core 的 GameRootRelocation.plan()/relocate() 里取用 —— 拦下理由与提示句
    // 由那里拼好后经 FailureReason.message/hint 交给页面，页面只显示 reason。
    "SETTINGS_RELOCATE_BLOCKER_SAME_PATH",
    "SETTINGS_RELOCATE_BLOCKER_TARGET_INSIDE_SOURCE",
    "SETTINGS_RELOCATE_BLOCKER_SOURCE_INSIDE_TARGET",
    "SETTINGS_RELOCATE_BLOCKER_TARGET_IS_FILE",
    "SETTINGS_RELOCATE_BLOCKER_NOT_EMPTY",
    "SETTINGS_RELOCATE_HINT_RETRY",
    "SETTINGS_RELOCATE_HINT_CANNOT_CREATE",
    "SETTINGS_RELOCATE_HINT_COPY_FAILED",
    "SHOTS_TODAY",
    "SHOTS_YESTERDAY",
    // 这三条只在 core 的 InstanceCopyScope.labelOf(...) / detailOf(...) 里取用，
    // 页面写 option.labelOf(strings)，从不出现 UiText.COPY_SCOPE_<作用域>。
    "COPY_SCOPE_VERSION_ONLY_LABEL",
    "COPY_SCOPE_VERSION_ONLY_DETAIL",
    "COPY_SCOPE_WITH_SAVES_LABEL",
    "COPY_SCOPE_WITH_SAVES_DETAIL",
    "COPY_SCOPE_WITH_DATA_LABEL",
    "COPY_SCOPE_WITH_DATA_DETAIL",
    // 这条只被 UiStrings.copyResultCarried(...) 借去拼「只带了版本文件」。
    "COPY_RESULT_VERSION_ONLY",
    // 这三条只被 core 的 GlobalSearch.Kind.labelOf(...) 取用，页面写 kind.labelOf(strings)。
    "SEARCH_KIND_INSTANCE",
    "SEARCH_KIND_MOD",
    "SEARCH_KIND_PLACE",
    // 服务端报错横幅这 39 条（13 个短标签 + 13 条说明 + 13 条下一步）只在 core 的
    // ServerAdvice 里取用：Kind.labelOf(...) 与 inspect(...) 把它们填进 Advice，
    // 页面写 advice.title(strings)，从不出现 UiText.ADVICE_KIND_<K> / ADVICE_RULE_<K>_*。
    // 空列表引导卡那 31 条 GUIDE_* 同理，只在 core 的 EmptyGuide 里取用，前缀不登记。
    "ADVICE_KIND_EULA",
    "ADVICE_KIND_PORT_IN_USE",
    "ADVICE_KIND_JAVA_VERSION",
    "ADVICE_KIND_MISSING_DEPENDENCY",
    "ADVICE_KIND_CLIENT_MOD_ON_SERVER",
    "ADVICE_KIND_BROKEN_MOD_FILE",
    "ADVICE_KIND_LOADER_LIBRARIES",
    "ADVICE_KIND_MAIN_CLASS",
    "ADVICE_KIND_WORLD_VERSION",
    "ADVICE_KIND_WORLD_CORRUPT",
    "ADVICE_KIND_PROPERTIES",
    "ADVICE_KIND_OUT_OF_MEMORY",
    "ADVICE_KIND_DISK",
    "ADVICE_RULE_EULA_DETAIL",
    "ADVICE_RULE_EULA_ACTION",
    "ADVICE_RULE_PORT_IN_USE_DETAIL",
    "ADVICE_RULE_PORT_IN_USE_ACTION",
    "ADVICE_RULE_JAVA_VERSION_DETAIL",
    "ADVICE_RULE_JAVA_VERSION_ACTION",
    "ADVICE_RULE_MISSING_DEPENDENCY_DETAIL",
    "ADVICE_RULE_MISSING_DEPENDENCY_ACTION",
    "ADVICE_RULE_CLIENT_MOD_ON_SERVER_DETAIL",
    "ADVICE_RULE_CLIENT_MOD_ON_SERVER_ACTION",
    "ADVICE_RULE_BROKEN_MOD_FILE_DETAIL",
    "ADVICE_RULE_BROKEN_MOD_FILE_ACTION",
    "ADVICE_RULE_LOADER_LIBRARIES_DETAIL",
    "ADVICE_RULE_LOADER_LIBRARIES_ACTION",
    "ADVICE_RULE_MAIN_CLASS_DETAIL",
    "ADVICE_RULE_MAIN_CLASS_ACTION",
    "ADVICE_RULE_WORLD_VERSION_DETAIL",
    "ADVICE_RULE_WORLD_VERSION_ACTION",
    "ADVICE_RULE_WORLD_CORRUPT_DETAIL",
    "ADVICE_RULE_WORLD_CORRUPT_ACTION",
    "ADVICE_RULE_PROPERTIES_DETAIL",
    "ADVICE_RULE_PROPERTIES_ACTION",
    "ADVICE_RULE_OUT_OF_MEMORY_DETAIL",
    "ADVICE_RULE_OUT_OF_MEMORY_ACTION",
    "ADVICE_RULE_DISK_DETAIL",
    "ADVICE_RULE_DISK_ACTION",
    // 这三条在桌面改版后只由 androidApp 的界面取用。
    "MODS_TITLE",
    "IMPORT_FROM_TITLE",
    "IMPORT_FROM_SCANNING",
    // 这两条只被 core 的 ForeignGameRoots.Source.labelOf(...) 取用，页面写 source.labelOf(strings)。
    "IMPORT_FROM_SOURCE_VANILLA",
    "IMPORT_FROM_SOURCE_SELECTED",
)

val checkUiTextMigration = tasks.register("checkUiTextMigration") {
    group = "verification"
    description = "搬过 i18n 的页面不许退回中文字面量，声明了的键必须被引用"

    inputs.files(
        fileTree("ui") { include("src/**/*.kt") },
        fileTree("androidApp") { include("src/**/*.kt") },
        file("core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/i18n/UiText.kt"),
    )

    doLast {
        val problems = mutableListOf<String>()

        // 中文字符（含 CJK 标点常用的全角区段，够抓界面句子了；注释已在上一步剥掉）
        val cjk = Regex("[\u4e00-\u9fff]")
        val stringLiteral = Regex("\"((?:[^\"\\\\]|\\\\.)*)\"")

        /** 把注释剥掉，保留行号：返回每行的有效代码部分。 */
        fun codeLines(source: File): List<String> {
            var inBlock = false
            return source.readLines().map { raw ->
                val out = StringBuilder()
                var i = 0
                while (i < raw.length) {
                    if (inBlock) {
                        val end = raw.indexOf("*/", i)
                        if (end < 0) { i = raw.length } else { inBlock = false; i = end + 2 }
                        continue
                    }
                    if (raw.startsWith("/*", i)) { inBlock = true; i += 2; continue }
                    if (raw.startsWith("//", i)) break
                    out.append(raw[i])
                    i++
                }
                out.toString()
            }
        }

        migratedUiPages.forEach { rel ->
            val source = file(rel)
            if (!source.isFile) {
                problems += rel + "  清单里的文件不存在（挪了位置就同步改 migratedPages）"
                return@forEach
            }
            val lines = codeLines(source)
            lines.forEachIndexed { index, code ->
                stringLiteral.findAll(code).forEach { match ->
                    if (cjk.containsMatchIn(match.value)) {
                        problems += rel + ":" + (index + 1) + "  " + match.value.trim()
                    }
                }
            }
            val whole = source.readText()
            if (!whole.contains("LocalUiStrings.current")) {
                problems += rel + "  这一页接了 i18n 却没用 LocalUiStrings.current（文案是不是被删掉了？）"
            }
        }

        val uiTextSource = file("core/src/main/kotlin/io/github/huang404yan/platypus/core/engine/i18n/UiText.kt")
        val declared = Regex("(?m)^\\s+([A-Z][A-Z0-9_]*),\\s*$")
            .findAll(uiTextSource.readText())
            .map { it.groupValues[1] }
            .toList()

        scopedKeyPrefixes.forEach { (prefix, module, pattern) ->
            val corpus = fileTree(module) {
                include(pattern)
                exclude("**/test/**")
                exclude("**/jvmTest/**")
            }.files.joinToString("\n") { it.readText() }
            declared.filter { it.startsWith(prefix) && it !in keysUsedInsideStrings }.forEach { key ->
                if (!corpus.contains("UiText." + key)) {
                    problems += module + "/" + pattern + "  键 " + key + " 声明了却没人用（接了再改回字面量？）"
                }
            }
        }

        if (problems.isNotEmpty()) {
            throw GradleException(
                "有 " + problems.size + " 处界面文案没走 i18n：\n" + problems.joinToString("\n") +
                    "\n\n页面文案一律写成 strings[UiText.XXX] 或 strings.xxx(...)；" +
                    "带数字的句子加到 UiStrings 接口上当方法（量词与语序交给各语言实现）。" +
                    "注释里的中文不算违规。",
            )
        }
        logger.lifecycle(
            "[i18n] 检查通过：" + migratedUiPages.size + " 页已全部走键，声明的键都被引用",
        )
    }
}

// ---- 可点图形与进度条要有名字（docs/73 H12，2026-12-05）----
//
// 起因：全仓 6 组图形是 Canvas 手画的（顶栏五个一级项的图标、运行中三角、锁定与收藏星），
// 屏幕上没有字给读屏念，读屏走过去就是一句空白；26 条进度条也一样，进度不是文字。
//
// 这条只盯「一眼看不出在说什么」的两类：
//   一、IconButton —— 里面通常只是一个图形。
//   二、ProgressIndicator（含 Linear 与 Circular）—— 进度本身不承载文字。
// 不查 Canvas：Canvas 只负责画，不承载语义，名字挂在外面那个可点容器上
// （App.kt 顶栏每一项都是这么做的）。逐个要求 Canvas 带名字，会把纯装饰的插图
// 也算成缺名字，那种检查第一次跑就红一片，最后只能靠白名单糊住。
//
// 判据是「同一个控件上找得到 contentDescription」，不是「文件里出现过这几个字」——
// 所以窗口只往后看 12 行，遇见下一个控件就停，避免后面的标签把前面的漏报救掉。
// ---- 界面层调用带 strings 默认参的助手函数必须显式传（docs/73 H3，2026-12-16）----
//
// 助手函数的 strings 默认值是给测试与预览用的。界面调用点漏传时编译通过、
// 中文界面正常，只有英文用户看到一句中文，所以用一条机器检查挡住。
//
// 只看顶层 fun；成员方法与带 receiver 的扩展函数不在范围内（调用要类型推导）。
// 同名遮蔽：调用文件里若有同名函数声明，或模块里有不带 strings 默认参的同名非 private 重载，
// 视为调到了另一个函数，放行（保守，宁漏不误报）。
private data class UiStringsDecl(val file: String, val name: String, val sidx: Int, val isPrivate: Boolean)

val checkUiStringsPassed = tasks.register("checkUiStringsPassed") {
    group = "verification"
    description = "界面层调用带 strings 默认参的助手函数时必须显式传 strings"

    inputs.files(
        fileTree("ui") { include("src/**/*.kt") },
        fileTree("androidApp") { include("src/**/*.kt") },
    )

    doLast {
        val stringDefault = Regex("strings\\s*:\\s*UiStrings\\s*=\\s*UiStringsZhCn")
        val funName = Regex("\\bfun\\s+([A-Za-z0-9_]+)\\s*\\(")
        val modifiers = Regex("^(?:(?:private|internal|public|inline|suspend|override|operator|infix|final|open|abstract|expect|actual)\\s+)*$")

        fun stripNoise(text: String): String {
            val out = StringBuilder(text.length)
            var i = 0
            var block = 0
            var raw = false
            var str = false
            var chr = false
            while (i < text.length) {
                val c = text[i]
                if (block > 0) {
                    if (text.startsWith("*/", i)) { block--; out.append("  "); i += 2 }
                    else { out.append(if (c == '\n') '\n' else ' '); i++ }
                } else if (raw) {
                    if (text.startsWith("\"\"\"", i)) { raw = false; out.append("   "); i += 3 }
                    else { out.append(if (c == '\n') '\n' else ' '); i++ }
                } else if (str) {
                    if (c == '\\' && i + 1 < text.length) { out.append("  "); i += 2 }
                    else if (c == '"') { str = false; out.append('"'); i++ }
                    else { out.append(if (c == '\n') '\n' else ' '); i++ }
                } else if (chr) {
                    if (c == '\\' && i + 1 < text.length) { out.append("  "); i += 2 }
                    else if (c == '\'') { chr = false; out.append(' '); i++ }
                    else { out.append(' '); i++ }
                } else {
                    when {
                        text.startsWith("/*", i) -> { block++; out.append("  "); i += 2 }
                        text.startsWith("//", i) -> {
                            val nl = text.indexOf('\n', i)
                            if (nl < 0) { i = text.length } else { i = nl }
                        }
                        text.startsWith("\"\"\"", i) -> { raw = true; out.append("   "); i += 3 }
                        c == '"' -> { str = true; out.append('"'); i++ }
                        c == '\'' -> { chr = true; out.append(' '); i++ }
                        else -> { out.append(c); i++ }
                    }
                }
            }
            return out.toString()
        }

        fun closeParen(src: String, open: Int): Int {
            var depth = 0
            var i = open
            while (i < src.length) {
                val c = src[i]
                if (c == '(') depth++
                else if (c == ')' && --depth == 0) return i
                i++
            }
            return src.length - 1
        }

        fun closeBrace(src: String, open: Int): Int {
            var depth = 0
            var i = open
            while (i < src.length) {
                val c = src[i]
                if (c == '{') depth++
                else if (c == '}' && --depth == 0) return i
                i++
            }
            return src.length - 1
        }

        fun splitTop(s: String): List<String> {
            val parts = mutableListOf<String>()
            val cur = StringBuilder()
            val stack = mutableListOf<Char>()
            for (c in s) {
                val close = when (c) { '(' -> ')'; '[' -> ']'; '{' -> '}'; else -> null }
                if (close != null) stack.add(close)
                else if (stack.isNotEmpty() && c == stack[stack.size - 1]) stack.removeAt(stack.size - 1)
                if (c == ',' && stack.isEmpty()) { parts += cur.toString(); cur.clear() } else cur.append(c)
            }
            parts += cur.toString()
            return parts
        }

        val problems = mutableListOf<String>()
        var fnCount = 0
        var callCount = 0

        for (root in listOf("ui/src/jvmMain/kotlin", "androidApp/src/main/kotlin")) {
            val sources = fileTree(root) { include("**/*.kt") }.files.sortedBy { it.path }
                .map { it to stripNoise(it.readText()) }
            val decls = mutableMapOf<String, MutableList<UiStringsDecl>>()
            val namesInFile = mutableMapOf<String, MutableSet<String>>()
            val nonStringsDeclInModule = mutableSetOf<String>()
            for ((f, src) in sources) {
                val rel = f.relativeTo(rootDir).invariantSeparatorsPath
                for (m in funName.findAll(src)) {
                    val start = src.lastIndexOf('\n', m.range.first).let { if (it < 0) 0 else it + 1 }
                    val prefix = src.substring(start, m.range.first)
                    if (!modifiers.matches(prefix)) continue
                    val name = m.groupValues[1]
                    val j = closeParen(src, m.range.last)
                    val params = src.substring(m.range.last, j + 1)
                    namesInFile.getOrPut(rel) { mutableSetOf() }.add(name)
                    val isPrivate = Regex("\\bprivate\\b").containsMatchIn(prefix)
                    if (!stringDefault.containsMatchIn(params)) {
                        if (!isPrivate) nonStringsDeclInModule.add(name)
                        continue
                    }
                    val parts = splitTop(params.substring(1, params.length - 1))
                    val sidx = parts.indexOfFirst { Regex("^\\s*strings\\s*:").containsMatchIn(it) }
                    if (sidx < 0) continue
                    val rest = src.substring(j + 1)
                    val bodyStart = rest.length - rest.trimStart().length

                    val brace = rest.indexOf('{', bodyStart)
                    val eq = rest.indexOf('=', bodyStart)
                    val body = if (brace >= 0 && (eq < 0 || brace < eq)) {
                        rest.substring(brace + 1, closeBrace(rest, brace))
                    } else {
                        var p = 0
                        var end = rest.length
                        while (p < rest.length) {
                            val nl = rest.indexOf('\n', p)
                            if (nl < 0) break
                            val c = if (nl + 1 < rest.length) rest[nl + 1] else ' '
                            if (c != ' ' && c != '\t' && c != '\n' && c != '}') { end = nl; break }
                            p = nl + 1
                        }
                        rest.substring(0, end)
                    }
                    if (!Regex("\\bstrings\\b").containsMatchIn(body)) continue
                    decls.getOrPut(name) { mutableListOf() } += UiStringsDecl(rel, name, sidx, isPrivate)
                }
            }
            fnCount += decls.values.sumOf { it.size }

            for ((f, src) in sources) {
                val rel = f.relativeTo(rootDir).invariantSeparatorsPath
                for ((name, all) in decls) {
                    if (namesInFile[rel]?.contains(name) == true && all.none { it.file == rel }) continue
                    if (nonStringsDeclInModule.contains(name)) continue
                    val visible = all.filter { !it.isPrivate || it.file == rel }
                    if (visible.isEmpty()) continue
                    val callRegex = Regex("(?<![A-Za-z0-9_.\$?])" + Regex.escape(name) + "\\s*\\(")
                    for (m in callRegex.findAll(src)) {
                        val k = (m.range.first - 1).downTo(0).firstOrNull { src[it] != ' ' && src[it] != '\t' && src[it] != '\n' }
                        if (k != null && src[k] == '.') continue
                        val before = src.substring(maxOf(0, m.range.first - 12), m.range.first)
                        if (Regex("\\bfun\\s*$").containsMatchIn(before)) continue
                        val j = closeParen(src, m.range.last)
                        val args = splitTop(src.substring(m.range.last + 1, j))
                        val explicit = args.any {
                            Regex("^\\s*strings\\s*=").containsMatchIn(it) ||
                                it.contains("LocalUiStrings.current") || it.contains("UiTexts.of")
                        } || visible.any { d -> args.size > d.sidx && args[d.sidx].isNotBlank() }
                        callCount++
                        if (!explicit) {
                            val line = src.substring(0, m.range.first).count { it == '\n' } + 1
                            problems += rel + ":" + line + "  " + src.substring(m.range.first, minOf(j + 1, m.range.first + 70)).replace('\n', ' ').trim() + "  没传 strings"
                        }
                    }
                }
            }
        }

        if (problems.isNotEmpty()) {
            throw GradleException(
                "有 " + problems.size + " 处界面调用漏传 strings：\n" + problems.joinToString("\n") +
                    "\n\n带 strings: UiStrings = UiStringsZhCn 默认参的助手函数，界面调用点必须显式传 strings（通常写成 strings = strings）；" +
                    "默认值只给测试与预览用。",
            )
        }
        if (fnCount == 0 || callCount == 0) {
            throw GradleException("checkUiStringsPassed 没扫到任何带 strings 默认参的助手函数或调用点（fnCount=" + fnCount + "，callCount=" + callCount + "），检查已失效，先核对源码路径与解析逻辑")
        }
        logger.lifecycle("[i18n] 检查通过：" + fnCount + " 个带 strings 默认参的助手函数，" + callCount + " 处调用全部显式传了 strings")
    }
}

val checkAccessibleNames = tasks.register("checkAccessibleNames") {
    group = "verification"
    description = "可点的图形控件与进度条必须有无障碍名字，读屏不能读到空白"

    val scanned = listOf("ui", "app-desktop", "androidApp")
    inputs.files(scanned.map { fileTree(it) { include("src/**/*.kt") } })

    doLast {
        val targets = listOf("IconButton(", "ProgressIndicator(")
        val nameMarker = "contentDescription"
        val window = 12
        val problems = mutableListOf<String>()
        for (module in scanned) {
            val srcRoot = file(module).resolve("src")
            if (!srcRoot.isDirectory) continue
            // 只扫源码：build/generated 会被并行任务边写边删，walk 到一半会 FileNotFoundException。
            srcRoot.walkTopDown()
                .filter {
                    it.isFile && it.name.endsWith(".kt") &&
                        !it.invariantSeparatorsPath.contains("/src/test/") &&
                        !it.invariantSeparatorsPath.contains("/src/jvmTest/")
                }
                .forEach { source ->
                    val rel = source.relativeTo(rootProject.projectDir).invariantSeparatorsPath
                    val lines = source.readLines()
                    lines.forEachIndexed { index, line ->
                        val trimmed = line.trim()
                        if (trimmed.startsWith("//") || trimmed.startsWith("*")) return@forEachIndexed
                        if (targets.none { trimmed.contains(it) }) return@forEachIndexed
                        var named = false
                        val last = minOf(index + window, lines.size - 1)
                        for (j in index..last) {
                            val peek = lines[j].trim()
                            if (j > index && targets.any { peek.contains(it) }) break
                            if (peek.contains(nameMarker)) {
                                named = true
                                break
                            }
                        }
                        if (!named) problems += rel + ":" + (index + 1) + "  " + trimmed
                    }
                }
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "有 " + problems.size + " 处可点图形或进度条没有无障碍名字：\n" + problems.joinToString("\n") +
                    "\n\n读屏软件对这些控件只会念一个控件类型，用户不知道点下去会发生什么。" +
                    "名字写在控件的 modifier 上：Modifier.semantics { contentDescription = AccessibleNames.xxx(...) }。" +
                    "文案统一放在 core/engine/ui/AccessibleNames.kt，两端共用、能被 core 的测试盯住。",
            )
        }
        logger.lifecycle("[a11y] 检查通过：可点图形与进度条都念得出自己是什么")
    }
}

// 这里曾经有过一条 onlyIf：命令行任务名以 check / Check 结尾时整条跳过。
// 那时的理由是「端上还有 21 处没搬完（docs/71 §六的 E1–E5）」，不想让全量判据天天红。
//
// 那个理由已经不成立了（2026-12-01 实测：单跑 exit 0，13 处都登记在案），但它留下的后果还在：
// 全量判据**永远**看不到这条检查红 —— 检查开着、日志里却是 SKIPPED，比没有这条检查更糟。
// 所以把它删掉，让 check 真的跑它。

// 挂到每个模块的 check：跑 :core:check 或 :androidApp:check 都会顺带红。
// configureEach 是惰性的，对之后才注册的任务同样生效 —— androidApp 的 check 由 AGP
// 延迟注册，所以这里不能用 getByName，也不用 projectsEvaluated（那与配置缓存不兼容）。
subprojects {
    tasks.matching { it.name == "check" }.configureEach {
        dependsOn(
            checkLayerBoundaries,
            checkCancellationSafety,
            checkRunCatchingSafety,
    checkResultUsage,
            checkProcessBoundaries,
            checkEngineBoundaries,
            checkEngineImports,
            checkGlobalState,
            checkCoreLayout,
            checkPlatformAccess,
            checkSystemShellAccess,
            checkFilePickerAccess,
            checkUiTextMigration,
            checkUiStringsPassed,
            checkAccessibleNames,
            checkServerConsoleSplit,
            checkDonateLinks,
            checkNoticeCredits,
            checkDependencyLicenses,
            checkRuntimeModules,
            checkMaintainabilityBaseline,
        )
    }
}

// ---- 出包链路也要守（2026-11-25 补）----
//
// 上面那六道检查只挂在各模块的 check 上，而 check 是个显式任务：只想出个包的人
// 直接跑 :androidApp:assembleDebug 或 :app-desktop:createDistributable 就绕过去了，
// 检查形同不存在（--dry-run 实测任务图里一道都没有）。
//
// 这里只把两道「合规入口」检查挂进出包链路，不挂那四道代码结构检查：
// 结构检查失败说明代码本身不该合入，那该由 check / CI 拦；出包链路只保证
// 「发出去的包一定带着致谢与分发指南」，这样即便有人跳过 check 也漏不掉这一环。
val packagingTaskNames = setOf(
    // 安卓
    "assembleDebug", "assembleRelease", "packageDebug", "packageRelease",
    // 桌面（Compose Desktop 的 jpackage 链路）
    "createDistributable", "packageMsi", "packageDmg", "packageDeb", "packageRpm",
)
subprojects {
    tasks.matching { it.name in packagingTaskNames }.configureEach {
        dependsOn(checkDonateLinks, checkNoticeCredits, checkDependencyLicenses)
    }
}

// 统一字节码目标为 17：Android 端（D8）对 17 支持最稳，桌面 JVM 25 可直接运行 17 字节码。
subprojects {
    tasks.withType<JavaCompile>().configureEach {
        sourceCompatibility = JavaVersion.VERSION_17.toString()
        targetCompatibility = JavaVersion.VERSION_17.toString()
    }
}

// 根目录直接 `gradlew manualTasks` 即可查手工验收任务与 -P 参数，不必记模块前缀。
tasks.register("manualTasks") {
    group = "help"
    description = "列出手工 JavaExec 验收任务及其 -P 参数（不执行）"
    dependsOn(":app-desktop:manualTasks")
}
