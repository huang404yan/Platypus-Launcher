package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.MAX_GROUP_NAME_LENGTH
import io.github.huang404yan.platypus.core.engine.instance.instanceKey
import io.github.huang404yan.platypus.core.engine.instance.normalizeGroupName

/**
 * 一次给好几条实例归组。
 *
 * 为什么要有这个对话框：分组接口早就有了，但只能一条一条点开卡片上的「分组」。
 * 从别的启动器导进来一批实例、或者想把十几条「1.20 联机」收进同一个组时，
 * 那等于点十几次。这里勾选 + 填一个组名，一次写完。
 *
 * 组名为空 = 把勾选的这些移出分组（与单条对话框同一套语义）。
 * 组名候选块仍然是「点一下填进框」而不是「点一下就保存」，理由见 [GroupDialog]。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BatchGroupDialog(
    instances: List<Instance>,
    knownGroups: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (ids: Set<String>, group: String) -> Unit,
) {
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("批量分组") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        knownGroups.forEach { name ->
                            AssistChip(onClick = { text = name }, label = { Text(name) })
                        }
                    }
                }
                HorizontalDivider()
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "选了 " + selected.size + " / " + instances.size + " 个",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { selected = instances.map { instanceKey(it) }.toSet() }) {
                        Text("全选")
                    }
                    TextButton(onClick = { selected = emptySet() }) { Text("清空") }
                }
                // 列表限高并自己滚：实例多到几十条时，对话框不能被撑到屏幕外，
                // 否则底下的「保存」按钮点不到。
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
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
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    if (instance.group.isBlank()) "未分组" else "组 " + instance.group,
                                    style = MaterialTheme.typography.bodySmall,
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
            // 一条都没勾就没什么可存的，按钮直接灰掉，省得点了没反应还得猜为什么。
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
 * 整组改名（新名字留空 = 整组解散）。
 *
 * 与 [GroupDialog] 分开写：那个改的是「一条实例的组名」，标题与说明都在讲一条实例；
 * 这个动的是整组，得先把「会一起改几条」说出来，否则用户不知道自己在批量操作。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GroupRenameDialog(
    group: String,
    count: Int,
    knownGroups: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(group) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("给「" + group + "」改名") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "这组现在有 " + count + " 个实例，改完一起换名字。留空就是解散这一组" +
                        "（实例本身不动，只是回到未分组）。",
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
                val others = knownGroups.filter { it != group }
                if (others.isNotEmpty()) {
                    Text(
                        "改成一个已有的组就是合并：",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        others.forEach { name ->
                            AssistChip(onClick = { text = name }, label = { Text(name) })
                        }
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
