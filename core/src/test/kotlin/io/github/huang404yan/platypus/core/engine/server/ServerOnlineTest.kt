package io.github.huang404yan.platypus.core.engine.server

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServerOnlineTest {

    private fun ok(reply: String): OnlinePlayers {
        val parsed = ServerOnline.parseList(reply)
        assertTrue(parsed is OnlineParse.Ok, "本该认得出，实际是 " + parsed)
        return parsed.players
    }

    @Test
    fun `新版回执：人数上限与名单都取出来`() {
        val players = ok("There are 2 of a max of 20 players online: Steve, Alex")
        assertEquals(listOf("Steve", "Alex"), players.names)
        assertEquals(20, players.max)
        assertEquals("2 / 20 人在线", players.capacity())
    }

    @Test
    fun `老版回执用的是斜杠`() {
        // 1.13 之前是 2/20，认不出它的话老服务端上「谁在线」永远空着
        val players = ok("There are 1/10 players online: Steve")
        assertEquals(listOf("Steve"), players.names)
        assertEquals(10, players.max)
    }

    @Test
    fun `没人在线是空名单而不是解析失败`() {
        // 冒号后面空着：这是「没人」，不是「不认得」。混成失败的话界面会一直报错
        val parsed = ServerOnline.parseList("There are 0 of a max of 20 players online:")
        assertTrue(parsed is OnlineParse.Ok, parsed.toString())
        assertEquals(emptyList(), parsed.players.names)
        assertEquals("0 / 20 人在线", parsed.players.capacity())
    }

    @Test
    fun `单数一个人时用的是 player online`() {
        val players = ok("There are 1 of a max of 20 players online: Steve")
        assertEquals(listOf("Steve"), players.names)
    }

    @Test
    fun `前面带插件前缀也认得出`() {
        // 带前缀的服会在前面多吐一段，按整串匹配就永远匹配不上
        val players = ok("[Server] There are 1 of a max of 20 players online: Steve")
        assertEquals(listOf("Steve"), players.names)
    }

    @Test
    fun `颜色代码不进名单`() {
        val players = ok("There are 2 of a max of 20 players online: \u00a7aSteve, \u00a7bAlex")
        assertEquals(listOf("Steve", "Alex"), players.names)
    }

    @Test
    fun `空回执与不认得的回执分开`() {
        // 走标准输入那条路没有回执，这与「回执看不懂」是两件事，界面说法不一样
        assertEquals(OnlineParse.Empty, ServerOnline.parseList(""))
        assertEquals(OnlineParse.Empty, ServerOnline.parseList("   "))
        val weird = ServerOnline.parseList("Unknown command. Try /help")
        assertTrue(weird is OnlineParse.Unknown, weird.toString())
        assertEquals("Unknown command. Try /help", weird.reply)
    }

    @Test
    fun `踢人命令只对合法名字成立`() {
        assertEquals("kick Steve", ServerOnline.kickCommand("Steve"))
        assertEquals("kick Steve", ServerOnline.kickCommand("  Steve  "))
        assertEquals("kick a_b1", ServerOnline.kickCommand("a_b1"))
    }

    @Test
    fun `名字里带换行不许拼成命令`() {
        // RCON 不区分「参数」与「下一条命令」，换行混进来就是命令注入
        assertNull(ServerOnline.kickCommand("Steve\nop Steve"))
        assertNull(ServerOnline.kickCommand("Steve;stop"))
        assertNull(ServerOnline.kickCommand(""))
        assertNull(ServerOnline.kickCommand("名字"))
        // 17 个字符超过 Java 版用户名上限
        assertNull(ServerOnline.kickCommand("abcdefghijklmnopq"))
    }
}
