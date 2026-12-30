package io.github.huang404yan.platypus.launcher.preview

import io.github.huang404yan.platypus.core.contract.task.TaskJob
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.launch.AndroidGraphicsBundle
import io.github.huang404yan.platypus.core.engine.launch.AndroidGraphicsInstaller
import io.github.huang404yan.platypus.core.engine.launch.AndroidGraphicsProgress
import io.github.huang404yan.platypus.core.engine.launch.labelOf
import io.github.huang404yan.platypus.core.engine.launch.megabytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import io.github.huang404yan.platypus.core.contract.fs.FsPath

/**
 * 图形后端下载的进度状态，字段含义同 [JavaInstallState]。
 */
internal data class GraphicsInstallState(
    val busy: Boolean = false,
    val progress: AndroidGraphicsProgress? = null,
    val message: String = "",
    val failed: Boolean = false,
    /** 每完成一次（成功或失败）都变一次，页面据此重扫盘上的文件。 */
    val doneAt: Long = 0L,
    /** 最近一次装的是哪一套（后端 + ABI），失败时也用来说清「哪一套没装上」。 */
    val doneBundle: String = "",
)

/**
 * 进程级的图形后端下载任务，理由同 [JavaInstallRunner]。
 *
 * 一套十几到四十兆，走的是和 JRE 同一条镜像链路。切页回来还能看到进度；
 * 中途被打断时已经下完的文件留在盘上，再点一次会接着下。
 */
internal object GraphicsInstallRunner {

    private val _state = MutableStateFlow(GraphicsInstallState())
    val state: StateFlow<GraphicsInstallState> = _state.asStateFlow()

    private var job: TaskJob? = null

    private fun labelOf(bundle: AndroidGraphicsBundle, strings: UiStrings): String =
        strings.androidGfxBundleLabel(bundle.renderer.labelOf(strings), bundle.abi)

    fun start(nativeDir: FsPath, bundle: AndroidGraphicsBundle, strings: UiStrings = UiStringsZhCn) {
        if (_state.value.busy) return
        val label = labelOf(bundle, strings)
        _state.value = GraphicsInstallState(
            busy = true,
            message = strings.androidGfxDownloading(label, megabytes(bundle.totalBytes, strings)),
            doneBundle = label,
        )
        job = AndroidTasks.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    AndroidGraphicsInstaller.install(
                        nativeDir,
                        bundle,
                        onProgress = { progress ->
                            _state.update { it.copy(progress = progress, message = progress.step + " " + progress.detail) }
                        },
                        strings = strings,
                        preferences = AndroidServices.downloadPreferences,
                    )
                }
                if (!result.ok) {
                    AndroidTasks.recordFailure(
                        kind = TaskKind.GRAPHICS,
                        title = label,
                        stage = strings.androidTaskStageInstall,
                        message = strings.androidGfxIncomplete(label, result.badFiles),
                    )
                }
                _state.update {
                    it.copy(
                        busy = false,
                        progress = null,
                        message = if (result.ok) {
                            strings.androidGfxInstalled(label, result.nativeDir.text)
                        } else {
                            strings.androidGfxIncomplete(label, result.badFiles)
                        },
                        failed = !result.ok,
                        doneAt = System.currentTimeMillis(),
                    )
                }
            } catch (e: CancellationException) {
                _state.update {
                    it.copy(
                        busy = false,
                        progress = null,
                        message = strings.androidGfxCancelled,
                        failed = false,
                        doneAt = System.currentTimeMillis(),
                    )
                }
                throw e
            } catch (e: Exception) {
                AndroidTasks.recordFailure(
                    kind = TaskKind.GRAPHICS,
                    title = label,
                    stage = strings.androidTaskStageInstall,
                    message = e.message ?: e.toString(),
                    cause = e,
                )
                _state.update {
                    it.copy(
                        busy = false,
                        progress = null,
                        message = strings.androidGfxFailed(label, e.message ?: e.toString()),
                        failed = true,
                        doneAt = System.currentTimeMillis(),
                    )
                }
            }
        }
    }

    fun cancel() {
        if (!_state.value.busy) return
        job?.cancel()
        job = null
    }
}
