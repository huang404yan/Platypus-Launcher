package io.github.huang404yan.platypus.core.engine.auth

import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import io.github.huang404yan.platypus.core.engine.i18n.UiTexts
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 身份标签：四处（两端顶栏/侧栏 + 两页账号页）共用同一套说法。
 *
 * 这里断言的重点不是措辞好不好听，而是三件会真的影响判断的事：
 * 种类必须写出来、离线要跟设置里的名字一致、外置登录不能丢服务器。
 */
class IdentityLabelTest {

    private fun microsoft(uuid: String = "00000000-0000-0000-0000-000000000001", name: String = "Steve") =
        StoredAccount(uuid = uuid, name = name, refreshToken = "rt")

    private fun yggdrasil(name: String = "Alex", server: String = "https://auth.example.com/api/yggdrasil") =
        StoredAccount(
            uuid = "00000000-0000-0000-0000-000000000002",
            name = name,
            refreshToken = "rt",
            kind = StoredAccount.KIND_YGGDRASIL,
            serverUrl = server,
        )

    @Test
    fun offlineUsesSettingsNameNotAFixedWord() {
        // 离线身份的名字是用户自己填的，顶栏不能只说「离线」——那等于不说。
        assertEquals("离线 · Dev", IdentityLabel.short(null, ""))
        assertEquals("离线 · Notch", IdentityLabel.short(null, "Notch"))
    }

    @Test
    fun blankOfflineNameFallsBackToTheSameDefaultAsLaunching() {
        // 与 AccountBootstrap.resolve 的兜底一致：它把空名字换成 DEFAULT_OFFLINE_USERNAME。
        // 不一致的话，顶栏说「（名字缺失）」而游戏里是 Dev。
        assertEquals(LauncherSettings.DEFAULT_OFFLINE_USERNAME, IdentityLabel.name(null, "   "))
        assertEquals("离线 · " + LauncherSettings.DEFAULT_OFFLINE_USERNAME, IdentityLabel.short(null, " "))
    }

    @Test
    fun kindIsAlwaysWrittenInShortLabel() {
        // 只写名字的话，同名的正版号与离线名看不出区别，而它们进正版服结果相反。
        assertTrue(IdentityLabel.short(microsoft(), "Dev").startsWith("正版"))
        assertTrue(IdentityLabel.short(yggdrasil(), "Dev").startsWith("外置"))
        assertTrue(IdentityLabel.short(null, "Dev").startsWith("离线"))
    }

    @Test
    fun microsoftAndExternalAreNotBothCalledAuthentic() {
        // 以前的账号页把外置登录也写成「正版账号」，与启动页的「正版 / 第三方」分格对不上。
        assertEquals("正版账号 Steve", IdentityLabel.current(microsoft(), "Dev"))
        assertTrue(IdentityLabel.current(yggdrasil(), "Dev").startsWith("外置登录账号 Alex"))
        assertEquals("离线模式（Dev）", IdentityLabel.current(null, "Dev"))
    }

    @Test
    fun externalAccountKeepsItsServerInTheFullLabel() {
        // 外置登录的重点就在「挂在哪个服」：两个同名账号属于不同服是完全不同的两条记录。
        val text = IdentityLabel.current(yggdrasil(server = "https://auth.example.com/api/yggdrasil"), "Dev")
        assertTrue(text.contains("auth.example.com"), text)
        assertTrue(IdentityLabel.detail(yggdrasil(), "Dev").contains("auth.example.com"))
    }

    @Test
    fun missingServerSaysSoInsteadOfShowingNothing() {
        val text = IdentityLabel.current(yggdrasil(server = ""), "Dev")
        assertTrue(text.contains("外置登录账号 Alex"), text)
        assertTrue(IdentityLabel.detail(yggdrasil(server = ""), "Dev").contains("地址缺失"))
    }

    @Test
    fun emptyNameDoesNotProduceAnEmptyLabel() {
        val unnamed = microsoft(name = "  ")
        assertTrue(IdentityLabel.short(unnamed, "Dev").contains("名字缺失"))
    }

    @Test
    fun offlineDetailExplainsWhereTheNameComesFrom() {
        val text = IdentityLabel.detail(null, "Dev")
        assertTrue(text.contains("离线"), text)
        assertTrue(text.contains("UUID"), text)
    }

    @Test
    fun everyLabelFollowsTheInterfaceLanguage() {
        // 这四处标签以前写死在 core 里，英文界面下顶栏仍然说「正版 · Steve」。
        // 现在每个入口都带 strings 默认参，页面把自己的那份传进来。
        val en = UiTexts.of(LauncherLanguage.EN_US)

        assertEquals("Offline · Dev", IdentityLabel.short(null, "Dev", en))
        assertEquals("Official · Steve", IdentityLabel.short(microsoft(), "Dev", en))
        assertEquals("External · Alex", IdentityLabel.short(yggdrasil(), "Dev", en))

        assertEquals("Offline mode (Dev)", IdentityLabel.current(null, "Dev", en))
        assertEquals("Official account Steve", IdentityLabel.current(microsoft(), "Dev", en))
        assertEquals(
            "External login account Alex (auth.example.com)",
            IdentityLabel.current(yggdrasil(), "Dev", en),
        )

        // 地址缺失那句也要能翻：它原本是 core 里的一句常量中文。
        assertTrue(
            IdentityLabel.detail(yggdrasil(server = ""), "Dev", en).contains("address is missing"),
            IdentityLabel.detail(yggdrasil(server = ""), "Dev", en),
        )
        // 名字缺失同理。
        assertTrue(
            IdentityLabel.short(microsoft(name = "  "), "Dev", en).contains("name missing"),
            IdentityLabel.short(microsoft(name = "  "), "Dev", en),
        )

        // 反过来：不传 strings 时按简中，安卓端与老调用点都走这条。
        assertEquals("离线 · Dev", IdentityLabel.short(null, "Dev"))
    }
}
