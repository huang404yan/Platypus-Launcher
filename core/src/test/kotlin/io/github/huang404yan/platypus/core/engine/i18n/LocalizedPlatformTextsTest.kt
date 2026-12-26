package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.platform.crypto.CryptoTextProvider
import io.github.huang404yan.platypus.core.platform.crypto.EnUsCryptoText
import io.github.huang404yan.platypus.core.platform.crypto.ZhCnCryptoText
import io.github.huang404yan.platypus.core.platform.fs.EnUsLocalFilesText
import io.github.huang404yan.platypus.core.platform.fs.FileTextProvider
import io.github.huang404yan.platypus.core.platform.fs.ZhCnLocalFilesText
import io.github.huang404yan.platypus.core.platform.http.EnUsHttpText
import io.github.huang404yan.platypus.core.platform.http.HttpTextProvider
import io.github.huang404yan.platypus.core.platform.http.ZhCnHttpText
import io.github.huang404yan.platypus.core.platform.net.EnUsNetworkProbeText
import io.github.huang404yan.platypus.core.platform.net.EnUsServerPingText
import io.github.huang404yan.platypus.core.platform.net.NetworkProbeTextProvider
import io.github.huang404yan.platypus.core.platform.net.ServerPingTextProvider
import io.github.huang404yan.platypus.core.platform.net.ZhCnNetworkProbeText
import io.github.huang404yan.platypus.core.platform.net.ZhCnServerPingText
import io.github.huang404yan.platypus.core.platform.process.EnUsProcessText
import io.github.huang404yan.platypus.core.platform.process.ProcessTextProvider
import io.github.huang404yan.platypus.core.platform.process.ZhCnProcessText
import io.github.huang404yan.platypus.core.platform.system.EnUsShellText
import io.github.huang404yan.platypus.core.platform.system.ShellTextProvider
import io.github.huang404yan.platypus.core.platform.system.ZhCnShellText
import kotlin.test.Test
import kotlin.test.assertEquals

class LocalizedPlatformTextsTest {

    @Test
    fun 一次安装让七份平台文案一起切换() {
        try {
            LocalizedPlatformTexts.install(LauncherLanguage.EN_US)
            assertEquals(EnUsLocalFilesText, FileTextProvider.text)
            assertEquals(EnUsServerPingText, ServerPingTextProvider.text)
            assertEquals(EnUsHttpText, HttpTextProvider.text)
            assertEquals(EnUsProcessText, ProcessTextProvider.text)
            assertEquals(EnUsNetworkProbeText, NetworkProbeTextProvider.text)
            assertEquals(EnUsCryptoText, CryptoTextProvider.text)
            assertEquals(EnUsShellText, ShellTextProvider.text)
        } finally {
            LocalizedPlatformTexts.install(LauncherLanguage.ZH_CN)
        }
        assertEquals(ZhCnLocalFilesText, FileTextProvider.text)
        assertEquals(ZhCnServerPingText, ServerPingTextProvider.text)
        assertEquals(ZhCnHttpText, HttpTextProvider.text)
        assertEquals(ZhCnProcessText, ProcessTextProvider.text)
        assertEquals(ZhCnNetworkProbeText, NetworkProbeTextProvider.text)
        assertEquals(ZhCnCryptoText, CryptoTextProvider.text)
        assertEquals(ZhCnShellText, ShellTextProvider.text)
    }
}
