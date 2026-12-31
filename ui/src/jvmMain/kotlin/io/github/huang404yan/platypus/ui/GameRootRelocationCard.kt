package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.GameRootRelocation
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.install.ServerRepository
import io.github.huang404yan.platypus.core.engine.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * 数据目录换盘那张卡。
 *
 * 三步刻意分开：先「检查」把能不能搬说清楚（多大、装不装得下、有没有硬拦的理由），
 * 用户看完再点「开始搬迁」。合并成一个按钮的话，点下去可能当场拒绝、也可能复制半小时，
 * 而用户事先完全不知道会得到哪一种。
 *
 * **只复制，不删原件**：搬完源目录一个字都不动，用户确认新位置能进游戏之后自己删旧的。
 * 这句必须写在卡上 —— 不说的话，用户会以为搬完旧的就没了，或者反过来以为没成功又点一次。
 */
@Composable
internal fun GameRootRelocationCard(
    backend: LauncherBackend?,
    currentRoot: String,
    onRelocated: (newRoot: String) -> Unit,
    onNotice: (text: String, isError: Boolean) -> Unit,
    enabled: Boolean,
    /** 两档渲染差异（docs/94 R6）：完整档卡片承载、简洁档单层。默认完整档：未传即保持旧渲染。 */
    uiMode: UiMode = UiMode.FULL,
) {
    var targetText by remember { mutableStateOf("") }
    var plan by remember { mutableStateOf<GameRootRelocation.Plan?>(null) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val strings = LocalUiStrings.current

    fun recheck() {
        val from = currentRoot.trim()
        val to = targetText.trim()
        if (from.isEmpty()) {
            onNotice(strings[UiText.SETTINGS_RELOCATE_NO_ROOT], true)
            plan = null
            return
        }
        if (to.isEmpty()) {
            onNotice(strings[UiText.SETTINGS_RELOCATE_PICK_FIRST], true)
            plan = null
            return
        }
        scope.launch {
            busy = true
            progress = strings[UiText.SETTINGS_RELOCATE_SCANNING]
            val checked = withContext(Dispatchers.IO) {
                GameRootRelocation.plan(parsePath(from), parsePath(to), strings)
            }
            plan = checked
            progress = ""
            busy = false
            if (!checked.ok) {
                onNotice(checked.blockers.first(), true)
            } else {
                onNotice(strings.relocatePlanOk(checked.files, GameRootRelocation.mbText(checked.bytes)), false)
            }
        }
    }

    fun startMove() {
        val from = currentRoot.trim()
        val to = targetText.trim()
        if (from.isEmpty() || to.isEmpty()) return
        scope.launch {
            busy = true
            progress = strings[UiText.SETTINGS_RELOCATE_COPYING]
            val done = withContext(Dispatchers.IO) {
                GameRootRelocation.relocate(parsePath(from), parsePath(to), strings) { files, bytes ->
                    progress = strings.relocateCopied(files, GameRootRelocation.mbText(bytes))
                }
            }
            busy = false
            progress = ""
            when (done) {
                is Outcome.Ok -> {
                    val result = done.value
                    if (!result.verified) {
                        onNotice(strings[UiText.SETTINGS_RELOCATE_COUNT_MISMATCH], true)
                        return@launch
                    }
                    val rewrote = withContext(Dispatchers.IO) {
                        rewriteAfterRelocation(
                            settingsRepo = backend?.settings,
                            instanceRepo = backend?.instances,
                            serverRepo = backend?.servers,
                            oldRoot = from,
                            newRoot = to,
                            strings = strings,
                        )
                    }
                    when (rewrote) {
                        is Outcome.Failed -> {
                            onNotice(strings.relocateRewriteFailed(rewrote.reason.message, to), true)
                            return@launch
                        }
                        Outcome.Cancelled -> {
                            onNotice(strings[UiText.SETTINGS_RELOCATE_CANCELLED], false)
                            return@launch
                        }
                        is Outcome.Ok -> Unit
                    }
                    onRelocated(to)
                    onNotice(
                        strings.relocateDone(result.files, GameRootRelocation.mbText(result.bytes)),
                        false,
                    )
                    plan = null
                    targetText = ""
                }
                is Outcome.Failed -> onNotice(done.reason.message + " " + done.reason.hint.orEmpty(), true)
                Outcome.Cancelled -> onNotice(strings[UiText.SETTINGS_RELOCATE_CANCELLED], false)
            }
        }
    }

    SettingCard(
        strings[UiText.SETTINGS_RELOCATE_TITLE],
        strings[UiText.SETTINGS_RELOCATE_SUBTITLE],
        uiMode = uiMode,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
        ) {
            OutlinedTextField(
                value = targetText,
                onValueChange = {
                    targetText = it
                    // 改了目标就作废上一次的检查结果：拿着旧结论点「开始搬迁」正是最容易出事的地方。
                    plan = null
                },
                modifier = Modifier.weight(1f),
                label = { Text(strings[UiText.SETTINGS_RELOCATE_TARGET_LABEL]) },
                singleLine = true,
                enabled = enabled && !busy,
                placeholder = { Text(strings[UiText.SETTINGS_RELOCATE_PLACEHOLDER]) },
            )
            OutlinedButton(
                onClick = {
                    pickDirectory(
                        backend?.filePickers,
                        strings[UiText.SETTINGS_RELOCATE_PICK_TITLE],
                        targetText,
                        onFailure = { onNotice(it, true) },
                    )?.let {
                        targetText = it.text
                        plan = null
                    }
                },
                enabled = enabled && !busy,
            ) { Text(strings[UiText.SETTINGS_LAUNCH_PICK]) }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
        ) {
            OutlinedButton(onClick = { recheck() }, enabled = enabled && !busy) { Text(strings[UiText.SETTINGS_RELOCATE_CHECK]) }
            Button(
                onClick = { startMove() },
                enabled = enabled && !busy && plan?.ok == true,
            ) { Text(strings[UiText.SETTINGS_RELOCATE_START]) }
            if (busy) {
                CircularProgressIndicator(
                    Modifier
                        .width(18.dp)
                        .semantics { contentDescription = strings.relocateMovingSpeech() },
                    strokeWidth = 2.dp,
                )
            }
        }

        if (progress.isNotBlank()) {
            Text(
                progress,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val shown = plan
        if (shown != null) {
            if (shown.ok) {
                val free = if (shown.targetFreeBytes >= 0) {
                    strings.relocateFreeSuffix(GameRootRelocation.mbText(shown.targetFreeBytes))
                } else {
                    ""
                }
                Text(
                    strings.relocatePlanLine(shown.files, GameRootRelocation.mbText(shown.bytes), free),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                shown.blockers.forEach { blocker ->
                    Text(
                        "· " + blocker,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

/**
 * 搬迁成功后改写登记：默认游戏目录 + 每个实例的目录 + 每个服务端的目录。
 *
 * 三个都要改，否则会出现「文件在新盘、启动器还指旧盘」—— 那比没搬更糟，因为用户以为搬完了。
 * 服务端目录一般不在游戏目录里，[GameRootRelocation.relocatePathText] 对不在旧根里的路径返回 null，
 * 所以它们天然不受影响；真有人把服务端放进游戏目录时才会跟着改。
 */
internal suspend fun rewriteAfterRelocation(
    settingsRepo: SettingsRepository?,
    instanceRepo: InstanceRepository?,
    serverRepo: ServerRepository?,
    oldRoot: String,
    newRoot: String,
    strings: UiStrings = UiStringsZhCn,
): Outcome<Unit> {
    if (settingsRepo != null) {
        try {
            settingsRepo.edit { current ->
                val moved = GameRootRelocation.relocatePathText(oldRoot, newRoot, current.defaultGameRoot)
                current.copy(defaultGameRoot = moved ?: newRoot.trim())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (failure: Exception) {
            return Outcome.Failed(
                FailureReason(
                    stage = strings.relocateStageCopy,
                    message = strings.relocateWriteSettingsFailed(
                        failure.message ?: failure.javaClass.simpleName,
                    ),
                ),
            )
        }
    }
    if (instanceRepo != null) {
        val all = try {
            instanceRepo.list()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        val moved = GameRootRelocation.relocateInstances(oldRoot, newRoot, all)
        for (instance in moved) {
            val before = all.firstOrNull { it.id == instance.id }
            if (before == null || before.directory == instance.directory) continue
            try {
                instanceRepo.save(instance)
            } catch (e: CancellationException) {
                throw e
            } catch (failure: Exception) {
                return Outcome.Failed(
                    FailureReason(
                        stage = strings.relocateStageCopy,
                        message = strings.relocateInstanceFailed(
                            instance.name,
                            failure.message ?: failure.javaClass.simpleName,
                        ),
                    ),
                )
            }
        }
    }
    if (serverRepo != null) {
        val servers = try {
            serverRepo.list()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        for (server in servers) {
            val moved = GameRootRelocation.relocatePathText(oldRoot, newRoot, server.directory) ?: continue
            val saved = try {
                serverRepo.save(server.copy(directory = moved))
            } catch (e: CancellationException) {
                throw e
            } catch (failure: Exception) {
                return Outcome.Failed(
                    FailureReason(
                        stage = strings.relocateStageCopy,
                        message = strings.relocateServerFailed(
                            server.name,
                            failure.message ?: failure.javaClass.simpleName,
                        ),
                    ),
                )
            }
            when (saved) {
                is Outcome.Ok -> Unit
                is Outcome.Failed -> return Outcome.Failed(
                    FailureReason(
                        stage = strings.relocateStageCopy,
                        message = strings.relocateServerFailed(server.name, saved.reason.message),
                        hint = saved.reason.hint,
                    ),
                )
                Outcome.Cancelled -> return Outcome.Cancelled
            }
        }
    }
    return Outcome.Ok(Unit)
}
