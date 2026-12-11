package io.github.huang404yan.platypus.launcher.preview.runtime

import android.util.Log
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.launch.AndroidLaunchPreparation
import io.github.huang404yan.platypus.core.engine.runtime.AndroidJavaRuntimeService
import java.io.File
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child

/**
 * 把 [AndroidLaunchPreparation] 算出来的参数表交给 native 层，在那里造一个 JVM 并把游戏跑起来。
 *
 * 为什么 JVM 一定要在这层起：Android 应用自己跑在 ART 上，游戏的每一行代码要跑在 HotSpot 上，
 * 而造 JVM 的唯一入口 `JNI_CreateJavaVM` 是个 C 符号 —— Java 侧没有任何办法把第二个 JVM 放进本进程。
 *
 * 启动之后 [start] 会在调用线程上一直跑到游戏退出（游戏的 main 是个死循环，这没法改成异步）。
 * 所以调用方必须把它扔进后台线程，界面线程只负责显示。
 */
object JvmBridge {

    private const val TAG = "PlatypusJvm"

    /** 这一层是不是真的编进来了。没编进来时所有调用都返回一句「这个包不带 JNI」，而不是崩。 */
    val available: Boolean by lazy {
        runCatching { System.loadLibrary("platypus-jvm") }.isSuccess
    }

    /** 上一次加载失败的原文。界面把它显示出来，比只说「不可用」有用得多。 */
    val loadFailure: String by lazy {
        runCatching { System.loadLibrary("platypus-jvm") }.exceptionOrNull()
            ?.let { it.message ?: it.javaClass.simpleName }
            .orEmpty()
    }

    /**
     * 起 JVM 并跑游戏主类。**阻塞到游戏退出**，必须在后台线程调用。
     *
     * 返回 [JvmStartResult]：成功是 [JvmStartResult.Ok]，失败带一句能照着改的中文说明。
     */
    fun start(prep: AndroidLaunchPreparation, strings: UiStrings = UiStringsZhCn): JvmStartResult {
        if (!available) {
            return JvmStartResult.Failed(
                strings.androidJvmNoNativeLayer(loadFailure.ifBlank { strings.androidJvmUnknownReason })
            )
        }

        val plan = prep.plan
            ?: return JvmStartResult.Failed(strings.androidJvmPlanUnreadable)
        if (!prep.ready) {
            return JvmStartResult.Failed(
                strings.androidJvmPrepBlocked(prep.blocked.map { it.label to it.detail })
            )
        }

        val libDir = prep.env.javaHome.child("lib")
        val jvmFile = AndroidJavaRuntimeService.libJvmRelativePath(prep.env.javaHome)
            ?: return JvmStartResult.Failed(strings.androidJvmNoLibjvm(libDir.text))

        Log.i(TAG, "start " + plan.command.mainClass + ", " + prep.fullCommand.size + " args")
        val code = nativeStart(
            libDir.text,
            jvmFile,
            prep.fullCommand.toTypedArray(),
            plan.command.mainClass,
            plan.command.gameArgs.toTypedArray(),
        )
        if (code == 0) return JvmStartResult.Ok

        val detail = runCatching { nativeLastError() }.getOrDefault("")
        return JvmStartResult.Failed(
            if (detail.isBlank()) describe(code, strings)
            else strings.androidJvmFailedWithDetail(describe(code, strings), detail)
        )
    }

    /** 返回码翻人话。负数与 native 侧的宏一一对应，改一边必须改另一边。 */
    internal fun describe(code: Int, strings: UiStrings = UiStringsZhCn): String = when (code) {
        CODE_OK -> strings.androidJvmExitOk
        CODE_ARGS -> strings.androidJvmArgs
        CODE_NO_LIBJVM -> strings.androidJvmDlopenBlocked
        CODE_NO_ENTRY -> strings.androidJvmNoEntry
        CODE_CREATE_FAILED -> strings.androidJvmCreateFailed
        CODE_NO_MAIN_CLASS -> strings.androidJvmNoMainClass
        CODE_NO_MAIN_METHOD -> strings.androidJvmNoMainMethod
        CODE_MAIN_THREW -> strings.androidJvmMainThrew
        CODE_NO_MEMORY -> strings.androidJvmNoMemory
        else -> strings.androidJvmUnknownCode(code)
    }

    private const val CODE_OK = 0
    private const val CODE_ARGS = -1
    private const val CODE_NO_LIBJVM = -2
    private const val CODE_NO_ENTRY = -3
    private const val CODE_CREATE_FAILED = -4
    private const val CODE_NO_MAIN_CLASS = -5
    private const val CODE_NO_MAIN_METHOD = -6
    private const val CODE_MAIN_THREW = -7
    private const val CODE_NO_MEMORY = -8

    private external fun nativeStart(
        libDir: String,
        jvmFile: String,
        options: Array<String>,
        mainClass: String,
        appArgs: Array<String>,
    ): Int

    private external fun nativeLastError(): String
}

/** 起 JVM 的结果。成功时 [Ok]，因为之后游戏一直在跑，没有更多东西要报。 */
sealed interface JvmStartResult {
    data object Ok : JvmStartResult
    data class Failed(val message: String) : JvmStartResult
}
