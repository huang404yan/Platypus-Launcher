package io.github.huang404yan.platypus.core.engine.task

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.task.TaskFailure
import io.github.huang404yan.platypus.core.contract.task.TaskId
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.contract.task.TaskPhase
import io.github.huang404yan.platypus.core.contract.task.TaskProgress
import io.github.huang404yan.platypus.core.contract.task.TaskSpec
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * [DefaultTaskRunner] 的槽位与终态规则。
 *
 * 前四条钉的是「搬迁前后行为等价」：上限为 1 时第二件必须被拒（老代码就是静默 return），
 * 否则一键装与整合包导入会同时往一个游戏目录里写文件。后几条钉的是这一版新增的东西 ——
 * 种类与标题进得来、进度与终态落得下去。
 */
class DefaultTaskRunnerTest {

    private lateinit var runner: DefaultTaskRunner

    @BeforeTest
    fun setUp() {
        runner = DefaultTaskRunner(initialParallelLimit = 1)
    }

    @AfterTest
    fun tearDown() = runBlocking<Unit> {
        runner.cancelAll()
        awaitIdle()
    }

    private suspend fun awaitIdle() {
        // 取消会第一时间把快照标成 Cancelled，槽位则要等协程真正收尾。
        withTimeout(5_000) {
            while (true) {
                val list = runner.tasks.value
                if (list.none { it.running } && list.none { runner.isBusy(it.key) }) break
                delay(5)
            }
        }
    }

    private fun spec(
        key: String,
        kind: TaskKind = TaskKind.OTHER,
        title: String = key,
        action: suspend (report: (TaskProgress) -> Unit) -> Outcome<Unit>,
    ) = TaskSpec(key = key, kind = kind, title = title, action = action)

    @Test
    fun `并发上限为 1 时第二件事被拒`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        assertNotNull(runner.start(spec("one") { gate.await(); Outcome.Ok(Unit) }), "第一件应当拿到槽位")
        assertNull(runner.start(spec("two") { Outcome.Ok(Unit) }), "上限是 1，第二件必须被拒")
        assertEquals(listOf("one"), runner.tasks.value.map { it.key })

        gate.complete(Unit)
        awaitIdle()
        assertNotNull(runner.start(spec("two") { Outcome.Ok(Unit) }), "前一件结束之后应当放行")
    }

    @Test
    fun `同一个 key 跑着时再开也被拒`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        assertNotNull(runner.start(spec("same") { gate.await(); Outcome.Ok(Unit) }))
        assertNull(runner.start(spec("same") { Outcome.Ok(Unit) }), "同一个 key 不许叠两件事")
        gate.complete(Unit)
        awaitIdle()
    }

    @Test
    fun `上限调到 3 就能同时跑三件`() = runBlocking<Unit> {
        runner.setParallelLimit(3)
        val gate = CompletableDeferred<Unit>()
        assertNotNull(runner.start(spec("a") { gate.await(); Outcome.Ok(Unit) }))
        assertNotNull(runner.start(spec("b") { gate.await(); Outcome.Ok(Unit) }))
        assertNotNull(runner.start(spec("c") { gate.await(); Outcome.Ok(Unit) }))
        assertNull(runner.start(spec("d") { Outcome.Ok(Unit) }), "第四件超上限必须被拒")
        assertEquals(listOf("a", "b", "c"), runner.tasks.value.map { it.key })
        gate.complete(Unit)
        awaitIdle()
    }

    @Test
    fun `拿不到槽位时那段活一次都不跑`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        var rejectedRan = 0
        assertNotNull(runner.start(spec("busy") { gate.await(); Outcome.Ok(Unit) }))
        assertNull(runner.start(spec("rejected") { rejectedRan++; Outcome.Ok(Unit) }), "上限满了必须拒")
        gate.complete(Unit)
        awaitIdle()
        assertEquals(0, rejectedRan, "被拒的块不许被执行（否则等于没拦住）")
    }

    @Test
    fun `正常跑完记成 Done 并把进度清掉`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        val id = assertNotNull(
            runner.start(
                spec("ok", kind = TaskKind.ONE_CLICK, title = "装 1.21") { report ->
                    report(TaskProgress(detail = "下载中", done = 1, total = 4))
                    gate.await()
                    Outcome.Ok(Unit)
                },
            ),
        )
        withTimeout(5_000) {
            runner.tasks.first { list -> list.any { it.id == id && it.progress != null } }
        }
        val running = runner.tasks.value.first { it.id == id }
        assertEquals(TaskKind.ONE_CLICK, running.kind, "种类要带进列表，胶囊才能说清是哪一件")
        assertEquals("装 1.21", running.title)
        assertEquals(0.25f, running.progress?.fraction, "进度比例按 done/total 算")
        assertTrue(running.running)

        gate.complete(Unit)
        awaitIdle()
        val done = runner.tasks.value.first { it.id == id }
        assertEquals(TaskPhase.Done, done.phase)
        assertNull(done.progress, "进终态之后进度要清掉，界面不该再画进度条")
        assertTrue(done.finishedAtMillis > 0L, "终态要记完成时刻")
    }

    @Test
    fun `取消一发出快照立刻不再算在跑`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        val id = assertNotNull(runner.start(spec("snap") { gate.await(); Outcome.Ok(Unit) }))
        runner.cancel(id)
        val snap = runner.tasks.value.first { it.id == id }
        assertEquals(TaskPhase.Cancelled, snap.phase, "取消后快照要马上是 Cancelled")
        assertTrue(!snap.running, "不等协程收尾，快照就不再是 running（胶囊/弹窗按它过滤）")
        awaitIdle()
    }

    @Test
    fun `取消之后名额还回来，记录留成已取消`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        val id = assertNotNull(runner.start(spec("job") { gate.await(); Outcome.Ok(Unit) }))
        runner.cancel(id)
        awaitIdle()
        val record = runner.tasks.value.first { it.id == id }
        assertEquals(TaskPhase.Cancelled, record.phase, "取消要留成终态，不能当失败")
        assertNotNull(runner.start(spec("other") { Outcome.Ok(Unit) }), "收尾之后名额要还回来")
        // 上面那件要先真的收尾，否则槽位还占着，下面这句会因为「满员」被拒而不是因为 key 残留 ——
        // 两者同一条失败信息，混在一起就分不清是哪个规则坏了。
        awaitIdle()
        // 收尾完之后同一个 key 也要能再开（登记摘干净了），否则用户取消一次就再也装不了。
        assertNotNull(runner.start(spec("job") { Outcome.Ok(Unit) }), "同一个 key 收尾后应当能再开")
    }

    @Test
    fun `任务抛异常也收成 Failed，槽位不泄漏`() = runBlocking<Unit> {
        val id = assertNotNull(
            runner.start(spec("boom") { throw IllegalStateException("模拟失败") }),
        )
        awaitIdle()
        val record = runner.tasks.value.first { it.id == id }
        assertTrue(record.phase is TaskPhase.Failed, "抛异常要收成失败，别打穿到作用域")
        assertEquals("模拟失败", (record.phase as TaskPhase.Failed).reason.message)
        assertNotNull(runner.start(spec("boom") { Outcome.Ok(Unit) }), "异常退出后槽位不能泄漏")
    }

    @Test
    fun `返 Failed 与抛异常等价，原因都带得出来`() = runBlocking<Unit> {
        val id = assertNotNull(
            runner.start(
                spec("failed") {
                    Outcome.Failed(FailureReason(stage = "下载", message = "连不上", hint = "换个镜像试试"))
                },
            ),
        )
        awaitIdle()
        val reason = (runner.tasks.value.first { it.id == id }.phase as TaskPhase.Failed).reason
        assertEquals("下载", reason.stage)
        assertEquals("连不上", reason.message)
        assertEquals("换个镜像试试", reason.hint)
    }

    @Test
    fun `进终态之后可以抹掉，还在跑的不许抹`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        val id = assertNotNull(runner.start(spec("dismiss") { gate.await(); Outcome.Ok(Unit) }))
        runner.dismiss(id)
        assertEquals(1, runner.tasks.value.size, "还在跑的不许从列表里抹掉")

        gate.complete(Unit)
        awaitIdle()
        runner.dismiss(id)
        assertEquals(emptyList(), runner.tasks.value, "结束之后可以抹掉")
    }

    @Test
    fun `不占槽位的准备动作不算并发名额`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        var prepared = false
        assertNotNull(runner.start(spec("modpack") { gate.await(); Outcome.Ok(Unit) }))
        val prepare = runner.backstage { prepared = true }
        prepare.join()
        assertTrue(prepared, "槽位满了，准备动作仍然要能跑（否则选完文件连预览都出不来）")
        assertEquals(listOf("modpack"), runner.tasks.value.map { it.key }, "准备动作不许出现在任务列表里")
        gate.complete(Unit)
        awaitIdle()
    }

    @Test
    fun `取消之后重开同一个槽位，只留新的那一条记录`() = runBlocking<Unit> {
        runner.setParallelLimit(2)
        val first = CompletableDeferred<Unit>()
        val firstId = assertNotNull(runner.start(spec("x") { first.await(); Outcome.Ok(Unit) }))
        runner.cancel(firstId)
        awaitIdle()
        assertEquals(TaskPhase.Cancelled, runner.tasks.value.first { it.id == firstId }.phase)

        val second = CompletableDeferred<Unit>()
        val secondId = assertNotNull(runner.start(spec("x") { second.await(); Outcome.Ok(Unit) }), "同一个 key 收尾后应当能再开")
        assertTrue(secondId.value > firstId.value, "每次开都是新的一条记录")
        assertEquals(1, runner.tasks.value.count { it.key == "x" && it.running }, "在跑的只该有新的那一条")
        second.complete(Unit)
        awaitIdle()
    }

    @Test
    fun `失败任务记进最近失败，带步骤原因异常与建议`() = runBlocking<Unit> {
        assertNotNull(
            runner.start(
                spec("fail-log", kind = TaskKind.ONE_CLICK, title = "装 1.21") {
                    Outcome.Failed(
                        FailureReason(
                            stage = "下载",
                            message = "连不上",
                            cause = IllegalStateException("socket down"),
                            hint = "换个镜像试试",
                        ),
                    )
                },
            ),
        )
        awaitIdle()
        val failure = runner.recentFailures.value.single()
        assertEquals(TaskKind.ONE_CLICK, failure.kind)
        assertEquals("装 1.21", failure.title)
        assertEquals("下载", failure.stage)
        assertEquals("连不上", failure.message)
        assertTrue(failure.cause.orEmpty().contains("IllegalStateException"), failure.cause.orEmpty())
        assertTrue(failure.cause.orEmpty().contains("socket down"), failure.cause.orEmpty())
        assertEquals("换个镜像试试", failure.hint)
        assertTrue(failure.atMillis > 0L)
    }

    @Test
    fun `抛异常的任务也记进最近失败，异常类名带得出来`() = runBlocking<Unit> {
        assertNotNull(runner.start(spec("throw-log") { throw IllegalStateException("模拟失败") }))
        awaitIdle()
        val failure = runner.recentFailures.value.single()
        assertEquals("模拟失败", failure.message)
        assertTrue(failure.cause.orEmpty().contains("IllegalStateException"), failure.cause.orEmpty())
    }

    @Test
    fun `成功与取消不进最近失败，dismiss 也不清失败记录`() = runBlocking<Unit> {
        val okId = assertNotNull(runner.start(spec("ok-log") { Outcome.Ok(Unit) }))
        awaitIdle()
        val gate = CompletableDeferred<Unit>()
        val cancelId = assertNotNull(runner.start(spec("cancel-log") { gate.await(); Outcome.Ok(Unit) }))
        runner.cancel(cancelId)
        awaitIdle()
        assertTrue(runner.recentFailures.value.isEmpty(), "成功与取消都不该记成失败")

        val failId = assertNotNull(
            runner.start(spec("fail-dismiss") { Outcome.Failed(FailureReason("下载", "连不上")) }),
        )
        awaitIdle()
        runner.dismiss(failId)
        runner.dismiss(okId)
        assertEquals(1, runner.recentFailures.value.size, "点知道了只摘任务行，不丢失败摘要")
    }

    @Test
    fun `最近失败最多留五条，最旧的挤出去`() = runBlocking<Unit> {
        for (i in 1..6) {
            assertNotNull(
                runner.start(spec("fail-$i") { Outcome.Failed(FailureReason(stage = "下载", message = "错 $i")) }),
                "第 $i 条失败任务要能启动",
            )
            awaitIdle()
        }
        assertEquals(listOf("错 2", "错 3", "错 4", "错 5", "错 6"), runner.recentFailures.value.map { it.message })
    }

    @Test
    fun `外部上报的失败进最近失败且只留最近五条`() = runBlocking<Unit> {
        for (i in 1..6) {
            runner.recordFailure(
                TaskFailure(
                    kind = TaskKind.JAVA,
                    title = "Java $i",
                    stage = "下载",
                    message = "外部错 $i",
                    cause = "java.io.IOException: 断了",
                    hint = "重试",
                    atMillis = 1_700_000_000_000L + i,
                ),
            )
        }
        val kept = runner.recentFailures.value
        assertEquals(listOf("外部错 2", "外部错 3", "外部错 4", "外部错 5", "外部错 6"), kept.map { it.message })
        assertEquals(TaskKind.JAVA, kept.last().kind)
        assertEquals("Java 6", kept.last().title)
        assertEquals("java.io.IOException: 断了", kept.last().cause)
        assertEquals("重试", kept.last().hint)
    }

    @Test
    fun `取消后吞掉取消返回成功，终态仍是已取消`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        val id = assertNotNull(
            runner.start(
                spec("late-ok") {
                    try {
                        gate.await()
                    } catch (e: CancellationException) {
                        // 任务方吞掉取消，照样返回成功。
                    }
                    Outcome.Ok(Unit)
                },
            ),
        )
        withTimeout(5_000) {
            runner.tasks.first { list -> list.any { it.id == id && it.phase is TaskPhase.Running } }
        }
        runner.cancel(id)
        awaitIdle()
        assertEquals(
            TaskPhase.Cancelled,
            runner.tasks.value.first { it.id == id }.phase,
            "取消是终态，迟到的成功不能改写它",
        )
        assertTrue(runner.recentFailures.value.isEmpty(), "成功不该记进失败")
    }

    @Test
    fun `取消后返回失败，终态仍是已取消且不进最近失败`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        val id = assertNotNull(
            runner.start(
                spec("late-fail") {
                    try {
                        gate.await()
                    } catch (e: CancellationException) {
                        // 任务方没把取消继续抛出去，而是返回自己的失败结论。
                    }
                    Outcome.Failed(FailureReason("下载", "迟到的失败"))
                },
            ),
        )
        withTimeout(5_000) {
            runner.tasks.first { list -> list.any { it.id == id && it.phase is TaskPhase.Running } }
        }
        runner.cancel(id)
        awaitIdle()
        assertEquals(
            TaskPhase.Cancelled,
            runner.tasks.value.first { it.id == id }.phase,
            "取消是终态，迟到的失败不能改写它",
        )
        assertTrue(runner.recentFailures.value.isEmpty(), "已经取消的任务不该进最近失败")
    }

    @Test
    fun `取消并 dismiss 后迟到的失败不进最近失败`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        val allowLateOutcome = CountDownLatch(1)
        val id = assertNotNull(
            runner.start(
                spec("late-fail-dismissed") {
                    try {
                        gate.await()
                    } catch (e: CancellationException) {
                        // 取消已被吞掉；阻塞住这段非挂起收尾，用户可以把任务行 dismiss 掉。
                        allowLateOutcome.await()
                    }
                    Outcome.Failed(FailureReason("下载", "迟到的失败"))
                },
            ),
        )
        withTimeout(5_000) {
            runner.tasks.first { list -> list.any { it.id == id && it.phase is TaskPhase.Running } }
        }
        runner.cancel(id)
        runner.dismiss(id)
        try {
            assertTrue(runner.tasks.value.none { it.id == id }, "取消后用户可以把任务行摘掉")
            assertTrue(runner.isBusy("late-fail-dismissed"), "协程还没收尾时槽位仍被占着")
        } finally {
            allowLateOutcome.countDown()
        }
        withTimeout(5_000) {
            while (runner.isBusy("late-fail-dismissed")) delay(5)
        }
        assertTrue(runner.recentFailures.value.isEmpty(), "已经取消并摘掉的任务不该进最近失败")
    }

    @Test
    fun `backstage 抛异常记入最近失败且不打穿作用域`() = runBlocking<Unit> {
        val uncaught = mutableListOf<Throwable>()
        val scope = CoroutineScope(
            SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e ->
                synchronized(uncaught) { uncaught.add(e) }
            },
        )
        val isolated = DefaultTaskRunner(scope = scope, now = { 1_700_000_000_000L })
        try {
            val job = isolated.backstage { throw IllegalStateException("后台炸了") }
            withTimeout(5_000) { job.join() }
            assertTrue(synchronized(uncaught) { uncaught.isEmpty() }, "异常不该打穿到作用域处理器：" + uncaught)
            val failure = isolated.recentFailures.value.singleOrNull() ?: throw AssertionError("后台异常要记进最近失败")
            assertEquals(TaskKind.OTHER, failure.kind)
            assertEquals("后台任务", failure.title)
            assertEquals("后台任务", failure.stage)
            assertEquals("后台炸了", failure.message)
            assertTrue(failure.cause.orEmpty().contains("IllegalStateException"), "异常类名要带出来，实际 " + failure.cause)
            assertTrue(failure.cause.orEmpty().contains("后台炸了"), "异常消息要带出来，实际 " + failure.cause)
            assertEquals(1_700_000_000_000L, failure.atMillis)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `backstage 取消不记失败`() = runBlocking<Unit> {
        val job = runner.backstage { awaitCancellation() }
        yield()
        job.cancel()
        withTimeout(5_000) { job.join() }
        assertTrue(runner.recentFailures.value.isEmpty(), "取消不算失败")
    }

    @Test
    fun `cancelAll 和 cancel 一样立刻标取消，吞掉取消返成功也不改写`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        val id = assertNotNull(
            runner.start(
                spec("cancel-all-late-ok") {
                    try {
                        gate.await()
                    } catch (e: CancellationException) {
                        // 任务方吞掉取消照样返回成功。
                    }
                    Outcome.Ok(Unit)
                },
            ),
        )
        withTimeout(5_000) {
            runner.tasks.first { list -> list.any { it.id == id && it.phase is TaskPhase.Running } }
        }
        runner.cancelAll()
        assertEquals(
            TaskPhase.Cancelled,
            runner.tasks.value.first { it.id == id }.phase,
            "cancelAll 要像 cancel 一样立刻把快照标成已取消",
        )
        awaitIdle()
        assertEquals(
            TaskPhase.Cancelled,
            runner.tasks.value.first { it.id == id }.phase,
            "取消后迟到的成功不能改写终态",
        )
        assertTrue(runner.recentFailures.value.isEmpty(), "取消不算失败")
    }

    @Test
    fun `cancel 先标取消再取消协程，同步吞取消返回成功也不会写成 Done`() = runBlocking<Unit> {
        val unconfined = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val isolated = DefaultTaskRunner(scope = unconfined, initialParallelLimit = 1)
        try {
            val id = assertNotNull(
                isolated.start(
                    spec("cancel-unconfined-ok") {
                        try {
                            awaitCancellation()
                        } catch (e: CancellationException) {
                            // 在 Unconfined 上，job.cancel() 会同步跑完这里并返回成功。
                        }
                        Outcome.Ok(Unit)
                    },
                ),
            )
            withTimeout(5_000) {
                isolated.tasks.first { list -> list.any { it.id == id && it.phase is TaskPhase.Running } }
            }
            isolated.cancel(id)
            assertEquals(
                TaskPhase.Cancelled,
                isolated.tasks.value.first { it.id == id }.phase,
                "取消必须先于协程恢复落到快照上",
            )
        } finally {
            unconfined.cancel()
        }
    }

    @Test
    fun `replaceRecentFailures 只保留最近五条`() {
        runner.replaceRecentFailures(
            (1..7).map { i ->
                TaskFailure(kind = TaskKind.OTHER, title = "T$i", stage = "S", message = "外部 $i", atMillis = i.toLong())
            },
        )
        assertEquals(
            listOf("外部 3", "外部 4", "外部 5", "外部 6", "外部 7"),
            runner.recentFailures.value.map { it.message },
        )
    }
}
