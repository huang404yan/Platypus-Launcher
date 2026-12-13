package io.github.huang404yan.platypus.core.engine.ui

import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * [ConfirmArm] 的四条规矩：第一下只改字、同一行第二下才执行、换一行要重新确认、执行完从头来。
 *
 * 这几条对应界面上的真实点法，不是凭空想的：列表里十几行，「点 A 再点 B」是很容易发生的
 * 手滑（两行挨着、按钮一样大），必须保证它不会把 B 直接移除掉。
 */
class ConfirmArmTest {

    @Test
    fun firstClickOnlyRearms() {
        val armed = ConfirmArm.nextArmedKey(armedKey = null, targetKey = "instance-a")
        assertEquals("instance-a", armed, "第一下应该只把这一行记下来")
        assertFalse(ConfirmArm.resolve(armedKey = null, targetKey = "instance-a"), "第一下绝不能执行")
        assertTrue(ConfirmArm.resolve(armedKey = armed, targetKey = "instance-a"), "记下来之后这一行才轮到第二下")
    }

    @Test
    fun secondClickOnSameRowRuns() {
        val armed = ConfirmArm.nextArmedKey(null, "instance-a")
        assertTrue(ConfirmArm.resolve(armed, "instance-a"), "同一行第二下才执行")
        // 执行完必须清空：否则用户再点一下就成了「第三次点击」，悄悄又移除一次。
        assertNull(ConfirmArm.nextArmedKey(armed, "instance-a"), "执行完确认状态要清掉")
    }

    @Test
    fun switchingRowsDoesNotRun() {
        // 点 A（等确认）→ 改点 B：B 不能被执行，只是轮到 B 等确认。
        val afterA = ConfirmArm.nextArmedKey(null, "instance-a")
        assertFalse(ConfirmArm.resolve(afterA, "instance-b"), "换一行不该执行")
        val afterB = ConfirmArm.nextArmedKey(afterA, "instance-b")
        assertEquals("instance-b", afterB, "确认状态要跟着换到 B 上")
        // A 那一行这时候已经变回普通按钮了，回点 A 也是重新确认，不能直接执行。
        assertFalse(ConfirmArm.resolve(afterB, "instance-a"), "换回来也得重新确认")
    }

    @Test
    fun blankTargetNeverRuns() {
        // 列表刚加载、id 还没填上时可能是空串：这种一下都不能执行。
        assertFalse(ConfirmArm.resolve(null, null), "没有目标不能执行")
        assertFalse(ConfirmArm.resolve("", ""), "空串不能当成同一个目标")
        assertFalse(ConfirmArm.resolve("instance-a", ""), "空串不能和记下的那一行对上")
        assertNull(ConfirmArm.nextArmedKey("instance-a", ""), "空目标要把确认状态清掉")
    }

    @Test
    fun labelFollowsArmedRow() {
        val armed = ConfirmArm.nextArmedKey(null, "server-1")
        assertEquals(UiStringsZhCn.confirmArmArmed, ConfirmArm.label(armed, "server-1", "从列表里去掉"))
        assertEquals("从列表里去掉", ConfirmArm.label(armed, "server-2", "从列表里去掉"), "别的行还是原来的字")
        assertEquals("移除", ConfirmArm.label(null, "server-1", "移除"), "没点过的时候是原来的字")
    }

    @Test
    fun timeoutClearsArm() {
        // 到点收起：界面把 key 清成 null，效果等于「这一下当作没点过」。
        val armed = ConfirmArm.nextArmedKey(null, "account-1")
        val cleared = null
        assertFalse(ConfirmArm.resolve(cleared, "account-1"), "收起之后这一行要重新确认")
        assertEquals("移除", ConfirmArm.label(cleared, "account-1", "移除"), "收起之后文字要变回去")
        // 顺带把常量钉住：界面和文档都引用它，改小到看不见就等于没确认。
        assertTrue(ConfirmArm.WINDOW_MILLIS >= 3_000, "确认窗口不能短到用户来不及读")
    }

    @Test
    fun armedLabelFollowsLanguage() {
        val armed = ConfirmArm.nextArmedKey(null, "server-1")
        assertEquals("确认移除？", ConfirmArm.label(armed, "server-1", "移除", UiStringsZhCn))
        assertEquals("Remove this?", ConfirmArm.label(armed, "server-1", "Remove", UiStringsEnUs))
        assertEquals("Remove", ConfirmArm.label(null, "server-1", "Remove", UiStringsEnUs), "没点过的时候是原来的字")
    }
}
