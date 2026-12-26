package io.github.huang404yan.platypus.core.platform.crypto

import io.github.huang404yan.platypus.core.contract.crypto.CryptoText
import io.github.huang404yan.platypus.core.platform.i18n.PlatformTextRegistry

/** 当前进程用的本地加密文案；随 [PlatformTextRegistry] 的整份快照切换，默认中文。 */
object CryptoTextProvider {
    val text: CryptoText
        get() = PlatformTextRegistry.crypto
}
