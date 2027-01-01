package io.github.huang404yan.platypus.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 动效时长与换页位移的契约。
 */
class MotionTest {

    private val frameNanos = 16_666_667L

    /**
     * 让一个值从 0 走到 1，返回推进几帧之后读到的值。
     *
     * 读值放在组合里（`seen = v`），拿到的是这一帧实际参与渲染的那个数 ——
     * 而不是动画状态对象上「以后会变成」的目标值。
     */
    private fun walk(frames: Int): Float {
        val target = mutableStateOf(0f)
        var seen = -1f
        var clock = 0L
        val scene = ImageComposeScene(20, 20, Density(1f)) {
            val v by motionFloatAsState(target.value, millis = Motion.BASE, label = "probe")
            seen = v
        }
        try {
            clock += frameNanos
            scene.render(clock)
            assertEquals(0f, seen, "起始值就该是 0")
            target.value = 1f
            repeat(frames) {
                clock += frameNanos
                scene.render(clock)
            }
            return seen
        } finally {
            scene.close()
        }
    }

    @Test
    fun `留动效时确实在动，走了三帧还没到位`() {
        // 取三帧而不是一帧：动画起跑那帧只是登记了起点，值还停在 0，量不出「在路上」。
        val afterThree = walk(frames = 3)
        assertTrue(afterThree < 0.99f, "留动效时三帧后应当还在路上，实际 " + afterThree)
        assertTrue(afterThree > 0f, "动画应当已经开始往前走，实际 " + afterThree)
    }

    @Test
    fun `留动效时几帧之后会走到目标值`() {
        // BASE = 180ms，按 16.6ms 一帧算，跑够 12 帧（约 200ms）必须已经到位。
        assertEquals(1f, walk(frames = 12), 0.01f)
    }

    @Test
    fun `位移常量不超过 16dp`() {
        assertEquals(12.dp, Motion.SHIFT_IN)
        assertEquals(8.dp, Motion.SHIFT_OUT)
        assertTrue(Motion.SHIFT_IN <= 16.dp && Motion.SHIFT_OUT <= 16.dp, "换页位移必须短到不用追着看")
    }
}
