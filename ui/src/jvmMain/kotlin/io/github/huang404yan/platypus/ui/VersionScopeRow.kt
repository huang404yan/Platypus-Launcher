package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.version.VersionScope
import io.github.huang404yan.platypus.core.engine.version.VersionType

/**
 * 版本列表上方那排范围开关：默认只列正式版，勾了才把测试版、远古版放进来。
 *
 * 清单里没有的类型不渲染开关——一个永远筛不出东西的勾选框比没有更糟，
 * 用户会以为勾了没用。
 */
@Composable
internal fun VersionScopeRow(
    scope: VersionScope,
    onChange: (VersionScope) -> Unit,
    hasSnapshots: Boolean,
    hasAncient: Boolean,
    enabled: Boolean = true,
) {
    if (!hasSnapshots && !hasAncient) return
    val strings = LocalUiStrings.current

    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.XS),
    ) {
        Text(
            strings[UiText.VERSION_SCOPE_LABEL],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (hasSnapshots) {
            Checkbox(
                checked = scope.snapshots,
                onCheckedChange = { onChange(scope.copy(snapshots = it)) },
                enabled = enabled,
            )
            Text(strings[UiText.VERSION_SCOPE_SNAPSHOT], style = MaterialTheme.typography.bodySmall)
        }
        if (hasAncient) {
            Checkbox(
                checked = scope.ancient,
                onCheckedChange = { onChange(scope.copy(ancient = it)) },
                enabled = enabled,
            )
            Text(strings[UiText.VERSION_SCOPE_ANCIENT], style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * 类型徽标上的字。清单里的 type 是 release / snapshot / old_beta / old_alpha，
 * 直接给人看英文不合适。映射本身在 core 里，安卓端用的是同一份。
 */
internal fun versionTypeLabel(type: String, strings: UiStrings): String? =
    VersionType.labelOf(type, strings)
