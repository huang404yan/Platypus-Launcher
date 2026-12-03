package io.github.huang404yan.platypus.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

import io.github.huang404yan.platypus.core.engine.server.ServerSchedule

/**
 * 备份与定时卡上那几行字。
 *
 * 抽成纯函数才测得了：这两句决定用户看到的到底是「已有 3 份」还是「还没有备份」，
 * 以及自动重启关着时会不会把「打开之后会发生什么」说清。
 */
class ServerScheduleCardTextTest {

    @Test
    fun noBackupSaysSoAndExplainsWhere() {
        val text = serverBackupSummaryText(0)
        assertTrue(text.contains("还没有备份"), text)
        assertTrue(text.contains("platypus-backups"), text)
        assertTrue(text.contains("默认留 10 份"), text)
    }

    @Test
    fun existingBackupShowsTheCount() {
        val text = serverBackupSummaryText(3)
        assertTrue(text.contains("已有 3 份"), text)
        assertTrue(!text.contains("还没有备份"), text)
    }

    @Test
    fun negativeCountIsTreatedAsNone() {
        assertTrue(serverBackupSummaryText(-1).contains("还没有备份"))
    }

    @Test
    fun autoRestartOffExplainsTheRisk() {
        val text = serverAutoRestartText(ServerSchedule.AutoRestart())
        assertTrue(text.contains("默认关"), text)
        assertTrue(text.contains("一直崩"), text)
    }

    @Test
    fun autoRestartOnShowsTheBackoff() {
        val text = serverAutoRestartText(ServerSchedule.AutoRestart(enabled = true))
        assertTrue(text.contains("10→30→60"), text)
        assertTrue(text.contains("连续 3 次"), text)
    }

    @Test
    fun unlimitedRestartSaysSo() {
        val text = serverAutoRestartText(
            ServerSchedule.AutoRestart(enabled = true, stopAfter = 0),
        )
        assertTrue(text.contains("不限次数"), text)
    }
}
