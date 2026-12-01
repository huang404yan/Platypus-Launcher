package io.github.huang404yan.platypus.core.engine.i18n

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 文案表本身的两条底线。
 *
 * 这个文件故意不知道界面上有哪几页、哪几个二级项：它只保证「每一份实现都说得出话」
 * 与「两份实现真的不一样」。页面与键的对应关系在 ui 层的测试里核对。
 */
class UiStringsTest {

    @Test
    fun 每种语言拿到的是自己那份实现() {
        // 加第三种语言时，UiTexts.of 的 when 会逼着补一份实现，这条拦的是另一种错：
        // 两份枚举项都接到同一个 object 上（复制粘贴漏改），于是切语言什么都不变。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            assertTrue(strings === UiTexts.of(language), language.id + " 每次拿到的不是同一份")
        }
        val implementations = LauncherLanguage.entries.map { UiTexts.of(it) }.toSet()
        assertEquals(
            LauncherLanguage.entries.size,
            implementations.size,
            "有两种语言接到了同一份实现上",
        )
    }

    @Test
    fun 每个键在每种语言下都说得出话() {
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            UiText.entries.forEach { key ->
                val text = strings[key]
                // 穷尽 when 只保证「有分支」，拦不住写成空串。空串在界面上就是一片空白，
                // 比漏翻更难发现 —— 所以在这里拦。
                assertTrue(text.isNotBlank(), key.name + " 在 " + language.id + " 下是空的")
                assertEquals(text, text.trim(), key.name + " 在 " + language.id + " 下带了首尾空白")
            }
        }
    }

    @Test
    fun 两种语言确实不一样() {
        // 两套实现长得很像，最容易出的错是复制粘贴完忘了改。
        // 只挑纯功能词比对；页面名之类偶尔撞车（Launch / Launch）是正常的。
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val mustDiffer = listOf(
            UiText.PAGE_SETTINGS,
            UiText.PAGE_MORE,
            UiText.SUB_MODPACK,
            UiText.SUB_SETTINGS_OTHER,
            UiText.MODE_FULL,
            UiText.MODE_SIMPLE,
            UiText.LANGUAGE_TITLE,
            UiText.LANGUAGE_FOLLOW_SYSTEM,
            UiText.SHORTCUT_CLOSE_TOP,
        )
        mustDiffer.forEach { key ->
            assertTrue(zh[key] != en[key], key.name + " 两种语言写成了一样的字：" + zh[key])
        }
    }

    @Test
    fun 带参数的那句话两种语言都带得进页面名() {
        // goTo 是这一层唯一把变量拼进句子的地方。中文用「」，英文用 “”。
        // 钉住的是「拼得进去」，不是具体用哪种括号 —— 换括号不该红。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            val page = strings[UiText.PAGE_SETTINGS]
            val sentence = strings.goTo(page)
            assertTrue(sentence.contains(page), language.id + " 的 goTo 没带进页面名：" + sentence)
            assertTrue(sentence.length > page.length, language.id + " 的 goTo 只有页面名")
        }
    }
}
