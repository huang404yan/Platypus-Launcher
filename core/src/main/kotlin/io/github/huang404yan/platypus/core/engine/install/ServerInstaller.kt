package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.download.DownloadProgress
import io.github.huang404yan.platypus.core.engine.download.DownloadReport
import io.github.huang404yan.platypus.core.engine.download.HttpDownloader
import io.github.huang404yan.platypus.core.engine.loader.ForgeMeta
import io.github.huang404yan.platypus.core.engine.loader.NeoForgeMeta
import io.github.huang404yan.platypus.core.engine.loader.pickNeoForgeForMinecraft
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFile
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.engine.runtime.GameJavaRules
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import io.github.huang404yan.platypus.core.engine.version.parseVersionJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

/**
 * 下载服务端并把它变成「双击就能开」的样子。
 *
 * 支持五种：[ServerKind.VANILLA] 用 Mojang 版本 json 里的 downloads.server；[ServerKind.PAPER]
 * 拉 fill.papermc.io 的构建；[ServerKind.FABRIC] 用 meta.fabricmc.net 现成的 server jar；
 * [ServerKind.FORGE] 与 [ServerKind.NEOFORGE] 跑各自的 installer（--installServer）。
 *
 * 为什么还要自己写 eula.txt：Mojang 的服务端第一次启动时**不会**自动生成同意书，
 * 而是直接退出并打印「You need to agree to the EULA」。用户拿到一个 jar 打开就闪退，
 * 十有八九卡在这一步 —— 这正是「藏得深、无提示」那一类问题。
 */
object ServerInstaller {

    /** eula.txt 的默认内容。Mojang 自己写的注释保持原样，别改成中文——那份文件是给他们看的。 */
    const val EULA_HEADER: String =
        "#By changing the setting below to TRUE you are indicating your agreement to our EULA (https://aka.ms/MinecraftEULA)."

    /** 原版 / Paper / Fabric 的 jar 落地时的文件名。不用版本号命名：开服脚本里写死一个名字最省事。 */
    const val JAR_NAME: String = "server.jar"

    /** 开服时给 JVM 的默认内存。服务端比客户端吃内存，2 GB 是 1.20 时代的常识下限。 */
    const val DEFAULT_MEMORY_MB: Int = 2048

    /** 跑 Forge / NeoForge installer 的超时。实测服务端安装比客户端慢，给到 20 分钟。 */
    private const val INSTALLER_TIMEOUT_MINUTES: Long = 20L

    /**
     * 一次服务端安装。
     *
     * [startScript] 是双击就能开的脚本：原版 / Paper / Fabric 由我们生成 start.bat（start.sh），
     * Forge / NeoForge 则指向 installer 自己生成的 run.bat / run.sh —— 那两个脚本里带着一长串
     * 模块参数，我们自己拼一份只会拼错。
     *
     * [alreadyPresent] 为真表示这个目录里本来就有能用的服务端，这次没重新下载 ——
     * 重复点一次不该把人家跑着的服覆盖掉。
     */
    data class ServerInstallResult(
        val versionId: String,
        val dir: FsPath,
        /** 单一 jar；Forge / NeoForge 没有这个（靠 run 脚本 + libraries），为 null。 */
        val jar: FsPath?,
        val eulaFile: FsPath,
        val startScript: FsPath,
        val downloadedBytes: Long,
        val javaMajorVersion: Int,
        val alreadyPresent: Boolean = false,
        val kind: ServerKind = ServerKind.VANILLA,
        /** 实际装上的加载器版本；Paper 是构建号。 */
        val loaderVersion: String? = null,
        /** 额外说明（例如「Forge 自带 run.bat，改内存就改里面的 -Xmx」）。 */
        val note: String = "",
    ) {
        /** 给人看的一句话，界面直接拿去显示。 */
        val summary: String
            get() = when {
                note.isNotBlank() -> note
                alreadyPresent -> "这个目录里已经有能用的 " + kind.label + " 服务端了，没重复下载。"
                kind == ServerKind.VANILLA -> "服务端已就绪：" + JAR_NAME + "（" + versionId + "）。"
                else -> kind.label + " 服务端已就绪（" + versionId + "）。"
            }
    }

    /**
     * 装一个服务端到 [targetDir]。
     *
     * 成功返回 [Outcome.Ok]，失败返回 [Outcome.Failed]（[FailureReason.stage] 就是界面上的
     * 步骤名：准备目录 / 解析版本 / 下载服务端 / 下载安装器 / 运行安装器）。取消仍然原样抛
     * [CancellationException] —— 取消是用户的选择，包成结果等于替上层宣布「这件事结束了」。
     *
     * 内部的失败仍然靠异常中转（[ServerInstallFailure]），但**异常边界只在这一处**：
     * 下面的私有分支照旧抛，出了这一段全部折成 [Outcome.Failed]。这样每处失败点在写的时候
     * 就把「卡在哪一步、下一步怎么办」一起定下来，不必让每个分支各自拼一遍 Outcome。
     *
     * @param versionId 游戏版本号（1.20.1）。
     * @param loader 装哪种加载器；默认原版。
     * @param javaPath 跑 Forge / NeoForge 安装器用的 java；其它加载器不需要。
     */
    suspend fun install(
        targetDir: FsPath,
        versionId: String,
        loader: ServerLoader = ServerLoader.Vanilla,
        manifest: VersionManifest? = null,
        memoryMb: Int = DEFAULT_MEMORY_MB,
        javaPath: String? = null,
        onProgress: (ServerInstallProgress) -> Unit = {},
    ): Outcome<ServerInstallResult> = withContext(Dispatchers.IO) {
        onProgress(ServerInstallProgress("准备目录", "准备 " + targetDir.text))
        val requested = versionId.trim()
        if (requested.isEmpty()) {
            return@withContext Outcome.Failed(
                FailureReason(
                    stage = "准备目录",
                    message = "版本号不能为空",
                    hint = "在「游戏版本」里填一个版本号，例如 1.20.1。",
                ),
            )
        }
        if (LocalFiles.makeDirs(targetDir) !is Outcome.Ok) {
            return@withContext Outcome.Failed(
                FailureReason(
                    stage = "准备目录",
                    message = "建不了目录：" + targetDir.text,
                    hint = "看这个目录的上级在不在、有没有写权限；磁盘满了也会这样。",
                ),
            )
        }
        // 兜底 catch 的 stage 跟着进度走：私有分支每报一次进度就记下当前步骤，
        // 于是网络 / 上游数据这类没被分支自己标步骤的意外异常，落到的是「当时正在做的那一步」，
        // 而不是笼统的「安装失败」。分支里主动抛的 [ServerInstallFailure] 仍以它自己的 stage 为准。
        var stage = "解析版本"
        val reportProgress: (ServerInstallProgress) -> Unit = { progress ->
            stage = progress.step
            onProgress(progress)
        }
        try {
            Outcome.Ok(
                when (loader.kind) {
                    ServerKind.VANILLA -> installVanilla(targetDir, requested, manifest, memoryMb, reportProgress)
                    ServerKind.PAPER -> installPaper(targetDir, requested, loader.loaderVersion, memoryMb, reportProgress)
                    ServerKind.FABRIC -> installFabric(targetDir, requested, loader.loaderVersion, memoryMb, reportProgress)
                    ServerKind.FORGE, ServerKind.NEOFORGE ->
                        installWithInstaller(targetDir, requested, loader, memoryMb, javaPath, reportProgress)
                },
            )
        } catch (e: CancellationException) {
            // 用户点了取消：这不是安装失败，原样抛给协程层级回收。
            throw e
        } catch (e: ServerInstallFailure) {
            Outcome.Failed(e.reason)
        } catch (e: Exception) {
            Outcome.Failed(
                FailureReason(
                    stage = stage,
                    message = e.message?.takeIf { it.isNotBlank() } ?: (e::class.simpleName ?: "未知错误"),
                    cause = e,
                    hint = "检查网络后重试；已经下好的文件会跳过。",
                ),
            )
        }
    }

    /**
     * [install] 内部的中转异常。
     *
     * 只在这一个 object 里用，不对外：私有分支写 `throw stepFailed(...)` 比每层都手拼
     * `Outcome.Failed` 短得多，而 stage / hint 与失败点在同一行，不会漏。
     */
    private class ServerInstallFailure(val reason: FailureReason) : Exception(reason.message, reason.cause)

    /** 把「卡在哪一步 + 为什么 + 下一步」折成一次失败并抛出。只在 [install] 内部用。 */
    private fun stepFailed(
        stage: String,
        message: String,
        cause: Throwable? = null,
        hint: String? = null,
    ): Nothing = throw ServerInstallFailure(FailureReason(stage = stage, message = message, cause = cause, hint = hint))

    // ---- 原版 ----

    /** 原版：Mojang 版本 json 的 downloads.server。 */
    private suspend fun installVanilla(
        targetDir: FsPath,
        requested: String,
        manifest: VersionManifest?,
        memoryMb: Int,
        onProgress: (ServerInstallProgress) -> Unit,
    ): ServerInstallResult {
        onProgress(ServerInstallProgress("解析版本", "查询 " + requested + " 的版本元数据"))
        val text = VanillaInstaller.loadVersionJson(requested, manifest)
        val version = parseVersionJson(text)
        val resolvedId = version.id.ifBlank { requested }
        val server = version.downloads?.server
            ?: stepFailed(
                stage = "解析版本",
                message = "Mojang 没有给 " + resolvedId + " 提供服务端 jar。1.2.5 之前的服务端要单独下载，" +
                    "这一版只做能从版本 json 里直接拿到的版本。",
                hint = "换一个能直接拿到服务端 jar 的游戏版本（1.2.5 之后都行）。",
            )
        if (server.url.isBlank()) {
            stepFailed(
                stage = "解析版本",
                message = resolvedId + " 的服务端地址是空的，Mojang 那边数据有问题。",
                hint = "换个时间再试；一直这样就是上游清单坏了，先换一个游戏版本。",
            )
        }

        val jar = targetDir.child(JAR_NAME)
        val usable = LocalFiles.isFile(jar) && LocalFiles.sizeOrZero(jar) > 0L && matches(jar, server.sha1, server.size)
        var downloaded = 0L
        if (usable) {
            onProgress(ServerInstallProgress("检查文件", "本机已有可用的 " + JAR_NAME + "，跳过下载"))
        } else {
            downloaded = download(
                url = server.url,
                target = jar,
                sha1 = server.sha1,
                size = server.size,
                mirrors = VanillaInstaller.mirrorsFor(server.url),
                step = "下载服务端",
                detail = "下载 " + JAR_NAME,
                onProgress = onProgress,
            )
        }
        return finish(
            targetDir = targetDir,
            versionId = resolvedId,
            jar = jar,
            kind = ServerKind.VANILLA,
            loaderVersion = null,
            downloadedBytes = downloaded,
            javaMajorVersion = version.javaVersion?.majorVersion?.takeIf { it > 0 }
                ?: GameJavaRules.requiredMajor(resolvedId),
            alreadyPresent = usable,
            startScriptName = null,
            memoryMb = memoryMb,
            onProgress = onProgress,
        )
    }

    // ---- Paper ----

    /** Paper：fill.papermc.io 的构建列表，挑最新（或用户指定的构建号）。 */
    private suspend fun installPaper(
        targetDir: FsPath,
        gameVersion: String,
        buildText: String?,
        memoryMb: Int,
        onProgress: (ServerInstallProgress) -> Unit,
    ): ServerInstallResult {
        onProgress(ServerInstallProgress("解析版本", "查询 Paper " + gameVersion + " 的构建列表"))
        val text = VanillaInstaller.fetchText(listOf(PaperMeta.buildsUrl(gameVersion)))
        val builds = PaperMeta.parseBuilds(text)
        if (builds.isEmpty()) {
            stepFailed(
                stage = "解析版本",
                // 不写死域名：空壳包里这个上游会被换成用户自己填的镜像根，点名一个站会把人带偏。
                message = "Paper 没有 " + gameVersion + " 的构建：构建站返回了空列表。",
                hint = "换个游戏版本，或者先用原版服务端。",
            )
        }
        val wanted = buildText?.trim()?.toIntOrNull()
        val build = if (wanted != null) {
            builds.firstOrNull { it.id == wanted }
                ?: stepFailed(
                    stage = "解析版本",
                    message = "Paper " + gameVersion + " 没有构建 " + wanted + "，最新是 " + PaperMeta.latest(builds)?.id + "。",
                    hint = "构建号留空就会用最新的；想指定版本就照着构建站上的号填。",
                )
        } else {
            PaperMeta.latest(builds) ?: builds.first()
        }

        val jar = targetDir.child(JAR_NAME)
        val usable = LocalFiles.isFile(jar) && matchesSha256(jar, build.sha256)
        var downloaded = 0L
        if (usable) {
            onProgress(ServerInstallProgress("检查文件", "本机已有可用的 " + JAR_NAME + "，跳过下载"))
        } else {
            // Paper 只发 sha256，HttpDownloader 只认 sha1；这里按 size 下，下完自己算 sha256。
            downloaded = download(
                url = build.url,
                target = jar,
                sha1 = null,
                size = build.size,
                mirrors = emptyList(),
                step = "下载服务端",
                detail = "下载 " + build.fileName,
                onProgress = onProgress,
            )
            if (build.sha256.isNotBlank() && !matchesSha256(jar, build.sha256)) {
                LocalFiles.delete(jar)
                stepFailed(
                    stage = "下载服务端",
                    message = "Paper 服务端 sha256 对不上，坏文件已经删掉了：" + build.url,
                    hint = "再点一次会重新下载；一直对不上就换一个构建，或者换下载源。",
                )
            }
        }
        return finish(
            targetDir = targetDir,
            versionId = gameVersion,
            jar = jar,
            kind = ServerKind.PAPER,
            loaderVersion = build.id.toString(),
            downloadedBytes = downloaded,
            javaMajorVersion = GameJavaRules.requiredMajor(gameVersion),
            alreadyPresent = usable,
            startScriptName = null,
            memoryMb = memoryMb,
            note = "Paper " + build.label + " 已就绪（" + gameVersion + "）。",
            onProgress = onProgress,
        )
    }

    // ---- Fabric ----

    /** Fabric：meta 现成的 server jar，不用跑安装器。 */
    private suspend fun installFabric(
        targetDir: FsPath,
        gameVersion: String,
        loaderText: String?,
        memoryMb: Int,
        onProgress: (ServerInstallProgress) -> Unit,
    ): ServerInstallResult {
        onProgress(ServerInstallProgress("解析版本", "查询 Fabric " + gameVersion + " 的 loader 列表"))
        val loaderVersion = if (!loaderText.isNullOrBlank()) {
            loaderText.trim()
        } else {
            val loaders = FabricInstaller.listLoaders(gameVersion)
            val latest = loaders.firstOrNull { it.stable } ?: loaders.first()
            latest.version
        }
        onProgress(ServerInstallProgress("解析版本", "查询 Fabric installer 版本"))
        val installerText = VanillaInstaller.fetchText(listOf(FabricServer.installerListUrl()))
        val installerVersion = FabricServer.parseInstallerVersion(installerText)
            ?: stepFailed(
                stage = "解析版本",
                message = "Fabric 的 installer 版本列表形状变了，解析不出来。",
                hint = "上游接口改了形状，换个时间再试；一直这样先装原版或 Paper 服务端。",
            )

        val url = FabricServer.serverJarUrl(gameVersion, loaderVersion, installerVersion)
        val jar = targetDir.child(JAR_NAME)
        // Fabric 的 server jar 没有公布校验值：只按「存在且非空」判可用，并在界面上说明。
        val usable = LocalFiles.isFile(jar) && LocalFiles.sizeOrZero(jar) > 0L
        var downloaded = 0L
        if (usable) {
            onProgress(ServerInstallProgress("检查文件", "本机已有可用的 " + JAR_NAME + "，跳过下载"))
        } else {
            downloaded = download(
                url = url,
                target = jar,
                sha1 = null,
                size = -1L,
                mirrors = emptyList(),
                step = "下载服务端",
                detail = "下载 Fabric " + loaderVersion + " 服务端",
                onProgress = onProgress,
            )
        }
        return finish(
            targetDir = targetDir,
            versionId = gameVersion,
            jar = jar,
            kind = ServerKind.FABRIC,
            loaderVersion = loaderVersion,
            downloadedBytes = downloaded,
            javaMajorVersion = GameJavaRules.requiredMajor(gameVersion),
            alreadyPresent = usable,
            startScriptName = null,
            memoryMb = memoryMb,
            note = "Fabric " + loaderVersion + " 服务端已就绪（" + gameVersion + "）。",
            onProgress = onProgress,
        )
    }

    // ---- Forge / NeoForge ----

    /** Forge / NeoForge：下载 installer，跑 --installServer，交回它自己生成的 run 脚本。 */
    private suspend fun installWithInstaller(
        targetDir: FsPath,
        gameVersion: String,
        loader: ServerLoader,
        memoryMb: Int,
        javaPath: String?,
        onProgress: (ServerInstallProgress) -> Unit,
    ): ServerInstallResult {
        val java = javaPath?.trim().orEmpty()
        if (java.isBlank()) {
            stepFailed(
                stage = "运行安装器",
                message = "装 " + loader.kind.label + " 服务端要用 Java 跑安装器，还没选 Java。",
                hint = "先选一个 Java，或者点「自动补 Java」。",
            )
        }
        val isForge = loader.kind == ServerKind.FORGE

        onProgress(ServerInstallProgress("解析版本", "查询 " + loader.kind.label + " 版本列表"))
        val chosen = if (!loader.loaderVersion.isNullOrBlank()) {
            loader.loaderVersion.trim()
        } else if (isForge) {
            val versions = ForgeInstaller.listVersions(gameVersion)
            (versions.firstOrNull { it.recommended } ?: versions.first()).version
        } else {
            val versions = NeoForgeInstaller.listVersions(gameVersion)
            (pickNeoForgeForMinecraft(versions, gameVersion) ?: versions.first()).version
        }

        val installerName = if (isForge) {
            ForgeMeta.installerFileName(gameVersion, chosen)
        } else {
            NeoForgeMeta.installerFileName(chosen)
        }
        val installerUrl = if (isForge) {
            ForgeMeta.installerUrl(gameVersion, chosen)
        } else {
            NeoForgeMeta.installerUrl(chosen)
        }

        // installer 放在目标目录旁边的一个子目录里：装完留着，重装同一版本不用再下 8 MB。
        val cacheDir = targetDir.child(".platypus-installer")
        LocalFiles.makeDirs(cacheDir)
        val installer = cacheDir.child(installerName)
        val installerBytes = if (LocalFiles.isFile(installer) && LocalFiles.sizeOrZero(installer) > 0L) {
            0L
        } else {
            download(
                url = installerUrl,
                target = installer,
                sha1 = null,
                size = -1L,
                mirrors = emptyList(),
                step = "下载安装器",
                detail = "下载 " + installerName,
                onProgress = onProgress,
            )
        }

        val logFile = cacheDir.child(loader.kind.label.lowercase() + "-install.log")
        onProgress(
            ServerInstallProgress(
                "运行安装器",
                "跑 " + loader.kind.label + " installer（要几分钟，日志：" + logFile.name + "）",
            ),
        )
        // 服务端 installer 一样是一分钟几百行地刷日志，逐行推给界面同样是刷屏。
        // 与客户端那两个 installer 共用同一个节流器：行数照数，界面每秒收一条。
        val ticker = InstallerRunTicker()
        val exitCode = InstallerProcess.run(
            command = listOf(
                java,
                "-Dfile.encoding=UTF-8",
                "-Dstdout.encoding=UTF-8",
                "-jar",
                installer.text,
                "--installServer",
                targetDir.text,
            ),
            workingDir = targetDir,
            logFile = logFile,
            timeoutMillis = TimeUnit.MINUTES.toMillis(INSTALLER_TIMEOUT_MINUTES),
            onLine = { line ->
                ticker.onLine(line)?.let { snap ->
                    onProgress(ServerInstallProgress("运行安装器", "安装器：" + snap.summary))
                }
            },
        )
        if (exitCode != 0) {
            stepFailed(
                stage = "运行安装器",
                message = loader.kind.label + " 服务端安装器退出码 " + exitCode + "，日志在 " + logFile.text,
                hint = "打开那份日志看第一个报错；多半是 Java 版本不对，或者装到一半网断了。",
            )
        }

        // 1.17 起 installer 会生成 run.bat / run.sh；更老的版本只有 forge-<mc>-<ver>.jar。
        val isWindows = isWindows()
        val officialScript = targetDir.child(if (isWindows) "run.bat" else "run.sh")
        val serverJar = findInstalledServerJar(targetDir, gameVersion, chosen, isForge)
        if (!LocalFiles.isFile(officialScript) && serverJar == null) {
            stepFailed(
                stage = "运行安装器",
                message = "安装器跑完了，但既没有 run 脚本也没有服务端 jar，日志在 " + logFile.text,
                hint = "看日志确认安装器真装完了；也可以换个加载器版本再来一次。",
            )
        }

        val scriptName = if (LocalFiles.isFile(officialScript)) {
            officialScript.name
        } else {
            if (isWindows) "start.bat" else "start.sh"
        }
        val note = if (LocalFiles.isFile(officialScript)) {
            loader.kind.label + " " + chosen + " 服务端已就绪（" + gameVersion + "）；开服脚本是安装器生成的 " +
                officialScript.name + "."
        } else {
            ""
        }
        return finish(
            targetDir = targetDir,
            versionId = gameVersion,
            jar = serverJar,
            kind = loader.kind,
            loaderVersion = chosen,
            downloadedBytes = installerBytes,
            javaMajorVersion = GameJavaRules.requiredMajor(gameVersion),
            alreadyPresent = false,
            startScriptName = if (LocalFiles.isFile(officialScript)) scriptName else null,
            jarNameForScript = serverJar?.name,
            memoryMb = memoryMb,
            note = note,
            onProgress = onProgress,
        )
    }

    /**
     * 找 installer 装出来的服务端 jar：新版本在 libraries/ 下，老版本在目录根上。
     *
     * 两条路都要走：1.17 起 installer 会生成 run.bat/run.sh，jar 被塞进 libraries/，
     * 根目录反而干净；1.16 及更早没有 run 脚本，靠的就是根目录那个 forge-<mc>-<ver>.jar。
     * 以前这里只查根目录 —— 注释写着「新版本在 libraries/ 下」，代码却没去那儿找，
     * 那句注释等于一句没兑现的承诺。
     */
    internal fun findInstalledServerJar(
        targetDir: FsPath,
        gameVersion: String,
        loaderVersion: String,
        isForge: Boolean,
    ): FsPath? {
        val marker = if (isForge) {
            "forge-" + gameVersion + "-" + loaderVersion
        } else {
            "neoforge-" + loaderVersion
        }
        fun matches(file: FsPath): Boolean =
            LocalFiles.isFile(file) && file.name.startsWith(marker) && file.name.endsWith(".jar") &&
                !file.name.contains("installer")

        LocalFiles.childrenOrEmpty(targetDir).firstOrNull(::matches)?.let { return it }

        // 有 run 脚本时它才是正路，这里找不到 jar 不算失败 —— 调用方会看脚本。
        val libraries = targetDir.child("libraries")
        if (!LocalFiles.isDirectory(libraries)) return null
        return runCatching {
            libraries.toFile().walkTopDown().firstOrNull { matches(it.toFsPath()) }?.toFsPath()
        }.getOrNull()
    }

    // ---- 收尾：eula + 开服脚本 ----

    /**
     * 写 eula.txt 与开服脚本，返回结果。
     *
     * [startScriptName] 非空表示那个脚本已经存在（Forge 的 run.bat），只用不写。
     * [jarNameForScript] 是我们自己生成脚本时要写的 jar 文件名。
     */
    private fun finish(
        targetDir: FsPath,
        versionId: String,
        jar: FsPath?,
        kind: ServerKind,
        loaderVersion: String?,
        downloadedBytes: Long,
        javaMajorVersion: Int,
        alreadyPresent: Boolean,
        startScriptName: String?,
        memoryMb: Int,
        onProgress: (ServerInstallProgress) -> Unit,
        note: String = "",
        jarNameForScript: String? = null,
    ): ServerInstallResult {
        onProgress(ServerInstallProgress("写 eula.txt", "同意 Minecraft 最终用户许可协议", 1, 1))
        val eula = targetDir.child("eula.txt")
        // 已经写过 eula=true 就不动它：用户可能在里面加了自己的备注
        val agreed = LocalFiles.isFile(eula) && runCatching {
            eulaAgreed((LocalFiles.readText(eula) as? Outcome.Ok)?.value.orEmpty())
        }.getOrDefault(false)
        if (!agreed) {
            LocalFiles.writeText(eula, eulaText())
        }

        onProgress(ServerInstallProgress("写开服脚本", "生成双击就能开的脚本"))
        val windows = isWindows()
        val scriptName = startScriptName ?: if (windows) "start.bat" else "start.sh"
        val script = targetDir.child(scriptName)
        // 已经存在就不覆盖：用户多半在里面加过自己的 -Xmx。Forge 的 run.bat 更不能碰。
        if (startScriptName == null && !LocalFiles.isFile(script)) {
            val jarName = jarNameForScript ?: jar?.name ?: JAR_NAME
            LocalFiles.writeText(script, startScriptText(windows, memoryMb, jarName))
            if (!windows) {
                runCatching { script.toFile().setExecutable(true) }
            }
        }

        onProgress(ServerInstallProgress("完成", "服务端已就绪", 1, 1))
        return ServerInstallResult(
            versionId = versionId,
            dir = targetDir,
            jar = jar,
            eulaFile = eula,
            startScript = script,
            downloadedBytes = downloadedBytes,
            javaMajorVersion = javaMajorVersion,
            alreadyPresent = alreadyPresent,
            kind = kind,
            loaderVersion = loaderVersion,
            note = note,
        )
    }

    // ---- 下载 ----

    /** 下单个文件并报进度；返回真正落盘的字节数。失败抛 [ServerInstallFailure]，由 [install] 折成结果。 */
    private suspend fun download(
        url: String,
        target: FsPath,
        sha1: String?,
        size: Long,
        mirrors: List<String>,
        step: String,
        detail: String,
        onProgress: (ServerInstallProgress) -> Unit,
    ): Long {
        onProgress(ServerInstallProgress(step, detail, size))
        val item = DownloadItem(
            url = url,
            target = target.text,
            sha1 = sha1,
            size = size,
            mirrors = mirrors,
        )
        val report: DownloadReport = HttpDownloader().download(listOf(item)) { p: DownloadProgress ->
            onProgress(
                ServerInstallProgress(
                    step,
                    detail,
                    total = if (p.totalBytes > 0) p.totalBytes else size,
                    done = p.completedBytes,
                ),
            )
        }
        if (!report.ok) {
            stepFailed(
                stage = step,
                message = step + "失败：" + (report.failures.firstOrNull()?.reason ?: "未知原因"),
                hint = "检查网络或换一个下载源重试；已经下好的文件会跳过。",
            )
        }
        return LocalFiles.sizeOrZero(target)
    }

    /** eula.txt 的内容。末尾一个换行，跟 Mojang 自己写出来的那份一致。 */
    fun eulaText(): String = EULA_HEADER + "\n" + "eula=true" + "\n"

    /**
     * 这份 eula.txt 是不是已经同意了。
     *
     * 认 eula=true / eula = true / EULA=TRUE 这几种写法（服务端自己就是这么宽容的），
     * 因为用户可能手改过，也可能被别的启动器写过。注释行不算。
     */
    fun eulaAgreed(text: String): Boolean = text.lineSequence().any { line ->
        val trimmed = line.trim()
        if (trimmed.startsWith("#")) return@any false
        val eq = trimmed.indexOf('=')
        if (eq <= 0) return@any false
        trimmed.substring(0, eq).trim().equals("eula", ignoreCase = true) &&
            trimmed.substring(eq + 1).trim().equals("true", ignoreCase = true)
    }

    /**
     * 开服脚本。
     *
     * 三个细节：
     * 1. Windows 用 cd /d %~dp0，sh 用 cd 到脚本所在目录 —— 服务端会把存档写在工作目录，
     *    双击时工作目录不一定对，错了就找不回来。
     * 2. .bat 的行尾必须是 CRLF，所以这里显式拼 \r\n。
     * 3. nogui 不是可选项：双击 bat 开服时让控制台留在窗口里，别再弹一个图形界面。
     *
     * [jarName] 默认 server.jar；Forge 老版本生成的 jar 名字不一样，由调用方传进来。
     */
    fun startScriptText(isWindows: Boolean, memoryMb: Int, jarName: String = JAR_NAME): String {
        val memory = memoryMb.coerceIn(512, 32768)
        val minMemory = (memory / 2).coerceAtLeast(512)
        val command = "java -Xms" + minMemory + "M -Xmx" + memory + "M -jar " + jarName + " nogui"
        return if (isWindows) {
            listOf(
                "@echo off",
                "chcp 65001 >nul",
                "cd /d %~dp0",
                "title Minecraft Server",
                command,
                "echo.",
                "echo Minecraft 服务端已停止，按任意键关闭窗口。",
                "pause >nul",
            ).joinToString("\r\n") + "\r\n"
        } else {
            listOf(
                "#!/bin/sh",
                "# 由鸭嘴兽启动器生成：改内存就改下面这一行的 -Xmx。",
                "cd \"$(dirname \"$0\")\"",
                "exec " + command,
            ).joinToString("\n") + "\n"
        }
    }

    private fun isWindows(): Boolean =
        System.getProperty("os.name").orEmpty().lowercase().contains("windows")

    /** 老 jar 的 sha1/size 跟 JSON 里记的对不上就当它不能用，重新下。 */
    private fun matches(file: FsPath, sha1: String?, size: Long): Boolean {
        if (size > 0 && LocalFiles.sizeOrZero(file) != size) return false
        if (sha1.isNullOrBlank()) return false
        return runCatching { sha1Of(file).equals(sha1, ignoreCase = true) }.getOrDefault(false)
    }

    /** Paper 只给 sha256；空校验值一律当作不通过（宁可重下也不带着坏包开服）。 */
    private fun matchesSha256(file: FsPath, expected: String): Boolean {
        if (expected.isBlank() || !LocalFiles.isFile(file)) return false
        return runCatching { sha256Of(file).equals(expected, ignoreCase = true) }.getOrDefault(false)
    }

    private fun sha1Of(file: FsPath): String = digestOf(file, "SHA-1")

    private fun sha256Of(file: FsPath): String = digestOf(file, "SHA-256")

    private fun digestOf(file: FsPath, algorithm: String): String {
        val digest = MessageDigest.getInstance(algorithm)
        FileInputStream(file.text).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

/** 服务端安装进度：步骤名 + 细节 + 可选的字节进度。 */
data class ServerInstallProgress(
    val step: String,
    val detail: String,
    val total: Long = 0L,
    val done: Long = 0L,
) {
    val fraction: Float
        get() = if (total > 0) (done.toDouble() / total).toFloat().coerceIn(0f, 1f) else 0f
}
