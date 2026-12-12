package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.http.HttpText
import io.github.huang404yan.platypus.core.platform.http.EnUsHttpText
import io.github.huang404yan.platypus.core.platform.http.HttpTextProvider
import io.github.huang404yan.platypus.core.platform.http.ZhCnHttpText

/** 把界面语言翻成网络层要说的话。端上在语言生效处调用 [install]。 */
object HttpTexts {

    fun of(language: LauncherLanguage): HttpText = when (language) {
        LauncherLanguage.ZH_CN -> ZhCnHttpText
        LauncherLanguage.EN_US -> EnUsHttpText
    }

    fun install(language: LauncherLanguage) {
        HttpTextProvider.install(of(language))
    }
}
