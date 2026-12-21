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
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText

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
    val strings = LocalUiStrings.current
    var idText by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf(InstanceCopyScope.VERSION_ONLY) }
    val busy = progress != null

    // 源目录名就是版本 id，把 _2 这类复制后缀剥掉再当「留空时的默认名」的提示，
    // 否则复制一份复制品会得到 xxx_2_2。
    val baseId = InstanceDuplicator.stripCopySuffix(instance.id)

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(strings[UiText.COPY_TITLE]) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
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
                    label = { Text(strings[UiText.COPY_ID_LABEL]) },
                    placeholder = { Text(baseId + "_2") },
                    singleLine = true,
                    enabled = !busy,
                )
                Text(
                    strings.copyIdHint(baseId),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    strings[UiText.COPY_SCOPE_TITLE],
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                InstanceCopyScope.entries.forEach { option ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.XS),
                    ) {
                        RadioButton(
                            selected = scope == option,
                            onClick = { if (!busy) scope = option },
                            enabled = !busy,
                        )
                        Column {
                            Text(option.labelOf(strings), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                option.detailOf(strings),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (progress != null) {
                    Text(
                        if (progress.bytes > 0L) {
                            strings.copyProgress(progress.files, formatBytes(progress.bytes))
                        } else {
                            strings[UiText.COPY_PROGRESS_FILES]
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(idText, scope) }, enabled = !busy) {
                Text(if (busy) strings[UiText.COPY_BUSY] else strings[UiText.COPY_CONFIRM])
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text(strings[UiText.SERVER_CANCEL]) }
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
internal fun copyResultText(result: InstanceCopyResult, strings: UiStrings = UiStringsZhCn): String {
    val head = strings.copyResultHead(result.versionId, result.files, formatBytes(result.bytes))
    val carried = strings.copyResultCarried(result.extras)
    // 两句要能同时出现：一次复制里既可能有读不了的文件、也可能有目标里已经存在的，
    // 写成 when 的话后一句会把前一句吞掉，用户只知道一半。
    val tail = buildString {
        if (result.failed > 0) {
            append(strings.copyResultFailed(result.failed))
        }
        if (result.skipped > 0) {
            append(strings.copyResultSkipped(result.skipped))
        }
    }
    return head + carried + tail
}
