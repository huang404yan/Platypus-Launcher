package io.github.huang404yan.platypus.core.platform.fs

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PathCompareTest {

    private fun tempDir(): File = Files.createTempDirectory("platypus-path-test").toFile()

    @Test
    fun `自己算在自己里面`() {
        val root = tempDir()
        assertTrue(PathCompare.isInside(root, root))
    }

    @Test
    fun `子目录算在里面，兄弟目录不算`() {
        val root = tempDir()
        val inside = File(root, "a/b").apply { mkdirs() }
        val sibling = File(root.parentFile, root.name + "2").apply { mkdirs() }
        try {
            assertTrue(PathCompare.isInside(inside, root))
            assertFalse(PathCompare.isInside(sibling, root))
        } finally {
            sibling.deleteRecursively()
            root.deleteRecursively()
        }
    }

    @Test
    fun `点点绕出去的要被拦下`() {
        val root = tempDir()
        val outside = File(root, "../escaped.txt")
        try {
            assertFalse(PathCompare.isInside(outside, root))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `路径里带点点但仍在里面的放行`() {
        val root = tempDir()
        val tricky = File(root, "a/../b.txt")
        try {
            assertTrue(PathCompare.isInside(tricky, root))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `大小写按参数走`() {
        val root = File("C:/NoSuchPlatypusGame")
        val child = File("C:/nosuchplatypusgame/Mods")
        assertTrue(PathCompare.isInside(child, root, ignoreCase = true))
        assertFalse(PathCompare.isInside(child, root, ignoreCase = false))
    }

    @Test
    fun `同一个路径只在忽略大小写时相等`() {
        val a = File("C:/Game/mods")
        val b = File("C:/Game/Mods")
        assertTrue(PathCompare.sameAs(a, b, ignoreCase = true))
        assertFalse(PathCompare.sameAs(a, b, ignoreCase = false))
    }

    @Test
    fun `相对路径给自己是空串，给子项是斜杠分隔的余下部分`() {
        val root = tempDir()
        val child = File(root, "a/b.txt").apply { parentFile.mkdirs(); writeText("x") }
        try {
            assertEquals("", PathCompare.relativeText(root, root))
            assertEquals("a/b.txt", PathCompare.relativeText(root, child))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `不在里面的相对路径给 null`() {
        val root = tempDir()
        val outside = File(root, "../elsewhere.txt")
        try {
            assertNull(PathCompare.relativeText(root, outside))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `解析后的文本一律用正斜杠`() {
        val root = tempDir()
        val child = File(root, "a/b.txt")
        try {
            val text = PathCompare.resolvedText(child)
            assertFalse(text.contains('\\'), "不该出现反斜杠：" + text)
            assertTrue(text.endsWith("a/b.txt"), text)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `不存在的路径也能解析成一条绝对路径`() {
        val root = tempDir()
        val missing = File(root, "never-created/deep/file.txt")
        try {
            val resolved = PathCompare.resolve(missing)
            assertTrue(resolved.isAbsolute)
            assertTrue(PathCompare.isInside(resolved, root))
        } finally {
            root.deleteRecursively()
        }
    }

}
