package io.github.huang404yan.platypus.core.engine.launch

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.platform.fs.AtomicFiles
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * 一次启动的耗时与配置快照。
 *
 * 时间为毫秒：startedAtMillis 是点下启动那一刻的墙钟；prepareMs 是请求到进程起来（Started）；
 * menuMs 是进程起来到日志第一次出现「进主菜单」；totalMs 是请求到退出（或启动失败收尾）。
 * 崩溃/没到主菜单的启动也会留一条，但基线只统计 reachedMenu=true 且有 menuMs 的样本。
 */
@Serializable
data class LaunchRecord(
    val platform: String = "desktop",
    val instanceKey: String,
    val instanceName: String = "",
    val gameVersion: String = "",
    val loader: String = "",
    val loaderVersion: String? = null,
    val javaMajor: Int = 0,
    val javaVendor: String? = null,
    val javaArch: String? = null,
    val memoryMb: Int = 0,
    val modCount: Int = 0,
    val startedAtMillis: Long = 0L,
    val prepareMs: Long? = null,
    val menuMs: Long? = null,
    val menuAtMillis: Long? = null,
    val exitedAtMillis: Long? = null,
    val totalMs: Long? = null,
    val reachedMenu: Boolean = false,
    val exitCode: Int? = null,
)

@Serializable
data class LaunchHistoryFile(
    val schemaVersion: Int = 1,
    val records: List<LaunchRecord> = emptyList(),
)

/** 启动耗时记录文件：坏文件按空表处理，写失败不回滚已有内容（AtomicFiles 保证原文件不动）。 */
object LaunchHistoryCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(records: List<LaunchRecord>): String =
        json.encodeToString(LaunchHistoryFile(records = records))

    fun decode(raw: String): List<LaunchRecord> {
        if (raw.isBlank()) return emptyList()
        return try {
            json.decodeFromString<LaunchHistoryFile>(raw).records
        } catch (_: Exception) {
            emptyList()
        }
    }
}

interface LaunchHistoryStore {
    fun load(): List<LaunchRecord>

    /** 追加一条；写失败返回 Failed，不抛出（启动流程不该因诊断记录失败而中断）。 */
    fun append(record: LaunchRecord): Outcome<Unit>
}

/**
 * 文件存储：每实例最多保留 [maxPerInstance] 条，总数最多 [maxTotal] 条。
 * 读与写在同一把锁内，避免并发启动时互相覆盖。
 */
class FileLaunchHistoryStore(
    private val file: File,
    private val maxPerInstance: Int = 12,
    private val maxTotal: Int = 200,
) : LaunchHistoryStore {
    private val lock = Any()

    override fun load(): List<LaunchRecord> = synchronized(lock) { readLocked() }

    override fun append(record: LaunchRecord): Outcome<Unit> = synchronized(lock) {
        val next = trim(readLocked() + record)
        AtomicFiles.writeText(file, LaunchHistoryCodec.encode(next))
    }

    private fun readLocked(): List<LaunchRecord> {
        if (!file.isFile) return emptyList()
        return runCatching { LaunchHistoryCodec.decode(file.readText(Charsets.UTF_8)) }.getOrDefault(emptyList())
    }

    private fun trim(all: List<LaunchRecord>): List<LaunchRecord> {
        val byInstance = linkedMapOf<String, ArrayDeque<LaunchRecord>>()
        for (record in all) {
            val queue = byInstance.getOrPut(record.instanceKey) { ArrayDeque() }
            queue.addLast(record)
            while (queue.size > maxPerInstance) queue.removeFirst()
        }
        return byInstance.values.flatten().sortedBy { it.startedAtMillis }.takeLast(maxTotal)
    }
}

const val LAUNCH_BASELINE_MIN_SAMPLES: Int = 3
const val LAUNCH_SLOW_FACTOR: Double = 1.2
const val LAUNCH_SLOW_EXTRA_MS: Long = 1_000L

data class LaunchBaselineVerdict(
    val sampleCount: Int,
    val medianMs: Long,
    val sampleMs: Long,
    val slower: Boolean,
)

/** 同组口径：平台、加载器及版本、Java 主版本、内存、模组数、游戏版本；任一变化都换新基线，避免误报。 */
fun launchBaselineKey(record: LaunchRecord): String = listOf(
    record.platform,
    record.loader,
    record.loaderVersion.orEmpty(),
    record.javaMajor.toString(),
    record.memoryMb.toString(),
    record.modCount.toString(),
    record.gameVersion,
).joinToString("|")

/**
 * 与同组历史比较：至少 [LAUNCH_BASELINE_MIN_SAMPLES] 个到达主菜单的样本才给结论；
 * 超过「中位数 × 1.2 + 1 秒」算异常变慢。阈值只是初始口径，未校准。
 * [history] 应在写入本次记录之前传入，不含 current 自己。
 */
fun evaluateLaunchBaseline(history: List<LaunchRecord>, current: LaunchRecord): LaunchBaselineVerdict? {
    val sampleMs = current.menuMs ?: return null
    if (!current.reachedMenu) return null
    val key = launchBaselineKey(current)
    val samples = history
        .filter { it.reachedMenu && it.menuMs != null && launchBaselineKey(it) == key }
        .mapNotNull { it.menuMs }
        .sorted()
    if (samples.size < LAUNCH_BASELINE_MIN_SAMPLES) return null
    val mid = samples.size / 2
    val median = if (samples.size % 2 == 1) samples[mid] else (samples[mid - 1] + samples[mid]) / 2
    val slower = sampleMs > median * LAUNCH_SLOW_FACTOR + LAUNCH_SLOW_EXTRA_MS
    return LaunchBaselineVerdict(samples.size, median, sampleMs, slower)
}
