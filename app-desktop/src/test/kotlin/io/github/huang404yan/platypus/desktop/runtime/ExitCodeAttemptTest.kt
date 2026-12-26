package io.github.huang404yan.platypus.desktop.runtime

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class ExitCodeAttemptTest {
    @Test
    fun 退出码读取成功时原样返回() = runBlocking {
        assertEquals(42, awaitExitOr { 42 })
    }

    @Test
    fun 退出码读取普通失败回退默认值() = runBlocking {
        assertEquals(-1, awaitExitOr { throw IOException("pipe-closed") })
    }

    @Test
    fun 退出码读取取消原样重抛并保留message() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            awaitExitOr { throw CancellationException("exit-await-cancelled") }
        }
        assertEquals("exit-await-cancelled", thrown.message)
    }
}
