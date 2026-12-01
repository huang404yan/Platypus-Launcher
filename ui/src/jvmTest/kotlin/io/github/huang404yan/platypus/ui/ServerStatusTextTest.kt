package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.net.ServerStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ServerStatusTextTest {

    private fun status(
        online: Int = 3,
        max: Int = 20,
        motd: String = "A Minecraft Server",
        version: String = "Paper 1.20.1",
        latency: Long = 42L,
        icon: Boolean = false,
    ) = ServerStatus(
        host = "play.example.com",
        port = 25565,
        motd = motd,
        playersOnline = online,
        playersMax = max,
        versionName = version,
        protocol = 763,
        latencyMillis = latency,
        hasIcon = icon,
    )

    @Test
    fun summaryCarriesCountLatencyAndVersion() {
        assertEquals(
            "在线 3 / 20 · 延迟 42 ms · Paper 1.20.1",
            serverStatusSummary(status()),
        )
    }

    @Test
    fun unreadPlayersIsSaidOutLoudInsteadOfZeroOverZero() {
        val text = serverStatusSummary(status(online = 0, max = 0))
        assertTrue(text.contains("人数没报"), text)
        assertFalse(text.contains("0 / 0"), text)
    }

    @Test
    fun zeroOverTwentyStillCountsAsRead() {
        // 上限报上来了、只是没人 —— 这是「空服」，不是「没报」。
        assertEquals("在线 0 / 20 · 延迟 42 ms · Paper 1.20.1", serverStatusSummary(status(online = 0, max = 20)))
    }

    @Test
    fun blankVersionIsNotPrinted() {
        assertFalse(serverStatusSummary(status(version = "")).contains("Paper"))
        assertFalse(serverStatusSummary(status(version = "")).endsWith(" · "))
    }

    @Test
    fun blankMotdSaysSo() {
        assertEquals("这个服没写 MOTD。", serverStatusMotd(status(motd = "")))
        assertEquals("A Minecraft Server", serverStatusMotd(status()))
    }

    @Test
    fun failureJoinsMessageAndHint() {
        val done: Outcome<ServerStatus> = Outcome.Failed(
            FailureReason(stage = "查询服务器状态", message = "连不上。", hint = "先看服开没开。"),
        )
        assertEquals("连不上。 先看服开没开。", serverStatusText(done))
    }

    @Test
    fun failureWithoutHintDoesNotLeaveATrailingSpace() {
        val done: Outcome<ServerStatus> = Outcome.Failed(
            FailureReason(stage = "查询服务器状态", message = "连不上。"),
        )
        assertEquals("连不上。", serverStatusText(done))
    }

    @Test
    fun cancelIsNotSaidAsFailure() {
        val text = serverStatusText(Outcome.Cancelled)
        assertFalse(text.contains("失败"), text)
        assertFalse(text.contains("错误"), text)
        assertTrue(text.contains("取消"), text)
    }

    @Test
    fun okOutcomeUsesTheSummary() {
        assertEquals(serverStatusSummary(status()), serverStatusText(Outcome.Ok(status())))
    }
}
