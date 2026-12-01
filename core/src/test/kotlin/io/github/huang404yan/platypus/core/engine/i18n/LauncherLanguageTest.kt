package io.github.huang404yan.platypus.core.engine.i18n

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 界面语言的解析。
 *
 * 这一层只干一件事：把「设置里存的那串字符串 + 这台机器说的是什么话」算成
 * 一个确定的 [LauncherLanguage]。它不碰界面、不读文件，所以能在这里直接测。
 */
class LauncherLanguageTest {

    @Test
    fun 空串表示跟随系统() {
        // 空串是「没选过」的存法。of() 必须说不知道，而不是替用户挑一种 ——
        // 设置页靠这个 null 把「跟随系统」那一格点亮。
        assertNull(LauncherLanguage.of(""))
        assertNull(LauncherLanguage.of("   "))
        assertEquals(LauncherLanguage.ZH_CN, LauncherLanguage.resolve("", Locale.forLanguageTag("zh-CN")))
        assertEquals(LauncherLanguage.EN_US, LauncherLanguage.resolve("  ", Locale.forLanguageTag("en-GB")))
    }

    @Test
    fun 认不出的值也走跟随系统() {
        // 认不出可能是以后版本写进去的、也可能是用户手改错了。
        // 不弹窗、不报错：退「跟随系统」至少界面还能看。
        assertNull(LauncherLanguage.of("xx_yy"))
        assertEquals(LauncherLanguage.ZH_CN, LauncherLanguage.resolve("xx_yy", Locale.forLanguageTag("zh-CN")))
        assertEquals(LauncherLanguage.EN_US, LauncherLanguage.resolve("xx_yy", Locale.forLanguageTag("de-DE")))
    }

    @Test
    fun 认得的值不看机器语言() {
        // 用户明确选过英文，机器是中文也得说英文。
        assertEquals(LauncherLanguage.EN_US, LauncherLanguage.resolve("en_us", Locale.forLanguageTag("zh-CN")))
        assertEquals(LauncherLanguage.ZH_CN, LauncherLanguage.resolve("zh_cn", Locale.forLanguageTag("en-US")))
    }

    @Test
    fun 大小写与空白被归一() {
        assertEquals(LauncherLanguage.EN_US, LauncherLanguage.of("  EN_US "))
        assertEquals(LauncherLanguage.ZH_CN, LauncherLanguage.of("Zh_cn"))
    }

    @Test
    fun 每个id都能读回自己() {
        // 枚举项改名或改 id 时，旧配置文件里那个值就再也读不回来了。
        LauncherLanguage.entries.forEach {
            assertEquals(it, LauncherLanguage.of(it.id), it.id + " 读不回自己")
        }
    }

    @Test
    fun 中文系统认成简体() {
        // 港澳台一律算简体：本批只有两种语言，把繁体用户推到英文更不友好。
        assertEquals(LauncherLanguage.ZH_CN, LauncherLanguage.systemDefault(Locale.forLanguageTag("zh-CN")))
        assertEquals(LauncherLanguage.ZH_CN, LauncherLanguage.systemDefault(Locale.forLanguageTag("zh")))
        assertEquals(LauncherLanguage.ZH_CN, LauncherLanguage.systemDefault(Locale.forLanguageTag("zh-TW")))
        assertEquals(LauncherLanguage.ZH_CN, LauncherLanguage.systemDefault(Locale.forLanguageTag("zh-HK")))
    }

    @Test
    fun 非中文系统退英文() {
        assertEquals(LauncherLanguage.EN_US, LauncherLanguage.systemDefault(Locale.forLanguageTag("en-US")))
        // 不认识的语言也退英文：英文对谁都是第二语言。
        assertEquals(LauncherLanguage.EN_US, LauncherLanguage.systemDefault(Locale.forLanguageTag("th-TH")))
        assertEquals(LauncherLanguage.EN_US, LauncherLanguage.systemDefault(Locale.forLanguageTag("ja-JP")))
        assertEquals(LauncherLanguage.EN_US, LauncherLanguage.FALLBACK)
    }

    @Test
    fun 每一项都有id和自己语言的名字() {
        LauncherLanguage.entries.forEach {
            assertTrue(it.id.isNotBlank(), "有语言没有 id")
            // label 用这种语言自己的写法：只读英文的人在中文列表里也要找得到自己那一项。
            assertTrue(it.label.isNotBlank(), it.id + " 没有名字")
        }
        val ids = LauncherLanguage.entries.map { it.id }
        assertEquals(ids.size, ids.toSet().size, "id 撞了：" + ids)
        assertEquals(LauncherLanguage.CHOICES, LauncherLanguage.entries)
    }

    @Test
    fun 与游戏语言是两个值域() {
        // 界面语言只认自己那几个 id。别人（比如 gameLanguage）的值不能不明不白地生效。
        assertNull(LauncherLanguage.of("ja_jp"))
        assertNull(LauncherLanguage.of("zh_tw"))
    }
}
