package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.platform.LocalContext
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
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.platform.fs.toFsPath

/**
 * 百宝箱（设置 → 百宝箱）。
 *
 * 桌面端在「更多 → 百宝箱」。手机侧栏只有七项、二级项长在设置下面，所以落到这里 ——
 * 位置不同，做的是同一件事：清日志垃圾、看谁占着盘。
 *
 * 与桌面那份的区别只有数据来源：桌面通过 LauncherBackend 拿实例，手机直接在
 * 游戏目录里扫 `instances.json` + versions/。核心逻辑都是 core 里的同一份
 * [JunkCleaner] 与 [SpaceAnalyzer]，所以两边「可删的东西」「统计的口径」完全一致。
 */
@Composable
internal fun ToolboxPage() {
    val strings = LocalUiStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var granted by rememberFileAccessState(context)

    var gameRoot by remember { mutableStateOf(AndroidServices.gameRoot().text) }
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

    val selected = instances.firstOrNull { instanceKey(it) == selectedKey }

    // 手机上的启动器数据目录是应用私有目录（java 运行时、下载缓存都在里面），
    // 它跟游戏目录不是一个地方，占几百 MB 也不奇怪，所以单独列一行。
    val dataDir = remember { context.filesDir.toFsPath() }

    suspend fun loadInstances(root: FsPath) {
        val registered = withContext(Dispatchers.IO) {
            loadRegisteredInstances { AndroidServices.instances(root).list() }
        }
        val scan = withContext(Dispatchers.IO) { a1SuspendAttemptOrNull { InstanceScanner.scan(root, strings) } }
        // 登记的实例可能早就在资源管理器里被删了，只摘展示、不写盘（理由见 pruneMissing）。
        val live = pruneMissing(registered, scan?.versionNames, scan?.root)
        val merged = mergeInstances(live.kept, scan?.instances.orEmpty(), scan?.libraryVersions.orEmpty())
        instances = merged
        if (merged.none { instanceKey(it) == selectedKey }) {
            selectedKey = merged.maxByOrNull { it.lastPlayedAt }?.let { instanceKey(it) }
                ?: merged.firstOrNull()?.let { instanceKey(it) }
                ?: ""
        }
    }

    fun rescanJunk(instance: Instance) {
        if (scanningJunk) return
        scanningJunk = true
        scope.launch {
            junk = withContext(Dispatchers.IO) { runCancellableCatching { JunkCleaner.scan(instance, strings) }.getOrNull() }
            scanningJunk = false
        }
    }

    fun reanalyze() {
        if (analyzing) return
        analyzing = true
        val root = parsePath(gameRoot)
        scope.launch {
            space = withContext(Dispatchers.IO) {
                runCancellableCatching { SpaceAnalyzer.analyze(root, dataDir = dataDir, strings = strings) }.getOrNull()
            }
            analyzing = false
        }
    }

    LaunchedEffect(gameRoot, granted) {
        if (!granted) return@LaunchedEffect
        val root = parsePath(gameRoot)
        loadInstances(root)
        // 首屏就把空间分析跑起来：这一页是「看一眼」的性质，不该还要按一次按钮。
        analyzing = true
        space = withContext(Dispatchers.IO) {
            runCancellableCatching { SpaceAnalyzer.analyze(root, dataDir = dataDir, strings = strings) }.getOrNull()
        }
        analyzing = false
    }

    // 换实例就重扫：上一个实例的数字留在屏幕上，会让人以为新选的那个也这么多。
    LaunchedEffect(selectedKey, granted) {
        val instance = selected
        junk = null
        if (instance != null && granted) {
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
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Text(strings[UiText.TOOLBOX_TITLE], style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(
            strings[UiText.TOOLBOX_INTRO],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!granted) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                    Text(strings.androidInstanceNoFileAccessTitle, fontWeight = FontWeight.SemiBold)
                    Text(
                        strings.androidInstanceNoFileAccessBody,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = { openAllFilesSettings(context) }) { Text(strings.androidInstanceGrantAction) }
                }
            }
            return@Column
        }

        if (notice.isNotBlank()) {
            Text(notice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        ToolboxCard(
            title = strings[UiText.TOOLBOX_JUNK_TITLE],
            hint = strings[UiText.TOOLBOX_JUNK_HINT],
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
                when {
                    report == null -> Text(
                        if (scanningJunk) strings[UiText.TOOLBOX_JUNK_SCANNING]
                        else strings[UiText.TOOLBOX_JUNK_NOT_SCANNED],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else -> {
                        report.targets.forEach { target -> JunkLine(target) }
                        Text(
                            if (report.isEmpty) strings[UiText.TOOLBOX_JUNK_EMPTY]
                            else strings.junkSummary(report.totalFiles, formatBytes(report.totalBytes), report.truncated),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                            OutlinedButton(
                                onClick = { selected?.let { rescanJunk(it) } },
                                enabled = !scanningJunk && !cleaning,
                                modifier = Modifier.weight(1f),
                            ) { Text(if (scanningJunk) strings[UiText.TOOLBOX_JUNK_SCANNING_SHORT] else strings[UiText.TOOLBOX_JUNK_RESCAN]) }
                            Button(
                                onClick = { confirmClean = true },
                                enabled = !report.isEmpty && !scanningJunk && !cleaning,
                                modifier = Modifier.weight(1f),
                            ) { Text(if (cleaning) strings[UiText.TOOLBOX_JUNK_CLEANING] else strings[UiText.TOOLBOX_JUNK_CLEAN]) }
                        }
                        Text(
                            strings[UiText.TOOLBOX_JUNK_KEEP_NOTE],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        ToolboxCard(
            title = strings[UiText.TOOLBOX_SPACE_TITLE],
            hint = strings[UiText.TOOLBOX_SPACE_HINT],
        ) {
            Text(
                strings.rootPath(gameRoot),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val report = space
            when {
                report == null -> Text(
                    if (analyzing) strings[UiText.TOOLBOX_SPACE_ANALYZING]
                    else strings[UiText.TOOLBOX_SPACE_NOT_ANALYZED],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                report.isEmpty -> Text(
                    strings[UiText.TOOLBOX_SPACE_EMPTY],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> {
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
                        horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    ) {
                        Text(
                            strings.spaceSummary(formatBytes(report.totalBytes), report.truncated),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedButton(onClick = { reanalyze() }, enabled = !analyzing) {
                            Text(if (analyzing) strings[UiText.TOOLBOX_SPACE_ANALYZING_SHORT] else strings[UiText.TOOLBOX_SPACE_REANALYZE])
                        }
                    }
                    Text(
                        strings.androidToolboxSpaceFootnote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    val report = junk
    if (confirmClean && report != null) {
        AlertDialog(
            onDismissRequest = { confirmClean = false },
            title = { Text(strings[UiText.TOOLBOX_CONFIRM_TITLE]) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                    Text(
                        strings.confirmBody(report.totalFiles, formatBytes(report.totalBytes)),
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
                    onClick = { confirmClean = false; doClean(report) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(strings[UiText.TOOLBOX_CONFIRM_DELETE]) }
            },
            dismissButton = { TextButton(onClick = { confirmClean = false }) { Text(strings[UiText.TOOLBOX_CONFIRM_CANCEL]) } },
        )
    }
}

/** 清理结果的一句话。与桌面端的 describeClean 同一套分支，安卓这边单独一份因为模块不共享。 */
internal fun describeClean(outcome: JunkCleanOutcome, strings: UiStrings = UiStringsZhCn): String =
    strings.cleanResult(outcome.deletedFiles, formatBytes(outcome.freedBytes), outcome.failedFiles)

@Composable
private fun ToolboxCard(title: String, hint: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

/** 选版本：点一下铺开一列，而不是弹菜单 —— 手机上没有悬停，弹层收不收得回去全靠猜。 */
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
        OutlinedButton(onClick = onToggleExpanded, modifier = Modifier.fillMaxWidth()) {
            Text(
                selected?.let { it.gameVersion + "  ·  " + it.name.ifBlank { it.id } }
                    ?: strings[UiText.TOOLBOX_PICKER_PLACEHOLDER],
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (expanded) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                    instances.forEach { instance ->
                        val isSelected = selected != null && instanceKey(instance) == instanceKey(selected)
                        Row(
                            Modifier.fillMaxWidth()
                                .touchTargetClickable { onPick(instance) }
                                .padding(horizontal = Space.MD, vertical = Space.MD),
                            horizontalArrangement = Arrangement.spacedBy(Space.SM),
                        ) {
                            Text(
                                if (isSelected) "●" else "○",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                instance.gameVersion,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                instance.name.ifBlank { instance.id },
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                if (InstanceLayouts.effectiveIsolated(instance)) strings[UiText.TOOLBOX_LAYOUT_ISOLATED]
                                else strings[UiText.TOOLBOX_LAYOUT_SHARED],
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

@Composable
private fun JunkLine(target: JunkTarget) {
    val strings = LocalUiStrings.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
        Text(
            target.label,
            Modifier.widthIn(min = 76.dp),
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

/** 一行：名字 + 一条按最大项归一的长条 + 数字。归一理由见桌面端同一组件。 */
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
