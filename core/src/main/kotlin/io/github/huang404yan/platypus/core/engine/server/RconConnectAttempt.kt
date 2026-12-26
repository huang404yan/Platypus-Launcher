package io.github.huang404yan.platypus.core.engine.server

import kotlinx.coroutines.CancellationException

internal suspend fun <T> rconConnectOrNull(connect: suspend () -> T): T? =
    try {
        connect()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
