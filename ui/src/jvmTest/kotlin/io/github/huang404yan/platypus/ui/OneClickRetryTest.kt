package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.task.TaskCenter
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.install.InstallStep
import io.github.huang404yan.platypus.core.engine.install.LoaderChoice
import io.github.huang404yan.platypus.core.engine.install.StepProgress
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeService
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * 失败后点「重试这一步」必须真的重新跑一遍（attempt 递增、TaskCenter 启一条新任务），不能只改一句提示。
 * 不断言能采到瞬时的 Running：StateFlow 会合并中间值，CPU 紧时 collector 可能只看到 Failed。
 */
class OneClickRetryTest {

    @BeforeTest
    fun setUp() = runBlocking<Unit> {
        TaskCenter.parallelLimit = 1
        TaskCenter.cancelAll()
        withTimeout(5_000) { TaskCenter.tasks.first { list -> list.none { it.running } } }
    }

    @AfterTest
    fun tearDown() = runBlocking<Unit> {
        TaskCenter.cancelAll()
        withTimeout(5_000) { TaskCenter.tasks.first { list -> list.none { it.running } } }
        TaskCenter.parallelLimit = 1
    }

    @Test
    fun `失败后重试会真正重新跑一遍`() = runBlocking<Unit> {
        val root = createTempDirectory("platypus-retry-").toFile()
        File(root, "game/versions").mkdirs()
        try {
            fun start() = OneClickRunner.start(
                gameDir = File(root, "game").toFsPath(),
                versionId = "",
                memoryMb = Instance.DEFAULT_MEMORY_MB,
                loader = LoaderChoice.Vanilla,
                manifest = null,
                javaRuntimes = NoJava,
                instances = NoInstances,
                strings = UiStringsZhCn,
                preferences = DownloadPreferences(),
            )
            val baseline = OneClickRunner.state.value
            val firstAttempt = if (baseline.phase is InstallPhase.Failed) baseline.attempt + 1 else 1
            start()
            withTimeout(10_000) {
                OneClickRunner.state.first { it.phase is InstallPhase.Failed && it.attempt == firstAttempt }
            }
            withTimeout(5_000) { TaskCenter.tasks.first { list -> list.none { it.running } } }
            val taskIdsBefore = TaskCenter.tasks.value.map { it.id }.toSet()
            start()
            withTimeout(10_000) {
                OneClickRunner.state.first { it.phase is InstallPhase.Failed && it.attempt == firstAttempt + 1 }
            }
            withTimeout(5_000) { TaskCenter.tasks.first { list -> list.none { it.running } } }
            assertTrue(
                TaskCenter.tasks.value.any { it.id !in taskIdsBefore && it.key == TaskCenter.ONE_CLICK },
                "重试要启一条新的一键装任务，不能只改提示",
            )
        } finally {
            TaskCenter.cancelAll()
            root.deleteRecursively()
        }
    }

    @Test
    fun `刚看到 Failed 立刻重试也能重新跑一遍`() = runBlocking<Unit> {
        val root = createTempDirectory("platypus-retry-race-").toFile()
        File(root, "game/versions").mkdirs()
        try {
            fun start() = OneClickRunner.start(
                gameDir = File(root, "game").toFsPath(),
                versionId = "",
                memoryMb = Instance.DEFAULT_MEMORY_MB,
                loader = LoaderChoice.Vanilla,
                manifest = null,
                javaRuntimes = NoJava,
                instances = NoInstances,
                strings = UiStringsZhCn,
                preferences = DownloadPreferences(),
            )
            val baseline = OneClickRunner.state.value
            val firstAttempt = if (baseline.phase is InstallPhase.Failed) baseline.attempt + 1 else 1
            start()
            withTimeout(10_000) {
                OneClickRunner.state.first { it.phase is InstallPhase.Failed && it.attempt == firstAttempt }
            }
            val taskIdsBefore = TaskCenter.tasks.value.map { it.id }.toSet()
            // 不等 TaskCenter 的完成回调：UI 上重试按钮在 Failed 那一帧就已经能点了。
            start()
            val retried = try {
                withTimeout(5_000) {
                    OneClickRunner.state.first { it.phase is InstallPhase.Failed && it.attempt == firstAttempt + 1 }
                    true
                }
            } catch (e: TimeoutCancellationException) {
                false
            }
            if (!retried) {
                val now = OneClickRunner.state.value
                throw AssertionError("立刻重试没有重新跑一遍：phase=" + now.phase + " attempt=" + now.attempt + " message=" + now.message)
            }
            withTimeout(5_000) { TaskCenter.tasks.first { list -> list.none { it.running } } }
            assertTrue(
                TaskCenter.tasks.value.any { it.id !in taskIdsBefore && it.key == TaskCenter.ONE_CLICK },
                "立刻重试也要启一条新的任务",
            )
        } finally {
            TaskCenter.cancelAll()
            root.deleteRecursively()
        }
    }

    @Test
    fun `瞬间重复失败时状态与上次不同，界面才会刷新`() = runBlocking<Unit> {
        val root = createTempDirectory("platypus-retry-attempt-").toFile()
        File(root, "game/versions").mkdirs()
        try {
            fun start() = OneClickRunner.start(
                gameDir = File(root, "game").toFsPath(),
                versionId = "",
                memoryMb = Instance.DEFAULT_MEMORY_MB,
                loader = LoaderChoice.Vanilla,
                manifest = null,
                javaRuntimes = NoJava,
                instances = NoInstances,
                strings = UiStringsZhCn,
                preferences = DownloadPreferences(),
            )
            val before = OneClickRunner.state.value
            val firstAttempt = if (before.phase is InstallPhase.Failed) before.attempt + 1 else 1
            start()
            withTimeout(10_000) {
                OneClickRunner.state.first { it.phase is InstallPhase.Failed && it.attempt == firstAttempt }
            }
            val first = OneClickRunner.state.value
            withTimeout(5_000) { TaskCenter.tasks.first { list -> list.none { it.running } } }
            start()
            withTimeout(10_000) {
                OneClickRunner.state.first { it.phase is InstallPhase.Failed && it.attempt == firstAttempt + 1 }
            }
            val second = OneClickRunner.state.value
            if (second == first) throw AssertionError("两次失败状态相等，StateFlow 不会发出，Compose 不会重组")
            kotlin.test.assertEquals(first.attempt + 1, second.attempt)
        } finally {
            TaskCenter.cancelAll()
            root.deleteRecursively()
        }
    }

    @Test
    fun `取消之后晚到的进度不会再写回状态`() = runBlocking<Unit> {
        val field = OneClickRunner::class.java.getDeclaredField("_state")
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val flow = field.get(OneClickRunner) as kotlinx.coroutines.flow.MutableStateFlow<OneClickState>
        flow.value = OneClickState(phase = InstallPhase.Running, currentStep = InstallStep.DOWNLOADING)
        OneClickRunner.cancel(UiStringsZhCn)
        val afterCancel = OneClickRunner.state.value
        assertTrue(afterCancel.phase is InstallPhase.Idle, "取消后应当是 Idle")
        // 取消时在途的下载回调晚到一拍：不许把「已完成 N / M 个文件」与步骤列表写回去。
        OneClickRunner.onStep(
            StepProgress(InstallStep.DOWNLOADING, "已完成 158 / 5481 个文件", done = 158L, total = 5481L),
            System.currentTimeMillis(),
        )
        val afterLate = OneClickRunner.state.value
        assertTrue(afterLate.phase is InstallPhase.Idle, "晚到进度不该改阶段")
        assertTrue(afterLate.currentStep == InstallStep.IDLE, "晚到进度不该把底部步骤列表叫回来")
        assertTrue(afterLate.progress == null, "晚到进度不该写回 progress")
        kotlin.test.assertEquals(afterCancel.message, afterLate.message, "取消提示不该被进度文案覆盖")
    }

    @Test
    fun `从任务胶囊侧取消后一键装状态也回到 Idle`() = runBlocking<Unit> {
        val field = OneClickRunner::class.java.getDeclaredField("_state")
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val flow = field.get(OneClickRunner) as kotlinx.coroutines.flow.MutableStateFlow<OneClickState>
        flow.value = OneClickState(
            phase = InstallPhase.Running,
            currentStep = InstallStep.DOWNLOADING,
            progress = StepProgress(InstallStep.DOWNLOADING, "已完成 158 / 5481 个文件", done = 158L, total = 5481L),
            message = "已完成 158 / 5481 个文件",
        )
        OneClickRunner.settleCancelled(UiStringsZhCn)
        val s = OneClickRunner.state.value
        assertTrue(s.phase is InstallPhase.Idle, "取消后阶段要回 Idle，否则下载页一直显示正在下载安装")
        assertTrue(s.currentStep == InstallStep.IDLE, "步骤列表要隐藏")
        assertTrue(s.progress == null, "进度要清空")
        kotlin.test.assertEquals(UiStringsZhCn[UiText.INSTALL_CANCELED_NOTE], s.message, "要换成取消说明")
    }

    private object NoJava : JavaRuntimeService {
        override suspend fun detect(): List<JavaRuntime> = emptyList()
        override suspend fun ensure(major: Int, strings: UiStrings, onProgress: (Float) -> Unit): Outcome<JavaRuntime> =
            Outcome.Failed(FailureReason("测试", "不该走到这一步"))
    }

    private object NoInstances : InstanceRepository {
        override suspend fun list(): List<Instance> = emptyList()
        override suspend fun find(id: String): Instance? = null
        override suspend fun save(instance: Instance) = Unit
        override suspend fun remove(id: String) = Unit
    }
}
