package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.lan.TerracottaInstaller
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 联机页陶瓦卡那几个动作的三态文案。
 *
 * 以前安装与更新那两步是 `TerracottaInstaller.ensure(...).orThrowWithHint()` 接
 * `try/catch`：ensure 在 core 里早就是三态，界面却把失败翻回异常再被 catch 接住 ——
 * 用户点取消，屏幕上出现的是一句红字，和「下载装坏了」长得一模一样。
 * 把三条分支抽成 [terracottaActionText] 之后，这里就能直接钉住「取消不是失败」。
 */
class TerracottaActionTextTest {

    private val strings = UiStringsZhCn

    private fun failed(message: String, hint: String? = null) =
        Outcome.Failed(FailureReason("安装陶瓦", message, hint = hint)) as Outcome<String>

    @Test
    fun 成功时原样给出调用点那句话() {
        assertEquals(
            "陶瓦装好了（0.5.2）：terracotta.exe。可以点「创建房间」了。",
            terracottaActionText(Outcome.Ok("陶瓦装好了（0.5.2）：terracotta.exe。可以点「创建房间」了。"), strings),
        )
    }

    @Test
    fun 失败时把原因和下一步拼成一句() {
        assertEquals(
            "下载陶瓦失败：连接被重置。 检查网络后重试。",
            terracottaActionText(failed("下载陶瓦失败：连接被重置。", "检查网络后重试。"), strings),
        )
    }

    @Test
    fun 没有下一步提示时不留一个空壳空格() {
        assertEquals("这个目录写不进去。", terracottaActionText(failed("这个目录写不进去。"), strings))
    }

    @Test
    fun 提示是空白也不当成有内容() {
        assertEquals("这个目录写不进去。", terracottaActionText(failed("这个目录写不进去。", "   "), strings))
    }

    @Test
    fun 取消不能说成失败() {
        val text = terracottaActionText(Outcome.Cancelled, strings)
        assertEquals("操作被取消了，陶瓦那边没动。", text)
        assertFalse(text.contains("失败"), text)
        assertFalse(text.contains("错误"), text)
    }

    @Test
    fun 取消那句话与失败原因不会撞成同一句() {
        val cancelled = terracottaActionText(Outcome.Cancelled, strings)
        val failed = terracottaActionText(failed("陶瓦没装成。"), strings)
        assertTrue(cancelled != failed, "取消和失败说成了同一句话：" + cancelled)
    }

    @Test
    fun `查到最新版时给出版本号且没有失败提示`() {
        val view = latestVersionView(Outcome.Ok(TerracottaInstaller.builtinRelease()))
        assertEquals(TerracottaInstaller.builtinRelease().version, view.version)
        assertEquals("", view.problem)
        assertFalse(view.cancelled)
    }

    @Test
    fun `查不到最新版时清掉旧版本号并保留原因`() {
        val view = latestVersionView(
            Outcome.Failed(FailureReason("terracotta-release-lookup", "网络断了")),
        )
        assertEquals("", view.version)
        assertEquals("网络断了", view.problem)
        assertFalse(view.cancelled)
    }

    @Test
    fun `查询取消时既不写失败也不清掉旧提示`() {
        val view = latestVersionView(Outcome.Cancelled)
        assertTrue(view.cancelled)
        assertEquals("", view.version)
        assertEquals("", view.problem)
    }
}
