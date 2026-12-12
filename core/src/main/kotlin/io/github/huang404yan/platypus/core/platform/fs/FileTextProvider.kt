package io.github.huang404yan.platypus.core.platform.fs

import io.github.huang404yan.platypus.core.contract.fs.LocalFilesText

/**
 * 当前这次进程用的那份话。端上在语言生效处换掉，换之前一律中文。
 *
 * 为什么不走函数参数：`LocalFiles` 是 object，1490 个调用点里没有一处带着
 * 「这次要哪种语言」的信息 —— 语言是端上的设置，只有端上知道。
 * 写入点：ui/App.kt:244 的 `LocalUiStrings provides` 旁与 androidApp 的 Theme 同名位置。
 */
object FileTextProvider {

    @Volatile
    private var current: LocalFilesText? = null

    val text: LocalFilesText
        get() = current ?: ZhCnLocalFilesText

    fun install(text: LocalFilesText) {
        current = text
    }
}
