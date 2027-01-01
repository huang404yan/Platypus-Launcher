package io.github.huang404yan.platypus.core.engine.repair

import kotlinx.coroutines.CancellationException

enum class RepairStage { DIAGNOSING, BACKING_UP, PLANNING, DOWNLOADING, INSTALLING, FIXING, VERIFYING, DONE }

data class RepairProgress(
    val stage: RepairStage,
    /** 0f..1f；null 表示还不知道总量（UI 用不确定进度条） */
    val fraction: Float? = null,
    val doneBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val doneFiles: Int = 0,
    val totalFiles: Int = 0,
)

/** 进度回调由界面提供，它抛出的异常不能打断修复；取消原样放行。 */
internal fun reportRepairProgress(onProgress: (RepairProgress) -> Unit, progress: RepairProgress) {
    try {
        onProgress(progress)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
    }
}
