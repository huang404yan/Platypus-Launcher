package io.github.huang404yan.platypus.core.engine.lan

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.download.HttpDownloader
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.engine.runtime.TarXz
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.zip.GZIPInputStream

/**
 * 陶瓦的下载、校验与解包。
 *
 * 为什么不把二进制打进安装包：Terracotta 是 AGPL-3.0，而鸭嘴兽是 Apache-2.0 且公开发布产物。
 * 把它的二进制塞进我们的分发包会触发 AGPL 的传染条款（整个分发物都得按 AGPL 走）。
 * PCL 自编版敢内置是因为它「纯自用、不分发」。所以这里的做法是：用户点一下，我们替他下载。
 * 用户拿到的是自己下的副本，我们只是调用者，不随包分发。
 *
 * 下载完必须核对摘要：这是一个即将被执行的文件，不核对等于把「中间人换了个 exe」变成
 * 「用户电脑上跑了个陌生程序」。优先用内置的 SHA-512（只对内置那一版有效），
 * 在线查到新版时用 GitHub API 给的 SHA-256。
 */
object TerracottaInstaller {

    /** 记录已装版本的小文件，挨着 exe 放。没有它就只能当「装过但不知道是哪个版本」。 */
    private const val VERSION_FILE: String = ".installed-version"

    /** 装、更新、校验都卡在同一步：把一份能跑的陶瓦放到盘上。给 `FailureReason.stage` 用。 */
    const val STAGE_INSTALL: String = "install"

    /** 下载进度。step 是给人看的一句话。 */
    data class Progress(val step: String, val done: Long = 0L, val total: Long = 0L) {
        val fraction: Float get() = if (total <= 0L) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
    }

    /**
     * 确保 [targetDir] 里有一份能用的陶瓦，返回 exe 文件。
     *
     * 已经装好就直接返回，不联网 —— 除非 [force] 或 [checkUpdate] 为真。
     * [checkUpdate] 给界面那个「安装 / 更新陶瓦」按钮用：它先去问一句官方最新是哪个版本，
     * 版本一样就什么都不做，不一样才重下。
     *
     * 装的过程中先写 .part，校验通过才解包 —— 中途断网不会留下一个
     * 「看着装了、其实只下了半截」的 exe。
     */
    suspend fun ensure(
        targetDir: FsPath,
        onProgress: (Progress) -> Unit = {},
        force: Boolean = false,
        checkUpdate: Boolean = false,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        latest: suspend () -> Outcome<TerracottaRelease> = { TerracottaReleases.fetchLatest(strings) },
    ): Outcome<FsPath> = withContext(Dispatchers.IO) {
        try {
            Outcome.Ok(ensureOrThrow(targetDir, onProgress, force, checkUpdate, strings, latest, preferences))
        } catch (e: CancellationException) {
            // 取消不是失败：上层要能分清「用户点了取消」与「装坏了」。
            throw e
        } catch (e: StageFailure) {
            Outcome.Failed(
                FailureReason(
                    stage = STAGE_INSTALL,
                    message = e.message ?: strings.terracottaInstallFailed,
                    cause = e,
                    hint = e.hint,
                ),
            )
        } catch (e: IOException) {
            Outcome.Failed(
                FailureReason(
                    stage = STAGE_INSTALL,
                    message = e.message ?: strings.terracottaInstallFailed,
                    cause = e,
                ),
            )
        }
        // 别的异常故意不在这里收：那是代码本身的 bug（比如解包时假设不成立），
        // 该让它冒到界面带着堆栈出现，而不是伪装成一句「装陶瓦失败」被当成网络问题。
    }

    /** 带一句「下一步怎么办」的失败。只在 [ensure] 内部抛，外面看到的是 Outcome.Failed。 */
    private class StageFailure(message: String, val hint: String? = null) : IOException(message)

    private suspend fun ensureOrThrow(
        targetDir: FsPath,
        onProgress: (Progress) -> Unit,
        force: Boolean,
        checkUpdate: Boolean,
        strings: UiStrings,
        latest: suspend () -> Outcome<TerracottaRelease>,
        preferences: DownloadPreferences = DownloadPreferences(),
    ): FsPath {
        val existing = if (force) null else Terracotta.exeOf(targetDir)
        if (existing != null && !checkUpdate) return existing

        LocalFiles.makeDirs(targetDir)
        if (!LocalFiles.isDirectory(targetDir)) {
            throw StageFailure(
                strings.terracottaDirUnwritable(targetDir.text),
                strings.terracottaDirUnwritableHint,
            )
        }

        onProgress(Progress(strings.terracottaCheckingLatest))
        val release = resolveRelease(latest, onProgress, strings)
        val installedVersion = readInstalledVersion(targetDir)
        if (existing != null) {
            if (installedVersion == release.version) {
                onProgress(Progress(strings.terracottaUpToDate(release.version), 1L, 1L))
                return existing
            }
            onProgress(
                Progress(
                    strings.terracottaUpdating(
                        installedVersion ?: strings.terracottaVersionUnknown,
                        release.version,
                    ),
                ),
            )
        }

        val archive = targetDir.child(release.assetName + ".part")
        try {
            download(archive, release, onProgress, strings, preferences)
            onProgress(Progress(strings.terracottaVerifying))
            verify(archive, release, onProgress, strings)
            onProgress(Progress(strings.terracottaExtracting))
            unpack(archive, targetDir, strings)
            writeInstalledVersion(targetDir, release.version)
        } finally {
            LocalFiles.delete(archive)
            // 顺手清掉解压时可能残留的 .part / 临时文件
            LocalFiles.childrenOrEmpty(targetDir)
                .filter { LocalFiles.isFile(it) && it.name.endsWith(".part") }
                .forEach { LocalFiles.delete(it) }
        }

        val installed = Terracotta.exeOf(targetDir)
            ?: throw StageFailure(
                strings.terracottaNoExe(targetDir.text),
                strings.terracottaNoExeHint,
            )
        onProgress(Progress(strings.terracottaInstalled(release.version), 1L, 1L))
        return installed
    }

    /**
     * 问一句官方最新，失败就退回内置的那一版。
     *
     * 为什么不上抛：查版本这件事挂了（限流、断网、空壳包没配地址）不该让「装陶瓦」整体失败 ——
     * 内置版本是实测能用的一份，退回去至少还能玩。进度里会说明退回了。
     */
    private suspend fun resolveRelease(
        latest: suspend () -> Outcome<TerracottaRelease>,
        onProgress: (Progress) -> Unit,
        strings: UiStrings,
    ): TerracottaRelease {
        val builtin = builtinRelease()
        return when (val latestResult = latest()) {
            is Outcome.Ok -> latestResult.value
            is Outcome.Failed -> {
                onProgress(
                    Progress(
                        strings.terracottaLatestUnavailable(latestResult.reason.message, builtin.version),
                    ),
                )
                builtin
            }
            Outcome.Cancelled -> throw CancellationException(strings.terracottaReleaseCheckCancelled)
        }
    }

    /** 内置常量描述的那一版：没网时也能装，SHA-512 是写死在代码里的。 */
    fun builtinRelease(): TerracottaRelease = TerracottaRelease(
        tag = "v" + Terracotta.VERSION,
        version = Terracotta.VERSION,
        assetName = TerracottaReleases.assetNameOf(Terracotta.VERSION),
        downloadUrl = TerracottaReleases.officialUrl(
            "v" + Terracotta.VERSION,
            TerracottaReleases.assetNameOf(Terracotta.VERSION),
        ),
        sizeBytes = -1L,
        sha256 = null,
    )

    /**
     * 该校验哪种摘要：版本号等于内置的就用 SHA-512（那份值是我们实测过的，最可信），
     * 否则用 API 给的 SHA-256。两个都没有时只检查「不是空文件」，并在进度里说清楚。
     */
    private fun verify(
        archive: FsPath,
        release: TerracottaRelease,
        onProgress: (Progress) -> Unit,
        strings: UiStrings,
    ) {
        if (release.isBuiltinVersion) {
            val actual = sha512Of(archive)
            if (!actual.equals(Terracotta.PACKAGE_SHA512, ignoreCase = true)) {
                throw checksumFailure(strings)
            }
            return
        }
        val expected = release.sha256
        if (expected == null) {
            onProgress(Progress(strings.terracottaNoSha256))
            return
        }
        val actual = sha256Of(archive)
        if (!actual.equals(expected, ignoreCase = true)) {
            throw checksumFailure(strings)
        }
    }

    /** 摘要对不上时那一句。两处校验用同一句，改文案只改这里。 */
    private fun checksumFailure(strings: UiStrings): StageFailure = StageFailure(
        strings.terracottaChecksumMismatch,
        strings.terracottaChecksumMismatchHint,
    )

    /** 依次试几个源。全都失败时抛最后一个错误，并说清试过哪些。 */
    private suspend fun download(
        target: FsPath,
        release: TerracottaRelease,
        onProgress: (Progress) -> Unit,
        strings: UiStrings,
        preferences: DownloadPreferences = DownloadPreferences(),
    ) {
        val urls = listOf(release.downloadUrl) + Terracotta.downloadUrls(release.version)
        val failures = mutableListOf<String>()
        for (url in urls.distinct()) {
            try {
                onProgress(Progress(strings.terracottaDownloading(hostOf(url))))
                val report = HttpDownloader(preferences = preferences, parallelism = 1, retries = 1, strings = strings).download(
                    listOf(DownloadItem(url = url, target = target.text)),
                ) { progress ->
                    onProgress(
                        Progress(
                            step = strings.terracottaDownloading(hostOf(url)),
                            done = progress.completedBytes,
                            total = progress.totalBytes,
                        ),
                    )
                }
                if (report.ok && LocalFiles.isFile(target) && LocalFiles.sizeOrZero(target) > 0L) return
                val reason = report.failures.firstOrNull()?.reason ?: strings.terracottaEmptyDownload
                failures += strings.terracottaSourceFailure(hostOf(url), reason)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failures += strings.terracottaSourceFailure(hostOf(url), e.message ?: e.javaClass.simpleName)
                LocalFiles.delete(target)
            }
        }
        throw StageFailure(
            strings.terracottaAllSourcesFailed(failures),
            strings.terracottaManualHint(
                release.assetName,
                target.parent?.text ?: strings.terracottaDirPlaceholder,
            ),
        )
    }

    /** 解 tar.gz 到 [targetDir]。tar 解析复用安卓 JRE 那套（路径穿越、可执行位都处理过了）。 */
    private fun unpack(archive: FsPath, targetDir: FsPath, strings: UiStrings) {
        val raw = LocalFiles.openInput(archive) ?: throw IOException(strings.terracottaUnzipFailed(archive.text))
        raw.buffered().use { input ->
            GZIPInputStream(input).use { gz -> TarXz.extractTar(gz, targetDir) }
        }
    }

    /** 目录里记着的已装版本；没装过或文件坏了返回 null。 */
    fun readInstalledVersion(dir: FsPath): String? {
        val text = (LocalFiles.readText(dir.child(VERSION_FILE)) as? Outcome.Ok)?.value ?: return null
        return text.trim().ifBlank { null }
    }

    private fun writeInstalledVersion(dir: FsPath, version: String) {
        LocalFiles.writeText(dir.child(VERSION_FILE), version + "\n")
    }

    /** 算文件的 SHA-512（小写十六进制）。 */
    fun sha512Of(file: FsPath): String = digestOf(file, "SHA-512")

    /** 算文件的 SHA-256（小写十六进制）。 */
    fun sha256Of(file: FsPath): String = digestOf(file, "SHA-256")

    private fun digestOf(file: FsPath, algorithm: String): String =
        (LocalFiles.digest(file, algorithm) as? Outcome.Ok)?.value.orEmpty()

    /** 只取主机名，报错时不必把整条 URL 甩给用户。 */
    private fun hostOf(url: String): String {
        val afterScheme = url.substringAfter("://", url)
        return afterScheme.substringBefore('/').ifBlank { url }
    }
}
