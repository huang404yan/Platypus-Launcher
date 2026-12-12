package io.github.huang404yan.platypus.core.platform.fs

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.LocalFilesText
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * 同步的「整个文件一次换上」。
 *
 * 为什么要单独有一个工具，而不是每处自己 `renameTo`：**`File.renameTo` 在 Windows 上目标已存在时
 * 直接返回 false**（不抛）。于是同一段代码第一次写是原子的，从第二次起就退化成「直接覆盖」——
 * 覆盖途中崩掉，原文件就没了。docs/69 §零 记的就是这个正在生效的 bug。
 *
 * 为什么是同步的：用到它的地方多数本来就在同步函数里（几个 JSON 仓库的 `write`、
 * `ServerPlayers.writeWhitelist`、`ServerProperties.write`、`GameOptions.writeLang`、
 * `ModpackExport` 的 private 函数）。把它们全改成 suspend 会牵动几十个构造点，
 * 而它们本来就已经跑在 IO 线程上了。异步入口 [JvmFileSystem.writeAtomically] 是它外面的一层薄壳。
 *
 * 为什么放在 `platform/` 而不是 `contract/`：这里出现 `java.io.File`，而契约层不许 import java.*。
 *
 * 七条规矩（docs/69 §四）：
 * 1. 临时文件固定叫 `<name>.part`，且与目标同目录（跨卷改名不是原子的）；`.tmp` 那套已废弃。
 * 2. 写完 `flush` 再 `fd.sync()`，别只留在页缓存里。
 * 3. 换上去走 `Files.move(ATOMIC_MOVE, REPLACE_EXISTING)`，目标存在也照成功。
 * 4. 网络盘不支持原子改名时（`AtomicMoveNotSupportedException`）退成普通移动，**回退只留这一种**。
 * 5. 任何一步失败：删掉 `.part`、**原文件不动**、返回 [Outcome.Failed]。
 * 6. [keepPrevious] 为真时先把旧文件复制成 `.bak`（复制，不是改名）。
 * 7. 不提供「一批文件全成或全不成」——那件事由调用方按自己的顺序编排。
 */
object AtomicFiles {

    /** 临时文件后缀。`.tmp` 那套已废弃（docs/69 §四）。 */
    const val TEMP_SUFFIX: String = ".part"

    /** 留旧版本时用的后缀。 */
    const val BACKUP_SUFFIX: String = ".bak"

    /**
     * 话术跟着界面语言走，由端上经 [FileTextProvider] 装。
     * 不叫 text：[writeText] 的第二个参数就叫这个名字。
     */
    private val words: LocalFilesText
        get() = FileTextProvider.text

    /** 把一段文字整个写进 [target]，失败时原文件不动。 */
    fun writeText(target: File, text: String, keepPrevious: Boolean = false): Outcome<Unit> =
        write(target, text.toByteArray(Charsets.UTF_8), keepPrevious)

    /** 把一段字节整个写进 [target]，失败时原文件不动。 */
    fun write(target: File, bytes: ByteArray, keepPrevious: Boolean = false): Outcome<Unit> {
        val parent = target.absoluteFile.parentFile
        if (parent != null && !parent.isDirectory && !parent.mkdirs() && !parent.isDirectory) {
            return failure(words.dirNotCreatable(parent.absolutePath), words.hintWriteDir)
        }
        val scratch = if (parent != null) {
            File(parent, target.name + TEMP_SUFFIX)
        } else {
            File(target.absolutePath + TEMP_SUFFIX)
        }
        return try {
            if (keepPrevious && target.isFile) {
                Files.copy(
                    target.toPath(),
                    File(target.absolutePath + BACKUP_SUFFIX).toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
            FileOutputStream(scratch).use { out ->
                out.write(bytes)
                out.flush()
                out.fd.sync()
            }
            replace(scratch, target)
        } catch (e: IOException) {
            failure(words.fileNotWritable(target.absolutePath), words.hintWrite, e)
        } catch (e: SecurityException) {
            failure(words.fileNotWritableDenied(target.absolutePath), words.hintPermission, e)
        } finally {
            if (scratch.exists()) runCatching { scratch.delete() }
        }
    }

    /**
     * 把已经写好的 [temp] 整个换上 [target]。
     *
     * 给「临时文件不是自己写的」那些调用方用：压缩包要用 `ZipOutputStream` 直接写进临时文件，
     * 下载器要边下边算摘要。**失败时 [temp] 原样留着**（下载器要靠它续传），删不删由调用方定。
     */
    fun replace(temp: File, target: File): Outcome<Unit> = try {
        val source = temp.toPath()
        val dest = target.toPath()
        try {
            Files.move(source, dest, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (e: AtomicMoveNotSupportedException) {
            Files.move(source, dest, StandardCopyOption.REPLACE_EXISTING)
        }
        Outcome.Ok(Unit)
    } catch (e: IOException) {
        failure(words.fileNotWritable(target.absolutePath), words.hintWrite, e)
    } catch (e: SecurityException) {
        failure(words.fileNotWritableDenied(target.absolutePath), words.hintPermission, e)
    }

    /** 失败理由压成给人看的一句话，给那些只能返回 String 的老接口用。 */
    fun oneLine(reason: FailureReason): String = words.assembleLine(reason.message, reason.hint)

    private fun failure(message: String, hint: String?, cause: Throwable? = null): Outcome<Nothing> =
        Outcome.Failed(FailureReason(stage = words.stageWrite, message = message, cause = cause, hint = hint))
}
