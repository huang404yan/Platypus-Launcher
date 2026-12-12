package io.github.huang404yan.platypus.core.platform.fs

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.PathEntry
import io.github.huang404yan.platypus.core.contract.fs.PathKind
import io.github.huang404yan.platypus.core.contract.fs.PathStat
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.DirectoryNotEmptyException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * 文件系统操作的**同步**实现，全仓唯一一份。
 *
 * 为什么同步的实现在这、`FileSystem` 反而是挂起的壳：core 里签名带 `File` 的函数有 275 个，
 * 其中挂起的只有 20 个。把 255 个同步函数改成挂起要一路往上牵到界面，代价远大于收益。
 * 所以真正的动作写在这里（普通函数），[JvmFileSystem] 只是把它挪到 IO 线程上；
 * `saves/`、`settings/` 这类同步的业务代码直接调这里。
 *
 * 与 `AtomicFiles` / `PathCompare` 的关系：那两件是「一件事」，这里是「一整套」；
 * 写入一律经 [AtomicFiles]，越界判断一律经 [PathCompare]，本类不另写一套。
 *
 * 几条和实现绑在一起、值得写下来的事实：
 * - **`File.renameTo` 在 Windows 上任不得目标已存在**（返回 false 而不抛），所以原子写必须走
 *   `Files.move(ATOMIC_MOVE, REPLACE_EXISTING)`。这一条是 docs/69 §零 那个 bug 的修法。
 * - **网络盘常常不支持原子改名**，会抛 `AtomicMoveNotSupportedException`；这时只能退成普通移动。
 *   回退策略**只留这一种** —— 早先是 `writeText` 一套、`copyTo` 一套、`delete` 再拷一套，
 *   正是它们把「原文件不动」这个保证弄丢了。
 * - **`canonicalFile` 对不存在的路径也能算**（把能解析的前缀解析掉），所以 [resolve] 用它比
 *   `toRealPath()` 合适：后者对不存在的路径直接抛。
 * - **`File.readText` 在文件不在时抛的是 `FileNotFoundException`**，属于 `IOException` 但
 *   **不是** `NoSuchFileException`。所以「读」之前先看一眼存在与否，「不在」与「读不了」要分开。
 */
object LocalFiles {

    val caseInsensitive: Boolean = isWindows()

    fun stat(path: FsPath): Outcome<PathStat> {
        val file = File(path.text)
        return try {
            when {
                file.isFile -> Outcome.Ok(
                    PathStat(path = path, kind = PathKind.FILE, bytes = file.length(), lastModified = file.lastModified()),
                )
                file.isDirectory -> Outcome.Ok(
                    PathStat(path = path, kind = PathKind.DIRECTORY, lastModified = file.lastModified()),
                )
                file.exists() -> Outcome.Ok(PathStat(path = path, kind = PathKind.OTHER))
                else -> Outcome.Ok(PathStat(path = path, kind = PathKind.MISSING))
            }
        } catch (e: SecurityException) {
            failure(FileTextProvider.text.stageStat, FileTextProvider.text.pathNotReadable(file.absolutePath), FileTextProvider.text.hintPermission, e)
        }
    }

    fun list(dir: FsPath): Outcome<List<PathEntry>> {
        val file = File(dir.text)
        if (!file.isDirectory) return Outcome.Ok(emptyList())
        return try {
            val entries = file.listFiles() ?: return Outcome.Ok(emptyList())
            Outcome.Ok(
                entries.map { child ->
                    val kind = when {
                        child.isFile -> PathKind.FILE
                        child.isDirectory -> PathKind.DIRECTORY
                        child.exists() -> PathKind.OTHER
                        else -> PathKind.MISSING
                    }
                    PathEntry(
                        name = child.name,
                        kind = kind,
                        bytes = if (kind == PathKind.FILE) child.length() else 0L,
                        lastModified = if (kind == PathKind.MISSING) 0L else child.lastModified(),
                    )
                },
            )
        } catch (e: SecurityException) {
            failure(FileTextProvider.text.stageList, FileTextProvider.text.dirNotListable(file.absolutePath), FileTextProvider.text.hintPermission, e)
        }
    }

    fun readText(path: FsPath): Outcome<String> {
        val file = File(path.text)
        if (!file.exists()) return missing(FileTextProvider.text.stageRead, file)
        return try {
            Outcome.Ok(file.readText(Charsets.UTF_8))
        } catch (e: NoSuchFileException) {
            missing(FileTextProvider.text.stageRead, file)
        } catch (e: IOException) {
            failure(FileTextProvider.text.stageRead, FileTextProvider.text.fileNotReadable(file.absolutePath), FileTextProvider.text.hintRead, e)
        } catch (e: SecurityException) {
            failure(FileTextProvider.text.stageRead, FileTextProvider.text.fileNotReadableDenied(file.absolutePath), FileTextProvider.text.hintPermission, e)
        }
    }

    fun readBytes(path: FsPath): Outcome<ByteArray> {
        val file = File(path.text)
        if (!file.exists()) return missing(FileTextProvider.text.stageRead, file)
        return try {
            Outcome.Ok(file.readBytes())
        } catch (e: NoSuchFileException) {
            missing(FileTextProvider.text.stageRead, file)
        } catch (e: IOException) {
            failure(FileTextProvider.text.stageRead, FileTextProvider.text.fileNotReadable(file.absolutePath), FileTextProvider.text.hintRead, e)
        } catch (e: SecurityException) {
            failure(FileTextProvider.text.stageRead, FileTextProvider.text.fileNotReadableDenied(file.absolutePath), FileTextProvider.text.hintPermission, e)
        }
    }

    fun writeText(path: FsPath, text: String): Outcome<Unit> =
        writeBytes(path, text.toByteArray(Charsets.UTF_8))

    fun writeBytes(path: FsPath, bytes: ByteArray): Outcome<Unit> {
        val file = File(path.text)
        return try {
            val parent = file.absoluteFile.parentFile
            if (parent != null && !parent.isDirectory && !parent.mkdirs() && !parent.isDirectory) {
                return failure(
                    FileTextProvider.text.stageWrite,
                    FileTextProvider.text.dirNotCreatable(parent.absolutePath),
                    FileTextProvider.text.hintWriteDir,
                )
            }
            file.writeBytes(bytes)
            Outcome.Ok(Unit)
        } catch (e: IOException) {
            failure(FileTextProvider.text.stageWrite, FileTextProvider.text.fileNotWritable(file.absolutePath), FileTextProvider.text.hintWrite, e)
        } catch (e: SecurityException) {
            failure(FileTextProvider.text.stageWrite, FileTextProvider.text.fileNotWritableDenied(file.absolutePath), FileTextProvider.text.hintPermission, e)
        }
    }

    /** 整个文件一次换上。七条规矩全在 [AtomicFiles] 里。 */
    fun writeAtomically(path: FsPath, bytes: ByteArray, keepPrevious: Boolean = false): Outcome<Unit> =
        AtomicFiles.write(File(path.text), bytes, keepPrevious)

    /**
     * 建出整条目录链。目录已经存在算成功。
     *
     * 内部走 [ensureDirs]：幂等，并发建同一棵树不会被判成失败。
     */
    fun makeDirs(dir: FsPath): Outcome<Unit> = ensureDirs(dir)

    /**
     * 幂等地建出整条目录链（含中间层）。
     *
     * 为什么不用 `File.mkdirs()`：两个线程同时建同一棵树时，后到的那个拿到 false，
     * 会被误判成「建不出目录」。下载器是十几个协程同时往同一个 `assets/objects/xx`
     * 里写的，就是这么踩的（实测 `file-3.bin.part` 报「系统找不到指定的路径」）。
     * 目录已经存在算成功。
     */
    fun ensureDirs(dir: FsPath): Outcome<Unit> {
        val file = File(dir.text)
        return try {
            // Files.createDirectories 本身就是幂等的：同名目录已经建好时照样返回成功。
            Files.createDirectories(file.toPath())
            Outcome.Ok(Unit)
        } catch (e: FileAlreadyExistsException) {
            // 中途有同名文件挡路，不是并发问题，照实说。
            failure(FileTextProvider.text.stageMakeDir, FileTextProvider.text.dirNotCreatableFileThere(dir.text), FileTextProvider.text.hintWriteDir, e)
        } catch (e: IOException) {
            failure(FileTextProvider.text.stageMakeDir, FileTextProvider.text.dirNotCreatable(dir.text), FileTextProvider.text.hintWriteDir, e)
        } catch (e: SecurityException) {
            failure(FileTextProvider.text.stageMakeDir, FileTextProvider.text.dirNotCreatableDenied(dir.text), FileTextProvider.text.hintPermission, e)
        }
    }

    /** 删一个文件或一个**空**目录。目录里还有东西时拒绝，理由写进 FailureReason。 */
    fun delete(path: FsPath): Outcome<Unit> {
        val file = File(path.text)
        return try {
            if (!file.exists()) return Outcome.Ok(Unit)
            if (file.isDirectory && (file.listFiles()?.isNotEmpty() == true)) {
                return failure(
                    FileTextProvider.text.stageDelete,
                    FileTextProvider.text.dirNotEmpty(file.absolutePath),
                    FileTextProvider.text.hintDeleteNotEmpty,
                )
            }
            if (file.delete() || !file.exists()) {
                Outcome.Ok(Unit)
            } else {
                failure(FileTextProvider.text.stageDelete, FileTextProvider.text.notDeletable(file.absolutePath), FileTextProvider.text.hintDeleteBusy)
            }
        } catch (e: SecurityException) {
            failure(FileTextProvider.text.stageDelete, FileTextProvider.text.notDeletableDenied(file.absolutePath), FileTextProvider.text.hintPermission, e)
        }
    }

    /**
     * 连根删掉整棵树。
     *
     * 与 [delete] 分开是有意的：[delete] 的「目录非空就拒绝」是为了让调用方先想清楚顺序，
     * 而「这个世界的目录整个不要了」这种场景本来就没有顺序可言。
     */
    fun deleteTree(path: FsPath): Outcome<Unit> {
        val file = File(path.text)
        return try {
            if (!file.exists()) return Outcome.Ok(Unit)
            if (file.deleteRecursively() || !file.exists()) {
                Outcome.Ok(Unit)
            } else {
                failure(FileTextProvider.text.stageDelete, FileTextProvider.text.notDeletable(file.absolutePath), FileTextProvider.text.hintDeleteBusy)
            }
        } catch (e: SecurityException) {
            failure(FileTextProvider.text.stageDelete, FileTextProvider.text.notDeletableDenied(file.absolutePath), FileTextProvider.text.hintPermission, e)
        }
    }

    fun move(from: FsPath, to: FsPath, replace: Boolean = false): Outcome<Unit> {
        val source = File(from.text)
        val target = File(to.text)
        return try {
            val options = if (replace) {
                arrayOf(StandardCopyOption.REPLACE_EXISTING)
            } else {
                emptyArray()
            }
            Files.move(source.toPath(), target.toPath(), *options)
            Outcome.Ok(Unit)
        } catch (e: NoSuchFileException) {
            missing(FileTextProvider.text.stageMove, source)
        } catch (e: DirectoryNotEmptyException) {
            failure(
                FileTextProvider.text.stageMove,
                FileTextProvider.text.moveTargetBlocked(target.absolutePath),
                FileTextProvider.text.hintClearTarget,
                e,
            )
        } catch (e: IOException) {
            failure(FileTextProvider.text.stageMove, FileTextProvider.text.notMovable(from.text, to.text), FileTextProvider.text.hintWrite, e)
        } catch (e: SecurityException) {
            failure(FileTextProvider.text.stageMove, FileTextProvider.text.notMovableDenied(from.text), FileTextProvider.text.hintPermission, e)
        }
    }

    fun copy(
        from: FsPath,
        to: FsPath,
        onProgress: (copied: Long, total: Long) -> Unit = { _, _ -> },
    ): Outcome<Long> {
        val source = File(from.text)
        val target = File(to.text)
        return try {
            if (!source.isFile) return missing(FileTextProvider.text.stageCopy, source)
            val total = source.length()
            val parent = target.absoluteFile.parentFile
            if (parent != null && !parent.isDirectory && !parent.mkdirs() && !parent.isDirectory) {
                return failure(FileTextProvider.text.stageCopy, FileTextProvider.text.dirNotCreatable(parent.absolutePath), FileTextProvider.text.hintWriteDir)
            }
            var copied = 0L
            source.inputStream().buffered(BUFFER_BYTES).use { input ->
                FileOutputStream(target).buffered(BUFFER_BYTES).use { out ->
                    val buffer = ByteArray(BUFFER_BYTES)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        copied += read
                        onProgress(copied, total)
                    }
                }
            }
            Outcome.Ok(copied)
        } catch (e: NoSuchFileException) {
            missing(FileTextProvider.text.stageCopy, source)
        } catch (e: IOException) {
            failure(FileTextProvider.text.stageCopy, FileTextProvider.text.notCopyable(from.text, to.text), FileTextProvider.text.hintWrite, e)
        } catch (e: SecurityException) {
            failure(FileTextProvider.text.stageCopy, FileTextProvider.text.notCopyableDenied(from.text), FileTextProvider.text.hintPermission, e)
        }
    }

    /**
     * 把一段字节流落到 [to] 上，返回写了多少字节。
     *
     * 存在的理由和 [openOutput] 一样：外面拿到的是一个 `InputStream`（安卓那边来自
     * `ContentResolver`，是系统给的，没法变成路径），而写盘规矩只该有一份 ——
     * 父目录怎么建、半截文件怎么处理，都跟 [copy] 保持一致。
     *
     * 写一半失败时把目标删掉：留下半截库文件比没有更糟，加载时它会先崩在别的地方。
     */
    fun writeFrom(source: InputStream, to: FsPath): Outcome<Long> {
        val target = File(to.text)
        val sink = openOutput(to) ?: return failure(
            FileTextProvider.text.stageWriteStream,
            FileTextProvider.text.fileNotWritable(to.text),
            FileTextProvider.text.hintWriteDir,
        )
        return try {
            var copied = 0L
            sink.buffered(BUFFER_BYTES).use { out ->
                val buffer = ByteArray(BUFFER_BYTES)
                while (true) {
                    val read = source.read(buffer)
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                    copied += read
                }
            }
            Outcome.Ok(copied)
        } catch (e: IOException) {
            runCatching { target.delete() }
            failure(FileTextProvider.text.stageWriteStream, FileTextProvider.text.writeInterrupted(to.text), FileTextProvider.text.hintWrite, e)
        } catch (e: SecurityException) {
            runCatching { target.delete() }
            failure(FileTextProvider.text.stageWriteStream, FileTextProvider.text.pathNotWritableDenied(to.text), FileTextProvider.text.hintPermission, e)
        }
    }

    fun digest(path: FsPath, algorithm: String = "SHA-1"): Outcome<String> {
        val file = File(path.text)
        return try {
            if (!file.isFile) return missing(FileTextProvider.text.stageDigest, file)
            val md = MessageDigest.getInstance(algorithm)
            file.inputStream().buffered(BUFFER_BYTES).use { input ->
                val buffer = ByteArray(BUFFER_BYTES)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    md.update(buffer, 0, read)
                }
            }
            Outcome.Ok(md.digest().joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) })
        } catch (e: NoSuchFileException) {
            missing(FileTextProvider.text.stageDigest, file)
        } catch (e: IOException) {
            failure(FileTextProvider.text.stageDigest, FileTextProvider.text.digestFailed(file.absolutePath), FileTextProvider.text.hintRead, e)
        } catch (e: java.security.NoSuchAlgorithmException) {
            failure(FileTextProvider.text.stageDigest, FileTextProvider.text.unknownDigestAlgorithm(algorithm), null, e)
        }
    }

    /**
     * 解析成规范路径（`.`、`..`、符号链接、8.3 短名都折掉），一律 `/` 分隔。
     *
     * 这里**故意不用 [PathCompare.resolve]**：那个是「算不出来就退回绝对路径」的宽松版，
     * 适合只问一句是或否；而这个函数要把「解析失败」如实报出来。
     */
    fun resolve(path: FsPath): Outcome<FsPath> {
        val file = File(path.text)
        return try {
            Outcome.Ok(FsPath(file.canonicalFile.path.replace('\\', '/')))
        } catch (e: IOException) {
            failure(FileTextProvider.text.stageResolve, FileTextProvider.text.notResolvable(file.absolutePath), null, e)
        } catch (e: SecurityException) {
            failure(FileTextProvider.text.stageResolve, FileTextProvider.text.notResolvableDenied(file.absolutePath), FileTextProvider.text.hintPermission, e)
        }
    }

    /** 解析之后才比，所以符号链接绕不出去。用 [PathCompare] 那套（大小写按平台）。 */
    fun isInside(child: FsPath, parent: FsPath): Outcome<Boolean> =
        Outcome.Ok(PathCompare.isInside(File(child.text), File(parent.text)))

    // ---- 以下是「只问一句是或否」的便捷读法：读不出来就当作没有，不抛也不返 Failed ----

    fun exists(path: FsPath): Boolean = File(path.text).exists()

    fun isFile(path: FsPath): Boolean = File(path.text).isFile

    fun isDirectory(path: FsPath): Boolean = File(path.text).isDirectory

    fun lengthOrZero(path: FsPath): Long = runCatching { File(path.text).length() }.getOrDefault(0L)

    /**
     * 这个位置还能写多少字节；读不出来时返 -1（不是 0 —— 0 是「真的满了」）。
     *
     * 用于搬家前的空间预检：目标盘装不下时先说一句，比复制到一半失败好。
     * 目标目录还不存在时沿父目录往上找，找到第一个存在的为止 —— 那才是同一块盘。
     */
    fun usableSpaceAt(path: FsPath): Long {
        var file = File(path.text)
        // 最多往上找十层：正常目录不会深到找不到任何一个存在的祖先。
        var guard = 0
        while (!file.exists() && guard < 10) {
            file = file.parentFile ?: return -1L
            guard++
        }
        if (!file.exists()) return -1L
        return runCatching { file.usableSpace }.getOrDefault(-1L)
    }

    /** 这个位置所在的卷有多少空间；读不出来返 -1。与 [usableSpaceAt] 同一套向上找的逻辑。 */
    fun totalSpaceAt(path: FsPath): Long {
        var file = File(path.text)
        var guard = 0
        while (!file.exists() && guard < 10) {
            file = file.parentFile ?: return -1L
            guard++
        }
        if (!file.exists()) return -1L
        return runCatching { file.totalSpace }.getOrDefault(-1L)
    }

    fun lastModifiedOrZero(path: FsPath): Long =
        runCatching { File(path.text).lastModified() }.getOrDefault(0L)

    /** 改最后修改时间。只有测试会用到（要造「哪一个更新」这种局面）。 */
    fun setLastModified(path: FsPath, millis: Long): Boolean =
        runCatching { File(path.text).setLastModified(millis) }.getOrDefault(false)

    /** 一层子项。目录不在或读不了就是空表 —— 「没有」和「读不了」对列目录是同一件事。 */
    fun childrenOrEmpty(dir: FsPath): List<FsPath> {
        val file = File(dir.text)
        return runCatching { file.listFiles() }.getOrNull().orEmpty()
            .map { child -> FsPath(absoluteText(child)) }
    }

    /**
     * 走一遍整棵树，把每个**文件**都列出来（目录不列）。
     *
     * [descend] 决定某个子目录要不要进去（`saves/` 用它跳过 `.` 开头的隐藏目录），
     * 根自己永远进去；[maxFiles] 到顶就停，不再往下数。
     *
     * 为什么不返 Outcome：走树中途读不动某一项在 Windows 上很常见（文件正被游戏写着），
     * 这时正确的行为是「跳过去继续」，而不是让整个列表失败。所以读不动的项直接不算。
     */
    fun walkFiles(
        root: FsPath,
        maxFiles: Int = DEFAULT_MAX_FILES,
        descend: (FsPath) -> Boolean = { true },
    ): List<FsPath> {
        val start = File(root.text)
        val files = ArrayList<FsPath>()
        if (!start.exists()) return files
        if (start.isFile) return listOf(root)
        runCatching {
            start.walkTopDown()
                .onEnter { it == start || descend(FsPath(absoluteText(it))) }
                .forEach { entry ->
                    if (files.size >= maxFiles) return@forEach
                    if (entry.isFile) files += FsPath(absoluteText(entry))
                }
        }
        return files
    }

    /**
     * 走一遍整棵树，只为算三个数：多少个文件、共多少字节、最近的修改时间。
     *
     * `descend` 决定某个子目录要不要进去（`saves/` 用它跳过 `.` 开头的隐藏目录）；
     * 根自己永远进去。`maxFiles` 到顶之后不再计数，`truncated` 置真。
     *
     * 为什么不返回每个文件：20 万个 [FsPath] 只是给调用方看三个数，没必要。
     */
    fun measure(
        root: FsPath,
        maxFiles: Int = DEFAULT_MAX_FILES,
        descend: (FsPath) -> Boolean = { true },
    ): TreeTotal {
        val start = File(root.text)
        if (!start.exists()) return TreeTotal();
        if (start.isFile) {
            return TreeTotal(
                files = 1,
                bytes = runCatching { start.length() }.getOrDefault(0L),
                lastModified = runCatching { start.lastModified() }.getOrDefault(0L),
            )
        }
        var files = 0
        var bytes = 0L
        var last = 0L
        var truncated = false
        runCatching {
            start.walkTopDown()
                .onEnter { it == start || descend(FsPath(absoluteText(it))) }
                .forEach { entry ->
                    if (files >= maxFiles) {
                        truncated = true
                        return@forEach
                    }
                    if (entry.isFile) {
                        files++
                        bytes += runCatching { entry.length() }.getOrDefault(0L)
                        val stamp = runCatching { entry.lastModified() }.getOrDefault(0L)
                        if (stamp > last) last = stamp
                    }
                }
        }
        return TreeTotal(files = files, bytes = bytes, lastModified = last, truncated = truncated)
    }

    /**
     * 走一遍整棵树，只在**某一段目录**上停一下（不进它的子目录），把那个目录本身也算一条。
     *
     * 与 [walkFiles] 的唯一区别：`descend` 对某个目录返 false 时，[walkFiles] 是整支都不进去、
     * 连那个目录名都看不到；这里会先把「这里有这么一个目录、它多大」记下来再跳过。
     * 「日志占了多少」这种问题要的正是这个数字 —— 用户不在乎日志里有几个子目录。
     *
     * [onDir] 收到的是那个目录的**绝对路径**与它整棵树的统计（走内部那遍是为了拿大小，
     * 不为别的）。所以它比 [walkFiles] 贵，只在「要算出每个目录占多大」时用。
     *
     * 读不动的子项跳过、不抛；[maxFiles] 数到顶就停并把 truncated 置真（与 [measure] 同一口径）。
     */
    fun walkTree(
        root: FsPath,
        maxFiles: Int = DEFAULT_MAX_FILES,
        descend: (FsPath) -> Boolean = { true },
        onDir: (FsPath, TreeTotal) -> Unit,
    ): TreeTotal {
        val start = File(root.text)
        if (!start.exists()) return TreeTotal()
        if (start.isFile) {
            val single = TreeTotal(files = 1, bytes = lengthOrZero(root), lastModified = lastModifiedOrZero(root))
            onDir(root, single)
            return single
        }
        var files = 0
        var bytes = 0L
        var last = 0L
        var truncated = false
        runCatching {
            start.walkTopDown()
                .onEnter { entry ->
                    val path = FsPath(absoluteText(entry))
                    if (entry == start) return@onEnter true
                    if (truncated) return@onEnter false
                    val sub = measure(path, maxFiles - files)
                    if (sub.truncated) truncated = true
                    files += sub.files
                    bytes += sub.bytes
                    if (sub.lastModified > last) last = sub.lastModified
                    if (descend(path)) {
                        true
                    } else {
                        onDir(path, sub)
                        false
                    }
                }
                .forEach { entry ->
                    if (entry == start) return@forEach
                    if (entry.isFile) {
                        files++
                        bytes += runCatching { entry.length() }.getOrDefault(0L)
                        val stamp = runCatching { entry.lastModified() }.getOrDefault(0L)
                        if (stamp > last) last = stamp
                    }
                }
        }
        return TreeTotal(files = files, bytes = bytes, lastModified = last, truncated = truncated)
    }

    /**
     * 一个文件或一整棵树，拷进 [to]（`File.copyRecursively` 的替身）。
     *
     * [skipExisting] 为真时，目标里已经有的同名项整支跳过、不往下走：`true` 的那支也**不覆盖**，
     * 这是「导入存档 / 合并目录」默认该有的行为 —— 悄悄覆盖等于替用户删了他那份。
     *
     * [onSkipped] / [onFailed] 收的是**相对 [from] 的路径**，界面直接拿来列一行。
     * 一个文件读不动不该让整次复制失败，所以失败项收集起来继续走；真到「目标根本建不出来」
     * 才返 `Failed`。
     */
    fun copyTree(
        from: FsPath,
        to: FsPath,
        skipExisting: Boolean = true,
        onProgress: (files: Int, bytes: Long) -> Unit = { _, _ -> },
        onSkipped: (relative: String) -> Unit = {},
        onFailed: (relative: String, reason: String) -> Unit = { _, _ -> },
    ): Outcome<CopyTotal> {
        val source = File(from.text)
        if (!source.exists()) return missing(FileTextProvider.text.stageCopy, source)
        val target = File(to.text)
        if (!target.exists() && !target.mkdirs() && !target.isDirectory) {
            return failure(FileTextProvider.text.stageCopy, FileTextProvider.text.targetDirNotCreatable(target.absolutePath), FileTextProvider.text.hintWriteDir)
        }
        var files = 0
        var bytes = 0L
        var skipped = 0
        var failed = 0
        val rootLen = absoluteText(source).length
        fun relative(file: File): String {
            val text = absoluteText(file)
            return if (text.length > rootLen) text.substring(rootLen).trimStart('/') else text
        }

        if (source.isFile) {
            val dest = File(target, source.name)
            return try {
                if (skipExisting && dest.exists()) {
                    Outcome.Ok(CopyTotal(files = 0, bytes = 0L, skipped = 1, failed = 0))
                } else {
                    val size = copyInto(source, dest)
                    Outcome.Ok(CopyTotal(files = 1, bytes = size, skipped = 0, failed = 0))
                }
            } catch (e: IOException) {
                failure(FileTextProvider.text.stageCopy, FileTextProvider.text.notCopyableFrom(source.absolutePath), FileTextProvider.text.hintWrite, e)
            } catch (e: SecurityException) {
                failure(FileTextProvider.text.stageCopy, FileTextProvider.text.notCopyableDeniedFrom(source.absolutePath), FileTextProvider.text.hintPermission, e)
            }
        }

        try {
            source.walkTopDown().forEach { entry ->
                if (entry == source) return@forEach
                val dest = File(target, relative(entry))
                if (entry.isDirectory) {
                    if (!dest.isDirectory && !dest.mkdirs() && !dest.isDirectory) {
                        failed++
                        onFailed(relative(entry), FileTextProvider.text.copyDirFailed)
                    }
                    return@forEach
                }
                if (skipExisting && dest.exists()) {
                    skipped++
                    onSkipped(relative(entry))
                    return@forEach
                }
                try {
                    files++
                    bytes += copyInto(entry, dest)
                    onProgress(files, bytes)
                } catch (e: IOException) {
                    failed++
                    onFailed(relative(entry), e.message ?: FileTextProvider.text.copyFailedFallback)
                } catch (e: SecurityException) {
                    failed++
                    onFailed(relative(entry), FileTextProvider.text.copyDenied)
                }
            }
        } catch (e: SecurityException) {
            failed++
            onFailed("", FileTextProvider.text.copyReadDenied(source.absolutePath))
        }
        return Outcome.Ok(CopyTotal(files = files, bytes = bytes, skipped = skipped, failed = failed))
    }

    private fun copyInto(source: File, target: File): Long {
        // 同样的理由：并发下 mkdirs() 会返回 false，别让它拖垮这一件的复制。
        if (ensureDirsOf(target) !is Outcome.Ok) throw IOException(FileTextProvider.text.dirNotCreatable(target.parent))
        Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        return runCatching { source.length() }.getOrDefault(0L)
    }

    /**
     * 改名（同一块盘上瞬时、不复制内容）。
     *
     * 与 [move] 的区别是**撞名怎么办**：[move] 撞名就失败了事，这里会往后加 `-1`、`-2` 试，
     * 最多九次。理由是它的调用方要的是「把这个目录挪到一边去」，名字被占了不该让整件事失败。
     *
     * 返回真正用上的目标路径；九次都撞就返 `Failed`（这时磁盘上什么都没变）。
     */
    fun rename(from: FsPath, to: FsPath): Outcome<FsPath> {
        val source = File(from.text)
        val target = File(to.text)
        if (!source.exists()) return missing(FileTextProvider.text.stageMove, source)
        if (ensureDirsOf(target) !is Outcome.Ok) {
            return failure(FileTextProvider.text.stageMove, FileTextProvider.text.dirNotCreatable(target.parent), FileTextProvider.text.hintWrite)
        }
        val parent = target.absoluteFile.parentFile
        try {
            if (!target.exists()) {
                Files.move(source.toPath(), target.toPath())
                return Outcome.Ok(to)
            }
            var n = 1
            while (n <= 9) {
                val candidate = File(parent, target.name + "-" + n)  // parent is guaranteed: ensureDirsOf above already created it
                if (!candidate.exists()) {
                    Files.move(source.toPath(), candidate.toPath())
                    return Outcome.Ok(FsPath(absoluteText(candidate)))
                }
                n++
            }
            return failure(FileTextProvider.text.stageMove, FileTextProvider.text.renameTaken(target.absolutePath), FileTextProvider.text.hintRenameRetry)
        } catch (e: IOException) {
            return failure(FileTextProvider.text.stageMove, FileTextProvider.text.renameFailed(from.text, to.text), FileTextProvider.text.hintBusy, e)
        } catch (e: SecurityException) {
            return failure(FileTextProvider.text.stageMove, FileTextProvider.text.renameDenied(from.text), FileTextProvider.text.hintPermission, e)
        }
    }

    /** 给一个目标文件建好它所在的目录。并发安全，见 [ensureDirs]。 */
    private fun ensureDirsOf(target: File): Outcome<Unit> =
        target.absoluteFile.parentFile
            ?.let { ensureDirs(FsPath(it.absolutePath.replace('\\', '/'))) }
            ?: Outcome.Ok(Unit)

    /** 这个路径是不是一个符号链接（或者是它的祖先）。读不动就当不是。 */
    fun isLink(path: FsPath): Boolean =
        runCatching { Files.isSymbolicLink(File(path.text).toPath()) }.getOrDefault(false)

    /** 文件的大小；不是文件或读不出来就是 0。 */
    fun sizeOrZero(path: FsPath): Long = runCatching { File(path.text).length() }.getOrDefault(0L)

    /** 在读之前先问一句「这几个名字里谁在」。批量判断用，省得每处各拼一遍 [stat]。 */
    fun kindsOf(paths: List<FsPath>): Map<FsPath, PathKind> = paths.associateWith { path ->
        val file = File(path.text)
        when {
            file.isFile -> PathKind.FILE
            file.isDirectory -> PathKind.DIRECTORY
            file.exists() -> PathKind.OTHER
            else -> PathKind.MISSING
        }
    }

    /**
     * 打开一个写入句柄。失败返 null（调用方自己决定怎么说）。
     *
     * 存在的理由：压缩包这一面**不进路径契约**（docs/69 §六第 2 条），
     * 而 `ZipOutputStream` 要的正好是一个 `OutputStream`。
     */
    fun openOutput(path: FsPath): OutputStream? {
        val file = File(path.text)
        return try {
            // 建目录走 ensureDirs 而不是 mkdirs()：并发建同一棵树时 mkdirs() 会返回 false，
            // 这里会误当成建不出目录。
            file.absoluteFile.parentFile?.let { ensureDirs(FsPath(it.absolutePath.replace('\\', '/'))) }
            file.outputStream()
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        }
    }

    /** 打开一个读取句柄。失败返 null。理由同上。 */
    fun openInput(path: FsPath): InputStream? {
        val file = File(path.text)
        return try {
            if (!file.isFile) null else file.inputStream()
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        }
    }

    /** 整个文件一次换上（原子替换）。七条规矩全在 [AtomicFiles] 里。 */
    fun replace(temp: FsPath, target: FsPath): Outcome<Unit> =
        AtomicFiles.replace(File(temp.text), File(target.text))

    /** 相对路径，一律 `/`。两个路径先各自解析再比，绕不出根目录。 */
    fun relativeText(root: FsPath, file: FsPath): String? =
        PathCompare.relativeText(File(root.text), File(file.text))

    /**
     * 把一段字符串变成路径：抹掉两侧空白与引号，补绝对，统一 `/`。
     *
     * 真正的活儿在契约层的 [parsePath]：它不碰盘，所以对拔掉的移动硬盘、还没下完的目标路径都成立。
     * 这一层只是把「当前工作目录」与「盘根」这两个平台参数补上 —— `user.dir` 是会变的，
     * 契约层的调用方要自己决定什么时候取一次。盘根见 [rootDriveText]。
     */
    fun parsePath(text: String): FsPath = parsePath(text, FsPath(workingDirText()), rootDriveText())

    /**
     * 把一个相对名字接到 [parent] 下面，返回**绝对**路径。
     *
     * [name] 里带分隔符时照接（`versions/1.20.1` 接到 `C:/mc` 就是 `C:/mc/versions/1.20.1`），
     * 别的什么都不做 —— 越界判断是调用方在不同时机各自决定的事（见 docs/69 §五），
     * 这里替它挡反而会让「这个路径到底指哪儿」说不清。
     */
    fun join(parent: FsPath, name: String): FsPath =
        parsePath(parent.text + "/" + name, FsPath(workingDirText()), rootDriveText())

    /**
     * 打开一个 zip 写入器。打不开返 null。
     *
     * 压缩包这一面**不进路径契约**（docs/69 §六第 2 条），所以封装在这里：
     * 调用方只需要「按名字塞一个文件进去」，不用碰 `ZipOutputStream`。
     */
    fun openZipWriter(path: FsPath): ZipWriter? {
        val out = openOutput(path) ?: return null
        return try {
            ZipWriter(ZipOutputStream(out))
        } catch (e: IOException) {
            runCatching { out.close() }
            null
        }
    }

    /** 打开一个 zip 读取器。打不开返 null（文件不在、不是 zip、被占着）。 */
    fun openZipReader(path: FsPath): ZipReader? {
        val file = File(path.text)
        if (!file.isFile) return null
        return try {
            ZipReader(ZipFile(file))
        } catch (e: IOException) {
            null
        } catch (e: java.util.zip.ZipException) {
            null
        } catch (e: SecurityException) {
            null
        }
    }
    private fun missing(stage: String, file: File): Outcome<Nothing> = failure(
        stage,
        FileTextProvider.text.fileMissing(file.absolutePath),
        FileTextProvider.text.fileMissingHint,
    )

    private fun failure(stage: String, message: String, hint: String?, cause: Throwable? = null): Outcome<Nothing> =
        Outcome.Failed(FailureReason(stage = stage, message = message, cause = cause, hint = hint))

    /** 一律 `/` 分隔的绝对路径，交给 [FsPath]。 */
    private fun absoluteText(file: File): String = file.absolutePath.replace('\\', '/')

    /** 当前工作目录，`/` 分隔。`user.dir` 取不到时退回空串（契约层会把它当「没有工作目录」处理）。 */
    private fun workingDirText(): String = System.getProperty("user.dir")?.replace('\\', '/') ?: ""

    /**
     * 当前工作目录所在的盘根，形如 `C:`。
     *
     * 为什么需要它：`/mc` 这种只有盘根、没有盘符的写法，在 Windows 上 `File` 会补成当前盘
     * （`C:/mc`），在 Linux 上就是字面意思。契约层不碰盘，补盘符这件事只能从这一层递进去。
     * 工作目录取不到时返回空串，那时 `/mc` 原样保留。
     */
    private fun rootDriveText(): String {
        val dir = workingDirText()
        return if (dir.length >= 2 && dir[1] == ':' && dir[0].isLetter()) dir.substring(0, 2) + "/" else ""
    }

    const val BUFFER_BYTES: Int = 64 * 1024

    /** 一次最多数多少个文件，防止扫到盘根目录时卡死。 */
    const val DEFAULT_MAX_FILES: Int = 200_000

    private fun isWindows(): Boolean =
        (System.getProperty("os.name") ?: "").lowercase().contains("windows")
}

/**
 * 往一个 zip 里按名字塞文件。
 *
 * 只在 [LocalFiles.openZipWriter] 里造得出来；[close] 必须调（它负责写中央目录，
 * 少了这一步打出来的是个坏包）。
 */
class ZipWriter internal constructor(private val out: ZipOutputStream) : java.io.Closeable {

    /**
     * 把一个文件按 [name] 塞进去。
     *
     * **写不动就抛 [IOException]，让整包作废** —— 这是有意的：半份 zip 比没有更糟，
     * 用户会以为备份成了，真要用的时候才发现缺了区块。
     */
    fun put(name: String, source: FsPath) {
        val input = LocalFiles.openInput(source) ?: throw IOException(FileTextProvider.text.fileNotReadable(source.text))
        input.use {
            out.putNextEntry(ZipEntry(name))
            it.copyTo(out)
            out.closeEntry()
        }
    }

    /**
     * 把一段文本按 [name] 塞进去，UTF-8 编码。
     *
     * 与 [put] 分开是因为调用方手上常常只有字符串（包里那份元信息），
     * 为了塞它先落一个临时文件再删掉毫无意义。
     */
    fun putText(name: String, text: String) {
        out.putNextEntry(ZipEntry(name))
        out.write(text.toByteArray(Charsets.UTF_8))
        out.closeEntry()
    }

    /** 关掉并写出中央目录。**这一步失败会抛** —— 少了它打出来的是个坏包。 */
    override fun close() {
        out.close()
    }
}

/** 从一个 zip 里按名字取内容。只在 [LocalFiles.openZipReader] 里造得出来。 */
class ZipReader internal constructor(private val archive: ZipFile) : java.io.Closeable {

    /** 一个条目。给「有没有、多大、是不是目录」这类判断用。 */
    data class Entry(val name: String, val isDirectory: Boolean, val size: Long)

    /** 所有**文件**条目（目录条目不要）。 */
    fun names(): List<String> = archive.entries().asSequence()
        .filter { !it.isDirectory }
        .map { it.name }
        .toList()

    /**
     * 所有条目，**含目录**，按 zip 里的顺序。
     *
     * 与 [names] 分开是因为两件事：列清单时目录条目是噪声，而「这个包有没有 shaders/ 目录」
     * 只能靠目录条目或前缀判断（zip 允许空目录只留一条 `shaders/`）。
     */
    fun entries(): List<Entry> = archive.entries().asSequence()
        .map { Entry(it.name, it.isDirectory, it.size) }
        .toList()

    /** 有没有这个条目。目录要带尾斜杠（zip 的约定）。 */
    fun contains(name: String): Boolean = archive.getEntry(name) != null

    /** 按名字读成文本（UTF-8）；条目不在返 null。**读不动会抛 [IOException]。** */
    fun readText(name: String): String? {
        val bytes = readBytes(name) ?: return null
        return String(bytes, Charsets.UTF_8)
    }

    /**
     * 按名字读成字节；条目不在返 null。**读不动会抛 [IOException]。**
     *
     * 一次读进内存：调用方自己管大小上限（读图标的两个地方都按几百 KB 封顶）。要拷大文件请用 [extract]。
     */
    fun readBytes(name: String): ByteArray? {
        val entry = archive.getEntry(name) ?: return null
        return archive.getInputStream(entry).use { it.readBytes() }
    }

    /** 条目不在时返 false；**读不动会抛 [IOException]**，让调用方整次还原作废。 */
    fun extract(name: String, target: FsPath): Boolean {
        val entry = archive.getEntry(name) ?: return false
        val out = LocalFiles.openOutput(target) ?: throw IOException(FileTextProvider.text.fileNotWritable(target.text))
        archive.getInputStream(entry).use { input ->
            out.use { sink -> input.copyTo(sink) }
        }
        return true
    }

    override fun close() {
        archive.close()
    }
}
/**
 * 一次树复制的四个数（`LocalFiles.copyTree`）。
 *
 * 不返 `Outcome<Unit>`：全成功是常态，而调用方每次都要说「拷了几个、跳过几个、几个没拷成」。
 */
data class CopyTotal(
    val files: Int = 0,
    val bytes: Long = 0L,
    val skipped: Int = 0,
    val failed: Int = 0,
)

/** [LocalFiles.measure] 的三个数。 */
data class TreeTotal(
    val files: Int = 0,
    val bytes: Long = 0L,
    val lastModified: Long = 0L,
    val truncated: Boolean = false,
)
