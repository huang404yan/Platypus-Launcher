package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.DownloadSource
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.install.InstallOutcome
import io.github.huang404yan.platypus.core.engine.install.InstallStep
import io.github.huang404yan.platypus.core.engine.install.LoaderChoice
import io.github.huang404yan.platypus.core.engine.install.StepProgress
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.task.TaskCenter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * 一键安装多任务并发：每次点「一键安装」都新开一个 job，各自独立状态、独立 TaskCenter key。
 * 全部通过 public/internal API 驱动（start / retry / cancel / jobs / TaskCenter），不摸反射。
 */
class OneClickMultiJobTest {

    private lateinit var root: File

    @BeforeTest
    fun setUp() = runBlocking<Unit> {
        TaskCenter.parallelLimit = 3
        OneClickRunner.clear()
        TaskCenter.cancelAll()
        awaitIdle()
        root = createTempDirectory("platypus-multi-").toFile()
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

    /** 一个由测试握住结果的安装器：先报一条进度，再等 [gate] 给结果。 */
    private fun holding(
        gate: CompletableDeferred<Outcome<InstallOutcome>>,
        detail: String? = null,
        done: Long = 1L,
        total: Long = 10L,
        calls: MutableList<OneClickRequest>? = null,
        onCancelled: (() -> Unit)? = null,
    ): OneClickInstallExecutor = object : OneClickInstallExecutor {
        override suspend fun install(
            request: OneClickRequest,
            onStep: (StepProgress) -> Unit,
        ): Outcome<InstallOutcome> {
            calls?.add(request)
            if (detail != null) {
                onStep(StepProgress(InstallStep.DOWNLOADING, detail, done = done, total = total))
            }
            return try {
                gate.await()
            } catch (e: CancellationException) {
                onCancelled?.invoke()
                throw e
            }
        }
    }

    @Test
    fun `一个在跑时再 start 会新增 job 且状态彼此独立`() = runBlocking<Unit> {
        val gateA = CompletableDeferred<Outcome<InstallOutcome>>()
        val gateB = CompletableDeferred<Outcome<InstallOutcome>>()
        val idA = OneClickRunner.start(
            OneClickTestFixtures.request(root, versionId = "26.4.1"),
            holding(gateA, detail = "A 的进度", done = 1L, total = 10L),
        )
        assertNotNull(idA, "第一件应当拿到槽位")
        val idB = OneClickRunner.start(
            OneClickTestFixtures.request(root, versionId = "26.4.2"),
            holding(gateB, detail = "B 的进度", done = 5L, total = 10L),
        )
        assertNotNull(idB, "A 还在跑时再点一键安装应新开一个 job，而不是等 A 结束")
        assertTrue(idA != idB, "两个 job 的 id 必须不同")

        withTimeout(5_000) {
            OneClickRunner.jobs.first { list ->
                val a = list.firstOrNull { it.id == idA }
                val b = list.firstOrNull { it.id == idB }
                a != null && b != null &&
                    a.state.progress?.detail == "A 的进度" && b.state.progress?.detail == "B 的进度"
            }
        }
        val jobA = OneClickRunner.job(idA)!!
        val jobB = OneClickRunner.job(idB)!!
        assertTrue(jobA.state.phase is InstallPhase.Running)
        assertTrue(jobB.state.phase is InstallPhase.Running)
        assertEquals(1L, jobA.state.progress?.done)
        assertEquals(5L, jobB.state.progress?.done)
        assertEquals(UiStringsZhCn.installTaskTitle("26.4.1"), jobA.title)
        assertEquals(UiStringsZhCn.installTaskTitle("26.4.2"), jobB.title)
        assertTrue(jobA.taskKey != jobB.taskKey, "每个 job 的 TaskCenter key 必须唯一")

        // A 的进度继续往前跑，不该改到 B 的进度上。
        OneClickRunner.onStep(
            idA,
            StepProgress(InstallStep.DOWNLOADING, "A 又前进了一点", done = 9L, total = 10L),
            System.currentTimeMillis(),
        )
        assertEquals(9L, OneClickRunner.job(idA)!!.state.progress?.done)
        assertEquals(5L, OneClickRunner.job(idB)!!.state.progress?.done, "A 的进度不该影响 B")
        assertEquals("B 的进度", OneClickRunner.job(idB)!!.state.progress?.detail)

        val running = TaskCenter.running()
        val taskA = running.firstOrNull { it.key == jobA.taskKey }
        val taskB = running.firstOrNull { it.key == jobB.taskKey }
        assertNotNull(taskA, "A 应出现在 TaskCenter 的运行中列表")
        assertNotNull(taskB, "B 应出现在 TaskCenter 的运行中列表")
        assertEquals(TaskKind.ONE_CLICK, taskA.kind, "每个 job 在 TaskCenter 里仍算 ONE_CLICK")
        assertEquals(TaskKind.ONE_CLICK, taskB.kind, "每个 job 在 TaskCenter 里仍算 ONE_CLICK")
        assertEquals(UiStringsZhCn.installTaskTitle("26.4.1"), taskA.title)
        assertEquals(UiStringsZhCn.installTaskTitle("26.4.2"), taskB.title)

        gateA.complete(OneClickTestFixtures.failed("A 失败"))
        gateB.complete(OneClickTestFixtures.failed("B 失败"))
        awaitIdle()
        OneClickRunner.clear()
    }

    @Test
    fun `取消 A 不影响 B`() = runBlocking<Unit> {
        val gateA = CompletableDeferred<Outcome<InstallOutcome>>()
        val gateB = CompletableDeferred<Outcome<InstallOutcome>>()
        val aCancelled = AtomicBoolean(false)
        val bCancelled = AtomicBoolean(false)
        val idA = OneClickRunner.start(
            OneClickTestFixtures.request(root, versionId = "26.4.1"),
            holding(gateA, detail = "A 的进度", onCancelled = { aCancelled.set(true) }),
        )!!
        val idB = OneClickRunner.start(
            OneClickTestFixtures.request(root, versionId = "26.4.2"),
            holding(gateB, detail = "B 的进度", onCancelled = { bCancelled.set(true) }),
        )!!
        withTimeout(5_000) {
            OneClickRunner.jobs.first { list ->
                list.any { it.id == idA && it.state.progress != null } &&
                    list.any { it.id == idB && it.state.progress != null }
            }
        }
        val keyA = OneClickRunner.job(idA)!!.taskKey
        val keyB = OneClickRunner.job(idB)!!.taskKey

        OneClickRunner.cancel(idA)

        assertNull(OneClickRunner.job(idA), "取消 A 后 A 的卡应当消失")
        val jobB = OneClickRunner.job(idB)
        assertNotNull(jobB, "取消 A 不该把 B 的卡也收掉")
        assertTrue(jobB.state.phase is InstallPhase.Running, "B 应当还在跑")
        withTimeout(5_000) { while (!aCancelled.get()) delay(5) }
        assertTrue(aCancelled.get(), "A 的协程应当被取消")
        assertFalse(bCancelled.get(), "取消 A 不该掐掉 B 的协程")
        assertTrue(gateB.isActive, "B 的等待还应当活着")
        assertTrue(TaskCenter.isBusy(keyB), "B 的槽位应当还在")
        withTimeout(5_000) {
            TaskCenter.tasks.first { list -> list.none { it.running && it.key == keyA } }
        }
        assertTrue(TaskCenter.running().any { it.key == keyB && it.kind == TaskKind.ONE_CLICK }, "B 仍在 TaskCenter 运行列表里")

        gateB.complete(OneClickTestFixtures.failed("B 失败"))
        awaitIdle()
        OneClickRunner.clear()
    }

    @Test
    fun `A 完成 B 仍在跑`() = runBlocking<Unit> {
        val gateA = CompletableDeferred<Outcome<InstallOutcome>>()
        val gateB = CompletableDeferred<Outcome<InstallOutcome>>()
        val idA = OneClickRunner.start(
            OneClickTestFixtures.request(root, versionId = "26.4.1"),
            holding(gateA, detail = "A 的进度"),
        )!!
        val idB = OneClickRunner.start(
            OneClickTestFixtures.request(root, versionId = "26.4.2"),
            holding(gateB, detail = "B 的进度"),
        )!!
        withTimeout(5_000) {
            OneClickRunner.jobs.first { list ->
                list.any { it.id == idA && it.state.progress != null } &&
                    list.any { it.id == idB && it.state.progress != null }
            }
        }
        val keyB = OneClickRunner.job(idB)!!.taskKey
        gateA.complete(OneClickTestFixtures.success("26.4.1"))
        withTimeout(5_000) {
            OneClickRunner.jobs.first { list ->
                list.any { it.id == idA && it.state.phase is InstallPhase.Finished }
            }
        }
        val jobA = OneClickRunner.job(idA)!!
        assertTrue(jobA.state.finishedAtMillis > 0L, "A 的完成时刻要记在自己的状态里")
        assertEquals(InstallStep.DONE, jobA.state.currentStep)
        val phaseA = jobA.state.phase
        assertTrue(phaseA is InstallPhase.Finished, "A 应当已装完")
        assertEquals("26.4.1", phaseA.outcome.instance.gameVersion)

        val jobB = OneClickRunner.job(idB)
        assertNotNull(jobB, "A 完成不该把 B 的卡弄丢")
        val phaseB = jobB.state.phase
        assertFalse(phaseB is InstallPhase.Finished, "B 不该跟着 A 一起完成")
        assertTrue(phaseB is InstallPhase.Running, "A 完成时 B 仍应当还在跑")
        assertTrue(TaskCenter.isBusy(keyB), "B 的槽位应当还在")
        assertTrue(TaskCenter.running().any { it.key == keyB }, "B 仍在 TaskCenter 运行列表里")

        gateB.complete(OneClickTestFixtures.failed("B 失败"))
        awaitIdle()
        OneClickRunner.clear()
    }

    @Test
    fun `A 失败后重试带原参数发起`() = runBlocking<Unit> {
        val calls = CopyOnWriteArrayList<OneClickRequest>()
        val first = CompletableDeferred<Outcome<InstallOutcome>>()
        first.complete(OneClickTestFixtures.failed("第一次失败"))
        val secondGate = CompletableDeferred<Outcome<InstallOutcome>>()
        val executor = object : OneClickInstallExecutor {
            override suspend fun install(
                request: OneClickRequest,
                onStep: (StepProgress) -> Unit,
            ): Outcome<InstallOutcome> {
                calls.add(request)
                return if (calls.size == 1) first.await() else secondGate.await()
            }
        }
        val original = OneClickTestFixtures.request(
            root,
            versionId = "26.4.1",
            loader = LoaderChoice.Fabric("0.16.0"),
            memoryMb = 4096,
            preferences = DownloadPreferences(source = DownloadSource.AUTO),
        )
        val jobId = OneClickRunner.start(original, executor)!!
        withTimeout(5_000) {
            OneClickRunner.jobs.first { list ->
                list.any { it.id == jobId && it.state.phase is InstallPhase.Failed }
            }
        }
        awaitIdle()
        // 发起之后表单（页面）上的值换成别的版本，甚至共享偏好也被改掉：重试仍要用当初那份参数。
        val callerPrefs = original.preferences
        callerPrefs.source = DownloadSource.MIRROR
        OneClickTestFixtures.request(root, versionId = "99.9.9", loader = LoaderChoice.Vanilla, memoryMb = 512)

        assertTrue(OneClickRunner.retry(jobId), "失败卡重试应当能重新占上槽位")
        withTimeout(5_000) {
            OneClickRunner.jobs.first { list ->
                val job = list.firstOrNull { it.id == jobId }
                job != null && job.state.phase is InstallPhase.Running && job.state.attempt == 2
            }
        }
        assertEquals(2, calls.size, "重试要真的再调一次安装器")
        val retried = calls[1]
        assertEquals("26.4.1", retried.versionId, "重试必须用当初的版本，而不是表单现在的值")
        assertEquals(original.gameDir, retried.gameDir, "重试必须用当初的游戏目录")
        assertEquals(LoaderChoice.Fabric("0.16.0"), retried.loader, "重试必须用当初的加载器")
        assertEquals(4096, retried.memoryMb, "重试必须用当初的内存设置")
        assertEquals(DownloadSource.AUTO, retried.preferences.source, "每个 job 的下载偏好是独立的快照，不受共享偏好后续改动影响")
        assertSame(NoJavaRuntimes, retried.javaRuntimes)
        assertSame(NoInstances, retried.instances)
        assertEquals(UiStringsZhCn, retried.strings)

        secondGate.complete(OneClickTestFixtures.failed("第二次失败"))
        awaitIdle()
        OneClickRunner.clear()
    }

    @Test
    fun `3 秒清理按各自 finishedAtMillis`() = runBlocking<Unit> {
        val gateA = CompletableDeferred<Outcome<InstallOutcome>>()
        val gateB = CompletableDeferred<Outcome<InstallOutcome>>()
        val idA = OneClickRunner.start(
            OneClickTestFixtures.request(root, versionId = "26.4.1"),
            holding(gateA, detail = "A 的进度"),
        )!!
        val idB = OneClickRunner.start(
            OneClickTestFixtures.request(root, versionId = "26.4.2"),
            holding(gateB, detail = "B 的进度"),
        )!!
        withTimeout(5_000) {
            OneClickRunner.jobs.first { list ->
                list.any { it.id == idA && it.state.progress != null } &&
                    list.any { it.id == idB && it.state.progress != null }
            }
        }
        gateA.complete(OneClickTestFixtures.success("26.4.1"))
        withTimeout(5_000) {
            OneClickRunner.jobs.first { list ->
                list.any { it.id == idA && it.state.phase is InstallPhase.Finished }
            }
        }
        val finishedAtA = OneClickRunner.job(idA)!!.state.finishedAtMillis
        assertNotNull(OneClickRunner.job(idA), "刚装完的 3 秒内完成卡应当还在")
        // 等 A 自己的 3 秒到点：卡连同步骤清单一起消失，正在跑的 B 不受影响。
        withTimeout(8_000) {
            OneClickRunner.jobs.first { list -> list.none { it.id == idA } }
        }
        val heldA = System.currentTimeMillis() - finishedAtA
        assertTrue(heldA >= 2_000L, "完成卡不能瞬间消失，要按 finishedAtMillis 停满 3 秒（实际 " + heldA + "ms）")
        val jobB = OneClickRunner.job(idB)
        assertNotNull(jobB, "清理 A 不能把还在跑的 B 一起清掉")
        assertTrue(jobB.state.phase is InstallPhase.Running, "B 仍应当在跑")

        // B 晚于 A 完成：它按自己的 finishedAtMillis 重新等 3 秒，不沿用 A 的计时。
        gateB.complete(OneClickTestFixtures.success("26.4.2"))
        withTimeout(5_000) {
            OneClickRunner.jobs.first { list ->
                list.any { it.id == idB && it.state.phase is InstallPhase.Finished }
            }
        }
        val finishedAtB = OneClickRunner.job(idB)!!.state.finishedAtMillis
        assertTrue(finishedAtB > finishedAtA, "B 的 finishedAtMillis 是自己的完成时刻")
        assertNotNull(OneClickRunner.job(idB), "B 刚装完时完成卡应当还在")
        withTimeout(8_000) {
            OneClickRunner.jobs.first { list -> list.none { it.id == idB } }
        }
        val heldB = System.currentTimeMillis() - finishedAtB
        assertTrue(heldB >= 2_000L, "B 的完成卡也要按它自己的 finishedAtMillis 停满 3 秒（实际 " + heldB + "ms）")
    }

    @Test
    fun `从 TaskCenter 取消对应 job 的 key 只取消该 job`() = runBlocking<Unit> {
        val gateA = CompletableDeferred<Outcome<InstallOutcome>>()
        val gateB = CompletableDeferred<Outcome<InstallOutcome>>()
        val aCancelled = AtomicBoolean(false)
        val bCancelled = AtomicBoolean(false)
        val idA = OneClickRunner.start(
            OneClickTestFixtures.request(root, versionId = "26.4.1"),
            holding(gateA, detail = "A 的进度", onCancelled = { aCancelled.set(true) }),
        )!!
        val idB = OneClickRunner.start(
            OneClickTestFixtures.request(root, versionId = "26.4.2"),
            holding(gateB, detail = "B 的进度", onCancelled = { bCancelled.set(true) }),
        )!!
        withTimeout(5_000) {
            OneClickRunner.jobs.first { list ->
                list.any { it.id == idA && it.state.progress != null } &&
                    list.any { it.id == idB && it.state.progress != null }
            }
        }
        val keyB = OneClickRunner.job(idB)!!.taskKey
        TaskCenter.cancel(keyB)
        withTimeout(5_000) {
            OneClickRunner.jobs.first { list -> list.none { it.id == idB } }
        }
        assertNull(OneClickRunner.job(idB), "取消 B 的 key 后 B 的卡应当被收掉")
        assertNotNull(OneClickRunner.job(idA), "取消 B 不该动 A")
        assertTrue(OneClickRunner.job(idA)!!.state.phase is InstallPhase.Running, "A 应当还在跑")
        withTimeout(5_000) { while (!bCancelled.get()) delay(5) }
        assertTrue(bCancelled.get(), "B 的协程应当被取消")
        assertFalse(aCancelled.get(), "取消 B 不该掐掉 A 的协程")
        assertTrue(gateA.isActive, "A 的等待还应当活着")
        assertTrue(TaskCenter.running().any { it.key == OneClickRunner.job(idA)!!.taskKey }, "A 仍在 TaskCenter 运行列表里")

        gateA.complete(OneClickTestFixtures.failed("A 失败"))
        awaitIdle()
        OneClickRunner.clear()
    }

    @Test
    fun `达到并发上限后 start 返回 null 且不新增 job`() = runBlocking<Unit> {
        TaskCenter.parallelLimit = 1
        val gateA = CompletableDeferred<Outcome<InstallOutcome>>()
        val idA = OneClickRunner.start(
            OneClickTestFixtures.request(root, versionId = "26.4.1"),
            holding(gateA, detail = "A 的进度"),
        )
        assertNotNull(idA, "上限 1，第一件应当拿到槽位")
        withTimeout(5_000) {
            OneClickRunner.jobs.first { list -> list.any { it.id == idA && it.state.progress != null } }
        }
        val beforeTasks = TaskCenter.running().map { it.key }
        val idB = OneClickRunner.start(
            OneClickTestFixtures.request(root, versionId = "26.4.2"),
            holding(CompletableDeferred(OneClickTestFixtures.failed()), detail = "B 的进度"),
        )
        assertNull(idB, "并发槽位满时 start 必须返回 null（页面据此显示 INSTALL_BUSY_HINT）")
        assertEquals(1, OneClickRunner.jobs.value.size, "被拒的 start 不许在任务区里留下空 job")
        assertEquals(beforeTasks, TaskCenter.running().map { it.key }, "被拒的 start 不许往 TaskCenter 里加任务")
        assertTrue(OneClickRunner.job(idA)!!.state.phase is InstallPhase.Running, "A 不受被拒影响")

        gateA.complete(OneClickTestFixtures.failed("A 失败"))
        awaitIdle()
        OneClickRunner.clear()
    }

    @Test
    fun `刚创建就被 TaskCenter 取消也能收掉任务卡`() = runBlocking<Unit> {
        // 不等协程体跑起来就取消：协程体可能根本没机会走 catch，卡也不能永远挂在 Running。
        val gate = CompletableDeferred<Outcome<InstallOutcome>>()
        val jobId = OneClickRunner.start(
            OneClickTestFixtures.request(root, versionId = "26.4.1"),
            holding(gate),
        )!!
        val key = OneClickRunner.job(jobId)!!.taskKey
        TaskCenter.cancel(key)
        withTimeout(5_000) {
            OneClickRunner.jobs.first { list -> list.none { it.id == jobId } }
        }
        assertNull(OneClickRunner.job(jobId), "在 TaskCenter 侧被取消后这张卡应当被收掉")
        awaitIdle()
        assertTrue(TaskCenter.running().none { it.key == key }, "该任务应当已进终态")
        gate.complete(OneClickTestFixtures.failed())
        OneClickRunner.clear()
    }
}
