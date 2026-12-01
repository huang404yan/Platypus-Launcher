package io.github.huang404yan.platypus.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UiScaleTextTest {

    @Test
    fun defaultSaysItMatchesTheSystem() {
        assertEquals("与系统一致", uiScaleSummary(100))
    }

    @Test
    fun largerOnesSayHowMuchLarger() {
        assertEquals("比系统大 20%", uiScaleSummary(120))
    }

    @Test
    fun smallerOnesSaySmallerInsteadOfAMinusSign() {
        val text = uiScaleSummary(80)
        assertEquals("比系统小 20%", text)
        assertFalse(text.contains("-"), "负数读起来像出错了")
    }

    @Test
    fun aHandEditedValueIsNormalizedBeforeComparing() {
        // 手改 JSON 写成 400 时，副标题要说「大 50%」而不是「大 300%」。
        assertEquals("比系统大 50%", uiScaleSummary(400))
        assertEquals("与系统一致", uiScaleSummary(-5))
    }

    @Test
    fun defaultNotePointsOutItOnlyAffectsTheLauncher() {
        val text = uiScaleNote(100)
        assertTrue(text.contains("启动器"), "要说清只影响自己")
        assertTrue(text.contains("系统"), "要说清不动系统的显示缩放")
    }

    @Test
    fun largerNoteTellsHowToGoBack() {
        val text = uiScaleNote(130)
        assertTrue(text.contains("30%"), "要把放大了多少说出来")
        assertTrue(text.contains("恢复 100%"), "要告诉人怎么退回去")
    }

    @Test
    fun smallerNoteAlsoTellsHowToGoBack() {
        val text = uiScaleNote(80)
        assertTrue(text.contains("20%"))
        assertTrue(text.contains("缩小"), "缩小时不能用「放大」这个词")
        assertTrue(text.contains("恢复 100%"))
    }

    @Test
    fun everyStopHasSomeTextAndNoneOfThemIsBlank() {
        for (stop in io.github.huang404yan.platypus.core.engine.settings.UiScale.STOPS) {
            assertTrue(uiScaleSummary(stop).isNotBlank(), "档位 " + stop + " 的副标题是空的")
            assertTrue(uiScaleNote(stop).isNotBlank(), "档位 " + stop + " 的解释是空的")
        }
    }
}
