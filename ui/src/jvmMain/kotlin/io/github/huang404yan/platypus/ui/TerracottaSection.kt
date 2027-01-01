package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.lan.Terracotta
import io.github.huang404yan.platypus.core.engine.lan.TerracottaClient
import io.github.huang404yan.platypus.core.engine.lan.TerracottaInstaller
import io.github.huang404yan.platypus.core.engine.lan.TerracottaRelease
import io.github.huang404yan.platypus.core.engine.lan.TerracottaReleases
import io.github.huang404yan.platypus.core.engine.lan.TerracottaState
import io.github.huang404yan.platypus.core.engine.lan.TerracottaStages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 联机页里的「陶瓦联机」卡：一键建房 / 加入，拿到房间码发给朋友。
 *
 * 为什么把陶瓦单独做一张卡而不是塞进上面的局域网流程：两者解决的完全是两个问题。
 * 上面那套是「两台机器在同一个 Wi-Fi 里，把地址填对就行」；陶瓦是「跨网络，
 * 让中间那台公网服务器替你们打洞」。混在一起用户会以为「本地扫不到就点这个」，
 * 而实际上是「不在同一个网里才需要它」。
 *
 * 三条与 PCL 自编版对齐的界面规矩：
 *  1. **不打包二进制**。Terracotta 是 AGPL-3.0，鸭嘴兽是 Apache-2.0 且公开发布产物，
 *     把它的二进制塞进我们的分发包会触发传染条款（见 docs/21 的决策 A）。
 *     所以这里只有「安装 / 更新」一个动作，由用户触发、下载到用户自己的盘上。
 *  2. **房主态没有直连地址**。陶瓦给房主的那个 url 是游客本机的回环地址，房主拿到也发不出去，
 *     所以房主态干脆不显示「复制直连地址」—— 留着一个必定失败的按钮比没有更糟。
 *  3. **对端消失要说清是谁走了**。房主关游戏后，游客侧的游戏只会说「连接中断」，
 *     界面必须补一句「房主已断开」，否则用户会反复去连一个已经死掉的房间。
 *
 * 游戏进程句柄不在这里：启动页与联机页是两个页面，拿不到对方的状态。
 * 所以 PCL 那条「游戏关闭后提前 30 秒软提示」这里没有，只能等陶瓦自己报。
 */
@Composable
internal fun TerracottaSection(
    gameRoot: String?,
    backend: LauncherBackend? = null,
    uiMode: UiMode = UiMode.DEFAULT,
    onNotice: (String) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val strings = LocalUiStrings.current
    val downloadPrefs = LocalDownloadPreferences.current

    // 目录跟着游戏根目录走：陶瓦是「这份游戏目录的附属物」，换个目录就该重新装一份。
    val root = remember(gameRoot) {
        val text = gameRoot?.trim()?.trim('"')?.takeIf { it.isNotBlank() }
        if (text == null) null else parsePath(text)
    }
    val dir = remember(root) { root?.let { Terracotta.dirOf(it) } }
    val client = remember(dir) { dir?.let { TerracottaClient(it) } }

    var installed by remember(dir) { mutableStateOf(dir != null && Terracotta.isInstalled(dir)) }
    // 本地记着的版本号与在线查到的最新版。前者来自安装时写下的小文件，后者只读不写。
    var installedVersion by remember(dir) { mutableStateOf(dir?.let { TerracottaInstaller.readInstalledVersion(it) }.orEmpty()) }
    var latestVersion by remember(dir) { mutableStateOf("") }
    var latestProblem by remember(dir) { mutableStateOf("") }
    var state by remember(dir) { mutableStateOf(TerracottaState()) }
    var busy by remember(dir) { mutableStateOf("") }
    var notice by remember(dir) { mutableStateOf("") }
    var roomInput by remember(dir) { mutableStateOf("") }
    var lastStage by remember(dir) { mutableStateOf("") }
    // 对端消失的专用文案。必须跨轮询保持：只在阶段切换那一秒显示，会被下一帧覆盖回通用文案。
    var overrideText by remember(dir) { mutableStateOf("") }

    fun copy(text: String, label: String) {
        notice = shellNotice(copyText(backend?.systemShell, text, strings), strings.linkTerracottaCopied(label, text), strings)
    }

    // 每秒轮询一次。只在装了之后才轮询：没装的时候轮询什么都拿不到，白花一个协程。
    // 轮询走 autoStart = false —— 看一眼不该把进程拉起来，那是「建房」「加入」才做的事。
    LaunchedEffect(dir, installed) {
        if (!installed || client == null) return@LaunchedEffect
        while (true) {
            val fresh = readState(client)
            state = fresh
            val stage = if (fresh.ok) fresh.stage else ""
            if (stage != lastStage) {
                // 阶段迁移：先清旧文案，再按「从哪来、到哪去」决定要不要说一句重话。
                overrideText = ""
                if (stage == TerracottaStages.EXCEPTION) {
                    if (lastStage == TerracottaStages.GUEST_OK) {
                        // 游客侧不清房间码：exception 也可能只是本机网络抖了一下，
                        // 房主的房间还在，同一个码多半还能重连。清掉等于逼用户重新找房主要码。
                        overrideText = Terracotta.noteGuestEnded(strings)
                    } else if (lastStage == TerracottaStages.HOST_OK) {
                        // 房主侧必须清：游戏进程没了，这个码定义上就是死的，留着只会被复制走。
                        overrideText = Terracotta.noteHostEnded(strings)
                    }
                }
                lastStage = stage
            }
            delay(1000)
        }
    }

    // 装上之后问一句官方最新是哪个版本。只用于显示「有新版本」提示，不自动动用户的文件。
    // 失败（限流、断网、空壳包没配地址）只留一句原因，不打扰用户。
    LaunchedEffect(dir, installed) {
        if (!installed) return@LaunchedEffect
        val latest = withContext(Dispatchers.IO) { TerracottaReleases.fetchLatest(strings) }
        val view = latestVersionView(latest)
        if (!view.cancelled) {
            latestVersion = view.version
            latestProblem = view.problem
        }
    }

    /**
     * 装 / 建房 / 复位 / 关闭 / 更新 / 加入六个动作共用一段外壳：置忙、跑、说话、放开。
     *
     * [block] 直接给 [Outcome]，而不是「一个会抛的 String」：陶瓦安装那两步在 core 里
     * 早就是三态了，以前在这里用 `.orThrowWithHint()` 翻回异常、再被 catch 接住，
     * 等于把「用户取消」和「装坏了」压成同一句红字。现在三态各说各的。
     *
     * 不把 block 整个包进 `withContext(Dispatchers.IO)`：这几个块里要写 Compose 状态
     * （`installed`、`state`、`roomInput`），得留在主线程；真正碰盘和网络的部分
     * 由 block 自己 withContext 圈起来。
     */
    fun run(label: String, block: suspend () -> Outcome<String>) {
        if (busy.isNotBlank()) return
        busy = label
        scope.launch {
            try {
                val text = terracottaActionText(block(), strings)
                if (text.isNotBlank()) notice = text
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 兜底：这六个动作在 core 里不抛，但 client 之类的外围代码仍可能抛。
                notice = e.message ?: e.toString()
            } finally {
                busy = ""
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (uiMode == UiMode.SIMPLE) Color.Transparent
            else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(Modifier.padding(Space.LG), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    strings[UiText.LINK_TC_TITLE],
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(Space.MD))
                Text(
                    when {
                        dir == null -> strings[UiText.LINK_TC_STATUS_PICK_ROOT]
                        !installed -> strings[UiText.LINK_TC_STATUS_NOT_INSTALLED]
                        busy.isNotBlank() -> busy
                        else -> Terracotta.stageText(state.stage, strings)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.stage == TerracottaStages.EXCEPTION) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            Text(
                strings[UiText.LINK_TC_INTRO],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (dir == null) {
                TerracottaHint(strings[UiText.LINK_TC_NEED_ROOT], true)
                return@Column
            }

            // ── 未安装：只给「安装」 ──────────────────────────────────────────
            if (!installed) {
                TerracottaHint(Terracotta.notInstalledText(strings))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = {
                            run(strings[UiText.LINK_TC_BUSY_INSTALL]) {
                                // onProgress 必须写名字：ensure 的最后一个参数是 force（Boolean），
                                // 尾随 lambda 会绑到 force 上，报「但这里要 Boolean」。
                                val done = TerracottaInstaller.ensure(
                                    dir,
                                    onProgress = { p ->
                                        busy = if (p.total > 0L) {
                                            p.step + "（" + (p.fraction * 100).toInt() + "%）"
                                        } else {
                                            p.step
                                        }
                                    },
                                    checkUpdate = true,
                                    strings = strings,
                                    preferences = downloadPrefs,
                                )
                                when (done) {
                                    is Outcome.Ok -> {
                                        installed = true
                                        installedVersion = TerracottaInstaller.readInstalledVersion(dir).orEmpty()
                                        Outcome.Ok(
                                            strings.linkTerracottaInstalled(
                                                installedVersion.ifBlank { strings[UiText.LINK_TC_VERSION_UNKNOWN] },
                                                done.value.name,
                                            ),
                                        )
                                    }
                                    is Outcome.Failed -> done
                                    Outcome.Cancelled -> Outcome.Cancelled
                                }
                            }
                        },
                        enabled = busy.isBlank(),
                    ) { Text(if (busy.isNotBlank()) busy else strings[UiText.LINK_TC_ACTION_INSTALL]) }
                    Spacer(Modifier.width(Space.MD))
                    Text(
                        strings.linkTerracottaDownloadSize("8 MB", dir.text),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    strings[UiText.LINK_TC_WHY_NOT_BUNDLED],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@Column
            }

            // ── 已安装：状态 + 动作 ─────────────────────────────────────────
            val statusText = if (overrideText.isNotBlank()) {
                overrideText
            } else {
                Terracotta.statusText(state, strings = strings)
            }
            SelectionContainer {
                Text(
                    statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.stage == TerracottaStages.EXCEPTION && overrideText.isBlank()) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }

            // 建房 / 复位 / 关闭三个动作
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        run(strings[UiText.LINK_TC_BUSY_HOST]) {
                            withContext(Dispatchers.IO) { client?.host(strings = strings).orEmpty() }.also {
                                state = client?.let { readState(it) } ?: TerracottaState()
                            }
                            Outcome.Ok("")
                        }
                    },
                    enabled = busy.isBlank() && client != null,
                ) { Text(strings[UiText.LINK_TC_ACTION_HOST]) }
                Spacer(Modifier.width(Space.SM))
                OutlinedButton(
                    onClick = {
                        run(strings[UiText.LINK_TC_BUSY_RESET]) {
                            withContext(Dispatchers.IO) { client?.reset() }
                            roomInput = ""
                            lastStage = ""
                            overrideText = ""
                            state = TerracottaState()
                            Outcome.Ok(strings[UiText.LINK_TC_RESET_DONE])
                        }
                    },
                    enabled = busy.isBlank() && state.ok,
                ) { Text(strings[UiText.LINK_TC_ACTION_RESET]) }
                Spacer(Modifier.width(Space.SM))
                TextButton(
                    onClick = {
                        run(strings[UiText.LINK_TC_BUSY_SHUTDOWN]) {
                            withContext(Dispatchers.IO) { client?.shutdown() }
                            lastStage = ""
                            overrideText = ""
                            state = TerracottaState()
                            Outcome.Ok(strings[UiText.LINK_TC_SHUTDOWN_DONE])
                        }
                    },
                    enabled = busy.isBlank() && state.ok,
                ) { Text(strings[UiText.LINK_TC_ACTION_SHUTDOWN]) }
                Spacer(Modifier.width(Space.SM))
                OutlinedButton(
                    onClick = {
                        run(strings[UiText.LINK_TC_BUSY_UPDATE]) {
                            // 更新前先把正在跑的进程停掉：Windows 上正在执行的 exe 是锁着的，
                            // 直接覆盖会解压失败，报一个「拒绝访问」让人摸不着头脑。
                            withContext(Dispatchers.IO) { client?.shutdown() }
                            lastStage = ""
                            overrideText = ""
                            state = TerracottaState()
                            val done = TerracottaInstaller.ensure(
                                dir,
                                onProgress = { p ->
                                    busy = if (p.total > 0L) {
                                        p.step + "（" + (p.fraction * 100).toInt() + "%）"
                                    } else {
                                        p.step
                                    }
                                },
                                checkUpdate = true,
                                strings = strings,
                                preferences = downloadPrefs,
                            )
                            when (done) {
                                is Outcome.Ok -> {
                                    installedVersion = TerracottaInstaller.readInstalledVersion(dir).orEmpty()
                                    installed = true
                                    // 装完再问一次在线最新。不能直接把 latestVersion 写成 installedVersion ——
                                    // 查不到官方版本时 ensure 会退回内置版本，那样写会把「其实没查到」说成「已是最新」。
                                    val latest = withContext(Dispatchers.IO) {
                                        TerracottaReleases.fetchLatest(strings)
                                    }
                                    val view = latestVersionView(latest)
                                    if (!view.cancelled) {
                                        latestVersion = view.version
                                        latestProblem = view.problem
                                    }
                                    Outcome.Ok(
                                        strings.linkTerracottaUpdated(
                                            installedVersion.ifBlank { strings[UiText.LINK_TC_VERSION_UNKNOWN] },
                                            done.value.name,
                                        ),
                                    )
                                }
                                is Outcome.Failed -> done
                                Outcome.Cancelled -> Outcome.Cancelled
                            }
                        }
                    },
                    enabled = busy.isBlank(),
                ) {
                    Text(
                        if (latestVersion.isNotBlank() && latestVersion != installedVersion) {
                            strings.linkTerracottaUpdateTo(latestVersion)
                        } else {
                            strings[UiText.LINK_TC_ACTION_CHECK_UPDATE]
                        },
                    )
                }
            }

            // 版本一行：本地这份是哪版、官方最新是哪版。查不到就说查不到，不装作没事。
            Text(
                when {
                    installedVersion.isBlank() && latestVersion.isBlank() ->
                        strings.linkTerracottaVersionUnknownNoRecord()
                    latestVersion.isBlank() -> strings.linkTerracottaVersionNoLatest(installedVersion, latestProblem)
                    installedVersion.isBlank() -> strings.linkTerracottaVersionUnknownWithLatest(latestVersion)
                    installedVersion == latestVersion -> strings.linkTerracottaVersionLatest(installedVersion)
                    else -> strings.linkTerracottaVersionDiff(installedVersion, latestVersion)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // 房间码：房主态显示；游客态不显示（游客拿到的是别人的码，自己那份没有意义）
            val room = state.room
            if (state.stage == TerracottaStages.HOST_OK && room.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(strings[UiText.LINK_TC_ROOM_CODE], style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.width(Space.SM))
                    SelectionContainer {
                        Text(
                            room,
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(Modifier.width(Space.MD))
                    OutlinedButton(onClick = { copy(room, strings[UiText.LINK_TC_ROOM_CODE]) }) {
                        Text(strings[UiText.LINK_TC_COPY_ROOM_CODE])
                    }
                }
            }

            // 直连地址：只在游客态显示。房主态那个地址是游客本机的回环地址，房主拿到也发不出去。
            if (!state.isHost && state.stage == TerracottaStages.GUEST_OK) {
                if (state.url.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(strings[UiText.LINK_TC_DIRECT_ADDR], style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.width(Space.SM))
                        SelectionContainer {
                            Text(state.url, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                        }
                        Spacer(Modifier.width(Space.MD))
                        OutlinedButton(onClick = { copy(state.url, strings[UiText.LINK_TC_DIRECT_ADDR]) }) {
                            Text(strings[UiText.LINK_TC_COPY_DIRECT_ADDR])
                        }
                    }
                }
            }
            if (state.isHost && state.stage == TerracottaStages.HOST_OK) {
                Text(
                    strings[UiText.LINK_TC_HOST_NO_DIRECT],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(Space.XS))

            // 加入：输入房间码
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = roomInput,
                    onValueChange = { roomInput = it.take(40) },
                    label = { Text(strings[UiText.LINK_TC_JOIN_LABEL]) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(Space.SM))
                Button(
                    onClick = {
                        run(strings[UiText.LINK_TC_BUSY_JOIN]) {
                            withContext(Dispatchers.IO) { client?.join(roomInput, strings).orEmpty() }.also {
                                state = client?.let { readState(it) } ?: TerracottaState()
                            }
                            Outcome.Ok("")
                        }
                    },
                    enabled = busy.isBlank() && roomInput.isNotBlank(),
                ) { Text(strings[UiText.LINK_TC_ACTION_JOIN]) }
            }

            NoticeFade(notice) { shown -> TerracottaHint(shown) }

            Text(
                strings[UiText.LINK_TC_HOWTO],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    // 顺带把同一句话抛给页面顶部的提示区，用户滚到别处也看得到
    LaunchedEffect(notice) {
        if (notice.isNotBlank()) onNotice(notice)
    }
}

/**
 * 读一次状态。
 *
 * [TerracottaClient.state] 自己已经把「连不上」变成空状态（那是最常见的情况：
 * 没启动、刚退出、正在重启），所以这里只剩两件事：
 *  1. 放到 IO 上下文里 —— 它底下要读锁文件；
 *  2. 取消放行、其余吞掉。
 *
 * 为什么其余也吞掉：这一句在每秒一次的轮询里，抛出去会把整个 `while (true)` 打死，
 * 于是界面从此永远停在最后一帧，看上去像「陶瓦卡住了」。解析失败更可能是守护进程
 * 返回了半截 JSON，下一秒重读就好。
 */
private suspend fun readState(client: TerracottaClient): TerracottaState =
    withContext(Dispatchers.IO) {
        try {
            client.state(false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            TerracottaState()
        }
    }

@Composable
private fun TerracottaHint(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
    )
}

/**
 * 陶瓦动作的三态压成一句给人看的话。
 *
 * 抽出来是为了能被单测直接盯住：安装与更新那两步以前是 `.orThrowWithHint()` 接
 * `try/catch`，用户点取消和装坏了都会走 catch 变成同一句红字，而那段逻辑没有任何
 * 测试能触到。现在取消说取消、失败说原因加下一步。
 */
internal fun terracottaActionText(done: Outcome<String>, strings: UiStrings): String = when (done) {
    is Outcome.Ok -> done.value
    is Outcome.Failed -> describeFailure(done.reason.message, done.reason.hint)
    Outcome.Cancelled -> strings[UiText.LINK_TC_CANCELLED]
}

internal data class LatestVersionView(
    val version: String = "",
    val problem: String = "",
    val cancelled: Boolean = false,
)

/** 查最新版只影响版本提示；取消时保留旧提示，不能把已经装好的那一步说成被取消。 */
internal fun latestVersionView(latest: Outcome<TerracottaRelease>): LatestVersionView = when (latest) {
    is Outcome.Ok -> LatestVersionView(version = latest.value.version)
    is Outcome.Failed -> LatestVersionView(problem = latest.reason.message)
    Outcome.Cancelled -> LatestVersionView(cancelled = true)
}
