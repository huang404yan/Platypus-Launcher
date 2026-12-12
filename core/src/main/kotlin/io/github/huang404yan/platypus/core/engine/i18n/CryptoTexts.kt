package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.crypto.CryptoText
import io.github.huang404yan.platypus.core.platform.crypto.CryptoTextProvider
import io.github.huang404yan.platypus.core.platform.crypto.EnUsCryptoText
import io.github.huang404yan.platypus.core.platform.crypto.ZhCnCryptoText

/** 把界面语言翻成本地加密要说的话。端上在语言生效处调用 [install]。 */
object CryptoTexts {

    fun of(language: LauncherLanguage): CryptoText = when (language) {
        LauncherLanguage.ZH_CN -> ZhCnCryptoText
        LauncherLanguage.EN_US -> EnUsCryptoText
    }

    fun install(language: LauncherLanguage) {
        CryptoTextProvider.install(of(language))
    }
}
