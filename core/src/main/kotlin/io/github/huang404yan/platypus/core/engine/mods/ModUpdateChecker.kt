package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.mod.ModSource
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/** 一个本地 jar 及其 sha1。算一次能重复用，检查更新要用它当查询键。 */
data class LocalModFile(val fileName: String, val file: FsPath, val sha1: String)

/** 检查更新的结论。界面按这个分四类显示，不要用一句「有 3 个可更新」糊过去。 */
enum class ModUpdateStatus {
    /** 本地版本已经是 Modrinth 上给这个游戏版本/加载器的最新正式版。 */
    UP_TO_DATE,
    /** 有更新的版本。 */
    OUTDATED,
    /** Modrinth 不认识这个 sha1：自己改过的包、从别的站下的、或者根本不是模组。 */
    NOT_ON_MODRINTH,
    /** 认得出是哪个模组，但它没有适配当前游戏版本/加载器的版本。 */
    NO_COMPATIBLE_VERSION,
}

/**
 * 一条模组的检查结果。
 *
 * [lookup] 为 null 表示 Modrinth 不认识这个文件；[latest] 为 null 表示没查到能用的新版本。
 * 两者都带上而不是只给一句结论，是因为界面要能说清「为什么没更新」。
 */
data class ModUpdateResult(
    val fileName: String,
    val sha1: String,
    val lookup: ModVersionLookup? = null,
    val latest: ModVersionFile? = null,
    val project: ModProject? = null,
    val note: String? = null,
) {
    val title: String get() = project?.title?.takeIf { it.isNotBlank() } ?: fileName

    val currentVersion: String get() = lookup?.versionNumber.orEmpty()

    val latestVersion: String? get() = latest?.versionNumber?.takeIf { it.isNotBlank() }

    val status: ModUpdateStatus
        get() = when {
            lookup == null -> ModUpdateStatus.NOT_ON_MODRINTH
            latest == null -> ModUpdateStatus.NO_COMPATIBLE_VERSION
            compareVersions(lookup.versionNumber, latest.versionNumber) -> ModUpdateStatus.UP_TO_DATE
            else -> ModUpdateStatus.OUTDATED
        }

    companion object {
        /** 版本号就是同一个字符串才算「已是最新」：不同组织方式（1.2 vs 1.2.0）宁可多提示一次，也不静默漏掉更新。 */
        fun compareVersions(current: String, latest: String): Boolean =
            current.trim().equals(latest.trim(), ignoreCase = true)
    }
}

/**
 * 检查更新：本地 jar 的 sha1 → Modrinth 反查是哪个模组的哪个版本 → 再问这个模组最新是什么。
 *
 * 为什么要 sha1 而不是读 jar 里的 modId：Modrinth 的搜索只按 slug/标题走，modId 与 slug 不是一回事
 * （Sodium 的 modId 是 sodium 但很多模组不是）。sha1 是 Modrinth 自己给的主键，最不会认错。
 *
 * 全程只读本地文件，唯一的副作用是算 sha1 时要读盘。
 */
object ModUpdateChecker {

    /** Modrinth 的 /version_files 一次收多少条未知，100 是社区实践里稳妥的数量。 */
    const val LOOKUP_BATCH = 100

    /** 元数据请求默认并发数：比串行快得多，也不会一口气把 Modrinth 打满。 */
    const val DEFAULT_CONCURRENCY = 6

    /** 即使调用方（例如复用下载并发设置）传得更大，元数据请求也封顶在这里。 */
    const val MAX_CONCURRENCY = 8

    /** 算一个文件的 sha1。读失败抛 IOException，让界面如实报「哪个文件读不了」。 */
    fun sha1Of(file: FsPath, strings: UiStrings = UiStringsZhCn): String {
        val digest = MessageDigest.getInstance("SHA-1")
        val input: InputStream = LocalFiles.openInput(file)
            ?: throw IOException(strings.modUpdateReadFailed(file.name))
        try {
            input.use { stream ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
        } catch (e: IOException) {
            throw IOException(strings.modUpdateReadFailedReason(file.name, e.message ?: e::class.simpleName.orEmpty()), e)
        }
        return hex(digest.digest())
    }

    fun hex(bytes: ByteArray): String {
        val chars = CharArray(bytes.size * 2)
        val table = "0123456789abcdef"
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            chars[i * 2] = table[v ushr 4]
            chars[i * 2 + 1] = table[v and 0x0F]
        }
        return String(chars)
    }

    /** 给一批文件算 sha1。按 100 一批反查，避免一次性 POST 一个巨大的数组。 */
    suspend fun hashAll(files: List<FsPath>, strings: UiStrings = UiStringsZhCn): List<LocalModFile> =
        withContext(Dispatchers.IO) {
            mapBounded(files, DEFAULT_CONCURRENCY) { LocalModFile(it.name, it, sha1Of(it, strings)) }
        }

    /**
     * 有界并发地跑一批查询：同一时刻最多 [concurrency] 个，结果顺序与输入一致。
     *
     * 只负责调度，块里抛出的取消照常向上冒；业务失败由调用方自己表达。
     */
    private suspend fun <T, R> mapBounded(
        items: List<T>,
        concurrency: Int,
        block: suspend (T) -> R,
    ): List<R> = coroutineScope {
        val gate = Semaphore(concurrency.coerceIn(1, MAX_CONCURRENCY))
        items.map { item -> async { gate.withPermit { block(item) } } }.awaitAll()
    }

    /**
     * 拼 /version_files 的请求体。
     *
     * 抽出来单测盯着：这里少一个引号就会变成 [`"a,b"`]（两个哈希粘成一个），
     * Modrinth 只会回「不认识这个文件」，界面上表现为「全都查不到更新」——不会报错，
     * 所以只能靠单测拦。
     */
    fun versionFilesBody(hashes: List<String>): String {
        val quoted = hashes.joinToString(",") { "\"" + it + "\"" }
        return "{\"hashes\":[" + quoted + "],\"algorithm\":\"sha1\"}"
    }

    /** 分批把一个列表切开，测试里能直接验证。 */
    fun <T> batches(items: List<T>, size: Int = LOOKUP_BATCH): List<List<T>> {
        if (size <= 0) return listOf(items)
        if (items.isEmpty()) return emptyList()
        return items.chunked(size)
    }

    /**
     * 完整一轮：扫本地 jar → 反查 → 问最新 → 出结论。
     *
     * 单个文件读不了只记在 [ModUpdateResult.note] 里，不挡其它文件。
     * 反查或版本查询失败返回 [Outcome.Failed]，不能压成空列表冒充「没有兼容版本」；
     * 取消以 CancellationException 原样向上冒，不吞成结果。
     */
    suspend fun check(
        modsDir: FsPath,
        gameVersion: String?,
        loader: LoaderKind,
        strings: UiStrings = UiStringsZhCn,
        source: ModSource = ModrinthSource(strings),
        postJson: suspend (url: String, body: String, strings: UiStrings) -> String = { url, body, httpStrings ->
            ModrinthHttp.postJson(url, body, httpStrings)
        },
        concurrency: Int = DEFAULT_CONCURRENCY,
        onProgress: (String) -> Unit = {},
    ): Outcome<List<ModUpdateResult>> = withContext(Dispatchers.IO) {
        val jars = LocalFiles.childrenOrEmpty(modsDir)
            .filter { LocalFiles.isFile(it) && it.name.endsWith(".jar", ignoreCase = true) }
            .sortedBy { it.name.lowercase() }
        if (jars.isEmpty()) return@withContext Outcome.Ok(emptyList())

        onProgress(strings.modUpdateReadingFiles(jars.size))
        val failures = mutableListOf<String>()
        val locals = mutableListOf<LocalModFile>()
        val hashed = mapBounded(jars, concurrency) { jar ->
            try {
                Outcome.Ok(LocalModFile(jar.name, jar, sha1Of(jar, strings)))
            } catch (e: IOException) {
                Outcome.Failed(FailureReason(stage = STAGE_LOOKUP, message = e.message ?: jar.name, cause = e))
            }
        }
        for (result in hashed) {
            when (result) {
                is Outcome.Ok -> locals += result.value
                is Outcome.Failed -> failures += result.reason.message
                Outcome.Cancelled -> {}
            }
        }

        onProgress(strings.modUpdateLookingUp(locals.size))
        val lookups = mutableMapOf<String, ModVersionLookup>()
        val lookupBatches = mapBounded(batches(locals), concurrency) { batch ->
            val body = try {
                Outcome.Ok(postJson(ModrinthMeta.versionFilesUrl(), versionFilesBody(batch.map { it.sha1 }), strings))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Outcome.Failed(
                    FailureReason(
                        stage = STAGE_LOOKUP,
                        message = e.message?.takeIf { it.isNotBlank() } ?: strings.modUpdateUnknownReason,
                        cause = e,
                    ),
                )
            }
            when (body) {
                is Outcome.Ok -> {
                    val parsed = ModrinthMeta.parseVersionFiles(body.value)
                    val found = parsed.getOrNull()
                    if (found != null) {
                        Outcome.Ok(found)
                    } else {
                        Outcome.Failed(
                            FailureReason(
                                stage = STAGE_LOOKUP,
                                message = strings.modUpdateLookupParseFailed(parsed.reasonOrNull() ?: strings.modUpdateUnknownReason),
                            ),
                        )
                    }
                }
                is Outcome.Failed -> body
                Outcome.Cancelled -> Outcome.Cancelled
            }
        }
        for (lookupBatch in lookupBatches) {
            when (lookupBatch) {
                is Outcome.Ok -> lookups += lookupBatch.value
                is Outcome.Failed -> return@withContext lookupBatch
                Outcome.Cancelled -> return@withContext Outcome.Cancelled
            }
        }

        val known = locals.mapNotNull { lookups[it.sha1] }
        onProgress(strings.modUpdateQueryingLatest(known.size))
        val projects = when (val found = source.projects(known.map { it.projectId }.distinct())) {
            is Outcome.Ok -> found.value
            // 项目名只影响标题，查不到时退回文件名/项目 id，不挡版本结论
            is Outcome.Failed -> emptyMap()
            Outcome.Cancelled -> return@withContext Outcome.Cancelled
        }

        // 同一个模组可能装了几份 jar（不同分支/版本）：版本列表只查一次，按 slug 去重。
        val slugs = known.map { lookup -> projects[lookup.projectId]?.slug ?: lookup.projectId }.distinct()
        val versionsBySlug = mapBounded(slugs, concurrency) { slug ->
            slug to source.versionsOf(slug, gameVersion, loader)
        }.toMap()

        val results = mutableListOf<ModUpdateResult>()
        for (local in locals) {
            val note = failures.firstOrNull { it.contains(local.fileName) }
            val lookup = lookups[local.sha1]
            if (lookup == null) {
                results += ModUpdateResult(local.fileName, local.sha1, note = note)
                continue
            }
            val project = projects[lookup.projectId]
            val slug = project?.slug ?: lookup.projectId
            when (val found = versionsBySlug.getValue(slug)) {
                is Outcome.Ok -> {
                    val latest = ModrinthMeta.pickBest(found.value)
                    results += ModUpdateResult(local.fileName, local.sha1, lookup, latest, project, note)
                }
                is Outcome.Failed -> return@withContext found
                Outcome.Cancelled -> return@withContext Outcome.Cancelled
            }
        }
        Outcome.Ok(results)
    }


    /** 查找失败时带上这一步的名字，界面与日志都能直接读出来。 */
    const val STAGE_LOOKUP = "mod-update-lookup"

    /** 批量把 project_id 换成人能看懂的项目（slug + 标题）。查不到就返回空表，不影响主流程。 */
    suspend fun resolveProjects(ids: List<String>, strings: UiStrings = UiStringsZhCn): Map<String, ModProject> = withContext(Dispatchers.IO) {
        val clean = ids.filter { it.isNotBlank() }.distinct()
        if (clean.isEmpty()) return@withContext emptyMap()
        val body = ModrinthHttp.fetchText(ModrinthMeta.projectsUrl(clean), strings)
        ModrinthMeta.parseProjects(body).getOrNull().orEmpty()
    }
}
