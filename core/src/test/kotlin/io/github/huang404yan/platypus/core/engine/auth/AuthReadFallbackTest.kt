package io.github.huang404yan.platypus.core.engine.auth

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class AuthReadFallbackTest {
    @Test
    fun 认证读取成功返回原值() = runBlocking {
        assertEquals("stored", readAuthOrFallback<String?>("fallback") { "stored" })
    }

    @Test
    fun 认证读取普通失败返回降级值() = runBlocking {
        assertNull(readAuthOrFallback<String?>(null) { throw IOException("settings broken") })
        assertTrue(readAuthOrFallback(emptyList<String>()) { throw IOException("accounts broken") }.isEmpty())
    }

    @Test
    fun 认证读取取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            readAuthOrFallback<String?>("fallback") { throw CancellationException("auth-read-cancelled") }
        }
        assertEquals("auth-read-cancelled", thrown.message)
    }
}
