package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.platform.i18n.PlatformTextRegistry

/** 端上在语言生效处调 [install]：一次构造并替换整份平台文案快照。 */
object LocalizedPlatformTexts {

    fun install(language: LauncherLanguage) {
        PlatformTextRegistry.install(
            PlatformTextRegistry.Snapshot(
                files = FileTexts.of(language),
                serverPing = ServerPingTexts.of(language),
                http = HttpTexts.of(language),
                process = ProcessTexts.of(language),
                networkProbe = NetworkProbeTexts.of(language),
                crypto = CryptoTexts.of(language),
                shell = ShellTexts.of(language),
            ),
        )
    }
}
