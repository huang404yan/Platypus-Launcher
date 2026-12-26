package io.github.huang404yan.platypus.core.platform.net

import io.github.huang404yan.platypus.core.contract.net.NetworkProbeText
import io.github.huang404yan.platypus.core.platform.i18n.PlatformTextRegistry

/** 当前进程用的网络诊断文案；随 [PlatformTextRegistry] 的整份快照切换，默认中文。 */
object NetworkProbeTextProvider {
    val text: NetworkProbeText
        get() = PlatformTextRegistry.networkProbe
}
