package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.packs.PackKind
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * [LocalInstaller] 的单测。
 *
 * 这一层全是本地文件操作，一条网络都不碰，所以每个分支都能造出来：
 * 内容相同的同名文件、内容不同的同名文件、认不出的 .zip、普通压缩包里的 shaders/。
 */
class LocalInstallerTest {

    private lateinit var root: File
    private lateinit var instanceDir: File

    @BeforeTest
    fun setUp() {
        root = createTempDirectory("platypus-local-install-").toFile()
        instanceDir = File(root, "instance").apply { mkdirs() }
    }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    private val instancePath: FsPath get() = instanceDir.toFsPath()

    /** 在临时目录里写一个文件，返回它的 FsPath。 */
    private fun pick(name: String, body: String = "bytes-" + name): FsPath {
        val file = File(root, name)
        file.writeText(body)
        return file.toFsPath()
    }

    /** 造一个 zip：[entries] 是包内路径，空内容即可 —— 判断只看条目名。 */
    private fun zip(name: String, entries: List<String>): FsPath {
        val file = File(root, name)
        ZipOutputStream(file.outputStream()).use { out ->
            for (entry in entries) {
                out.putNextEntry(ZipEntry(entry))
                out.write("x".toByteArray())
                out.closeEntry()
            }
        }
        return file.toFsPath()
    }

    private fun ok(result: Outcome<LocalInstallResult>): LocalInstallResult =
        (result as? Outcome.Ok)?.value ?: fail("本该成功，实际是 " + result)

    @Test
    fun jarGoesIntoMods() = runBlocking {
        val jar = pick("sodium.jar", "sodium-bytes")
        val result = ok(LocalInstaller.install(instancePath, listOf(jar)))

        val placed = result.placed.single()
        assertEquals(LocalKind.MOD, placed.kind)
        assertTrue(placed.target.text.endsWith("/mods/sodium.jar"), placed.target.text)
        assertEquals("sodium-bytes", File(instanceDir, "mods/sodium.jar").readText())
    }

    @Test
    fun copyDoesNotRemoveTheOriginal() = runBlocking {
        val jar = pick("create.jar", "create-bytes")
        LocalInstaller.install(instancePath, listOf(jar))

        assertTrue(File(root, "create.jar").isFile, "源文件被搬走了，用户的下载目录会少一个文件")
        assertTrue(File(instanceDir, "mods/create.jar").isFile)
    }

    @Test
    fun sameNameAndSameContentCountsAsAlreadyThere() = runBlocking {
        val jar = pick("jei.jar", "same-bytes")
        val mods = File(instanceDir, "mods").apply { mkdirs() }
        File(mods, "jei.jar").writeText("same-bytes")

        val result = ok(LocalInstaller.install(instancePath, listOf(jar)))
        assertEquals(1, result.alreadyThere.size)
        assertTrue(result.placed.isEmpty())
        assertTrue(result.ok, "内容一样的同名文件不该算拒绝")
    }

    @Test
    fun sameNameWithDifferentContentIsRejected() = runBlocking {
        val jar = pick("jei.jar", "new-bytes")
        val mods = File(instanceDir, "mods").apply { mkdirs() }
        File(mods, "jei.jar").writeText("old-bytes")

        val result = ok(LocalInstaller.install(instancePath, listOf(jar)))
        val rejected = result.rejected.single()
        assertTrue(rejected.reason.contains("同名"), rejected.reason)
        assertEquals("old-bytes", File(mods, "jei.jar").readText(), "旧文件被改掉了")
        assertEquals(1, mods.listFiles()?.size, "多造了一个改过名的文件")
    }

    @Test
    fun overwriteReplacesTheOldFile() = runBlocking {
        val jar = pick("jei.jar", "new-bytes")
        val mods = File(instanceDir, "mods").apply { mkdirs() }
        File(mods, "jei.jar").writeText("old-bytes")

        val result = ok(LocalInstaller.install(instancePath, listOf(jar), overwrite = true))
        assertEquals(1, result.placed.size)
        assertEquals("new-bytes", File(mods, "jei.jar").readText())
    }

    @Test
    fun zipWithShadersDirIsAShaderPack() = runBlocking {
        val file = zip("bsl.zip", listOf("shaders/", "shaders/composite.fsh", "shaders.properties"))
        val result = ok(LocalInstaller.install(instancePath, listOf(file)))
        assertEquals(LocalKind.SHADER, result.placed.single().kind)
        assertTrue(File(instanceDir, "shaderpacks/bsl.zip").isFile)
    }

    @Test
    fun zipWithOnlyPackMcmetaIsAResourcePack() = runBlocking {
        val file = zip("stay-true.zip", listOf("pack.mcmeta", "assets/minecraft/lang/zh_cn.json"))
        val result = ok(LocalInstaller.install(instancePath, listOf(file)))
        assertEquals(LocalKind.RESOURCE_PACK, result.placed.single().kind)
        assertTrue(File(instanceDir, "resourcepacks/stay-true.zip").isFile)
    }

    @Test
    fun zipWithPackMcmetaAndDataIsADatapack() = runBlocking {
        val file = zip("terralith.zip", listOf("pack.mcmeta", "data/terralith/worldgen/noise.json"))
        val result = ok(LocalInstaller.install(instancePath, listOf(file)))
        assertEquals(LocalKind.DATAPACK, result.placed.single().kind)
        assertTrue(File(instanceDir, "datapacks/terralith.zip").isFile)
    }

    @Test
    fun unrecognizedZipIsRejectedInsteadOfGuessed() = runBlocking {
        val file = zip("photos.zip", listOf("dcim/a.jpg"))
        val result = ok(LocalInstaller.install(instancePath, listOf(file)))
        assertTrue(result.placed.isEmpty())
        assertTrue(result.rejected.single().reason.contains("认不出"), result.rejected.single().reason)
    }

    @Test
    fun otherSuffixesAreRejected() = runBlocking {
        val txt = pick("readme.txt")
        val result = ok(LocalInstaller.install(instancePath, listOf(txt)))
        assertEquals(1, result.rejected.size)
        assertTrue(result.rejected.single().reason.contains("只能放"), result.rejected.single().reason)
    }

    @Test
    fun explicitKindWinsOverContentSniffing() = runBlocking {
        // 这个 zip 的内容看着像资源包，但用户在下拉里选的是「光影」
        val file = zip("maybe.zip", listOf("pack.mcmeta"))
        val result = ok(LocalInstaller.install(instancePath, listOf(file), kind = LocalKind.SHADER))
        assertEquals(LocalKind.SHADER, result.placed.single().kind)
        assertTrue(File(instanceDir, "shaderpacks/maybe.zip").isFile)
    }

    @Test
    fun explicitKindWithWrongSuffixIsRejected() = runBlocking {
        val jar = pick("x.jar")
        val result = ok(LocalInstaller.install(instancePath, listOf(jar), kind = LocalKind.RESOURCE_PACK))
        assertEquals(1, result.rejected.size)
    }

    @Test
    fun missingFileIsRejectedNotReportedAsDone() = runBlocking {
        val gone = File(root, "not-here.jar").toFsPath()
        val result = ok(LocalInstaller.install(instancePath, listOf(gone)))
        assertEquals(1, result.rejected.size)
    }

    @Test
    fun oneBadFileDoesNotStopTheRest() = runBlocking {
        val good = pick("good.jar", "good")
        val text = pick("bad.txt", "bad")
        val result = ok(LocalInstaller.install(instancePath, listOf(good, text)))
        assertEquals(1, result.placed.size)
        assertEquals(1, result.rejected.size)
        assertTrue(File(instanceDir, "mods/good.jar").isFile)
    }

    @Test
    fun emptyInputIsSuccessNotFailure() = runBlocking {
        val result = ok(LocalInstaller.install(instancePath, emptyList()))
        assertTrue(result.results.isEmpty())
        assertTrue(result.ok)
    }

    @Test
    fun kindByNameOnlySaysJarOrZip() {
        assertEquals(LocalKind.MOD, LocalInstaller.kindByName("a.jar"))
        assertEquals(LocalKind.MOD, LocalInstaller.kindByName("a.JAR"))
        assertNotNull(LocalInstaller.kindByName("a.zip"))
        assertNull(LocalInstaller.kindByName("a.txt"))
    }

    @Test
    fun brokenZipBelongsToNoKind() {
        val fake = pick("broken.zip", "this is not a zip")
        assertNull(LocalInstaller.kindOf(fake))
    }

    @Test
    fun progressIsReportedOncePerFile() = runBlocking {
        val seen = mutableListOf<String>()
        LocalInstaller.install(instancePath, listOf(pick("a.jar"), pick("b.jar")), onProgress = { seen += it })
        assertEquals(listOf("a.jar", "b.jar"), seen)
    }

    @Test
    fun onlyAnImpossibleDirectoryFailsTheWholeRun() = runBlocking {
        // 让 mods/ 这个位置先有个同名文件，makeDirs 就建不出目录
        File(instanceDir, "mods").writeText("占用")
        val result = LocalInstaller.install(instancePath, listOf(pick("a.jar")))
        assertTrue(result is Outcome.Failed, "建不出目录该返回 Failed，实际是 " + result)
    }

    @Test
    fun directoriesAreTheOnesTheGameReads() {
        assertEquals("mods", LocalKind.MOD.dirName)
        assertEquals("shaderpacks", LocalKind.SHADER.dirName)
        assertEquals("resourcepacks", LocalKind.RESOURCE_PACK.dirName)
        assertEquals("datapacks", LocalKind.DATAPACK.dirName)
        assertTrue(LocalKind.MOD.dirOf(FsPath("/root/versions/v1")).text.endsWith("/mods"))
        assertEquals(PackKind.SHADER.dirName, LocalKind.SHADER.dirName)
    }

    @Test
    fun summarySaysWhereItWentAndWhatWasSkipped() = runBlocking {
        // 一个放进去、一个本来就在、一个拒绝，三种话都要出现在同一句里
        val jar = pick("a.jar")
        File(instanceDir, "mods").mkdirs()
        File(instanceDir, "mods/a.jar").writeText("bytes-a.jar")
        val txt = pick("b.txt")
        val result = LocalInstaller.install(instancePath, listOf(jar, txt))
        val report = (result as? Outcome.Ok)?.value ?: fail("这次不该整次失败")
        val text = report.summary()
        assertTrue(text.contains("本来就在"), "同内容的同名文件该说成「本来就在」：" + text)
        assertTrue(text.contains("b.txt"), "被拒绝的文件要出现在提示里：" + text)
        assertTrue(!text.contains("已放进"), "一个都没放进去时不该说「已放进」：" + text)
    }

    @Test
    fun emptySelectionDoesNotClaimSuccess() = runBlocking {
        val result = LocalInstaller.install(instancePath, emptyList())
        val report = (result as? Outcome.Ok)?.value ?: fail("空列表该返回 Ok")
        assertEquals("没有选文件。", report.summary())
    }

    @Test
    fun summaryShortensLongNameLists() = runBlocking {
        // 五个文件都放进去，名字列到「等 5 个」为止 —— 提示条放不下五个文件名
        val files = (1..5).map { pick("m" + it + ".jar") }
        val result = LocalInstaller.install(instancePath, files)
        val report = (result as? Outcome.Ok)?.value ?: fail("五个 jar 该都能装")
        val text = report.summary()
        assertTrue(text.contains("等 5 个"), "名字太多要收起来：" + text)
        assertEquals(5, report.placed.size)
    }
}
