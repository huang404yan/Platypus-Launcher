package io.github.huang404yan.platypus.core.engine

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlinx.coroutines.CancellationException

class A3AttemptsTest {
    @Test
    fun 同步尝试成功返回值() {
        assertEquals("ok", a3AttemptOrNull { "ok" })
    }

    @Test
    fun 同步尝试普通失败返回空() {
        assertNull(a3AttemptOrNull<String> { throw IOException("a3-sync-broken") })
    }

    @Test
    fun 同步尝试取消原样重抛() {
        val cancellation = CancellationException("a3-sync-cancelled")
        val thrown = assertFailsWith<CancellationException> {
            a3AttemptOrNull<String> { throw cancellation }
        }
        assertSame(cancellation, thrown)
        assertEquals("a3-sync-cancelled", thrown.message)
    }

    @Test
    fun 同步尝试Error原样上抛() {
        val error = AssertionError("a3-error")
        val thrown = assertFailsWith<AssertionError> {
            a3AttemptOrNull<String> { throw error }
        }
        assertSame(error, thrown)
    }

    @Test
    fun 同步尝试返回空值时保持空值() {
        assertNull(a3AttemptOrNull<String?> { null })
    }
}
