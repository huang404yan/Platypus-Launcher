package io.github.huang404yan.platypus.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.DownloadSource
import io.github.huang404yan.platypus.core.engine.download.DownloadSources
import io.github.huang404yan.platypus.core.engine.guide.EmptyGuide
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.MemoryDefaults
import io.github.huang404yan.platypus.core.engine.loader.FabricLoaderVersion
import io.github.huang404yan.platypus.core.engine.loader.isStableLoaderRelease
import io.github.huang404yan.platypus.core.engine.loader.ForgeVersion
import io.github.huang404yan.platypus.core.engine.loader.LegacyFabricLoaderVersion
import io.github.huang404yan.platypus.core.engine.loader.NeoForgeVersion
import io.github.huang404yan.platypus.core.engine.loader.QuiltLoaderVersion
import io.github.huang404yan.platypus.core.engine.loader.QuiltMeta
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import io.github.huang404yan.platypus.core.engine.version.VersionScope
import io.github.huang404yan.platypus.core.engine.version.VersionType
import io.github.huang404yan.platypus.core.engine.install.FabricInstaller
import io.github.huang404yan.platypus.core.engine.install.ForgeInstaller
import io.github.huang404yan.platypus.core.engine.install.InstallStep
import io.github.huang404yan.platypus.core.engine.install.LegacyFabricInstaller
import io.github.huang404yan.platypus.core.engine.install.LoaderChoice
import io.github.huang404yan.platypus.core.engine.install.LoaderPreflight
import io.github.huang404yan.platypus.core.engine.install.NeoForgeInstaller
import io.github.huang404yan.platypus.core.engine.install.QuiltInstaller
import io.github.huang404yan.platypus.core.engine.install.StepProgress
import io.github.huang404yan.platypus.core.engine.install.VanillaInstaller
import io.github.huang404yan.platypus.core.engine.install.VersionManifestCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 装完之后进度条停在 100% 的时长。
 *
 * 走满就消失会让人来不及确认「真的满了」，一直停着又像还没结束；
 * 5 秒是用户点名要的时长（docs/62 第 3 条）。
 */
private const val COMPLETION_HOLD_MS = 5000L

/**
 * 满了之后还剩多少毫秒要等，已经等够就是 0。
 *
 * [finishedAtMillis] 为 0 表示状态里没记时刻（老路径或测试里手搭的它），
 * 就当作“刚刚才装完”从头等一个完整时长，行为与改动前一致。
 */
internal fun holdRemainMs(finishedAtMillis: Long): Long {
    if (finishedAtMillis <= 0L) return COMPLETION_HOLD_MS
    val already = (System.currentTimeMillis() - finishedAtMillis).coerceAtLeast(0L)
    return (COMPLETION_HOLD_MS - already).coerceAtLeast(0L)
}

/**
 * 下载中「多久没收到数据」才值得在界面上点出来。
 *
 * 定成 10 秒：镜像时不时会卡三五秒再吐一批（尤其国内镜像对小文件），
 * 门槛太低会让这一行字闪来闪去，反而像出了故障。
 */
private const val STALL_WARN_SECONDS = 10L

/**
 * 下拉里的一项：版本号 + 右侧标签（stable/beta、推荐/最新）。
 *
 * [stable] 单独留一格而不是从 tag 里认字：标签是给人看的（「稳定」「预发布」「推荐」），
 * 哪天换个措辞，筛选逻辑不该跟着一起坏。
 */
private data class LoaderOption(
    val version: String,
    val tag: String,
    val selected: Boolean,
    val stable: Boolean = true,
)

internal val PAGE_MAX_WIDTH = 1040.dp

/** 一行里选加载器；点已选中的那个等于取消（回到「仅原版」）。 */
@Composable
private fun LoaderChoiceChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(
        label,
        Modifier
            .background(
                if (selected) colors.primary.copy(alpha = 0.12f) else colors.surfaceVariant,
                RoundedCornerShape(8.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = Space.MD, vertical = Space.SM),
        style = MaterialTheme.typography.bodySmall,
        color = if (selected) colors.primary else colors.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * 「顺带装某个加载器」的一行：勾选框 + 状态说明 + 版本下拉。
 *
 * Fabric 与 Forge 共用这一份 UI，只把「状态文案」「选项」「错误前缀」交给调用方决定：
 * 两边拉列表的机制完全不同（Fabric 一次几十个 stable/beta，Forge 只有推荐与最新两条），
 * 但用户看到的那一行应该长得一模一样。
 *
 * 下拉用展开式列表而不是 ExposedDropdownMenu——Compose MP 桌面端的 Menu 组件
 * 在弹层里对点击的响应不稳，直接铺一个可滚动的 Card 更省事。
 */
@Composable
private fun LoaderPickerRow(
    enabled: Boolean,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    status: String,
    options: List<LoaderOption>,
    onPick: (String) -> Unit,
    errorPrefix: String,
    error: String?,
    installedNote: String?,
    installedError: Boolean,
    /**
     * 这个加载器有没有「稳定 / 测试」的区分。没有就别渲染那个勾选框：
     * 一个永远筛不出东西的开关比没有更糟。
     */
    hasStableTiers: Boolean = false,
    stableOnly: Boolean = false,
    onStableOnlyChange: ((Boolean) -> Unit)? = null,
) {
    val strings = LocalUiStrings.current
    var expanded by remember { mutableStateOf(false) }
    // 筛之后还剩谁。没开筛选时就是原样，不做无谓的复制。
    val shown = if (stableOnly && hasStableTiers) options.filter { it.stable } else options

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
        if (hasStableTiers && options.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.XS),
            ) {
                Checkbox(
                    checked = stableOnly,
                    onCheckedChange = { onStableOnlyChange?.invoke(it) },
                    enabled = enabled,
                )
                Text(strings[UiText.DOWNLOADS_ONLY_STABLE], style = MaterialTheme.typography.bodySmall)
                Text(
                    // 给一个数，让用户知道勾上之后还剩几条：一个只是「少了一些」的开关
                    // 等于没开关。
                    strings.downloadsStableCount(options.count { it.stable }, options.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onCheckedChange(it) },
                enabled = enabled,
            )
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                status,
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // 这个按钮原来只是个小尺寸的文字按钮，点击区就一行字高 —— 用户抱怨
            // 「选择的框太小点不中」（2026-11-16）。改成占满 1/3 宽、最小 44dp 高，
            // 且把「当前选中的版本号」直接写在按钮上，不展开也知道选了哪个。
            OutlinedButton(
                onClick = { expanded = !expanded },
                modifier = Modifier
                    .weight(1f, fill = false)
                    .widthIn(min = 140.dp)
                    .heightIn(min = 44.dp),
                enabled = enabled && shown.isNotEmpty(),
            ) {
                Text(
                    when {
                        expanded -> strings[UiText.DOWNLOADS_COLLAPSE]
                        options.isEmpty() -> strings[UiText.DOWNLOADS_PICK_LOADER]
                        shown.isEmpty() -> strings[UiText.DOWNLOADS_NEED_STABLE]
                        // 选中的版本可能被「只看稳定版」筛掉了，按钮上仍然要显示它：
                        // 用户选过的那个才是在装的那个，不能说成「选 loader 版本」。
                        else -> options.firstOrNull { it.selected }?.let {
                            strings.downloadsVersionButton(it.version)
                        } ?: strings[UiText.DOWNLOADS_PICK_LOADER]
                    },
                    maxLines = 1,
                )
            }
        }

        if (installedNote != null) {
            Text(
                installedNote,
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = if (installedError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (expanded) {
            // R6「卡片里不再放卡片」：分区已是卡片/单层，列表底只留 surfaceVariant 填充。
            Box(
                Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small),
            ) {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 240.dp).padding(Space.XS)) {
                    items(shown, key = { it.version }) { entry ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(
                                    if (entry.selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    else Color.Transparent,
                                    MaterialTheme.shapes.small,
                                )
                                .clickable(enabled = enabled) {
                                    onPick(entry.version)
                                    // 选了版本就等于要吃这个加载器，顺手把勾选框勾上：
                                    // 用户点的是「这个版本」，不该再回头看那个勾选框。
                                    onCheckedChange(true)
                                    expanded = false
                                }
                                .padding(horizontal = Space.MD, vertical = Space.MD),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                entry.version,
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                entry.tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        if (error != null) {
            DownloadHint(strings.downloadsLoaderError(errorPrefix, error), error = true)
        }
    }
}

/** Fabric 那一行：把 loader 列表映射成通用行需要的文案与选项。 */
@Composable
private fun FabricRow(
    enabled: Boolean,
    installFabric: Boolean,
    onInstallFabricChange: (Boolean) -> Unit,
    gameVersion: String,
    versions: List<FabricLoaderVersion>,
    selected: String,
    onSelectedChange: (String) -> Unit,
    loading: Boolean,
    error: String?,
    installed: InstalledLoaderState,
    stableOnly: Boolean,
    onStableOnlyChange: (Boolean) -> Unit,
) {
    val strings = LocalUiStrings.current
    val installedNote = installedLoaderNote(installed, "Fabric", strings)
    LoaderPickerRow(
        enabled = enabled,
        checked = installFabric,
        onCheckedChange = onInstallFabricChange,
        title = strings.downloadsRowTitle("Fabric"),
        status = when {
            gameVersion.isBlank() -> strings[UiText.DOWNLOADS_LOADER_NO_GAME]
            loading -> strings.downloadsLoaderChecking("Fabric")
            error != null -> strings.downloadsLoaderFailed("Fabric")
            versions.isEmpty() -> strings.downloadsLoaderNone("Fabric")
            selected.isBlank() -> strings.downloadsLoaderPick("Fabric")
            else -> strings.downloadsLoaderPicked(selected, versions.size)
        },
        options = versions.map {
            LoaderOption(
                version = it.version,
                tag = if (it.stable || isStableLoaderRelease(it.version)) "stable" else "beta",
                selected = it.version == selected,
                stable = it.stable || isStableLoaderRelease(it.version),
            )
        },
        onPick = onSelectedChange,
        errorPrefix = "Fabric",
        error = error,
        installedNote = installedNote,
        installedError = installed is InstalledLoaderState.Failed,
        hasStableTiers = true,
        stableOnly = stableOnly,
        onStableOnlyChange = onStableOnlyChange,
    )
}

/**
 * Forge 那一行。
 *
 * 选项来自 maven-metadata.xml 的全量清单（几十到上百条），推荐与最新各带一个标签，
 * 其余是历史版本 —— 用户想退到一个旧一点的 Forge 时有得选。
 * promotions_slim.json 仍然要拉，它决定谁是「推荐」。 */
@Composable
private fun ForgeRow(
    enabled: Boolean,
    installForge: Boolean,
    onInstallForgeChange: (Boolean) -> Unit,
    gameVersion: String,
    versions: List<ForgeVersion>,
    selected: String,
    onSelectedChange: (String) -> Unit,
    loading: Boolean,
    error: String?,
    installed: InstalledLoaderState,
) {
    val strings = LocalUiStrings.current
    val installedNote = installedLoaderNote(installed, "Forge", strings)
    LoaderPickerRow(
        enabled = enabled,
        checked = installForge,
        onCheckedChange = onInstallForgeChange,
        title = strings.downloadsRowTitle("Forge"),
        status = when {
            gameVersion.isBlank() -> strings[UiText.DOWNLOADS_LOADER_NO_GAME]
            loading -> strings.downloadsLoaderChecking("Forge")
            error != null -> strings.downloadsLoaderFailed("Forge")
            versions.isEmpty() -> strings.downloadsLoaderNone("Forge")
            selected.isBlank() -> strings.downloadsLoaderPick("Forge")
            else -> strings.downloadsLoaderPickedForge(selected, versions.size)
        },
        options = versions.map {
            LoaderOption(version = it.version, tag = it.labelOf(strings), selected = it.version == selected)
        },
        onPick = onSelectedChange,
        errorPrefix = "Forge",
        error = error,
        installedNote = installedNote,
        installedError = installed is InstalledLoaderState.Failed,
    )
}

/**
 * NeoForge 那一行。
 *
 * 与 Forge 长得一样，但选项来源不同：NeoForge 走自己的 maven-metadata.xml，
 * 而 NeoForge 是 maven 里一长串真实版本号（21.1.265 这种），每个版本都能选。
 * 数量可能上千，所以只列当前游戏版本能用的那几十个。
 */
@Composable
private fun NeoForgeRow(
    enabled: Boolean,
    installNeoForge: Boolean,
    onInstallNeoForgeChange: (Boolean) -> Unit,
    gameVersion: String,
    versions: List<NeoForgeVersion>,
    selected: String,
    onSelectedChange: (String) -> Unit,
    loading: Boolean,
    error: String?,
    installed: InstalledLoaderState,
    stableOnly: Boolean,
    onStableOnlyChange: (Boolean) -> Unit,
) {
    val strings = LocalUiStrings.current
    val installedNote = installedLoaderNote(installed, "NeoForge", strings)
    LoaderPickerRow(
        enabled = enabled,
        checked = installNeoForge,
        onCheckedChange = onInstallNeoForgeChange,
        title = strings.downloadsRowTitle("NeoForge"),
        status = when {
            gameVersion.isBlank() -> strings[UiText.DOWNLOADS_LOADER_NO_GAME]
            loading -> strings.downloadsLoaderChecking("NeoForge")
            error != null -> strings.downloadsLoaderFailed("NeoForge")
            versions.isEmpty() -> strings.downloadsLoaderNone("NeoForge")
            selected.isBlank() -> strings.downloadsLoaderPick("NeoForge")
            else -> strings.downloadsLoaderPicked(selected, versions.size)
        },
        options = versions.map {
            LoaderOption(
                version = it.version,
                tag = it.labelOf(strings),
                selected = it.version == selected,
                stable = it.stable,
            )
        },
        onPick = onSelectedChange,
        errorPrefix = "NeoForge",
        error = error,
        installedNote = installedNote,
        installedError = installed is InstalledLoaderState.Failed,
        hasStableTiers = true,
        stableOnly = stableOnly,
        onStableOnlyChange = onStableOnlyChange,
    )
}

/**
 * Quilt 那一行。
 *
 * 与 Fabric 长得一样（同样是「原版之上叠一层」），但选项来源不同：
 * Quilt 的清单按构建时间排、且没有 stable 字段，所以默认值要靠自己按版本号挑，
 * 不能像 Fabric 那样拿第一个标了 stable 的。
 */
@Composable
private fun QuiltRow(
    enabled: Boolean,
    installQuilt: Boolean,
    onInstallQuiltChange: (Boolean) -> Unit,
    gameVersion: String,
    versions: List<QuiltLoaderVersion>,
    selected: String,
    onSelectedChange: (String) -> Unit,
    loading: Boolean,
    error: String?,
    installed: InstalledLoaderState,
    stableOnly: Boolean,
    onStableOnlyChange: (Boolean) -> Unit,
) {
    val strings = LocalUiStrings.current
    val installedNote = installedLoaderNote(installed, "Quilt", strings)
    LoaderPickerRow(
        enabled = enabled,
        checked = installQuilt,
        onCheckedChange = onInstallQuiltChange,
        title = strings.downloadsRowTitle("Quilt"),
        status = when {
            gameVersion.isBlank() -> strings[UiText.DOWNLOADS_LOADER_NO_GAME]
            loading -> strings.downloadsLoaderChecking("Quilt")
            error != null -> strings.downloadsLoaderFailed("Quilt")
            versions.isEmpty() -> strings.downloadsLoaderNone("Quilt")
            selected.isBlank() -> strings.downloadsLoaderPick("Quilt")
            else -> strings.downloadsLoaderPicked(selected, versions.size)
        },
        options = versions.map {
            LoaderOption(
                version = it.version,
                tag = if (it.isRelease) "stable" else "beta",
                selected = it.version == selected,
                stable = it.isRelease,
            )
        },
        onPick = onSelectedChange,
        errorPrefix = "Quilt",
        error = error,
        installedNote = installedNote,
        installedError = installed is InstalledLoaderState.Failed,
        hasStableTiers = true,
        stableOnly = stableOnly,
        onStableOnlyChange = onStableOnlyChange,
    )
}

/**
 * Legacy Fabric 那一行。
 *
 * 与 Quilt 长得一样，差别在默认值怎么挑：它的清单本身带 stable 字段（与 Fabric 同构），
 * 拿第一个标了 stable 的就行，不需要像 Quilt 那样按版本号自己数。
 *
 * 它能装的游戏版本最高只到 1.13.2 —— 版本清单为空时要说清是「这个版本没有」，
 * 而不是让人以为网络坏了。
 */
@Composable
private fun LegacyFabricRow(
    enabled: Boolean,
    installLegacyFabric: Boolean,
    onInstallLegacyFabricChange: (Boolean) -> Unit,
    gameVersion: String,
    versions: List<LegacyFabricLoaderVersion>,
    selected: String,
    onSelectedChange: (String) -> Unit,
    loading: Boolean,
    error: String?,
    installed: InstalledLoaderState,
    stableOnly: Boolean,
    onStableOnlyChange: (Boolean) -> Unit,
) {
    val strings = LocalUiStrings.current
    val installedNote = installedLoaderNote(installed, "Legacy Fabric", strings)
    LoaderPickerRow(
        enabled = enabled,
        checked = installLegacyFabric,
        onCheckedChange = onInstallLegacyFabricChange,
        title = strings.downloadsRowTitle("Legacy Fabric"),
        status = when {
            gameVersion.isBlank() -> strings[UiText.DOWNLOADS_LOADER_NO_GAME]
            loading -> strings.downloadsLoaderChecking("Legacy Fabric")
            error != null -> strings.downloadsLoaderFailed("Legacy Fabric")
            versions.isEmpty() -> strings.downloadsLoaderNoneLegacy("Legacy Fabric")
            selected.isBlank() -> strings.downloadsLoaderPick("Legacy Fabric")
            else -> strings.downloadsLoaderPicked(selected, versions.size)
        },
        options = versions.map {
            LoaderOption(
                version = it.version,
                tag = if (it.stable || isStableLoaderRelease(it.version)) "stable" else "beta",
                selected = it.version == selected,
                stable = it.stable || isStableLoaderRelease(it.version),
            )
        },
        onPick = onSelectedChange,
        errorPrefix = "Legacy Fabric",
        error = error,
        installedNote = installedNote,
        installedError = installed is InstalledLoaderState.Failed,
        hasStableTiers = true,
        stableOnly = stableOnly,
        onStableOnlyChange = onStableOnlyChange,
    )
}

/**
 * 下载页：选一个原版版本，一次完成「下载 → 补 Java → 建实例」。
 *
 * 解析、下载、解压都在 Dispatchers.IO 上跑，界面只读状态，不阻塞 UI 线程。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadsPage(
    initialGameRoot: String?,
    backend: LauncherBackend? = null,
    /** 左栏「刷新」按钮的信号：每点一次加一，页面拿它当 LaunchedEffect 的 key。 */
    refreshTick: Int = 0,
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层加分隔线。 */
    uiMode: UiMode = UiMode.DEFAULT,
    onInstalled: (Instance) -> Unit = {},
) {
    val strings = LocalUiStrings.current
    val downloadPrefs = LocalDownloadPreferences.current
    var gameDirText by remember { mutableStateOf(initialGameRoot ?: defaultGameRoot()) }
    // 设置里指定的默认内存；一键装按它登记新实例，用户装完还能在启动页单独改
    var defaultMemoryMb by remember { mutableStateOf(Instance.DEFAULT_MEMORY_MB) }
    // 设置里选的下载源。每次点「安装 / 重试这一步」都拿它重新灌一遍进程级偏好 ——
    // 上一次失败可能已经把偏好带到官方源上了，不重置等于偷偷换了用户的设置。
    var preferredSource by remember { mutableStateOf(DownloadSource.DEFAULT) }
    var versionText by remember { mutableStateOf("") }
var filterText by rememberSaveable { mutableStateOf("") }
    // 版本列表显示到哪一档。默认只看正式版：清单里四百多个版本，
    // 把快照和远古版一起铺出来等于让用户自己拿过滤框猜。
var versionScope by rememberSaveable(stateSaver = VersionScopeSaver) { mutableStateOf(VersionScope()) }
    // 版本列表展开态：从列表点了版本就收起，页面收紧到加载器与安装按钮（2026-12-31 走查反馈）。
    var versionListExpanded by rememberSaveable { mutableStateOf(true) }

    // Fabric：选中的版本变化时重新拉 loader 列表，默认落在最新 stable 上。
    var installFabric by remember { mutableStateOf(false) }
    // 「只看稳定版」默认关：发布者行为不一，稳定判定难免有错漏，全列出来让用户自己挑。
    var fabricStableOnly by remember { mutableStateOf(false) }
    var loaderVersions by remember { mutableStateOf<List<FabricLoaderVersion>>(emptyList()) }
    var loaderVersion by remember { mutableStateOf("") }
    var loaderError by remember { mutableStateOf<String?>(null) }
    var loadingLoaders by remember { mutableStateOf(false) }

    // Forge：官方只给 recommended / latest 两个频道，拉一次就有全部可选项。
    // 与 Fabric 互斥——一次只能叠一层加载器，两个都勾着装出来的东西没法解释。
    var installForge by remember { mutableStateOf(false) }
    var forgeVersions by remember { mutableStateOf<List<ForgeVersion>>(emptyList()) }
    var forgeVersion by remember { mutableStateOf("") }
    var forgeError by remember { mutableStateOf<String?>(null) }
    var loadingForge by remember { mutableStateOf(false) }

    // NeoForge：一次能列出几十个真实版本号，同样与上面两个互斥。
    var installNeoForge by remember { mutableStateOf(false) }
    var neoforgeStableOnly by remember { mutableStateOf(false) }
    var neoforgeVersions by remember { mutableStateOf<List<NeoForgeVersion>>(emptyList()) }
    var neoforgeVersion by remember { mutableStateOf("") }
    var neoforgeError by remember { mutableStateOf<String?>(null) }
    var loadingNeoForge by remember { mutableStateOf(false) }

    // Quilt：同样是「原版之上叠一层」，与上面三个两两互斥。
    var installQuilt by remember { mutableStateOf(false) }
    var quiltVersions by remember { mutableStateOf<List<QuiltLoaderVersion>>(emptyList()) }
    var quiltVersion by remember { mutableStateOf("") }
    var quiltError by remember { mutableStateOf<String?>(null) }
    var loadingQuilt by remember { mutableStateOf(false) }
    var quiltStableOnly by remember { mutableStateOf(false) }

    // Legacy Fabric：同样「原版之上叠一层」，与上面四个两两互斥。
    var installLegacyFabric by remember { mutableStateOf(false) }
    var legacyFabricVersions by remember { mutableStateOf<List<LegacyFabricLoaderVersion>>(emptyList()) }
    var legacyFabricVersion by remember { mutableStateOf("") }
    var legacyFabricError by remember { mutableStateOf<String?>(null) }
    var loadingLegacyFabric by remember { mutableStateOf(false) }
    var legacyFabricStableOnly by remember { mutableStateOf(false) }

    var installedLoaders by remember {
        mutableStateOf(
            InstalledLoaderInventory(
                fabric = InstalledLoaderState.Idle,
                forge = InstalledLoaderState.Idle,
                neoforge = InstalledLoaderState.Idle,
                quilt = InstalledLoaderState.Idle,
                legacyFabric = InstalledLoaderState.Idle,
            ),
        )
    }

    var manifest by remember { mutableStateOf<VersionManifest?>(null) }
    var manifestError by remember { mutableStateOf<String?>(null) }
    // 用的是缓存时的一句提示。它不是错误（列表能用、能装），但用户得知道为什么
    // 屏幕上没有「最新快照」——那是网络没通的后果，不是启动器没实现。
    var manifestNotice by remember { mutableStateOf("") }
    // 选目录失败时的提示（弹不出选择窗口这类）。取消不写，成功也不写。
    var pickNotice by remember { mutableStateOf("") }
    var loadingManifest by remember { mutableStateOf(false) }

    // 安装状态住在进程级的 OneClickRunner 里，不跟着页面走：
    // 用 remember 存的话，切到「实例」页再切回来，下载到一半的协程会被取消。
    val install = OneClickRunner.state.collectAsState().value
    val phase = install.phase
    val currentStep = install.currentStep
    val stepStates = install.stepStates
    val progress = install.progress
    val speedBytesPerSecond = install.speedBytesPerSecond
    val elapsedMs = install.elapsedMs
    val message = install.message
    // 失败时 phase 里存着原始原因，state.message 也拼了同一句话；而「条件没满足」的提示
    // 只写进 message、不动 phase。下面两处提示靠这一行分辨：同一个话题只说一次。
    val failureText = (phase as? InstallPhase.Failed)?.let {
        strings.downloadsFailedLine(it.step.labelOf(strings), describeFailure(it.message, it.hint))
    }
    // 点「一键安装 / 重试这一步」时把页面送回顶部：状态摘要卡在那里，不滚回去就等于没反馈。
    // 必须声明在 startInstall() 之前 —— 局部函数看不到它后面才声明的局部变量。
    val scroll = rememberScrollState()
    val scrollScope = rememberCoroutineScope()

    suspend fun refreshManifest() {
        loadingManifest = true
        manifestError = null
        manifestNotice = ""
        withContext(Dispatchers.IO) {
            try {
                val loaded = VanillaInstaller.loadManifestDetailed(backend?.configFiles?.manifestCache, preferences = downloadPrefs)
                manifest = loaded.manifest
                if (loaded.fromCache) {
                    manifestNotice = VersionManifestCache.cachedManifestHint(loaded.savedAtMillis, strings)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                manifestError = e.message ?: (e::class.simpleName ?: strings[UiText.DOWNLOADS_LIST_FAILED])
            }
        }
        loadingManifest = false
    }

    /**
     * 点「一键安装」或「重试这一步」都走这里。
     *
     * 两个按钮都在这页偏下的位置，而状态摘要卡在最上面。点完不把视线送回去，用户看到的
     * 就是脚边那一行纹丝不动，于是判断「没反应」—— 所以每次点击都先滚回顶部：要么立刻
     * 看到蓝色进度卡（真开始了），要么看到红色提示（校验没过，缺什么一目了然）。
     */
    fun startInstall() {
        scrollScope.launch { scroll.animateScrollTo(0) }
        // 每次都从用户设置的那个源开始试：上一次失败可能已经把偏好带到官方源上了。
        downloadPrefs.source = preferredSource
        // 后端先取出来：下面每条分支都要用它，也省得编译器在 when 之后还以为它可能为 null。
        val ready = backend
        if (ready == null) {
            OneClickRunner.hint(strings[UiText.DOWNLOADS_HINT_BACKEND])
            return
        }
        val dirText = gameDirText.trim()
        if (dirText.isEmpty()) {
            OneClickRunner.hint(strings[UiText.DOWNLOADS_HINT_NO_DIR])
            return
        }
        val id = versionText.trim()
        if (id.isEmpty()) {
            OneClickRunner.hint(strings[UiText.DOWNLOADS_HINT_NO_VERSION])
            return
        }
        if (installFabric && loaderVersion.isBlank()) {
            OneClickRunner.hint(strings.downloadsLoaderNotChosen("Fabric"))
            return
        }
        if (installForge && forgeVersion.isBlank()) {
            OneClickRunner.hint(strings.downloadsLoaderNotChosen("Forge"))
            return
        }
        if (installNeoForge && neoforgeVersion.isBlank()) {
            OneClickRunner.hint(strings.downloadsLoaderNotChosen("NeoForge"))
            return
        }
        if (installQuilt && quiltVersion.isBlank()) {
            OneClickRunner.hint(strings.downloadsLoaderNotChosen("Quilt"))
            return
        }
        if (installLegacyFabric && legacyFabricVersion.isBlank()) {
            OneClickRunner.hint(strings.downloadsLoaderNotChosenLegacy("Legacy Fabric"))
            return
        }
        val dir = File(dirText)
        val choice = when {
            installFabric -> LoaderChoice.Fabric(loaderVersion)
            installForge -> LoaderChoice.Forge(forgeVersion)
            installNeoForge -> LoaderChoice.NeoForge(neoforgeVersion)
            installQuilt -> LoaderChoice.Quilt(quiltVersion)
            installLegacyFabric -> LoaderChoice.LegacyFabric(legacyFabricVersion)
            else -> LoaderChoice.Vanilla
        }
        // 加载器认不认这个游戏版本，在这里先说一遍：安装链路里也拦了同一件事，但那边
        // 已经切到进度页、打了一层红勾才说，用户会以为「点下去就出错了」。这里说完直接返回，
        // 什么都不动。认不出版本（手填了怪字符串）时返回 null，交给安装链路处理。
        val blocked = LoaderPreflight.of(choice, id, strings)
        if (blocked != null) {
            OneClickRunner.hint(blocked.title + "。" + blocked.reason + " " + blocked.advice)
            return
        }
        // 跑在 OneClickRunner 的进程级作用域里：切页不会打断，回来还能看到进度。
        OneClickRunner.start(
            gameDir = dir.toFsPath(),
            versionId = id,
            memoryMb = defaultMemoryMb,
            loader = choice,
            manifest = manifest,
            javaRuntimes = ready.javaRuntimes,
            instances = ready.instances,
            strings = strings,
            preferences = downloadPrefs,
        )
    }

    /** 拉某个原版版本的 Fabric loader 列表；失败只记原因，不弹错。 */
    suspend fun refreshLoaders(gameVersion: String) {
        if (gameVersion.isBlank()) {
            loaderVersions = emptyList()
            loaderVersion = ""
            return
        }
        loadingLoaders = true
        loaderError = null
        try {
            withContext(Dispatchers.IO) {
                val versions = FabricInstaller.listLoaders(gameVersion, strings, preferences = downloadPrefs)
                loaderVersions = versions
                val preferred = versions.firstOrNull { it.stable } ?: versions.firstOrNull()
                loaderVersion = preferred?.version.orEmpty()
            }
        } catch (e: CancellationException) {
            // 换版本号会重启 LaunchedEffect，正在飞的请求被取消是正常现象，不能当成「拉取失败」显示
            throw e
        } catch (e: Exception) {
            loaderVersions = emptyList()
            loaderVersion = ""
            loaderError = e.message ?: (e::class.simpleName ?: strings.downloadsLoaderFetchFailed("Fabric"))
        } finally {
            // 取消时也要把 loading 收掉，否则界面会一直停在「正在查 loader 列表…」
            loadingLoaders = false
        }
    }


    /** 拉某个原版版本的 Quilt loader 列表；失败只记原因，不弹错。 */
    suspend fun refreshQuiltLoaders(gameVersion: String) {
        if (gameVersion.isBlank()) {
            quiltVersions = emptyList()
            quiltVersion = ""
            return
        }
        loadingQuilt = true
        quiltError = null
        try {
            withContext(Dispatchers.IO) {
                val versions = QuiltInstaller.listLoaders(gameVersion, strings, preferences = downloadPrefs)
                quiltVersions = versions
                // 清单按构建时间排，不能取第一个；latestGrown 按版本号挑最高的正式版。
                quiltVersion = QuiltMeta.latestGrown(versions)?.version.orEmpty()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            quiltVersions = emptyList()
            quiltVersion = ""
            quiltError = e.message ?: (e::class.simpleName ?: strings.downloadsLoaderFetchFailed("Quilt"))
        } finally {
            loadingQuilt = false
        }
    }

    /** 拉某个原版版本的 Legacy Fabric loader 列表；失败只记原因，不弹错。 */
    suspend fun refreshLegacyFabricLoaders(gameVersion: String) {
        if (gameVersion.isBlank()) {
            legacyFabricVersions = emptyList()
            legacyFabricVersion = ""
            return
        }
        loadingLegacyFabric = true
        legacyFabricError = null
        try {
            withContext(Dispatchers.IO) {
                val versions = LegacyFabricInstaller.listLoaders(gameVersion, strings, preferences = downloadPrefs)
                legacyFabricVersions = versions
                // 清单与 Fabric 同构，带 stable 标记，取第一个 stable 的。
                val preferred = versions.firstOrNull { it.stable } ?: versions.firstOrNull()
                legacyFabricVersion = preferred?.version.orEmpty()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            legacyFabricVersions = emptyList()
            legacyFabricVersion = ""
            legacyFabricError = e.message ?: (e::class.simpleName ?: strings.downloadsLoaderFetchFailed("Legacy Fabric"))
        } finally {
            loadingLegacyFabric = false
        }
    }

    /** 拉某个原版版本的全部 Forge 版本（推荐/最新带标签）；失败只记原因，不弹错。 */
    suspend fun refreshForgeVersions(gameVersion: String) {
        if (gameVersion.isBlank()) {
            forgeVersions = emptyList()
            forgeVersion = ""
            return
        }
        loadingForge = true
        forgeError = null
        try {
            withContext(Dispatchers.IO) {
                val versions = ForgeInstaller.listVersions(gameVersion, strings, preferences = downloadPrefs)
                forgeVersions = versions
                // 默认落在推荐版；没有推荐的版本（新版本刚发时常见）才用最新。
                val preferred = versions.firstOrNull { it.recommended }
                    ?: versions.firstOrNull { it.latest }
                    ?: versions.firstOrNull()
                forgeVersion = preferred?.version.orEmpty()
            }
        } catch (e: CancellationException) {
            // 与 Fabric 同理：换版本号会重启 LaunchedEffect，取消不是失败
            throw e
        } catch (e: Exception) {
            forgeVersions = emptyList()
            forgeVersion = ""
            forgeError = e.message ?: (e::class.simpleName ?: strings.downloadsLoaderFetchFailed("Forge"))
        } finally {
            loadingForge = false
        }
    }

    /** 拉某个原版版本的 NeoForge 版本列表；失败只记原因，不弹错。 */
    suspend fun refreshNeoForgeVersions(gameVersion: String) {
        if (gameVersion.isBlank()) {
            neoforgeVersions = emptyList()
            neoforgeVersion = ""
            return
        }
        loadingNeoForge = true
        neoforgeError = null
        try {
            withContext(Dispatchers.IO) {
                val versions = NeoForgeInstaller.listVersions(gameVersion, preferences = downloadPrefs)
                neoforgeVersions = versions
                // 默认落在清单里最新的稳定版：与 Fabric 一样，用户大多数时候要的是「能跑的最新」。
                val preferred = versions.lastOrNull { it.stable } ?: versions.lastOrNull()
                neoforgeVersion = preferred?.version.orEmpty()
            }
        } catch (e: CancellationException) {
            // 与 Fabric / Forge 同理：换版本号会重启 LaunchedEffect，取消不是失败
            throw e
        } catch (e: Exception) {
            neoforgeVersions = emptyList()
            neoforgeVersion = ""
            neoforgeError = e.message ?: (e::class.simpleName ?: strings.downloadsLoaderFetchFailed("NeoForge"))
        } finally {
            loadingNeoForge = false
        }
    }

    fun cancelInstall() {
        OneClickRunner.cancel(strings)
    }

    LaunchedEffect(versionText) {
        // 换版本就换加载器列表；不开「装 Fabric / Forge」时也顺手拉，用户一勾就有得选。
        // 手打版本号时每敲一个字符都会触发一次，先等 400ms 让输入停下来，避免连发请求互相取消。
        if (versionText.isBlank()) return@LaunchedEffect
        delay(400)
        refreshLoaders(versionText.trim())
        // Forge 要拉两个文件：promotions_slim.json（4 KB，定推荐/最新）与
        // maven-metadata.xml（约 200 KB，定全量可选版本）。失败也不影响只装原版，
        // 所以和 Fabric 一样只记原因不弹错。
        refreshForgeVersions(versionText.trim())
        // NeoForge 的 maven-metadata.xml 有几十 KB（上千个版本），拉一次只要几百毫秒。
        refreshNeoForgeVersions(versionText.trim())
        // Quilt 的 loader 清单与 Fabric 一样只几 KB，顺手一起拉。
        refreshQuiltLoaders(versionText.trim())
        // Legacy Fabric 同理；它只认 1.13.2 及以下，上面那些版本会返回空清单。
        refreshLegacyFabricLoaders(versionText.trim())
    }

    LaunchedEffect(Unit) {
        // 设置里的默认游戏目录与默认内存先读，避免用户每次都要重填目录、装出来的实例内存是写死的
        val repository = backend?.settings
        if (repository != null) {
            val stored = withContext(Dispatchers.IO) { runCancellableCatching { repository.load() }.getOrNull() }
            if (stored != null) {
                if (initialGameRoot.isNullOrBlank() && stored.defaultGameRoot.isNotBlank()) {
                    gameDirText = stored.defaultGameRoot
                }
                defaultMemoryMb = MemoryDefaults.resolve(stored.defaultMemoryMb, stored.defaultMemoryAuto, SystemMemory.totalMb)
                // 设置里选的下载源记下来：点「重试这一步」时要把它重新灌回进程级偏好。
                // 一次安装里镜像失败会自动退到官方源，那个退让会留在 DownloadPreference 上；
                // 不重置的话，「重试」这一下的起点已经不是用户设置的那个源了。
                preferredSource = DownloadSource.of(stored.downloadSource)
                downloadPrefs.source = preferredSource
            }
        }
        if (manifest == null) refreshManifest()
    }

    // 安装中不展示旧结果；完成、失败或取消后重扫，避免把安装前的「没有」留到最后。
    LaunchedEffect(gameDirText.trim(), versionText.trim(), phase, refreshTick) {
        if (gameDirText.isBlank() || versionText.isBlank() || phase is InstallPhase.Running) {
            installedLoaders = InstalledLoaderInventory(
                fabric = InstalledLoaderState.Idle,
                forge = InstalledLoaderState.Idle,
                neoforge = InstalledLoaderState.Idle,
                quilt = InstalledLoaderState.Idle,
                legacyFabric = InstalledLoaderState.Idle,
            )
            return@LaunchedEffect
        }
        installedLoaders = InstalledLoaderInventory(
            fabric = InstalledLoaderState.Loading,
            forge = InstalledLoaderState.Loading,
            neoforge = InstalledLoaderState.Loading,
            quilt = InstalledLoaderState.Loading,
            legacyFabric = InstalledLoaderState.Loading,
        )
        delay(300L)
        installedLoaders = scanInstalledLoaders(File(gameDirText.trim()).toFsPath(), versionText.trim())
    }

    // 左栏那个「↻」：重拉版本清单。tick 为 0 是首次组合，交给上面那个 effect 拉就行。
    LaunchedEffect(refreshTick) {
        if (refreshTick > 0) refreshManifest()
    }

    val busy = phase is InstallPhase.Running
    // 先按范围筛档位，再按过滤词筛名字：两个条件都作用在「这一屏要显示什么」上。
    val versions = manifest?.scope(versionScope).orEmpty()
    val visible = if (filterText.isBlank()) {
        versions
    } else {
        versions.filter { it.id.contains(filterText.trim(), ignoreCase = true) }
    }

    // 整页要能滚：一键装的步骤列表、进度、失败重试、整合包导入都在版本列表下面，
    // 1280x800 这种默认窗口高度下不加滚动就有半屏内容是永远看不到的。
    // 这个 scroll 要能被 startInstall() 拿去滚回顶部 —— 所以它不能是匿名实参。

    // P1-12：宽屏内容限宽居中；主按钮钉底常驻（PCL 惯例），表单与分步进度在上方滚动区。
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = PAGE_MAX_WIDTH)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                // 标题一行、简介另起一行占满宽，800dp 英文副标题不再被标题挤成两行截断。
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(Space.XS),
                ) {
                    Text(
                        strings[UiText.DOWNLOADS_TITLE],
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        strings[UiText.DOWNLOADS_SUBTITLE_HEAD] + (if (strings === UiStringsEnUs) " " else "") +
                            strings[UiText.DOWNLOADS_SUBTITLE_TAIL],
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }



            // 安装状态置顶：原来的进度、速度、失败原因都在整页最下面，一滚就看不见，
            // 用户点完「一键安装」往往以为没反应（窗口小的时候更明显）。这里只放一行摘要，
            // 详细的分步列表仍在下方，两处说的是同一份状态。
            InstallStatusBanner(
                phase = phase,
                currentStep = currentStep,
                progress = progress,
                speedBytesPerSecond = speedBytesPerSecond,
                elapsedMs = elapsedMs,
                message = message,
                finishedAtMillis = install.finishedAtMillis,
                onStart = onInstalled,
                onRetry = { startInstall() },
                retryNote = strings[UiText.DOWNLOADS_RETRY_NOTE],
                attempt = install.attempt,
            )

            // 3a 试点（docs/76:260 + docs/94 R6）：页面按职责分四个分区，完整档卡片承载、
            // 简洁档单层加分隔线；安装状态横幅自带卡片，留在分区外。
            SectionBlock(uiMode) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.MD),
                ) {
                    OutlinedTextField(
                        value = gameDirText,
                        onValueChange = { gameDirText = it },
                        modifier = Modifier.weight(1f),
                        label = { Text(strings[UiText.DOWNLOADS_DIR_LABEL]) },
                        singleLine = true,
                        enabled = !busy,
                    )
                    OutlinedButton(
                        onClick = {
                            pickDirectory(
                                backend?.filePickers,
                                strings[UiText.DOWNLOADS_DIR_PICK],
                                gameDirText,
                                strings = strings,
                            ) { pickNotice = it }?.let { gameDirText = it.text }
                        },
                        enabled = !busy,
                    ) { Text(strings[UiText.DOWNLOADS_ELLIPSIS]) }
                }
                if (pickNotice.isNotBlank()) DownloadHint(pickNotice, error = true)
            }
            if (uiMode == UiMode.SIMPLE) {
                // 简洁档的分区界线：完整档靠卡片底色分界，不画线（与启动页侧栏同口径）。
                Box(
                    Modifier.fillMaxWidth().height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                )
            }


            SectionBlock(uiMode) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.MD),
                ) {
                    OutlinedTextField(
                        value = filterText,
                        onValueChange = { filterText = it },
                        modifier = Modifier.weight(1f),
                        label = { Text(strings[UiText.DOWNLOADS_FILTER_LABEL]) },
                        singleLine = true,
                    )
                    Text(
                        when {
                            loadingManifest -> strings[UiText.DOWNLOADS_LIST_LOADING]
                            manifestError != null -> strings[UiText.DOWNLOADS_LIST_FAILED]
                            else -> strings.downloadsVersionCount(versions.size)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                VersionScopeRow(
                    scope = versionScope,
                    onChange = { versionScope = it },
                    hasSnapshots = manifest?.hasType(VersionType.SNAPSHOT) == true,
                    hasAncient = manifest?.hasType(*VersionType.ancients) == true,
                    enabled = !busy,
                )

                manifestError?.let { DownloadHint(strings.downloadsManifestFallback(it), error = true) }
                if (manifestNotice.isNotBlank()) DownloadHint(manifestNotice)

                // 列表空着的时候给一张带按钮的引导卡。原来这里只在「过滤词打错了」时有一句灰字，
                // 清单还在拉、拉失败、这一档没版本这三种情况一个字都没有 —— 用户盯着空白区
                // 只能以为版本列表挂了。
                val emptyGuide = if (visible.isEmpty()) {
                    EmptyGuide.forDownload(
                        hasManifest = manifest != null,
                        loading = loadingManifest,
                        failed = manifestError != null,
                        total = versions.size,
                        shown = visible.size,
                        filter = filterText,
                        strings = strings,
                    )
                } else {
                    null
                }
                if (emptyGuide != null) {
                    EmptyGuideCard(card = emptyGuide) { action ->
                        when (action) {
                            EmptyGuide.Action.CLEAR_FILTER -> filterText = ""
                            EmptyGuide.Action.RETRY -> scrollScope.launch { refreshManifest() }
                            // 另外三种（扫描 / 换目录 / 新建实例）不会从下载页出，但 when 上必须列全：
                            // 以后给 Action 加成员时，这两页会立刻编译失败，而不是静默吞掉。
                            EmptyGuide.Action.SCAN, EmptyGuide.Action.PICK_DIR, EmptyGuide.Action.CREATE, EmptyGuide.Action.DOWNLOAD,
                            EmptyGuide.Action.NONE -> Unit
                        }
                    }
                }

                if (visible.isNotEmpty() && !versionListExpanded) {
                    // 收起态：一颗按钮写当前选中，点它重新展开列表（口径照加载器的收起按钮）。
                    OutlinedButton(
                        onClick = { versionListExpanded = true },
                        modifier = Modifier.widthIn(min = 140.dp).heightIn(min = 44.dp),
                        enabled = !busy,
                    ) {
                        Text(
                            if (versionText.isBlank()) strings[UiText.DOWNLOADS_VERSION_NOT_SELECTED]
                            else strings.downloadsVersionButton(versionText.trim()),
                            maxLines = 1,
                        )
                    }
                } else if (visible.isNotEmpty()) {
                    // R6「卡片里不再放卡片」：分区已是卡片/单层，列表底只留 surfaceVariant 填充。
                    Box(
                        Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small),
                    ) {
                        // 280–320dp 能同时露出八九行，版本列表是首屏主体。
                        LazyColumn(Modifier.fillMaxWidth().heightIn(min = 280.dp, max = 320.dp).padding(Space.XS)) {
                            items(visible, key = { it.id }) { entry ->
                                val selected = entry.id == versionText.trim()
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                            else Color.Transparent,
                                            MaterialTheme.shapes.small,
                                        )
                                        .clickable(enabled = !busy) {
                                            versionText = entry.id
                                            versionListExpanded = false
                                        }
                                        .padding(horizontal = Space.MD, vertical = Space.SM),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        entry.id,
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    // 勾了测试版或远古版之后列表里就混着四种类型了，
                                    // 不标出来用户分不清 1.21.4 和 26w01a 哪个能日常玩。
                                    versionTypeLabel(entry.type, strings)?.let { label ->
                                        Text(
                                            label,
                                            Modifier.padding(end = Space.SM),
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
                        }
                    }
                }
            }
            if (uiMode == UiMode.SIMPLE) {
                // 简洁档的分区界线：完整档靠卡片底色分界，不画线（与启动页侧栏同口径）。
                Box(
                    Modifier.fillMaxWidth().height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                )
            }


            SectionBlock(uiMode) {
                // P0-9：版本列表之后是选中版本摘要 → 加载器（选中才展开该加载器选项）→ 安装。
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.MD),
                ) {
                    Text(
                        if (versionText.isBlank()) {
                            strings[UiText.DOWNLOADS_VERSION_NOT_SELECTED]
                        } else {
                            strings.downloadsVersionSelected(versionText)
                        },
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    OutlinedTextField(
                        value = versionText,
                        onValueChange = { versionText = it },
                        modifier = Modifier.weight(1.1f),
                        label = {
                            Text(
                                strings[UiText.DOWNLOADS_VERSION_LABEL],
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        singleLine = true,
                        enabled = !busy,
                    )
                }

                Text(
                    strings[UiText.DOWNLOADS_LOADER_OPTIONAL],
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    verticalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    val noneSelected = !installFabric && !installForge && !installNeoForge && !installQuilt && !installLegacyFabric
                    LoaderChoiceChip(
                        label = strings[UiText.DOWNLOADS_LOADER_VANILLA_ONLY],
                        selected = noneSelected,
                        enabled = !busy,
                    ) {
                        installFabric = false
                        installForge = false
                        installNeoForge = false
                        installQuilt = false
                        installLegacyFabric = false
                    }
                    LoaderChoiceChip("Fabric", installFabric, !busy) {
                        installFabric = true
                        installForge = false
                        installNeoForge = false
                        installQuilt = false
                        installLegacyFabric = false
                    }
                    LoaderChoiceChip("Forge", installForge, !busy) {
                        installForge = true
                        installFabric = false
                        installNeoForge = false
                        installQuilt = false
                        installLegacyFabric = false
                    }
                    LoaderChoiceChip("NeoForge", installNeoForge, !busy) {
                        installNeoForge = true
                        installFabric = false
                        installForge = false
                        installQuilt = false
                        installLegacyFabric = false
                    }
                    LoaderChoiceChip("Quilt", installQuilt, !busy) {
                        installQuilt = true
                        installFabric = false
                        installForge = false
                        installNeoForge = false
                        installLegacyFabric = false
                    }
                    LoaderChoiceChip("Legacy Fabric", installLegacyFabric, !busy) {
                        installLegacyFabric = true
                        installFabric = false
                        installForge = false
                        installNeoForge = false
                        installQuilt = false
                    }
                }

                if (installFabric) {
                    FabricRow(
                        enabled = !busy,
                        installed = installedLoaders.fabric,
                        installFabric = installFabric,
                        onInstallFabricChange = { installFabric = it },
                        gameVersion = versionText.trim(),
                        versions = loaderVersions,
                        selected = loaderVersion,
                        onSelectedChange = { loaderVersion = it },
                        loading = loadingLoaders,
                        error = loaderError,
                        stableOnly = fabricStableOnly,
                        onStableOnlyChange = { fabricStableOnly = it },
                    )
                } else if (installForge) {
                    ForgeRow(
                        enabled = !busy,
                        installed = installedLoaders.forge,
                        installForge = installForge,
                        onInstallForgeChange = { installForge = it },
                        gameVersion = versionText.trim(),
                        versions = forgeVersions,
                        selected = forgeVersion,
                        onSelectedChange = { forgeVersion = it },
                        loading = loadingForge,
                        error = forgeError,
                    )
                } else if (installNeoForge) {
                    NeoForgeRow(
                        enabled = !busy,
                        installed = installedLoaders.neoforge,
                        installNeoForge = installNeoForge,
                        onInstallNeoForgeChange = { installNeoForge = it },
                        gameVersion = versionText.trim(),
                        versions = neoforgeVersions,
                        selected = neoforgeVersion,
                        onSelectedChange = { neoforgeVersion = it },
                        loading = loadingNeoForge,
                        error = neoforgeError,
                        stableOnly = neoforgeStableOnly,
                        onStableOnlyChange = { neoforgeStableOnly = it },
                    )
                } else if (installQuilt) {
                    QuiltRow(
                        enabled = !busy,
                        installed = installedLoaders.quilt,
                        installQuilt = installQuilt,
                        onInstallQuiltChange = { installQuilt = it },
                        gameVersion = versionText.trim(),
                        versions = quiltVersions,
                        selected = quiltVersion,
                        onSelectedChange = { quiltVersion = it },
                        loading = loadingQuilt,
                        error = quiltError,
                        stableOnly = quiltStableOnly,
                        onStableOnlyChange = { quiltStableOnly = it },
                    )
                } else if (installLegacyFabric) {
                    LegacyFabricRow(
                        enabled = !busy,
                        installed = installedLoaders.legacyFabric,
                        installLegacyFabric = installLegacyFabric,
                        onInstallLegacyFabricChange = { installLegacyFabric = it },
                        gameVersion = versionText.trim(),
                        versions = legacyFabricVersions,
                        selected = legacyFabricVersion,
                        onSelectedChange = { legacyFabricVersion = it },
                        loading = loadingLegacyFabric,
                        error = legacyFabricError,
                        stableOnly = legacyFabricStableOnly,
                        onStableOnlyChange = { legacyFabricStableOnly = it },
                    )
                }
            }
                if (uiMode == UiMode.SIMPLE) {
                    // 简洁档的分区界线：完整档靠卡片底色分界，不画线（与启动页侧栏同口径）。
                    Box(
                        Modifier.fillMaxWidth().height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    )
                }
                // 分步进度：每一步一行，卡在哪一步一眼能看出来。
                // 进度条与百分比不在这里重复了 —— 顶部的摘要卡已经画了一份，两处在同一屏里
                // 显示同一个百分比只会让人怀疑哪个才是真的。
                // 没在安装时整块不画：空闲的分区卡在完整档就是一条白条（2026-12-31 走查反馈）。
                if (currentStep != InstallStep.IDLE) {
                    SectionBlock(uiMode) {
                        StepList(currentStep = currentStep, states = stepStates, strings = strings)
                    }
                }

                // 装完的那一屏只有顶部那张卡 —— 它的收尾里已经带了「去启动」。
                // 这里原来还有一张「实例已就绪」卡，与顶部那张讲同一件事，
                // 而且它排在整页最下面，窗口小的时候根本看不见（docs/62 第 3、4 条）。
            }

            // 主按钮钉底常驻（PCL 惯例，启动页「启动游戏」同款）：选完版本不用一路
            // 下滑找安装；点安装后的提示也贴在按钮旁。
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
                verticalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                Button(onClick = { startInstall() }, enabled = !busy) {
                    Text(
                        strings.downloadsInstallButton(
                            when {
                                installFabric -> "Fabric"
                                installForge -> "Forge"
                                installNeoForge -> "NeoForge"
                                installQuilt -> "Quilt"
                                installLegacyFabric -> "Legacy Fabric"
                                else -> null
                            },
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (busy) {
                    OutlinedButton(onClick = { cancelInstall() }) { Text(strings[UiText.DOWNLOADS_CANCEL]) }
                }
            }

            // 点安装但条件没满足时的提示紧贴按钮；失败原文与重试在顶部的状态卡里。
            if (message.isNotBlank() && message != failureText && phase !is InstallPhase.Finished) {
                DownloadHint(message)
            }
        }
    }
}

/**
 * 安装状态的醒目摘要，紧跟在「一键安装」那几行下面（2026-11-16 重做）。
 *
 * 为什么要做得这么重：原来这里只有一行灰色小字，用户点完安装视线还停在按钮上，
 * 一行小字根本不构成「有反应了」的证据；而带进度条、带百分比的卡片一变出来，
 * 不用读字就知道在下载。详细的分步列表仍在页面下方，这里只回答三个问题：
 * 在干什么、做到几成、还要多久。
 */
@Composable
private fun InstallStatusBanner(
    phase: InstallPhase,
    currentStep: InstallStep,
    progress: StepProgress?,
    speedBytesPerSecond: Long,
    elapsedMs: Long,
    message: String = "",
    finishedAtMillis: Long = 0L,
    onStart: (Instance) -> Unit = {},
    onRetry: (() -> Unit)? = null,
    retryNote: String = "",
    attempt: Int = 1,
) {
    val strings = LocalUiStrings.current
    if (phase is InstallPhase.Idle) return
    val finished = phase as? InstallPhase.Finished
    // 装完的那一屏分两段：先是进度条走满 100%（连同目录、Java、去启动一起给出来），
    // 停够 5 秒再把进度条收掉，卡片留成一行摘要。
    // 一直停在画面上会让人以为还在装；直接消失又等于「完成」这件事没有证据。
    //
    // 这 5 秒的起点记在进程级的 OneClickState 里，不是这个页面的 remember：
    // 切到别的页再切回来，页面重新进组合树，按页面自己计时会从头再数 5 秒。
    // 客户端反馈就是这个：“下载完成后不是留 5 秒消失吗，似乎切页面就不计时了还是显示”。
    val holdLeft = if (finished == null) 0L else holdRemainMs(finishedAtMillis)
    var settled by remember(phase) { mutableStateOf(finished != null && holdLeft <= 0L) }
    LaunchedEffect(phase) {
        if (finished == null || holdLeft <= 0L) return@LaunchedEffect
        delay(holdLeft)
        settled = true
    }

    // 下载中每半秒走一次表，好让「已经 N 秒没收到数据」这句话能自己长大。
    // 只在真的下载时跑循环：别的步骤没有「收到字节」这回事，挂个永不结束的 effect 纯属浪费。
    val downloading = phase is InstallPhase.Running && progress?.step == InstallStep.DOWNLOADING
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(downloading) {
        if (!downloading) return@LaunchedEffect
        // downloading 变回 false 时 key 变了、这个 effect 会被取消，所以这里不用自己判退出。
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(500L)
        }
    }

    val (text, isError) = when (phase) {
        is InstallPhase.Running -> {
            val detail = if (progress != null && progress.detail.isNotBlank()) {
                " · " + formatProgressDetail(progress, strings)
            } else {
                ""
            }
            val speed = if (progress?.step == InstallStep.DOWNLOADING && speedBytesPerSecond > 0L) {
                " · " + formatSpeed(speedBytesPerSecond) + "/s"
            } else {
                ""
            }
            // 现在实际在跟哪个地址说话：设置里的偏好是「优先镜像」，但镜像挂了会退到官方源。
            // 不显示这个，用户看到的就只是「速度突然掉下来」，找不到原因。
            val activeUrl = progress?.activeUrl.orEmpty()
            val source = if (downloading && activeUrl.isNotBlank()) {
                " · " + downloadSourceLabel(activeUrl, strings)
            } else {
                ""
            }
            // 断网之后进度条还会往前挪一小段（内核缓冲区里剩的那几 KB 一次性吐出来）。
            // 光看进度条会以为还在下，把「多久没收到字节」摆出来才说得清。
            val lastAt = progress?.lastByteAtMillis ?: 0L
            val idleSeconds = if (downloading && lastAt > 0L) {
                ((nowMillis - lastAt) / 1000L).coerceAtLeast(0L)
            } else {
                0L
            }
            val stall = if (idleSeconds >= STALL_WARN_SECONDS) {
                strings.downloadsStallSuffix(idleSeconds)
            } else {
                ""
            }
            strings.downloadsRunningLine(
                step = currentStep.labelOf(strings),
                detail = detail,
                speed = speed,
                source = source,
                stall = stall,
                elapsed = formatDuration(elapsedMs, strings),
            ) to false
        }
        is InstallPhase.Failed ->
            strings.downloadsFailedLine(phase.step.labelOf(strings), describeFailure(phase.message, phase.hint)) to true
        is InstallPhase.Finished -> {
            // 摘要那句话（describeOutcome）本来就写在状态里，装完直接拿它当正文，
            // 不再在页面下方另起一行灰字讲同一件事。
            (message.ifBlank { strings.downloadsFinishedLine(phase.outcome.instance.name) }) to false
        }
        InstallPhase.Idle -> return
    }
    // 总量未知（例如跑 Forge 安装器：只知道已经多少行、不知道还要几行）时
    // fraction 为 null，下面画一条来回跑的不确定进度条，总比一片静止强。
    val fraction = if (phase is InstallPhase.Running) {
        if (progress != null && progress.total > 0L && progress.totalReliable) progress.fraction else null
    } else {
        null
    }
    val doneBar = finished != null && !settled
    // 简洁档不留动效时 MotionResize 返回空 Modifier，不挂 animateContentSize：
    // 它按尺寸逐帧跑，卡片高度每变一次都要重组一整段。
    val cardResize = MotionResize()
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isError) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.primaryContainer
            },
        ),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(cardResize)
                .padding(horizontal = Space.MD, vertical = Space.MD),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            val percent = when {
                fraction != null -> (fraction * 100f).toInt().toString() + "%"
                doneBar -> "100%"
                else -> null
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                Text(
                    when {
                        isError -> strings[UiText.DOWNLOADS_STATUS_STUCK]
                        finished != null -> strings[UiText.DOWNLOADS_STATUS_DONE]
                        else -> strings[UiText.DOWNLOADS_STATUS_RUNNING]
                    },
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isError) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                )
                if (percent != null) {
                    Text(
                        percent,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                // 收成一行之后仍然要有一个入口 —— 装完这一屏的意义就是「去启动」。
                if (finished != null && settled) {
                    Button(onClick = { onStart(finished.outcome.instance) }) {
                        Text(strings[UiText.DOWNLOADS_GO_LAUNCH])
                    }
                }
            }
            when {
                // 装完先走满 100%，停 5 秒再收掉：停一下是让「满了」这件事被看见。
                doneBar -> ProgressBar(1f)
                fraction != null -> ProgressBar(fraction)
                !isError && finished == null -> IndeterminateBar(elapsedMs)
                else -> Unit
            }
            // 2026-12-26 回执 BF-05：进度/速度/源这些字每半秒都在变长变短，折行一换就像在左右晃。
            // 限死一行、放不下用省略号，文字不再重排。
            Text(
                text,
                Modifier.fillMaxWidth(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
            )
            // 重试瞬间又以同一句话失败时，单靠文案看不出「又试了」；次数一出来就能看见。
            if (phase is InstallPhase.Failed && attempt > 1) {
                Text(
                    strings.downloadsRetryAttempt(attempt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            // 失败了：完整原因与「重试这一步」都在顶部这张卡里，不用滚到版本列表下面找。
            if (phase is InstallPhase.Failed && onRetry != null) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.MD),
                ) {
                    Button(onClick = { onRetry() }) { Text(strings[UiText.DOWNLOADS_RETRY_STEP]) }
                    if (retryNote.isNotBlank()) {
                        Text(
                            retryNote,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
            // 装完的那 5 秒里把「装到哪、用哪个 Java」一并给出来；
            // 收起后这些还在实例详情里，不必一直占着这一屏。
            if (finished != null && !settled) {
                Text(
                    strings.downloadsGameDirLine(
                        File(finished.outcome.instance.directory).parentFile?.parentFile?.path.orEmpty(),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    strings.downloadsJavaLine(finished.outcome.java.path),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Button(onClick = { onStart(finished.outcome.instance) }) {
                    Text(strings[UiText.DOWNLOADS_GO_LAUNCH])
                }
            }
        }
    }
}
/**
 * 「步骤名 —— 状态」的一行；失败时把原因原样显示出来。
 *
 * 只列真跑过的步骤 + 当前步骤：只装原版时不该冒出「安装 Fabric 加载器」这一格，
 * 本机已有 Java 时也不该冒出一格永远是「·」的「下载 Java 运行时」。
 */
@Composable
private fun StepList(
    currentStep: InstallStep,
    states: Map<InstallStep, StepState>,
    strings: UiStrings = UiStringsZhCn,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
        VISIBLE_STEPS.filter { states.containsKey(it) || it == currentStep }.forEach { step ->
            val state = states[step] ?: StepState.Pending
            val (mark, color) = when (state) {
                is StepState.Pending -> "·" to MaterialTheme.colorScheme.onSurfaceVariant
                is StepState.Running -> "…" to MaterialTheme.colorScheme.primary
                is StepState.Succeeded -> "✓" to MaterialTheme.colorScheme.primary
                is StepState.Failed -> "✗" to MaterialTheme.colorScheme.error
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                Text(
                    mark + " " + step.labelOf(strings),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (step == currentStep) FontWeight.SemiBold else FontWeight.Normal,
                    color = color,
                )
                if (state is StepState.Failed) {
                    Text(
                        state.message,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

/**
 * 「现在走哪个源」的一行字，只报类别：「镜像」或「官方源」。
 *
 * 2026-12-26 回执 BF-06：用户只要知道是官方还是镜像，不需要主机名 —— 完整主机名
 * 把状态摘要撑长、每一跳还变宽变窄。
 */
internal fun downloadSourceLabel(url: String, strings: UiStrings = UiStringsZhCn): String =
    strings[
        if (DownloadSources.isMirror(url)) UiText.DOWNLOADS_SOURCE_MIRROR else UiText.DOWNLOADS_SOURCE_OFFICIAL
    ]

private fun formatProgressDetail(step: StepProgress, strings: UiStrings = UiStringsZhCn): String = when (step.step) {
    InstallStep.DOWNLOADING -> if (step.totalReliable) {
        step.detail + " · " + formatBytes(step.done) + " / " + formatBytes(step.total)
    } else {
        // 有文件体积未知：不报总量，免得用户算出一个到不了的百分比
        strings.downloadsProgressDone(step.detail, formatBytes(step.done))
    }
    InstallStep.JAVA_INSTALL ->
        strings.downloadsJavaRuntimeProgress((step.fraction * 100f).toInt().toString() + "%")
    else -> step.detail
}

/**
 * 总量未知时的「不确定进度条」：一段高光在底槽里匀速来回跑。
 *
 * 用途是跑 Forge / NeoForge 安装器那种阶段——它是外部 java 子进程，只吐日志不报
 * 总进度，只能证明「还在动」。没有这条，界面几十分钟一动不动，用户以为卡死了。
 *
 * 简洁档（docs/76 拍板 2）：高光不建无限动画、停在原地，分不清「卡住」与「在下」，
 * 改在条下放一行每秒换一次的秒数文字。秒数跟页面可见性走：本页撤出组合树时
 * effect 自动取消，不在后台每秒重组。
 */
@Composable
private fun IndeterminateBar(elapsedMs: Long) {
    val strings = LocalUiStrings.current
    var seconds by remember { mutableStateOf(elapsedMs / 1000L) }
    if (LocalReduceMotion.current) {
        // 安装器回调一次就把基准校回真实已用时间，两次回调之间本地每秒 +1。
        LaunchedEffect(elapsedMs) {
            seconds = elapsedMs / 1000L
            while (true) {
                delay(1000L)
                seconds++
            }
        }
    }
    val secondsText = indeterminateText(seconds) { strings.downloadsIndeterminateSeconds(it) }
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(8.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small),
    ) {
        if (secondsText == null) {
            // 高光宽 35%，起点在 [0, 65%] 之间来回 —— 用实测宽度算，别写死 dp。
            val highlight = maxWidth * 0.35f
            val travel = maxWidth - highlight
            Box(
                Modifier
                    .width(highlight)
                    .fillMaxHeight()
                    .offset(x = travel * motionIndeterminate(label = "indeterminate"))
                    .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small),
            )
        }
    }
    if (secondsText != null) {
        Text(
            secondsText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun ProgressBar(fraction: Float) {
    val value = fraction.coerceIn(0f, 1f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(8.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small),
    ) {
        if (value > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(value)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small),
            )
        }
    }
}

@Composable
private fun DownloadHint(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
