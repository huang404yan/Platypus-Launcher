package io.github.huang404yan.platypus.core.platform.http

import io.github.huang404yan.platypus.core.contract.http.HttpText
import io.github.huang404yan.platypus.core.platform.i18n.PlatformTextRegistry

/** 当前进程用的HTTP 请求文案；随 [PlatformTextRegistry] 的整份快照切换，默认中文。 */
object HttpTextProvider {
    val text: HttpText
        get() = PlatformTextRegistry.http
}
