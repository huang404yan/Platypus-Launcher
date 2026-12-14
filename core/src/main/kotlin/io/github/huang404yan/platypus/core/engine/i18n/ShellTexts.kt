package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.system.ShellText
import io.github.huang404yan.platypus.core.platform.system.EnUsShellText
import io.github.huang404yan.platypus.core.platform.system.ShellTextProvider
import io.github.huang404yan.platypus.core.platform.system.ZhCnShellText

/** 把界面语言翻成「交给系统去做」那一层要说的话。端上在语言生效处调用 [install]。 */
object ShellTexts {

    fun of(language: LauncherLanguage): ShellText = when (language) {
        LauncherLanguage.ZH_CN -> ZhCnShellText
        LauncherLanguage.EN_US -> EnUsShellText
    }

    fun install(language: LauncherLanguage) {
        ShellTextProvider.install(of(language))
    }
}
