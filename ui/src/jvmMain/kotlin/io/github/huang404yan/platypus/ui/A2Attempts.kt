package io.github.huang404yan.platypus.ui

import kotlinx.coroutines.CancellationException

internal fun <T> a2AttemptOrNull(attempt: () -> T): T? =
    try {
        attempt()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

internal fun <T> a2AttemptOrElse(attempt: () -> T, onFailure: (Exception) -> T?): T? =
    try {
        attempt()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onFailure(e)
    }

internal suspend fun <T> a2SuspendAttemptOrNull(attempt: suspend () -> T): T? =
    try {
        attempt()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
