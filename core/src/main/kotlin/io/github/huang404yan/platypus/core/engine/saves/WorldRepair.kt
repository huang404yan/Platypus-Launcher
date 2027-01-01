package io.github.huang404yan.platypus.core.engine.saves

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.repair.RepairProgress
import io.github.huang404yan.platypus.core.engine.repair.RepairStage
import io.github.huang404yan.platypus.core.engine.repair.reportRepairProgress
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import java.io.IOException

/** 诊断项的严重程度：ERROR 影响世界加载；WARNING 与 INFO 不影响 [WorldDiagnosis.healthy]。 */
enum class WorldIssueSeverity { ERROR, WARNING, INFO }

/** 一个世界问题的种类。给界面映射文案用，不在 core 里拼本地化字符串。 */
enum class WorldIssueKind {
    /** 世界目录不存在或不是目录。 */
    WORLD_DIR_MISSING,
    /** `level.dat` 不存在。 */
    LEVEL_DAT_MISSING,
    /** `level.dat` 存在但是 0 字节。 */
    LEVEL_DAT_EMPTY,
    /** `level.dat` 存在但 [LevelDat] 解析不出来（含缺 `Data` 层）。 */
    LEVEL_DAT_UNREADABLE,
    /** 主 `level.dat` 不可用、而 `level.dat_old` 有效；可由 [WorldRepair.repair] 自动恢复。 */
    LEVEL_DAT_OLD_USABLE,
    /** `level.dat_old` 存在但空/读不动/解析不了。只是警告——主档好着时不影响世界。 */
    LEVEL_DAT_OLD_UNUSABLE,
    /** 主世界 `region` 目录不存在，或里面一个 `*.mca` 都没有。 */
    REGION_MISSING,
    /** 主世界 `region` 下某个 `*.mca` 的 8KB 头损坏（截断、越界、扇区重叠等）。 */
    REGION_FILE_CORRUPT,
    /** `DIM-1` / `DIM1` 存在但里面没有 `level.dat`。仅警告。 */
    DIMENSION_LEVEL_DAT_MISSING,
    /** `DIM-1` / `DIM1` 的 `level.dat` 解析不了。仅警告。 */
    DIMENSION_LEVEL_DAT_UNREADABLE,
    /** `DIM-1` / `DIM1` 的 region 文件头损坏。仅警告。 */
    DIMENSION_REGION_FILE_CORRUPT,
}

/** 给界面看的下一步建议码。 */
enum class WorldFixHint {
    /** 用 `level.dat_old` 恢复 `level.dat`（[WorldRepair.repair] 会自动做）。 */
    RESTORE_LEVEL_DAT_FROM_OLD,
    /** 从 `platypus/saves-backup/` 的整世界备份还原。 */
    RESTORE_WORLD_FROM_BACKUP,
    /** 启动器修不了，交给外部工具（MCA Selector、Amulet 等）或别的存档工具处理。 */
    USE_EXTERNAL_TOOL,
}

/** 修复之后的结论；四个值互斥，见各条注释。 */
enum class WorldRepairStatus {
    /** 诊断时已经没有错误（可以有警告），这次没动盘。 */
    ALREADY_HEALTHY,
    /** 做完了能自动做的修复，修完不再有错误。 */
    REPAIRED,
    /** 做了能做的自动修复，但仍有修不了的错误留在 [WorldRepairReport.after] 里。 */
    PARTIALLY_REPAIRED,
    /** 有错误但没有任何能安全自动修的动作，这次一个字节都没动（例如主档与旧档都坏、region 损坏）。 */
    NOT_REPAIRABLE,
}

/** 修复时实际执行过的动作。 */
enum class WorldRepairActionKind {
    /** 用 `level.dat_old` 覆盖恢复 `level.dat`。 */
    RESTORE_LEVEL_DAT_FROM_OLD,
}

/**
 * 诊断出的一条问题。
 *
 * [path] 是相对世界目录的路径（`/` 分隔），界面可以自己拼完整路径；[detail] 是只给日志/排障看的
 * 机器可读细节（槽位号、越界扇区范围等），不要直接当文案显示。
 */
data class WorldIssue(
    val kind: WorldIssueKind,
    val severity: WorldIssueSeverity,
    val path: String = "",
    val detail: String = "",
    /** [WorldRepair.repair] 能否自动处理这一条。 */
    val autoRepairable: Boolean = false,
    val suggestions: List<WorldFixHint> = emptyList(),
)

/**
 * 一次只读诊断的结果。
 *
 * [healthy] 只看 ERROR：没有 ERROR 即健康，警告/提示不算。
 */
data class WorldDiagnosis(
    val worldDir: FsPath,
    val issues: List<WorldIssue> = emptyList(),
    val levelDatUsable: Boolean = false,
    val levelDatOldUsable: Boolean = false,
) {
    val errors: List<WorldIssue> get() = issues.filter { it.severity == WorldIssueSeverity.ERROR }
    val warnings: List<WorldIssue> get() = issues.filter { it.severity == WorldIssueSeverity.WARNING }
    val healthy: Boolean get() = errors.isEmpty()
    /** 有没有能自动修的问题。 */
    val canAutoRepair: Boolean get() = issues.any { it.autoRepairable }
    val repairableIssues: List<WorldIssue> get() = issues.filter { it.autoRepairable }
    /** 自动修复也处理不了、会留下来的 ERROR（例如 region 损坏）。 */
    val remainingAfterAutoRepair: List<WorldIssue> get() = errors.filter { !it.autoRepairable }
    val suggestions: List<WorldFixHint> get() = issues.flatMap { it.suggestions }.distinct()
}

/** 修复时实际做的一步。 */
data class WorldRepairAction(
    val kind: WorldRepairActionKind,
    val path: String,
    val source: String = "",
    val keptOriginalAs: String = "",
)

/**
 * 一次修复的报告：修复前后两份诊断、做过的动作、以及动手前自动留下的整世界备份。
 *
 * 调用方要区分「本来就好」「这次修好了」「修了一部分」「修不了」时看 [status]；
 * [ok] 只表示修复之后是否不再有 ERROR（[WorldRepairStatus.ALREADY_HEALTHY] 时也是 true）。
 */
data class WorldRepairReport(
    val worldDir: FsPath,
    val status: WorldRepairStatus,
    val before: WorldDiagnosis,
    val after: WorldDiagnosis,
    /** 动手前自动留下的整世界备份；没有执行自动备份（[status] 为 ALREADY_HEALTHY / NOT_REPAIRABLE）时为 null。 */
    val backup: WorldBackup? = null,
    val actions: List<WorldRepairAction> = emptyList(),
) {
    /** 这次修复之后是否不再有错误。 */
    val ok: Boolean get() = after.healthy
    /** 这次是否真的修复并且修完健康；本来就好（ALREADY_HEALTHY）时为 false。 */
    val fixed: Boolean get() = status == WorldRepairStatus.REPAIRED
    /** 这次是否动过盘。 */
    val changed: Boolean get() = actions.isNotEmpty()
    val remaining: List<WorldIssue> get() = after.errors
    val suggestions: List<WorldFixHint> get() = after.suggestions
}

/**
 * 存档（Minecraft 世界）的诊断与安全修复。
 *
 * 只读 [diagnose] 不写盘：查 `level.dat` / `level.dat_old`、主世界 `region` 下的 `*.mca` 头，
 * 以及存在的 `DIM-1` / `DIM1`（只当警告）。
 *
 * [repair] 只做一件写盘的事：主 `level.dat` 缺失、空或读不出来、而 `level.dat_old` 有效时，
 * 用旧档恢复主档。顺序固定为：诊断 → [Saves.backup] 整世界备份 → 备份成功后保留坏档为
 * `level.dat.broken`（只在没有旧 `.broken` 时写，绝不覆盖）→ 把旧档字节原子写回 `level.dat` → 复诊。
 * 备份失败（含被取消）就中止，盘上原有文件一个不动。
 *
 * region 文件缺失/损坏无法凭空重建，[repair] 不删不改也不假装修好，只在诊断里保留。
 * 主档与旧档都不可用时同样不做任何改动，返回 status = NOT_REPAIRABLE 的报告。
 *
 * 幂等：修好后再调一次，诊断已健康 → 不备份、不写盘，返回 ALREADY_HEALTHY。
 */
object WorldRepair {
    /** 游戏自己写的旧档名字。 */
    const val LEVEL_DAT_OLD_NAME: String = "level.dat_old"

    /** 恢复前把读不出来的主档原地留一份用的名字。 */
    const val BROKEN_LEVEL_NAME: String = "level.dat.broken"

    private const val REGION_DIR_NAME: String = "region"
    private const val REGION_HEADER_BYTES: Int = 8192
    private const val REGION_SECTOR_BYTES: Int = 4096
    private const val REGION_ENTRIES: Int = 1024
    private const val REGION_MIN_OFFSET_SECTORS: Long = 2L
    private val DIMENSIONS: List<String> = listOf("DIM-1", "DIM1")

    private enum class LevelState(val detail: String) {
        OK("ok"),
        MISSING("missing"),
        EMPTY("empty"),
        UNREADABLE("unreadable"),
    }

    /** 只读诊断一个世界目录，不写盘。 */
    fun diagnose(worldDir: FsPath, strings: UiStrings = UiStringsZhCn): WorldDiagnosis {
        val issues = ArrayList<WorldIssue>()
        if (!LocalFiles.isDirectory(worldDir)) {
            issues += WorldIssue(
                kind = WorldIssueKind.WORLD_DIR_MISSING,
                severity = WorldIssueSeverity.ERROR,
                detail = if (LocalFiles.exists(worldDir)) "not_a_directory" else "missing",
            )
            return WorldDiagnosis(worldDir = worldDir, issues = issues)
        }
        val levelFile = worldDir.child(LevelDat.FILE_NAME)
        val oldFile = worldDir.child(LEVEL_DAT_OLD_NAME)
        val oldPresent = LocalFiles.exists(oldFile)
        val oldUsable = oldPresent && LocalFiles.isFile(oldFile) && LevelDat.readFile(oldFile, strings) != null
        val levelState = levelState(levelFile, strings)
        val levelUsable = levelState == LevelState.OK
        if (!levelUsable) {
            val kind = when (levelState) {
                LevelState.MISSING -> WorldIssueKind.LEVEL_DAT_MISSING
                LevelState.EMPTY -> WorldIssueKind.LEVEL_DAT_EMPTY
                else -> WorldIssueKind.LEVEL_DAT_UNREADABLE
            }
            issues += WorldIssue(
                kind = kind,
                severity = WorldIssueSeverity.ERROR,
                path = LevelDat.FILE_NAME,
                detail = levelState.detail,
                autoRepairable = oldUsable,
                suggestions = if (oldUsable) {
                    listOf(WorldFixHint.RESTORE_LEVEL_DAT_FROM_OLD)
                } else {
                    listOf(WorldFixHint.RESTORE_WORLD_FROM_BACKUP, WorldFixHint.USE_EXTERNAL_TOOL)
                },
            )
        }
        if (oldPresent) {
            if (oldUsable) {
                // 主档好着时旧档可用是常态，不报；只有主档坏了它才是恢复来源。
                if (!levelUsable) {
                    issues += WorldIssue(
                        kind = WorldIssueKind.LEVEL_DAT_OLD_USABLE,
                        severity = WorldIssueSeverity.INFO,
                        path = LEVEL_DAT_OLD_NAME,
                        detail = "usable",
                        suggestions = listOf(WorldFixHint.RESTORE_LEVEL_DAT_FROM_OLD),
                    )
                }
            } else {
                issues += WorldIssue(
                    kind = WorldIssueKind.LEVEL_DAT_OLD_UNUSABLE,
                    severity = WorldIssueSeverity.WARNING,
                    path = LEVEL_DAT_OLD_NAME,
                    detail = if (LocalFiles.isFile(oldFile)) "unreadable" else "not_a_file",
                )
            }
        }
        collectRegionIssues(worldDir, issues)
        for (dim in DIMENSIONS) {
            val dimDir = worldDir.child(dim)
            if (!LocalFiles.isDirectory(dimDir)) continue
            val dimLevel = dimDir.child(LevelDat.FILE_NAME)
            val dimState = levelState(dimLevel, strings)
            if (dimState != LevelState.OK) {
                issues += WorldIssue(
                    kind = if (dimState == LevelState.MISSING) {
                        WorldIssueKind.DIMENSION_LEVEL_DAT_MISSING
                    } else {
                        WorldIssueKind.DIMENSION_LEVEL_DAT_UNREADABLE
                    },
                    severity = WorldIssueSeverity.WARNING,
                    path = dim + "/" + LevelDat.FILE_NAME,
                    detail = dimState.detail,
                )
            }
            val dimRegion = dimDir.child(REGION_DIR_NAME)
            if (!LocalFiles.isDirectory(dimRegion)) continue
            for (file in regionFiles(dimRegion)) {
                val problem = regionProblem(file) ?: continue
                issues += WorldIssue(
                    kind = WorldIssueKind.DIMENSION_REGION_FILE_CORRUPT,
                    severity = WorldIssueSeverity.WARNING,
                    path = dim + "/" + REGION_DIR_NAME + "/" + file.name,
                    detail = problem,
                )
            }
        }
        return WorldDiagnosis(
            worldDir = worldDir,
            issues = issues,
            levelDatUsable = levelUsable,
            levelDatOldUsable = oldUsable,
        )
    }

    /**
     * 先备份、再安全修复。
     *
     * 返回值：
     * - [Outcome.Ok]：拿到了 [WorldRepairReport]，看它的 [WorldRepairReport.status]；
     *   就算不可修（NOT_REPAIRABLE）或只修了一部分（PARTIALLY_REPAIRED）也在这里，报告里带着问题与建议。
     * - [Outcome.Failed]：世界目录不存在、整世界备份失败、或恢复写盘失败——这些情况下能保住的都保住了。
     * - [Outcome.Cancelled]：备份被取消，还没动盘。
     *
     * [onProgress] 按阶段汇报进度，只给界面显示用；回调抛出的异常不会影响修复。
     */
    fun repair(
        worldDir: FsPath,
        gameRoot: FsPath,
        strings: UiStrings = UiStringsZhCn,
        onProgress: (RepairProgress) -> Unit = {},
    ): Outcome<WorldRepairReport> {
        reportRepairProgress(onProgress, RepairProgress(RepairStage.DIAGNOSING))
        return try {
            repairInternal(worldDir, gameRoot, strings, onProgress)
        } finally {
            reportRepairProgress(onProgress, RepairProgress(RepairStage.DONE, fraction = 1f))
        }
    }

    private fun repairInternal(
        worldDir: FsPath,
        gameRoot: FsPath,
        strings: UiStrings,
        onProgress: (RepairProgress) -> Unit,
    ): Outcome<WorldRepairReport> {
        if (!LocalFiles.isDirectory(worldDir)) {
            return Outcome.Failed(
                FailureReason(
                    stage = strings.savesStageRestore,
                    message = strings.savesEditReadFailed(worldDir.text),
                    hint = strings.savesEditReadFailedHint,
                ),
            )
        }
        val before = diagnose(worldDir, strings)
        if (!before.canAutoRepair) {
            val status = if (before.healthy) WorldRepairStatus.ALREADY_HEALTHY else WorldRepairStatus.NOT_REPAIRABLE
            return Outcome.Ok(WorldRepairReport(worldDir, status, before, before))
        }
        // 先给整个世界留一份 zip；备份失败或取消就到此为止，不再动任何文件。
        reportRepairProgress(onProgress, RepairProgress(RepairStage.BACKING_UP))
        val world = WorldEntry(dir = worldDir, name = worldDir.name)
        val backup = when (val made = Saves.backup(world, gameRoot, strings)) {
            is Outcome.Ok -> made.value
            is Outcome.Failed -> return made
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        // 备份期间世界可能被游戏自己修好了：重新诊断，已经不需要恢复就不再写盘。
        val afterBackup = diagnose(worldDir, strings)
        if (!afterBackup.canAutoRepair) {
            val status = if (afterBackup.healthy) WorldRepairStatus.ALREADY_HEALTHY else WorldRepairStatus.NOT_REPAIRABLE
            return Outcome.Ok(WorldRepairReport(worldDir, status, before, afterBackup, backup = backup))
        }
        val oldFile = worldDir.child(LEVEL_DAT_OLD_NAME)
        val oldBytes = when (val loaded = LocalFiles.readBytes(oldFile)) {
            is Outcome.Ok -> loaded.value
            is Outcome.Failed -> return Outcome.Failed(
                FailureReason(
                    stage = strings.savesStageRestore,
                    message = strings.savesEditReadFailed(oldFile.text),
                    cause = loaded.reason.cause,
                    hint = strings.savesEditReadFailedHint,
                ),
            )
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        val levelFile = worldDir.child(LevelDat.FILE_NAME)
        val brokenFile = worldDir.child(BROKEN_LEVEL_NAME)
        var keptAs = ""
        reportRepairProgress(onProgress, RepairProgress(RepairStage.FIXING))
        if (LocalFiles.exists(levelFile)) {
            // 只留第一份坏档：已经有的 .broken 不覆盖，重试时它才是最初的现场。
            if (!LocalFiles.exists(brokenFile)) {
                when (val copied = LocalFiles.copy(levelFile, brokenFile)) {
                    is Outcome.Ok -> Unit
                    is Outcome.Failed -> return Outcome.Failed(
                        FailureReason(
                            stage = strings.savesStageRestore,
                            message = strings.savesEditKeepBackupFailed(copied.reason.message),
                            cause = copied.reason.cause,
                            hint = strings.savesEditKeepBackupFailedHint,
                        ),
                    )
                    Outcome.Cancelled -> return Outcome.Cancelled
                }
            }
            keptAs = BROKEN_LEVEL_NAME
        }
        when (val written = LocalFiles.writeAtomically(levelFile, oldBytes, keepPrevious = false)) {
            is Outcome.Ok -> Unit
            is Outcome.Failed -> return Outcome.Failed(
                FailureReason(
                    stage = strings.savesStageRestore,
                    message = strings.savesEditWriteFailed(written.reason.message),
                    cause = written.reason.cause,
                    hint = strings.savesEditWriteFailedHint(if (keptAs.isNotEmpty()) keptAs else backup.zip.name),
                ),
            )
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        reportRepairProgress(onProgress, RepairProgress(RepairStage.VERIFYING))
        val after = diagnose(worldDir, strings)
        if (!after.levelDatUsable) {
            return Outcome.Failed(
                FailureReason(
                    stage = strings.savesStageRestore,
                    message = strings.savesEditSelfUnreadable,
                    hint = strings.savesEditRestoreHint(backup.zip.name),
                ),
            )
        }
        val status = if (after.healthy) WorldRepairStatus.REPAIRED else WorldRepairStatus.PARTIALLY_REPAIRED
        val action = WorldRepairAction(
            kind = WorldRepairActionKind.RESTORE_LEVEL_DAT_FROM_OLD,
            path = LevelDat.FILE_NAME,
            source = LEVEL_DAT_OLD_NAME,
            keptOriginalAs = keptAs,
        )
        return Outcome.Ok(
            WorldRepairReport(
                worldDir = worldDir,
                status = status,
                before = before,
                after = after,
                backup = backup,
                actions = listOf(action),
            ),
        )
    }

    private fun levelState(file: FsPath, strings: UiStrings): LevelState {
        if (!LocalFiles.exists(file)) return LevelState.MISSING
        if (!LocalFiles.isFile(file)) return LevelState.UNREADABLE
        if (LocalFiles.sizeOrZero(file) == 0L) return LevelState.EMPTY
        return if (LevelDat.readFile(file, strings) != null) LevelState.OK else LevelState.UNREADABLE
    }

    private fun collectRegionIssues(worldDir: FsPath, issues: MutableList<WorldIssue>) {
        val regionDir = worldDir.child(REGION_DIR_NAME)
        if (!LocalFiles.isDirectory(regionDir)) {
            issues += WorldIssue(
                kind = WorldIssueKind.REGION_MISSING,
                severity = WorldIssueSeverity.ERROR,
                path = REGION_DIR_NAME,
                detail = if (LocalFiles.exists(regionDir)) "not_a_directory" else "missing",
                suggestions = listOf(WorldFixHint.RESTORE_WORLD_FROM_BACKUP, WorldFixHint.USE_EXTERNAL_TOOL),
            )
            return
        }
        val files = regionFiles(regionDir)
        if (files.isEmpty()) {
            issues += WorldIssue(
                kind = WorldIssueKind.REGION_MISSING,
                severity = WorldIssueSeverity.ERROR,
                path = REGION_DIR_NAME,
                detail = "no_mca_files",
                suggestions = listOf(WorldFixHint.RESTORE_WORLD_FROM_BACKUP, WorldFixHint.USE_EXTERNAL_TOOL),
            )
            return
        }
        for (file in files) {
            val problem = regionProblem(file) ?: continue
            issues += WorldIssue(
                kind = WorldIssueKind.REGION_FILE_CORRUPT,
                severity = WorldIssueSeverity.ERROR,
                path = REGION_DIR_NAME + "/" + file.name,
                detail = problem,
                suggestions = listOf(WorldFixHint.RESTORE_WORLD_FROM_BACKUP, WorldFixHint.USE_EXTERNAL_TOOL),
            )
        }
    }

    private fun regionFiles(regionDir: FsPath): List<FsPath> =
        LocalFiles.childrenOrEmpty(regionDir)
            .filter { LocalFiles.isFile(it) && it.name.endsWith(".mca", ignoreCase = true) }
            .sortedBy { it.name.lowercase() }

    /**
     * 只读检查一个 region 文件头的 1024 个位置项；合法返回 null，否则返回机器可读的损坏细节。
     *
     * 位置项 4 字节大端：高 24 位是起始扇区（4096 字节一扇区），低 8 位是占用扇区数。
     * 全 0 是空槽（正常未生成区块，所以 8KB 全零头是合法的）；其余项要求两个数都非零、
     * 不指进前两个头部扇区、引用的扇区都在文件长度内、并且互不重叠。
     */
    private fun regionProblem(file: FsPath): String? {
        val size = LocalFiles.sizeOrZero(file)
        if (size < REGION_HEADER_BYTES) return "short:" + size
        val input = LocalFiles.openInput(file) ?: return "unreadable"
        val header = ByteArray(REGION_HEADER_BYTES)
        try {
            var read = 0
            while (read < header.size) {
                val count = input.read(header, read, header.size - read)
                if (count <= 0) return "unreadable"
                read += count
            }
        } catch (e: IOException) {
            return "unreadable"
        } finally {
            runCatching { input.close() }
        }
        val used = ArrayList<LongArray>()
        for (index in 0 until REGION_ENTRIES) {
            val at = index * 4
            val location = ((header[at].toInt() and 0xFF) shl 24) or
                ((header[at + 1].toInt() and 0xFF) shl 16) or
                ((header[at + 2].toInt() and 0xFF) shl 8) or
                (header[at + 3].toInt() and 0xFF)
            if (location == 0) continue
            val start = (location ushr 8).toLong()
            val sectors = (location and 0xFF).toLong()
            if (start == 0L || sectors == 0L) return "bad_location:" + index
            if (start < REGION_MIN_OFFSET_SECTORS) return "header_overlap:" + index
            val end = start + sectors
            if (end * REGION_SECTOR_BYTES > size) {
                return "out_of_bounds:" + index + ":" + start + ":" + sectors + ":" + size
            }
            used += longArrayOf(start, end, index.toLong())
        }
        used.sortBy { it[0] }
        for (i in 1 until used.size) {
            if (used[i][0] < used[i - 1][1]) {
                return "overlap:" + used[i - 1][2] + ":" + used[i][2]
            }
        }
        return null
    }
}
