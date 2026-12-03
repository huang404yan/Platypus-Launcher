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
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "备份与定时",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )

            // —— 立即备份 ——
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("整目录备份", style = MaterialTheme.typography.bodySmall)
                    Text(
                        serverBackupSummaryText(existingBackups),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(onClick = onBackupNow, enabled = !busy) {
                    Text(if (busy) "正在备份…" else "立即备份")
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
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Checkbox(
                    checked = policy.autoRestart.enabled,
                    onCheckedChange = { on ->
                        onChange(policy.copy(autoRestart = policy.autoRestart.copy(enabled = on)))
                    },
                )
                Column(Modifier.weight(1f)) {
                    Text("崩了自动重启", style = MaterialTheme.typography.bodySmall)
                    Text(
                        serverAutoRestartText(policy.autoRestart),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // —— 定时任务 ——
            Text("按点做事", style = MaterialTheme.typography.bodySmall)
            Text(
                "时间写 24 小时制的 04:00。命令留空表示这一刻重启服务端。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            policy.tasks.forEachIndexed { index, task ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedTextField(
                        value = task.at,
                        onValueChange = { text ->
                            val next = policy.tasks.toMutableList()
                            next[index] = task.copy(at = text)
                            onChange(policy.copy(tasks = next))
                        },
                        label = { Text("时刻") },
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
                        label = { Text("命令（留空 = 重启）") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = {
                            val next = policy.tasks.toMutableList()
                            next.removeAt(index)
                            onChange(policy.copy(tasks = next))
                        },
                    ) { Text("删") }
                }
                if (task.at.isNotBlank() && !task.valid) {
                    Text(
                        "这个时刻认不出来，这条不会触发。写成 04:00 这样。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            TextButton(
                onClick = { onChange(policy.copy(tasks = policy.tasks + ServerSchedule.Task())) },
            ) { Text("加一条") }
        }
    }
}

/** 备份那行说明：几份、放在哪。没有备份时不留空白。 */
internal fun serverBackupSummaryText(existing: Int): String {
    val where = "放在服务端目录的 " + ServerBackup.BACKUP_DIR_NAME + " 里，默认留 " + ServerBackup.DEFAULT_KEEP + " 份"
    return if (existing <= 0) "还没有备份。" + where else "已有 " + existing + " 份备份，" + where
}

/** 自动重启那行说明。关着时也要说清打开会怎样。 */
internal fun serverAutoRestartText(config: ServerSchedule.AutoRestart): String {
    if (!config.enabled) return "默认关。配置写错的服会一直崩，自动重启只会把日志刷满。"
    val steps = config.delaysSeconds.joinToString("→") { it.toString() }
    val tail = if (config.stopAfter <= 0) {
        "不限次数"
    } else {
        "连续 " + config.stopAfter + " 次没起来就停手"
    }
    return "退出码不是 0 就当作崩了，等 " + steps + " 秒再拉起；" + tail + "。"
}
