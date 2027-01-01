package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.a3AttemptOrNull
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.DownloadSource
import io.github.huang404yan.platypus.core.engine.download.HttpDownloader
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.InstallMark
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.loader.ForgeMeta
import io.github.huang404yan.platypus.core.engine.loader.ForgeParse
import io.github.huang404yan.platypus.core.engine.loader.ForgeVersion
import io.github.huang404yan.platypus.core.engine.loader.parseForgePromotions
import io.github.huang404yan.platypus.core.engine.loader.parseForgeVersions
import io.github.huang404yan.platypus.core.engine.version.DownloadPlanner
import io.github.huang404yan.platypus.core.engine.version.VersionJson
import io.github.huang404yan.platypus.core.engine.version.parseVersionJson
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFile
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Forge 安装：拉推荐版本 → 下官方 installer → 跑 `--installClient` → 校验产物。
 *
 * 为什么不像 Fabric 那样自己拼版本 json：Forge 的客户端 jar 要依次经过
 * jarsplitter（拆 slim/extra）、ForgeAutoRenamingTool（改名到 srg）、binarypatcher
 * （打 client.lzma 补丁）三道 processor，产物还要落到 libraries/net/minecraft/client/...
 * 手写这套链不仅长，还会随 Forge 版本变。官方 installer 就是干这件事的，直接调它最稳。
 *
 * 代价是起一个 Java 子进程（约 3 分钟、100 MB）。所以中途的进度只能靠 installer
 * 自己打的日志行——把它原样显示给用户，比编一个假进度条诚实。
 *
 * 注意：Forge 的 install_profile.json 里作者写了「Please do not automate the download
 * and installation of Forge.」并要求去 patreon 支持。这里保留官方安装器原样、不加镜像、
 * 不改其行为，界面上也写了「安装器来自 Forge 官方」的说明。
 */
object ForgeInstaller {

    /** 跑 installer 的总超时。实测 1.20.1 约 3 分钟，给到 15 分钟容忍慢网。 */
    private const val INSTALL_TIMEOUT_MINUTES = 15L

    /**
     * 拉某个原版版本下**全部** Forge 版本，给 UI 选版本用。
     *
     * 两路都拉：promotions_slim.json（4 KB，给推荐/最新打标记）与 maven-metadata.xml
     * （200 KB，给全量版本号）。maven 拉不到时退回只有推荐与最新两条——
     * 那时候至少还能装，不至于连装都装不了。
     */
    suspend fun listVersions(
        gameVersion: String,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
    ): List<ForgeVersion> = listVersionsWith(gameVersion, strings, preferences = preferences) { urls, httpStrings, source ->
        VanillaInstaller.fetchText(urls, httpStrings, source)
    }

    /** [listVersions] 的可注入版本，fetchText 只供单测替换。 */
    internal suspend fun listVersionsWith(
        gameVersion: String,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        fetchText: suspend (urls: List<String>, strings: UiStrings, source: DownloadSource) -> String,
    ): List<ForgeVersion> = withContext(Dispatchers.IO) {
        val promotions = try {
            when (val parsed = parseForgePromotions(
                fetchText(listOf(ForgeMeta.PROMOTIONS_URL), strings, preferences.source),
                gameVersion,
                strings,
            )) {
                is ForgeParse.Ok -> parsed.value
                is ForgeParse.Failure -> emptyList()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }

        // 镜像清单比官方旧，固定官方在前；官方失败才退镜像，不受「优先镜像」偏好翻转。
        val metadata = try {
            fetchText(ForgeMeta.mavenMetadataUrls(), strings, DownloadSource.AUTO)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        if (metadata != null) {
            when (val parsed = parseForgeVersions(metadata, gameVersion, promotions, strings)) {
                is ForgeParse.Ok -> return@withContext parsed.value
                // maven 清单里没有这个原版版本：退回 promotions 的结论（可能是真的没有）
                is ForgeParse.Failure -> Unit
            }
        }
        if (promotions.isEmpty()) {
            throw IOException(strings.forgeNoVersions(gameVersion))
        }
        promotions
    }

    /**
     * 装 Forge 到 gameRoot。
     *
     * 与 [FabricInstaller.install] 同一形状：失败走 [Outcome.Failed]，卡在哪一步在
     * [FailureReason.stage] 里（就是 [ForgeStep.label] 那句），下一步建议在 [FailureReason.hint] 里。
     * 取消仍然原样抛 [CancellationException]，不包成 [Outcome.Cancelled]。
     *
     * @param vanillaVersion 原版版本号（1.20.1）；installer 装出来的版本 json 的 inheritsFrom。
     * @param forgeVersion 具体 Forge 版本（47.4.0）；传空则取 recommended，没有就取 latest。
     * @param javaPath 跑 installer 用的 java；用游戏本身要求的那个主版本最稳（老版本 Forge 要 Java 8）。
     */
    suspend fun install(
        gameRoot: FsPath,
        vanillaVersion: String,
        javaPath: String,
        forgeVersion: String? = null,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        onVersionDir: (FsPath) -> Unit = {},
        onProgress: (ForgeProgress) -> Unit = {},
    ): Outcome<ForgeInstallResult> = withContext(Dispatchers.IO) {
        val started = Instant.now()
        var step = ForgeStep.VERSIONS
        // 哪个目录被打了「正在装」标记（没打就是 null），收尾时按它撤。
        var markDir: FsPath? = null

        try {
            val chosen = if (!forgeVersion.isNullOrBlank()) {
                forgeVersion.trim()
            } else {
                onProgress(ForgeProgress(ForgeStep.VERSIONS, strings.installerLookupVersions("Forge", vanillaVersion)))
                val versions = listVersions(vanillaVersion, preferences = preferences)
                (versions.firstOrNull { it.recommended }
                    ?: versions.firstOrNull { it.latest }
                    ?: versions.first()).version
            }

            val versionId = ForgeMeta.versionId(vanillaVersion, chosen)
            val versionDir = DownloadPlanner.versionDir(gameRoot, versionId)
            val versionJsonFile = versionDir.child(versionId + ".json")
            onVersionDir(versionDir)

            // 已经装过就直接复用：installer 跑一次三分钟，重复装同一版本没有任何意义。
            val existing = a3AttemptOrNull {
                val text = (LocalFiles.readText(versionJsonFile) as? Outcome.Ok)?.value
                if (text != null) parseVersionJson(text) else null
            }
            if (existing != null && isForgeProfile(existing, vanillaVersion)) {
                onProgress(ForgeProgress(step, strings.installerAlreadyInstalled(versionId)))
                // 跳过安装也要补 jar：老版本装出来的目录里只有 json（这是 0.8.0 之前的 bug），
                // 少了它启动会撞 net.minecraft.server 重复导出。
                step = ForgeStep.CLIENT_JAR
                val repairedJar = ensureClientJar(gameRoot, versionId, vanillaVersion, strings) { detail ->
                    onProgress(ForgeProgress(step, detail))
                }
                return@withContext Outcome.Ok(
                    ForgeInstallResult(
                        versionId = versionId,
                        jsonFile = versionJsonFile,
                        forgeVersion = chosen,
                        versionJson = existing,
                        installerFile = ForgeMeta.installersDir(gameRoot)
                            .child(ForgeMeta.installerFileName(vanillaVersion, chosen)),
                        logFile = ForgeMeta.installersDir(gameRoot).child(versionId + "-install.log"),
                        installerExitCode = 0,
                        downloadedBytes = 0L,
                        elapsedMs = Duration.between(started, Instant.now()).toMillis(),
                        clientJarFile = repairedJar,
                    ),
                )
            }

            // installer 子进程会直接往这个目录写 json，写到一半扫描器就会把目录当实例。
            // 从起 installer 之前挂标记，整个函数收尾时撤掉。
            markDir = versionDir
            InstallMark.mark(versionDir)

            step = ForgeStep.INSTALLER
            val installersDir = ForgeMeta.installersDir(gameRoot)
            LocalFiles.makeDirs(installersDir)
            val installer = installersDir.child(ForgeMeta.installerFileName(vanillaVersion, chosen))
            val installerBytes = if (isUsableJar(installer)) {
                // 上次下过、jar 结构完好就不再重下
                onProgress(ForgeProgress(step, strings.installerReuse(installer.name)))
                0L
            } else {
                onProgress(ForgeProgress(step, strings.installerDownload(ForgeMeta.installerFileName(vanillaVersion, chosen))))
                val item = DownloadItem(
                    url = ForgeMeta.installerUrl(vanillaVersion, chosen),
                    target = installer.text,
                    size = -1L,
                    mirrors = emptyList(),
                )
                val report = HttpDownloader(preferences = preferences, strings = strings).download(listOf(item)) { p ->
                    onProgress(
                        ForgeProgress(
                            step = ForgeStep.INSTALLER,
                            detail = strings.installerDownloadProgress(p.completedFiles, p.totalFiles),
                            done = p.completedBytes,
                            total = p.totalBytes,
                        ),
                    )
                }
                if (!report.ok) {
                    val first = report.failures.first()
                    throw IOException(strings.installerDownloadFailed("Forge", first.reason))
                }
                LocalFiles.lengthOrZero(installer)
            }
            if (!isUsableJar(installer)) {
                throw IOException(strings.installerNotJar("Forge", installer.text))
            }

            step = ForgeStep.PREPARE
            // installer 硬性要求目标目录里有 launcher_profiles.json，缺了不会报错退出码却是 0，
            // 结果就是「装完了但什么都没装」。已经有的不要覆盖——那是用户真实的启动器档案。
            val profiles = gameRoot.child("launcher_profiles.json")
            if (!LocalFiles.isFile(profiles)) {
                onProgress(ForgeProgress(step, strings.installerWriteProfiles))
                val written = LocalFiles.writeText(profiles, ForgeMeta.LAUNCHER_PROFILES_JSON)
                if (written is Outcome.Failed) {
                    throw IOException(written.reason.message, written.reason.cause)
                }
            }

            step = ForgeStep.RUN
            val logFile = installersDir.child(versionId + "-install.log")
            onProgress(ForgeProgress(step, strings.installerRunning("Forge", "3", logFile.name)))
            // installer 不报总进度，只能数它打了多少行日志：总行数事先不知道，
            // 所以 total = 0（界面画不确定进度条），done = 已跑行数（用来显示「动了多少」）。
            // 用户抱怨过「安装加载器没进度条不知道情况」，有行数与秒数在动就够判断死没死。
            // 但逐行推会刷屏（一次安装三万行 = 三万次界面更新），所以交给 InstallerRunTicker
            // 按秒节流：行数一笔不漏，只把每秒一次的摘要与最后一行推上去。
            val ticker = InstallerRunTicker()
            val exitCode = runInstaller(
                java = javaPath,
                installer = installer,
                gameRoot = gameRoot,
                logFile = logFile,
                strings = strings,
            ) { line ->
                ticker.onLine(line)?.let { snap ->
                    onProgress(
                        ForgeProgress(
                            step = ForgeStep.RUN,
                            detail = snap.summary(strings),
                            done = snap.lines.toLong(),
                            total = 0L,
                        ),
                    )
                }
            }

            step = ForgeStep.VERIFY
            onProgress(ForgeProgress(step, strings.installerVerifying))
            if (exitCode != 0) {
                throw IOException(strings.installerExitCode("Forge", exitCode, logFile.text))
            }
            val versionText = (LocalFiles.readText(versionJsonFile) as? Outcome.Ok)?.value
                ?: throw IOException(strings.installerNoVersionJson(versionId, logFile.text))
            val json = parseVersionJson(versionText)
            if (!isForgeProfile(json, vanillaVersion)) {
                throw IOException(
                    strings.installerWrongProfile("Forge", json.inheritsFrom, json.mainClass, logFile.text),
                )
            }

            // installer 只产出 json 与 libraries，不在版本目录里放 <versionId>.jar。
            // 但 json 的 -DignoreList=${version_name}.jar 假定这个 jar 存在：缺了它，
            // BootstrapLauncher 会把原版 jar 当成自动模块 _1._20._1 加载，与 patch 后的
            // minecraft 模块撞包（net.minecraft.server 等），启动直接 ResolutionException。
            // 官方启动器是复制原版 client jar 顶上，这里照做。
            step = ForgeStep.CLIENT_JAR
            val clientJar = ensureClientJar(gameRoot, versionId, vanillaVersion, strings) { detail ->
                onProgress(ForgeProgress(step, detail))
            }

            Outcome.Ok(
                ForgeInstallResult(
                    versionId = versionId,
                    jsonFile = versionJsonFile,
                    forgeVersion = chosen,
                    versionJson = json,
                    installerFile = installer,
                    logFile = logFile,
                    installerExitCode = exitCode,
                    downloadedBytes = installerBytes,
                    elapsedMs = Duration.between(started, Instant.now()).toMillis(),
                    clientJarFile = clientJar,
                ),
            )
        } catch (e: CancellationException) {
            // 用户点了「取消」：这不是失败，别包成失败让界面报红。
            throw e
        } catch (e: Exception) {
            Outcome.Failed(
                FailureReason(
                    stage = step.name,
                    message = e.message?.takeIf { it.isNotBlank() }
                        ?: (e::class.simpleName ?: strings.installerUnknownError),
                    cause = e,
                    hint = step.hintOf(strings),
                ),
            )
        } finally {
            markDir?.let { InstallMark.clear(it) }
        }
    }

    /** 扫描磁盘上已装的 Forge 版本，给 UI 做「已安装」提示。 */
    fun installedLoaders(gameRoot: FsPath, vanillaVersion: String): List<InstalledForge> {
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
                if (!isForgeProfile(parsed, vanillaVersion)) return@mapNotNull null
                val version = ForgeMeta.loaderVersionFromId(dir.name) ?: return@mapNotNull null
                InstalledForge(versionId = dir.name, forgeVersion = version)
            }
            .sortedBy { it.forgeVersion }
    }

    /** 建实例：gameVersion 仍是原版号，loader 标 FORGE。 */
    suspend fun register(
        instances: InstanceRepository,
        gameRoot: FsPath,
        result: ForgeInstallResult,
        gameVersion: String,
        javaPath: String?,
        memoryMb: Int,
        instanceName: String? = null,
    ): Instance {
        val instance = Instance(
            id = result.versionId,
            name = instanceName?.takeIf { it.isNotBlank() }
                ?: ForgeMeta.displayName(gameVersion, result.forgeVersion),
            gameVersion = gameVersion,
            loader = LoaderKind.FORGE,
            loaderVersion = result.forgeVersion,
            directory = DownloadPlanner.versionDir(gameRoot, result.versionId).text,
            javaPath = javaPath,
            memoryMb = Instance.clampMemoryMb(memoryMb),
            registered = true,
        )
        instances.save(instance)
        return instance
    }

    /**
     * 补齐 <versionId>.jar：把父版本的 client jar 复制过来。
     *
     * 为什么需要它：Forge 的 version json 里写着 -DignoreList=...,${version_name}.jar，
     * 意思是「别把版本目录里那个 jar 当模块加载」。installer 自己不产出这个 jar，
     * 官方启动器会在安装后复制原版 client jar 顶上。少了它，BootstrapLauncher 会把
     * classpath 里的原版 jar 当成自动模块 _1._20._1 加载，与 patch 过的 minecraft 模块
     * 同时导出 net.minecraft.server 等包，java.lang.module.ResolutionException 直接崩。
     *
     * 不复用符号链接/硬链接：用户的游戏目录可能被打包、同步盘搬运，链过去会断。
     */
    private fun ensureClientJar(
        gameRoot: FsPath,
        versionId: String,
        vanillaVersion: String,
        strings: UiStrings,
        onDetail: (String) -> Unit,
    ): FsPath {
        val versionDir = DownloadPlanner.versionDir(gameRoot, versionId)
        LocalFiles.makeDirs(versionDir)
        val target = versionDir.child(versionId + ".jar")
        val targetBytes = LocalFiles.lengthOrZero(target)
        if (LocalFiles.isFile(target) && targetBytes > 0L) {
            onDetail(strings.clientJarExists(targetBytes / 1024 / 1024))
            return target
        }
        val source = DownloadPlanner.versionDir(gameRoot, vanillaVersion).child(vanillaVersion + ".jar")
        if (!LocalFiles.isFile(source) || LocalFiles.lengthOrZero(source) <= 0L) {
            throw IOException(strings.clientJarMissingVanilla("Forge", vanillaVersion, source.text))
        }
        onDetail(strings.clientJarCopy(source.name, target.name))
        when (val copied = LocalFiles.copy(source, target)) {
            is Outcome.Ok -> Unit
            is Outcome.Failed -> throw IOException(copied.reason.message, copied.reason.cause)
            is Outcome.Cancelled -> throw CancellationException(strings.clientJarCopyCanceled)
        }
        return target
    }

    /** 判断一个版本 json 是不是「叠在原版上的 Forge」。 */
    private fun isForgeProfile(json: VersionJson, vanillaVersion: String): Boolean {
        if (json.inheritsFrom != vanillaVersion) return false
        return ForgeMeta.acceptsMainClass(json.mainClass)
    }

    /** 只认压缩包里能找到 META-INF 的 jar；半截下载的文件会被这里挡掉。 */
    private fun isUsableJar(file: FsPath): Boolean {
        if (!LocalFiles.isFile(file) || LocalFiles.lengthOrZero(file) <= 0L) return false
        return runCatching {
            ZipFile(file.toFile()).use { it.getEntry("META-INF/MANIFEST.MF") != null }
        }.getOrDefault(false)
    }

    /**
     * 起 installer 子进程，边读日志边回调；超时强杀。
     *
     * 执行本身交给 [InstallerProcess]：那里负责「取消时真的杀进程」与「把取消当取消而不是当失败」。
     * 输出用 UTF-8 读：installer 全是英文，但版本 json 里会带中文模组名，宁可多解一次。
     */
    private suspend fun runInstaller(
        java: String,
        installer: FsPath,
        gameRoot: FsPath,
        logFile: FsPath,
        strings: UiStrings,
        onLine: (String) -> Unit,
    ): Int {
        val command = listOf(
            java,
            "-Dfile.encoding=UTF-8",
            "-Dstdout.encoding=UTF-8",
            "-jar",
            installer.text,
            "--installClient",
            gameRoot.text,
        )
        return InstallerProcess.run(
            command = command,
            workingDir = gameRoot,
            logFile = logFile,
            timeoutMillis = TimeUnit.MINUTES.toMillis(INSTALL_TIMEOUT_MINUTES),
            strings = strings,
            onLine = onLine,
        )
    }
}

/**
 * 安装步骤；失败时 [ForgeStep.label] 直接进 [FailureReason.stage]，[ForgeStep.hint] 进 hint。
 */
enum class ForgeStep {
    VERSIONS,
    INSTALLER,
    PREPARE,
    RUN,
    VERIFY,
    CLIENT_JAR,
    ;

    /** 界面上的步骤名；枚举值要进日志与 [FailureReason.stage]，不跟语言走。 */
    fun labelOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
        VERSIONS -> strings[UiText.STEP_FORGE_VERSIONS]
        INSTALLER -> strings[UiText.STEP_FORGE_INSTALLER]
        PREPARE -> strings[UiText.STEP_FORGE_PREPARE]
        RUN -> strings[UiText.STEP_FORGE_RUN]
        VERIFY -> strings[UiText.STEP_FORGE_VERIFY]
        CLIENT_JAR -> strings[UiText.STEP_FORGE_CLIENT_JAR]
    }

    /** 这一步失败时的「下一步该怎么办」；调用方拿不到语言环境就退回简中。 */
    fun hintOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
        VERSIONS -> strings[UiText.STEP_FORGE_VERSIONS_HINT]
        INSTALLER -> strings[UiText.STEP_FORGE_INSTALLER_HINT]
        PREPARE -> strings[UiText.STEP_FORGE_PREPARE_HINT]
        RUN -> strings[UiText.STEP_FORGE_RUN_HINT]
        VERIFY -> strings[UiText.STEP_FORGE_VERIFY_HINT]
        CLIENT_JAR -> strings[UiText.STEP_FORGE_CLIENT_JAR_HINT]
    }

    companion object {
        /** 按 [name] 反查；[FailureReason.stage] 存的就是它。 */
        fun fromName(name: String): ForgeStep? = entries.firstOrNull { it.name == name }
    }
}
data class ForgeProgress(
    val step: ForgeStep,
    val detail: String = "",
    val done: Long = 0L,
    val total: Long = 0L,
) {
    val fraction: Float
        get() = if (total > 0) (done.toDouble() / total).toFloat().coerceIn(0f, 1f) else 0f
}

data class ForgeInstallResult(
    val versionId: String,
    val jsonFile: FsPath,
    val forgeVersion: String,
    val versionJson: VersionJson,
    val installerFile: FsPath,
    val logFile: FsPath,
    val installerExitCode: Int,
    val downloadedBytes: Long,
    val elapsedMs: Long,
    /** 版本目录里的 <versionId>.jar（原版 client jar 的副本），缺了它启动会崩。 */
    val clientJarFile: FsPath? = null,
)

data class InstalledForge(val versionId: String, val forgeVersion: String)
