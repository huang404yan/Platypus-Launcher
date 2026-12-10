package io.github.huang404yan.platypus.core.engine.launch

import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * 日志过滤的回归测试。
 *
 * 这一批用例盯的是三件容易在重构里悄悄改掉的事：**原文不被改写**、
 * **认不出级别时按 INFO 算**、**没设条件时一行不少也不多**。
 */
class LogFilterTest {

    private val sample = listOf(
        "[12:00:00] [Render thread/INFO]: Backend library: LWJGL version 3.3.1",
        "[12:00:01] [Render thread/WARN]: Unable to resolve texture",
        "[12:00:02] [Server thread/ERROR]: Failed to load mod",
        "[12:00:03] [main/DEBUG]: Loading 120 mods",
        "[12:00:04] [Server thread/FATAL]: Server crashed",
        "[12:00:05] [main/TRACE]: tick 1",
        "裸输出一行，没有级别",
        "[12:00:06 WARN]: 老式服务端写法",
    )

    @Test
    fun `log4j 行拆出来源与级别`() {
        val line = LogFilter.parseLine("[12:00:00] [Render thread/INFO]: Done")
        assertEquals(LogLevel.INFO, line.level)
        assertEquals("Render thread", line.source)
        assertEquals("[12:00:00] [Render thread/INFO]: Done", line.text)
    }

    @Test
    fun `来源里带斜杠也能拆对`() {
        // 线程名里出现斜杠是真事：模组常写 [mod/Worker/INFO]。
        val line = LogFilter.parseLine("[12:00:00] [mod/Worker/ERROR]: boom")
        assertEquals(LogLevel.ERROR, line.level)
        assertEquals("mod/Worker", line.source)
    }

    @Test
    fun `老式服务端只有级别没有来源`() {
        val line = LogFilter.parseLine("[12:00:06 WARN]: 老式服务端写法")
        assertEquals(LogLevel.WARN, line.level)
        assertNull(line.source)
    }

    @Test
    fun `认不出的行级别是空不是 INFO`() {
        val line = LogFilter.parseLine("裸输出一行，没有级别")
        assertNull(line.level)
        assertNull(line.source)
        assertEquals("裸输出一行，没有级别", line.text)
    }

    @Test
    fun `级别名不分大小写`() {
        assertEquals(LogLevel.WARN, LogFilter.parseLine("[12:00:00] [main/warn]: x").level)
        assertEquals(LogLevel.ERROR, LogLevel.of("error"))
        assertNull(LogLevel.of("NOTICE"))
    }

    @Test
    fun `没设条件时原样返回同一个列表`() {
        val out = LogFilter.filter(sample, LogFilter.Query())
        assertSame(sample, out)
    }

    @Test
    fun `只要 WARN 以上时认不出的行按 INFO 算而被滤掉`() {
        val out = LogFilter.filter(sample, LogFilter.Query(minLevel = LogLevel.WARN))
        // 两行 WARN（Render thread 那条 + 老式服务端那条）、一行 ERROR、一行 FATAL。
        assertEquals(4, out.size)
        assertTrue(out.any { it.contains("WARN") })
        assertTrue(out.any { it.contains("ERROR") })
        assertTrue(out.any { it.contains("FATAL") })
        assertTrue(out.none { it.contains("裸输出") })
    }

    @Test
    fun `只要 ERROR 以上时不漏 FATAL`() {
        val out = LogFilter.filter(sample, LogFilter.Query(minLevel = LogLevel.ERROR))
        assertEquals(2, out.size)
    }

    @Test
    fun `按来源筛且不分大小写`() {
        val out = LogFilter.filter(sample, LogFilter.Query(source = "server thread"))
        assertEquals(2, out.size)
    }

    @Test
    fun `按来源筛时认不出来源的行一律不要`() {
        val out = LogFilter.filter(sample, LogFilter.Query(source = "Render"))
        // Render thread 有 INFO 与 WARN 两条。
        assertEquals(2, out.size)
        assertTrue(out.none { it.contains("裸输出") })
    }

    @Test
    fun `关键词在原文里找而不是在拆出来的部分里找`() {
        val out = LogFilter.filter(sample, LogFilter.Query(keyword = "lwjgl"))
        assertEquals(1, out.size)
        assertTrue(out[0].contains("LWJGL"))
    }

    @Test
    fun `三个条件是且的关系`() {
        val out = LogFilter.filter(sample, LogFilter.Query(minLevel = LogLevel.WARN, source = "Server", keyword = "mod"))
        assertEquals(1, out.size)
        assertTrue(out[0].contains("Failed to load mod"))
    }

    @Test
    fun `筛完仍是原文一字不改`() {
        val out = LogFilter.filter(sample, LogFilter.Query(minLevel = LogLevel.WARN))
        out.forEach { assertTrue(sample.contains(it)) }
    }

    @Test
    fun `顺序不因为筛选而变`() {
        val out = LogFilter.filter(sample, LogFilter.Query(minLevel = LogLevel.WARN))
        val indices = out.map { sample.indexOf(it) }
        assertEquals(indices.sorted(), indices)
    }

    @Test
    fun `来源列表按第一次出现排且去重`() {
        val out = LogFilter.sources(sample)
        assertEquals(listOf("Render thread", "Server thread", "main"), out)
    }

    @Test
    fun `计数把认不出的单独算`() {
        val tally = LogFilter.tally(sample)
        assertEquals(1, tally.of(LogLevel.INFO))
        assertEquals(2, tally.of(LogLevel.WARN))
        assertEquals(1, tally.of(LogLevel.ERROR))
        assertEquals(1, tally.of(LogLevel.FATAL))
        assertEquals(1, tally.of(LogLevel.DEBUG))
        assertEquals(1, tally.of(LogLevel.TRACE))
        assertEquals(1, tally.unknown)
        assertEquals(8, tally.total)
    }

    @Test
    fun `空列表不炸`() {
        val tally = LogFilter.tally(emptyList())
        assertEquals(0, tally.total)
        assertEquals(0, tally.unknown)
        assertTrue(LogFilter.sources(emptyList()).isEmpty())
        assertTrue(LogFilter.filter(emptyList(), LogFilter.Query(minLevel = LogLevel.ERROR)).isEmpty())
    }

    @Test
    fun `条件的说明文字把三项都说出来`() {
        assertEquals("没设条件", LogFilter.Query().describe())
        assertEquals("WARN 以上", LogFilter.Query(minLevel = LogLevel.WARN).describe())
        assertEquals(
            "WARN 以上 · 来源 Server · 含「mod」",
            LogFilter.Query(minLevel = LogLevel.WARN, source = "Server", keyword = " mod ").describe(),
        )
        assertEquals(
            "WARN and above · source Server · contains \"mod\"",
            LogFilter.Query(minLevel = LogLevel.WARN, source = "Server", keyword = " mod ")
                .describe(UiStringsEnUs),
        )
    }

    @Test
    fun `空白的来源与关键词不算条件`() {
        assertTrue(!LogFilter.Query(source = "   ", keyword = "  ").isActive)
    }
}
