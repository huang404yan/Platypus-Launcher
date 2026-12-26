package io.github.huang404yan.platypus.core.engine.packs

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.DownloadReport
import io.github.huang404yan.platypus.core.engine.download.HttpDownloader
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.mods.ModrinthHttp
import io.github.huang404yan.platypus.core.engine.mods.ModProject
import io.github.huang404yan.platypus.core.engine.mods.ModVersionFile
import io.github.huang404yan.platypus.core.engine.mods.ModrinthMeta
import io.github.huang404yan.platypus.core.engine.mods.getOrNull
import io.github.huang404yan.platypus.core.engine.mods.reasonOrNull
import io.github.huang404yan.platypus.core.engine.search.SearchKeywords
import io.github.huang404yan.platypus.core.engine.search.SearchTerm
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * 从 Modrinth 找光影包 / 资源包 / 数据包并装进实例对应的目录。
 *
 * 和 [ModInstallEngine] 的差别只有三处，读代码时别被相似的流程骗了：
 * 1. `project_type` facet 不同（`shader` / `resourcepack` / `datapack`），否则搜出来全是模组；
 * 2. 版本查询的 `loaders` 不同 —— 光影标的是 `iris` / `optifine`，资源包标的是 `minecraft`，
 *    数据包标的是 `datapack`，照模组的 `fabric` 去查会一条都查不到（这是实测算出来的，不是猜的）；
 * 3. 落盘目录是 `shaderpacks/` / `resourcepacks/` / `datapacks/`，文件名允许 `.zip`。
 *
 * 失败一律是 [Outcome.Failed]，不抛异常：这三件事全都由按钮触发，调用方是界面，
 * 它要的是「哪一步没成、为什么、下一步怎么办」这一句人话，不是一个要 catch 的异常。
 * 异常只留一种 —— 用户点了取消，[CancellationException] 原样冒出去，界面回到空闲态。
 */
object PackInstaller {

    /** 失败原因里的「卡在哪一步」。只进日志与测试，不进界面，用语言无关的短名。 */
    private const val STAGE_SEARCH = "search"
    private const val STAGE_VERSIONS = "versions"
    private const val STAGE_PREPARE = "prepare"
    private const val STAGE_DOWNLOAD = "download"

    /**
     * 各类型包在 Modrinth 的版本 `loaders` 取值。
     *
     * 光影写成 `iris` + `optifine` 两个（Modrinth 的数组是 OR）：只写 iris 会漏掉只标了
     * optifine 的老包，而 Iris 本体能读绝大多数 OptiFine 光影。
     */
    private fun loadersOf(kind: PackKind): List<String> = when (kind) {
        PackKind.SHADER -> listOf("iris", "optifine")
        PackKind.RESOURCE_PACK -> listOf("minecraft")
        // 数据包在 Modrinth 上标的是 datapack：实测 Terralith 同时发了 datapack 的 zip
        // 和 fabric/forge 的 jar，用 minecraft 去筛会把 zip 那条漏掉
        PackKind.DATAPACK -> listOf("datapack")
    }

    /**
     * 要一段 Modrinth 的文本。
     *
     * [ModrinthHttp] 那一层还在抛 [IOException]（它同时服务着六条还没改造的链路），
     * 这里是这条链路的边界：翻成 [Outcome]，之后一路都不再有异常。
     * 取消不在这里翻 —— 用户点取消要能一路冒到界面，包成 Failed 会被显示成「搜索失败」。
     */
    private suspend fun fetch(
        stage: String,
        url: String,
        strings: UiStrings,
    ): Outcome<String> = try {
        Outcome.Ok(ModrinthHttp.fetchText(url, strings))
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        Outcome.Failed(
            FailureReason(
                stage = stage,
                message = e.message?.takeIf { it.isNotBlank() } ?: strings.packsFetchFailed,
                cause = e,
                hint = if (url.isBlank()) Endpoints.SHELL_HINT else strings.packsHintNetwork,
            ),
        )
    }

    /**
     * 包的类型对应词库里的哪一类。
     *
     * 只看 [PackKind.projectType]，不另起一张表：那边已经写着 Modrinth 的 project_type
     * （shader / resourcepack / datapack），词库的 Kind 与它一一对应，多一张表只多一处会漂的值。
     */
    private fun searchKindOf(kind: PackKind): SearchTerm.Kind = when (kind) {
        PackKind.SHADER -> SearchTerm.Kind.SHADER
        PackKind.RESOURCE_PACK -> SearchTerm.Kind.RESOURCE_PACK
        PackKind.DATAPACK -> SearchTerm.Kind.DATAPACK
    }

    /** 搜索：按关键词 + 游戏版本过滤，不按加载器过滤（包类没有 fabric/forge 之分）。 */
    suspend fun search(
        query: String,
        gameVersion: String?,
        kind: PackKind,
        limit: Int = ModrinthMeta.DEFAULT_SEARCH_LIMIT,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<List<ModProject>> = withContext(Dispatchers.IO) {
        val text = query.trim()
        // 空关键词不是失败：用户还没打完字，结果就是「没有」。
        if (text.isEmpty()) return@withContext Outcome.Ok(emptyList())
        // 中文查询在发请求前换成英文：Modrinth 收到中文只会返回空列表。
        // 词库里没有这个叫法（返回 null）就不发 —— 那一趟注定空手而归。
        val word = SearchKeywords.searchWord(text, searchKindOf(kind))
            ?: return@withContext Outcome.Ok(emptyList())
        // 传 VANILLA 让 loaderName 返回 null，就不会被加上 categories:fabric 这种错误的 facet
        val url = ModrinthMeta.searchUrl(
            query = word,
            gameVersion = gameVersion,
            loader = LoaderKind.VANILLA,
            limit = limit,
            offset = 0,
            projectType = kind.projectType,
        )
        val body = when (val fetched = fetch(STAGE_SEARCH, url, strings)) {
            is Outcome.Ok -> fetched.value
            is Outcome.Failed -> return@withContext fetched
            Outcome.Cancelled -> return@withContext Outcome.Cancelled
        }
        val parsed = ModrinthMeta.parseSearch(body)
        val value = parsed.getOrNull() ?: return@withContext Outcome.Failed(
            FailureReason(
                stage = STAGE_SEARCH,
                message = strings.packsSearchParseFailed(
                    parsed.reasonOrNull() ?: strings.packsBadResponse,
                ),
                hint = strings.packsHintNetwork,
            ),
        )
        Outcome.Ok(value)
    }

    /** 某个包在该游戏版本下的所有文件（新的在前）。 */
    suspend fun versionsOf(
        slug: String,
        gameVersion: String?,
        kind: PackKind,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<List<ModVersionFile>> = withContext(Dispatchers.IO) {
        val url = ModrinthMeta.versionsUrl(slug, gameVersion, LoaderKind.VANILLA, loadersOf(kind))
        val body = when (val fetched = fetch(STAGE_VERSIONS, url, strings)) {
            is Outcome.Ok -> fetched.value
            is Outcome.Failed -> return@withContext fetched
            Outcome.Cancelled -> return@withContext Outcome.Cancelled
        }
        val parsed = ModrinthMeta.parseVersions(body, slug)
        val value = parsed.getOrNull() ?: return@withContext Outcome.Failed(
            FailureReason(
                stage = STAGE_VERSIONS,
                message = strings.packsVersionsParseFailed(
                    parsed.reasonOrNull() ?: strings.packsBadResponse,
                ),
                hint = strings.packsHintNetwork,
            ),
        )
        Outcome.Ok(value)
    }

    /** 一步到位：查版本 → 挑最合适的 → 下载进 shaderpacks/ 或 resourcepacks/。 */
    suspend fun install(
        instanceDir: FsPath,
        slug: String,
        gameVersion: String?,
        kind: PackKind,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        onProgress: (PackInstallProgress) -> Unit = {},
    ): Outcome<PackInstallResult> {
        onProgress(
            PackInstallProgress(
                strings.packsStageVersions,
                strings.packsQueryingVersions(slug),
            ),
        )
        val versions = when (val listed = versionsOf(slug, gameVersion, kind, strings)) {
            is Outcome.Ok -> listed.value
            is Outcome.Failed -> return listed
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        val chosen = ModrinthMeta.pickBest(versions) ?: return Outcome.Failed(
            FailureReason(
                stage = STAGE_VERSIONS,
                message = strings.packsNoMatchingFile(
                    slug,
                    gameVersion ?: strings.packsAnyVersion,
                ),
                hint = strings.packsNoMatchingFileHint,
            ),
        )
        return installFile(instanceDir, kind, slug, chosen, strings, preferences, onProgress)
    }

    /** 已选中某个具体版本文件时走这里。 */
    suspend fun installFile(
        instanceDir: FsPath,
        kind: PackKind,
        slug: String,
        file: ModVersionFile,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        onProgress: (PackInstallProgress) -> Unit = {},
    ): Outcome<PackInstallResult> {
        val dir = PackScanner.dirOf(kind, instanceDir)
        if (!LocalFiles.isDirectory(dir)) {
            // 建不出来就让下面的下载去撞「目标目录不存在」，这里只把原因说清
            LocalFiles.makeDirs(dir)
            if (!LocalFiles.isDirectory(dir)) {
                return Outcome.Failed(
                    FailureReason(
                        stage = STAGE_PREPARE,
                        message = strings.packsDirUncreatable(kind.dirName, dir.text),
                        hint = strings.packsDirUncreatableHint,
                    ),
                )
            }
        }
        // 服务器给的名字最稳：同作者的多个包常靠文件名区分，改名会让光影自己的 include 找不到文件
        val fileName = file.fileName.substringAfterLast('/').substringAfterLast('\\')
        if (fileName.isBlank() || !fileName.endsWith(".zip", ignoreCase = true)) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_PREPARE,
                    message = strings.packsFileNameUnusable(file.fileName),
                    hint = strings.packsFileNameUnusableHint,
                ),
            )
        }
        val target = dir.child(fileName)

        onProgress(
            PackInstallProgress(
                strings.packsStageDownload,
                strings.packsDownloading(fileName),
                file.size,
            ),
        )
        val item = DownloadItem(url = file.url, target = target.text, sha1 = file.sha1, size = file.size)
        val report: DownloadReport = HttpDownloader(preferences = preferences, strings = strings).download(listOf(item)) { p ->
            onProgress(
                PackInstallProgress(
                    strings.packsStageDownload,
                    strings.packsDownloading(fileName),
                    total = if (p.totalBytes > 0) p.totalBytes else file.size,
                    done = p.completedBytes,
                ),
            )
        }
        if (!report.ok) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_DOWNLOAD,
                    message = strings.packsDownloadFailed(
                        fileName,
                        report.failures.firstOrNull()?.reason ?: strings.modsDepUnknownReason(),
                    ),
                    hint = strings.packsHintNetwork,
                ),
            )
        }

        onProgress(
            PackInstallProgress(
                strings.packsStageVerify,
                strings.packsVerifying(fileName),
                file.size,
                file.size,
            ),
        )
        val entry = PackScanner.describe(kind, target, enabled = true, strings = strings)
        return Outcome.Ok(
            PackInstallResult(
                slug = slug,
                file = target,
                entry = entry,
                version = file.versionNumber,
                downloadedBytes = LocalFiles.lengthOrZero(target),
            ),
        )
    }
}

data class PackInstallProgress(
    val step: String,
    val detail: String,
    val total: Long = 0L,
    val done: Long = 0L,
) {
    val fraction: Float
        get() = if (total > 0) (done.toDouble() / total).toFloat().coerceIn(0f, 1f) else 0f
}

data class PackInstallResult(
    val slug: String,
    val file: FsPath,
    val entry: PackEntry,
    val version: String,
    val downloadedBytes: Long,
)
