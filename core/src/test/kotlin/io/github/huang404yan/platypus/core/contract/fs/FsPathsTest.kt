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

    @Test
    fun `抹掉两侧空白与引号`() {
        assertEquals("C:/game/mods", parsePath("  \"C:/game/mods\"  ").text)
    }

    @Test
    fun `空串进来空串出去`() {
        assertEquals("", parsePath("   ").text)
    }

    @Test
    fun `带盘符的一律原样换分隔符`() {
        assertEquals("D:/mc/mods", parsePath("D:\\mc\\mods", FsPath("C:/elsewhere"), "C:/", onWindows = true).text)
    }

    @Test
    fun `相对路径接到工作目录下面`() {
        assertEquals("C:/elsewhere/mods", parsePath("mods", FsPath("C:/elsewhere"), "C:/", onWindows = true).text)
        // 工作目录末尾带斜杠时不会拼出双斜杠
        assertEquals("C:/elsewhere/mods", parsePath("mods", FsPath("C:/elsewhere/"), "C:/", onWindows = true).text)
    }

    @Test
    fun `没有工作目录时相对路径补上盘根`() {
        // 与 java.io.File("mods").absolutePath 的语义对齐：相对名字也是绝对的
        assertEquals("C:/mods", parsePath("mods", FsPath(""), "C:/", onWindows = true).text)
        // POSIX 上没有盘根这回事，原样留着
        assertEquals("mods", parsePath("mods", FsPath(""), "", onWindows = false).text)
    }

    @Test
    fun `只有盘根的写法在 Windows 上补盘符`() {
        // File("/mc").absolutePath 在 Windows 上是 C:\mc；这里必须与之一致，
        // 否则 /mc/x 与 C:/mc/x 在纯字符串比较里就是两个地方
        assertEquals("C:/mc", parsePath("/mc", FsPath(""), "C:/", onWindows = true).text)
        assertEquals("C:/mc/versions/1.20.1", parsePath("/mc/versions/1.20.1", FsPath(""), "C:/", onWindows = true).text)
    }

    @Test
    fun `没有盘根时只有盘根的写法原样留下`() {
        assertEquals("/mc", parsePath("/mc", FsPath(""), "", onWindows = true).text)
    }

    @Test
    fun `POSIX 上盘根写法就是绝对路径`() {
        assertEquals("/mc/mods", parsePath("/mc/mods", FsPath("/home/x"), "C:/", onWindows = false).text)
    }

    @Test
    fun `盘根参数形状不对时不拼出怪路径`() {
        // 传 "C" 或 "CD:" 这种当没传
        assertEquals("/mc", parsePath("/mc", FsPath(""), "C", onWindows = true).text)
        assertEquals("/mc", parsePath("/mc", FsPath(""), "CD:", onWindows = true).text)
    }

    @Test
    fun `不折点点`() {
        assertEquals("C:/mc/../x", parsePath("C:/mc/../x", onWindows = true).text)
    }

}