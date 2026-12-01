package io.github.huang404yan.platypus.core.engine.server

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

    /** 认得出的十三类。label 是横幅左侧那个短标签。 */
    enum class Kind(val label: String) {
        EULA("EULA 没同意"),
        PORT_IN_USE("端口被占"),
        JAVA_VERSION("Java 版本不对"),
        MISSING_DEPENDENCY("缺前置模组"),
        CLIENT_MOD_ON_SERVER("客户端模组"),
        BROKEN_MOD_FILE("模组文件坏了"),
        LOADER_LIBRARIES("加载器库不全"),
        MAIN_CLASS("核心文件不全"),
        WORLD_VERSION("世界版本不兼容"),
        WORLD_CORRUPT("存档读不出来"),
        PROPERTIES("配置文件写坏了"),
        OUT_OF_MEMORY("内存不够"),
        DISK("写不进磁盘"),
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
        val title: String get() = kind.label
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
        val detail: String,
        val action: String,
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
            "服务端第一次启动要你先同意 Mojang 的最终用户许可协议，没同意它就自己退出了。",
            "打开目录里的 eula.txt，把 eula=false 改成 eula=true 再点启动。",
        ),
        Rule(
            Kind.CLIENT_MOD_ON_SERVER,
            listOf(
                "is a client-side only mod",
                "client-side only",
                "Environment: CLIENT",
                "not compatible with the dedicated server",
            ),
            "mods 里混进了只在客户端运行的模组（小地图、界面增强这类），服务端加载它会直接报错。",
            "把这个模组从服务端的 mods 目录里挪走，它只需要装在客户端。",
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
            "加载器在加载模组时发现缺前置或者版本对不上，日志里点名了模组 ID 与它要的那一版。",
            "按日志里点名的 ID 把前置补进 mods；两个模组要的版本互相打架时，先只留一个。",
        ),
        Rule(
            Kind.PORT_IN_USE,
            listOf(
                "FAILED TO BIND TO PORT",
                "Perhaps a server is already running on that port",
                "Address already in use",
                "bind failed",
            ),
            "服务端要用的那个端口已经被别的程序听着，它绑不上就退出了。",
            "改 server.properties 里的 server-port 换一个端口；如果原来那个服还开着，先关掉它。",
        ),
        Rule(
            Kind.JAVA_VERSION,
            listOf(
                "UnsupportedClassVersionError",
                "has been compiled by a more recent version of the Java Runtime",
                "Unsupported major.minor version",
            ),
            "这个服务端要的 Java 版本比现在用的高（或者低），class 文件版本对不上。",
            "换一个对应大版本的 Java：1.17 起要 17，1.20.5 起要 21。换完重新点启动。",
        ),
        Rule(
            Kind.OUT_OF_MEMORY,
            listOf(
                "java.lang.OutOfMemoryError",
                "Java heap space",
                "GC overhead limit exceeded",
            ),
            "服务端把分配到的内存用完了。刚开服就报多半是分配得太少，跑了几小时才报多半是内存泄漏。",
            "先把内存调大一点重启；如果每次都是跑几小时后才报，把定时重启打开。",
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
            "mods 目录里有一个 jar 没下载完或者根本不是有效的 jar（常见于下载中断）。",
            "删掉日志里点名的那一个再启动；不知道是哪个就把 mods 里最近加的几个移出去试。",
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
            "Forge / NeoForge 的库文件没装全，加载器自己起不来。",
            "重跑一次服务端安装（选同一个版本），让安装器把 libraries 补齐。",
        ),
        Rule(
            Kind.MAIN_CLASS,
            listOf(
                "Could not find or load main class",
                "Error: Unable to access jarfile",
                "no main manifest attribute",
            ),
            "服务端核心 jar 不见了或者不完整，Java 找不到入口。",
            "看目录里那个 server.jar / paper.jar 还在不在、多大；不在就重装一次。",
        ),
        Rule(
            Kind.WORLD_VERSION,
            listOf(
                "world was created in a newer version",
                "Unsupported world version",
                "Unknown data version",
                "Server attempted to load chunk",
            ),
            "存档是这个服务端不认识的新版本写的，降级开服读不动。",
            "换回原来那个版本开一次；或者把 world 目录改名留作备份，让它生成一个新世界。",
        ),
        Rule(
            Kind.WORLD_CORRUPT,
            listOf(
                "Failed to load level",
                "Exception loading level",
                "level.dat is not a valid",
                "Corrupted region file",
            ),
            "世界目录里的元数据或区块文件读不动了，多半是上次异常退出或磁盘写坏。",
            "先把 world 整个复制一份留底，再用备份里那份换回来。",
        ),
        Rule(
            Kind.PROPERTIES,
            listOf(
                "Invalid escape sequence",
                "Malformed \\uxxxx encoding",
                "java.lang.IllegalArgumentException: Malformed",
            ),
            "server.properties 里有一行写坏了（反斜杠没转义、中文用了非法编码这类），服务端读配置时就崩了。",
            "把 server.properties 里最近改过的那几行改回去；拿不准就删掉这个文件，让服务端重新生成一份。",
        ),
        Rule(
            Kind.DISK,
            listOf(
                "No space left on device",
                "There is not enough space on the disk",
                "Read-only file system",
            ),
            "服务端往盘上写东西时失败了：盘满、目录只读，或者被杀毒软件锁住。",
            "看一眼那个盘还剩多少空间；装杀毒软件的话把服务端目录加进白名单。",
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
     */
    fun inspect(lines: List<String>, tailLines: Int = TAIL_LINES): List<Advice> {
        if (lines.isEmpty()) return emptyList()
        val tail = if (lines.size > tailLines) lines.subList(lines.size - tailLines, lines.size) else lines
        val text = tail.joinToString("\n")
        val found = mutableListOf<Advice>()
        val seen = mutableSetOf<Kind>()
        for (rule in RULES) {
            if (rule.kind in seen) continue
            if (rule.keywords.none { text.contains(it, ignoreCase = true) }) continue
            if (rule.allOf.isNotEmpty() && rule.allOf.any { !text.contains(it, ignoreCase = true) }) continue
            found += Advice(rule.kind, rule.detail, rule.action)
            seen += rule.kind
        }
        return found
    }

    /** 只看最后这么多行：崩溃现场在结尾，前面的历史报错不算「现在的问题」。 */
    const val TAIL_LINES: Int = 400
}
