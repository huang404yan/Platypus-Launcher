package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.nbt.ServerList
import io.github.huang404yan.platypus.core.engine.nbt.ServerListEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServerListTextTest {

    @Test
    fun emptyListSaysSoWithoutSoundingLikeAnError() {
        val text = serverListSummary(ServerList())
        assertTrue(text.contains("还没有服务器"))
        assertFalse(text.contains("0 个"))
    }

    @Test
    fun oneAndManyAreCounted() {
        assertEquals("1 个服务器。", serverListSummary(ServerList(listOf(ServerListEntry("a", "b:25565")))))
        val three = ServerList(List(3) { ServerListEntry("n" + it, "h" + it + ":25565") })
        assertEquals("3 个服务器。", serverListSummary(three))
    }

    @Test
    fun entryWithANameShowsBoth() {
        assertEquals("朋友的服 · play.example.com:25565", serverListEntryText(ServerListEntry("朋友的服", "play.example.com:25565")))
    }

    @Test
    fun entryWithoutANameDoesNotShowADanglingSeparator() {
        assertEquals("play.example.com:25565", serverListEntryText(ServerListEntry("", "play.example.com:25565")))
    }

    @Test
    fun savedNoticeNamesTheFile() {
        val text = serverListNotice(Outcome.Ok(FsPath("D:/game/servers.dat")))
        assertTrue(text.contains("servers.dat"))
    }

    @Test
    fun failedNoticeCarriesBothMessageAndHint() {
        val text = serverListNotice(
            Outcome.Failed(FailureReason(stage = "写多人列表", message = "写不进。", hint = "确认目录能写。")),
        )
        assertTrue(text.contains("写不进。"))
        assertTrue(text.contains("确认目录能写。"))
    }

    @Test
    fun cancelledIsNotSaidAsAFailure() {
        val text = serverListNotice(Outcome.Cancelled)
        assertFalse(text.contains("失败"))
        assertFalse(text.contains("错误"))
    }

    @Test
    fun blankAddressIsRejected() {
        assertTrue(serverListAddressProblem("").isNullOrEmpty().not())
        assertTrue(serverListAddressProblem("   ")!!.isNotBlank())
    }

    @Test
    fun normalAddressesPass() {
        assertNull(serverListAddressProblem("play.example.com"))
        assertNull(serverListAddressProblem("play.example.com:25566"))
        assertNull(serverListAddressProblem("[::1]:25565"))
    }

    @Test
    fun brokenAddressesAreExplained() {
        val text = serverListAddressProblem("play.example.com:abc")
        assertTrue(text != null && text.contains("host:port"))
        assertTrue(serverListAddressProblem("::1") != null)
    }

    @Test
    fun missingPortIsFilledIn() {
        assertEquals("play.example.com:25565", serverListNormalizeAddress("play.example.com"))
        assertEquals("play.example.com:25566", serverListNormalizeAddress("play.example.com:25566"))
    }

    @Test
    fun aBareHostGetsTheDefaultPortEvenIfItIsNotADottedName() {
        // 中文域名、内网短名都算合法主机名，不能因为「长得不像域名」就拒掉。
        assertEquals("乱七八糟:25565", serverListNormalizeAddress("乱七八糟"))
    }

    @Test
    fun anEmptyAddressStaysEmpty() {
        assertEquals("", serverListNormalizeAddress(""))
        assertEquals("", serverListNormalizeAddress("   "))
    }
}
