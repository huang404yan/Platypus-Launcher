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
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.MAX_NOTE_LENGTH
import io.github.huang404yan.platypus.core.engine.instance.normalizeNote

/**
 * 给一个实例写备注。
 *
 * 为什么是对话框而不是在卡片上就地改：卡片高度是写死的 340dp（见 InstanceCard 的说明），
 * 多行输入框塞进去会把同一行的卡片全撑高，一屏里就摆不齐了。详情页里另有一块常驻的
 * 备注卡（见 InstanceDetailPanel 的总览），两处写的是同一个字段、同一套归一化。
 *
 * 那个 `MAX_NOTE_LENGTH * 2` 的输入上限：中文输入法里一个字常常先出现拼音再上屏，
 * 卡在正好 200 会让最后一个字打不出来。多给一倍余量，保存时由 [normalizeNote] 截到 200。
 */
@Composable
internal fun NoteDialog(
    instanceName: String,
    current: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val strings = LocalUiStrings.current
    // 调用方按实例 key 重建这个对话框，初值只在打开那一下取一次。
    var text by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.noteDialogTitle(instanceName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.MD)) {
                Text(
                    strings.noteDialogBody(MAX_NOTE_LENGTH),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= MAX_NOTE_LENGTH * 2) text = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(strings[UiText.DETAIL_NOTE_INPUT_LABEL]) },
                    minLines = 4,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(normalizeNote(text)) }) {
                Text(strings[UiText.GROUP_SAVE])
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings[UiText.GROUP_CANCEL]) }
        },
    )
}
