package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 安卓默认游戏目录的选法。
 *
 * 这里全部用假的 storage 根，不碰真实外部存储：判断只看路径形状，
 * 所以注入一个「哪些路径算存在」的函数就够了。
 */
class GameRootsTest {

    private val storage = File("/storage/emulated/0").toFsPath()
    private val home = storage.child("Platypus")
    private val ours = home.child("game")
    private val legacy = storage.child(".minecraft")

    @Test
    fun `什么都没装过时用启动器自己的顶层目录`() {
        val picked = GameRoots.androidGameDir(storage) { false }
        assertEquals(ours, picked)
        // 路径是绝对化的：在 Windows 上跑这套测试会多出一个盘符（`D:/storage/...`），
        // 判的是尾巴，不是「这个路径在真机上长什么样」。
        assertTrue(picked.text.replace('\\', '/').endsWith("/storage/emulated/0/Platypus/game"))
    }

    @Test
    fun `老目录里已有东西时沿用老目录，不静默搬家`() {
        val picked = GameRoots.androidGameDir(storage) { it == legacy }
        assertEquals(legacy, picked)
    }

    @Test
    fun `多个老目录都在时按离得近的顺序取第一个`() {
        val pojav = storage.child("games/PojavLauncher/.minecraft")
        val picked = GameRoots.androidGameDir(storage) { it == legacy || it == pojav }
        assertEquals(legacy, picked)
    }

    @Test
    fun `认得出自己的目录与两种老位置`() {
        assertEquals(GameRoots.AndroidSource.OUR_HOME, GameRoots.androidSourceOf(storage, ours))
        assertEquals(GameRoots.AndroidSource.LEGACY_DOT_MINECRAFT, GameRoots.androidSourceOf(storage, legacy))
        assertEquals(
            GameRoots.AndroidSource.POJAV,
            GameRoots.androidSourceOf(storage, storage.child("games/PojavLauncher/.minecraft")),
        )
    }

    @Test
    fun `别的路径一律报自定义，不猜是谁建的`() {
        val custom = storage.child("下载/我的世界")
        assertEquals(GameRoots.AndroidSource.CUSTOM, GameRoots.androidSourceOf(storage, custom))
    }

    @Test
    fun `尾部有无斜杠都认成同一个目录`() {
        assertTrue(GameRoots.isOurAndroidDir(storage, FsPath(ours.text + "/")))
        assertTrue(GameRoots.isOurAndroidDir(storage, FsPath(ours.text + "//")))
        assertFalse(GameRoots.isOurAndroidDir(storage, FsPath(ours.text + "/other")))
    }
}