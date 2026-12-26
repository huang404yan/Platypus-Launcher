package io.github.huang404yan.platypus.core.engine.auth

import kotlinx.coroutines.CancellationException

internal suspend fun <T> readAuthOrFallback(fallback: T, read: suspend () -> T): T =
    try {
        read()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        fallback
    }
