package io.github.huang404yan.platypus.core.engine.packs

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.io.path.createTempDirectory

class PackOrderTest {

    private fun tempDir(): FsPath = createTempDirectory("platypus-pack-order").toFile().toFsPath()

    private fun entry(fileName: String): PackEntry =
        PackEntry(fileName = fileName, path = fileName, sizeBytes = 1L)

    @Test
    fun keyOfUsesFilePrefix() {
        assertEquals("file/a.zip", PackOrder.keyOf("a.zip"))
    }

    @Test
    fun builtInKeysAreNotOurs() {
        assertTrue(PackOrder.isBuiltIn("vanilla"))
        assertTrue(PackOrder.isBuiltIn("mod_resources"))
        assertTrue(PackOrder.isBuiltIn("file/a.zip").not())
    }

    @Test
    fun parseListSplitsQuotedItems() {
        assertEquals(listOf("vanilla", "file/a.zip"), PackOrder.parseList("[\"vanilla\",\"file/a.zip\"]"))
    }

    @Test
    fun parseListKeepsCommaInsideQuotes() {
        assertEquals(listOf("file/a,b.zip"), PackOrder.parseList("[\"file/a,b.zip\"]"))
    }

    @Test
    fun parseListHandlesEmptyAndBrokenInput() {
        assertEquals(emptyList(), PackOrder.parseList("[]"))
        assertNull(PackOrder.parseList("[\"file/a.zip\""))
        assertNull(PackOrder.parseList("[] extra"))
        assertNull(PackOrder.parseList("[\"file/a.zip]"))
    }

    @Test
    fun renderListWritesGameShape() {
        assertEquals("[\"vanilla\",\"file/a.zip\"]", PackOrder.renderList(listOf("vanilla", "file/a.zip")))
        assertEquals("[]", PackOrder.renderList(emptyList()))
    }

    @Test
    fun keysInFindsLineIgnoringCase() {
        val lines = listOf("version:3955", "resourcePacks:[\"vanilla\"]", "lang:zh_cn")
        assertEquals(listOf("vanilla"), PackOrder.keysIn(lines))
        assertEquals(listOf("vanilla"), PackOrder.keysIn(listOf("ResourcePacks:[\"vanilla\"]")))
        assertNull(PackOrder.keysIn(lines, PackOrder.INCOMPATIBLE_KEY))
    }

    @Test
    fun replaceKeyKeepsOtherLinesInPlace() {
        val lines = listOf("version:3955", "lang:zh_cn", "resourcePacks:[\"vanilla\"]", "guiScale:2")
        val out = PackOrder.replaceKey(lines, PackOrder.KEY, "[\"vanilla\",\"file/a.zip\"]")
        assertEquals(
            listOf("version:3955", "lang:zh_cn", "[\"vanilla\",\"file/a.zip\"]".let { "resourcePacks:" + it }, "guiScale:2"),
            out,
        )
    }

    @Test
    fun replaceKeyAppendsWhenMissing() {
        val out = PackOrder.replaceKey(listOf("version:3955"), PackOrder.KEY, "[\"vanilla\"]")
        assertEquals(listOf("version:3955", "resourcePacks:[\"vanilla\"]"), out)
    }

    @Test
    fun replaceKeyDropsDuplicateLines() {
        val lines = listOf("resourcePacks:[\"a\"]", "resourcePacks:[\"b\"]")
        val out = PackOrder.replaceKey(lines, PackOrder.KEY, "[\"c\"]")
        assertEquals(listOf("resourcePacks:[\"c\"]"), out)
    }

    @Test
    fun sortPutsGameTailOnTop() {
        // 游戏数组是「先加载 → 后加载」，尾项优先级最高、在界面最上面
        val entries = listOf(entry("a.zip"), entry("b.zip"), entry("c.zip"))
        val sorted = PackOrder.sort(entries, listOf("file/a.zip", "file/b.zip", "file/c.zip"))
        assertEquals(listOf("c.zip", "b.zip", "a.zip"), sorted.map { it.fileName })
    }

    @Test
    fun sortKeepsUnknownFilesBelowByFileName() {
        val entries = listOf(entry("z.zip"), entry("a.zip"), entry("m.zip"))
        val sorted = PackOrder.sort(entries, listOf("file/z.zip"))
        assertEquals(listOf("z.zip", "a.zip", "m.zip"), sorted.map { it.fileName })
    }

    @Test
    fun sortWithoutKeysKeepsInputOrder() {
        val entries = listOf(entry("b.zip"), entry("a.zip"))
        assertEquals(entries, PackOrder.sort(entries, null))
    }

    @Test
    fun movePutsEntryAtTargetIndex() {
        val entries = listOf(entry("a.zip"), entry("b.zip"), entry("c.zip"))
        assertEquals(listOf("b.zip", "a.zip", "c.zip"), PackOrder.move(entries, 1, 0).map { it.fileName })
        assertEquals(listOf("b.zip", "c.zip", "a.zip"), PackOrder.move(entries, 0, 2).map { it.fileName })
    }

    @Test
    fun moveIgnoresNoopAndOutOfRange() {
        val entries = listOf(entry("a.zip"), entry("b.zip"))
        assertEquals(entries, PackOrder.move(entries, 0, 0))
        assertEquals(entries, PackOrder.move(entries, 0, 5))
        assertEquals(entries, PackOrder.move(entries, -1, 0))
    }

    @Test
    fun readKeysReturnsNullWhenFileMissing() {
        assertNull(PackOrder.readKeys(tempDir()))
    }

    @Test
    fun writePutsVanillaFirstAndReversesUiOrder() {
        val dir = tempDir()
        val file = PackOrder.fileOf(dir)
        LocalFiles.writeText(file, "version:3955\nresourcePacks:[\"vanilla\",\"file/a.zip\",\"file/b.zip\"]\n")
        // 界面从上到下 b、a → 游戏数组先加载 a 再 b
        val result = PackOrder.write(dir, listOf("file/b.zip", "file/a.zip"))
        assertTrue(result is Outcome.Ok)
        assertEquals(listOf("vanilla", "file/a.zip", "file/b.zip"), (result as Outcome.Ok).value)
        assertEquals(listOf("vanilla", "file/a.zip", "file/b.zip"), PackOrder.readKeys(dir))
    }

    @Test
    fun writeKeepsUnknownKeysAndOtherLines() {
        val dir = tempDir()
        val file = PackOrder.fileOf(dir)
        LocalFiles.writeText(file, "version:3955\nlang:zh_cn\nresourcePacks:[\"vanilla\",\"file/a.zip\"]\nguiScale:2\n")
        PackOrder.write(dir, listOf("file/a.zip"))
        val text = (LocalFiles.readText(file) as Outcome.Ok).value
        assertTrue(text.contains("lang:zh_cn"))
        assertTrue(text.contains("guiScale:2"))
        assertTrue(text.contains("version:3955"))
    }

    @Test
    fun writeAddsVanillaWhenFileHasNoLine() {
        val dir = tempDir()
        val result = PackOrder.write(dir, listOf("file/a.zip"))
        assertEquals(listOf("vanilla", "file/a.zip"), (result as Outcome.Ok).value)
    }

    @Test
    fun writeSkipsDiskWhenNothingChanged() {
        val dir = tempDir()
        val file = PackOrder.fileOf(dir)
        LocalFiles.writeText(file, "resourcePacks:[\"vanilla\",\"file/a.zip\"]\n")
        val before = (LocalFiles.readText(file) as Outcome.Ok).value
        val result = PackOrder.write(dir, listOf("file/a.zip"))
        assertTrue(result is Outcome.Ok)
        assertEquals(before, (LocalFiles.readText(file) as Outcome.Ok).value)
    }

    @Test
    fun writeReordersIncompatibleList() {
        val dir = tempDir()
        val file = PackOrder.fileOf(dir)
        LocalFiles.writeText(
            file,
            "resourcePacks:[\"vanilla\",\"file/a.zip\",\"file/b.zip\"]\n" +
                "incompatibleResourcePacks:[\"file/a.zip\",\"file/b.zip\"]\n",
        )
        // 界面从上到下 b、a → 写盘后游戏数组是 a 先加载、b 后加载；不兼容那一行跟着同一个顺序走
        PackOrder.write(dir, listOf("file/b.zip", "file/a.zip"))
        val lines = (LocalFiles.readText(file) as Outcome.Ok).value.lines()
        assertEquals(listOf("file/a.zip", "file/b.zip"), PackOrder.keysIn(lines, PackOrder.INCOMPATIBLE_KEY))
    }

    @Test
    fun writeIgnoresBuiltInKeysFromUi() {
        val dir = tempDir()
        val result = PackOrder.write(dir, listOf("vanilla", "file/a.zip"))
        assertEquals(listOf("vanilla", "file/a.zip"), (result as Outcome.Ok).value)
    }
}
