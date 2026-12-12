package io.github.huang404yan.platypus.core.engine.launch

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn

/**
 * 把退出前后的日志翻译成人能看懂的一句话。
 *
 * 纯字符串匹配，不读盘不起进程，方便单测：Minecraft 退出时真正的原因几乎总在最后几十行日志里，
 * 界面直接展示「退出码 1」没用，展示「缺少 Java 21 需要的模块」才有用。
 */
object LaunchDiagnosis {

    /**
     * 一条归因规则：匹配到任意关键词就用这条解释。顺序即优先级。
     *
     * [skipWhenReachedMenu] 用于「离线启动时必然出现、但不影响游戏运行」的噪声：
     * 1.20+ 用离线账号启动会先打一段 Failed to verify authentication 401 堆栈，随后照常进主菜单；
     * 只要日志里已经出现过进主菜单的信号，这段堆栈就不能算失败原因。
     *
     * [allOf] 全部命中才算，用来表达「两个词得同时出现」的组合：
     * `ZipException` 单独出现也可能来自资源包，只有和 `mods` 一起出现才该归到模组损坏。
     */
    data class Rule(
        val keywords: List<String>,
        /** 取文案：规则表是常量，语种在调用时才定，所以存取法而不是成品句子。 */
        val message: (UiStrings) -> String,
        val skipWhenReachedMenu: Boolean = false,
        val allOf: List<String> = emptyList(),
    )

    val RULES: List<Rule> = listOf(
        Rule(
            listOf("Could not find or load main class", "ClassNotFoundException: net.minecraft"),
            { it.launchRuleMainClass },
        ),
        Rule(
            listOf("UnsupportedClassVersionError"),
            { it.launchRuleJavaTooOld },
        ),
        Rule(
            listOf("java.lang.OutOfMemoryError"),
            { it.launchRuleOutOfMemory },
        ),
        // 模组的两种常见死法必须排在「加载器未能启动」之前：缺前置的日志后面一定跟着
        // NoClassDefFoundError: cpw/mods / GradleWorkerMain 这类连带异常，排在后面就会被误判成
        // 「Forge 库不完整」——实测踩过（CrashReportsTest 的「优先于连带异常」用例）。
        Rule(
            listOf(
                "Incompatible mods found",
                "Missing or unsupported mandatory dependencies",
                "ModResolutionException",
                "DuplicateModsFoundException",
                "Contains duplicate mods",
                "requires any version of",
                "but it is not installed",
            ),
            { it.launchRuleModConflict },
        ),
        Rule(
            listOf(
                "zip END header not found",
                "Premature end of file",
                "Invalid mod file",
                "Unable to read mod",
                "java.util.zip.ZipException",
            ),
            { it.launchRuleBrokenMod },
            allOf = listOf("mods"),
        ),
        Rule(
            listOf("Failed to launch", "GradleWorkerMain", "java.lang.NoClassDefFoundError: cpw/mods"),
            { it.launchRuleLoaderLibraries },
        ),
        Rule(
            listOf("UnsatisfiedLinkError", "no lwjgl in java.library.path", "Failed to locate library"),
            { it.launchRuleNatives },
        ),
        Rule(
            listOf("java.lang.IllegalAccessError", "java.lang.reflect.InaccessibleObjectException"),
            { it.launchRuleJavaModules },
        ),
        Rule(
            listOf("AuthenticationUnavailableException", "Invalid credentials", "authlib"),
            { it.launchRuleCredentials },
            skipWhenReachedMenu = true,
        ),
        Rule(
            listOf("Couldn't set pixel format", "Pixel format not accelerated", "EXCEPTION_ACCESS_VIOLATION"),
            { it.launchRuleGraphicsDriver },
        ),
    )

    /**
     * 从日志里挑一条最可能的解释。
     *
     * 只看最后 [tailLines] 行：崩溃堆栈在结尾，早期日志里的历史告警不该被当成原因。
     */
    fun diagnose(
        lines: List<String>,
        exitCode: Int = 0,
        tailLines: Int = 200,
        strings: UiStrings = UiStringsZhCn,
    ): String? {
        val tail = if (lines.size > tailLines) lines.subList(lines.size - tailLines, lines.size) else lines
        // 「已经进过主菜单」只在整段日志上判断一次：离线 401 堆栈之后游戏照常运行，不算失败。
        val reached = tail.any { it.contains("Setting user:", ignoreCase = true) } || reachedMenu(lines)
        // 拼接一次复用：规则有十来条，每条都 join 一遍纯属浪费。
        val text = tail.joinToString("\n")
        matchRules(text, reached, strings)?.let { return it }
        // 进过主菜单后才退出的非零码，绝大多数是「玩家自己关掉的」或点停止按钮：这不是崩溃。
        if (reached && exitCode != 0) {
            return strings.launchExitedAfterMenu(exitCode)
        }
        // 没命中已知原因：正常退出就不给解释，异常退出给一句兜底，别让界面显示空白。
        return if (exitCode != 0) strings.launchExitedUnknown(exitCode) else null
    }

    /**
     * 在已经拼好的一段文本里按 [RULES] 的优先级找第一条命中的解释；一条都没命中返回 null。
     *
     * 抽出来是因为崩溃报告也要用这套规则：报告头部是「Description + 异常类名 + 堆栈」，
     * 与日志行同样只是字符串，没必要在 [CrashAdvice] 里把十条规则抄第二遍。
     *
     * [reached] 由调用方决定：日志那边要算「这次启动到没到主菜单」，
     * 崩溃报告那边固定 true（报告写出来就说明游戏跑起来过）。
     */
    fun matchRules(
        text: String,
        reached: Boolean,
        strings: UiStrings = UiStringsZhCn,
    ): String? {
        for (rule in RULES) {
            if (rule.skipWhenReachedMenu && reached) continue
            val hitKeyword = rule.keywords.any { text.contains(it, ignoreCase = true) }
            if (!hitKeyword) continue
            // allOf 是「还得同时出现」的附加条件，缺一条就跳过这条规则继续往下试。
            if (rule.allOf.isNotEmpty() && !rule.allOf.all { text.contains(it, ignoreCase = true) }) continue
            return rule.message(strings)
        }
        return null
    }

    /** 日志里是否出现「已经进了主菜单/正在设置用户」这类正常信号。 */
    fun reachedMenu(lines: List<String>): Boolean {
        val joined = lines.joinToString("\n")
        if (joined.contains("Setting user:", ignoreCase = true)) return true
        return joined.contains("Backend library: LWJGL", ignoreCase = true) &&
            joined.contains("Narrator library for x64 successfully loaded", ignoreCase = true)
    }
}
