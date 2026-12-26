package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.process.ProcessText
import io.github.huang404yan.platypus.core.platform.process.EnUsProcessText
import io.github.huang404yan.platypus.core.platform.process.ZhCnProcessText

/** 语言 → 起外部进程文案；安装由 [LocalizedPlatformTexts] 统一完成。 */
object ProcessTexts {

    fun of(language: LauncherLanguage): ProcessText = when (language) {
        LauncherLanguage.ZH_CN -> ZhCnProcessText
        LauncherLanguage.EN_US -> EnUsProcessText
    }
}
