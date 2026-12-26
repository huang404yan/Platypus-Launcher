package io.github.huang404yan.platypus.core.engine

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlinx.coroutines.CancellationException

class A4AttemptsTest {
    @Test
    fun 同步尝试成功返回值() {
        assertEquals("ok", a4AttemptOrNull { "ok" })
    }

    @Test
    fun 同步尝试普通失败返回空() {
        assertNull(a4AttemptOrNull<String> { throw IOException("a4-sync-broken") })
    }

    @Test
    fun 同步尝试取消原样重抛() {
        val cancellation = CancellationException("a4-sync-cancelled")
        val thrown = assertFailsWith<CancellationException> {
            a4AttemptOrNull<String> { throw cancellation }
        }
        assertSame(cancellation, thrown)
        assertEquals("a4-sync-cancelled", thrown.message)
    }

    @Test
    fun 同步尝试Error原样上抛() {
        val error = AssertionError("a4-error")
        val thrown = assertFailsWith<AssertionError> {
            a4AttemptOrNull<String> { throw error }
        }
        assertSame(error, thrown)
    }

    @Test
    fun 同步尝试返回空值时保持空值() {
        assertNull(a4AttemptOrNull<String?> { null })
    }
}
