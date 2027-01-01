package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames
import io.github.huang404yan.platypus.core.engine.ui.HintMode
import io.github.huang404yan.platypus.core.engine.ui.HintRules

/** 安卓端同一套 R5 分级：短说明常驻、长说明进 ⓘ；一行容量按手机竖屏收窄。 */
internal fun androidHintMode(text: String): HintMode =
    HintRules.modeOf(text, HintRules.ANDROID_INLINE_CELLS)

/** 长说明收进行尾 ⓘ；短说明由调用方常驻显示。 */
internal fun isLongHint(text: String): Boolean = androidHintMode(text) == HintMode.Info

/**
 * 行尾「ⓘ」入口：手机没有 hover，点击弹出对话框显示全文；48dp 触控热区与
 * 读屏名由统一入口保证，与桌面点击 ⓘ 的语义一致。
 */
@Composable
internal fun InfoHint(text: String, strings: UiStrings, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .touchTargetClickable { open = true }
                .semantics { contentDescription = AccessibleNames.infoHint(strings) },
            contentAlignment = Alignment.Center,
        ) {
            InfoGlyph(Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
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

/** 页面标题行：短说明常驻（与标题间距 XS），长说明只留行尾 ⓘ。 */
@Composable
internal fun AndroidPageTitle(
    title: String,
    description: String?,
    strings: UiStrings,
    modifier: Modifier = Modifier,
    leading: @Composable RowScope.() -> Unit = {},
) {
    val text = description.orEmpty()
    val mode = androidHintMode(text)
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
