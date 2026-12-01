package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.launch.LogFilter
import io.github.huang404yan.platypus.core.engine.launch.LogLevel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 日志过滤条那几句文字的回归测试。
 *
 * 盯的是三件容易含糊的事：**筛过之后必须把「显示几行 / 一共几行」都说出来**（只说「12 行」
 * 会让人以为日志只有 12 行）、**「筛完没匹配」与「还没启动」不是同一句**、
 * **导出的是筛出来的那部分时必须写出来**。
 */
class LogFilterTextTest {

    private val none = LogFilter.Query()
    private val warnUp = LogFilter.Query(minLevel = LogLevel.WARN)

    @Test
    fun `没筛时标题只说总数`() {
        assertEquals("日志", logHeaderText(none, 0, 0))
        assertEquals("日志 · 500 行", logHeaderText(none, 500, 500))
    }

    @Test
    fun `筛过之后显示数与总数都写出来`() {
        val text = logHeaderText(warnUp, 12, 500)
        assertTrue(text.contains("12"))
        assertTrue(text.contains("500"))
        assertTrue(text.contains("WARN 以上"))
    }

    @Test
    fun `日志为空时不论条件都说日志两个字`() {
        assertEquals("日志", logHeaderText(warnUp, 0, 0))
    }

    @Test
    fun `计数从重到轻排`() {
        val tally = LogFilter.tally(
            listOf(
                "[12:00:00] [main/INFO]: a",
                "[12:00:01] [main/ERROR]: b",
                "[12:00:02] [main/ERROR]: c",
                "裸输出",
            ),
        )
        val text = logTallyText(tally)
        assertEquals("ERROR 2 · INFO 1 · 无级别 1", text)
    }

    @Test
    fun `一档都没有时返回空串而不是占位文字`() {
        assertEquals("", logTallyText(LogFilter.tally(emptyList())))
    }

    @Test
    fun `没筛且没日志时说的是还没启动`() {
        assertEquals("启动后游戏的 stdout/stderr 会实时出现在这里。", logEmptyAfterFilterText(none))
    }

    @Test
    fun `筛完没匹配时给出路`() {
        val text = logEmptyAfterFilterText(warnUp)
        assertTrue(text.contains("没有匹配"))
        assertTrue(text.contains("清空条件"))
        assertTrue(text != logEmptyAfterFilterText(none))
    }

    @Test
    fun `没筛时导出提示不啰嗦条件`() {
        assertEquals("已导出 500 行到 D:/x.log", logExportNote(none, 500, "D:/x.log"))
    }

    @Test
    fun `筛过之后导出提示必须说明只含当前条件`() {
        val text = logExportNote(warnUp, 12, "D:/x.log")
        assertTrue(text.contains("12"))
        assertTrue(text.contains("只含当前条件"))
        assertTrue(text.contains("WARN 以上"))
    }

    @Test
    fun `级别选项第一项是不限其余按严重程度排`() {
        assertEquals(7, LOG_LEVEL_CHOICES.size)
        assertEquals(null, LOG_LEVEL_CHOICES.first())
        assertEquals(LogLevel.FATAL, LOG_LEVEL_CHOICES.last())
    }

    @Test
    fun `不限不写成级别名而级别名保持原文`() {
        assertEquals("不限", logLevelLabel(null))
        assertEquals("WARN", logLevelLabel(LogLevel.WARN))
    }
}
