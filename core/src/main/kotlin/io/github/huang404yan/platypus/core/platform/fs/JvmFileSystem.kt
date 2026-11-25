package io.github.huang404yan.platypus.core.platform.fs

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FileSystem
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.PathEntry
import io.github.huang404yan.platypus.core.contract.fs.PathStat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [FileSystem] 在本机 JVM 上的实现。全仓唯一一份。
 *
 * 真正的动作全在 [LocalFiles] 里（普通函数），这里只是把每一件挪到 IO 线程上。
 * 分开的理由写在 [LocalFiles] 的类注释里：core 里签名带 `File` 的 275 个函数有 255 个是同步的，
 * 那些地方（`saves/`、`settings/`、`instance/` 的同步仓库）直接调 [LocalFiles] 就行，
 * 只有本来就是挂起、或者将来要换成接口的地方才走这个壳。
 *
 * 这里之所以能出现 `java.io.File`：`platform/` 就是用来装平台实现的（docs/67 §一）。
 * 契约层（`contract/`）那条「不许 import java.*」的规矩由 `checkContractBoundaries` 守着，
 * 这一层反过来是它的落地。
 */
class JvmFileSystem : FileSystem {

    override val caseInsensitive: Boolean = LocalFiles.caseInsensitive

    override suspend fun stat(path: FsPath): Outcome<PathStat> =
        withContext(Dispatchers.IO) { LocalFiles.stat(path) }

    override suspend fun list(dir: FsPath): Outcome<List<PathEntry>> =
        withContext(Dispatchers.IO) { LocalFiles.list(dir) }

    override suspend fun readText(path: FsPath): Outcome<String> =
        withContext(Dispatchers.IO) { LocalFiles.readText(path) }

    override suspend fun readBytes(path: FsPath): Outcome<ByteArray> =
        withContext(Dispatchers.IO) { LocalFiles.readBytes(path) }

    override suspend fun writeText(path: FsPath, text: String): Outcome<Unit> =
        withContext(Dispatchers.IO) { LocalFiles.writeText(path, text) }

    override suspend fun writeBytes(path: FsPath, bytes: ByteArray): Outcome<Unit> =
        withContext(Dispatchers.IO) { LocalFiles.writeBytes(path, bytes) }

    /** 整个文件一次换上。七条规矩全在 [AtomicFiles] 里。 */
    override suspend fun writeAtomically(
        path: FsPath,
        bytes: ByteArray,
        keepPrevious: Boolean,
    ): Outcome<Unit> = withContext(Dispatchers.IO) { LocalFiles.writeAtomically(path, bytes, keepPrevious) }

    override suspend fun makeDirs(dir: FsPath): Outcome<Unit> =
        withContext(Dispatchers.IO) { LocalFiles.makeDirs(dir) }

    override suspend fun delete(path: FsPath): Outcome<Unit> =
        withContext(Dispatchers.IO) { LocalFiles.delete(path) }

    override suspend fun move(from: FsPath, to: FsPath, replace: Boolean): Outcome<Unit> =
        withContext(Dispatchers.IO) { LocalFiles.move(from, to, replace) }

    override suspend fun copy(
        from: FsPath,
        to: FsPath,
        onProgress: (copied: Long, total: Long) -> Unit,
    ): Outcome<Long> = withContext(Dispatchers.IO) { LocalFiles.copy(from, to, onProgress) }

    override suspend fun digest(path: FsPath, algorithm: String): Outcome<String> =
        withContext(Dispatchers.IO) { LocalFiles.digest(path, algorithm) }

    override suspend fun resolve(path: FsPath): Outcome<FsPath> =
        withContext(Dispatchers.IO) { LocalFiles.resolve(path) }

    override suspend fun isInside(child: FsPath, parent: FsPath): Outcome<Boolean> =
        withContext(Dispatchers.IO) { LocalFiles.isInside(child, parent) }

    companion object {
        /** 临时文件后缀，与 [AtomicFiles.TEMP_SUFFIX] 是同一个。 */
        const val TEMP_SUFFIX: String = AtomicFiles.TEMP_SUFFIX

        /** 留旧版本时用的后缀，与 [AtomicFiles.BACKUP_SUFFIX] 是同一个。 */
        const val BACKUP_SUFFIX: String = AtomicFiles.BACKUP_SUFFIX

        const val BUFFER_BYTES: Int = LocalFiles.BUFFER_BYTES
    }
}