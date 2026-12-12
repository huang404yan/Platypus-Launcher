package io.github.huang404yan.platypus.core.engine.download

import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles

/**
 * 把一批 [DownloadFailure] 说成人话。
 *
 * 桌面与安卓各有各的下载失败提示，以前是同一种毛病写两遍：
 * 「补完了，但还有 N 个文件没下来（网络或镜像的问题）」——没说是哪几个文件、
 * 没说下载器给出的原因，还把「内容被改坏」这种必须重下的事也归到网络头上。
 *
 * 这里分两层输出，界面照抄即可：
 * - [headline]：一句话，带「几个文件」和「大体是什么性质」；
 * - [lines]：一行一个文件（文件名：原因），界面按行渲染，或截断后接 [more]。
 *
 * 文案里的性质来自 [DownloadFailure.kind]，不是从 reason 里猜的 —— 见 [DownloadFailureKind]。
 */
object DownloadFailureText {

    /** 界面上最多列几个文件。再多用户也不会看，反而把下面的按钮挤走。 */
    const val MAX_LISTED = 5

    /** 安装器把详情塞进异常信息时列几个。异常要能整条读完，比界面上更省。 */
    const val INSTALL_MAX_LISTED = 3

    /**
     * 一句话总结，用作提示的主行。
     *
     * 只列「还剩几个」，不重复文件名 —— 文件名在 [lines] 里，避免同一批信息说两遍。
     */
    fun headline(failures: List<DownloadFailure>, strings: UiStrings = UiStringsZhCn): String {
        if (failures.isEmpty()) return ""
        return strings.downloadHeadline(failures.size, kindSentence(failures, strings))
    }

    /**
     * 这批失败的性质，返回一句不以标点结尾的短语，例如「多半是网络断过」。
     *
     * 混合性质时不下断言：早期版本一口咬定「网络或镜像的问题」，正好把内容损坏盖住了。
     */
    fun kindSentence(failures: List<DownloadFailure>, strings: UiStrings = UiStringsZhCn): String {
        if (failures.isEmpty()) return ""
        val kinds = failures.map { it.kind }.toSet()
        val only = if (kinds.size == 1) kinds.first() else null
        return when (only) {
            DownloadFailureKind.CONTENT -> strings.downloadKindContent
            DownloadFailureKind.NETWORK -> strings.downloadKindNetwork
            DownloadFailureKind.SERVER -> strings.downloadKindServer
            DownloadFailureKind.DISK -> strings.downloadKindDisk
            // 混合、或者压根没标性质的旧路径：只说事实，不替用户挑一个原因
            else -> strings.downloadKindMixed
        }
    }

    /**
     * 一行一个失败文件，形如「Cobblemon.jar：sha1 校验失败：期望 …，实际 …」。
     *
     * [limit] 是软上限；传 0 表示不限。文件名取最后一段，整条路径塞进提示行没法读。
     */
    fun lines(
        failures: List<DownloadFailure>,
        limit: Int = MAX_LISTED,
        strings: UiStrings = UiStringsZhCn,
    ): List<String> {
        val picked = if (limit > 0) failures.take(limit) else failures
        return picked.map { strings.downloadLine(fileNameOf(it.item), it.reason) }
    }

    /**
     * 多行完整描述：一句总结 + 一行一个文件 + 截断尾巴。
     *
     * 界面和安装器都直接用这一份，免得各处自己拼换行 —— 之前六处各拼一遍，
     * 有的列文件名有的不列，有的带原因有的把原因丢了。
     */
    fun describe(
        failures: List<DownloadFailure>,
        limit: Int = MAX_LISTED,
        strings: UiStrings = UiStringsZhCn,
    ): String {
        if (failures.isEmpty()) return ""
        val builder = StringBuilder(headline(failures, strings))
        for (line in lines(failures, limit, strings)) {
            builder.append('\n').append(line)
        }
        val rest = more(failures, limit, strings)
        if (rest.isNotEmpty()) builder.append('\n').append(rest)
        return builder.toString()
    }

    /**
     * 下一步该做什么，按失败性质给一句。
     *
     * 以前所有失败都配一句「检查网络或换一个下载源重试」，内容坏了照这句话做是白费力气
     * —— 换十个源，下下来的坏文件还是坏的。
     */
    fun hintFor(failures: List<DownloadFailure>, strings: UiStrings = UiStringsZhCn): String {
        if (failures.isEmpty()) return ""
        val kinds = failures.map { it.kind }.toSet()
        val only = if (kinds.size == 1) kinds.first() else null
        return when (only) {
            DownloadFailureKind.CONTENT -> strings.downloadHintContent
            DownloadFailureKind.NETWORK -> strings.downloadHintNetwork
            DownloadFailureKind.SERVER -> strings.downloadHintServer
            DownloadFailureKind.DISK -> strings.downloadHintDisk
            else -> strings.downloadHintMixed
        }
    }

    /** [lines] 截断之后接的尾巴。没截断时返回空串。 */
    fun more(
        failures: List<DownloadFailure>,
        limit: Int = MAX_LISTED,
        strings: UiStrings = UiStringsZhCn,
    ): String {
        if (limit <= 0 || failures.size <= limit) return ""
        return strings.downloadMore(failures.size - limit)
    }

    /** 下载条目里的目标路径取文件名。各处已经写了三种取法，统一到这里。 */
    fun fileNameOf(item: DownloadItem): String = LocalFiles.parsePath(item.target).name
}
