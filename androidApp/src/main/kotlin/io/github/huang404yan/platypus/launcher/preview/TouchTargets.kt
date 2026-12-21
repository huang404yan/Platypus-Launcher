package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal val TouchTarget = 48.dp

/** 安卓自建点击目标统一入口；视觉尺寸由调用方另管，扩大的不是图形本身。 */
internal fun Modifier.touchTargetClickable(
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = clickable(enabled = enabled, onClick = onClick).sizeIn(
    minWidth = TouchTarget,
    minHeight = TouchTarget,
)
