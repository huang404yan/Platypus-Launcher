package io.github.huang404yan.platypus.core.platform.process

import io.github.huang404yan.platypus.core.contract.process.ProcessText
import io.github.huang404yan.platypus.core.platform.i18n.PlatformTextRegistry

/** 当前进程用的起外部进程文案；随 [PlatformTextRegistry] 的整份快照切换，默认中文。 */
object ProcessTextProvider {
    val text: ProcessText
        get() = PlatformTextRegistry.process
}
