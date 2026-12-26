package io.github.huang404yan.platypus.core.platform.net

import io.github.huang404yan.platypus.core.contract.net.ServerPingText
import io.github.huang404yan.platypus.core.platform.i18n.PlatformTextRegistry

/** 当前进程用的查询服务器状态文案；随 [PlatformTextRegistry] 的整份快照切换，默认中文。 */
object ServerPingTextProvider {
    val text: ServerPingText
        get() = PlatformTextRegistry.serverPing
}
