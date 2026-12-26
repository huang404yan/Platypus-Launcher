package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import kotlinx.coroutines.CancellationException

internal suspend fun loadDetectedRuntimes(detect: suspend () -> List<JavaRuntime>): List<JavaRuntime> =
    try {
        detect()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }
