package io.github.huang404yan.platypus.launcher.preview

import kotlinx.coroutines.CancellationException

internal suspend fun <T> androidSettingsAttempt(read: suspend () -> T): Result<T> =
    try {
        Result.success(read())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
