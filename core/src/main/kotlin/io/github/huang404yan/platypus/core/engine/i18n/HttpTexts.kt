package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.http.HttpText
import io.github.huang404yan.platypus.core.platform.http.EnUsHttpText
import io.github.huang404yan.platypus.core.platform.http.ZhCnHttpText

/** 语言 → HTTP 请求文案；安装由 [LocalizedPlatformTexts] 统一完成。 */
object HttpTexts {

    fun of(language: LauncherLanguage): HttpText = when (language) {
        LauncherLanguage.ZH_CN -> ZhCnHttpText
        LauncherLanguage.EN_US -> EnUsHttpText
    }
}
