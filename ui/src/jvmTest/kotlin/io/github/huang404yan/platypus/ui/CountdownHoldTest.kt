package io.github.huang404yan.platypus.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 「装完之后进度条再停 5 秒」的倒计时，起点必须记在进程级状态里。
 *
 * 原来这 5 秒记在下载页的 remember 里，切到别的页再切回来，页面重新进组合树、
 * 计时从头再来一遍，满进度条反复出现（2026-11-22 用户实测反馈）。改成记时刻之后，
 * 剩下的秒数只跟真实时间走 —— 下面这几条钉住的是「算错方向」和「算成负数」两种坏法。
 */
class CountdownHoldTest {

    @Test
    fun noTimestampMeansFullHold() {
        // 状态里没记时刻（老路径、测试里手搭的它）就当刚刚装完，从头等一个完整时长。
        assertEquals(5000L, holdRemainMs(0L))
    }

    @Test
    fun justFinishedKeepsAlmostEverything() {
        val remain = holdRemainMs(System.currentTimeMillis())
        // 允许跑掉一点点：这条断言要的是「几乎还剩 5 秒」，不是精确值。
        assertEquals(true, remain in 4800L..5000L, remain.toString())
    }

    @Test
    fun waitingTooLongMeansNothingLeft() {
        // 已经过去很久（例如用户切走之后过了半分钟才回来），不能再等 5 秒。
        assertEquals(0L, holdRemainMs(System.currentTimeMillis() - 30_000L))
    }

    @Test
    fun halfWayLeavesHalf() {
        val remain = holdRemainMs(System.currentTimeMillis() - 2500L)
        assertEquals(true, remain in 2300L..2500L, remain.toString())
    }

    @Test
    fun futureTimestampDoesNotOvershoot() {
        // 时钟被往回拨（或机器休眠唤醒）时，已过去的时间会是负数；不能因此多等一段。
        assertEquals(true, holdRemainMs(System.currentTimeMillis() + 60_000L) <= 5000L)
    }
}