package io.github.huang404yan.platypus.core.platform.fs

import io.github.huang404yan.platypus.core.contract.fs.LocalFilesText
import io.github.huang404yan.platypus.core.platform.i18n.PlatformTextRegistry

/** 当前进程用的文件系统文案；随 [PlatformTextRegistry] 的整份快照切换，默认中文。 */
object FileTextProvider {
    val text: LocalFilesText
        get() = PlatformTextRegistry.files
}
