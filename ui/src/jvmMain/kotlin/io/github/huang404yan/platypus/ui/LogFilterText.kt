package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.launch.LogFilter
import io.github.huang404yan.platypus.core.engine.launch.LogLevel

/**
 * 日志过滤条上的三句文字。
 *
 * 抽成纯函数是为了能钉住两件容易含糊的事：**「筛了」与「没筛」不能说成同一句**、
 * **筛完是空的要给下一步而不是只说没有**。
 *
 * 每个函数末位那个 `strings` 有默认值：测试拿不到界面层的语言设置，传不进来就用中文；
 * 界面里一律显式传当前语言。
 */

/** 级别那一排的选项，按严重程度从低到高。第一项是「不限」，它不是级别，所以用 null 表示。 */
internal val LOG_LEVEL_CHOICES: List<LogLevel?> = listOf(null) + LogLevel.entries

/** 「不限」在界面上的写法。级别名本身不翻译（用户要拿去搜），只有这个不是级别。 */
internal fun logLevelLabel(level: LogLevel?, strings: UiStrings = UiStringsZhCn): String =
    level?.tag ?: strings[UiText.LOG_LEVEL_ANY]

/**
 * 日志区标题那一行。
 *
 * 没筛时只说总数（`日志 · 500 行`），筛过之后必须把「显示几行 / 一共几行」都写出来 ——
 * 只写「12 行」会让人以为日志只有 12 行，那是把过滤当成了截断。
 */
internal fun logHeaderText(
    query: LogFilter.Query,
    shown: Int,
    total: Int,
    strings: UiStrings = UiStringsZhCn,
): String {
    if (total == 0) return strings[UiText.LOG_TITLE]
    if (!query.isActive) return strings.logHeaderTotal(total)
    return strings.logHeaderFiltered(shown, total, query.describe(strings))
}

/**
 * 各档计数，只写有的那些。
 *
 * 一档都没有时返回空串 —— 调用方据此不画那一行，而不是画一句「暂无统计」。
 * 认不出级别的行标成「无级别」而不是并进 INFO：并进去之后，用户按 INFO 筛出来的东西里
 * 会混着模组裸 print 的行，数也对不上。
 */
internal fun logTallyText(tally: LogFilter.Tally, strings: UiStrings = UiStringsZhCn): String {
    val parts = mutableListOf<String>()
    // 从严重到轻排：真正会被看的是 ERROR 那几行，它该在最前面。
    LogLevel.entries.reversed().forEach { level ->
        val count = tally.of(level)
        if (count > 0) parts += level.tag + " " + count
    }
    if (tally.unknown > 0) parts += strings.logTallyUnknown(tally.unknown)
    return parts.joinToString(" · ")
}

/**
 * 筛完一行都不剩时说什么。
 *
 * 与「日志是空的」区分开：这一句要给出路（放宽条件），那一句要说清「还没启动」。
 */
internal fun logEmptyAfterFilterText(query: LogFilter.Query, strings: UiStrings = UiStringsZhCn): String =
    if (!query.isActive) strings.logEmptyIdle() else strings.logEmptyFiltered(query.describe(strings))

/**
 * 复制 / 导出日志后那句提示。
 *
 * 筛过之后复制出去的是**可见的那些行**，所以必须说出来，否则用户以为拿到了全量。
 */
internal fun logExportNote(
    query: LogFilter.Query,
    count: Int,
    where: String,
    strings: UiStrings = UiStringsZhCn,
): String =
    if (!query.isActive) {
        strings.logExported(count, where)
    } else {
        strings.logExportedFiltered(count, where, query.describe(strings))
    }
