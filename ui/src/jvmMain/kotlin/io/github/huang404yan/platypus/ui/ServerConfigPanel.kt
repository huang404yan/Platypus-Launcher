package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.install.ServerRepository
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.server.PlayerLookup
import io.github.huang404yan.platypus.core.engine.server.PlayerLookupKind
import io.github.huang404yan.platypus.core.engine.server.PropertyField
import io.github.huang404yan.platypus.core.engine.server.PropertyGroups
import io.github.huang404yan.platypus.core.engine.server.PropertyKind
import io.github.huang404yan.platypus.core.engine.server.ServerPlayer
import io.github.huang404yan.platypus.core.engine.server.RconClient
import io.github.huang404yan.platypus.core.engine.server.ServerPlayers
import io.github.huang404yan.platypus.core.engine.server.ServerProperties
import io.github.huang404yan.platypus.core.engine.i18n.memoryDisplayText
import io.github.huang404yan.platypus.core.engine.i18n.memoryInputToMb
import io.github.huang404yan.platypus.core.engine.i18n.memoryMbToInput
import io.github.huang404yan.platypus.core.engine.server.ServerPropertiesView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.huang404yan.platypus.core.engine.server.CommandSend
import io.github.huang404yan.platypus.core.engine.server.changeServerMemory
import io.github.huang404yan.platypus.core.engine.server.registeredServerMemory
import io.github.huang404yan.platypus.core.engine.server.ServerConsoleState
import io.github.huang404yan.platypus.core.engine.server.ServerRuntime

/**
 * 一个服务端目录的配置：`server.properties` 的表单，加上白名单与管理员。
 *
 * 为什么单独做一个子页而不是塞进 [ServerPage]：那一页已经装了两千多行（选版本、选加载器、
 * 进度、登记列表、控制台），再叠十几项配置会变成一堵墙。而配置是「装好之后才要做」的事，
 * 两者不该在同一个视口里抢位置。
 *
 * 三条与后端有关的规矩写在实现里，不只写在这里：
 * ① **服务端正在跑时只读**。原版服务端启动时把 properties 读进内存，之后会自己写回；
 *    我们这时候改盘上的文件，它一保存就被覆盖，用户会以为「改了没生效」。
 * ② 白名单与 OP 两边都动：先把 json 写好（服务端重启后按它算），服务端正在跑时再顺手把
 *    `whitelist add` / `op` 这类命令发进控制台（当场的准入靠它）。两个顺序不能反 —— 先发命令
 *    再写文件的话，中间失败就变成「控制台认了、文件里没有」，重启后又把人挡在外面。
 * ③ 改完 properties 要提示「重启服务端才生效」。原版不读热更新，这一点不写清楚就是坑。
 */
@Composable
internal fun ServerConfigPanel(
    dir: FsPath,
    running: Boolean,
    onBack: () -> Unit,
    /** 把一条命令发进控制台。服务端没在跑时不会被调用。 */
    onSendCommand: suspend (String) -> CommandSend,
    /** 服务端登记仓库；null（预览渲染）时内存行不出现。 */
    repo: ServerRepository? = null,
    /** 内存显示单位偏好（AUTO / MB / GB），只管显示，输入仍按 MB。 */
    memoryUnit: String = "AUTO",
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层加分隔线。默认完整档，未传即保持旧渲染。 */
    uiMode: UiMode = UiMode.FULL,
) {
    val strings = LocalUiStrings.current
    val scope = rememberCoroutineScope()
    var view by remember(dir.text) { mutableStateOf<ServerPropertiesView?>(null) }
    var fields by remember(dir.text) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var problems by remember(dir.text) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var whitelist by remember(dir.text) { mutableStateOf<List<ServerPlayer>>(emptyList()) }
    var ops by remember(dir.text) { mutableStateOf<List<ServerPlayer>>(emptyList()) }
    var notice by remember(dir.text) { mutableStateOf("") }
    var noticeIsError by remember(dir.text) { mutableStateOf(false) }
    var saving by remember(dir.text) { mutableStateOf(false) }
    var dirty by remember(dir.text) { mutableStateOf(false) }

    suspend fun reload() {
        val loaded = withContext(Dispatchers.IO) { ServerProperties.read(dir) }
        view = loaded
        fields = ServerProperties.FIELDS.associate { it.key to ServerProperties.valueOf(loaded, it) }
        problems = emptyMap()
        dirty = false
        val (white, admins) = withContext(Dispatchers.IO) {
            ServerPlayers.whitelist(dir) to ServerPlayers.ops(dir)
        }
        whitelist = white
        ops = admins
    }

    LaunchedEffect(dir.text) { reload() }

    fun speak(text: String, error: Boolean = false) {
        notice = text
        noticeIsError = error
    }

    // suspend：命令可能走 RCON，回执要等（最长 8 秒）。这里的三处调用都在 scope.launch 里，
    // 等的是那个协程，不是界面线程。
    suspend fun deliver(command: String): String = commandNotice(command, onSendCommand(command), strings)

    fun save() {
        val current = view ?: return
        val invalid = problems.filterValues { it.isNotBlank() }
        if (invalid.isNotEmpty()) {
            speak(strings.serverConfigInvalid(invalid.size), error = true)
            return
        }
        if (saving) return
        saving = true
        scope.launch {
            try {
                val written = withContext(Dispatchers.IO) {
                    val next = current.withValues(fields, strings)
                    ServerProperties.write(dir, next, strings) to next
                }
                view = written.second
                dirty = false
                speak(strings.serverConfigSaved(written.first.text, running))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                speak(strings.serverConfigSaveFailed(e.message ?: e::class.simpleName.orEmpty()), error = true)
            } finally {
                saving = false
            }
        }
    }

    fun levelNote(level: Int): String {
        val configured = fields["op-permission-level"]?.trim()?.toIntOrNull() ?: 4
        return levelNotice(level, configured, strings)
    }

    fun addPlayer(name: String, toWhitelist: Boolean, level: Int, done: () -> Unit) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                val lookup: PlayerLookup = ServerPlayers.lookup(name, strings)
                withContext(Dispatchers.IO) {
                    if (toWhitelist) {
                        ServerPlayers.addWhitelist(dir, ServerPlayer(lookup.uuid, lookup.name), strings)
                    } else {
                        ServerPlayers.addOp(dir, ServerPlayer(lookup.uuid, lookup.name, level = level), strings)
                    }
                }
                reload()
                // 按 UUID 加的人名字未知：显示里直接亮出 UUID；控制台的 add/op 命令只认
                // 名字，发出去等于没发 —— 文件已经是权威，白名单在跑的话补一条 reload。
                val byUuid = lookup.kind == PlayerLookupKind.UUID_INPUT
                val who = if (byUuid) {
                    lookup.uuid + "（" + lookup.kind.labelOf(strings) + "）"
                } else {
                    lookup.name + "（" + lookup.kind.labelOf(strings) + "）"
                }
                speak(
                    when {
                        byUuid && running && toWhitelist ->
                            strings.serverConfigAddedToFile(who) + deliver("whitelist reload")
                        byUuid -> strings.serverConfigAddedNextStart(who) +
                            (if (!toWhitelist) " " + levelNote(level) else "")
                        running -> strings.serverConfigAddedToFile(who) + deliver(
                            if (toWhitelist) "whitelist add " + lookup.name else "op " + lookup.name,
                        ) + (if (toWhitelist) "" else " " + levelNote(level))
                        else -> strings.serverConfigAddedNextStart(who)
                    },
                )
                if (lookup.kind == PlayerLookupKind.ASSUMED_OFFLINE) {
                    speak(
                        strings.serverConfigAssumedOffline(who),
                        error = true,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                speak(strings.serverConfigAddFailed(e.message ?: e::class.simpleName.orEmpty()), error = true)
            } finally {
                saving = false
                done()
            }
        }
    }

    fun removeWhitelist(player: ServerPlayer) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) { ServerPlayers.removeWhitelist(dir, player.key, strings) }
                reload()
                val command = "whitelist remove " + player.name
                speak(strings.serverConfigWhitelistRemoved(player.name, running) + (if (running) deliver(command) else ""))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                speak(strings.serverConfigWhitelistRemoveFailed(e.message ?: e::class.simpleName.orEmpty()), error = true)
            }
        }
    }

    var pendingAddWhitelist by remember { mutableStateOf(false) }
    var pendingAddOp by remember { mutableStateOf(false) }

    // 本面板只从 LinkPage 的整页滚动列里渲染：这里再挂一层 verticalScroll 会拿到无界高度，
    // 点「配置」时 Compose 抛「Vertically scrollable component was measured with an infinity maximum height constraints」。
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
        ) {
            OutlinedButton(onClick = onBack) { Text(strings[UiText.SERVERCFG_BACK]) }
            Text(
                strings[UiText.SERVERCFG_TITLE],
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.weight(1f))
            if (dirty) {
                Text(
                    strings[UiText.SERVERCFG_DIRTY],
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            Button(onClick = { save() }, enabled = !saving && dirty) {
                Text(if (saving) strings[UiText.SERVERCFG_SAVING] else strings[UiText.SERVERCFG_SAVE])
            }
        }

        Text(
            dir.text,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (repo != null) {
            // 内存行（2026-12-31 走查反馈：装完想单独改内存只能手改脚本）。
            // 改的是启动脚本或 Forge / NeoForge 的 user_jvm_args.txt，登记跟着更新；
            // 服务端在跑时禁用（规矩①）：文件改了运行中的进程也不读。
            // memoryText 存 MB 真值；输入框显示的 memoryDisplay 按单位档（GB 档填 6.3 这种）。
            var memoryText by remember(dir.text) { mutableStateOf("") }
            var memoryDisplay by remember(dir.text) { mutableStateOf("") }
            var memoryBusy by remember(dir.text) { mutableStateOf(false) }
            LaunchedEffect(dir.text) {
                val mb = registeredServerMemory(repo, dir)
                memoryText = mb?.toString().orEmpty()
                memoryDisplay = mb?.let { memoryMbToInput(it, memoryUnit) }.orEmpty()
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                Text(
                    strings[UiText.SERVERCFG_MEMORY_LABEL],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = memoryDisplay,
                    onValueChange = { raw ->
                        // 数字、小数点和单位后缀（m / g）都放行，换算交给 memoryInputToMb。
                        val cleaned = raw.filter { ch -> ch.isDigit() || ch == '.' || ch == 'm' || ch == 'M' || ch == 'g' || ch == 'G' }
                            .take(9)
                        memoryDisplay = cleaned
                        memoryInputToMb(cleaned, memoryUnit)?.let { memoryText = it.toString() }
                    },
                    modifier = Modifier.width(140.dp),
                    singleLine = true,
                    enabled = !running && !memoryBusy,
                )
                OutlinedButton(
                    onClick = {
                        val parsed = memoryInputToMb(memoryDisplay, memoryUnit) ?: return@OutlinedButton
                        val current = repo
                        memoryBusy = true
                        scope.launch {
                            val result = changeServerMemory(current, dir, parsed, strings)
                            memoryBusy = false
                            when (result) {
                                is Outcome.Ok -> {
                                    memoryText = result.value.toString()
                                    memoryDisplay = memoryMbToInput(result.value, memoryUnit)
                                    speak(strings[UiText.SERVERCFG_MEMORY_OK])
                                }
                                is Outcome.Failed -> speak(result.reason.message, error = true)
                                else -> {}
                            }
                        }
                    },
                    enabled = !running && !memoryBusy && memoryInputToMb(memoryDisplay, memoryUnit) != null,
                ) {
                    Text(strings[UiText.SERVERCFG_MEMORY_APPLY])
                }
                // AUTO 档输入仍是 MB，旁边补 GB 换算；固定档的框本身就是那个单位，不重复。
                val parsedNow = memoryText.toIntOrNull()
                if (parsedNow != null && memoryUnit == "AUTO") {
                    Text(
                        memoryDisplayText(parsedNow, "AUTO", strings),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (running) {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                ),
            ) {
                Column(Modifier.padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(
                        strings[UiText.SERVERCFG_RUNNING_TITLE],
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    Text(
                        strings[UiText.SERVERCFG_RUNNING_NOTE],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
        }

        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        ConfigCard(strings[UiText.SERVERCFG_SECTION_PROPERTIES], uiMode = uiMode) {
            val loaded = view
            if (loaded == null) {
                Text(strings[UiText.SERVERCFG_READING], style = MaterialTheme.typography.bodySmall)
            } else {
                if (!ServerProperties.exists(dir)) {
                    Text(
                        strings[UiText.SERVERCFG_NO_FILE],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ServerProperties.groupedFields().forEach { (group, groupFields) ->
                    val title = PropertyGroups.labelOf(group, strings)
                    if (title.isNotBlank()) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(top = Space.SM),
                        )
                    }
                    groupFields.forEach { field ->
                        PropertyRow(
                            field = field,
                            value = fields[field.key] ?: field.default,
                            problem = problems[field.key].orEmpty(),
                            enabled = true,
                            strings = strings,
                            onChange = { raw ->
                                fields = fields + (field.key to raw)
                                problems = problems + (field.key to ServerProperties.problemOf(field, raw, strings).orEmpty())
                                dirty = true
                            },
                        )
                    }
                }
            }
        }

        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        ConfigCard(strings.serverConfigWhitelistTitle(whitelist.size), uiMode = uiMode) {
            Text(
                strings[UiText.SERVERCFG_WHITELIST_NOTE],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (whitelist.isEmpty()) {
                Text(strings[UiText.SERVERCFG_WHITELIST_EMPTY], style = MaterialTheme.typography.bodySmall)
            } else {
                whitelist.forEach { player ->
                    PlayerRow(
                        player = player,
                        trailing = strings[UiText.SERVERCFG_WHITELIST_REMOVE],
                        enabled = !saving,
                        onRemove = { removeWhitelist(player) },
                    )
                }
            }
            OutlinedButton(onClick = { pendingAddWhitelist = true }, enabled = !saving) {
                Text(strings[UiText.SERVERCFG_WHITELIST_ADD])
            }
        }

        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        ConfigCard(strings.serverConfigOpsTitle(ops.size), uiMode = uiMode) {
            Text(
                strings[UiText.SERVERCFG_OPS_NOTE],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (ops.isEmpty()) {
                Text(strings[UiText.SERVERCFG_OPS_EMPTY], style = MaterialTheme.typography.bodySmall)
            } else {
                ops.forEach { player ->
                    PlayerRow(
                        player = player,
                        trailing = strings.serverConfigOpTrailing(ServerPlayers.levelLabel(player.level, strings)),
                        enabled = !saving,
                        onRemove = {
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { ServerPlayers.removeOp(dir, player.key, strings) }
                                    reload()
                                    val command = "deop " + player.name
                                    speak(
                                        strings.serverConfigOpRemoved(player.name) +
                                            (if (running) deliver(command) else strings[UiText.SERVERCFG_NEXT_START]),
                                    )
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    speak(strings.serverConfigOpRemoveFailed(e.message ?: e::class.simpleName.orEmpty()), error = true)
                                }
                            }
                        },
                    )
                }
            }
            OutlinedButton(onClick = { pendingAddOp = true }, enabled = !saving) {
                Text(strings[UiText.SERVERCFG_OPS_ADD])
            }
        }

        NoticeFade(notice) { shown ->
            Text(
                shown,
                style = MaterialTheme.typography.bodySmall,
                color = if (noticeIsError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }

        Text(
            strings.serverConfigFilesNote(
                dir.child(ServerPlayers.WHITELIST_NAME).text,
                dir.child(ServerPlayers.OPS_NAME).text,
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (pendingAddWhitelist) {
        AddPlayerDialog(
            title = strings[UiText.SERVERCFG_WHITELIST_ADD],
            allowLevel = false,
            strings = strings,
            onDismiss = { pendingAddWhitelist = false },
            onConfirm = { name, level ->
                addPlayer(name, toWhitelist = true, level = level) { pendingAddWhitelist = false }
            },
        )
    }

    if (pendingAddOp) {
        AddPlayerDialog(
            title = strings[UiText.SERVERCFG_OPS_ADD],
            allowLevel = true,
            strings = strings,
            onDismiss = { pendingAddOp = false },
            onConfirm = { name, level ->
                addPlayer(name, toWhitelist = false, level = level) { pendingAddOp = false }
            },
        )
    }
}

/** 一行配置。类型决定控件：开关、下拉（用一组小按钮）、数字、文本框。 */
@Composable
private fun PropertyRow(
    field: PropertyField,
    value: String,
    problem: String,
    enabled: Boolean,
    onChange: (String) -> Unit,
    strings: UiStrings = UiStringsZhCn,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
        when (field.kind) {
            PropertyKind.SWITCH -> {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    Checkbox(
                        checked = value.equals("true", ignoreCase = true),
                        onCheckedChange = { onChange(if (it) "true" else "false") },
                        enabled = enabled,
                    )
                    Column(Modifier.weight(1f)) {
                        Text(strings[field.label], style = MaterialTheme.typography.bodyMedium)
                        val note = field.note?.let { strings[it] }.orEmpty()
                        if (note.isNotBlank()) {
                            Text(
                                note,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            PropertyKind.CHOICE -> {
                Text(strings[field.label], style = MaterialTheme.typography.bodyMedium)
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    field.options.forEach { (raw, key) ->
                        val label = strings[key]
                        val selected = ServerProperties.sameChoice(raw, value)
                        if (selected) {
                            Button(onClick = { }, enabled = false) { Text(label) }
                        } else {
                            OutlinedButton(onClick = { onChange(raw) }, enabled = enabled) { Text(label) }
                        }
                    }
                }
                // 磁盘上写着一个不在选项里的值（老版本服务端的 FLAT、装了模组之后的自定义类型）。
                // 这时五个按钮全是未选中，用户看不出现在是哪个 —— 把原始值写出来，
                // 并说明「不动它就是原来那个」：我们不替他改设置，只是没法用按钮表达。
                if (field.options.none { ServerProperties.sameChoice(it.first, value) }) {
                    Text(
                        strings.serverConfigUnknownOption(value) + strings[UiText.SERVERCFG_UNKNOWN_OPTION_NOTE],
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
            PropertyKind.NUMBER -> {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    OutlinedTextField(
                        value = value,
                        onValueChange = onChange,
                        modifier = Modifier.width(140.dp),
                        label = { Text(strings[field.label]) },
                        singleLine = true,
                        enabled = enabled,
                        isError = problem.isNotBlank(),
                    )
                    val note = field.note?.let { strings[it] }.orEmpty()
                    if (note.isNotBlank()) {
                        Text(
                            note,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            PropertyKind.TEXT -> {
                // RCON 密码是要照抄到别处去的，但它在屏幕上也该遮着 —— 开会投屏、
                // 截图发群里的时候，明文密码就是泄了。
                val masked = field.key == RconClient.PASSWORD_KEY
                OutlinedTextField(
                    value = value,
                    onValueChange = onChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(strings[field.label]) },
                    singleLine = true,
                    enabled = enabled,
                    isError = problem.isNotBlank(),
                    visualTransformation = if (masked) {
                        PasswordVisualTransformation()
                    } else {
                        VisualTransformation.None
                    },
                    supportingText = {
                        Text(if (problem.isNotBlank()) problem else field.note?.let { strings[it] }.orEmpty())
                    },
                )
                if (masked) {
                    TextButton(
                        onClick = { onChange(RconClient.suggestPassword()) },
                        enabled = enabled,
                    ) { Text(strings[UiText.SERVERCFG_RANDOM_PASSWORD]) }
                }
            }
        }
        if (problem.isNotBlank() && field.kind != PropertyKind.TEXT) {
            Text(
                problem,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun PlayerRow(
    player: ServerPlayer,
    trailing: String,
    enabled: Boolean,
    onRemove: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.SM),
    ) {
        Column(Modifier.weight(1f)) {
            Text(player.name, style = MaterialTheme.typography.bodyMedium)
            Text(
                player.uuid,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onRemove, enabled = enabled) { Text(trailing) }
    }
}

@Composable
private fun AddPlayerDialog(
    title: String,
    allowLevel: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, level: Int) -> Unit,
    strings: UiStrings = UiStringsZhCn,
) {
    var name by remember { mutableStateOf("") }
    var level by remember { mutableStateOf(4) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.trim().take(16) },
                    label = { Text(strings[UiText.SERVERCFG_PLAYER_NAME]) },
                    singleLine = true,
                    supportingText = {
                        Text(strings[UiText.SERVERCFG_PLAYER_NAME_NOTE])
                    },
                )
                if (allowLevel) {
                    Text(strings[UiText.SERVERCFG_LEVEL], style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                        (4 downTo 1).forEach { item ->
                            val selected = item == level
                            if (selected) {
                                Button(onClick = { }, enabled = false) { Text(item.toString()) }
                            } else {
                                OutlinedButton(onClick = { level = item }) { Text(item.toString()) }
                            }
                        }
                    }
                    Text(
                        ServerPlayers.levelLabel(level, strings),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), level) },
                enabled = name.trim().isNotEmpty(),
            ) { Text(strings[UiText.SERVERCFG_CONFIRM]) }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text(strings[UiText.SERVERCFG_CANCEL]) }
        },
    )
}

@Composable
private fun ConfigCard(title: String, uiMode: UiMode = UiMode.FULL, content: @Composable () -> Unit) {
    if (uiMode == UiMode.SIMPLE) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            content()
        }
    } else {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                content()
            }
        }
    }
}

/** 简洁档的分区界线：完整档靠卡片底色分界，不画线（与联机页同款，本文件 private 复制）。 */
@Composable
private fun SimpleSectionDivider() {
    Box(
        Modifier.fillMaxWidth().height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    )
}

/**
 * 一条命令发出去之后的说法。抽成顶层函数是为了能单独测 —— 四种结果四种口径，
 * 说错一种的代价是用户以为「已经生效」，回游戏里发现进不去。
 */
internal fun commandNotice(
    command: String,
    result: CommandSend,
    strings: UiStrings = UiStringsZhCn,
): String = when (result) {
    is CommandSend.Rcon -> strings.serverNoticeRcon(command)
    CommandSend.Stdin -> strings.serverNoticeStdin(command)
    CommandSend.NotRunning -> strings.serverNoticeNotRunning(command)
    is CommandSend.Failed -> strings.serverNoticeFailed(command, result.reason)
}

/**
 * 对话框里选的权限等级，和 server.properties 里写的那一项对不上时要提醒。
 *
 * 为什么不干脆把选的那个等级也发过去：原版没有「按等级 op」的命令，`op` 只会按
 * server.properties 的值给。所以两处不一致是必然的，只能把话说清楚。
 */
internal fun levelNotice(
    chosen: Int,
    configured: Int,
    strings: UiStrings = UiStringsZhCn,
): String = strings.serverLevelNotice(chosen, configured)
