package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.launch.VersionResolver
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 版本 json 落到 versions/<id>/<id>.json。
 *
 * 落盘路径必须与 [VersionResolver.jsonFile] 一模一样：对不上时用户看到的是
 * 「下完了但列表里没有」，而这一步本身不报错，最难查。
 */
class VersionJsonWriterTest {

    private val root: FsPath = Files.createTempDirectory("platypus-versionjson").toFile().toFsPath()

    @AfterTest
    fun cleanup() {
        LocalFiles.deleteTree(root)
    }

    @Test
    fun `空版本号直接失败，并说清卡在哪一步`() {
        for (bad in listOf("", "   ")) {
            val done = VersionJsonWriter.write(root, bad, "{}")
            val failed = done as? Outcome.Failed ?: error("应该是失败，实际是 " + done)
            assertEquals("写版本 json", failed.reason.stage)
            assertTrue(failed.reason.message.contains("版本号"), failed.reason.message)
            assertFalse(failed.reason.hint.isNullOrBlank(), "失败要给一句能照做的提示")
        }
    }

    @Test
    fun `写得进去时返回的就是扫描器会去找的那个路径`() {
        val game = root.child("game")
        val done = VersionJsonWriter.write(game, "1.20.1", "{\"id\":\"1.20.1\"}")
        val ok = done as? Outcome.Ok ?: error("应该是成功，实际是 " + done)
        assertEquals(VersionResolver.jsonFile(game, "1.20.1").text, ok.value.text)

        val read = LocalFiles.readText(ok.value) as? Outcome.Ok ?: error("写完应该读得回来")
        assertEquals("{\"id\":\"1.20.1\"}", read.value)
    }

    @Test
    fun `父目录不存在时一起建出来`() {
        // gameDir 本身还不存在 —— 新装用户第一次下载就是这个形状。
        val game = root.child("还没建过的 game")
        assertFalse(LocalFiles.exists(game))
        assertTrue(VersionJsonWriter.write(game, "1.21", "{}") is Outcome.Ok)
        assertTrue(LocalFiles.isFile(VersionResolver.jsonFile(game, "1.21")))
    }

    @Test
    fun `同名的旧文件直接覆盖`() {
        val game = root.child("game")
        assertTrue(VersionJsonWriter.write(game, "1.20.1", "旧") is Outcome.Ok)
        assertTrue(VersionJsonWriter.write(game, "1.20.1", "新") is Outcome.Ok)
        val read = LocalFiles.readText(VersionResolver.jsonFile(game, "1.20.1")) as? Outcome.Ok
            ?: error("应该读得回来")
        assertEquals("新", read.value)
    }

    @Test
    fun `版本号前后的空白不算，别写出带空格的目录`() {
        val game = root.child("game")
        val done = VersionJsonWriter.write(game, "  1.20.1  ", "{}")
        val ok = done as? Outcome.Ok ?: error("应该是成功，实际是 " + done)
        assertEquals(VersionResolver.jsonFile(game, "1.20.1").text, ok.value.text)
        assertTrue(LocalFiles.isFile(game.child("versions").child("1.20.1").child("1.20.1.json")))
    }
}
