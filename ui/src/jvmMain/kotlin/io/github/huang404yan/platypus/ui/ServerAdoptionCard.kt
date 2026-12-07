package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.engine.server.ServerAdoption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 接管已有服务器那张卡。
 *
 * 为什么单独一张：它与「装一个新的」是两件事，混在一起会让用户以为接管也要重下一份。
 * 卡上先「检查」再「接管」，检查那步把认出的是什么、依据是什么摆出来 —— 识别必然会有
 * 认错的时候，用户唯一能判断该不该信的办法就是看依据。
 */
@Composable
internal fun ServerAdoptionCard(
    backend: LauncherBackend?,
    enabled: Boolean,
    /** 接管成功后回调（用于刷新登记列表）。 */
    onAdopted: () -> Unit,
    onNotice: (text: String, isError: Boolean) -> Unit,
) {
    var dirText by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<ServerAdoption.Detected?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    /** 这张卡还没整体迁 i18n，先把内核名与收尾那句话跟着界面语言走。 */
    val strings = LocalUiStrings.current

    fun recheck() {
        val text = dirText.trim()
        if (text.isEmpty()) {
            onNotice("先选一个已有的服务端目录。", true)
            found = null
            return
        }
        scope.launch {
            busy = true
            val result = withContext(Dispatchers.IO) { ServerAdoption.detect(parsePath(text)) }
            busy = false
            when (result) {
                is Outcome.Ok -> {
                    found = result.value
                    onNotice("认出来了：" + result.value.titleOf(strings) + "。", false)
                }
                is Outcome.Failed -> {
                    found = null
                    onNotice(result.reason.message + " " + result.reason.hint.orEmpty(), true)
                }
                Outcome.Cancelled -> onNotice("这次检查取消了。", false)
            }
        }
    }

    fun adopt() {
        val text = dirText.trim()
        if (text.isEmpty()) return
        val repo = backend?.servers
        if (repo == null) {
            onNotice("后端没装配，接管后无法登记。", true)
            return
        }
        scope.launch {
            busy = true
            val entryId = "server-" + System.currentTimeMillis().toString(36)
            val done = withContext(Dispatchers.IO) { ServerAdoption.adopt(parsePath(text), entryId) }
            busy = false
            when (done) {
                is Outcome.Ok -> {
                    val result = done.value
                    val entry = io.github.huang404yan.platypus.core.engine.install.ServerEntry(
                        id = result.entryId,
                        name = result.name,
                        kind = result.detected.kind,
                        gameVersion = result.detected.gameVersion,
                        loaderVersion = result.detected.loaderVersion.ifBlank { null },
                        directory = result.detected.dir.text,
                        memoryMb = if (result.detected.memoryMb > 0) result.detected.memoryMb else 4096,
                    )
                    val saved = withContext(Dispatchers.IO) { runCatching { repo.save(entry) }.exceptionOrNull() }
                    if (saved != null) {
                        onNotice("文件都看过了，但登记没写进去：" + (saved.message ?: saved.javaClass.simpleName), true)
                        return@launch
                    }
                    onNotice(result.summary(strings), false)
                    found = null
                    dirText = ""
                    onAdopted()
                }
                is Outcome.Failed -> onNotice(done.reason.message + " " + done.reason.hint.orEmpty(), true)
                Outcome.Cancelled -> onNotice("这次接管取消了。", false)
            }
        }
    }

    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("接管已有服务器", style = MaterialTheme.typography.bodyMedium) 
            Text(
                "手上已经有一份服务端目录（朋友拷来的、自己以前搭的），直接登记进来，不用重下一遍。" +
                    "只读识别，唯一的写操作是把原开服脚本备份一份 —— 原文件一个字都不动。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = dirText,
                onValueChange = {
                    dirText = it
                    found = null
                },
                modifier = Modifier.weight(1f),
                label = { Text("服务端目录（含 server.jar 或 start.bat）") },
                singleLine = true,
                enabled = enabled && !busy,
                placeholder = { Text("例如 D:\\mc-server") },
            )
            OutlinedButton(
                onClick = {
                    pickDirectory(
                        backend?.filePickers,
                        "选择服务端目录",
                        dirText,
                        onFailure = { onNotice(it, true) },
                    )?.let {
                        dirText = it.text
                        found = null
                    }
                },
                enabled = enabled && !busy,
            ) { Text("选择…") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { recheck() }, enabled = enabled && !busy) { Text("检查") }
            Button(onClick = { adopt() }, enabled = enabled && !busy && found != null && dirText.isNotBlank()) {
                Text("接管")
            }
        }

        val shown = found
        if (shown != null) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    shown.titleOf(strings),
                    style = MaterialTheme.typography.bodyMedium,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                )
                Text(
                    "依据：" + shown.evidence,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (shown.memoryMb > 0) {
                    Text(
                        "原脚本里的内存：" + shown.memoryMb + " MB；端口 " + shown.port,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val scriptName = shown.script?.name
                if (scriptName != null) {
                    Text(
                        "开服脚本：" + scriptName + "（接管时备份一份，原件不动）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        }
    }
}
