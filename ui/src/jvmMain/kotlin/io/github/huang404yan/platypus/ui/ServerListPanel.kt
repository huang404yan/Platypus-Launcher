package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.nbt.ServerList
import io.github.huang404yan.platypus.core.engine.nbt.ServerListEntry
import io.github.huang404yan.platypus.core.engine.nbt.ServerListFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames

/**
 * 多人服务器列表（`servers.dat`）的编辑页。
 *
 * 为什么值得单独一页：这份文件是游戏自己维护的，原版只给「在游戏里一条条加/删」。
 * 换过几个服的人手里往往攒了十几条早就关服的地址，进游戏里一个个点掉要花好几分钟。
 *
 * **写盘前 core 会先备份**（`servers.dat.bak`），所以这一页只需要说清「改了会写到哪里」。
 */
@Composable
internal fun ServerListPanel(
    instance: Instance,
    backend: LauncherBackend? = null,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val layout = remember(instance.directory) {
        runCatching { InstanceLayouts.of(instance) }.getOrNull()
    }
    val gameDir: FsPath = layout?.gameDir ?: parsePath(instance.directory)

    // 草稿：编辑中的那份，点「保存」才落盘。边改边写会让每敲一个字就重写一次文件，
    // 而这个文件一旦写坏，游戏那边是整份列表消失。
    var draft by remember(gameDir) { mutableStateOf<List<ServerListEntry>>(emptyList()) }
    var loading by remember(gameDir) { mutableStateOf(true) }
    var busy by remember(gameDir) { mutableStateOf(false) }
    var notice by remember(gameDir) { mutableStateOf("") }
    var noticeIsError by remember(gameDir) { mutableStateOf(false) }
    var dirty by remember(gameDir) { mutableStateOf(false) }

    fun speak(text: String, error: Boolean = false) {
        notice = text
        noticeIsError = error
    }

    LaunchedEffect(gameDir) {
        loading = true
        when (val loaded = withContext(Dispatchers.IO) { ServerListFile.read(gameDir) }) {
            is Outcome.Ok -> {
                draft = loaded.value.servers
                notice = ""
                noticeIsError = false
            }
            is Outcome.Failed -> speak(describeFailure(loaded.reason.message, loaded.reason.hint), error = true)
            Outcome.Cancelled -> Unit
        }
        dirty = false
        loading = false
    }

    fun save() {
        if (busy) return
        busy = true
        scope.launch {
            val done = withContext(Dispatchers.IO) { ServerListFile.write(gameDir, draft) }
            busy = false
            speak(serverListNotice(done), error = done is Outcome.Failed)
            if (done is Outcome.Ok) dirty = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← 返回详情") }
            Spacer(Modifier.width(8.dp))
            Text("多人服务器", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
        Text(
            "这里的读写目标是 " + gameDir.child(ServerListFile.FILE_NAME).text +
                "。保存前会把原文件复制成 " + ServerListFile.BACKUP_NAME + "，写坏了还能拿回来。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        ServerListCard("服务器") {
            if (loading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        Modifier
                            .size(16.dp)
                            .semantics { contentDescription = AccessibleNames.progress("正在读 servers.dat") },
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("正在读 servers.dat…", style = MaterialTheme.typography.bodySmall)
                }
                return@ServerListCard
            }
            Text(
                serverListSummary(ServerList(draft)),
                style = MaterialTheme.typography.bodyMedium,
            )
            draft.forEachIndexed { index, entry ->
                ServerListRow(
                    index = index,
                    entry = entry,
                    enabled = !busy,
                    onChange = { updated ->
                        draft = draft.toMutableList().also { it[index] = updated }
                        dirty = true
                    },
                    onRemove = {
                        draft = draft.toMutableList().also { it.removeAt(index) }
                        dirty = true
                    },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        draft = draft + ServerListEntry(name = "", ip = "")
                        dirty = true
                    },
                    enabled = !busy,
                ) { Text("添加一条") }
                OutlinedButton(
                    onClick = { save() },
                    enabled = !busy && !loading,
                ) { Text(if (busy) "正在保存…" else "保存") }
                OutlinedButton(
                    onClick = {
                        notice = shellNotice(
                            openFolder(backend?.systemShell, gameDir),
                            "已打开游戏目录。",
                        )
                    },
                ) { Text("打开游戏目录") }
            }
            if (dirty) {
                Text(
                    "有改动还没保存。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            NoticeFade(notice) { shown ->
                Text(
                    shown,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (noticeIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** 一条服务器：名字、地址两个输入框，右边一个删除。 */
@Composable
private fun ServerListRow(
    index: Int,
    entry: ServerListEntry,
    enabled: Boolean,
    onChange: (ServerListEntry) -> Unit,
    onRemove: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = entry.name,
                onValueChange = { onChange(entry.copy(name = it)) },
                modifier = Modifier.width(200.dp),
                label = { Text("名字") },
                singleLine = true,
                enabled = enabled,
            )
            OutlinedTextField(
                value = entry.ip,
                onValueChange = { onChange(entry.copy(ip = it)) },
                modifier = Modifier.weight(1f),
                label = { Text("地址（host 或 host:port）") },
                singleLine = true,
                isError = serverListAddressProblem(entry.ip) != null && entry.ip.isNotBlank(),
                enabled = enabled,
            )
            TextButton(onClick = onRemove, enabled = enabled) { Text("删掉") }
        }
        val problem = serverListAddressProblem(entry.ip)
        if (entry.ip.isNotBlank() && problem != null) {
            Text(
                problem,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun ServerListCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}
