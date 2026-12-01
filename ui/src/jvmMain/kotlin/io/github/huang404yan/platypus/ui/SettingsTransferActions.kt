package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.settings.SettingsImport

// 「换机迁移」那张卡的两句提示。
//
// 单独抽出来是因为它们要被单测钉住：导入成功之后到底导进去了哪几项、
// 哪几项明明在文件里却没导，这两件事只靠一句「导入成功」是说不清的 ——
// 用户最怕的是「我以为搬过来了，其实账号和 Key 没跟过来」。

/**
 * 导出成功后那句提示。
 *
 * 一定要说清「没带凭据」：用户拿这份文件去另一台机器，第一件事就是登录，
 * 发现要重新登时不该以为是自己导错了。
 */
internal fun settingsExportText(target: FsPath): String =
    "设置已导出到 " + target.text + "。这份文件里没有账号、应用 ID 和 CurseForge Key，换台机器要重新登录。"

/**
 * 导入成功后那句提示：导进来了哪几项、哪几项刻意没导。
 *
 * 一项都没导的情况单说一句。文件里只有本机状态那几格时（比如别人只改了窗口位置），
 * 说「导进来了 0 项：」比说「导入成功」诚实。
 */
internal fun settingsImportText(result: SettingsImport): String = buildString {
    if (result.empty) {
        append("这个文件里只有本机状态那几格，没有能搬过来的设置。")
    } else {
        append("导进来了 ")
        append(result.appliedCount)
        append(" 项：")
        append(result.applied.joinToString("、"))
        append("。")
    }
    if (result.skipped.isNotEmpty()) {
        append("没导的有 ")
        append(result.skipped.size)
        append(" 项（")
        append(result.skipped.joinToString("、"))
        append("），它们要么是本机状态、要么是凭据。")
    }
}