package io.github.huang404yan.platypus.launcher.preview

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.fs.FsPath

/**
 * 「从别的启动器导入」（手机版）。
 *
 * 与桌面 `ui/ImportFromDialog.kt` 的取舍一致：**只把目录切过去，不复制文件**。
 * 手机上的理由更硬 —— 一个版本目录动辄一两个 G，复制没有进度条就是卡死，
 * 中途拔线还会留下半个目录；而原来的位置是 PojavLauncher 或鸭嘴兽老目录，
 * 那边的存档、模组留着还能接着用。
 *
 * 候选目录来自 [GameRoots.androidLegacyGameDirs]，不猜任何第三方启动器的私有文件：
 * 它们改版一次我们就跟着坏一次。
 */
@Composable
internal fun ImportFromDialog(
    found: List<Pair<FsPath, String>>,
    scanning: Boolean,
    onDismiss: () -> Unit,
    onPick: (FsPath) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("从别的启动器导入") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    when {
                        scanning -> "正在找…"
                        found.isEmpty() ->
                            "这台机器的常见位置里没找到游戏目录。可以在「游戏目录」那行自己填一个路径再点「扫描」。" +
                                "（只看这几个地方：老的 .minecraft、minecraft、PojavLauncher 的目录。）"
                        else ->
                            "扫到这几处游戏目录。选一个就切过去 —— 只读扫描，不动对方的文件；" +
                                "扫到的实例要收进鸭嘴兽，切过去之后再一条条点进去改内存。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                found.forEach { (path, label) ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                path.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        TextButton(onClick = { onPick(path) }) { Text("用这个") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关掉") }
        },
    )
}
