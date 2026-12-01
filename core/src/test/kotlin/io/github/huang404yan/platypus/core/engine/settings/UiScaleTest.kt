package io.github.huang404yan.platypus.core.engine.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UiScaleTest {

    @Test
    fun defaultIsOneHundred() {
        assertEquals(100, UiScale.DEFAULT_PERCENT)
        assertEquals(100, UiScale.normalize(100))
        assertTrue(UiScale.isDefault(100))
        assertFalse(UiScale.isDefault(120))
    }

    @Test
    fun zeroAndNegativeFallBackToDefaultInsteadOfZero() {
        // 0 不能真的当 0%：那是一个什么都看不见的窗口，用户连设置页都摸不到。
        assertEquals(100, UiScale.normalize(0))
        assertEquals(100, UiScale.normalize(-40))
        assertEquals(1f, UiScale.scaleOf(0))
    }

    @Test
    fun outOfRangeIsClampedToBothEnds() {
        assertEquals(UiScale.MIN_PERCENT, UiScale.normalize(10))
        assertEquals(UiScale.MAX_PERCENT, UiScale.normalize(400))
    }

    @Test
    fun scaleIsPercentOverOneHundred() {
        assertEquals(1.25f, UiScale.scaleOf(125))
        assertEquals(0.8f, UiScale.scaleOf(80))
        assertEquals(1.5f, UiScale.scaleOf(150))
    }

    @Test
    fun labelCarriesThePercentSign() {
        assertEquals("125%", UiScale.label(125))
        // 写坏的值先收敛再显示：界面上不该出现「0%」或「400%」。
        assertEquals("100%", UiScale.label(0))
        assertEquals("150%", UiScale.label(400))
    }

    @Test
    fun stopsGoFromEightyToFifteenByTen() {
        assertEquals(listOf(80, 90, 100, 110, 120, 130, 140, 150), UiScale.STOPS)
        assertEquals(UiScale.MIN_PERCENT, UiScale.STOPS.first())
        assertEquals(UiScale.MAX_PERCENT, UiScale.STOPS.last())
    }

    @Test
    fun aHandEditedValueSnapsToTheNearestStop() {
        // 手改文件写进来的 137 要先吸到 140，否则滑条停在一个没有刻度的地方。
        assertEquals(140, UiScale.nearestStop(137))
        assertEquals(130, UiScale.nearestStop(133))
        assertEquals(100, UiScale.nearestStop(100))
    }

    @Test
    fun snappingHappensAfterClamping() {
        // 写坏的值先收敛再吸附：0 是「没设过」→ 100%，不是「最小档」。
        assertEquals(100, UiScale.nearestStop(0))
        assertEquals(UiScale.MAX_PERCENT, UiScale.nearestStop(999))
    }
}
