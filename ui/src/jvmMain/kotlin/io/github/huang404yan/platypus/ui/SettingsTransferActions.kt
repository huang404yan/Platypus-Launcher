package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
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
internal fun settingsExportText(target: FsPath, strings: UiStrings = UiStringsZhCn): String =
    strings.settingsExportNote(target.text)

/**
 * 导入成功后那句提示：导进来了哪几项、哪几项刻意没导。
 *
 * 一项都没导的情况单说一句。文件里只有本机状态那几格时（比如别人只改了窗口位置），
 * 说「导进来了 0 项：」比说「导入成功」诚实。
 */
internal fun settingsImportText(result: SettingsImport, strings: UiStrings = UiStringsZhCn): String {
    val head = if (result.empty) {
        strings[UiText.SETTINGS_XFER_NOTHING]
    } else {
        strings.settingsImportApplied(result.appliedCount, result.applied)
    }
    val tail = if (result.skipped.isEmpty()) {
        ""
    } else {
        strings.settingsImportSkipped(result.skipped.size, result.skipped)
    }
    return head + tail
}