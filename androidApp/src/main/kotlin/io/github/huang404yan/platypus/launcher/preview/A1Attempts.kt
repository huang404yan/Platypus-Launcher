package io.github.huang404yan.platypus.launcher.preview

import kotlinx.coroutines.CancellationException

internal fun <T> a1AttemptOrNull(attempt: () -> T): T? =
    try {
        attempt()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

internal fun <T> a1AttemptOrElse(attempt: () -> T, onFailure: (Exception) -> T?): T? =
    try {
        attempt()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onFailure(e)
    }

internal suspend fun <T> a1SuspendAttemptOrNull(attempt: suspend () -> T): T? =
    try {
        attempt()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

internal suspend fun <T> a1AttemptResult(attempt: suspend () -> T): Result<T> =
    try {
        Result.success(attempt())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
