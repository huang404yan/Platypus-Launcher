package io.github.huang404yan.platypus.core.contract

import io.github.huang404yan.platypus.core.contract.mod.ModInstallProgress
import io.github.huang404yan.platypus.core.contract.mod.ModInstallStage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith
import kotlin.coroutines.cancellation.CancellationException

class OutcomeTest {

    @Test
    fun `取消不是失败`() {
        // 这条是这次重构最想钉住的一条：以前点取消没反应，是因为 CancellationException
        // 被 catch (e: Exception) 当失败处理，界面画了红叉而不是回到空闲。
        val cancelled: Outcome<Int> = Outcome.Cancelled
        assertTrue(cancelled.isCancelled, "Cancelled 要能被认出来")
        assertFalse(cancelled.isOk, "取消不是成功")
        var failedSeen = false
        cancelled.onFailed { failedSeen = true }
        assertFalse(failedSeen, "onFailed 不该被取消触发，否则界面会弹「安装失败」")
    }

    @Test
    fun `map 只动成功的值`() {
        assertEquals(Outcome.Ok(4), Outcome.Ok(2).map { it * 2 })
        val failed: Outcome<Int> = Outcome.Failed(FailureReason(stage = "下载", message = "超时"))
        val mapped = failed.map { it * 2 }
        assertTrue(mapped is Outcome.Failed, "失败要原样透传，不能变成 Ok")
        assertEquals("超时", (mapped as Outcome.Failed).reason.message)
    }

    @Test
    fun `getOrElse 对失败与取消都给兜底值`() {
        assertEquals(7, Outcome.Ok(7).getOrElse { -1 })
        assertEquals(-1, Outcome.Failed(FailureReason("下载", "超时")).getOrElse { -1 })
        val cancelled: Outcome<Int> = Outcome.Cancelled
        assertEquals(-1, cancelled.getOrElse { -1 })
    }

    @Test
    fun `未知体积时进度不可信`() {
        // 服务器不给 Content-Length 时 total 会是 0。这时 fraction 必须是 0 而不是 1，
        // 界面据此改画「不确定进度」，而不是拿一个假的 100% 冒充快完成。
        val unknown = ModInstallProgress(stage = ModInstallStage.DOWNLOAD, detail = "下载", done = 1024, total = 0)
        assertEquals(0f, unknown.fraction)
        assertFalse(unknown.known)
        val half = ModInstallProgress(stage = ModInstallStage.DOWNLOAD, detail = "下载", done = 50, total = 100)
        assertEquals(0.5f, half.fraction)
        assertTrue(half.known)
    }

    @Test
    fun `进度比例夹在 0 到 1 之间`() {
        // 断点续传 + 服务器报的体积偏小的时候，done 会超过 total。夹一下免得界面画出 130%。
        val over = ModInstallProgress(stage = ModInstallStage.DOWNLOAD, detail = "下载", done = 130, total = 100)
        assertEquals(1f, over.fraction)
    }

    @Test
    fun `失败原因里 stage 给人读`() {
        val reason = FailureReason(stage = "下载模组", message = "连接被重置", hint = "检查网络后重试")
        assertEquals("下载模组", reason.stage, "stage 会直接显示给用户，不能写成 STEP_03")
        assertNull(reason.cause, "没有原始异常时保持 null，不要塞一个假的")
    }

    @Test
    fun `orThrow 在成功时给出值，失败与取消都抛出去`() {
        assertEquals(7, Outcome.Ok(7).orThrow())
        val failed: Outcome<Int> = Outcome.Failed(FailureReason(stage = "下载", message = "超时"))
        val boom = assertFailsWith<IllegalStateException> { failed.orThrow() }
        assertEquals("超时", boom.message, "界面上的那句话就是 reason.message")
        val cancelled: Outcome<Int> = Outcome.Cancelled
        // 取消必须抛 CancellationException，不能抛 IllegalStateException ——
        // 界面靠这个类型把「用户自己点的取消」和「真出错了」分开。
        assertFailsWith<CancellationException> { cancelled.orThrow() }
    }

    @Test
    fun `orThrowWithHint 会把 hint 接在正话后面`() {
        val withHint: Outcome<Int> = Outcome.Failed(
            FailureReason(stage = "装陶瓦", message = "目录建不出来", hint = "换个游戏根目录"),
        )
        assertEquals("目录建不出来（换个游戏根目录）", assertFailsWith<IllegalStateException> { withHint.orThrowWithHint() }.message)
        val noHint: Outcome<Int> = Outcome.Failed(FailureReason(stage = "装陶瓦", message = "目录建不出来"))
        assertEquals("目录建不出来", assertFailsWith<IllegalStateException> { noHint.orThrowWithHint() }.message)
        assertEquals(1, Outcome.Ok(1).orThrowWithHint())
        val cancelled: Outcome<Int> = Outcome.Cancelled
        assertFailsWith<CancellationException> { cancelled.orThrowWithHint() }
    }

    @Test
    fun `orEmpty 只吐列表，失败与取消都是空表`() {
        assertEquals(listOf(1, 2), Outcome.Ok(listOf(1, 2)).orEmpty())
        val failed: Outcome<List<Int>> = Outcome.Failed(FailureReason(stage = "查版本", message = "超时"))
        assertTrue(failed.orEmpty().isEmpty(), "查不到最新版本只该让这一个模组显示成没更新")
        val cancelled: Outcome<List<Int>> = Outcome.Cancelled
        assertTrue(cancelled.orEmpty().isEmpty())
    }
}
