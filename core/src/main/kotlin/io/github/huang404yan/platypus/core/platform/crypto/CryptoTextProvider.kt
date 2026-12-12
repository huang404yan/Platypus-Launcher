package io.github.huang404yan.platypus.core.platform.crypto

import io.github.huang404yan.platypus.core.contract.crypto.CryptoText

/**
 * 当前该用哪一份 [CryptoText]。
 *
 * 为什么不把它做成 [LocalSecrets] 的参数：[LocalSecrets] 是 object，调用方是
 * engine 的 `AccountStore`，那里拿不到界面语言（语言是端上的设置）。端上装语言处调用 [install]。
 */
object CryptoTextProvider {

    @Volatile
    private var current: CryptoText? = null

    val text: CryptoText
        get() = current ?: ZhCnCryptoText

    fun install(text: CryptoText) {
        current = text
    }
}
