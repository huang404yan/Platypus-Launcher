package io.github.huang404yan.platypus.core.engine.server

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class RconConnectAttemptTest {
    @Test
    fun `连接成功返回客户端`() = runBlocking<Unit> {
        val client = rconConnectOrNull<String> { "connected" }
        assertEquals("connected", client)
    }

    @Test
    fun `连接抛普通异常返回空`() = runBlocking<Unit> {
        assertNull(rconConnectOrNull<String> { throw IOException("connection refused") })
    }

    @Test
    fun `连接取消原样重抛并保留消息`() = runBlocking<Unit> {
        val cancel = CancellationException("rcon-connect-cancelled")
        val thrown = assertFailsWith<CancellationException> {
            rconConnectOrNull<String> { throw cancel }
        }
        assertSame(cancel, thrown)
        assertEquals("rcon-connect-cancelled", thrown.message)
    }
}
