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
import io.github.huang404yan.platypus.core.engine.loader.QuiltLoaderVersion
import io.github.huang404yan.platypus.core.engine.loader.QuiltMeta
import io.github.huang404yan.platypus.core.engine.loader.QuiltParse
import io.github.huang404yan.platypus.core.engine.loader.parseQuiltLoaderVersions
import io.github.huang404yan.platypus.core.engine.loader.parseQuiltProfile
import io.github.huang404yan.platypus.core.engine.version.DownloadPlanner
import io.github.huang404yan.platypus.core.engine.version.VersionJson
import io.github.huang404yan.platypus.core.engine.version.parseVersionJson
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.fsPathOf
import io.github.huang404yan.platypus.core.platform.fs.toFile
import java.io.IOException
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Quilt 安装：拉元数据 → 写版本 json → 规划并下载 libraries。
 *
 * 与 [FabricInstaller] 是同一个流程的两份实现，而不是一份加上「加载器类型」参数。理由：
 * 两边看着像，差异却都在要命的地方 —— Quilt 的列表没有 stable 字段、顺序也不按版本号排
 * （见 [QuiltMeta] 的类注释），两者的 profile json 校验条件也不一样。合成一个带分支的
 * 函数以后每改一边都得想起另一边，拆开以后各自能独立演进，代价只是几十行重复。
 *
 * 落盘与下载复用 [FabricFiles] 与 [FabricLibraries]：它们是「版本 json 与 maven 坐标」的工具，
 * 与加载器叫什么名字无关。不负责原版文件与 Java —— 那些由 [OneClickInstaller] 串起来，
 * 因为 profile json 是 inheritsFrom 原版的，缺了父版本根本起不来。
 */
object QuiltInstaller {

    /** 只拉 loader 版本列表，给 UI 选版本用。 */
    suspend fun listLoaders(
        gameVersion: String,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
    ): List<QuiltLoaderVersion> = withContext(Dispatchers.IO) {
        val text = VanillaInstaller.fetchText(listOf(QuiltMeta.loaderListUrl(gameVersion)), strings, source = preferences.source)
        when (val parsed = parseQuiltLoaderVersions(text, strings)) {
            is QuiltParse.Ok -> parsed.value
            is QuiltParse.Failure -> throw IOException(parsed.reason)
        }
    }

    /**
     * 装 Quilt 到 gameRoot。
     *
     * 与 [FabricInstaller.install] 同一形状：失败走 [Outcome.Failed]，卡在哪一步在
     * [FailureReason.stage] 里（就是 [QuiltStep.label] 那句），下一步建议在 [FailureReason.hint] 里。
     * 取消仍然原样抛 [CancellationException]，不包成 [Outcome.Cancelled]。
     *
     * @param vanillaVersion 原版版本号（1.20.1）；它也必须是 profile 的 inheritsFrom。
     * @param loaderVersion 具体 loader 版本（0.24.0）；传空则按 [QuiltMeta.latestGrown] 挑一个正式版。
     */
    suspend fun install(
        gameRoot: FsPath,
        vanillaVersion: String,
        loaderVersion: String? = null,
        parallelism: Int = HttpDownloader.DEFAULT_PARALLELISM,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        onVersionDir: (FsPath) -> Unit = {},
        onProgress: (QuiltProgress) -> Unit = {},
    ): Outcome<QuiltInstallResult> = withContext(Dispatchers.IO) {
        val started = Instant.now()
        var step = QuiltStep.LOADER_LIST
        // 加载器目录写出 json 之后扫描器就会列它，但库这时还没下完，看起来像装好了。
        // 从写 json 到函数收尾挂「正在装」标记，成功、失败、取消都在 finally 撤掉。
        var markDir: FsPath? = null

        try {
            val chosen = if (!loaderVersion.isNullOrBlank()) {
                loaderVersion.trim()
            } else {
                onProgress(QuiltProgress(QuiltStep.LOADER_LIST, strings.loaderQueryingVersions()))
                val versions = listLoaders(vanillaVersion, strings, preferences = preferences)
                val latest = QuiltMeta.latestGrown(versions)
                    ?: throw IOException(strings.loaderNoVersionForGame("Quilt", vanillaVersion))
                latest.version
            }

            step = QuiltStep.PROFILE
            onProgress(QuiltProgress(QuiltStep.PROFILE, strings.loaderFetchingProfile("Quilt", chosen)))
            val profileText = VanillaInstaller.fetchText(
                listOf(QuiltMeta.profileUrl(vanillaVersion, chosen)),
                strings,
                source = preferences.source,
            )
            val profile = when (val parsed = parseQuiltProfile(profileText, vanillaVersion, chosen, strings)) {
                is QuiltParse.Ok -> parsed.value
                is QuiltParse.Failure -> throw IOException(parsed.reason)
            }

            step = QuiltStep.WRITE_JSON
            val versionId = QuiltMeta.versionId(vanillaVersion, chosen)
            onProgress(QuiltProgress(step, strings.loaderWritingJson(versionId)))
            // 先挂「正在装」标记再写 json：库还没下完时这个目录不该出现在实例列表里。
            val loaderDir = FabricFiles.versionDir(gameRoot, versionId)
            onVersionDir(loaderDir)
            markDir = loaderDir
            InstallMark.mark(loaderDir)
            val jsonFile = FabricFiles.writeProfile(gameRoot, versionId, profile.raw, strings)

            step = QuiltStep.LIBRARIES
            val librariesDir = DownloadPlanner.librariesDir(gameRoot)
            val planned = FabricLibraries.plan(
                version = profile.versionJson,
                librariesDir = librariesDir,
            )
            // Quilt 的 profile 同样有库不带 sha1 与 size（实测 14 个库里一个都没带）。
            // 不补的话：包下坏了发现不了、进度条分母偏小、已下过的也判断不出能跳过。
            // 补不到就按原样继续 —— 少一层保险比不上整个安装失败。
            val checksummed = RemoteChecksums().enrichWithStats(planned)
            val items = checksummed.items
            onProgress(
                QuiltProgress(
                    step = QuiltStep.LIBRARIES,
                    detail = if (checksummed.filled > 0) {
                        strings.loaderLibrariesDetailFilled("Quilt", items.size, checksummed.filled)
                    } else {
                        strings.loaderLibrariesDetail("Quilt", items.size)
                    },
                ),
            )

            // 目录先串行建好，避免多个并发线程同时 mkdirs 打架（HttpDownloader 里也防了一手）。
            items.mapNotNull { fsPathOf(it.target).parent }.distinct().forEach { LocalFiles.makeDirs(it) }

            val report = HttpDownloader(preferences = preferences, parallelism = parallelism, strings = strings).download(items) { p ->
                onProgress(
                    QuiltProgress(
                        step = QuiltStep.LIBRARIES,
                        detail = strings.loaderLibraryProgress(chosen, p.completedFiles, p.totalFiles),
                        done = p.completedBytes,
                        total = p.totalBytes,
                    ),
                )
            }
            if (!report.ok) {
                throw IOException(
                    strings.loaderLibrariesFailed("Quilt", report.failures.size) +
                        DownloadFailureText.describe(
                            report.failures,
                            DownloadFailureText.INSTALL_MAX_LISTED,
                            strings,
                        ),
                )
            }

            Outcome.Ok(
                QuiltInstallResult(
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
            // 用户点了取消：这不是安装失败，别包成失败让界面报红。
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

    /** 扫描磁盘上已装的 Quilt 版本，给 UI 做「已安装」提示。 */
    fun installedLoaders(gameRoot: FsPath, vanillaVersion: String): List<InstalledQuilt> {
        val versionsRoot = gameRoot.child("versions")
        if (!LocalFiles.isDirectory(versionsRoot)) return emptyList()
        return LocalFiles.childrenOrEmpty(versionsRoot)
            .filter { LocalFiles.isDirectory(it) }
            .mapNotNull { dir ->
                // 装到一半的目录不算「已安装」，否则界面上会提前出现已安装提示。
                if (InstallMark.isMarked(dir)) return@mapNotNull null
                val json = dir.child(dir.name + ".json")
                if (!LocalFiles.isFile(json)) return@mapNotNull null
                val text = (LocalFiles.readText(json) as? Outcome.Ok)?.value ?: return@mapNotNull null
                val parsed = runCatching { parseVersionJson(text) }.getOrNull() ?: return@mapNotNull null
                if (parsed.inheritsFrom != vanillaVersion) return@mapNotNull null
                if (!parsed.mainClass.contains("quilt", ignoreCase = true)) return@mapNotNull null
                val loader = QuiltMeta.loaderVersionFromId(dir.name) ?: return@mapNotNull null
                InstalledQuilt(versionId = dir.name, loaderVersion = loader)
            }
            .sortedWith { a, b -> QuiltMeta.compareVersions(a.loaderVersion, b.loaderVersion) }
    }

    /** 建实例：gameVersion 仍是原版号，loader 标 QUILT。 */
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
                ?: QuiltMeta.displayName(gameVersion, loaderVersion),
            gameVersion = gameVersion,
            loader = LoaderKind.QUILT,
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
 * 安装步骤；失败时 [QuiltStep.label] 直接进 [FailureReason.stage]，[QuiltStep.hint] 进 hint。
 */
enum class QuiltStep {
    LOADER_LIST,
    PROFILE,
    WRITE_JSON,
    LIBRARIES,
    ;

    /** 界面上的步骤名；枚举值要进日志与 [FailureReason.stage]，不跟语言走。 */
    fun labelOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
        LOADER_LIST -> strings[UiText.STEP_QUILT_LOADER_LIST]
        PROFILE -> strings[UiText.STEP_QUILT_PROFILE]
        WRITE_JSON -> strings[UiText.STEP_QUILT_WRITE_JSON]
        LIBRARIES -> strings[UiText.STEP_QUILT_LIBRARIES]
    }

    /** 这一步失败时的「下一步该怎么办」；调用方拿不到语言环境就退回简中。 */
    fun hintOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
        LOADER_LIST -> strings[UiText.STEP_QUILT_LOADER_LIST_HINT]
        PROFILE -> strings[UiText.STEP_QUILT_PROFILE_HINT]
        WRITE_JSON -> strings[UiText.STEP_QUILT_WRITE_JSON_HINT]
        LIBRARIES -> strings[UiText.STEP_QUILT_LIBRARIES_HINT]
    }

    companion object {
        /** 按 [name] 反查；[FailureReason.stage] 存的就是它。 */
        fun fromName(name: String): QuiltStep? = entries.firstOrNull { it.name == name }
    }
}
data class QuiltProgress(
    val step: QuiltStep,
    val detail: String = "",
    val done: Long = 0L,
    val total: Long = 0L,
) {
    val fraction: Float
        get() = if (total > 0) (done.toDouble() / total).toFloat().coerceIn(0f, 1f) else 0f
}

data class QuiltInstallResult(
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

data class InstalledQuilt(val versionId: String, val loaderVersion: String)
