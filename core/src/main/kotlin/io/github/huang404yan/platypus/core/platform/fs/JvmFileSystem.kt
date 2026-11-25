package io.github.huang404yan.platypus.core.platform.fs

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FileSystem
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.PathEntry
import io.github.huang404yan.platypus.core.contract.fs.PathKind
import io.github.huang404yan.platypus.core.contract.fs.PathStat
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.DirectoryNotEmptyException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [FileSystem] 在本机 JVM 上的实现。全仓唯一一份。
 *
 * 这里之所以能出现 `java.io.File`：`platform/` 就是用来装平台实现的（docs/67 §一）。
 * 契约层（`contract/`）那条「不许 import java.*」的规矩由 `checkContractBoundaries` 守着，
 * 这一层反过来是它的落地。
 *
 * 几条和实现绑在一起、值得写下来的事实：
 * - **`File.renameTo` 在 Windows 上任不得目标已存在**（返回 false 而不抛），所以原子写必须走
 *   `Files.move(ATOMIC_MOVE, REPLACE_EXISTING)`。这一条是 docs/69 §零 那个 bug 的修法。
 * - **网络盘常常不支持原子改名**，会抛 `AtomicMoveNotSupportedException`；这时只能退成普通移动。
 *   回退策略**只留这一种** —— 现在是 `writeText` 一套、`copyTo` 一套、`delete` 再拷一套，
 *   正是它们把「原文件不动」这个保证弄丢了。
 * - **`canonicalFile` 对不存在的路径也能算**（把能解析的前缀解析掉），所以 [resolve] 用它比
 *   `toRealPath()` 合适：后者对不存在的路径直接抛。
 */
class JvmFileSystem : FileSystem {

    override val caseInsensitive: Boolean = isWindows()

    override suspend fun stat(path: FsPath): Outcome<PathStat> = withContext(Dispatchers.IO) {
        val file = File(path.text)
        try {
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

    override suspend fun list(dir: FsPath): Outcome<List<PathEntry>> = withContext(Dispatchers.IO) {
        val file = File(dir.text)
        if (!file.isDirectory) return@withContext Outcome.Ok(emptyList())
        try {
            val entries = file.listFiles() ?: return@withContext Outcome.Ok(emptyList())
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

    override suspend fun readText(path: FsPath): Outcome<String> = withContext(Dispatchers.IO) {
        val file = File(path.text)
        // 先看存在与否：`File.readText` 在文件不在时抛的是 `FileNotFoundException`，
        // 它属于 IOException 但**不是** NoSuchFileException，catch 那条会漏到「读不出」去。
        // 「文件不在」和「文件在但读不了」对调用方是两件事，不能糊成一句。
        if (!file.exists()) return@withContext missing(STAGE_READ, file)
        try {
            Outcome.Ok(file.readText(Charsets.UTF_8))
        } catch (e: NoSuchFileException) {
            missing(STAGE_READ, file)
        } catch (e: IOException) {
            failure(STAGE_READ, "读不出这个文件：" + file.absolutePath, HINT_READ, e)
        } catch (e: SecurityException) {
            failure(STAGE_READ, "没权限读这个文件：" + file.absolutePath, HINT_PERMISSION, e)
        }
    }

    override suspend fun readBytes(path: FsPath): Outcome<ByteArray> = withContext(Dispatchers.IO) {
        val file = File(path.text)
        if (!file.exists()) return@withContext missing(STAGE_READ, file)
        try {
            Outcome.Ok(file.readBytes())
        } catch (e: NoSuchFileException) {
            missing(STAGE_READ, file)
        } catch (e: IOException) {
            failure(STAGE_READ, "读不出这个文件：" + file.absolutePath, HINT_READ, e)
        } catch (e: SecurityException) {
            failure(STAGE_READ, "没权限读这个文件：" + file.absolutePath, HINT_PERMISSION, e)
        }
    }

    override suspend fun writeText(path: FsPath, text: String): Outcome<Unit> =
        writeBytes(path, text.toByteArray(Charsets.UTF_8))

    override suspend fun writeBytes(path: FsPath, bytes: ByteArray): Outcome<Unit> = withContext(Dispatchers.IO) {
        val file = File(path.text)
        try {
            val parent = file.absoluteFile.parentFile
            if (parent != null && !parent.isDirectory && !parent.mkdirs() && !parent.isDirectory) {
                return@withContext failure(
                    STAGE_WRITE,
                    "建不出目录：" + parent.absolutePath,
                    "看看这个路径能不能写，或者换一个位置。",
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

    override suspend fun writeAtomically(
        path: FsPath,
        bytes: ByteArray,
        keepPrevious: Boolean,
    ): Outcome<Unit> = withContext(Dispatchers.IO) {
        val target = File(path.text)
        val parent = target.absoluteFile.parentFile
        var temp: File? = null
        try {
            if (parent != null && !parent.isDirectory && !parent.mkdirs() && !parent.isDirectory) {
                return@withContext failure(
                    STAGE_WRITE,
                    "建不出目录：" + parent.absolutePath,
                    "看看这个路径能不能写，或者换一个位置。",
                )
            }
            if (keepPrevious && target.isFile) {
                Files.copy(
                    target.toPath(),
                    File(target.absolutePath + BACKUP_SUFFIX).toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
            val scratch = File(parent ?: target.absoluteFile.parentFile, target.name + TEMP_SUFFIX)
            temp = scratch
            FileOutputStream(scratch).use { out ->
                out.write(bytes)
                out.flush()
                out.fd.sync()
            }
            replaceWith(scratch, target)
            Outcome.Ok(Unit)
        } catch (e: IOException) {
            failure(STAGE_WRITE, "写不进这个文件：" + target.absolutePath, HINT_WRITE, e)
        } catch (e: SecurityException) {
            failure(STAGE_WRITE, "没权限写这个文件：" + target.absolutePath, HINT_PERMISSION, e)
        } finally {
            val scratch = temp
            if (scratch != null && scratch.exists()) runCatching { scratch.delete() }
        }
    }

    override suspend fun makeDirs(dir: FsPath): Outcome<Unit> = withContext(Dispatchers.IO) {
        val file = File(dir.text)
        if (file.isDirectory) return@withContext Outcome.Ok(Unit)
        try {
            if (file.mkdirs() || file.isDirectory) {
                Outcome.Ok(Unit)
            } else {
                failure(STAGE_MAKE_DIR, "建不出目录：" + file.absolutePath, "看看这个路径能不能写，或者换一个位置。")
            }
        } catch (e: SecurityException) {
            failure(STAGE_MAKE_DIR, "没权限建这个目录：" + file.absolutePath, HINT_PERMISSION, e)
        }
    }

    override suspend fun delete(path: FsPath): Outcome<Unit> = withContext(Dispatchers.IO) {
        val file = File(path.text)
        try {
            if (!file.exists()) return@withContext Outcome.Ok(Unit)
            if (file.isDirectory && (file.listFiles()?.isNotEmpty() == true)) {
                return@withContext failure(
                    STAGE_DELETE,
                    "这个目录里还有东西，不能直接删：" + file.absolutePath,
                    "要删整棵树得由调用方按自己的顺序来（哪些先删、只读的怎么办、要不要先备份）。",
                )
            }
            if (file.delete() || !file.exists()) {
                Outcome.Ok(Unit)
            } else {
                failure(
                    STAGE_DELETE,
                    "删不掉：" + file.absolutePath,
                    "可能被别的程序占着（游戏、资源管理器、杀毒软件），关掉再试。",
                )
            }
        } catch (e: SecurityException) {
            failure(STAGE_DELETE, "没权限删这个路径：" + file.absolutePath, HINT_PERMISSION, e)
        }
    }

    override suspend fun move(from: FsPath, to: FsPath, replace: Boolean): Outcome<Unit> =
        withContext(Dispatchers.IO) {
            val source = File(from.text)
            val target = File(to.text)
            try {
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

    override suspend fun copy(
        from: FsPath,
        to: FsPath,
        onProgress: (copied: Long, total: Long) -> Unit,
    ): Outcome<Long> = withContext(Dispatchers.IO) {
        val source = File(from.text)
        val target = File(to.text)
        try {
            if (!source.isFile) return@withContext missing(STAGE_COPY, source)
            val total = source.length()
            val parent = target.absoluteFile.parentFile
            if (parent != null && !parent.isDirectory && !parent.mkdirs() && !parent.isDirectory) {
                return@withContext failure(
                    STAGE_COPY,
                    "建不出目录：" + parent.absolutePath,
                    "看看这个路径能不能写，或者换一个位置。",
                )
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

    override suspend fun digest(path: FsPath, algorithm: String): Outcome<String> =
        withContext(Dispatchers.IO) {
            val file = File(path.text)
            try {
                if (!file.isFile) return@withContext missing(STAGE_DIGEST, file)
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

    override suspend fun resolve(path: FsPath): Outcome<FsPath> = withContext(Dispatchers.IO) {
        val file = File(path.text)
        try {
            Outcome.Ok(FsPath(file.canonicalFile.path.replace('\\', '/')))
        } catch (e: IOException) {
            failure(STAGE_RESOLVE, "解析不了这个路径：" + file.absolutePath, null, e)
        } catch (e: SecurityException) {
            failure(STAGE_RESOLVE, "没权限解析这个路径：" + file.absolutePath, HINT_PERMISSION, e)
        }
    }

    override suspend fun isInside(child: FsPath, parent: FsPath): Outcome<Boolean> {
        val resolvedChild = resolve(child)
        if (resolvedChild is Outcome.Failed) return resolvedChild
        val resolvedParent = resolve(parent)
        if (resolvedParent is Outcome.Failed) return resolvedParent
        if (resolvedChild is Outcome.Cancelled || resolvedParent is Outcome.Cancelled) return Outcome.Cancelled
        val c = (resolvedChild as Outcome.Ok).value
        val p = (resolvedParent as Outcome.Ok).value
        val base = p.text.trimEnd('/')
        val self = c.text
        val inside = self.equals(base, ignoreCase = caseInsensitive) ||
            self.startsWith(base + "/", ignoreCase = caseInsensitive)
        return Outcome.Ok(inside)
    }

    private fun missing(stage: String, file: File): Outcome<Nothing> = failure(
        stage,
        "找不到这个文件：" + file.absolutePath,
        "它可能已经被删了，或者落在别的目录里。",
    )

    private fun failure(stage: String, message: String, hint: String?, cause: Throwable? = null): Outcome<Nothing> =
        Outcome.Failed(FailureReason(stage = stage, message = message, cause = cause, hint = hint))

    /** 同目录整体换上。Windows 上目标已存在也成功；网络盘不支持原子改名时退成普通移动。 */
    private fun replaceWith(temp: File, target: File) {
        val source = temp.toPath()
        val dest = target.toPath()
        try {
            Files.move(source, dest, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (e: AtomicMoveNotSupportedException) {
            Files.move(source, dest, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    companion object {
        /** 临时文件后缀。`.tmp` 那套已废弃（docs/69 §四）。 */
        const val TEMP_SUFFIX: String = ".part"

        /** 留旧版本时用的后缀。 */
        const val BACKUP_SUFFIX: String = ".bak"

        const val BUFFER_BYTES: Int = 64 * 1024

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

        private fun isWindows(): Boolean =
            (System.getProperty("os.name") ?: "").lowercase().contains("windows")
    }
}