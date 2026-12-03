package io.github.huang404yan.platypus.core.engine.loader

import io.github.huang404yan.platypus.core.contract.LoaderKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 「认出来了但装不了」的说明文案。
 *
 * 钉三件事：只有 LiteLoader 有话说、三段都不空且都点名 LiteLoader、其余加载器一律不弹说明。
 * 第三件不是凑数 —— 这些说明挂在一张会自动出现的卡片上，多弹一格就是在正常实例上多一段噪音。
 */
class LoaderSupportTest {

    @Test
    fun liteLoaderHasNote() {
        val note = assertNotNull(LoaderSupport.noteOf(LoaderKind.LITELOADER))
        assertTrue(note.title.contains("LiteLoader"), "标题要点名是哪个加载器：" + note.title)
        assertTrue(note.reason.contains("tweakClass"), "缘由要说清它不走主类这条路：" + note.reason)
        assertTrue(note.advice.contains("安装器"), "要给出下一步：" + note.advice)
    }

    @Test
    fun liteLoaderHasSideHint() {
        val hint = assertNotNull(LoaderSupport.sideHintOf(LoaderKind.LITELOADER))
        assertTrue(hint.contains("LiteLoader"), "侧栏那一行也要点名加载器：" + hint)
        // 侧栏只有一行，长到三四行会把身份区挤下去；上面那条详情卡才是讲缘由的地方。
        assertTrue(hint.length <= 60, "侧栏那句要能塞进一行，现在 " + hint.length + " 字：" + hint)
    }

    /** 能装的、以及本来就不装的（OptiFine / 其他），一律不出说明。 */
    @Test
    fun otherLoadersHaveNoNote() {
        LoaderKind.entries.filter { it != LoaderKind.LITELOADER }.forEach {
            assertNull(LoaderSupport.noteOf(it), it.name + " 不该弹说明")
            assertNull(LoaderSupport.sideHintOf(it), it.name + " 侧栏不该多一行")
        }
    }

    /**
     * 文案不许替启动行为打包票。
     *
     * 全仓没有 tweakClass 的拼装代码，「装了就能起」是没验证过的事 —— 文案里出现
     * 「可以正常启动」这类话就是在替一个没跑通过的路径作保。这条用例把话说死。
     */
    @Test
    fun noteDoesNotPromiseLaunch() {
        val note = assertNotNull(LoaderSupport.noteOf(LoaderKind.LITELOADER))
        val hint = assertNotNull(LoaderSupport.sideHintOf(LoaderKind.LITELOADER))
        val all = note.title + note.reason + note.advice + hint
        listOf("可以正常启动", "能正常启动", "支持启动它", "直接启动").forEach {
            assertTrue(!all.contains(it), "文案不该承诺「" + it + "」：" + all)
        }
    }
}
