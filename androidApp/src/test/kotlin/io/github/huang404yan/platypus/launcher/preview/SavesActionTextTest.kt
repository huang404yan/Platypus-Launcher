package io.github.huang404yan.platypus.launcher.preview

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 安卓存档页的三态文案，与桌面 SavesActionTextTest 一一对应。
 *
 * 两端各有一份 [savesActionText]（KDoc 里写明「与桌面逐字一致」），测试也各守一遍：
 * 任何一端被人改回「取消也说红字」，这里会立刻红。
 */
class SavesActionTextTest {

    private fun failed(message: String, hint: String? = null) =
        Outcome.Failed(FailureReason("备份存档", message, hint = hint)) as Outcome<String>

    @Test
    fun 成功时原样给出调用点那句话() {
        assertEquals("备份好了：世界.zip（1.2 MB）。", savesActionText(Outcome.Ok("备份好了：世界.zip（1.2 MB）。")))
    }

    @Test
    fun 失败时把原因和下一步拼成一句() {
        assertEquals(
            "写不进 /storage/emulated/0/games/saves：磁盘满了。 腾出空间再试一次。",
            savesActionText(failed("写不进 /storage/emulated/0/games/saves：磁盘满了。", "腾出空间再试一次。")),
        )
    }

    @Test
    fun 没有下一步提示时不留一个空壳空格() {
        assertEquals("这个存档没有 level.dat。", savesActionText(failed("这个存档没有 level.dat。")))
    }

    @Test
    fun 提示是空白也不当成有内容() {
        assertEquals("这个存档没有 level.dat。", savesActionText(failed("这个存档没有 level.dat。", "   ")))
    }

    @Test
    fun 取消不能说成失败() {
        val text = savesActionText(Outcome.Cancelled)
        assertEquals(UiStringsZhCn[UiText.SAVES_ACTION_CANCELLED], text)
        assertFalse(text.contains("失败"), text)
        assertFalse(text.contains("错误"), text)
    }

    @Test
    fun 取消那句跟着语种走() {
        assertEquals("操作被取消了，列表已刷新。", savesActionText(Outcome.Cancelled, UiStringsZhCn))
        assertEquals(
            "The action was cancelled and the list was refreshed.",
            savesActionText(Outcome.Cancelled, UiStringsEnUs),
        )
    }

    @Test
    fun 取消那句话与失败原因不会撞成同一句() {
        val cancelled = savesActionText(Outcome.Cancelled)
        val failed = savesActionText(failed("备份没做成。"))
        assertTrue(cancelled != failed, "取消和失败说成了同一句话：" + cancelled)
    }
}
