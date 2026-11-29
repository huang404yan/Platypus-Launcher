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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("从别的启动器导入") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    if (scanning) {
                        "正在找…"
                    } else if (found.isEmpty()) {
                        "这台机器上没找到别的启动器目录。可以在上面那行点「选择…」自己指一个。" +
                            "（只认各系统上那几个固定位置：官方的 .minecraft、Prism 与 MultiMC 的实例目录。）"
                    } else {
                        "扫到这几处游戏目录。选一个就切过去 —— 只读扫描，不动对方的文件；" +
                            "扫到的实例要收进鸭嘴兽，切过去之后点「全部登记」。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                found.forEach { item ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.source.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                item.path.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        TextButton(onClick = { onPick(item.path) }) { Text("用这个") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关掉") }
        },
    )
}
