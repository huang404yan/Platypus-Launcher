package io.github.huang404yan.platypus.core.engine.launch

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn

/**
 * 日志的级别。

 * 名字与游戏日志里印的原文一致（`INFO` / `WARN` / `ERROR`），不做中文翻译：
 * 用户拿着日志去搜、去贴给别人的时候，搜的是英文那个词。界面上的说明文字用中文，标签本身不翻。

 * [weight] 只用来比较「够不够严重」，不参与任何输出——级别之间没有算术，只有先后。
 */
enum class LogLevel(val tag: String, val weight: Int) {
    TRACE("TRACE", 0),
    DEBUG("DEBUG", 1),
    INFO("INFO", 2),
    WARN("WARN", 3),
    ERROR("ERROR", 4),
    FATAL("FATAL", 5),
    ;

    companion object {
        /** 认不出返回 null——「认不出」和「是 INFO」是两件事，见 [LogFilter.filter] 的说明。 */
        fun of(tag: String): LogLevel? = entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) }
    }
}

/**
 * 一行日志拆出来的三件事。

 * [text] 永远是**原文**：过滤只决定这一行露不露面，不改写、不重排、不加前缀。
 * 用户复制出去、导出出去的东西必须与游戏自己写的一模一样，否则拿去问人时对不上行。
 */
data class LogLine(val text: String, val level: LogLevel?, val source: String?)

/**
 * 日志的过滤与统计。

 * 为什么放在 core：三端（桌面 / 安卓 / 将来别的）都要按同样的规则筛同一份日志。
 * 规则放在界面层的话，两端迟早对「这一行算不算 WARN」有不同答案。
 */
object LogFilter {

    /**
     * log4j 风格：`[12:00:00] [Render thread/INFO]: 正文`。游戏本体与绝大多数模组都是这个形状。
     *
     * 来源那一段**允许含斜杠**（`[mod/Worker/INFO]` 是真见过的写法），靠贪婪匹配吃到最后一个斜杠为止；
     * 用 `[^\[\]/]+` 会把这种行整行漏掉，级别留空 —— 那等于把模组自己的日志排除在过滤之外。
     */
    private val LOG4J = Regex("""\[([^\[\]]+)/([A-Za-z]+)\]""")

    /** 原版服务端偶尔只有时间与级别：`[12:00:00 WARN]: 正文`。 */
    private val VANILLA = Regex("""\[\d{2}:\d{2}:\d{2} ([A-Za-z]+)\]""")

    /**
     * 拆一行。认不出级别时 [LogLine.level] 是 null，不是 INFO。
     *
     * 两套格式按顺序试：先 log4j（带来源），再原版服务端（只有级别）。
     * 都不中就整行原样交出去，级别留空。
     */
    fun parseLine(text: String): LogLine {
        LOG4J.find(text)?.let { match ->
            val level = LogLevel.of(match.groupValues[2])
            if (level != null) {
                val source = match.groupValues[1].trim()
                return LogLine(text, level, source.ifBlank { null })
            }
        }
        VANILLA.find(text)?.let { match ->
            val level = LogLevel.of(match.groupValues[1])
            if (level != null) return LogLine(text, level, null)
        }
        return LogLine(text, null, null)
    }

    /**
     * 一组过滤条件。三个条件之间是「且」。
     *
     * [minLevel] 为 null 表示不按级别筛；[source] 与 [keyword] 为空表示不按这两项筛。
     */
    data class Query(
        val minLevel: LogLevel? = null,
        val source: String = "",
        val keyword: String = "",
    ) {
        /** 一个条件都没设时 [filter] 直接原样返回，连解析都省了。 */
        val isActive: Boolean get() = minLevel != null || source.isNotBlank() || keyword.isNotBlank()

        /**
         * 一句话说清「现在在筛什么」，界面直接拿去显示，不用各写一遍。
         *
         * 文案走 [UiStrings]：这句话会出现在标题、空态与导出提示里，三处必须同一种说法。
         * 默认给中文，是因为 core 里的调用方（测试与日志行处理）拿不到界面层的语言设置。
         */
        fun describe(strings: UiStrings = UiStringsZhCn): String {
            val parts = mutableListOf<String>()
            minLevel?.let { parts += strings.logDescMinLevel(it.tag) }
            if (source.isNotBlank()) parts += strings.logDescSource(source)
            val word = keyword.trim()
            if (word.isNotEmpty()) parts += strings.logDescKeyword(word)
            return if (parts.isEmpty()) strings.logDescNone() else parts.joinToString(" · ")
        }
    }

    /**
     * 按条件筛，返回**原文行**，顺序不变。
     *
     * 级别那一关有个必须说清的口径：**认不出级别的行按 INFO 算**。
     * 反过来的做法（认不出的一律保留）会让「只看 ERROR」页面上仍有一半是普通输出，过滤等于没用；
     * 认不出的一律丢掉又会把模组裸 print 的报错藏起来。裸 stdout 绝大多数是普通输出，
     * 所以按 INFO 算——选了「WARN 以上」就看不见它们，这是选择的结果，不是漏了。
     */
    fun filter(lines: List<String>, query: Query): List<String> {
        if (!query.isActive) return lines
        val word = query.keyword.trim()
        val min = query.minLevel
        val wanted = query.source.trim()
        return lines.filter line@{ raw ->
            val line = parseLine(raw)
            if (min != null && (line.level ?: LogLevel.INFO).weight < min.weight) return@line false
            if (wanted.isNotEmpty() &&
                (line.source == null || !line.source.contains(wanted, ignoreCase = true))
            ) return@line false
            if (word.isNotEmpty() && !raw.contains(word, ignoreCase = true)) return@line false
            true
        }
    }

    /** 出现过的来源，按第一次出现的先后排，空的不列。界面用它铺可点的选项。 */
    fun sources(lines: List<String>): List<String> {
        val seen = LinkedHashSet<String>()
        lines.forEach { raw ->
            val source = parseLine(raw).source ?: return@forEach
            seen += source
        }
        return seen.toList()
    }

    /** 各多少行。界面拿它显示「WARN 12 · ERROR 3」这种概览，也用来判断某一档有没有内容。 */
    data class Tally(val byLevel: Map<LogLevel, Int>, val unknown: Int) {
        val total: Int get() = byLevel.values.sum() + unknown
        fun of(level: LogLevel): Int = byLevel[level] ?: 0
    }

    fun tally(lines: List<String>): Tally {
        val counts = LinkedHashMap<LogLevel, Int>()
        var unknown = 0
        lines.forEach { raw ->
            val level = parseLine(raw).level
            if (level == null) unknown++ else counts[level] = (counts[level] ?: 0) + 1
        }
        return Tally(counts, unknown)
    }
}
