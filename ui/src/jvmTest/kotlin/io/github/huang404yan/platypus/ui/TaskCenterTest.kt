package io.github.huang404yan.platypus.ui

import kotlinx.coroutines.CompletableDeferred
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
 */
class TaskCenterTest {

    @BeforeTest
    fun setUp() = runBlocking {
        TaskCenter.parallelLimit = 1
        TaskCenter.cancelAll()
        awaitIdle()
    }

    @AfterTest
    fun tearDown() = runBlocking {
        TaskCenter.cancelAll()
        awaitIdle()
        TaskCenter.parallelLimit = 1
    }

    private suspend fun awaitIdle() {
        withTimeout(5_000) { TaskCenter.running.first { it.isEmpty() } }
    }

    @Test
    fun `并发上限为 1 时第二件事被拒`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        assertTrue(TaskCenter.open(TaskCenter.ONE_CLICK) { gate.await() }, "第一件应当拿到槽位")
        assertFalse(TaskCenter.open(TaskCenter.MODPACK) { }, "上限是 1，第二件必须被拒")
        assertEquals(listOf(TaskCenter.ONE_CLICK), TaskCenter.running.value)

        gate.complete(Unit)
        awaitIdle()
        assertTrue(TaskCenter.open(TaskCenter.MODPACK) { }, "前一件结束之后应当放行")
    }

    @Test
    fun `同一个 id 跑着时再开也被拒`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        assertTrue(TaskCenter.open("same") { gate.await() })
        assertFalse(TaskCenter.open("same") { }, "同一个槽位不许叠两件事")
        gate.complete(Unit)
        awaitIdle()
    }

    @Test
    fun `上限调到 3 就能同时跑三件`() = runBlocking {
        TaskCenter.parallelLimit = 3
        val gate = CompletableDeferred<Unit>()
        assertTrue(TaskCenter.open("a") { gate.await() })
        assertTrue(TaskCenter.open("b") { gate.await() })
        assertTrue(TaskCenter.open("c") { gate.await() })
        assertFalse(TaskCenter.open("d") { }, "第四件超上限必须被拒")
        assertEquals(listOf("a", "b", "c"), TaskCenter.running.value)
        gate.complete(Unit)
        awaitIdle()
    }

    @Test
    fun `取消之后槽位立刻还回来`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        assertTrue(TaskCenter.open(TaskCenter.SERVER) { gate.await() })
        TaskCenter.cancel(TaskCenter.SERVER)
        awaitIdle()
        assertEquals(emptyList(), TaskCenter.running.value)
        assertTrue(TaskCenter.open(TaskCenter.SERVER) { }, "取消之后同一个槽位应当能再用")
    }

    @Test
    fun `任务自己抛异常也要把槽位还回来`() = runBlocking {
        assertTrue(TaskCenter.open("boom") { throw IllegalStateException("模拟失败") })
        awaitIdle()
        assertEquals(emptyList(), TaskCenter.running.value, "异常退出后槽位不能泄漏")
    }

    @Test
    fun `拿不到槽位时那段活一次都不跑`() = runBlocking {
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
    fun `isBusy 只说这个槽位有没有人`() = runBlocking {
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
    fun `不占槽位的准备动作不算并发名额`() = runBlocking {
        TaskCenter.parallelLimit = 1
        val gate = CompletableDeferred<Unit>()
        var prepared = false
        assertTrue(TaskCenter.open(TaskCenter.MODPACK) { gate.await() })
        val prepare = TaskCenter.launch { prepared = true }
        prepare.join()
        assertTrue(prepared, "槽位满了，准备动作仍然要能跑（否则选完文件连预览都出不来）")
        assertEquals(listOf(TaskCenter.MODPACK), TaskCenter.running.value, "准备动作不许出现在任务列表里")
        gate.complete(Unit)
        awaitIdle()
    }

    @Test
    fun `取消之后重开同一个槽位，只留新的那一条登记`() = runBlocking {
        // cancel 本身不摘登记（摘了的话等待期间它还在写界面状态，就成了「已取消但还在动」），
        // 摘的是协程真正结束时的完成回调 —— 所以取消之后要先等它收尾，同一个 id 才空得出来。
        // 这条钉的是「收尾完之后登记表是干净的、重开也不会留下两条」。
        TaskCenter.parallelLimit = 2
        val first = CompletableDeferred<Unit>()
        assertTrue(TaskCenter.open("x") { first.await() })
        TaskCenter.cancel("x")
        awaitIdle()
        assertEquals(emptyList(), TaskCenter.running.value, "取消之后旧登记要收掉")

        val second = CompletableDeferred<Unit>()
        assertTrue(TaskCenter.open("x") { second.await() }, "同一个 id 收尾后应当能再开")
        assertEquals(listOf("x"), TaskCenter.running.value, "登记表里只该有新的那一条")
        second.complete(Unit)
        awaitIdle()
        assertEquals(emptyList(), TaskCenter.running.value)
    }
}
