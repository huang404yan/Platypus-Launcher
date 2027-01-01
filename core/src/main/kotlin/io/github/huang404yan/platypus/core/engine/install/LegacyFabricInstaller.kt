package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.engine.download.DownloadFailureText
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.DownloadReport
import io.github.huang404yan.platypus.core.engine.download.HttpDownloader
import io.github.huang404yan.platypus.core.engine.download.RemoteChecksums
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.InstallMark
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.loader.FabricFiles
import io.github.huang404yan.platypus.core.engine.loader.FabricLibraries
import io.github.huang404yan.platypus.core.engine.loader.LegacyFabricLoaderVersion
import io.github.huang404yan.platypus.core.engine.loader.LegacyFabricMeta
import io.github.huang404yan.platypus.core.engine.loader.LegacyFabricParse
import io.github.huang404yan.platypus.core.engine.loader.compareLegacyFabricVersions
import io.github.huang404yan.platypus.core.engine.loader.parseLegacyFabricLoaderVersions
import io.github.huang404yan.platypus.core.engine.loader.parseLegacyFabricProfile
import io.github.huang404yan.platypus.core.engine.version.DownloadPlanner
import io.github.huang404yan.platypus.core.engine.version.VersionJson
import io.github.huang404yan.platypus.core.engine.version.parseVersionJson
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.fsPathOf
import java.io.IOException
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Legacy Fabric 安装：拉元数据 → 写版本 json → 规划并下载 libraries。
 *
 * 与 [FabricInstaller] 是同一个流程的两份实现，而不是一份加上加载器类型参数 —— 与 [QuiltInstaller]
 * 对 Fabric 的态度一致：两边的元数据根、版本号命名、maven 归属、游戏版本上限都各走各的，拆开以后
 * 各自能独立演进，代价只是几十行重复。
 *
 * 落盘与库规划直接复用 [FabricFiles] 与 [FabricLibraries]：那两个对象处理的是版本 json 与 maven 坐标，
 * 与加载器叫什么无关。
 */
object LegacyFabricInstaller {

    /** 只拉 loader 版本列表，给 UI 选版本用。 */
    suspend fun listLoaders(
        gameVersion: String,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
    ): List<LegacyFabricLoaderVersion> = withContext(Dispatchers.IO) {
        val text = VanillaInstaller.fetchText(listOf(LegacyFabricMeta.loaderListUrl(gameVersion)), strings, source = preferences.source)
        when (val parsed = parseLegacyFabricLoaderVersions(text, strings)) {
            is LegacyFabricParse.Ok -> parsed.value
            is LegacyFabricParse.Failure -> throw IOException(parsed.reason)
        }
    }

    /**
     * 装 Legacy Fabric 到 gameRoot。
     *
     * 失败走返回值（[Outcome.Failed]），不抛异常：卡在哪一步是 [FailureReason.stage] 的一部分，
     * 与界面上的步骤名同一句话（见 [LegacyFabricStep.label]）。取消仍然原样抛，理由同 [FabricInstaller.install]。
     *
     * @param vanillaVersion 原版版本号（1.12.2）；它也必须是 profile 的 inheritsFrom。
     * @param loaderVersion 具体 loader 版本（0.16.14）；传空则自动挑最新 stable。
     */
    suspend fun install(
        gameRoot: FsPath,
        vanillaVersion: String,
        loaderVersion: String? = null,
        parallelism: Int = HttpDownloader.DEFAULT_PARALLELISM,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        onVersionDir: (FsPath) -> Unit = {},
        onProgress: (LegacyFabricProgress) -> Unit = {},
    ): Outcome<LegacyFabricInstallResult> = withContext(Dispatchers.IO) {
        val started = Instant.now()
        var step = LegacyFabricStep.LOADER_LIST
        // 目录一旦写出 json，扫描器就会把它当实例列出来；库还没下完时那样看起来像装好了。
        // 所以从写 json 到整个函数收尾都挂「正在装」标记，成功、失败、取消都在 finally 撤掉。
        var markDir: FsPath? = null

        try {
            val chosen = if (!loaderVersion.isNullOrBlank()) {
                loaderVersion
            } else {
                onProgress(LegacyFabricProgress(LegacyFabricStep.LOADER_LIST, strings.loaderQueryingVersions()))
                val versions = listLoaders(vanillaVersion, strings, preferences = preferences)
                val latest = versions.firstOrNull { it.stable } ?: versions.first()
                latest.version
            }

            step = LegacyFabricStep.PROFILE
            onProgress(LegacyFabricProgress(LegacyFabricStep.PROFILE, strings.loaderFetchingProfile("Legacy Fabric", chosen)))
            val profileText = VanillaInstaller.fetchText(
                listOf(LegacyFabricMeta.profileUrl(vanillaVersion, chosen)),
                strings,
                source = preferences.source,
            )
            val profile = when (val parsed = parseLegacyFabricProfile(profileText, vanillaVersion, chosen, strings)) {
                is LegacyFabricParse.Ok -> parsed.value
                is LegacyFabricParse.Failure -> throw IOException(parsed.reason)
            }

            step = LegacyFabricStep.WRITE_JSON
            val versionId = LegacyFabricMeta.versionId(vanillaVersion, chosen)
            onProgress(LegacyFabricProgress(step, strings.loaderWritingJson(versionId)))
            val loaderDir = FabricFiles.versionDir(gameRoot, versionId)
            onVersionDir(loaderDir)
            markDir = loaderDir
            InstallMark.mark(loaderDir)
            val jsonFile = FabricFiles.writeProfile(gameRoot, versionId, profile.raw, strings)

            step = LegacyFabricStep.LIBRARIES
            val librariesDir = DownloadPlanner.librariesDir(gameRoot)
            val planned = FabricLibraries.plan(
                version = profile.versionJson,
                librariesDir = librariesDir,
            )
            // profile 里有几个库不带 sha1 与 size（intermediary、fabric-loader 之类）。不补的话：
            // 包下坏了发现不了、进度条分母偏小、已下过的也判断不出能跳过。
            // 补不到就按原样继续 —— 少一层保险比不上整个安装失败。
            val checksummed = RemoteChecksums().enrichWithStats(planned)
            val items = checksummed.items
            onProgress(
                LegacyFabricProgress(
                    step = LegacyFabricStep.LIBRARIES,
                    detail = if (checksummed.filled > 0) {
                        strings.loaderLibrariesDetailFilled("Legacy Fabric", items.size, checksummed.filled)
                    } else {
                        strings.loaderLibrariesDetail("Legacy Fabric", items.size)
                    },
                ),
            )

            // 目录先串行建好，避免 16 个并发线程同时 mkdirs 打架（HttpDownloader 里也防了一手）。
            items.mapNotNull { fsPathOf(it.target).parent }.distinct().forEach { LocalFiles.makeDirs(it) }

            val report = HttpDownloader(preferences = preferences, parallelism = parallelism, strings = strings).download(items) { p ->
                onProgress(
                    LegacyFabricProgress(
                        step = LegacyFabricStep.LIBRARIES,
                        detail = strings.loaderLibraryProgress(chosen, p.completedFiles, p.totalFiles),
                        done = p.completedBytes,
                        total = p.totalBytes,
                    ),
                )
            }
            if (!report.ok) {
                // 一条失败就是一条线索：清单一律「文件名：原因」，不再只报第一个。
                throw IOException(
                    strings.loaderLibrariesFailed("Legacy Fabric", report.failures.size) +
                        DownloadFailureText.describe(
                            report.failures,
                            DownloadFailureText.INSTALL_MAX_LISTED,
                            strings,
                        ),
                )
            }

            Outcome.Ok(
                LegacyFabricInstallResult(
                    versionId = versionId,
                    jsonFile = jsonFile,
                    loaderVersion = chosen,
                    versionJson = profile.versionJson,
                    downloadReport = report,
                    downloadedBytes = items.sumOf { if (it.size > 0) it.size else 0L },
                    elapsedMs = Duration.between(started, Instant.now()).toMillis(),
                    checksumFilled = checksummed.filled,
                    checksumMissing = checksummed.stillMissing,
                ),
            )
        } catch (e: CancellationException) {
            // 用户点了「取消」：这不是安装失败，别包成失败让界面报红。
            throw e
        } catch (e: Exception) {
            Outcome.Failed(
                FailureReason(
                    stage = step.name,
                    message = e.message?.takeIf { it.isNotBlank() }
                        ?: (e::class.simpleName ?: strings.loaderUnknownError()),
                    cause = e,
                    hint = step.hintOf(strings),
                ),
            )
        } finally {
            markDir?.let { InstallMark.clear(it) }
        }
    }

    /**
     * 扫描磁盘上已装的 Legacy Fabric 版本，给 UI 做「已安装」提示。
     *
     * 判据是目录名里能反解出 legacyfabric 版本号 —— **不能**像 [FabricInstaller.installedLoaders] 那样看
     * mainClass：两边入口类逐字相同（KnotClient），拿它当判据会把主线 Fabric 的实例也列进来。
     */
    fun installedLoaders(gameRoot: FsPath, vanillaVersion: String): List<InstalledLegacyFabric> {
        val versionsRoot = gameRoot.child("versions")
        if (!LocalFiles.isDirectory(versionsRoot)) return emptyList()
        return LocalFiles.childrenOrEmpty(versionsRoot)
            .filter { LocalFiles.isDirectory(it) }
            .mapNotNull { dir ->
                // 装到一半的目录不算「已安装」，否则界面上会提前出现已安装提示。
                if (InstallMark.isMarked(dir)) return@mapNotNull null
                val json = dir.child("${dir.name}.json")
                if (!LocalFiles.isFile(json)) return@mapNotNull null
                val loader = LegacyFabricMeta.loaderVersionFromId(dir.name) ?: return@mapNotNull null
                val text = (LocalFiles.readText(json) as? Outcome.Ok)?.value ?: return@mapNotNull null
                val parsed = runCatching { parseVersionJson(text) }.getOrNull() ?: return@mapNotNull null
                if (parsed.inheritsFrom != vanillaVersion) return@mapNotNull null
                InstalledLegacyFabric(versionId = dir.name, loaderVersion = loader)
            }
            .sortedWith { a, b -> compareLegacyFabricVersions(a.loaderVersion, b.loaderVersion) }
    }

    /** 建实例：gameVersion 仍是原版号，loader 标 LEGACY_FABRIC。 */
    suspend fun register(
        instances: InstanceRepository,
        gameRoot: FsPath,
        versionId: String,
        loaderVersion: String,
        gameVersion: String,
        javaPath: String?,
        memoryMb: Int,
        instanceName: String? = null,
    ): Instance {
        val instance = Instance(
            id = versionId,
            name = instanceName?.takeIf { it.isNotBlank() }
                ?: LegacyFabricMeta.displayName(gameVersion, loaderVersion),
            gameVersion = gameVersion,
            loader = LoaderKind.LEGACY_FABRIC,
            loaderVersion = loaderVersion,
            directory = FabricFiles.versionDir(gameRoot, versionId).text,
            javaPath = javaPath,
            memoryMb = Instance.clampMemoryMb(memoryMb),
            registered = true,
        )
        instances.save(instance)
        return instance
    }
}

/**
 * 安装步骤；失败时 [LegacyFabricStep.label] 直接进 [FailureReason.stage]。
 *
 * [hint] 是「下一步该怎么办」那一句，只在这一步失败时才有用 —— 把四句写在这里而不是让调用方按 step
 * 分支拼，是因为它们与步骤是同一条知识：换步骤就得跟着换建议。
 */
enum class LegacyFabricStep {
    LOADER_LIST,
    PROFILE,
    WRITE_JSON,
    LIBRARIES,
    ;

    /** 界面上的步骤名；枚举值要进日志与 [FailureReason.stage]，不跟语言走。 */
    fun labelOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
        LOADER_LIST -> strings[UiText.STEP_LEGACY_FABRIC_LOADER_LIST]
        PROFILE -> strings[UiText.STEP_LEGACY_FABRIC_PROFILE]
        WRITE_JSON -> strings[UiText.STEP_LEGACY_FABRIC_WRITE_JSON]
        LIBRARIES -> strings[UiText.STEP_LEGACY_FABRIC_LIBRARIES]
    }

    /** 这一步失败时的「下一步该怎么办」；调用方拿不到语言环境就退回简中。 */
    fun hintOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
        LOADER_LIST -> strings[UiText.STEP_LEGACY_FABRIC_LOADER_LIST_HINT]
        PROFILE -> strings[UiText.STEP_LEGACY_FABRIC_PROFILE_HINT]
        WRITE_JSON -> strings[UiText.STEP_LEGACY_FABRIC_WRITE_JSON_HINT]
        LIBRARIES -> strings[UiText.STEP_LEGACY_FABRIC_LIBRARIES_HINT]
    }

    companion object {
        /** 按 [name] 反查；[FailureReason.stage] 存的就是它。 */
        fun fromName(name: String): LegacyFabricStep? = entries.firstOrNull { it.name == name }
    }
}
data class LegacyFabricProgress(
    val step: LegacyFabricStep,
    val detail: String = "",
    val done: Long = 0L,
    val total: Long = 0L,
) {
    val fraction: Float
        get() = if (total > 0) (done.toDouble() / total).toFloat().coerceIn(0f, 1f) else 0f
}

data class LegacyFabricInstallResult(
    val versionId: String,
    val jsonFile: FsPath,
    val loaderVersion: String,
    val versionJson: VersionJson,
    val downloadReport: DownloadReport,
    val downloadedBytes: Long,
    val elapsedMs: Long,
    /** 从 maven 的 .sha1 附属文件补上校验信息的库数。 */
    val checksumFilled: Int = 0,
    /** 补完仍缺校验的库数；0 表示每个库都强校验、都能判重跳过。 */
    val checksumMissing: Int = 0,
) {
    val libraryFiles: Int get() = downloadReport.succeeded
}

data class InstalledLegacyFabric(val versionId: String, val loaderVersion: String)
