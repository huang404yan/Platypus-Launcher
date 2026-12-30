package io.github.huang404yan.platypus.core.engine

import kotlinx.coroutines.CancellationException

/**
 * 与 [runCatching] 一样把普通失败装进 Result，但取消原样抛出。
 *
 * 用在 suspend 函数或协程 builder 的 lambda 里：标准 [runCatching] 会把 CancellationException
 * 吞成 Result.failure，界面就把用户取消当成普通失败；这里重抛取消，其余结果保持一致。
 */
inline fun <T> runCancellableCatching(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }
