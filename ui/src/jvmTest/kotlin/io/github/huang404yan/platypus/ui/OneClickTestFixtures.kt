package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.DownloadReport
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.install.InstallOutcome
import io.github.huang404yan.platypus.core.engine.install.LoaderChoice
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeService
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File

/** 多 job 测试共用的小夹具：不碰网络、不碰真实安装器，只经由 OneClickInstallExecutor 这个口子驱动。 */
internal object OneClickTestFixtures {

    fun request(
        root: File,
        versionId: String = "26.4.1",
        loader: LoaderChoice = LoaderChoice.Vanilla,
        memoryMb: Int = Instance.DEFAULT_MEMORY_MB,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
    ): OneClickRequest = OneClickRequest(
        gameDir = File(root, "game").toFsPath(),
        versionId = versionId,
        memoryMb = memoryMb,
        loader = loader,
        manifest = null,
        javaRuntimes = NoJavaRuntimes,
        instances = NoInstances,
        strings = strings,
        preferences = preferences,
    )

    fun failed(message: String = "测试失败"): Outcome.Failed =
        Outcome.Failed(FailureReason(stage = "PLANNING", message = message))

    fun success(versionId: String = "26.4.1", name: String = versionId): Outcome.Ok<InstallOutcome> {
        val instance = Instance(
            id = "instance-" + versionId,
            name = name,
            gameVersion = versionId,
            directory = File(File(System.getProperty("java.io.tmpdir"), "platypus-test"), versionId).path,
        )
        return Outcome.Ok(
            InstallOutcome(
                instance = instance,
                versionId = versionId,
                java = JavaRuntime(path = "java", majorVersion = 21),
                javaInstalled = false,
                downloadReport = DownloadReport(0, emptyList()),
                elapsedMs = 0L,
            ),
        )
    }
}

internal object NoJavaRuntimes : JavaRuntimeService {
    override suspend fun detect(): List<JavaRuntime> = emptyList()
    override suspend fun ensure(major: Int, strings: UiStrings, onProgress: (Float) -> Unit): Outcome<JavaRuntime> =
        Outcome.Failed(FailureReason("测试", "不该走到这一步"))
}

internal object NoInstances : InstanceRepository {
    override suspend fun list(): List<Instance> = emptyList()
    override suspend fun find(id: String): Instance? = null
    override suspend fun save(instance: Instance) = Unit
    override suspend fun remove(id: String) = Unit
}
