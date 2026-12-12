package io.github.huang404yan.platypus.core.engine.server

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import java.io.IOException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 一个服务端目录的整目录备份。
 *
 * 与存档备份（[io.github.huang404yan.platypus.core.engine.saves.Saves]）不是一件事：
 * 那个只打 `world/`，这个要连 `server.properties`、`ops.json`、`mods/`、`config/` 一起带上
 * —— 换了配置或加了模组之后，只还原世界是起不来的。
 *
 * 三个刻意的决定：
 *
 * 1. **备份放在服务端目录里的 [BACKUP_DIR_NAME]，且打包时跳过它自己。** 放在外面会让
 *    「整目录备份」这个词名不副实（用户挪走目录时备份留在原地）；不跳过它自己则会越打越大：
 *    第二份备份会把第一份一起塞进去。
 * 2. **先写 `.part` 再换名**，与 [io.github.huang404yan.platypus.core.engine.instance.InstanceArchive]
 *    同一套。中途失败不留下半个包 —— 半份 zip 比没有更糟，用户会以为备份成了。
 * 3. **清理只在本次备份成功之后做**，且只清这个目录里的旧包。失败了还删旧的，等于把唯一的退路也拿走。
 *
 * 全是纯文件操作，不认识「服务端跑没跑」：要不要在开服期间备份由调用方决定。
 */
object ServerBackup {

    /** 备份文件放在这个子目录里。这个目录自己不会被打进包里。 */
    const val BACKUP_DIR_NAME: String = "platypus-backups"

    /** 包根那份元信息的条目名。 */
    const val MANIFEST_NAME: String = "platypus-server.json"

    /** 包格式标识：认不出来的 zip 不是我们的包。 */
    const val FORMAT: String = "platypus-server"

    /** 格式版本，以后加字段时靠它判断能不能读。 */
    const val VERSION: Int = 1

    /** 失败原因里「卡在哪一步」，这句会直接显示给用户。 */
    const val STAGE_BACKUP_SERVER: String = "backup"

    /** 单份包最多打多少个文件。整目录比存档大得多，但也不该没有上限。 */
    const val MAX_FILES: Int = 50_000

    /** 默认每个服务端留几份。 */
    const val DEFAULT_KEEP: Int = 10

    /** 保留份数的合法区间。小于 1 按 1 算 —— 最新那份永远留着。 */
    val KEEP_RANGE: IntRange = 1..50

    private val PRETTY = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = true
        isLenient = true
    }

    /** 备份落盘的目录：`<服务端目录>/platypus-backups`。 */
    fun backupDirOf(dir: FsPath): FsPath = dir.child(BACKUP_DIR_NAME)

    /** 这个服务端已有的备份，按文件名从新到旧（文件名里带时间戳，排序即时间序）。 */
    fun backupsOf(dir: FsPath): List<FsPath> {
        val backupDir = backupDirOf(dir)
        if (!LocalFiles.isDirectory(backupDir)) return emptyList()
        return LocalFiles.walkFiles(root = backupDir)
            .filter { it.name.endsWith(".zip") }
            .sortedByDescending { it.name }
    }

    /**
     * 把 [dir] 整个打成一份新备份，打完按 [keep] 清掉超额的旧包。
     *
     * [now] 只用来生成文件名与写进元信息；测试里钉死它就能断言文件名。
     */
    fun backup(
        dir: FsPath,
        keep: Int = DEFAULT_KEEP,
        now: Long = System.currentTimeMillis(),
        onProgress: (Int, Int) -> Unit = { _, _ -> },
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<ServerBackupResult> {
        if (!LocalFiles.isDirectory(dir)) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_BACKUP_SERVER,
                    message = strings.serverBackupDirMissing(dir.text),
                    hint = strings.serverBackupDirMissingHint,
                ),
            )
        }
        val backupDir = backupDirOf(dir)
        val files = LocalFiles.walkFiles(
            root = dir,
            maxFiles = MAX_FILES,
            // 跳过备份目录自己：不跳的话第二份备份会把第一份塞进去，越滚越大。
            descend = { it.name != BACKUP_DIR_NAME },
        )
        if (files.isEmpty()) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_BACKUP_SERVER,
                    message = strings.serverBackupEmptyDir(dir.text),
                    hint = strings.serverBackupEmptyDirHint,
                ),
            )
        }
        if (files.size >= MAX_FILES) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_BACKUP_SERVER,
                    message = strings.serverBackupTooManyFiles(files.size, MAX_FILES),
                    hint = strings.serverBackupTooManyFilesHint,
                ),
            )
        }
        when (val made = LocalFiles.makeDirs(backupDir)) {
            is Outcome.Ok -> Unit
            is Outcome.Failed -> return Outcome.Failed(
                FailureReason(
                    stage = STAGE_BACKUP_SERVER,
                    message = strings.serverBackupMkdirFailed(made.reason.message),
                    hint = strings.serverBackupMkdirFailedHint,
                ),
            )
            Outcome.Cancelled -> return Outcome.Cancelled
        }

        val stamp = stampText(now)
        val base = safeFileName(dir.name.ifBlank { "server" })
        var target = backupDir.child(base + "-" + stamp + ".zip")
        var index = 2
        while (LocalFiles.exists(target)) {
            target = backupDir.child(base + "-" + stamp + "-" + index + ".zip")
            index++
        }
        val totalBytes = files.sumOf { LocalFiles.sizeOrZero(it) }
        val manifest = ServerBackupManifest(
            exportedAt = now,
            files = files.size,
            bytes = totalBytes,
            dir = dir.text,
        )
        val temp = backupDir.child(target.name + ".part")
        var written = 0
        var skipped = 0
        try {
            val writer = LocalFiles.openZipWriter(temp)
                ?: throw IOException(strings.serverBackupTempFailed(temp.text))
            writer.use { zip ->
                zip.putText(MANIFEST_NAME, PRETTY.encodeToString(ServerBackupManifest.serializer(), manifest))
                for (file in files) {
                    val relative = LocalFiles.relativeText(dir, file) ?: continue
                    // 服务端目录根下真有一个同名文件时让给元信息：宁可少带这一个，也不能把包写坏。
                    if (relative == MANIFEST_NAME) {
                        skipped++
                        continue
                    }
                    zip.put(relative, file)
                    written++
                    onProgress(written, files.size)
                }
            }
            when (val moved = LocalFiles.replace(temp, target)) {
                is Outcome.Ok -> Unit
                is Outcome.Failed -> throw IOException(moved.reason.message, moved.reason.cause)
                Outcome.Cancelled -> return Outcome.Cancelled
            }
        } catch (e: IOException) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_BACKUP_SERVER,
                    message = strings.serverBackupWriteFailed(e.message ?: e.javaClass.simpleName),
                    cause = e,
                    hint = strings.serverBackupWriteFailedHint,
                ),
            )
        } finally {
            if (LocalFiles.exists(temp)) LocalFiles.delete(temp)
        }

        // 走到这里说明新包已经落稳了，这时才清理旧的。
        val removed = ArrayList<FsPath>()
        for (old in excessBackups(backupsOf(dir), keep)) {
            if (LocalFiles.delete(old) is Outcome.Ok) removed += old
        }
        return Outcome.Ok(
            ServerBackupResult(
                zip = target,
                dir = dir,
                files = written,
                bytes = totalBytes,
                skipped = skipped,
                removed = removed,
            ),
        )
    }

    /** 按 [keep] 挑出该删的旧备份：按文件名倒序，第 keep 份之后的全在结果里。 */
    fun excessBackups(backups: List<FsPath>, keep: Int): List<FsPath> {
        val safeKeep = keep.coerceIn(KEEP_RANGE.first, KEEP_RANGE.last)
        return backups.sortedByDescending { it.name }.drop(safeKeep)
    }

    /** 目录名当文件名用：把 Windows 不允许的字符换掉，中文与空格留着。 */
    fun safeFileName(raw: String): String {
        val cleaned = raw.trim().map { ch ->
            when {
                ch == '\\' || ch == '/' || ch == ':' || ch == '*' || ch == '?' ||
                    ch == '"' || ch == '<' || ch == '>' || ch == '|' -> '_'
                ch.code < 32 -> '_'
                else -> ch
            }
        }.joinToString("")
        return cleaned.trim().trimEnd('.').ifBlank { "server" }
    }

    /** `yyyyMMdd-HHmmss`。与存档备份同一个形状，文件名排序即时间排序。 */
    fun stampText(now: Long = System.currentTimeMillis()): String {
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = now
        fun two(value: Int) = if (value < 10) "0" + value else value.toString()
        return cal.get(java.util.Calendar.YEAR).toString() + two(cal.get(java.util.Calendar.MONTH) + 1) +
            two(cal.get(java.util.Calendar.DAY_OF_MONTH)) + "-" +
            two(cal.get(java.util.Calendar.HOUR_OF_DAY)) + two(cal.get(java.util.Calendar.MINUTE)) +
            two(cal.get(java.util.Calendar.SECOND))
    }
}

/** 包里那份元信息。 */
@Serializable
data class ServerBackupManifest(
    val format: String = ServerBackup.FORMAT,
    val version: Int = ServerBackup.VERSION,
    val exportedAt: Long = 0L,
    val files: Int = 0,
    val bytes: Long = 0L,
    val dir: String = "",
)

/** 一份刚打完的备份。 */
data class ServerBackupResult(
    val zip: FsPath,
    val dir: FsPath,
    val files: Int,
    val bytes: Long,
    val skipped: Int = 0,
    val removed: List<FsPath> = emptyList(),
) {
    /** 给界面用的一句话。 */
    fun summary(strings: UiStrings = UiStringsZhCn): String {
        val mb = String.format(java.util.Locale.ROOT, "%.1f", bytes / 1024.0 / 1024.0)
        return strings.serverBackupSummary(files, mb, removed.size, zip.name)
    }
}
