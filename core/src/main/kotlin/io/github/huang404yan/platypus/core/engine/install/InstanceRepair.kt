package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.normalized
import io.github.huang404yan.platypus.core.engine.download.DownloadFailure
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.DownloadProgress
import io.github.huang404yan.platypus.core.engine.download.DownloadReport
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.launch.VersionResolver
import io.github.huang404yan.platypus.core.engine.loader.FabricLibraries
import io.github.huang404yan.platypus.core.engine.loader.FabricMeta
import io.github.huang404yan.platypus.core.engine.loader.ForgeMeta
import io.github.huang404yan.platypus.core.engine.loader.LegacyFabricMeta
import io.github.huang404yan.platypus.core.engine.loader.NeoForgeMeta
import io.github.huang404yan.platypus.core.engine.loader.QuiltMeta
import io.github.huang404yan.platypus.core.engine.repair.RepairProgress
import io.github.huang404yan.platypus.core.engine.repair.RepairStage
import io.github.huang404yan.platypus.core.engine.repair.reportRepairProgress
import io.github.huang404yan.platypus.core.engine.version.DownloadPlanner
import io.github.huang404yan.platypus.core.engine.version.OsFamily
import io.github.huang404yan.platypus.core.engine.version.VersionJson
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import io.github.huang404yan.platypus.core.engine.version.parseVersionJson
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 实例启动失败时，文件层面缺的是什么。枚举名本身就是给界面做本地化的稳定 code。 */
enum class InstanceIssueKind {
    VERSION_DIR_MISSING,
    VERSION_JSON_MISSING,
    VERSION_JSON_UNREADABLE,
    PARENT_VERSION_MISSING,
    PARENT_VERSION_UNREADABLE,
    CLIENT_JAR_MISSING,
    LIBRARY_MISSING,
    ASSET_INDEX_MISSING,
}

/** 能诊断出来、但当前无法自动修复的原因。 */
enum class InstanceIssueReason {
    VERSION_ID_NOT_GAME_VERSION,
    LOADER_VERSION_UNKNOWN,
    LOADER_VERSION_MISMATCH,
    LOADER_REINSTALL_REQUIRES_JAVA,
    LOADER_NOT_SUPPORTED,
    NO_DOWNLOAD_URL,
}

/** 一条结构化诊断；path 是出问题的文件或目录，versionId 是它所属的版本。 */
data class InstanceIssue(
    val kind: InstanceIssueKind,
    val versionId: String,
    val path: String,
    /** 附加定位：父版本链上的 id 或文件对应的库名；没有就为 null。 */
    val detail: String? = null,
    val repairable: Boolean = true,
    val reason: InstanceIssueReason? = null,
)

data class InstanceDiagnosis(
    val instanceId: String,
    val versionId: String,
    val versionDir: String,
    val issues: List<InstanceIssue> = emptyList(),
) {
    val healthy: Boolean get() = issues.isEmpty()
    val repairable: Boolean get() = issues.isNotEmpty() && issues.all { it.repairable }
    val hasUnrepairable: Boolean get() = issues.any { !it.repairable }
}

/** 一次修复的结果；remaining 是修复后重新诊断的剩余问题。 */
data class InstanceRepairReport(
    val instanceId: String,
    val versionId: String,
    val initialIssues: List<InstanceIssue>,
    val repaired: List<InstanceIssue>,
    val remaining: List<InstanceIssue>,
    val restoredVersions: List<String> = emptyList(),
    val reinstalledLoader: Boolean = false,
    val downloads: List<DownloadReport> = emptyList(),
) {
    val ok: Boolean get() = remaining.isEmpty()
    val downloadFailures: List<DownloadFailure> get() = downloads.flatMap { it.failures }
}

/**
 * 实例/版本文件诊断与修复：只处理「版本 json、客户端 jar、库、资源索引」这些
 * 启动器自己能重建的文件，不碰 mods/、saves/、options.txt 等玩家数据。
 *
 * 诊断只读、不联网；修复时只补缺的那几项，已有的有效 json 不会被重写。
 */
object InstanceRepair {

    fun diagnose(
        gameDir: FsPath,
        instance: Instance,
        strings: UiStrings = UiStringsZhCn,
        javaPath: String? = null,
    ): InstanceDiagnosis {
        val versionDir = LocalFiles.parsePath(instance.directory)
        val versionId = versionDir.name
        val issues = mutableListOf<InstanceIssue>()
        val effectiveJava = javaPath?.trim()?.takeIf { it.isNotEmpty() }
            ?: instance.javaPath?.trim()?.takeIf { it.isNotEmpty() }
        val ownRepairReason = ownJsonRepairReason(instance, versionId, effectiveJava)
        if (!LocalFiles.isDirectory(versionDir)) {
            issues += InstanceIssue(
                kind = InstanceIssueKind.VERSION_DIR_MISSING,
                versionId = versionId,
                path = versionDir.text,
                repairable = ownRepairReason == null,
                reason = ownRepairReason,
            )
            return InstanceDiagnosis(instance.id, versionId, versionDir.text, issues)
        }
        val ownJsonPath = versionDir.child(versionId + ".json")
        if (!LocalFiles.isFile(ownJsonPath)) {
            issues += InstanceIssue(
                kind = InstanceIssueKind.VERSION_JSON_MISSING,
                versionId = versionId,
                path = ownJsonPath.text,
                repairable = ownRepairReason == null,
                reason = ownRepairReason,
            )
            if (isVanillaLike(instance.loader) && instance.gameVersion.trim() == versionId) {
                val jar = versionDir.child(versionId + ".jar")
                if (!isPresentFile(jar)) {
                    issues += InstanceIssue(
                        kind = InstanceIssueKind.CLIENT_JAR_MISSING,
                        versionId = versionId,
                        path = jar.text,
                        repairable = ownRepairReason == null,
                        reason = ownRepairReason,
                    )
                }
            }
            return InstanceDiagnosis(instance.id, versionId, versionDir.text, issues)
        }
        val ownText = (LocalFiles.readText(ownJsonPath) as? Outcome.Ok)?.value
        val ownJson = ownText?.takeIf { it.isNotBlank() }?.let(::parseJsonOrNull)
            ?: run {
                issues += InstanceIssue(
                    kind = InstanceIssueKind.VERSION_JSON_UNREADABLE,
                    versionId = versionId,
                    path = ownJsonPath.text,
                    repairable = ownRepairReason == null,
                    reason = ownRepairReason,
                )
                return InstanceDiagnosis(instance.id, versionId, versionDir.text, issues)
            }

        val chain = mutableListOf<Pair<String, VersionJson>>()
        chain += versionId to ownJson
        val ancestors = mutableListOf<VersionJson>()
        val seen = mutableSetOf(versionId)
        var current: VersionJson = ownJson
        while (true) {
            val parentId = current.inheritsFrom?.trim()?.takeIf { it.isNotEmpty() } ?: break
            if (!seen.add(parentId)) break
            val parentJsonPath = VersionResolver.jsonFile(gameDir, parentId)
            if (!LocalFiles.isFile(parentJsonPath)) {
                issues += InstanceIssue(
                    kind = InstanceIssueKind.PARENT_VERSION_MISSING,
                    versionId = parentId,
                    path = parentJsonPath.text,
                    detail = parentId,
                    repairable = true,
                )
                break
            }
            val parentText = (LocalFiles.readText(parentJsonPath) as? Outcome.Ok)?.value
            val parentJson = parentText?.takeIf { it.isNotBlank() }?.let(::parseJsonOrNull)
            if (parentJson == null) {
                issues += InstanceIssue(
                    kind = InstanceIssueKind.PARENT_VERSION_UNREADABLE,
                    versionId = parentId,
                    path = parentJsonPath.text,
                    detail = parentId,
                    repairable = true,
                )
                break
            }
            ancestors += parentJson
            chain += parentId to parentJson
            current = parentJson
        }

        val reportedJars = hashSetOf<String>()
        for ((id, json) in chain) {
            if (json.downloads?.client == null) continue
            val item = DownloadPlanner.clientJar(json, gameDir)
            val jar = item?.let { LocalFiles.parsePath(it.target) }
                ?: VersionResolver.jarFile(gameDir, json.id.ifBlank { id })
            if (isPresentFile(jar)) continue
            if (reportedJars.add(pathKey(jar))) {
                val can = item != null && item.url.isNotBlank()
                issues += InstanceIssue(
                    kind = InstanceIssueKind.CLIENT_JAR_MISSING,
                    versionId = json.id.ifBlank { id },
                    path = jar.text,
                    repairable = can,
                    reason = if (can) null else InstanceIssueReason.NO_DOWNLOAD_URL,
                )
            }
        }
        if (instance.loader == LoaderKind.FORGE || instance.loader == LoaderKind.NEOFORGE) {
            val ownJar = versionDir.child(versionId + ".jar")
            if (!isPresentFile(ownJar) && reportedJars.add(pathKey(ownJar))) {
                issues += InstanceIssue(
                    kind = InstanceIssueKind.CLIENT_JAR_MISSING,
                    versionId = versionId,
                    path = ownJar.text,
                    repairable = true,
                )
            }
        }

        val merged = VersionResolver.resolve(ownJson, ancestors)
        val effectiveId = merged.id.ifBlank { versionId }
        for (item in libraryItems(merged, gameDir)) {
            val file = LocalFiles.parsePath(item.target)
            if (isPresentFile(file)) continue
            val can = item.url.isNotBlank()
            issues += InstanceIssue(
                kind = InstanceIssueKind.LIBRARY_MISSING,
                versionId = effectiveId,
                path = file.text,
                detail = item.url.takeIf { it.isNotBlank() },
                repairable = can,
                reason = if (can) null else InstanceIssueReason.NO_DOWNLOAD_URL,
            )
        }
        merged.assetIndex?.let { index ->
            if (index.id.isNotBlank()) {
                val item = DownloadPlanner.assetIndex(merged, gameDir)
                val file = item?.let { LocalFiles.parsePath(it.target) }
                    ?: DownloadPlanner.assetsDir(gameDir).child("indexes").child(index.id + ".json")
                if (!isPresentFile(file)) {
                    val can = item != null && item.url.isNotBlank()
                    issues += InstanceIssue(
                        kind = InstanceIssueKind.ASSET_INDEX_MISSING,
                        versionId = effectiveId,
                        path = file.text,
                        repairable = can,
                        reason = if (can) null else InstanceIssueReason.NO_DOWNLOAD_URL,
                    )
                }
            }
        }
        return InstanceDiagnosis(instance.id, versionId, versionDir.text, issues)
    }

    /**
     * 按诊断补缺。
     *
     * 原版/加载器实例的父版本缺失用 [VanillaInstaller.plan] + 下载恢复；原版实例自身 json
     * 缺失/损坏也走同一条路；加载器实例自身 json 缺失则用对应加载器安装器重装。仅缺 jar/库/
     * 资源索引时不重写 json，直接把缺的文件下回来。
     *
     * 现有调用方（界面）可以只传前两个参数；测试与非默认配置可传 manifest / manifestCacheFile。
     * 传了 manifest 就直接用它；否则 manifestCacheFile 存在时走 loadManifestDetailed（网络失败退缓存）。
     *
     * [onProgress] 按阶段汇报进度，只给界面显示用；回调抛出的异常不会影响修复。
     */
    suspend fun repair(
        gameDir: FsPath,
        instance: Instance,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        manifest: VersionManifest? = null,
        manifestCacheFile: FsPath? = null,
        javaPath: String? = null,
        onProgress: (RepairProgress) -> Unit = {},
    ): Outcome<InstanceRepairReport> = withContext(Dispatchers.IO) {
        reportRepairProgress(onProgress, RepairProgress(RepairStage.DIAGNOSING))
        try {
            repairInternal(
                gameDir,
                instance,
                strings,
                preferences,
                manifest,
                manifestCacheFile,
                javaPath,
                onProgress,
            )
        } finally {
            reportRepairProgress(onProgress, RepairProgress(RepairStage.DONE, fraction = 1f))
        }
    }

    private suspend fun repairInternal(
        gameDir: FsPath,
        instance: Instance,
        strings: UiStrings,
        preferences: DownloadPreferences,
        manifest: VersionManifest?,
        manifestCacheFile: FsPath?,
        javaPath: String?,
        onProgress: (RepairProgress) -> Unit,
    ): Outcome<InstanceRepairReport> {
        val versionDir = LocalFiles.parsePath(instance.directory)
        val versionId = versionDir.name
        val effectiveJava = javaPath?.trim()?.takeIf { it.isNotEmpty() }
            ?: instance.javaPath?.trim()?.takeIf { it.isNotEmpty() }
        val initial = diagnose(gameDir, instance, strings, effectiveJava)
        if (initial.healthy) {
            return Outcome.Ok(
                InstanceRepairReport(
                    instanceId = instance.id,
                    versionId = versionId,
                    initialIssues = emptyList(),
                    repaired = emptyList(),
                    remaining = emptyList(),
                ),
            )
        }
        val blocked = initial.issues.firstOrNull { !it.repairable }
        if (blocked != null) {
            return Outcome.Failed(
                FailureReason(
                    stage = "INSTANCE_REPAIR_" + (blocked.reason?.name ?: "UNREPAIRABLE"),
                    message = blocked.kind.name + ": " + blocked.path,
                    hint = blocked.reason?.name,
                ),
            )
        }

        val downloads = mutableListOf<DownloadReport>()
        val restored = mutableListOf<String>()
        return try {
            var cachedManifest: VersionManifest? = manifest
            suspend fun manifestNow(): VersionManifest {
                cachedManifest?.let { return it }
                // 修复不能写 manifest-cache.json：这里只读缓存兜底，不复用会写缓存的 loadManifestDetailed。
                val loaded = if (manifestCacheFile != null) {
                    loadManifestReadOnly(manifestCacheFile, preferences)
                } else {
                    VanillaInstaller.loadManifest(preferences = preferences)
                }
                cachedManifest = loaded
                return loaded
            }

            val ownJsonIssue = if (isVanillaLike(instance.loader) && instance.gameVersion.trim() == versionId) {
                initial.issues.firstOrNull {
                    it.versionId == versionId &&
                        (it.kind == InstanceIssueKind.VERSION_JSON_MISSING ||
                            it.kind == InstanceIssueKind.VERSION_JSON_UNREADABLE)
                }
            } else {
                null
            }
            val vanillaRestoreIds = LinkedHashSet<String>()
            var loaderReinstall = false
            for (issue in initial.issues) {
                when (issue.kind) {
                    InstanceIssueKind.VERSION_DIR_MISSING -> {
                        if (isVanillaLike(instance.loader)) {
                            vanillaRestoreIds += versionId
                        } else {
                            loaderReinstall = true
                        }
                    }
                    InstanceIssueKind.VERSION_JSON_MISSING,
                    InstanceIssueKind.VERSION_JSON_UNREADABLE -> {
                        if (issue == ownJsonIssue) {
                            // 原版实例只缺自身 json：下面优先走单文件修复。
                        } else if (isVanillaLike(instance.loader)) {
                            vanillaRestoreIds += versionId
                        } else {
                            loaderReinstall = true
                        }
                    }
                    InstanceIssueKind.PARENT_VERSION_MISSING,
                    InstanceIssueKind.PARENT_VERSION_UNREADABLE -> vanillaRestoreIds += issue.versionId
                    else -> Unit
                }
            }

            var baseInstance: Instance? = null
            if (loaderReinstall) {
                val baseVersion = instance.gameVersion.trim()
                val base = instance.copy(
                    id = baseVersion,
                    gameVersion = baseVersion,
                    loader = LoaderKind.VANILLA,
                    loaderVersion = null,
                    directory = DownloadPlanner.versionDir(gameDir, baseVersion).text,
                )
                baseInstance = base
                val baseDiagnosis = diagnose(gameDir, base, strings, effectiveJava)
                if (baseDiagnosis.issues.any {
                        it.kind == InstanceIssueKind.VERSION_DIR_MISSING ||
                            it.kind == InstanceIssueKind.VERSION_JSON_MISSING ||
                            it.kind == InstanceIssueKind.VERSION_JSON_UNREADABLE
                    }
                ) {
                    vanillaRestoreIds += baseVersion
                }
            }

            if (ownJsonIssue != null) {
                val singleFileOk = tryRestoreVersionJsonOnly(
                    gameDir = gameDir,
                    instance = instance,
                    versionId = versionId,
                    versionDir = versionDir,
                    issue = ownJsonIssue,
                    strings = strings,
                    preferences = preferences,
                    manifest = { manifestNow() },
                    effectiveJava = effectiveJava,
                    onProgress = onProgress,
                )
                if (singleFileOk) {
                    restored += versionId
                } else {
                    vanillaRestoreIds += versionId
                }
            }

            for (id in vanillaRestoreIds) {
                val versionManifest = manifestNow()
                restoreVersionViaPlan(gameDir, id, versionManifest, preferences, downloads, restored, onProgress)
            }

            if (loaderReinstall) {
                val base = baseInstance!!
                downloadMissingFiles(gameDir, base, preferences, downloads, onProgress)
                val loaderVersion = effectiveLoaderVersion(instance, versionId)
                val result = reinstallLoader(
                    gameDir = gameDir,
                    instance = instance,
                    versionId = versionId,
                    loaderVersion = loaderVersion,
                    javaPath = effectiveJava,
                    preferences = preferences,
                    strings = strings,
                    onProgress = onProgress,
                )
                when (result) {
                    is Outcome.Ok -> {
                        restored += versionId
                    }
                    is Outcome.Failed -> return Outcome.Failed(result.reason)
                    Outcome.Cancelled -> return Outcome.Cancelled
                }
            }

            downloadMissingFiles(gameDir, instance, preferences, downloads, onProgress)

            reportRepairProgress(onProgress, RepairProgress(RepairStage.VERIFYING))
            val after = diagnose(gameDir, instance, strings, effectiveJava)
            val remainingKeys = after.issues.map(::issueKey).toSet()
            val repaired = initial.issues.filter { issueKey(it) !in remainingKeys }
            Outcome.Ok(
                InstanceRepairReport(
                    instanceId = instance.id,
                    versionId = versionId,
                    initialIssues = initial.issues,
                    repaired = repaired,
                    remaining = after.issues,
                    restoredVersions = restored.distinct(),
                    reinstalledLoader = loaderReinstall,
                    downloads = downloads.toList(),
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Outcome.Failed(
                FailureReason(
                    stage = "INSTANCE_REPAIR",
                    message = e.message?.takeIf { it.isNotBlank() } ?: (e::class.simpleName ?: strings.installerUnknownError),
                    cause = e,
                ),
            )
        }
    }

    private suspend fun loadManifestReadOnly(
        cacheFile: FsPath,
        preferences: DownloadPreferences,
    ): VersionManifest =
        try {
            VanillaInstaller.loadManifest(preferences = preferences)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            VersionManifestCache.read(cacheFile)?.manifest ?: throw e
        }

    /**
     * 原版实例只缺自身 json 时的最小修复：只拉并写回 versions/<id>/<id>.json，
     * 失败返回 false 由调用方退回整版恢复；不碰任何玩家数据或设置文件。
     */
    private suspend fun tryRestoreVersionJsonOnly(
        gameDir: FsPath,
        instance: Instance,
        versionId: String,
        versionDir: FsPath,
        issue: InstanceIssue,
        strings: UiStrings,
        preferences: DownloadPreferences,
        manifest: suspend () -> VersionManifest,
        effectiveJava: String?,
        onProgress: (RepairProgress) -> Unit,
    ): Boolean {
        reportRepairProgress(onProgress, RepairProgress(RepairStage.PLANNING))
        reportRepairProgress(onProgress, RepairProgress(RepairStage.DOWNLOADING))
        val jsonText = try {
            VanillaInstaller.loadVersionJson(versionId, manifest(), strings, preferences)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return false
        }
        if (jsonText.isBlank() || parseJsonOrNull(jsonText) == null) return false
        reportRepairProgress(onProgress, RepairProgress(RepairStage.FIXING))
        return try {
            val ownJsonPath = VersionResolver.jsonFile(gameDir, versionId)
            if (issue.kind == InstanceIssueKind.VERSION_JSON_UNREADABLE && LocalFiles.isFile(ownJsonPath)) {
                val brokenPath = versionDir.child(versionId + ".json.broken")
                if (!LocalFiles.exists(brokenPath)) {
                    if (LocalFiles.copy(ownJsonPath, brokenPath) !is Outcome.Ok) return false
                }
            }
            if (VersionJsonWriter.write(gameDir, versionId, jsonText, strings) !is Outcome.Ok) return false
            val after = diagnose(gameDir, instance, strings, effectiveJava)
            after.issues.none {
                it.versionId == versionId &&
                    (it.kind == InstanceIssueKind.VERSION_JSON_MISSING ||
                        it.kind == InstanceIssueKind.VERSION_JSON_UNREADABLE)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    private fun ownJsonRepairReason(instance: Instance, versionId: String, javaPath: String?): InstanceIssueReason? {
        val gameVersion = instance.gameVersion.trim()
        return when (instance.loader) {
            LoaderKind.VANILLA, LoaderKind.OTHER ->
                if (versionId == gameVersion) null else InstanceIssueReason.VERSION_ID_NOT_GAME_VERSION
            LoaderKind.FABRIC -> {
                val loader = effectiveLoaderVersion(instance, versionId)
                    ?: return InstanceIssueReason.LOADER_VERSION_UNKNOWN
                if (FabricMeta.versionId(gameVersion, loader) == versionId) null else InstanceIssueReason.LOADER_VERSION_MISMATCH
            }
            LoaderKind.QUILT -> {
                val loader = effectiveLoaderVersion(instance, versionId)
                    ?: return InstanceIssueReason.LOADER_VERSION_UNKNOWN
                if (QuiltMeta.versionId(gameVersion, loader) == versionId) null else InstanceIssueReason.LOADER_VERSION_MISMATCH
            }
            LoaderKind.LEGACY_FABRIC -> {
                val loader = effectiveLoaderVersion(instance, versionId)
                    ?: return InstanceIssueReason.LOADER_VERSION_UNKNOWN
                if (LegacyFabricMeta.versionId(gameVersion, loader) == versionId) null else InstanceIssueReason.LOADER_VERSION_MISMATCH
            }
            LoaderKind.FORGE -> {
                val loader = effectiveLoaderVersion(instance, versionId)
                    ?: return InstanceIssueReason.LOADER_VERSION_UNKNOWN
                if (ForgeMeta.versionId(gameVersion, loader) != versionId) return InstanceIssueReason.LOADER_VERSION_MISMATCH
                if (javaPath.isNullOrBlank()) InstanceIssueReason.LOADER_REINSTALL_REQUIRES_JAVA else null
            }
            LoaderKind.NEOFORGE -> {
                val loader = effectiveLoaderVersion(instance, versionId)
                    ?: return InstanceIssueReason.LOADER_VERSION_UNKNOWN
                if (NeoForgeMeta.versionId(loader) != versionId) return InstanceIssueReason.LOADER_VERSION_MISMATCH
                if (javaPath.isNullOrBlank()) InstanceIssueReason.LOADER_REINSTALL_REQUIRES_JAVA else null
            }
            LoaderKind.LITELOADER, LoaderKind.OPTIFINE -> InstanceIssueReason.LOADER_NOT_SUPPORTED
        }
    }

    private fun effectiveLoaderVersion(instance: Instance, versionId: String): String? {
        instance.loaderVersion?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        return when (instance.loader) {
            LoaderKind.FABRIC -> FabricMeta.loaderVersionFromId(versionId)
            LoaderKind.QUILT -> QuiltMeta.loaderVersionFromId(versionId)
            LoaderKind.LEGACY_FABRIC -> LegacyFabricMeta.loaderVersionFromId(versionId)
            LoaderKind.FORGE -> ForgeMeta.loaderVersionFromId(versionId)
            LoaderKind.NEOFORGE -> NeoForgeMeta.loaderVersionFromId(versionId)
            else -> null
        }
    }

    private fun isVanillaLike(loader: LoaderKind): Boolean =
        loader == LoaderKind.VANILLA || loader == LoaderKind.OTHER

    private fun parseJsonOrNull(text: String): VersionJson? =
        try {
            parseVersionJson(text)
        } catch (_: Exception) {
            null
        }

    private fun isPresentFile(file: FsPath): Boolean =
        LocalFiles.isFile(file) && LocalFiles.sizeOrZero(file) > 0L

    private fun pathKey(path: FsPath): String {
        val text = path.normalized().text
        return if (LocalFiles.caseInsensitive) text.lowercase() else text
    }

    private fun issueKey(issue: InstanceIssue): String =
        issue.kind.name + "|" + issue.versionId + "|" + issue.path.lowercase()

    private fun libraryItems(version: VersionJson, gameDir: FsPath): List<DownloadItem> {
        val os = OsFamily.current()
        val arch = OsFamily.currentArch()
        val fromMojang = DownloadPlanner.libraries(version, gameDir, os, arch)
        // 老版本的原生库只有 classifiers、没有 artifact，DownloadPlanner 已经按平台取了对应
        // classifier；再交给 FabricLibraries 会把不存在的「主 artifact」也算进来。只把
        // 没有 downloads、或 downloads 里没有可下载 artifact/classifier 的平铺库交给它。
        val flatLibraries = version.libraries.filter { library ->
            val downloads = library.downloads
            if (downloads == null) return@filter true
            if (downloads.artifact != null) return@filter false
            val classifier = library.nativeClassifier(os)
            val classifierFile = if (classifier != null) downloads.classifiers?.get(classifier) else null
            classifierFile == null
        }
        val fromLoader = if (flatLibraries.isEmpty()) {
            emptyList()
        } else {
            FabricLibraries.plan(
                version = version.copy(libraries = flatLibraries),
                librariesDir = DownloadPlanner.librariesDir(gameDir),
                os = os,
                arch = arch,
            )
        }
        return (fromMojang + fromLoader).distinctBy { pathKey(LocalFiles.parsePath(it.target)) }
    }

    private suspend fun restoreVersionViaPlan(
        gameDir: FsPath,
        versionId: String,
        manifest: VersionManifest,
        preferences: DownloadPreferences,
        downloads: MutableList<DownloadReport>,
        restored: MutableList<String>,
        onProgress: (RepairProgress) -> Unit,
    ) {
        reportRepairProgress(onProgress, RepairProgress(RepairStage.PLANNING))
        val plan = withPlanLock(gameDir, versionId) {
            VanillaInstaller.plan(
                gameDir = gameDir,
                versionId = versionId,
                manifest = manifest,
                preferences = preferences,
            )
        }
        val report = VanillaInstaller.download(
            plan.items,
            preferences = preferences,
            onProgress = { progress -> reportRepairProgress(onProgress, progress.toRepairProgress()) },
        )
        downloads += report
        restored += versionId
    }

    private suspend fun reinstallLoader(
        gameDir: FsPath,
        instance: Instance,
        versionId: String,
        loaderVersion: String?,
        javaPath: String?,
        preferences: DownloadPreferences,
        strings: UiStrings,
        onProgress: (RepairProgress) -> Unit,
    ): Outcome<Unit> {
        val gameVersion = instance.gameVersion.trim()
        val loader = loaderVersion ?: return Outcome.Failed(
            FailureReason(stage = "INSTANCE_REPAIR", message = "LOADER_VERSION_UNKNOWN"),
        )
        reportRepairProgress(onProgress, RepairProgress(RepairStage.INSTALLING))
        return when (instance.loader) {
            LoaderKind.FABRIC -> withLoaderLock(gameDir, "fabric", gameVersion) {
                mapLoaderOutcome(
                    FabricInstaller.install(
                        gameRoot = gameDir,
                        vanillaVersion = gameVersion,
                        loaderVersion = loader,
                        strings = strings,
                        preferences = preferences,
                        onProgress = { reportRepairProgress(onProgress, RepairProgress(RepairStage.INSTALLING)) },
                    ),
                )
            }
            LoaderKind.QUILT -> withLoaderLock(gameDir, "quilt", gameVersion) {
                mapLoaderOutcome(
                    QuiltInstaller.install(
                        gameRoot = gameDir,
                        vanillaVersion = gameVersion,
                        loaderVersion = loader,
                        strings = strings,
                        preferences = preferences,
                        onProgress = { reportRepairProgress(onProgress, RepairProgress(RepairStage.INSTALLING)) },
                    ),
                )
            }
            LoaderKind.LEGACY_FABRIC -> withLoaderLock(gameDir, "legacyfabric", gameVersion) {
                mapLoaderOutcome(
                    LegacyFabricInstaller.install(
                        gameRoot = gameDir,
                        vanillaVersion = gameVersion,
                        loaderVersion = loader,
                        strings = strings,
                        preferences = preferences,
                        onProgress = { reportRepairProgress(onProgress, RepairProgress(RepairStage.INSTALLING)) },
                    ),
                )
            }
            LoaderKind.FORGE -> withLoaderLock(gameDir, "forge", gameVersion) {
                val java = javaPath ?: return@withLoaderLock Outcome.Failed(
                    FailureReason(stage = "INSTANCE_REPAIR", message = "LOADER_REINSTALL_REQUIRES_JAVA"),
                )
                mapLoaderOutcome(
                    ForgeInstaller.install(
                        gameRoot = gameDir,
                        vanillaVersion = gameVersion,
                        javaPath = java,
                        forgeVersion = loader,
                        strings = strings,
                        preferences = preferences,
                        onProgress = { reportRepairProgress(onProgress, RepairProgress(RepairStage.INSTALLING)) },
                    ),
                )
            }
            LoaderKind.NEOFORGE -> withLoaderLock(gameDir, "neoforge", gameVersion) {
                val java = javaPath ?: return@withLoaderLock Outcome.Failed(
                    FailureReason(stage = "INSTANCE_REPAIR", message = "LOADER_REINSTALL_REQUIRES_JAVA"),
                )
                mapLoaderOutcome(
                    NeoForgeInstaller.install(
                        gameRoot = gameDir,
                        vanillaVersion = gameVersion,
                        javaPath = java,
                        neoforgeVersion = loader,
                        strings = strings,
                        preferences = preferences,
                        onProgress = { reportRepairProgress(onProgress, RepairProgress(RepairStage.INSTALLING)) },
                    ),
                )
            }
            else -> Outcome.Failed(
                FailureReason(
                    stage = "INSTANCE_REPAIR",
                    message = "LOADER_NOT_SUPPORTED: " + instance.loader.name + " / " + versionId,
                ),
            )
        }
    }

    private fun <T> mapLoaderOutcome(outcome: Outcome<T>): Outcome<Unit> = when (outcome) {
        is Outcome.Ok -> Outcome.Ok(Unit)
        is Outcome.Failed -> Outcome.Failed(outcome.reason)
        Outcome.Cancelled -> Outcome.Cancelled
    }

    private suspend fun downloadMissingFiles(
        gameDir: FsPath,
        instance: Instance,
        preferences: DownloadPreferences,
        downloads: MutableList<DownloadReport>,
        onProgress: (RepairProgress) -> Unit,
    ) {
        val versionDir = LocalFiles.parsePath(instance.directory)
        val versionId = versionDir.name
        val ownJsonPath = versionDir.child(versionId + ".json")
        val ownText = (LocalFiles.readText(ownJsonPath) as? Outcome.Ok)?.value ?: return
        val ownJson = ownText.takeIf { it.isNotBlank() }?.let(::parseJsonOrNull) ?: return
        val chain = mutableListOf<Pair<String, VersionJson>>()
        chain += versionId to ownJson
        val ancestors = mutableListOf<VersionJson>()
        val seen = mutableSetOf(versionId)
        var current: VersionJson = ownJson
        while (true) {
            val parentId = current.inheritsFrom?.trim()?.takeIf { it.isNotEmpty() } ?: break
            if (!seen.add(parentId)) break
            val parentJsonPath = VersionResolver.jsonFile(gameDir, parentId)
            val parentText = (LocalFiles.readText(parentJsonPath) as? Outcome.Ok)?.value ?: break
            val parentJson = parentText.takeIf { it.isNotBlank() }?.let(::parseJsonOrNull) ?: break
            ancestors += parentJson
            chain += parentId to parentJson
            current = parentJson
        }
        val items = mutableListOf<DownloadItem>()
        for ((id, json) in chain) {
            if (json.downloads?.client != null) {
                DownloadPlanner.clientJar(json, gameDir)?.let { items += it }
            }
        }
        val merged = VersionResolver.resolve(ownJson, ancestors)
        if (instance.loader == LoaderKind.FORGE || instance.loader == LoaderKind.NEOFORGE) {
            val ownJar = versionDir.child(versionId + ".jar")
            if (!isPresentFile(ownJar)) {
                val parentId = ownJson.inheritsFrom?.trim()?.takeIf { it.isNotEmpty() }
                    ?: instance.gameVersion.trim()
                val parentJar = if (parentId.isNotEmpty()) {
                    DownloadPlanner.versionDir(gameDir, parentId).child(parentId + ".jar")
                } else {
                    null
                }
                var copied = false
                if (parentJar != null && isPresentFile(parentJar)) {
                    val kind = if (instance.loader == LoaderKind.FORGE) "forge" else "neoforge"
                    val base = instance.gameVersion.trim().ifEmpty { parentId }
                    copied = withLoaderLock(gameDir, kind, base) {
                        LocalFiles.copy(parentJar, ownJar) is Outcome.Ok
                    }
                }
                if (!copied) {
                    val fallback = DownloadPlanner.clientJar(ownJson, gameDir)
                        ?: DownloadPlanner.clientJar(merged, gameDir)
                    if (fallback != null && fallback.url.isNotBlank()) {
                        items += if (fallback.target == ownJar.text) fallback else fallback.copy(target = ownJar.text)
                    }
                }
            }
        }
        DownloadPlanner.assetIndex(merged, gameDir)?.let { items += it }
        items += libraryItems(merged, gameDir)
        val seenTargets = hashSetOf<String>()
        val missing = items.filter { item ->
            if (item.url.isBlank()) return@filter false
            val file = LocalFiles.parsePath(item.target)
            if (isPresentFile(file)) return@filter false
            seenTargets.add(pathKey(file))
        }
        if (missing.isEmpty()) return
        reportRepairProgress(onProgress, RepairProgress(RepairStage.PLANNING))
        val report = VanillaInstaller.download(
            missing,
            preferences = preferences,
            onProgress = { progress -> reportRepairProgress(onProgress, progress.toRepairProgress()) },
        )
        downloads += report
    }

    private fun DownloadProgress.toRepairProgress(): RepairProgress {
        val fraction = if (totalBytes > 0L) {
            (completedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }
        return RepairProgress(
            stage = RepairStage.DOWNLOADING,
            fraction = fraction,
            doneBytes = completedBytes,
            totalBytes = totalBytes,
            doneFiles = completedFiles,
            totalFiles = totalFiles,
        )
    }
}
