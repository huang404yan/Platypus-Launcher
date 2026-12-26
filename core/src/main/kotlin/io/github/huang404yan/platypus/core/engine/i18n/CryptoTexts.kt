package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.crypto.CryptoText
import io.github.huang404yan.platypus.core.platform.crypto.EnUsCryptoText
import io.github.huang404yan.platypus.core.platform.crypto.ZhCnCryptoText

/** 语言 → 本地加密文案；安装由 [LocalizedPlatformTexts] 统一完成。 */
object CryptoTexts {

    fun of(language: LauncherLanguage): CryptoText = when (language) {
        LauncherLanguage.ZH_CN -> ZhCnCryptoText
        LauncherLanguage.EN_US -> EnUsCryptoText
    }
}
