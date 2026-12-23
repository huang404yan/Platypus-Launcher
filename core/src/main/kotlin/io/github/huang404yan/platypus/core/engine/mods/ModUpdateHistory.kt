package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.engine.instance.instanceDirectoryKey
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 一次成功的模组更新。旧文件留在 mods 目录里改名停用，回滚时再换回来。 */
@Serializable
data class ModUpdateRecord(
    val id: String,
    val instanceDir: String,
    val modId: String? = null,
    val modName: String,
    val fromVersion: String,
    val toVersion: String,
    val fromFile: String,
    val toFile: String,
    val oldDisabledFile: String? = null,
    val updatedAtMillis: Long,
    val rolledBack: Boolean = false,
    val rolledBackAtMillis: Long? = null,
)

@Serializable
private data class ModUpdateHistoryFile(val records: List<ModUpdateRecord> = emptyList())

/** 更新记录按实例存放在启动器数据目录，保留最近 [MAX_RECORDS] 条。 */
object ModUpdateHistory {
    const val MAX_RECORDS = 50

    /** 已装列表里可更新（查到新版本且判定为 OUTDATED）的文件名。 */
    fun updatableFiles(updates: List<ModUpdateResult>): Set<String> =
        updates.asSequence()
            .filter { it.status == ModUpdateStatus.OUTDATED && it.latest != null }
            .map { it.fileName }
            .toSet()

    /** 只把可更新项稳定地提前，其余条目保持扫描器给的原始顺序。 */
    fun prioritizeUpdatable(entries: List<ModEntry>, updates: List<ModUpdateResult>): List<ModEntry> {
        val files = updatableFiles(updates)
        if (files.isEmpty()) return entries
        return entries.sortedBy { if (it.fileName in files) 0 else 1 }
    }

    fun sameInstance(left: String, right: String): Boolean =
        instanceDirectoryKey(left) == instanceDirectoryKey(right)

    /** 尚未回滚的记录所对应的旧版备份，不应出现在普通的手动启用列表里。 */
    fun hiddenRollbackBackups(records: List<ModUpdateRecord>): Set<String> =
        records.asSequence().filter { !it.rolledBack }.mapNotNull { it.oldDisabledFile }.filter { it.isNotBlank() }.toSet()

    private val mutex = Mutex()
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        encodeDefaults = true
    }

    suspend fun load(file: FsPath, instanceDir: String? = null, limit: Int = Int.MAX_VALUE): List<ModUpdateRecord> =
        mutex.withLock {
            when (val read = read(file)) {
                is Outcome.Ok -> read.value.records
                    .filter { instanceDir == null || sameInstance(it.instanceDir, instanceDir) }
                    .sortedByDescending { it.updatedAtMillis }
                    .take(limit.coerceAtLeast(0))
                else -> emptyList()
            }
        }

    suspend fun loadOutcome(file: FsPath, instanceDir: String? = null, limit: Int = Int.MAX_VALUE): Outcome<List<ModUpdateRecord>> =
        mutex.withLock {
            when (val read = read(file)) {
                is Outcome.Ok -> Outcome.Ok(
                    read.value.records
                        .filter { instanceDir == null || sameInstance(it.instanceDir, instanceDir) }
                        .sortedByDescending { it.updatedAtMillis }
                        .take(limit.coerceAtLeast(0)),
                )
                is Outcome.Failed -> read
                Outcome.Cancelled -> Outcome.Cancelled
            }
        }

    suspend fun append(file: FsPath, record: ModUpdateRecord): Outcome<Unit> = mutex.withLock {
        val current = when (val read = read(file)) {
            is Outcome.Ok -> read.value
            is Outcome.Failed -> return@withLock read
            Outcome.Cancelled -> return@withLock Outcome.Cancelled
        }
        val merged = (listOf(record) + current.records.filter { it.id != record.id })
        val kept = merged.groupBy { instanceDirectoryKey(it.instanceDir) }.values.flatMap { group ->
            group.sortedByDescending { it.updatedAtMillis }.take(MAX_RECORDS)
        }.sortedByDescending { it.updatedAtMillis }
        persist(file, kept)
    }

    fun hasNewerUpdateToRollback(records: List<ModUpdateRecord>, record: ModUpdateRecord): Boolean {
        val reachable = mutableSetOf(record.toFile)
        var expanded = true
        while (expanded) {
            expanded = false
            for (next in records) {
                if (next.id == record.id || !sameInstance(next.instanceDir, record.instanceDir) || next.fromFile !in reachable) continue
                if (!next.rolledBack) return true
                if (reachable.add(next.toFile)) expanded = true
            }
        }
        return false
    }

    suspend fun markRolledBack(
        file: FsPath,
        id: String,
        atMillis: Long,
        instanceDir: String? = null,
    ): Outcome<ModUpdateRecord> = mutex.withLock {
        val records = when (val read = read(file)) {
            is Outcome.Ok -> read.value.records
            is Outcome.Failed -> return@withLock read
            Outcome.Cancelled -> return@withLock Outcome.Cancelled
        }
        val index = records.indexOfFirst {
            it.id == id && (instanceDir == null || sameInstance(it.instanceDir, instanceDir))
        }
        if (index < 0) {
            return@withLock Outcome.Failed(FailureReason("history", "update record not found: $id"))
        }
        val updated = records[index].copy(rolledBack = true, rolledBackAtMillis = atMillis)
        val next = records.toMutableList().also { it[index] = updated }
        when (val saved = persist(file, next)) {
            is Outcome.Ok -> Outcome.Ok(updated)
            is Outcome.Failed -> saved
            Outcome.Cancelled -> Outcome.Cancelled
        }
    }

    private fun persist(file: FsPath, records: List<ModUpdateRecord>): Outcome<Unit> {
        val parent = file.parent ?: return Outcome.Failed(FailureReason("history", "history file has no parent: ${file.text}"))
        when (val made = LocalFiles.makeDirs(parent)) {
            is Outcome.Ok -> {}
            is Outcome.Failed -> return made
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        val text = runCatching { json.encodeToString(ModUpdateHistoryFile.serializer(), ModUpdateHistoryFile(records)) }
            .getOrElse { return Outcome.Failed(FailureReason("history", it.message ?: it::class.simpleName.orEmpty(), it)) }
        return LocalFiles.writeAtomically(file, text.toByteArray(Charsets.UTF_8))
    }

    private fun read(file: FsPath): Outcome<ModUpdateHistoryFile> {
        if (!LocalFiles.exists(file)) return Outcome.Ok(ModUpdateHistoryFile())
        if (!LocalFiles.isFile(file)) {
            return Outcome.Failed(FailureReason("history", "history path is not a file: ${file.text}"))
        }
        val text = when (val read = LocalFiles.readText(file)) {
            is Outcome.Ok -> read.value
            is Outcome.Failed -> return read
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        return runCatching { json.decodeFromString(ModUpdateHistoryFile.serializer(), text) }
            .fold(
                onSuccess = { Outcome.Ok(it) },
                onFailure = { Outcome.Failed(FailureReason("history", "history file could not be read: ${it.message ?: it::class.simpleName.orEmpty()}", it)) },
            )
    }
}
