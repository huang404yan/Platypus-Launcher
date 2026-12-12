package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.net.NetworkProbeText
import io.github.huang404yan.platypus.core.platform.net.EnUsNetworkProbeText
import io.github.huang404yan.platypus.core.platform.net.NetworkProbeTextProvider
import io.github.huang404yan.platypus.core.platform.net.ZhCnNetworkProbeText

/** 把界面语言翻成网络诊断要说的话。端上在语言生效处调用 [install]。 */
object NetworkProbeTexts {

    fun of(language: LauncherLanguage): NetworkProbeText = when (language) {
        LauncherLanguage.ZH_CN -> ZhCnNetworkProbeText
        LauncherLanguage.EN_US -> EnUsNetworkProbeText
    }

    fun install(language: LauncherLanguage) {
        NetworkProbeTextProvider.install(of(language))
    }
}
