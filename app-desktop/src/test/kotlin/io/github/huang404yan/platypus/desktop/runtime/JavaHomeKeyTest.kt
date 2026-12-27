package io.github.huang404yan.platypus.desktop.runtime

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** Java 检测去重键：快捷方式 / junction 指向同一份 JDK 时，两条路径必须归到同一个键。 */
class JavaHomeKeyTest {

    @Test
    fun `快捷方式与真路径解析后是同一个去重键`() {
        // 本机实测：D:\ruanjian\kaifa\java\25.0.5.0.3 是指向 yunxing 那份的 junction。
        val resolve: (String) -> String = { p ->
            if (p.replace('\\', '/').equals("D:/ruanjian/kaifa/java/25.0.5.0.3", ignoreCase = true)) {
                "D:\\ruanjian\\kaifa\\yunxing\\java\\25.0.5.0.3"
            } else {
                p
            }
        }
        val viaLink = javaHomeKey("D:/ruanjian/kaifa/java/25.0.5.0.3", "D:/ruanjian/kaifa/java/25.0.5.0.3/bin/java.exe", resolve)
        val real = javaHomeKey("D:\\ruanjian\\kaifa\\yunxing\\java\\25.0.5.0.3", "D:\\ruanjian\\kaifa\\yunxing\\java\\25.0.5.0.3\\bin\\java.exe", resolve)
        assertEquals(viaLink, real)
    }

    @Test
    fun `拿不到 java home 时用可执行文件的上两级`() {
        assertEquals("d:/x/jdk-17", javaHomeKey(null, "D:/x/jdk-17/bin/java.exe") { it })
    }

    @Test
    fun `两份不同的 JDK 不会被并成一条`() {
        val a = javaHomeKey("D:/x/jdk-17", "D:/x/jdk-17/bin/java.exe") { it }
        val b = javaHomeKey("D:/x/jdk-21", "D:/x/jdk-21/bin/java.exe") { it }
        assertNotEquals(a, b)
    }
}
