package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceCopyResult
import io.github.huang404yan.platypus.core.engine.instance.InstanceCopyScope
import io.github.huang404yan.platypus.core.engine.instance.InstanceDuplicator

/**
 * 「复制实例」确认框。
 *
 * 三件事必须在动手之前让用户看清楚：复制的是哪一份、新的一份叫什么、要不要把存档和模组带走。
 * 第三件是重点 —— 复制一个装了三十个模组的整合包和复制一个干净版本，占的地方差好几百兆，
 * 而默认值必须是「只复制版本文件」：多带东西是不可逆的（多占盘），少带东西再复制一次就行。
 */
@Composable
internal fun CopyInstanceDialog(
    instance: Instance,
    /** 复制中时把按钮锁住，并把进度写出来。null = 还没开始。 */
    progress: CopyProgress?,
    onDismiss: () -> Unit,
    onConfirm: (newId: String, scope: InstanceCopyScope) -> Unit,
) {
    var idText by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf(InstanceCopyScope.VERSION_ONLY) }
    val busy = progress != null

    // 源目录名就是版本 id，把 _2 这类复制后缀剥掉再当「留空时的默认名」的提示，
    // 否则复制一份复制品会得到 xxx_2_2。
    val baseId = InstanceDuplicator.stripCopySuffix(instance.id)

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("复制这个实例？") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(instance.name.ifBlank { instance.id }, fontWeight = FontWeight.SemiBold)
                Text(
                    instance.directory,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = idText,
                    onValueChange = { idText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("新实例的版本名（留空自动排号）") },
                    placeholder = { Text(baseId + "_2") },
                    singleLine = true,
                    enabled = !busy,
                )
                Text(
                    "撞名不会覆盖：真被占了会自动往后找 " + baseId + "_3、_4。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("带什么过去", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                InstanceCopyScope.entries.forEach { option ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        RadioButton(
                            selected = scope == option,
                            onClick = { if (!busy) scope = option },
                            enabled = !busy,
                        )
                        Column {
                            Text(option.label, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                option.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (progress != null) {
                    Text(
                        if (progress.bytes > 0L) {
                            "正在复制：" + progress.files + " 个文件，" + formatBytes(progress.bytes)
                        } else {
                            "正在复制版本文件…"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(idText, scope) }, enabled = !busy) {
                Text(if (busy) "复制中…" else "复制")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("取消") }
        },
    )
}

/** 复制中的进度：已经拷了几个文件、多少字节。 */
internal data class CopyProgress(val files: Int, val bytes: Long)

/**
 * 复制完成后要说给用户听的那一句。
 *
 * 单独拿出来是为了能单测：三种作用域各自该不该提「存档 / 模组」、带没带成、有几个没拷成，
 * 全在这一个函数里判，界面只管把它显示出来。
 */
internal fun copyResultText(result: InstanceCopyResult): String {
    val head = "复制好了：" + result.versionId + "（" + result.files + " 个文件，" +
        formatBytes(result.bytes) + "）。"
    val carried = if (result.extras.isEmpty()) {
        "只带了版本文件。"
    } else {
        "带上了 " + result.extras.joinToString("、") + "。"
    }
    // 两句要能同时出现：一次复制里既可能有读不了的文件、也可能有目标里已经存在的，
    // 写成 when 的话后一句会把前一句吞掉，用户只知道一半。
    val tail = buildString {
        if (result.failed > 0) {
            append("有 ").append(result.failed).append(" 个文件没拷成，那个目录可能读不了，自己看一眼。")
        }
        if (result.skipped > 0) {
            append("有 ").append(result.skipped).append(" 个文件目标里已经有了，没覆盖。")
        }
    }
    return head + carried + tail
}
