package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.normalized
import io.github.huang404yan.platypus.core.contract.settings.ConfigFiles
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.AtomicFiles
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFile
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

// 按索引文件路径共享同一把锁：同一进程里不同页面可能各 new 一个仓库指向同一 instances.json，
// 各锁各的时候「读-改-写」会互相覆盖，并发安装就会丢登记。
private val instanceRepositoryMutexes = ConcurrentHashMap<String, Mutex>()

private fun instanceRepositoryMutex(indexFile: FsPath): Mutex {
    val text = indexFile.normalized().text
    val key = if (LocalFiles.caseInsensitive) text.lowercase() else text
    return instanceRepositoryMutexes.computeIfAbsent(key) { Mutex() }
}

/**
 * 以单个 JSON 文件保存实例登记的仓库。
 *
 * 选文件而不是数据库：实例数量是个位数，人眼能直接看、出错能手工修、导入导出就是拷文件。
 * 写入走「临时文件 + 原子替换」，中途崩溃不会留下半个 JSON。
 *
 * 与 [InstanceScanner] 的分工：这里只存「本启动器建过 / 用户改过的实例」；扫描出来的外部
 * 实例不进文件，靠 [mergeInstances] 在展示层合并。
 */
class JsonInstanceRepository(
    private val indexFile: FsPath,
    private val strings: UiStrings = UiStringsZhCn,
) : InstanceRepository {

    private val mutex = instanceRepositoryMutex(indexFile)
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        encodeDefaults = true
    }

    /** 索引文件路径（UI 上用来告诉用户「登记存在哪」）。 */
    val path: String get() = indexFile.text

    override suspend fun list(): List<Instance> = mutex.withLock { read() }

    override suspend fun find(id: String): Instance? = mutex.withLock {
        read().firstOrNull { it.id == id }
    }

    override suspend fun save(instance: Instance) = mutex.withLock {
        require(instance.id.isNotBlank()) { strings.instanceSaveRequiresId() }
        require(instance.directory.isNotBlank()) { strings.instanceSaveRequiresDirectory() }
        val current = read().toMutableList()
        val stored = instance.copy(
            registered = true,
            memoryMb = Instance.clampMemoryMb(instance.memoryMb),
            createdAt = if (instance.createdAt > 0) instance.createdAt else System.currentTimeMillis(),
        )
        val index = current.indexOfFirst { instanceKey(it) == instanceKey(stored) }
        if (index >= 0) current[index] = stored else current += stored
        write(current.sortedBy { it.id })
    }

    override suspend fun remove(id: String) = mutex.withLock {
        val current = read()
        val kept = current.filterNot { it.id == id }
        if (kept.size != current.size) write(kept)
    }

    override suspend fun remove(id: String, directory: String) = mutex.withLock {
        val key = instanceDirectoryKey(directory)
        if (key.isEmpty()) return@withLock
        val current = read()
        val kept = current.filterNot { it.id == id && instanceKey(it) == key }
        if (kept.size != current.size) write(kept)
    }

    /**
     * 同步读一遍磁盘上的登记（不加协程锁）。
     *
     * 只给「删除前确认没有别的实例共用这个目录」这类只读校验用：它要在一个纯同步的
     * core 函数里跑，调不了 suspend 的 list()。真正的增删改仍然走加锁的那几个方法。
     */
    fun snapshot(): List<Instance> = read()

    private fun read(): List<Instance> {
        if (!LocalFiles.isFile(indexFile)) return emptyList()
        val text = (LocalFiles.readText(indexFile) as? Outcome.Ok)?.value.orEmpty()
        if (text.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(Instance.serializer()), text)
                .map { it.copy(registered = true, memoryMb = Instance.clampMemoryMb(it.memoryMb)) }
        }.getOrElse { emptyList() }
    }

    private fun write(instances: List<Instance>) {
        val text = json.encodeToString(ListSerializer(Instance.serializer()), instances)
        val outcome = AtomicFiles.writeText(indexFile.toFile(), text)
        if (outcome is Outcome.Failed) {
            throw IllegalStateException(AtomicFiles.oneLine(outcome.reason), outcome.reason.cause)
        }
    }

    companion object {
        /** 默认索引位置：<gameRoot>/platypus/instances.json，与 versions/ 平级但不干扰扫描。 */
        fun defaultIndexFile(gameRoot: FsPath): FsPath = ConfigFiles.under(gameRoot).instances
    }
}
