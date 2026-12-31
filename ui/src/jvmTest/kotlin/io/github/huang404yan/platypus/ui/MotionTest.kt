package io.github.huang404yan.platypus.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 「不留动效」这一档到底省不省，靠这几条钉住。
 *
 * 喂值的地方只有 `App.kt` 一处（`UiPolicy.reducesMotion(uiMode)`，简洁档为 true）；
 * 这里不经过 App，直接给 [LocalReduceMotion] 喂值，测的是这层机制本身。
 * 早先这一层是把时长压到 1ms —— 看着瞬间到位，实际上每一帧仍在插值、仍在重组，
 * 该省的 CPU 一点没省。所以这里不测「快不快」，测的是**有没有建动画**：
 * 切到不留动效之后，第一帧就必须已经落在目标值上，中间不该出现任何过渡帧。
 */
class MotionTest {

    private val frameNanos = 16_666_667L

    /**
     * 让一个值从 0 走到 1，返回推进几帧之后读到的值。
     *
     * 读值放在组合里（`seen = v`），拿到的是这一帧实际参与渲染的那个数 ——
     * 而不是动画状态对象上「以后会变成」的目标值。
     */
    private fun walk(reduce: Boolean, frames: Int): Float {
        val target = mutableStateOf(0f)
        var seen = -1f
        var clock = 0L
        val scene = ImageComposeScene(20, 20, Density(1f)) {
            CompositionLocalProvider(LocalReduceMotion provides reduce) {
                val v by motionFloatAsState(target.value, millis = Motion.BASE, label = "probe")
                seen = v
            }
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
    fun `不留动效时第一帧就是目标值`() {
        // 只推进一帧：这一帧里若还在插值，读到的会是 0 附近的小数。
        assertEquals(1f, walk(reduce = true, frames = 1), 0.0001f, "不留动效就不该有过渡帧")
    }

    @Test
    fun `留动效时确实在动，走了三帧还没到位`() {
        // 这条是第一条的对照：不然「第一帧就是 1」也可能是因为根本没接动画。
        // 取三帧而不是一帧：动画起跑那帧只是登记了起点，值还停在 0，量不出「在路上」。
        val afterThree = walk(reduce = false, frames = 3)
        assertTrue(afterThree < 0.99f, "留动效时三帧后应当还在路上，实际 " + afterThree)
        assertTrue(afterThree > 0f, "动画应当已经开始往前走，实际 " + afterThree)
    }

    @Test
    fun `留动效时几帧之后会走到目标值`() {
        // BASE = 180ms，按 16.6ms 一帧算，跑够 12 帧（约 200ms）必须已经到位。
        assertEquals(1f, walk(reduce = false, frames = 12), 0.01f)
    }

    @Test
    fun `不留动效时，藏起来的那一层根本不组合`() {
        var composed = 0
        var clock = 0L
        val scene = ImageComposeScene(20, 20, Density(1f)) {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                MotionFade(visible = false) { composed++ }
            }
        }
        try {
            repeat(3) {
                clock += frameNanos
                scene.render(clock)
            }
        } finally {
            scene.close()
        }
        assertEquals(0, composed, "藏起来的层不该被组合，否则等于白跑")
    }

    @Test
    fun `看得见的时候两种模式都会把内容画出来`() {
        // 对照：上面那条「不组合」不能是因为写坏了 —— 同样的写法、只把 visible 翻成 true，
        // 两种模式都必须组出内容来。
        listOf(true, false).forEach { reduce ->
            var composed = 0
            var clock = 0L
            val scene = ImageComposeScene(20, 20, Density(1f)) {
                CompositionLocalProvider(LocalReduceMotion provides reduce) {
                    MotionFade(visible = true) { composed++ }
                }
            }
            try {
                repeat(3) {
                    clock += frameNanos
                    scene.render(clock)
                }
            } finally {
                scene.close()
            }
            assertTrue(composed > 0, "reduce=" + reduce + " 时可见内容应当组合，实际 " + composed)
        }
    }

    @Test
    fun `位移常量不超过 16dp`() {
        assertEquals(12.dp, Motion.SHIFT_IN)
        assertEquals(8.dp, Motion.SHIFT_OUT)
        assertTrue(Motion.SHIFT_IN <= 16.dp && Motion.SHIFT_OUT <= 16.dp, "换页位移必须短到不用追着看")
    }

    // ── 简洁档零动画覆盖（docs/76 8.1 第 7 条）：八个助手每个一条，测的是「有没有建动画」 ──

    @Test
    fun `不留动效时时长折到1毫秒`() {
        var millis = -1
        var specMillis = -1
        var clock = 0L
        val scene = ImageComposeScene(20, 20, Density(1f)) {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                millis = motionMillis(Motion.BASE)
                specMillis = motionTween<Float>(Motion.BASE).durationMillis
            }
        }
        try {
            clock += frameNanos
            scene.render(clock)
        } finally {
            scene.close()
        }
        assertEquals(1, millis, "不留动效时时长要折到 1ms，不能原样透传")
        assertEquals(1, specMillis, "spec 也要折到 1ms，兜底处不能漏")
    }

    @Test
    fun `不留动效时颜色过渡第一帧就是目标色`() {
        val target = mutableStateOf(Color.Red)
        var seen: Color = Color.Unspecified
        var clock = 0L
        val scene = ImageComposeScene(20, 20, Density(1f)) {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                seen = motionColorAsState(target.value, label = "probe").value
            }
        }
        try {
            clock += frameNanos
            scene.render(clock)
            assertEquals(Color.Red, seen)
            target.value = Color.Blue
            clock += frameNanos
            scene.render(clock)
            assertEquals(Color.Blue, seen, "不留动效就不该有过渡帧")
        } finally {
            scene.close()
        }
    }

    @Test
    fun `不留动效时尺寸过渡第一帧就是目标值`() {
        val target = mutableStateOf(4.dp)
        var seen = (-1).dp
        var clock = 0L
        val scene = ImageComposeScene(20, 20, Density(1f)) {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                seen = motionDpAsState(target.value, label = "probe").value
            }
        }
        try {
            clock += frameNanos
            scene.render(clock)
            assertEquals(4.dp, seen)
            target.value = 16.dp
            clock += frameNanos
            scene.render(clock)
            assertEquals(16.dp, seen, "不留动效就不该有过渡帧")
        } finally {
            scene.close()
        }
    }

    @Test
    fun `不留动效时交叉淡入直接画新内容`() {
        val target = mutableStateOf(1)
        var seen = -1
        var clock = 0L
        val scene = ImageComposeScene(20, 20, Density(1f)) {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                MotionCrossfade(target.value, label = "probe") { seen = it }
            }
        }
        try {
            clock += frameNanos
            scene.render(clock)
            assertEquals(1, seen)
            target.value = 2
            clock += frameNanos
            scene.render(clock)
            assertEquals(2, seen, "不留动效时第一帧就该画新内容，不跑交叉淡入")
        } finally {
            scene.close()
        }
    }

    @Test
    fun `不留动效时不挂尺寸动画`() {
        var got: Modifier? = null
        var clock = 0L
        val scene = ImageComposeScene(20, 20, Density(1f)) {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                got = MotionResize()
            }
        }
        try {
            clock += frameNanos
            scene.render(clock)
        } finally {
            scene.close()
        }
        assertEquals(Modifier, got, "不留动效就该是空 Modifier，不挂 animateContentSize")
    }

    @Test
    fun `不留动效时不确定高光停在中间不动`() {
        var seen = -1f
        var clock = 0L
        val scene = ImageComposeScene(20, 20, Density(1f)) {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                seen = motionIndeterminate(label = "probe")
            }
        }
        try {
            repeat(5) {
                clock += frameNanos
                scene.render(clock)
            }
        } finally {
            scene.close()
        }
        assertEquals(0.5f, seen, "不留动效就不该建无限动画，高光停在 0.5")
    }

    @Test
    fun `不留动效时列表项不挂增删动画`() {
        var got: Modifier? = null
        var clock = 0L
        val scene = ImageComposeScene(20, 20, Density(1f)) {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                LazyColumn(Modifier.fillMaxSize()) {
                    item {
                        // item 的 content 挂在 LazyItemScope 上，正好拿到真实作用域。
                        got = MotionItem()
                    }
                }
            }
        }
        try {
            clock += frameNanos
            scene.render(clock)
        } finally {
            scene.close()
        }
        assertEquals(Modifier, got, "不留动效就该是空 Modifier，不挂 animateItem")
    }

    // ── 秒数文本判档（docs/76 8.1 第 8 条）──

    @Test
    fun `不留动效时不确定条给秒数文本，留动效时为空`() {
        var seen: String? = "unset"
        var clock = 0L
        val scene = ImageComposeScene(20, 20, Density(1f)) {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                seen = indeterminateText(5L) { "已用 " + it + " 秒" }
            }
        }
        try {
            clock += frameNanos
            scene.render(clock)
        } finally {
            scene.close()
        }
        assertEquals("已用 5 秒", seen, "高光停了，改用文字告诉用户还在下")

        var seenAnimated: String? = "unset"
        var clockAnimated = 0L
        val sceneAnimated = ImageComposeScene(20, 20, Density(1f)) {
            CompositionLocalProvider(LocalReduceMotion provides false) {
                seenAnimated = indeterminateText(5L) { "已用 " + it + " 秒" }
            }
        }
        try {
            clockAnimated += frameNanos
            sceneAnimated.render(clockAnimated)
        } finally {
            sceneAnimated.close()
        }
        assertEquals(null, seenAnimated, "留动效时高光在动，不叠秒数文本")
    }
}
