package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.guide.EmptyGuide
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * 引导卡画得出来。
 *
 * core 那边的 `EmptyGuideTest` 只管「该说哪张卡」，管不了「这张卡画到屏幕上是什么样」：
 * 步骤列表为空时会不会多出一块空间距、没有动作时会不会留一颗点不动的按钮 ——
 * 那些只有真画一遍才看得见。这里用 [ImageComposeScene] 无窗口渲染，与 [MotionTest] 同一条路。
 *
 * 这个测试**不测点击**：`onAction` 的回调由按钮的 `onClick` 触发，而 `ImageComposeScene` 里要模拟
 * 命中一颗按钮得先算出它在屏幕上的位置，那个位置随字号与主题变化，钉死坐标等于钉死布局。
 * 「点了会做对的事」由 core 的 `Action` 枚举 + 两页 `when` 的穷尽性编译检查保证。
 */
class EmptyGuideCardTest {

    private val frameNanos = 16_666_667L

    /** 把一张卡画一帧。画不出来（布局或绘制阶段抛异常）就会在这里炸。 */
    private fun render(card: EmptyGuide.Card) {
        val scene = ImageComposeScene(520, 420, Density(1f)) {
            MaterialTheme {
                Surface(Modifier.fillMaxWidth().padding(16.dp)) {
                    Column { EmptyGuideCard(card = card) }
                }
            }
        }
        try {
            scene.render(frameNanos)
        } finally {
            scene.close()
        }
    }

    @Test
    fun 七种情形每一张都画得出来() {
        val cards = listOfNotNull(
            EmptyGuide.forInstance(scanned = false, isGameDirectory = true, total = 0, shown = 0, query = ""),
            EmptyGuide.forInstance(scanned = true, isGameDirectory = false, total = 0, shown = 0, query = ""),
            EmptyGuide.forInstance(scanned = true, isGameDirectory = true, total = 0, shown = 0, query = ""),
            EmptyGuide.forInstance(scanned = true, isGameDirectory = true, total = 5, shown = 0, query = "1.7"),
            EmptyGuide.forInstance(scanned = true, isGameDirectory = false, total = 0, shown = 0, query = "", ownedEmptyRoot = true),
            EmptyGuide.forDownload(hasManifest = false, loading = true, failed = false, total = 0, shown = 0, filter = ""),
            EmptyGuide.forDownload(hasManifest = false, loading = false, failed = true, total = 0, shown = 0, filter = ""),
            EmptyGuide.forDownload(hasManifest = true, loading = false, failed = false, total = 0, shown = 0, filter = ""),
        )
        assertEquals(8, cards.size, "八种情形各一张，少一种就是某条路画不出来")
        cards.forEach { render(it) }
    }

    @Test
    fun 没有动作的卡不带按钮文字() {
        val card = assertNotNull(
            EmptyGuide.forDownload(hasManifest = true, loading = false, failed = false, total = 0, shown = 0, filter = ""),
        )
        assertFalse(card.hasAction, "这一档没版本时没有可点的动作")
        assertTrue(card.actionLabel.isEmpty(), "没有动作就不该留一句按钮文字")
        render(card)
    }

    @Test
    fun 有动作的卡按钮文字与动作对得上() {
        val card = assertNotNull(
            EmptyGuide.forInstance(scanned = false, isGameDirectory = true, total = 0, shown = 0, query = ""),
        )
        assertEquals(EmptyGuide.Action.SCAN, card.action)
        assertTrue(card.actionLabel.isNotBlank(), "有动作就必须有按钮文字，否则画出来是颗空按钮")
        render(card)
    }
}
