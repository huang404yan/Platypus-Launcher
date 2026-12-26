package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.system.ShellText
import io.github.huang404yan.platypus.core.platform.system.EnUsShellText
import io.github.huang404yan.platypus.core.platform.system.ZhCnShellText

/** 语言 → 系统外壳文案；安装由 [LocalizedPlatformTexts] 统一完成。 */
object ShellTexts {

    fun of(language: LauncherLanguage): ShellText = when (language) {
        LauncherLanguage.ZH_CN -> ZhCnShellText
        LauncherLanguage.EN_US -> EnUsShellText
    }
}
