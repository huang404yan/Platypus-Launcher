package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.instance.InstanceArchiveResult
import io.github.huang404yan.platypus.core.engine.instance.InstanceRestoreResult

/**
 * 备份完成后要说给用户听的那一句。
 *
 * 三件事都得说清：包落在哪（用户可能一会儿就要把它拷到 U 盘）、装了多少东西、
 * 有没有文件没进去。最后一件最容易被漏 —— 漏了的文件不会报错，用户要到换机还原之后
 * 才发现少了个模组。
 */
internal fun backupResultText(result: InstanceArchiveResult): String {
    val head = "备份好了：" + result.zip.name + "（" + result.files + " 个文件，" +
        formatBytes(result.bytes) + "）。"
    val tail = if (result.skipped > 0) {
        "有 " + result.skipped + " 个文件没进包（路径不规范，或者和包里的元信息重名），自己看一眼。"
    } else {
        ""
    }
    return head + tail
}

/**
 * 还原完成后要说给用户听的那一句。
 *
 * 还原出来的是**未登记**的实例（core 那边的语义）：文件已经躺在 versions/ 下了，
 * 但启动器还不知道它的内存、Java、隔离设置。这句话必须把「接下来该点登记」说出来，
 * 否则用户会盯着那张卡片找「启动」按钮，以为还原坏了。
 */
internal fun restoreResultText(result: InstanceRestoreResult): String {
    val head = "还原好了：" + result.versionId + "（" + result.files + " 个文件，" +
        formatBytes(result.bytes) + "）。"
    val tail = if (result.instance.name != result.versionId) {
        "列表里叫「" + result.instance.name + "」，点「登记」就能改内存、改 Java 设置。"
    } else {
        "已经出现在列表里，点「登记」就能改内存、改 Java 设置。"
    }
    return head + tail
}
