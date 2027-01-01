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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.RadioButton
import androidx.compose.ui.semantics.Role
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
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.modpack.ModpackExport
import io.github.huang404yan.platypus.core.engine.modpack.ModpackExportCategory
import io.github.huang404yan.platypus.core.engine.modpack.ModpackExportException
import io.github.huang404yan.platypus.core.engine.modpack.ModpackExportFormat
import io.github.huang404yan.platypus.core.engine.modpack.ModpackExportOptions
import io.github.huang404yan.platypus.core.engine.modpack.ModpackExportProgress
import io.github.huang404yan.platypus.core.engine.modpack.ModpackExportResult
import io.github.huang404yan.platypus.core.engine.mods.CurseForgeLookup
import io.github.huang404yan.platypus.core.engine.mods.ModrinthHostedLookup
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * 把一个实例导出成整合包。
 *
 * 为什么导出是「选目录 + 填名字」而不是「一键全打」：
 * 打包发出去的东西会进别人电脑，存档、日志、账号相关的东西一旦打进去就收不回来。
 * 所以默认只勾模组、配置、资源包、光影四项，存档必须自己勾；
 * 而且导出前会给一份清单让人看一眼，而不是点完就生成文件。
 */
@Composable
internal fun ExportPanel(
    instance: Instance,
    backend: LauncherBackend? = null,
    onBack: () -> Unit,
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层加分隔线。默认完整档，未传即保持旧渲染。 */
    uiMode: UiMode = UiMode.FULL,
) {
    val strings = LocalUiStrings.current
    val scope = rememberCoroutineScope()
    val gameDir = remember(instance.directory) {
        parsePath(instance.directory)
    }

    var format by remember(instance.directory) { mutableStateOf(ModpackExportFormat.MCBBS) }
    var categories by remember(instance.directory) {
        mutableStateOf<Set<ModpackExportCategory>>(ModpackExportOptions.DEFAULT_CATEGORIES)
    }
    var name by remember(instance.directory) { mutableStateOf(instance.name) }
    var versionText by remember(instance.directory) { mutableStateOf("1.0.0") }
    var author by remember(instance.directory) { mutableStateOf("") }
    var description by remember(instance.directory) { mutableStateOf("") }

    var scanning by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<ExportPreview?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<ModpackExportProgress?>(null) }
    var result by remember { mutableStateOf<ModpackExportResult?>(null) }
    var failure by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    var confirmOverwrite by remember { mutableStateOf(false) }
    // 待确认覆盖的目标：写进 remember 而不是文件级变量，否则关掉面板再进来还带着上一次的选择。
    var pendingTarget by remember { mutableStateOf<FsPath?>(null) }

    val options = ModpackExportOptions(
        name = name.trim(),
        version = versionText.trim().ifBlank { "1.0.0" },
        author = author.trim(),
        description = description.trim(),
        format = format,
        categories = categories,
    )

    // 勾选项一变就重新数一遍文件：用户要知道自己正在打包多少东西
    LaunchedEffect(gameDir, categories) {
        scanning = true
        preview = withContext(Dispatchers.IO) {
            runCancellableCatching { ExportPreview.of(ModpackExport.collect(gameDir, options)) }.getOrNull()
        }
        scanning = false
    }

    fun startExport(target: FsPath) {
        if (exporting) return
        exporting = true
        failure = ""
        result = null
        job = scope.launch {
            try {
                val exported = withContext(Dispatchers.IO) {
                    ModpackExport.export(
                        instance = instance,
                        target = target,
                        options = options,
                        // 只有 Modrinth 格式才值得联网核对：MCBBS 包本来就要求文件随包走。
                        hostedLookup = if (format == ModpackExportFormat.MRPACK) {
                            ModrinthHostedLookup.asHostedLookup(strings)
                        } else {
                            null
                        },
                        // CurseForge 那条要 API Key，从设置里读；没填就传 null（files 列表留空，
                        // 文件照样全打进包里 —— 这是正常结果，不是失败）。
                        curseLookup = if (format == ModpackExportFormat.CURSE) {
                            val key = runCancellableCatching { backend?.settings?.load() }.getOrNull()?.curseForgeApiKey.orEmpty()
                            if (key.isBlank()) null else CurseForgeLookup.asCurseLookup(key, strings)
                        } else {
                            null
                        },
                        strings = strings,
                    ) { p -> progress = p }
                }
                result = exported
            } catch (e: CancellationException) {
                throw e
            } catch (e: ModpackExportException) {
                failure = e.message.orEmpty()
            } catch (e: Exception) {
                failure = strings.exportFailed(e.message ?: e.javaClass.simpleName)
            } finally {
                exporting = false
                progress = null
                job = null
            }
        }
    }

    fun pickTarget() {
        val safeName = sanitizeFileName(name.trim().ifBlank { instance.name })
        val suggested = safeName + "-" + versionText.trim().ifBlank { "1.0.0" } + "." + format.extension
        val chosen = pickSaveFile(
            pickers = backend?.filePickers,
            title = strings[UiText.EXPORT_PICK_TITLE],
            suggestedName = suggested,
            extension = format.extension,
            startDir = desktopStartDir(),
            strings = strings,
        ) { failure = it } ?: return
        // 用户可以在对话框里把后缀改掉，所以这里按他的选择补齐：改写文件名比替他
        // 静默改成另一个名字更容易让他看懂发生了什么。
        val suffix = "." + format.extension
        val target = if (chosen.text.endsWith(suffix, ignoreCase = true)) chosen else parsePath(chosen.text + suffix)
        // 已经在盘上的话先问一句，别直接把人家上次导出的包盖掉。
        val exists = runCatching { File(target.text).isFile }.getOrDefault(false)
        if (exists) {
            confirmOverwrite = true
            pendingTarget = target
        } else {
            startExport(target)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        PageTitleBlock(
            title = strings[UiText.EXPORT_TITLE],
            description = strings.exportIntro(instance.name),
            strings = strings,
            leading = {
                TextButton(onClick = onBack) { Text(strings[UiText.EXPORT_BACK]) }
            },
        )

        ExportCard(strings[UiText.EXPORT_FORMAT_CARD], uiMode = uiMode) {
            ModpackExportFormat.entries.forEach { option ->
                Row(
                    // 整行可点（走查反馈：以前只能点圆圈才选中，点标题与说明没反应）。
                    modifier = Modifier.fillMaxWidth()
                        .selectable(
                            selected = format == option,
                            enabled = !exporting,
                            role = Role.RadioButton,
                            onClick = { format = option },
                        )
                        .padding(vertical = Space.XS),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = format == option,
                        onClick = null,
                        enabled = !exporting,
                    )
                    Column(Modifier.padding(start = Space.XS)) {
                        Text(option.labelOf(strings), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            formatNoteOf(option, strings),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Text(
                strings[UiText.EXPORT_FORMAT_MIX_HINT],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        ExportCard(strings[UiText.EXPORT_CATEGORY_CARD], uiMode = uiMode) {
            ModpackExportCategory.entries.forEach { category ->
                val checked = category in categories
                Row(
                    // 整行可点（走查反馈：打进去什么以前也只能点框才勾上），与包格式同模式。
                    modifier = Modifier.fillMaxWidth()
                        .selectable(
                            selected = checked,
                            enabled = !exporting,
                            role = Role.Checkbox,
                            onClick = { categories = if (checked) categories - category else categories + category },
                        )
                        .padding(vertical = Space.XS),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = null,
                        enabled = !exporting,
                    )
                    Column(Modifier.padding(start = Space.XS)) {
                        Text(category.label(strings), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            category.note(strings),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        ExportCard(strings[UiText.EXPORT_INFO_CARD], uiMode = uiMode) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(strings[UiText.EXPORT_NAME_LABEL]) },
                singleLine = true,
                enabled = !exporting,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = versionText,
                onValueChange = { versionText = it },
                label = { Text(strings[UiText.EXPORT_VERSION_LABEL]) },
                placeholder = { Text("1.0.0") },
                singleLine = true,
                enabled = !exporting,
                modifier = Modifier.fillMaxWidth(),
                supportingText = { Text(strings[UiText.EXPORT_VERSION_HINT]) },
            )
            OutlinedTextField(
                value = author,
                onValueChange = { author = it },
                label = { Text(strings[UiText.EXPORT_AUTHOR_LABEL]) },
                singleLine = true,
                enabled = !exporting,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(strings[UiText.EXPORT_DESCRIPTION_LABEL]) },
                enabled = !exporting,
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        ExportCard(strings[UiText.EXPORT_MANIFEST_CARD], uiMode = uiMode) {
            val snapshot = preview
            when {
                scanning -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        Modifier
                            .height(16.dp)
                            .width(16.dp)
                            .semantics { contentDescription = strings.exportCountingSpeech() },
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(Space.SM))
                    Text(strings[UiText.EXPORT_COUNTING], style = MaterialTheme.typography.bodySmall)
                }
                snapshot == null || snapshot.count == 0 -> Text(
                    strings[UiText.EXPORT_EMPTY],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                else -> {
                    Text(
                        strings.exportFileCount(snapshot.count, snapshot.sizeText),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    snapshot.perCategory.forEach { (category, count) ->
                        if (count > 0) {
                            Text(
                                strings.exportCategoryLine(category.label(strings), count),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (snapshot.truncated) {
                        Text(
                            strings.exportTruncated(ModpackExport.MAX_FILES),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    if (snapshot.biggest.isNotEmpty()) {
                        Text(
                            strings.exportBiggest(snapshot.biggest),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = { pickTarget() },
                enabled = !exporting && (preview?.count ?: 0) > 0,
            ) {
                Text(if (exporting) strings[UiText.EXPORT_EXPORTING] else strings[UiText.EXPORT_CHOOSE_TARGET])
            }
            if (exporting) {
                Spacer(Modifier.width(Space.MD))
                CircularProgressIndicator(
                    Modifier
                        .height(18.dp)
                        .width(18.dp)
                        .semantics { contentDescription = strings.exportWritingSpeech() },
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(Space.SM))
                Text(
                    progress?.let { strings.exportProgressLine(it.step, it.done, it.total) } ?: strings[UiText.EXPORT_PREPARING],
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.width(Space.SM))
                OutlinedButton(onClick = { job?.cancel() }) { Text(strings[UiText.EXPORT_CANCEL]) }
            }
        }

        val done = result
        if (done != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Column(Modifier.padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(strings[UiText.EXPORT_DONE_TITLE], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(done.archive.text, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                    Text(
                        strings.exportResult(done.packaged, done.hosted, done.curseFiles, sizeTextOf(done.bytes)),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    done.warnings.forEach { warning ->
                        Text(
                            "· " + warning,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    Row {
                        TextButton(
                            onClick = {
                                // 打不开就把原因写进 failure 那一行 —— 那是这块面板本来就有的提示位。
                                shellFailure(openFolder(backend?.systemShell, done.archive.parent ?: done.archive, strings), strings)
                                    ?.let { failure = it }
                            },
                        ) { Text(strings[UiText.EXPORT_OPEN_FOLDER]) }
                    }
                }
            }
        }
        if (failure.isNotBlank()) {
            Text(failure, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
    }

    if (confirmOverwrite) {
        val target = pendingTarget
        AlertDialog(
            onDismissRequest = { confirmOverwrite = false },
            title = { Text(strings[UiText.EXPORT_OVERWRITE_TITLE]) },
            text = { Text(strings.exportOverwriteBody(target?.text ?: "")) },
            confirmButton = {
                TextButton(onClick = {
                    confirmOverwrite = false
                    if (target != null) startExport(target)
                }) { Text(strings[UiText.EXPORT_OVERWRITE]) }
            },
            dismissButton = {
                TextButton(onClick = { confirmOverwrite = false }) { Text(strings[UiText.EXPORT_CANCEL]) }
            },
        )
    }
}

/** Windows 文件名里不能出现的字符；换成下划线而不是删掉，免得两个不同的名字撞成同一个。 */
private fun sanitizeFileName(raw: String): String {
    val cleaned = raw.map { ch ->
        if (ch in charArrayOf('\\', '/', ':', '*', '?', '"', '<', '>', '|')) '_' else ch
    }.joinToString("")
    return cleaned.trim().ifBlank { "modpack" }
}

private data class ExportPreview(
    val count: Int,
    val bytes: Long,
    val perCategory: Map<ModpackExportCategory, Int>,
    val biggest: List<Pair<String, String>>,
    val truncated: Boolean,
) {
    val sizeText: String get() = sizeTextOf(bytes)

    companion object {
        fun of(entries: List<io.github.huang404yan.platypus.core.engine.modpack.ModpackExportEntry>): ExportPreview {
            val perCategory = linkedMapOf<ModpackExportCategory, Int>()
            ModpackExportCategory.entries.forEach { perCategory[it] = 0 }
            entries.forEach { entry ->
                val top = entry.path.substringBefore('/')
                val category = ModpackExportCategory.entries.firstOrNull { it.dirName == top } ?: return@forEach
                perCategory[category] = (perCategory[category] ?: 0) + 1
            }
            val biggest = entries.sortedByDescending { it.bytes }.take(3)
                .map { it.path.substringAfterLast('/') to sizeTextOf(it.bytes) }
            return ExportPreview(
                count = entries.size,
                bytes = entries.sumOf { it.bytes },
                perCategory = perCategory,
                biggest = biggest,
                truncated = entries.size >= ModpackExport.MAX_FILES,
            )
        }
    }
}

private fun sizeTextOf(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format("%.1f GB", bytes / 1024.0 / 1024.0 / 1024.0)
    bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> String.format("%.0f KB", bytes / 1024.0)
    else -> bytes.toString() + " B"
}

private fun formatNoteOf(format: ModpackExportFormat, strings: UiStrings): String = when (format) {
    ModpackExportFormat.MCBBS -> strings[UiText.EXPORT_FORMAT_MCBBS_NOTE]
    ModpackExportFormat.MRPACK -> strings[UiText.EXPORT_FORMAT_MRPACK_NOTE]
    ModpackExportFormat.CURSE -> strings[UiText.EXPORT_FORMAT_CURSE_NOTE]
}

@Composable
private fun ExportCard(title: String, uiMode: UiMode = UiMode.FULL, content: @Composable () -> Unit) {
    if (uiMode == UiMode.SIMPLE) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    } else {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier.padding(Space.MD),
                verticalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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
