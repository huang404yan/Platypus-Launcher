package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.sibling
import io.github.huang404yan.platypus.core.engine.a3AttemptOrNull
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.modpack.ModpackFile
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateChecker
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 一个没有落好的包内文件。
 *
 * [reason] 是给用户看的一句话（中文、带具体数字），[path] 是清单里的相对路径，
 * 这样用户能自己进目录去看，也能拿去搜。
 */
data class ModpackFileIssue(
    val path: String,
    val reason: String,
    /**
     * 清单里对应的那一条，拿来重下用。
     *
     * 核对本身用不到它（大小与 sha1 都在 [ModpackFile] 里，但要先拿到才判断），
     * 真正需要的是「补这几个文件」：那条路要 url、sha1、size、mirrors，
     * 只留一句 reason 是补不了的 —— 界面上就得让用户整包重导一遍。
     * 默认 null 是给只做展示的调用方（与老测试）留的口子。
     */
    val file: ModpackFile? = null,
    /** 这条是不是「只下到一半」。拼总结时要单独给一句续传提示，靠 reason 里的字认语种会漏英文。 */
    val partial: Boolean = false,
) {
    /** 只有文件名，塞进提示行时比整条路径好读。 */
    val fileName: String get() = path.substringAfterLast('/')
}

/**
 * 导入结束前的磁盘核对。
 *
 * 为什么下载器已经算过 sha1 了还要再核一遍：下载器保证的是「这个文件下完那一刻是对的」，
 * 而整合包导入是一个跨好几分钟、上百个文件的流程，中途可能出现进程被杀、任务被取消、
 * 别的安装器往同一目录写、杀毒软件把 jar 删掉或截断。那些情况下
 * [io.github.huang404yan.platypus.core.engine.download.DownloadReport] 早就返回过了，
 * 界面拿着旧结论说「导入完成」，用户进游戏才发现少了东西 —— 这正是要堵的窟窿。
 *
 * 代价控制：清单里带 fileSize 的文件（Modrinth 的 .mrpack 基本全带）只 stat 一下比大小，
 * 不读盘算摘要；只有大小未知的那些才退回算 sha1。这样一个 77 文件 / 650 MB 的包
 * 核对只要几毫秒，而不是把 650 MB 重读一遍。
 */
object ModpackVerifier {

    /** 与 HttpDownloader 保持一致：未完成的下载留在 .part 里。 */
    const val PART_SUFFIX = ".part"

    /** 提示里最多列几个文件名，剩下的折成「等 N 个」。 */
    const val MAX_LISTED = 5

    /**
     * 按清单核对 [instanceDir] 下的文件，返回所有对不上的项（空列表 = 全齐）。
     *
     * 不抛异常：单个文件读失败也算一条 issue，因为这一趟的目的就是「把问题收集全」，
     * 中途抛出会让用户每次只看到一个毛病。
     */
    suspend fun verify(
        instanceDir: FsPath,
        files: List<ModpackFile>,
        strings: UiStrings = UiStringsZhCn,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): List<ModpackFileIssue> = withContext(Dispatchers.IO) {
        val issues = mutableListOf<ModpackFileIssue>()
        val total = files.size
        for ((index, file) in files.withIndex()) {
            onProgress(index, total)
            val target = instanceDir.child(file.path)
            if (!LocalFiles.isFile(target)) {
                // 目标是空的但半成品还在：这不是「包没写这个文件」，是「下到一半断了」。
                val part = target.sibling(target.name + PART_SUFFIX)!!
                issues += if (LocalFiles.isFile(part)) {
                    ModpackFileIssue(
                        file.path,
                        strings.modpackVerifyHalfDone(formatBytes(LocalFiles.sizeOrZero(part), strings), sizeText(file.size, strings)),
                        file,
                        partial = true,
                    )
                } else {
                    ModpackFileIssue(file.path, strings.modpackVerifyMissing, file)
                }
                continue
            }
            val actual = LocalFiles.sizeOrZero(target)
            if (file.size > 0L && actual != file.size) {
                issues += ModpackFileIssue(
                    file.path,
                    strings.modpackVerifySizeMismatch(formatBytes(file.size, strings), formatBytes(actual, strings)),
                    file,
                )
                continue
            }
            // 大小未知时没有别的证据可用，只能读一遍算 sha1。
            if (file.size <= 0L && !file.sha1.isNullOrBlank()) {
                val digest = a3AttemptOrNull { ModUpdateChecker.sha1Of(target) }
                if (digest == null) {
                    issues += ModpackFileIssue(file.path, strings.modpackVerifyUnreadable, file)
                } else if (!digest.equals(file.sha1, ignoreCase = true)) {
                    // 只说「不符」等于让用户自己去猜是清单写错了还是文件坏了 ——
                    // 把两边的值都摆出来，抄给包作者也好，自己重下也好，都有依据。
                    issues += ModpackFileIssue(
                        file.path,
                        strings.modpackVerifySha1Mismatch(file.sha1, digest),
                        file,
                    )
                }
            }
        }
        onProgress(total, total)
        issues
    }

    /**
     * 把核对结果拼成一句能给用户看的话，例如：
     * 「核对包内文件时有 1 个不对：Cobblemon-fabric-1.8.4+1.21.1.jar（只下到一半（51.6 MB / 140.0 MB），还没落到最终位置）」。
     *
     * 全部通过时返回空串，调用方据此决定要不要弹东西。
     */
    fun summarize(issues: List<ModpackFileIssue>, strings: UiStrings = UiStringsZhCn): String {
        if (issues.isEmpty()) return ""
        val head = strings.modpackVerifyHead(issues.size)
        val listed = issues.take(MAX_LISTED).joinToString(strings.modpackVerifyListSeparator) {
            strings.modpackVerifyEntry(it.fileName, it.reason)
        }
        val rest = if (issues.size > MAX_LISTED) strings.modpackVerifyRest(issues.size) else ""
        val hasPartial = issues.any { it.partial }
        // 这句原来写的是「下次导入同一个包时自动续传」——那是错的：再导一次是整包重跑，
        // 而且会另存成一个新实例目录。现在有专门的补件入口（ModpackRepair），
        // 说的就得是那条路。
        val tail = if (hasPartial) strings.modpackVerifyPartialTail else ""
        return head + listed + rest + tail
    }

    private fun sizeText(size: Long, strings: UiStrings): String =
        if (size > 0L) formatBytes(size, strings) else strings.modpackVerifySizeUnknown

    private fun formatBytes(bytes: Long, strings: UiStrings): String {
        if (bytes < 0L) return strings.modpackVerifyBytesUnknown
        if (bytes < 1024L) return bytes.toString() + " B"
        val units = listOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble() / 1024.0
        var unitIndex = 0
        while (value >= 1024.0 && unitIndex < units.lastIndex) {
            value /= 1024.0
            unitIndex++
        }
        return String.format(Locale.ROOT, "%.1f %s", value, units[unitIndex])
    }
}
