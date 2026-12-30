package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.server.ServerAdvice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ServerAdviceTextTest {

    private fun advice(kind: ServerAdvice.Kind, detail: String = "发生了什么。", action: String = "这么做。") =
        ServerAdvice.Advice(kind, detail, action)

    @Test
    fun noAdviceMeansNoHeadline() {
        // 空串而不是「一切正常」：调用方靠它决定画不画横幅。
        assertEquals("", serverAdviceHeadline(emptyList()))
    }

    @Test
    fun oneCauseSaysItCanBePinnedDown() {
        val head = serverAdviceHeadline(listOf(advice(ServerAdvice.Kind.EULA)))
        assertTrue(head.contains("原因基本能确定"), head)
        assertFalse(head.contains("1 个"), head)
    }

    @Test
    fun severalCausesCountThemAndAskForOrder() {
        val head = serverAdviceHeadline(
            listOf(advice(ServerAdvice.Kind.EULA), advice(ServerAdvice.Kind.PORT_IN_USE)),
        )
        assertTrue(head.contains("2 个原因"), head)
        assertTrue(head.contains("按顺序"), head)
    }

    @Test
    fun eachLineCarriesTitleDetailAndAction() {
        val line = serverAdviceLine(advice(ServerAdvice.Kind.PORT_IN_USE, "端口被占着。", "换一个端口。"))
        assertEquals("端口被占 · 端口被占着。 → 换一个端口。", line)
    }

    @Test
    fun kindLabelsAreStableChinese() {
        // 标签是界面上唯一的一处分类名，改了就是改了所有横幅。
        assertEquals("EULA 没同意", ServerAdvice.Kind.EULA.labelOf())
        assertEquals("端口被占", ServerAdvice.Kind.PORT_IN_USE.labelOf())
        assertEquals("缺前置模组", ServerAdvice.Kind.MISSING_DEPENDENCY.labelOf())
        assertEquals("客户端模组", ServerAdvice.Kind.CLIENT_MOD_ON_SERVER.labelOf())
    }
}
