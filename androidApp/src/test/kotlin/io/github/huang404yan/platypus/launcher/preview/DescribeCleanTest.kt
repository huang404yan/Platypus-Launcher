package io.github.huang404yan.platypus.launcher.preview

import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.instance.JunkCleanOutcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 清理垃圾之后那句提示。
 *
 * 桌面端有同名的一份（ui/ToolboxPage.kt），两份文案逐字相同、各留一份，
 * 因为两条线不共享界面源码。所以这里盯住的是「安卓这边别悄悄跑偏」。
 */
class DescribeCleanTest {

    private fun outcome(deleted: Int, freed: Long, failed: Int) = JunkCleanOutcome(
        deletedFiles = deleted,
        freedBytes = freed,
        failedFiles = failed,
        failures = if (failed == 0) emptyList() else List(failed) { "C:/game/logs/latest.log" },
    )

    @Test
    fun allCleared() {
        val text = describeClean(outcome(12, 2048L, 0))
        assertTrue(text.contains("12"), text)
        assertTrue(text.contains("2.0 KB"), text)
        assertFalse(text.contains("没删成"), text)
    }

    @Test
    fun nothingDeletedFallsBackWithoutClaimingZero() {
        // 「一个都没删成」在安卓这边是 Outcome.Failed，走不到这个函数；
        // 真走到了也只能说「没有可清理的垃圾」，不能说「已清理 0 个」。
        assertEquals("没有可清理的垃圾。", describeClean(outcome(0, 0L, 3)))
        assertEquals("没有可清理的垃圾。", describeClean(outcome(0, 0L, 0)))
    }

    @Test
    fun partialReportsBothNumbers() {
        val text = describeClean(outcome(9, 1536L, 2))
        assertTrue(text.contains("已清理 9 个"), text)
        assertTrue(text.contains("1.5 KB"), text)
        assertTrue(text.contains("还有 2 个"), text)
    }

    @Test
    fun defaultIsChineseAndCallersWhoOmitStringsStayChinese() {
        assertEquals(UiStringsZhCn.cleanResult(3, "1.0 KB", 0), describeClean(outcome(3, 1024L, 0)))
    }

    @Test
    fun switchingStringsSwitchesLanguageButKeepsNumbersAndSize() {
        val text = describeClean(outcome(9, 1536L, 2), UiStringsEnUs)
        assertTrue(text.contains("9"), text)
        assertTrue(text.contains("1.5 KB"), text)
        assertTrue(text.contains("2"), text)
        assertFalse(text.contains("已清理"), text)
        assertTrue(text.startsWith("Cleared"), text)
    }

    @Test
    fun noEnglishUnitsLeakIn() {
        val text = describeClean(outcome(1, 1024L * 1024L, 0))
        assertTrue(text.contains("MB"), text)
        assertFalse(text.contains("bytes"), text)
    }
}
