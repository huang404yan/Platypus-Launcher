package io.github.huang404yan.platypus.desktop.runtime

import kotlinx.coroutines.CancellationException

internal suspend fun awaitExitOr(awaitExit: suspend () -> Int): Int =
    try {
        awaitExit()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        -1
    }
