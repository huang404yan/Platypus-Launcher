package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.fs.LocalFilesText
import io.github.huang404yan.platypus.core.platform.fs.EnUsLocalFilesText
import io.github.huang404yan.platypus.core.platform.fs.FileTextProvider
import io.github.huang404yan.platypus.core.platform.fs.ZhCnLocalFilesText

/**
 * 语言 → 该用哪一份文件系统文案，以及把它装进 [FileTextProvider]。
 *
 * 为什么不跟 [UiTexts] 合成一个：这两份要装进 platform 层的 provider，
 * 而 platform 不能反向 import engine（见 docs/67）。端上只调 [install]，
 * 不直接碰 platform —— 端上认 core/platform 会被 checkPlatformAccess 拦下，
 * 而端上认 engine 一直合法。
 */
object FileTexts {

    fun of(language: LauncherLanguage): LocalFilesText = when (language) {
        LauncherLanguage.ZH_CN -> ZhCnLocalFilesText
        LauncherLanguage.EN_US -> EnUsLocalFilesText
    }

    /** 端上在语言生效处调一次；换语言时再调一次。 */
    fun install(language: LauncherLanguage) {
        FileTextProvider.install(of(language))
    }
}
