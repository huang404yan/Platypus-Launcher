package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.net.NetworkProbeText
import io.github.huang404yan.platypus.core.platform.net.EnUsNetworkProbeText
import io.github.huang404yan.platypus.core.platform.net.ZhCnNetworkProbeText

/** 语言 → 网络诊断文案；安装由 [LocalizedPlatformTexts] 统一完成。 */
object NetworkProbeTexts {

    fun of(language: LauncherLanguage): NetworkProbeText = when (language) {
        LauncherLanguage.ZH_CN -> ZhCnNetworkProbeText
        LauncherLanguage.EN_US -> EnUsNetworkProbeText
    }
}
