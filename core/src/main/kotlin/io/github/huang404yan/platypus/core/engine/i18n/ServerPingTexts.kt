package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.net.ServerPingText
import io.github.huang404yan.platypus.core.platform.net.EnUsServerPingText
import io.github.huang404yan.platypus.core.platform.net.ZhCnServerPingText

/** 语言 → 查询服务器状态文案；安装由 [LocalizedPlatformTexts] 统一完成。 */
object ServerPingTexts {

    fun of(language: LauncherLanguage): ServerPingText = when (language) {
        LauncherLanguage.ZH_CN -> ZhCnServerPingText
        LauncherLanguage.EN_US -> EnUsServerPingText
    }
}
