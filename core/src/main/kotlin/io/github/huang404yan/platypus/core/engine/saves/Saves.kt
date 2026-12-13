package io.github.huang404yan.platypus.core.engine.saves

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.contract.fs.relativeOrNull
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import java.io.IOException

/**
 * 一个存档（世界）。
 *
 * [dir] 是 `saves/` 下面那一层目录；[name] 是目录名，也是游戏用来认世界的键。
 * [info] 读 `level.dat` 得到，读不到就是 null —— 这时照样列出来，
 * 显示名退回目录名（[displayName] 已经处理了）。
 */
data class WorldEntry(
    val dir: FsPath,
    val name: String,
    val sizeBytes: Long = 0L,
    val fileCount: Int = 0,
    val lastModified: Long = 0L,
    val info: LevelDat.Info? = null,
    /** 有 `icon.png` 时界面上能画缩略图；没有就用占位。 */
    val hasIcon: Boolean = false,
    /** 目录里完全没有 `level.dat`（不是世界，或者只是复制了一半）。 */
    val broken: Boolean = false,
) {
    /** 界面上显示的世界名：优先 `level.dat` 里的 LevelName。 */
    val displayName: String
        get() = info?.levelName?.takeIf { it.isNotBlank() } ?: name

    /** 图标文件，只有 [hasIcon] 为真时才有。 */
    val iconFile: FsPath? get() = if (hasIcon) dir.child("icon.png") else null
}

/** 一次扫描的结果。 */
data class SavesSnapshot(
    val savesDir: FsPath,
    val exists: Boolean,
    val worlds: List<WorldEntry> = emptyList(),
    val warnings: List<String> = emptyList(),
) {
    val totalBytes: Long get() = worlds.sumOf { it.sizeBytes }
}

/**
 * 一份自动/手动备份。
 *
 * 备份是 **一个 zip 文件**而不是目录：单个文件好拷、好发、好删，
 * 用户把它丢进群里也不会因为多出几十层的子目录把自己绕晕。
 */
data class WorldBackup(
    val zip: FsPath,
    /** 备份时的世界目录名（还原时默认用它）。 */
    val name: String,
    /** 备份时间，取文件名里的时间戳。 */
    val createdAt: Long,
    val sizeBytes: Long,
)

/**
 * 还原成功之后落到盘上的那个世界。
 *
 * 失败与「目标已存在」不再放在这里：它们是 [Outcome.Failed]，理由在
 * [FailureReason] 里。原先用一个带 `ok` 字段的报告同时表达成功与失败，
 * 调用方得先判 `ok` 才能取 [target]，忘了判就会拿一个 null 去用。
 */
data class RestoredWorld(
    val dir: FsPath,
    val name: String,
    val files: Int = 0,
)

/**
 * 存档管理：列、备份、还原、删。
 *
 * 只碰 `<游戏目录>/saves/` 与 `<游戏根目录>/platypus/saves-backup/` 两处，
 * 不读 `level.dat` 以外的任何游戏文件，也不联网。
 *
 * 为什么备份走 zip 而不是复制目录：复制一份几百兆的世界要等十几秒，
 * 而且用户手滑点两次就会在盘上留下两个同名目录；zip 只有一个文件、有名字带时间戳，
 * 删起来也不会误删到正在用的世界。
 */
object Saves {
    /** 游戏自己认的目录名。 */
    const val SAVES_DIR_NAME = "saves"

    /** 备份放在 `<gameRoot>/platypus/saves-backup/`，与删实例时搬走存档的位置一致。 */
    const val BACKUP_DIR_NAME = "saves-backup"

    /** 一个世界的文件数上限：有人把整个硬盘 junction 进 saves/ 时别把界面拖死。 */
    private const val MAX_FILES_PER_WORLD = 20_000

    /** 单次备份最多打这么多文件，超了就在结果里说清楚（而不是悄悄截断）。 */
    private const val MAX_BACKUP_FILES = 50_000

    /** [FailureReason.stage] 的三个取值：与界面上那三个按钮的文案对齐。 */
    fun stageBackup(strings: UiStrings = UiStringsZhCn): String = strings.savesStageBackup
    fun stageRestore(strings: UiStrings = UiStringsZhCn): String = strings.savesStageRestore
    fun stageDelete(strings: UiStrings = UiStringsZhCn): String = strings.savesStageDelete

    // 允许结尾多一个 -2：同一秒点两次备份时不覆盖，第二份会带序号。
    private val BACKUP_NAME = Regex("^(.+)-(\\d{8}-\\d{6})(?:-(\\d+))?\\.zip$")

    fun savesDir(gameDir: FsPath): FsPath = gameDir.child(SAVES_DIR_NAME)

    /**
     * 存档目录里有没有一个叫这个名字的世界。
     *
     * 还原前要问这一句：同名世界已经存在时，直接点「还原」要么覆盖玩家正在玩的那个、
     * 要么静默失败，两种都糟。
     *
     * 为什么不用 [scan] 去查：这个判断在输入框每敲一个字都要重算一次，而 [scan] 会把
     * 每个世界的 `level.dat` 都读一遍（还顺带算目录体积）。这里只需要一次 stat。
     */
    fun exists(gameDir: FsPath, name: String): Boolean =
        name.isNotBlank() && LocalFiles.exists(savesDir(gameDir).child(name))

    /** 备份目录：跟着游戏根目录走，换实例也能看到同一批备份。 */
    fun backupDir(gameRoot: FsPath): FsPath = gameRoot.child("platypus").child(BACKUP_DIR_NAME)

    /**
     * 扫一遍存档目录。
     *
     * 目录不存在不是错误（新装的游戏就没有），返回 [SavesSnapshot.exists] = false 的空表。
     * 单个世界读不出来也只记一条 warning，不影响别的世界。
     */
    fun scan(gameDir: FsPath, strings: UiStrings = UiStringsZhCn): SavesSnapshot {
        val dir = savesDir(gameDir)
        if (!LocalFiles.isDirectory(dir)) return SavesSnapshot(savesDir = dir, exists = false)
        val warnings = mutableListOf<String>()
        val worlds = ArrayList<WorldEntry>()
        for (child in LocalFiles.childrenOrEmpty(dir)) {
            if (!LocalFiles.isDirectory(child)) continue
            if (child.name.startsWith(".")) continue // 回收站之类的隐藏目录不列
            runCatching {
                worlds += worldOf(child, strings)
            }.onFailure { warnings += strings.savesWarnUnreadable(child.name, it.message ?: it.javaClass.simpleName) }
        }
        return SavesSnapshot(
            savesDir = dir,
            exists = true,
            // 最近玩过的排前面：找存档时找的几乎总是刚刚那个。
            worlds = worlds.sortedWith(
                compareByDescending<WorldEntry> { it.info?.lastPlayed ?: 0L }
                    .thenByDescending { it.lastModified }
                    .thenBy { it.name.lowercase() },
            ),
            warnings = warnings,
        )
    }

    private fun worldOf(dir: FsPath, strings: UiStrings): WorldEntry {
        // 大小、文件数、最近修改一次走完；`.` 开头的隐藏子目录不进去（与 collectFiles 一致）。
        val total = LocalFiles.measure(
            root = dir,
            maxFiles = MAX_FILES_PER_WORLD,
            descend = { !it.name.startsWith(".") },
        )
        val info = LevelDat.read(dir, strings)
        return WorldEntry(
            dir = dir,
            name = dir.name,
            sizeBytes = total.bytes,
            fileCount = total.files,
            lastModified = total.lastModified,
            info = info,
            hasIcon = LocalFiles.isFile(dir.child("icon.png")),
            broken = info == null,
        )
    }

    /** 读备份目录里的所有 zip，最近的排前面。目录不存在返回空表。 */
    fun backups(gameRoot: FsPath): List<WorldBackup> {
        val dir = backupDir(gameRoot)
        if (!LocalFiles.isDirectory(dir)) return emptyList()
        return LocalFiles.childrenOrEmpty(dir)
            .filter { LocalFiles.isFile(it) && it.name.endsWith(".zip", ignoreCase = true) }
            .mapNotNull { backupOf(it) }
            .sortedByDescending { it.createdAt }
    }

    private fun backupOf(zip: FsPath): WorldBackup? {
        val base = zip.name.removeSuffix(".zip").removeSuffix(".ZIP")
        val match = BACKUP_NAME.matchEntire(zip.name) ?: return null
        val name = match.groupValues[1]
        val stamp = parseStamp(match.groupValues[2])
        return WorldBackup(
            zip = zip,
            name = name.ifBlank { base },
            createdAt = stamp,
            sizeBytes = LocalFiles.lengthOrZero(zip),
        )
    }

    private fun parseStamp(raw: String): Long {
        // 20261115-143012
        val parts = raw.split("-")
        if (parts.size != 2) return 0L
        val date = parts[0]
        val time = parts[1]
        if (date.length != 8 || time.length != 6) return 0L
        return runCatching {
            val calendar = java.util.Calendar.getInstance()
            calendar.clear()
            calendar.set(
                date.substring(0, 4).toInt(),
                date.substring(4, 6).toInt() - 1,
                date.substring(6, 8).toInt(),
                time.substring(0, 2).toInt(),
                time.substring(2, 4).toInt(),
                time.substring(4, 6).toInt(),
            )
            calendar.timeInMillis
        }.getOrDefault(0L)
    }

    /**
     * 把一个世界打成 zip 放进备份目录。
     *
     * zip 里的路径 **相对世界目录**，所以解出来就是一份能直接塞回 `saves/` 的世界 ——
     * 不套一层 `<世界名>/`，那样还原时还得再剥一层，也容易被人手工解开后多套一层。
     *
     * 同名备份不覆盖：文件名带秒级时间戳，同一秒点两次会加 `-2`。
     */
    fun backup(
        world: WorldEntry,
        gameRoot: FsPath,
        strings: UiStrings = UiStringsZhCn,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): Outcome<WorldBackup> {
        val files = collectFiles(world.dir)
        if (files.isEmpty()) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageBackup(strings),
                    message = strings.savesFailNoFiles(world.dir.text),
                    hint = strings.savesFailNoFilesHint,
                ),
            )
        }
        if (files.size > MAX_BACKUP_FILES) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageBackup(strings),
                    message = strings.savesFailTooManyFiles(files.size, MAX_BACKUP_FILES),
                    hint = strings.savesFailTooManyFilesHint,
                ),
            )
        }
        val dir = backupDir(gameRoot)
        if (!LocalFiles.isDirectory(dir)) {
            when (val made = LocalFiles.makeDirs(dir)) {
                is Outcome.Ok -> Unit
                is Outcome.Failed -> return Outcome.Failed(
                    FailureReason(
                        stage = stageBackup(strings),
                        message = strings.savesFailNoBackupDir(made.reason.message),
                        hint = strings.savesFailCannotWriteHint,
                    ),
                )
                Outcome.Cancelled -> return Outcome.Cancelled
            }
        }
        val stamp = stampText()
        var target = dir.child(safeFileName(world.name) + "-" + stamp + ".zip")
        var index = 2
        while (LocalFiles.exists(target)) {
            target = dir.child(safeFileName(world.name) + "-" + stamp + "-" + index + ".zip")
            index++
        }
        val temp = dir.child(target.name + ".part")
        var written = 0
        try {
            val writer = LocalFiles.openZipWriter(temp)
                ?: throw IOException(strings.savesErrNoBackupFile(temp.text))
            writer.use { zip ->
                for (file in files) {
                    val relative = relativeOf(world.dir, file) ?: continue
                    zip.put(relative, file)
                    written++
                    onProgress(written, files.size)
                }
            }
            // 整个文件一次换上：目标存在也照成功，失败时原来那份备份不动。
            when (val promoted = LocalFiles.replace(temp, target)) {
                is Outcome.Ok -> Unit
                is Outcome.Failed -> throw IOException(promoted.reason.message, promoted.reason.cause)
                Outcome.Cancelled -> return Outcome.Cancelled
            }
        } catch (e: IOException) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageBackup(strings),
                    message = strings.savesFailWriteBackup(e.message ?: e.javaClass.simpleName),
                    cause = e,
                    hint = strings.savesFailWriteBackupHint,
                ),
            )
        } finally {
            if (LocalFiles.exists(temp)) LocalFiles.delete(temp)
        }
        return Outcome.Ok(
            WorldBackup(
                zip = target,
                name = world.name,
                createdAt = System.currentTimeMillis(),
                sizeBytes = LocalFiles.lengthOrZero(target),
            ),
        )
    }

    /**
     * 把一个备份 zip 还原成 `saves/<name>`。
     *
     * @param name 目标世界目录名；空串时用 zip 文件名里那个名字。
     * @param overwrite 目标已存在时是否覆盖。默认 false —— 覆盖是删除的一种，
     *   要做也得由界面先问过用户。
     */
    fun restore(
        zip: FsPath,
        gameDir: FsPath,
        name: String = "",
        overwrite: Boolean = false,
        strings: UiStrings = UiStringsZhCn,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): Outcome<RestoredWorld> {
        if (!LocalFiles.isFile(zip)) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageRestore(strings),
                    message = strings.savesFailNoBackupFile(zip.text),
                    hint = strings.savesFailNoBackupFileHint,
                ),
            )
        }
        val saves = savesDir(gameDir)
        if (!LocalFiles.isDirectory(saves)) {
            when (val made = LocalFiles.makeDirs(saves)) {
                is Outcome.Ok -> Unit
                is Outcome.Failed -> return Outcome.Failed(
                    FailureReason(
                        stage = stageRestore(strings),
                        message = strings.savesFailNoSavesDir(made.reason.message),
                        hint = strings.savesFailCannotWriteHint,
                    ),
                )
                Outcome.Cancelled -> return Outcome.Cancelled
            }
        }
        val wanted = name.ifBlank { backupOf(zip)?.name.orEmpty() }.trim()
        if (wanted.isBlank()) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageRestore(strings),
                    message = strings.savesFailNoWorldName,
                    hint = strings.savesFailNoWorldNameHint,
                ),
            )
        }
        val safe = safeFileName(wanted)
        if (safe != wanted) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageRestore(strings),
                    message = strings.savesFailBadWorldName(wanted),
                    hint = strings.savesFailBadWorldNameHint,
                ),
            )
        }
        val target = saves.child(safe)
        if (LocalFiles.exists(target) && !overwrite) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageRestore(strings),
                    message = strings.savesFailWorldExists(safe),
                    hint = strings.savesFailWorldExistsHint,
                ),
            )
        }

        // 先只读条目名，把打不开的包挡在动盘之前：能早失败的不要留半份。
        // 原始名与规整后的相对路径都留着：规整会改斜杠、去掉 `./`，按规整后的名字回 zip 里找会找不到。
        val entries: List<Pair<String, String>> = try {
            val reader = LocalFiles.openZipReader(zip)
                ?: throw IOException(strings.savesErrNotZip)
            reader.use { archive ->
                archive.names().mapNotNull { raw -> relativeOrNull(raw)?.let { raw to it } }
            }
        } catch (e: IOException) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageRestore(strings),
                    message = strings.savesFailZipUnreadable(e.message ?: e.javaClass.simpleName),
                    cause = e,
                    hint = strings.savesFailZipUnreadableHint,
                ),
            )
        }
        if (entries.isEmpty()) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageRestore(strings),
                    message = strings.savesFailZipEmpty,
                    hint = strings.savesFailZipEmptyHint,
                ),
            )
        }

        val staging = saves.child(".restoring-" + System.currentTimeMillis())
        var done = 0
        try {
            val reader = LocalFiles.openZipReader(zip)
                ?: throw IOException(strings.savesErrNotZip)
            reader.use { archive ->
                for ((entryName, relative) in entries) {
                    val out = staging.child(relative)
                    // 真写盘之前再按解析后的路径比一次：条目名里的 `..` 已经在 relativeOrNull 挡掉，
                    // 这一层是防符号链接把落点绕到存档目录外面去。
                    val inside = when (val checked = LocalFiles.isInside(out, staging)) {
                        is Outcome.Ok -> checked.value
                        is Outcome.Failed -> false
                        Outcome.Cancelled -> return Outcome.Cancelled
                    }
                    if (!inside) continue
                    out.parent?.let { LocalFiles.makeDirs(it) }
                    archive.extract(entryName, out)
                    done++
                    onProgress(done, entries.size)
                }
            }
            if (LocalFiles.exists(target)) {
                // 走到这里说明调用方明确要求覆盖（overwrite = true）。
                val trash = saves.child("." + safe + ".replaced-" + System.currentTimeMillis())
                if (!moveTo(target, trash)) throw IOException(strings.savesErrOldBusy(safe))
                if (!moveTo(staging, target)) {
                    moveTo(trash, target)
                    throw IOException(strings.savesErrNewNotPlaced(safe))
                }
                LocalFiles.deleteTree(trash)
            } else if (!moveTo(staging, target)) {
                throw IOException(strings.savesErrNotPlaced(target.text))
            }
        } catch (e: Exception) {
            LocalFiles.deleteTree(staging)
            return Outcome.Failed(
                FailureReason(
                    stage = stageRestore(strings),
                    message = strings.savesFailRestore(e.message ?: e.javaClass.simpleName),
                    cause = e,
                    hint = strings.savesFailRestoreHint,
                ),
            )
        }
        return Outcome.Ok(RestoredWorld(dir = target, name = safe, files = done))
    }

    /**
     * 删一个世界。
     *
     * **先备份再删**，且备份失败就整个中止 —— 删存档是不可撤销的操作，
     * 而备份只要一两秒。返回的备份给界面显示「删了，可以在这里找回来」。
     */
    fun delete(world: WorldEntry, gameRoot: FsPath, strings: UiStrings = UiStringsZhCn): Outcome<WorldBackup> {
        val backup = when (val made = backup(world, gameRoot, strings)) {
            is Outcome.Ok -> made.value
            is Outcome.Failed -> return made
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        LocalFiles.deleteTree(world.dir)
        if (LocalFiles.exists(world.dir)) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageDelete(strings),
                    message = strings.savesFailDeleteDirty(world.dir.text),
                    hint = strings.savesFailDeleteDirtyHint,
                ),
            )
        }
        return Outcome.Ok(backup)
    }

    /** 导入一个外部 zip 当存档（用户从群里下了一份世界）。 */
    fun importZip(
        zip: FsPath,
        gameDir: FsPath,
        name: String = "",
        overwrite: Boolean = false,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<RestoredWorld> = restore(zip, gameDir, name = name, overwrite = overwrite, strings = strings)

    /** 世界里所有文件（不列 `.` 开头的隐藏子目录）。 */
    private fun collectFiles(dir: FsPath): List<FsPath> =
        LocalFiles.walkFiles(root = dir, descend = { !it.name.startsWith(".") })

    /** 相对路径，一律用 `/` —— zip 里写反斜杠的话，别的工具解出来是一个名字奇怪的文件。 */
    private fun relativeOf(root: FsPath, file: FsPath): String? = LocalFiles.relativeText(root, file)

    /** 搬一个目录/文件，失败只说「没成」，理由由调用方按自己的话讲。 */
    private fun moveTo(from: FsPath, to: FsPath): Boolean = LocalFiles.move(from, to) is Outcome.Ok

    private fun stampText(): String {
        val now = java.util.Calendar.getInstance()
        fun two(value: Int) = if (value < 10) "0" + value else value.toString()
        return now.get(java.util.Calendar.YEAR).toString() + two(now.get(java.util.Calendar.MONTH) + 1) +
            two(now.get(java.util.Calendar.DAY_OF_MONTH)) + "-" +
            two(now.get(java.util.Calendar.HOUR_OF_DAY)) + two(now.get(java.util.Calendar.MINUTE)) +
            two(now.get(java.util.Calendar.SECOND))
    }

    /** 世界名当文件名用：把 Windows 不允许的字符换掉，别把空格之外的都扔掉。 */
    fun safeFileName(raw: String): String {
        val cleaned = raw.trim().map { ch ->
            when {
                ch == '\\' || ch == '/' || ch == ':' || ch == '*' || ch == '?' ||
                    ch == '"' || ch == '<' || ch == '>' || ch == '|' -> '_'
                ch.code < 32 -> '_'
                else -> ch
            }
        }.joinToString("")
        return cleaned.trim().trimEnd('.').ifBlank { "world" }
    }
}
