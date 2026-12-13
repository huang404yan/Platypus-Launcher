package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 探游戏目录这件事。
 *
 * 全部在临时目录里造盘，不碰真实存储：判断只看「路径在不在、versions 下几项」，
 * 所以形状造得像就够了。
 */
class GameDirsTest {

    private val root: FsPath = Files.createTempDirectory("platypus-gamedirs").toFile().toFsPath()

    @AfterTest
    fun cleanup() {
        LocalFiles.deleteTree(root)
    }

    @Test
    fun `目录不在时说不知道有几个版本，而不是说零个`() {
        val probe = GameDirs.probe(root.child("没这个目录"))
        assertFalse(probe.exists)
        assertEquals(0, probe.versions)
        assertEquals("不存在", probe.summary())
    }

    @Test
    fun `目录在但还没装过版本`() {
        val game = root.child("game").also { LocalFiles.makeDirs(it) }
        val probe = GameDirs.probe(game)
        assertTrue(probe.exists)
        assertEquals(0, probe.versions)
        assertEquals("存在，versions 下 0 项", probe.summary())
    }

    @Test
    fun `versions 下有 N 项就报 N`() {
        val game = root.child("game").also { LocalFiles.makeDirs(it) }
        for (id in listOf("1.20.1", "1.20.4", "1.21")) {
            LocalFiles.makeDirs(game.child("versions").child(id))
        }
        val probe = GameDirs.probe(game)
        assertEquals(3, probe.versions)
        assertEquals("存在，versions 下 3 项", probe.summary())
    }

    @Test
    fun `路径原样返回，不归一化`() {
        // 调用方要拿它跟用户输入比对、或者减前缀再显示，改一个字符就对不上。
        val odd = root.child("带 空格 的 目录")
        LocalFiles.makeDirs(odd)
        assertEquals(odd.text, GameDirs.probe(odd).path.text)
    }

    @Test
    fun `文件不算目录`() {
        val file = root.child("一个文件").also { LocalFiles.writeText(it, "x") }
        assertFalse(GameDirs.exists(file))
        assertFalse(GameDirs.probe(file).exists)
    }

    @Test
    fun `候选清单与选目录的顺序一致，只报实情不猜`() {
        // 默认目录建了、老目录 .minecraft 也建了（带 2 个版本），其余都没有。
        val defaultGame = GameRoots.androidDefaultGame(root)
        LocalFiles.makeDirs(defaultGame)
        val legacy = root.child(".minecraft")
        LocalFiles.makeDirs(legacy.child("versions").child("1.7.10"))
        LocalFiles.makeDirs(legacy.child("versions").child("1.12.2"))

        val probes = GameDirs.androidCandidates(root)
        val expected = listOf(GameRoots.androidDefaultGame(root)) +
            GameRoots.androidLegacyGameDirs(root) +
            listOf(root.child(".platypus"))
        assertEquals(expected.map { it.text }, probes.map { it.path.text })

        assertTrue(probes[0].exists)
        assertEquals(0, probes[0].versions)
        assertTrue(probes[1].exists)
        assertEquals(2, probes[1].versions)
        assertFalse(probes[2].exists)
        assertFalse(probes.last().exists)
    }
}
