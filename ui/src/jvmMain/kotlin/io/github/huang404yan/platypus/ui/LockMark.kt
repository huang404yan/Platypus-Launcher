package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames

/**
 * 「锁上 / 没锁」那把锁。
 *
 * 和 [PinMark] 同一个理由：不写 🔒 / 🔓 两个字符。emoji 在 Windows 上要彩色字库，
 * 缺字时变成一个方框，而这把锁是详情页上唯一说明「为什么改不动」的东西，缺字形
 * 就等于让用户对着灰掉的保存按钮猜。
 *
 * 锁着 = 实心锁体 + 竖立的锁梁，用主题主色；没锁 = 只有描边，锁梁向右侧敞开，
 * 用次要字色。两者形状不同而不只是深浅不同：浅色主题下「深一点的灰」和「黑」
 * 差不了多少，一眼分不出开没开。
 *
 * @param locked 当前是否锁上。
 * @param enabled 为 false 时不可点，也不弹提示（例如正在扫描 / 保存）。
 * @param size 边长，卡片头部用 18dp，详情页标题旁也用 18dp。
 * @param onClick 点一下切换。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LockMark(
    locked: Boolean,
    enabled: Boolean = true,
    size: Dp = 18.dp,
    onClick: () -> Unit,
) {
    val strings = LocalUiStrings.current
    val active = MaterialTheme.colorScheme.primary
    val idle = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val color = when {
        !enabled -> idle.copy(alpha = 0.28f)
        locked -> active
        else -> idle
    }
    TooltipArea(
        tooltip = {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                tonalElevation = 0.dp,
            ) {
                Text(
                    if (locked) {
                        strings[UiText.LOCK_MARK_UNLOCK_TIP]
                    } else {
                        strings[UiText.LOCK_MARK_LOCK_TIP]
                    },
                    modifier = Modifier.padding(horizontal = Space.SM, vertical = Space.XS),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                )
            }
        },
        delayMillis = 520,
    ) {
        Canvas(
            Modifier
                .size(size)
                .clickable(enabled = enabled, onClick = onClick)
                // 悬停提示读屏拿不到，锁又是详情页上唯一说明「为什么改不动」的东西，
                // 得把状态和「点一下会怎样」都念出来。不可点时标记为不可用，
                // 免得读屏念「点一下解锁」而实际上点不动。
                .semantics {
                    contentDescription = AccessibleNames.lockMark(locked, strings)
                    if (!enabled) disabled()
                },
        ) {
            drawLock(color = color, locked = locked)
        }
    }
}

/**
 * 画一把挂锁。
 *
 * 锁体占下方 0.52 的高度、宽度 0.72；锁梁是半圆加两条竖边。锁着时锁梁两端都落在
 * 锁体里，没锁时右腿抬起来往右偏，形状上一眼能看出「开着的」。
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLock(color: Color, locked: Boolean) {
    val side = this.size.minDimension
    if (side <= 0f) return
    val stroke = (side * 0.10f).coerceAtLeast(1f)

    val bodyWidth = side * 0.72f
    val bodyHeight = side * 0.52f
    val bodyLeft = (this.size.width - bodyWidth) / 2f
    val bodyTop = this.size.height - bodyHeight - side * 0.06f
    val bodySize = Size(bodyWidth, bodyHeight)

    // 锁体
    if (locked) {
        drawRect(color = color, topLeft = Offset(bodyLeft, bodyTop), size = bodySize)
    } else {
        drawRect(
            color = color,
            topLeft = Offset(bodyLeft, bodyTop),
            size = bodySize,
            style = Stroke(width = stroke),
        )
    }

    // 锁梁：以锁体上缘为圆心、半径 0.26 的半圆
    val radius = side * 0.26f
    val centerX = bodyLeft + bodyWidth / 2f
    val top = bodyTop - radius
    drawArc(
        color = color,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(centerX - radius, top),
        size = Size(radius * 2f, radius * 2f),
        style = Stroke(width = stroke),
    )
    // 左右两条腿：锁着时两条都插进锁体，没锁时右腿只画到半途并向右偏出去。
    drawLine(
        color = color,
        start = Offset(centerX - radius, bodyTop - radius * 0.2f),
        end = Offset(centerX - radius, bodyTop + bodyHeight * 0.18f),
        strokeWidth = stroke,
    )
    if (locked) {
        drawLine(
            color = color,
            start = Offset(centerX + radius, bodyTop - radius * 0.2f),
            end = Offset(centerX + radius, bodyTop + bodyHeight * 0.18f),
            strokeWidth = stroke,
        )
    } else {
        drawLine(
            color = color,
            start = Offset(centerX + radius, bodyTop - radius * 0.2f),
            end = Offset(centerX + radius + side * 0.14f, bodyTop - radius * 0.9f),
            strokeWidth = stroke,
        )
    }
}
