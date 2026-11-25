package io.github.huang404yan.platypus.core.contract.fs

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 契约层的纯路径函数。零 IO、零平台知识，所以全都直接跑。 */
class FsPathsTest {

    @Test
    fun `拼一段子路径`() {
        assertEquals("C:/game/mods", FsPath("C:/game").child("mods").text)
        assertEquals("C:/game/mods", FsPath("C:/game/").child("mods").text)
        assertEquals("/mods", FsPath("/").child("mods").text)
        assertEquals("C:/game", FsPath("C:/game").child("").text)
    }

    @Test
    fun `同目录的兄弟路径`() {
        assertEquals("C:/game/mods", FsPath("C:/game/config").sibling("mods")?.text)
        assertNull(FsPath("/").sibling("x"), "根目录没有上一级")
    }

    @Test
    fun `上一级到盘符为止`() {
        assertEquals("C:/a", FsPath("C:/a/b").parent?.text)
        assertEquals("C:/", FsPath("C:/a").parent?.text)
        assertEquals("/", FsPath("/a").parent?.text)
        assertNull(FsPath("/").parent)
        assertNull(FsPath("").parent)
    }

    @Test
    fun `取最后一段`() {
        assertEquals("b.jar", FsPath("C:/a/b.jar").name)
        assertEquals("", FsPath("C:/").name)
        assertEquals("a", FsPath("C:/a").name)
    }

    @Test
    fun `扩展名小写且不含点`() {
        assertEquals("jar", FsPath("C:/a/B.JAR").extension)
        assertEquals("", FsPath("C:/a/Makefile").extension)
        assertEquals("", FsPath("C:/a/.gitignore").extension, "隐藏文件不算有扩展名")
        assertEquals("", FsPath("C:/a/b.").extension)
    }

    @Test
    fun `归一化只合并斜杠和反斜杠，不碰点点`() {
        assertEquals("C:/a/b", FsPath("C:/a//b/").normalized().text)
        assertEquals("C:/a/b", FsPath("C:\\a\\b").normalized().text)
        assertEquals("/a/b", FsPath("//a///b").normalized().text)
        assertEquals("C:/a/../b", FsPath("C:/a/../b").normalized().text, "故意不折叠 ..")
    }

    @Test
    fun `算相对路径`() {
        assertEquals("mods/a.jar", FsPath("C:/game/mods/a.jar").relativeTo(FsPath("C:/game")))
        assertEquals("", FsPath("C:/game").relativeTo(FsPath("C:/game")), "就是自己时是空串")
        assertNull(FsPath("C:/other/a").relativeTo(FsPath("C:/game")))
    }

    @Test
    fun `相对路径不会把前缀相同当成在里头`() {
        assertNull(
            FsPath("C:/game2/a").relativeTo(FsPath("C:/game")),
            "C:/game2 不在 C:/game 里，只比字符串前缀会误判",
        )
    }

    @Test
    fun `在不在里头含相等`() {
        assertTrue(FsPath("C:/game/mods").isInside(FsPath("C:/game")))
        assertTrue(FsPath("C:/game").isInside(FsPath("C:/game")), "相等算在里面")
        assertFalse(FsPath("C:/game2").isInside(FsPath("C:/game")))
        assertFalse(FsPath("C:/other").isInside(FsPath("C:/game")))
    }

    @Test
    fun `大小写要不要忽略由调用方说`() {
        assertTrue(FsPath("C:/Game/A").isInside(FsPath("C:/game"), ignoreCase = true))
        assertFalse(FsPath("C:/Game/A").isInside(FsPath("C:/game"), ignoreCase = false))
        assertTrue(FsPath("C:/A").sameAs(FsPath("c:/a"), ignoreCase = true))
        assertFalse(FsPath("C:/A").sameAs(FsPath("c:/a"), ignoreCase = false))
    }

    @Test
    fun `zip 条目名挡掉越界`() {
        assertEquals("mods/a.jar", relativeOrNull("mods/a.jar"))
        assertEquals("mods/a.jar", relativeOrNull("\\mods\\a.jar"), "反斜杠统一成正斜杠")
        assertEquals("mods/a.jar", relativeOrNull("/mods//a.jar"), "去前导斜杠与空段")
        assertEquals("a.jar", relativeOrNull("./a.jar"), "当前目录段丢掉")
        assertNull(relativeOrNull("../etc/passwd"), "不许往上跑")
        assertNull(relativeOrNull("a/../../b"))
        assertNull(relativeOrNull("C:/windows/system32"), "带盘符的绝对路径一律拒")
        assertNull(relativeOrNull("   "))
        assertNull(relativeOrNull(""), "空的不算路径")
    }
}