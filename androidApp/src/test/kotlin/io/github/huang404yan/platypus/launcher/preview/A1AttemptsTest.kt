package io.github.huang404yan.platypus.launcher.preview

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

class A1AttemptsTest {
    @Test
    fun 同步尝试成功返回值() {
        assertEquals("ok", a1AttemptOrNull { "ok" })
    }

    @Test
    fun 同步尝试普通失败返回空() {
        assertNull(a1AttemptOrNull<String> { throw IOException("a1-sync-broken") })
    }

    @Test
    fun 同步尝试取消原样重抛() {
        val cancellation = CancellationException("a1-sync-cancelled")
        val thrown = assertFailsWith<CancellationException> {
            a1AttemptOrNull<String> { throw cancellation }
        }
        assertSame(cancellation, thrown)
    }

    @Test
    fun 同步降级回调成功时不触发() {
        var notified: Exception? = null
        val value = a1AttemptOrElse({ "ok" }) { e -> notified = e; null }
        assertEquals("ok", value)
        assertNull(notified)
    }

    @Test
    fun 同步降级回调普通失败传递原因并回退() {
        val error = IOException("a1-orElse-broken")
        var notified: Exception? = null
        val value = a1AttemptOrElse({ throw error }) { e -> notified = e; null }
        assertNull(value)
        assertSame(error, notified)
    }

    @Test
    fun 同步降级回调取消直接重抛且不触发回调() {
        val cancellation = CancellationException("a1-orElse-cancelled")
        var notified = false
        val thrown = assertFailsWith<CancellationException> {
            a1AttemptOrElse({ throw cancellation }) { notified = true; null }
        }
        assertSame(cancellation, thrown)
        assertFalse(notified)
    }

    @Test
    fun 挂起尝试成功返回值() = runBlocking {
        var ran = false
        val value = a1SuspendAttemptOrNull {
            ran = true
            "ok"
        }
        assertEquals("ok", value)
        assertTrue(ran)
    }

    @Test
    fun 挂起尝试普通失败返回空() = runBlocking {
        val value = a1SuspendAttemptOrNull<String> { throw IOException("a1-suspend-broken") }
        assertNull(value)
    }

    @Test
    fun 挂起尝试取消原样重抛并保留实例与message() = runBlocking {
        val cancellation = CancellationException("a1-suspend-cancelled")
        val thrown = assertFailsWith<CancellationException> {
            a1SuspendAttemptOrNull<String> { throw cancellation }
        }
        assertSame(cancellation, thrown)
        assertEquals("a1-suspend-cancelled", thrown.message)
    }

    @Test
    fun 结果尝试成功返回成功值() = runBlocking {
        val result = a1AttemptResult { "ok" }
        assertTrue(result.isSuccess)
        assertEquals("ok", result.getOrNull())
    }

    @Test
    fun 结果尝试普通失败保留原异常() = runBlocking {
        val error = IOException("a1-result-broken")
        val result = a1AttemptResult<List<String>> { throw error }
        assertTrue(result.isFailure)
        assertSame(error, result.exceptionOrNull())
    }

    @Test
    fun 结果尝试取消原样重抛并保留实例与message() = runBlocking {
        val cancellation = CancellationException("a1-result-cancelled")
        val thrown = assertFailsWith<CancellationException> {
            a1AttemptResult<List<String>> { throw cancellation }
        }
        assertSame(cancellation, thrown)
        assertEquals("a1-result-cancelled", thrown.message)
    }
}
