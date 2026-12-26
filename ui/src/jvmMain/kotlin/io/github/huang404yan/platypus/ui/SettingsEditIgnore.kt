package io.github.huang404yan.platypus.ui

import kotlinx.coroutines.CancellationException

internal suspend fun <T> settingsEditOrIgnore(edit: suspend () -> T) {
    try {
        edit()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
    }
}
