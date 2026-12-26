package io.github.huang404yan.platypus.ui

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class A2AttemptsTest {
    @Test
    fun 同步尝试成功返回值() {
        assertEquals("ok", a2AttemptOrNull { "ok" })
    }

    @Test
    fun 同步尝试普通失败返回空() {
        assertNull(a2AttemptOrNull<String> { throw IOException("a2-sync-broken") })
    }

    @Test
    fun 同步尝试取消原样重抛() {
        val cancellation = CancellationException("a2-sync-cancelled")
        val thrown = assertFailsWith<CancellationException> {
            a2AttemptOrNull<String> { throw cancellation }
        }
        assertSame(cancellation, thrown)
    }

    @Test
    fun 同步降级回调成功时不触发() {
        var notified: Exception? = null
        val value = a2AttemptOrElse({ "ok" }) { e -> notified = e; null }
        assertEquals("ok", value)
        assertNull(notified)
    }

    @Test
    fun 同步降级回调普通失败传递原因并回退() {
        val error = IOException("a2-orElse-broken")
        var notified: Exception? = null
        val value = a2AttemptOrElse({ throw error }) { e -> notified = e; null }
        assertNull(value)
        assertSame(error, notified)
    }

    @Test
    fun 同步降级回调取消直接重抛且不触发回调() {
        val cancellation = CancellationException("a2-orElse-cancelled")
        var notified = false
        val thrown = assertFailsWith<CancellationException> {
            a2AttemptOrElse({ throw cancellation }) { notified = true; null }
        }
        assertSame(cancellation, thrown)
        assertFalse(notified)
    }

    @Test
    fun 挂起尝试成功返回值() = runBlocking {
        var ran = false
        val value = a2SuspendAttemptOrNull {
            ran = true
            "ok"
        }
        assertEquals("ok", value)
        assertTrue(ran)
    }

    @Test
    fun 挂起尝试普通失败返回空() = runBlocking {
        val value = a2SuspendAttemptOrNull<String> { throw IOException("a2-suspend-broken") }
        assertNull(value)
    }

    @Test
    fun 挂起尝试取消原样重抛并保留实例与message() = runBlocking {
        val cancellation = CancellationException("a2-suspend-cancelled")
        val thrown = assertFailsWith<CancellationException> {
            a2SuspendAttemptOrNull<String> { throw cancellation }
        }
        assertSame(cancellation, thrown)
        assertEquals("a2-suspend-cancelled", thrown.message)
    }
}
