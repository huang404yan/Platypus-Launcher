package io.github.huang404yan.platypus.launcher.preview

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class AndroidLaunchFallbackTest {
    @Test
    fun 启动页后台读取成功返回原值() = runBlocking {
        assertEquals("ok", androidLaunchOrFailure({ "fallback" }) { "ok" })
    }

    @Test
    fun 启动页后台读取普通失败调用降级() = runBlocking {
        var calls = 0
        val value = androidLaunchOrFailure({ error -> calls++; "failed:" + error.message }) {
            throw IOException("backup broken")
        }
        assertEquals("failed:backup broken", value)
        assertEquals(1, calls)
    }

    @Test
    fun 启动页后台读取取消原样重抛且不调用降级() = runBlocking {
        var calls = 0
        val thrown = assertFailsWith<CancellationException> {
            androidLaunchOrFailure({ calls++; "fallback" }) { throw CancellationException("launch-read-cancelled") }
        }
        assertEquals("launch-read-cancelled", thrown.message)
        assertEquals(0, calls)
    }

    @Test
    fun 启动页尝试读取成功返回成功结果() = runBlocking {
        val result = androidLaunchAttempt { "ok" }
        assertTrue(result.isSuccess)
        assertEquals("ok", result.getOrNull())
    }

    @Test
    fun 启动页尝试读取普通失败保留异常() = runBlocking {
        val result = androidLaunchAttempt<String> { throw IOException("attempt broken") }
        assertTrue(result.isFailure)
        assertEquals("attempt broken", result.exceptionOrNull()?.message)
    }

    @Test
    fun 启动页尝试读取取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            androidLaunchAttempt<String> { throw CancellationException("launch-attempt-cancelled") }
        }
        assertEquals("launch-attempt-cancelled", thrown.message)
    }
}
