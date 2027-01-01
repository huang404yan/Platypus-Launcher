package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.saves.WorldDiagnosis
import io.github.huang404yan.platypus.core.engine.saves.WorldIssueSeverity
import io.github.huang404yan.platypus.core.engine.saves.WorldRepair
import io.github.huang404yan.platypus.core.engine.saves.WorldRepairReport
import io.github.huang404yan.platypus.core.engine.saves.WorldRepairStatus
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.contract.map
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.platform.fs.toFile
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import io.github.huang404yan.platypus.core.engine.saves.AutoBackupPolicy
import io.github.huang404yan.platypus.core.engine.saves.LevelDat
import io.github.huang404yan.platypus.core.engine.saves.Saves
import io.github.huang404yan.platypus.core.engine.saves.SavesAutoBackup
import io.github.huang404yan.platypus.core.engine.saves.SavesSnapshot
import io.github.huang404yan.platypus.core.engine.saves.WorldBackup
import io.github.huang404yan.platypus.core.engine.saves.WorldEdit
import io.github.huang404yan.platypus.core.engine.saves.WorldEntry
import io.github.huang404yan.platypus.core.engine.saves.WorldSettings
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames

private data class SaveRepairDialog(
    val world: WorldEntry,
    val diagnosis: WorldDiagnosis,
    val report: WorldRepairReport?,
)

/**
 * 一个实例的存档页：列世界、备份、还原、删、导入。
 *
 * 三处刻意的设计：
 *
 * 1. 删除世界不是「直接删」。它先备一份进 platypus/saves-backup，备份失败就整个中止 ——
 *    存档是玩家唯一无法重新下载的东西（模组能重下、Java 能重装、整合包能重导），
 *    所以这里的默认动作永远是「先留一份」。
 * 2. 还原默认不覆盖同名世界。重名时要求换个名字，要覆盖得显式勾上。
 *    存档目录里那份可能是玩家玩了一百小时的那个，「还原」不该悄悄把它换掉。
 * 3. 世界名优先取 level.dat 里的 LevelName，退回目录名。目录名是英文的 world、
 *    新建世界时随手敲的名字，level.dat 里那个才是玩家在游戏里看到的名字。
 */
@Composable
internal fun SavesPanel(
    instance: Instance,
    backend: LauncherBackend? = null,
    onBack: () -> Unit,
    /**
     * 点某个世界的「进这个世界」时叫一声，参数是世界在 saves 目录下的**目录名**。
     *
     * 传目录名而不是世界名：游戏只认目录名（--quickPlaySingleplayer 收的就是它），
     * 世界名可以重名、可以随便改，拿它当参数会在两个同名世界之间挑错。
     */
    onLaunchWorld: (String) -> Unit = {},
) {
    val strings = LocalUiStrings.current
    val scope = rememberCoroutineScope()
    val layout = remember(instance.directory) {
        runCatching { InstanceLayouts.of(instance) }.getOrNull()
    }
    val gameDir: FsPath = layout?.gameDir ?: parsePath(instance.directory)
    val gameRoot: FsPath = layout?.gameRoot ?: gameDir
    // 存档那一套接口在 core 里收 [FsPath]，界面上仍用 File 方便交给系统对话框，两边都留着。
    val gameDirPath: FsPath = gameDir
    val gameRootPath: FsPath = gameRoot

    var snapshot by remember { mutableStateOf<SavesSnapshot?>(null) }
    var backups by remember { mutableStateOf<List<WorldBackup>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var busyText by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var noticeIsError by remember { mutableStateOf(false) }

    var pendingDelete by remember { mutableStateOf<WorldEntry?>(null) }
    var pendingRestore by remember { mutableStateOf<WorldBackup?>(null) }
    var repairDialog by remember { mutableStateOf<SaveRepairDialog?>(null) }
    var pendingEdit by remember { mutableStateOf<WorldEntry?>(null) }
    // 自动备份策略：null 表示还没读到（后端没注入设置仓库时也用默认值）。
    var policy by remember { mutableStateOf<AutoBackupPolicy?>(null) }

    LaunchedEffect(gameDir) {
        policy = backend?.settings?.let { repository ->
            withContext(Dispatchers.IO) {
                runCancellableCatching { LauncherSettings.policyOf(repository.load()) }.getOrNull()
            }
        } ?: AutoBackupPolicy.DEFAULT
    }

    fun speak(text: String, error: Boolean = false) {
        notice = text
        noticeIsError = error
    }

    fun reload() {
        scope.launch {
            loading = true
            val scanned = withContext(Dispatchers.IO) { runCancellableCatching { Saves.scan(gameDirPath, strings) }.getOrNull() }
            val listed = withContext(Dispatchers.IO) { runCancellableCatching { Saves.backups(gameRootPath) }.getOrDefault(emptyList()) }
            snapshot = scanned
            backups = listed
            loading = false
        }
    }

    LaunchedEffect(gameDir, gameRoot) { reload() }

    /**
     * 备份、还原、删除三种动作共用一段外壳：置忙、跑、刷新列表、说话。
     *
     * [block] 直接给 [Outcome]，而不是「一个会抛的 String」：存档那四个动作在 core 里
     * 早就是三态了，以前在这里用 `.orThrow()` 翻回异常、再被 catch 接住，等于把
     * 「用户取消」和「磁盘写不进去」压成同一句红字。现在取消回到空闲态并刷新列表，
     * 失败才显示原因与下一步。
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
                // 兜底：core 那四个动作不抛，但 reload() 之类的外围代码仍可能抛。
                speak(e.message ?: strings.failureLine(strings[UiText.SAVES_ACTION_FAILED], e.javaClass.simpleName), error = true)
            } finally {
                busyText = ""
                reload()
            }
        }
    }

    fun backupWorld(world: WorldEntry) = runAction(strings.savesBusyBackup(world.displayName)) {
        Saves.backup(world, gameRootPath, strings).map { made ->
            strings.savesBackupDone(made.zip.name, sizeTextOf(made.sizeBytes))
        }
    }

    fun openRepair(world: WorldEntry) {
        if (busyText.isNotBlank()) return
        busyText = strings[UiText.SAVES_REPAIR_BUSY]
        notice = ""
        scope.launch {
            try {
                val diagnosis = withContext(Dispatchers.IO) { try { WorldRepair.diagnose(world.dir, strings) } catch (e: Exception) { null } }
                if (diagnosis == null) {
                    speak(strings.failureLine(strings[UiText.SAVES_REPAIR_TITLE], world.displayName), error = true)
                } else if (diagnosis.healthy) {
                    speak(strings[UiText.SAVES_REPAIR_HEALTHY])
                } else {
                    repairDialog = SaveRepairDialog(world, diagnosis, null)
                }
            } finally {
                busyText = ""
            }
        }
    }

    fun runRepair(world: WorldEntry) {
        if (busyText.isNotBlank()) return
        busyText = strings[UiText.SAVES_REPAIR_BUSY]
        notice = ""
        scope.launch {
            try {
                val done = withContext(Dispatchers.IO) { WorldRepair.repair(world.dir, gameRootPath, strings) }
                when (done) {
                    is Outcome.Ok -> {
                        val report = done.value
                        repairDialog = SaveRepairDialog(world, report.after, report)
                        speak(
                            strings.savesRepairResult(report.status, report.remaining.count { it.severity == WorldIssueSeverity.ERROR }),
                            error = report.status == WorldRepairStatus.PARTIALLY_REPAIRED || report.status == WorldRepairStatus.NOT_REPAIRABLE,
                        )
                    }
                    is Outcome.Failed -> {
                        repairDialog = null
                        speak(strings.failureLine(strings[UiText.SAVES_REPAIR_TITLE], done.reason.message), error = true)
                    }
                    Outcome.Cancelled -> Unit
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                speak(strings.failureLine(strings[UiText.SAVES_REPAIR_TITLE], e.message ?: e.javaClass.simpleName), error = true)
            } finally {
                busyText = ""
                reload()
            }
        }
    }

    fun deleteWorld(world: WorldEntry) = runAction(strings.savesBusyDelete(world.displayName)) {
        Saves.delete(world, gameRootPath, strings).map { made ->
            strings.savesDeleteDone(world.displayName, made.zip.name)
        }
    }

    fun restoreBackup(backup: WorldBackup, name: String, overwrite: Boolean) = runAction(strings.savesBusyRestore(backup.name)) {
        Saves.restore(backup.zip, gameDirPath, name = name, overwrite = overwrite, strings = strings).map { result ->
            strings.savesRestoreDone(result.name, result.files)
        }
    }

    fun importBackup() {
        val chosen = pickOpenFile(
            pickers = backend?.filePickers,
            title = strings[UiText.SAVES_IMPORT_PICKER_TITLE],
            extensions = listOf("zip"),
            startDir = desktopStartDir(),
            strings = strings,
        ) { notice = it; noticeIsError = true } ?: return
        runAction(strings.savesBusyImport(chosen.childName())) {
            Saves.importZip(chosen, gameDirPath, strings = strings).map { result ->
                strings.savesImportDone(result.name, result.files)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        PageTitleBlock(
            title = strings[UiText.SAVES_TITLE],
            description = strings.savesScopeLine(gameDir.text, layout?.gameDir != layout?.gameRoot),
            strings = strings,
            leading = {
                TextButton(onClick = onBack) { Text(strings[UiText.SAVES_BACK_TO_DETAIL]) }
            },
        )

        SavesCard(strings[UiText.SAVES_SECTION_DIR]) {
            Text(
                Saves.savesDir(gameDirPath).text,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                OutlinedButton(onClick = { notice = shellNotice(openFolder(backend?.systemShell, Saves.savesDir(gameDirPath), strings), strings[UiText.DETAIL_SAVES_DIR_OPENED], strings) }) { Text(strings[UiText.DETAIL_OPEN_SAVES_DIR]) }
                OutlinedButton(onClick = { importBackup() }, enabled = busyText.isBlank()) { Text(strings[UiText.SAVES_IMPORT_PACK]) }
                OutlinedButton(onClick = { notice = shellNotice(openFolder(backend?.systemShell, Saves.backupDir(gameRootPath), strings), strings[UiText.SAVES_BACKUP_DIR_OPENED], strings) }) { Text(strings[UiText.SAVES_OPEN_BACKUP_DIR]) }
            }
        }

        SavesCard(strings[UiText.SAVES_REPAIR_TITLE]) {
                    Text(
                        strings[UiText.SAVES_REPAIR_HINT],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    snapshot?.worlds.orEmpty().forEach { world ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Space.SM),
                        ) {
                            Text(world.displayName, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { openRepair(world) }, enabled = busyText.isBlank()) {
                                Text(strings[UiText.SAVES_REPAIR_BTN])
                            }
                        }
                    }
                }

                SavesCard(strings[UiText.SAVES_SECTION_WORLDS]) {
            val snapshotValue = snapshot
            when {
                loading && snapshotValue == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        Modifier
                            .size(16.dp)
                            .semantics { contentDescription = AccessibleNames.progress(strings[UiText.SAVES_READING_DIR], strings) },
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(Space.SM))
                    Text(strings[UiText.SAVES_READING_DIR] + "…", style = MaterialTheme.typography.bodySmall)
                }
                snapshotValue == null || !snapshotValue.exists -> Text(
                    strings[UiText.SAVES_EMPTY_NO_DIR],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                snapshotValue.worlds.isEmpty() -> Text(
                    strings[UiText.SAVES_EMPTY_NO_WORLDS],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> {
                    Text(
                        strings.savesWorldsSummary(snapshotValue.worlds.size, sizeTextOf(snapshotValue.totalBytes)),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    snapshotValue.worlds.forEach { world ->
                        WorldRow(
                            world = world,
                            busy = busyText.isNotBlank(),
                            onLaunch = { onLaunchWorld(world.name) },
                            onBackup = { backupWorld(world) },
                onRepair = { openRepair(world) },
                            onEdit = { pendingEdit = world },
                            onDelete = { pendingDelete = world },
                        )
                    }
                    snapshotValue.warnings.forEach { warning ->
                        Text(
                            "· " + warning,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
        }

        val currentPolicy = policy
        if (currentPolicy != null) {
        SavesCard(strings[UiText.SAVES_SECTION_AUTOBACKUP]) {
                if (!currentPolicy.enabled) {
                    Text(
                        strings[UiText.SAVES_AUTOBACKUP_OFF],
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        strings.savesAutoBackupOn(currentPolicy.intervalHours, currentPolicy.keep),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    val latest = SavesAutoBackup.lastBackupByWorld(backups)
                    val shown = snapshot?.worlds.orEmpty()
                    if (shown.isNotEmpty()) {
                        shown.forEach { world ->
                            val last = latest[world.name]
                            Text(
                                strings.savesWorldBackupLine(world.displayName, last?.let { formatTime(it.createdAt, strings) }),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        strings[UiText.SAVES_AUTOBACKUP_SETTINGS_NOTE],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
                    strings.savesBackupSummary(backups.size, Saves.backupDir(gameRootPath).text),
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
                                formatTime(backup.createdAt, strings) + " · " + sizeTextOf(backup.sizeBytes) + " · " + backup.zip.name,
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

        if (busyText.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    Modifier
                        .size(16.dp)
                        .semantics { contentDescription = AccessibleNames.progress(busyText, strings) },
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(Space.SM))
                Text(busyText + "…", style = MaterialTheme.typography.bodySmall)
            }
        }
        NoticeFade(notice) { shown ->
            Text(
                shown,
                style = MaterialTheme.typography.bodyMedium,
                color = if (noticeIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
            )
        }
    }

    val doomed = pendingDelete
    if (doomed != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(strings[UiText.SAVES_DELETE_TITLE]) },
            text = {
                Text(strings.savesDeleteBody(doomed.displayName, sizeTextOf(doomed.sizeBytes)))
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

    val repairing = repairDialog
    if (repairing != null) {
        val diag = repairing.diagnosis
        val errors = diag.issues.filter { it.severity != WorldIssueSeverity.INFO }
        AlertDialog(
            onDismissRequest = { if (busyText.isBlank()) repairDialog = null },
            title = { Text(strings[UiText.SAVES_REPAIR_DIALOG_TITLE]) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(strings.savesRepairWorldLine(repairing.world.displayName), style = MaterialTheme.typography.bodyMedium)
                    if (errors.isEmpty()) {
                        Text(strings[UiText.SAVES_REPAIR_HEALTHY], style = MaterialTheme.typography.bodyMedium)
                    } else {
                        errors.forEach { issue ->
                            Text("· " + strings.savesIssueText(issue.kind), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    repairing.report?.let { report ->
                        Text(
                            strings.savesRepairResult(report.status, report.remaining.count { it.severity == WorldIssueSeverity.ERROR }),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (report.ok) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                        )
                    }
                    if (diag.canAutoRepair) {
                        Text(
                            strings[UiText.SAVES_REPAIR_NEED_BACKUP],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (errors.isNotEmpty()) {
                        Text(
                            strings[UiText.SAVES_REPAIR_NOT_REPAIRABLE],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                if (diag.canAutoRepair) {
                    TextButton(onClick = { runRepair(repairing.world) }, enabled = busyText.isBlank()) {
                        Text(strings[UiText.SAVES_REPAIR_CONFIRM])
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { repairDialog = null }, enabled = busyText.isBlank()) {
                    Text(strings[UiText.SAVES_REPAIR_CLOSE])
                }
            },
        )
    }

    val editing = pendingEdit
    if (editing != null) {
        WorldEditDialog(
            world = editing,
            onDismiss = { pendingEdit = null },
            onConfirm = { settings ->
                pendingEdit = null
                runAction(strings.savesEditingBusy(editing.displayName)) {
                    when (val done = WorldEdit.write(editing.dir, settings, strings)) {
                        is Outcome.Failed -> done
                        Outcome.Cancelled -> Outcome.Cancelled
                        // 写完立刻读回来一遍再说「改好了」：读得回来才算数，
                        // 顺带把读回的值拼进提示，让人一眼看到现在是什么样。
                        is Outcome.Ok -> {
                            val after = WorldEdit.read(editing.dir, strings)
                            if (after == null) {
                                Outcome.Failed(
                                    FailureReason(
                                        stage = WorldEdit.stageWrite(strings),
                                        message = strings.savesEditUnreadable(editing.dir.child("level.dat").text),
                                        hint = strings.savesEditRestoreHint(WorldEdit.backupOf(editing.dir).file.name),
                                    ),
                                )
                            } else {
                                Outcome.Ok(
                                    strings.savesEditDone(
                                        strings.savesSettingsSummary(
                                            after.levelName,
                                            after.gameType,
                                            after.difficulty,
                                            after.hardcore == true,
                                        ),
                                        WorldEdit.backupOf(editing.dir).file.name,
                                    ),
                                )
                            }
                        }
                    }
                }
            },
        )
    }

    val restoring = pendingRestore
    if (restoring != null) {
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
 * 改一个世界的设置：名字、游戏模式、难度、硬核、允许命令。
 *
 * 为什么先读一遍再画表单，而不是直接用 [WorldEntry.info]：这几项里只有难度不在
 * `LevelDat.Info` 上，两处取值一混就会出现「列表里写着创造、对话框里默认选着生存」。
 * 读不出来（坏档）时这里只说明一句，世界行那颗按钮本身也点不动。
 *
 * 不提供改种子：写进去对已经生成过的区块没有任何影响，摆在界面上只会让人以为能换地形。
 */
@Composable
private fun WorldEditDialog(
    world: WorldEntry,
    onDismiss: () -> Unit,
    onConfirm: (WorldSettings) -> Unit,
) {
    val strings = LocalUiStrings.current
    var loaded by remember(world.dir.text) { mutableStateOf<WorldSettings?>(null) }
    LaunchedEffect(world.dir.text) {
        loaded = withContext(Dispatchers.IO) { runCancellableCatching { WorldEdit.read(world.dir, strings) }.getOrNull() }
    }
    val initial = loaded
    if (initial == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(strings[UiText.SAVES_EDIT_READING_TITLE]) },
            text = { Text(strings.savesReadingFile(world.dir.child("level.dat").text)) },
            confirmButton = { TextButton(onClick = onDismiss) { Text(strings[UiText.MOD_KNOW]) } },
        )
        return
    }
    WorldEditForm(world = world, initial = initial, onDismiss = onDismiss, onConfirm = onConfirm)
}

@Composable
private fun WorldEditForm(
    world: WorldEntry,
    initial: WorldSettings,
    onDismiss: () -> Unit,
    onConfirm: (WorldSettings) -> Unit,
) {
    val strings = LocalUiStrings.current
    var name by remember(initial) { mutableStateOf(initial.levelName) }
    var gameType by remember(initial) { mutableStateOf(initial.gameType) }
    var difficulty by remember(initial) { mutableStateOf(initial.difficulty) }
    var hardcore by remember(initial) { mutableStateOf(initial.hardcore == true) }
    var allowCommands by remember(initial) { mutableStateOf(initial.allowCommands == true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.savesEditTitle(world.displayName)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings[UiText.SAVES_FIELD_NAME]) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    supportingText = {
                        Text(if (name.isBlank()) strings[UiText.SAVES_NAME_BLANK_HINT] else strings[UiText.SAVES_NAME_SET_HINT])
                    },
                )
                Text(strings[UiText.SAVES_FIELD_GAMETYPE], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                    WorldSettings.GAME_TYPES.forEach { type ->
                        FilterChip(
                            selected = gameType == type,
                            onClick = { gameType = type },
                            label = { Text(strings.savesGameTypeLabel(type) ?: type.toString()) },
                        )
                    }
                }
                Text(strings[UiText.SAVES_FIELD_DIFFICULTY], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                    WorldSettings.DIFFICULTIES.forEach { level ->
                        FilterChip(
                            selected = difficulty == level,
                            onClick = { difficulty = level },
                            label = { Text(strings.savesDifficultyLabel(level) ?: level.toString()) },
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = hardcore, onCheckedChange = { hardcore = it })
                    Column {
                        Text(strings[UiText.SAVES_HARDCORE_TITLE], style = MaterialTheme.typography.bodyMedium)
                        Text(strings[UiText.SAVES_HARDCORE_NOTE], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = allowCommands, onCheckedChange = { allowCommands = it })
                    Column {
                        Text(strings[UiText.SAVES_CHEATS_TITLE], style = MaterialTheme.typography.bodyMedium)
                        Text(strings[UiText.SAVES_CHEATS_NOTE], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(
                    strings[UiText.SAVES_SEED_NOTE],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        WorldSettings(
                            levelName = name,
                            gameType = gameType,
                            hardcore = hardcore,
                            difficulty = difficulty,
                            allowCommands = allowCommands,
                        ),
                    )
                },
            ) { Text(strings[UiText.DETAIL_SAVE]) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings[UiText.INSTANCE_CANCEL]) }
        },
    )
}

/**
 * 还原前问一句「用哪个名字」。
 *
 * 默认填备份里的世界名，但它是可改的：同名世界已经存在时，直接点「还原」
 * 要么覆盖玩家玩着的那个，要么静默失败，两种都糟。
 */
@Composable
private fun RestoreDialog(
    backup: WorldBackup,
    gameDir: FsPath,
    onDismiss: () -> Unit,
    onConfirm: (name: String, overwrite: Boolean) -> Unit,
) {
    val strings = LocalUiStrings.current
    var name by remember(backup.zip.text) { mutableStateOf(backup.name) }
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
                        Text(if (cleaned == name) strings[UiText.SAVES_RESTORE_NAME_SAME] else strings.savesRestoreCleanedName(cleaned))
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
    onLaunch: () -> Unit,
    onBackup: () -> Unit,
    onRepair: () -> Unit,
    onEdit: () -> Unit,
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
                    Spacer(Modifier.width(Space.SM))
                    Text(
                        strings[UiText.SAVES_UNKNOWN_META],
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
        TextButton(onClick = onLaunch, enabled = !busy && !world.broken) { Text(strings[UiText.SAVES_LAUNCH_WORLD]) }
        TextButton(onClick = onBackup, enabled = !busy) { Text(strings[UiText.SAVES_BACKUP_BUTTON]) }
        TextButton(onClick = onRepair, enabled = !busy) { Text(strings[UiText.SAVES_REPAIR_BTN]) }
        TextButton(onClick = onEdit, enabled = !busy && !world.broken) { Text(strings[UiText.SAVES_SETTINGS_BUTTON]) }
        TextButton(onClick = onDelete, enabled = !busy) { Text(strings[UiText.DETAIL_DELETE]) }
    }
}

/**
 * 世界图标：存在 icon.png 就显示，否则用一个方块占位。
 *
 * 图标是玩家在世界列表里认人的主要线索（缩略图是那个世界的第一幕），
 * 所以值得读出来 —— 读不出来就画个占位，不因为一张图让整页失败。
 */
@Composable
private fun WorldIcon(world: WorldEntry) {
    val file = world.iconFile
    // world.lastModified 当时间戳：世界里截了新图，缓存要跟着换。
    val bitmap = rememberIconBitmap(file?.toFile(), world.lastModified)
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

private fun formatTime(millis: Long, strings: UiStrings): String {
    if (millis <= 0L) return strings[UiText.SAVES_NO_RECORD]
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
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

/**
 * 存档动作的三态压成一句给人看的话。
 *
 * 抽出来是为了能被单测直接盯住：这三个分支以前散在 `try/catch` 里，取消和失败
 * 都会走 catch 变成同一句红字，而那段逻辑没有任何测试能触到。
 */
internal fun savesActionText(done: Outcome<String>, strings: UiStrings = UiStringsZhCn): String = when (done) {
    is Outcome.Ok -> done.value
    is Outcome.Failed -> describeFailure(done.reason.message, done.reason.hint)
    Outcome.Cancelled -> strings[UiText.SAVES_ACTION_CANCELLED]
}
