package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import io.github.huang404yan.platypus.core.engine.i18n.UiTexts
import java.awt.event.KeyEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ShortcutsTest {

    private fun press(
        keyCode: Int,
        ctrl: Boolean = false,
        shift: Boolean = false,
        alt: Boolean = false,
        overlayOpen: Boolean = false,
    ) = intentFor(keyCode, ctrl, shift, alt, overlayOpen)

    @Test
    fun ctrlDigitsMapToTheFiveTabsInOrder() {
        // 顺序必须与顶栏一致：数字跳错页比没有快捷键更让人恼火。
        assertEquals(LauncherIntent.GoPage(Page.LAUNCH), press(KeyEvent.VK_1, ctrl = true))
        assertEquals(LauncherIntent.GoPage(Page.DOWNLOAD), press(KeyEvent.VK_2, ctrl = true))
        assertEquals(LauncherIntent.GoPage(Page.LINK), press(KeyEvent.VK_3, ctrl = true))
        assertEquals(LauncherIntent.GoPage(Page.SETTINGS), press(KeyEvent.VK_4, ctrl = true))
        assertEquals(LauncherIntent.GoPage(Page.MORE), press(KeyEvent.VK_5, ctrl = true))
    }

    @Test
    fun bareDigitsAreNotOurs() {
        // 不带 Ctrl 的数字要能打进搜索框与端口输入框，一个字都不能吞。
        for (code in listOf(KeyEvent.VK_1, KeyEvent.VK_2, KeyEvent.VK_5)) {
            assertNull(press(code), "裸数字键不该被抢")
        }
    }

    @Test
    fun extraModifiersOptOut() {
        // Ctrl+Shift+1 在别的软件里往往是别的事；放宽匹配只会把按键从别人手里抢过来。
        assertNull(press(KeyEvent.VK_1, ctrl = true, shift = true))
        assertNull(press(KeyEvent.VK_1, ctrl = true, alt = true))
    }

    @Test
    fun digitsOutsideOneToFiveAreIgnored() {
        assertNull(press(KeyEvent.VK_0, ctrl = true))
        assertNull(press(KeyEvent.VK_6, ctrl = true))
        assertNull(press(KeyEvent.VK_Q, ctrl = true))
    }

    @Test
    fun escapeClosesOverlayOnlyWhenThereIsOne() {
        assertEquals(LauncherIntent.CloseTop, press(KeyEvent.VK_ESCAPE, overlayOpen = true))
        // 没有副页面时必须放过去：下拉框、对话框都靠 Esc 关自己。
        assertNull(press(KeyEvent.VK_ESCAPE, overlayOpen = false))
    }

    @Test
    fun hintsMatchWhatTheKeysActuallyDo() {
        // 设置页那张表是从 shortcutHints() 画的，表错了就是文档在骗人。
        val hints = shortcutHints(UiTexts.of(LauncherLanguage.ZH_CN))
        assertEquals(Page.entries.size + 2, hints.size, "五个翻页加搜索与 Esc")
        Page.entries.forEachIndexed { index, page ->
            val hint = hints[index]
            assertEquals("Ctrl+" + (index + 1), hint.combo)
            assertEquals("去「" + UiTexts.of(LauncherLanguage.ZH_CN).pageName(page) + "」", hint.what)
            assertEquals(LauncherIntent.GoPage(page), press(KeyEvent.VK_1 + index, ctrl = true))
        }
        assertEquals("Ctrl+F", hints[hints.size - 2].combo)
        assertEquals(LauncherIntent.OpenSearch, press(KeyEvent.VK_F, ctrl = true))
        assertEquals("Esc", hints.last().combo)
    }

    @Test
    fun `换语言后那张表跟着换`() {
        // 表里那几句话是查表来的，不是写死的，所以英文下也得说英文。
        val zh = shortcutHints(UiTexts.of(LauncherLanguage.ZH_CN))
        val en = shortcutHints(UiTexts.of(LauncherLanguage.EN_US))
        assertEquals(zh.size, en.size)
        Page.entries.forEachIndexed { index, page ->
            assertEquals(zh[index].combo, en[index].combo, "键位不随语言变")
            // 英文那一行必须真的不一样：里面带着页面名，页面名换了它也该换。
            assertEquals(
                zh[index].what != en[index].what,
                UiTexts.of(LauncherLanguage.ZH_CN).pageName(page) != UiTexts.of(LauncherLanguage.EN_US).pageName(page),
            )
        }
    }

    @Test
    fun digitsAreIgnoredWhileAnOverlayIsOpen() {
        // 副页面盖着时不许换页，但 Esc 必须还能用 —— 这两件事曾经被同一件开关一起关掉，
        // 结果版本设置页按 Esc 关不掉（2026-11-22 走查 a6 / e5）。
        assertNull(press(KeyEvent.VK_1, ctrl = true, overlayOpen = true))
        assertNull(press(KeyEvent.VK_4, ctrl = true, overlayOpen = true))
        assertEquals(LauncherIntent.CloseTop, press(KeyEvent.VK_ESCAPE, overlayOpen = true))
    }

    @Test
    fun ctrlFOpensSearch() {
        // 找东西用 Ctrl+F 是通行键位；它不该和 Ctrl+1..5 抢，因为用的是字母键。
        assertEquals(LauncherIntent.OpenSearch, press(KeyEvent.VK_F, ctrl = true))
    }

    @Test
    fun ctrlFNeedsNoOtherModifiers() {
        assertNull(press(KeyEvent.VK_F, ctrl = true, shift = true))
        assertNull(press(KeyEvent.VK_F, ctrl = true, alt = true))
        // 裸 F 要能打进搜索框与端口输入框，一个字都不能吞。
        assertNull(press(KeyEvent.VK_F))
    }

    @Test
    fun ctrlFIsIgnoredWhileAnOverlayIsOpen() {
        // 副页面盖着时再叠一层搜索，关起来要按两次 Esc，用户会以为卡住了。
        assertNull(press(KeyEvent.VK_F, ctrl = true, overlayOpen = true))
    }

    @Test
    fun escapeWithModifiersIsNotOurs() {
        assertNull(press(KeyEvent.VK_ESCAPE, ctrl = true, overlayOpen = true))
        assertNull(press(KeyEvent.VK_ESCAPE, shift = true, overlayOpen = true))
    }
}
