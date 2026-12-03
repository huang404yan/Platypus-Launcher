package io.github.huang404yan.platypus.core.engine.server

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServerScheduleTest {

    private fun policy(vararg tasks: ServerSchedule.Task) = ServerSchedule.Policy(tasks = tasks.toList())

    @Test
    fun clockParsesBothOneAndTwoDigitHours() {
        assertEquals(240, ServerSchedule.parseClock("4:00"))
        assertEquals(240, ServerSchedule.parseClock("04:00"))
        assertEquals(0, ServerSchedule.parseClock("00:00"))
        assertEquals(1439, ServerSchedule.parseClock("23:59"))
    }

    @Test
    fun clockRejectsWhatItCannotBeSureAbout() {
        // 只有一个数字时不猜它是小时还是分钟，也不把 25:00 折成 1:00。
        assertNull(ServerSchedule.parseClock("4"))
        assertNull(ServerSchedule.parseClock("25:00"))
        assertNull(ServerSchedule.parseClock("12:60"))
        assertNull(ServerSchedule.parseClock(""))
        assertNull(ServerSchedule.parseClock("ab:cd"))
    }

    @Test
    fun clockTextRoundTrips() {
        assertEquals("04:00", ServerSchedule.clockText(240))
        assertEquals("00:00", ServerSchedule.clockText(0))
        assertEquals("23:59", ServerSchedule.clockText(1439))
        assertEquals("00:00", ServerSchedule.clockText(ServerSchedule.MINUTES_PER_DAY))
    }

    @Test
    fun badClockNeverFires() {
        // 写错的时刻不能落到 0 点：那样会在半夜把服重启一次。
        val task = ServerSchedule.Task(at = "25:99", command = "say hi")
        assertEquals(ServerSchedule.MINUTES_PER_DAY, task.minuteOfDay)
        assertFalse(task.valid)
        assertTrue(ServerSchedule.dueTasks(policy(task), nowMinute = 0, lastCheckedMinute = 0).isEmpty())
    }

    @Test
    fun dueUsesAHalfOpenIntervalSoItFiresOnce() {
        val restart = ServerSchedule.Task(at = "04:00", command = "")
        val p = policy(restart)
        // 上次 03:59、现在 04:00：命中。
        assertEquals(1, ServerSchedule.dueTasks(p, nowMinute = 240, lastCheckedMinute = 239).size)
        // 上次 04:00、现在 04:01：不再命中 —— 左开右闭保证同一条只跑一次。
        assertTrue(ServerSchedule.dueTasks(p, nowMinute = 241, lastCheckedMinute = 240).isEmpty())
        // 差了三分钟（比如界面卡了一下）也要补上，不能漏。
        assertEquals(1, ServerSchedule.dueTasks(p, nowMinute = 240, lastCheckedMinute = 230).size)
    }

    @Test
    fun dueCrossesMidnight() {
        val midnight = ServerSchedule.Task(at = "00:05", command = "")
        val p = policy(midnight)
        // 23:58 → 00:06，跨了午夜。
        assertEquals(1, ServerSchedule.dueTasks(p, nowMinute = 6, lastCheckedMinute = 23 * 60 + 58).size)
    }

    @Test
    fun dueSeesBothRestartAndCommand() {
        val p = policy(
            ServerSchedule.Task(at = "04:00", command = ""),
            ServerSchedule.Task(at = "04:00", command = "say 备份完成"),
        )
        val due = ServerSchedule.dueTasks(p, nowMinute = 240, lastCheckedMinute = 239)
        assertEquals(2, due.size)
        assertTrue(ServerSchedule.dueRestart(p, nowMinute = 240, lastCheckedMinute = 239))
    }

    @Test
    fun commandOnlyTaskIsNotARestart() {
        val p = policy(ServerSchedule.Task(at = "04:00", command = "say hi"))
        assertFalse(ServerSchedule.dueRestart(p, nowMinute = 240, lastCheckedMinute = 239))
    }

    @Test
    fun backoffGrowsThenSticksAtTheLastStep() {
        val r = ServerSchedule.AutoRestart(enabled = true)
        assertEquals(10, r.delayAfter(1))
        assertEquals(30, r.delayAfter(2))
        assertEquals(60, r.delayAfter(3))
        // 第四次仍取最后一档，不再往上翻倍。
        assertEquals(60, r.delayAfter(4))
    }

    @Test
    fun autoRestartGivesUpAfterTheLimit() {
        val r = ServerSchedule.AutoRestart(enabled = true, stopAfter = 3)
        assertTrue(r.allows(1))
        assertTrue(r.allows(3))
        assertFalse(r.allows(4))
    }

    @Test
    fun autoRestartIsOffByDefault() {
        val r = ServerSchedule.AutoRestart()
        assertFalse(r.enabled)
        assertFalse(r.allows(1))
        assertTrue(ServerSchedule.Policy().autoRestart.let { !it.enabled })
    }

    @Test
    fun policyIsDisabledWhenNothingIsSet() {
        assertFalse(ServerSchedule.Policy().enabled)
        assertTrue(policy(ServerSchedule.Task(at = "04:00")).enabled)
        assertTrue(ServerSchedule.Policy(autoRestart = ServerSchedule.AutoRestart(enabled = true)).enabled)
        // 只有一条写错的定时，等于没配。
        assertFalse(policy(ServerSchedule.Task(at = "nope")).enabled)
    }
}
