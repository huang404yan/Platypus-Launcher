package io.github.huang404yan.platypus.launcher.preview

import kotlinx.coroutines.CancellationException

internal suspend fun <T> androidLaunchOrFailure(onFailure: (Throwable) -> T, read: suspend () -> T): T =
    try {
        read()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onFailure(e)
    }

internal suspend fun <T> androidLaunchAttempt(read: suspend () -> T): Result<T> =
    try {
        Result.success(read())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
