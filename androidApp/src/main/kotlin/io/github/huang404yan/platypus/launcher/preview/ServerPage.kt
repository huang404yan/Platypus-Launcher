package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.engine.install.ServerEntry
import io.github.huang404yan.platypus.core.engine.install.ServerInstaller
import io.github.huang404yan.platypus.core.engine.install.ServerKind
import io.github.huang404yan.platypus.core.engine.install.ServerLoader
import io.github.huang404yan.platypus.core.engine.install.ServerRepository
import io.github.huang404yan.platypus.core.engine.install.serverEntryOf
import io.github.huang404yan.platypus.core.engine.version.ManifestVersion
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import io.github.huang404yan.platypus.core.engine.version.VersionScope
import io.github.huang404yan.platypus.core.engine.version.VersionType
import io.github.huang404yan.platypus.core.engine.version.parseVersionManifest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.contract.fs.name
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText

/**
 * 服务端页（手机）。
 *
 * 和桌面 [io.github.huang404yan.platypus.ui.ServerPage] 共用 core 的 [ServerInstaller]，
 * 差别只有两处：
 *
 * 1. **只有原版 / Paper / Fabric**。Forge 与 NeoForge 要起一个 java 子进程跑 installer，
 *    手机上没有可用的 java，也没有在这个进程里起子进程的余地 —— 与其放两个点了必失败的
 *    按钮，不如不出现，在说明里写清楚「这两类去电脑上装」。
 * 2. **没有「打开目录」**。安卓上 file:// 的 Intent 从 7.0 起直接抛 FileUriExposedException，
 *    要给 FileProvider 才能分享，为一条路径不值当；改成「复制路径」，用户自己去文件管理器粘。
 *
 * 装好的服务端会登记进 `<游戏目录>/platypus/servers.json`，和桌面同一套 [ServerRepository]，
 * 由 [AndroidServices.servers] 现取，页面不自己 new。
 */
/** 安卓上能装的三类。Forge / NeoForge 要 java 子进程，手机上不做。 */
private val ANDROID_SERVER_KINDS = listOf(ServerKind.VANILLA, ServerKind.PAPER, ServerKind.FABRIC)

private const val SERVER_MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
private const val SERVER_USER_AGENT = "PlatypusLauncher/0.1 (+https://github.com/huang404yan/Platypus-Launcher)"

internal suspend fun loadAndroidServerRegistry(repo: ServerRepository): Outcome<List<ServerEntry>> =
    try {
        Outcome.Ok(withContext(Dispatchers.IO) { repo.list() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Outcome.Failed(
            FailureReason(
                stage = "android-server-registry",
                message = e.message ?: e.toString(),
            ),
        )
    }

@Composable
internal fun ServerPage() {
    val context = LocalContext.current
    val strings = LocalUiStrings.current
    val scope = rememberCoroutineScope()

    var granted by rememberFileAccessState(context)
    var root by remember { mutableStateOf(AndroidServices.gameRoot().text) }
    var dirText by remember { mutableStateOf(defaultServerDir(root)) }
    var versionText by remember { mutableStateOf("") }
    var memoryText by remember { mutableStateOf(ServerInstaller.DEFAULT_MEMORY_MB.toString()) }
    var filterText by remember { mutableStateOf("") }
    var versionScope by remember { mutableStateOf(VersionScope()) }

    var manifest by remember { mutableStateOf<VersionManifest?>(null) }
    var manifestError by remember { mutableStateOf("") }
    var loadingManifest by remember { mutableStateOf(false) }

    var kind by remember { mutableStateOf(ServerKind.VANILLA) }
    var loaderVersion by remember { mutableStateOf("") }

    var entries by remember { mutableStateOf<List<ServerEntry>>(emptyList()) }
    var registryNotice by remember { mutableStateOf("") }
    var registryError by remember { mutableStateOf("") }
    /** 已经登记过的目录，装完自动登记时用它去重（页面切走再回来还会看到同一次结果）。 */
    var registeredDir by remember { mutableStateOf("") }
    /** 本次启动用的内存，登记写它而不是读输入框。 */
    var lastMemoryMb by remember { mutableStateOf(ServerInstaller.DEFAULT_MEMORY_MB) }
    /** 哪一条服务端的「去掉」点过一下、正在等第二下（存的是 entry.id）。 */
    var armedRemoveKey by remember { mutableStateOf<String?>(null) }

    // 进度由进程级 runner 持有：切页、切 tab 都不打断，只有杀进程才停。
    val state = ServerInstallRunner.state.collectAsState().value
    val running = state.busy

    fun repoOf(): ServerRepository =
        AndroidServices.servers(parsePath(root.trim().ifBlank { AndroidServices.gameRoot().text }), strings)

    suspend fun reloadEntries() {
        when (val loaded = loadAndroidServerRegistry(repoOf())) {
            is Outcome.Ok -> {
                entries = loaded.value
                registryError = ""
            }
            is Outcome.Failed -> {
                registryError = strings.serverRegistryReadFailed(loaded.reason.message)
                entries = emptyList()
            }
            Outcome.Cancelled -> return
        }
    }

    suspend fun refreshManifest() {
        loadingManifest = true
        manifestError = ""
        try {
            val text = withContext(Dispatchers.IO) { fetchServerText(SERVER_MANIFEST_URL, strings) }
            manifest = parseVersionManifest(text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            manifestError = e.message ?: e.toString()
        } finally {
            loadingManifest = false
        }
    }

    LaunchedEffect(Unit) {
        granted = hasFileAccess(context)
        reloadEntries()
        if (manifest == null) refreshManifest()
    }

    // 装完自动登记一次。用目录去重：页面切走再回来 state 还是那一次结果，
    // 重复登记只会把同一条覆盖成一样的内容。
    LaunchedEffect(state.doneAt) {
        val result = state.result ?: return@LaunchedEffect
        val dir = result.dir.text
        if (dir == registeredDir) return@LaunchedEffect
        when (val saved = withContext(Dispatchers.IO) { repoOf().save(serverEntryOf(result, memoryMb = lastMemoryMb)) }) {
            is Outcome.Ok -> {
                registeredDir = dir
                reloadEntries()
            }
            is Outcome.Failed -> registryError = strings.androidServerRegistrySaveFailed(
                saved.reason.message,
                saved.reason.hint,
            )
            Outcome.Cancelled -> Unit
        }
    }

    fun startDownload() {
        val dir = dirText.trim()
        if (dir.isBlank()) {
            ServerInstallRunner.hint(strings.androidServerHintNoDir)
            return
        }
        val id = versionText.trim()
        if (id.isBlank()) {
            ServerInstallRunner.hint(strings[UiText.SERVER_HINT_NO_VERSION])
            return
        }
        val memory = memoryText.trim().toIntOrNull()?.takeIf { it in 512..32768 }
        if (memory == null) {
            ServerInstallRunner.hint(strings[UiText.SERVER_HINT_BAD_MEMORY])
            return
        }
        granted = hasFileAccess(context)
        if (!granted) {
            openAllFilesSettings(context)
            return
        }
        lastMemoryMb = memory
        ServerInstallRunner.start(
            targetDir = parsePath(dir),
            versionId = id,
            loader = ServerLoader(kind = kind, loaderVersion = loaderVersion.trim().ifBlank { null }),
            memoryMb = memory,
            strings = strings,
        )
    }

    // 服务端同样能装快照：装来试是常见需求，勾上就多出几百条。
    val versions = manifest?.scope(versionScope).orEmpty()
    val visible = if (filterText.isBlank()) {
        versions
    } else {
        versions.filter { it.id.contains(filterText.trim(), ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(
                    strings[UiText.SERVER_TITLE],
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    strings.androidServerSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { ServerStatusCard(running, state.failed, state.message, state.progress) }

        if (!granted) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                        Text(strings.androidDownloadNoFileAccessTitle, fontWeight = FontWeight.SemiBold)
                        Text(
                            strings.androidDownloadNoFileAccessBody,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(onClick = { openAllFilesSettings(context) }) {
                            Text(strings.androidDownloadGrantAction)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                OutlinedTextField(
                    value = dirText,
                    onValueChange = { dirText = it },
                    modifier = Modifier.weight(1f),
                    label = { Text(strings[UiText.SERVER_DIR_LABEL]) },
                    singleLine = true,
                    enabled = !running,
                )
                Button(
                    onClick = { granted = hasFileAccess(context); if (!granted) openAllFilesSettings(context) },
                ) { Text(if (granted) strings.androidDownloadGranted else strings.androidDownloadGrantAction) }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                Text(
                    strings[UiText.SERVER_LOADER_LABEL],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                    ANDROID_SERVER_KINDS.forEach { option ->
                        val active = option == kind
                        OutlinedButton(
                            onClick = { if (!active) { kind = option; loaderVersion = "" } },
                            modifier = Modifier.weight(1f),
                            enabled = !running,
                            contentPadding = PaddingValues(horizontal = Space.SM),
                        ) {
                            Text(
                                option.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }

        if (kind != ServerKind.VANILLA) {
            item {
                OutlinedTextField(
                    value = loaderVersion,
                    onValueChange = { loaderVersion = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(strings.serverLoaderVersionLabel(kind.label)) },
                    singleLine = true,
                    enabled = !running,
                    supportingText = { Text(androidLoaderHint(kind, strings)) },
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                OutlinedTextField(
                    value = versionText,
                    onValueChange = { versionText = it },
                    modifier = Modifier.weight(1f),
                    label = { Text(strings[UiText.SERVER_VERSION_LABEL]) },
                    singleLine = true,
                    enabled = !running,
                    supportingText = { Text(strings.androidServerVersionPlaceholder) },
                )
                OutlinedTextField(
                    value = memoryText,
                    onValueChange = { memoryText = it.filter { ch -> ch.isDigit() }.take(5) },
                    modifier = Modifier.width(110.dp),
                    label = { Text(strings[UiText.SERVER_MEMORY_LABEL]) },
                    singleLine = true,
                    enabled = !running,
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                Button(onClick = { startDownload() }, enabled = !running, modifier = Modifier.weight(1f)) {
                    Text(
                        if (running) strings[UiText.SERVER_DOWNLOADING] else strings[UiText.SERVER_START_DOWNLOAD],
                    )
                }
                if (running) {
                    OutlinedButton(onClick = { ServerInstallRunner.cancel() }) { Text(strings[UiText.SERVER_CANCEL]) }
                }
            }
        }

        item {
            OutlinedTextField(
                value = filterText,
                onValueChange = { filterText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings[UiText.SERVER_FILTER_LABEL]) },
                singleLine = true,
            )
            // 手机上不放「远古版本」：能跑它的机器早就不在手机上了。
            if (manifest?.hasType(VersionType.SNAPSHOT) == true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.XS),
                ) {
                    Checkbox(
                        checked = versionScope.snapshots,
                        onCheckedChange = { versionScope = versionScope.copy(snapshots = it) },
                        enabled = !running,
                    )
                    Text(strings.androidDownloadShowSnapshots, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        if (loadingManifest) {
            item {
                LinearProgressIndicator(
                    Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = strings.androidDownloadReadingManifestAccessible },
                )
                Text(strings.androidDownloadReadingManifestText, style = MaterialTheme.typography.bodySmall)
            }
        }

        if (manifestError.isNotBlank()) {
            item {
                Text(
                    strings.androidServerManifestFailed(manifestError),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        if (versions.isNotEmpty() && visible.isEmpty()) {
            item {
                Text(
                    strings.serverFilterEmpty(filterText.trim(), versions.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (visible.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 220.dp).padding(Space.XS)) {
                        items(visible) { entry ->
                            ServerVersionRow(
                                entry = entry,
                                selected = entry.id == versionText.trim(),
                                enabled = !running,
                                onClick = { versionText = entry.id },
                            )
                        }
                    }
                }
            }
        }

        val done = state.result
        if (done != null && !state.failed) {
            item {
                ServerReadyCard(
                    summary = done.summary(),
                    dir = done.dir.text,
                    script = done.startScript.name,
                    onCopy = { registryNotice = copyToClipboard(context, it, strings) },
                )
            }
        }

        if (registryError.isNotBlank()) {
            item {
                Text(
                    registryError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        if (registryNotice.isNotBlank()) {
            item {
                Text(
                    registryNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (entries.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                        Text(
                            strings.serverRegistryTitle(entries.size),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        entries.forEach { entry ->
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                                Text(entry.titleOf(), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    entry.directory,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                FlowRow(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                                    verticalArrangement = Arrangement.spacedBy(Space.SM),
                                ) {
                                OutlinedButton(
                                    onClick = { registryNotice = copyToClipboard(context, entry.directory, strings) },
                                ) { Text(strings.androidServerCopyPath) }
                                // 只删登记不动目录，但点错了那一行当场就没了，容易以为服也删了。
                                // 点一下先变「确认移除？」，再点才真去掉（ConfirmArm）。
                                ArmedOutlinedRemoveButton(
                                    targetKey = entry.id,
                                    armedKey = armedRemoveKey,
                                    onArmedChange = { armedRemoveKey = it },
                                    plainLabel = strings.androidServerRemoveShort,
                                    onClick = {
                                        scope.launch {
                                            when (val done = withContext(Dispatchers.IO) { repoOf().remove(entry.id) }) {
                                                is Outcome.Ok -> {
                                                    registryNotice = strings.serverForgotten(entry.titleOf())
                                                    reloadEntries()
                                                }
                                                is Outcome.Failed -> registryNotice =
                                                    strings.androidServerForgetFailed(
                                                        done.reason.message,
                                                        done.reason.hint,
                                                    )
                                                Outcome.Cancelled -> Unit
                                            }
                                        }
                                    },
                                )
                                }
                            }
                        }
                        Text(
                            strings.androidServerRemoveNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerStatusCard(
    running: Boolean,
    failed: Boolean,
    message: String,
    progress: io.github.huang404yan.platypus.core.engine.install.ServerInstallProgress?,
) {
    if (message.isBlank()) return
    val strings = LocalUiStrings.current
    val container = if (failed) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val content = if (failed) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(colors = CardDefaults.cardColors(containerColor = container)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Space.MD, vertical = Space.SM)) {
            Text(
                if (running) {
                    strings[UiText.SERVER_STATUS_RUNNING]
                } else if (failed) {
                    strings[UiText.SERVER_STATUS_FAILED]
                } else {
                    strings[UiText.SERVER_TITLE]
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = content,
            )
            Text(message, style = MaterialTheme.typography.bodySmall, color = content)
            if (running && progress != null && progress.total > 0L) {
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Space.SM)
                        .semantics { contentDescription = strings[UiText.SERVER_PROGRESS_LABEL] },
                )
            }
        }
    }
}

@Composable
private fun ServerVersionRow(
    entry: ManifestVersion,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val strings = LocalUiStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
                MaterialTheme.shapes.small,
            )
            .touchTargetClickable(enabled = enabled) { onClick() }
            .padding(horizontal = Space.MD, vertical = Space.SM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            entry.id,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        VersionType.labelOf(entry.type, strings)?.let { label ->
            Text(
                label,
                modifier = Modifier.padding(end = Space.SM),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
        Text(
            entry.releaseTime.take(10),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 装好之后给的东西：路径 + 一条必须说的事。没有「打开目录」，换成复制路径（理由见文件头）。 */
@Composable
private fun ServerReadyCard(summary: String, dir: String, script: String, onCopy: (String) -> Unit) {
    val strings = LocalUiStrings.current
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
            Text(summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                strings.androidServerStartScriptLine(script),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                strings.serverDirLine(dir),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                strings[UiText.SERVER_EULA_NOTE],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                strings.androidServerNoHostHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = { onCopy(dir) }) { Text(strings.androidServerCopyDir) }
        }
    }
}

/** 加载器版本输入框下面那句：留空会发生什么，两种加载器不一样。 */
private fun androidLoaderHint(kind: ServerKind, strings: UiStrings = UiStringsZhCn): String = when (kind) {
    ServerKind.PAPER -> strings[UiText.SERVER_HINT_PAPER]
    ServerKind.FABRIC -> strings[UiText.SERVER_HINT_FABRIC]
    else -> ""
}

/** 服务端的默认落点：游戏目录旁边的 mc-server/，不和 .minecraft 混在一起。 */
private fun defaultServerDir(gameRoot: String): String {
    val base = File(gameRoot.trim().ifBlank { AndroidServices.gameRoot().text }).parentFile ?: return "mc-server"
    return File(base, "mc-server").absolutePath
}

/** 拉一份文本：安卓上没有 core 的 okhttp 封装（那是 JVM 侧的），这里用 HttpURLConnection。 */
private fun fetchServerText(url: String, strings: UiStrings = UiStringsZhCn): String {
    val connection = URL(url).openConnection() as HttpURLConnection
    return try {
        connection.connectTimeout = 15_000
        connection.readTimeout = 60_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", SERVER_USER_AGENT)
        val code = connection.responseCode
        if (code !in 200..299) error(strings.androidDownloadHttpError(code, url))
        connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
}
