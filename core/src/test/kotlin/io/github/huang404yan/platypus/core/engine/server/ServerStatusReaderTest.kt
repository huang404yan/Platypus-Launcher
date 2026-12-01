package io.github.huang404yan.platypus.core.engine.server

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.net.ServerPingReply
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServerStatusReaderTest {

    private fun reply(json: String) = ServerPingReply("play.example.com", 25565, json, 42L)

    private fun read(json: String) = ServerStatusReader.read(reply(json))

    private fun ok(json: String) = (read(json) as Outcome.Ok).value

    @Test
    fun fullReplyIsReadAsIs() {
        val status = ok(
            """{"version":{"name":"Paper 1.20.1","protocol":763},""" +
                """"players":{"max":20,"online":3},""" +
                """"description":{"text":"A Minecraft Server"},"favicon":"data:image/png;base64,AAA"}""",
        )
        assertEquals("Paper 1.20.1", status.versionName)
        assertEquals(763, status.protocol)
        assertEquals(3, status.playersOnline)
        assertEquals(20, status.playersMax)
        assertEquals("A Minecraft Server", status.motd)
        assertEquals(42L, status.latencyMillis)
        assertTrue(status.hasIcon)
        assertEquals("play.example.com:25565", status.address)
        assertEquals("3 / 20", status.playerText)
    }

    @Test
    fun missingPlayersIsZeroNotGuessed() {
        val status = ok("""{"description":{"text":"x"}}""")
        assertEquals(0, status.playersOnline)
        assertEquals(0, status.playersMax)
        assertEquals("", status.versionName)
        assertEquals(0, status.protocol)
        assertFalse(status.hasIcon)
    }

    @Test
    fun oldStyleStringDescriptionWorks() {
        // 1.16 之前与一部分代理端给的是纯字符串，不是组件对象。
        assertEquals("Hello", ok("""{"description":"Hello"}""").motd)
    }

    @Test
    fun componentTextAndExtraAreJoinedInOrder() {
        val status = ok(
            """{"description":{"text":"Server ","extra":[{"text":"Line 2"},{"text":" Line 3"}]}}""",
        )
        assertEquals("Server Line 2 Line 3", status.motd)
    }

    @Test
    fun colorCodesAreStrippedAndNewlinesFolded() {
        val status = ok("""{"description":{"text":"§cRed§r and\nsecond line"}}""")
        assertEquals("Red and second line", status.motd)
    }

    @Test
    fun blankMotdStaysBlankInsteadOfPlaceholder() {
        assertEquals("", ok("""{"description":{"text":""}}""").motd)
        assertEquals("", ok("""{"players":{"online":0,"max":0}}""").motd)
    }

    @Test
    fun negativeNumbersAreClampedToZero() {
        val status = ok("""{"players":{"online":-1,"max":-5}}""")
        assertEquals(0, status.playersOnline)
        assertEquals(0, status.playersMax)
    }

    @Test
    fun brokenJsonIsAFailedOutcomeNotACrash() {
        val done = read("{not json")
        assertTrue(done is Outcome.Failed)
        assertEquals("查询服务器状态", done.reason.stage)
        assertTrue(done.reason.hint!!.isNotBlank())
    }

    @Test
    fun jsonArrayIsRejectedBecauseItIsNotAStatusObject() {
        val done = read("[1,2,3]")
        assertTrue(done is Outcome.Failed)
        assertEquals("查询服务器状态", done.reason.stage)
    }

    @Test
    fun plainHostGetsTheDefaultPort() {
        assertEquals("play.example.com" to 25565, ServerStatusReader.parseAddress("play.example.com"))
    }

    @Test
    fun explicitPortIsKept() {
        assertEquals("play.example.com" to 25566, ServerStatusReader.parseAddress(" play.example.com:25566 "))
    }

    @Test
    fun ipv6NeedsBracketsAndKeepsThePort() {
        assertEquals("::1" to 25565, ServerStatusReader.parseAddress("[::1]:25565"))
        assertEquals("::1" to 25565, ServerStatusReader.parseAddress("[::1]"))
    }

    @Test
    fun bareIpv6WithoutBracketsIsRejected() {
        // 裸的 ::1 里冒号太多，拆不出「哪一段是端口」，宁可报错也不猜。
        assertNull(ServerStatusReader.parseAddress("::1"))
        assertNull(ServerStatusReader.parseAddress("2001:db8::1:25565"))
    }

    @Test
    fun badPortAndEmptyHostAreRejected() {
        assertNull(ServerStatusReader.parseAddress(""))
        assertNull(ServerStatusReader.parseAddress("   "))
        assertNull(ServerStatusReader.parseAddress("play.example.com:0"))
        assertNull(ServerStatusReader.parseAddress("play.example.com:70000"))
        assertNull(ServerStatusReader.parseAddress("play.example.com:abc"))
        assertNull(ServerStatusReader.parseAddress(":25565"))
    }

    @Test
    fun trailingColonMeansDefaultPort() {
        assertEquals("play.example.com" to 25565, ServerStatusReader.parseAddress("play.example.com:"))
    }
}
