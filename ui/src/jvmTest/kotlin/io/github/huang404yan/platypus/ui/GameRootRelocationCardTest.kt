package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.instance.GameRootRelocation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 换盘卡与搬迁之后改路径的那几处纯逻辑。
 *
 * 卡片本身是 Compose，测不了点击；但「哪一行文字说什么」「哪些路径该改」是纯函数，
 * 而这两件恰好是最容易写错的地方 —— 一句提示说反了，用户就会以为旧的已经删了。
 */
class GameRootRelocationCardTest {

    @Test
    fun megabytesTextStaysReadable() {
        assertEquals("0 MB", GameRootRelocation.mbText(0))
        assertTrue(GameRootRelocation.mbText(600L * 1024 * 1024).endsWith("MB"))
        assertTrue(GameRootRelocation.mbText(5L * 1024 * 1024 * 1024).endsWith("GB"))
    }

    @Test
    fun pathRewriteLeavesUnrelatedPathsAlone() {
        // 服务端目录通常不在游戏目录里；改的时候不能顺手把它也改了。
        assertEquals(null, GameRootRelocation.relocatePathText("D:/mc", "E:/mc", "D:/server"))
        assertEquals("E:/mc/versions/a", GameRootRelocation.relocatePathText("D:/mc", "E:/mc", "D:/mc/versions/a"))
    }

    @Test
    fun instanceRewriteKeepsOrder() {
        val list = listOf(
            io.github.huang404yan.platypus.core.engine.instance.Instance(
                id = "a", name = "甲", gameVersion = "1.20.1", directory = "D:/mc/versions/a",
            ),
            io.github.huang404yan.platypus.core.engine.instance.Instance(
                id = "b", name = "乙", gameVersion = "1.20.1", directory = "E:/other/versions/b",
            ),
        )
        val moved = GameRootRelocation.relocateInstances("D:/mc", "E:/mc", list)
        assertEquals(2, moved.size)
        assertEquals("E:/mc/versions/a", moved[0].directory)
        assertEquals("E:/other/versions/b", moved[1].directory)
        // 名字与 id 一个字都不能动。
        assertEquals("甲", moved[0].name)
        assertEquals("b", moved[1].id)
    }
}
