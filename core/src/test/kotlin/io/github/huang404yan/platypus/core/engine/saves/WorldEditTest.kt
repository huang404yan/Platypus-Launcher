package io.github.huang404yan.platypus.core.engine.saves

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.nbt.Nbt
import io.github.huang404yan.platypus.core.engine.nbt.NbtTag
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.GZIPOutputStream
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 改存档元数据。
 *
 * 这里造的是真 NBT：写出去的文件得能被同一套 reader 读回来，而 [WorldEdit] 的
 * 核心承诺就是「改完游戏还能读」。拿假字节测不出这条。
 */
class WorldEditTest {
    private val base: FsPath = Files.createTempDirectory("platypus-world-edit-test").toFile().toFsPath()

    @AfterTest
    fun tearDown() {
        LocalFiles.deleteTree(base)
    }

    @Test
    fun `读出当前的世界设置`() {
        val world = world()
        writeLevel(world, standardData())
        val settings = WorldEdit.read(world)
        assertNotNull(settings)
        assertEquals("我的世界", settings.levelName)
        assertEquals(0, settings.gameType)
        assertEquals(2, settings.difficulty)
        assertFalse(settings.hardcore!!)
        assertFalse(settings.allowCommands!!)
    }

    @Test
    fun `改完能读回来`() {
        val world = world()
        writeLevel(world, standardData())
        val changed = WorldSettings(
            levelName = "第二个名字",
            gameType = 1,
            hardcore = true,
            difficulty = 3,
            allowCommands = true,
        )
        ok(WorldEdit.write(world, changed))
        val back = WorldEdit.read(world)
        assertNotNull(back)
        assertEquals("第二个名字", back.levelName)
        assertEquals(1, back.gameType)
        assertEquals(3, back.difficulty)
        assertTrue(back.hardcore!!)
        assertTrue(back.allowCommands!!)
    }

    @Test
    fun `没设的项原样留着`() {
        val world = world()
        writeLevel(world, standardData())
        ok(WorldEdit.write(world, WorldSettings(levelName = "只改名字")))
        val back = WorldEdit.read(world)
        assertNotNull(back)
        assertEquals("只改名字", back.levelName)
        assertEquals(0, back.gameType)
        assertEquals(2, back.difficulty)
        assertFalse(back.hardcore!!)
    }

    @Test
    fun `认不出的键原样带过去`() {
        val world = world()
        val data = standardData()
        data["ModThing"] = NbtTag.Text("留着")
        data["Nested"] = NbtTag.Compound(linkedMapOf("n" to NbtTag.Int(7)))
        writeLevel(world, data)
        ok(WorldEdit.write(world, WorldSettings(levelName = "改一下")))
        val root = Nbt.read(readBytes(world))
        val back = (root?.get("Data") as? NbtTag.Compound)
        assertNotNull(back)
        assertEquals("改一下", (back.entries["LevelName"] as? NbtTag.Text)?.value)
        assertEquals("留着", (back.entries["ModThing"] as? NbtTag.Text)?.value)
        assertEquals(7, ((back.entries["Nested"] as? NbtTag.Compound)?.entries?.get("n") as? NbtTag.Int)?.value)
    }

    @Test
    fun `世界名给空串不算改`() {
        val world = world()
        writeLevel(world, standardData())
        val before = readBytes(world)
        val result = WorldEdit.write(world, WorldSettings(levelName = "   "))
        assertIs<Outcome.Failed>(result)
        assertBytesEqual(before, readBytes(world))
    }

    @Test
    fun `什么都没设时拒绝且不动盘`() {
        val world = world()
        writeLevel(world, standardData())
        val before = readBytes(world)
        val result = WorldEdit.write(world, WorldSettings())
        assertIs<Outcome.Failed>(result)
        assertBytesEqual(before, readBytes(world))
    }

    @Test
    fun `游戏模式越界时拒绝`() {
        val world = world()
        writeLevel(world, standardData())
        val before = readBytes(world)
        val result = WorldEdit.write(world, WorldSettings(gameType = 9))
        assertIs<Outcome.Failed>(result)
        assertBytesEqual(before, readBytes(world))
    }

    @Test
    fun `难度越界时拒绝`() {
        val world = world()
        writeLevel(world, standardData())
        val before = readBytes(world)
        val result = WorldEdit.write(world, WorldSettings(difficulty = 5))
        assertIs<Outcome.Failed>(result)
        assertBytesEqual(before, readBytes(world))
    }

    @Test
    fun `没有 level dat 时拒绝`() {
        val world = world()
        val result = WorldEdit.write(world, WorldSettings(levelName = "x"))
        assertIs<Outcome.Failed>(result)
        assertFalse(LocalFiles.exists(world.child("level.dat")))
    }

    @Test
    fun `文件被写坏时拒绝且原文件一个字节都不动`() {
        val world = world()
        val broken = byteArrayOf(10, 0, 0, 1, 2, 3)
        LocalFiles.writeBytes(world.child(LevelDat.FILE_NAME), broken)
        val result = WorldEdit.write(world, WorldSettings(levelName = "改"))
        assertIs<Outcome.Failed>(result)
        assertBytesEqual(broken, readBytes(world))
    }

    @Test
    fun `第一次改会留下原文件的一份备份`() {
        val world = world()
        writeLevel(world, standardData())
        val before = readBytes(world)
        ok(WorldEdit.write(world, WorldSettings(levelName = "新的")))
        val backup = WorldEdit.backupOf(world).file
        assertTrue(LocalFiles.exists(backup))
        assertBytesEqual(before, bytesOf(backup))
    }

    @Test
    fun `已经有备份时不覆盖它`() {
        val world = world()
        writeLevel(world, standardData())
        val older = byteArrayOf(1, 2, 3, 4, 5)
        LocalFiles.writeBytes(WorldEdit.backupOf(world).file, older)
        ok(WorldEdit.write(world, WorldSettings(levelName = "第二版")))
        assertBytesEqual(older, bytesOf(WorldEdit.backupOf(world).file))
    }

    @Test
    fun `写出来的是 gzip`() {
        val world = world()
        writeLevel(world, standardData())
        ok(WorldEdit.write(world, WorldSettings(levelName = "压过的")))
        val bytes = readBytes(world)
        assertTrue(bytes.size > 2)
        assertEquals(0x1F.toByte(), bytes[0])
        assertEquals(0x8B.toByte(), bytes[1])
        // 同一份文件游戏与存档列表都要能读。
        assertEquals("压过的", LevelDat.read(world)?.levelName)
    }

    @Test
    fun `摘要把设了的项拼成一句话`() {
        val text = worldSettingsSummary(
            WorldSettings(levelName = "生存档", gameType = 0, difficulty = 2, hardcore = true),
        )
        assertEquals("生存档 · 生存 · 普通 · 硬核", text)
    }

    @Test
    fun `摘要遇到读不出的游戏模式时不编一个数出来`() {
        val text = worldSettingsSummary(WorldSettings(levelName = "只有名字"))
        assertEquals("只有名字 · 游戏模式未知", text)
    }

    @Test
    fun `难度与游戏模式的中文名越界返回 null`() {
        assertEquals("困难", difficultyText(3))
        assertNull(difficultyText(4))
        assertEquals("旁观", gameTypeText(3))
        assertNull(gameTypeText(-1))
    }

    // ---- 造数据 ----

    private fun world(): FsPath {
        val dir = base.child("world-" + System.nanoTime())
        LocalFiles.makeDirs(dir)
        return dir
    }

    private fun standardData(): LinkedHashMap<String, NbtTag> = linkedMapOf(
        "LevelName" to NbtTag.Text("我的世界"),
        "LastPlayed" to NbtTag.Long(1_700_000_000_000L),
        "GameType" to NbtTag.Int(0),
        "hardcore" to NbtTag.Byte(0.toByte()),
        "allowCommands" to NbtTag.Byte(0.toByte()),
        "Difficulty" to NbtTag.Byte(2.toByte()),
    )

    /** 造一份 level.dat：原版把所有东西包在根下面的 Data 一层，写的时候也照着包。 */
    private fun writeLevel(worldDir: FsPath, data: Map<String, NbtTag>) {
        val root = mapOf("Data" to NbtTag.Compound(data))
        LocalFiles.writeBytes(worldDir.child(LevelDat.FILE_NAME), gzip(Nbt.write(root)))
    }

    private fun gzip(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(bytes) }
        return out.toByteArray()
    }

    private fun readBytes(worldDir: FsPath): ByteArray = bytesOf(worldDir.child(LevelDat.FILE_NAME))

    private fun bytesOf(file: FsPath): ByteArray = when (val loaded = LocalFiles.readBytes(file)) {
        is Outcome.Ok -> loaded.value
        is Outcome.Failed -> throw AssertionError("读不出来：" + file.text)
        Outcome.Cancelled -> throw AssertionError("读被取消了")
    }

    private fun ok(result: Outcome<Unit>) {
        if (result is Outcome.Failed) throw AssertionError(result.reason.message)
        assertIs<Outcome.Ok<Unit>>(result)
    }

    private fun assertBytesEqual(expected: ByteArray, actual: ByteArray) {
        assertEquals(expected.size, actual.size, "字节数不一样")
        assertTrue(expected.contentEquals(actual), "字节内容不一样")
    }
}