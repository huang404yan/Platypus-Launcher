package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.instance.JunkCleanOutcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ToolboxDescribeTest {

    private fun outcome(deleted: Int, freed: Long, failed: Int) =
        JunkCleanOutcome(
            deletedFiles = deleted,
            freedBytes = freed,
            failedFiles = failed,
            failures = if (failed == 0) emptyList() else List(failed) { "C:/game/logs/latest.log" },
        )

    @Test
    fun `全清了就说清了几个释放多少`() {
        val text = describeClean(outcome(deleted = 12, freed = 2_048, failed = 0))
        assertTrue(text.contains("12"), text)
        assertTrue(text.contains("2.0 KB"), text)
        assertTrue(!text.contains("没删成"), text)
    }

    @Test
    fun `全都没删成不会走到这里，兜底也不说删了零个`() {
        // 「一个都没删成」现在是 Outcome.Failed，文案在 JunkCleaner.STAGE_CLEAN 那条失败原因里，
        // 界面直接显示 reason.message + hint，不再从这个函数出。
        // 这里只保证万一传入这种组合，也不会说出「已清理 0 个」这种谎。
        val text = describeClean(outcome(deleted = 0, freed = 0, failed = 3))
        assertEquals("没有可清理的垃圾。", text)
    }

    @Test
    fun `没有垃圾时不说删了零个`() {
        val text = describeClean(outcome(deleted = 0, freed = 0, failed = 0))
        assertEquals("没有可清理的垃圾。", text)
    }

    @Test
    fun `删了一部分要把两边的数都报出来`() {
        val text = describeClean(outcome(deleted = 9, freed = 1_536, failed = 2))
        assertTrue(text.contains("已清理 9 个"), text)
        assertTrue(text.contains("1.5 KB"), text)
        assertTrue(text.contains("还有 2 个"), text)
    }

    @Test
    fun `结果里不会出现英文单位`() {
        val text = describeClean(outcome(deleted = 1, freed = 5L * 1024 * 1024, failed = 0))
        assertTrue(text.contains("MB"), text)
        assertTrue(!text.contains("bytes"), text)
    }

    @Test
    fun `默认就是中文那句，调用点不传也不会变成洋文`() {
        // 默认参数是中文：页面里传 UiStrings，单测与别处不传都得还是中文，
        // 否则以后谁漏传一个参数，用户的界面就悄悄变成英文。
        assertEquals(UiStringsZhCn.cleanResult(3, "1.0 KB", 0), describeClean(outcome(3, 1_024, 0)))
    }

    @Test
    fun `换一份文案就换一种语言，数字与体积还在`() {
        val text = describeClean(outcome(deleted = 9, freed = 1_536, failed = 2), UiStringsEnUs)
        assertTrue(text.contains("9"), text)
        assertTrue(text.contains("1.5 KB"), text)
        assertTrue(text.contains("2"), text)
        assertTrue(!text.contains("已清理"), text)
        assertTrue(text.startsWith("Cleared"), text)
    }
}
