package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.server.ServerBackup
import io.github.huang404yan.platypus.core.engine.server.ServerSchedule

/**
 * 备份与定时那张卡。
 *
 * 三件事放一张卡里，因为它们都属于「这个服务端放着自己跑」：立即备份、按点做事、崩了自己起来。
 * 分成三张卡会让用户以为配置互不相干，而实际上它们共享同一个 [ServerSchedule.Policy]。
 */
@Composable
internal fun ServerScheduleCard(
    policy: ServerSchedule.Policy,
    /** 备份目录在这台机器上已经存在几份；只用来显示，不参与判断。 */
    existingBackups: Int,
    busy: Boolean,
    /** 备份失败的说明；成功时是空串。 */
    backupNotice: String,
    backupNoticeIsError: Boolean,
    onBackupNow: () -> Unit,
    onChange: (ServerSchedule.Policy) -> Unit,
) {
    val strings = LocalUiStrings.current
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(
                strings[UiText.SCHED_CARD_TITLE],
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )

            // —— 立即备份 ——
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(strings[UiText.SCHED_BACKUP_TITLE], style = MaterialTheme.typography.bodySmall)
                    Text(
                        serverBackupSummaryText(existingBackups, strings),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(onClick = onBackupNow, enabled = !busy) {
                    Text(strings[if (busy) UiText.SCHED_BACKUP_BUSY else UiText.SCHED_BACKUP_NOW])
                }
            }
            if (backupNotice.isNotBlank()) {
                Text(
                    backupNotice,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (backupNoticeIsError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            // —— 崩溃自动重启 ——
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                Checkbox(
                    checked = policy.autoRestart.enabled,
                    onCheckedChange = { on ->
                        onChange(policy.copy(autoRestart = policy.autoRestart.copy(enabled = on)))
                    },
                )
                Column(Modifier.weight(1f)) {
                    Text(strings[UiText.SCHED_RESTART_TITLE], style = MaterialTheme.typography.bodySmall)
                    Text(
                        serverAutoRestartText(policy.autoRestart, strings),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // —— 定时任务 ——
            Text(strings[UiText.SCHED_TASKS_TITLE], style = MaterialTheme.typography.bodySmall)
            Text(
                strings[UiText.SCHED_TASKS_HINT],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            policy.tasks.forEachIndexed { index, task ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    OutlinedTextField(
                        value = task.at,
                        onValueChange = { text ->
                            val next = policy.tasks.toMutableList()
                            next[index] = task.copy(at = text)
                            onChange(policy.copy(tasks = next))
                        },
                        label = { Text(strings[UiText.SCHED_TASK_AT_LABEL]) },
                        singleLine = true,
                        isError = task.at.isNotBlank() && !task.valid,
                        modifier = Modifier.width(110.dp),
                    )
                    OutlinedTextField(
                        value = task.command,
                        onValueChange = { text ->
                            val next = policy.tasks.toMutableList()
                            next[index] = task.copy(command = text)
                            onChange(policy.copy(tasks = next))
                        },
                        label = { Text(strings[UiText.SCHED_TASK_COMMAND_LABEL]) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = {
                            val next = policy.tasks.toMutableList()
                            next.removeAt(index)
                            onChange(policy.copy(tasks = next))
                        },
                    ) { Text(strings[UiText.SCHED_TASK_DELETE]) }
                }
                if (task.at.isNotBlank() && !task.valid) {
                    Text(
                        strings[UiText.SCHED_TASK_BAD_TIME],
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            TextButton(
                onClick = { onChange(policy.copy(tasks = policy.tasks + ServerSchedule.Task())) },
            ) { Text(strings[UiText.SCHED_TASK_ADD]) }
        }
    }
}

/** 备份那行说明：几份、放在哪。没有备份时不留空白。 */
internal fun serverBackupSummaryText(existing: Int, strings: UiStrings = UiStringsZhCn): String =
    strings.schedBackupSummary(existing, ServerBackup.BACKUP_DIR_NAME, ServerBackup.DEFAULT_KEEP)

/** 自动重启那行说明。关着时也要说清打开会怎样。 */
internal fun serverAutoRestartText(
    config: ServerSchedule.AutoRestart,
    strings: UiStrings = UiStringsZhCn,
): String {
    if (!config.enabled) return strings[UiText.SCHED_RESTART_OFF]
    val steps = config.delaysSeconds.joinToString("→") { it.toString() }
    return strings.schedRestartSummary(steps, config.stopAfter)
}
