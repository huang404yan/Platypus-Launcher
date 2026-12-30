package io.github.huang404yan.platypus.launcher.preview

import io.github.huang404yan.platypus.core.contract.task.TaskFailure
import io.github.huang404yan.platypus.core.contract.task.TaskJob
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.engine.task.DefaultTaskRunner
import io.github.huang404yan.platypus.core.engine.task.TaskFailureCodec
import java.io.File

/**
 * 安卓端的任务作用域。
 *
 * 此前每个长任务各自写一份监督作用域加一个可空 `Job` 字段，六个文件六份，样子一模一样。
 * 收在这里的理由和桌面侧一样：
 * 作用域是进程级的，不该由每个功能各持一份；[TaskJob.cancel] 也让「取消」的含义统一。
 *
 * 用 [DefaultTaskRunner.backstage] 而不是 [DefaultTaskRunner.start]：这些任务的状态机
 * （busy / progress / message / failed / doneAt，还有 donePath 这类具体结果）比
 * `TaskSnapshot` 表达的多，页面也已经在读各自那份 `StateFlow`。等把状态机整体并进
 * `TaskSnapshot` 时才改成 `start`，那是另一件事，见 docs/68 的 M2。
 *
 * `parallelLimit` 取 3 与桌面 `parallelTasks` 的默认值一致：现在还没人用它跑 `start`，
 * 等安卓的胶囊要列任务时就用得上了。
 */
internal object AndroidTasks {
    val runner: DefaultTaskRunner = DefaultTaskRunner(initialParallelLimit = 3)

    private val failureStore = FailureStore()

    private class FailureStore {
        var file: File? = null
    }

    /** 启动时（建界面之前）读回上次进程的最近失败；之后每次上报顺手落盘。 */
    fun init(failuresFile: File?) {
        synchronized(failureStore) {
            failureStore.file = failuresFile
            val loaded = failuresFile?.takeIf { it.isFile }?.let { file ->
                runCatching { TaskFailureCodec.decode(file.readText(Charsets.UTF_8)) }.getOrDefault(emptyList())
            }.orEmpty()
            runner.replaceRecentFailures(loaded)
        }
    }

    fun launch(block: suspend () -> Unit): TaskJob = runner.backstage(block)

    /** 安卓各 Runner 自己接住失败并写进页面状态、不上抛给 [launch]，这里补一份诊断用摘要。 */
    fun recordFailure(
        title: String,
        stage: String,
        message: String,
        kind: TaskKind = TaskKind.OTHER,
        cause: Throwable? = null,
        hint: String? = null,
    ) {
        runner.recordFailure(
            TaskFailure(
                kind = kind,
                title = title,
                stage = stage,
                message = message,
                cause = cause?.let { e ->
                    val text = e.message?.takeIf { it.isNotBlank() }
                    if (text == null) e::class.java.name else e::class.java.name + ": " + text
                },
                hint = hint,
                atMillis = System.currentTimeMillis(),
            ),
        )
        synchronized(failureStore) {
            val file = failureStore.file ?: return
            runCatching {
                file.parentFile?.mkdirs()
                val tmp = File(file.parentFile, file.name + ".tmp")
                tmp.writeText(TaskFailureCodec.encode(runner.recentFailures.value), Charsets.UTF_8)
                if (!tmp.renameTo(file)) {
                    file.writeText(tmp.readText(Charsets.UTF_8), Charsets.UTF_8)
                    tmp.delete()
                }
            }
        }
    }
}
