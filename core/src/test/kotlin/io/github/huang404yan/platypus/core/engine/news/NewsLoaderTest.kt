package io.github.huang404yan.platypus.core.engine.news

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NewsLoaderTest {

    private fun reason(status: Int) = NewsLoader.reasonOfStatus(status)

    @Test
    fun missingPageSaysSo() {
        val failed = reason(404)
        assertEquals("新闻地址不在了（404）", failed.message, "404 要说清是地址没了")
        assertTrue(failed.hint!!.isNotBlank(), "要给出下一步")
    }

    @Test
    fun blockedRequestIsDistinctFromMissing() {
        val forbidden = reason(403).message
        val throttled = reason(429).message
        assertTrue(forbidden.contains("403"), "403 要带上状态码，实际得到 " + forbidden)
        assertTrue(throttled.contains("429"), "429 要带上状态码，实际得到 " + throttled)
    }

    @Test
    fun serverErrorSaysItIsTheOtherSide() {
        val failed = reason(503)
        assertTrue(failed.message.contains("503"), "要带上状态码，实际得到 " + failed.message)
        assertTrue(
            failed.hint!!.contains("对方"),
            "5xx 要说明不是本机的问题，实际得到 " + failed.hint,
        )
    }

    @Test
    fun otherStatusKeepsTheNumber() {
        val failed = reason(418)
        assertTrue(failed.message.contains("418"), "认不出的状态码也要带上数字，实际得到 " + failed.message)
        assertTrue(failed.hint!!.isNotBlank(), "要给出下一步")
    }
}
