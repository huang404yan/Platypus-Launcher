package io.github.huang404yan.platypus.launcher.preview

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.map
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.saves.AutoBackupPolicy
import io.github.huang404yan.platypus.core.engine.saves.Saves
import io.github.huang404yan.platypus.core.engine.saves.SavesAutoBackup
import io.github.huang404yan.platypus.core.engine.saves.SavesSnapshot
import io.github.huang404yan.platypus.core.engine.saves.WorldBackup
import io.github.huang404yan.platypus.core.engine.saves.WorldEntry
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import io.github.huang404yan.platypus.core.platform.fs.toFile
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText

/**
 * 存档（手机）。
 *
 * 桌面端的 SavesPanel 干的是同一件事，磁盘那一半全在 core 的 [Saves] / [SavesAutoBackup] 里，
 * 一行都没重写；这里换掉的只有三处平台差异：
 *
 * 1. 「打开目录」没有资源管理器可调，改成把路径复制到剪贴板（文件管理器里自己粘）。
 * 2. 「导入存档包」走系统文件选择器（SAF），选中后先拷进 cacheDir 再交给 core ——
 *    core 只认 File，而 SAF 给的是 content:// 的 Uri。
 * 3. 世界缩略图用 BitmapFactory 解（桌面那边是 loadImageBitmap，只有 JVM 源集有）。
 *
 * 自动备份的三个格（开关 / 间隔 / 份数）留在这一页而不是塞进设置页：手机上的设置页
 * 还没有「存档」分栏，而这三个值离开存档页就没人知道是干什么的。它们写的是同一份
 * platypus/settings.json，桌面端「设置 → 存档」看到的是同一个值。
 */
@Composable
internal fun SavesScreen(
    instance: Instance,
    gameRoot: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalUiStrings.current
    val scope = rememberCoroutineScope()

    val layout = remember(instance.directory) { runCatching { InstanceLayouts.of(instance) }.getOrNull() }
    val gameDirPath: FsPath = layout?.gameDir ?: parsePath(instance.directory.trim().trim('"'))
    val rootDirPath: FsPath = layout?.gameRoot ?: parsePath(gameRoot.trim().ifBlank { gameDirPath.text })
    val gameDir: File = gameDirPath.toFile()
    val rootDir: File = rootDirPath.toFile()
    // 存档那一套接口在 core 里收 [FsPath]，这里两套都留着：路径要拼给用户看时用 File 方便。
    val settings = remember(rootDirPath.text) { AndroidServices.settings(rootDirPath) }

    var snapshot by remember(instance.directory) { mutableStateOf<SavesSnapshot?>(null) }
    var backups by remember(instance.directory) { mutableStateOf<List<WorldBackup>>(emptyList()) }
    var loading by remember(instance.directory) { mutableStateOf(true) }
    var busyText by remember(instance.directory) { mutableStateOf("") }
    var notice by remember(instance.directory) { mutableStateOf("") }
    var noticeIsError by remember(instance.directory) { mutableStateOf(false) }
    var pendingDelete by remember(instance.directory) { mutableStateOf<WorldEntry?>(null) }
    var pendingRestore by remember(instance.directory) { mutableStateOf<WorldBackup?>(null) }

    // 自动备份策略：null = 还没读到。读到之后下面那张卡才画得出来。
    var policy by remember(instance.directory) { mutableStateOf<AutoBackupPolicy?>(null) }
    var hoursText by remember(instance.directory) { mutableStateOf("") }
    var keepText by remember(instance.directory) { mutableStateOf("") }
    var savingPolicy by remember(instance.directory) { mutableStateOf(false) }

    fun speak(text: String, error: Boolean = false) {
        notice = text
        noticeIsError = error
    }

    fun reload() {
        scope.launch {
            loading = true
            val scanned = withContext(Dispatchers.IO) { runCancellableCatching { Saves.scan(gameDirPath, strings) }.getOrNull() }
            val listed = withContext(Dispatchers.IO) {
                runCancellableCatching { Saves.backups(rootDirPath) }.getOrDefault(emptyList())
            }
            snapshot = scanned
            backups = listed
            loading = false
        }
    }

    LaunchedEffect(instance.directory) {
        val stored = withContext(Dispatchers.IO) {
            runCancellableCatching { settings.load() }.getOrNull()
        }
        val loaded = stored?.let { LauncherSettings.policyOf(it) } ?: AutoBackupPolicy.DEFAULT
        policy = loaded
        hoursText = loaded.intervalHours.toString()
        keepText = loaded.keep.toString()
    }

    LaunchedEffect(instance.directory) { reload() }

    /**
     * 备份 / 还原 / 删除 共用一段外壳：置忙、跑、刷新列表、说话。与桌面端同形状。
     *
     * [block] 直接给 [Outcome]：存档四个动作在 core 里是三态，以前在这里 `.orThrow()`
     * 翻回异常再被 catch 接住，取消与失败于是都变成一句红字。取消现在回到空闲态。
     */
    fun runAction(busy: String, block: suspend () -> Outcome<String>) {
        if (busyText.isNotBlank()) return
        busyText = busy
        notice = ""
        scope.launch {
            try {
                val done = withContext(Dispatchers.IO) { block() }
                speak(savesActionText(done, strings), error = done is Outcome.Failed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                speak(e.message ?: strings.failureLine(strings[UiText.SAVES_ACTION_FAILED], e.javaClass.simpleName), error = true)
            } finally {
                busyText = ""
                reload()
            }
        }
    }


    fun backupWorld(world: WorldEntry) = runAction(strings.savesBusyBackup(world.displayName)) {
        Saves.backup(world, rootDirPath, strings).map { made ->
            strings.savesBackupDone(made.zip.name, sizeTextOf(made.sizeBytes))
        }
    }

    fun deleteWorld(world: WorldEntry) = runAction(strings.savesBusyDelete(world.displayName)) {
        Saves.delete(world, rootDirPath, strings).map { made ->
            strings.savesDeleteDone(world.displayName, made.zip.name)
        }
    }

    fun restoreBackup(backup: WorldBackup, name: String, overwrite: Boolean) =
        runAction(strings.savesBusyRestore(backup.name)) {
            Saves.restore(backup.zip, gameDirPath, name = name, overwrite = overwrite, strings = strings).map { result ->
                strings.savesRestoreDone(result.name, result.files)
            }
        }

    // 系统文件选择器。回调捕获的是首次组合时的变量，所以里面只用不会变的 gameDir 与 runAction。
    val pickZip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val temp = File(context.cacheDir, "saves-import-" + System.currentTimeMillis() + ".zip")
            runAction(strings.androidSavesBusyImportPack) {
                try {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: return@runAction Outcome.Failed(
                            FailureReason(
                                stage = strings.androidSavesImportStage,
                                message = strings.androidSavesImportNoStream,
                                hint = strings.androidSavesImportNoStreamHint,
                            ),
                        )
                    input.use { source ->
                        temp.outputStream().use { sink -> source.copyTo(sink) }
                    }
                    Saves.importZip(temp.toFsPath(), gameDirPath, strings = strings).map { result ->
                        strings.savesImportDone(result.name, result.files)
                    }
                } finally {
                    // 临时文件只用于这一趟导入：core 已经把内容解进存档目录了。
                    runCatching { temp.delete() }
                }
            }
        }
    }

    /** 把自动备份的三个值写回 settings.json。只改这三个字段，别的字段一起带过去。 */
    fun savePolicy(enabled: Boolean) {
        if (savingPolicy) return
        savingPolicy = true
        scope.launch {
            try {
                val parsed = AutoBackupPolicy.parse(enabled, hoursText, keepText)
                val stored = withContext(Dispatchers.IO) {
                    settings.edit { current ->
                        current.copy(
                            autoBackupEnabled = parsed.enabled,
                            autoBackupHours = parsed.intervalHours,
                            autoBackupKeep = parsed.keep,
                        )
                    }
                }
                val applied = LauncherSettings.policyOf(stored)
                policy = applied
                hoursText = applied.intervalHours.toString()
                keepText = applied.keep.toString()
                speak(
                    if (applied.enabled) {
                        strings.androidSavesPolicySaved(applied.intervalHours, applied.keep)
                    } else {
                        strings.androidSavesPolicyOff
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                speak(strings.failureLine(strings[UiText.SETTINGS_SAVE_FAILED], e.message ?: e.javaClass.simpleName), error = true)
            } finally {
                savingPolicy = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
            TextButton(onClick = onBack) { Text(strings[UiText.SAVES_BACK_TO_DETAIL]) }
            Text(strings[UiText.SAVES_TITLE], style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
        Text(
            strings.androidSavesScopeLine(
                gameDir.absolutePath,
                layout?.gameDir != layout?.gameRoot,
                Saves.backupDir(rootDirPath).text,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (busyText.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    Modifier
                        .size(16.dp)
                        .semantics { contentDescription = AccessibleNames.progress(busyText, strings) },
                    strokeWidth = 2.dp,
                )
                Text("  " + busyText + "…", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (notice.isNotBlank()) {
            Text(
                notice,
                style = MaterialTheme.typography.bodyMedium,
                color = if (noticeIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
            )
        }

        SavesCard(strings[UiText.SAVES_SECTION_DIR]) {
            Text(
                Saves.savesDir(gameDirPath).text,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
                verticalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                OutlinedButton(
                    onClick = { notice = copyToClipboard(context, Saves.savesDir(gameDirPath).text, strings) },
                ) { Text(strings.androidSavesCopySavesPath) }
                OutlinedButton(
                    onClick = { pickZip.launch(arrayOf("*/*")) },
                    enabled = busyText.isBlank(),
                ) { Text(strings[UiText.SAVES_IMPORT_PACK]) }
                OutlinedButton(
                    onClick = { notice = copyToClipboard(context, Saves.backupDir(rootDirPath).text, strings) },
                ) { Text(strings.androidSavesCopyBackupPath) }
            }
            Text(
                strings.androidSavesImportHint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SavesCard(strings[UiText.SAVES_SECTION_WORLDS]) {
            val current = snapshot
            when {
                loading && current == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        Modifier
                            .size(16.dp)
                            .semantics { contentDescription = AccessibleNames.progress(strings[UiText.SAVES_READING_DIR], strings) },
                        strokeWidth = 2.dp,
                    )
                    Text("  " + strings[UiText.SAVES_READING_DIR] + "…", style = MaterialTheme.typography.bodySmall)
                }
                current == null || !current.exists -> Text(
                    strings[UiText.SAVES_EMPTY_NO_DIR],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                current.worlds.isEmpty() -> Text(
                    strings[UiText.SAVES_EMPTY_NO_WORLDS],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> {
                    Text(
                        strings.savesWorldsSummary(current.worlds.size, sizeTextOf(current.totalBytes)),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    current.worlds.forEach { world ->
                        WorldRow(
                            world = world,
                            busy = busyText.isNotBlank(),
                            onBackup = { backupWorld(world) },
                            onDelete = { pendingDelete = world },
                        )
                    }
                    current.warnings.forEach { warning ->
                        Text(
                            "· " + warning,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
        }

        val applied = policy
        if (applied != null) {
            SavesCard(strings[UiText.SAVES_SECTION_AUTOBACKUP]) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                        Text(strings.androidSavesAutoBackupOn, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            strings.savesAutoBackupOn(applied.intervalHours, applied.keep),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = applied.enabled,
                        onCheckedChange = { on -> savePolicy(on) },
                        enabled = !savingPolicy,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                    OutlinedTextField(
                        value = hoursText,
                        onValueChange = { hoursText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(strings[UiText.SETTINGS_SAVES_INTERVAL_LABEL]) },
                        singleLine = true,
                        enabled = !savingPolicy && applied.enabled,
                    )
                    OutlinedTextField(
                        value = keepText,
                        onValueChange = { keepText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(strings[UiText.SETTINGS_SAVES_KEEP_LABEL]) },
                        singleLine = true,
                        enabled = !savingPolicy && applied.enabled,
                    )
                }
                Button(
                    onClick = { savePolicy(applied.enabled) },
                    enabled = !savingPolicy && applied.enabled,
                ) { Text(if (savingPolicy) strings[UiText.DETAIL_SAVING] else strings.androidSavesSavePolicy) }
                if (applied.enabled) {
                    val latest = SavesAutoBackup.lastBackupByWorld(backups)
                    snapshot?.worlds.orEmpty().forEach { world ->
                        val last = latest[world.name]
                        Text(
                            strings.savesWorldBackupLine(
                                world.displayName,
                                last?.let { formatTime(it.createdAt, strings) },
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    strings.androidSavesPolicySharedNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SavesCard(strings[UiText.SAVES_SECTION_BACKUPS]) {
            if (backups.isEmpty()) {
                Text(
                    strings[UiText.SAVES_NO_BACKUPS],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    strings.savesBackupSummary(backups.size, Saves.backupDir(rootDirPath).text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                backups.forEach { backup ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                            Text(backup.name, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                formatTime(backup.createdAt, strings) + " · " + sizeTextOf(backup.sizeBytes) +
                                    " · " + backup.zip.name,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = { pendingRestore = backup },
                            enabled = busyText.isBlank(),
                        ) { Text(strings[UiText.SAVES_RESTORE_MORE]) }
                    }
                }
            }
        }

    }

    pendingDelete?.let { doomed ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(strings[UiText.SAVES_DELETE_TITLE]) },
            text = {
                Text(
                    strings.androidSavesDeleteBody(
                        doomed.displayName,
                        Saves.backupDir(rootDirPath).text,
                        sizeTextOf(doomed.sizeBytes),
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    deleteWorld(doomed)
                }) { Text(strings[UiText.SAVES_DELETE_BACKUP]) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(strings[UiText.INSTANCE_CANCEL]) }
            },
        )
    }

    pendingRestore?.let { restoring ->
        RestoreDialog(
            backup = restoring,
            gameDir = gameDirPath,
            onDismiss = { pendingRestore = null },
            onConfirm = { name, overwrite ->
                pendingRestore = null
                restoreBackup(restoring, name, overwrite)
            },
        )
    }
}

/**
 * 还原前问一句「用哪个名字」。
 *
 * 默认填备份里的世界名，但可改：同名世界已经存在时直接点「还原」，
 * 要么覆盖玩家正在玩的那个，要么静默失败，两种都糟。
 */
@Composable
private fun RestoreDialog(
    backup: WorldBackup,
    gameDir: io.github.huang404yan.platypus.core.contract.fs.FsPath,
    onDismiss: () -> Unit,
    onConfirm: (name: String, overwrite: Boolean) -> Unit,
) {
    // 用 safeFileName 过一遍：core 的 restore 见到不安全的目录名会直接拒绝，
    // 这里先显示成最终会用到的那个名字，免得用户敲完才被告知有非法字符。
    val strings = LocalUiStrings.current
    var name by remember(backup.zip.text) { mutableStateOf(Saves.safeFileName(backup.name)) }
    var overwrite by remember(backup.zip.text) { mutableStateOf(false) }
    val cleaned = Saves.safeFileName(name)
    val exists = Saves.exists(gameDir, cleaned)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.savesRestoreTitle(backup.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(
                    strings.savesRestoreBody(formatTime(backup.createdAt, strings), sizeTextOf(backup.sizeBytes)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings[UiText.SAVES_RESTORE_NAME_LABEL]) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    supportingText = {
                        Text(
                            if (cleaned == name) {
                                strings[UiText.SAVES_RESTORE_NAME_SAME]
                            } else {
                                strings.savesRestoreCleanedName(cleaned)
                            },
                        )
                    },
                )
                if (exists) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = overwrite, onCheckedChange = { overwrite = it })
                        Text(
                            strings.savesRestoreOverwrite(cleaned),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (!overwrite) {
                        Text(
                            strings[UiText.SAVES_RESTORE_OVERWRITE_WARN],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(cleaned, overwrite) },
                enabled = cleaned.isNotBlank() && (!exists || overwrite),
            ) { Text(strings[UiText.SAVES_RESTORE]) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings[UiText.INSTANCE_CANCEL]) }
        },
    )
}

@Composable
private fun WorldRow(
    world: WorldEntry,
    busy: Boolean,
    onBackup: () -> Unit,
    onDelete: () -> Unit,
) {
    val strings = LocalUiStrings.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = Space.XS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        WorldIcon(world)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(world.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                if (world.broken) {
                    Text(
                        "  " + strings[UiText.SAVES_UNKNOWN_META],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Text(
                listOfNotNull(
                    world.name,
                    sizeTextOf(world.sizeBytes),
                    strings.savesFileCount(world.fileCount),
                    world.info?.gameType?.let { strings.savesGameTypeLabel(it) },
                    world.info?.takeIf { it.hardcore }?.let { strings[UiText.SAVES_HARDCORE] },
                    world.info?.versionName?.takeIf { it.isNotBlank() },
                    strings.savesLastPlayed(formatTime(world.info?.lastPlayed ?: world.lastModified, strings)),
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onBackup, enabled = !busy) { Text(strings[UiText.SAVES_BACKUP_BUTTON]) }
        TextButton(onClick = onDelete, enabled = !busy) { Text(strings[UiText.DETAIL_DELETE]) }
    }
}

/**
 * 世界缩略图：有 icon.png 就显示，否则画个占位。
 *
 * 图标是玩家在世界列表里认人的主要线索，所以值得读出来；读不出来就画占位，
 * 不因为一张图让整页失败。桌面对应的是 loadImageBitmap，那个只有 JVM 源集有，
 * 安卓这边用 BitmapFactory 解同一份 PNG。
 */
@Composable
private fun WorldIcon(world: WorldEntry) {
    val file = world.iconFile
    val bitmap: ImageBitmap? = remember(file?.text, world.lastModified) {
        if (file == null) {
            null
        } else {
            runCatching { BitmapFactory.decodeFile(file.text)?.asImageBitmap() }.getOrNull()
        }
    }
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier.size(44.dp, 44.dp).background(MaterialTheme.colorScheme.surface, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                painter = BitmapPainter(bitmap),
                contentDescription = world.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp).background(MaterialTheme.colorScheme.surface, shape),
            )
        } else {
            Text("~", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun formatTime(millis: Long, strings: UiStrings = UiStringsZhCn): String {
    if (millis <= 0L) return strings[UiText.SAVES_NO_RECORD]
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
}

/**
 * 存档动作的三态压成一句给人看的话。与桌面 ui/SavesPanel.kt 的 savesActionText 逐字一致。
 *
 * 抽出来是为了能被单测直接盯住：这三个分支以前散在 `try/catch` 里，取消和失败
 * 都会走 catch 变成同一句红字，而那段逻辑没有任何测试能触到。
 */
internal fun savesActionText(done: Outcome<String>, strings: UiStrings = UiStringsZhCn): String = when (done) {
    is Outcome.Ok -> done.value
    is Outcome.Failed -> describeFailure(done.reason.message, done.reason.hint)
    Outcome.Cancelled -> strings[UiText.SAVES_ACTION_CANCELLED]
}

private fun sizeTextOf(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format("%.1f GB", bytes / 1024.0 / 1024.0 / 1024.0)
    bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> String.format("%.0f KB", bytes / 1024.0)
    else -> bytes.toString() + " B"
}

@Composable
private fun SavesCard(title: String, content: @Composable () -> Unit) {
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
