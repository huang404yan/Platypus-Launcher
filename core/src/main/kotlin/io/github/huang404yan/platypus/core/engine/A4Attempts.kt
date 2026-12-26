package io.github.huang404yan.platypus.core.engine

import kotlinx.coroutines.CancellationException

internal fun <T> a4AttemptOrNull(attempt: () -> T): T? =
    try {
        attempt()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
