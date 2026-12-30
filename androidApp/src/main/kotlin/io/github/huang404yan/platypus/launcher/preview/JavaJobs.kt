package io.github.huang404yan.platypus.launcher.preview

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.task.TaskJob
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.runtime.AndroidJavaInstaller
import io.github.huang404yan.platypus.core.engine.runtime.AndroidJavaPackage
import io.github.huang404yan.platypus.core.engine.runtime.AndroidJavaProgress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 安卓 Java 下载 + 解包的进度状态，字段含义同 [ModInstallState]。
 */
internal data class JavaInstallState(
    val busy: Boolean = false,
    val progress: AndroidJavaProgress? = null,
    val message: String = "",
    val failed: Boolean = false,
    val doneAt: Long = 0L,
    /** 装好的那个 jre 目录（绝对路径）；没装成为空串。 */
    val donePath: String = "",
)

/**
 * 进程级的 Java 下载任务，理由同 [ModInstallRunner]。
 *
 * 这事比装模组慢得多（两份 tar.xz 加解包，四五十兆），更要命的是解包一旦被打断，
 * 目标目录里就是半套 JRE。所以进度由这里持有，页面切走回来还能看到；
 * 真被打断（杀进程）时留下的是 .tmp- 临时目录，下次装会整个重来，不会把半套当成装好了。
 */
internal object JavaInstallRunner {

    private val _state = MutableStateFlow(JavaInstallState())
    val state: StateFlow<JavaInstallState> = _state.asStateFlow()

    private var job: TaskJob? = null

    /**
     * 开一次下载。
     *
     * [strings] 要由调用点给：这里是个 object，拿不到 CompositionLocal，而提示语一旦
     * 定进 state 就不会再变 —— 默认值只服务预览与测试，界面传错了整段话会停在另一种语言。
     */
    fun start(javaRoot: FsPath, offer: AndroidJavaPackage, strings: UiStrings = UiStringsZhCn) {
        if (_state.value.busy) return
        _state.value = JavaInstallState(
            busy = true,
            message = strings.androidJavaDownloadStart(offer.label, mbOf(offer.totalBytes, strings)),
        )
        job = AndroidTasks.launch {
            try {
                val home = withContext(Dispatchers.IO) {
                    AndroidJavaInstaller.install(javaRoot, offer, strings, AndroidServices.downloadPreferences) { p: AndroidJavaProgress ->
                        _state.update { it.copy(progress = p, message = p.detail.ifBlank { p.step }) }
                    }
                }
                _state.update {
                    it.copy(
                        busy = false,
                        progress = null,
                        message = strings.androidJavaDownloadDone(offer.label, home.text),
                        failed = false,
                        doneAt = System.currentTimeMillis(),
                        donePath = home.text,
                    )
                }
            } catch (e: CancellationException) {
                _state.update {
                    it.copy(
                        busy = false,
                        progress = null,
                        message = strings.androidJavaDownloadCancelled,
                        failed = false,
                        doneAt = System.currentTimeMillis(),
                    )
                }
                throw e
            } catch (e: Exception) {
                AndroidTasks.recordFailure(
                    kind = TaskKind.JAVA,
                    title = offer.label,
                    stage = strings.androidTaskStageDownload,
                    message = e.message ?: e.toString(),
                    cause = e,
                )
                _state.update {
                    it.copy(
                        busy = false,
                        progress = null,
                        message = strings.androidJavaDownloadFailed(offer.label, e.message ?: e.toString()),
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

    fun hint(text: String) {
        if (_state.value.busy) return
        _state.value = _state.value.copy(message = text, failed = true)
    }

    /** 只用来在提示里写「约 40 MB」，四舍五入到整数兆。 */
    private fun mbOf(bytes: Long, strings: UiStrings = UiStringsZhCn): String =
        if (bytes <= 0L) {
            strings[UiText.UPDATE_SIZE_UNKNOWN]
        } else {
            ((bytes + 1024L * 1024L - 1) / (1024L * 1024L)).toString() + " MB"
        }
}
