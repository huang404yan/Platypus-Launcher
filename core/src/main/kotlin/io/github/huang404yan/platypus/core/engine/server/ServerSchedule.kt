package io.github.huang404yan.platypus.core.engine.server

import kotlinx.serialization.Serializable

/**
 * 服务端的定时与自动重启策略。
 *
 * 三件事放同一个文件，因为它们最后都要回答同一个问题：「现在该对这个服务端做什么」。
 * 分成三套各写一遍的话，界面上就会出现三个互不知情的开关，冲突时谁也说不清该听谁的。
 *
 * **这里只有判据，没有计时器**：`due*` 全是纯函数，给定「现在几点」与「上次做过什么」
 * 就能算出该不该做，所以能脱离进程与协程单独测。真正的循环在 [ServerRuntime] 里。
 */
object ServerSchedule {

    /** 一天有多少分钟。时刻一律用「今天第几分钟」表示，避开时区与夏令时。 */
    const val MINUTES_PER_DAY: Int = 24 * 60

    /**
     * 崩溃自动重启。
     *
     * 默认**关**：一个配置写错的服务端会一直崩，自动重启只会把日志刷满、把机器占住。
     * 打开之后也有限度 —— 退避三次还起不来就停手，把控制台留给用户看。
     *
     * @param delaysSeconds 每次重启前等多久，按次数取；用完了就取最后一个。
     * @param stopAfter 连续崩这么多次就不再重启。改成 0 表示不限次数（不推荐）。
     */
    @Serializable
    data class AutoRestart(
        val enabled: Boolean = false,
        val delaysSeconds: List<Int> = listOf(10, 30, 60),
        val stopAfter: Int = 3,
    ) {
        /** 第 [crashCount] 次崩溃之后该等多少秒。 */
        fun delayAfter(crashCount: Int): Int {
            if (delaysSeconds.isEmpty()) return 0
            val index = (crashCount - 1).coerceIn(0, delaysSeconds.size - 1)
            return delaysSeconds[index].coerceAtLeast(0)
        }

        /** 还能不能再来一次。 */
        fun allows(crashCount: Int): Boolean = enabled && (stopAfter <= 0 || crashCount <= stopAfter)
    }

    /**
     * 一条定时任务。
     *
     * @param at 一天的什么时刻，`HH:mm`。解析不出就是 [MINUTES_PER_DAY]（永不触发），
     *   而不是 0 点 —— 写错了在半夜把服重启一遍，比它不生效更糟。
     * @param command 要执行的命令；空串表示「这一刻重启」。
     */
    @Serializable
    data class Task(val at: String = "", val command: String = "") {
        val minuteOfDay: Int get() = parseClock(at) ?: MINUTES_PER_DAY
        val isRestart: Boolean get() = command.isBlank()
        val valid: Boolean get() = minuteOfDay < MINUTES_PER_DAY
    }

    /**
     * 整个策略。
     *
     * [tasks] 的顺序由调用方决定，这里不重排 —— 用户看到的顺序应当与他填的顺序一致。
     */
    @Serializable
    data class Policy(
        val autoRestart: AutoRestart = AutoRestart(),
        val tasks: List<Task> = emptyList(),
    ) {
        /** 有效任务：时刻填对了的。界面与执行都用这一份，免得两处各判一次。 */
        val validTasks: List<Task> get() = tasks.filter { it.valid }

        val enabled: Boolean get() = autoRestart.enabled || validTasks.isNotEmpty()
    }

    /**
     * 把 `H:mm` / `HH:mm` 解析成「今天第几分钟」。
     *
     * 只认 24 小时制、必须是两个数字段：`4:00` 与 `04:00` 都算 240，`25:00` 与 `4` 都不算。
     * 不猜 `4` 是 4 点还是 4 分钟 —— 猜错就是半夜重启一次。
     */
    fun parseClock(text: String): Int? {
        val raw = text.trim()
        if (raw.isEmpty()) return null
        val parts = raw.split(':')
        if (parts.size != 2) return null
        val hour = parts[0].trim().toIntOrNull() ?: return null
        val minute = parts[1].trim().toIntOrNull() ?: return null
        if (hour !in 0..23) return null
        if (minute !in 0..59) return null
        return hour * 60 + minute
    }

    /** 把「今天第几分钟」写回 `HH:mm`。界面显示用。 */
    fun clockText(minuteOfDay: Int): String {
        val safe = minuteOfDay.mod(MINUTES_PER_DAY)
        val hour = safe / 60
        val minute = safe % 60
        fun two(value: Int) = if (value < 10) "0" + value else value.toString()
        return two(hour) + ":" + two(minute)
    }

    /** 某个时刻的「今天第几分钟」。 */
    fun minuteOfNow(nowMillis: Long): Int {
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = nowMillis
        return cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
    }

    /**
     * 这一天里有哪些任务该跑了：`at` 落在 (上次检查时刻, 现在] 这个区间里的。
     *
     * 用区间而不是「等于」：检查间隔通常是一分钟一次，两次检查之间恰好错过整分钟是常事，
     * 用相等判定会漏掉一半。区间是左开右闭，所以同一条任务不会被执行两次。
     *
     * [lastCheckedMinute] 大于 [nowMinute] 时说明跨了午夜，区间要拆成两段。
     */
    fun dueTasks(
        policy: Policy,
        nowMinute: Int,
        lastCheckedMinute: Int,
    ): List<Task> {
        val now = nowMinute.mod(MINUTES_PER_DAY)
        val last = lastCheckedMinute.mod(MINUTES_PER_DAY)
        return policy.validTasks.filter { task ->
            val at = task.minuteOfDay
            if (last < now) at > last && at <= now else at > last || at <= now
        }
    }

    /** 到点该不该重启：与 [dueTasks] 同一套区间判据，只把「命令为空」的那几条挑出来。 */
    fun dueRestart(policy: Policy, nowMinute: Int, lastCheckedMinute: Int): Boolean =
        dueTasks(policy, nowMinute, lastCheckedMinute).any { it.isRestart }
}
