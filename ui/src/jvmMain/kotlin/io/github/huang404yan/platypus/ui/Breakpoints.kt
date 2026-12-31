package io.github.huang404yan.platypus.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp

/** 窗口紧凑断点：窄于它收左栏宽度、顶栏只留图标。 */
internal val COMPACT_BREAKPOINT = 1100.dp

/**
 * 带滞回的紧凑断点判定（2026-12-31 抖动反馈，docs/94 R7 的窗口层配套）：
 * 拖拽窗口大小时宽度会在断点附近来回，普通 `< 1100dp` 判定会让左栏宽度、
 * 顶栏文字↔图标来回翻转，整个界面看起来在左右抖。收紧用断点前 20dp、
 * 恢复用断点后 20dp，中间 40dp 保持原状态，临界区不再来回翻。
 */
@Composable
internal fun rememberCompactWindow(): Boolean {
    val widthDp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    var compact by remember { mutableStateOf(widthDp < COMPACT_BREAKPOINT) }
    when {
        widthDp < COMPACT_BREAKPOINT - 20.dp -> compact = true
        widthDp > COMPACT_BREAKPOINT + 20.dp -> compact = false
    }
    return compact
}
