package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.net.NetworkProbeText
import io.github.huang404yan.platypus.core.platform.net.EnUsNetworkProbeText
import io.github.huang404yan.platypus.core.platform.net.NetworkProbeTextProvider
import io.github.huang404yan.platypus.core.platform.net.ZhCnNetworkProbeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class NetworkProbeTextsTest {

    /** 字符串参数一律填这个，好检查「参数真的进了句子」。 */
    private val marker = "MARKER"

    private fun argsOf(m: java.lang.reflect.Method): Array<Any?> = Array<Any?>(m.parameterCount) { marker }

    private fun texts(text: NetworkProbeText): Map<String, String> =
        NetworkProbeText::class.java.declaredMethods
            .filter { it.returnType == String::class.java }
            .associate { m -> m.name to (m.invoke(text, *argsOf(m)) as String) }

    @Test
    fun 网络诊断的每一句两语都有且互不相同() {
        val zh = texts(ZhCnNetworkProbeText)
        val en = texts(EnUsNetworkProbeText)

        assertEquals(zh.keys, en.keys, "两份实现的成员对不上")
        assertEquals(8, zh.size, "接口成员数变了，测试要跟着改")

        zh.forEach { (name, value) ->
            assertTrue(value.isNotBlank(), "中文的 " + name + " 是空的")
            val other = en.getValue(name)
            assertTrue(other.isNotBlank(), "英文的 " + name + " 是空的")
            assertNotEquals(value, other, name + " 两种语言写成了同一句")
        }
    }

    @Test
    fun 带参的那些句子把参数放进了正文() {
        val withArgs = NetworkProbeText::class.java.declaredMethods
            .filter { it.returnType == String::class.java && it.parameterCount > 0 }
        assertEquals(2, withArgs.size, "带参的句子数变了，测试要跟着改")

        withArgs.forEach { m ->
            listOf(ZhCnNetworkProbeText, EnUsNetworkProbeText).forEach { impl ->
                val sentence = m.invoke(impl, *argsOf(m)) as String
                m.parameterTypes.forEachIndexed { i, _ ->
                    assertTrue(
                        sentence.contains(marker),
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
            assertEquals(EnUsNetworkProbeText, NetworkProbeTextProvider.text)
            assertEquals(EnUsNetworkProbeText, NetworkProbeTexts.of(LauncherLanguage.EN_US))
            assertEquals(ZhCnNetworkProbeText, NetworkProbeTexts.of(LauncherLanguage.ZH_CN))
        } finally {
            // provider 是进程级单例，测完必须放回中文，否则同一次 JVM 里后面的用例看到的是英文。
            LocalizedPlatformTexts.install(LauncherLanguage.ZH_CN)
        }
        assertEquals(ZhCnNetworkProbeText, NetworkProbeTextProvider.text)
    }
}
