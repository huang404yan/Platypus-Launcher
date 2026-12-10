package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.InstanceArchiveResult
import io.github.huang404yan.platypus.core.engine.instance.InstanceRestoreResult

/**
 * 备份完成后要说给用户听的那一句。
 *
 * 三件事都得说清：包落在哪（用户可能一会儿就要把它拷到 U 盘）、装了多少东西、
 * 有没有文件没进去。最后一件最容易被漏 —— 漏了的文件不会报错，用户要到换机还原之后
 * 才发现少了个模组。
 */
internal fun backupResultText(
    result: InstanceArchiveResult,
    strings: UiStrings = UiStringsZhCn,
): String {
    val head = strings.archiveBackupDone(result.zip.name, result.files, formatBytes(result.bytes))
    val tail = if (result.skipped > 0) strings.archiveBackupSkipped(result.skipped) else ""
    return head + tail
}

/**
 * 还原完成后要说给用户听的那一句。
 *
 * 还原出来的是**未登记**的实例（core 那边的语义）：文件已经躺在 versions/ 下了，
 * 但启动器还不知道它的内存、Java、隔离设置。这句话必须把「接下来该点登记」说出来，
 * 否则用户会盯着那张卡片找「启动」按钮，以为还原坏了。
 */
internal fun restoreResultText(
    result: InstanceRestoreResult,
    strings: UiStrings = UiStringsZhCn,
): String {
    val head = strings.archiveRestoreDone(result.versionId, result.files, formatBytes(result.bytes))
    val tail = if (result.instance.name != result.versionId) {
        strings.archiveRestoreRenamed(result.instance.name)
    } else {
        strings[UiText.ARCHIVE_RESTORE_REGISTERED]
    }
    return head + tail
}
