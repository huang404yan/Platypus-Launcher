package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.ForeignGameRoots

/**
 * 「从别的启动器导入」的选择框：把扫到的游戏目录一条条摆出来，选一个切过去。
 *
 * 只切目录、不复制文件。用户从 HMCL、Prism 换过来时，手里的几个 G 早就在磁盘上了，
 * 让启动器再复制一份纯属浪费；切过去之后扫到的实例点「全部登记」就进了列表，
 * 存档与模组仍然在原地，那边想继续用也不受影响。
 *
 * 为什么不做成「复制一份到鸭嘴兽自己的目录」：几个 G 的复制没有进度条就是卡死，
 * 中途断电还会留半个目录。真要搬，用户用文件管理器搬比在这里点一下可控得多。
 */
@Composable
internal fun ImportFromDialog(
    found: List<ForeignGameRoots.Found>,
    scanning: Boolean,
    onDismiss: () -> Unit,
    onPick: (FsPath) -> Unit,
) {
    val strings = LocalUiStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings[UiText.IMPORT_FROM_TITLE]) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                Text(
                    if (scanning) {
                        strings[UiText.IMPORT_FROM_SCANNING]
                    } else if (found.isEmpty()) {
                        strings[UiText.IMPORT_FROM_NONE_FOUND]
                    } else {
                        strings[UiText.IMPORT_FROM_FOUND_NOTE]
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                found.forEach { item ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.source.labelOf(strings),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                item.path.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = Space.XS),
                            )
                        }
                        TextButton(onClick = { onPick(item.path) }) { Text(strings[UiText.IMPORT_FROM_USE]) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings[UiText.IMPORT_FROM_CLOSE]) }
        },
    )
}
