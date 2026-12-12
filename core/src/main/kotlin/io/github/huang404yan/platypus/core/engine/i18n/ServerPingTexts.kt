package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.net.ServerPingText
import io.github.huang404yan.platypus.core.platform.net.EnUsServerPingText
import io.github.huang404yan.platypus.core.platform.net.ServerPingTextProvider
import io.github.huang404yan.platypus.core.platform.net.ZhCnServerPingText

/**
 * 语言 → 该用哪一份查服务器状态的话，以及把它装进 [ServerPingTextProvider]。
 *
 * 同 [FileTexts]：两份实现要装进 platform 层的 provider，而 platform 不能反向
 * import engine；端上只调 [install]，不直接碰 platform。
 */
object ServerPingTexts {

    fun of(language: LauncherLanguage): ServerPingText = when (language) {
        LauncherLanguage.ZH_CN -> ZhCnServerPingText
        LauncherLanguage.EN_US -> EnUsServerPingText
    }

    /** 端上在语言生效处调一次；换语言时再调一次。 */
    fun install(language: LauncherLanguage) {
        ServerPingTextProvider.install(of(language))
    }
}
