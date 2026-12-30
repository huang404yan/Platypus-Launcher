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
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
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
    val strings = LocalUiStrings.current

    fun recheck() {
        val text = dirText.trim()
        if (text.isEmpty()) {
            onNotice(strings[UiText.ADOPT_NEED_DIR], true)
            found = null
            return
        }
        scope.launch {
            busy = true
            val result = withContext(Dispatchers.IO) { ServerAdoption.detect(parsePath(text), strings) }
            busy = false
            when (result) {
                is Outcome.Ok -> {
                    found = result.value
                    onNotice(strings.adoptRecognized(result.value.titleOf(strings)), false)
                }
                is Outcome.Failed -> {
                    found = null
                    onNotice(strings.reasonLine(result.reason.message, result.reason.hint.orEmpty()), true)
                }
                Outcome.Cancelled -> onNotice(strings[UiText.ADOPT_CHECK_CANCELLED], false)
            }
        }
    }

    fun adopt() {
        val text = dirText.trim()
        if (text.isEmpty()) return
        val repo = backend?.servers
        if (repo == null) {
            onNotice(strings[UiText.ADOPT_NO_BACKEND], true)
            return
        }
        scope.launch {
            busy = true
            val entryId = "server-" + System.currentTimeMillis().toString(36)
            val done = withContext(Dispatchers.IO) { ServerAdoption.adopt(parsePath(text), entryId, strings = strings) }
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
                    val saved = withContext(Dispatchers.IO) { runCancellableCatching { repo.save(entry) }.exceptionOrNull() }
                    if (saved != null) {
                        onNotice(
                            strings.adoptSaveFailed(saved.message ?: saved.javaClass.simpleName),
                            true,
                        )
                        return@launch
                    }
                    onNotice(result.summary(strings), false)
                    found = null
                    dirText = ""
                    onAdopted()
                }
                is Outcome.Failed ->
                    onNotice(strings.reasonLine(done.reason.message, done.reason.hint.orEmpty()), true)
                Outcome.Cancelled -> onNotice(strings[UiText.ADOPT_CANCELLED], false)
            }
        }
    }

    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(strings[UiText.ADOPT_TITLE], style = MaterialTheme.typography.bodyMedium)
            Text(
                strings[UiText.ADOPT_INTRO],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
        ) {
            OutlinedTextField(
                value = dirText,
                onValueChange = {
                    dirText = it
                    found = null
                },
                modifier = Modifier.weight(1f),
                label = { Text(strings[UiText.ADOPT_DIR_LABEL]) },
                singleLine = true,
                enabled = enabled && !busy,
                placeholder = { Text(strings[UiText.ADOPT_DIR_PLACEHOLDER]) },
            )
            OutlinedButton(
                onClick = {
                    pickDirectory(
                        backend?.filePickers,
                        strings[UiText.ADOPT_PICK_DIR],
                        dirText,
                        onFailure = { onNotice(it, true) },
                    )?.let {
                        dirText = it.text
                        found = null
                    }
                },
                enabled = enabled && !busy,
            ) { Text(strings[UiText.ADOPT_PICK_BUTTON]) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
            OutlinedButton(onClick = { recheck() }, enabled = enabled && !busy) { Text(strings[UiText.ADOPT_CHECK]) }
            Button(onClick = { adopt() }, enabled = enabled && !busy && found != null && dirText.isNotBlank()) {
                Text(strings[UiText.ADOPT_ADOPT])
            }
        }

        val shown = found
        if (shown != null) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                Text(
                    shown.titleOf(strings),
                    style = MaterialTheme.typography.bodyMedium,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                )
                Text(
                    strings.adoptEvidence(shown.evidence),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (shown.memoryMb > 0) {
                    Text(
                        strings.adoptMemory(shown.memoryMb, shown.port),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val scriptName = shown.script?.name
                if (scriptName != null) {
                    Text(
                        strings.adoptScript(scriptName),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        }
    }
}
