package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.process.ProcessText
import io.github.huang404yan.platypus.core.platform.process.EnUsProcessText
import io.github.huang404yan.platypus.core.platform.process.ProcessTextProvider
import io.github.huang404yan.platypus.core.platform.process.ZhCnProcessText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ProcessTextsTest {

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

    private fun texts(text: ProcessText): Map<String, String> =
        ProcessText::class.java.declaredMethods
            .filter { it.returnType == String::class.java }
            .associate { m -> m.name to (m.invoke(text, *argsOf(m)) as String) }

    @Test
    fun 外部程序的每一句两语都有且互不相同() {
        val zh = texts(ZhCnProcessText)
        val en = texts(EnUsProcessText)

        assertEquals(zh.keys, en.keys, "两份实现的成员对不上")
        assertEquals(11, zh.size, "接口成员数变了，测试要跟着改")

        zh.forEach { (name, value) ->
            assertTrue(value.isNotBlank(), "中文的 " + name + " 是空的")
            val other = en.getValue(name)
            assertTrue(other.isNotBlank(), "英文的 " + name + " 是空的")
            assertNotEquals(value, other, name + " 两种语言写成了同一句")
        }
    }

    @Test
    fun 带参的那些句子把参数放进了正文() {
        val withArgs = ProcessText::class.java.declaredMethods
            .filter { it.returnType == String::class.java && it.parameterCount > 0 }
        assertEquals(5, withArgs.size, "带参的句子数变了，测试要跟着改")

        withArgs.forEach { m ->
            listOf(ZhCnProcessText, EnUsProcessText).forEach { impl ->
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
            assertEquals(EnUsProcessText, ProcessTextProvider.text)
            assertEquals(EnUsProcessText, ProcessTexts.of(LauncherLanguage.EN_US))
            assertEquals(ZhCnProcessText, ProcessTexts.of(LauncherLanguage.ZH_CN))
        } finally {
            // provider 是进程级单例，测完必须放回中文，否则同一次 JVM 里后面的用例看到的是英文。
            LocalizedPlatformTexts.install(LauncherLanguage.ZH_CN)
        }
        assertEquals(ZhCnProcessText, ProcessTextProvider.text)
    }
}
