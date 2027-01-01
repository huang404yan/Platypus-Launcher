package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames
import io.github.huang404yan.platypus.core.engine.ui.HintMode
import io.github.huang404yan.platypus.core.engine.ui.HintRules

/** 悬浮提示的统一气泡；D-06 / D-07 / D-08 与新 ⓘ 共用，不再各画一份 Surface。 */
@Composable
internal fun HintBubble(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.inverseSurface,
        tonalElevation = 0.dp,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = Space.SM, vertical = Space.XS),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.inverseOnSurface,
        )
    }
}

internal const val HINT_TOOLTIP_DELAY_MILLIS = 520

/** 桌面悬停提示的唯一入口（docs/94 R5：与行尾 ⓘ 同一套视觉与延迟）。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HoverTip(
    text: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    TooltipArea(
        modifier = modifier,
        tooltip = { HintBubble(text) },
        delayMillis = HINT_TOOLTIP_DELAY_MILLIS,
    ) { content() }
}

/**
 * 行尾「ⓘ」入口：悬停出气泡、点击打开完整说明；键盘可聚焦并有同帧焦点环，
 * 读屏通过 contentDescription 知道点一下会打开说明。
 */
@Composable
internal fun InfoHint(text: String, strings: UiStrings, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    Box(modifier) {
        HoverTip(text) {
            Box(
                Modifier
                    .size(24.dp)
                    .then(
                        if (focused) {
                            Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        } else {
                            Modifier
                        },
                    )
                    .clip(CircleShape)
                    .onFocusChanged { focused = it.isFocused }
                    .clickable { open = true }
                    .semantics {
                        contentDescription = AccessibleNames.infoHint(strings)
                        role = Role.Button
                    },
                contentAlignment = Alignment.Center,
            ) {
                InfoGlyph(Modifier.size(16.dp), MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(strings[UiText.HINT_TITLE]) },
            text = { Text(text, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text(strings[UiText.MOD_KNOW]) }
            },
        )
    }
}

/** 页面 / 表单的标题行：短说明常驻（与标题间距 XS），长说明只留行尾 ⓘ。 */
@Composable
internal fun PageTitleBlock(
    title: String,
    description: String?,
    strings: UiStrings,
    modifier: Modifier = Modifier,
    leading: @Composable RowScope.() -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val text = description.orEmpty()
    val mode = HintRules.modeOf(text)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Space.XS),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.XS),
        ) {
            leading()
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            if (mode == HintMode.Info) InfoHint(text, strings = strings)
            Spacer(Modifier.weight(1f))
            trailing()
        }
        if (mode == HintMode.Inline) {
            Text(
                text,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 行尾 ⓘ 的自绘图标：不依赖符号字体，Windows 上也不会缺字变方框。 */
@Composable
private fun InfoGlyph(modifier: Modifier, tint: Color) {
    Canvas(modifier) {
        val side = size.minDimension
        if (side <= 0f) return@Canvas
        val stroke = side * 0.10f
        drawCircle(color = tint, radius = side * 0.40f, style = Stroke(width = stroke))
        drawCircle(
            color = tint,
            radius = side * 0.065f,
            center = Offset(size.width / 2f, size.height * 0.31f),
        )
        drawLine(
            color = tint,
            start = Offset(size.width / 2f, size.height * 0.45f),
            end = Offset(size.width / 2f, size.height * 0.71f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** 卡片标题 + 说明：短说明常驻（间距 XS），长说明只留标题行尾 ⓘ。 */
@Composable
internal fun HintedTitle(
    title: String,
    hint: String,
    strings: UiStrings,
    modifier: Modifier = Modifier,
) {
    val mode = HintRules.modeOf(hint)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Space.XS),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.XS),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (mode == HintMode.Info) InfoHint(hint, strings = strings)
        }
        if (mode == HintMode.Inline) {
            Text(
                hint,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
