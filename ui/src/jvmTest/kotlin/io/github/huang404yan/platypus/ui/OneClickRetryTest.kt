package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.engine.install.InstallOutcome
import io.github.huang404yan.platypus.core.engine.install.InstallStep
import io.github.huang404yan.platypus.core.engine.install.StepProgress
import io.github.huang404yan.platypus.core.engine.task.TaskCenter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 失败卡重试、取消与晚到进度：现在每个 job 各自一套状态，这里不再摸任何反射字段，
 * 全部经由 OneClickRunner 的新 API（jobs / retry / cancel / onStep）驱动。
 */
class OneClickRetryTest {

    private lateinit var root: File

    @BeforeTest
    fun setUp() = runBlocking<Unit> {
        TaskCenter.parallelLimit = 3
        OneClickRunner.clear()
        TaskCenter.cancelAll()
        awaitIdle()
        root = createTempDirectory("platypus-retry-").toFile()
        File(root, "game/versions").mkdirs()
    }

    @AfterTest
    fun tearDown() = runBlocking<Unit> {
        OneClickRunner.clear()
        TaskCenter.cancelAll()
        awaitIdle()
        TaskCenter.parallelLimit = 1
        root.deleteRecursively()
    }

    private suspend fun awaitIdle() {
        withTimeout(5_000) {
            while (true) {
                val list = TaskCenter.tasks.value
                if (list.none { it.running } && list.none { TaskCenter.isBusy(it.key) }) break
                delay(5)
            }
        }
    }

    private fun failing(calls: AtomicInteger, message: String = "第 N 次失败"): OneClickInstallExecutor =
        object : OneClickInstallExecutor {
            override suspend fun install(
                request: OneClickRequest,
                onStep: (StepProgress) -> Unit,
            ): Outcome<InstallOutcome> {
                val n = calls.incrementAndGet()
                return OneClickTestFixtures.failed(message.replace("N", n.toString()))
            }
        }

    @Test
    fun `失败后重试会真正重新跑一遍`() = runBlocking<Unit> {
        val calls = AtomicInteger(0)
        val jobId = OneClickRunner.start(OneClickTestFixtures.request(root), failing(calls))
        assertNotNull(jobId, "并发上限 3，第一件应当能开")
        withTimeout(10_000) {
            OneClickRunner.jobs.first { list ->
                list.any { it.id == jobId && it.state.phase is InstallPhase.Failed }
            }
        }
        awaitIdle()
        val jobBefore = OneClickRunner.job(jobId)!!
        val taskIdsBefore = TaskCenter.tasks.value.map { it.id }.toSet()
        assertTrue(OneClickRunner.retry(jobId), "失败卡应当能重试")
        withTimeout(10_000) {
            OneClickRunner.jobs.first { list ->
                val job = list.firstOrNull { it.id == jobId }
                job != null && job.state.phase is InstallPhase.Failed && job.state.attempt == jobBefore.state.attempt + 1
            }
        }
        awaitIdle()
        assertEquals(2, calls.get(), "重试要真的再跑一遍")
        val newTask = TaskCenter.tasks.value
            .filter { it.id !in taskIdsBefore }
            .lastOrNull { it.key == jobBefore.taskKey }
        assertNotNull(newTask, "重试要启一条新的一键装任务，不能只改提示")
        assertEquals(TaskKind.ONE_CLICK, newTask.kind, "重试的任务种类仍是 ONE_CLICK")
    }

    @Test
    fun `刚看到 Failed 立刻重试也能重新跑一遍`() = runBlocking<Unit> {
        val calls = AtomicInteger(0)
        val jobId = OneClickRunner.start(OneClickTestFixtures.request(root), failing(calls))!!
        withTimeout(10_000) {
            OneClickRunner.jobs.first { list ->
                list.any { it.id == jobId && it.state.phase is InstallPhase.Failed }
            }
        }
        val attemptBefore = OneClickRunner.job(jobId)!!.state.attempt
        val taskIdsBefore = TaskCenter.tasks.value.map { it.id }.toSet()
        // 不等 TaskCenter 的完成回调：UI 上重试按钮在 Failed 那一帧就已经能点了。
        assertTrue(OneClickRunner.retry(jobId), "立刻重试应当占上槽位")
        val retried = try {
            withTimeout(5_000) {
                OneClickRunner.jobs.first { list ->
                    val job = list.firstOrNull { it.id == jobId }
                    job != null && job.state.phase is InstallPhase.Failed && job.state.attempt == attemptBefore + 1
                }
                true
            }
        } catch (e: TimeoutCancellationException) {
            false
        }
        if (!retried) {
            val now = OneClickRunner.job(jobId)?.state
            throw AssertionError("立刻重试没有重新跑一遍：state=" + now)
        }
        awaitIdle()
        assertTrue(
            TaskCenter.tasks.value.any {
                it.id !in taskIdsBefore && it.key == OneClickRunner.job(jobId)!!.taskKey
            },
            "立刻重试也要启一条新的任务",
        )
    }

    @Test
    fun `瞬间重复失败时状态与上次不同，界面才会刷新`() = runBlocking<Unit> {
        val calls = AtomicInteger(0)
        val jobId = OneClickRunner.start(OneClickTestFixtures.request(root), failing(calls, "同一句失败"))!!
        withTimeout(10_000) {
            OneClickRunner.jobs.first { list ->
                list.any { it.id == jobId && it.state.phase is InstallPhase.Failed }
            }
        }
        val first = OneClickRunner.job(jobId)!!.state
        awaitIdle()
        assertTrue(OneClickRunner.retry(jobId))
        withTimeout(10_000) {
            OneClickRunner.jobs.first { list ->
                val job = list.firstOrNull { it.id == jobId }
                job != null && job.state.phase is InstallPhase.Failed && job.state.attempt == first.attempt + 1
            }
        }
        val second = OneClickRunner.job(jobId)!!.state
        if (second == first) throw AssertionError("两次失败状态相等，StateFlow 不会发出，Compose 不会重组")
        assertEquals(first.attempt + 1, second.attempt)
    }

    @Test
    fun `取消之后晚到的进度不会再写回状态`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        val executor = object : OneClickInstallExecutor {
            override suspend fun install(
                request: OneClickRequest,
                onStep: (StepProgress) -> Unit,
            ): Outcome<InstallOutcome> {
                onStep(StepProgress(InstallStep.DOWNLOADING, "进行中", done = 10L, total = 100L))
                gate.await()
                return OneClickTestFixtures.failed()
            }
        }
        val jobId = OneClickRunner.start(OneClickTestFixtures.request(root), executor)!!
        withTimeout(5_000) {
            OneClickRunner.jobs.first { list ->
                list.any { it.id == jobId && it.state.progress != null }
            }
        }
        OneClickRunner.cancel(jobId)
        assertNull(OneClickRunner.job(jobId), "取消后这张卡应当从列表里收掉")
        // 取消时在途的下载回调晚到一拍：不许把这张已经收掉的卡复活，也不许写回任何状态。
        OneClickRunner.onStep(
            jobId,
            StepProgress(InstallStep.DOWNLOADING, "已完成 158 / 5481 个文件", done = 158L, total = 5481L),
            System.currentTimeMillis(),
        )
        assertNull(OneClickRunner.job(jobId), "晚到进度不该把已取消的卡叫回来")
        assertTrue(OneClickRunner.jobs.value.none { it.id == jobId }, "晚到进度不该往列表里写回任何东西")
        gate.complete(Unit)
        awaitIdle()
    }

    @Test
    fun `从任务胶囊侧取消后对应任务卡被收掉`() = runBlocking<Unit> {
        val gate = CompletableDeferred<Unit>()
        val executor = object : OneClickInstallExecutor {
            override suspend fun install(
                request: OneClickRequest,
                onStep: (StepProgress) -> Unit,
            ): Outcome<InstallOutcome> {
                onStep(StepProgress(InstallStep.DOWNLOADING, "进行中", done = 10L, total = 100L))
                gate.await()
                return OneClickTestFixtures.failed()
            }
        }
        val jobId = OneClickRunner.start(OneClickTestFixtures.request(root), executor)!!
        withTimeout(5_000) {
            OneClickRunner.jobs.first { list ->
                list.any { it.id == jobId && it.state.progress != null }
            }
        }
        val key = OneClickRunner.job(jobId)!!.taskKey
        TaskCenter.cancel(key)
        withTimeout(5_000) {
            OneClickRunner.jobs.first { list -> list.none { it.id == jobId } }
        }
        assertNull(OneClickRunner.job(jobId), "从顶栏取消后这张卡不该再留着")
        assertTrue(TaskCenter.running().none { it.key == key }, "对应任务应当已进终态")
        gate.complete(Unit)
        awaitIdle()
    }
}
