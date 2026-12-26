package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.net.ServerPingText
import io.github.huang404yan.platypus.core.platform.net.EnUsServerPingText
import io.github.huang404yan.platypus.core.platform.net.ServerPingTextProvider
import io.github.huang404yan.platypus.core.platform.net.ZhCnServerPingText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ServerPingTextsTest {

    /** 字符串参数一律填这个，好检查「参数真的进了句子」。 */
    private val marker = "MARKER"

    /** 数字参数填这个；句子里的数字只能靠它认。 */
    private val number = 7

    private fun argsOf(m: java.lang.reflect.Method): Array<Any?> = Array<Any?>(m.parameterCount) { i ->
        when (m.parameterTypes[i]) {
            java.lang.Integer.TYPE, java.lang.Integer::class.java -> number
            java.lang.Long.TYPE, java.lang.Long::class.java -> number.toLong()
            else -> marker
        }
    }

    private fun texts(text: ServerPingText): Map<String, String> =
        ServerPingText::class.java.declaredMethods
            .filter { it.returnType == String::class.java }
            .associate { m -> m.name to (m.invoke(text, *argsOf(m)) as String) }

    @Test
    fun 查服务器状态的每一句两语都有且互不相同() {
        val zh = texts(ZhCnServerPingText)
        val en = texts(EnUsServerPingText)

        assertEquals(zh.keys, en.keys, "两份实现的成员对不上")
        assertEquals(18, zh.size, "接口成员数变了，测试要跟着改")

        zh.forEach { (name, value) ->
            assertTrue(value.isNotBlank(), "中文的 " + name + " 是空的")
            val other = en.getValue(name)
            assertTrue(other.isNotBlank(), "英文的 " + name + " 是空的")
            assertNotEquals(value, other, name + " 两种语言写成了同一句")
        }
    }

    @Test
    fun 带参的那些句子把参数放进了正文() {
        val withArgs = ServerPingText::class.java.declaredMethods
            .filter { it.returnType == String::class.java && it.parameterCount > 0 }
        assertEquals(9, withArgs.size, "带参的句子数变了，测试要跟着改")

        withArgs.forEach { m ->
            listOf(ZhCnServerPingText, EnUsServerPingText).forEach { impl ->
                val sentence = m.invoke(impl, *argsOf(m)) as String
                m.parameterTypes.forEachIndexed { i, type ->
                    val expected = if (type == java.lang.String::class.java) marker else number.toString()
                    assertTrue(
                        sentence.contains(expected),
                        impl.javaClass.simpleName + " 的 " + m.name + " 没把第 " + (i + 1) + " 个参数放进句子：" + sentence,
                    )
                }
            }
        }
    }

    @Test
    fun 语言换到哪一份就装哪一份() {
        try {
            LocalizedPlatformTexts.install(LauncherLanguage.EN_US)
            assertEquals(EnUsServerPingText, ServerPingTextProvider.text)
            assertEquals(EnUsServerPingText, ServerPingTexts.of(LauncherLanguage.EN_US))
            assertEquals(ZhCnServerPingText, ServerPingTexts.of(LauncherLanguage.ZH_CN))
        } finally {
            // provider 是进程级单例，测完必须放回中文，否则同一次 JVM 里后面的用例看到的是英文。
            LocalizedPlatformTexts.install(LauncherLanguage.ZH_CN)
        }
        assertEquals(ZhCnServerPingText, ServerPingTextProvider.text)
    }
}
