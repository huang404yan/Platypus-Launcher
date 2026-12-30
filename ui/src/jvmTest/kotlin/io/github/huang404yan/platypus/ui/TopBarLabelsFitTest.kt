package io.github.huang404yan.platypus.ui

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TopBarLabelsFitTest {
    // 800dp 窄窗英文：五项均分后每项约 60dp，连图标+间距都放不下（估算页名宽 32–78dp）。
    @Test
    fun `窄窗英文页名放不下时整排不显示文字`() {
        val en = listOf(32.dp, 50.dp, 62.dp, 45.dp, 24.dp)
        assertFalse(topBarLabelsFit(availableWidth = 320.dp, labelWidths = en, glyphSize = 18.dp))
    }

    // 1024dp 中文：五项均分每项约 100dp，图标 18 + 间距 8 + 页名 32 + 两侧 8 = 66dp，放得下。
    @Test
    fun `默认窗口中文页名放得下时显示文字`() {
        val zh = List(5) { 32.dp }
        assertTrue(topBarLabelsFit(availableWidth = 640.dp, labelWidths = zh, glyphSize = 22.dp))
    }

    @Test
    fun `刚好等于每项配额时显示`() {
        // 每项 104dp：22 图标 + 8 间距 + 66 文字 + 8 内边距 = 104。
        assertTrue(topBarLabelsFit(availableWidth = 520.dp, labelWidths = List(5) { 66.dp }, glyphSize = 22.dp))
        assertFalse(topBarLabelsFit(availableWidth = 520.dp, labelWidths = List(5) { 66.1f.dp }, glyphSize = 22.dp))
    }

    @Test
    fun `没有页名时不显示`() {
        assertFalse(topBarLabelsFit(availableWidth = 500.dp, labelWidths = emptyList(), glyphSize = 18.dp))
    }
}
