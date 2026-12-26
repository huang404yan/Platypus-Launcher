package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.download.DownloadFailureText
import io.github.huang404yan.platypus.core.engine.download.DownloadProgress
import io.github.huang404yan.platypus.core.engine.download.DownloadReport
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.Downloader
import io.github.huang404yan.platypus.core.engine.download.HttpDownloader
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 补「没装齐的那几个文件」。
 *
 * 为什么要有这个而不是让用户再导入一遍：再导入走的是 [ModpackImporter.import] 的完整流程，
 * 它会重新装一遍游戏本体、重新解一遍 overrides，而且 [OneClickInstaller] 那边开着
 * duplicateIfExists —— 同一个（版本,加载器）已经存在时会**另存成一个新实例目录**。
 * 用户点两次「开始导入」就得到两个实例、mods 里可能堆两份同名 jar，而他本来只想补 3 个文件。
 *
 * 这里做的是最小动作：只把清单里对不上的那几条重新下一次，下到**同一个实例目录**的
 * 同一个相对路径，其余文件一个都不碰。落点靠 [ModpackDownloadItems] 与导入共用同一处拼接，
 * 不会出现「补到了别的地方」。
 *
 * 复用 [HttpDownloader]：它按 sha1 / size 判断目标要不要重下，坏文件会被整份替换，
 * 不缺的文件跳过一次网络请求；断点续传、镜像回退、单文件分段都在它里面。
 * 与 [io.github.huang404yan.platypus.core.engine.instance.InstanceIntegrity.repair] 同一套做法。
 */
object ModpackRepair {

    /** 补件的结果。 */
    data class Result(
        /** 这次打算补几个文件。 */
        val planned: Int,
        /** 补完后再核一遍，还是对不上的那些（空 = 真的补齐了）。 */
        val remaining: List<ModpackFileIssue>,
        /** 这一趟下载的报告：里面带着「哪几个连下都没下下来」。 */
        val report: DownloadReport,
    ) {
        val ok: Boolean get() = remaining.isEmpty()
    }

    /**
     * 按 [issues] 里带上的清单条目重下，然后再核一遍。
     *
     * [issues] 必须是 [ModpackVerifier.verify] 的产物 —— 只有它填了 [ModpackFileIssue.file]，
     * 才知道该下什么。手搓的 issue 补不了，这种情况如实说，不假装成功。
     *
     * 不抛异常（取消除外）：下载失败、补完还是不对，都折进 [Result] 返回，
     * 让界面能说清「哪几个还是不行」。
     *
     * [downloader] 可注入只是为了单测能不起桩服务器：生产调用点一律用默认值。
     */
    suspend fun repair(
        instanceDir: FsPath,
        issues: List<ModpackFileIssue>,
        preferences: DownloadPreferences = DownloadPreferences(),
        downloader: Downloader = HttpDownloader(preferences = preferences),
        strings: UiStrings = UiStringsZhCn,
        onProgress: (DownloadProgress) -> Unit = {},
    ): Outcome<Result> = withContext(Dispatchers.IO) {
        val files = issues.mapNotNull { it.file }
        if (files.isEmpty()) {
            return@withContext Outcome.Failed(
                FailureReason(
                    stage = ModpackStep.FINISHING.name,
                    message = strings[UiText.REPAIR_NO_SOURCE],
                    hint = strings[UiText.REPAIR_NO_SOURCE_HINT],
                ),
            )
        }
        val items = ModpackDownloadItems.of(instanceDir, files)
        ModpackDownloadItems.prepareDirs(items)
        val report = try {
            downloader.download(items, onProgress)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext Outcome.Failed(
                FailureReason(
                    stage = ModpackStep.DOWNLOADING_FILES.name,
                    message = strings.repairNetworkBroken(e.message?.takeIf { it.isNotBlank() } ?: strings[UiText.REPAIR_NETWORK_ERROR]),
                    cause = e,
                    hint = strings[UiText.REPAIR_NETWORK_BROKEN_HINT],
                ),
            )
        }
        // 补完再核一遍：下载器说「成功」只代表写下去那一刻是对的，
        // 磁盘上到底齐没齐要自己看过才算。
        val remaining = ModpackVerifier.verify(instanceDir, files, strings)
        Outcome.Ok(Result(planned = items.size, remaining = remaining, report = report))
    }

    /** 补不齐时给用户看的一句话；齐了返回空串。 */
    fun describe(result: Result, strings: UiStrings = UiStringsZhCn): String = when {
        result.remaining.isEmpty() -> ""
        result.report.failures.isNotEmpty() -> strings.modpackRepairStillMissing(
            result.report.failures.size,
            DownloadFailureText.describe(
                result.report.failures,
                DownloadFailureText.INSTALL_MAX_LISTED,
                strings,
            ),
        )
        else -> strings.modpackRepairMismatch(ModpackVerifier.summarize(result.remaining, strings))
    }
}
