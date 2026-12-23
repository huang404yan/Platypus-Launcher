package io.github.huang404yan.platypus.core.engine.guide

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EmptyGuideTest {

    // —— 实例页 ——

    @Test
    fun 还没扫描时给的是扫描那颗按钮() {
        val card = assertNotNull(
            EmptyGuide.forInstance(scanned = false, isGameDirectory = true, total = 0, shown = 0, query = ""),
        )
        assertEquals(EmptyGuide.Reason.NOT_SCANNED, card.reason)
        assertEquals(EmptyGuide.Action.SCAN, card.action)
        assertEquals("扫描这个目录", card.actionLabel)
        assertTrue(card.detail.contains("只读"), "要写明扫描不动盘上的文件，否则用户不敢点")
    }

    @Test
    fun 目录不像游戏目录时给的是换目录而不是新建() {
        val card = assertNotNull(
            EmptyGuide.forInstance(scanned = true, isGameDirectory = false, total = 0, shown = 0, query = ""),
        )
        assertEquals(EmptyGuide.Reason.NOT_A_GAME_DIR, card.reason)
        assertEquals(EmptyGuide.Action.PICK_DIR, card.action)
    }

    @Test
    fun 目录是对的但没有版本时给的是新建实例() {
        val card = assertNotNull(
            EmptyGuide.forInstance(scanned = true, isGameDirectory = true, total = 0, shown = 0, query = ""),
        )
        assertEquals(EmptyGuide.Reason.NO_VERSIONS, card.reason)
        assertEquals(EmptyGuide.Action.CREATE, card.action)
        assertEquals("新建实例", card.actionLabel)
    }

    @Test
    fun 搜空了时说的是被筛掉而不是目录里没有() {
        val card = assertNotNull(
            EmptyGuide.forInstance(scanned = true, isGameDirectory = true, total = 5, shown = 0, query = " 1.7 "),
        )
        assertEquals(EmptyGuide.Reason.FILTERED_OUT, card.reason)
        assertEquals(EmptyGuide.Action.CLEAR_FILTER, card.action)
        assertTrue(card.title.contains("1.7"), "标题要把用户打的词原样还回去，去掉首尾空白")
        assertFalse(card.title.contains(" 1.7 "), "trim 过之后不该留首尾空格")
        assertTrue(card.detail.contains("5"), "要说清楚目录里其实有几个，不然像在说盘上没东西")
    }

    @Test
    fun 搜空了但目录本来就是空的不说被筛掉() {
        val card = assertNotNull(
            EmptyGuide.forInstance(scanned = true, isGameDirectory = true, total = 0, shown = 0, query = "1.7"),
        )
        assertEquals(EmptyGuide.Reason.NO_VERSIONS, card.reason, "一个版本都没有时，搜索词不是原因")
    }

    @Test
    fun 有东西可显示时不出卡() {
        assertNull(EmptyGuide.forInstance(scanned = true, isGameDirectory = true, total = 3, shown = 3, query = ""))
    }

    @Test
    fun 自有空游戏目录引导下载而不是换目录() {
        val card = assertNotNull(
            EmptyGuide.forInstance(
                scanned = true,
                isGameDirectory = false,
                total = 0,
                shown = 0,
                query = "",
                ownedEmptyRoot = true,
            ),
        )
        assertEquals(EmptyGuide.Reason.NO_VERSIONS, card.reason)
        assertEquals(EmptyGuide.Action.DOWNLOAD, card.action)
        assertEquals("去下载游戏版本", card.actionLabel)
        assertTrue(card.detail.contains("本启动器"), "必须先说明这是自己的游戏目录")
        assertFalse(card.title.contains("不像游戏目录"))
        assertTrue(card.steps.isEmpty())
    }

    @Test
    fun 非自有目录即使空也不能当成已就绪() {
        val card = assertNotNull(
            EmptyGuide.forInstance(scanned = true, isGameDirectory = false, total = 0, shown = 0, query = ""),
        )
        assertEquals(EmptyGuide.Action.PICK_DIR, card.action)
        assertEquals(EmptyGuide.Reason.NOT_A_GAME_DIR, card.reason)
    }

    // —— 下载页 ——

    @Test
    fun 清单还在路上时说正在拉而不是没有版本() {
        val card = assertNotNull(
            EmptyGuide.forDownload(hasManifest = false, loading = true, failed = false, total = 0, shown = 0, filter = ""),
        )
        assertEquals(EmptyGuide.Reason.LOADING, card.reason)
        assertEquals(EmptyGuide.Action.NONE, card.action)
        assertFalse(card.hasAction, "还在等的时候没有可点的动作，别留一颗点不动的按钮")
    }

    @Test
    fun 清单没拉到过也没在拉时说正在拉而不是失败() {
        // 首帧：loading 还没被置上，manifest 也还没到。这时说「没拉下来」是冤枉它。
        val card = assertNotNull(
            EmptyGuide.forDownload(hasManifest = false, loading = false, failed = false, total = 0, shown = 0, filter = ""),
        )
        assertEquals(EmptyGuide.Reason.LOADING, card.reason)
    }

    @Test
    fun 清单拉失败时给的是重拉那颗按钮() {
        val card = assertNotNull(
            EmptyGuide.forDownload(hasManifest = false, loading = false, failed = true, total = 0, shown = 0, filter = ""),
        )
        assertEquals(EmptyGuide.Reason.LOAD_FAILED, card.reason)
        assertEquals(EmptyGuide.Action.RETRY, card.action)
        assertEquals("重新拉版本清单", card.actionLabel)
    }

    @Test
    fun 拉失败时步骤里要提手填版本号这条退路() {
        val card = assertNotNull(
            EmptyGuide.forDownload(hasManifest = false, loading = false, failed = true, total = 0, shown = 0, filter = ""),
        )
        assertTrue(card.steps.any { it.contains("手填") }, "清单拉不下来时，手填是唯一还能走的路")
    }

    @Test
    fun 过滤框筛空时给的是清空那颗按钮() {
        val card = assertNotNull(
            EmptyGuide.forDownload(hasManifest = true, loading = false, failed = false, total = 40, shown = 0, filter = "1.21"),
        )
        assertEquals(EmptyGuide.Reason.FILTERED_OUT, card.reason)
        assertEquals(EmptyGuide.Action.CLEAR_FILTER, card.action)
        assertTrue(card.title.contains("1.21"))
    }

    @Test
    fun 这一档本来就没有版本时不说成拉失败() {
        val card = assertNotNull(
            EmptyGuide.forDownload(hasManifest = true, loading = false, failed = false, total = 0, shown = 0, filter = ""),
        )
        assertEquals(EmptyGuide.Reason.NO_ENTRIES, card.reason)
        assertEquals(EmptyGuide.Action.NONE, card.action)
        assertTrue(card.detail.contains("正式版"), "要说清楚是档位筛的，不是清单坏了")
    }

    @Test
    fun 清单有版本时不出卡() {
        assertNull(
            EmptyGuide.forDownload(hasManifest = true, loading = false, failed = false, total = 40, shown = 12, filter = "1.2"),
        )
    }

    @Test
    fun 每张卡都有标题和原因且都不为空() {
        val cards = listOfNotNull(
            EmptyGuide.forInstance(scanned = false, isGameDirectory = true, total = 0, shown = 0, query = ""),
            EmptyGuide.forInstance(scanned = true, isGameDirectory = false, total = 0, shown = 0, query = ""),
            EmptyGuide.forInstance(scanned = true, isGameDirectory = true, total = 0, shown = 0, query = ""),
            EmptyGuide.forInstance(scanned = true, isGameDirectory = true, total = 5, shown = 0, query = "x"),
            EmptyGuide.forDownload(hasManifest = false, loading = true, failed = false, total = 0, shown = 0, filter = ""),
            EmptyGuide.forDownload(hasManifest = false, loading = false, failed = true, total = 0, shown = 0, filter = ""),
            EmptyGuide.forDownload(hasManifest = true, loading = false, failed = false, total = 0, shown = 0, filter = ""),
            EmptyGuide.forDownload(hasManifest = true, loading = false, failed = false, total = 40, shown = 0, filter = "1.21"),
        )
        assertEquals(8, cards.size, "八种情形各一张卡，少一种就是某条路走不通")
        cards.forEach { card ->
            assertTrue(card.title.isNotBlank(), "标题不能空：" + card.reason)
            assertTrue(card.detail.isNotBlank(), "原因不能空：" + card.reason)
            if (card.hasAction) {
                assertTrue(card.actionLabel.isNotBlank(), "有动作就必须有按钮文字：" + card.reason)
            } else {
                assertTrue(card.actionLabel.isEmpty(), "没有动作时不该留一句按钮文字：" + card.reason)
            }
        }
    }

    @Test
    fun 两页的筛空说法各自用本页的词() {
        val instance = assertNotNull(
            EmptyGuide.forInstance(scanned = true, isGameDirectory = true, total = 5, shown = 0, query = "x"),
        )
        val download = assertNotNull(
            EmptyGuide.forDownload(hasManifest = true, loading = false, failed = false, total = 40, shown = 0, filter = "x"),
        )
        assertEquals("清空搜索", instance.actionLabel)
        assertEquals("清空过滤框", download.actionLabel, "下载页那一格叫过滤框，不叫搜索框")
    }

    @Test
    fun 哪一页的卡就写哪一页() {
        val instance = assertNotNull(
            EmptyGuide.forInstance(scanned = false, isGameDirectory = true, total = 0, shown = 0, query = ""),
        )
        val download = assertNotNull(
            EmptyGuide.forDownload(hasManifest = false, loading = true, failed = false, total = 0, shown = 0, filter = ""),
        )
        assertEquals(EmptyGuide.Where.INSTANCE, instance.where)
        assertEquals(EmptyGuide.Where.DOWNLOAD, download.where)
    }
}
