package io.github.huang404yan.platypus.ui

import kotlinx.coroutines.CancellationException

// 读盘失败可退回默认值，但协程取消必须透传，否则 LaunchedEffect 取消后还会继续灌状态。
internal suspend fun <T> settingsLoadOrNull(load: suspend () -> T): T? =
    try {
        load()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
