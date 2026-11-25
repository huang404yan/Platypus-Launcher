package io.github.huang404yan.platypus.core.platform.fs

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.PathEntry
import io.github.huang404yan.platypus.core.contract.fs.PathKind
import io.github.huang404yan.platypus.core.contract.fs.PathStat
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.DirectoryNotEmptyException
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
            failure(STAGE_STAT, "没权限看这个路径：" + file.absolutePath, HINT_PERMISSION, e)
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
            failure(STAGE_LIST, "没权限列这个目录：" + file.absolutePath, HINT_PERMISSION, e)
        }
    }

    fun readText(path: FsPath): Outcome<String> {
        val file = File(path.text)
        if (!file.exists()) return missing(STAGE_READ, file)
        return try {
            Outcome.Ok(file.readText(Charsets.UTF_8))
        } catch (e: NoSuchFileException) {
            missing(STAGE_READ, file)
        } catch (e: IOException) {
            failure(STAGE_READ, "读不出这个文件：" + file.absolutePath, HINT_READ, e)
        } catch (e: SecurityException) {
            failure(STAGE_READ, "没权限读这个文件：" + file.absolutePath, HINT_PERMISSION, e)
        }
    }

    fun readBytes(path: FsPath): Outcome<ByteArray> {
        val file = File(path.text)
        if (!file.exists()) return missing(STAGE_READ, file)
        return try {
            Outcome.Ok(file.readBytes())
        } catch (e: NoSuchFileException) {
            missing(STAGE_READ, file)
        } catch (e: IOException) {
            failure(STAGE_READ, "读不出这个文件：" + file.absolutePath, HINT_READ, e)
        } catch (e: SecurityException) {
            failure(STAGE_READ, "没权限读这个文件：" + file.absolutePath, HINT_PERMISSION, e)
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
                    STAGE_WRITE,
                    "建不出目录：" + parent.absolutePath,
                    HINT_WRITE_DIR,
                )
            }
            file.writeBytes(bytes)
            Outcome.Ok(Unit)
        } catch (e: IOException) {
            failure(STAGE_WRITE, "写不进这个文件：" + file.absolutePath, HINT_WRITE, e)
        } catch (e: SecurityException) {
            failure(STAGE_WRITE, "没权限写这个文件：" + file.absolutePath, HINT_PERMISSION, e)
        }
    }

    /** 整个文件一次换上。七条规矩全在 [AtomicFiles] 里。 */
    fun writeAtomically(path: FsPath, bytes: ByteArray, keepPrevious: Boolean = false): Outcome<Unit> =
        AtomicFiles.write(File(path.text), bytes, keepPrevious)

    fun makeDirs(dir: FsPath): Outcome<Unit> {
        val file = File(dir.text)
        if (file.isDirectory) return Outcome.Ok(Unit)
        return try {
            if (file.mkdirs() || file.isDirectory) {
                Outcome.Ok(Unit)
            } else {
                failure(STAGE_MAKE_DIR, "建不出目录：" + file.absolutePath, HINT_WRITE_DIR)
            }
        } catch (e: SecurityException) {
            failure(STAGE_MAKE_DIR, "没权限建这个目录：" + file.absolutePath, HINT_PERMISSION, e)
        }
    }

    /** 删一个文件或一个**空**目录。目录里还有东西时拒绝，理由写进 FailureReason。 */
    fun delete(path: FsPath): Outcome<Unit> {
        val file = File(path.text)
        return try {
            if (!file.exists()) return Outcome.Ok(Unit)
            if (file.isDirectory && (file.listFiles()?.isNotEmpty() == true)) {
                return failure(
                    STAGE_DELETE,
                    "这个目录里还有东西，不能直接删：" + file.absolutePath,
                    HINT_DELETE_NOT_EMPTY,
                )
            }
            if (file.delete() || !file.exists()) {
                Outcome.Ok(Unit)
            } else {
                failure(STAGE_DELETE, "删不掉：" + file.absolutePath, HINT_DELETE_BUSY)
            }
        } catch (e: SecurityException) {
            failure(STAGE_DELETE, "没权限删这个路径：" + file.absolutePath, HINT_PERMISSION, e)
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
                failure(STAGE_DELETE, "删不掉：" + file.absolutePath, HINT_DELETE_BUSY)
            }
        } catch (e: SecurityException) {
            failure(STAGE_DELETE, "没权限删这个路径：" + file.absolutePath, HINT_PERMISSION, e)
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
            missing(STAGE_MOVE, source)
        } catch (e: DirectoryNotEmptyException) {
            failure(
                STAGE_MOVE,
                "目标目录里还有东西，不能直接盖掉：" + target.absolutePath,
                "换个名字，或者先把目标那棵目录清掉。",
                e,
            )
        } catch (e: IOException) {
            failure(STAGE_MOVE, "搬不动：" + from.text + " → " + to.text, HINT_WRITE, e)
        } catch (e: SecurityException) {
            failure(STAGE_MOVE, "没权限搬这个路径：" + from.text, HINT_PERMISSION, e)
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
            if (!source.isFile) return missing(STAGE_COPY, source)
            val total = source.length()
            val parent = target.absoluteFile.parentFile
            if (parent != null && !parent.isDirectory && !parent.mkdirs() && !parent.isDirectory) {
                return failure(STAGE_COPY, "建不出目录：" + parent.absolutePath, HINT_WRITE_DIR)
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
            missing(STAGE_COPY, source)
        } catch (e: IOException) {
            failure(STAGE_COPY, "复制不动：" + from.text + " → " + to.text, HINT_WRITE, e)
        } catch (e: SecurityException) {
            failure(STAGE_COPY, "没权限复制这个路径：" + from.text, HINT_PERMISSION, e)
        }
    }

    fun digest(path: FsPath, algorithm: String = "SHA-1"): Outcome<String> {
        val file = File(path.text)
        return try {
            if (!file.isFile) return missing(STAGE_DIGEST, file)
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
            missing(STAGE_DIGEST, file)
        } catch (e: IOException) {
            failure(STAGE_DIGEST, "算不出这个文件的摘要：" + file.absolutePath, HINT_READ, e)
        } catch (e: java.security.NoSuchAlgorithmException) {
            failure(STAGE_DIGEST, "不认识的摘要算法：" + algorithm, null, e)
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
            failure(STAGE_RESOLVE, "解析不了这个路径：" + file.absolutePath, null, e)
        } catch (e: SecurityException) {
            failure(STAGE_RESOLVE, "没权限解析这个路径：" + file.absolutePath, HINT_PERMISSION, e)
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

    fun lastModifiedOrZero(path: FsPath): Long =
        runCatching { File(path.text).lastModified() }.getOrDefault(0L)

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
     * 打开一个写入句柄。失败返 null（调用方自己决定怎么说）。
     *
     * 存在的理由：压缩包这一面**不进路径契约**（docs/69 §六第 2 条），
     * 而 `ZipOutputStream` 要的正好是一个 `OutputStream`。
     */
    fun openOutput(path: FsPath): OutputStream? {
        val file = File(path.text)
        return try {
            val parent = file.absoluteFile.parentFile
            if (parent != null && !parent.isDirectory) parent.mkdirs()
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
        "找不到这个文件：" + file.absolutePath,
        "它可能已经被删了，或者落在别的目录里。",
    )

    private fun failure(stage: String, message: String, hint: String?, cause: Throwable? = null): Outcome<Nothing> =
        Outcome.Failed(FailureReason(stage = stage, message = message, cause = cause, hint = hint))

    /** 一律 `/` 分隔的绝对路径，交给 [FsPath]。 */
    private fun absoluteText(file: File): String = file.absolutePath.replace('\\', '/')

    const val BUFFER_BYTES: Int = 64 * 1024

    /** 一次最多数多少个文件，防止扫到盘根目录时卡死。 */
    const val DEFAULT_MAX_FILES: Int = 200_000

    const val STAGE_STAT = "查看路径"
    const val STAGE_LIST = "列目录"
    const val STAGE_READ = "读文件"
    const val STAGE_WRITE = "写文件"
    const val STAGE_MAKE_DIR = "建目录"
    const val STAGE_DELETE = "删文件"
    const val STAGE_MOVE = "搬文件"
    const val STAGE_COPY = "复制文件"
    const val STAGE_DIGEST = "算摘要"
    const val STAGE_RESOLVE = "解析路径"

    private const val HINT_PERMISSION = "这个路径被系统或安全软件挡着，换个位置，或者把占着它的程序关掉。"
    private const val HINT_READ = "文件可能正被别的程序写着，等它写完再试；也可能是盘掉了。"
    private const val HINT_WRITE = "磁盘可能满了，或者文件被别的程序占着。"
    private const val HINT_WRITE_DIR = "看看这个路径能不能写，或者换一个位置。"
    private const val HINT_DELETE_BUSY = "可能被别的程序占着（游戏、资源管理器、杀毒软件），关掉再试。"
    private const val HINT_DELETE_NOT_EMPTY =
        "要删整棵树得由调用方按自己的顺序来（哪些先删、只读的怎么办、要不要先备份）。"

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
        val input = LocalFiles.openInput(source) ?: throw IOException("读不出这个文件：" + source.text)
        input.use {
            out.putNextEntry(ZipEntry(name))
            it.copyTo(out)
            out.closeEntry()
        }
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
        val out = LocalFiles.openOutput(target) ?: throw IOException("写不进这个文件：" + target.text)
        archive.getInputStream(entry).use { input ->
            out.use { sink -> input.copyTo(sink) }
        }
        return true
    }

    override fun close() {
        archive.close()
    }
}
/** [LocalFiles.measure] 的三个数。 */
data class TreeTotal(
    val files: Int = 0,
    val bytes: Long = 0L,
    val lastModified: Long = 0L,
    val truncated: Boolean = false,
)
