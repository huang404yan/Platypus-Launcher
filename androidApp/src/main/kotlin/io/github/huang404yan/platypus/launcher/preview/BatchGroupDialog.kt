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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.MAX_GROUP_NAME_LENGTH
import io.github.huang404yan.platypus.core.engine.instance.instanceKey
import io.github.huang404yan.platypus.core.engine.instance.normalizeGroupName
import io.github.huang404yan.platypus.core.engine.i18n.UiText

/**
 * 一次给多条实例归类（手机版）。
 *
 * 与桌面 `ui/BatchGroupDialog.kt` 同一套语义，判断全走 core 的 [normalizeGroupName]：
 * 这里只负责勾选与收字，归哪个组、要不要登记由调用方用 core 的函数算。
 *
 * 为什么要有这个对话框：一条一条开 [GroupDialog] 改十几次，手上还在同一个组里打转，
 * 打完第十条已经忘了第一条是什么名字。
 *
 * 组名留空表示把这些移出分组 —— 批量移出与批量放进用同一个对话框：
 * 分成两个入口的话，用户得先判断「我现在是加还是减」，而这本来就是同一件事。
 */
@Composable
internal fun BatchGroupDialog(
    instances: List<Instance>,
    knownGroups: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (ids: Set<String>, group: String) -> Unit,
) {
    val strings = LocalUiStrings.current
    var text by remember { mutableStateOf("") }
    // 存 instanceKey 而不是下标：列表顺序会随搜索词变化，下标一错就归错人。
    var selected by remember { mutableStateOf(emptySet<String>()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings[UiText.GROUP_BATCH_TITLE]) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(
                    strings[UiText.GROUP_BATCH_HINT],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= MAX_GROUP_NAME_LENGTH * 2) text = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(strings.groupBatchNameLabel(MAX_GROUP_NAME_LENGTH)) },
                    singleLine = true,
                )
                if (knownGroups.isNotEmpty()) {
                    Text(
                        strings[UiText.GROUP_KNOWN_HEADER],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // 竖排一行一个，理由同 GroupDialog：手机竖屏一行放不下两个多字的组名。
                    knownGroups.forEach { name ->
                        TextButton(onClick = { text = name }) { Text(name) }
                    }
                }
                HorizontalDivider()
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.XS),
                ) {
                    Text(
                        strings.groupSelectedCount(selected.size, instances.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { selected = instances.map { instanceKey(it) }.toSet() }) {
                        Text(strings[UiText.GROUP_SELECT_ALL])
                    }
                    TextButton(onClick = { selected = emptySet() }) { Text(strings[UiText.GROUP_CLEAR]) }
                }
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                ) {
                    instances.forEach { instance ->
                        val key = instanceKey(instance)
                        val checked = key in selected
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = Space.XS),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { on ->
                                    selected = if (on) selected + key else selected - key
                                },
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    instance.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    if (instance.group.isBlank()) strings[UiText.INSTANCE_SECTION_UNGROUPED]
                                    else strings.groupEntryLabeled(instance.group),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selected, normalizeGroupName(text)) },
                enabled = selected.isNotEmpty(),
            ) {
                Text(strings[UiText.GROUP_SAVE])
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings[UiText.GROUP_CANCEL]) }
        },
    )
}

/**
 * 给一整组改名（手机版）。
 *
 * 与 [BatchGroupDialog] 分开：这里的目标是「这一组」，不需要再勾一遍 ——
 * 段头上点进来的就是这一组，勾选反而要用户重新确认「我刚才点的是哪个组」。
 *
 * 留空 = 解散这一组（实例本身不动，回到未分组）；填一个已有的组名 = 合并。
 */
@Composable
internal fun GroupRenameDialog(
    group: String,
    count: Int,
    knownGroups: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val strings = LocalUiStrings.current
    var text by remember { mutableStateOf(group) }
    val others = knownGroups.filter { it != group }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.groupRenameTitle(group)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(
                    strings.groupRenameHint(count),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= MAX_GROUP_NAME_LENGTH * 2) text = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(strings.groupRenameNameLabel(MAX_GROUP_NAME_LENGTH)) },
                    singleLine = true,
                )
                if (others.isNotEmpty()) {
                    Text(
                        strings[UiText.GROUP_MERGE_HINT],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    others.forEach { name ->
                        TextButton(onClick = { text = name }) { Text(name) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(normalizeGroupName(text)) }) { Text(strings[UiText.GROUP_SAVE]) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings[UiText.GROUP_CANCEL]) }
        },
    )
}
