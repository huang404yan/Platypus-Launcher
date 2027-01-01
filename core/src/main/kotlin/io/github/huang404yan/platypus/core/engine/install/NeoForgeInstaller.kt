package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.a3AttemptOrNull
import io.github.huang404yan.platypus.core.engine.download.DownloadFailureText
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.HttpDownloader
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.InstallMark
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.loader.InstallerLibrary
import io.github.huang404yan.platypus.core.engine.loader.NeoForgeInstallProfile
import io.github.huang404yan.platypus.core.engine.loader.NeoForgeMeta
import io.github.huang404yan.platypus.core.engine.loader.NeoForgeParse
import io.github.huang404yan.platypus.core.engine.loader.NeoForgeVersion
import io.github.huang404yan.platypus.core.engine.loader.parseNeoForgeMetadata
import io.github.huang404yan.platypus.core.engine.loader.pickNeoForgeForMinecraft
import io.github.huang404yan.platypus.core.engine.version.DownloadPlanner
import io.github.huang404yan.platypus.core.engine.version.VersionJson
import io.github.huang404yan.platypus.core.engine.version.parseVersionJson
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.fsPathOf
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
 * NeoForge 安装：解析版本清单 → 下官方 installer → 跑 --installClient → 校验产物 → 补齐版本 jar。
 *
 * 与 [ForgeInstaller] 同构（都走官方 installer，因为客户端 jar 的 processor 链不能手写），
 * 但有四处必须不同，写在这里免得后来者当成疏漏：
 * 1. **源是 BMCLAPI 镜像**。官方 maven.neoforged.net 在本机 TLS 被重置（见 NeoForgeMeta 注释）。
 * 2. **没有推荐版本表**。版本清单是 maven-metadata.xml，要按「推出来的 MC 版本」自己挑。
 * 3. **必须先复核 inheritsFrom**。NeoForge 版本号里没有权威的 MC 版本信息，全靠推；
 *    下完 installer 立刻读它 jar 内的 version.json，与用户要的原版号不一致就直接中止，
 *    否则会白跑三分钟装出一个「1.21.1 游戏装了 1.21.3 的 NeoForge」的怪目录。
 * 4. **版本 id 是 neoforge-<版本>**，不带原版号前缀（installer 自己就按这个 id 建目录）。
 *
 * installer 自身的日志原样推给界面：三分钟的过程里，卡住时最后一行是什么比假进度条有用。
 */
object NeoForgeInstaller {

    /** 跑 installer 的总超时。Forge 实测约 3 分钟，NeoForge 的 processor 更多，给到 20 分钟。 */
    private const val INSTALL_TIMEOUT_MINUTES = 20L

    /** 拉某个原版版本可用的 NeoForge 版本列表（只用于界面选版本）。 */
    suspend fun listVersions(
        gameVersion: String,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
    ): List<NeoForgeVersion> = withContext(Dispatchers.IO) {
        val text = VanillaInstaller.fetchText(NeoForgeMeta.metadataUrls(), strings, source = preferences.source)
        when (val parsed = parseNeoForgeMetadata(text, strings)) {
            is NeoForgeParse.Ok -> parsed.value.filter { it.minecraftVersion == gameVersion }
            is NeoForgeParse.Failure -> throw IOException(parsed.reason)
        }
    }

    /**
     * 装 NeoForge 到 gameRoot。
     *
     * @param vanillaVersion 用户要装的原版版本（1.21.1）。会用来挑 NeoForge 版本，也会在
     *   拿到 installer 后用 jar 内 inheritsFrom 复核；不一致直接抛错。
     * @param neoforgeVersion 具体 NeoForge 版本（21.1.265）；传空则按 vanillaVersion 自动挑。
     * @param javaPath 跑 installer 用的 java；用游戏本身要求的那个主版本最稳。
     */
    suspend fun install(
        gameRoot: FsPath,
        vanillaVersion: String,
        javaPath: String,
        neoforgeVersion: String? = null,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        onVersionDir: (FsPath) -> Unit = {},
        onProgress: (NeoForgeProgress) -> Unit = {},
    ): Outcome<NeoForgeInstallResult> = withContext(Dispatchers.IO) {
        val started = Instant.now()
        var step = NeoForgeStep.VERSIONS
        // 哪个目录被打了「正在装」标记（没打就是 null），收尾时按它撤。
        var markDir: FsPath? = null

        try {
            val chosen = if (!neoforgeVersion.isNullOrBlank()) {
                neoforgeVersion.trim()
            } else {
                onProgress(NeoForgeProgress(step, strings.installerLookupVersions("NeoForge", vanillaVersion)))
                val all = listVersions(vanillaVersion, preferences = preferences)
                if (all.isEmpty()) {
                    throw IOException(strings.neoforgeNoRelease(vanillaVersion))
                }
                pickNeoForgeForMinecraft(all, vanillaVersion)?.version
                    ?: throw IOException(strings.neoforgeCannotPick(vanillaVersion))
            }

            val versionId = NeoForgeMeta.versionId(chosen)
            val versionDir = DownloadPlanner.versionDir(gameRoot, versionId)
            val versionJsonFile = versionDir.child(versionId + ".json")
            onVersionDir(versionDir)

            // 已经装过就直接复用：installer 跑一次要好几分钟，重复装同一版本没有意义。
            val existing = a3AttemptOrNull {
                val text = (LocalFiles.readText(versionJsonFile) as? Outcome.Ok)?.value
                if (text != null) parseVersionJson(text) else null
            }
            if (existing != null && isNeoForgeProfile(existing, vanillaVersion)) {
                onProgress(NeoForgeProgress(step, strings.installerAlreadyInstalled(versionId)))
                step = NeoForgeStep.CLIENT_JAR
                val repairedJar = ensureClientJar(gameRoot, versionId, vanillaVersion, strings) { detail ->
                    onProgress(NeoForgeProgress(step, detail))
                }
                return@withContext Outcome.Ok(
                    NeoForgeInstallResult(
                        versionId = versionId,
                        jsonFile = versionJsonFile,
                        neoforgeVersion = chosen,
                        versionJson = existing,
                        installerFile = NeoForgeMeta.installersDir(gameRoot)
                            .child(NeoForgeMeta.installerFileName(chosen)),
                        logFile = NeoForgeMeta.installersDir(gameRoot).child(versionId + "-install.log"),
                        installerExitCode = 0,
                        downloadedBytes = 0L,
                        elapsedMs = Duration.between(started, Instant.now()).toMillis(),
                        clientJarFile = repairedJar,
                    ),
                )
            }

            // installer 子进程直接往这个目录写 json，写到一半扫描器就会把目录当实例列出来。
            // 从起 installer 之前挂标记，整个函数收尾时撤掉。
            markDir = versionDir
            InstallMark.mark(versionDir)

            step = NeoForgeStep.INSTALLER
            val installersDir = NeoForgeMeta.installersDir(gameRoot)
            LocalFiles.makeDirs(installersDir)
            val installer = installersDir.child(NeoForgeMeta.installerFileName(chosen))
            val installerBytes = if (isUsableJar(installer)) {
                onProgress(NeoForgeProgress(step, strings.installerReuse(installer.name)))
                0L
            } else {
                onProgress(NeoForgeProgress(step, strings.installerDownload(NeoForgeMeta.installerFileName(chosen))))
                val item = DownloadItem(
                    url = NeoForgeMeta.installerUrl(chosen),
                    target = installer.text,
                    size = -1L,
                    mirrors = emptyList(),
                )
                val report = HttpDownloader(preferences = preferences, strings = strings).download(listOf(item)) { p ->
                    onProgress(
                        NeoForgeProgress(
                            step = NeoForgeStep.INSTALLER,
                            detail = strings.installerDownloadProgress(p.completedFiles, p.totalFiles),
                            done = p.completedBytes,
                            total = p.totalBytes,
                        ),
                    )
                }
                if (!report.ok) {
                    val first = report.failures.first()
                    throw IOException(strings.installerDownloadFailed("NeoForge", first.reason))
                }
                LocalFiles.lengthOrZero(installer)
            }
            if (!isUsableJar(installer)) {
                throw IOException(strings.installerNotJar("NeoForge", installer.text))
            }

            // ★ 装之前先复核：installer jar 内的 inheritsFrom 才是权威的「这个版本针对哪个 MC」。
            // 版本号推错、或者用户手填了一个不对的版本，都在这里被拦下来——代价只是几秒下载，
            // 而不是白等几分钟再得到一个装错版本的游戏目录。
            step = NeoForgeStep.VERIFY_TARGET
            val declared = NeoForgeMeta.readInheritsFrom(installer)
            if (declared == null) {
                onProgress(NeoForgeProgress(step, strings.neoforgeNoInstallerProfile))
            } else if (declared != vanillaVersion) {
                throw IOException(strings.neoforgeTargetMismatch(chosen, declared, vanillaVersion))
            } else {
                onProgress(NeoForgeProgress(step, strings.neoforgeTargetConfirmed(chosen, declared)))
            }

            step = NeoForgeStep.PREPARE
            // installer 硬性要求目标目录里有 launcher_profiles.json，缺了不报错、退出码 0、什么都不装。
            // 已经有的不要覆盖——那是用户真实的启动器档案。
            val profiles = gameRoot.child("launcher_profiles.json")
            if (!LocalFiles.isFile(profiles)) {
                onProgress(NeoForgeProgress(step, strings.installerWriteProfiles))
                val written = LocalFiles.writeText(profiles, NeoForgeMeta.LAUNCHER_PROFILES_JSON)
                if (written is Outcome.Failed) {
                    throw IOException(written.reason.message, written.reason.cause)
                }
            }

            // ★ 预铺依赖库。installer 会按 install_profile.json 里写死的 maven.neoforged.net 地址
            // 逐个下 70 个库，而这台机器上那个域名 TLS 被重置：每个库等 5 秒超时、继续下一个，
            // 最后进度条看着在动、其实一个都没装上。--mirror 参数对 client 安装无效（只有 server /
            // fat 用它），所以只能在跑之前把库按 <gameRoot>/libraries/<path> 铺好——
            // installer 的 Downloader 见到文件存在且 sha1 相符就打印 Checksum valid 并跳过，
            // 一个网络请求都不发。详见 NeoForgeInstallProfile 的注释。
            step = NeoForgeStep.PREPARE_LIBS
            val preparedBytes = prepareLibraries(gameRoot, installer, strings, preferences) { progress ->
                onProgress(progress)
            }

            step = NeoForgeStep.RUN
            val logFile = installersDir.child(versionId + "-install.log")
            onProgress(NeoForgeProgress(step, strings.installerRunning("NeoForge", "2-5", logFile.name)))
            // 与 Forge 同理：installer 不报总进度，数行数 + 秒数给个「还在动」的证据；
            // 逐行推会刷屏，交给 InstallerRunTicker 按秒节流。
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
                        NeoForgeProgress(
                            step = NeoForgeStep.RUN,
                            detail = snap.summary(strings),
                            done = snap.lines.toLong(),
                        ),
                    )
                }
            }

            step = NeoForgeStep.VERIFY
            onProgress(NeoForgeProgress(step, strings.installerVerifying))
            if (exitCode != 0) {
                throw IOException(strings.installerExitCode("NeoForge", exitCode, logFile.text))
            }
            val versionText = (LocalFiles.readText(versionJsonFile) as? Outcome.Ok)?.value
                ?: throw IOException(strings.installerNoVersionJson(versionId, logFile.text))
            val json = parseVersionJson(versionText)
            if (!isNeoForgeProfile(json, vanillaVersion)) {
                throw IOException(
                    strings.installerWrongProfile("NeoForge", json.inheritsFrom, json.mainClass, logFile.text),
                )
            }

            // 与 Forge 同理：json 的 -DignoreList=${version_name}.jar 假定版本目录里有那个 jar，
            // 缺了 BootstrapLauncher 会把原版 jar 当自动模块加载，与 patch 过的 minecraft 撞包。
            step = NeoForgeStep.CLIENT_JAR
            val clientJar = ensureClientJar(gameRoot, versionId, vanillaVersion, strings) { detail ->
                onProgress(NeoForgeProgress(step, detail))
            }

            Outcome.Ok(
                NeoForgeInstallResult(
                    versionId = versionId,
                    jsonFile = versionJsonFile,
                    neoforgeVersion = chosen,
                    versionJson = json,
                    installerFile = installer,
                    logFile = logFile,
                    installerExitCode = exitCode,
                    downloadedBytes = installerBytes + preparedBytes,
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

    /** 扫描磁盘上已装的 NeoForge 版本，给界面做「已安装」提示。 */
    fun installedLoaders(gameRoot: FsPath, vanillaVersion: String): List<InstalledNeoForge> {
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
                if (!isNeoForgeProfile(parsed, vanillaVersion)) return@mapNotNull null
                val version = NeoForgeMeta.loaderVersionFromId(dir.name) ?: return@mapNotNull null
                InstalledNeoForge(versionId = dir.name, neoforgeVersion = version)
            }
            .sortedBy { it.neoforgeVersion }
    }

    /** 建实例：gameVersion 仍是原版号，loader 标 NEOFORGE。 */
    suspend fun register(
        instances: InstanceRepository,
        gameRoot: FsPath,
        result: NeoForgeInstallResult,
        gameVersion: String,
        javaPath: String?,
        memoryMb: Int,
        instanceName: String? = null,
    ): Instance {
        val instance = Instance(
            id = result.versionId,
            name = instanceName?.takeIf { it.isNotBlank() }
                ?: NeoForgeMeta.displayName(result.neoforgeVersion),
            gameVersion = gameVersion,
            loader = LoaderKind.NEOFORGE,
            loaderVersion = result.neoforgeVersion,
            directory = DownloadPlanner.versionDir(gameRoot, result.versionId).text,
            javaPath = javaPath,
            memoryMb = Instance.clampMemoryMb(memoryMb),
            registered = true,
        )
        instances.save(instance)
        return instance
    }

    /**
     * 把 installer 要用的依赖库提前铺到 <gameRoot>/libraries/。
     *
     * 为什么必须做、installer 见到文件为什么就跳过，见 [NeoForgeInstallProfile] 的类注释。
     * 返回这次真正下载的字节数（原本就在位的库不计）。
     *
     * 读不出库清单时**不阻断安装**：退回让 installer 自己去下。虽然那样大概率超时，
     * 但日志里至少能看出卡在哪个库，比在这里抛一个「清单读不出来」的死错更有用。
     */
    private suspend fun prepareLibraries(
        gameRoot: FsPath,
        installer: FsPath,
        strings: UiStrings,
        preferences: DownloadPreferences,
        onProgress: (NeoForgeProgress) -> Unit,
    ): Long {
        val libraries = NeoForgeInstallProfile.libraries(installer)
        if (libraries.isEmpty()) {
            onProgress(
                NeoForgeProgress(NeoForgeStep.PREPARE_LIBS, strings.neoforgeNoLibraryList),
            )
            return 0L
        }

        val items = libraries.mapNotNull { library ->
            val target = NeoForgeInstallProfile.targetFile(gameRoot, library)
            if (isLibraryPresent(target, library)) {
                null
            } else {
                DownloadItem(
                    url = NeoForgeInstallProfile.downloadUrl(library.url),
                    target = target.text,
                    sha1 = library.sha1,
                    size = library.size,
                    mirrors = NeoForgeInstallProfile.mirrorUrls(library),
                )
            }
        }
        val skipped = libraries.size - items.size

        if (items.isEmpty()) {
            onProgress(NeoForgeProgress(NeoForgeStep.PREPARE_LIBS, strings.neoforgeLibrariesPresent(libraries.size)))
            return 0L
        }

        onProgress(
            NeoForgeProgress(
                step = NeoForgeStep.PREPARE_LIBS,
                detail = strings.neoforgePreparingLibraries(items.size, skipped),
                done = 0L,
                total = items.sumOf { if (it.size > 0) it.size else 0L },
            ),
        )

        val report = HttpDownloader(preferences = preferences, strings = strings).download(items) { progress ->
            onProgress(
                NeoForgeProgress(
                    step = NeoForgeStep.PREPARE_LIBS,
                    detail = strings.neoforgePreparingLibrariesProgress(progress.completedFiles, progress.totalFiles),
                    done = progress.completedBytes,
                    total = progress.totalBytes,
                ),
            )
        }
        if (!report.ok) {
            // installer 对缺库是「跳过继续」，最后装出来的东西看着成功、一启动就崩，
            // 所以这里必须硬失败，并且说清是哪几个库。
            throw IOException(
                strings.neoforgeLibrariesFailed(
                    report.failures.size,
                    DownloadFailureText.describe(
                            report.failures,
                            DownloadFailureText.INSTALL_MAX_LISTED,
                            strings,
                        ),
                ),
            )
        }
        return items.sumOf { LocalFiles.lengthOrZero(fsPathOf(it.target)) }
    }

    /** 库是否已经在位：有 sha1 就比 sha1，没有就比大小；对不上都当不在位（会被重下覆盖）。 */
    private fun isLibraryPresent(target: FsPath, library: InstallerLibrary): Boolean {
        val bytes = LocalFiles.lengthOrZero(target)
        if (!LocalFiles.isFile(target) || bytes <= 0L) return false
        val sha1 = library.sha1 ?: return library.size < 0 || bytes == library.size
        return sha1Of(target).equals(sha1, ignoreCase = true)
    }

    private fun sha1Of(file: FsPath): String =
        (LocalFiles.digest(file) as? Outcome.Ok)?.value.orEmpty()

    /**
     * 补齐 <versionId>.jar：把父版本的 client jar 复制过来。
     * 理由与 Forge 完全一样（见 ForgeInstaller.ensureClientJar），这里不重复解释。
     * 不用符号链接/硬链接：游戏目录可能被打包或同步盘搬运，链过去会断。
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
            throw IOException(strings.clientJarMissingVanilla("NeoForge", vanillaVersion, source.text))
        }
        onDetail(strings.clientJarCopy(source.name, target.name))
        when (val copied = LocalFiles.copy(source, target)) {
            is Outcome.Ok -> Unit
            is Outcome.Failed -> throw IOException(copied.reason.message, copied.reason.cause)
            is Outcome.Cancelled -> throw CancellationException(strings.clientJarCopyCanceled)
        }
        return target
    }

    /** 判断一个版本 json 是不是「叠在原版上的 NeoForge」。 */
    private fun isNeoForgeProfile(json: VersionJson, vanillaVersion: String): Boolean {
        if (json.inheritsFrom != vanillaVersion) return false
        val main = json.mainClass
        return main == NeoForgeMeta.MAIN_CLASS || main.contains("bootstraplauncher")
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
     * 输出按 UTF-8 读：installer 自身是英文，但它会把模组名、语言文件里的中文一起打出来。
     * 不传 -Dstdout.encoding 的时候，JDK 25 在中文 Windows 上会按 GBK 输出，中文全变问号。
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
 * 安装步骤；失败时 [NeoForgeStep.label] 直接进 [FailureReason.stage]，[NeoForgeStep.hint] 进 hint。
 */
enum class NeoForgeStep {
    VERSIONS,
    INSTALLER,
    VERIFY_TARGET,
    PREPARE,
    PREPARE_LIBS,
    RUN,
    VERIFY,
    CLIENT_JAR,
    ;

    /** 界面上的步骤名；枚举值要进日志与 [FailureReason.stage]，不跟语言走。 */
    fun labelOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
        VERSIONS -> strings[UiText.STEP_NEOFORGE_VERSIONS]
        INSTALLER -> strings[UiText.STEP_NEOFORGE_INSTALLER]
        VERIFY_TARGET -> strings[UiText.STEP_NEOFORGE_VERIFY_TARGET]
        PREPARE -> strings[UiText.STEP_NEOFORGE_PREPARE]
        PREPARE_LIBS -> strings[UiText.STEP_NEOFORGE_PREPARE_LIBS]
        RUN -> strings[UiText.STEP_NEOFORGE_RUN]
        VERIFY -> strings[UiText.STEP_NEOFORGE_VERIFY]
        CLIENT_JAR -> strings[UiText.STEP_NEOFORGE_CLIENT_JAR]
    }

    /** 这一步失败时的「下一步该怎么办」；调用方拿不到语言环境就退回简中。 */
    fun hintOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
        VERSIONS -> strings[UiText.STEP_NEOFORGE_VERSIONS_HINT]
        INSTALLER -> strings[UiText.STEP_NEOFORGE_INSTALLER_HINT]
        VERIFY_TARGET -> strings[UiText.STEP_NEOFORGE_VERIFY_TARGET_HINT]
        PREPARE -> strings[UiText.STEP_NEOFORGE_PREPARE_HINT]
        PREPARE_LIBS -> strings[UiText.STEP_NEOFORGE_PREPARE_LIBS_HINT]
        RUN -> strings[UiText.STEP_NEOFORGE_RUN_HINT]
        VERIFY -> strings[UiText.STEP_NEOFORGE_VERIFY_HINT]
        CLIENT_JAR -> strings[UiText.STEP_NEOFORGE_CLIENT_JAR_HINT]
    }

    companion object {
        /** 按 [name] 反查；[FailureReason.stage] 存的就是它。 */
        fun fromName(name: String): NeoForgeStep? = entries.firstOrNull { it.name == name }
    }
}
data class NeoForgeProgress(
    val step: NeoForgeStep,
    val detail: String = "",
    val done: Long = 0L,
    val total: Long = 0L,
) {
    val fraction: Float
        get() = if (total > 0) (done.toDouble() / total).toFloat().coerceIn(0f, 1f) else 0f
}

data class NeoForgeInstallResult(
    val versionId: String,
    val jsonFile: FsPath,
    val neoforgeVersion: String,
    val versionJson: VersionJson,
    val installerFile: FsPath,
    val logFile: FsPath,
    val installerExitCode: Int,
    val downloadedBytes: Long,
    val elapsedMs: Long,
    /** 版本目录里的 <versionId>.jar（原版 client jar 的副本），缺了它启动会崩。 */
    val clientJarFile: FsPath? = null,
)

data class InstalledNeoForge(val versionId: String, val neoforgeVersion: String)
