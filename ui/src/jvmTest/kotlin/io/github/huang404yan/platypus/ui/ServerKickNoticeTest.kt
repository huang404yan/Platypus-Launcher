package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.server.CommandSend
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 踢人之后的四种说法。
 *
 * 单拎出来测，是因为「走标准输入没回执」这一种最容易被写成「已踢掉」——
 * 用户以为踢了、回游戏里还看见那个人，这比不说更糟。
 */
class ServerKickNoticeTest {

    @Test
    fun `走 RCON 才敢说已经踢掉`() {
        val text = kickNotice("Steve", CommandSend.Rcon("Kicked Steve"))
        assertTrue(text.contains("已踢掉"), text)
        assertTrue(text.contains("Steve"), text)
    }

    @Test
    fun `走标准输入时不许说已经踢掉`() {
        // 服务端不确认，只能说到「发了」，不能说到「踢了」
        val text = kickNotice("Steve", CommandSend.Stdin)
        assertTrue(!text.contains("已踢掉"), text)
        assertTrue(text.contains("kick Steve"), text)
        assertTrue(text.contains("不回执"), text)
    }

    @Test
    fun `服务端没在跑时说不用踢`() {
        val text = kickNotice("Steve", CommandSend.NotRunning)
        assertTrue(text.contains("不在跑"), text)
        assertTrue(text.contains("Steve"), text)
    }

    @Test
    fun `失败时要说连接还通着`() {
        val text = kickNotice("Steve", CommandSend.Failed("输出流已关闭"))
        assertTrue(text.contains("没踢成"), text)
        assertTrue(text.contains("输出流已关闭"), text)
        assertTrue(text.contains("还是通的"), text)
    }

    @Test
    fun `四种结果四种说法，不许撞成同一句`() {
        val all = listOf(
            kickNotice("Steve", CommandSend.Rcon("")),
            kickNotice("Steve", CommandSend.Stdin),
            kickNotice("Steve", CommandSend.NotRunning),
            kickNotice("Steve", CommandSend.Failed("坏了")),
        )
        assertEquals(4, all.toSet().size, all.toString())
        assertTrue(all.none { it.isBlank() })
    }

    @Test
    fun `换英文也是四种说法，而且一个中文字都不剩`() {
        val all = listOf(
            kickNotice("Steve", CommandSend.Rcon(""), UiStringsEnUs),
            kickNotice("Steve", CommandSend.Stdin, UiStringsEnUs),
            kickNotice("Steve", CommandSend.NotRunning, UiStringsEnUs),
            kickNotice("Steve", CommandSend.Failed("stream closed"), UiStringsEnUs),
        )
        assertEquals(4, all.toSet().size, all.toString())
        // 失败那句说的是「连接还通着」，不带名字（和中文那份一致）
        assertTrue(all.take(3).all { it.contains("Steve") }, all.toString())
        assertTrue(all[3].contains("stream closed"), all.toString())
        assertTrue(all.none { it.contains("已踢掉") || it.contains("不在跑") }, all.toString())
    }
}
