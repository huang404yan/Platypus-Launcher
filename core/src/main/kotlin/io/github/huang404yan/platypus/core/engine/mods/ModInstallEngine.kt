package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.GameDir
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.mod.InstalledModFile
import io.github.huang404yan.platypus.core.contract.mod.ModInstallFailure
import io.github.huang404yan.platypus.core.contract.mod.ModInstallRequest
import io.github.huang404yan.platypus.core.contract.mod.ModInstallStage
import io.github.huang404yan.platypus.core.contract.mod.ModInstallProgress as ContractProgress
import io.github.huang404yan.platypus.core.contract.mod.ModInstallResult as ContractResult
import io.github.huang404yan.platypus.core.contract.mod.ModInstaller as ModInstallerContract
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.DownloadProgress
import io.github.huang404yan.platypus.core.engine.download.Downloader
import io.github.huang404yan.platypus.core.engine.download.HttpDownloader
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.fsPathOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * [ModInstallerContract] 的实现：把一批 [ModVersionFile] 下载、校验、落进 `mods/`。
 *
 * 与原先那份「装文件」实现的区别只有两条，都是为了可测：
 * 1. **下载器从构造参数进来**（默认 [HttpDownloader]）。单测塞一个把字节写进目标路径的假货，
 *    就能不联网验证「已存在就跳过」「非 jar 拒绝」「一个失败不影响其它」这些分支 ——
 *    这些恰恰是最容易写错、又最不需要真连网络的部分。
 * 2. **失败不抛，收进结果**。装一棵依赖树时一个前置被作者撤了，不该让其余九个白装；
 *    只有「连 mods/ 都建不出来」这种一开始就做不下去的情况才返回 [Outcome.Failed]。
 *
 * [hashOf] 也做成参数，是为了让「已有文件算 sha1」这一条在单测里可以注入已知值；
 * 默认实现读整个文件，几百 MB 的整合包场景下这仍然是本地 IO，比重新下载便宜得多。
 */
class ModInstallEngine(
    private val preferences: DownloadPreferences = DownloadPreferences(),
    private val downloader: Downloader = HttpDownloader(preferences = preferences),
    private val hashOf: (FsPath) -> String = { ModUpdateChecker.sha1Of(it) },
    private val dirOf: (GameDir) -> FsPath = { fsPathOf(it.path) },
    private val strings: UiStrings = UiStringsZhCn,
) : ModInstallerContract {

    override suspend fun install(
        request: ModInstallRequest,
        onProgress: (ContractProgress) -> Unit,
    ): Outcome<ContractResult> = try {
        run(request, onProgress)
    } catch (e: CancellationException) {
        // 取消必须原样往上走：包成 Outcome.Cancelled 等于替上层宣布「这件事结束了」，
        // 而它其实只是被叫停，协程层级要收到这个信号才会正确回收。
        throw e
    } catch (e: IOException) {
        Outcome.Failed(
            FailureReason(
                stage = ModInstallStage.PLACE.labelOf(strings),
                message = e.message?.takeIf { it.isNotBlank() } ?: strings.modInstallModsDirFailed,
                cause = e,
                hint = strings.modInstallModsDirHint,
            ),
        )
    } catch (e: Exception) {
        Outcome.Failed(
            FailureReason(
                stage = ModInstallStage.PLACE.labelOf(strings),
                message = e.message?.takeIf { it.isNotBlank() } ?: (e::class.simpleName ?: strings.installerUnknownError),
                cause = e,
            ),
        )
    }

    private suspend fun run(
        request: ModInstallRequest,
        onProgress: (ContractProgress) -> Unit,
    ): Outcome<ContractResult> = withContext(Dispatchers.IO) {
        val modsDir = ModScanner.modsDir(dirOf(request.instanceDir))
        if (!LocalFiles.isDirectory(modsDir)) {
            LocalFiles.makeDirs(modsDir)
            if (!LocalFiles.isDirectory(modsDir)) {
                return@withContext Outcome.Failed(
                    FailureReason(
                        stage = ModInstallStage.PLACE.labelOf(strings),
                        message = strings.modInstallModsDirUncreatable(modsDir.text),
                        hint = strings.modInstallModsDirHintShort,
                    ),
                )
            }
        }

        val installed = mutableListOf<InstalledModFile>()
        val skipped = mutableListOf<InstalledModFile>()
        val failed = mutableListOf<ModInstallFailure>()

        val files = request.files
        for ((index, file) in files.withIndex()) {
            val one = installOne(
                file = file,
                modsDir = modsDir,
                overwrite = request.overwrite,
                position = index + 1,
                count = files.size,
                onProgress = onProgress,
            )
            // 用显式判空而不是 `list += nullable`：后者会被解析成 `plus`，
            // 生成一个新列表再赋给 val，直接编译不过。
            one.installed?.let { installed += it }
            one.skipped?.let { skipped += it }
            one.failure?.let { failed += it }
        }

        Outcome.Ok(ContractResult(installed = installed, skipped = skipped, failed = failed))
    }

    /** 单个文件的结果：三选一，用可空字段而不是三层嵌套。 */
    private class One(
        val installed: InstalledModFile? = null,
        val skipped: InstalledModFile? = null,
        val failure: ModInstallFailure? = null,
    )

    private suspend fun installOne(
        file: ModVersionFile,
        modsDir: FsPath,
        overwrite: Boolean,
        position: Int,
        count: Int,
        onProgress: (ContractProgress) -> Unit,
    ): One {
        val slug = file.projectSlug
        // Modrinth 的 fileName 偶尔带目录（`sub/dir/a.jar`）：只取最后一段，
        // 否则 File(modsDir, name) 会在 mods/ 下面造出一串子目录。
        val name = file.fileName.substringAfterLast('/').substringAfterLast('\\').trim()
        if (name.isEmpty()) {
            return One(failure = ModInstallFailure(slug, file.fileName, strings.modInstallNoFileName))
        }
        if (!name.endsWith(".jar", ignoreCase = true)) {
            return One(failure = ModInstallFailure(slug, name, strings.modInstallNotJar))
        }
        val target = modsDir.child(name)

        if (LocalFiles.isFile(target) && !overwrite && matches(target, file)) {
            return One(
                skipped = InstalledModFile(
                    slug = slug,
                    fileName = name,
                    version = file.versionNumber,
                    path = target.text,
                    bytes = LocalFiles.lengthOrZero(target),
                ),
            )
        }

        onProgress(ContractProgress(ModInstallStage.DOWNLOAD, strings.modInstallDownloading(position, count, name)))
        val report = downloader.download(
            listOf(DownloadItem(url = file.url, target = target.text, sha1 = file.sha1, size = file.size)),
        ) { p: DownloadProgress ->
            onProgress(
                ContractProgress(
                    stage = ModInstallStage.DOWNLOAD,
                    detail = name,
                    done = p.completedBytes,
                    total = p.totalBytes,
                ),
            )
        }
        if (!report.ok) {
            val reason = report.failures.firstOrNull()?.reason?.takeIf { it.isNotBlank() } ?: strings.modInstallDownloadFailed
            return One(failure = ModInstallFailure(slug, name, reason))
        }
        if (!LocalFiles.isFile(target)) {
            return One(failure = ModInstallFailure(slug, name, strings.modInstallDownloadMissing(target.text)))
        }

        onProgress(ContractProgress(ModInstallStage.PLACE, strings.modInstallPlacing(name)))
        return One(
            installed = InstalledModFile(
                slug = slug,
                fileName = name,
                version = file.versionNumber,
                path = target.text,
                bytes = LocalFiles.lengthOrZero(target),
            ),
        )
    }

    /**
     * 已有文件是不是就是这个版本。
     *
     * 有 sha1 就比 sha1；没有就退而比体积（与服务端给的 size 一致即可）。
     * 两样都拿不到时一律当「不是」，走重下 —— 宁可多下一次，也不要把一个装了一半的 jar 当成品。
     */
    private fun matches(target: FsPath, file: ModVersionFile): Boolean {
        val expected = file.sha1?.takeIf { it.isNotBlank() }
        if (expected != null) {
            val actual = try {
                hashOf(target)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return false
            }
            return actual.equals(expected, ignoreCase = true)
        }
        return file.size > 0 && LocalFiles.lengthOrZero(target) == file.size
    }
}

/**
 * 契约里的枚举不带文字（契约层不许 import UiStrings），显示名在这里补。
 *
 * 放 engine 侧而不是各端各写：桌面与安卓的进度条用的是同一句话。
 */
fun ModInstallStage.labelOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
    ModInstallStage.DOWNLOAD -> strings.modStageDownload
    ModInstallStage.VERIFY -> strings.modStageVerify
    ModInstallStage.PLACE -> strings.modStagePlace
}
