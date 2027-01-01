package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.normalized
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles

// 目标目录分配/复制是同步文件操作：按 versions 根或目标目录建键的进程内监视器锁。
private val instanceMonitorLocks = java.util.concurrent.ConcurrentHashMap<String, Any>()

private fun monitorKey(path: FsPath): String {
    val text = path.normalized().text
    return if (LocalFiles.caseInsensitive) text.lowercase() else text
}

/** 同一 gameDir 下的「挑空位 + 复制版本壳」必须整体串行，否则两个任务会挑到同一个 `_2`。 */
internal fun <T> withInstanceAllocationLock(gameRoot: FsPath, block: () -> T): T {
    val lock = instanceMonitorLocks.computeIfAbsent("alloc|" + monitorKey(gameRoot)) { Any() }
    return synchronized(lock) { block() }
}

/** 直接调用 [InstanceDuplicator.duplicate] 的入口（复制实例/导入）也按目标目录互斥，避免同时写同一新目录。 */
internal fun <T> withDuplicateTargetLock(targetDir: FsPath, block: () -> T): T {
    val lock = instanceMonitorLocks.computeIfAbsent("dup|" + monitorKey(targetDir)) { Any() }
    return synchronized(lock) { block() }
}
