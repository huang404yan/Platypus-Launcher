package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.task.TaskJob
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.engine.download.DownloadFailureText
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.download.DownloadProgress
import io.github.huang404yan.platypus.core.engine.download.HttpDownloader
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.install.FabricInstaller
import io.github.huang404yan.platypus.core.engine.install.FabricStep
import io.github.huang404yan.platypus.core.engine.install.QuiltInstaller
import io.github.huang404yan.platypus.core.engine.install.QuiltStep
import io.github.huang404yan.platypus.core.engine.install.VersionJsonWriter
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.platform.fs.fsPathOf
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.engine.version.DownloadPlanner
import io.github.huang404yan.platypus.core.engine.version.ManifestVersion
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import io.github.huang404yan.platypus.core.engine.version.VersionScope
import io.github.huang404yan.platypus.core.engine.version.VersionType
import io.github.huang404yan.platypus.core.engine.version.parseAssetIndex
import io.github.huang404yan.platypus.core.engine.version.parseVersionJson
import io.github.huang404yan.platypus.core.engine.version.parseVersionManifest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames
import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText

/**
 * 下载页：拉 Mojang 版本清单 → 选版本 → 规划文件 → 真实下载到游戏目录。
 *
 * 这一步只负责「把文件铺到位」：客户端 jar、libraries、assets 索引与资源对象。
 * 启动（JVM、渲染、参数拼装）属于 runtime-android，不在这里。
 *
 * 平台规则用的是 core 的 [io.github.huang404yan.platypus.core.engine.version.OsFamily.current]。
 * Android 上会得到 LINUX，于是 natives 按 Linux 取——手机真正运行时要不要换一批库，
 * 由 S1 spike 的结论决定，本页只保证目录内容与官方布局一致。
 */

private const val MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
private const val USER_AGENT = "PlatypusLauncher/0.1 (+https://github.com/huang404yan/Platypus-Launcher)"

private sealed interface CatalogState {
    data object Loading : CatalogState
    data class Ready(val manifest: VersionManifest) : CatalogState
    data class Failed(val message: String) : CatalogState
}

internal sealed interface Phase {
    data object Idle : Phase
    data class Preparing(val stage: String) : Phase
    data class Downloading(val progress: DownloadProgress) : Phase

    /**
     * 原版文件已经就位，正在往上叠加载器。
     *
     * 单独一个阶段而不是塞进 [Preparing]：加载器要下它自己的几个库，那是真进度，
     * 混进「准备中」会变成一段没有百分比的黑箱。fraction 为空表示这一步只能说出在干什么。
     */
    data class Loader(val label: String, val detail: String, val fraction: Float?) : Phase
    data object Cancelled : Phase

    /**
     * 下载完成。[loaderLabel] 是叠上去的加载器（"Fabric 0.16.14" 这样），
     * 装的是原版就留空 —— 完成提示要如实说清这一版最后是什么形态。
     */
    data class Done(val files: Int, val bytes: Long, val loaderLabel: String = "") : Phase

    data class Failed(val message: String, val details: List<String>) : Phase
}

/**
 * 这一版要叠哪个加载器。
 *
 * 手机上只有 [LoaderKind.VANILLA]、[LoaderKind.FABRIC]、[LoaderKind.QUILT] 三种可能：
 * Forge 与 NeoForge 的安装器是个 jar，得先起一个 java 子进程去跑它，手机上既没有现成的
 * java 可执行文件也没有起子进程的余地（同样的话在 InstallJobs.kt 的服务端注释里也写着）。
 * 所以这两个不在选项里，界面上说明了原因，而不是给一个点了就失败的下拉框。
 *
 * [version] 留空表示「装最新稳定版」，与 core 里 FabricInstaller / QuiltInstaller 的约定一致。
 */
internal data class LoaderPick(
    val kind: LoaderKind = LoaderKind.VANILLA,
    val version: String = "",
) {
    val isVanilla: Boolean get() = kind == LoaderKind.VANILLA
}

@Composable
internal fun DownloadPage() {
    val context = LocalContext.current
    val strings = LocalUiStrings.current

    var granted by rememberFileAccessState(context)
    var root by remember { mutableStateOf(AndroidServices.gameRoot().text) }
    var filter by remember { mutableStateOf("") }
    var catalog by remember { mutableStateOf<CatalogState>(CatalogState.Loading) }
    var selected by remember { mutableStateOf<String?>(null) }
    // 版本列表显示到哪一档。默认只看正式版：手机屏幕比桌面窄得多，
    // 一屏只放得下十来行，混进几百个快照等于没法用。
    var versionScope by remember { mutableStateOf(VersionScope()) }

    // 加载器：默认原版。换成 Fabric / Quilt 之后要拉它们的 loader 版本清单，
    // 拉不到（没网 / 元数据站挂了）就只留「最新稳定版」这一条，别把安装堵住。
    var loaderKind by remember { mutableStateOf(LoaderKind.VANILLA) }
    var loaderVersions by remember { mutableStateOf<List<String>>(emptyList()) }
    var loaderVersion by remember { mutableStateOf("") }
    var loaderHint by remember { mutableStateOf("") }
    var loadingLoaders by remember { mutableStateOf(false) }

    // 进度由进程级 DownloadJobRunner 持有：切走再回来进度还在，退出应用才会中断。
    val phase by DownloadJobRunner.phase.collectAsState()

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            runCancellableCatching { CatalogState.Ready(parseVersionManifest(fetchText(MANIFEST_URL, strings))) }
                .getOrElse { CatalogState.Failed(describe(it, strings)) }
        }
        catalog = loaded
    }

    /*
     * chosen 是拉加载器清单与开下载的入参，它查的是整张清单而不是「这一屏显示什么」：
     * 用户选了个快照、随后又把「测试版」开关关掉，那一行会从列表里消失，
     * 但选中的仍是那个快照，下载不该因此变成空操作。
     */
    val manifest = (catalog as? CatalogState.Ready)?.manifest
    val versions = manifest?.scope(versionScope).orEmpty()
    val chosen = selected?.let { id -> manifest?.find(id) }
    val busy = phase is Phase.Preparing || phase is Phase.Downloading

    // 换加载器或换游戏版本都要重拉 loader 清单：Fabric 的每个原版版本各有自己的一批
    // loader，拿 1.21 的 loader 去装 1.16.5 是装不上的。
    LaunchedEffect(loaderKind, chosen?.id) {
        loaderVersion = ""
        loaderVersions = emptyList()
        loaderHint = ""
        val version = chosen?.id ?: return@LaunchedEffect
        if (loaderKind == LoaderKind.VANILLA) return@LaunchedEffect
        loadingLoaders = true
        val result = withContext(Dispatchers.IO) {
            a1AttemptResult {
                when (loaderKind) {
                    LoaderKind.FABRIC -> FabricInstaller.listLoaders(version, strings, preferences = AndroidServices.downloadPreferences).map { it.version to it.stable }
                    else -> QuiltInstaller.listLoaders(version, strings, preferences = AndroidServices.downloadPreferences).map { it.version to true }
                }
            }
        }
        loadingLoaders = false
        result.onSuccess { list ->
            loaderVersions = list.map { it.first }
            // 默认落在第一个稳定版；一个 stable 都没有（新版本刚发时常见）就用第一条。
            loaderVersion = (list.firstOrNull { it.second } ?: list.firstOrNull())?.first.orEmpty()
            if (loaderVersions.isEmpty()) {
                loaderHint = strings.downloadsLoaderNone(loaderLabelOf(loaderKind, strings)) + "。"
            }
        }.onFailure {
            loaderHint = strings.androidDownloadLoaderFetchFailed(
                loaderLabelOf(loaderKind, strings),
                describe(it, strings),
            )
        }
    }

    fun startDownload() {
        val target = chosen ?: return
        if (root.isBlank()) return
        granted = hasFileAccess(context)
        if (!granted) return
        DownloadJobRunner.start(
            target = target,
            gameDir = File(root.trim()),
            pick = LoaderPick(loaderKind, loaderVersion.trim()),
            strings = strings,
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 600.dp
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(Space.LG),
        ) {
        if (!compact || selected == null) {
        Column(
            modifier = if (compact) {
                Modifier.fillMaxWidth().fillMaxHeight()
            } else {
                Modifier.width(260.dp).fillMaxHeight()
            },
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            Text(
                strings[UiText.DOWNLOADS_TITLE],
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings.androidDownloadSearchLabel) },
                singleLine = true,
            )
            // 手机上不放「远古版本」：能跑它的机器早就不在手机上了，
            // 多一个开关只是多一行要滚过去的字。
            if (manifest?.hasType(VersionType.SNAPSHOT) == true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.XS),
                ) {
                    Checkbox(
                        checked = versionScope.snapshots,
                        onCheckedChange = { versionScope = versionScope.copy(snapshots = it) },
                        enabled = !busy,
                    )
                    Text(strings.androidDownloadShowSnapshots, style = MaterialTheme.typography.bodySmall)
                }
            }
            when (val state = catalog) {
                CatalogState.Loading -> {
                    LinearProgressIndicator(
                        Modifier
                            .fillMaxWidth()
                            .semantics {
                                contentDescription =
                                    AccessibleNames.progress(strings.androidDownloadReadingManifestAccessible, strings)
                            },
                    )
                    Text(strings.androidDownloadReadingManifestText, style = MaterialTheme.typography.bodySmall)
                }
                is CatalogState.Failed -> {
                    Text(
                        strings.androidDownloadReadManifestFailed,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(state.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    Text(
                        strings.androidDownloadNetworkHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                is CatalogState.Ready -> {
                    val visible = versions.filter {
                        filter.isBlank() || it.id.contains(filter.trim(), ignoreCase = true)
                    }
                    Text(
                        strings.androidDownloadVersionCount(visible.size, versions.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(Space.XS),
                    ) {
                        items(visible) { version ->
                            VersionRow(
                                version = version,
                                selected = version.id == selected,
                                onClick = { if (!busy) selected = version.id },
                            )
                        }
                    }
                }
            }
        }

        }

        if (!compact || selected != null) {
        Column(
            modifier = if (compact) {
                Modifier.fillMaxWidth().fillMaxHeight().verticalScroll(rememberScrollState())
            } else {
                Modifier.weight(1f).fillMaxHeight()
            },
            verticalArrangement = Arrangement.spacedBy(Space.MD),
        ) {
            if (compact) {
                OutlinedButton(onClick = { selected = null }, enabled = !busy) {
                    Text(strings[UiText.INSTANCE_BACK])
                }
            }
            Text(
                strings.androidDownloadTargetDir,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                OutlinedTextField(
                    value = root,
                    onValueChange = { root = it },
                    modifier = Modifier.weight(1f),
                    label = { Text(strings.androidDownloadGameDirLabel) },
                    singleLine = true,
                )
                Button(
                    onClick = {
                        granted = hasFileAccess(context)
                        if (!granted) openAllFilesSettings(context)
                    },
                ) {
                    Text(if (granted) strings.androidDownloadGranted else strings.androidDownloadGrantAction)
                }
            }

            if (!granted) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                        Text(strings.androidDownloadNoFileAccessTitle, fontWeight = FontWeight.SemiBold)
                        Text(
                            strings.androidDownloadNoFileAccessBody,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            val current = chosen
            if (current == null) {
                Text(
                    strings.androidDownloadPickVersionHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                        Text(current.id, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            strings.androidDownloadTypeAndDate(current.type, current.releaseTime.take(10)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            strings.androidDownloadNeedsFiles,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                LoaderPicker(
                    kind = loaderKind,
                    versions = loaderVersions,
                    version = loaderVersion,
                    loading = loadingLoaders,
                    hint = loaderHint,
                    enabled = !busy,
                    onKind = { loaderKind = it },
                    onVersion = { loaderVersion = it },
                )

                Button(onClick = { startDownload() }, enabled = !busy && granted) {
                    Text(
                        when {
                            busy -> strings.androidDownloadInProgress
                            loaderKind == LoaderKind.VANILLA -> strings.androidDownloadVanilla
                            else -> strings.androidDownloadWithLoader(
                                chosen.id,
                                loaderLabelOf(loaderKind, strings),
                            )
                        },
                    )
                }
                if (busy) {
                    OutlinedButton(onClick = { DownloadJobRunner.cancel() }) {
                        Text(strings[UiText.DOWNLOADS_CANCEL])
                    }
                }
                if (phase is Phase.Cancelled) {
                    OutlinedButton(onClick = { DownloadJobRunner.reset() }) {
                        Text(strings.androidDownloadClearNotice)
                    }
                }
            }

            PhaseView(phase)
        }
        }
        }
    }
}

/**
 * 加载器选择：原版 / Fabric / Quilt 三选一，选了非原版再给一个具体版本的横向列表。
 *
 * Forge 与 NeoForge 为什么不在里面，写在 [LoaderPick] 的注释里 —— 一句话是手机上跑不了
 * 它们那个 java 安装器。这里把原因写在界面上，比给一个点了必然失败的下拉框好。
 */
@Composable
private fun LoaderPicker(
    kind: LoaderKind,
    versions: List<String>,
    version: String,
    loading: Boolean,
    hint: String,
    enabled: Boolean,
    onKind: (LoaderKind) -> Unit,
    onVersion: (String) -> Unit,
) {
    val strings = LocalUiStrings.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(
                strings.androidDownloadLoaderTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                strings.androidDownloadLoaderNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
            listOf(LoaderKind.VANILLA, LoaderKind.FABRIC, LoaderKind.QUILT).forEach { option ->
                val picked = option == kind
                if (picked) {
                    Button(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = Space.SM),
                    ) { Text(loaderLabelOf(option, strings)) }
                } else {
                    OutlinedButton(
                        onClick = { if (enabled) onKind(option) },
                        enabled = enabled,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = Space.SM),
                    ) {
                        Text(loaderLabelOf(option, strings))
                    }
                }
            }
        }
        when {
            kind == LoaderKind.VANILLA -> Text(
                strings.androidDownloadVanillaOnlyNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            loading -> Text(
                strings.androidDownloadReadingLoader(loaderLabelOf(kind, strings)),
                style = MaterialTheme.typography.bodySmall,
            )
            versions.isEmpty() -> Text(
                hint.ifBlank { strings.androidDownloadNoLoaderVersions },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> {
                Text(
                    strings.androidDownloadLoaderCount(
                        versions.size,
                        version.ifBlank { strings.androidDownloadLatestStable },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                    items(versions) { item ->
                        val picked = item == version
                        if (picked) {
                            Button(onClick = {}, enabled = false) { Text(item, style = MaterialTheme.typography.labelSmall) }
                        } else {
                            OutlinedButton(onClick = { if (enabled) onVersion(item) }, enabled = enabled) {
                                Text(item, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 界面上给加载器用的名字。null 与 OTHER 都按原版处理，不在这里制造第四种可能。 */
private fun loaderLabelOf(kind: LoaderKind, strings: UiStrings = UiStringsZhCn): String = when (kind) {
    LoaderKind.FABRIC -> "Fabric"
    LoaderKind.QUILT -> "Quilt"
    else -> strings[UiText.INSTANCE_LOADER_VANILLA]
}

@Composable
private fun VersionRow(version: ManifestVersion, selected: Boolean, onClick: () -> Unit) {
    val strings = LocalUiStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
                MaterialTheme.shapes.small,
            )
            .touchTargetClickable { onClick() }
            .padding(horizontal = Space.MD, vertical = Space.SM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = version.id,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        // 类型徽标：清单里的 type 是 release / snapshot / old_beta / old_alpha，
        // 直接给人看英文不合适。映射在 core 的 VersionType.labelOf，桌面端用的是同一份。
        VersionType.labelOf(version.type, strings)?.let { label ->
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(4.dp),
            ) {
                Text(
                    label,
                    modifier = Modifier.padding(horizontal = Space.SM, vertical = Space.XS),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun PhaseView(phase: Phase) {
    val strings = LocalUiStrings.current
    when (phase) {
        Phase.Idle -> Unit
        is Phase.Preparing -> {
            LinearProgressIndicator(
                Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = AccessibleNames.progress(strings.androidDownloadPreparingAccessible, strings)
                    },
            )
            Text(phase.stage, style = MaterialTheme.typography.bodySmall)
        }
        is Phase.Downloading -> {
            val progress = phase.progress
            LinearProgressIndicator(
                progress = { progress.fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = AccessibleNames.progress(strings.androidDownloadDownloadingAccessible, strings)
                    },
            )
            Text(
                strings.androidDownloadProgressLine(
                    files = progress.completedFiles,
                    totalFiles = progress.totalFiles,
                    doneSize = formatBytes(progress.completedBytes),
                    totalSize = formatBytes(progress.totalBytes),
                    percent = (progress.fraction * 100).toInt(),
                ),
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(Space.XS))
            Text(
                strings.androidDownloadDownloadHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Phase.Cancelled -> {
            Text(
                strings.androidDownloadCancelled,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        is Phase.Done -> {
            Text(
                strings.androidDownloadDone(phase.files, formatBytes(phase.bytes)),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                if (phase.loaderLabel.isBlank()) {
                    strings.androidDownloadDoneVanillaNote
                } else {
                    strings.androidDownloadLoaderDone(phase.loaderLabel)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        is Phase.Loader -> {
            if (phase.fraction != null) {
                LinearProgressIndicator(
                    progress = { phase.fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics {
                            contentDescription =
                                AccessibleNames.progress(strings.androidDownloadLoaderInstallingAccessible(phase.label), strings)
                        },
                )
            } else {
                LinearProgressIndicator(
                    Modifier
                        .fillMaxWidth()
                        .semantics {
                            contentDescription =
                                AccessibleNames.progress(strings.androidDownloadLoaderInstallingAccessible(phase.label), strings)
                        },
                )
            }
            Text(
                strings.androidDownloadLoaderLine(phase.label, phase.detail),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        is Phase.Failed -> {
            val context = LocalContext.current
            var copied by remember { mutableStateOf(false) }
            Text(
                phase.message,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error,
            )
            phase.details.forEach { detail ->
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            // 拿不到 logcat 时，这段文字就是唯一的现场证据，必须能整段带走。
            OutlinedButton(
                onClick = {
                    val dump = buildString {
                        appendLine(strings.androidDownloadFailureDumpHeadline(Brand.isPreview))
                        appendLine(strings.androidDownloadFailureDumpStage)
                        appendLine(strings.androidDownloadFailureDumpResult + phase.message)
                        phase.details.forEach { appendLine(strings.androidDownloadFailureDumpDetail + it) }
                    }
                    copyToClipboard(context, dump, strings)
                    copied = true
                },
            ) {
                Text(if (copied) strings.androidDownloadCopied else strings.androidDownloadCopyFailedInfo)
            }
        }
    }
}

/** 阻塞式 GET，调用方负责放到 IO 线程。 */
private fun fetchText(url: String, strings: UiStrings = UiStringsZhCn): String {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 15_000
        readTimeout = 60_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", USER_AGENT)
    }
    return try {
        val code = connection.responseCode
        if (code !in 200..299) error(strings.androidDownloadHttpError(code, url))
        connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = listOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024 && index < units.size - 1) {
        value /= 1024
        index++
    }
    return if (index == 0) "${bytes} B" else String.format("%.1f %s", value, units[index])
}

/**
 * 进程级下载任务：页面切走、重组都不会打断它，只有杀进程才停。
 *
 * 单独放在页面外面，是因为 [DownloadPage] 里用 rememberCoroutineScope 起的协程
 * 会随页面离开而取消——下载到一半切到「实例」页就会被砍断。
 */
internal object DownloadJobRunner {

    private val _phase = MutableStateFlow<Phase>(Phase.Idle)
    val phase: StateFlow<Phase> = _phase.asStateFlow()

    private var job: TaskJob? = null

    /** 同一时间只跑一个下载任务；正在跑时再点按钮直接忽略。 */
    fun start(
        target: ManifestVersion,
        gameDir: File,
        pick: LoaderPick = LoaderPick(),
        strings: UiStrings = UiStringsZhCn,
    ) {
        val current = _phase.value
        if (busy(current)) return
        job = AndroidTasks.launch {
            run(target, gameDir.toFsPath(), pick, strings)
            val failed = _phase.value as? Phase.Failed ?: return@launch
            AndroidTasks.recordFailure(
                kind = TaskKind.OTHER,
                title = target.id.ifBlank { "Minecraft" },
                stage = strings.androidTaskStageDownload,
                message = failed.message,
                hint = failed.details.joinToString(" · ").takeIf { it.isNotBlank() },
            )
        }
    }

    private fun busy(current: Phase): Boolean =
        current is Phase.Preparing || current is Phase.Downloading || current is Phase.Loader

    /**
     * 取消当前任务。已写好的文件留在盘上（次次下载会按 sha1 跳过），
     * 只丢掉这次没下完的 .part——HttpURLConnection 读流被 cancel 后会走失败分支。
     */
    fun cancel() {
        val current = _phase.value
        if (!busy(current)) return
        job?.cancel()
        job = null
        _phase.value = Phase.Cancelled
    }

    fun reset() {
        val current = _phase.value
        if (busy(current)) return
        _phase.value = Phase.Idle
    }

    /**
     * 往已经铺好原版文件的目录里叠加载器，返回界面上显示的名字（"Fabric 0.16.14"）。
     *
     * 返回 null 表示已经失败：失败状态由这里直接写进 [_phase]，调用方只能收摊。
     * 成功时不额外登记实例 —— 安卓端实例列表一贯通 [InstanceScanner] 扫盘得出，
     * 加载器的 version json 落在 versions/<id>/ 下，扫出来自然带 loader 标识。
     */
    /** 失败所在的那一步：枚举里存的是 name，界面要显示当前语言的名字。 */
    private fun stepLabelOf(kind: LoaderKind, name: String, strings: UiStrings): String = when (kind) {
        LoaderKind.FABRIC -> FabricStep.fromName(name)?.labelOf(strings) ?: name
        LoaderKind.QUILT -> QuiltStep.fromName(name)?.labelOf(strings) ?: name
        else -> name
    }

    private suspend fun installLoader(
        gameDir: FsPath,
        vanillaVersion: String,
        pick: LoaderPick,
        strings: UiStrings,
    ): String? {
        val label = loaderLabelOf(pick.kind, strings)
        val wanted = pick.version.ifBlank { strings.androidDownloadLatestStable }
        _phase.value = Phase.Loader(label, strings.androidDownloadPreparingLoader(wanted), null)
        return try {
            when (pick.kind) {
                LoaderKind.FABRIC -> {
                    when (
                        val done = FabricInstaller.install(
                            gameRoot = gameDir,
                            vanillaVersion = vanillaVersion,
                            loaderVersion = pick.version.ifBlank { null },
                            preferences = AndroidServices.downloadPreferences,
                        ) { progress ->
                            _phase.value = Phase.Loader(
                                label = label,
                                detail = progress.step.labelOf(strings) + " · " + progress.detail,
                                fraction = if (progress.total > 0L) progress.fraction else null,
                            )
                        }
                    ) {
                        is Outcome.Ok -> label + " " + done.value.loaderVersion
                        is Outcome.Failed -> {
                            _phase.value = Phase.Failed(
                                strings.androidDownloadLoaderFailedBody(
                                    label = label,
                                    step = stepLabelOf(pick.kind, done.reason.stage, strings),
                                    detail = done.reason.message,
                                ),
                                listOf(done.reason.hint ?: strings.androidDownloadLoaderRetryHint),
                            )
                            return null
                        }
                        Outcome.Cancelled -> throw CancellationException(strings.androidDownloadLoaderCancelled(label))
                    }
                }
                LoaderKind.QUILT -> {
                    when (
                        val done = QuiltInstaller.install(
                            gameRoot = gameDir,
                            vanillaVersion = vanillaVersion,
                            loaderVersion = pick.version.ifBlank { null },
                            preferences = AndroidServices.downloadPreferences,
                        ) { progress ->
                            _phase.value = Phase.Loader(
                                label = label,
                                detail = progress.step.labelOf(strings) + " · " + progress.detail,
                                fraction = if (progress.total > 0L) progress.fraction else null,
                            )
                        }
                    ) {
                        is Outcome.Ok -> label + " " + done.value.loaderVersion
                        is Outcome.Failed -> {
                            _phase.value = Phase.Failed(
                                strings.androidDownloadLoaderFailedBody(
                                    label = label,
                                    step = stepLabelOf(pick.kind, done.reason.stage, strings),
                                    detail = done.reason.message,
                                ),
                                listOf(done.reason.hint ?: strings.androidDownloadLoaderRetryHint),
                            )
                            return null
                        }
                        Outcome.Cancelled -> throw CancellationException(strings.androidDownloadLoaderCancelled(label))
                    }
                }
                else -> ""
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _phase.value = Phase.Failed(
                strings.androidDownloadLoaderFailedBody(
                    label = label,
                    step = stepLabelOf(pick.kind, "", strings),
                    detail = describe(e, strings),
                ),
                listOf(strings.androidDownloadLoaderRetryHint),
            )
            null
        }
    }

    private suspend fun run(target: ManifestVersion, gameDir: FsPath, pick: LoaderPick, strings: UiStrings) {
        _phase.value = Phase.Preparing(strings.androidDownloadFetchInfo)
        try {
            val versionText = withContext(Dispatchers.IO) { fetchText(target.url, strings) }
            val version = withContext(Dispatchers.IO) { parseVersionJson(versionText) }

            // 版本 json 本身也要落到 versions/<id>/<id>.json，
            // 否则 InstanceScanner 扫不到刚下完的这个版本。
            if (version.id.isNotBlank()) {
                val written = withContext(Dispatchers.IO) {
                    VersionJsonWriter.write(gameDir, version.id, versionText, strings)
                }
                if (written is Outcome.Failed) {
                    _phase.value = Phase.Failed(
                        strings.androidDownloadVersionJsonNotWritten,
                        listOf(written.reason.message).let { lines ->
                            val hint = written.reason.hint
                            if (hint.isNullOrBlank()) lines else lines + hint
                        },
                    )
                    return
                }
            }
            val downloader = HttpDownloader(preferences = AndroidServices.downloadPreferences, strings = strings)

            val base = buildList {
                DownloadPlanner.clientJar(version, gameDir)?.let(::add)
                addAll(DownloadPlanner.libraries(version, gameDir))
            }

            val objects = DownloadPlanner.assetIndex(version, gameDir)?.let { index ->
                _phase.value = Phase.Preparing(strings.androidDownloadAssetIndexDownloading)
                val report = downloader.download(listOf(index))
                val failure = report.failures.firstOrNull()
                if (failure != null) {
                    _phase.value = Phase.Failed(
                        strings.androidDownloadAssetIndexFailed(fsPathOf(index.target).name),
                        listOf(failure.reason),
                    )
                    return
                }
                withContext(Dispatchers.IO) {
                    a1AttemptOrNull { parseAssetIndex(File(index.target).readText()) }
                }
            }

            val items: List<DownloadItem> = if (objects != null) {
                base + DownloadPlanner.assets(objects, gameDir)
            } else {
                base
            }
            if (items.isEmpty()) {
                _phase.value = Phase.Failed(strings.androidDownloadNoDownloadableFiles, emptyList())
                return
            }

            val totalBytes = items.sumOf { if (it.size > 0) it.size else 0L }
            _phase.value = Phase.Downloading(
                DownloadProgress(completedFiles = 0, totalFiles = items.size, completedBytes = 0, totalBytes = totalBytes),
            )
            val report = downloader.download(items) { progress ->
                _phase.value = Phase.Downloading(progress)
            }
            if (!report.ok) {
                // 这一页本来就是「标题 + 明细」两段式，正好对上 core 的分层输出：
                // 标题说清几个文件、像什么原因，明细一行一个（文件名：原因）
                _phase.value = Phase.Failed(
                    DownloadFailureText.headline(report.failures, strings),
                    DownloadFailureText.lines(report.failures, DownloadFailureText.MAX_LISTED, strings) +
                        DownloadFailureText.more(report.failures, DownloadFailureText.MAX_LISTED, strings).let { if (it.isEmpty()) emptyList() else listOf(it) },
                )
                return
            }

            // 原版文件齐了。要叠加载器就接着装 —— 它的 profile json 是 inheritsFrom 这一版的，
            // 所以顺序不能反：先有原版，装出来的实例才起得来。
            val loaderLabel = if (pick.isVanilla || version.id.isBlank()) {
                ""
            } else {
                installLoader(gameDir, version.id, pick, strings) ?: return
            }
            _phase.value = Phase.Done(items.size, totalBytes, loaderLabel)
        } catch (e: CancellationException) {
            // 用户主动取消：不当作失败，取消按钮已经把状态置成 Cancelled。
            throw e
        } catch (e: Exception) {
            // 只显示 message 会丢掉类名，用户回报时无从判断是网络、权限还是磁盘。
            _phase.value = Phase.Failed(describe(e, strings), emptyList())
        } finally {
            job = null
        }
    }
}
