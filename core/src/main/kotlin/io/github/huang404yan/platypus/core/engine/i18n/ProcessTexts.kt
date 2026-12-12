package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.process.ProcessText
import io.github.huang404yan.platypus.core.platform.process.EnUsProcessText
import io.github.huang404yan.platypus.core.platform.process.ProcessTextProvider
import io.github.huang404yan.platypus.core.platform.process.ZhCnProcessText

/** 把界面语言翻成进程层要说的话。端上在语言生效处调用 [install]。 */
object ProcessTexts {

    fun of(language: LauncherLanguage): ProcessText = when (language) {
        LauncherLanguage.ZH_CN -> ZhCnProcessText
        LauncherLanguage.EN_US -> EnUsProcessText
    }

    fun install(language: LauncherLanguage) {
        ProcessTextProvider.install(of(language))
    }
}
