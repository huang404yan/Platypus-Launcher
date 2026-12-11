package io.github.huang404yan.platypus.core.engine.server

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText

/**
 * 从服务端日志里认出「它为什么起不来」，直接给结论与下一步。
 *
 * 为什么要有这一层：服务端起不来时用户看到的是几十行英文，真正的原因往往只有一行，
 * 而且那一行被夹在加载器的噪声里（Forge 会先刷两屏库文件，然后才说缺哪个前置）。
 * 让人贴一屏日志来问，是最常见也最费时的支持场景。
 *
 * 与 [io.github.huang404yan.platypus.core.engine.launch.LaunchDiagnosis] 的关系：
 * 那边是**客户端**的日志规则（显卡、主类、原生库），这边是**服务端**的（EULA、
 * 客户端模组进服务端、世界版本、端口）。两张表分开是因为同一个关键词在两边含义不同——
 * OutOfMemoryError 在客户端是「把内存调大」，在服务端还多一条「跑了几小时的服该重启了」。
 *
 * **纯字符串匹配，不读盘不起进程**，所以能单独测；判据里不做任何「猜」，
 * 认不出来就不出横幅，而不是给一句万金油。
 */
object ServerAdvice {

    /** 认得出的十三类。横幅左侧那个短标签由 [labelOf] 按语种给。 */
    enum class Kind {
        EULA,
        PORT_IN_USE,
        JAVA_VERSION,
        MISSING_DEPENDENCY,
        CLIENT_MOD_ON_SERVER,
        BROKEN_MOD_FILE,
        LOADER_LIBRARIES,
        MAIN_CLASS,
        WORLD_VERSION,
        WORLD_CORRUPT,
        PROPERTIES,
        OUT_OF_MEMORY,
        DISK,
        ;

        fun labelOf(strings: UiStrings = UiStringsZhCn): String = strings[when (this) {
            EULA -> UiText.ADVICE_KIND_EULA
            PORT_IN_USE -> UiText.ADVICE_KIND_PORT_IN_USE
            JAVA_VERSION -> UiText.ADVICE_KIND_JAVA_VERSION
            MISSING_DEPENDENCY -> UiText.ADVICE_KIND_MISSING_DEPENDENCY
            CLIENT_MOD_ON_SERVER -> UiText.ADVICE_KIND_CLIENT_MOD_ON_SERVER
            BROKEN_MOD_FILE -> UiText.ADVICE_KIND_BROKEN_MOD_FILE
            LOADER_LIBRARIES -> UiText.ADVICE_KIND_LOADER_LIBRARIES
            MAIN_CLASS -> UiText.ADVICE_KIND_MAIN_CLASS
            WORLD_VERSION -> UiText.ADVICE_KIND_WORLD_VERSION
            WORLD_CORRUPT -> UiText.ADVICE_KIND_WORLD_CORRUPT
            PROPERTIES -> UiText.ADVICE_KIND_PROPERTIES
            OUT_OF_MEMORY -> UiText.ADVICE_KIND_OUT_OF_MEMORY
            DISK -> UiText.ADVICE_KIND_DISK
        }]
    }

    /**
     * 一条结论。
     *
     * @param detail 发生了什么（说清「哪一行日志是这个意思」，但不抄整行英文）。
     * @param action 下一步做什么，一句祈使句。
     */
    data class Advice(
        val kind: Kind,
        val detail: String,
        val action: String,
    ) {
        /** 横幅标题：短标签，界面左侧用它。 */
        fun title(strings: UiStrings = UiStringsZhCn): String = kind.labelOf(strings)
    }

    /**
     * 一条规则。
     *
     * @param allOf 还要同时出现这些词才算，用来表达组合条件：
     *   ZipException 单独出现也可能来自资源包，只有和 mods 一起才是模组文件坏了。
     */
    private data class Rule(
        val kind: Kind,
        val keywords: List<String>,
        val detail: UiText,
        val action: UiText,
        val allOf: List<String> = emptyList(),
    )

    /**
     * 顺序即优先级。越具体、越能直接动手的排越前。
     *
     * 排序上踩过的坑与客户端那张表一样：Missing or unsupported mandatory dependencies
     * 之后一定跟着一堆 NoClassDefFoundError，把「加载器库不全」排在它前面就会误判。
     */
    private val RULES: List<Rule> = listOf(
        Rule(
            Kind.EULA,
            listOf(
                "You need to agree to the EULA",
                "You must agree to the EULA",
                "you need to agree",
            ),
            UiText.ADVICE_RULE_EULA_DETAIL,
            UiText.ADVICE_RULE_EULA_ACTION,
        ),
        Rule(
            Kind.CLIENT_MOD_ON_SERVER,
            listOf(
                "is a client-side only mod",
                "client-side only",
                "Environment: CLIENT",
                "not compatible with the dedicated server",
            ),
            UiText.ADVICE_RULE_CLIENT_MOD_ON_SERVER_DETAIL,
            UiText.ADVICE_RULE_CLIENT_MOD_ON_SERVER_ACTION,
        ),
        Rule(
            Kind.MISSING_DEPENDENCY,
            listOf(
                "Incompatible mods found",
                "Missing or unsupported mandatory dependencies",
                "ModResolutionException",
                "DuplicateModsFoundException",
                "Contains duplicate mods",
                "but it is not installed",
            ),
            UiText.ADVICE_RULE_MISSING_DEPENDENCY_DETAIL,
            UiText.ADVICE_RULE_MISSING_DEPENDENCY_ACTION,
        ),
        Rule(
            Kind.PORT_IN_USE,
            listOf(
                "FAILED TO BIND TO PORT",
                "Perhaps a server is already running on that port",
                "Address already in use",
                "bind failed",
            ),
            UiText.ADVICE_RULE_PORT_IN_USE_DETAIL,
            UiText.ADVICE_RULE_PORT_IN_USE_ACTION,
        ),
        Rule(
            Kind.JAVA_VERSION,
            listOf(
                "UnsupportedClassVersionError",
                "has been compiled by a more recent version of the Java Runtime",
                "Unsupported major.minor version",
            ),
            UiText.ADVICE_RULE_JAVA_VERSION_DETAIL,
            UiText.ADVICE_RULE_JAVA_VERSION_ACTION,
        ),
        Rule(
            Kind.OUT_OF_MEMORY,
            listOf(
                "java.lang.OutOfMemoryError",
                "Java heap space",
                "GC overhead limit exceeded",
            ),
            UiText.ADVICE_RULE_OUT_OF_MEMORY_DETAIL,
            UiText.ADVICE_RULE_OUT_OF_MEMORY_ACTION,
        ),
        Rule(
            Kind.BROKEN_MOD_FILE,
            listOf(
                "zip END header not found",
                "Premature end of file",
                "Invalid mod file",
                "Unable to read mod",
                "java.util.zip.ZipException",
            ),
            UiText.ADVICE_RULE_BROKEN_MOD_FILE_DETAIL,
            UiText.ADVICE_RULE_BROKEN_MOD_FILE_ACTION,
            allOf = listOf("mods"),
        ),
        Rule(
            Kind.LOADER_LIBRARIES,
            listOf(
                "Failed to launch",
                "GradleWorkerMain",
                "java.lang.NoClassDefFoundError: cpw/mods",
                "Missing libraries",
            ),
            UiText.ADVICE_RULE_LOADER_LIBRARIES_DETAIL,
            UiText.ADVICE_RULE_LOADER_LIBRARIES_ACTION,
        ),
        Rule(
            Kind.MAIN_CLASS,
            listOf(
                "Could not find or load main class",
                "Error: Unable to access jarfile",
                "no main manifest attribute",
            ),
            UiText.ADVICE_RULE_MAIN_CLASS_DETAIL,
            UiText.ADVICE_RULE_MAIN_CLASS_ACTION,
        ),
        Rule(
            Kind.WORLD_VERSION,
            listOf(
                "world was created in a newer version",
                "Unsupported world version",
                "Unknown data version",
                "Server attempted to load chunk",
            ),
            UiText.ADVICE_RULE_WORLD_VERSION_DETAIL,
            UiText.ADVICE_RULE_WORLD_VERSION_ACTION,
        ),
        Rule(
            Kind.WORLD_CORRUPT,
            listOf(
                "Failed to load level",
                "Exception loading level",
                "level.dat is not a valid",
                "Corrupted region file",
            ),
            UiText.ADVICE_RULE_WORLD_CORRUPT_DETAIL,
            UiText.ADVICE_RULE_WORLD_CORRUPT_ACTION,
        ),
        Rule(
            Kind.PROPERTIES,
            listOf(
                "Invalid escape sequence",
                "Malformed \\uxxxx encoding",
                "java.lang.IllegalArgumentException: Malformed",
            ),
            UiText.ADVICE_RULE_PROPERTIES_DETAIL,
            UiText.ADVICE_RULE_PROPERTIES_ACTION,
        ),
        Rule(
            Kind.DISK,
            listOf(
                "No space left on device",
                "There is not enough space on the disk",
                "Read-only file system",
            ),
            UiText.ADVICE_RULE_DISK_DETAIL,
            UiText.ADVICE_RULE_DISK_ACTION,
        ),
    )

    /**
     * 从日志里认出所有对得上的结论，按优先级排。
     *
     * 返回列表而不是一条：真实场景里经常是「缺前置」后面跟着「主类找不到」，
     * 只报最上面那条会让人以为补完前置就好了。同一类只出一次（重复堆栈不重复说）。
     *
     * @param lines 控制台已经攒下的行。只扫末尾 [tailLines] 行 —— 起服成功过又停了的话，
     *   前面那些历史报错不该再被当成「现在的问题」。
     * @param strings 结论与下一步说哪种语言。
     */
    fun inspect(
        lines: List<String>,
        tailLines: Int = TAIL_LINES,
        strings: UiStrings = UiStringsZhCn,
    ): List<Advice> {
        if (lines.isEmpty()) return emptyList()
        val tail = if (lines.size > tailLines) lines.subList(lines.size - tailLines, lines.size) else lines
        val text = tail.joinToString("\n")
        val found = mutableListOf<Advice>()
        val seen = mutableSetOf<Kind>()
        for (rule in RULES) {
            if (rule.kind in seen) continue
            if (rule.keywords.none { text.contains(it, ignoreCase = true) }) continue
            if (rule.allOf.isNotEmpty() && rule.allOf.any { !text.contains(it, ignoreCase = true) }) continue
            found += Advice(rule.kind, strings[rule.detail], strings[rule.action])
            seen += rule.kind
        }
        return found
    }

    /** 只看最后这么多行：崩溃现场在结尾，前面的历史报错不算「现在的问题」。 */
    const val TAIL_LINES: Int = 400
}
