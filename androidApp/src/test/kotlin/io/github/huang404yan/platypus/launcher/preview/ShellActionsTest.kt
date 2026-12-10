package io.github.huang404yan.platypus.launcher.preview

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * 系统外壳那四个包装里的「说成一句话」部分。
 *
 * 只测纯函数：`AndroidSystemShell` 那几个方法都要 Context 与系统服务，而单测里 android.* 的 API
 * 是「未实现就抛」的桩（见 androidApp/build.gradle.kts 里为什么不开 returnDefaultValues）。
 * 真正要守的性质也不在那边 —— 是「成功时用调用点给的句子，失败时用契约给的原因」，
 * 以前四份手写实现各自拼一句，正是这句话没被守住。
 */
class ShellActionsTest {

    private fun failed(message: String, hint: String? = null) =
        Outcome.Failed(FailureReason("打开浏览器", message, hint = hint)) as Outcome<Unit>

    @Test
    fun 成功时用调用点给的句子() {
        assertEquals("已打开发布页。", shellNotice(Outcome.Ok(Unit), "已打开发布页。"))
    }

    @Test
    fun 失败时用契约给的原因而不是调用点那句() {
        assertEquals(
            "这台设备上没有能打开浏览器的应用。 手动把地址复制到浏览器里：https://example.com",
            shellNotice(failed("这台设备上没有能打开浏览器的应用。", "手动把地址复制到浏览器里：https://example.com"), "已打开。"),
        )
    }

    @Test
    fun 没有下一步提示时不留一个空壳空格() {
        assertEquals("没有网址可打开。", shellNotice(failed("没有网址可打开。"), "已打开。"))
    }

    @Test
    fun 提示是空串也不当成有内容() {
        assertEquals("没有网址可打开。", shellNotice(failed("没有网址可打开。", "   "), "已打开。"))
    }

    @Test
    fun 取消也要有话说() {
        assertEquals("已取消。", shellNotice(Outcome.Cancelled, "已打开。"))
    }

    @Test
    fun 只在失败时说话时成功返回空() {
        assertNull(shellFailure(Outcome.Ok(Unit)))
        assertEquals("已取消。", shellFailure(Outcome.Cancelled))
        assertEquals("打不开。", shellFailure(failed("打不开。")))
    }

    @Test
    fun 一句原因加一句下一步() {
        assertEquals("打不开。 换个浏览器试试。", describeFailure("打不开。", "换个浏览器试试。"))
        assertEquals("打不开。", describeFailure("打不开。", null))
        assertEquals("打不开。", describeFailure("打不开。", ""))
    }

    @Test
    fun 取消那句话跟着语种走() {
        // 默认参是中文（预览与单测用），真调用点从 LocalUiStrings 传进来。
        assertEquals("已取消。", shellNotice(Outcome.Cancelled, "已打开。"))
        assertEquals("Cancelled.", shellNotice(Outcome.Cancelled, "Opened.", UiStringsEnUs))
        assertEquals("Cancelled.", shellFailure(Outcome.Cancelled, UiStringsEnUs))
    }
}
