package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.component.ComponentInventories
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.mods.InstanceMods
import io.github.huang404yan.platypus.core.engine.mods.InstanceModsSnapshot
import io.github.huang404yan.platypus.core.engine.mods.LegacyAdoptResult
import io.github.huang404yan.platypus.core.engine.mods.ModConflict
import io.github.huang404yan.platypus.core.engine.mods.ModConflictChecker
import io.github.huang404yan.platypus.core.engine.mods.ModConflictDisableOption
import io.github.huang404yan.platypus.core.engine.mods.ModConflictReport
import io.github.huang404yan.platypus.core.engine.mods.ModEntry
import io.github.huang404yan.platypus.core.engine.mods.ModFileOps
import io.github.huang404yan.platypus.core.engine.mods.ModCompatibility
import io.github.huang404yan.platypus.core.engine.mods.ModCompatibilityIssue
import io.github.huang404yan.platypus.core.engine.mods.ModCompatibilityIssueKind
import io.github.huang404yan.platypus.core.engine.mods.ModInstallFlow
import io.github.huang404yan.platypus.core.engine.mods.ModScanner
import io.github.huang404yan.platypus.core.engine.mods.ModQuickFix
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateChecker
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateHistory
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateRecord
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateResult
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateTransaction
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date

/**
 * 「这个版本装了什么模组」——启停、删除、检查更新、查冲突、搬隔离前的旧模组。
 *
 * 这块原来在「下载 → Mod」的「已装」分栏里，和搜索下载挤在同一页。现在下载页只负责
 * 「搜一个装进来」，装完之后的管理动作跟着具体实例走，落在这里：用户是从某个版本的
 * 「版本设置」点进来的，看到的清单天然就是这个实例的，不用再挑一遍实例。
 *
 * 布局上不再用 `weight(1f)` 把清单撑满：详情页右栏本身是一个 `verticalScroll` 的
 * Column，没有可分配的剩余高度。这里把条目直接铺开，跟着整页一起滚。
 */
@Composable
internal fun InstalledModsSection(
    instance: Instance,
    onOpenDownload: () -> Unit,
    modifier: Modifier = Modifier,
    historyFile: FsPath? = null,
) {
    val strings = LocalUiStrings.current
    val scope = rememberCoroutineScope()
    /** 装单份文件走的流程（只装、不查版本：更新这条路上版本早定好了）。 */
    val downloadPrefs = LocalDownloadPreferences.current
    val flow = remember(downloadPrefs) { ModInstallFlow(downloadPrefs) }
    /** 这个实例实际读写的游戏目录：关掉版本隔离时是游戏根目录那份 mods/。 */
    val baseDir = remember(instance.directory, instance.isolated) { InstanceLayouts.of(instance).gameDir }
    val gameVersion = instance.gameVersion
    val loader = instance.loader.takeIf { it != LoaderKind.VANILLA && it != LoaderKind.OTHER } ?: LoaderKind.FABRIC

    var snapshot by remember { mutableStateOf<InstanceModsSnapshot?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var adoptNotice by remember { mutableStateOf("") }
    var opNotice by remember { mutableStateOf("") }
    var opError by remember { mutableStateOf("") }
    var updates by remember { mutableStateOf<List<ModUpdateResult>>(emptyList()) }
    var checkingUpdates by remember { mutableStateOf(false) }
    var updateCheckGeneration by remember { mutableStateOf(0) }
    var updateProgress by remember { mutableStateOf("") }
    var updateError by remember { mutableStateOf("") }
    var updatingFile by remember { mutableStateOf("") }
    var operationTarget by remember { mutableStateOf("") }
    var batchFinished by remember { mutableStateOf(0) }
    var batchTotal by remember { mutableStateOf(0) }
    var history by remember(instance.directory) { mutableStateOf<List<ModUpdateRecord>>(emptyList()) }
    var predictingUpdate by remember { mutableStateOf(false) }
    var pendingUpdates by remember(instance.directory) { mutableStateOf<List<ModUpdateResult>?>(null) }
    var pendingIssues by remember { mutableStateOf<List<ModCompatibilityIssue>>(emptyList()) }
    var rollingBackId by remember { mutableStateOf("") }
    var conflictReport by remember { mutableStateOf<ModConflictReport?>(null) }
    var checkingConflicts by remember { mutableStateOf(false) }
    var conflictProgress by remember { mutableStateOf("") }
    var conflictError by remember { mutableStateOf("") }
    var fixingConflict by remember { mutableStateOf(false) }

    // 冲突卡片的「展开全部」状态放在这一层：卡片重绘时不该把用户刚展开的又收回去
    var showAllConflicts by remember { mutableStateOf(false) }
    // 多选更新：平时看不见，点「多选更新」才出来。重置 key 与 [instance] 绑在一起，
    // 换实例时它自己就清掉了。
    var pickMode by remember(instance.directory) { mutableStateOf(false) }
    var pickedFiles by remember(instance.directory) { mutableStateOf<Set<String>>(emptySet()) }

    suspend fun rescan() {
        scanning = true
        try {
            snapshot = withContext(Dispatchers.IO) {
                a2AttemptOrNull { InstanceMods.scan(instance, strings) }
            }
        } finally {
            scanning = false
        }
        // 文件集合变了（装/删/停用），上轮冲突结论就过期了：留着会指着已经删掉的模组说冲突
        conflictReport = null
        conflictProgress = ""
    }

    suspend fun loadHistory() {
        history = if (historyFile == null) {
            emptyList()
        } else {
            withContext(Dispatchers.IO) {
                when (val loaded = ModUpdateHistory.loadOutcome(historyFile, instance.directory)) {
                    is Outcome.Ok -> loaded.value
                    is Outcome.Failed -> {
                        opError = strings.modHistoryLoadFailed(loaded.reason.message)
                        emptyList()
                    }
                    Outcome.Cancelled -> emptyList()
                }
            }
        }
    }

    LaunchedEffect(instance.directory) {
        rescan()
    }

    suspend fun adoptLegacy() {
        adoptNotice = ""
        val result: LegacyAdoptResult? = withContext(Dispatchers.IO) {
            a2AttemptOrElse({ InstanceMods.adoptLegacy(instance, strings = strings) }) { e ->
                adoptNotice = strings.failureLine(strings[UiText.MOD_ADOPT_FAILED], e.message ?: e.toString())
                null
            }
        }
        if (result != null) {
            adoptNotice = strings.modAdoptSummary(result.copied.size, result.skipped.size, result.failed.size)
            rescan()
        }
    }

    /**
     * 启用 / 停用：改的是文件名（.jar ↔ .jar.disabled），不是某个配置文件。
     *
     * 沿用 MC 生态的老规矩：游戏只认看得见的 .jar，所以停用就是改个名。好处是用户从
     * 资源管理器里也能看到、也能改回来，不依赖启动器的私有状态。
     */
    suspend fun setEnabled(entry: ModEntry, enabled: Boolean) {
        opNotice = ""
        opError = ""
        when (val done = withContext(Dispatchers.IO) {
            ModFileOps.setEnabled(ModScanner.modsDir(baseDir), entry.fileName, enabled, strings)
        }) {
            is Outcome.Ok -> {
                opNotice = strings.packToggled(done.value.name, enabled)
                // 停用/启用会换文件名，旧的选择与更新记录都对不上了，重新扫一遍最省事
                rescan()
            }
            is Outcome.Failed -> opError = done.reason.message
            Outcome.Cancelled -> Unit
        }
    }

    /** 冲突卡上的「停用其中一侧」：与清单里的启停同一条改名规则，成功后重扫让旧冲突结论失效。 */
    suspend fun disableConflictMod(option: ModConflictDisableOption) {
        if (fixingConflict) return
        fixingConflict = true
        opNotice = ""
        opError = ""
        try {
            when (val done = withContext(Dispatchers.IO) {
                ModQuickFix.disableConflict(ModScanner.modsDir(baseDir), option, strings)
            }) {
                is Outcome.Ok -> {
                    opNotice = strings.packToggled(done.value.name, false)
                    showAllConflicts = false
                    rescan()
                }
                is Outcome.Failed -> opError = strings.modConflictDisableFailed(option.title, done.reason.message)
                Outcome.Cancelled -> Unit
            }
        } finally {
            fixingConflict = false
        }
    }

    suspend fun deleteMod(entry: ModEntry) {
        opNotice = ""
        opError = ""
        when (val done = withContext(Dispatchers.IO) {
            ModFileOps.delete(ModScanner.modsDir(baseDir), entry.fileName, strings)
        }) {
            is Outcome.Ok -> {
                opNotice = if (done.value) strings.deletedFile(entry.fileName) else strings.fileAlreadyGone(entry.fileName)
                updates = updates.filterNot { it.fileName == entry.fileName }
                rescan()
            }
            is Outcome.Failed -> opError = done.reason.message
            Outcome.Cancelled -> Unit
        }
    }

    /** 检查更新：全部模组一批问 Modrinth，按四类结论回填。 */
    suspend fun checkUpdates() {
        if (gameVersion.isBlank()) {
            updateError = strings[UiText.MOD_NO_GAME_VERSION]
            return
        }
        val generation = ++updateCheckGeneration
        checkingUpdates = true
        updateError = ""
        updateProgress = ""
        try {
            val done = withContext(Dispatchers.IO) {
                ModUpdateChecker.check(
                    modsDir = ModScanner.modsDir(baseDir),
                    gameVersion = gameVersion.trim().ifBlank { null },
                    loader = loader,
                    strings = strings,
                    concurrency = downloadPrefs.effectiveConnections(),
                ) { if (generation == updateCheckGeneration) updateProgress = it }
            }
            if (generation != updateCheckGeneration) return
            when (done) {
                is Outcome.Ok -> {
                    val found = done.value
                    updates = found
                    val outdated = found.count { it.status == ModUpdateStatus.OUTDATED }
                    updateProgress = if (found.isEmpty()) {
                        strings[UiText.MOD_NOTHING_TO_CHECK]
                    } else {
                        strings.modUpdateCountDone(found.size, outdated)
                    }
                }
                is Outcome.Failed -> {
                    updates = emptyList()
                    updateProgress = ""
                    updateError = done.reason.message
                }
                Outcome.Cancelled -> Unit
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (generation == updateCheckGeneration) {
                updates = emptyList()
                updateError = e.message ?: e.toString()
            }
        } finally {
            if (generation == updateCheckGeneration) checkingUpdates = false
        }
    }

    /**
     * 查「已装模组之间有没有互相声明不兼容」。
     *
     * 只用 Modrinth 的 dependency_type = incompatible 这一条线索，不替作者做判断：
     * 有些声明是「功能重复」，两个都装着不一定崩；有些是真的抢同一个 mixin 目标，装了就黑屏。
     * 所以结论一律按「作者声明不兼容」来说，并区分「两个都装着」与「只是被点名」。
     */
    suspend fun checkConflicts() {
        checkingConflicts = true
        conflictError = ""
        conflictProgress = ""
        try {
            val report = withContext(Dispatchers.IO) {
                ModConflictChecker.check(ModScanner.modsDir(baseDir), strings) { conflictProgress = it }
            }
            conflictReport = report
            conflictProgress = when {
                report.scanned == 0 -> strings[UiText.MOD_CONFLICT_NOTHING]
                report.presentConflicts.isNotEmpty() -> strings.modConflictFound(report.presentConflicts.size)
                report.conflicts.isNotEmpty() -> strings[UiText.MOD_CONFLICT_POTENTIAL_ONLY]
                else -> strings.modConflictScanned(report.scanned, report.recognized)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            conflictReport = null
            conflictError = e.message ?: e.toString()
        } finally {
            checkingConflicts = false
        }
    }

    /** 把一条 OUTDATED 换成新版本。旧版停用并记进历史，更新失败会撤销本次写入。 */
    suspend fun updateOne(result: ModUpdateResult) {
        val latest = result.latest ?: return
        if (updatingFile.isNotBlank() || predictingUpdate || rollingBackId.isNotBlank() || checkingUpdates) return
        updatingFile = result.fileName
        operationTarget = result.project?.title ?: result.title
        opNotice = ""
        opError = ""
        try {
            val outcome = withContext(Dispatchers.IO) {
                ModUpdateTransaction.installUpdate(
                    flow = flow,
                    gameDir = baseDir,
                    old = result,
                    latest = latest,
                    title = result.project?.title ?: result.title,
                    instanceDir = instance.directory,
                    historyFile = historyFile,
                    strings = strings,
                )
            }
            when (outcome) {
                is Outcome.Ok -> {
                    val record = outcome.value
                    val note = record.oldDisabledFile?.let { strings.modOldDisabled(it) }.orEmpty()
                    opNotice = strings.modUpdated(record.toVersion, record.toFile, note)
                    updates = updates.filterNot { it.fileName == result.fileName }
                    pickedFiles = pickedFiles - result.fileName
                    rescan()
                    loadHistory()
                }
                is Outcome.Failed -> {
                    val label = if (outcome.reason.stage == "rename") {
                        strings[UiText.MOD_OLD_NOT_DISABLED]
                    } else {
                        strings[UiText.MOD_INSTALL_FAILED]
                    }
                    opError = strings.failureLine(label, outcome.reason.message)
                    rescan()
                    loadHistory()
                }
                Outcome.Cancelled -> {
                    rescan()
                    loadHistory()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            opError = strings.failureLine(strings[UiText.MOD_UPDATE_FAILED], e.message ?: e.toString())
            rescan()
            loadHistory()
        } finally {
            updatingFile = ""
            operationTarget = ""
        }
    }

    /**
     * 批量更新：把勾上的那些一次性换成新版本。
     *
     * 单个失败不中断其余（作者撤了某个版本不该让另外九个白等），失败项报在 opError 里。
     * 每条更新都走同一个事务，成功一条就有一条自己的回滚记录。
     */
    suspend fun updateMany(targets: List<ModUpdateResult>) {
        if (targets.isEmpty()) {
            opError = strings[UiText.MOD_NOTHING_PICKED]
            return
        }
        if (updatingFile.isNotBlank() || predictingUpdate || rollingBackId.isNotBlank() || checkingUpdates) return
        updatingFile = "*"
        batchFinished = 0
        batchTotal = targets.size
        opNotice = ""
        opError = ""
        val failed = mutableListOf<String>()
        val succeeded = mutableListOf<String>()
        var done = 0
        try {
            for (result in targets) {
                val latest = result.latest ?: continue
                val outcome = try {
                    withContext(Dispatchers.IO) {
                        ModUpdateTransaction.installUpdate(
                            flow = flow,
                            gameDir = baseDir,
                            old = result,
                            latest = latest,
                            title = result.project?.title ?: result.title,
                            instanceDir = instance.directory,
                            historyFile = historyFile,
                            strings = strings,
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed += strings.modBatchItemFailed(result.fileName, e.message ?: strings[UiText.MOD_ONE_FAILED])
                    batchFinished++
                    continue
                }
                when (outcome) {
                    is Outcome.Ok -> {
                        done++
                        succeeded += result.fileName
                    }
                    is Outcome.Failed ->
                        failed += strings.modBatchItemFailed(result.fileName, outcome.reason.message)
                    Outcome.Cancelled -> throw CancellationException(strings[UiText.MOD_INSTALL_CANCELLED])
                }
                batchFinished++
            }
            opNotice = strings.modBatchDone(done, failed.size)
            if (failed.isNotEmpty()) {
                opError = strings[UiText.MOD_BATCH_LIST_FAILED] + " " + failed.joinToString(strings.listSeparator())
            }
            updates = updates.filterNot { it.fileName in succeeded }
            pickedFiles = pickedFiles - succeeded.toSet()
            rescan()
            loadHistory()
        } catch (e: CancellationException) {
            rescan()
            loadHistory()
            throw e
        } catch (e: Exception) {
            opError = strings.failureLine(strings[UiText.MOD_BATCH_FAILED], e.message ?: e.toString())
            rescan()
            loadHistory()
        } finally {
            updatingFile = ""
            batchFinished = 0
            batchTotal = 0
        }
    }

    /** 先查已装模组对目标新版的版本约束；有风险就弹确认框，不直接覆盖。 */
    suspend fun requestUpdate(targets: List<ModUpdateResult>) {
        if (targets.isEmpty()) {
            opError = strings[UiText.MOD_NOTHING_PICKED]
            return
        }
        if (predictingUpdate || updatingFile.isNotBlank() || rollingBackId.isNotBlank() || checkingUpdates) return
        predictingUpdate = true
        opNotice = ""
        opError = ""
        try {
            val modsDir = ModScanner.modsDir(baseDir)
            val issues = withContext(Dispatchers.IO) {
                targets.flatMap { result ->
                    val latest = result.latest ?: return@flatMap emptyList()
                    a2AttemptOrNull {
                        ModCompatibility.predictUpdate(modsDir, result.fileName, latest.versionNumber).issues
                    } ?: emptyList()
                }
            }
            if (issues.isEmpty()) {
                predictingUpdate = false
                if (targets.size == 1) updateOne(targets.single()) else updateMany(targets)
            } else {
                pendingIssues = issues
                pendingUpdates = targets
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            opError = strings.failureLine(strings[UiText.MOD_UPDATE_FAILED], e.message ?: e.toString())
        } finally {
            predictingUpdate = false
        }
    }

    suspend fun rollback(record: ModUpdateRecord) {
        if (!ModUpdateHistory.sameInstance(record.instanceDir, instance.directory)) return
        if (rollingBackId.isNotBlank() || updatingFile.isNotBlank() || predictingUpdate) return
        // 更新检查只是在读盘问网络；回滚先落盘，旧的检查结果作废，不再挡着回滚按钮。
        updateCheckGeneration++
        checkingUpdates = false
        updateProgress = ""
        rollingBackId = record.id
        opNotice = ""
        opError = ""
        try {
            val outcome = withContext(Dispatchers.IO) {
                ModUpdateTransaction.rollback(
                    modsDir = ModScanner.modsDir(baseDir),
                    record = record,
                    historyFile = historyFile,
                    strings = strings,
                    instanceDir = instance.directory,
                )
            }
            when (outcome) {
                is Outcome.Ok -> {
                    opNotice = strings.modRollbackDone(outcome.value.modName, outcome.value.fromVersion)
                    rescan()
                    loadHistory()
                }
                is Outcome.Failed -> {
                    opError = strings.modRollbackFailed(outcome.reason.message)
                    rescan()
                    loadHistory()
                }
                Outcome.Cancelled -> {
                    rescan()
                    loadHistory()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            opError = strings.modRollbackFailed(e.message ?: e.toString())
            rescan()
            loadHistory()
        } finally {
            rollingBackId = ""
        }
    }

    LaunchedEffect(instance.directory, historyFile) { loadHistory() }

    val outdated = updates.filter { it.status == ModUpdateStatus.OUTDATED && it.latest != null }
    val outdatedCount = outdated.size
    val busy = updatingFile.isNotBlank() || predictingUpdate || rollingBackId.isNotBlank() || checkingUpdates
    val rollbackBusy = updatingFile.isNotBlank() || predictingUpdate || rollingBackId.isNotBlank()
    val hiddenBackups = ModUpdateHistory.hiddenRollbackBackups(history)
    val visibleEnabledCount = snapshot?.scan?.mods?.count { it.fileName !in hiddenBackups } ?: 0
    val visibleDisabledCount = snapshot?.scan?.disabled?.count { it.fileName !in hiddenBackups } ?: 0
    val rollingRecord = history.firstOrNull { it.id == rollingBackId }
    val operationText = when {
        rollingBackId.isNotBlank() -> strings.modOperationRollingBack(rollingRecord?.modName ?: "")
        updatingFile == "*" -> strings.modOperationBatch(batchFinished, batchTotal)
        updatingFile.isNotBlank() -> strings.modOperationUpdating(operationTarget)
        predictingUpdate -> strings.modOperationPredicting
        checkingUpdates -> listOf(strings[UiText.MOD_UPDATE_CHECKING], updateProgress).filter { it.isNotBlank() }.joinToString(" ")
        else -> ""
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
        Text(
            when {
                snapshot == null ->
                    strings[if (scanning) UiText.MOD_SCANNING else UiText.MOD_NOT_SCANNED_YET]
                snapshot!!.scan.exists -> strings.modCountLine(
                    visibleEnabledCount + visibleDisabledCount,
                    visibleEnabledCount,
                    visibleDisabledCount,
                )
                else -> strings[UiText.MOD_NO_MODS_DIR]
            },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.MD),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            OutlinedButton(onClick = { scope.launch { checkUpdates() } }, enabled = !checkingUpdates && snapshot != null && !busy) {
                Text(strings[if (checkingUpdates) UiText.MOD_UPDATE_CHECKING else UiText.MOD_CHECK_UPDATES])
            }
            // 多选更新只在真查出可更新的东西时出现：平时这一行已经四个按钮，再多一个就是纯噪音。
            if (outdatedCount > 0) {
                OutlinedButton(
                    onClick = {
                        pickMode = !pickMode
                        if (!pickMode) pickedFiles = emptySet()
                    },
                    enabled = !busy,
                ) {
                    Text(strings[if (pickMode) UiText.MOD_EXIT_PICK else UiText.MOD_PICK_UPDATES])
                }
            }
            OutlinedButton(onClick = { scope.launch { checkConflicts() } }, enabled = !checkingConflicts && snapshot != null) {
                Text(strings[if (checkingConflicts) UiText.MOD_CONFLICT_CHECKING else UiText.MOD_CHECK_CONFLICTS])
            }
            OutlinedButton(onClick = onOpenDownload) { Text(strings[UiText.MOD_GO_DOWNLOAD]) }
            OutlinedButton(onClick = { scope.launch { rescan() } }) { Text(strings[UiText.MOD_RESCAN]) }
        }
        if (pickMode) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    strings.modPickedLine(pickedFiles.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = {
                        // 「全选」只选真的能更新的：把 75 个都勾上再一个个跳过，看着像坏了
                        val updatable = updates.filter {
                            it.status == ModUpdateStatus.OUTDATED && it.latest != null
                        }.map { it.fileName }.toSet()
                        pickedFiles = if (pickedFiles.containsAll(updatable)) emptySet() else updatable
                    },
                    enabled = !busy,
                ) {
                    Text(
                        strings[if (pickedFiles.containsAll(outdated.map { it.fileName })) UiText.MOD_UNPICK_ALL else UiText.MOD_PICK_ALL],
                    )
                }
                Button(
                    onClick = { scope.launch { requestUpdate(outdated.filter { it.fileName in pickedFiles }) } },
                    enabled = pickedFiles.isNotEmpty() && !busy,
                ) {
                    Text(
                        if (updatingFile == "*") strings[UiText.MOD_UPDATING] else strings.modUpdateSelected(pickedFiles.size),
                    )
                }
            }
        }
        snapshot?.let {
            Text(
                it.modsDir.text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            it.scan.warnings.forEach { warning -> ModHint(warning) }
        }

        if (adoptNotice.isNotBlank()) ModHint(adoptNotice)
        if (opNotice.isNotBlank()) ModHint(opNotice)
        if (opError.isNotBlank()) ModHint(opError, error = true)
        if (operationText.isNotBlank()) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                Text(
                    operationText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (updatingFile == "*" && batchTotal > 0) {
                    LinearProgressIndicator(
                        progress = { batchFinished.toFloat() / batchTotal.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxWidth().semantics {
                            contentDescription = AccessibleNames.progress(operationText, strings)
                        },
                    )
                } else {
                    LinearProgressIndicator(
                        Modifier.fillMaxWidth().semantics {
                            contentDescription = AccessibleNames.progress(operationText, strings)
                        },
                    )
                }
            }
        }
        if (!checkingUpdates && !rollingBackId.isNotBlank() && !updatingFile.isNotBlank() && !predictingUpdate && (updateProgress.isNotBlank() || updateError.isNotBlank())) {
            ModHint(
                if (updateError.isNotBlank()) {
                    strings.failureLine(strings[UiText.MOD_UPDATE_FAILED], updateError)
                } else {
                    updateProgress
                },
                error = updateError.isNotBlank(),
            )
        }
        if (conflictError.isNotBlank()) {
            ModHint(strings.failureLine(strings[UiText.MOD_CONFLICT_FAILED], conflictError), error = true)
        } else if (conflictProgress.isNotBlank()) {
            ModHint(conflictProgress)
        }
        if (conflictReport != null) {
            ConflictCard(
                report = conflictReport!!,
                expanded = showAllConflicts,
                busy = fixingConflict,
                onToggleExpanded = { showAllConflicts = !showAllConflicts },
                onDisable = { option -> scope.launch { disableConflictMod(option) } },
                onDismiss = {
                    showAllConflicts = false
                    conflictReport = null
                    conflictProgress = ""
                },
            )
        }
        if (history.isNotEmpty()) {
            ModHistoryCard(
                history = history,
                busy = rollbackBusy,
                rollingBackId = rollingBackId,
                onRollback = { record -> scope.launch { rollback(record) } },
            )
        }
        snapshot?.takeIf { it.hasLegacy }?.let {
            LegacyModsRow(snapshot = it, onAdopt = { scope.launch { adoptLegacy() } })
        }

        // 停用的模组单独归一段（2026-11-16 用户报：停用后掉到列表最下面，滚到底才找得回来）。
        // 以前是 scan.mods + scan.disabled 直接拼成一条长列表，停用项天然沉底；现在拆成
        // 「已停用 N 个」分组 + 启用列表，而且分组放在启用列表**上面** —— 停用项通常只有
        // 几个、又正是用户回来要找的那几个，压在一百多个启用模组下面等于没做。
        val enabledMods = ModUpdateHistory.prioritizeUpdatable(
            snapshot?.scan?.mods.orEmpty().filterNot { it.fileName in hiddenBackups },
            updates,
        )
        val disabledMods = ModUpdateHistory.prioritizeUpdatable(
            snapshot?.scan?.disabled.orEmpty().filterNot { it.fileName in hiddenBackups },
            updates,
        )
        val conflictFiles = conflictReport?.let(ModConflictChecker::involvedFiles).orEmpty()
        if (enabledMods.isEmpty() && disabledMods.isEmpty()) {
            ModHint(
                when {
                    snapshot == null -> strings[UiText.MOD_SCANNING]
                    else -> strings[UiText.MOD_EMPTY_HINT]
                },
            )
        } else {
            val updateByFile = updates.associateBy { it.fileName }
            val onPick: (String) -> Unit = { fileName ->
                pickedFiles = if (fileName in pickedFiles) pickedFiles - fileName else pickedFiles + fileName
            }
            if (disabledMods.isNotEmpty()) {
                DisabledModsGroup(
                    entries = disabledMods,
                    updateByFile = updateByFile,
                    conflictFiles = conflictFiles,
                    busy = busy,
                    updatingFile = updatingFile,
                    pickMode = pickMode,
                    pickedFiles = pickedFiles,
                    onTogglePicked = onPick,
                    onToggleEnabled = { entry, enabled -> scope.launch { setEnabled(entry, enabled) } },
                    onDelete = { entry -> scope.launch { deleteMod(entry) } },
                    onUpdate = { result -> scope.launch { requestUpdate(listOf(result)) } },
                )
            }
            if (enabledMods.isNotEmpty()) {
                if (disabledMods.isNotEmpty()) {
                    Text(
                        strings.modEnabledHeader(enabledMods.size),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                ModList(
                    entries = enabledMods,
                    updateByFile = updateByFile,
                    conflictFiles = conflictFiles,
                    busy = busy,
                    updatingFile = updatingFile,
                    pickMode = pickMode,
                    pickedFiles = pickedFiles,
                    onTogglePicked = onPick,
                    onToggleEnabled = { entry, enabled -> scope.launch { setEnabled(entry, enabled) } },
                    onDelete = { entry -> scope.launch { deleteMod(entry) } },
                    onUpdate = { result -> scope.launch { requestUpdate(listOf(result)) } },
                )
            } else {
                ModHint(strings[UiText.MOD_ALL_DISABLED_HINT])
            }
        }
    }

    pendingUpdates?.let { targets ->
        AlertDialog(
            onDismissRequest = {
                pendingUpdates = null
                pendingIssues = emptyList()
            },
            title = { Text(strings.modUpdateCompatibilityTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                    Text(strings.modUpdateCompatibilityBody)
                    pendingIssues.forEach { issue ->
                        Text(
                            modCompatibilityIssueText(strings, issue, forCandidate = true),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingUpdates = null
                        pendingIssues = emptyList()
                        scope.launch {
                            if (targets.size == 1) updateOne(targets.single()) else updateMany(targets)
                        }
                    },
                ) { Text(strings.modUpdateAnyway) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingUpdates = null
                        pendingIssues = emptyList()
                    },
                ) { Text(strings[UiText.INSTANCE_CANCEL]) }
            },
        )
    }
}

/** 共享 mods/ 里还有隔离前留下的模组时，提示一行并给一个「搬进这个实例」。 */
@Composable
private fun LegacyModsRow(snapshot: InstanceModsSnapshot, onAdopt: () -> Unit) {
    val strings = LocalUiStrings.current
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
            Text(
                strings.modLegacyCount(snapshot.legacyCount),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                strings.modLegacyDir(snapshot.legacyModsDir.text),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    strings[UiText.MOD_LEGACY_NOTE],
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = onAdopt) { Text(strings[UiText.MOD_ADOPT]) }
            }
        }
    }
}

/**
 * 一串模组条目。
 *
 * 2026-11-21 起渲染改用 [ComponentRow]（与资源包、光影、数据包同一套骨架），这里只负责
 * 把模组特有的三样东西接进去：多选勾选框（leading）、更新状态那一行（extraDetail）、
 * 「更新到 x」按钮（trailing）。以前这整段骨架在这里和 PacksPage 里各写了一遍，
 * 同样是「一条已装的东西」，两页的行高、图标大小、删除措辞都不一样。
 */
@Composable
private fun ModList(
    entries: List<ModEntry>,
    updateByFile: Map<String, ModUpdateResult>,
    conflictFiles: Set<String> = emptySet(),
    busy: Boolean,
    updatingFile: String,
    pickMode: Boolean,
    pickedFiles: Set<String>,
    onTogglePicked: (String) -> Unit,
    onToggleEnabled: (ModEntry, Boolean) -> Unit,
    onDelete: (ModEntry) -> Unit,
    onUpdate: (ModUpdateResult) -> Unit,
) {
    val strings = LocalUiStrings.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.MD)) {
        entries.forEach { entry ->
            val update = updateByFile[entry.fileName]
            // 多选只认真有新版可装的条目：勾上再一个个跳过，看着像坏了
            val canPick = update != null &&
                update.status == ModUpdateStatus.OUTDATED && update.latest != null
            // 折一次就够了：重组时 entry 没变就不必重建这个 data class
            val component = remember(entry, strings) { ComponentInventories.ofMod(entry, strings) }
            val updating = updatingFile == entry.fileName
            ComponentRow(
                component = component,
                highlighted = entry.fileName in conflictFiles,
                busy = busy,
                onToggleEnabled = { onToggleEnabled(entry, it) },
                onDelete = { onDelete(entry) },
                // 整行可点：日常模式下点条目就是启用/停用（用户要的「点一下关、再点一下开」），
                // 多选模式下点条目是加入/移出更新队列。里面的按钮自己会消费点击，不会误触。
                onClick = when {
                    pickMode && canPick -> ({ onTogglePicked(entry.fileName) })
                    pickMode -> null
                    else -> ({ onToggleEnabled(entry, !entry.enabled) })
                },
                leading = {
                    if (pickMode) {
                        Checkbox(
                            checked = entry.fileName in pickedFiles,
                            onCheckedChange = { if (canPick) onTogglePicked(entry.fileName) },
                            enabled = canPick,
                        )
                    }
                },
                hint = when {
                    pickMode && entry.fileName in pickedFiles -> strings[UiText.MOD_PICKED_IN_QUEUE]
                    pickMode -> strings[UiText.MOD_PICK_TO_QUEUE]
                    else -> null
                },
                extraDetail = listOfNotNull(
                    entry.loader?.let { loaderLabel(it, strings) },
                    update?.let {
                        when (it.status) {
                            ModUpdateStatus.UP_TO_DATE -> strings.modUpToDate(it.currentVersion)
                            ModUpdateStatus.NOT_ON_MODRINTH -> strings[UiText.MOD_UNKNOWN_ON_MODRINTH]
                            ModUpdateStatus.NO_COMPATIBLE_VERSION -> strings[UiText.MOD_NO_COMPATIBLE]
                            else -> null
                        }
                    },
                    update?.takeIf { it.status == ModUpdateStatus.OUTDATED }
                        ?.let { strings.modHasNew(it.latestVersion ?: "") },
                ),
                trailing = {
                    if (update != null && update.status == ModUpdateStatus.OUTDATED) {
                        OutlinedButton(onClick = { onUpdate(update) }, enabled = !busy) {
                            Text(
                                if (updating) {
                                    strings[UiText.MOD_UPDATING]
                                } else {
                                    strings.modUpdateTo(update.latestVersion ?: strings[UiText.MOD_NEW_VERSION])
                                },
                            )
                        }
                    }
                },
            )
        }
    }
}

/**
 * 「已停用」分组：单独一段、摆在启用列表**上面**、默认摊开。
 *
 * 2026-11-16 用户报：停用的是 `scan.disabled`，以前跟启用的一起拼成一条长列表，于是天然沉底，
 * 一百多个模组里想把某个重新打开得滚到底。分组是对症的：停用的通常就几个，又正是回来要找的
 * 那几个，放在顶上第一眼就看见。收起按钮是给「停用几十个」的人留的，收起来后仍显示数量。
 */
@Composable
private fun DisabledModsGroup(
    entries: List<ModEntry>,
    updateByFile: Map<String, ModUpdateResult>,
    conflictFiles: Set<String> = emptySet(),
    busy: Boolean,
    updatingFile: String,
    pickMode: Boolean,
    pickedFiles: Set<String>,
    onTogglePicked: (String) -> Unit,
    onToggleEnabled: (ModEntry, Boolean) -> Unit,
    onDelete: (ModEntry) -> Unit,
    onUpdate: (ModUpdateResult) -> Unit,
) {
    val strings = LocalUiStrings.current
    var expanded by remember { mutableStateOf(true) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    strings.modDisabledHeader(entries.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { expanded = !expanded }) {
                    Text(strings[if (expanded) UiText.MOD_COLLAPSE else UiText.MOD_EXPAND])
                }
            }
            Text(
                strings[UiText.MOD_DISABLED_EXPLAIN],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (expanded) {
                ModList(
                    entries = entries,
                    updateByFile = updateByFile,
                    conflictFiles = conflictFiles,
                    busy = busy,
                    updatingFile = updatingFile,
                    pickMode = pickMode,
                    pickedFiles = pickedFiles,
                    onTogglePicked = onTogglePicked,
                    onToggleEnabled = onToggleEnabled,
                    onDelete = onDelete,
                    onUpdate = onUpdate,
                )
            }
        }
    }
}


/**
 * 「作者声明这些不能共存」的卡片。
 *
 * 分两段写是刻意的：第一段是「现在就装着」的组合 —— 用户点一下就能处理；
 * 第二段是「作者提到但没装」的 —— 那是「别去装它」的预防性提醒，混在一起会把第一条压没了。
 *
 * 措辞一律是「作者声明不兼容」而不是「这两个一定崩」：Modrinth 上的 incompatible 有一半是
 * 「功能重复」，两个都装着往往只是白占内存。替用户下「你必崩」的结论是越权，也会误导排查。
 */
@Composable
private fun ConflictCard(
    report: ModConflictReport,
    expanded: Boolean,
    busy: Boolean,
    onToggleExpanded: () -> Unit,
    onDisable: (ModConflictDisableOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalUiStrings.current
    val present = report.presentConflicts
    val potential = report.potentialConflicts
    // 默认只列前 5 条：一屏塞十几个选项没人看，展开才给全部
    val limit = 5
    fun visible(list: List<ModConflict>): List<ModConflict> =
        if (expanded) list else list.take(limit)

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (present.isNotEmpty()) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
        ),
        border = if (present.isNotEmpty()) {
            androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.error)
        } else {
            null
        },
    ) {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
            Text(
                if (present.isEmpty()) {
                    strings[UiText.MOD_CONFLICT_NONE_TITLE]
                } else {
                    strings.modConflictTitle(present.size)
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = if (present.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
            )
            Text(
                strings[UiText.MOD_CONFLICT_SOURCE],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            visible(present).forEach { conflict ->
                Text(
                    strings.modConflictPresentLine(conflict.sourceTitle, conflict.otherLabel, conflict.mutual),
                    style = MaterialTheme.typography.labelSmall,
                )
                Text(
                    strings.modConflictFilesLine(conflict.sourceFile, conflict.otherFile),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val disableOptions = ModQuickFix.disableOptions(conflict)
                if (disableOptions.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                        disableOptions.forEach { option ->
                            TextButton(
                                onClick = { onDisable(option) },
                                enabled = !busy,
                            ) {
                                Text(strings.modConflictDisable(option.title))
                            }
                        }
                    }
                }
            }

            if (potential.isNotEmpty()) {
                Text(
                    strings.modConflictPotentialHeader(potential.size),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                visible(potential).forEach { conflict ->
                    Text(
                        strings.modConflictPotentialLine(conflict.sourceTitle, conflict.otherLabel),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (report.failures.isNotEmpty()) {
                Text(
                    strings.modConflictUnreadable(
                        report.failures.size,
                        report.failures.take(3).joinToString(strings.listSeparator()),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (report.recognized < report.scanned) {
                Text(
                    strings.modConflictUnrecognized(report.scanned - report.recognized),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                if (report.conflicts.size > limit) {
                    TextButton(onClick = onToggleExpanded) {
                        Text(strings.modConflictToggle(expanded, limit, report.conflicts.size))
                    }
                }
                Text("", modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(strings[UiText.MOD_KNOW]) }
            }
        }
    }
}

@Composable
private fun ModHistoryCard(
    history: List<ModUpdateRecord>,
    busy: Boolean,
    rollingBackId: String,
    onRollback: (ModUpdateRecord) -> Unit,
) {
    val strings = LocalUiStrings.current
    val timeFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm") }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(
            Modifier.fillMaxWidth().padding(Space.MD),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            Text(
                strings.modHistoryTitle,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
            )
            history.forEach { record ->
                val rolling = rollingBackId == record.id
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        strings.modHistoryEntry(
                            record.modName,
                            record.fromVersion,
                            record.toVersion,
                            timeFormat.format(Date(record.updatedAtMillis)),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f),
                    )
                    if (record.rolledBack) {
                        Text(
                            strings.modHistoryRolledBack,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (ModUpdateHistory.hasNewerUpdateToRollback(history, record)) {
                        Text(
                            strings.modRollbackNewerUpdate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        OutlinedButton(onClick = { onRollback(record) }, enabled = !busy) {
                            Text(if (rolling) strings.modRollingBack else strings.modRollbackButton)
                        }
                    }
                }
            }
        }
    }
}

/** 更新前只做可能性提示，用候选版本；启动前检查用已装版本。 */
internal fun modCompatibilityIssueText(
    strings: UiStrings,
    issue: ModCompatibilityIssue,
    forCandidate: Boolean = false,
): String = when (issue.kind) {
    ModCompatibilityIssueKind.MISSING_DEPENDENCY ->
        strings.modCompatibilityMissing(issue.requiredByTitle, issue.dependencyId)
    ModCompatibilityIssueKind.VERSION_MISMATCH -> if (forCandidate) {
        strings.modCompatibilityCandidate(
            issue.requiredByTitle,
            issue.dependencyId,
            issue.requiredRange,
            issue.installedVersion.orEmpty(),
        )
    } else {
        strings.modCompatibilityVersionMismatch(
            issue.requiredByTitle,
            issue.dependencyId,
            issue.requiredRange,
            issue.installedVersion.orEmpty(),
        )
    }
}
