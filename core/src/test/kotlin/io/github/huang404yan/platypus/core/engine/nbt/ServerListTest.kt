package io.github.huang404yan.platypus.core.engine.nbt

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ServerListTest {

    private val root: File = Files.createTempDirectory("platypus-servers").toFile()
    private val gameDir = FsPath(root.absolutePath)

    @AfterTest
    fun cleanup() {
        root.deleteRecursively()
    }

    private fun writeRaw(name: String, bytes: ByteArray) {
        File(root, name).writeBytes(bytes)
    }

    @Test
    fun missingFileIsAnEmptyListNotAFailure() {
        val loaded = ServerListFile.read(gameDir)
        assertIs<Outcome.Ok<ServerList>>(loaded)
        assertTrue(loaded.value.isEmpty)
    }

    @Test
    fun emptyDirectoryIsAnEmptyList() {
        LocalFiles.isDirectory(gameDir)
        assertTrue(ServerListFile.read(gameDir).let { it is Outcome.Ok && it.value.isEmpty })
    }

    @Test
    fun garbageFileIsAFailureWithAStage() {
        writeRaw(ServerListFile.FILE_NAME, byteArrayOf(1, 2, 3, 4, 5))
        val loaded = ServerListFile.read(gameDir)
        assertIs<Outcome.Failed>(loaded)
        assertEquals(STAGE_READ_SERVERS, loaded.reason.stage)
        assertTrue(loaded.reason.hint!!.isNotBlank())
    }

    @Test
    fun parseReadsNameAndIp() {
        val rootTag = ServerListFile.toTag(listOf(ServerListEntry(name = "朋友的服", ip = "play.example.com:25566"))).entries
        val parsed = ServerListFile.parse(rootTag)
        assertEquals(1, parsed.size)
        assertEquals("朋友的服", parsed[0].name)
        assertEquals("play.example.com:25566", parsed[0].ip)
    }

    @Test
    fun parseSkipsEntriesWithoutAnAddress() {
        val items = NbtTag.Items(
            Nbt.TAG_COMPOUND,
            listOf(
                NbtTag.Compound(linkedMapOf("name" to NbtTag.Text("没地址"), "ip" to NbtTag.Text(""))),
                NbtTag.Compound(linkedMapOf("name" to NbtTag.Text("正常"), "ip" to NbtTag.Text("a.b:25565"))),
            ),
        )
        val parsed = ServerListFile.parse(linkedMapOf("servers" to items))
        assertEquals(1, parsed.size)
        assertEquals("正常", parsed[0].name)
    }

    @Test
    fun parseToleratesMissingOptionalFields() {
        val items = NbtTag.Items(
            Nbt.TAG_COMPOUND,
            listOf(NbtTag.Compound(linkedMapOf("ip" to NbtTag.Text("a.b:25565")))),
        )
        val parsed = ServerListFile.parse(linkedMapOf("servers" to items))
        assertEquals(1, parsed.size)
        assertEquals("", parsed[0].name)
        assertEquals(0, parsed[0].acceptTextures)
    }

    @Test
    fun parseOfSomethingElseIsEmpty() {
        assertEquals(emptyList(), ServerListFile.parse(linkedMapOf("servers" to NbtTag.Text("不是列表"))))
        assertEquals(emptyList(), ServerListFile.parse(emptyMap()))
    }

    @Test
    fun writeThenReadGivesBackTheSameList() {
        val servers = listOf(
            ServerListEntry(name = "一号", ip = "one.example.com:25565"),
            ServerListEntry(name = "二号", ip = "two.example.com:25566", acceptTextures = 1),
        )
        val written = ServerListFile.write(gameDir, servers)
        assertIs<Outcome.Ok<FsPath>>(written)
        assertTrue(File(root, ServerListFile.FILE_NAME).isFile)
        val loaded = ServerListFile.read(gameDir)
        assertIs<Outcome.Ok<ServerList>>(loaded)
        assertEquals(servers, loaded.value.servers)
    }

    @Test
    fun writeKeepsOneBackupOfTheOldFile() {
        val first = listOf(ServerListEntry(name = "老的", ip = "old.example.com:25565"))
        ServerListFile.write(gameDir, first)
        val second = listOf(ServerListEntry(name = "新的", ip = "new.example.com:25565"))
        ServerListFile.write(gameDir, second)
        val backup = File(root, ServerListFile.BACKUP_NAME)
        assertTrue(backup.isFile)
        val restored = Nbt.read(backup.readBytes())!!
        val parsed = ServerListFile.parse(restored)
        assertEquals(1, parsed.size)
        assertEquals("老的", parsed[0].name)
    }

    @Test
    fun writeIntoAMissingDirectoryFails() {
        val missing = FsPath(root.absolutePath).child("nope")
        val written = ServerListFile.write(missing, listOf(ServerListEntry("x", "y:25565")))
        assertIs<Outcome.Failed>(written)
        assertEquals(STAGE_WRITE_SERVERS, written.reason.stage)
    }

    @Test
    fun writingAnEmptyListIsAllowed() {
        ServerListFile.write(gameDir, listOf(ServerListEntry("a", "b:25565")))
        val cleared = ServerListFile.write(gameDir, emptyList())
        assertIs<Outcome.Ok<FsPath>>(cleared)
        val loaded = ServerListFile.read(gameDir)
        assertIs<Outcome.Ok<ServerList>>(loaded)
        assertTrue(loaded.value.isEmpty)
    }

    @Test
    fun labelFallsBackToTheAddress() {
        assertEquals("a.b:25565", ServerListEntry(name = "", ip = "a.b:25565").label)
        assertEquals("名字", ServerListEntry(name = "名字", ip = "a.b:25565").label)
    }

    @Test
    fun duplicateNamesAreListedOnce() {
        val list = ServerList(
            listOf(
                ServerListEntry("同名", "a:25565"),
                ServerListEntry("同名", "b:25565"),
                ServerListEntry("独苗", "c:25565"),
                ServerListEntry("", "d:25565"),
                ServerListEntry("", "e:25565"),
            ),
        )
        assertEquals(listOf("同名"), list.duplicateNames())
    }

    @Test
    fun gzipWrappedFilesAreReadToo() {
        val bytes = Nbt.write(ServerListFile.toTag(listOf(ServerListEntry("压过", "g.example.com:25565"))).entries)
        val out = java.io.ByteArrayOutputStream()
        java.util.zip.GZIPOutputStream(out).use { it.write(bytes) }
        writeRaw(ServerListFile.FILE_NAME, out.toByteArray())
        val loaded = ServerListFile.read(gameDir)
        assertIs<Outcome.Ok<ServerList>>(loaded)
        assertEquals("压过", loaded.value.servers[0].name)
    }

    @Test
    fun aTruncatedFileDoesNotBlowUp() {
        val bytes = Nbt.write(ServerListFile.toTag(listOf(ServerListEntry("半截", "h.example.com:25565"))).entries)
        writeRaw(ServerListFile.FILE_NAME, bytes.copyOf(bytes.size / 2))
        val loaded = ServerListFile.read(gameDir)
        assertFalse(loaded is Outcome.Ok)
    }
}
