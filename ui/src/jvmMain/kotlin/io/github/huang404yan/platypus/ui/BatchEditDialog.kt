package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.Instance

/**
 * 批量改内存与 Java（docs/73 B13）。
 *
 * 一组输入套到所有勾选的实例上；校验与落盘都在 core 的 InstanceBatchOps.applyEdits，
 * 这里只管把三个框的原文交出去。初值取自第一个勾选的实例——它只是起点，
 * 不代表「没填的项保持原样」：三个框都会整份应用（没填 Java 路径就是清掉）。
 */
@Composable
internal fun BatchEditDialog(
    initial: Instance?,
    onDismiss: () -> Unit,
    onConfirm: (memoryText: String, jvmArgsText: String, javaPath: String) -> Unit,
) {
    val strings = LocalUiStrings.current
    // 初值只在打开那一下取一次（与 NoteDialog / GroupDialog 同一规矩）。
    var memoryText by remember { mutableStateOf(initial?.memoryMb?.toString().orEmpty()) }
    var jvmArgsText by remember { mutableStateOf(initial?.extraJvmArgs?.joinToString("\n").orEmpty()) }
    var javaPathText by remember { mutableStateOf(initial?.javaPath.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings[UiText.INSTANCE_BATCH_EDIT_TITLE]) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.MD)) {
                Text(
                    strings[UiText.INSTANCE_BATCH_EDIT_NOTE],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = memoryText,
                    onValueChange = { memoryText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(strings[UiText.DETAIL_MEMORY_TITLE]) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = jvmArgsText,
                    onValueChange = { jvmArgsText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(strings[UiText.DETAIL_JVM_ARGS_LABEL]) },
                    minLines = 3,
                )
                OutlinedTextField(
                    value = javaPathText,
                    onValueChange = { javaPathText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(strings[UiText.DETAIL_JAVA_PATH_LABEL]) },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(memoryText, jvmArgsText, javaPathText) }) {
                Text(strings[UiText.GROUP_SAVE])
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings[UiText.GROUP_CANCEL]) }
        },
    )
}
