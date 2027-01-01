package io.github.huang404yan.platypus.core.engine.ui

import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import kotlin.test.Test
import kotlin.test.assertEquals

/** R5 说明文字分级：短说明常驻、长说明进 ⓘ、空白不画。 */
class HintRulesTest {
    @Test
    fun blankHintIsNotRendered() {
        assertEquals(HintMode.None, HintRules.modeOf(""))
        assertEquals(HintMode.None, HintRules.modeOf("   \n  "))
    }

    @Test
    fun shortAsciiHintStaysInline() {
        assertEquals(HintMode.Inline, HintRules.modeOf("Keep it short"))
    }

    @Test
    fun exactDesktopCellBoundaryIsInlineAndOneMoreIsInfo() {
        val exact = "a".repeat(HintRules.DESKTOP_INLINE_CELLS)
        assertEquals(HintMode.Inline, HintRules.modeOf(exact))
        assertEquals(HintMode.Info, HintRules.modeOf(exact + "a"))
    }

    @Test
    fun wideCharactersCountAsTwoCells() {
        assertEquals(2, HintRules.displayCells("字"))
        assertEquals(1, HintRules.displayCells("a"))
        val forty = "字".repeat(HintRules.DESKTOP_INLINE_CELLS / 2)
        assertEquals(HintMode.Inline, HintRules.modeOf(forty))
        assertEquals(HintMode.Info, HintRules.modeOf(forty + "字"))
    }

    @Test
    fun anyNewlineForcesInfoEvenWhenShort() {
        assertEquals(HintMode.Info, HintRules.modeOf("第一行\n第二行"))
    }

    @Test
    fun androidUsesNarrowerLineCapacityWithSameSemantics() {
        val medium = "字".repeat(25) // 50 格：桌面一行放得下，手机竖屏放不下
        assertEquals(HintMode.Inline, HintRules.modeOf(medium, HintRules.DESKTOP_INLINE_CELLS))
        assertEquals(HintMode.Info, HintRules.modeOf(medium, HintRules.ANDROID_INLINE_CELLS))
    }

    @Test
    fun realStringsSplitAsExpectedForDesktopAndAndroid() {
        // 短表单帮助（中文 60 格）桌面常驻；英文 101 格放不进一行，收进 ⓘ。
        assertEquals(HintMode.Inline, HintRules.modeOf(UiStringsZhCn[UiText.DETAIL_JVM_ARGS_HINT]))
        assertEquals(HintMode.Info, HintRules.modeOf(UiStringsEnUs[UiText.DETAIL_JVM_ARGS_HINT]))
        // 页面标题说明在两种语言里都超过桌面一行（中文 111 格 / 英文 218 格），收进 ⓘ。
        assertEquals(HintMode.Info, HintRules.modeOf(UiStringsZhCn[UiText.INSTANCE_INTRO]))
        assertEquals(HintMode.Info, HintRules.modeOf(UiStringsEnUs[UiText.INSTANCE_INTRO]))
        // 中文 78 格的说明桌面常驻，但手机一行放不下，进 ⓘ。
        assertEquals(HintMode.Inline, HintRules.modeOf(UiStringsZhCn[UiText.NEWS_INTRO]))
        assertEquals(HintMode.Info, HintRules.modeOf(UiStringsZhCn[UiText.NEWS_INTRO], HintRules.ANDROID_INLINE_CELLS))
        assertEquals(HintMode.Info, HintRules.modeOf(UiStringsEnUs[UiText.NEWS_INTRO]))
    }
}
