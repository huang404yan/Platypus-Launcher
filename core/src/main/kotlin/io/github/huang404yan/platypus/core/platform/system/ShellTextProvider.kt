package io.github.huang404yan.platypus.core.platform.system

import io.github.huang404yan.platypus.core.contract.system.ShellText
import io.github.huang404yan.platypus.core.platform.i18n.PlatformTextRegistry

/** 当前进程用的系统外壳与文件选择文案；随 [PlatformTextRegistry] 的整份快照切换，默认中文。 */
object ShellTextProvider {
    val text: ShellText
        get() = PlatformTextRegistry.shell
}
