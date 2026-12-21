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
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiText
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
    val strings = LocalUiStrings.current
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
        when (val loaded = withContext(Dispatchers.IO) { ServerListFile.read(gameDir, strings) }) {
            is Outcome.Ok -> {
                draft = loaded.value.servers
                notice = ""
                noticeIsError = false
            }
            is Outcome.Failed -> speak(
                strings.reasonLine(loaded.reason.message.trim(), loaded.reason.hint?.trim().orEmpty()),
                error = true,
            )
            Outcome.Cancelled -> Unit
        }
        dirty = false
        loading = false
    }

    fun save() {
        if (busy) return
        busy = true
        scope.launch {
            val done = withContext(Dispatchers.IO) { ServerListFile.write(gameDir, draft, strings) }
            busy = false
            speak(serverListNotice(done, strings), error = done is Outcome.Failed)
            if (done is Outcome.Ok) dirty = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(strings[UiText.SAVES_BACK_TO_DETAIL]) }
            Spacer(Modifier.width(Space.SM))
            Text(
                strings[UiText.SLIST_TITLE],
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(
            strings.serverListTargetNote(
                gameDir.child(ServerListFile.FILE_NAME).text,
                ServerListFile.BACKUP_NAME,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        ServerListCard(strings[UiText.SLIST_CARD_TITLE]) {
            if (loading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        Modifier
                            .size(16.dp)
                            .semantics {
                                contentDescription = AccessibleNames.progress(strings[UiText.SLIST_READING], strings)
                            },
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(Space.SM))
                    Text(strings[UiText.SLIST_READING_ELLIPSIS], style = MaterialTheme.typography.bodySmall)
                }
                return@ServerListCard
            }
            Text(
                serverListSummary(ServerList(draft), strings),
                style = MaterialTheme.typography.bodyMedium,
            )
            draft.forEachIndexed { index, entry ->
                ServerListRow(
                    index = index,
                    entry = entry,
                    strings = strings,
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
            Row(horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                OutlinedButton(
                    onClick = {
                        draft = draft + ServerListEntry(name = "", ip = "")
                        dirty = true
                    },
                    enabled = !busy,
                ) { Text(strings[UiText.SLIST_ADD]) }
                OutlinedButton(
                    onClick = { save() },
                    enabled = !busy && !loading,
                ) { Text(if (busy) strings[UiText.SLIST_SAVING] else strings[UiText.DETAIL_SAVE]) }
                OutlinedButton(
                    onClick = {
                        notice = shellNotice(
                            openFolder(backend?.systemShell, gameDir, strings),
                            strings[UiText.SLIST_DIR_OPENED],
                            strings,
                        )
                    },
                ) { Text(strings[UiText.SLIST_OPEN_DIR]) }
            }
            if (dirty) {
                Text(
                    strings[UiText.SLIST_DIRTY],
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
    strings: UiStrings,
    enabled: Boolean,
    onChange: (ServerListEntry) -> Unit,
    onRemove: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Space.XS),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.SM), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = entry.name,
                onValueChange = { onChange(entry.copy(name = it)) },
                modifier = Modifier.width(200.dp),
                label = { Text(strings[UiText.SLIST_NAME_LABEL]) },
                singleLine = true,
                enabled = enabled,
            )
            OutlinedTextField(
                value = entry.ip,
                onValueChange = { onChange(entry.copy(ip = it)) },
                modifier = Modifier.weight(1f),
                label = { Text(strings[UiText.SLIST_ADDR_LABEL]) },
                singleLine = true,
                isError = serverListAddressProblem(entry.ip, strings) != null && entry.ip.isNotBlank(),
                enabled = enabled,
            )
            TextButton(onClick = onRemove, enabled = enabled) { Text(strings[UiText.SLIST_DELETE]) }
        }
        val problem = serverListAddressProblem(entry.ip, strings)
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
            modifier = Modifier.padding(Space.MD),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}
