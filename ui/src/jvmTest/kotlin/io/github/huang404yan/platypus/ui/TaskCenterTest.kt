package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.task.TaskCenter
import io.github.huang404yan.platypus.core.contract.task.TaskPhase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * TaskCenter 的槽位规则。
 *
 * 这几条钉的是「搬迁前后行为等价」——最要紧的是第一条：并发上限为 1 时，
 * 第二件事必须被拒（老代码就是静默 return），否则一键装与整合包导入会同时往一个
 * 游戏目录里写文件。
 *
 * 2026-11-23 起槽位规则搬进 core 的 DefaultTaskRunner，这里只剩薄壳；
 * 这一份测的是「壳有没有把规矩原样透下去」，runner 自己的细节在
 * `core/src/test/.../core/task/DefaultTaskRunnerTest.kt`。
 */
class TaskCenterTest {

    @BeforeTest
    fun setUp() = runBlocking<Unit> {
        TaskCenter.parallelLimit = 1
        TaskCenter.cancelAll()
        awaitIdle()
    }

    @AfterTest
    fun tearDown() = runBlocking<Unit> {
        TaskCenter.cancelAll()
        awaitIdle()
        TaskCenter.parallelLimit = 1
    }

    private suspend fun awaitIdle() {
        // 取消现在会第一时间把快照标成 Cancelled，但槽位要等协程真正收尾才还。
        // 空闲 = 没有在跑的，也没有还占着槽位的。
        withTimeout(5_000) {
            while (true) {
                val list = TaskCenter.tasks.value
                if (list.none { it.running } && list.none { TaskCenter.isBusy(it.key) }) break
                delay(5)
            }
        }
    }

    private fun runningKeys(): List<String> = TaskCenter.running().map { it.key }

    @Test
    fun `并发上限为 1 时第二件事被拒`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        assertTrue(TaskCenter.open(TaskCenter.ONE_CLICK) { gate.await() }, "第一件应当拿到槽位")
        assertFalse(TaskCenter.open(TaskCenter.MODPACK) { }, "上限是 1，第二件必须被拒")
        assertEquals(listOf(TaskCenter.ONE_CLICK), runningKeys())

        gate.complete(Unit)
        awaitIdle()
        assertTrue(TaskCenter.open(TaskCenter.MODPACK) { }, "前一件结束之后应当放行")
    }

    @Test
    fun `同一个 id 跑着时再开也被拒`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        assertTrue(TaskCenter.open("same") { gate.await() })
        assertFalse(TaskCenter.open("same") { }, "同一个槽位不许叠两件事")
        gate.complete(Unit)
        awaitIdle()
    }

    @Test
    fun `上限调到 3 就能同时跑三件`() = runBlocking<Unit> {
        TaskCenter.parallelLimit = 3
        val gate = CompletableDeferred<Unit>()
        assertTrue(TaskCenter.open("a") { gate.await() })
        assertTrue(TaskCenter.open("b") { gate.await() })
        assertTrue(TaskCenter.open("c") { gate.await() })
        assertFalse(TaskCenter.open("d") { }, "第四件超上限必须被拒")
        assertEquals(listOf("a", "b", "c"), runningKeys())
        gate.complete(Unit)
        awaitIdle()
    }

    @Test
    fun `取消之后槽位立刻还回来`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        assertTrue(TaskCenter.open(TaskCenter.SERVER) { gate.await() })
        TaskCenter.cancel(TaskCenter.SERVER)
        awaitIdle()
        assertEquals(emptyList(), runningKeys())
        assertTrue(TaskCenter.open(TaskCenter.SERVER) { }, "取消之后同一个槽位应当能再用")
    }

    @Test
    fun `任务自己抛异常也要把槽位还回来`() = runBlocking<Unit> {
        assertTrue(TaskCenter.open("boom") { throw IllegalStateException("模拟失败") })
        awaitIdle()
        assertEquals(emptyList(), runningKeys(), "异常退出后槽位不能泄漏")
    }

    @Test
    fun `拿不到槽位时那段活一次都不跑`() = runBlocking<Unit> {
        TaskCenter.parallelLimit = 1
        val gate = CompletableDeferred<Unit>()
        var rejectedRan = 0
        assertTrue(TaskCenter.open("busy") { gate.await() })
        assertFalse(
            TaskCenter.open("rejected") { rejectedRan++ },
            "上限满了必须拒",
        )
        gate.complete(Unit)
        awaitIdle()
        assertEquals(0, rejectedRan, "被拒的块不许被执行（否则等于没拦住）")
    }

    @Test
    fun `isBusy 只说这个槽位有没有人`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        assertFalse(TaskCenter.isBusy(TaskCenter.SERVER))
        assertTrue(TaskCenter.open(TaskCenter.SERVER) { gate.await() })
        assertTrue(TaskCenter.isBusy(TaskCenter.SERVER))
        assertFalse(TaskCenter.isBusy(TaskCenter.MODPACK), "别的槽位不受影响")
        gate.complete(Unit)
        awaitIdle()
        assertFalse(TaskCenter.isBusy(TaskCenter.SERVER))
    }

    @Test
    fun `不占槽位的准备动作不算并发名额`() = runBlocking<Unit> {
        TaskCenter.parallelLimit = 1
        val gate = CompletableDeferred<Unit>()
        var prepared = false
        assertTrue(TaskCenter.open(TaskCenter.MODPACK) { gate.await() })
        val prepare = TaskCenter.launch { prepared = true }
        prepare.join()
        assertTrue(prepared, "槽位满了，准备动作仍然要能跑（否则选完文件连预览都出不来）")
        assertEquals(listOf(TaskCenter.MODPACK), runningKeys(), "准备动作不许出现在任务列表里")
        gate.complete(Unit)
        awaitIdle()
    }

    @Test
    fun `取消之后重开同一个槽位，只留新的那一条登记`() = runBlocking<Unit> {
        // cancel 本身不摘登记（摘了的话等待期间它还在写界面状态，就成了「已取消但还在动」），
        // 摘的是协程真正结束时的完成回调 —— 所以取消之后要先等它收尾，同一个 id 才空得出来。
        // 这条钉的是「收尾完之后登记表是干净的、重开也不会留下两条」。
        TaskCenter.parallelLimit = 2
        val first = CompletableDeferred<Unit>()
        assertTrue(TaskCenter.open("x") { first.await() })
        TaskCenter.cancel("x")
        awaitIdle()
        assertEquals(emptyList(), runningKeys(), "取消之后旧登记要收掉")

        val second = CompletableDeferred<Unit>()
        assertTrue(TaskCenter.open("x") { second.await() }, "同一个 id 收尾后应当能再开")
        assertEquals(listOf("x"), runningKeys(), "登记表里只该有新的那一条")
        second.complete(Unit)
        awaitIdle()
        assertEquals(emptyList(), runningKeys())
    }

    @Test
    fun `标题进了任务列表，没给标题就用种类名`() = runBlocking<Unit> {
        // 顶栏胶囊要显示「是哪几个在跑」，标题就是为此带的；没传的那些调用点（老的四处）
        // 不许变成空白行，退回种类名。
        val gate = CompletableDeferred<Unit>()
        assertTrue(TaskCenter.open(TaskCenter.ONE_CLICK, title = "安装 1.21.4") { gate.await() })
        // 历史列表只增不减：取最新那条才是这次刚开的（前面的测试可能也用过 ONE_CLICK 槽位）。
        val titled = TaskCenter.tasks.value.last { it.key == TaskCenter.ONE_CLICK }
        assertEquals("安装 1.21.4", titled.title)
        gate.complete(Unit)
        awaitIdle()

        val empty = CompletableDeferred<Unit>()
        assertTrue(TaskCenter.open(TaskCenter.MODPACK) { empty.await() })
        val fallback = TaskCenter.tasks.value.first { it.key == TaskCenter.MODPACK }
        assertEquals("整合包", fallback.title, "没给标题时要退回种类名")
        empty.complete(Unit)
        awaitIdle()
    }

    @Test
    fun `取消并删除把这条任务从列表里抹掉`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        assertTrue(TaskCenter.open(TaskCenter.ONE_CLICK, title = "取消并删除用例") { gate.await() })
        val task = TaskCenter.tasks.value.last { it.key == TaskCenter.ONE_CLICK }
        TaskCenter.cancelAndDismiss(task.id)
        assertTrue(
            TaskCenter.tasks.value.none { it.id == task.id },
            "取消并删除之后列表里不该再有这条记录",
        )
        awaitIdle()
        assertFalse(TaskCenter.isBusy(TaskCenter.ONE_CLICK), "取消永远要把槽位还回来")
    }

    @Test
    fun `跑完之后记录留在列表里，是已完成的终态`() = runBlocking<Unit> {
        // 胶囊要显示「是哪几个在跑」，任务卡要显示「刚跑完的是哪件事」——两者都靠历史留在列表里。
        // 抹掉是用户的动作（dismiss），不是自动的。
        assertTrue(TaskCenter.open("history") { })
        withTimeout(5_000) {
            TaskCenter.tasks.first { list -> list.any { it.key == "history" && it.finished } }
        }
        val done = TaskCenter.tasks.value.first { it.key == "history" }
        assertEquals(TaskPhase.Done, done.phase)
        assertTrue(done.finishedAtMillis > 0L, "终态要带结束时刻，卡片按它排先后")
    }
}
