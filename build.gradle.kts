import org.gradle.api.tasks.compile.JavaCompile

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
    version = "0.8.0-preview.25"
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
                val root = file(module)
                if (!root.isDirectory) continue
                root.walkTopDown()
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

        // 第四条：长任务的 CoroutineScope 只许一处，且是明确豁免的 ServerConsole。
        // 判据的终点不是 0，是「1 处 + 一处写清楚为什么豁免」。
        val scopeAllowed = setOf(
            "ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui/ServerConsole.kt",
        )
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
        logger.lifecycle("[layer] 检查通过：桌面线与移动线互不引用，长任务作用域只有豁免的那一处")
    }
}

// 挂到每个模块的 check：跑 :core:check 或 :androidApp:check 都会顺带红。
// configureEach 是惰性的，对之后才注册的任务同样生效 —— androidApp 的 check 由 AGP
// 延迟注册，所以这里不能用 getByName，也不用 projectsEvaluated（那与配置缓存不兼容）。
subprojects {
    tasks.matching { it.name == "check" }.configureEach {
        dependsOn(checkLayerBoundaries)
    }
}

// 统一字节码目标为 17：Android 端（D8）对 17 支持最稳，桌面 JVM 25 可直接运行 17 字节码。
subprojects {
    tasks.withType<JavaCompile>().configureEach {
        sourceCompatibility = JavaVersion.VERSION_17.toString()
        targetCompatibility = JavaVersion.VERSION_17.toString()
    }
}
