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
import io.github.huang404yan.platypus.core.engine.instance.GameRootRelocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames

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
) {
    var targetText by remember { mutableStateOf("") }
    var plan by remember { mutableStateOf<GameRootRelocation.Plan?>(null) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun recheck() {
        val from = currentRoot.trim()
        val to = targetText.trim()
        if (from.isEmpty()) {
            onNotice("还没设置游戏目录，没有可搬的东西。", true)
            plan = null
            return
        }
        if (to.isEmpty()) {
            onNotice("先选一个新位置。", true)
            plan = null
            return
        }
        scope.launch {
            busy = true
            progress = "正在清点…"
            val checked = withContext(Dispatchers.IO) { GameRootRelocation.plan(parsePath(from), parsePath(to)) }
            plan = checked
            progress = ""
            busy = false
            if (!checked.ok) {
                onNotice(checked.blockers.first(), true)
            } else {
                onNotice("可以搬：" + checked.files + " 个文件，" + GameRootRelocation.mbText(checked.bytes) + "。", false)
            }
        }
    }

    fun startMove() {
        val from = currentRoot.trim()
        val to = targetText.trim()
        if (from.isEmpty() || to.isEmpty()) return
        scope.launch {
            busy = true
            progress = "正在复制…"
            val done = withContext(Dispatchers.IO) {
                GameRootRelocation.relocate(parsePath(from), parsePath(to)) { files, bytes ->
                    progress = "已复制 " + files + " 个文件（" + GameRootRelocation.mbText(bytes) + "）"
                }
            }
            busy = false
            progress = ""
            when (done) {
                is Outcome.Ok -> {
                    val result = done.value
                    if (!result.verified) {
                        onNotice(
                            "复制完了，但两个目录的文件数对不上。旧目录一个文件都没动，" +
                                "先去看看新位置缺了什么，或者对着磁盘空间查一查。",
                            true,
                        )
                        return@launch
                    }
                    val rewrote = withContext(Dispatchers.IO) { rewriteAfterRelocation(backend, from, to) }
                    if (rewrote is Outcome.Failed) {
                        onNotice(
                            "文件都复制好了，但改登记时出错：" + rewrote.reason.message +
                                "。新目录是 " + to + "，可以手动在下面改成它。",
                            true,
                        )
                        return@launch
                    }
                    onRelocated(to)
                    onNotice(
                        "搬好了：" + result.files + " 个文件（" + GameRootRelocation.mbText(result.bytes) +
                            "）。旧目录还在原地，确认新的能进游戏之后再自己删 —— 启动器不替你删。",
                        false,
                    )
                    plan = null
                    targetText = ""
                }
                is Outcome.Failed -> onNotice(done.reason.message + " " + done.reason.hint.orEmpty(), true)
                Outcome.Cancelled -> onNotice("这次搬迁取消了。", false)
            }
        }
    }

    SettingCard(
        "数据目录换盘",
        "把整个游戏目录（版本、存档、模组、库）搬到另一块盘。" +
            "只复制、不删除：旧目录会原封不动留在那儿，确认新的能进游戏之后你再自己删。",
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = targetText,
                onValueChange = {
                    targetText = it
                    // 改了目标就作废上一次的检查结果：拿着旧结论点「开始搬迁」正是最容易出事的地方。
                    plan = null
                },
                modifier = Modifier.weight(1f),
                label = { Text("搬到（新目录，必须不存在或为空）") },
                singleLine = true,
                enabled = enabled && !busy,
                placeholder = { Text("例如 E:\\mc") },
            )
            OutlinedButton(
                onClick = {
                    pickDirectory(
                        backend?.filePickers,
                        "选择新位置",
                        targetText,
                        onFailure = { onNotice(it, true) },
                    )?.let {
                        targetText = it.text
                        plan = null
                    }
                },
                enabled = enabled && !busy,
            ) { Text("选择…") }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(onClick = { recheck() }, enabled = enabled && !busy) { Text("检查") }
            Button(
                onClick = { startMove() },
                enabled = enabled && !busy && plan?.ok == true,
            ) { Text("开始搬迁") }
            if (busy) {
                CircularProgressIndicator(
                    Modifier
                        .width(18.dp)
                        .semantics { contentDescription = AccessibleNames.progress("正在搬游戏目录") },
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
                    "；新位置可用 " + GameRootRelocation.mbText(shown.targetFreeBytes)
                } else {
                    ""
                }
                Text(
                    "要搬 " + shown.files + " 个文件，共 " + GameRootRelocation.mbText(shown.bytes) + free,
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
    backend: LauncherBackend?,
    oldRoot: String,
    newRoot: String,
): Outcome<Unit> {
    val settingsRepo = backend?.settings
    if (settingsRepo != null) {
        val written = runCatching {
            settingsRepo.edit { current ->
                val moved = GameRootRelocation.relocatePathText(oldRoot, newRoot, current.defaultGameRoot)
                current.copy(defaultGameRoot = moved ?: newRoot.trim())
            }
        }
        val failure = written.exceptionOrNull()
        if (failure != null) {
            return Outcome.Failed(
                FailureReason(
                    stage = GameRootRelocation.STAGE_COPY,
                    message = "写设置失败：" + (failure.message ?: failure.javaClass.simpleName),
                ),
            )
        }
    }
    val instanceRepo = backend?.instances
    if (instanceRepo != null) {
        val all = runCatching { instanceRepo.list() }.getOrDefault(emptyList())
        val moved = GameRootRelocation.relocateInstances(oldRoot, newRoot, all)
        for (instance in moved) {
            val before = all.firstOrNull { it.id == instance.id }
            if (before == null || before.directory == instance.directory) continue
            val saved = runCatching { instanceRepo.save(instance) }
            val failure = saved.exceptionOrNull()
            if (failure != null) {
                return Outcome.Failed(
                    FailureReason(
                        stage = GameRootRelocation.STAGE_COPY,
                        message = "改实例登记失败（" + instance.name + "）：" +
                            (failure.message ?: failure.javaClass.simpleName),
                    ),
                )
            }
        }
    }
    val serverRepo = backend?.servers
    if (serverRepo != null) {
        val servers = runCatching { serverRepo.list() }.getOrDefault(emptyList())
        for (server in servers) {
            val moved = GameRootRelocation.relocatePathText(oldRoot, newRoot, server.directory) ?: continue
            val saved = runCatching { serverRepo.save(server.copy(directory = moved)) }
            val failure = saved.exceptionOrNull()
            if (failure != null) {
                return Outcome.Failed(
                    FailureReason(
                        stage = GameRootRelocation.STAGE_COPY,
                        message = "改服务端登记失败（" + server.name + "）：" +
                            (failure.message ?: failure.javaClass.simpleName),
                    ),
                )
            }
        }
    }
    return Outcome.Ok(Unit)
}

