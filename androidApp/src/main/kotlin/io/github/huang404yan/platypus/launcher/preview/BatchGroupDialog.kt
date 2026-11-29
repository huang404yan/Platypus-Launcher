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
    var text by remember { mutableStateOf("") }
    // 存 instanceKey 而不是下标：列表顺序会随搜索词变化，下标一错就归错人。
    var selected by remember { mutableStateOf(emptySet<String>()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("批量分组") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "勾上要一起归类的实例，填一个组名。组名留空就是把这些移出分组。" +
                        "分组只影响这一页怎么摆，不动磁盘上的任何文件。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= MAX_GROUP_NAME_LENGTH * 2) text = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("组名（最多 " + MAX_GROUP_NAME_LENGTH + " 个字，留空即移出分组）") },
                    singleLine = true,
                )
                if (knownGroups.isNotEmpty()) {
                    Text(
                        "已经有的组：",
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
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "选了 " + selected.size + " / " + instances.size + " 个",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { selected = instances.map { instanceKey(it) }.toSet() }) {
                        Text("全选")
                    }
                    TextButton(onClick = { selected = emptySet() }) { Text("清空") }
                }
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                ) {
                    instances.forEach { instance ->
                        val key = instanceKey(instance)
                        val checked = key in selected
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 2.dp),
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
                                    if (instance.group.isBlank()) "未分组" else "组 " + instance.group,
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
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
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
    var text by remember { mutableStateOf(group) }
    val others = knownGroups.filter { it != group }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("给「" + group + "」改名") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "这组现在有 " + count + " 个实例，改完一起换名字。" +
                        "留空就是解散这一组（实例本身不动，只是回到未分组）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= MAX_GROUP_NAME_LENGTH * 2) text = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("新组名（最多 " + MAX_GROUP_NAME_LENGTH + " 个字）") },
                    singleLine = true,
                )
                if (others.isNotEmpty()) {
                    Text(
                        "改成一个已有的组就是合并：",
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
            TextButton(onClick = { onConfirm(normalizeGroupName(text)) }) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
