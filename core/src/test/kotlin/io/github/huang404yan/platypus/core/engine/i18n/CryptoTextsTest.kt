package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.crypto.CryptoText
import io.github.huang404yan.platypus.core.platform.crypto.CryptoTextProvider
import io.github.huang404yan.platypus.core.platform.crypto.EnUsCryptoText
import io.github.huang404yan.platypus.core.platform.crypto.ZhCnCryptoText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class CryptoTextsTest {

    private fun texts(text: CryptoText): Map<String, String> =
        CryptoText::class.java.declaredMethods
            .filter { it.returnType == String::class.java }
            .associate { m -> m.name to (m.invoke(text) as String) }

    @Test
    fun 本地加密的每一句两语都有且互不相同() {
        val zh = texts(ZhCnCryptoText)
        val en = texts(EnUsCryptoText)

        assertEquals(zh.keys, en.keys, "两份实现的成员对不上")
        assertEquals(4, zh.size, "接口成员数变了，测试要跟着改")

        zh.forEach { (name, value) ->
            assertTrue(value.isNotBlank(), "中文的 " + name + " 是空的")
            val other = en.getValue(name)
            assertTrue(other.isNotBlank(), "英文的 " + name + " 是空的")
            assertNotEquals(value, other, name + " 两种语言写成了同一句")
        }
    }

    @Test
    fun 这些话都没有参数() {
        val withArgs = CryptoText::class.java.declaredMethods
            .filter { it.returnType == String::class.java && it.parameterCount > 0 }
        assertEquals(0, withArgs.size, "有一句开始带参了，要补上「参数进了句子」的检查")
    }

    @Test
    fun 语言换到哪一份就装哪一份() {
        try {
            LocalizedPlatformTexts.install(LauncherLanguage.EN_US)
            assertEquals(EnUsCryptoText, CryptoTextProvider.text)
            assertEquals(EnUsCryptoText, CryptoTexts.of(LauncherLanguage.EN_US))
            assertEquals(ZhCnCryptoText, CryptoTexts.of(LauncherLanguage.ZH_CN))
        } finally {
            // provider 是进程级单例，测完必须放回中文，否则同一次 JVM 里后面的用例看到的是英文。
            LocalizedPlatformTexts.install(LauncherLanguage.ZH_CN)
        }
        assertEquals(ZhCnCryptoText, CryptoTextProvider.text)
    }
}
