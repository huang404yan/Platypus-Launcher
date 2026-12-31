package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.instance.InstanceScanner
import io.github.huang404yan.platypus.core.engine.instance.JunkCleaner
import io.github.huang404yan.platypus.core.engine.instance.JunkCleanOutcome
import io.github.huang404yan.platypus.core.engine.instance.JunkReport
import io.github.huang404yan.platypus.core.engine.instance.JunkTarget
import io.github.huang404yan.platypus.core.engine.instance.SpaceAnalyzer
import io.github.huang404yan.platypus.core.engine.instance.SpaceItem
import io.github.huang404yan.platypus.core.engine.instance.SpaceReport
import io.github.huang404yan.platypus.core.engine.instance.formatBytes
import io.github.huang404yan.platypus.core.engine.instance.instanceKey
import io.github.huang404yan.platypus.core.engine.instance.loadRegisteredInstances
import io.github.huang404yan.platypus.core.engine.instance.mergeInstances
import io.github.huang404yan.platypus.core.engine.instance.pruneMissing
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 百宝箱（顶栏「更多 → 百宝箱」）。
 *
 * 里面两件事，共同点是「平时想不起来、想起来时又找不到地方做」：
 * 一是**清理游戏垃圾**（logs / crash-reports / .mixin.out），二是**空间分析**（谁占了我的盘）。
 *
 * 形态照 PCL 的 PageOtherTest，但那页把「内存优化」也放一起 —— 那件事我们做不了，
 * 也不该做：Java 堆是启动参数说了算，替用户「优化内存」在桌面端只有负收益。
 * 所以这里只有两件真正需要动手的事。
 *
 * 两件事**后果差得远**，所以分开放：空间分析一个字节都不删，只在卡片里给数字；
 * 删除只发生在「清理游戏垃圾」那颗按钮后面，而且要过一道确认对话框。
 *
 * 文案全部走 [UiText]，句子里带数字的走 [UiStrings] 的方法 —— 量词与语序是翻译的事，
 * 这一页只负责把数字算好递进去。
 */
@Composable
fun ToolboxPage(
    backend: LauncherBackend? = null,
    initialGameRoot: String? = null,
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层加分隔线。默认完整档：未传即保持旧渲染。 */
    uiMode: UiMode = UiMode.FULL,
) {
    val strings = LocalUiStrings.current
    var gameRoot by remember { mutableStateOf(initialGameRoot ?: defaultGameRoot()) }
    var instances by remember { mutableStateOf<List<Instance>>(emptyList()) }
    var selectedKey by remember { mutableStateOf("") }
    var junk by remember { mutableStateOf<JunkReport?>(null) }
    var space by remember { mutableStateOf<SpaceReport?>(null) }
    var scanningJunk by remember { mutableStateOf(false) }
    var analyzing by remember { mutableStateOf(false) }
    var cleaning by remember { mutableStateOf(false) }
    var confirmClean by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val selected = instances.firstOrNull { instanceKey(it) == selectedKey }

    /** 读实例清单：已登记的 + 磁盘上扫描到的。和启动页用的是同一个合并口径。 */
    suspend fun loadInstances(root: FsPath) {
        val registered = withContext(Dispatchers.IO) {
            loadRegisteredInstances { backend?.instances?.list().orEmpty() }
        }
        val scan = withContext(Dispatchers.IO) { a2SuspendAttemptOrNull { InstanceScanner.scan(root, strings) } }
        // 登记的实例可能早就在资源管理器里被删了，只摘展示、不写盘（理由见 pruneMissing）。
        val live = pruneMissing(registered, scan?.versionNames, scan?.root)
        val merged = mergeInstances(
            live.kept,
            scan?.instances.orEmpty(),
            scan?.libraryVersions.orEmpty(),
        )
        instances = merged
        // 默认选最近玩过的那个：会来清垃圾的人，八成刚被某个整合包撑爆了盘。
        if (merged.none { instanceKey(it) == selectedKey }) {
            selectedKey = merged.maxByOrNull { it.lastPlayedAt }?.let { instanceKey(it) }
                ?: merged.firstOrNull()?.let { instanceKey(it) }
                ?: ""
        }
    }

    /** 重新扫一遍垃圾。只读。 */
    fun rescanJunk(instance: Instance) {
        if (scanningJunk) return
        scanningJunk = true
        scope.launch {
            junk = withContext(Dispatchers.IO) { runCancellableCatching { JunkCleaner.scan(instance, strings) }.getOrNull() }
            scanningJunk = false
        }
    }

    /** 重新做一次空间分析。只读。 */
    fun reanalyze() {
        if (analyzing) return
        analyzing = true
        val root = parsePath(gameRoot)
        // 便携模式下启动器数据在启动器目录里，不在游戏目录下；两者不重合时单独列一行，
        // 否则「存档备份吃掉几个 GB」这件事永远不出现在这一页上。
        val data = backend?.portableDataDir
        scope.launch {
            space = withContext(Dispatchers.IO) {
                runCancellableCatching { SpaceAnalyzer.analyze(root, dataDir = data, strings = strings) }.getOrNull()
            }
            analyzing = false
        }
    }

    LaunchedEffect(gameRoot) {
        val root = parsePath(gameRoot)
        loadInstances(root)
        // 首屏就把空间分析跑起来：这一页的信息是「看一眼」的性质，不该还要按一次。
        analyzing = true
        space = withContext(Dispatchers.IO) {
            runCancellableCatching { SpaceAnalyzer.analyze(root, dataDir = backend?.portableDataDir, strings = strings) }.getOrNull()
        }
        analyzing = false
    }

    // 换实例就重扫垃圾：上一个实例的结果留在屏幕上会让人以为新选的那个也有这么多。
    LaunchedEffect(selectedKey) {
        val instance = selected
        junk = null
        if (instance != null) {
            scanningJunk = true
            junk = withContext(Dispatchers.IO) { runCancellableCatching { JunkCleaner.scan(instance, strings) }.getOrNull() }
            scanningJunk = false
        }
    }

    fun doClean(report: JunkReport) {
        if (cleaning) return
        cleaning = true
        scope.launch {
            val done = withContext(Dispatchers.IO) { JunkCleaner.clean(report, strings) }
            cleaning = false
            when (done) {
                is Outcome.Ok -> {
                    notice = describeClean(done.value, strings)
                    // 清完立刻重扫，让卡片上的数字变成真的：不重扫的话那行「N 个文件」还挂着，
                    // 用户会怀疑刚才那一下到底删没删。
                    val instance = selected
                    if (instance != null) {
                        junk = withContext(Dispatchers.IO) { runCancellableCatching { JunkCleaner.scan(instance, strings) }.getOrNull() }
                    }
                    reanalyze()
                }
                is Outcome.Failed -> {
                    val hint = done.reason.hint
                    notice = if (hint.isNullOrBlank()) done.reason.message else done.reason.message + hint
                }
                Outcome.Cancelled -> notice = strings[UiText.TOOLBOX_JUNK_CANCELLED]
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Text(
            strings[UiText.TOOLBOX_TITLE],
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            strings[UiText.TOOLBOX_INTRO],
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        NoticeFade(notice) { shown ->
            Text(
                shown,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // ① 清理游戏垃圾
        ToolboxCard(
            title = strings[UiText.TOOLBOX_JUNK_TITLE],
            hint = strings[UiText.TOOLBOX_JUNK_HINT],
            uiMode = uiMode,
        ) {
            if (instances.isEmpty()) {
                Text(
                    strings[UiText.TOOLBOX_JUNK_NO_INSTANCE],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                InstancePicker(
                    instances = instances,
                    selected = selected,
                    expanded = expanded,
                    onToggleExpanded = { expanded = !expanded },
                    onPick = { expanded = false; selectedKey = instanceKey(it) },
                )

                val report = junk
                if (report == null) {
                    Text(
                        strings[if (scanningJunk) UiText.TOOLBOX_JUNK_SCANNING else UiText.TOOLBOX_JUNK_NOT_SCANNED],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Spacer(Modifier.height(Space.XS))
                    report.targets.forEach { target -> JunkLine(target) }
                    Spacer(Modifier.height(Space.XS))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.MD),
                    ) {
                        Text(
                            if (report.isEmpty) strings[UiText.TOOLBOX_JUNK_EMPTY]
                            else strings.junkSummary(
                                report.totalFiles,
                                formatBytes(report.totalBytes),
                                report.truncated,
                            ),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedButton(onClick = { rescanJunk(selected!!) }, enabled = !scanningJunk && !cleaning) {
                            Text(
                                strings[
                                    if (scanningJunk) UiText.TOOLBOX_JUNK_SCANNING_SHORT
                                    else UiText.TOOLBOX_JUNK_RESCAN,
                                ],
                            )
                        }
                        Button(
                            onClick = { confirmClean = true },
                            enabled = !report.isEmpty && !scanningJunk && !cleaning,
                        ) { Text(strings[if (cleaning) UiText.TOOLBOX_JUNK_CLEANING else UiText.TOOLBOX_JUNK_CLEAN]) }
                    }
                    Text(
                        strings[UiText.TOOLBOX_JUNK_KEEP_NOTE],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // ② 空间分析
        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        ToolboxCard(
            title = strings[UiText.TOOLBOX_SPACE_TITLE],
            hint = strings[UiText.TOOLBOX_SPACE_HINT],
            uiMode = uiMode,
        ) {
            Text(
                strings.rootPath(gameRoot),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val report = space
            if (report == null) {
                Text(
                    strings[if (analyzing) UiText.TOOLBOX_SPACE_ANALYZING else UiText.TOOLBOX_SPACE_NOT_ANALYZED],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (report.isEmpty) {
                Text(
                    strings[UiText.TOOLBOX_SPACE_EMPTY],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val max = report.items.maxOf { it.bytes }.coerceAtLeast(1L)
                report.items.forEach { item -> SpaceLine(item, max) }
                if (report.hiddenCount > 0) {
                    Text(
                        strings.spaceHidden(report.hiddenCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.MD),
                ) {
                    Text(
                        strings.spaceSummary(formatBytes(report.totalBytes), report.truncated),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedButton(onClick = { reanalyze() }, enabled = !analyzing) {
                        Text(
                            strings[
                                if (analyzing) UiText.TOOLBOX_SPACE_ANALYZING_SHORT
                                else UiText.TOOLBOX_SPACE_REANALYZE,
                            ],
                        )
                    }
                }
                Text(
                    strings[UiText.TOOLBOX_SPACE_FOOTNOTE],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(Space.SM))
    }

    if (confirmClean) {
        val report = junk
        AlertDialog(
            onDismissRequest = { confirmClean = false },
            title = { Text(strings[UiText.TOOLBOX_CONFIRM_TITLE]) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                    Text(
                        strings.confirmBody(
                            report?.totalFiles ?: 0,
                            formatBytes(report?.totalBytes ?: 0L),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        strings[UiText.TOOLBOX_CONFIRM_BODY],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { confirmClean = false; report?.let { doClean(it) } },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(strings[UiText.TOOLBOX_CONFIRM_DELETE]) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClean = false }) { Text(strings[UiText.TOOLBOX_CONFIRM_CANCEL]) }
            },
        )
    }
}

/**
 * 清理结果的一句话，区分「全清了」「删了一些」「一个没删成」三种。
 *
 * 默认参数是中文，好处是调用点与单测都不必每次都传；真正跑起来时由页面把当前语言递进来。
 * 句子本身在 [UiStrings.cleanResult] 里 —— 英文的「1 file / 2 files」得在那里变。
 */
internal fun describeClean(outcome: JunkCleanOutcome, strings: UiStrings = UiStringsZhCn): String =
    strings.cleanResult(outcome.deletedFiles, formatBytes(outcome.freedBytes), outcome.failedFiles)

@Composable
private fun ToolboxCard(title: String, hint: String, uiMode: UiMode = UiMode.FULL, content: @Composable () -> Unit) {
    if (uiMode == UiMode.SIMPLE) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    } else {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.fillMaxWidth().padding(Space.LG), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                content()
            }
        }
    }
}

/** 简洁档的分区界线：完整档靠卡片底色分界，不画线（与 SettingsPage 同款，跨文件不可见只好各复制一份）。 */
@Composable
private fun SimpleSectionDivider() {
    Box(
        Modifier.fillMaxWidth().height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    )
}

/**
 * 选实例的下拉。
 *
 * 用「点开铺一张卡」而不是 ExposedDropdownMenu，理由与下载页的 [LoaderPickerRow] 相同：
 * Compose MP 桌面端的弹层菜单在桌面点击上不稳，而这一页一共就几行，铺开也不占地方。
 */
@Composable
private fun InstancePicker(
    instances: List<Instance>,
    selected: Instance?,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onPick: (Instance) -> Unit,
) {
    val strings = LocalUiStrings.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
        ) {
            Text(strings[UiText.TOOLBOX_PICKER_LABEL], style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(
                onClick = onToggleExpanded,
                modifier = Modifier.weight(1f, fill = false).widthIn(min = 220.dp).heightIn(min = 44.dp),
            ) {
                Text(
                    selected?.let { it.gameVersion + "  ·  " + it.name.ifBlank { it.id } }
                        ?: strings[UiText.TOOLBOX_PICKER_PLACEHOLDER],
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (expanded) {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                    instances.forEach { instance ->
                        val isSelected = selected != null && instanceKey(instance) == instanceKey(selected)
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { onPick(instance) }
                                .padding(horizontal = Space.MD, vertical = Space.MD),
                            horizontalArrangement = Arrangement.spacedBy(Space.SM),
                        ) {
                            Text(
                                if (isSelected) "●" else "○",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(instance.gameVersion, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                instance.name.ifBlank { instance.id },
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                strings[
                                    if (InstanceLayouts.effectiveIsolated(instance)) UiText.TOOLBOX_LAYOUT_ISOLATED
                                    else UiText.TOOLBOX_LAYOUT_SHARED,
                                ],
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 一类垃圾一行：名字、在不在、多少。 */
@Composable
private fun JunkLine(target: JunkTarget) {
    val strings = LocalUiStrings.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
        Text(
            target.label,
            Modifier.widthIn(min = 84.dp),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            if (!target.exists) strings[UiText.TOOLBOX_JUNK_TARGET_MISSING]
            else if (target.files == 0) strings[UiText.TOOLBOX_JUNK_TARGET_EMPTY]
            else strings.junkLine(target.files, formatBytes(target.bytes), target.truncated),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 空间分析一行：名字 + 一条按比例的长条 + 数字。
 *
 * 长条宽度按「最大的那一项」归一，而不是按合计：按合计算的话，
 * 一个占 3% 的目录只剩几个像素，比不画还难读。相对的「谁大谁小」才是这一页要说的。
 */
@Composable
private fun SpaceLine(item: SpaceItem, maxBytes: Long) {
    val ratio = (item.bytes.toDouble() / maxBytes.toDouble()).coerceIn(0.0, 1.0)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(item.label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            Text(
                formatBytes(item.bytes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            Modifier.fillMaxWidth().height(6.dp).background(
                MaterialTheme.colorScheme.surface,
                RoundedCornerShape(4.dp),
            ),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(ratio.toFloat().coerceIn(0.005f, 1f))
                    .height(6.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), RoundedCornerShape(4.dp)),
            )
        }
    }
}
