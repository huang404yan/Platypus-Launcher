package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.install.LoaderChoice
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeService
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.Collections
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

/** 失败后点「重试这一步」必须真的重新进入 Running，不能只改一句提示。 */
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
    fun `失败后重试会重新进入 Running`() = runBlocking<Unit> {
        val root = createTempDirectory("platypus-retry-").toFile()
        File(root, "game/versions").mkdirs()
        val phases = Collections.synchronizedList(mutableListOf<InstallPhase>())
        val collector = launch(Dispatchers.Default) {
            OneClickRunner.state.collect { phases.add(it.phase) }
        }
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
            start()
            withTimeout(10_000) { OneClickRunner.state.first { it.phase is InstallPhase.Failed } }
            withTimeout(5_000) { TaskCenter.tasks.first { list -> list.none { it.running } } }
            val before = phases.size
            start()
            withTimeout(10_000) {
                while (true) {
                    val seen = synchronized(phases) { phases.toList() }
                    if (seen.size > before && seen.drop(before).any { it is InstallPhase.Running }) break
                    delay(5)
                }
            }
            withTimeout(10_000) { OneClickRunner.state.first { it.phase is InstallPhase.Failed } }
            assertTrue(true)
        } finally {
            collector.cancel()
            TaskCenter.cancelAll()
            root.deleteRecursively()
        }
    }

    @Test
    fun `刚看到 Failed 立刻重试也能进入 Running`() = runBlocking<Unit> {
        val root = createTempDirectory("platypus-retry-race-").toFile()
        File(root, "game/versions").mkdirs()
        val phases = Collections.synchronizedList(mutableListOf<InstallPhase>())
        val collector = launch(Dispatchers.Default) {
            OneClickRunner.state.collect { phases.add(it.phase) }
        }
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
            start()
            withTimeout(10_000) { OneClickRunner.state.first { it.phase is InstallPhase.Failed } }
            val before = phases.size
            // 不等 TaskCenter 的完成回调：UI 上重试按钮在 Failed 那一帧就已经能点了。
            start()
            val retryRan = try {
                withTimeout(2_000) {
                    while (true) {
                        val seen = synchronized(phases) { phases.toList() }
                        if (seen.size > before && seen.drop(before).any { it is InstallPhase.Running }) break
                        delay(2)
                    }
                }
                true
            } catch (e: Exception) {
                false
            }
            if (!retryRan) {
                val now = OneClickRunner.state.value
                throw AssertionError("立刻重试没有重新进入 Running：phase=" + now.phase + " message=" + now.message)
            }
            withTimeout(10_000) { OneClickRunner.state.first { it.phase is InstallPhase.Failed } }
        } finally {
            collector.cancel()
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
            start()
            withTimeout(10_000) { OneClickRunner.state.first { it.phase is InstallPhase.Failed } }
            val first = OneClickRunner.state.value
            withTimeout(5_000) { TaskCenter.tasks.first { list -> list.none { it.running } } }
            start()
            withTimeout(10_000) { OneClickRunner.state.first { it.phase is InstallPhase.Failed && it.attempt == first.attempt + 1 } }
            val second = OneClickRunner.state.value
            if (second == first) throw AssertionError("两次失败状态相等，StateFlow 不会发出，Compose 不会重组")
            kotlin.test.assertEquals(first.attempt + 1, second.attempt)
        } finally {
            TaskCenter.cancelAll()
            root.deleteRecursively()
        }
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
