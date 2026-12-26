package io.github.huang404yan.platypus.core.engine.i18n

import io.github.huang404yan.platypus.core.contract.fs.LocalFilesText
import io.github.huang404yan.platypus.core.platform.fs.EnUsLocalFilesText
import io.github.huang404yan.platypus.core.platform.fs.FileTextProvider
import io.github.huang404yan.platypus.core.platform.fs.ZhCnLocalFilesText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class FileTextsTest {

    /** 接口上每一个返回 String 的成员，参数一律填这个，好检查「参数真的进了句子」。 */
    private val marker = "MARKER"

    private fun texts(text: LocalFilesText): Map<String, String> =
        LocalFilesText::class.java.declaredMethods
            .filter { it.returnType == String::class.java }
            .associate { m ->
                val args = Array<Any?>(m.parameterCount) { marker }
                m.name to (m.invoke(text, *args) as String)
            }

    @Test
    fun 文件系统的每一句两语都有且互不相同() {
        val zh = texts(ZhCnLocalFilesText)
        val en = texts(EnUsLocalFilesText)

        assertEquals(zh.keys, en.keys, "两份实现的成员对不上")
        assertTrue(zh.size >= 50, "接口成员少得可疑：" + zh.size)

        zh.forEach { (name, value) ->
            assertTrue(value.isNotBlank(), "中文的 " + name + " 是空的")
            val other = en.getValue(name)
            assertTrue(other.isNotBlank(), "英文的 " + name + " 是空的")
            assertNotEquals(value, other, name + " 两种语言写成了同一句")
        }
    }

    @Test
    fun 带路径的那些句子把路径放进了正文() {
        val zh = texts(ZhCnLocalFilesText)
        val withArgs = LocalFilesText::class.java.declaredMethods
            .filter { it.returnType == String::class.java && it.parameterCount > 0 }
        assertTrue(withArgs.size >= 20, "带参的句子少得可疑：" + withArgs.size)

        withArgs.forEach { m ->
            val args = Array<Any?>(m.parameterCount) { marker }
            val sentence = m.invoke(ZhCnLocalFilesText, *args) as String
            assertTrue(sentence.contains(marker), m.name + " 没把参数放进句子：" + sentence)
            // 两个参数的（from → to）两个都得在。
            if (m.parameterCount == 2) {
                assertTrue(sentence.indexOf(marker) != sentence.lastIndexOf(marker), m.name + " 少了一个参数")
            }
        }
        assertTrue(zh.isNotEmpty())
    }

    @Test
    fun 语言换到哪一份就装哪一份() {
        try {
            LocalizedPlatformTexts.install(LauncherLanguage.EN_US)
            assertEquals(EnUsLocalFilesText, FileTextProvider.text)
            assertEquals(EnUsLocalFilesText, FileTexts.of(LauncherLanguage.EN_US))
            assertEquals(ZhCnLocalFilesText, FileTexts.of(LauncherLanguage.ZH_CN))
        } finally {
            // provider 是进程级单例，测完必须放回中文，否则同一次 JVM 里后面的用例看到的是英文。
            LocalizedPlatformTexts.install(LauncherLanguage.ZH_CN)
        }
        assertEquals(ZhCnLocalFilesText, FileTextProvider.text)
    }
}
