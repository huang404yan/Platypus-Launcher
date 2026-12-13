package io.github.huang404yan.platypus.core.engine.saves

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.nbt.Nbt
import io.github.huang404yan.platypus.core.engine.nbt.NbtTag
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

/**
 * 一个世界能被启动器改的那几项。
 *
 * 字段名对照原版 `level.dat` 里 `Data` 下面那几个键：`LevelName`、`GameType`、
 * `hardcore`、`Difficulty`、`DifficultyLocked`、`allowCommands`。
 * 只收这四个 —— 种子、生成器、结构开关这类东西写进去也不会重算已经生成过的区块，
 * 改了等于没改，摆在界面上只会让人以为能换地形。
 *
 * [gameType] 用 `-1` 表示「不动」而不是 `null`：它是 `Int`，而存档里 `GameType`
 * 本来就只在 0..3 之间取值，负数不会和真值撞上。
 */
data class WorldSettings(
    val levelName: String = "",
    val gameType: Int = UNCHANGED,
    val hardcore: Boolean? = null,
    val difficulty: Int? = null,
    val difficultyLocked: Boolean? = null,
    val allowCommands: Boolean? = null,
) {
    companion object {
        /** [gameType] 的这个值表示「这一项不改」。 */
        const val UNCHANGED: Int = -1

        /** 原版 `GameType` 的四个取值。 */
        val GAME_TYPES: List<Int> = listOf(0, 1, 2, 3)

        /** 原版 `Difficulty` 的四个取值：和平 / 简单 / 普通 / 困难。 */
        val DIFFICULTIES: List<Int> = listOf(0, 1, 2, 3)
    }
}

/**
 * 改存档的元数据：世界名、游戏模式、难度这几项。
 *
 * 与 [Saves] 的分工：[Saves] 管「整个世界目录」的备份、还原、删除；这里只动目录里那一个
 * `level.dat` 的四个键，别的一个字节都不碰。分开放是因为失败方式完全不同 —— 前者撞磁盘与
 * 目录占用，后者撞「文件不是 NBT」「字段比想象的多」。
 *
 * 三条口径：
 *
 * 1. **先把原文件留一份 `level.dat.bak`，备份没成功就不写。** 这个文件和 `servers.dat` 是同一类：
 *    游戏自己也会改它，写坏了没有第二份。已经存在旧备份时不覆盖 —— 第二次改坏之后，
 *    用户想回的是「动手之前那一份」，而不是上一次改到一半的样子。
 * 2. **写出去之前先自己读一遍。** 造出来的字节先过一遍 [Nbt.read]，解不出来就不落盘。
 *    这一步挡的是「字段类型写错了但 NBT 结构合法」，那种文件游戏读得进去、读出来是另一副样子。
 * 3. **只改认得的键，其余原样带过去。** 读进来是整棵复合标签，改完整体写回；
 *    认不出的键（模组加的、新版本加的）必须原封不动，否则一次「改个世界名」就会把别的字段洗掉。
 */
object WorldEdit {
    /** 备份文件的扩展名：与游戏自己认的那个 `level.dat_old` 不冲突。 */
    const val BACKUP_SUFFIX = ".bak"

    /** 与界面上那颗按钮的文案对齐。 */
    fun stageWrite(strings: UiStrings = UiStringsZhCn): String = strings.savesEditStageWrite

    /** `Data` 下面那个复合标签的名字。 */
    private const val DATA = "Data"

    /** 读一个世界目录当前的四项。读不出来返回 null（世界可能是坏的，界面照常列出来）。 */
    fun read(worldDir: FsPath, strings: UiStrings = UiStringsZhCn): WorldSettings? {
        val data = readData(worldDir, strings) ?: return null
        return WorldSettings(
            levelName = (data.entries["LevelName"] as? NbtTag.Text)?.value.orEmpty(),
            gameType = (data.entries["GameType"] as? NbtTag.Int)?.value ?: WorldSettings.UNCHANGED,
            hardcore = byteFlag(data, "hardcore"),
            difficulty = (data.entries["Difficulty"] as? NbtTag.Byte)?.value?.toInt(),
            difficultyLocked = byteFlag(data, "DifficultyLocked"),
            allowCommands = byteFlag(data, "allowCommands"),
        )
    }

    /**
     * 把 [settings] 里写了的那几项写进 `level.dat`。
     *
     * 值为 `null` 或 [WorldSettings.UNCHANGED] 的项一律不动。世界名给空串也算不动 ——
     * 空名字取出来会被游戏显示成一行空白，而那不是用户想要的。
     */
    fun write(
        worldDir: FsPath,
        settings: WorldSettings,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<Unit> {
        val levelName = settings.levelName.trim()
        val wantName = levelName.isNotBlank()
        val wantType = settings.gameType >= 0
        if (!wantName && !wantType && settings.hardcore == null && settings.difficulty == null &&
            settings.difficultyLocked == null && settings.allowCommands == null
        ) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageWrite(strings),
                    message = strings.savesEditNothing,
                    hint = strings.savesEditNothingHint,
                ),
            )
        }
        if (wantType && settings.gameType !in WorldSettings.GAME_TYPES) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageWrite(strings),
                    message = strings.savesEditBadGameType(
                        WorldSettings.GAME_TYPES.joinToString("/"),
                        settings.gameType,
                    ),
                    hint = strings.savesEditLauncherBugHint,
                ),
            )
        }
        val difficulty = settings.difficulty
        if (difficulty != null && difficulty !in WorldSettings.DIFFICULTIES) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageWrite(strings),
                    message = strings.savesEditBadDifficulty(
                        WorldSettings.DIFFICULTIES.joinToString("/"),
                        difficulty,
                    ),
                    hint = strings.savesEditLauncherBugHint,
                ),
            )
        }
        val root = readRoot(worldDir, strings)
        if (root == null) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageWrite(strings),
                    message = strings.savesEditReadFailed(worldDir.text),
                    hint = strings.savesEditReadFailedHint,
                ),
            )
        }
        val data = root[DATA] as? NbtTag.Compound
        if (data == null) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageWrite(strings),
                    message = strings.savesEditNoData,
                    hint = strings.savesEditNoDataHint,
                ),
            )
        }
        val entries = LinkedHashMap(data.entries)
        if (wantName) entries["LevelName"] = NbtTag.Text(levelName)
        if (wantType) entries["GameType"] = NbtTag.Int(settings.gameType)
        settings.hardcore?.let { entries["hardcore"] = NbtTag.Byte(if (it) 1 else 0) }
        settings.difficulty?.let { entries["Difficulty"] = NbtTag.Byte(it.toByte()) }
        settings.difficultyLocked?.let { entries["DifficultyLocked"] = NbtTag.Byte(if (it) 1 else 0) }
        settings.allowCommands?.let { entries["allowCommands"] = NbtTag.Byte(if (it) 1 else 0) }
        val updated = LinkedHashMap(root)
        updated[DATA] = NbtTag.Compound(entries)
        val bytes = Nbt.write(updated)
        // 先自己读回来一遍：结构不对就不落盘，别把一份读不出来的文件写上盘。
        if (Nbt.read(bytes, strings) == null) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageWrite(strings),
                    message = strings.savesEditSelfUnreadable,
                    hint = strings.savesEditSelfUnreadableHint,
                ),
            )
        }
        val file = worldDir.child(LevelDat.FILE_NAME)
        val backup = backupOf(worldDir)
        when (val kept = keepBackup(file, backup.file)) {
            is Outcome.Ok -> Unit
            is Outcome.Failed -> return Outcome.Failed(
                FailureReason(
                    stage = stageWrite(strings),
                    message = strings.savesEditKeepBackupFailed(kept.reason.message),
                    cause = kept.reason.cause,
                    hint = strings.savesEditKeepBackupFailedHint,
                ),
            )
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        // 游戏读的是 gzip 压的 NBT；有些工具写成裸的，这里统一写成 gzip。
        //
        // keepPrevious 传 false：原文件的那份备份由上面的 keepBackup 管，它的口径是「有就不覆盖」；
        // 而 AtomicFiles 的 keepPrevious 是「每次覆盖成 .bak」—— 两个口径正相反，
        // 一起用会把用户最早那一份备份冲掉（第一次改就踩到过）。
        val packed = gzip(bytes)
        return when (val written = LocalFiles.writeAtomically(file, packed, keepPrevious = false)) {
            is Outcome.Ok -> Outcome.Ok(Unit)
            is Outcome.Failed -> Outcome.Failed(
                FailureReason(
                    stage = stageWrite(strings),
                    message = strings.savesEditWriteFailed(written.reason.message),
                    cause = written.reason.cause,
                    hint = strings.savesEditWriteFailedHint(backup.file.name),
                ),
            )
            Outcome.Cancelled -> Outcome.Cancelled
        }
    }

    /** 备份文件的完整路径；界面上要显示「备份在哪」。 */
    fun backupOf(worldDir: FsPath): BackupFile =
        BackupFile(worldDir.child(LevelDat.FILE_NAME + BACKUP_SUFFIX), existed = false)

    /** 一个备份文件所在处。[existed] 记的是这一次之前它就已经在了。 */
    data class BackupFile(val file: FsPath, val existed: Boolean)

    /**
     * 留一份原文件。已经有一份就不覆盖 —— 用户要回的是「动手之前那一份」。
     *
     * 用复制而不是搬走：这个函数返回之后调用方才去写原位置，中间要是崩了，
     * 原文件还在原地、备份也在，两处都是一份完整的。
     */
    private fun keepBackup(file: FsPath, backup: FsPath): Outcome<Unit> {
        if (LocalFiles.exists(backup)) return Outcome.Ok(Unit)
        return when (val copied = LocalFiles.copy(file, backup)) {
            is Outcome.Ok -> Outcome.Ok(Unit)
            is Outcome.Failed -> Outcome.Failed(copied.reason)
            Outcome.Cancelled -> Outcome.Cancelled
        }
    }

    private fun byteFlag(data: NbtTag.Compound, key: String): Boolean? =
        (data.entries[key] as? NbtTag.Byte)?.value?.let { it.toInt() == 1 }

    /** 读整棵根复合标签；读不出来返回 null。 */
    private fun readRoot(worldDir: FsPath, strings: UiStrings): Map<String, NbtTag>? {
        val bytes = when (val loaded = LocalFiles.readBytes(worldDir.child(LevelDat.FILE_NAME))) {
            is Outcome.Ok -> loaded.value
            is Outcome.Failed -> return null
            Outcome.Cancelled -> return null
        }
        return Nbt.read(bytes, strings)
    }

    private fun readData(worldDir: FsPath, strings: UiStrings): NbtTag.Compound? =
        (readRoot(worldDir, strings)?.get(DATA)) as? NbtTag.Compound

    /**
     * 把裸 NBT 字节压成 gzip。
     *
     * [LevelDat] 与 [Nbt] 读的时候都认两种，写的时候统一写 gzip：原版自己写的就是 gzip，
     * 写裸的也能读，但那是「别的工具写出来的样子」，没必要跟着学。
     */
    private fun gzip(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(bytes) }
        return out.toByteArray()
    }
}
