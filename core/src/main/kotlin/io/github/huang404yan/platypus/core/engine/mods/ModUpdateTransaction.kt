package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.GameDir
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.contract.mod.ModVersionFile
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.instanceDirectoryKey
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.github.huang404yan.platypus.core.engine.a4AttemptOrNull
import java.util.UUID

/** 一次模组更新：新包换个名字装上、旧包改名停用、写记录；任何一步失败都把盘上的改名退回去。 */
object ModUpdateTransaction {

    private const val STAGE_UPDATE = "mod-update"
    private const val STAGE_ROLLBACK = "mod-rollback"

    /** 新版不能和旧版同名，否则装上去就把旧包覆盖了，回滚也就没有旧包可用。 */
    fun installNameFor(file: ModVersionFile, oldFileName: String, modsDir: FsPath): String {
        fun occupied(name: String) = LocalFiles.exists(modsDir.child(name)) || LocalFiles.exists(modsDir.child(name + ".disabled"))
        val desired = file.fileName.substringAfterLast('/').substringAfterLast('\\').trim()
        if (desired.isNotEmpty() && desired != oldFileName && !occupied(desired)) return desired
        val base = oldFileName.removeSuffix(".jar").ifBlank { "mod" }
        val version = file.versionNumber.trim().replace(Regex("[^A-Za-z0-9._+-]"), "_").ifBlank { "new" }
        var name = base + "-" + version + ".jar"
        var index = 2
        while (name == oldFileName || occupied(name)) {
            name = base + "-" + version + "-" + index + ".jar"
            index++
        }
        return name
    }

    suspend fun installUpdate(
        flow: ModInstallFlow,
        gameDir: FsPath,
        old: ModUpdateResult,
        latest: ModVersionFile,
        title: String,
        instanceDir: String,
        historyFile: FsPath?,
        strings: UiStrings = UiStringsZhCn,
        nowMillis: () -> Long = { System.currentTimeMillis() },
        id: String = UUID.randomUUID().toString(),
    ): Outcome<ModUpdateRecord> = withContext(Dispatchers.IO) {
        val modsDir = ModScanner.modsDir(gameDir)
        val oldEntry = a4AttemptOrNull { ModScanner.describe(modsDir.child(old.fileName), true, strings) }
        val installName = installNameFor(latest, old.fileName, modsDir)
        val target = latest.copy(fileName = installName)
        val result = when (val done = flow.installFile(GameDir(gameDir.text), target)) {
            is Outcome.Ok -> done.value
            is Outcome.Failed -> return@withContext done
            Outcome.Cancelled -> return@withContext Outcome.Cancelled
        }
        val installed = result.present.firstOrNull()
            ?: return@withContext Outcome.Failed(
                FailureReason(
                    STAGE_UPDATE,
                    result.failed.firstOrNull()?.reason
                        ?: strings[UiText.MOD_INSTALL_FAILED] + installName,
                ),
            )
        val disabled = when (val done = ModFileOps.setEnabled(modsDir, old.fileName, false, strings)) {
            is Outcome.Ok -> done.value.name
            is Outcome.Failed -> {
                ModFileOps.delete(modsDir, installed.fileName, strings)
                return@withContext done
            }
            Outcome.Cancelled -> {
                ModFileOps.delete(modsDir, installed.fileName, strings)
                return@withContext Outcome.Cancelled
            }
        }
        val record = ModUpdateRecord(
            id = id,
            instanceDir = instanceDir,
            modId = oldEntry?.modId ?: old.lookup?.projectId,
            modName = oldEntry?.displayName?.takeIf { it.isNotBlank() } ?: oldEntry?.modId ?: title,
            fromVersion = oldEntry?.version?.takeIf { it.isNotBlank() } ?: old.currentVersion,
            toVersion = installed.version.takeIf { it.isNotBlank() } ?: latest.versionNumber,
            fromFile = old.fileName,
            toFile = installed.fileName,
            oldDisabledFile = disabled,
            updatedAtMillis = nowMillis(),
        )
        if (historyFile != null) {
            when (val saved = ModUpdateHistory.append(historyFile, record)) {
                is Outcome.Ok -> {}
                is Outcome.Failed -> {
                    undoUpdate(modsDir, installed.fileName, disabled, strings)
                    return@withContext saved
                }
                Outcome.Cancelled -> {
                    undoUpdate(modsDir, installed.fileName, disabled, strings)
                    return@withContext Outcome.Cancelled
                }
            }
        }
        Outcome.Ok(record)
    }

    suspend fun rollback(
        modsDir: FsPath,
        record: ModUpdateRecord,
        historyFile: FsPath?,
        strings: UiStrings = UiStringsZhCn,
        nowMillis: () -> Long = { System.currentTimeMillis() },
        instanceDir: String? = null,
    ): Outcome<ModUpdateRecord> = withContext(Dispatchers.IO) {
        if (record.rolledBack) {
            return@withContext Outcome.Failed(FailureReason(STAGE_ROLLBACK, strings.modRollbackAlreadyDone))
        }
        if (instanceDir != null && instanceDirectoryKey(record.instanceDir) != instanceDirectoryKey(instanceDir)) {
            return@withContext Outcome.Failed(FailureReason(STAGE_ROLLBACK, strings.modRollbackOtherInstance))
        }
        if (historyFile != null) {
            when (val loaded = ModUpdateHistory.loadOutcome(historyFile)) {
                is Outcome.Ok -> if (ModUpdateHistory.hasNewerUpdateToRollback(loaded.value, record)) {
                    return@withContext Outcome.Failed(FailureReason(STAGE_ROLLBACK, strings.modRollbackNewerUpdate))
                }
                is Outcome.Failed -> return@withContext loaded
                Outcome.Cancelled -> return@withContext Outcome.Cancelled
            }
        }
        val oldDisabled = record.oldDisabledFile?.takeIf { it.isNotBlank() }
            ?: return@withContext Outcome.Failed(
                FailureReason(STAGE_ROLLBACK, strings.modRollbackOldMissing(record.fromFile)),
            )
        if (!LocalFiles.isFile(modsDir.child(oldDisabled))) {
            return@withContext Outcome.Failed(
                FailureReason(STAGE_ROLLBACK, strings.modRollbackOldMissing(oldDisabled)),
            )
        }
        val newPresent = LocalFiles.isFile(modsDir.child(record.toFile))
        var newDisabled = ""
        var parked: FsPath? = null
        if (newPresent) {
            val safeId = record.id.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val archiveDir = ((historyFile?.parent ?: modsDir.parent)?.child("mod-updates-rolled-back")
                ?: return@withContext Outcome.Failed(FailureReason(STAGE_ROLLBACK, strings.modRollbackFailed("archive directory unavailable"))))
            val archiveFile = archiveDir.child(nowMillis().toString() + "-" + safeId).child(record.toFile)
            val archiveParent = archiveFile.parent
                ?: return@withContext Outcome.Failed(FailureReason(STAGE_ROLLBACK, "archive directory unavailable"))
            when (val made = LocalFiles.makeDirs(archiveParent)) {
                is Outcome.Ok -> {}
                is Outcome.Failed -> return@withContext made
                Outcome.Cancelled -> return@withContext Outcome.Cancelled
            }
            when (val done = ModFileOps.setEnabled(modsDir, record.toFile, false, strings)) {
                is Outcome.Ok -> newDisabled = done.value.name
                is Outcome.Failed -> return@withContext done
                Outcome.Cancelled -> return@withContext Outcome.Cancelled
            }
            when (val moved = LocalFiles.move(modsDir.child(newDisabled), archiveFile)) {
                is Outcome.Ok -> parked = archiveFile
                is Outcome.Failed -> {
                    ModFileOps.setEnabled(modsDir, newDisabled, true, strings)
                    return@withContext moved
                }
                Outcome.Cancelled -> {
                    ModFileOps.setEnabled(modsDir, newDisabled, true, strings)
                    return@withContext Outcome.Cancelled
                }
            }
        }
        val oldEnabled = when (val done = ModFileOps.setEnabled(modsDir, oldDisabled, true, strings)) {
            is Outcome.Ok -> done.value.name
            is Outcome.Failed -> {
                restoreParked(modsDir, parked, newDisabled, strings)
                return@withContext done
            }
            Outcome.Cancelled -> {
                restoreParked(modsDir, parked, newDisabled, strings)
                return@withContext Outcome.Cancelled
            }
        }
        if (historyFile == null) {
            return@withContext Outcome.Ok(record.copy(rolledBack = true, rolledBackAtMillis = nowMillis()))
        }
        when (val marked = ModUpdateHistory.markRolledBack(historyFile, record.id, nowMillis(), record.instanceDir)) {
            is Outcome.Ok -> Outcome.Ok(marked.value)
            is Outcome.Failed -> {
                undoRollback(modsDir, oldEnabled, parked, newDisabled, strings)
                marked
            }
            Outcome.Cancelled -> {
                undoRollback(modsDir, oldEnabled, parked, newDisabled, strings)
                Outcome.Cancelled
            }
        }
    }

    private fun undoUpdate(modsDir: FsPath, newFile: String, oldDisabledFile: String, strings: UiStrings) {
        ModFileOps.setEnabled(modsDir, oldDisabledFile, true, strings)
        ModFileOps.delete(modsDir, newFile, strings)
    }

    private fun restoreParked(modsDir: FsPath, parked: FsPath?, newDisabledFile: String, strings: UiStrings) {
        if (parked == null || newDisabledFile.isEmpty()) return
        if (LocalFiles.isFile(parked) && LocalFiles.move(parked, modsDir.child(newDisabledFile)) is Outcome.Ok) {
            ModFileOps.setEnabled(modsDir, newDisabledFile, true, strings)
        }
    }

    private fun undoRollback(modsDir: FsPath, oldEnabledFile: String, parked: FsPath?, newDisabledFile: String, strings: UiStrings) {
        if (ModFileOps.setEnabled(modsDir, oldEnabledFile, false, strings) !is Outcome.Ok) return
        restoreParked(modsDir, parked, newDisabledFile, strings)
    }
}
