package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.fs.LocalFilesText
import io.github.huang404yan.platypus.core.platform.fs.EnUsLocalFilesText
import io.github.huang404yan.platypus.core.platform.fs.ZhCnLocalFilesText

/** 语言 → 文件系统文案；安装由 [LocalizedPlatformTexts] 统一完成。 */
object FileTexts {

    fun of(language: LauncherLanguage): LocalFilesText = when (language) {
        LauncherLanguage.ZH_CN -> ZhCnLocalFilesText
        LauncherLanguage.EN_US -> EnUsLocalFilesText
    }
}
