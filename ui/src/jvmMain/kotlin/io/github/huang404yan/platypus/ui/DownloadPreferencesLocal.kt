package io.github.huang404yan.platypus.ui

import androidx.compose.runtime.compositionLocalOf
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences

/**
 * 下载偏好（源排序 + 并发数）。整棵树在 App 最外层灌一次（来自 LauncherBackend.downloadPreferences），
 * 页面里只读；单独的预览 / 测试没灌时用一份默认值。
 */
internal val LocalDownloadPreferences = compositionLocalOf<DownloadPreferences> { DownloadPreferences() }
